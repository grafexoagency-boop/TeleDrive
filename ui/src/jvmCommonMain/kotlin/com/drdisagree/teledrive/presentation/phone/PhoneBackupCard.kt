package com.drdisagree.teledrive.presentation.phone

import com.drdisagree.teledrive.presentation.common.tr
import com.drdisagree.teledrive.presentation.common.trf

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.drdisagree.teledrive.core.common.AppResult
import com.drdisagree.teledrive.core.files.DeleteConsentRequest
import com.drdisagree.teledrive.core.transfer.MaintenanceScheduler
import com.drdisagree.teledrive.domain.model.BackupLiveState
import com.drdisagree.teledrive.domain.model.BackupPhase
import com.drdisagree.teledrive.domain.model.BackupTrigger
import com.drdisagree.teledrive.domain.model.RestoreFolder
import com.drdisagree.teledrive.domain.model.RestoreLiveState
import com.drdisagree.teledrive.domain.repository.BackupRepository
import com.drdisagree.teledrive.domain.repository.SettingsRepository
import com.drdisagree.teledrive.presentation.common.Formatters
import com.drdisagree.teledrive.presentation.common.UiText
import com.drdisagree.teledrive.presentation.common.resolve
import com.drdisagree.teledrive.presentation.common.toUiText
import com.drdisagree.teledrive.presentation.gochao.G
import com.drdisagree.teledrive.presentation.gochao.GIcons
import com.drdisagree.teledrive.presentation.gochao.GRoundIcon
import com.drdisagree.teledrive.presentation.gochao.GText
import com.drdisagree.teledrive.presentation.gochao.MeghMark
import com.drdisagree.teledrive.presentation.gochao.gAgo
import com.drdisagree.teledrive.presentation.gochao.gClickable
import com.drdisagree.teledrive.presentation.gochao.gCount
import com.drdisagree.teledrive.presentation.platform.LocalDeleteConsentLauncher
import com.drdisagree.teledrive.presentation.pro.LocalProGate
import com.drdisagree.teledrive.presentation.pro.ProFeature
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.koin.compose.viewmodel.koinViewModel

data class DeleteDoneInfo(val count: Int, val bytes: Long)

data class PhoneBackupUiState(
    val connected: Boolean = false,
    val autoBackup: Boolean = false,
    /** The one shared backup state (same on every page). */
    val live: BackupLiveState = BackupLiveState(),
    /** The one shared restore state. */
    val restore: RestoreLiveState = RestoreLiveState(),
    val lastBackupAt: Long? = null,
    /** Null = still checking, or no backup folders selected. */
    val filesLeft: Int? = null,
    val counting: Boolean = true,
    val backedUpCount: Int = 0,
    val backedUpBytes: Long = 0,
    val busy: Boolean = false,
    val message: UiText? = null,
    /** User tapped Delete from phone on the Backup page: confirm first. */
    val confirmClear: Boolean = false,
    /** Delete finished: done card on the Backup page itself. */
    val deleteDone: DeleteDoneInfo? = null,
    /** Files being deleted from the phone right now; 0 = not deleting. */
    val deletingCount: Int = 0,
    val restoreTotalCloud: Int = 0,
    val restoreFolders: List<RestoreFolder> = emptyList(),
    val restoreLoading: Boolean = false,
    val restoreSelected: Set<String> = emptySet()
)

/**
 * Backup state/actions shared by the Files-tab card, the Home card and
 * the one Backup page. The truth itself lives in the repository
 * ([BackupLiveState]); this ViewModel only mirrors it, so leaving a page
 * never resets or cancels a scan/backup.
 */
