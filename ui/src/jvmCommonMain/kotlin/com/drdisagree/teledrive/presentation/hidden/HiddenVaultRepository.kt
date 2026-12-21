package com.drdisagree.teledrive.presentation.hidden

import com.drdisagree.teledrive.presentation.common.trf

import com.drdisagree.teledrive.presentation.common.tr

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import com.drdisagree.teledrive.core.common.AppResult
import com.drdisagree.teledrive.core.crypto.CryptoKeys
import com.drdisagree.teledrive.core.crypto.HiddenEntryRecord
import com.drdisagree.teledrive.core.crypto.HiddenHeaderRecord
import com.drdisagree.teledrive.core.crypto.HiddenKeyPayload
import com.drdisagree.teledrive.core.crypto.HiddenMergeResult
import com.drdisagree.teledrive.core.crypto.HiddenOrphanRecord
import com.drdisagree.teledrive.core.crypto.HiddenTombstoneRecord
import com.drdisagree.teledrive.core.crypto.HiddenVaultCrypto
import com.drdisagree.teledrive.core.crypto.HiddenVaultDoc
import com.drdisagree.teledrive.core.crypto.KeyBackupCodec
import com.drdisagree.teledrive.core.crypto.StreamCrypto
import com.drdisagree.teledrive.core.crypto.WrappedKeyRepository
import com.drdisagree.teledrive.core.crypto.mergeHiddenDocs
import com.drdisagree.teledrive.core.files.AppStoragePaths
import com.drdisagree.teledrive.core.telegram.RemoteDocument
import com.drdisagree.teledrive.core.telegram.TelegramAuthState
import com.drdisagree.teledrive.core.telegram.TelegramClient
import com.drdisagree.teledrive.core.telegram.TelegramDownloadEvent
import com.drdisagree.teledrive.core.telegram.TelegramUploadEvent
import com.drdisagree.teledrive.domain.model.DriveFile
import com.drdisagree.teledrive.domain.model.FileCategory
import com.drdisagree.teledrive.domain.model.FileQuerySpec
import com.drdisagree.teledrive.domain.model.TransferState
import com.drdisagree.teledrive.domain.repository.FileRepository
import com.drdisagree.teledrive.domain.repository.SettingsRepository
import com.drdisagree.teledrive.domain.repository.TransferRepository
import com.drdisagree.teledrive.domain.repository.TrashRepository
import com.drdisagree.teledrive.presentation.applock.AuthBoundAliases
import com.drdisagree.teledrive.presentation.applock.AuthBoundKeyStore
import com.drdisagree.teledrive.presentation.applock.GochaoLock
import java.io.File
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.UUID
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import com.drdisagree.teledrive.presentation.platform.PhoneFile
import com.drdisagree.teledrive.presentation.pro.ProFeature
import com.drdisagree.teledrive.presentation.pro.ProRepository
import com.drdisagree.teledrive.presentation.pro.ShareLinks
import com.drdisagree.teledrive.presentation.platform.effectiveMimeType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

/**
 * Hidden files encrypted vault.
 *
 * A hidden file is NOT a flagged plain file. Hide encrypts it with a fresh
 * per-file key, wraps that key to the vault PUBLIC key, uploads ciphertext
 * as a generic locked document (same caption/filename for every vault
 * document, no name, no thumbnail), seals the entry metadata to the public
 * key as its own append-only document, read-back verifies ciphertext
 * (download + AEAD decrypt + SHA-256) and the entry document, and only
 * then deletes the plain original. Any failure keeps the original
 * untouched; orphan ciphertext is queued for cleanup.
 *
 * Append-only entry/tombstone documents mean two phones can hide/unhide
 * at the same time without overwriting each other (merge = union,
 * tombstone wins, deterministic duplicate handling). If a vault document
 * exists but cannot be downloaded/decrypted, loading is a hard error and
 * nothing is written or deleted — it is never treated as an empty vault.
 *
 * The vault PRIVATE key is wrapped in the cloud only by the high-entropy
 * recovery code (never the 6-digit PIN), and on this phone by the Hidden
 * PIN (PBKDF2 KEK + Keystore outer wrap) and optionally by an auth-bound
 * Keystore key behind STRONG biometric. A new phone needs the recovery
 * code; the PIN alone is not enough. The recovery code is shown on screen
 * for the user to save and is never auto-sent or stored in plain text.
 *
 * Claim limits, stated in the UI too: Telegram shows generic locked files
 * (count/size/time visible, name/preview not). On the phone, the PIN /
 * biometric gate plus auth-bound unwrap protect the vault in the app; a
 * rooted phone or forensic extraction is outside what any app PIN can
 * promise.
 */
