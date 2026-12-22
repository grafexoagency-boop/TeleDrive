package com.drdisagree.teledrive.presentation.security

import com.drdisagree.teledrive.presentation.common.tr

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.drdisagree.teledrive.core.crypto.CryptoKeys
import com.drdisagree.teledrive.core.crypto.StreamCrypto
import com.drdisagree.teledrive.domain.model.AppLanguageState
import java.security.MessageDigest
import com.drdisagree.teledrive.core.crypto.HiddenKeyPayload
import com.drdisagree.teledrive.core.crypto.WrappedKeyRepository
import com.drdisagree.teledrive.core.security.recovery.DecryptAuthorization
import com.drdisagree.teledrive.core.security.recovery.MaskedGmail
import com.drdisagree.teledrive.core.security.recovery.OtpEntry
import com.drdisagree.teledrive.core.security.recovery.PendingRecovery
import com.drdisagree.teledrive.core.security.recovery.RecoveryAvailability
import com.drdisagree.teledrive.core.security.recovery.RecoveryBackend
import com.drdisagree.teledrive.core.security.recovery.RecoveryKeyRelease
import com.drdisagree.teledrive.core.security.recovery.RecoveryPreflight
import com.drdisagree.teledrive.core.security.recovery.RecoveryPurpose
import com.drdisagree.teledrive.core.security.recovery.RecoveryRequest
import com.drdisagree.teledrive.core.security.recovery.RecoveryServerPin
import com.drdisagree.teledrive.core.security.recovery.RecoverySetupStatus
import com.drdisagree.teledrive.core.security.recovery.RecoveryUnavailableException
import com.drdisagree.teledrive.core.security.recovery.RecoveryVerificationException
import com.drdisagree.teledrive.core.security.recovery.TotpEnrollment
import com.drdisagree.teledrive.core.telegram.TelegramAuthState
import com.drdisagree.teledrive.core.telegram.TelegramClient
import com.drdisagree.teledrive.domain.repository.SettingsRepository
import com.drdisagree.teledrive.presentation.applock.GochaoLock
import com.drdisagree.teledrive.presentation.hidden.HiddenVaultRepository
import com.drdisagree.teledrive.presentation.onboarding.BrandConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import java.math.BigInteger
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.KeyFactory
import java.security.KeyPairGenerator
import java.security.SecureRandom
import java.security.interfaces.ECPublicKey
import java.security.spec.ECGenParameterSpec
import java.security.spec.ECParameterSpec
import java.security.spec.ECPoint
import java.security.spec.ECPublicKeySpec
import java.security.spec.PKCS8EncodedKeySpec
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyAgreement
import javax.crypto.Mac
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Deep-link inbox for Firebase email-link returns
 * (meghdrive://recovery-email-link?oobCode=..&state=..&session=..).
 * MainActivity offers the parsed params here; the backend consumes them
 * only for the matching live session. Params are never logged/persisted.
 */
object RecoveryEmailLinkInbox {
    val pending = MutableStateFlow<Map<String, String>?>(null)
    fun offer(params: Map<String, String>) {
        if (params["oobCode"].isNullOrBlank()) return
        pending.value = params
    }
}

/**
 * Live [RecoveryBackend] against the deployed recovery Worker.
 *
 * Fail-closed throughout: no fake sends/verifications, server public key
 * pinned ([RecoveryServerPin]), plain keys never leave the device at
 * enrollment (random Recovery Key wraps Hidden payload + Encrypt content
 * key; Recovery Key is ECIES-escrowed to the pinned server key), release
 * only after Gmail + Telegram + Authenticator and the 24-hour wait.
 * Sessions (enrollment/challenge ids, status token, device private key)
 * persist in DataStore so the 24-hour wait survives process death.
 */
class HttpRecoveryBackend(
    private val dataStore: DataStore<Preferences>,
    private val telegramClient: TelegramClient,
    private val hiddenVault: HiddenVaultRepository,
    private val wrappedKeys: WrappedKeyRepository,
    private val gochaoLock: GochaoLock,
    private val settingsRepository: SettingsRepository,
) : RecoveryBackend {

    override val availability: RecoveryAvailability =
        if (BrandConfig.hasFirebase) {
            RecoveryAvailability.Available
        } else {
            RecoveryAvailability.Unavailable(
                tr("Recovery setup is not available yet. Hidden files and encrypted uploads cannot be turned on until it is ready.")
            )
        }

    override val gmailOtpSenderLabel: String = "Megh Drive <grafexoagency@gmail.com>"
    override val telegramBotUsername: String = "meghdrive_recovery_bot"

    /** Last confirmed recovery status: Hidden shows its first screen
     *  from this at once, then refreshes in the background. */
    @Volatile var cachedSetupStatus: RecoverySetupStatus? = null
        private set
    @Volatile private var cachedSetupUserId: Long? = null
    @Volatile private var cachedSetupAtMs: Long = 0L

    private fun cacheSetupStatus(userId: Long, status: RecoverySetupStatus) {
        cachedSetupStatus = status
        cachedSetupUserId = userId
        cachedSetupAtMs = System.currentTimeMillis()
    }

    /** Cached status only for the account it belongs to (account
     *  switch: the old account's Ready/masked Gmail must not seed the
     *  new account's Hidden/Security screen). */
    fun cachedSetupStatusFor(userId: Long?): RecoverySetupStatus? =
        cachedSetupStatus?.takeIf { userId != null && cachedSetupUserId == userId }

    @Volatile
    private var botDeepLink: String? = null
    override val telegramBotDeepLink: String? get() = botDeepLink

    private val json = Json { ignoreUnknownKeys = true }
    private val random = SecureRandom()
    private val lock = Mutex()

    // In-memory only: TOTP secret must never persist; link-verified flags.
    @Volatile private var totpCache: Pair<String, TotpEnrollment>? = null
    // One-time Authenticator re-setup enrollment, keyed by challengeId.
    // In-memory only, like totpCache: the secret must never persist.
    @Volatile private var totpResetCache: Pair<String, TotpEnrollment>? = null
    private val linkVerified = mutableSetOf<RecoveryPurpose>()

    private var idToken: String? = null
    private var tokenValidUntil = 0L

    private val streamCrypto = StreamCrypto()
    private val backgroundScope =
        CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** Set when the escrowed recovery key does not match the current
     *  vault and this phone could not repair it; screens show it in
     *  their existing message area. Null = no known problem. */
    val escrowWarning = MutableStateFlow<String?>(null)
    @Volatile private var lastEscrowCheckAtMs = 0L
    @Volatile private var lastEscrowCheckKey: String? = null

    private fun languageCode(): String = AppLanguageState.current.code

    // Session secrets (enrollment/challenge secret, status token,
    // device private key) are stored wrapped by a Keystore-backed key,
    // never plain in DataStore. Legacy plain values are read once and
    // rewritten wrapped on the next save.
    private suspend fun wrapSecret(plain: String?): String? {
        if (plain == null) return null
        val key = withContext(Dispatchers.IO) {
            wrappedKeys.getOrCreate("recovery_session_wrap")
        }
        val sealed = streamCrypto.encryptBytes(
            key, plain.toByteArray(Charsets.UTF_8)
        )
        return "v2:" + Base64.getEncoder().encodeToString(sealed)
    }

    private suspend fun unwrapSecret(stored: String?): String? {
        if (stored == null) return null
        if (!stored.startsWith("v2:")) return stored // legacy plain
        val key = withContext(Dispatchers.IO) {
            runCatching { wrappedKeys.get("recovery_session_wrap") }
                .getOrNull()
        } ?: return null
        val sealed = runCatching {
            Base64.getDecoder().decode(stored.removePrefix("v2:"))
        }.getOrNull() ?: return null
        val plain = runCatching { streamCrypto.decryptBytes(key, sealed) }
            .getOrNull() ?: return null
        return String(plain, Charsets.UTF_8)
    }

    // ------------------------------------------------------------ sessions

    private data class EnrollSession(
        val enrollmentId: String,
        val email: String,
        val secret: String,
        val botLink: String?,
        /** Account that started setup; another account must never
         *  resume it after a logout/login switch. */
        val telegramId: Long? = null,
    )

    private data class ChallengeSession(
        val challengeId: String,
        /** Telegram account this challenge was started for. A session
         *  saved under another account (logout/login switch) must never
         *  be reused: its codes go to the other account / nowhere. */
        val telegramId: Long? = null,
        val statusToken: String,
        val secret: String,
        val email: String?,
        val devicePrivatePkcs8B64: String?,
        val telegramSentAt: Long,
        val emailVerified: Boolean = false,
        /**
         * Cached gate marker: "started" (codes not verified yet) or
         * "waiting" (verified, 24-hour timer running). Null only for
         * challenges saved before this marker existed — their state
         * must be confirmed with the server, never guessed, or the
         * setup/Restore screen flashes before the timer.
         */
        val waitState: String? = null,
        val waitReadyAtEpochMs: Long? = null,
        val waitServerNowEpochMs: Long? = null,
        val waitDeviceNowEpochMs: Long? = null,
        val waitGmailWarningSent: Boolean = false,
        val waitTelegramWarningSent: Boolean = false,
    )

    /** In-memory gate for the first frame; account id it belongs to. */
    @Volatile
    private var cachedGate: Pair<Long?, PendingRecovery>? = null

    init {
        // Account switch: drop every in-memory trace of the previous
        // account (setup status, gate, TOTP/link state, tokens) so
        // the next account never flashes the old recovery state.
        // Persisted sessions are owner-checked where they are loaded.
        CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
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
                        cachedSetupStatus = null
                        cachedSetupUserId = null
                        cachedSetupAtMs = 0L
                        cachedGate = null
                        totpCache = null
                        totpResetCache = null
                        linkVerified.clear()
                        botDeepLink = null
                        idToken = null
                        tokenValidUntil = 0L
                    }
                    else -> Unit
                }
            }
        }
    }

    private fun ChallengeSession.toGate(): PendingRecovery? = when {
        waitState == "waiting" && waitReadyAtEpochMs != null -> PendingRecovery.Waiting(
            RecoveryRequest(
                requestId = challengeId,
                readyAtEpochMs = waitReadyAtEpochMs,
                serverNowEpochMs = waitServerNowEpochMs
                    ?: System.currentTimeMillis(),
                gmailWarningSent = waitGmailWarningSent,
                telegramWarningSent = waitTelegramWarningSent,
            ),
            deviceNowAtResponseMs = waitDeviceNowEpochMs
                ?: System.currentTimeMillis(),
        )
        waitState == "started" -> PendingRecovery.NotVerified
        else -> null
    }

    private suspend fun currentTelegramId(): Long? =
        runCatching { telegramClient.getCurrentUser().id }.getOrNull()

    private suspend fun loadEnroll(): EnrollSession? {
        val prefs = dataStore.data.first()
        val id = prefs[ENROLL_ID] ?: return null
        val email = prefs[ENROLL_EMAIL] ?: return null
        val secret = unwrapSecret(prefs[ENROLL_SECRET]) ?: return null
        val link = prefs[ENROLL_BOT_LINK]
        val owner = prefs[ENROLL_TG_ID]?.toLongOrNull()
        val current = currentTelegramId()
        if (owner != null && current != null && owner != current) {
            // Previous account's setup session: clean it up instead
            // of letting the next account resume it.
            saveEnroll(null)
            return null
        }
        botDeepLink = link
        return EnrollSession(id, email, secret, link, owner)
    }

    private suspend fun saveEnroll(session: EnrollSession?) {
        botDeepLink = session?.botLink
        val owner = session?.telegramId ?: currentTelegramId()
        val wrappedSecret = wrapSecret(session?.secret)
        dataStore.edit { prefs ->
            if (session == null) {
                prefs.remove(ENROLL_ID); prefs.remove(ENROLL_EMAIL)
                prefs.remove(ENROLL_SECRET); prefs.remove(ENROLL_BOT_LINK)
                prefs.remove(ENROLL_TG_ID)
            } else {
                prefs[ENROLL_ID] = session.enrollmentId
                prefs[ENROLL_EMAIL] = session.email
                prefs[ENROLL_SECRET] = wrappedSecret ?: session.secret
                if (owner != null) {
                    prefs[ENROLL_TG_ID] = owner.toString()
                } else {
                    prefs.remove(ENROLL_TG_ID)
                }
                if (session.botLink != null) {
                    prefs[ENROLL_BOT_LINK] = session.botLink
                } else {
                    prefs.remove(ENROLL_BOT_LINK)
                }
            }
        }
    }

    private fun challengeKeys(purpose: RecoveryPurpose) = when (purpose) {
        RecoveryPurpose.FORGOT_PASSWORD -> "recovery"
        RecoveryPurpose.DECRYPT_OLD_FILES -> "decrypt"
        RecoveryPurpose.CHANGE_GMAIL -> "change"
        RecoveryPurpose.SETUP -> "setup"
    }

    private suspend fun loadChallenge(purpose: RecoveryPurpose): ChallengeSession? {
        val k = challengeKeys(purpose)
        val prefs = dataStore.data.first()
        val id = prefs[stringPreferencesKey("rec_${k}_id")] ?: return null
        val token = unwrapSecret(prefs[stringPreferencesKey("rec_${k}_token")])
            ?: return null
        val secret = unwrapSecret(prefs[stringPreferencesKey("rec_${k}_secret")])
            ?: return null
        val session = ChallengeSession(
            challengeId = id,
            telegramId = prefs[stringPreferencesKey("rec_${k}_tg_id")]
                ?.toLongOrNull(),
            statusToken = token,
            secret = secret,
            email = prefs[stringPreferencesKey("rec_${k}_email")],
            devicePrivatePkcs8B64 = unwrapSecret(
                prefs[stringPreferencesKey("rec_${k}_device")]
            ),
            telegramSentAt = prefs[stringPreferencesKey("rec_${k}_tg_at")]
                ?.toLongOrNull() ?: 0L,
            emailVerified = prefs[stringPreferencesKey("rec_${k}_email_ok")] == "1",
            waitState = prefs[stringPreferencesKey("rec_${k}_wait_state")],
            waitReadyAtEpochMs = prefs[stringPreferencesKey("rec_${k}_wait_ready")]
                ?.toLongOrNull(),
            waitServerNowEpochMs = prefs[stringPreferencesKey("rec_${k}_wait_server")]
                ?.toLongOrNull(),
            waitDeviceNowEpochMs = prefs[stringPreferencesKey("rec_${k}_wait_device")]
                ?.toLongOrNull(),
            waitGmailWarningSent =
                prefs[stringPreferencesKey("rec_${k}_wait_gmail")] == "1",
            waitTelegramWarningSent =
                prefs[stringPreferencesKey("rec_${k}_wait_tg")] == "1",
        )
        // Owner check on EVERY load, not only liveChallenge: a
        // persisted recovery/decrypt/change session of the previous
        // account is cleaned up and never usable by the next sign-in.
        // Same account signing back in keeps its timer/session.
        val current = currentTelegramId()
        if (session.telegramId != null && current != null &&
            session.telegramId != current
        ) {
            saveChallenge(purpose, null)
            return null
        }
        return session
    }

    private suspend fun saveChallenge(purpose: RecoveryPurpose, s: ChallengeSession?) {
        // Keep the first-frame gate in step with what is persisted:
        // a cleared forgot-password challenge means no timer, a saved
        // marker means timer / not-verified, a legacy session with no
        // marker means unknown (must ask the server, never guess).
        if (purpose == RecoveryPurpose.FORGOT_PASSWORD) {
            cachedGate = when {
                s == null -> null to PendingRecovery.None
                else -> s.toGate()?.let { s.telegramId to it }
            }
        }
        val k = challengeKeys(purpose)
        val wrappedToken = wrapSecret(s?.statusToken)
        val wrappedSecret = wrapSecret(s?.secret)
        val wrappedDevice = wrapSecret(s?.devicePrivatePkcs8B64)
        dataStore.edit { prefs ->
            val keys = listOf(
                "id", "token", "secret", "email", "device", "tg_at", "email_ok", "tg_id",
                "wait_state", "wait_ready", "wait_server", "wait_device",
                "wait_gmail", "wait_tg"
            )
            if (s == null) {
                keys.forEach { prefs.remove(stringPreferencesKey("rec_${k}_$it")) }
            } else {
                prefs[stringPreferencesKey("rec_${k}_id")] = s.challengeId
                if (s.telegramId != null) {
                    prefs[stringPreferencesKey("rec_${k}_tg_id")] =
                        s.telegramId.toString()
                } else {
                    prefs.remove(stringPreferencesKey("rec_${k}_tg_id"))
                }
                prefs[stringPreferencesKey("rec_${k}_token")] =
                    wrappedToken ?: s.statusToken
                prefs[stringPreferencesKey("rec_${k}_secret")] =
                    wrappedSecret ?: s.secret
                prefs[stringPreferencesKey("rec_${k}_tg_at")] = s.telegramSentAt.toString()
                prefs[stringPreferencesKey("rec_${k}_email_ok")] =
                    if (s.emailVerified) "1" else "0"
                if (s.email != null) {
                    prefs[stringPreferencesKey("rec_${k}_email")] = s.email
                } else {
                    prefs.remove(stringPreferencesKey("rec_${k}_email"))
                }
                if (s.devicePrivatePkcs8B64 != null) {
                    prefs[stringPreferencesKey("rec_${k}_device")] =
                        wrappedDevice ?: s.devicePrivatePkcs8B64
                } else {
                    prefs.remove(stringPreferencesKey("rec_${k}_device"))
                }
                fun putLong(key: String, value: Long?) {
                    if (value != null) {
                        prefs[stringPreferencesKey("rec_${k}_$key")] = value.toString()
                    } else {
                        prefs.remove(stringPreferencesKey("rec_${k}_$key"))
                    }
                }
                if (s.waitState != null) {
                    prefs[stringPreferencesKey("rec_${k}_wait_state")] = s.waitState
                } else {
                    prefs.remove(stringPreferencesKey("rec_${k}_wait_state"))
                }
                putLong("wait_ready", s.waitReadyAtEpochMs)
                putLong("wait_server", s.waitServerNowEpochMs)
                putLong("wait_device", s.waitDeviceNowEpochMs)
                prefs[stringPreferencesKey("rec_${k}_wait_gmail")] =
                    if (s.waitGmailWarningSent) "1" else "0"
                prefs[stringPreferencesKey("rec_${k}_wait_tg")] =
                    if (s.waitTelegramWarningSent) "1" else "0"
            }
        }
    }

    /** Persist a verified wait so reopening shows the timer at once. */
    private suspend fun rememberWaiting(
        purpose: RecoveryPurpose,
        session: ChallengeSession,
        request: RecoveryRequest,
    ): PendingRecovery.Waiting {
        val deviceNow = System.currentTimeMillis()
        // Never resurrect a session that was cancelled/cleared while
        // the status check was in flight.
        if (loadChallenge(purpose)?.challengeId != session.challengeId) {
            return PendingRecovery.Waiting(request, deviceNow)
        }
        saveChallenge(
            purpose,
            session.copy(
                waitState = "waiting",
                waitReadyAtEpochMs = request.readyAtEpochMs,
                waitServerNowEpochMs = request.serverNowEpochMs,
                waitDeviceNowEpochMs = deviceNow,
                waitGmailWarningSent = request.gmailWarningSent,
                waitTelegramWarningSent = request.telegramWarningSent,
            )
        )
        return PendingRecovery.Waiting(request, deviceNow)
    }

    /** Clear only if [challengeId] is still the saved challenge, so a
     *  late status check never wipes a fresh challenge. */
    private suspend fun clearChallengeIfCurrent(challengeId: String) {
        if (loadChallenge(RecoveryPurpose.FORGOT_PASSWORD)
                ?.challengeId == challengeId
        ) {
            saveChallenge(RecoveryPurpose.FORGOT_PASSWORD, null)
        }
    }

    private suspend fun telegramId(): Long =
        runCatching { telegramClient.getCurrentUser().id }.getOrNull()
            ?: throw RecoveryVerificationException(
                tr("Connect Telegram first, then use recovery setup.")
            )

    // ------------------------------------------------------------ HTTP

    private suspend fun post(
        path: String,
        body: JsonObject,
        bearer: String? = null,
    ): JsonObject {
        val (code, text) = request("POST", RecoveryServerPin.BASE_URL + path, body.toString(), bearer)
        val obj = runCatching { json.parseToJsonElement(text) as? JsonObject }.getOrNull()
        if (code in 200..299 && obj?.bool("ok") == true) return obj
        throw mapError(obj?.str("error"), code)
    }

    private suspend fun get(path: String): JsonObject {
        val (code, text) = request("GET", RecoveryServerPin.BASE_URL + path, null, null)
        val obj = runCatching { json.parseToJsonElement(text) as? JsonObject }.getOrNull()
        if (code in 200..299 && obj?.bool("ok") == true) return obj
        throw mapError(obj?.str("error"), code)
    }

    private fun mapError(error: String?, httpCode: Int): Exception = when (error) {
        "not_configured", "email_link_unavailable" -> RecoveryUnavailableException(
            tr("Recovery setup is not available yet. Please try again later.")
        )
        "verification_failed", "invalid_cancel_token", "unauthorized" ->
            RecoveryVerificationException(tr("That code is not correct. Check and try again."))
        // Server sends this only after the Gmail + Telegram codes
        // already passed, so naming the Authenticator leaks nothing
        // and stops the "all codes correct but it fails" loop when
        // the Authenticator entry is an old/replaced secret.
        "totp_failed" -> RecoveryVerificationException(
            tr("The Authenticator code is not correct. Wait for a new code, or check the Megh Drive entry in your Authenticator app.")
        )
        "otp_expired", "expired", "email_link_expired" ->
            RecoveryVerificationException(tr("That code has expired. Send a new code."))
        "locked" -> RecoveryVerificationException(
            tr("Too many wrong tries. Wait a while, then start again.")
        )
        "rate_limited" -> RecoveryVerificationException(
            tr("Please wait a minute before sending another code.")
        )
        "telegram_not_bound" -> RecoveryVerificationException(
            tr("Open the Megh Drive bot in Telegram and tap Start first, then come back.")
        )
        "telegram_account_mismatch" -> RecoveryVerificationException(
            tr("Recovery was set up for a different Telegram account. Open the bot with the Telegram account you use in Megh Drive.")
        )
        "already_enrolled" -> RecoveryVerificationException(
            tr("Recovery is already set up for this Telegram account.")
        )
        "already_pending" -> RecoveryVerificationException(
            tr("A recovery is already waiting. Cancel it first, or wait for it to finish.")
        )
        "totp_reset_used" -> RecoveryVerificationException(
            tr("Authenticator was already set up again once. It cannot be changed again.")
        )
        "same_email" -> RecoveryVerificationException(
            tr("That is already your recovery Gmail. Enter a different one.")
        )
        "invalid_blob" -> RecoveryVerificationException(
            tr("Your recovery key could not be verified. Unlock Hidden files and try again.")
        )
        "invalid_email", "invalid_input" ->
            RecoveryVerificationException(tr("Check the Gmail address and try again."))
        "too_early" -> RecoveryVerificationException(
            tr("The 24-hour safety wait is not finished yet.")
        )
        "email_send_failed" -> RecoveryVerificationException(
            tr("The email could not be sent. Check your connection and try again.")
        )
        "telegram_send_failed" -> RecoveryVerificationException(
            tr("The Telegram code could not be sent. Open the bot, tap Start, and try again.")
        )
        "wrong_server_key", "invalid_state", "not_found" ->
            RecoveryVerificationException(tr("This session has ended. Please start again."))
        else -> RecoveryVerificationException(
            if (httpCode == 0) {
                tr("No connection. Check your internet and try again.")
            } else {
                tr("Something went wrong. Please try again.")
            }
        )
    }.let { e ->
        // Keep the worker code for session handling (dead-session
        // cleanup); the user only ever sees the message above.
        if (e is RecoveryVerificationException && e.serverCode == null) {
            RecoveryVerificationException(e.message ?: "", error)
        } else {
            e
        }
    }

    private suspend fun request(
        method: String,
        url: String,
        body: String?,
        bearer: String?,
        contentType: String = "application/json",
    ): Pair<Int, String> = withContext(Dispatchers.IO) {
        val connection = try {
            URL(url).openConnection() as HttpURLConnection
        } catch (e: Exception) {
            return@withContext 0 to ""
        }
        try {
            connection.requestMethod = method
            connection.connectTimeout = TIMEOUT_MS
            connection.readTimeout = TIMEOUT_MS
            connection.setRequestProperty("Content-Type", contentType)
            if (bearer != null) connection.setRequestProperty("Authorization", "Bearer $bearer")
            if (body != null) {
                connection.doOutput = true
                connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            code to (stream?.bufferedReader()?.use { it.readText() } ?: "")
        } catch (e: Exception) {
            0 to ""
        } finally {
            connection.disconnect()
        }
    }

    /** Anonymous Firebase ID token, sharing ProBackend's refresh token. */
    private suspend fun firebaseToken(): String = lock.withLock {
        val cached = idToken
        if (cached != null && System.currentTimeMillis() < tokenValidUntil) return@withLock cached
        if (!BrandConfig.hasFirebase) {
            throw RecoveryUnavailableException(tr("Recovery setup is not available yet."))
        }
        val key = BrandConfig.firebaseApiKey
        var reply: JsonObject? = null
        val saved = dataStore.data.first()[REFRESH_TOKEN]
        if (saved != null) {
            val form = "grant_type=refresh_token&refresh_token=" +
                URLEncoder.encode(saved, "UTF-8")
            val (code, text) = request(
                "POST", "https://securetoken.googleapis.com/v1/token?key=$key",
                form, null, "application/x-www-form-urlencoded"
            )
            if (code in 200..299) {
                reply = runCatching { json.parseToJsonElement(text) as? JsonObject }.getOrNull()
            }
        }
        if (reply == null) {
            val (code, text) = request(
                "POST", "https://identitytoolkit.googleapis.com/v1/accounts:signUp?key=$key",
                """{"returnSecureToken":true}""", null
            )
            if (code !in 200..299) throw mapError(null, code)
            reply = json.parseToJsonElement(text) as JsonObject
        }
        val fresh = reply.pick("id_token", "idToken") ?: throw mapError(null, 0)
        val refresh = reply.pick("refresh_token", "refreshToken")
        val seconds = reply.pick("expires_in", "expiresIn")?.toLongOrNull() ?: 3600L
        if (refresh != null) dataStore.edit { it[REFRESH_TOKEN] = refresh }
        idToken = fresh
        tokenValidUntil = System.currentTimeMillis() + (seconds - 120).coerceAtLeast(60) * 1000
        fresh
    }

    private suspend fun verifyServerPin() {
        val obj = get("/v1/server-key")
        val keyId = obj.str("keyId").orEmpty()
        val jwk = obj["publicJwk"] as? JsonObject
        val x = jwk?.str("x").orEmpty()
        val y = jwk?.str("y").orEmpty()
        if (!RecoveryServerPin.matches(keyId, x, y)) {
            throw RecoveryUnavailableException(
                tr("Recovery setup is not available yet. Please try again later.")
            )
        }
    }

    // ------------------------------------------------------------ status

    /**
     * Last known recovery state from disk only (no network), or null
     * when nothing was ever confirmed for this account. Screens render
     * this at once so Security never flashes "Set up recovery" before
     * flipping to Ready; [setupStatus] then refreshes silently.
     */
    suspend fun persistedSetupStatus(userIdHint: Long? = null): RecoverySetupStatus? {
        val userId = userIdHint
            ?: runCatching { telegramClient.getCurrentUser().id }.getOrNull()
            ?: return cachedSetupStatus?.takeIf { cachedSetupUserId != null }
        val prefs = dataStore.data.first()
        val complete = prefs[statusCompleteKey(userId)]
            ?: return cachedSetupStatus?.takeIf { cachedSetupUserId == userId }
        return RecoverySetupStatus(
            complete = complete == "1",
            maskedGmail = prefs[statusMaskedKey(userId)]
        ).also { cacheSetupStatus(userId, it) }
    }

    /**
     * Heal phones stuck by the old enable-encryption path: Encrypt on
     * via completed recovery setup, but keyBackupCreated left false,
     * so the upload pipeline fail-closed every upload forever. The
     * escrow made at setup holds the content key, so the flag is
     * truthful here. Only that exact stuck state is touched; a
     * pending recovery-code backup still blocks as before.
     */
    private suspend fun healEncryptBackupFlag() {
        runCatching {
            val prefs = settingsRepository.preferences.first()
            if (prefs.encryptFiles && !prefs.keyBackupCreated &&
                !prefs.recoveryBackupPending
            ) {
                settingsRepository.update { it.copy(keyBackupCreated = true) }
            }
        }
    }

    private fun sha256Hex(text: String): String =
        MessageDigest.getInstance("SHA-256")
            .digest(text.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }

    private fun sha256Hex(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes)
            .joinToString("") { "%02x".format(it) }

    /**
     * Ahead-of-time escrow health-check + repair, run while Hidden is
     * unlocked (setup status, setup complete, recovery finish) so a
     * stale escrow is fixed then, not discovered after a 24-hour wait.
     * Returns true = escrow matches the current vault, false = known
     * mismatch that could not be repaired here (warning set), null =
     * cannot check now (locked / offline / old worker).
     */
    private suspend fun checkEscrowHealthAndRepair(
        force: Boolean = false,
        proofChallenge: ChallengeSession? = null,
        proofEnrollmentId: String? = null,
    ): Boolean? {
        val userId = currentTelegramId() ?: return null
        val payload = hiddenVault.unlockedPayload(userId) ?: return null
        val checkKey = "$userId:${payload.publicKey}"
        val nowMs = System.currentTimeMillis()
        if (!force && lastEscrowCheckKey == checkKey &&
            nowMs - lastEscrowCheckAtMs < ESCROW_CHECK_THROTTLE_MS
        ) {
            return escrowWarning.value == null
        }
        lastEscrowCheckKey = checkKey
        lastEscrowCheckAtMs = nowMs
        val contentKey = withContext(Dispatchers.IO) {
            runCatching { wrappedKeys.get(CryptoKeys.CONTENT) }.getOrNull()
        }
        val bearer = runCatching { firebaseToken() }.getOrNull()
        fun proofFields(builder: kotlinx.serialization.json.JsonObjectBuilder) {
            with(builder) {
                put("telegramId", userId.toString())
                put("language", languageCode())
                if (proofChallenge != null) {
                    put("challengeId", proofChallenge.challengeId)
                    put("statusToken", proofChallenge.statusToken)
                }
                if (proofEnrollmentId != null) {
                    put("enrollmentId", proofEnrollmentId)
                }
            }
        }
        val health = try {
            post("/v1/escrow/health", buildJsonObject {
                proofFields(this)
                put("hiddenPublicKeyHash", sha256Hex(payload.publicKey))
                put(
                    "contentKeyHash",
                    contentKey?.let { sha256Hex(it) } ?: ""
                )
            }, bearer = bearer)
        } catch (e: Exception) {
            // Old worker (no endpoint) / offline: unknown, not a
            // mismatch. Never warn or repair on a guess.
            if ((e as? RecoveryVerificationException)?.serverCode in
                setOf("not_found", "unauthorized")
            ) {
                // Unauthorized health may still repair via same-vault
                // signature below; not_found means old worker.
                if ((e as RecoveryVerificationException).serverCode == "not_found") {
                    return null
                }
            } else {
                return null
            }
            null
        }
        if (health != null && health.bool("authorized") == true &&
            health.bool("escrowValid") == true &&
            health.bool("hiddenMatches") == true &&
            (contentKey == null || health.bool("contentMatches") == true)
        ) {
            escrowWarning.value = null
            return true
        }
        if (health != null && health.bool("authorized") == true &&
            health.bool("enrolled") != true
        ) {
            return null
        }
        // Mismatch (or health unauthorized: same-vault signature may
        // still repair). Never overwrite a good escrowed content key
        // with a local key that provably cannot open cloud files, or
        // with a dummy when no local content key exists.
        val keepContent = contentKey == null ||
            hiddenVault.contentKeyOpensCloud(contentKey) == false
        val blobs = RecoveryCrypto.buildEnrollmentBlobs(
            hiddenPayloadJson = Json.encodeToString(
                HiddenKeyPayload.serializer(), payload
            ),
            encryptContentKey = contentKey ?: ByteArray(32),
            aadId = userId.toString(),
        )
        val timestamp = System.currentTimeMillis()
        val signature = hiddenVault.signEscrowRepair(userId, timestamp)
        return try {
            verifyServerPin()
            post("/v1/escrow/repair", buildJsonObject {
                proofFields(this)
                put("serverKeyId", RecoveryServerPin.KEY_ID)
                put("escrowBlob", blobs.escrowBlob)
                put("wrappedKeysBlob", blobs.wrappedKeysBlob)
                put("keepContentKey", keepContent)
                if (signature != null) {
                    put("signature", signature)
                    put("signatureTimestamp", timestamp)
                }
            }, bearer = bearer)
            escrowWarning.value = null
            true
        } catch (e: Exception) {
            val code = (e as? RecoveryVerificationException)?.serverCode
            if (code == "not_found") return null
            if (code == "unauthorized") {
                escrowWarning.value = tr(
                    "Your recovery key does not match your current Hidden vault, and this phone could not repair it. Open Megh Drive on the phone where recovery was set up, unlock Hidden files there, then check again."
                )
                false
            } else {
                null
            }
        }
    }

    override suspend fun setupStatus(): RecoverySetupStatus {
        // Unknown (Telegram user not loaded yet, right after relogin)
        // is NOT "not set up": inventing false here sent already-set-up
        // users back into setup, which then failed already_enrolled.
        // Callers runCatching this and keep their last known state.
        val userId = runCatching { telegramClient.getCurrentUser().id }.getOrNull()
            ?: throw RecoveryVerificationException(
                tr("Connect Telegram first, then use recovery setup.")
            )
        // Home + Hidden + Security each ask on open; without a short
        // cache that alone burned the worker's per-account rate limit
        // and the status flipped to "not set up" for an hour.
        cachedSetupStatus?.takeIf {
            cachedSetupUserId == userId &&
                System.currentTimeMillis() - cachedSetupAtMs < STATUS_CACHE_MS
        }?.let {
            if (it.complete) {
                healEncryptBackupFlag()
                backgroundScope.launch {
                    runCatching { checkEscrowHealthAndRepair() }
                }
            }
            return it
        }
        // Seed the in-memory cache from disk before the network call,
        // so any screen opening meanwhile shows the last known state.
        persistedSetupStatus(userId)
        loadEnroll() // refresh bot deep link for the setup screen
        val cachedMasked = dataStore.data.first()[statusMaskedKey(userId)]
        val cachedComplete = dataStore.data.first()[statusCompleteKey(userId)] == "1"
        return try {
            // Status is revealed only to the enrolling install's
            // Firebase uid; a bare telegramId proves nothing.
            val obj = post(
                "/v1/account/status",
                buildJsonObject { put("telegramId", userId.toString()) },
                bearer = runCatching { firebaseToken() }.getOrNull(),
            )
            if (obj.bool("authorized") == false) {
                // Unknown, NOT "not set up": keep any confirmed state,
                // otherwise stay unknown (callers keep last known).
                if (!cachedComplete) {
                    throw RecoveryVerificationException(
                        tr("Connect Telegram first, then use recovery setup."),
                        "status_unauthorized",
                    )
                }
                healEncryptBackupFlag()
                backgroundScope.launch {
                    runCatching { checkEscrowHealthAndRepair() }
                }
                return RecoverySetupStatus(
                    complete = true, maskedGmail = cachedMasked
                ).also { cacheSetupStatus(userId, it) }
            }
            val enrolled = obj.bool("enrolled") == true
            val masked = obj.str("maskedEmail")
            dataStore.edit { prefs ->
                prefs[statusCompleteKey(userId)] = if (enrolled) "1" else "0"
                if (masked != null) {
                    prefs[statusMaskedKey(userId)] = masked
                } else {
                    prefs.remove(statusMaskedKey(userId))
                }
            }
            if (enrolled) {
                healEncryptBackupFlag()
                // Ahead-of-time escrow health-check/repair while
                // Hidden may be unlocked; never blocks the screen.
                backgroundScope.launch {
                    runCatching { checkEscrowHealthAndRepair() }
                }
            }
            RecoverySetupStatus(complete = enrolled, maskedGmail = masked)
                .also { cacheSetupStatus(userId, it) }
        } catch (e: Exception) {
            // Transient failure (offline / rate limited) proves
            // nothing. A previously confirmed complete stays complete;
            // with nothing confirmed, stay unknown (throw) instead of
            // inventing "not set up" and re-running setup.
            if (!cachedComplete) throw e
            healEncryptBackupFlag()
            RecoverySetupStatus(complete = true, maskedGmail = cachedMasked)
                .also { cacheSetupStatus(userId, it) }
        }
    }

    // ------------------------------------------------------------ Gmail

    override suspend fun sendGmailCode(gmail: String?, purpose: RecoveryPurpose) {
        when (purpose) {
            RecoveryPurpose.SETUP -> {
                // Already set up on the server: never start a second
                // enrollment. It would send codes, hand out a NEW
                // Authenticator secret (replacing the working one in
                // the user's app) and only fail at the last step.
                if (runCatching { setupStatus().complete }.getOrDefault(false)) {
                    saveEnroll(null)
                    throw RecoveryVerificationException(
                        tr("Recovery is already set up for this Telegram account."),
                        "already_enrolled",
                    )
                }
                val email = gmail?.trim()?.lowercase()
                    ?: throw RecoveryVerificationException(tr("Enter your Gmail address."))
                val existing = loadEnroll()
                if (existing != null && existing.email == email) {
                    post("/v1/enroll/resend-email", buildJsonObject {
                        put("enrollmentId", existing.enrollmentId)
                        put("emailSessionSecret", existing.secret)
                    })
                    return
                }
                val secret = newSecret()
                val obj = post(
                    "/v1/enroll/start",
                    buildJsonObject {
                        put("email", email)
                        put("emailSessionSecret", secret)
                        // Worker binds only via bot webhook from.id; this
                        // expected id lets it refuse a wrong-account bind
                        // BEFORE any account is created.
                        put("expectedTelegramId", telegramId().toString())
                        put("language", languageCode())
                    },
                    bearer = firebaseToken(),
                )
                val enrollmentId = obj.str("enrollmentId")
                    ?: throw mapError(null, 0)
                saveEnroll(EnrollSession(enrollmentId, email, secret, obj.str("botDeepLink")))
                linkVerified.remove(purpose)
            }
            RecoveryPurpose.FORGOT_PASSWORD, RecoveryPurpose.DECRYPT_OLD_FILES -> {
                // Recovery must already be set up for THIS account.
                // Starting anyway only creates a decoy challenge on
                // the server: "Code sent" shows, nothing is sent, and
                // every code then fails. Say so plainly instead.
                val status = runCatching { setupStatus() }.getOrNull()
                if (status != null && !status.complete) {
                    throw RecoveryVerificationException(
                        tr("Recovery is not set up for this Telegram account yet. Set it up first in More → Security."),
                        "not_enrolled",
                    )
                }
                val existing = liveChallenge(purpose)
                if (existing != null) {
                    try {
                        post("/v1/recovery/resend", buildJsonObject {
                            put("challengeId", existing.challengeId)
                            put("statusToken", existing.statusToken)
                            put("channel", "email")
                        })
                        refreshStaleTelegramCode(purpose, existing)
                        return
                    } catch (e: RecoveryVerificationException) {
                        if (!e.isDeadSession()) throw e
                        // Locked / superseded / cancelled / released:
                        // resending on it can never send a code again.
                        // Drop it and start one fresh challenge below
                        // instead of trapping every later tap on it.
                        saveChallenge(purpose, null)
                    }
                }
                startChallenge(purpose, email = null)
            }
            RecoveryPurpose.CHANGE_GMAIL -> {
                val email = gmail?.trim()?.lowercase()
                    ?: throw RecoveryVerificationException(tr("Enter the new Gmail address."))
                val existing = liveChallenge(purpose)
                if (existing != null && existing.email == email) {
                    try {
                        post("/v1/recovery/resend", buildJsonObject {
                            put("challengeId", existing.challengeId)
                            put("statusToken", existing.statusToken)
                            put("channel", "email")
                        })
                        refreshStaleTelegramCode(purpose, existing)
                        return
                    } catch (e: RecoveryVerificationException) {
                        if (!e.isDeadSession()) throw e
                        saveChallenge(purpose, null)
                    }
                }
                startChallenge(purpose, email = email)
            }
        }
    }

    private suspend fun startChallenge(purpose: RecoveryPurpose, email: String?) {
        val userId = telegramId()
        val secret = newSecret()
        val now = System.currentTimeMillis()
        val session = when (purpose) {
            RecoveryPurpose.CHANGE_GMAIL -> {
                val required = requiredLocalProof(userId)
                val obj = post("/v1/change-gmail/start", buildJsonObject {
                    put("telegramId", userId.toString())
                    put("language", languageCode())
                    put("newEmail", email.orEmpty())
                    put("emailSessionSecret", secret)
                    put("localProofRequired", required != null)
                })
                ChallengeSession(
                    telegramId = userId,
                    challengeId = obj.str("challengeId") ?: throw mapError(null, 0),
                    statusToken = obj.str("statusToken") ?: throw mapError(null, 0),
                    secret = secret,
                    email = email,
                    devicePrivatePkcs8B64 = null,
                    telegramSentAt = now,
                    waitState = "started",
                )
            }
            else -> {
                val device = RecoveryCrypto.generateDeviceKey()
                val obj = post("/v1/recovery/start", buildJsonObject {
                    put("telegramId", userId.toString())
                    put("language", languageCode())
                    put("emailSessionSecret", secret)
                    if (purpose == RecoveryPurpose.DECRYPT_OLD_FILES) {
                        put("purpose", "decrypt_old_files")
                    }
                    putJsonObject("devicePublicJwk") {
                        put("kty", "EC"); put("crv", "P-256")
                        put("x", device.publicX); put("y", device.publicY)
                    }
                })
                ChallengeSession(
                    telegramId = userId,
                    challengeId = obj.str("challengeId") ?: throw mapError(null, 0),
                    statusToken = obj.str("statusToken") ?: throw mapError(null, 0),
                    secret = secret,
                    email = email,
                    devicePrivatePkcs8B64 = device.privatePkcs8B64,
                    telegramSentAt = now,
                    waitState = "started",
                )
            }
        }
        saveChallenge(purpose, session)
        linkVerified.remove(purpose)
    }

    /** Saved challenge only if it belongs to the signed-in account. */
    private suspend fun liveChallenge(purpose: RecoveryPurpose): ChallengeSession? {
        val session = loadChallenge(purpose) ?: return null
        val userId = runCatching { telegramClient.getCurrentUser().id }.getOrNull()
        if (session.telegramId != null && userId != null &&
            session.telegramId != userId
        ) {
            saveChallenge(purpose, null)
            return null
        }
        return session
    }

    private fun RecoveryVerificationException.isDeadSession(): Boolean =
        serverCode in setOf("invalid_state", "not_found", "expired", "locked")

    /**
     * Resending only the Gmail code on a reused challenge left the
     * Telegram code from the original start in place: expired after
     * 30 minutes, yet it is still the newest code in the bot chat, so
     * entering it (correct-looking) failed verification. When the
     * Telegram code is near/past expiry, resend it together with the
     * Gmail code. A failed refresh never blocks the Gmail send: the
     * user can still tap Send Telegram code, which surfaces errors.
     */
    private suspend fun refreshStaleTelegramCode(
        purpose: RecoveryPurpose,
        session: ChallengeSession,
    ) {
        val ageMs = System.currentTimeMillis() - session.telegramSentAt
        if (session.telegramSentAt > 0 && ageMs < TELEGRAM_CODE_FRESH_MS) return
        runCatching {
            post("/v1/recovery/resend", buildJsonObject {
                put("challengeId", session.challengeId)
                put("statusToken", session.statusToken)
                put("channel", "telegram")
            })
            saveChallenge(
                purpose,
                session.copy(telegramSentAt = System.currentTimeMillis())
            )
        }
    }

    override suspend fun pendingRecoveryRequest(): RecoveryRequest? =
        (pendingRecoveryState() as? PendingRecovery.Waiting)?.request

    override fun cachedPendingRecovery(userIdHint: Long?): PendingRecovery? {
        val (ownerId, gate) = cachedGate ?: return null
        // A gate saved under another account must never seed this
        // account's first frame; without a hint, only an ownerless
        // gate (no challenge at all) is safe to show at once.
        if (ownerId != null && ownerId != userIdHint) return null
        return gate
    }

    override suspend fun persistedPendingRecovery(): PendingRecovery {
        val session = liveChallenge(RecoveryPurpose.FORGOT_PASSWORD)
            ?: return PendingRecovery.None.also {
                cachedGate = null to PendingRecovery.None
            }
        if (session.telegramId != null &&
            session.telegramId != runCatching {
                telegramClient.getCurrentUser().id
            }.getOrNull()
        ) return PendingRecovery.Unknown
        val gate = session.toGate() ?: return PendingRecovery.Unknown
        cachedGate = session.telegramId to gate
        return gate
    }

    override suspend fun pendingRecoveryState(): PendingRecovery {
        val session = liveChallenge(RecoveryPurpose.FORGOT_PASSWORD)
            ?: return serverPendingElsewhere()
        if (session.telegramId != null &&
            session.telegramId != runCatching {
                telegramClient.getCurrentUser().id
            }.getOrNull()
        ) return PendingRecovery.Unknown
        val obj = try {
            post("/v1/recovery/status", buildJsonObject {
                put("challengeId", session.challengeId)
                put("statusToken", session.statusToken)
            })
        } catch (e: RecoveryVerificationException) {
            // The challenge itself is gone: no timer, start fresh.
            // Anything else (offline, unauthorized) proves nothing.
            return if (e.isDeadSession()) {
                clearChallengeIfCurrent(session.challengeId)
                PendingRecovery.None
            } else {
                session.toGate() ?: PendingRecovery.Unknown
            }
        } catch (e: Exception) {
            return session.toGate() ?: PendingRecovery.Unknown
        }
        return when (obj.str("state")) {
            "waiting" -> {
                val request = RecoveryRequest(
                    requestId = session.challengeId,
                    readyAtEpochMs = obj.long("releaseAt")
                        ?: return session.toGate() ?: PendingRecovery.Unknown,
                    serverNowEpochMs = obj.long("serverNow")
                        ?: System.currentTimeMillis(),
                    gmailWarningSent = obj.bool("gmailWarningSent") == true,
                    telegramWarningSent = obj.bool("telegramWarningSent") == true,
                )
                rememberWaiting(RecoveryPurpose.FORGOT_PASSWORD, session, request)
            }
            // Started but never verified: verification screen, no timer.
            "started" -> {
                if (session.waitState != "started" &&
                    loadChallenge(RecoveryPurpose.FORGOT_PASSWORD)
                        ?.challengeId == session.challengeId
                ) {
                    saveChallenge(
                        RecoveryPurpose.FORGOT_PASSWORD,
                        session.copy(
                            waitState = "started",
                            waitReadyAtEpochMs = null,
                            waitServerNowEpochMs = null,
                            waitDeviceNowEpochMs = null,
                        )
                    )
                } else {
                    cachedGate = session.telegramId to PendingRecovery.NotVerified
                }
                PendingRecovery.NotVerified
            }
            // Released but not finished on this phone (install failed,
            // e.g. stale escrow mismatch): keep the session and show
            // the ready screen again. The server re-releases to the
            // same device within the window, so no fresh 24h wait.
            // Clearing here was the loop: session lost, wait restarted.
            "released" -> {
                val request = RecoveryRequest(
                    requestId = session.challengeId,
                    readyAtEpochMs = obj.long("releaseAt")
                        ?: session.waitReadyAtEpochMs
                        ?: System.currentTimeMillis(),
                    serverNowEpochMs = obj.long("serverNow")
                        ?: System.currentTimeMillis(),
                    gmailWarningSent = obj.bool("gmailWarningSent") == true,
                    telegramWarningSent = obj.bool("telegramWarningSent") == true,
                )
                rememberWaiting(RecoveryPurpose.FORGOT_PASSWORD, session, request)
            }
            "cancelled", "expired", "locked", "superseded" -> {
                clearChallengeIfCurrent(session.challengeId)
                PendingRecovery.None
            }
            else -> session.toGate() ?: PendingRecovery.Unknown
        }
    }

    /**
     * Decrypt / Change-Gmail timer return path: the wait was already
     * persisted by verifyChallenge (rememberWaiting), it was only
     * the host screens that forgot it on Back. Read it back here,
     * refreshing against the server so a cancelled/finished wait
     * never resurrects as a timer.
     */
    override suspend fun pendingWait(
        purpose: RecoveryPurpose
    ): PendingRecovery {
        if (purpose == RecoveryPurpose.SETUP) return PendingRecovery.None
        if (purpose == RecoveryPurpose.FORGOT_PASSWORD) {
            return pendingRecoveryState()
        }
        val session = liveChallenge(purpose)
        if (session == null) {
            val elsewhere = serverPendingElsewhere()
            val kind = when (purpose) {
                RecoveryPurpose.DECRYPT_OLD_FILES -> "decrypt"
                RecoveryPurpose.CHANGE_GMAIL -> "change_gmail"
                else -> "recovery"
            }
            return if (elsewhere is PendingRecovery.WaitingElsewhere &&
                elsewhere.kind != kind
            ) {
                // A wait of another kind is not this screen's timer.
                PendingRecovery.None
            } else {
                elsewhere
            }
        }
        val gate = session.toGate()
        if (gate == PendingRecovery.NotVerified) return gate
        val obj = try {
            post("/v1/recovery/status", buildJsonObject {
                put("challengeId", session.challengeId)
                put("statusToken", session.statusToken)
            })
        } catch (e: RecoveryVerificationException) {
            return if (e.isDeadSession()) {
                saveChallenge(purpose, null)
                PendingRecovery.None
            } else {
                gate ?: PendingRecovery.Unknown
            }
        } catch (e: Exception) {
            // Offline proves nothing: a cached timer still shows,
            // a legacy session stays unknown, never guessed.
            return gate ?: PendingRecovery.Unknown
        }
        return when (obj.str("state")) {
            "waiting" -> {
                val request = RecoveryRequest(
                    requestId = session.challengeId,
                    readyAtEpochMs = obj.long("releaseAt")
                        ?: return gate ?: PendingRecovery.Unknown,
                    serverNowEpochMs = obj.long("serverNow")
                        ?: System.currentTimeMillis(),
                    gmailWarningSent = obj.bool("gmailWarningSent") == true,
                    telegramWarningSent =
                        obj.bool("telegramWarningSent") == true,
                )
                rememberWaiting(purpose, session, request)
            }
            "started" -> {
                if (session.waitState != "started" &&
                    loadChallenge(purpose)?.challengeId ==
                    session.challengeId
                ) {
                    saveChallenge(
                        purpose,
                        session.copy(
                            waitState = "started",
                            waitReadyAtEpochMs = null,
                            waitServerNowEpochMs = null,
                            waitDeviceNowEpochMs = null,
                        )
                    )
                }
                PendingRecovery.NotVerified
            }
            // Released but not finished here: keep the session, show
            // the ready screen; release is idempotent within window.
            "released" -> {
                val request = RecoveryRequest(
                    requestId = session.challengeId,
                    readyAtEpochMs = obj.long("releaseAt")
                        ?: session.waitReadyAtEpochMs
                        ?: System.currentTimeMillis(),
                    serverNowEpochMs = obj.long("serverNow")
                        ?: System.currentTimeMillis(),
                    gmailWarningSent = obj.bool("gmailWarningSent") == true,
                    telegramWarningSent =
                        obj.bool("telegramWarningSent") == true,
                )
                rememberWaiting(purpose, session, request)
            }
            "cancelled", "expired", "locked", "superseded" -> {
                if (loadChallenge(purpose)?.challengeId ==
                    session.challengeId
                ) {
                    saveChallenge(purpose, null)
                }
                PendingRecovery.None
            }
            else -> gate ?: PendingRecovery.Unknown
        }
    }

    /**
     * No challenge session on this phone: the wait may still be running
     * on the server from another phone / app install (GitHub APK ->
     * Play install). Ask the worker (account status carries the pending
     * wait's timer, never its id/token) so Hidden shows that timer
     * instead of a Restore screen whose first code-send can only fail
     * with "already waiting". Offline proves nothing: Unknown, so the
     * caller shows its neutral checking / retry screen, never a guess.
     * An old worker without the pending field answers None, as before.
     */
    private suspend fun serverPendingElsewhere(): PendingRecovery {
        val userId = runCatching { telegramClient.getCurrentUser().id }.getOrNull()
            ?: return PendingRecovery.Unknown
        val obj = try {
            post(
                "/v1/account/status",
                buildJsonObject { put("telegramId", userId.toString()) },
                bearer = runCatching { firebaseToken() }.getOrNull(),
            )
        } catch (e: Exception) {
            return PendingRecovery.Unknown
        }
        if (obj.bool("authorized") == false) {
            // This install cannot see the pending wait; the normal
            // verification screen is correct here (verifying all 3
            // checks supersedes the old wait on the server).
            return PendingRecovery.None.also {
                cachedGate = userId to PendingRecovery.None
            }
        }
        val pending = obj["pending"] as? JsonObject
        val releaseAt = pending?.long("releaseAt")
        if (pending == null || pending.str("state") != "waiting" ||
            releaseAt == null
        ) {
            return PendingRecovery.None.also {
                cachedGate = userId to PendingRecovery.None
            }
        }
        val deviceNow = System.currentTimeMillis()
        val gate = PendingRecovery.WaitingElsewhere(
            request = RecoveryRequest(
                // No local session: never a real challenge id, so no
                // finish/cancel call can be made with it by mistake.
                requestId = "",
                readyAtEpochMs = releaseAt,
                serverNowEpochMs = pending.long("serverNow")
                    ?: obj.long("serverNow") ?: deviceNow,
                gmailWarningSent = pending.bool("gmailWarningSent") == true,
                telegramWarningSent =
                    pending.bool("telegramWarningSent") == true,
            ),
            deviceNowAtResponseMs = deviceNow,
            kind = pending.str("kind") ?: "recovery",
        )
        cachedGate = userId to gate
        return gate
    }

    private suspend fun requiredLocalProof(userId: Long): String? = when {
        gochaoLock.hiddenHasPin(userId).first() -> "hidden"
        gochaoLock.state.first().hasCredential -> "app_lock"
        else -> null
    }

    override suspend fun verifyGmailCode(
        gmail: String?,
        code: String,
        purpose: RecoveryPurpose,
    ) {
        when (purpose) {
            RecoveryPurpose.SETUP -> {
                val session = loadEnroll()
                    ?: throw RecoveryVerificationException(tr("Send the Gmail code first."))
                post("/v1/enroll/verify-email", buildJsonObject {
                    put("enrollmentId", session.enrollmentId)
                    put("otp", OtpEntry.sanitize(code))
                })
            }
            else -> {
                val session = liveChallenge(purpose)
                    ?: throw RecoveryVerificationException(tr("Send the Gmail code first."))
                post("/v1/recovery/verify-email-otp", buildJsonObject {
                    put("challengeId", session.challengeId)
                    put("statusToken", session.statusToken)
                    put("otp", OtpEntry.sanitize(code))
                })
                saveChallenge(purpose, session.copy(emailVerified = true))
            }
        }
    }

    override suspend fun sendGmailVerificationLink(
        gmail: String?,
        purpose: RecoveryPurpose,
    ) {
        when (purpose) {
            RecoveryPurpose.SETUP -> {
                val session = loadEnroll()
                    ?: throw RecoveryVerificationException(tr("Send the Gmail code first."))
                post("/v1/enroll/request-email-link", buildJsonObject {
                    put("enrollmentId", session.enrollmentId)
                    put("emailSessionSecret", session.secret)
                })
            }
            // Change-Gmail uses the challenge link endpoint. Forgot /
            // decrypt cannot complete a Firebase email link in-app
            // (sign-in needs the exact address; the app only knows the
            // masked one), so do not mail a link that cannot finish:
            // the OTP resend above is the working path there.
            RecoveryPurpose.CHANGE_GMAIL -> {
                val session = liveChallenge(purpose)
                    ?: throw RecoveryVerificationException(tr("Send the Gmail code first."))
                post("/v1/recovery/request-email-link", buildJsonObject {
                    put("challengeId", session.challengeId)
                    put("statusToken", session.statusToken)
                    put("emailSessionSecret", session.secret)
                })
            }
            else -> throw RecoveryVerificationException(
                tr("Use the Gmail code for this step. Tap Send Gmail code again if it did not arrive.")
            )
        }
    }

    override suspend fun checkGmailLinkVerified(purpose: RecoveryPurpose): Boolean {
        if (purpose in linkVerified) return true
        val params = RecoveryEmailLinkInbox.pending.value ?: return false
        val oobCode = params["oobCode"] ?: return false
        val nonce = params["state"] ?: return false
        val sessionId = params["session"] ?: return false
        val (email, verifyPath, body) = when (purpose) {
            RecoveryPurpose.SETUP -> {
                val session = loadEnroll() ?: return false
                if (session.enrollmentId != sessionId) return false
                Triple(session.email, "/v1/enroll/verify-email-link", buildJsonObject {
                    put("enrollmentId", session.enrollmentId)
                    put("emailSessionSecret", session.secret)
                    put("nonce", nonce)
                })
            }
            else -> {
                val session = liveChallenge(purpose) ?: return false
                if (session.challengeId != sessionId) return false
                // Forgot/decrypt: the app only knows the masked Gmail,
                // so the link proof needs the stored address. The
                // worker checks the Firebase token against the account
                // email itself; the address sent here is only for the
                // Firebase sign-in call, so use the session email when
                // known (change-Gmail) and otherwise fail closed to
                // the OTP path rather than guessing an address.
                val email = session.email ?: return false
                Triple(email, "/v1/recovery/verify-email-link",
                    buildJsonObject {
                        put("challengeId", session.challengeId)
                        put("statusToken", session.statusToken)
                        put("emailSessionSecret", session.secret)
                        put("nonce", nonce)
                    })
            }
        }
        // Complete Firebase email-link sign-in in this session, then prove
        // the resulting ID token to the Worker. The anonymous refresh
        // token is deliberately not replaced.
        val (code, text) = request(
            "POST",
            "https://identitytoolkit.googleapis.com/v1/accounts:signInWithEmailLink" +
                "?key=${BrandConfig.firebaseApiKey}",
            buildJsonObject {
                put("email", email)
                put("oobCode", oobCode)
            }.toString(),
            null,
        )
        if (code !in 200..299) return false
        val idToken = runCatching {
            (json.parseToJsonElement(text) as? JsonObject)?.str("idToken")
        }.getOrNull() ?: return false
        val fullBody = buildJsonObject {
            body.forEach { (k, v) -> put(k, v) }
            put("idToken", idToken)
        }
        return try {
            post(verifyPath, fullBody)
            RecoveryEmailLinkInbox.pending.value = null
            linkVerified.add(purpose)
            if (purpose == RecoveryPurpose.CHANGE_GMAIL) {
                loadChallenge(purpose)?.let {
                    saveChallenge(purpose, it.copy(emailVerified = true))
                }
            }
            true
        } catch (e: Exception) {
            false
        }
    }

    // ------------------------------------------------------------ Telegram

    override suspend fun sendTelegramCode(purpose: RecoveryPurpose) {
        when (purpose) {
            RecoveryPurpose.SETUP -> {
                val session = loadEnroll()
                    ?: throw RecoveryVerificationException(tr("Verify your Gmail first."))
                post("/v1/enroll/send-telegram-code", buildJsonObject {
                    put("enrollmentId", session.enrollmentId)
                })
            }
            else -> {
                val session = liveChallenge(purpose)
                    ?: throw RecoveryVerificationException(tr("Send the Gmail code first."))
                // The challenge start already sent the Telegram code.
                if (System.currentTimeMillis() - session.telegramSentAt < 55_000) return
                post("/v1/recovery/resend", buildJsonObject {
                    put("challengeId", session.challengeId)
                    put("statusToken", session.statusToken)
                    put("channel", "telegram")
                })
                saveChallenge(
                    purpose,
                    session.copy(telegramSentAt = System.currentTimeMillis())
                )
            }
        }
    }

    override suspend fun verifyTelegramCode(code: String, purpose: RecoveryPurpose) {
        if (purpose != RecoveryPurpose.SETUP) {
            throw RecoveryVerificationException(tr("Enter the Telegram code and continue."))
        }
        val session = loadEnroll()
            ?: throw RecoveryVerificationException(tr("Verify your Gmail first."))
        post("/v1/enroll/verify-telegram-code", buildJsonObject {
            put("enrollmentId", session.enrollmentId)
            put("otp", OtpEntry.sanitize(code))
        })
    }

    // ------------------------------------------------------------ Authenticator + complete

    override suspend fun beginAuthenticatorEnrollment(maskedGmail: String): TotpEnrollment {
        val session = loadEnroll()
            ?: throw RecoveryVerificationException(tr("Verify Gmail and Telegram first."))
        totpCache?.takeIf { it.first == session.enrollmentId }?.let { return it.second }
        val obj = post("/v1/enroll/totp-setup", buildJsonObject {
            put("enrollmentId", session.enrollmentId)
        })
        val enrollment = TotpEnrollment(
            secretBase32 = obj.str("secretBase32") ?: throw mapError(null, 0),
            otpauthUri = obj.str("otpauthUrl") ?: throw mapError(null, 0),
        )
        totpCache = session.enrollmentId to enrollment
        return enrollment
    }

    override suspend fun verifyAuthenticatorCode(code: String, purpose: RecoveryPurpose) {
        if (purpose != RecoveryPurpose.SETUP) {
            throw RecoveryVerificationException(tr("Enter the Authenticator code and continue."))
        }
        val session = loadEnroll()
            ?: throw RecoveryVerificationException(tr("Verify Gmail and Telegram first."))
        post("/v1/enroll/verify-totp", buildJsonObject {
            put("enrollmentId", session.enrollmentId)
            put("totpCode", OtpEntry.sanitize(code))
        })
    }

    override suspend fun preflightRecoverySetup(): RecoveryPreflight {
        // One setup only: if the server already has it, setup must
        // not run again (see AlreadyComplete).
        runCatching { setupStatus() }.getOrNull()
            ?.takeIf { it.complete }
            ?.let {
                runCatching { checkEscrowHealthAndRepair() }
                return RecoveryPreflight.AlreadyComplete(it)
            }
        return when (val r = hiddenVault.recoveryPreflight()) {
            is HiddenVaultRepository.RecoveryPreflight.Ready ->
                RecoveryPreflight.Ready
            is HiddenVaultRepository.RecoveryPreflight.OldVault ->
                RecoveryPreflight.OldVault(r.fileCount)
            is HiddenVaultRepository.RecoveryPreflight.Locked ->
                RecoveryPreflight.Locked(r.message)
            is HiddenVaultRepository.RecoveryPreflight.Failed ->
                RecoveryPreflight.Failed(r.message)
        }
    }

    override suspend fun resetOldHiddenVault() {
        hiddenVault.resetOldVault().getOrElse {
            throw RecoveryVerificationException(
                it.message ?: tr("The old Hidden vault could not be deleted. Try again.")
            )
        }
    }

    override suspend fun completeSetup(): RecoverySetupStatus {
        val session = loadEnroll()
            ?: throw RecoveryVerificationException(tr("Recovery setup session has ended. Start again."))
        val userId = telegramId()
        verifyServerPin()
        val payload = hiddenVault.payloadForRecoveryEscrow().getOrElse {
            throw RecoveryVerificationException(
                it.message ?: tr("Unlock Hidden files first, then finish recovery setup.")
            )
        }
        val existingContentKey = withContext(Dispatchers.IO) {
            runCatching { wrappedKeys.get(CryptoKeys.CONTENT) }.getOrNull()
        }
        if (existingContentKey == null &&
            hiddenVault.contentKeyOpensCloud(ByteArray(32)) != null
        ) {
            // Encrypted files exist in the cloud but this phone has no
            // content key: creating a fresh one would escrow a key
            // that opens none of them.
            throw RecoveryVerificationException(
                tr("Your encrypted files key is not on this phone. Restore it first, then finish recovery setup.")
            )
        }
        val contentKey = existingContentKey ?: withContext(Dispatchers.IO) {
            wrappedKeys.getOrCreate(CryptoKeys.CONTENT)
        }
        val blobs = RecoveryCrypto.buildEnrollmentBlobs(
            hiddenPayloadJson = Json.encodeToString(
                HiddenKeyPayload.serializer(), payload
            ),
            encryptContentKey = contentKey,
            aadId = userId.toString(),
        )
        val obj = try {
            post("/v1/enroll/complete", buildJsonObject {
            put("enrollmentId", session.enrollmentId)
            put("expectedTelegramId", userId.toString())
            put("serverKeyId", RecoveryServerPin.KEY_ID)
            put("escrowBlob", blobs.escrowBlob)
            put("wrappedKeysBlob", blobs.wrappedKeysBlob)
            })
        } catch (e: RecoveryVerificationException) {
            if (e.serverCode != "already_enrolled") throw e
            // Setup already exists on the server. Do NOT just mark
            // Ready with the old escrow: it may hold a stale vault /
            // content key. This enrollment just verified Gmail +
            // Telegram + Authenticator, so use it as proof to compare
            // and repair the escrow to the current keys first.
            val keepContent =
                hiddenVault.contentKeyOpensCloud(contentKey) == false
            val repaired = runCatching {
                post("/v1/escrow/repair", buildJsonObject {
                    put("telegramId", userId.toString())
                    put("language", languageCode())
                    put("enrollmentId", session.enrollmentId)
                    put("serverKeyId", RecoveryServerPin.KEY_ID)
                    put("escrowBlob", blobs.escrowBlob)
                    put("wrappedKeysBlob", blobs.wrappedKeysBlob)
                    put("keepContentKey", keepContent)
                }, bearer = runCatching { firebaseToken() }.getOrNull())
            }
            if (repaired.isSuccess) {
                escrowWarning.value = null
            } else if ((repaired.exceptionOrNull()
                    as? RecoveryVerificationException)?.serverCode != "not_found"
            ) {
                escrowWarning.value = tr(
                    "Your recovery key does not match your current Hidden vault, and this phone could not repair it. Open Megh Drive on the phone where recovery was set up, unlock Hidden files there, then check again."
                )
            }
            saveEnroll(null)
            totpCache = null
            val masked = runCatching { setupStatus().maskedGmail }
                .getOrNull() ?: MaskedGmail.mask(session.email)
            dataStore.edit { prefs ->
                prefs[statusCompleteKey(userId)] = "1"
                prefs[statusMaskedKey(userId)] = masked
            }
            return RecoverySetupStatus(complete = true, maskedGmail = masked)
                .also { cacheSetupStatus(userId, it) }
        }
        val accountId = obj.str("accountId")
        if (accountId != null && accountId != userId.toString()) {
            // Keep the enrollment session so the user can retry with the
            // right Telegram account instead of hitting already_enrolled.
            throw RecoveryVerificationException(
                tr("Recovery was set up for a different Telegram account. Open the bot with the Telegram account you use in Megh Drive.")
            )
        }
        saveEnroll(null)
        totpCache = null
        val masked = MaskedGmail.mask(session.email)
        dataStore.edit { prefs ->
            prefs[statusCompleteKey(userId)] = "1"
            prefs[statusMaskedKey(userId)] = masked
        }
        healEncryptBackupFlag()
        return RecoverySetupStatus(complete = true, maskedGmail = masked)
            .also { cacheSetupStatus(userId, it) }
    }

    // ------------------------------------------------------------ verify + wait

    private suspend fun verifyChallenge(
        purpose: RecoveryPurpose,
        gmailCode: String?,
        telegramCode: String,
        authenticatorCode: String,
        localProof: String? = null,
    ): RecoveryRequest {
        val session = liveChallenge(purpose)
            ?: throw RecoveryVerificationException(tr("Send the Gmail code first."))
        if (purpose == RecoveryPurpose.CHANGE_GMAIL) {
            val required = requiredLocalProof(telegramId())
            if (required != null && localProof != required) {
                throw RecoveryVerificationException(
                    tr("Verify your Hidden password or App lock first. The Gmail will not change without it.")
                )
            }
        }
        val obj = try {
            post("/v1/recovery/verify", buildJsonObject {
            put("challengeId", session.challengeId)
            if (!gmailCode.isNullOrBlank()) {
                put("emailOtp", OtpEntry.sanitize(gmailCode))
            }
            put("telegramOtp", OtpEntry.sanitize(telegramCode))
            put("totpCode", OtpEntry.sanitize(authenticatorCode))
            if (localProof != null) {
                put("localProof", localProof)
                put("localProofRequired", true)
            }
            })
        } catch (e: RecoveryVerificationException) {
            // Locked (too many wrong codes) / superseded / expired:
            // this challenge can never verify. Drop it so the next
            // Send-code tap starts a fresh one with fresh codes.
            if (e.isDeadSession()) saveChallenge(purpose, null)
            throw e
        }
        val request = RecoveryRequest(
            requestId = session.challengeId,
            readyAtEpochMs = obj.long("releaseAt")
                ?: session.waitReadyAtEpochMs
                ?: System.currentTimeMillis(),
            serverNowEpochMs = obj.long("serverNow") ?: System.currentTimeMillis(),
            gmailWarningSent = obj.bool("gmailWarningSent") == true,
            telegramWarningSent = obj.bool("telegramWarningSent") == true,
        )
        rememberWaiting(purpose, session, request)
        return request
    }

    override suspend fun startRecovery(
        gmailCode: String?,
        telegramCode: String,
        authenticatorCode: String,
    ): RecoveryRequest = verifyChallenge(
        RecoveryPurpose.FORGOT_PASSWORD, gmailCode, telegramCode, authenticatorCode
    )

    // One-time Authenticator re-setup (forgot-password challenge only).
    // The server re-verifies the Gmail + Telegram codes and returns the
    // same pending secret on every setup call for this challenge, so
    // always ask the server: that also refreshes the 30-minute confirm
    // window and regenerates the pending secret if it was cleared
    // (5 wrong confirm codes). The result is cached in memory only.
    override suspend fun beginAuthenticatorReset(
        gmailCode: String?,
        telegramCode: String,
    ): TotpEnrollment {
        val session = liveChallenge(RecoveryPurpose.FORGOT_PASSWORD)
            ?: throw RecoveryVerificationException(tr("Send the Gmail code first."))
        val obj = try {
            post("/v1/recovery/totp-reset/setup", buildJsonObject {
                put("challengeId", session.challengeId)
                put("statusToken", session.statusToken)
                if (!gmailCode.isNullOrBlank()) {
                    put("emailOtp", OtpEntry.sanitize(gmailCode))
                }
                put("telegramOtp", OtpEntry.sanitize(telegramCode))
            })
        } catch (e: RecoveryVerificationException) {
            if (e.isDeadSession()) {
                saveChallenge(RecoveryPurpose.FORGOT_PASSWORD, null)
                totpResetCache = null
            }
            throw e
        }
        val enrollment = TotpEnrollment(
            secretBase32 = obj.str("secretBase32") ?: throw mapError(null, 0),
            otpauthUri = obj.str("otpauthUrl") ?: throw mapError(null, 0),
        )
        totpResetCache = session.challengeId to enrollment
        return enrollment
    }

    override suspend fun confirmAuthenticatorReset(newCode: String): RecoveryRequest {
        val session = liveChallenge(RecoveryPurpose.FORGOT_PASSWORD)
            ?: throw RecoveryVerificationException(tr("Send the Gmail code first."))
        val obj = try {
            post("/v1/recovery/totp-reset/confirm", buildJsonObject {
                put("challengeId", session.challengeId)
                put("statusToken", session.statusToken)
                put("totpCode", OtpEntry.sanitize(newCode))
            })
        } catch (e: RecoveryVerificationException) {
            if (e.isDeadSession()) {
                saveChallenge(RecoveryPurpose.FORGOT_PASSWORD, null)
                totpResetCache = null
            }
            throw e
        }
        totpResetCache = null
        val request = RecoveryRequest(
            requestId = session.challengeId,
            readyAtEpochMs = obj.long("releaseAt") ?: throw mapError(null, 0),
            serverNowEpochMs = obj.long("serverNow") ?: System.currentTimeMillis(),
            gmailWarningSent = obj.bool("gmailWarningSent") == true,
            telegramWarningSent = obj.bool("telegramWarningSent") == true,
        )
        // Verified: cache the wait at once, so leaving and reopening
        // Hidden files goes straight to the timer, no setup flash.
        rememberWaiting(RecoveryPurpose.FORGOT_PASSWORD, session, request)
        return request
    }

    override suspend fun startDecryptVerification(
        gmailCode: String?,
        telegramCode: String,
        authenticatorCode: String,
    ): RecoveryRequest = verifyChallenge(
        RecoveryPurpose.DECRYPT_OLD_FILES, gmailCode, telegramCode, authenticatorCode
    )

    override suspend fun startChangeRecoveryGmail(
        newGmail: String,
        telegramCode: String,
        authenticatorCode: String,
        localProof: String?,
    ): RecoveryRequest {
        val session = loadChallenge(RecoveryPurpose.CHANGE_GMAIL)
        if (session == null || session.email != newGmail.trim().lowercase()) {
            throw RecoveryVerificationException(tr("Verify the new Gmail first."))
        }
        if (!session.emailVerified && RecoveryPurpose.CHANGE_GMAIL !in linkVerified) {
            throw RecoveryVerificationException(tr("Verify the new Gmail first."))
        }
        return verifyChallenge(
            RecoveryPurpose.CHANGE_GMAIL, null, telegramCode, authenticatorCode, localProof
        )
    }

    private suspend fun challengeStatus(
        purpose: RecoveryPurpose,
        requestId: String,
    ): RecoveryRequest {
        val session = loadChallenge(purpose)?.takeIf { it.challengeId == requestId }
            ?: throw RecoveryVerificationException(tr("This request is no longer available."))
        val obj = post("/v1/recovery/status", buildJsonObject {
            put("challengeId", session.challengeId)
            put("statusToken", session.statusToken)
        })
        when (obj.str("state")) {
            // Released = ready to finish (idempotent re-release).
            "waiting", "released" -> Unit
            "cancelled" -> throw RecoveryVerificationException(tr("This request was cancelled."))
            else -> throw RecoveryVerificationException(tr("This request has expired. Start again."))
        }
        val request = RecoveryRequest(
            requestId = session.challengeId,
            readyAtEpochMs = obj.long("releaseAt")
                ?: session.waitReadyAtEpochMs
                ?: System.currentTimeMillis(),
            serverNowEpochMs = obj.long("serverNow") ?: System.currentTimeMillis(),
            gmailWarningSent = obj.bool("gmailWarningSent") == true,
            telegramWarningSent = obj.bool("telegramWarningSent") == true,
        )
        rememberWaiting(purpose, session, request)
        return request
    }

    override suspend fun recoveryStatus(requestId: String): RecoveryRequest =
        challengeStatus(RecoveryPurpose.FORGOT_PASSWORD, requestId)

    override suspend fun decryptVerificationStatus(requestId: String): RecoveryRequest =
        challengeStatus(RecoveryPurpose.DECRYPT_OLD_FILES, requestId)

    override suspend fun changeRecoveryGmailStatus(requestId: String): RecoveryRequest =
        challengeStatus(RecoveryPurpose.CHANGE_GMAIL, requestId)

    private suspend fun cancelChallenge(purpose: RecoveryPurpose, requestId: String) {
        val session = loadChallenge(purpose)?.takeIf { it.challengeId == requestId }
            ?: throw RecoveryVerificationException(tr("This request is no longer available."))
        post("/v1/recovery/cancel", buildJsonObject {
            put("challengeId", session.challengeId)
            put("statusToken", session.statusToken)
        })
        saveChallenge(purpose, null)
    }

    override suspend fun cancelRecovery(requestId: String) =
        cancelChallenge(RecoveryPurpose.FORGOT_PASSWORD, requestId)

    override suspend fun cancelDecryptVerification(requestId: String) =
        cancelChallenge(RecoveryPurpose.DECRYPT_OLD_FILES, requestId)

    override suspend fun cancelChangeRecoveryGmail(requestId: String) =
        cancelChallenge(RecoveryPurpose.CHANGE_GMAIL, requestId)

    // ------------------------------------------------------------ finish

    override suspend fun finishRecovery(
        requestId: String,
        newPassword: String?,
    ): RecoveryKeyRelease {
        val pin = newPassword?.let { OtpEntry.normalizeDigits(it) }
            ?.takeIf { it.length == 6 && it.all { c -> c in '0'..'9' } }
            ?: throw RecoveryVerificationException(tr("Set a new 6-digit Hidden PIN."))
        val session = loadChallenge(RecoveryPurpose.FORGOT_PASSWORD)
            ?.takeIf { it.challengeId == requestId }
            ?: throw RecoveryVerificationException(tr("This request is no longer available."))
        val devicePrivate = session.devicePrivatePkcs8B64
            ?: throw RecoveryVerificationException(tr("This request is no longer available."))
        verifyServerPin()
        val obj = post("/v1/recovery/release", buildJsonObject {
            put("challengeId", session.challengeId)
            put("statusToken", session.statusToken)
        })
        val wrapped = obj["wrappedKeysBlob"] as? JsonObject ?: throw mapError(null, 0)
        val forDevice = obj["recoveryKeyForDevice"] as? JsonObject ?: throw mapError(null, 0)
        val accountId = obj.str("accountId") ?: throw mapError(null, 0)
        val secrets = RecoveryCrypto.unwrapReleased(
            wrappedKeysBlob = wrapped,
            recoveryKeyForDevice = forDevice,
            devicePrivatePkcs8B64 = devicePrivate,
            challengeId = session.challengeId,
            fallbackAadId = accountId,
        ) ?: throw RecoveryVerificationException(
            tr("Recovery could not be finished on this phone. Start recovery again.")
        )
        val payload = runCatching {
            Json.decodeFromString(HiddenKeyPayload.serializer(), secrets.hiddenPayloadJson)
        }.getOrNull() ?: throw RecoveryVerificationException(
            tr("Recovery could not be finished on this phone. Start recovery again.")
        )
        val userId = accountId.toLongOrNull()
        val installResult = hiddenVault.installRecoveredPayload(payload, pin)
        if (installResult.isFailure) {
            // Stale escrow: the released key is an old vault key, but
            // this phone's unlocked vault is the current one. The
            // user already proved Gmail + Telegram + Authenticator +
            // 24h wait, so set the NEW PIN on the current vault (no
            // old PIN needed) and repair the escrow to it. The
            // session is kept either way: retrying never needs a
            // fresh 24-hour wait (server re-release).
            val localPayload = userId?.let { hiddenVault.unlockedPayload(it) }
            if (userId == null || localPayload == null ||
                localPayload.publicKey == payload.publicKey
            ) {
                throw RecoveryVerificationException(
                    tr("The recovered key doesn't match your current Hidden vault. Unlock Hidden files with your PIN or fingerprint first, then set the new PIN again here. The 24-hour wait will not start again.")
                )
            }
            checkEscrowHealthAndRepair(force = true, proofChallenge = session)
            hiddenVault.changePin(userId, pin).getOrElse {
                throw RecoveryVerificationException(
                    it.message ?: tr("Recovery could not be finished on this phone.")
                )
            }
        }
        if (secrets.encryptContentKey != null) {
            // Never blindly overwrite the content key already on this
            // phone: a stale/wrong recovered key would make every
            // encrypted file unreadable. The vault installs it only
            // when there is no local key, it matches, or it (and not
            // the local key) provably opens encrypted files in the
            // cloud; otherwise the working local key stays.
            runCatching {
                hiddenVault.installRecoveredContentKey(secrets.encryptContentKey)
            }
        }
        // Escrow now holds the installed key; if the local content
        // key differs from the escrowed one, repair it with this
        // released challenge as proof before the session is cleared.
        runCatching {
            checkEscrowHealthAndRepair(force = true, proofChallenge = session)
        }
        saveChallenge(RecoveryPurpose.FORGOT_PASSWORD, null)
        return RecoveryKeyRelease(opaqueHandle = session.challengeId)
    }

    override suspend fun finishDecryptVerification(
        requestId: String,
    ): DecryptAuthorization {
        val session = loadChallenge(RecoveryPurpose.DECRYPT_OLD_FILES)
            ?.takeIf { it.challengeId == requestId }
            ?: throw RecoveryVerificationException(tr("This request is no longer available."))
        val obj = post("/v1/decrypt/release", buildJsonObject {
            put("challengeId", session.challengeId)
            put("statusToken", session.statusToken)
        })
        val authorization = obj.str("authorization") ?: throw mapError(null, 0)
        saveChallenge(RecoveryPurpose.DECRYPT_OLD_FILES, null)
        return DecryptAuthorization(opaqueHandle = authorization)
    }

    override suspend fun finishChangeRecoveryGmail(
        requestId: String,
    ): RecoverySetupStatus {
        val session = loadChallenge(RecoveryPurpose.CHANGE_GMAIL)
            ?.takeIf { it.challengeId == requestId }
            ?: throw RecoveryVerificationException(tr("This request is no longer available."))
        val obj = post("/v1/change-gmail/release", buildJsonObject {
            put("challengeId", session.challengeId)
            put("statusToken", session.statusToken)
        })
        val masked = obj.str("maskedEmail")
            ?: session.email?.let { MaskedGmail.mask(it) }
        saveChallenge(RecoveryPurpose.CHANGE_GMAIL, null)
        linkVerified.remove(RecoveryPurpose.CHANGE_GMAIL)
        val userId = runCatching { telegramClient.getCurrentUser().id }.getOrNull()
        if (userId != null && masked != null) {
            dataStore.edit { prefs ->
                prefs[statusCompleteKey(userId)] = "1"
                prefs[statusMaskedKey(userId)] = masked
            }
        }
        return RecoverySetupStatus(complete = true, maskedGmail = masked)
            .also { status -> userId?.let { cacheSetupStatus(it, status) } }
    }

    // ------------------------------------------------------------ helpers

    private fun newSecret(): String {
        val bytes = ByteArray(32).also(random::nextBytes)
        return RecoveryCrypto.b64url(bytes)
    }

    private fun statusCompleteKey(userId: Long) =
        stringPreferencesKey("rec_status_complete_$userId")

    private fun statusMaskedKey(userId: Long) =
        stringPreferencesKey("rec_status_masked_$userId")

    private fun JsonObject.str(name: String): String? =
        (this[name] as? JsonPrimitive)?.contentOrNull

    private fun JsonObject.bool(name: String): Boolean? =
        (this[name] as? JsonPrimitive)?.booleanOrNull

    private fun JsonObject.long(name: String): Long? =
        (this[name] as? JsonPrimitive)?.longOrNull

    private fun JsonObject.pick(vararg names: String): String? =
        names.firstNotNullOfOrNull { str(it) }

    private companion object {
        const val TIMEOUT_MS = 20_000
        const val STATUS_CACHE_MS = 60_000L
        const val ESCROW_CHECK_THROTTLE_MS = 10 * 60_000L
        // Server OTPs live 30 min; refresh the Telegram code with a
        // Gmail resend once it is 25 min old so it cannot expire
        // while the user is entering the three codes.
        const val TELEGRAM_CODE_FRESH_MS = 25 * 60_000L
        val ENROLL_ID = stringPreferencesKey("rec_enroll_id")
        val ENROLL_EMAIL = stringPreferencesKey("rec_enroll_email")
        val ENROLL_SECRET = stringPreferencesKey("rec_enroll_secret")
        val ENROLL_BOT_LINK = stringPreferencesKey("rec_enroll_bot_link")
        val ENROLL_TG_ID = stringPreferencesKey("rec_enroll_tg_id")
        // Same key ProBackend uses: one anonymous Firebase user per phone.
        val REFRESH_TOKEN = stringPreferencesKey("gochao_refresh_token")
    }
}