class PhoneBackupViewModel(
    private val backupRepository: BackupRepository,
    private val settingsRepository: SettingsRepository,
    private val maintenanceScheduler: MaintenanceScheduler
) : ViewModel() {

    private val _state = MutableStateFlow(PhoneBackupUiState())
    val state: StateFlow<PhoneBackupUiState> = _state.asStateFlow()

    private val _consentRequests = MutableSharedFlow<DeleteConsentRequest>(extraBufferCapacity = 1)
    val consentRequests = _consentRequests.asSharedFlow()

    private var wasActive = false
    private var countJob: kotlinx.coroutines.Job? = null
    private var wasConnected = false
    private var lastCompletedFiles = -1
    private var pendingDeleteCount = 0
    private var pendingDeleteBytes = 0L
    /** True from Delete tap until done, across consent rounds. */
    private var deleteFlowActive = false

    init {
        viewModelScope.launch {
            combine(
                settingsRepository.preferences,
                backupRepository.observeLiveState(),
                backupRepository.observeRestoreState()
            ) { prefs, live, restore -> Triple(prefs, live, restore) }
                .collect { (prefs, live, restore) ->
                    val finished = wasActive && !live.isActive
                    wasActive = live.isActive
                    val justConnected = !wasConnected && prefs.storageChatId != null
                    wasConnected = prefs.storageChatId != null
                    val completedChanged = live.completedFiles != lastCompletedFiles
                    lastCompletedFiles = live.completedFiles
                    _state.update {
                        it.copy(
                            connected = prefs.storageChatId != null,
                            autoBackup = prefs.autoBackupEnabled,
                            live = live,
                            restore = restore,
                            lastBackupAt = live.lastBackupAt
                        )
                    }
                    when {
                        finished || justConnected -> refreshCounts()
                        // Delete-from-phone count grows as files finish.
                        live.isActive && completedChanged -> refreshBackedUpCount()
                    }
                }
        }
        refreshCounts()
    }

    fun refreshCounts() {
        if (_state.value.live.isActive) {
            refreshBackedUpCount()
            return
        }
        // Only the newest count may land: a slow stale scan finishing
        // after a newer one must not resurrect an old files-left.
        countJob?.cancel()
        countJob = viewModelScope.launch {
            _state.update { it.copy(counting = true) }
            val left = runCatching { backupRepository.countFilesLeft() }.getOrNull()
            val (count, bytes) = runCatching { backupRepository.backedUpOnPhone() }
                .getOrDefault(0 to 0L)
            if (!_state.value.live.isActive) {
                _state.update {
                    it.copy(
                        filesLeft = left,
                        counting = false,
                        backedUpCount = count,
                        backedUpBytes = bytes
                    )
                }
            } else {
                _state.update { it.copy(counting = false) }
            }
        }
    }

    private fun refreshBackedUpCount() {
        viewModelScope.launch {
            val (count, bytes) = runCatching { backupRepository.backedUpOnPhone() }
                .getOrDefault(0 to 0L)
            _state.update { it.copy(backedUpCount = count, backedUpBytes = bytes) }
        }
    }

    /** Backup now / Resume: the scan runs in the repository, not here. */
    fun backupNow() {
        _state.update { it.copy(message = null, deleteDone = null) }
        if (_state.value.live.phase == BackupPhase.PAUSED) {
            viewModelScope.launch { backupRepository.resumeLiveBackup() }
        } else {
            backupRepository.startBackupInBackground(BackupTrigger.MANUAL)
        }
    }

    fun pause() {
        _state.update { it.copy(message = null) }
        viewModelScope.launch { backupRepository.pauseLiveBackup() }
    }

    fun loadRestoreFolders() {
        if (_state.value.restoreLoading) return
        viewModelScope.launch {
            _state.update { it.copy(restoreLoading = true, message = null) }
            when (val result = backupRepository.restoreFolders()) {
                is AppResult.Success -> _state.update {
                    it.copy(
                        restoreLoading = false,
                        restoreTotalCloud = result.value.first,
                        restoreFolders = result.value.second,
                        restoreSelected = result.value.second.map { folder ->
                            folder.key
                        }.toSet()
                    )
                }
                is AppResult.Failure -> _state.update {
                    it.copy(restoreLoading = false, message = result.error.toUiText())
                }
            }
        }
    }

    fun toggleRestoreFolder(key: String) {
        _state.update {
            it.copy(
                restoreSelected = if (key in it.restoreSelected) {
                    it.restoreSelected - key
                } else {
                    it.restoreSelected + key
                }
            )
        }
    }

    fun restoreSelected(all: Boolean) {
        if (_state.value.busy) return
        val keys = if (all) null else _state.value.restoreSelected
        if (!all && keys.isNullOrEmpty()) return
        viewModelScope.launch {
            _state.update { it.copy(busy = true, message = null) }
            when (val result = backupRepository.restoreSelected(keys)) {
                is AppResult.Success -> _state.update {
                    it.copy(
                        busy = false,
                        message = if (result.value == 0) {
                            UiText.Plain(
                                tr("Nothing to restore — all files are on this phone")
                            )
                        } else {
                            null
                        }
                    )
                }
                is AppResult.Failure -> _state.update {
                    it.copy(busy = false, message = result.error.toUiText())
                }
            }
        }
    }

    fun pauseRestore() {
        viewModelScope.launch { backupRepository.pauseRestore() }
    }

    fun resumeRestore() {
        viewModelScope.launch { backupRepository.resumeRestore() }
    }

    fun dismissRestore() {
        backupRepository.dismissRestore()
        loadRestoreFolders()
        refreshCounts()
    }

    /** Delete-from-phone button on the Backup page (never automatic). */
    fun askConfirmClear() {
        if (_state.value.busy || _state.value.backedUpCount == 0) return
        _state.update { it.copy(confirmClear = true, message = null) }
    }

    fun dismissConfirmClear() = _state.update { it.copy(confirmClear = false) }

    fun dismissDeleteDone() = _state.update { it.copy(deleteDone = null) }

    /** System delete consent was denied: end the delete flow cleanly. */
    fun deleteConsentDenied() {
        deleteFlowActive = false
        _state.update { it.copy(busy = false, deletingCount = 0) }
    }

    fun clearBackedUp() {
        if (_state.value.busy) return
        if (!deleteFlowActive) {
            // First tap only: consent rounds re-enter here and must
            // keep the original count/bytes for the done card.
            deleteFlowActive = true
            pendingDeleteCount = _state.value.backedUpCount
            pendingDeleteBytes = _state.value.backedUpBytes
        }
        _state.update {
            it.copy(
                confirmClear = false,
                busy = true,
                deletingCount = pendingDeleteCount,
                message = null
            )
        }
        viewModelScope.launch {
            // Background (IO) in the repository: the page stays alive
            // and shows Deleting… until the done card. Crash-safe: a
            // delete failure shows a message, never crashes.
            val result = try {
                backupRepository.clearBackedUpFromPhone()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                deleteFlowActive = false
                _state.update {
                    it.copy(
                        busy = false,
                        deletingCount = 0,
                        message = UiText.Plain(
                            tr("Could not delete from phone. Please try again.")
                        )
                    )
                }
                return@launch
            }
            when (result) {
                is AppResult.Success -> {
                    val consent = result.value.consentRequest
                    if (consent != null) {
                        // System consent dialog next; flow stays active
                        // and re-enters clearBackedUp() when granted.
                        _state.update { it.copy(busy = false) }
                        _consentRequests.tryEmit(consent)
                    } else {
                        deleteFlowActive = false
                        val deleted = result.value.deletedCount
                        _state.update {
                            it.copy(
                                busy = false,
                                deletingCount = 0,
                                deleteDone = if (deleted > 0) {
                                    DeleteDoneInfo(
                                        count = deleted,
                                        bytes = if (pendingDeleteCount > 0) {
                                            pendingDeleteBytes * deleted /
                                                pendingDeleteCount
                                        } else {
                                            0L
                                        }
                                    )
                                } else {
                                    null
                                },
                                message = when {
                                    deleted > 0 -> null
                                    // Nothing deleted because the phone
                                    // copies changed after backup: say so
                                    // instead of a false failure.
                                    result.value.keptChanged > 0 -> UiText.Plain(
                                        tr("Changed files were kept on this phone. Back them up first, then delete.")
                                    )
                                    else -> UiText.Plain(
                                        tr("Could not delete from phone. Please try again.")
                                    )
                                }
                            )
                        }
                        refreshCounts()
                    }
                }
                is AppResult.Failure -> {
                    deleteFlowActive = false
                    _state.update {
                        it.copy(
                            busy = false,
                            deletingCount = 0,
                            message = result.error.toUiText()
                        )
                    }
                }
            }
        }
    }

    /** Same switch as Settings > Backup (one preference, no duplicate state). */
    fun setAutoBackup(enabled: Boolean) {
        viewModelScope.launch {
            val previous = settingsRepository.preferences.first()
            if (previous.autoBackupEnabled == enabled) return@launch
            settingsRepository.update { it.copy(autoBackupEnabled = enabled) }
            val prefs = settingsRepository.preferences.first()
            maintenanceScheduler.scheduleAll(
                backupEnabled = prefs.autoBackupEnabled && prefs.backupIntervalHours > 0,
                backupIntervalHours = prefs.backupIntervalHours,
                wifiOnly = prefs.backupWifiOnly,
                chargingOnly = prefs.backupChargingOnly,
                instantBackup = prefs.instantBackupEnabled,
                updateChecks = prefs.updateCheckEnabled
            )
            if (!enabled) {
                if (_state.value.live.trigger != BackupTrigger.MANUAL) {
                    backupRepository.pauseLiveBackup()
                }
            } else if (_state.value.live.phase == BackupPhase.PAUSED &&
                _state.value.live.trigger != BackupTrigger.MANUAL
            ) {
                backupRepository.resumeLiveBackup()
            } else if (!_state.value.live.isActive) {
                backupRepository.startBackupInBackground(BackupTrigger.SCHEDULED)
            }
        }
    }
}

