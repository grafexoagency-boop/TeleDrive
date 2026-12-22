package com.drdisagree.teledrive.data.repository

import com.drdisagree.teledrive.core.common.AppError
import com.drdisagree.teledrive.core.common.AppResult
import com.drdisagree.teledrive.core.common.SafeLog
import com.drdisagree.teledrive.core.dispatchers.DispatcherProvider
import com.drdisagree.teledrive.core.files.AppStoragePaths
import com.drdisagree.teledrive.core.files.DriveFolderMapper
import com.drdisagree.teledrive.core.files.Hashing
import com.drdisagree.teledrive.core.files.LocalCleanup
import com.drdisagree.teledrive.core.files.MimeTypes
import com.drdisagree.teledrive.core.media.MediaMetadataExtractor
import com.drdisagree.teledrive.core.transfer.BackupSessionTracker
import com.drdisagree.teledrive.data.local.dao.BackupDao
import com.drdisagree.teledrive.data.local.dao.FileDao
import com.drdisagree.teledrive.data.local.dao.TransferDao
import com.drdisagree.teledrive.data.local.entity.BackupRecordEntity
import com.drdisagree.teledrive.data.local.entity.BackupSessionEntity
import com.drdisagree.teledrive.data.local.entity.FileEntity
import com.drdisagree.teledrive.data.local.entity.SessionTransferStats
import com.drdisagree.teledrive.data.local.entity.TransferEntity
import com.drdisagree.teledrive.data.mapper.toDomain
import com.drdisagree.teledrive.domain.model.BackupDecision
import com.drdisagree.teledrive.domain.model.BackupLiveState
import com.drdisagree.teledrive.domain.model.BackupPhase
import com.drdisagree.teledrive.domain.model.BackupSession
import com.drdisagree.teledrive.domain.model.BackupSessionStatus
import com.drdisagree.teledrive.domain.model.BackupState
import com.drdisagree.teledrive.domain.model.BackupTrigger
import com.drdisagree.teledrive.domain.model.ExclusionType
import com.drdisagree.teledrive.domain.model.FileCategory
import com.drdisagree.teledrive.domain.model.RestoreFolder
import com.drdisagree.teledrive.domain.model.RestoreLiveState
import com.drdisagree.teledrive.domain.model.RestorePhase
import com.drdisagree.teledrive.domain.model.TransferState
import com.drdisagree.teledrive.domain.repository.BackupRepository
import com.drdisagree.teledrive.domain.repository.ChannelRepository
import com.drdisagree.teledrive.domain.repository.ExclusionRepository
import com.drdisagree.teledrive.domain.repository.FileRepository
import com.drdisagree.teledrive.domain.repository.SettingsRepository
import com.drdisagree.teledrive.domain.usecase.DecideBackupActionUseCase
import com.drdisagree.teledrive.domain.usecase.ExclusionCandidate
import com.drdisagree.teledrive.domain.usecase.ExistingBackupRecord
import java.io.File
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Backup engine + the one shared live state.
 *
 * Scan and upload overlap: files are queued in small batches as the scan
 * finds them, so uploading starts long before the scan ends. The scan
 * runs in this repository's own scope (see [startBackupInBackground]),
 * never in a page's ViewModel, so leaving the Backup page cannot cancel
 * it or reset its state.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class BackupRepositoryImpl(
    private val backupDao: BackupDao,
    private val fileDao: FileDao,
    private val transferDao: TransferDao,
    private val transferRepository: TransferRepositoryImpl,
    private val backupSessionTracker: BackupSessionTracker,
    private val exclusionRepository: ExclusionRepository,
    private val settingsRepository: SettingsRepository,
    private val decideBackupAction: DecideBackupActionUseCase,
    private val mediaMetadataExtractor: MediaMetadataExtractor,
    private val folderPathResolver: FolderPathResolver,
    private val fileRepository: FileRepository,
    private val channelRepository: ChannelRepository,
    private val storagePaths: AppStoragePaths,
    private val dispatchers: DispatcherProvider
) : BackupRepository {

    private val scanLock = Mutex()
    private val scope = CoroutineScope(SupervisorJob() + dispatchers.io)

    private data class ScanState(
        val trigger: BackupTrigger,
        val id: String = UUID.randomUUID().toString(),
        val checked: Int = 0,
        val total: Int = 0,
        val paused: Boolean = false,
        val cancelled: Boolean = false,
        val sessionId: String? = null,
        val etaSeconds: Long? = null,
        val startedAt: Long = System.currentTimeMillis()
    )

    private data class Notice(val error: AppError? = null, val text: String? = null)

    private data class RestoreSession(
        val fileIds: Set<String>,
        val folderByFileId: Map<String, String>,
        val totalBytes: Long,
        val startedAt: Long,
        val enqueueDone: Boolean = false,
        /** Files that never got a transfer row (queueing failed). */
        val queueFailed: Int = 0
    )

    private val scanState = MutableStateFlow<ScanState?>(null)
    private val notice = MutableStateFlow<Notice?>(null)
    private val restoreSession = MutableStateFlow<RestoreSession?>(null)

    // Speed smoothing for the countdown (single collector: stateIn below).
    private val heldSpeed = HeldSpeed()
    private val heldRestoreSpeed = HeldSpeed()

    /**
     * Last known transfer speed, held across the short gaps between
     * files where the raw speed drops to 0. Without the hold the
     * countdown and the speed line vanished and came back every time
     * one file finished and the next had not started yet (flicker).
     * The held speed stays for up to [HOLD_MS] after the last real
     * reading, then hides instead of pretending it still holds;
     * pause / finish clears it at once.
     */
    private class HeldSpeed {
        private var smoothed = 0L
        private var lastRawAt = 0L
        private var key: String? = null
        private var shownEta: Long? = null

        fun clear() {
            smoothed = 0L
            lastRawAt = 0L
            key = null
            shownEta = null
        }

        /** Speed to display now; 0 when nothing is known any more. */
        fun update(raw: Long, sessionKey: String?, now: Long): Long {
            if (sessionKey != key) {
                clear()
                key = sessionKey
            }
            if (raw > 0) {
                smoothed = when {
                    smoothed <= 0 -> raw
                    // A long stall makes the old speed meaningless.
                    now - lastRawAt > HOLD_MS -> raw
                    else -> (smoothed * 85 + raw * 15) / 100
                }
                lastRawAt = now
                return smoothed
            }
            if (smoothed <= 0 || lastRawAt == 0L) return 0L
            // Hold through the gap between files; after HOLD_MS with
            // no real reading, hide rather than show a stale speed
            // (and a countdown computed from it) forever.
            return if (now - lastRawAt <= HOLD_MS) smoothed else 0L
        }

        /** Eta eased toward the freshly computed one: no sudden jumps. */
        fun easeEta(eta: Long?): Long? {
            if (eta == null) {
                shownEta = null
                return null
            }
            val previous = shownEta
            val eased = if (previous == null || eta == 0L) {
                eta
            } else {
                (previous * 3 + eta) / 4
            }
            shownEta = eased
            return eased
        }

        companion object {
            const val HOLD_MS = 30_000L
        }
    }

    override fun observeActiveSession(): Flow<BackupSession?> =
        backupDao.observeActiveSession().map { it?.toDomain() }

    override fun observeLastBackupAt(): Flow<Long?> = backupDao.observeLastBackupAt()

    private val sessionWithStats:
        Flow<Pair<BackupSessionEntity?, SessionTransferStats?>> =
        backupDao.observeActiveSession().flatMapLatest { session ->
            if (session == null) {
                flowOf(session to null)
            } else {
                transferDao.observeSessionStats(session.id).map { session to it }
            }
        }

    private val liveState: StateFlow<BackupLiveState> = combine(
        scanState,
        sessionWithStats,
        backupDao.observeRecentSessions(1),
        notice,
        backupDao.observeLastBackupAt()
    ) { scan, sessionAndStats, recent, noticeValue, lastBackupAt ->
        val (session, stats) = sessionAndStats
        deriveLiveState(scan, session, stats, recent.firstOrNull(), noticeValue, lastBackupAt)
    }.stateIn(scope, SharingStarted.Eagerly, BackupLiveState())

    override fun observeLiveState(): Flow<BackupLiveState> = liveState

    private fun deriveLiveState(
        scan: ScanState?,
        session: BackupSessionEntity?,
        stats: SessionTransferStats?,
        recent: BackupSessionEntity?,
        noticeValue: Notice?,
        lastBackupAt: Long?
    ): BackupLiveState {
        val paused = scan?.paused == true ||
            session?.status == BackupSessionStatus.PAUSED
        val rawSpeed = stats?.speedBytesPerSecond ?: 0L
        // Hold the last known speed through the gaps between files so
        // the countdown and speed line stay put instead of flickering;
        // paused / finished / idle clears it exactly as before.
        val speed = if (paused || (scan == null && session == null)) {
            heldSpeed.clear()
            0L
        } else {
            heldSpeed.update(
                rawSpeed,
                session?.id ?: scan?.sessionId,
                System.currentTimeMillis()
            )
        }

        fun eta(): Long? {
            if (stats == null || speed <= 0) return heldSpeed.easeEta(null)
            val remaining = (stats.totalBytes - stats.transferredBytes).coerceAtLeast(0)
            return heldSpeed.easeEta(remaining / speed)
        }

        val base = BackupLiveState(
            sessionId = session?.id ?: scan?.sessionId,
            trigger = scan?.trigger ?: session?.trigger ?: recent?.trigger,
            scanChecked = scan?.checked ?: 0,
            scanTotal = scan?.total ?: 0,
            completedFiles = stats?.completedFiles ?: session?.completedFiles ?: 0,
            totalFiles = stats?.totalFiles ?: session?.totalFiles ?: 0,
            totalProtectedFiles = maxOf(
                scan?.total ?: 0,
                (stats?.totalFiles ?: session?.totalFiles ?: 0) +
                    (session?.skippedFiles ?: 0)
            ),
            failedFiles = stats?.failedFiles ?: session?.failedFiles ?: 0,
            speedBytesPerSecond = speed,
            lastBackupAt = lastBackupAt,
            notice = noticeValue?.error,
            noticeText = noticeValue?.text
        )
        return when {
            scan != null -> base.copy(
                phase = if (scan.paused) BackupPhase.PAUSED else BackupPhase.SCANNING,
                etaSeconds = if (scan.paused) null else scan.etaSeconds
            )
            session != null -> base.copy(
                phase = when (session.status) {
                    BackupSessionStatus.PAUSED -> BackupPhase.PAUSED
                    BackupSessionStatus.SCANNING, BackupSessionStatus.RUNNING ->
                        if ((stats?.runningFiles ?: 0) == 0 &&
                            (stats?.queuedFiles ?: 0) > 0
                        ) {
                            BackupPhase.WAITING
                        } else {
                            BackupPhase.BACKING_UP
                        }
                    else -> BackupPhase.BACKING_UP
                },
                etaSeconds = if (session.status == BackupSessionStatus.PAUSED) {
                    null
                } else {
                    eta()
                }
            )
            recent?.status == BackupSessionStatus.COMPLETED -> base.copy(
                phase = BackupPhase.DONE,
                sessionId = recent.id,
                completedFiles = recent.completedFiles,
                totalFiles = recent.totalFiles,
                failedFiles = recent.failedFiles,
                totalProtectedFiles = recent.totalFiles + recent.skippedFiles,
                speedBytesPerSecond = 0,
                etaSeconds = null
            )
            recent?.status == BackupSessionStatus.COMPLETED_WITH_ERRORS ||
                recent?.status == BackupSessionStatus.FAILED -> base.copy(
                phase = BackupPhase.FAILED,
                sessionId = recent.id,
                completedFiles = recent.completedFiles,
                totalFiles = recent.totalFiles,
                failedFiles = recent.failedFiles,
                totalProtectedFiles = recent.totalFiles + recent.skippedFiles,
                speedBytesPerSecond = 0,
                etaSeconds = null
            )
            else -> base.copy(phase = BackupPhase.IDLE, speedBytesPerSecond = 0)
        }
    }

    private val restoreState: StateFlow<RestoreLiveState> = combine(
        restoreSession,
        transferDao.observeRestores()
    ) { session, restores ->
        deriveRestoreState(session, restores)
    }.stateIn(scope, SharingStarted.Eagerly, RestoreLiveState())

    override fun observeRestoreState(): Flow<RestoreLiveState> = restoreState

    init {
        // Restore finished (or failed): notify once per restore run.
        // The session start identifies the run; a settled state left on
        // screen must not notify again on every recomposition/collect.
        scope.launch {
            var notifiedFor: Long? = null
            restoreState.collect { state ->
                val startedAt = restoreSession.value?.startedAt
                if ((state.phase == RestorePhase.DONE ||
                        state.phase == RestorePhase.FAILED) &&
                    startedAt != null && notifiedFor != startedAt
                ) {
                    notifiedFor = startedAt
                    runCatching {
                        backupSessionTracker.onRestoreSettled(
                            sessionKey = startedAt.toString(),
                            completedFiles = state.completedFiles,
                            totalFiles = state.totalFiles,
                            failedFiles = state.failedFiles
                        )
                    }
                }
            }
        }
    }

    private fun deriveRestoreState(
        session: RestoreSession?,
        restores: List<TransferEntity>
    ): RestoreLiveState {
        val unfinished = restores.filter { !it.state.isTerminal }
        // After a process restart the in-memory session is gone, but the
        // restore rows are the truth: rebuild from the unfinished ones.
        val effective = session ?: unfinished.takeIf { it.isNotEmpty() }?.let {
            RestoreSession(
                fileIds = it.mapNotNull { transfer -> transfer.fileId }.toSet(),
                folderByFileId = emptyMap(),
                totalBytes = it.sumOf { transfer -> transfer.sizeBytes },
                startedAt = it.minOf { transfer -> transfer.createdAt },
                enqueueDone = true
            )
        } ?: run {
            heldRestoreSpeed.clear()
            return RestoreLiveState()
        }

        val mine = restores.filter {
            it.fileId in effective.fileIds &&
                (it.createdAt >= effective.startedAt - 1_000 || !it.state.isTerminal)
        }
        val completed = mine.count { it.state == TransferState.COMPLETED }
        val mineFailed = mine.count {
            it.state == TransferState.FAILED || it.state == TransferState.CANCELLED
        }
        // Files that could not even be queued are failed too: without
        // them a partly-queued restore settled as Done, and a restore
        // where queueing failed for every file stayed Restoring forever.
        val failed = mineFailed + effective.queueFailed
        val running = mine.filter { it.state == TransferState.RUNNING }
        val queued = mine.count { it.state == TransferState.QUEUED }
        val paused = mine.count { it.state == TransferState.PAUSED }
        val total = effective.fileIds.size
        val transferred = mine.sumOf {
            when (it.state) {
                TransferState.COMPLETED -> it.sizeBytes
                TransferState.RUNNING -> minOf(it.transferredBytes, it.sizeBytes)
                else -> 0L
            }
        }
        val current = running.firstOrNull()
        // Settled once queueing finished and nothing is unfinished.
        // The old test also demanded a transfer row or a queue
        // failure, so a restore where every file turned out present
        // (or its rows were cleared) showed Restoring forever.
        val settled = effective.enqueueDone &&
            running.isEmpty() && queued == 0 && paused == 0 &&
            completed + mineFailed >= mine.size
        // Same hold as backup: the countdown and speed line stay put
        // through the gaps between files instead of flickering.
        val rawSpeed = running.sumOf { it.speedBytesPerSecond }
        val restorePaused = paused > 0 && running.isEmpty() && queued == 0
        val speed = if (settled || restorePaused) {
            heldRestoreSpeed.clear()
            0L
        } else {
            heldRestoreSpeed.update(
                rawSpeed,
                effective.startedAt.toString(),
                System.currentTimeMillis()
            )
        }
        return RestoreLiveState(
            phase = when {
                settled && failed > 0 -> RestorePhase.FAILED
                settled -> RestorePhase.DONE
                paused > 0 && running.isEmpty() && queued == 0 -> RestorePhase.PAUSED
                running.isEmpty() && queued > 0 -> RestorePhase.WAITING
                else -> RestorePhase.RESTORING
            },
            completedFiles = completed,
            totalFiles = total,
            failedFiles = failed,
            totalBytes = effective.totalBytes,
            speedBytesPerSecond = speed,
            etaSeconds = heldRestoreSpeed.easeEta(
                if (speed > 0 && !settled && paused == 0) {
                    (effective.totalBytes - transferred).coerceAtLeast(0) / speed
                } else {
                    null
                }
            ),
            currentFolder = current?.fileId?.let { effective.folderByFileId[it] },
            currentFile = current?.displayName
        )
    }

    override fun startBackupInBackground(trigger: BackupTrigger) {
        // Instant feedback, and the old message is gone the moment a new
        // backup starts (never a stale "already backed up" over a run).
        notice.value = null
        if (scanState.value == null && liveState.value.sessionId == null) {
            scanState.value = ScanState(trigger)
        }
        scope.launch {
            when (val result = startBackup(trigger)) {
                is AppResult.Success -> {
                    if (result.value == null && !liveState.value.isActive) {
                        notice.value = Notice(text = "Everything is already backed up")
                    }
                }
                is AppResult.Failure -> {
                    if (trigger == BackupTrigger.MANUAL) {
                        notice.value = Notice(error = result.error)
                    }
                }
            }
        }
    }

    override suspend fun startBackup(trigger: BackupTrigger): AppResult<String?> =
        withContext(dispatchers.io) { scanLock.withLock { runBackup(trigger) } }

    /** Bulk scan index: one query per table instead of several per file. */
    private class ScanIndex(
        val records: MutableMap<String, BackupRecordEntity>,
        val linked: Map<String, FileEntity>,
        val unlinked: Map<Pair<String, Long>, List<FileEntity>>,
        val trashedKeys: Set<Pair<String, Long>>
    )

    private suspend fun loadScanIndex(chatId: Long?): ScanIndex = ScanIndex(
        records = backupDao.recordsForChat(chatId)
            .associateBy { it.sourcePath }.toMutableMap(),
        linked = fileDao.backedUpLinkedFiles(chatId)
            .mapNotNull { entity -> entity.localPath?.let { it to entity } }
            .toMap(),
        unlinked = fileDao.unlinkedRemoteFiles(chatId)
            .groupBy { it.name to it.sizeBytes },
        trashedKeys = fileDao.trashedNameSizes(chatId)
            .map { it.name to it.sizeBytes }.toSet()
    )

    private suspend fun runBackup(trigger: BackupTrigger): AppResult<String?> {
        // Adopt the optimistic state the UI tap created (keeping a Pause
        // pressed in that instant), but own it by id so a queued second
        // run can never clear this run's state.
        val existing = scanState.value
        val own = ScanState(
            trigger = trigger,
            paused = existing?.paused ?: false,
            startedAt = existing?.startedAt ?: System.currentTimeMillis()
        )
        scanState.value = own
        try {
            return runBackupLocked(trigger)
        } finally {
            // The scan state only lives for the scan; the session row (or
            // the recent-session row) carries the state from here on.
            if (scanState.value?.id == own.id) scanState.value = null
        }
    }

    private suspend fun runBackupLocked(trigger: BackupTrigger): AppResult<String?> {
        val prefs = settingsRepository.preferences.first()
        // Auto backup off means off: scheduled/instant/catch-up runs never
        // start; only an explicit manual "Backup now" may run. Checked
        // before the active-session test so a paused auto session cannot
        // turn an automatic trigger into a retryable "already running".
        if (trigger != BackupTrigger.MANUAL && !prefs.autoBackupEnabled) {
            return AppResult.Failure(
                AppError.UnsupportedOperation("Automatic backup is off.")
            )
        }
        val active = backupDao.activeSession()
        if (active != null) {
            if (trigger != BackupTrigger.MANUAL) {
                return AppResult.Failure(AppError.BackupAlreadyRunning)
            }
            // "Backup now" while an automatic session exists (running but
            // held by Wi-Fi-only/charging, or paused): take that session
            // over as a manual run so it starts on the first press, instead
            // of failing or needing pause-then-resume by hand.
            scanState.value = null
            resumeBackup(active.id, manual = true)
            return AppResult.Success(active.id)
        }
        val activeChatId = prefs.storageChatId
        val folders = if (activeChatId != null) {
            channelRepository.activeBackupFolders(activeChatId)
        } else {
            emptySet()
        }
        if (folders.isEmpty()) {
            return AppResult.Failure(
                AppError.UnsupportedOperation(
                    "No backup folders selected. Pick folders in Settings, " +
                            "or upload files from Files."
                )
            )
        }

        backupDao.deleteOrphanedRecords()
        val exclusions = exclusionRepository.getEnabled()
        val maxSizeMb = listOf(prefs.backupMaxFileSizeMb, prefs.gochaoMaxUploadMb)
            .filter { it > 0 }
            .minOrNull() ?: 0
        val maxSizeBytes = maxSizeMb.toLong() * 1024 * 1024
        val skipHidden = exclusions.any { it.type == ExclusionType.HIDDEN }

        // Real scan progress needs the real total: one fast listing pass
        // (names only, no database, no hashing), then the checking pass.
        val totalCandidates = scanCandidates(folders, skipHidden).files.count()
        scanState.update { it?.copy(total = totalCandidates, checked = 0) }
        val index = loadScanIndex(activeChatId)
        // Phone favorites hand over to their cloud copy. Read once per
        // run (never per file): files already backed up are marked
        // favorite here, new ones carry it from registerFile/adoption,
        // and the phone entry is dropped once the cloud copy holds it.
        val phoneFavorites = settingsRepository.phoneFavoritePaths()
        if (phoneFavorites.isNotEmpty()) {
            val handedOver = phoneFavorites.mapNotNull { path ->
                index.linked[path]?.let { path to it }
            }
            val toMark = handedOver.filter { !it.second.isFavorite }
                .map { it.second.id }
            if (toMark.isNotEmpty()) fileRepository.setFilesFavorite(toMark, true)
            if (handedOver.isNotEmpty()) {
                settingsRepository.removePhoneFavoritePaths(handedOver.map { it.first })
            }
        }
        val scan = scanCandidates(folders, skipHidden)

        var session: BackupSessionEntity? = null
        var enqueuedFiles = 0
        var enqueuedBytes = 0L
        var skipped = 0
        var queueProblems = 0
        var candidateCount = 0
        val reasons = mutableMapOf<BackupDecision, Int>()
        val batch = mutableListOf<File>()
        var lastProgressAt = 0L
        var lastChecked = 0
        var scanRate = 0.0

        suspend fun flushBatch() {
            if (batch.isEmpty()) return
            if (scanState.value?.cancelled == true) {
                batch.clear()
                return
            }
            val current = session ?: BackupSessionEntity(
                id = UUID.randomUUID().toString(),
                trigger = trigger,
                status = BackupSessionStatus.SCANNING,
                totalFiles = 0,
                skippedFiles = skipped,
                totalBytes = 0,
                startedAt = scanState.value?.startedAt ?: System.currentTimeMillis()
            ).also {
                backupDao.upsertSession(it)
                session = it
                scanState.update { state -> state?.copy(sessionId = it.id) }
            }
            val fileIds = batch.map {
                registerFile(
                    it, backupFolderIdFor(it, activeChatId), activeChatId,
                    phoneFavorites
                )
            }
            val batchBytes = batch.sumOf { it.length() }
            batch.clear()
            // Uploads start now, while the scan keeps checking: the
            // session stays SCANNING so it cannot settle early.
            val accepted = transferRepository.enqueueBackupBatch(
                fileIds, current.id,
                requeuePaused = trigger == BackupTrigger.MANUAL &&
                    scanState.value?.paused != true
            ).getOrNull() ?: 0
            enqueuedFiles += accepted
            enqueuedBytes += batchBytes
            // A file the queue rejected (too large, unreadable, gone)
            // must not vanish: the session settles with errors instead
            // of claiming everything is protected.
            val rejected = fileIds.distinct().size - accepted
            if (rejected > 0) {
                queueProblems += rejected
                SafeLog.w(TAG, "Backup queue rejected $rejected file(s)")
            }
            if (scanState.value?.paused == true) {
                pauseSessionTransfers(current.id)
            }
            backupDao.sessionById(current.id)?.let { row ->
                if (row.status == BackupSessionStatus.SCANNING) {
                    backupDao.updateSession(
                        row.copy(
                            totalFiles = maxOf(row.totalFiles, enqueuedFiles),
                            totalBytes = maxOf(row.totalBytes, enqueuedBytes),
                            skippedFiles = skipped
                        )
                    )
                }
            }
        }

        for (candidate in scan.files) {
            // Pause holds the scan itself (and its uploads); cancel stops it.
            while (scanState.value?.paused == true &&
                scanState.value?.cancelled != true
            ) {
                delay(200)
            }
            if (scanState.value?.cancelled == true) break
            candidateCount++

            val record = index.records[candidate.absolutePath]
            val adopted = record == null && adoptAlreadyCloud(
                candidate, activeChatId, index, phoneFavorites
            )
            if (adopted) {
                skipped++
            } else {
                val decision = decideBackupAction(
                    candidate = ExclusionCandidate(
                        absolutePath = candidate.absolutePath,
                        sizeBytes = candidate.length(),
                        mimeType = MimeTypes.fromFileName(candidate.name),
                        isHidden = candidate.name.startsWith('.')
                    ),
                    modifiedAt = candidate.lastModified(),
                    existingRecord = record?.let {
                        ExistingBackupRecord(
                            it.sizeBytes, it.modifiedAt, it.contentHash,
                            it.fingerprint
                        )
                    },
                    exclusions = exclusions,
                    maxFileSizeBytes = maxSizeBytes,
                    contentHashProvider = { Hashing.sha256(candidate) },
                    fingerprintProvider = { Hashing.fingerprint(candidate) }
                )
                if (decision == BackupDecision.BACKUP) {
                    batch.add(candidate)
                    if (batch.size >= ENQUEUE_BATCH) flushBatch()
                } else {
                    skipped++
                    reasons[decision] = (reasons[decision] ?: 0) + 1
                    // Legacy record without a fingerprint: backfill
                    // it now so the next same-size edit is caught.
                    if (record != null && record.fingerprint == null &&
                        decision == BackupDecision.SKIP_UNCHANGED
                    ) {
                        Hashing.fingerprint(candidate)?.let { fp ->
                            backupDao.upsertRecord(record.copy(fingerprint = fp))
                        }
                    }
                }
            }

            // Progress at most every 100 ms: exact counts, no UI churn.
            val now = System.currentTimeMillis()
            if (now - lastProgressAt >= 100 || candidateCount == totalCandidates) {
                if (lastProgressAt > 0 && now > lastProgressAt) {
                    val rate = (candidateCount - lastChecked) * 1000.0 /
                        (now - lastProgressAt)
                    scanRate = if (scanRate <= 0) rate else scanRate * 0.7 + rate * 0.3
                }
                lastProgressAt = now
                lastChecked = candidateCount
                val remaining = (totalCandidates - candidateCount).coerceAtLeast(0)
                scanState.update {
                    it?.copy(
                        checked = candidateCount,
                        etaSeconds = if (scanRate > 0) {
                            (remaining / scanRate).toLong()
                        } else {
                            null
                        }
                    )
                }
            }
        }
        flushBatch()

        if (scanState.value?.cancelled == true) {
            return AppResult.Success(session?.id)
        }
        // Unreadable folders are never silently dropped: with nothing
        // queued the run fails loudly; with uploads queued the session
        // settles with errors (never Protected) and a manual run says so.
        val problems = queueProblems + scan.unreadable
        if (problems > 0 && trigger == BackupTrigger.MANUAL) {
            notice.value = Notice(error = AppError.BackupFoldersUnreadable)
        }
        if (candidateCount == 0 && (scan.unreadable > 0 || storageUnreadable())) {
            return AppResult.Failure(AppError.BackupFoldersUnreadable)
        }
        val current = session
        if (current == null) {
            if (scan.unreadable > 0) {
                return AppResult.Failure(AppError.BackupFoldersUnreadable)
            }
            SafeLog.d(
                TAG,
                "Backup scan: nothing to do, $skipped of $candidateCount skipped, " +
                        "reasons=$reasons"
            )
            return AppResult.Success(null)
        }

        // The scan can take a while; if auto backup was switched off during
        // it, this automatic run pauses instead of uploading.
        backupDao.sessionById(current.id)?.let { row ->
            backupDao.updateSession(row.copy(skippedFiles = skipped))
        }
        if (problems > 0) {
            com.drdisagree.teledrive.core.transfer.BackupScanProblems
                .mark(current.id, problems)
        }
        val autoOff = trigger != BackupTrigger.MANUAL &&
            !settingsRepository.preferences.first().autoBackupEnabled
        when {
            autoOff || scanState.value?.paused == true -> {
                pauseSessionTransfers(current.id)
                backupDao.setSessionStatus(
                    current.id, BackupSessionStatus.PAUSED, null
                )
            }
            else -> backupDao.setSessionStatus(
                current.id, BackupSessionStatus.RUNNING, null
            )
        }
        backupSessionTracker.refresh(current.id)
        if (backupDao.sessionById(current.id)?.status ==
            BackupSessionStatus.CANCELLED
        ) {
            return AppResult.Success(null)
        }
        return AppResult.Success(current.id)
    }

    private suspend fun pauseSessionTransfers(sessionId: String) {
        setTransfers(sessionId, from = TransferState.QUEUED, to = TransferState.PAUSED)
        setTransfers(sessionId, from = TransferState.RUNNING, to = TransferState.PAUSED)
    }

    /**
     * A file already in the cloud is claimed, never uploaded again: a hand
     * upload linked to this path, a trashed copy, or (after a reinstall)
     * an identical unlinked cloud file. All lookups hit the bulk index;
     * hashing happens only when name+size already match a cloud file.
     */
    /** Phone favorite -> adopted cloud copy, then the phone entry goes. */
    private suspend fun handOverPhoneFavorite(
        candidate: File,
        fileId: String,
        alreadyFavorite: Boolean,
        phoneFavorites: Set<String>
    ) {
        if (candidate.absolutePath !in phoneFavorites) return
        if (!alreadyFavorite) fileRepository.setFilesFavorite(listOf(fileId), true)
        settingsRepository.removePhoneFavoritePaths(listOf(candidate.absolutePath))
    }

    private suspend fun adoptAlreadyCloud(
        candidate: File,
        chatId: Long?,
        index: ScanIndex,
        phoneFavorites: Set<String>
    ): Boolean {
        index.linked[candidate.absolutePath]?.let { linked ->
            // Same path but changed content is not backed up yet.
            // Same size is not same content: unchanged only when the
            // hash matches, or (no hash stored) the mtime also matches.
            val unchanged = linked.sizeBytes == candidate.length() && (
                if (linked.contentHash != null) {
                    Hashing.sha256(candidate) == linked.contentHash
                } else {
                    linked.modifiedAt == candidate.lastModified()
                }
                )
            if (unchanged) {
                handOverPhoneFavorite(
                    candidate, linked.id, linked.isFavorite, phoneFavorites
                )
                recordBackedUp(candidate, linked.id, linked.contentHash, chatId)
                index.records[candidate.absolutePath] = BackupRecordEntity(
                    id = UUID.randomUUID().toString(),
                    sourcePath = candidate.absolutePath,
                    fileId = linked.id,
                    sizeBytes = candidate.length(),
                    modifiedAt = candidate.lastModified(),
                    contentHash = linked.contentHash,
                    backedUpAt = System.currentTimeMillis(),
                    chatId = chatId
                )
                return true
            }
            return false
        }
        if ((candidate.name to candidate.length()) in index.trashedKeys) {
            val revived = fileRepository.reviveTrashedCopy(candidate.absolutePath) {
                backupFolderIdFor(candidate, chatId)
            }
            if (revived != null && revived.hasRemoteCopy) {
                recordBackedUp(candidate, revived.id, revived.contentHash, chatId)
                SafeLog.d(TAG, "Restored a trashed file instead of uploading a copy")
                return true
            }
        }
        val matches = index.unlinked[candidate.name to candidate.length()]
            .orEmpty()
            .filter { it.contentHash != null }
        if (matches.isNotEmpty()) {
            val localHash = Hashing.sha256(candidate)
            // Name+size alone can be a different file; without a matching
            // hash this candidate is uploaded, never adopted as backed up.
            val match = matches.firstOrNull {
                localHash != null && it.contentHash == localHash
            }
            if (match != null) {
                fileDao.setLocalPath(match.id, candidate.absolutePath)
                handOverPhoneFavorite(
                    candidate, match.id, match.isFavorite, phoneFavorites
                )
                recordBackedUp(candidate, match.id, localHash, chatId)
                SafeLog.d(TAG, "Linked an existing upload to its local copy")
                return true
            }
        }
        return false
    }
    private suspend fun recordBackedUp(
        candidate: File,
        fileId: String,
        contentHash: String?,
        chatId: Long?
    ) {
        backupDao.upsertRecord(
            BackupRecordEntity(
                id = UUID.randomUUID().toString(),
                sourcePath = candidate.absolutePath,
                fileId = fileId,
                sizeBytes = candidate.length(),
                modifiedAt = candidate.lastModified(),
                contentHash = contentHash,
                backedUpAt = System.currentTimeMillis(),
                chatId = chatId,
                fingerprint = Hashing.fingerprint(candidate)
            )
        )
    }

    /** Backed-up files share the drive tree with manual uploads instead of a separate silo. */
    private suspend fun backupFolderIdFor(source: File, chatId: Long?): String? {
        val parent = source.parentFile?.absolutePath ?: return null
        val relative = relativeToStorageRoot(parent)
        return if (relative.isEmpty()) {
            null
        } else {
            folderPathResolver.resolveOrCreate(relative, chatId = chatId)
        }
    }

    private fun relativeToStorageRoot(absolutePath: String): String =
        DriveFolderMapper.relativeFolder(
            absolutePath,
            storagePaths.externalStorageRoot?.absolutePath
        )

    /**
     * Refreshes size, timestamp and hash first, or the backup record is stale and every later scan
     * uploads again.
     */
    private suspend fun registerFile(
        source: File,
        folderId: String?,
        chatId: Long?,
        phoneFavorites: Set<String>
    ): String {
        val phoneFavorite = source.absolutePath in phoneFavorites
        val linked = fileDao.byLocalPath(source.absolutePath, chatId)
        if (linked?.messageId != null) fileDao.setLocalPath(linked.id, null)
        linked?.takeIf { it.messageId == null }?.let { existing ->
            // Queued earlier without the favorite: hand it over now, the
            // upload manifest carries it and completion drops the phone
            // entry.
            if (phoneFavorite && !existing.isFavorite) {
                fileRepository.setFilesFavorite(listOf(existing.id), true)
            }
            val changed = existing.sizeBytes != source.length() ||
                    existing.modifiedAt != source.lastModified()
            if (changed) {
                val media = mediaMetadataExtractor.extract(
                    source, MimeTypes.fromFileName(source.name)
                )
                fileDao.upsert(
                    existing.copy(
                        sizeBytes = source.length(),
                        modifiedAt = source.lastModified()
                            .takeIf { it > 0 } ?: existing.modifiedAt,
                        contentHash = null,
                        width = media.width,
                        height = media.height,
                        durationMs = media.durationMs
                    )
                )
            }
            return existing.id
        }

        val mime = MimeTypes.fromFileName(source.name)
        val media = mediaMetadataExtractor.extract(source, mime)
        val now = System.currentTimeMillis()
        val entity = FileEntity(
            id = UUID.randomUUID().toString(),
            chatId = chatId,
            folderId = folderId,
            name = fileDao.freeNameIn(folderId, source.name),
            sizeBytes = source.length(),
            mimeType = mime,
            category = FileCategory.fromMimeType(mime, source.name),
            localPath = source.absolutePath,
            contentHash = null,
            messageId = null,
            remoteFileId = null,
            remoteUniqueId = null,
            backupState = BackupState.QUEUED,
            isFavorite = phoneFavorite,
            width = media.width,
            height = media.height,
            durationMs = media.durationMs,
            createdAt = media.capturedAt ?: source.lastModified().takeIf { it > 0 } ?: now,
            modifiedAt = source.lastModified().takeIf { it > 0 } ?: now,
            addedAt = now
        )
        fileDao.upsert(entity)
        return entity.id
    }

    private class Scan(var files: Sequence<File> = emptySequence()) {
        /** Roots/subfolders that could not be read; filled during the walk. */
        var unreadable: Int = 0
    }

    /**
     * Every file a backup run would look at, streamed lazily, plus how many
     * folders were unreadable. Overlapping selected folders (a parent and
     * its child) yield each file once, so nothing is backed up twice.
     * 0-byte files are yielded too; the decision marks them SKIP_EMPTY.
     */
    private fun scanCandidates(folders: Set<String>, skipHidden: Boolean): Scan {
        val scan = Scan(emptySequence())
        val roots = mutableListOf<File>()
        for (folderPath in folders) {
            val root = File(folderPath)
            if (!root.exists() || root.listFiles() == null) {
                // A selected folder that is gone/unreadable (permission
                // lost, SD card removed) is a problem, not a silent skip.
                scan.unreadable++
                SafeLog.w(TAG, "Backup folder cannot be read: $folderPath")
                continue
            }
            roots += root
        }
        val overlapping = roots.any { a ->
            roots.any { b -> a !== b && isInsideFolder(b.absolutePath, a.absolutePath) }
        }
        val files = sequence {
            val seen = if (overlapping) HashSet<String>() else null
            for (root in roots) {
                val walk = root.walkTopDown()
                    .onEnter { dir -> dir == root || !skipHidden || !isHiddenName(dir) }
                    // An unreadable subfolder must surface, never be
                    // silently dropped from the backup.
                    .onFail { dir, error ->
                        scan.unreadable++
                        SafeLog.w(TAG, "Backup subfolder cannot be read: ${dir.absolutePath} ($error)")
                    }
                    .filter { it.isFile }
                for (file in walk) {
                    if (seen == null || seen.add(file.absolutePath)) yield(file)
                }
            }
        }
        scan.files = files
        return scan
    }

    override suspend fun countFilesLeft(): Int? = withContext(dispatchers.io) {
        val prefs = settingsRepository.preferences.first()
        val chatId = prefs.storageChatId ?: return@withContext null
        val folders = channelRepository.activeBackupFolders(chatId)
        if (folders.isEmpty()) return@withContext null
        val exclusions = exclusionRepository.getEnabled()
        val maxSizeMb = listOf(prefs.backupMaxFileSizeMb, prefs.gochaoMaxUploadMb)
            .filter { it > 0 }
            .minOrNull() ?: 0
        val skipHidden = exclusions.any { it.type == ExclusionType.HIDDEN }
        // Same bulk index as a backup run: counting must not query per file.
        val index = loadScanIndex(chatId)
        val scan = scanCandidates(folders, skipHidden)
        var left = 0
        for (candidate in scan.files) {
            val record = index.records[candidate.absolutePath]
            if (record == null) {
                // Already in the cloud by hand: a backup run would adopt and
                // skip it, so it is not "left" either. Same proof as the
                // run itself: same size alone is not same content.
                val linked = index.linked[candidate.absolutePath]
                if (linked != null && linked.sizeBytes == candidate.length() && (
                        if (linked.contentHash != null) {
                            Hashing.sha256(candidate) == linked.contentHash
                        } else {
                            linked.modifiedAt == candidate.lastModified()
                        }
                        )
                ) continue
                // A trashed copy would be revived, an identical unlinked
                // cloud file adopted: neither is left to upload.
                if ((candidate.name to candidate.length()) in index.trashedKeys) continue
                val unlinked = index.unlinked[candidate.name to candidate.length()]
                    .orEmpty().filter { it.contentHash != null }
                if (unlinked.isNotEmpty()) {
                    val hash = Hashing.sha256(candidate)
                    if (hash != null && unlinked.any { it.contentHash == hash }) continue
                }
            }
            val decision = decideBackupAction(
                candidate = ExclusionCandidate(
                    absolutePath = candidate.absolutePath,
                    sizeBytes = candidate.length(),
                    mimeType = MimeTypes.fromFileName(candidate.name),
                    isHidden = candidate.name.startsWith('.')
                ),
                modifiedAt = candidate.lastModified(),
                existingRecord = record?.let {
                    ExistingBackupRecord(
                        it.sizeBytes, it.modifiedAt, it.contentHash, it.fingerprint
                    )
                },
                exclusions = exclusions,
                maxFileSizeBytes = maxSizeMb.toLong() * 1024 * 1024,
                contentHashProvider = { Hashing.sha256(candidate) },
                fingerprintProvider = { Hashing.fingerprint(candidate) }
            )
            if (decision == BackupDecision.BACKUP) left++
        }
        // Unreadable folders: the true count is unknown, and 0 would
        // claim Protected. Null = unknown, never protected.
        if (scan.unreadable > 0) null else left
    }

    override suspend fun backedUpOnPhone(): Pair<Int, Long> = withContext(dispatchers.io) {
        val chatId = settingsRepository.preferences.first().storageChatId
        val ids = fileDao.reclaimableFileIds(chatId)
        val bytes = fileRepository.observeReclaimableBytes().firstOrNull() ?: 0L
        ids.size to bytes
    }

    override suspend fun clearBackedUpFromPhone(): AppResult<LocalCleanup> =
        // freeUpSpace only ever touches verified cloud copies (offline-kept
        // files are excluded in the query), never a not-yet-backed-up file.
        // IO dispatcher: deleting thousands of files (MediaStore query +
        // delete per file) on the main thread froze the app (ANR).
        withContext(dispatchers.io) { fileRepository.freeUpSpace() }

    /** One missing cloud file and the original folder it returns to. */
    private data class RestoreCandidate(
        val fileId: String,
        val folderKey: String,
        val sizeBytes: Long,
        val missing: Boolean
    )

    private suspend fun restoreCandidates(chatId: Long): List<RestoreCandidate> {
        val recordsByFileId = backupDao.recordsForChat(chatId)
            .mapNotNull { record -> record.fileId?.let { it to record } }
            .toMap()
        val folderPathCache = mutableMapOf<String?, String>()
        return fileDao.cloudFilesForRestore(chatId).map { entity ->
            val record = recordsByFileId[entity.id]
            val folderKey = if (record != null) {
                val parent = File(record.sourcePath).parentFile?.absolutePath
                parent?.let { relativeToStorageRoot(it) } ?: ""
            } else {
                // New phone / no backup record: the drive folder of a
                // backed-up file is its original phone folder.
                folderPathCache.getOrPut(entity.folderId) {
                    folderPathResolver.pathOf(entity.folderId)
                }
            }
            RestoreCandidate(
                fileId = entity.id,
                folderKey = folderKey,
                sizeBytes = entity.sizeBytes,
                // A path that exists is not proof the file is there:
                // a directory, a 0-byte stub or a truncated copy all
                // "exist". Only a real file of the backed-up size
                // counts as present (0-byte files legitimately match).
                missing = entity.localPath?.let { path ->
                    val local = File(path)
                    !local.isFile || local.length() != entity.sizeBytes
                } ?: true
            )
        }
    }

    override suspend fun restoreFolders():
        AppResult<Pair<Int, List<RestoreFolder>>> = withContext(dispatchers.io) {
        val chatId = settingsRepository.preferences.first().storageChatId
            ?: return@withContext AppResult.Failure(
                AppError.UnsupportedOperation("Connect Telegram first.")
            )
        val candidates = restoreCandidates(chatId)
        val folders = candidates.groupBy { it.folderKey }
            .mapNotNull { (key, files) ->
                val missing = files.filter { it.missing }
                if (missing.isEmpty()) {
                    null
                } else {
                    RestoreFolder(
                        key = key,
                        name = key.substringAfterLast('/'),
                        missingFiles = missing.size,
                        missingBytes = missing.sumOf { it.sizeBytes },
                        totalFiles = files.size
                    )
                }
            }
            .sortedBy { it.name.lowercase() }
        AppResult.Success(candidates.size to folders)
    }

    override suspend fun restoreSelected(
        folderKeys: Set<String>?
    ): AppResult<Int> = withContext(dispatchers.io) {
        val chatId = settingsRepository.preferences.first().storageChatId
            ?: return@withContext AppResult.Failure(
                AppError.UnsupportedOperation("Connect Telegram first.")
            )
        val missing = restoreCandidates(chatId).filter {
            it.missing && (folderKeys == null || it.folderKey in folderKeys)
        }
        if (missing.isEmpty()) return@withContext AppResult.Success(0)
        restoreSession.value = RestoreSession(
            fileIds = missing.map { it.fileId }.toSet(),
            folderByFileId = missing.associate {
                it.fileId to it.folderKey.substringAfterLast('/')
            },
            totalBytes = missing.sumOf { it.sizeBytes },
            startedAt = System.currentTimeMillis()
        )
        val queued = runCatching {
            transferRepository.enqueueRestoreBatch(missing.map { it.fileId })
        }.getOrElse { error ->
            SafeLog.w(TAG, "Restore queue failed: $error")
            0
        }
        val queueFailed = (missing.size - queued).coerceAtLeast(0)
        restoreSession.update {
            it?.copy(enqueueDone = true, queueFailed = queueFailed)
        }
        if (queued == 0) {
            // Nothing queued at all: say so instead of a false
            // "nothing to restore"; the state settles as FAILED.
            AppResult.Failure(
                AppError.TransferFailed("Restore could not start. Please try again.")
            )
        } else {
            AppResult.Success(queued)
        }
    }

    override suspend fun pauseRestore() = transferRepository.pauseRestores()

    override suspend fun resumeRestore() = transferRepository.resumeRestores()

    override fun dismissRestore() {
        restoreSession.value = null
    }

    override suspend fun pauseLiveBackup() {
        scanState.update { it?.copy(paused = true) }
        val session = backupDao.activeSession() ?: return
        pauseSessionTransfers(session.id)
        // A scanning session keeps its SCANNING status so it can never
        // settle early; the paused scan state carries the Paused phase.
        if (session.status == BackupSessionStatus.RUNNING) {
            backupDao.setSessionStatus(session.id, BackupSessionStatus.PAUSED, null)
        }
    }

    override suspend fun resumeLiveBackup() {
        notice.value = null
        scanState.update { it?.copy(paused = false) }
        val session = backupDao.activeSession() ?: return
        resumeBackup(session.id, manual = true)
    }

    override suspend fun pauseBackup(sessionId: String) {
        val session = backupDao.sessionById(sessionId) ?: return
        if (session.status != BackupSessionStatus.RUNNING &&
            session.status != BackupSessionStatus.SCANNING
        ) return
        if (scanState.value?.sessionId == sessionId ||
            scanState.value != null && session.status == BackupSessionStatus.SCANNING
        ) {
            scanState.update { it?.copy(paused = true) }
        }
        pauseSessionTransfers(sessionId)
        if (session.status == BackupSessionStatus.RUNNING) {
            backupDao.setSessionStatus(sessionId, BackupSessionStatus.PAUSED, null)
        }
    }

    override suspend fun resumeBackup(sessionId: String, manual: Boolean) {
        val session = backupDao.sessionById(sessionId) ?: return
        if (session.status != BackupSessionStatus.PAUSED &&
            session.status != BackupSessionStatus.RUNNING &&
            session.status != BackupSessionStatus.SCANNING
        ) return
        // A hand-pressed resume (or auto backup off) is a manual run: mark
        // it so, or the drainer's Wi-Fi/charging/auto-off guards hold it
        // forever and the backup only moves after repeated pause/resume.
        if (session.trigger != BackupTrigger.MANUAL &&
            (manual || !settingsRepository.preferences.first().autoBackupEnabled)
        ) {
            backupDao.setSessionTrigger(sessionId, BackupTrigger.MANUAL)
        }
        if (scanState.value?.sessionId == sessionId) {
            scanState.update { it?.copy(paused = false) }
        }
        setTransfers(sessionId, from = TransferState.PAUSED, to = TransferState.QUEUED)
        backupDao.setSessionStatus(
            sessionId,
            if (scanState.value?.sessionId == sessionId) {
                BackupSessionStatus.SCANNING
            } else {
                BackupSessionStatus.RUNNING
            },
            null
        )
        // Resume must not requeue RUNNING transfers: recoverOrphaned
        // would flip every live transfer (downloads included) back to
        // QUEUED and run it twice. Just wake the worker.
        transferRepository.kickQueue()
    }

    override suspend fun cancelBackup(sessionId: String) {
        if (scanState.value?.sessionId == sessionId ||
            backupDao.sessionById(sessionId)?.status == BackupSessionStatus.SCANNING
        ) {
            scanState.update { it?.copy(cancelled = true, paused = false) }
        }
        for (transfer in transferDao.bySession(sessionId)) {
            if (!transfer.state.isTerminal) {
                cancelTransfer(transfer)
            }
        }
        fileDao.deleteCancelledBackupEntries()
        backupDao.setSessionStatus(
            sessionId,
            BackupSessionStatus.CANCELLED,
            System.currentTimeMillis()
        )
    }

    override suspend fun syncActiveSessionWithSelection() {
        val session = backupDao.activeSession() ?: return
        val folders = settingsRepository.preferences.first().storageChatId
            ?.let { channelRepository.activeBackupFolders(it) }
            .orEmpty()
        var dropped = 0
        for (transfer in transferDao.bySession(session.id)) {
            if (transfer.state.isTerminal) continue
            val sourcePath = transfer.fileId?.let { fileDao.byId(it)?.localPath } ?: continue
            if (folders.none { isInsideFolder(sourcePath, it) }) {
                cancelTransfer(transfer)
                dropped++
            }
        }
        if (dropped > 0) {
            fileDao.deleteCancelledBackupEntries()
            backupSessionTracker.refresh(session.id)
        }
    }

    private suspend fun cancelTransfer(transfer: TransferEntity) {
        transferDao.setState(transfer.id, TransferState.CANCELLED, System.currentTimeMillis())
        transfer.fileId?.let { fileDao.setBackupStateIfLocalOnly(it, BackupState.NONE) }
    }

    private fun isInsideFolder(path: String, folder: String): Boolean =
        DriveFolderMapper.isInside(path, folder)

    override suspend fun refreshActiveSession() {
        var session = backupDao.activeSession() ?: return
        // A SCANNING session with no scan running in this process means
        // the app died mid-scan: its queued uploads still finish, and the
        // unscanned remainder is picked up by the next backup.
        if (session.status == BackupSessionStatus.SCANNING && scanState.value == null) {
            val transfers = transferDao.bySession(session.id)
            val anyPaused = transfers.any { it.state == TransferState.PAUSED }
            val anyActive = transfers.any {
                it.state == TransferState.QUEUED || it.state == TransferState.RUNNING
            }
            backupDao.setSessionStatus(
                session.id,
                if (anyPaused && !anyActive) {
                    BackupSessionStatus.PAUSED
                } else {
                    BackupSessionStatus.RUNNING
                },
                null
            )
            session = backupDao.sessionById(session.id) ?: return
        }
        // Auto backup off (toggled, Pro expired, killed mid-toggle) while an
        // automatic session was running: settle it as paused on open, so it
        // neither uploads nor claims to be backing up. Manual runs continue.
        if (session.trigger != BackupTrigger.MANUAL &&
            (session.status == BackupSessionStatus.RUNNING ||
                session.status == BackupSessionStatus.SCANNING) &&
            !settingsRepository.preferences.first().autoBackupEnabled
        ) {
            pauseBackup(session.id)
        }
        backupSessionTracker.refresh(session.id)
    }

    private suspend fun setTransfers(sessionId: String, from: TransferState, to: TransferState) {
        transferDao.setSessionState(sessionId, from, to, System.currentTimeMillis())
    }

    /**
     * A marker like .nomedia says how a gallery indexes a folder, not whether its contents matter,
     * so only the item itself is hidden.
     */
    private fun isHiddenName(file: File): Boolean = file.name.startsWith('.')

    private fun storageUnreadable(): Boolean {
        val root = storagePaths.externalStorageRoot ?: return false
        return root.exists() && root.listFiles() == null
    }

    companion object {
        private const val TAG = "BackupRepository"

        /** Small batches: the first uploads start seconds into the scan. */
        private const val ENQUEUE_BATCH = 10
    }
}