/**
 * Client crypto matching recovery-worker/src/client.js + crypto.js exactly:
 * AES-256-GCM blobs {iv,ct} b64url; ECIES = ephemeral P-256 ECDH,
 * HKDF-SHA256(ikm=shared, salt=ephemeral raw point 65B,
 * info="megh-recovery-ecies-v1"), AES-256-GCM with caller AAD.
 */
internal object RecoveryCrypto {
    private val random = SecureRandom()
    private val json = Json { ignoreUnknownKeys = true }

    fun b64url(bytes: ByteArray): String =
        Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)

    fun unb64url(text: String): ByteArray = Base64.getUrlDecoder().decode(text)

    private fun b64(bytes: ByteArray): String = Base64.getEncoder().encodeToString(bytes)

    class EnrollmentBlobs(val escrowBlob: JsonObject, val wrappedKeysBlob: JsonObject)

    fun buildEnrollmentBlobs(
        hiddenPayloadJson: String,
        encryptContentKey: ByteArray,
        aadId: String,
    ): EnrollmentBlobs {
        val recoveryKey = ByteArray(32).also(random::nextBytes)
        try {
            val plaintext = buildJsonObject {
                put("v", 1)
                put("hiddenPrivateKeyB64", b64(hiddenPayloadJson.toByteArray(Charsets.UTF_8)))
                put("encryptContentKeyB64", b64(encryptContentKey))
            }.toString().toByteArray(Charsets.UTF_8)
            val wrapped = aesGcmEncrypt(
                recoveryKey, plaintext, "megh-recovery-wrapped:$aadId"
            )
            val wrappedBlob = buildJsonObject {
                put("iv", wrapped.first)
                put("ct", wrapped.second)
                // AAD id travels inside the opaque blob so release on a new
                // phone can unwrap even if account binding differed.
                put("aadId", aadId)
            }
            val serverPoint = ECPoint(
                BigInteger(1, unb64url(RecoveryServerPin.PUBLIC_JWK_X)),
                BigInteger(1, unb64url(RecoveryServerPin.PUBLIC_JWK_Y)),
            )
            val escrow = eciesEncrypt(
                recoveryKey, serverPoint,
                "megh-recovery-escrow:${RecoveryServerPin.KEY_ID}"
            )
            return EnrollmentBlobs(escrow, wrappedBlob)
        } finally {
            recoveryKey.fill(0)
        }
    }

    class ReleasedSecrets(
        val hiddenPayloadJson: String,
        val encryptContentKey: ByteArray?,
    )

    fun unwrapReleased(
        wrappedKeysBlob: JsonObject,
        recoveryKeyForDevice: JsonObject,
        devicePrivatePkcs8B64: String,
        challengeId: String,
        fallbackAadId: String,
    ): ReleasedSecrets? = runCatching {
        val recoveryKey = eciesDecrypt(
            recoveryKeyForDevice,
            Base64.getDecoder().decode(devicePrivatePkcs8B64),
            "megh-recovery-release:$challengeId",
        )
        try {
            val aadId = (wrappedKeysBlob["aadId"] as? JsonPrimitive)
                ?.contentOrNull ?: fallbackAadId
            val plaintext = aesGcmDecrypt(
                recoveryKey,
                (wrappedKeysBlob["iv"] as JsonPrimitive).content,
                (wrappedKeysBlob["ct"] as JsonPrimitive).content,
                "megh-recovery-wrapped:$aadId",
            )
            val obj = json.parseToJsonElement(String(plaintext, Charsets.UTF_8)) as JsonObject
            val hiddenB64 = (obj["hiddenPrivateKeyB64"] as? JsonPrimitive)?.contentOrNull
                ?: return@runCatching null
            val contentB64 = (obj["encryptContentKeyB64"] as? JsonPrimitive)?.contentOrNull
            ReleasedSecrets(
                hiddenPayloadJson = String(
                    Base64.getDecoder().decode(hiddenB64), Charsets.UTF_8
                ),
                encryptContentKey = contentB64?.let { Base64.getDecoder().decode(it) },
            )
        } finally {
            recoveryKey.fill(0)
        }
    }.getOrNull()

    class DeviceKey(
        val publicX: String,
        val publicY: String,
        val privatePkcs8B64: String,
    )

    fun generateDeviceKey(): DeviceKey {
        val generator = KeyPairGenerator.getInstance("EC")
        generator.initialize(ECGenParameterSpec("secp256r1"), random)
        val pair = generator.generateKeyPair()
        val point = (pair.public as ECPublicKey).w
        return DeviceKey(
            publicX = b64url(point.affineX.toFixed32()),
            publicY = b64url(point.affineY.toFixed32()),
            privatePkcs8B64 = b64(pair.private.encoded),
        )
    }

    private fun eciesEncrypt(
        plaintext: ByteArray,
        recipientPoint: ECPoint,
        aad: String,
    ): JsonObject {
        val generator = KeyPairGenerator.getInstance("EC")
        generator.initialize(ECGenParameterSpec("secp256r1"), random)
        val ephemeral = generator.generateKeyPair()
        val ephemeralPoint = (ephemeral.public as ECPublicKey).w
        val params = (ephemeral.public as ECPublicKey).params
        val recipient = KeyFactory.getInstance("EC")
            .generatePublic(ECPublicKeySpec(recipientPoint, params))
        val agreement = KeyAgreement.getInstance("ECDH")
        agreement.init(ephemeral.private)
        agreement.doPhase(recipient, true)
        val shared = agreement.generateSecret()
        val epkRaw = byteArrayOf(4) +
            ephemeralPoint.affineX.toFixed32() + ephemeralPoint.affineY.toFixed32()
        val key = hkdf(shared, epkRaw, "megh-recovery-ecies-v1")
        val blob = aesGcmEncrypt(key, plaintext, aad)
        return buildJsonObject {
            put("v", 1)
            put("alg", "ECDH-P256+HKDF-SHA256+AES-256-GCM")
            putJsonObject("epk") {
                put("kty", "EC"); put("crv", "P-256")
                put("x", b64url(ephemeralPoint.affineX.toFixed32()))
                put("y", b64url(ephemeralPoint.affineY.toFixed32()))
            }
            put("iv", blob.first)
            put("ct", blob.second)
        }
    }

    private fun eciesDecrypt(
        blob: JsonObject,
        privatePkcs8: ByteArray,
        aad: String,
    ): ByteArray {
        val epk = blob["epk"] as JsonObject
        val epkPoint = ECPoint(
            BigInteger(1, unb64url((epk["x"] as JsonPrimitive).content)),
            BigInteger(1, unb64url((epk["y"] as JsonPrimitive).content)),
        )
        val privateKey = KeyFactory.getInstance("EC")
            .generatePrivate(PKCS8EncodedKeySpec(privatePkcs8))
        val params: ECParameterSpec = ecParams()
        val epkPublic = KeyFactory.getInstance("EC")
            .generatePublic(ECPublicKeySpec(epkPoint, params))
        val agreement = KeyAgreement.getInstance("ECDH")
        agreement.init(privateKey)
        agreement.doPhase(epkPublic, true)
        val shared = agreement.generateSecret()
        val epkRaw = byteArrayOf(4) +
            epkPoint.affineX.toFixed32() + epkPoint.affineY.toFixed32()
        val key = hkdf(shared, epkRaw, "megh-recovery-ecies-v1")
        return aesGcmDecrypt(
            key,
            (blob["iv"] as JsonPrimitive).content,
            (blob["ct"] as JsonPrimitive).content,
            aad,
        )
    }

    private fun ecParams(): ECParameterSpec {
        val generator = KeyPairGenerator.getInstance("EC")
        generator.initialize(ECGenParameterSpec("secp256r1"), random)
        return (generator.generateKeyPair().public as ECPublicKey).params
    }

    private fun hkdf(ikm: ByteArray, salt: ByteArray, info: String): ByteArray {
        val prk = hmac(salt, ikm)
        return hmac(prk, info.toByteArray(Charsets.UTF_8) + byteArrayOf(1))
    }

    private fun hmac(key: ByteArray, data: ByteArray): ByteArray {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(key, "HmacSHA256"))
        return mac.doFinal(data)
    }

    private fun aesGcmEncrypt(
        key: ByteArray,
        plaintext: ByteArray,
        aad: String,
    ): Pair<String, String> {
        val iv = ByteArray(12).also(random::nextBytes)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, iv))
        cipher.updateAAD(aad.toByteArray(Charsets.UTF_8))
        return b64url(iv) to b64url(cipher.doFinal(plaintext))
    }

    private fun aesGcmDecrypt(
        key: ByteArray,
        ivB64url: String,
        ctB64url: String,
        aad: String,
    ): ByteArray {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(
            Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"),
            GCMParameterSpec(128, unb64url(ivB64url))
        )
        cipher.updateAAD(aad.toByteArray(Charsets.UTF_8))
        return cipher.doFinal(unb64url(ctB64url))
    }

    private fun BigInteger.toFixed32(): ByteArray {
        val raw = toByteArray()
        return when {
            raw.size == 32 -> raw
            raw.size > 32 -> raw.copyOfRange(raw.size - 32, raw.size)
            else -> ByteArray(32 - raw.size) + raw
        }
    }
}