/** Countdown like the mockup: 0:45, then 12 min, then 1 h 5 min. */
fun backupEtaText(etaSeconds: Long): String {
    val seconds = etaSeconds.coerceAtLeast(0)
    if (seconds < 60) return "0:${seconds.toString().padStart(2, '0')}"
    // Round up to whole minutes first, then split: rounding the
    // minute part alone gave "1 h 60 min" (and "60 min").
    val totalMinutes = (seconds + 59) / 60
    return if (totalMinutes < 60) {
        trf("%1\$s min", gCount(totalMinutes.toInt()))
    } else {
        trf(
            "%1\$s h %2\$s min",
            gCount((totalMinutes / 60).toInt()),
            gCount((totalMinutes % 60).toInt())
        )
    }
}

fun backupLastLine(state: PhoneBackupUiState): String =
    state.lastBackupAt?.let { trf("Last backup · %1\$s", gAgo(it)) }
        ?: tr("No backup yet")

private fun backupDoneSubtitle(lastBackupAt: Long?): String {
    if (lastBackupAt == null) return tr("All files are protected")
    val now = Calendar.getInstance()
    val then = Calendar.getInstance().apply { timeInMillis = lastBackupAt }
    val time = SimpleDateFormat("h:mm a", Locale.US).format(Date(lastBackupAt))
    val sameDay = now.get(Calendar.YEAR) == then.get(Calendar.YEAR) &&
        now.get(Calendar.DAY_OF_YEAR) == then.get(Calendar.DAY_OF_YEAR)
    return if (sameDay) {
        trf("Last backup · Today, %1\$s", time)
    } else {
        trf("Last backup · %1\$s", gAgo(lastBackupAt))
    }
}

