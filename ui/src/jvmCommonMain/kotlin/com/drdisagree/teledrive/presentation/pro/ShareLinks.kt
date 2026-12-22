package com.drdisagree.teledrive.presentation.pro

import com.drdisagree.teledrive.presentation.common.tr
import com.drdisagree.teledrive.presentation.common.trf

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.drdisagree.teledrive.core.telegram.TelegramAuthState
import com.drdisagree.teledrive.core.telegram.TelegramClient
import com.drdisagree.teledrive.core.telegram.TelegramException
import com.drdisagree.teledrive.domain.model.DriveFile
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import com.drdisagree.teledrive.core.telegram.TelegramUploadEvent
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Megh Drive share links. A shared file is copied (no re-upload, Telegram reuses the stored file) into
 * its OWN public channel the user owns — one channel per share, holding
 * only that file, so whoever gets one link cannot browse the channel
 * and see the user's other shared files. (Links made before this lived
 * in one shared channel; they keep working untouched until revoked.) The link handed out is the short branded
 * megh-drive.pages.dev/s/<6-char code> page (preview + Download in Chrome,
 * no Telegram or app needed); the code -> public copy mapping lives in
 * Firestore shareLinks/<code>, written through [ProBackend]. If that
 * registration is unavailable the old long branded link (file info in the
 * URL hash) is handed out instead, so sharing never breaks. Revoking
 * deletes the copy, so the link stops working. The private storage
 * channel is never made public.
 */