class HiddenVaultRepository(
    private val dataStore: DataStore<Preferences>,
    private val telegramClient: TelegramClient,
    private val fileRepository: FileRepository,
    private val trashRepository: TrashRepository,
    private val transferRepository: TransferRepository,
    private val settingsRepository: SettingsRepository,
    private val wrappedKeyRepository: WrappedKeyRepository,
    private val streamCrypto: StreamCrypto,
    private val keyBackupCodec: KeyBackupCodec,
    private val storagePaths: AppStoragePaths,
    private val gochaoLock: GochaoLock,
    private val shareLinks: ShareLinks,
    private val proRepository: ProRepository
) {
    data class Entry(
        val record: HiddenEntryRecord,
        val docMessageId: Long
    ) {
        val id: String get() = record.id
        val name: String get() = record.name
        val sizeBytes: Long get() = record.sizeBytes
        val createdAt: Long get() = record.createdAt
        val fileCategory: FileCategory
            get() = runCatching { FileCategory.valueOf(record.category) }
                .getOrDefault(FileCategory.OTHER)
    }

    sealed interface Status {
        data object NotConnected : Status
        // cloudVaultExists: true = a vault key document exists in this
        // account's Telegram storage, false = a complete scan proved
        // there is none, null = not known yet (never guess false: that
        // showed Create PIN to users who already had a vault).
        data class NeedsSetup(val userId: Long, val cloudVaultExists: Boolean?) : Status
        data class Ready(val userId: Long) : Status
        data class Blocked(val userId: Long, val message: String) : Status
    }

    data class OpResult(
        val name: String,
        val ok: Boolean,
        val message: String? = null,
        /** Unhide: cloud file id it came back as (for Unhide & Share). */
        val restoredFileId: String? = null,
        /** Unhide: phone path it came back to (phone-origin entries). */
        val restoredPath: String? = null
    )

    /** Setup/regenerate material shown to the user BEFORE anything commits. */
    class PendingSetup internal constructor(
        val code: String,
        internal val payload: HiddenKeyPayload,
        internal val pin: String,
        internal val replaceExistingKeyDocs: Boolean
    )

    private val mutex = Mutex()
    private val random = SecureRandom()
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val vaultCrypto = HiddenVaultCrypto(streamCrypto)

    // Session: private key in memory only, cleared on lock/background.
    @Volatile private var sessionUserId: Long? = null
    @Volatile private var sessionPayload: HiddenKeyPayload? = null

    // Temp-wipe race guard: never wipe temp files of a running operation.
    @Volatile private var activeOps = 0
    @Volatile private var wipePending = false

    val legacyHiddenFiles: Flow<List<DriveFile>> =
        fileRepository.observeFiles(FileQuerySpec(hiddenOnly = true, showHidden = true))

    val isUnlocked: Boolean get() = sessionPayload != null

    // Decrypted image thumbs, memory only, cleared on lock: without this
    // every grid scroll re-downloaded and re-decrypted each photo.
    private val thumbCache = object : LinkedHashMap<String, ByteArray>(64, 0.75f, true) {
        override fun removeEldestEntry(
            eldest: MutableMap.MutableEntry<String, ByteArray>
        ): Boolean = size > 60
    }

    // Decrypted entry list, memory only, cleared on lock. The vault grid
    // opens from this at once — no "Loading your vault…" after unlock.
    @Volatile private var entriesCache: List<Entry>? = null
    @Volatile private var entriesCacheUserId: Long? = null
    val cachedEntries: List<Entry>?
        get() = entriesCache?.takeIf { entriesCacheUserId == sessionUserId }

    private val warmScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun lock() {
        sessionPayload = null
        sessionUserId = null
        entriesCache = null
        entriesCacheUserId = null
        synchronized(thumbCache) { thumbCache.clear() }
        wipeTemp()
        // Plain unhide staging must not outlive the unlocked session.
        // Skipped while an operation runs (its staging file is in use);
        // that operation's own cleanup/purge handles it.
        if (activeOps == 0) {
            warmScope.launch { runCatching { purgeStaleUnhideCopies() } }
        }
    }

    // ---------------------------------------------------------------- status

    /** Last known status, so Hidden opens instantly with no loading. */
    @Volatile var cachedStatus: Status? = null
        private set
    @Volatile private var cachedCloudVault: Boolean? = null
    @Volatile private var cachedCloudVaultUserId: Long? = null

    init {
        // Account switch: the previous account's status/session must
        // never seed the next account's Hidden screen (wrong PIN pane
        // flash). Same signed-out set ProRepository clears on; a
        // transient Initializing/reconnect does not lock the vault.
        warmScope.launch {
            telegramClient.authState.collect { state ->
                when (state) {
                    is TelegramAuthState.WaitingForPhoneNumber,
                    is TelegramAuthState.WaitingForCode,
                    is TelegramAuthState.WaitingForQrScan,
                    is TelegramAuthState.WaitingForEmailAddress,
                    is TelegramAuthState.WaitingForEmailCode,
                    is TelegramAuthState.WaitingForPassword,
                    is TelegramAuthState.RegistrationRequired,
                    is TelegramAuthState.LoggingOut,
                    is TelegramAuthState.Closed -> {
                        cachedStatus = null
                        cachedCloudVault = null
                        cachedCloudVaultUserId = null
                        lock()
                    }
                    else -> Unit
                }
            }
        }
    }

    /**
     * Remember (on disk, per Telegram account) whether a cloud vault
     * exists, so logout/login and process death keep the answer: a
     * returning user goes straight to Enter PIN / restore, never to
     * Create PIN. Only a complete scan may store false.
     */
    private suspend fun setCloudVaultKnown(userId: Long, exists: Boolean) {
        cachedCloudVault = exists
        cachedCloudVaultUserId = userId
        dataStore.edit { it[cloudVaultKey(userId)] = exists }
    }

    /** Background refresh of the cloud-vault flag (network). */
    suspend fun refreshCloudVault(): Status {
        val userId = runCatching { telegramClient.getCurrentUser().id }.getOrNull()
        if (userId != null) {
            val scan = runCatching { scanVaultDocs() }.getOrNull()
            if (scan != null) {
                val exists = scan.docs.any { it.kind == DocKind.KEY }
                // A truncated scan that found no key proves nothing:
                // keep the last known answer instead of inventing false.
                if (exists || (!scan.truncated && !scan.incomplete)) {
                    setCloudVaultKnown(userId, exists)
                }
                if (exists) restoreVaultInfoFromHeader(userId, scan)
            }
        }
        return status()
    }

    /**
     * One-time setup only: after relogin the vault's public info is
     * restored automatically from the HEADER document in Telegram, so
     * no setup is ever repeated. The private key is never in Telegram
     * in plain form — it stays wrapped by the PIN on this phone (and
     * by the recovery code / server escrow for a new phone), so after
     * a normal logout/login only the PIN is asked. A locally stored
     * public key is never overwritten by a different one here.
     */
    private suspend fun restoreVaultInfoFromHeader(userId: Long, scan: ScanResult) {
        val prefs = dataStore.data.first()
        if (prefs[publicKeyKey(userId)] != null) return
        // Only auto-restore into an empty local vault; a half-set-up
        // local vault goes through the Blocked/restore path instead.
        if (gochaoLock.hiddenHasPin(userId).first() ||
            prefs[privPinKey(userId)] != null
        ) return
        val headerDoc = scan.docs.firstOrNull { it.kind == DocKind.HEADER } ?: return
        val bytes = headerDoc.bytes ?: downloadBytes(headerDoc.remote) ?: return
        val body = envelopeBody(bytes, DocKind.HEADER) ?: return
        val header = runCatching {
            json.decodeFromString(
                HiddenHeaderRecord.serializer(), String(body, Charsets.UTF_8)
            )
        }.getOrNull() ?: return
        if (header.publicKey.isBlank()) return
        dataStore.edit { it[publicKeyKey(userId)] = header.publicKey }
    }

    suspend fun status(): Status {
        if (telegramClient.authState.value != TelegramAuthState.Ready) {
            return Status.NotConnected.also { cachedStatus = it }
        }
        val userId = runCatching { telegramClient.getCurrentUser().id }.getOrNull()
            ?: return (cachedStatus?.takeIf {
                it is Status.Ready || it is Status.Blocked
            } ?: Status.NotConnected.also { cachedStatus = it })
        val prefs = dataStore.data.first()
        val hasPin = gochaoLock.hiddenHasPin(userId).first()
        val hasPublic = prefs[publicKeyKey(userId)] != null
        val hasPrivateWrap = prefs[privPinKey(userId)] != null
        if (hasPin && hasPublic && hasPrivateWrap) {
            return Status.Ready(userId).also { cachedStatus = it }
        }
        if (hasPin || hasPrivateWrap) {
            return Status.Blocked(
                userId,
                tr("Hidden files setup on this phone is incomplete for this Telegram account. Restore with your Hidden recovery code to finish it safely.")
            ).also { cachedStatus = it }
        }
        // Local only: the cloud-vault network check must never block the
        // first screen (it made Hidden show a loading spinner). The
        // flag comes from disk (survives logout/login); when it was
        // never recorded it stays null = unknown, and the screen shows
        // a checking state instead of Create PIN until the background
        // scan in refreshCloudVault() answers.
        // A stored public key only exists after setup / restore /
        // header restore, so it proves a cloud vault even when the
        // persisted flag is a stale false from before creation
        // (that stale false showed Create PIN after logout/login).
        val cloudKnown = if (hasPublic) {
            true
        } else {
            prefs[cloudVaultKey(userId)]
                ?: cachedCloudVault?.takeIf { cachedCloudVaultUserId == userId }
        }
        return Status.NeedsSetup(userId, cloudKnown)
            .also { cachedStatus = it }
    }

    private suspend fun requireUserId(): Long {
        check(telegramClient.authState.value == TelegramAuthState.Ready) {
            tr("Connect Telegram first, then use Hidden files.")
        }
        return telegramClient.getCurrentUser().id
    }

    // ------------------------------------------------- setup / restore / keys
    // B3: the recovery code is generated and shown first; nothing is
    // uploaded and no PIN is set until the user confirms "I saved it".
    // Killing the app before confirmation leaves no half-made vault, and
    // killing it after confirmation still leaves the code with the user,
    // so restore can always finish the job. No brick state.

    suspend fun prepareSetup(pin: String): Result<PendingSetup> = runCatching {
        val userId = requireUserId()
        check(gochaoLock.hiddenHasPin(userId).first().not()) {
            tr("Hidden files are already set up on this phone.")
        }
        val scan = scanVaultDocs()
        check(!scan.truncated && !scan.incomplete) {
            tr("Couldn't check your Telegram storage completely. Nothing was created. Try again on a better connection.")
        }
        if (scan.docs.any { it.kind == DocKind.KEY }) {
            setCloudVaultKnown(userId, true)
        }
        check(scan.docs.none { it.kind == DocKind.KEY }) {
            tr("A Hidden vault already exists for this Telegram account. Restore it with its recovery code.")
        }
        // Reuse the keypair generated during recovery setup (escrowed
        // server-side) so the escrow always matches this vault.
        val payload = pendingRecoveryPayload(userId) ?: run {
            val pair = vaultCrypto.generateKeyPair()
            HiddenKeyPayload(
                privateKey = HiddenVaultCrypto.b64(pair.privatePkcs8),
                publicKey = HiddenVaultCrypto.b64(pair.publicX509),
                vaultId = UUID.randomUUID().toString()
            )
        }
        PendingSetup(gochaoLock.newRecoveryCode(), payload, pin, replaceExistingKeyDocs = false)
    }

    /** Commits a prepared setup after the user confirmed saving the code. */
    suspend fun commitSetup(pending: PendingSetup): Result<Unit> = mutex.withLock {
        runCatching {
            val userId = requireUserId()
            check(pending.pin.length == 6) { tr("Hidden PIN must be 6 digits") }
            if (!pending.replaceExistingKeyDocs) {
                val scan = scanVaultDocs()
                check(!scan.truncated && !scan.incomplete) {
                    tr("Couldn't check your Telegram storage completely. Nothing was created.")
                }
                if (scan.docs.any { it.kind == DocKind.KEY }) {
                    setCloudVaultKnown(userId, true)
                }
                check(scan.docs.none { it.kind == DocKind.KEY }) {
                    tr("A Hidden vault already exists for this Telegram account. Restore it with its recovery code.")
                }
            }
            uploadKeyDoc(pending.payload, pending.code)
            if (pending.replaceExistingKeyDocs) {
                // Regenerate: old key docs go only after the new one verified.
                deleteOtherKeyDocs(keepNewest = true)
            } else {
                uploadHeaderDoc(pending.payload)
            }
            storeLocalKey(userId, pending.payload, pending.pin)
            gochaoLock.setHiddenPin(userId, pending.pin)
            // Record existence now: the flag was false from the
            // recovery preflight, and leaving it false showed
            // Create PIN to this same user after logout/login.
            setCloudVaultKnown(userId, true)
            clearPendingRecoveryPayload(userId)
            startSession(userId, pending.payload)
            Unit
        }
    }

    /**
     * Payload to escrow during Gmail+Telegram+Authenticator recovery setup.
     * Unlocked session wins. A set-up-but-locked vault fails (escrowing a
     * different key would brick recovery). No vault yet: generate the
     * keypair now, keep it device-wrapped as pending, and [prepareSetup]
     * reuses it, so escrow and vault always match. A cloud vault that was
     * never restored on this phone also fails: restore first.
     */
    suspend fun payloadForRecoveryEscrow(): Result<HiddenKeyPayload> = runCatching {
        val userId = requireUserId()
        sessionPayload?.takeIf { sessionUserId == userId }?.let { return@runCatching it }
        val prefs = dataStore.data.first()
        val hasLocalVault = gochaoLock.hiddenHasPin(userId).first() ||
            prefs[publicKeyKey(userId)] != null || prefs[privPinKey(userId)] != null
        check(!hasLocalVault) {
            tr("Unlock Hidden files first, then finish recovery setup.")
        }
        val scan = scanVaultDocs()
        check(!scan.truncated && !scan.incomplete) {
            tr("Couldn't check your Telegram storage completely. Try again on a better connection.")
        }
        // Even a pending payload must not escrow over an existing cloud
        // vault: the escrow would not match that vault's key.
        if (scan.docs.any { it.kind == DocKind.KEY }) {
            setCloudVaultKnown(userId, true)
        }
        check(scan.docs.none { it.kind == DocKind.KEY }) {
            tr("Hidden files already exist for this Telegram account. Restore them first, then set up recovery.")
        }
        pendingRecoveryPayload(userId)?.let { return@runCatching it }
        val pair = vaultCrypto.generateKeyPair()
        val payload = HiddenKeyPayload(
            privateKey = HiddenVaultCrypto.b64(pair.privatePkcs8),
            publicKey = HiddenVaultCrypto.b64(pair.publicX509),
            vaultId = UUID.randomUUID().toString()
        )
        val outerKey = withContext(Dispatchers.IO) {
            wrappedKeyRepository.getOrCreate("hidden_vault_wrap_$userId")
        }
        val plain = json.encodeToString(HiddenKeyPayload.serializer(), payload)
            .toByteArray(Charsets.UTF_8)
        val wrapped = streamCrypto.encryptBytes(outerKey, plain)
        dataStore.edit { it[pendingPayloadKey(userId)] = HiddenVaultCrypto.b64(wrapped) }
        payload
    }

    /** Result of the recovery-setup preflight; see HttpRecoveryBackend. */
    sealed interface RecoveryPreflight {
        data object Ready : RecoveryPreflight
        data class OldVault(val fileCount: Int) : RecoveryPreflight
        data class Locked(val message: String) : RecoveryPreflight
        data class Failed(val message: String) : RecoveryPreflight
    }

    /**
     * Checked before recovery setup sends any code. Ready also prepares
     * (and device-wraps) the pending payload, so the final escrow step
     * cannot fail on vault state. OldVault = trapped: a cloud vault key
     * exists but this phone has no local vault, so its key cannot be
     * escrowed until it is restored or explicitly reset.
     */
    suspend fun recoveryPreflight(): RecoveryPreflight {
        val userId = runCatching { requireUserId() }.getOrElse {
            return RecoveryPreflight.Failed(
                it.message ?: tr("Connect Telegram first, then use Hidden files.")
            )
        }
        if (sessionPayload != null && sessionUserId == userId) {
            return RecoveryPreflight.Ready
        }
        val prefs = dataStore.data.first()
        val hasLocalVault = gochaoLock.hiddenHasPin(userId).first() ||
            prefs[publicKeyKey(userId)] != null || prefs[privPinKey(userId)] != null
        if (hasLocalVault) {
            return RecoveryPreflight.Locked(
                tr("Unlock Hidden files first, then finish recovery setup.")
            )
        }
        val scan = runCatching { scanVaultDocs() }.getOrElse {
            return RecoveryPreflight.Failed(
                tr("Couldn't check your Telegram storage completely. Try again on a better connection.")
            )
        }
        if (scan.truncated || scan.incomplete) {
            return RecoveryPreflight.Failed(
                tr("Couldn't check your Telegram storage completely. Try again on a better connection.")
            )
        }
        if (scan.docs.any { it.kind == DocKind.KEY }) {
            setCloudVaultKnown(userId, true)
            val files = scan.docs.count {
                it.kind == DocKind.ENTRY || it.kind == DocKind.CIPHERTEXT
            }
            return RecoveryPreflight.OldVault(files)
        }
        setCloudVaultKnown(userId, false)
        // Prepare the pending payload now so completeSetup cannot fail.
        return payloadForRecoveryEscrow().fold(
            onSuccess = { RecoveryPreflight.Ready },
            onFailure = {
                RecoveryPreflight.Failed(
                    it.message ?: tr("Couldn't check your Telegram storage completely. Try again on a better connection.")
                )
            }
        )
    }

    /**
     * Explicit reset of an old, unrestored Hidden vault (user confirmed
     * the data-loss warning). Deletes every vault document in Telegram —
     * entries/ciphertext/header first, the key document LAST, so a
     * failure midway leaves the vault still detectable and the reset
     * safely retryable — then clears this phone's local vault state.
     * Hidden files in the old vault are lost forever. Never silent.
     */
    suspend fun resetOldVault(): Result<Unit> = mutex.withLock {
        runCatching {
            val userId = requireUserId()
            check(sessionPayload == null || sessionUserId != userId) {
                tr("Hidden files are open on this phone. Lock them first.")
            }
            val scan = scanVaultDocs()
            check(!scan.truncated && !scan.incomplete) {
                tr("Couldn't check your Telegram storage completely. Nothing was deleted. Try again on a better connection.")
            }
            val ordered = scan.docs.sortedBy { if (it.kind == DocKind.KEY) 1 else 0 }
            for (doc in ordered) {
                deleteDoc(doc.remote.messageId)
            }
            // Prove the key document is really gone before clearing local
            // state; otherwise a fresh setup would trap again.
            val after = scanVaultDocs()
            check(after.docs.none { it.kind == DocKind.KEY }) {
                tr("The old Hidden vault could not be fully deleted. Nothing was set up. Try the reset again.")
            }
            lock()
            clearPendingRecoveryPayload(userId)
            dataStore.edit {
                it.remove(publicKeyKey(userId))
                it.remove(privPinKey(userId))
                it.remove(privBioKey(userId))
                it.remove(tombstonedKey(userId))
                it.remove(pendingOrphanKey(userId))
                it.remove(pendingPlainDeleteKey(userId))
            }
            runCatching { clearBiometric(userId) }
            gochaoLock.clearHiddenPin(userId)
            setCloudVaultKnown(userId, false)
            cachedStatus = Status.NeedsSetup(userId, cloudVaultExists = false)
            Unit
        }
    }

    private suspend fun pendingRecoveryPayload(userId: Long): HiddenKeyPayload? {
        val stored = dataStore.data.first()[pendingPayloadKey(userId)] ?: return null
        val wrapped = runCatching { HiddenVaultCrypto.unb64(stored) }.getOrNull() ?: return null
        val outerKey = withContext(Dispatchers.IO) {
            runCatching { wrappedKeyRepository.get("hidden_vault_wrap_$userId") }.getOrNull()
        } ?: return null
        val plain = runCatching { streamCrypto.decryptBytes(outerKey, wrapped) }.getOrNull()
            ?: return null
        return runCatching {
            json.decodeFromString(HiddenKeyPayload.serializer(), String(plain, Charsets.UTF_8))
        }.getOrNull()
    }

    private suspend fun clearPendingRecoveryPayload(userId: Long) {
        dataStore.edit { it.remove(pendingPayloadKey(userId)) }
    }

    /**
     * Install a payload released by the recovery server (after Gmail +
     * Telegram + Authenticator + 24-hour wait) under a new 6-digit PIN.
     */
    suspend fun installRecoveredPayload(payload: HiddenKeyPayload, pin: String): Result<Unit> =
        mutex.withLock {
            runCatching {
                val userId = requireUserId()
                check(pin.length == 6 && pin.all(Char::isDigit)) {
                    tr("Hidden PIN must be 6 digits")
                }
                // Verify BEFORE anything is overwritten: a wrong
                // recovered key must never replace the correct key
                // already on this phone / in this vault.
                verifyRecoveredPayload(userId, payload)
                storeLocalKey(userId, payload, pin)
                gochaoLock.setHiddenPin(userId, pin)
                setCloudVaultKnown(userId, true)
                clearPendingRecoveryPayload(userId)
                startSession(userId, payload)
                Unit
            }
        }

    /**
     * Proof that [payload] really belongs to this account's vault,
     * checked before it replaces anything local:
     * - the keypair must be self-consistent (seal to public, open
     *   with private);
     * - a public key already stored on this phone, or an unlocked
     *   session, must match it — unless strong cloud proof below
     *   shows the local key is the stale one;
     * - cloud proof when present: a HEADER document's public key
     *   must match, and sealed entry/tombstone documents must open
     *   with the private key (at least one, when readable ones
     *   exist).
     * No positive proof either way (brand-new empty vault, scan
     * unreachable) does not block: the recovery release itself was
     * already authenticated (Gmail + Telegram + Authenticator +
     * 24-hour wait), and on a phone with no local key there is no
     * correct key to lose. A positive mismatch always blocks.
     */
    private suspend fun verifyRecoveredPayload(userId: Long, payload: HiddenKeyPayload) {
        val mismatch = tr(
            "The recovered key doesn't match this Hidden vault, so nothing was changed. Your Hidden files stay as they were."
        )
        val privateKey = runCatching {
            HiddenVaultCrypto.unb64(payload.privateKey)
        }.getOrNull() ?: error(mismatch)
        val publicKey = runCatching {
            HiddenVaultCrypto.unb64(payload.publicKey)
        }.getOrNull() ?: error(mismatch)
        val probe = ByteArray(32).also(random::nextBytes)
        val opened = runCatching {
            vaultCrypto.openWithPrivate(
                privateKey, "recovery-verify",
                vaultCrypto.sealToPublic(publicKey, "recovery-verify", probe)
            )
        }.getOrNull()
        check(opened != null && MessageDigest.isEqual(opened, probe)) { mismatch }

        val prefs = dataStore.data.first()
        val localMismatch =
            prefs[publicKeyKey(userId)]?.let { it != payload.publicKey } == true ||
                sessionPayload?.takeIf { sessionUserId == userId }
                    ?.let { it.publicKey != payload.publicKey } == true

        val scan = runCatching { scanVaultDocs() }.getOrNull()
        if (scan == null) {
            // No cloud proof available: a different local key is
            // never overwritten on trust alone.
            check(!localMismatch) { mismatch }
            return
        }
        var sawHeader = false
        var headerMatches = false
        var readableSealed = 0
        var sealedOpens = false
        for (doc in scan.docs) {
            when (doc.kind) {
                DocKind.HEADER -> {
                    val bytes = doc.bytes ?: downloadBytes(doc.remote)
                    val body = bytes?.let { envelopeBody(it, DocKind.HEADER) }
                    val header = body?.let {
                        runCatching {
                            json.decodeFromString(
                                HiddenHeaderRecord.serializer(),
                                String(it, Charsets.UTF_8)
                            )
                        }.getOrNull()
                    } ?: continue
                    sawHeader = true
                    if (header.publicKey == payload.publicKey) {
                        headerMatches = true
                    }
                }
                DocKind.ENTRY, DocKind.TOMBSTONE -> {
                    if (sealedOpens) continue
                    val bytes = doc.bytes ?: continue
                    val body = envelopeBody(bytes, doc.kind) ?: continue
                    readableSealed++
                    if (vaultCrypto.openWithPrivate(
                            privateKey, infoFor(doc.kind), body
                        ) != null
                    ) {
                        sealedOpens = true
                    }
                }
                else -> Unit
            }
        }
        if (sawHeader) check(headerMatches) { mismatch }
        if (readableSealed > 0) check(sealedOpens) { mismatch }
        // Strong cloud proof (header matches, sealed docs open)
        // means this IS the vault key, even if this phone still
        // holds a stale key from a reset vault. Without that proof,
        // a different local key blocks the install.
        val cloudProof = sawHeader && headerMatches &&
            (readableSealed == 0 || sealedOpens)
        if (!cloudProof) check(!localMismatch) { mismatch }
    }

    /**
     * Install the Encrypt content key released by recovery, without
     * ever overwriting a working local key with a wrong/stale one:
     * - no local key, or the same key: install;
     * - a different local key: the recovered key replaces it only
     *   when it provably opens encrypted file manifests in the
     *   cloud AND the local key opens none of them. In every other
     *   case (local key works, both work, no proof) the local key
     *   stays, so files readable now stay readable.
     */
    suspend fun installRecoveredContentKey(recovered: ByteArray) {
        if (recovered.size !in intArrayOf(16, 24, 32)) return
        val existing = withContext(Dispatchers.IO) {
            runCatching { wrappedKeyRepository.get(CryptoKeys.CONTENT) }.getOrNull()
        }
        if (existing != null && MessageDigest.isEqual(existing, recovered)) return
        if (existing == null) {
            withContext(Dispatchers.IO) {
                wrappedKeyRepository.store(CryptoKeys.CONTENT, recovered)
            }
            return
        }
        val captions = runCatching {
            val chatId = storageChatId()
            val found = mutableListOf<String>()
            var fromMessageId = 0L
            var pages = 0
            while (pages < 20 && found.size < 40) {
                pages++
                val page = telegramClient.fetchDocuments(
                    chatId, fromMessageId, PAGE_SIZE
                )
                found += page.documents.map { it.caption }
                    .filter { it.startsWith(ENCRYPTED_MANIFEST_PREFIX) }
                if (page.nextFromMessageId == 0L) break
                fromMessageId = page.nextFromMessageId
            }
            found
        }.getOrDefault(emptyList())
        fun opens(key: ByteArray): Boolean = captions.any { caption ->
            runCatching {
                val blob = HiddenVaultCrypto.unb64(
                    caption.removePrefix(ENCRYPTED_MANIFEST_PREFIX)
                )
                streamCrypto.decryptBytes(key, blob)
            }.isSuccess
        }
        if (opens(recovered) && !opens(existing)) {
            withContext(Dispatchers.IO) {
                wrappedKeyRepository.store(CryptoKeys.CONTENT, recovered)
            }
        }
    }

    /** New phone: recovery code opens the sealed vault key; then set a PIN. */
    suspend fun restore(code: String, pin: String): Result<Unit> = mutex.withLock {
        runCatching {
            val userId = requireUserId()
            val normalized = normalizeCode(code)
            val scan = scanVaultDocs()
            val keyDocs = scan.docs.filter { it.kind == DocKind.KEY }
            check(keyDocs.isNotEmpty()) {
                if (scan.truncated || scan.incomplete) {
                    tr("Couldn't check your Telegram storage completely. Try again.")
                } else {
                    tr("No Hidden vault was found for this Telegram account.")
                }
            }
            var payload: HiddenKeyPayload? = null
            var sawDownloadFailure = false
            for (doc in keyDocs) {
                val blob = downloadBytes(doc.remote)
                if (blob == null) {
                    sawDownloadFailure = true
                    continue
                }
                val body = envelopeBody(blob, DocKind.KEY) ?: continue
                val opened = withContext(Dispatchers.Default) {
                    keyBackupCodec.decode(body, normalized.toCharArray())
                } ?: continue
                payload = runCatching {
                    json.decodeFromString(HiddenKeyPayload.serializer(), String(opened, Charsets.UTF_8))
                }.getOrNull()
                if (payload != null) break
            }
            val key = payload ?: error(
                if (sawDownloadFailure) {
                    tr("Couldn't download the vault key backup from Telegram. Check your connection and try again.")
                } else {
                    tr("That recovery code doesn't match this vault.")
                }
            )
            // Same guard as server recovery: never overwrite a
            // correct local key with a mismatched one.
            verifyRecoveredPayload(userId, key)
            storeLocalKey(userId, key, pin)
            gochaoLock.setHiddenPin(userId, pin)
            setCloudVaultKnown(userId, true)
            startSession(userId, key)
            Unit
        }
    }

    /**
     * New recovery code: shown + confirmed first, new key doc uploaded and
     * verified, only then are old key docs deleted. The old code keeps
     * working until the new one is proven saved.
     */
    suspend fun prepareRegenerate(): Result<PendingSetup> = runCatching {
        val payload = requireSession()
        PendingSetup(gochaoLock.newRecoveryCode(), payload, pin = "", replaceExistingKeyDocs = true)
    }

    suspend fun commitRegenerate(pending: PendingSetup): Result<Unit> = mutex.withLock {
        runCatching {
            requireSession()
            val newDoc = uploadKeyDoc(pending.payload, pending.code)
            findVaultDocs()
                .filter { it.kind == DocKind.KEY && it.remote.messageId != newDoc.messageId }
                .forEach { runCatching { deleteDoc(it.remote.messageId) } }
            Unit
        }
    }

    /** Change PIN: rewrap the private key; needs the unlocked session. */
    suspend fun changePin(userId: Long, newPin: String): Result<Unit> = mutex.withLock {
        runCatching {
            val payload = requireSession()
            check(sessionUserId == userId) { tr("Different Telegram account.") }
            storeLocalKey(userId, payload, newPin)
            gochaoLock.setHiddenPin(userId, newPin)
            Unit
        }
    }

    // ------------------------------------------------------------ unlock

    /**
     * PIN unlock: GochaoLock verifies with escalating lockout first, then
     * the PIN-derived KEK unwraps the private key. A wrong PIN can never
     * produce a session.
     */
    suspend fun unlockWithPin(userId: Long, pin: String): GochaoLock.Check {
        val check = gochaoLock.verifyHiddenPin(userId, pin)
        if (check !is GochaoLock.Check.Ok) return check
        val payload = unwrapWithPin(userId, pin)
            ?: return GochaoLock.Check.Wrong(0)
        startSession(userId, payload)
        return GochaoLock.Check.Ok
    }

    /** Wrapped private-key blob for biometric CryptoObject decrypt, if any. */
    suspend fun biometricWrapped(userId: Long): ByteArray? {
        val stored = dataStore.data.first()[privBioKey(userId)] ?: return null
        return runCatching { HiddenVaultCrypto.unb64(stored) }.getOrNull()
    }

    /** Called with the authenticated cipher after a STRONG biometric prompt. */
    suspend fun unlockWithBiometricCipher(
        userId: Long,
        cipher: javax.crypto.Cipher
    ): Boolean {
        val wrapped = biometricWrapped(userId) ?: return false
        val plain = runCatching {
            cipher.doFinal(wrapped, IV_LENGTH, wrapped.size - IV_LENGTH)
        }.getOrNull() ?: return false
        val payload = runCatching {
            json.decodeFromString(HiddenKeyPayload.serializer(), String(plain, Charsets.UTF_8))
        }.getOrNull() ?: return false
        startSession(userId, payload)
        return true
    }

    /**
     * Encrypt cipher for binding biometric unlock to the session key.
     * The caller runs it through a STRONG biometric prompt, then calls
     * [storeBiometricWrap] with the authenticated cipher.
     */
    fun biometricBindCipher(userId: Long): javax.crypto.Cipher? =
        AuthBoundKeyStore.encryptCipher(AuthBoundAliases.hidden(userId))

    suspend fun storeBiometricWrap(userId: Long, cipher: javax.crypto.Cipher): Boolean {
        val payload = sessionPayload ?: return false
        if (sessionUserId != userId) return false
        val plain = json.encodeToString(HiddenKeyPayload.serializer(), payload)
            .toByteArray(Charsets.UTF_8)
        val wrapped = runCatching {
            AuthBoundKeyStore.ivOf(cipher) + cipher.doFinal(plain)
        }.getOrNull() ?: return false
        dataStore.edit { it[privBioKey(userId)] = HiddenVaultCrypto.b64(wrapped) }
        gochaoLock.setHiddenBiometric(userId, true)
        return true
    }

    /** Biometric copy dead (new enrollment) or switched off: remove it. */
    suspend fun clearBiometric(userId: Long) {
        AuthBoundKeyStore.delete(AuthBoundAliases.hidden(userId))
        dataStore.edit { it.remove(privBioKey(userId)) }
        gochaoLock.setHiddenBiometric(userId, false)
    }

    private fun startSession(userId: Long, payload: HiddenKeyPayload) {
        sessionUserId = userId
        sessionPayload = payload
        // Warm the entry list the moment the vault unlocks (PIN or
        // fingerprint), so the grid is already there when it shows.
        warmScope.launch { runCatching { entries() } }
    }

    private fun requireSession(): HiddenKeyPayload =
        sessionPayload ?: error(tr("Unlock Hidden files first."))

    private suspend fun storeLocalKey(userId: Long, payload: HiddenKeyPayload, pin: String) {
        val plain = json.encodeToString(HiddenKeyPayload.serializer(), payload)
            .toByteArray(Charsets.UTF_8)
        val salt = ByteArray(16).also(random::nextBytes)
        val kek = withContext(Dispatchers.Default) { derivePinKek(pin, salt) }
        val sealed = streamCrypto.encryptBytes(kek, plain)
        // Outer Keystore-backed wrap: the stored blob alone, off this
        // phone, is useless even for offline PIN guessing.
        val outerKey = withContext(Dispatchers.IO) {
            wrappedKeyRepository.getOrCreate("hidden_vault_wrap_$userId")
        }
        val wrapped = streamCrypto.encryptBytes(outerKey, salt + sealed)
        dataStore.edit {
            it[publicKeyKey(userId)] = payload.publicKey
            it[privPinKey(userId)] = HiddenVaultCrypto.b64(wrapped)
            it[cloudVaultKey(userId)] = true
        }
        cachedCloudVault = true
        cachedCloudVaultUserId = userId
    }

    private suspend fun unwrapWithPin(userId: Long, pin: String): HiddenKeyPayload? {
        val stored = dataStore.data.first()[privPinKey(userId)] ?: return null
        val wrapped = runCatching { HiddenVaultCrypto.unb64(stored) }.getOrNull() ?: return null
        val outerKey = withContext(Dispatchers.IO) {
            runCatching { wrappedKeyRepository.get("hidden_vault_wrap_$userId") }.getOrNull()
        } ?: return null
        val inner = runCatching { streamCrypto.decryptBytes(outerKey, wrapped) }.getOrNull()
            ?: return null
        if (inner.size <= 16) return null
        val salt = inner.copyOfRange(0, 16)
        val sealed = inner.copyOfRange(16, inner.size)
        val kek = withContext(Dispatchers.Default) { derivePinKek(pin, salt) }
        val plain = runCatching { streamCrypto.decryptBytes(kek, sealed) }.getOrNull()
            ?: return null
        return runCatching {
            json.decodeFromString(HiddenKeyPayload.serializer(), String(plain, Charsets.UTF_8))
        }.getOrNull()
    }

    private fun derivePinKek(pin: String, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(pin.toCharArray(), salt, PIN_KDF_ITERATIONS, 256)
        return try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    // ------------------------------------------------------------------ load
    // B2: a vault document that exists but cannot be read is a hard error.
    // It is never treated as "empty vault", and no write/delete follows it.

    private class LoadResult(
        val merge: HiddenMergeResult,
        val entryDocIds: Map<String, Long>,
        val truncated: Boolean
    )

    suspend fun entries(): List<Entry> = mutex.withLock {
        val userId = requireUserId()
        val payload = requireSession()
        check(sessionUserId == userId) { tr("Different Telegram account.") }
        val load = loadVault(userId, payload)
        cleanupAfterLoad(userId, load)
        retryPendingLocked(userId)
        load.merge.entries.map { Entry(it, load.entryDocIds[it.id] ?: 0L) }
            .also { entriesCache = it; entriesCacheUserId = userId }
    }

    private suspend fun loadVault(userId: Long, payload: HiddenKeyPayload): LoadResult {
        val scan = scanVaultDocs()
        val privateKey = HiddenVaultCrypto.unb64(payload.privateKey)
        val docs = mutableListOf<HiddenVaultDoc>()
        var failures = 0
        for (found in scan.docs) {
            when (found.kind) {
                DocKind.ENTRY, DocKind.TOMBSTONE, DocKind.ORPHAN -> {
                    val blob = found.bytes ?: downloadBytes(found.remote)
                    val body = blob?.let { envelopeBody(it, found.kind) }
                    val plain = body?.let {
                        vaultCrypto.openWithPrivate(privateKey, infoFor(found.kind), it)
                    }
                    val doc = plain?.let { decodeDoc(found.kind, found.remote.messageId, it) }
                    if (doc == null) {
                        // Orphan docs are best-effort; entry/tombstone
                        // failures are hard errors (B2).
                        if (found.kind != DocKind.ORPHAN) failures++
                    } else {
                        docs += doc
                    }
                }
                DocKind.KEY, DocKind.HEADER, DocKind.CIPHERTEXT -> Unit
            }
        }
        check(failures == 0) {
            tr("Some Hidden files information couldn't be read from Telegram. Nothing was changed. Check your connection and try again.")
        }
        val locallyTombstoned = dataStore.data.first()[tombstonedKey(userId)].orEmpty()
        val merge = mergeHiddenDocs(docs, locallyTombstoned)
        // Rollback guard (M2): remember every tombstone this phone saw.
        if (merge.tombstonedIds != locallyTombstoned) {
            dataStore.edit { it[tombstonedKey(userId)] = merge.tombstonedIds }
        }
        val entryDocIds = docs.filterIsInstance<HiddenVaultDoc.EntryDoc>()
            .groupBy { it.record.id }
            .mapValues { (_, group) -> group.minOf { it.docMessageId } }
        return LoadResult(merge, entryDocIds, scan.truncated || scan.incomplete)
    }

    private fun decodeDoc(kind: DocKind, docMessageId: Long, plain: ByteArray): HiddenVaultDoc? =
        runCatching {
            val text = String(plain, Charsets.UTF_8)
            when (kind) {
                DocKind.ENTRY -> HiddenVaultDoc.EntryDoc(
                    docMessageId,
                    json.decodeFromString(HiddenEntryRecord.serializer(), text)
                )
                DocKind.TOMBSTONE -> HiddenVaultDoc.TombstoneDoc(
                    docMessageId,
                    json.decodeFromString(HiddenTombstoneRecord.serializer(), text)
                )
                DocKind.ORPHAN -> HiddenVaultDoc.OrphanDoc(
                    docMessageId,
                    json.decodeFromString(HiddenOrphanRecord.serializer(), text)
                )
                else -> null
            }
        }.getOrNull()

    private fun infoFor(kind: DocKind): String = when (kind) {
        DocKind.ENTRY -> "entry"
        DocKind.TOMBSTONE -> "tombstone"
        DocKind.ORPHAN -> "orphan"
        else -> "doc"
    }

    /**
     * Best-effort cleanup after a complete, successful load: duplicate
     * entry copies, tombstoned entry/ciphertext, orphan ciphertext.
     * Never runs on a truncated scan or after a load failure.
     */
    private suspend fun cleanupAfterLoad(userId: Long, load: LoadResult) {
        if (load.truncated) return
        val merge = load.merge
        val liveCipherIds = merge.entries.map { it.messageId }.toSet()
        for (dup in merge.duplicateDocs) {
            if (dup.record.messageId !in liveCipherIds) {
                runCatching { deleteDoc(dup.record.messageId) }
            }
            runCatching { deleteDoc(dup.docMessageId) }
        }
        for (dead in merge.deadEntryDocs) {
            if (dead.record.messageId !in liveCipherIds) {
                runCatching { deleteDoc(dead.record.messageId) }
            }
            runCatching { deleteDoc(dead.docMessageId) }
        }
        for (orphan in merge.orphanDocs) {
            if (orphan.record.messageId in liveCipherIds) continue
            if (runCatching { deleteDoc(orphan.record.messageId) }.isSuccess) {
                runCatching { deleteDoc(orphan.docMessageId) }
            }
        }
        // Local pending orphans from this device.
        val pending = dataStore.data.first()[pendingOrphanKey(userId)].orEmpty()
        for (idText in pending) {
            val id = idText.toLongOrNull() ?: continue
            if (id in liveCipherIds) {
                forgetPendingOrphan(userId, id)
            } else if (runCatching { deleteDoc(id) }.isSuccess) {
                forgetPendingOrphan(userId, id)
            }
        }
    }

    // ------------------------------------------------------------------ hide

    /**
     * True only when Pro is definitively over for this account:
     * subscription on, panel config known, plan verified, not Pro,
     * and Hidden is a panel Pro feature. While the plan is still
     * being checked (or subscription is off) hiding stays allowed —
     * never block a privacy action on an unknown plan. Existing
     * hidden files always open/unhide/decrypt regardless; only
     * hiding NEW files is gated.
     */
    private fun newHideProLocked(): Boolean =
        proRepository.status.value.let { status ->
            status.locked(ProFeature.VAULT) && status.configKnown &&
                status.subscriptionOn && !status.checking && !status.isPro
        }

    /**
     * A public share link must die before its file is hidden: hiding
     * first and failing to revoke would leave the file public while
     * the user believes it is hidden. Revoke failure aborts the hide
     * with the original untouched.
     */
    private suspend fun revokeShareLinksOrFail(keys: List<String>) {
        when (val result = shareLinks.revokeAll(keys)) {
            is ShareLinks.Result.Ok -> Unit
            is ShareLinks.Result.Error -> error(
                trf(
                    "Share link could not be removed, so this file was not hidden. %1\$s",
                    result.message
                )
            )
        }
    }

    suspend fun hide(
        files: List<DriveFile>,
        onProgress: (String) -> Unit = {}
    ): List<OpResult> = mutex.withLock {
        val userId = requireUserId()
        val publicKey = publicKeyFor(userId)
            ?: error(tr("Set up Hidden files first: More → Hidden files."))
        val results = mutableListOf<OpResult>()
        for (file in files) {
            onProgress(file.name)
            val outcome = runCatching {
                revokeShareLinksOrFail(
                    listOf(file.id) +
                        listOfNotNull(file.localPath?.let { "local:" + it })
                )
                hideOne(userId, publicKey, file)
            }
            results += outcome.fold(
                onSuccess = { OpResult(file.name, true) },
                onFailure = {
                    OpResult(
                        file.name, false,
                        it.message ?: tr("Couldn't hide this file. The original is untouched.")
                    )
                }
            )
        }
        results
    }

    /**
     * Hide entry point for Files/Gallery/Preview. Plain flag-hiding no
     * longer exists: without a set-up vault nothing is hidden.
     */
    suspend fun hideByIds(fileIds: List<String>, folderIds: List<String> = emptyList()): String {
        when (val st = status()) {
            is Status.Ready -> Unit
            is Status.NotConnected ->
                return tr("Connect Telegram first, then hide files from More → Hidden files.")
            is Status.NeedsSetup ->
                return tr("Set up Hidden files first: More → Hidden files. Nothing was hidden yet.")
            is Status.Blocked -> return st.message
        }
        if (newHideProLocked()) return tr("Hidden files is a Pro feature")
        val ids = (fileIds + folderIds.flatMap { fileRepository.fileIdsInTree(it) }).distinct()
        val files = fileRepository.getFiles(ids).filter { !it.isTrashed }
        if (files.isEmpty()) return tr("Nothing to hide.")
        val results = hide(files)
        val ok = results.count { it.ok }
        val failed = results.filter { !it.ok }
        return when {
            failed.isEmpty() ->
                if (ok == 1) tr("Hidden safely in your encrypted vault.")
                else trf("%1\$s files hidden safely in your encrypted vault.", ok)
            ok == 0 -> failed.first().message ?: tr("Couldn't hide. Originals are untouched.")
            else -> trf("%1\$s hidden. %2\$s couldn't be hidden — originals untouched.", ok, failed.size)
        }
    }

    private suspend fun hideOne(userId: Long, publicKey: ByteArray, file: DriveFile) {
        check(file.sizeBytes <= MAX_VAULT_BYTES) {
            tr("Files over about 1.9 GB can't be hidden yet. The original is untouched.")
        }
        checkFreeSpace(file.sizeBytes)
        activeOps++
        var plainTemp: File? = null
        try {
            val plain = plainCopy(file)
            if (plain.parentFile == vaultTempDir()) plainTemp = plain
            val plainHash = withContext(Dispatchers.IO) { sha256(plain) }
            val entryId = freshEntryId(userId, file.id, plainHash)

            sealAndUpload(
                userId, publicKey, plain, plainHash, entryId,
                name = file.name, mimeType = file.mimeType,
                category = file.category, folderId = file.folderId,
                sourceFileId = file.id, origin = "cloud", originalPath = ""
            )

            // Vault copy + entry verified: now the plain original goes.
            // Flag hidden first so no surface can show it while deletion retries.
            fileRepository.setFilesHidden(listOf(file.id), true)
            val deleted = trashRepository.deleteFilesPermanently(listOf(file.id))
            if (deleted is AppResult.Failure || fileRepository.getFile(file.id) != null) {
                rememberPendingPlainDelete(userId, file.id)
                error(
                    tr("Hidden safely, but the plain copy couldn't be removed yet. It stays hidden and will be removed on retry.")
                )
            }
            forgetPendingPlainDelete(userId, file.id)
            entriesCache = null
            purgeStaleUnhideCopies()
        } finally {
            plainTemp?.delete()
            activeOps--
            maybeWipeTemp()
        }
    }


    /**
     * Entry id for a hide that can never collide with a tombstone.
     * The deterministic id is reused on retry (idempotent), but after
     * an unhide/delete that id is tombstoned forever: re-hiding the
     * same file (phone-origin returns to the same path, so the same
     * deterministic id) under it made merge treat the new entry as
     * dead and cleanup deleted its ciphertext — the file was lost.
     * Deriving #rehide1, #rehide2, … until an untombstoned id is
     * found keeps retries deterministic and re-hides safe.
     */
    private suspend fun freshEntryId(
        userId: Long,
        sourceKey: String,
        plainHash: String,
        extraTombstoned: Set<String> = emptySet()
    ): String {
        val tombstoned = dataStore.data.first()[tombstonedKey(userId)]
            .orEmpty() + extraTombstoned
        var candidate = HiddenVaultCrypto.entryId(userId, sourceKey, plainHash)
        var n = 0
        while (candidate in tombstoned) {
            n++
            candidate = HiddenVaultCrypto.entryId(
                userId, "$sourceKey#rehide$n", plainHash
            )
        }
        return candidate
    }

    /**
     * Encrypt [plain], upload ciphertext + sealed entry, read both back
     * and verify (ciphertext decrypts to the exact hash, entry bytes
     * identical). Returns only when the vault copy is proven; the caller
     * removes the plain original after this, never before. Idempotent:
     * an entry that already reached the vault is not uploaded twice.
     */
    private suspend fun sealAndUpload(
        userId: Long,
        publicKey: ByteArray,
        plain: File,
        plainHash: String,
        entryId: String,
        name: String,
        mimeType: String,
        category: FileCategory,
        folderId: String?,
        sourceFileId: String,
        origin: String,
        originalPath: String
    ) {
            // Idempotent retry: if this exact entry already reached the
            // vault (previous attempt died after upload), just finish
            // removing the plain copy. Checked by document scan only when
            // a session is open; otherwise the deterministic entry id and
            // merge-time duplicate cleanup make a second copy harmless.
            // With a session open the full cloud tombstone set is also
            // checked, so a re-hide after an unhide on another phone
            // still gets a fresh, untombstoned entry id.
            var effectiveEntryId = entryId
            var alreadyThere = false
            val session = sessionPayload?.takeIf { sessionUserId == userId }
            if (session != null) {
                val load = runCatching { loadVault(userId, session) }.getOrNull()
                if (load != null) {
                    val sourceKey = if (origin == "phone") {
                        "phone:$originalPath"
                    } else {
                        sourceFileId
                    }
                    effectiveEntryId = freshEntryId(
                        userId, sourceKey, plainHash, load.merge.tombstonedIds
                    )
                    alreadyThere = load.merge.entries.any { entry ->
                        entry.id == effectiveEntryId ||
                            // A re-hide written by an older build under
                            // the tombstoned id (rescued by merge) is
                            // the same vault copy: do not upload a
                            // duplicate beside it on retry.
                            (entry.plainHash == plainHash &&
                                ((origin == "phone" &&
                                    originalPath.isNotEmpty() &&
                                    entry.originalPath == originalPath) ||
                                    (origin != "phone" &&
                                        sourceFileId.isNotEmpty() &&
                                        entry.sourceFileId == sourceFileId)))
                    }
                }
            }

            if (!alreadyThere) {
                val fileKey = ByteArray(32).also(random::nextBytes)
                val cipherFile = File(vaultTempDir(), "cipher-${UUID.randomUUID()}")
                var cipherDoc: RemoteDocument? = null
                try {
                    withContext(Dispatchers.IO) {
                        plain.inputStream().use { input ->
                            cipherFile.outputStream().use { output ->
                                streamCrypto.encryptStream(fileKey, input, output)
                            }
                        }
                    }
                    val doc = uploadFile(cipherFile, DocKind.CIPHERTEXT)
                    cipherDoc = doc
                    // Read the ciphertext back from Telegram and prove it
                    // opens to the exact same bytes before plain deletion.
                    check(verifyCiphertext(fileKey, doc, plainHash)) {
                        tr("Couldn't verify the encrypted copy in Telegram. The original is untouched — try again.")
                    }
                    val record = HiddenEntryRecord(
                        id = effectiveEntryId,
                        name = name.take(255),
                        mimeType = mimeType,
                        category = category.name,
                        sizeBytes = plain.length(),
                        folderId = folderId,
                        plainHash = plainHash,
                        messageId = doc.messageId,
                        remoteFileId = doc.remoteFileId,
                        wrappedFileKey = HiddenVaultCrypto.b64(
                            vaultCrypto.sealToPublic(publicKey, "file-key:$effectiveEntryId", fileKey)
                        ),
                        createdAt = now(),
                        sourceFileId = sourceFileId,
                        origin = origin,
                        originalPath = originalPath
                    )
                    val entryPlain = json.encodeToString(
                        HiddenEntryRecord.serializer(), record
                    ).toByteArray(Charsets.UTF_8)
                    val sealedEntry = vaultCrypto.sealToPublic(publicKey, "entry", entryPlain)
                    val entryDoc = uploadBytes(envelope(DocKind.ENTRY, sealedEntry), DocKind.ENTRY)
                    // Entry document read-back: exact bytes, full equality.
                    val readBack = downloadBytes(entryDoc)
                    check(
                        readBack != null &&
                            envelopeBody(readBack, DocKind.ENTRY)
                                ?.contentEquals(sealedEntry) == true
                    ) {
                        tr("Couldn't verify the Hidden files list in Telegram. The original is untouched — try again.")
                    }
                } catch (e: Exception) {
                    // Orphan ciphertext cleanup (queued if delete fails).
                    cipherDoc?.let { queueOrphan(userId, publicKey, it.messageId) }
                    throw e
                } finally {
                    cipherFile.delete()
                    fileKey.fill(0)
                }
            }

    }

    /**
     * Hide straight from the Phone Gallery — no backup needed first.
     * Each file is encrypted into the vault and verified there; only then
     * is the phone original removed (app gallery + official gallery, via
     * [deleteOriginal]). Any failure keeps the original and says why.
     */
    suspend fun hidePhoneFiles(
        files: List<PhoneFile>,
        deleteOriginal: (PhoneFile) -> Boolean,
        onProgress: (String) -> Unit = {},
        // Re-hiding a file that was already hidden (failed Unhide &
        // Share) is not a new Hidden file: it must always go back
        // into the vault, even after Pro ends.
        allowWhenProLocked: Boolean = false
    ): List<OpResult> {
        when (val st = status()) {
            is Status.Ready -> Unit
            is Status.NotConnected -> return files.map {
                OpResult(it.name, false, tr("Connect Telegram first, then hide files from More → Hidden files."))
            }
            is Status.NeedsSetup -> return files.map {
                OpResult(it.name, false, tr("Set up Hidden files first: More → Hidden files. Nothing was hidden yet."))
            }
            is Status.Blocked -> return files.map { OpResult(it.name, false, st.message) }
        }
        if (!allowWhenProLocked && newHideProLocked()) {
            return files.map {
                OpResult(it.name, false, tr("Hidden files is a Pro feature"))
            }
        }
        return mutex.withLock {
            val userId = requireUserId()
            val publicKey = publicKeyFor(userId)
                ?: error(tr("Set up Hidden files first: More → Hidden files."))
            files.map { file ->
                onProgress(file.name)
                runCatching {
                    revokeShareLinksOrFail(listOf("local:" + file.path))
                    hidePhoneOne(userId, publicKey, file, deleteOriginal)
                }
                    .fold(
                        onSuccess = { OpResult(file.name, true) },
                        onFailure = {
                            if (it is CancellationException) throw it
                            OpResult(
                                file.name, false,
                                it.message ?: tr("Couldn't hide this file. The original is untouched.")
                            )
                        }
                    )
            }
        }
    }

    private suspend fun hidePhoneOne(
        userId: Long,
        publicKey: ByteArray,
        file: PhoneFile,
        deleteOriginal: (PhoneFile) -> Boolean
    ) {
        val plain = File(file.path)
        check(plain.exists() && plain.length() > 0) {
            tr("This file is no longer on the phone. Nothing was hidden.")
        }
        check(plain.length() <= MAX_VAULT_BYTES) {
            tr("Files over about 1.9 GB can't be hidden yet. The original is untouched.")
        }
        checkFreeSpace(plain.length())
        activeOps++
        try {
            val plainHash = withContext(Dispatchers.IO) { sha256(plain) }
            val entryId = freshEntryId(userId, "phone:" + file.path, plainHash)
            sealAndUpload(
                userId, publicKey, plain, plainHash, entryId,
                name = file.name,
                mimeType = file.effectiveMimeType,
                category = FileCategory.fromMimeType(file.effectiveMimeType, file.name),
                folderId = null,
                sourceFileId = "",
                origin = "phone",
                originalPath = file.path
            )
            // Vault copy verified: now the phone original goes. If Android
            // refuses the delete, the file stays visible AND hidden safely;
            // hiding again finishes the removal (same deterministic entry).
            if (!deleteOriginal(file) && plain.exists()) {
                error(
                    tr("Hidden safely in your vault, but Android wouldn't remove the phone copy. It is still in your gallery — allow file access for Megh Drive, then hide it again to finish.")
                )
            }
            entriesCache = null
        } finally {
            activeOps--
            maybeWipeTemp()
        }
    }

    private suspend fun verifyCiphertext(
        fileKey: ByteArray,
        doc: RemoteDocument,
        plainHash: String
    ): Boolean {
        val cipherFile = downloadToTemp(doc) ?: return false
        val plainFile = File(vaultTempDir(), "verify-${UUID.randomUUID()}")
        return try {
            withContext(Dispatchers.IO) {
                cipherFile.inputStream().use { input ->
                    plainFile.outputStream().use { output ->
                        streamCrypto.decryptStream(fileKey, input, output)
                    }
                }
                sha256(plainFile) == plainHash
            }
        } catch (_: Exception) {
            false
        } finally {
            cipherFile.delete()
            plainFile.delete()
        }
    }

    /**
     * Plain local copy of a DriveFile. A stale local copy is never trusted
     * on length alone (M5): when the entity has a content hash it must
     * match; for a plain single-message remote copy the remote bytes are
     * compared directly.
     */
    private suspend fun plainCopy(file: DriveFile): File {
        file.localPath?.let { path ->
            val local = File(path)
            if (local.exists() && local.length() == file.sizeBytes) {
                val expected = file.contentHash
                if (expected != null) {
                    if (withContext(Dispatchers.IO) { sha256(local) } == expected) return local
                    // Stale/changed local copy: fall through to remote.
                } else if (!file.hasRemoteCopy) {
                    return local
                } else if (!file.isEncrypted && file.messageId != null) {
                    val remote = getDoc(file.messageId!!)
                    val remoteFile = remote?.let { downloadToTemp(it) }
                    if (remoteFile != null) {
                        val remoteHash = withContext(Dispatchers.IO) { sha256(remoteFile) }
                        val localHash = withContext(Dispatchers.IO) { sha256(local) }
                        if (remoteHash == localHash) {
                            remoteFile.delete()
                            return local
                        }
                        // Remote is the truth; hide the remote bytes.
                        return remoteFile
                    }
                    return local
                } else {
                    return local
                }
            }
        }
        check(file.hasRemoteCopy) {
            tr("This file has no copy in Telegram yet. Wait for its upload, then hide it.")
        }
        transferRepository.enqueueDownload(file.id)
        repeat(60 * 60) {
            val updated = fileRepository.getFile(file.id)
                ?: error(tr("This file was removed before it could be hidden."))
            updated.localPath?.let { path ->
                val local = File(path)
                if (local.exists() && local.length() == updated.sizeBytes) {
                    val expected = updated.contentHash
                    if (expected == null ||
                        withContext(Dispatchers.IO) { sha256(local) } == expected
                    ) {
                        return local
                    }
                }
            }
            val active = transferRepository.observeActiveForFile(file.id).first()
            if (active != null && active.state == TransferState.FAILED) {
                error(tr("Couldn't download this file to hide it. The original is untouched."))
            }
            delay(1_000)
        }
        error(tr("Downloading took too long. The original is untouched — try again."))
    }

    private fun checkFreeSpace(sizeBytes: Long) {
        val free = runCatching { storagePaths.filesDir.usableSpace }.getOrDefault(Long.MAX_VALUE)
        // Plain + ciphertext + verify download + verify plain can need
        // roughly 3x the file size on top of what is already stored.
        val needed = sizeBytes * 3 + 64L * 1024 * 1024
        check(free > needed) {
            tr("Not enough free space on this phone to hide this file safely. Free some space and try again. The original is untouched.")
        }
    }

    // ---------------------------------------------------------------- unhide
    // B4: the vault copy is removed only after the plain copy is uploaded
    // to Telegram and verified there. Any failure keeps the entry hidden.

    suspend fun unhide(
        entries: List<Entry>,
        onProgress: (String) -> Unit = {},
        restorePhone: suspend (Entry, File) -> String? = { _, _ -> null }
    ): List<OpResult> = mutex.withLock {
        val userId = requireUserId()
        val payload = requireSession()
        check(sessionUserId == userId) { tr("Different Telegram account.") }
        val results = mutableListOf<OpResult>()
        for (entry in entries) {
            onProgress(entry.name)
            val outcome = runCatching { unhideOne(userId, payload, entry, restorePhone) }
            results += outcome.fold(
                onSuccess = { restored ->
                    OpResult(
                        entry.name, true,
                        restoredFileId = restored.first,
                        restoredPath = restored.second
                    )
                },
                onFailure = {
                    OpResult(
                        entry.name, false,
                        it.message ?: tr("Couldn't unhide this file. It stays hidden safely.")
                    )
                }
            )
        }
        results
    }

    /** Returns (cloud file id, phone path) — whichever origin it went back to. */
    private suspend fun unhideOne(
        userId: Long,
        payload: HiddenKeyPayload,
        entry: Entry,
        restorePhone: suspend (Entry, File) -> String?
    ): Pair<String?, String?> {
        activeOps++
        try {
            val record = entry.record
            val privateKey = HiddenVaultCrypto.unb64(payload.privateKey)
            val fileKey = vaultCrypto.openWithPrivate(
                privateKey, "file-key:${record.id}",
                HiddenVaultCrypto.unb64(record.wrappedFileKey)
            ) ?: error(tr("This hidden file couldn't be opened. It stays hidden safely."))
            val cipherFile = downloadCipher(record)
                ?: error(tr("Couldn't download the encrypted copy. It stays hidden — try again."))
            // B5: staging inside imports/ so permanent delete / re-hide
            // purges this plain copy through the normal staged-copy path.
            val dir = File(storagePaths.filesDir, "imports/hidden-unhide/${record.id}")
                .apply { mkdirs() }
            val plainFile = File(
                dir,
                record.name.substringAfterLast('/').ifBlank { "file" }
            )
            try {
                withContext(Dispatchers.IO) {
                    cipherFile.inputStream().use { input ->
                        plainFile.outputStream().use { output ->
                            streamCrypto.decryptStream(fileKey, input, output)
                        }
                    }
                }
                check(withContext(Dispatchers.IO) { sha256(plainFile) } == record.plainHash) {
                    tr("The decrypted file didn't match its fingerprint. It stays hidden safely.")
                }
            } finally {
                cipherFile.delete()
                fileKey.fill(0)
            }
            if (record.origin == "phone") {
                // Back to the phone gallery it came from. The vault copy
                // is removed only after the restored file really exists.
                val restoredPath = restorePhone(entry, plainFile)
                    ?: error(
                        tr("Couldn't put this file back in your phone gallery. It stays hidden safely.")
                    )
                uploadTombstone(userId, payload, record.id)
                if (runCatching { deleteDoc(record.messageId) }.isFailure) {
                    queueOrphan(
                        userId, HiddenVaultCrypto.unb64(payload.publicKey), record.messageId
                    )
                }
                if (entry.docMessageId != 0L) {
                    runCatching { deleteDoc(entry.docMessageId) }
                }
                entriesCache = null
                return null to restoredPath
            }
            val folderId = record.folderId?.takeIf { fileRepository.getFolder(it) != null }
            val imported = when (val r = fileRepository.importLocalFile(
                plainFile.absolutePath, folderId, record.name
            )) {
                is AppResult.Success -> r.value
                is AppResult.Failure ->
                    error(tr("Couldn't bring this file back. It stays hidden safely."))
            }
            // Upload the plain copy and verify it in Telegram BEFORE the
            // vault copy is touched.
            transferRepository.enqueueUpload(imported.id)
            verifyPlainUpload(imported.id, record)
            // Verified: tombstone first (read-back checked), then ciphertext
            // and entry documents, orphan-queued on failure.
            uploadTombstone(userId, payload, record.id)
            if (runCatching { deleteDoc(record.messageId) }.isFailure) {
                queueOrphan(userId, HiddenVaultCrypto.unb64(payload.publicKey), record.messageId)
            }
            if (entry.docMessageId != 0L) {
                runCatching { deleteDoc(entry.docMessageId) }
            }
            entriesCache = null
            return imported.id to null
        } finally {
            activeOps--
            maybeWipeTemp()
        }
    }

    /**
     * Waits for the plain upload to finish and verifies the Telegram copy:
     * message id present, document readable, size sane for plain or
     * encrypt-uploads mode. Throws (entry stays hidden) on failure/timeout.
     */
    private suspend fun verifyPlainUpload(fileId: String, record: HiddenEntryRecord) {
        repeat(30 * 60) {
            val file = fileRepository.getFile(fileId)
                ?: error(tr("The restored file was removed before its upload finished. It stays hidden."))
            val active = transferRepository.observeActiveForFile(fileId).first()
            if (active != null && active.state == TransferState.FAILED) {
                error(
                    tr("Uploading the restored file failed, so it stays hidden safely. Check your connection and unhide again to retry.")
                )
            }
            val messageId = file.messageId
            if (messageId != null && file.remoteFileId != null &&
                (active == null || active.state == TransferState.COMPLETED)
            ) {
                val doc = getDoc(messageId)
                if (doc != null) {
                    // Plain upload matches exactly; encrypt-uploads adds
                    // stream overhead/chunk tags. Accept either proven form.
                    val sizeOk = doc.sizeBytes == record.sizeBytes ||
                        (doc.sizeBytes > record.sizeBytes &&
                            doc.sizeBytes < record.sizeBytes + 1024 * 1024 +
                            record.sizeBytes / 64)
                    if (sizeOk) return
                }
            }
            delay(1_000)
        }
        error(
            tr("Uploading the restored file is taking too long, so it stays hidden safely. Unhide again later to retry.")
        )
    }

    suspend fun deletePermanently(entries: List<Entry>): List<OpResult> = mutex.withLock {
        val userId = requireUserId()
        val payload = requireSession()
        check(sessionUserId == userId) { tr("Different Telegram account.") }
        entriesCache = null
        val results = mutableListOf<OpResult>()
        for (entry in entries) {
            val outcome = runCatching {
                uploadTombstone(userId, payload, entry.id)
                if (runCatching { deleteDoc(entry.record.messageId) }.isFailure) {
                    queueOrphan(
                        userId,
                        HiddenVaultCrypto.unb64(payload.publicKey),
                        entry.record.messageId
                    )
                }
                if (entry.docMessageId != 0L) {
                    runCatching { deleteDoc(entry.docMessageId) }
                }
            }
            results += outcome.fold(
                onSuccess = { OpResult(entry.name, true) },
                onFailure = {
                    OpResult(entry.name, false, it.message ?: tr("Couldn't delete this file."))
                }
            )
        }
        results
    }

    private suspend fun uploadTombstone(
        userId: Long,
        payload: HiddenKeyPayload,
        entryId: String
    ) {
        val publicKey = HiddenVaultCrypto.unb64(payload.publicKey)
        val record = HiddenTombstoneRecord(entryId, now(), deviceId())
        val plain = json.encodeToString(HiddenTombstoneRecord.serializer(), record)
            .toByteArray(Charsets.UTF_8)
        val sealed = vaultCrypto.sealToPublic(publicKey, "tombstone", plain)
        val doc = uploadBytes(envelope(DocKind.TOMBSTONE, sealed), DocKind.TOMBSTONE)
        val readBack = downloadBytes(doc)
        check(
            readBack != null &&
                envelopeBody(readBack, DocKind.TOMBSTONE)?.contentEquals(sealed) == true
        ) { tr("Couldn't verify the change in Telegram. Nothing was removed.") }
        // Rollback guard: remember locally at once.
        dataStore.edit {
            it[tombstonedKey(userId)] = it[tombstonedKey(userId)].orEmpty() + entryId
        }
    }

    /** Decrypted preview bytes for an image entry; hash-checked (M3). */
    suspend fun previewBytes(entry: Entry, maxBytes: Long = 12L * 1024 * 1024): ByteArray? {
        if (entry.sizeBytes > maxBytes) return null
        synchronized(thumbCache) { thumbCache[entry.id] }?.let { return it }
        val payload = sessionPayload ?: return null
        val record = entry.record
        val privateKey = HiddenVaultCrypto.unb64(payload.privateKey)
        val fileKey = vaultCrypto.openWithPrivate(
            privateKey, "file-key:${record.id}",
            HiddenVaultCrypto.unb64(record.wrappedFileKey)
        ) ?: return null
        val cipherFile = downloadCipher(record) ?: return null
        val plainFile = File(vaultTempDir(), "preview-${UUID.randomUUID()}")
        return try {
            withContext(Dispatchers.IO) {
                cipherFile.inputStream().use { input ->
                    plainFile.outputStream().use { output ->
                        streamCrypto.decryptStream(fileKey, input, output)
                    }
                }
                if (sha256(plainFile) != record.plainHash) null else plainFile.readBytes()
                    .also { bytes -> synchronized(thumbCache) { thumbCache[entry.id] = bytes } }
            }
        } catch (_: Exception) {
            null
        } finally {
            cipherFile.delete()
            plainFile.delete()
            fileKey.fill(0)
        }
    }

    /**
     * Decrypts one entry into the vault temp dir so it can open inside
     * the app (photo/video/audio/PDF/document). The plain copy lives
     * only there: the caller deletes it on close and lock() wipes the
     * whole temp dir. Returns null (nothing plain left behind) on any
     * failure or if the vault locked while decrypting.
     */
    suspend fun openForPreview(entry: Entry): File? {
        val payload = sessionPayload ?: return null
        val record = entry.record
        activeOps++
        var plainFile: File? = null
        try {
            val privateKey = HiddenVaultCrypto.unb64(payload.privateKey)
            val fileKey = vaultCrypto.openWithPrivate(
                privateKey, "file-key:${record.id}",
                HiddenVaultCrypto.unb64(record.wrappedFileKey)
            ) ?: return null
            try {
                val cipherFile = downloadCipher(record) ?: return null
                val dir = File(vaultTempDir(), "view-${UUID.randomUUID()}").apply { mkdirs() }
                val target = File(dir, record.name.substringAfterLast('/').ifBlank { "file" })
                plainFile = target
                try {
                    withContext(Dispatchers.IO) {
                        cipherFile.inputStream().use { input ->
                            target.outputStream().use { output ->
                                streamCrypto.decryptStream(fileKey, input, output)
                            }
                        }
                    }
                } finally {
                    cipherFile.delete()
                }
                val ok = withContext(Dispatchers.IO) { sha256(target) } == record.plainHash
                if (!ok || sessionPayload == null) {
                    target.parentFile?.deleteRecursively()
                    return null
                }
                return target
            } finally {
                fileKey.fill(0)
            }
        } catch (e: CancellationException) {
            plainFile?.parentFile?.deleteRecursively()
            throw e
        } catch (_: Exception) {
            plainFile?.parentFile?.deleteRecursively()
            return null
        } finally {
            activeOps--
            maybeWipeTemp()
        }
    }

    /**
     * Ciphertext download for preview/open/unhide: by message id, and if
     * Telegram no longer resolves that message, directly by the stored
     * remote file id. One stale lookup must not make a hidden file
     * "couldn't be opened" while its bytes are still in Telegram.
     */
    private suspend fun downloadCipher(record: HiddenEntryRecord): File? {
        getDoc(record.messageId)?.let { doc ->
            downloadToTemp(doc)?.let { return it }
        }
        if (record.remoteFileId.isNotBlank()) {
            var localPath: String? = null
            runCatching {
                telegramClient.downloadDocument(record.remoteFileId).collect { event ->
                    if (event is TelegramDownloadEvent.Completed) localPath = event.localPath
                }
            }
            val source = localPath?.let(::File)?.takeIf { it.exists() }
            if (source != null) {
                val copy = File(vaultTempDir(), "dl-${UUID.randomUUID()}")
                withContext(Dispatchers.IO) { source.copyTo(copy, overwrite = true) }
                runCatching { telegramClient.deleteLocalCopy(record.remoteFileId) }
                return copy
            }
        }
        return null
    }

    /**
     * Old plain-hidden files (pre-vault) are secured into the encrypted
     * vault automatically when Hidden opens — no banner, no tap needed.
     * Same verified path as Hide: a file that fails stays exactly as it
     * was and is retried next time; nothing is ever lost silently.
     */
    suspend fun migrateLegacyHidden(): List<OpResult> {
        if (sessionPayload == null) return emptyList()
        val legacy = runCatching { legacyHiddenFiles.first() }.getOrDefault(emptyList())
        if (legacy.isEmpty()) return emptyList()
        return hide(legacy)
    }

    // --------------------------------------------------------------- cleanup

    private suspend fun queueOrphan(userId: Long, publicKey: ByteArray, messageId: Long) {
        if (runCatching { deleteDoc(messageId) }.isSuccess) return
        rememberPendingOrphan(userId, messageId)
        // Also leave a sealed orphan document so another phone can clean up.
        runCatching {
            val record = HiddenOrphanRecord(messageId, now())
            val plain = json.encodeToString(HiddenOrphanRecord.serializer(), record)
                .toByteArray(Charsets.UTF_8)
            val sealed = vaultCrypto.sealToPublic(publicKey, "orphan", plain)
            uploadBytes(envelope(DocKind.ORPHAN, sealed), DocKind.ORPHAN)
        }
    }

    /**
     * Startup/background retry (M7): pending plain deletes and orphan
     * ciphertext for the current account, plus stale unhide staging.
     * Safe to call often; no-op when Telegram is not connected.
     */
    suspend fun retryPending() {
        if (telegramClient.authState.value != TelegramAuthState.Ready) return
        val userId = runCatching { telegramClient.getCurrentUser().id }.getOrNull() ?: return
        mutex.withLock { retryPendingLocked(userId) }
    }

    private suspend fun retryPendingLocked(userId: Long) {
        val pending = dataStore.data.first()[pendingPlainDeleteKey(userId)].orEmpty()
        for (fileId in pending) {
            val file = fileRepository.getFile(fileId)
            if (file == null) {
                forgetPendingPlainDelete(userId, fileId)
            } else {
                fileRepository.setFilesHidden(listOf(fileId), true)
                if (trashRepository.deleteFilesPermanently(listOf(fileId)) is AppResult.Success &&
                    fileRepository.getFile(fileId) == null
                ) {
                    forgetPendingPlainDelete(userId, fileId)
                }
            }
        }
        val orphans = dataStore.data.first()[pendingOrphanKey(userId)].orEmpty()
        for (idText in orphans) {
            val id = idText.toLongOrNull() ?: continue
            if (runCatching { deleteDoc(id) }.isSuccess) forgetPendingOrphan(userId, id)
        }
        purgeStaleUnhideCopies()
    }

    /**
     * B5: plain staging copies that no DriveFile references any more
     * (including the old hidden-unhide/ location) are purged. A staging
     * copy still referenced as a visible file's local copy is kept.
     */
    private suspend fun purgeStaleUnhideCopies() {
        runCatching {
            val referenced = fileRepository
                .observeFiles(FileQuerySpec(showHidden = true, showArchived = true))
                .first()
                .mapNotNull { it.localPath }
                .toSet()
            val roots = listOf(
                File(storagePaths.filesDir, "hidden-unhide"),
                File(storagePaths.filesDir, "imports/hidden-unhide")
            )
            for (root in roots) {
                if (!root.exists()) continue
                root.walkBottomUp().forEach { file ->
                    if (file.isFile && file.absolutePath !in referenced) file.delete()
                    if (file.isDirectory && file != root &&
                        file.listFiles().isNullOrEmpty()
                    ) {
                        file.delete()
                    }
                }
                if (root.listFiles().isNullOrEmpty()) root.delete()
            }
        }
    }

    private suspend fun rememberPendingPlainDelete(userId: Long, fileId: String) =
        dataStore.edit {
            it[pendingPlainDeleteKey(userId)] =
                it[pendingPlainDeleteKey(userId)].orEmpty() + fileId
        }

    private suspend fun forgetPendingPlainDelete(userId: Long, fileId: String) =
        dataStore.edit {
            it[pendingPlainDeleteKey(userId)] =
                it[pendingPlainDeleteKey(userId)].orEmpty() - fileId
        }

    private suspend fun rememberPendingOrphan(userId: Long, messageId: Long) =
        dataStore.edit {
            it[pendingOrphanKey(userId)] =
                it[pendingOrphanKey(userId)].orEmpty() + messageId.toString()
        }

    private suspend fun forgetPendingOrphan(userId: Long, messageId: Long) =
        dataStore.edit {
            it[pendingOrphanKey(userId)] =
                it[pendingOrphanKey(userId)].orEmpty() - messageId.toString()
        }

    // ------------------------------------------------------------ telegram io
    // Every vault document: same generic caption, same generic filename,
    // octet-stream, no thumbnail. The type byte is inside the content.

    private enum class DocKind(val typeByte: Byte) {
        HEADER(1), KEY(2), ENTRY(3), TOMBSTONE(4), ORPHAN(5), CIPHERTEXT(0);

        companion object {
            fun fromByte(b: Byte): DocKind? = entries.firstOrNull { it.typeByte == b }
        }
    }

    private class FoundDoc(val kind: DocKind, val remote: RemoteDocument, val bytes: ByteArray? = null)

    private class ScanResult(
        val docs: List<FoundDoc>,
        val truncated: Boolean,
        /** A small vault document could not be downloaded/classified,
         *  so "no KEY document" is unproven - never record vault=false
         *  or create a second vault on an incomplete scan. */
        val incomplete: Boolean = false,
    )

    private fun envelope(kind: DocKind, body: ByteArray): ByteArray =
        MAGIC + byteArrayOf(kind.typeByte) + body

    private fun envelopeBody(bytes: ByteArray, expected: DocKind): ByteArray? {
        if (bytes.size <= MAGIC.size + 1) return null
        for (i in MAGIC.indices) if (bytes[i] != MAGIC[i]) return null
        if (DocKind.fromByte(bytes[MAGIC.size]) != expected) return null
        return bytes.copyOfRange(MAGIC.size + 1, bytes.size)
    }

    private suspend fun publicKeyFor(userId: Long): ByteArray? {
        val stored = dataStore.data.first()[publicKeyKey(userId)] ?: return null
        return runCatching { HiddenVaultCrypto.unb64(stored) }.getOrNull()
    }

    private suspend fun storageChatId(): Long {
        val prefs = settingsRepository.preferences.first()
        val chatId = telegramClient.ensureStorageChat(prefs.storageChatId)
        if (chatId != prefs.storageChatId) {
            settingsRepository.update { it.copy(storageChatId = chatId) }
        }
        return chatId
    }

    /**
     * Scans the storage chat for vault documents. Small documents are
     * downloaded to classify by their internal type byte; large ones are
     * ciphertext by size. [ScanResult.truncated] means the scan hit its
     * page limit before exhausting the chat — callers must not treat the
     * result as complete (M8 fail-safe).
     */
    private suspend fun scanVaultDocs(): ScanResult {
        val chatId = storageChatId()
        val candidates = mutableListOf<RemoteDocument>()
        var fromMessageId = 0L
        var pages = 0
        var truncated = false
        while (true) {
            if (pages >= MAX_PAGES) {
                truncated = fromMessageId != 0L
                break
            }
            pages++
            val page = telegramClient.fetchDocuments(chatId, fromMessageId, PAGE_SIZE)
            candidates += page.documents.filter { it.caption.startsWith(MARKER) }
            if (page.nextFromMessageId == 0L) break
            fromMessageId = page.nextFromMessageId
        }
        // Small index documents are sealed to the vault public key, so
        // caching their sealed bytes on this phone is safe and makes
        // reopening Hidden instant instead of re-downloading every entry
        // document one by one. Cache misses download in parallel.
        val found = mutableListOf<FoundDoc>()
        val small = candidates.filter { it.sizeBytes <= MAX_INDEX_BYTES }
        found += candidates.filter { it.sizeBytes > MAX_INDEX_BYTES }
            .map { FoundDoc(DocKind.CIPHERTEXT, it) }
        val downloaded = coroutineScope {
            small.chunked(8).flatMap { chunk ->
                chunk.map { doc ->
                    async(Dispatchers.IO) {
                        doc to (cachedDocBytes(doc.messageId)
                            ?: downloadBytes(doc)?.also {
                                cacheDocBytes(doc.messageId, it)
                            })
                    }
                }.map { it.await() }
            }
        }
        var incomplete = false
        for ((doc, bytes) in downloaded) {
            if (bytes == null) {
                // Unreadable small vault document: surface as ENTRY so the
                // loader fails hard instead of assuming it away (B2/M8),
                // and mark the scan incomplete - this doc could be the
                // KEY document, so vault existence is unknown, not false.
                incomplete = true
                found += FoundDoc(DocKind.ENTRY, doc)
                continue
            }
            val kind = classify(bytes)
            if (kind != null) found += FoundDoc(kind, doc, bytes)
            // Small ciphertext (StreamCrypto magic) classifies as
            // CIPHERTEXT and is simply not an index document.
        }
        return ScanResult(found, truncated, incomplete)
    }

    private fun docCacheDir(): File =
        File(storagePaths.filesDir, "hidden-vault-doc-cache").apply { mkdirs() }

    private fun cachedDocBytes(messageId: Long): ByteArray? = runCatching {
        File(docCacheDir(), messageId.toString())
            .takeIf { it.exists() && it.length() in 1..MAX_INDEX_BYTES }
            ?.readBytes()
    }.getOrNull()

    private fun cacheDocBytes(messageId: Long, bytes: ByteArray) {
        if (bytes.size > MAX_INDEX_BYTES) return
        runCatching { File(docCacheDir(), messageId.toString()).writeBytes(bytes) }
    }

    private fun classify(bytes: ByteArray): DocKind? {
        if (bytes.size > MAGIC.size && MAGIC.indices.all { bytes[it] == MAGIC[it] }) {
            return DocKind.fromByte(bytes[MAGIC.size])
        }
        // StreamCrypto ciphertext starts with its own magic.
        return DocKind.CIPHERTEXT
    }

    private suspend fun findVaultDocs(): List<FoundDoc> = scanVaultDocs().docs

    private suspend fun uploadKeyDoc(payload: HiddenKeyPayload, code: String): RemoteDocument {
        val plain = json.encodeToString(HiddenKeyPayload.serializer(), payload)
            .toByteArray(Charsets.UTF_8)
        val blob = withContext(Dispatchers.Default) {
            keyBackupCodec.encode(plain, code.toCharArray(), null)
        }
        val doc = uploadBytes(envelope(DocKind.KEY, blob), DocKind.KEY)
        val readBack = downloadBytes(doc)
        val ok = readBack != null && withContext(Dispatchers.Default) {
            val body = envelopeBody(readBack, DocKind.KEY)
            body != null &&
                keyBackupCodec.decode(body, code.toCharArray())
                    ?.let { MessageDigest.isEqual(it, plain) } == true
        }
        if (!ok) {
            runCatching { deleteDoc(doc.messageId) }
            error(tr("Couldn't verify the recovery backup in Telegram. Nothing was changed."))
        }
        return doc
    }

    private suspend fun deleteOtherKeyDocs(keepNewest: Boolean) {
        val keyDocs = findVaultDocs().filter { it.kind == DocKind.KEY }
        val keep = if (keepNewest) keyDocs.maxByOrNull { it.remote.messageId } else null
        keyDocs.filter { it.remote.messageId != keep?.remote?.messageId }
            .forEach { runCatching { deleteDoc(it.remote.messageId) } }
    }

    private suspend fun uploadHeaderDoc(payload: HiddenKeyPayload) {
        val header = HiddenHeaderRecord(
            vaultId = payload.vaultId,
            publicKey = payload.publicKey,
            createdAt = now()
        )
        val plain = json.encodeToString(HiddenHeaderRecord.serializer(), header)
            .toByteArray(Charsets.UTF_8)
        runCatching { uploadBytes(envelope(DocKind.HEADER, plain), DocKind.HEADER) }
    }

    private suspend fun getDoc(messageId: Long): RemoteDocument? =
        telegramClient.getDocument(storageChatId(), messageId)

    private suspend fun deleteDoc(messageId: Long) =
        telegramClient.deleteMessages(storageChatId(), listOf(messageId))

    private suspend fun uploadBytes(bytes: ByteArray, kind: DocKind): RemoteDocument {
        val temp = File(vaultTempDir(), "up-${UUID.randomUUID()}")
        return try {
            withContext(Dispatchers.IO) { temp.writeBytes(bytes) }
            uploadFile(temp, kind)
        } finally {
            temp.delete()
        }
    }

    private suspend fun uploadFile(file: File, kind: DocKind): RemoteDocument {
        var uploaded: RemoteDocument? = null
        telegramClient.uploadDocument(
            chatId = storageChatId(),
            localPath = file.absolutePath,
            fileName = "locked-file",
            mimeType = "application/octet-stream",
            caption = MARKER,
            thumbnailPath = null
        ).collect { event ->
            if (event is TelegramUploadEvent.Completed) uploaded = event.document
        }
        return uploaded ?: error(tr("Upload to Telegram didn't finish. Nothing was changed."))
    }

    private suspend fun downloadBytes(doc: RemoteDocument): ByteArray? {
        val temp = downloadToTemp(doc) ?: return null
        return try {
            withContext(Dispatchers.IO) { temp.readBytes() }
        } finally {
            temp.delete()
        }
    }

    private suspend fun downloadToTemp(doc: RemoteDocument): File? {
        var localPath: String? = null
        telegramClient.downloadDocument(doc.remoteFileId).collect { event ->
            if (event is TelegramDownloadEvent.Completed) localPath = event.localPath
        }
        val source = localPath?.let(::File)?.takeIf { it.exists() } ?: return null
        val copy = File(vaultTempDir(), "dl-${UUID.randomUUID()}")
        withContext(Dispatchers.IO) { source.copyTo(copy, overwrite = true) }
        runCatching { telegramClient.deleteLocalCopy(doc.remoteFileId) }
        return copy
    }

    // ------------------------------------------------------------------ misc

    private fun vaultTempDir(): File =
        File(storagePaths.cacheDir, "hidden-vault").apply { mkdirs() }

    /** Wipes decrypted temp files (call when the vault locks). M11-safe. */
    fun wipeTemp() {
        if (activeOps > 0) {
            wipePending = true
            return
        }
        runCatching { File(storagePaths.cacheDir, "hidden-vault").deleteRecursively() }
    }

    private fun maybeWipeTemp() {
        if (wipePending && activeOps == 0) {
            wipePending = false
            runCatching { File(storagePaths.cacheDir, "hidden-vault").deleteRecursively() }
        }
    }

    private suspend fun deviceId(): String {
        dataStore.data.first()[DEVICE_ID]?.let { return it }
        val id = UUID.randomUUID().toString()
        dataStore.edit { it[DEVICE_ID] = id }
        return id
    }

    private fun normalizeCode(code: String): String {
        val raw = code.uppercase().filter { it.isLetterOrDigit() }
        return if (raw.length == 20) raw.chunked(5).joinToString("-") else code.trim()
    }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private fun now() = System.currentTimeMillis()

    private fun publicKeyKey(userId: Long) =
        stringPreferencesKey("hidden_vault_public_$userId")
    private fun privPinKey(userId: Long) =
        stringPreferencesKey("hidden_vault_priv_pin_$userId")
    private fun privBioKey(userId: Long) =
        stringPreferencesKey("hidden_vault_priv_bio_$userId")
    private fun cloudVaultKey(userId: Long) =
        booleanPreferencesKey("hidden_cloud_vault_$userId")
    private fun pendingPayloadKey(userId: Long) =
        stringPreferencesKey("hidden_vault_pending_payload_$userId")
    private fun pendingPlainDeleteKey(userId: Long) =
        stringSetPreferencesKey("hidden_vault_pending_plain_delete_$userId")
    private fun pendingOrphanKey(userId: Long) =
        stringSetPreferencesKey("hidden_vault_pending_orphan_$userId")
    private fun tombstonedKey(userId: Long) =
        stringSetPreferencesKey("hidden_vault_tombstoned_$userId")

    companion object {
        /** Same generic caption for every vault document (M9). */
        const val MARKER = "#megh-locked"
        /** ManifestCodec's encrypted-caption prefix (content-key proof). */
        private const val ENCRYPTED_MANIFEST_PREFIX = "tde1:"
        private val MAGIC = byteArrayOf(0x4D, 0x47, 0x56, 0x31) // "MGV1"
        private const val PAGE_SIZE = 100
        private const val MAX_PAGES = 200
        private const val MAX_VAULT_BYTES = 1_900_000_000L
        private const val MAX_INDEX_BYTES = 64L * 1024
        private const val PIN_KDF_ITERATIONS = 310_000
        private const val IV_LENGTH = 12
        private val DEVICE_ID = stringPreferencesKey("hidden_vault_device_id")
    }
}