/** True when the card may say Protected: finished, and nothing left. */
fun backupIsProtected(state: PhoneBackupUiState): Boolean =
    !state.live.isActive && state.filesLeft == 0 &&
        (state.live.phase == BackupPhase.DONE || state.lastBackupAt != null ||
            state.backedUpCount > 0)

/** One-line backup status, shared by the Files card and the Backup page. */
fun backupStatusLine(state: PhoneBackupUiState): String {
    val live = state.live
    return when {
        !state.connected -> tr("Connect Telegram to back up this phone")
        live.phase == BackupPhase.SCANNING -> if (live.scanTotal > 0) {
            trf(
                "Scanning… %1\$s/%2\$s · %3\$s%%",
                gCount(live.scanChecked), gCount(live.scanTotal),
                gCount(live.percent)
            )
        } else {
            tr("Scanning…")
        }
        live.phase == BackupPhase.BACKING_UP -> trf(
            "Backing up · %1\$s files left · %2\$s%%",
            gCount(live.filesLeft), gCount(live.percent)
        )
        live.phase == BackupPhase.WAITING -> trf(
            "Waiting · %1\$s files left · %2\$s%%",
            gCount(live.filesLeft), gCount(live.percent)
        )
        live.phase == BackupPhase.PAUSED -> trf(
            "Paused · %1\$s files left · %2\$s%%",
            gCount(live.filesLeft), gCount(live.percent)
        )
        live.phase == BackupPhase.FAILED && state.filesLeft != 0 ->
            trf("%1\$s files failed to back up", gCount(live.failedFiles))
        backupIsProtected(state) -> tr("All files are protected")
        state.counting -> tr("Checking files…")
        state.filesLeft == null -> tr("Choose folders to back up")
        state.filesLeft == 0 -> tr("All files are backed up")
        else -> trf("%1\$s files left to back up", gCount(state.filesLeft))
    }
}