class ShareLinks(
    private val telegramClient: TelegramClient,
    private val dataStore: DataStore<Preferences>
) {
    @Serializable
    data class Link(val fileId: String, val chatId: Long, val messageId: Long, val url: String, val createdAt: Long, val previewOnly: Boolean = false, val code: String? = null,
        // 1 = public copy is native media (photo/video/audio). 0 = old
        // document copy. Neither helps audio/PDF/generic files: the
        // Telegram embed publishes no file URL for them at all, so
        // those need [fileUrl] (direct byte source) or the share page
        // cannot play/preview/download. 2 = fileUrl registered (or
        // photo/video, which streams from the embed). Links below 2
        // for audio/PDF/file are recreated on next share.
        val mediaVersion: Int = 0,
        val fileUrl: String? = null,
        // True when this share has its own channel (see class doc):
        // revoking deletes the whole channel, freeing Telegram's
        // limited public-channel slot. Old links (false) sit in the
        // one shared channel — only their message is deleted, never
        // that channel, or every other old link would break.
        val ownChannel: Boolean = false,
        // Telegram account that created this link. Records survive
        // logout so the same account can still revoke its links after
        // signing back in (deleting the record would orphan a live
        // public copy), but they are invisible and unusable to any
        // other account signing in on this phone. Null only on links
        // made before owner stamping; those are NEVER claimed by
        // whoever signs in first — they become usable only after
        // Telegram confirms this account created the share channel.
        val ownerId: Long? = null,
        // Password/expiry (Pro): the password itself is never stored,
        // only its PBKDF2 hash + salt (the same pair registered in
        // Firestore, where the website worker verifies it).
        val passwordHash: String? = null,
        val passwordSalt: String? = null,
        val expiresAt: Long? = null,
        val expiryDays: Int? = null,
        // Version stamp of the file this link was made from: if the
        // file changes, the old public copy is the old version, so
        // re-sharing must revoke and recreate instead of reusing.
        val contentHash: String? = null,
        val sizeBytes: Long = 0,
        val modifiedAt: Long = 0) {
        val hasPassword: Boolean get() = passwordHash != null
    }

    private val json = Json { ignoreUnknownKeys = true }

    // Same DataStore, so the anonymous Firebase sign-in (and its uid,
    // which the Firestore rules lock shareLinks writes/deletes to) is
    // shared with the Pro backend.
    private val backend by lazy { ProBackend(dataStore) }

    // Serialises create/revoke: a double-tap (or create racing revoke)
    // used to make two public copies and save only the second, leaving
    // the first link live forever with no way to revoke it.
    private val mutex = Mutex()

    private suspend fun currentOwnerId(): Long? =
        runCatching { telegramClient.getCurrentUser().id }.getOrNull()

    private suspend fun storedLinks(): List<Link> =
        dataStore.data.first()[LINKS]
            ?.let { runCatching { json.decodeFromString<List<Link>>(it) }.getOrNull() }
            .orEmpty()

    /**
     * The stored link for [fileId] that this account may use: its own,
     * or a legacy unstamped one. Another account's link for the same
     * file id / phone path is never reused or revoked here. When the
     * current account cannot be read (offline/transient), an owned
     * link is still returned so a revoke attempt surfaces Telegram's
     * real error instead of silently pretending the link is gone.
     */
    private suspend fun findLink(fileId: String): Link? {
        val owner = currentOwnerId()
        val candidates = storedLinks()
            .filter { it.fileId == fileId }
            .sortedByDescending { it.ownerId != null && it.ownerId == owner }
        for (link in candidates) {
            when {
                owner != null && link.ownerId == owner -> return link
                // Owner unreadable (offline): an owned link is still
                // returned so revoke surfaces Telegram's real error.
                owner == null && link.ownerId != null -> return link
                link.ownerId == null && owner != null &&
                    verifyLegacyOwner(link, owner) -> return link.copy(ownerId = owner)
            }
        }
        return null
    }

    /**
     * A legacy unstamped link belongs to whoever created its share
     * channel. Only when Telegram confirms this account is that
     * channel's creator is the link stamped and usable; another
     * account signing in first can neither see, reuse nor revoke it.
     */
    private suspend fun verifyLegacyOwner(link: Link, owner: Long): Boolean {
        val creator = runCatching { telegramClient.isChannelCreator(link.chatId) }
            .getOrDefault(false)
        if (!creator) return false
        runCatching {
            save { list -> list.map {
                if (it.fileId == link.fileId && it.chatId == link.chatId &&
                    it.messageId == link.messageId && it.ownerId == null
                ) it.copy(ownerId = owner) else it
            } }
        }
        return true
    }

    /**
     * Links visible to the signed-in account. Signed out (logout /
     * account switch) shows none: the previous account's links must
     * not leak into the next sign-in, while their records stay stored
     * for the owner to manage again after signing back in.
     */
    val links: Flow<Map<String, Link>> =
        combine(dataStore.data, telegramClient.authState) { prefs, auth ->
            prefs to auth
        }.map { (prefs, auth) ->
            if (auth != TelegramAuthState.Ready) return@map emptyMap()
            val owner = currentOwnerId()
            prefs[LINKS]
                ?.let { runCatching { json.decodeFromString<List<Link>>(it) }.getOrNull() }
                .orEmpty()
                .filter { it.ownerId != null && it.ownerId == owner }
                .associateBy { it.fileId }
        }

    sealed interface Result {
        data class Ok(val url: String) : Result
        data class Error(val message: String) : Result
    }

    /** Bell inbox entry for a freshly created link (never for a reused one). */
    private suspend fun recordShareCreated(key: String, name: String) {
        runCatching {
            val settings = org.koin.core.context.GlobalContext.get()
                .get<com.drdisagree.teledrive.domain.repository.SettingsRepository>()
            com.drdisagree.teledrive.presentation.gochao.recordNotif(
                settings,
                "share_" + key + "_" + System.currentTimeMillis(),
                "share", tr("Share link created"),
                trf("\"%1\$s\" can now be opened with its link.", name), "home"
            )
        }
    }

    /**
     * Why a file can't be shared, or null if it can. A missing remote
     * copy is NOT a block: cloud rows can carry chatId/messageId with a
     * null or stale remoteFileId (it changes between sessions), and a
     * phone-only file is uploaded automatically by [create] — the old
     * "upload first" dead end told Cloud Gallery users to upload files
     * that were already in their cloud.
     */
    fun blockReason(file: DriveFile): String? = when {
        file.isHidden -> tr("Hidden files can't be shared. Unhide it first if you really want to share.")
        file.isEncrypted -> tr("Encrypted files can't be shared by link — only you can open them.")
        file.sizeBytes > SINGLE_MESSAGE_LIMIT -> tr("Files over 2 GB are stored in parts and can't be shared by one link yet.")
        // Audio/PDF/generic files stream from a chunked uploaded byte
        // copy capped at the same 2 GB single-message limit, so every
        // shareable file can be shared by link.
        else -> null
    }

    /**
     * Creates (or reuses) the share link. Cloud files are copied inside
     * Telegram (no re-upload); a phone-only file is uploaded straight to
     * the share channel, reporting [onProgress] percent, and its original
     * is never touched. Failures return the reason.
     */
    suspend fun create(
        file: DriveFile,
        previewOnly: Boolean = false,
        password: String? = null,
        expiryDays: Int? = null,
        onProgress: ((Int) -> Unit)? = null
    ): Result = mutex.withLock {
        createLocked(file, previewOnly, password, expiryDays, onProgress)
    }

    private suspend fun createLocked(
        file: DriveFile,
        previewOnly: Boolean,
        password: String?,
        expiryDays: Int?,
        onProgress: ((Int) -> Unit)?
    ): Result {
        blockReason(file)?.let { return Result.Error(it) }
        findLink(file.id)?.let { existing ->
            // ownChannel required: an old shared-channel link is not
            // handed out again (its channel shows the other old
            // shares); re-sharing migrates this file to its own
            // channel. Untouched old links keep working as before.
            // Reuse also needs the same file version (stamp), the
            // same password and the same expiry choice, unexpired.
            if (existing.ownChannel && existing.previewOnly == previewOnly &&
                reusable(existing, file.name, file.mimeType) &&
                sameVersion(existing, file.contentHash, file.sizeBytes, file.modifiedAt) &&
                sameProtection(existing, password, expiryDays)) {
                return Result.Ok(upgradedUrl(existing, file.name, file.mimeType, file.sizeBytes))
            }
            // Download-off changed, or the old copy is a document whose
            // embed has no file URL (dead preview/download): the old
            // public copy must go first, or the old link stays alive
            // next to the new one.
            val revoked = revokeLocked(file.id)
            if (revoked is Result.Error) return revoked
        }
        var chatId: Long? = null
        var keepChannel = false
        return try {
            // Fresh channel for this share only; never the old shared
            // one. If anything below fails, the finally removes it so
            // no orphan public channel eats a limited slot.
            val id = telegramClient.ensurePublicShareChat(null, previewOnly)
            chatId = id
            val copy = publicCopy(id, file, onProgress)
                ?: return Result.Error(
                    tr("This file isn't on this phone or in your cloud anymore, so a link can't be made.")
                )
            // Audio/PDF/generic: register a direct byte source, or the
            // share page has nothing to play/show/download. Failure is
            // an honest error (retry), never a dead link; the public
            // copy just made is removed again.
            val fileUrl = directFileUrl(file, copy, previewOnly, onProgress)
            if (needsDirectFile(file.name, file.mimeType) && fileUrl == null) {
                withContext(NonCancellable) {
                    runCatching { telegramClient.deleteMessages(id, listOf(copy.messageId)) }
                }
                return Result.Error(
                    tr("Couldn't prepare this file for sharing. Check your internet and try again.")
                )
            }
            // If saving the link fails, delete the public copy just made:
            // an unsaved copy is a live link nobody can revoke.
            val url = try {
                val link = telegramClient.publicMessageLink(id, copy.messageId)
                val protection = protectionOf(password, expiryDays)
                val (megh, code) = brandedUrl(link, file.name, file.mimeType, file.sizeBytes, previewOnly, fileUrl, protection)
                val owner = currentOwnerId()
                save { list -> list.filterNot {
                        it.fileId == file.id &&
                            (it.ownerId == null || it.ownerId == owner)
                    } +
                    Link(file.id, id, copy.messageId, megh, System.currentTimeMillis(), previewOnly, code, mediaVersion = 2, fileUrl = fileUrl, ownChannel = true, ownerId = owner,
                        passwordHash = protection?.hash, passwordSalt = protection?.salt,
                        expiresAt = protection?.expiresAt, expiryDays = expiryDays,
                        contentHash = file.contentHash, sizeBytes = file.sizeBytes,
                        modifiedAt = file.modifiedAt) }
                megh
            } catch (e: Exception) {
                withContext(NonCancellable) {
                    runCatching { telegramClient.deleteMessages(id, listOf(copy.messageId)) }
                    fileUrl?.let { backend.deleteShareFile(it) }
                }
                throw e
            }
            keepChannel = true
            recordShareCreated(file.id, file.name)
            Result.Ok(url)
        } catch (e: CancellationException) {
            throw e
        } catch (e: TelegramException) {
            Result.Error(tr(e.message))
        } catch (e: Exception) {
            Result.Error(tr("Couldn't create the link. Check your internet and try again."))
        } finally {
            if (!keepChannel) chatId?.let { dropShareChannel(it) }
        }
    }

    /**
     * The public copy of [file] in the share channel, or null when the
     * file exists neither in the cloud nor on this phone. Cloud first:
     * copy inside Telegram, refreshing a null/stale remoteFileId from the
     * stored chat/message (remote ids change between sessions — that, not
     * a missing upload, is what blocked Cloud Gallery shares). Only when
     * there is no usable cloud copy is the phone file uploaded, with
     * progress; the original is read, never moved or deleted.
     */
    private suspend fun publicCopy(
        shareChatId: Long,
        file: DriveFile,
        onProgress: ((Int) -> Unit)?
    ): com.drdisagree.teledrive.core.telegram.RemoteDocument? {
        val caption = file.name + tr("\nShared with Megh Drive")
        if (file.hasRemoteCopy) {
            var remoteFileId = file.remoteFileId
                ?: runCatching {
                    telegramClient.getDocument(file.chatId!!, file.messageId!!)?.remoteFileId
                }.getOrNull()
            var failure: TelegramException? = null
            while (remoteFileId != null) {
                try {
                    return telegramClient.copyShareMedia(
                        shareChatId, remoteFileId, file.name, file.mimeType, caption
                    )
                } catch (e: CancellationException) {
                    throw e
                } catch (e: TelegramException) {
                    failure = e
                    // Stale remote id: refresh once from the cloud message
                    // and retry; a different id is the only useful retry.
                    val fresh = runCatching {
                        telegramClient.getDocument(file.chatId!!, file.messageId!!)?.remoteFileId
                    }.getOrNull()
                    remoteFileId = fresh?.takeIf { it != remoteFileId }
                }
            }
            if (file.localPath == null) {
                // A document's remote id may not be reusable as native
                // photo/video/audio. Download the cloud original once
                // and upload it as native media instead of handing out
                // a document link whose preview/download are dead.
                val remoteId = file.remoteFileId ?: runCatching {
                    telegramClient.getDocument(file.chatId!!, file.messageId!!)?.remoteFileId
                }.getOrNull()
                if (remoteId != null && typeOf(file.name, file.mimeType) in
                    setOf("photo", "video", "audio")) {
                    val downloaded = downloadCloudCopy(remoteId, onProgress)
                    if (downloaded != null) {
                        return uploadToShareChat(
                            shareChatId, downloaded, file.name, file.mimeType, onProgress
                        )
                    }
                }
                // Cloud-only and the copy failed: surface the real reason
                // instead of pretending the file was never uploaded.
                failure?.let { throw it }
                throw TelegramException(
                    404,
                    tr("Couldn't find this file in your cloud. Check your internet and try again.")
                )
            }
            // Cloud copy unusable but the phone original is here: upload
            // that, so sharing still works in one tap.
        }
        val localPath = file.localPath?.takeIf { java.io.File(it).isFile } ?: return null
        return uploadToShareChat(shareChatId, localPath, file.name, file.mimeType, onProgress)
    }

    /** Downloads a cloud file to TDLib's cache; returns its local path. */
    private suspend fun downloadCloudCopy(
        remoteFileId: String,
        onProgress: ((Int) -> Unit)?
    ): String? {
        var path: String? = null
        runCatching {
            telegramClient.downloadDocument(remoteFileId).collect { event ->
                when (event) {
                    is com.drdisagree.teledrive.core.telegram.TelegramDownloadEvent.Progress ->
                        if (event.totalBytes > 0) {
                            onProgress?.invoke(
                                (event.transferredBytes * 100 / event.totalBytes)
                                    .toInt().coerceIn(0, 100)
                            )
                        }
                    is com.drdisagree.teledrive.core.telegram.TelegramDownloadEvent.Completed ->
                        path = event.localPath
                    else -> Unit
                }
            }
        }
        return path?.takeIf { java.io.File(it).isFile }
    }

    /** Uploads [path] to the share channel, reporting percent; original untouched. */
    private suspend fun uploadToShareChat(
        shareChatId: Long,
        path: String,
        name: String,
        mimeType: String,
        onProgress: ((Int) -> Unit)?
    ): com.drdisagree.teledrive.core.telegram.RemoteDocument {
        var completed: com.drdisagree.teledrive.core.telegram.RemoteDocument? = null
        telegramClient.uploadShareMedia(
            shareChatId, path, name, mimeType, name + tr("\nShared with Megh Drive")
        ).collect { event ->
            when (event) {
                is TelegramUploadEvent.Progress -> if (event.totalBytes > 0) {
                    onProgress?.invoke(
                        (event.transferredBytes * 100 / event.totalBytes)
                            .toInt().coerceIn(0, 100)
                    )
                }
                is TelegramUploadEvent.Completed -> completed = event.document
                is TelegramUploadEvent.Started -> onProgress?.invoke(0)
            }
        }
        return completed ?: throw TelegramException(
            0, tr("Upload didn't finish. Try again.")
        )
    }

    /**
     * Upload a phone file straight to the share channel and return
     * its public link. [linkKey] defaults to the local path;
     * Decrypt & Share passes the cloud file id instead, so the link
     * stays revocable from that file's info after decrypt commits.
     */
    suspend fun createFromLocal(
        path: String,
        name: String,
        mimeType: String,
        previewOnly: Boolean = false,
        linkKey: String? = null,
        password: String? = null,
        expiryDays: Int? = null,
        onProgress: ((Int) -> Unit)? = null
    ): Result = mutex.withLock {
        createFromLocalLocked(
            path, name, mimeType, previewOnly, linkKey, password, expiryDays, onProgress
        )
    }

    private suspend fun createFromLocalLocked(
        path: String,
        name: String,
        mimeType: String,
        previewOnly: Boolean,
        linkKey: String?,
        password: String?,
        expiryDays: Int?,
        onProgress: ((Int) -> Unit)?
    ): Result {
        val key = linkKey ?: ("local:" + path)
        if (java.io.File(path).length() > SINGLE_MESSAGE_LIMIT) {
            return Result.Error(
                tr("Files over 2 GB are stored in parts and can't be shared by one link yet.")
            )
        }
        val localFile = java.io.File(path)
        val localHash by lazy {
            com.drdisagree.teledrive.core.files.Hashing.sha256(localFile)
        }
        findLink(key)?.let { existing ->
            if (existing.ownChannel && existing.previewOnly == previewOnly &&
                reusable(existing, name, mimeType) &&
                sameVersion(
                    existing, localHash, localFile.length(), localFile.lastModified()
                ) &&
                sameProtection(existing, password, expiryDays)) {
                return Result.Ok(upgradedUrl(existing, name, mimeType, 0L))
            }
            val revoked = revokeLocked(key)
            if (revoked is Result.Error) return revoked
        }
        var chatId: Long? = null
        var keepChannel = false
        return try {
            // Own channel per share, as in createLocked.
            val id = telegramClient.ensurePublicShareChat(null, previewOnly)
            chatId = id
            val doc = uploadToShareChat(id, path, name, mimeType, onProgress)
            val fileUrl = if (needsDirectFile(name, mimeType)) {
                backend.uploadShareFile(path, name, mimeType, previewOnly, onProgress)
            } else null
            if (needsDirectFile(name, mimeType) && fileUrl == null) {
                withContext(NonCancellable) {
                    runCatching { telegramClient.deleteMessages(id, listOf(doc.messageId)) }
                }
                return Result.Error(
                    tr("Couldn't prepare this file for sharing. Check your internet and try again.")
                )
            }
            val url = try {
                val link = telegramClient.publicMessageLink(id, doc.messageId)
                val size = java.io.File(path).length()
                val protection = protectionOf(password, expiryDays)
                val (megh, code) = brandedUrl(link, name, mimeType, size, previewOnly, fileUrl, protection)
                val owner = currentOwnerId()
                save { list -> list.filterNot {
                        it.fileId == key &&
                            (it.ownerId == null || it.ownerId == owner)
                    } + Link(key, id, doc.messageId, megh, System.currentTimeMillis(), previewOnly, code, mediaVersion = 2, fileUrl = fileUrl, ownChannel = true, ownerId = owner,
                        passwordHash = protection?.hash, passwordSalt = protection?.salt,
                        expiresAt = protection?.expiresAt, expiryDays = expiryDays,
                        contentHash = localHash, sizeBytes = size,
                        modifiedAt = localFile.lastModified()) }
                megh
            } catch (e: Exception) {
                withContext(NonCancellable) {
                    runCatching { telegramClient.deleteMessages(id, listOf(doc.messageId)) }
                    fileUrl?.let { backend.deleteShareFile(it) }
                }
                throw e
            }
            keepChannel = true
            recordShareCreated(key, name)
            Result.Ok(url)
        } catch (e: CancellationException) {
            throw e
        } catch (e: TelegramException) {
            Result.Error(tr(e.message))
        } catch (e: Exception) {
            Result.Error(tr("Couldn't create the link. Connect Telegram, check internet and try again."))
        } finally {
            if (!keepChannel) chatId?.let { dropShareChannel(it) }
        }
    }

    suspend fun revoke(fileId: String): Result = mutex.withLock { revokeLocked(fileId) }

    private suspend fun revokeLocked(fileId: String): Result {
        val link = findLink(fileId) ?: return Result.Ok("")
        return try {
            telegramClient.deleteMessages(link.chatId, listOf(link.messageId))
            // The copy is gone, so the link is dead either way; removing
            // the short-code doc is best-effort cleanup.
            link.code?.let { backend.deleteShareLink(it) }
            link.fileUrl?.let { backend.deleteShareFile(it) }
            // Own-channel share: remove the channel too, freeing the
            // public-channel slot. Best-effort — the message is already
            // gone, so the link is dead either way. Old shared-channel
            // links never delete that channel (other links live there).
            if (link.ownChannel) {
                runCatching { telegramClient.deleteStorageChannel(link.chatId) }
            }
            save { list -> list.filterNot {
                it.fileId == fileId && it.chatId == link.chatId &&
                    it.messageId == link.messageId
            } }
            Result.Ok("")
        } catch (e: CancellationException) {
            throw e
        } catch (e: TelegramException) {
            Result.Error(e.message)
        } catch (e: Exception) {
            Result.Error(tr("Couldn't remove the link. Try again."))
        }
    }

    /** Revokes every link in [fileIds]; returns the first error, if any. */
    suspend fun revokeAll(fileIds: Collection<String>): Result = mutex.withLock {
        for (fileId in fileIds.distinct()) {
            val result = revokeLocked(fileId)
            if (result is Result.Error) return@withLock result
        }
        Result.Ok("")
    }

    /** Removes a just-made share channel whose share failed. */
    private suspend fun dropShareChannel(chatId: Long) {
        withContext(NonCancellable) {
            runCatching { telegramClient.deleteStorageChannel(chatId) }
        }
    }

    private suspend fun save(change: (List<Link>) -> List<Link>) {
        // No claiming: a legacy unstamped link is stamped only by
        // verifyLegacyOwner, after Telegram confirms this account
        // created its share channel.
        dataStore.edit { prefs ->
            val current = prefs[LINKS]?.let { runCatching { json.decodeFromString<List<Link>>(it) }.getOrNull() }.orEmpty()
            prefs[LINKS] = json.encodeToString(change(current))
        }
    }

    /**
     * The link to show/copy for a stored [link]. Links made before the
     * branded page stored the raw t.me URL — convert those on the fly so
     * an old link is never handed out again.
     */
    fun displayUrl(link: Link, name: String, mimeType: String, sizeBytes: Long): String = when {
        link.code != null -> "https://megh-drive.pages.dev/s/${link.code}"
        link.url.startsWith("https://megh-drive.pages.dev/s/") -> link.url
        else -> meghShareUrl(link.url, name, mimeType, sizeBytes, link.previewOnly, link.fileUrl)
    }

    /**
     * Short link for a fresh public copy, or the old long branded link
     * when the code cannot be registered (rules not published yet, no
     * Firebase, network). Returns the URL and its code (null on fallback).
     * Hidden/encrypted files never reach here (blockReason).
     */
    private suspend fun brandedUrl(
        telegramLink: String, name: String, mimeType: String,
        sizeBytes: Long, previewOnly: Boolean, fileUrl: String? = null,
        protection: Protection? = null
    ): Pair<String, String?> {
        val channelMessage = channelMessageOf(telegramLink)
        if (channelMessage == null) {
            // A password/expiry link must never fall back to the long
            // link: that link carries no password and no expiry, so
            // handing it out would silently drop the protection.
            if (protection != null) throw TelegramException(
                0, tr("Couldn't create the protected link. Check your internet and try again.")
            )
            return meghShareUrl(telegramLink, name, mimeType, sizeBytes, previewOnly, fileUrl) to null
        }
        val code = registerCode(
            channelMessage.first, channelMessage.second, name, mimeType,
            sizeBytes, previewOnly, fileUrl, protection
        )
        return if (code != null) {
            "https://megh-drive.pages.dev/s/$code" to code
        } else if (protection != null) {
            throw TelegramException(
                0, tr("Couldn't create the protected link. Check your internet and try again.")
            )
        } else {
            meghShareUrl(telegramLink, name, mimeType, sizeBytes, previewOnly, fileUrl) to null
        }
    }

    /** Password hash/salt + expiry registered for one protected link. */
    private class Protection(
        val hash: String?, val salt: String?, val expiresAt: Long?
    )

    private fun protectionOf(password: String?, expiryDays: Int?): Protection? {
        val pw = password?.takeIf { it.isNotBlank() }
        if (pw == null && expiryDays == null) return null
        val salt = pw?.let {
            ByteArray(16).also { java.security.SecureRandom().nextBytes(it) }
        }
        return Protection(
            hash = pw?.let { pbkdf2(it, salt!!) },
            salt = salt?.let { java.util.Base64.getEncoder().encodeToString(it) },
            expiresAt = expiryDays?.let {
                System.currentTimeMillis() + it.coerceIn(1, 365) * 86_400_000L
            }
        )
    }

    private fun pbkdf2(password: String, salt: ByteArray): String {
        val spec = javax.crypto.spec.PBEKeySpec(
            password.toCharArray(), salt, PBKDF2_ITERATIONS, 256
        )
        val key = javax.crypto.SecretKeyFactory
            .getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        return java.util.Base64.getEncoder().encodeToString(key)
    }

    /** Same password + expiry choice as the stored link, still live. */
    private fun sameProtection(
        existing: Link, password: String?, expiryDays: Int?
    ): Boolean {
        if (existing.expiryDays != expiryDays) return false
        val expiresAt = existing.expiresAt
        if (expiresAt != null && expiresAt <= System.currentTimeMillis()) return false
        val pw = password?.takeIf { it.isNotBlank() }
        if (pw == null) return !existing.hasPassword
        val salt = existing.passwordSalt ?: return false
        val hash = existing.passwordHash ?: return false
        val saltBytes = runCatching {
            java.util.Base64.getDecoder().decode(salt)
        }.getOrNull() ?: return false
        return java.security.MessageDigest.isEqual(
            pbkdf2(pw, saltBytes).toByteArray(), hash.toByteArray()
        )
    }

    /**
     * The stored link still serves this exact file version. A legacy
     * link with no stamp (sizeBytes 0) is recreated once, so an old
     * version is never handed out again.
     */
    private fun sameVersion(
        existing: Link, contentHash: String?, sizeBytes: Long, modifiedAt: Long
    ): Boolean {
        if (existing.sizeBytes == 0L) return false
        if (existing.sizeBytes != sizeBytes) return false
        if (existing.contentHash != null && contentHash != null) {
            return existing.contentHash == contentHash
        }
        return existing.modifiedAt == modifiedAt
    }

    /**
     * A link created before short codes existed gets one the next time it
     * is shared, so old shares become short without a new public copy.
     * Any failure just hands back the stored link as before.
     */
    private suspend fun upgradedUrl(
        existing: Link, name: String, mimeType: String, sizeBytes: Long
    ): String {
        if (existing.code != null) return displayUrl(existing, name, mimeType, sizeBytes)
        val (channel, messageId) = channelMessageOf(existing.url)
            ?: return displayUrl(existing, name, mimeType, sizeBytes)
        val code = registerCode(
            channel, messageId, name, mimeType, sizeBytes, existing.previewOnly,
            existing.fileUrl
        ) ?: return displayUrl(existing, name, mimeType, sizeBytes)
        val url = "https://megh-drive.pages.dev/s/$code"
        runCatching {
            save { list -> list.map {
                if (it.fileId == existing.fileId &&
                    it.chatId == existing.chatId &&
                    it.messageId == existing.messageId
                ) it.copy(url = url, code = code) else it
            } }
        }
        return url
    }

    /** Tries a few random 6-char codes; null when registration is unavailable. */
    private suspend fun registerCode(
        channel: String, messageId: Long, name: String, mimeType: String,
        sizeBytes: Long, previewOnly: Boolean, fileUrl: String? = null,
        protection: Protection? = null
    ): String? {
        repeat(6) {
            val code = randomCode()
            when (backend.createShareLink(
                code, channel, messageId, name, typeOf(name, mimeType), sizeBytes, previewOnly,
                fileUrl, protection?.hash, protection?.salt, protection?.expiresAt
            )) {
                ProBackend.ShareCreate.CREATED -> return code
                ProBackend.ShareCreate.COLLISION -> Unit // fresh code, try again
                ProBackend.ShareCreate.UNAVAILABLE -> return null
            }
        }
        return null
    }

    private fun randomCode(): String {
        // No 0/O/1/l/I: codes get read aloud and typed by hand.
        val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnpqrstuvwxyz23456789"
        val random = java.security.SecureRandom()
        return (1..6).map { alphabet[random.nextInt(alphabet.length)] }.joinToString("")
    }

    // Cloud rows often carry application/octet-stream (Telegram document
    // copies), so the extension decides when the MIME type does not —
    // otherwise a photo registered as "file" showed "Preview is not
    // available" on the share page instead of the picture.
    private fun typeOf(name: String, mimeType: String): String {
        val ext = name.substringAfterLast('.', "").lowercase()
        return when {
            mimeType.startsWith("image/") ||
                ext in setOf("jpg", "jpeg", "png", "gif", "webp", "bmp", "avif", "heic", "heif") -> "photo"
            mimeType.startsWith("video/") ||
                ext in setOf("mp4", "mov", "mkv", "webm", "avi", "3gp", "m4v") -> "video"
            mimeType.startsWith("audio/") ||
                ext in setOf("mp3", "m4a", "aac", "ogg", "opus", "wav", "flac") -> "audio"
            mimeType == "application/pdf" || ext == "pdf" -> "pdf"
            else -> "file"
        }
    }

    /**
     * (channel, messageId) out of a t.me link or an old branded token
     * (megh-drive.pages.dev/s/<channel>-<message>#...), else null.
     */
    private fun channelMessageOf(url: String): Pair<String, Long>? {
        val clean = url.substringBefore('#').substringBefore('?')
        val tg = clean.removePrefix("https://t.me/").removePrefix("http://t.me/")
        if (tg != clean) {
            val parts = tg.split('/').filter { it.isNotBlank() }
            if (parts.size >= 2) {
                val id = parts.last().toLongOrNull()
                if (id != null) return parts[parts.size - 2] to id
            }
            return null
        }
        val token = clean.removePrefix("https://megh-drive.pages.dev/s/")
        if (token != clean) {
            val dash = token.lastIndexOf('-')
            if (dash > 0) {
                val id = token.substring(dash + 1).toLongOrNull()
                if (id != null) return token.substring(0, dash) to id
            }
        }
        return null
    }

    private fun meghShareUrl(
        telegramLink: String, name: String, mimeType: String,
        sizeBytes: Long, previewOnly: Boolean, fileUrl: String? = null
    ): String {
        fun enc(v: String) = java.net.URLEncoder.encode(v, "UTF-8").replace("+", "%20")
        // Fallback only (short-code registration unavailable):
        // megh-drive.pages.dev/s/<channel>-<message> with the file data in
        // the hash. u= is the plain t.me link — the share page streams it
        // through the website worker, never a Telegram embed iframe.
        val parts = telegramLink.removePrefix("https://t.me/").removePrefix("http://t.me/")
            .substringBefore('?').split('/').filter { it.isNotBlank() }
        val token = when {
            parts.size >= 2 -> parts[parts.size - 2] + "-" + parts.last()
            parts.size == 1 -> parts[0]
            else -> "file"
        }
        // With a direct byte source the long link streams/downloads
        // from it (u/dl as https file URL), so audio/PDF/file shares
        // still work when short-code registration is unavailable
        // (e.g. Firestore rules with the fileUrl field not published).
        // Preview-only NEVER hands out that direct URL as u/dl: u stays
        // the Telegram copy and the byte source rides as pv=, which the
        // share page only streams inline through the website worker
        // (server-side download block; the byte store also refuses
        // direct reads of preview-only copies).
        val stream = fileUrl ?: telegramLink
        val hash = buildString {
            append("n=").append(enc(name))
            append("&t=").append(typeOf(name, mimeType))
            if (sizeBytes > 0) append("&s=").append(sizeBytes)
            if (previewOnly) {
                append("&u=").append(enc(telegramLink))
                if (fileUrl != null) append("&pv=").append(enc(fileUrl))
            } else {
                append("&u=").append(enc(stream))
                append("&dl=").append(enc(stream))
            }
        }
        return "https://megh-drive.pages.dev/s/$token#$hash"
    }

    /** Photo/video stream from the Telegram embed; everything else
     *  (audio, PDF, generic files/apps) needs a direct byte source. */
    private fun needsDirectFile(name: String, mimeType: String): Boolean =
        typeOf(name, mimeType) !in setOf("photo", "video")

    /** An existing link can be handed out again only when its share
     *  page can actually serve the file: native-media photo/video, or
     *  a registered direct byte source for the rest. */
    private fun reusable(existing: Link, name: String, mimeType: String): Boolean =
        existing.mediaVersion >= 1 &&
            (!needsDirectFile(name, mimeType) || existing.fileUrl != null)

    /**
     * Uploads the byte copy for an audio/PDF/generic share and returns
     * its fileUrl (null when not needed or unavailable). Bytes come
     * from the phone original when present, else the public copy just
     * made is downloaded once from Telegram and re-uploaded to the
     * byte store; the user's original is never touched.
     */
    private suspend fun directFileUrl(
        file: DriveFile,
        copy: com.drdisagree.teledrive.core.telegram.RemoteDocument,
        previewOnly: Boolean,
        onProgress: ((Int) -> Unit)?
    ): String? {
        if (!needsDirectFile(file.name, file.mimeType)) return null
        val path = file.localPath?.takeIf { java.io.File(it).isFile }
            ?: downloadCloudCopy(copy.remoteFileId, onProgress)
            ?: return null
        return backend.uploadShareFile(path, file.name, file.mimeType, previewOnly, onProgress)
    }

    private companion object {
        val LINKS = stringPreferencesKey("gochao_share_links")
        const val SINGLE_MESSAGE_LIMIT = 4000L * 512 * 1024
        // Byte-copy cap for audio/PDF/generic shares: chunked upload
        // (8 MiB parts) up to the same 2 GB single-message limit
        // (share-file Worker enforces the same cap).
        const val DIRECT_FILE_LIMIT = SINGLE_MESSAGE_LIMIT
        // Must match the website worker's PBKDF2 iteration count.
        const val PBKDF2_ITERATIONS = 200_000
    }
}