/**
 * The approved Backup status card (mockup v4), one composable for the
 * Backup page and the Home card so title, counts, countdown and percent
 * are identical everywhere. [buttons] is the Home Pause/Open row.
 */
@Composable
fun BackupLiveCard(
    state: PhoneBackupUiState,
    showProBadge: Boolean = false,
    buttons: (@Composable () -> Unit)? = null
) {
    val live = state.live
    val protected = backupIsProtected(state)
    val failed = live.phase == BackupPhase.FAILED && state.filesLeft != 0
    val done = protected || live.phase == BackupPhase.DONE && state.filesLeft == 0

    val title = when {
        !state.connected -> tr("Not connected")
        live.phase == BackupPhase.SCANNING -> if (live.scanTotal > 0) {
            trf(
                "Scanning… %1\$s/%2\$s",
                gCount(live.scanChecked), gCount(live.scanTotal)
            )
        } else {
            tr("Scanning…")
        }
        live.isActive -> if (live.totalFiles > 0) {
            trf("%1\$s files left", gCount(live.filesLeft))
        } else {
            tr("Paused")
        }
        failed -> tr("Backup finished with problems")
        done -> tr("Backup complete")
        state.counting -> tr("Checking files…")
        state.filesLeft == null -> tr("Choose folders to back up")
        state.filesLeft == 0 -> tr("All backed up")
        else -> trf("%1\$s files left", gCount(state.filesLeft))
    }
    val subtitle = when {
        !state.connected -> tr("Connect Telegram to back up this phone")
        live.phase == BackupPhase.SCANNING -> tr("Checking your phone files")
        live.phase == BackupPhase.BACKING_UP -> if (live.speedBytesPerSecond > 0) {
            trf(
                "%1\$s · uploading to Telegram",
                Formatters.speed(live.speedBytesPerSecond)
            )
        } else {
            tr("Uploading to Telegram")
        }
        live.phase == BackupPhase.WAITING -> tr("Waiting to continue")
        live.phase == BackupPhase.PAUSED -> tr("Paused")
        failed -> trf("%1\$s files failed", gCount(live.failedFiles))
        done -> backupDoneSubtitle(state.lastBackupAt)
        else -> backupLastLine(state)
    }
    val pillText = when {
        live.phase == BackupPhase.SCANNING -> tr("Scanning")
        live.phase == BackupPhase.BACKING_UP -> tr("Backing up")
        live.phase == BackupPhase.WAITING -> tr("Waiting")
        live.phase == BackupPhase.PAUSED -> tr("Paused")
        failed -> tr("Failed")
        done -> tr("Protected")
        !state.connected -> tr("Not connected")
        else -> null
    }
    val pillColor = when {
        failed -> G.Danger
        done -> G.Green
        live.phase == BackupPhase.PAUSED || live.phase == BackupPhase.WAITING ->
            G.Ochre
        else -> G.TgBlue
    }
    val showProgress = live.isActive || done || failed
    val panelLeft = when {
        live.phase == BackupPhase.SCANNING ||
            (live.phase == BackupPhase.PAUSED && live.scanTotal > 0 &&
                live.scanChecked < live.scanTotal) -> trf(
            "%1\$s of %2\$s checked",
            gCount(live.scanChecked), gCount(live.scanTotal)
        )
        done -> trf(
            "%1\$s of %2\$s files backed up",
            gCount(maxOf(live.totalProtectedFiles, live.totalFiles)),
            gCount(maxOf(live.totalProtectedFiles, live.totalFiles))
        )
        else -> trf(
            "%1\$s of %2\$s files",
            gCount(live.completedFiles), gCount(live.totalFiles)
        )
    }

    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))
            .background(G.card)
            .border(1.dp, G.border, RoundedCornerShape(24.dp))
            .padding(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(52.dp).clip(CircleShape)
                    .background(G.TgBlue.copy(alpha = if (G.isDark) 0.18f else 0.10f)),
                contentAlignment = Alignment.Center
            ) { MeghMark(width = 32.dp) }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    GText(
                        title, 19.sp, FontWeight.Bold,
                        color = G.cardText, maxLines = 1,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (showProBadge) {
                        Spacer(Modifier.width(8.dp))
                        Box(
                            Modifier.clip(CircleShape).background(G.goldGradient)
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            GText(
                                tr("PRO"), 10.5.sp, FontWeight.Bold,
                                color = G.GoldText, maxLines = 1
                            )
                        }
                    }
                }
                Spacer(Modifier.height(2.dp))
                GText(subtitle, 13.sp, color = G.cardMuted, maxLines = 1)
            }
            if (pillText != null) {
                Spacer(Modifier.width(8.dp))
                Box(
                    Modifier.clip(CircleShape)
                        .background(pillColor.copy(alpha = 0.14f))
                        .padding(horizontal = 11.dp, vertical = 5.dp)
                ) {
                    GText(
                        pillText, 11.5.sp, FontWeight.Bold,
                        color = pillColor, maxLines = 1
                    )
                }
            }
        }
        if (showProgress) {
            Spacer(Modifier.height(14.dp))
            Box(
                Modifier.fillMaxWidth().height(7.dp).clip(CircleShape)
                    .background(G.chip)
            ) {
                Box(
                    Modifier.fillMaxWidth(live.progress.coerceIn(0f, 1f))
                        .height(7.dp).clip(CircleShape)
                        .background(if (failed) G.Danger else G.TgBlue)
                )
            }
            Spacer(Modifier.height(12.dp))
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                    .background(G.TgBlue.copy(alpha = if (G.isDark) 0.14f else 0.07f))
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    GText(panelLeft, 13.5.sp, color = G.cardMuted, maxLines = 1)
                    if (done) {
                        Spacer(Modifier.height(3.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                Modifier.size(18.dp).clip(CircleShape)
                                    .background(G.Green),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    GIcons.Check, contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(12.dp)
                                )
                            }
                            Spacer(Modifier.width(6.dp))
                            GText(
                                tr("All files are protected"), 13.5.sp,
                                FontWeight.Bold, color = G.Green, maxLines = 1
                            )
                        }
                    }
                }
                Spacer(Modifier.width(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val eta = live.etaSeconds
                    if (eta != null && live.isActive &&
                        live.phase != BackupPhase.PAUSED
                    ) {
                        Icon(
                            Icons.Filled.Schedule, contentDescription = null,
                            tint = G.TgBlue, modifier = Modifier.size(19.dp)
                        )
                        Spacer(Modifier.width(5.dp))
                        GText(
                            backupEtaText(eta), 15.sp, FontWeight.Bold,
                            color = G.TgBlue, maxLines = 1
                        )
                        Spacer(Modifier.width(7.dp))
                        GText("•", 13.sp, color = G.cardMuted, maxLines = 1)
                        Spacer(Modifier.width(7.dp))
                    }
                    GText(
                        "${live.percent}%", 16.sp, FontWeight.Bold,
                        color = G.cardText, maxLines = 1
                    )
                }
            }
        }
        if (buttons != null) {
            Spacer(Modifier.height(14.dp))
            buttons()
        }
    }
}

/** Big Pause/Resume + Open row inside the Home backup card (mockup). */
@Composable
fun BackupHomeButtons(
    state: PhoneBackupUiState,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onOpen: () -> Unit
) {
    val paused = state.live.phase == BackupPhase.PAUSED
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            Modifier.weight(1.6f).height(50.dp).clip(RoundedCornerShape(16.dp))
                .background(G.inverseBox)
                .gClickable(role = Role.Button) { if (paused) onResume() else onPause() },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                if (paused) Icons.Filled.PlayArrow else Icons.Filled.Pause,
                contentDescription = null, tint = G.inverseOnBox,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(8.dp))
            GText(
                if (paused) tr("Resume") else tr("Pause"), 15.sp,
                FontWeight.Bold, color = G.inverseOnBox, maxLines = 1
            )
        }
        Row(
            Modifier.weight(1f).height(50.dp).clip(RoundedCornerShape(16.dp))
                .background(G.card)
                .border(1.dp, G.border, RoundedCornerShape(16.dp))
                .gClickable(role = Role.Button, onClick = onOpen),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            GText(
                tr("Open"), 15.sp, FontWeight.Bold,
                color = G.cardText, maxLines = 1
            )
            Spacer(Modifier.width(4.dp))
            Icon(
                GIcons.ChevronRight, contentDescription = null,
                tint = G.cardText, modifier = Modifier.size(18.dp)
            )
        }
    }
}

/**
 * Delete-from-phone confirm (approved mockup): count, space freed, and
 * the cloud copies stay safe. No automatic popup after backup, ever.
 */
@Composable
fun BackupClearDialogs(
    state: PhoneBackupUiState,
    viewModel: PhoneBackupViewModel
) {
    val deleteConsentLauncher = LocalDeleteConsentLauncher.current
    LaunchedEffect(viewModel) {
        viewModel.consentRequests.collect { request ->
            deleteConsentLauncher.launch(request) { granted ->
                if (granted) {
                    viewModel.clearBackedUp()
                } else {
                    viewModel.deleteConsentDenied()
                }
            }
        }
    }
    if (state.confirmClear) {
        androidx.compose.ui.window.Dialog(
            onDismissRequest = viewModel::dismissConfirmClear
        ) {
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp))
                    .background(G.card)
                    .border(1.dp, G.border, RoundedCornerShape(28.dp))
                    .padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    Modifier.size(64.dp).clip(CircleShape)
                        .background(G.Danger.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        GIcons.Trash, contentDescription = null,
                        tint = G.Danger, modifier = Modifier.size(30.dp)
                    )
                }
                Spacer(Modifier.height(14.dp))
                GText(
                    tr("Delete from phone?"), 20.sp, FontWeight.Bold,
                    color = G.cardText, maxLines = 1
                )
                Spacer(Modifier.height(8.dp))
                GText(
                    trf(
                        "%1\$s backed-up files will be removed from this phone.",
                        gCount(state.backedUpCount)
                    ),
                    14.sp, color = G.cardMuted, lineHeight = 19.sp,
                    align = androidx.compose.ui.text.style.TextAlign.Center
                )
                Spacer(Modifier.height(16.dp))
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                        .background(
                            G.TgBlue.copy(alpha = if (G.isDark) 0.14f else 0.07f)
                        )
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    GText(
                        tr("Space freed"), 14.sp, color = G.cardMuted,
                        maxLines = 1, modifier = Modifier.weight(1f)
                    )
                    GText(
                        Formatters.bytes(state.backedUpBytes), 16.sp,
                        FontWeight.Bold, color = G.cardText, maxLines = 1
                    )
                }
                Spacer(Modifier.height(14.dp))
                GText(
                    tr("Cloud copies stay safe in Telegram."), 13.5.sp,
                    FontWeight.SemiBold, color = G.TgBlue, maxLines = 1
                )
                Spacer(Modifier.height(18.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(
                        Modifier.weight(1f).height(52.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(G.chip)
                            .gClickable(
                                role = Role.Button,
                                onClick = viewModel::dismissConfirmClear
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        GText(
                            tr("Cancel"), 15.sp, FontWeight.Bold,
                            color = G.cardText, maxLines = 1
                        )
                    }
                    Box(
                        Modifier.weight(1f).height(52.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color(0xFFE5392B))
                            .gClickable(
                                role = Role.Button,
                                onClick = viewModel::clearBackedUp
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        GText(
                            tr("Delete"), 15.sp, FontWeight.Bold,
                            color = Color.White, maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

/**
 * Compact Backup card on the Files tab: status only, tap opens the one
 * Backup page. All controls (Backup now, Restore, Auto backup, folders)
 * live on that page, so nothing is duplicated. The status text is the
 * same shared live state as everywhere else.
 */
@Composable
fun PhoneBackupCard(
    onConnect: () -> Unit,
    onOpenBackup: (() -> Unit)? = null,
    inverse: Boolean = false,
    viewModel: PhoneBackupViewModel = koinViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val proGate = LocalProGate.current

    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
            .background(if (inverse) G.inverseBox else G.card)
            .border(1.dp, if (inverse) G.inverseBox else G.border, RoundedCornerShape(20.dp))
            .then(
                if (onOpenBackup != null || !state.connected) {
                    Modifier.gClickable(role = Role.Button) {
                        if (!state.connected) onConnect() else onOpenBackup?.invoke()
                    }
                } else Modifier
            )
            .padding(horizontal = 16.dp, vertical = 15.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        GRoundIcon(GIcons.Sync, size = 46.dp, iconSize = 22.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                GText(tr("Backup"), 16.sp, FontWeight.Bold, color = if (inverse) G.inverseOnBox else G.cardText, maxLines = 1)
                if (proGate.locked(ProFeature.PHONE_BACKUP)) {
                    Spacer(Modifier.width(8.dp))
                    Box(
                        Modifier.clip(CircleShape).background(G.goldGradient)
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        GText(tr("PRO"), 10.5.sp, FontWeight.Bold, color = G.GoldText, maxLines = 1)
                    }
                }
            }
            Spacer(Modifier.height(3.dp))
            GText(
                backupStatusLine(state), 12.5.sp,
                color = if (inverse) G.inverseOnBox.copy(alpha = .88f) else G.cardMuted,
                maxLines = 1
            )
            // Never "No backup yet" while a backup is running.
            if (!state.live.isActive) {
                Spacer(Modifier.height(2.dp))
                GText(
                    backupLastLine(state), 12.sp,
                    color = if (inverse) G.inverseOnBox.copy(alpha = .62f) else G.cardMuted,
                    maxLines = 1
                )
            } else if (state.live.speedBytesPerSecond > 0 ||
                state.live.etaSeconds != null
            ) {
                Spacer(Modifier.height(2.dp))
                GText(
                    listOfNotNull(
                        state.live.speedBytesPerSecond.takeIf { it > 0 }
                            ?.let { Formatters.speed(it) },
                        state.live.etaSeconds?.let { backupEtaText(it) }
                    ).joinToString(" · "),
                    12.sp,
                    color = if (inverse) G.inverseOnBox.copy(alpha = .62f) else G.cardMuted,
                    maxLines = 1
                )
            }
        }
        Icon(
            GIcons.ChevronRight, contentDescription = null,
            tint = if (inverse) G.inverseOnBox else G.cardMuted,
            modifier = Modifier.size(20.dp)
        )
    }
    BackupClearDialogs(state, viewModel)
}
