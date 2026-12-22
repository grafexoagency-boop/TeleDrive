package com.drdisagree.teledrive.presentation.home

import com.drdisagree.teledrive.presentation.common.trf

import com.drdisagree.teledrive.presentation.common.tr
import com.drdisagree.teledrive.presentation.gochao.GRoundIcon

import com.drdisagree.teledrive.presentation.gochao.gClickable
import com.drdisagree.teledrive.presentation.gochao.meghRise

import com.drdisagree.teledrive.core.update.AppLinks
import com.drdisagree.teledrive.presentation.pro.compactPlanLabel
import androidx.compose.foundation.shape.RoundedCornerShape
import com.drdisagree.teledrive.presentation.gochao.tr
import com.drdisagree.teledrive.presentation.gochao.gAgo
import com.drdisagree.teledrive.presentation.gochao.gCount
import com.drdisagree.teledrive.presentation.gochao.gInitials
import com.drdisagree.teledrive.presentation.gochao.gGreeting
import com.drdisagree.teledrive.presentation.gochao.GSectionTitle
import com.drdisagree.teledrive.presentation.gochao.GQuickAction
import com.drdisagree.teledrive.presentation.gochao.GQuickRow
import com.drdisagree.teledrive.presentation.gochao.GCloudMiniCard
import com.drdisagree.teledrive.presentation.gochao.GIcons
import com.drdisagree.teledrive.presentation.gochao.GRoundButton
import com.drdisagree.teledrive.presentation.gochao.GProChip
import com.drdisagree.teledrive.presentation.gochao.GAvatar
import com.drdisagree.teledrive.presentation.gochao.GHeader
import com.drdisagree.teledrive.presentation.gochao.G
import com.drdisagree.teledrive.presentation.gochao.GText
import com.drdisagree.teledrive.presentation.gochao.GCategoryGrid
import com.drdisagree.teledrive.presentation.gochao.GCategory
import com.drdisagree.teledrive.presentation.gochao.GBackupStatusCard
import com.drdisagree.teledrive.domain.model.BackupPhase
import com.drdisagree.teledrive.presentation.phone.BackupHomeButtons
import com.drdisagree.teledrive.presentation.phone.BackupLiveCard
import com.drdisagree.teledrive.presentation.phone.PhoneBackupUiState
import com.drdisagree.teledrive.resources.home_gallery_subtitle
import com.drdisagree.teledrive.resources.nav_gallery
import com.drdisagree.teledrive.presentation.update.LocalAppUpdater
import com.drdisagree.teledrive.presentation.update.UpdateCard
import com.drdisagree.teledrive.presentation.update.UpdaterState
import com.drdisagree.teledrive.presentation.pro.PlanChip
import com.drdisagree.teledrive.presentation.pro.ProFeature
import com.drdisagree.teledrive.presentation.pro.ProRepository
import org.koin.compose.koinInject
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.material.icons.filled.Check
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.drdisagree.teledrive.core.telegram.TelegramConnectionState
import com.drdisagree.teledrive.domain.model.BackupHold
import com.drdisagree.teledrive.domain.model.BackupSessionStatus
import com.drdisagree.teledrive.domain.model.FileSortField
import com.drdisagree.teledrive.domain.model.SortDirection
import com.drdisagree.teledrive.domain.model.FileCategory
import com.drdisagree.teledrive.domain.model.StorageSlice
import com.drdisagree.teledrive.presentation.collection.CollectionType
import com.drdisagree.teledrive.presentation.common.AgeBucket
import com.drdisagree.teledrive.presentation.common.CollectSnackbarMessages
import com.drdisagree.teledrive.presentation.common.Formatters
import com.drdisagree.teledrive.presentation.common.add
import com.drdisagree.teledrive.presentation.components.BottomBarSnackbarHost
import com.drdisagree.teledrive.presentation.components.glass.GlassScaffold
import com.drdisagree.teledrive.presentation.components.glass.GlassToolbarItem
import com.drdisagree.teledrive.presentation.components.glassAwareTopAppBarColors
import com.drdisagree.teledrive.presentation.components.ConfirmDialog
import com.drdisagree.teledrive.presentation.components.ConnectionDot
import com.drdisagree.teledrive.presentation.components.ConnectionIndicator
import com.drdisagree.teledrive.presentation.components.DriveAvatarSwitcher
import com.drdisagree.teledrive.presentation.components.FileThumbnail
import com.drdisagree.teledrive.presentation.components.GroupedList
import com.drdisagree.teledrive.presentation.components.HorizontalScrollbar
import com.drdisagree.teledrive.presentation.components.PermissionWarningCard
import com.drdisagree.teledrive.presentation.components.VerticalScrollbar
import com.drdisagree.teledrive.presentation.components.chartColor
import com.drdisagree.teledrive.presentation.components.iconFor
import com.drdisagree.teledrive.presentation.components.keyboardCollection
import com.drdisagree.teledrive.presentation.components.keyboardCollectionItem
import com.drdisagree.teledrive.presentation.components.label
import com.drdisagree.teledrive.presentation.components.rememberKeyboardCollection
import com.drdisagree.teledrive.presentation.navigation.LocalBottomBarInset
import com.drdisagree.teledrive.presentation.platform.LocalPermissionRequester
import com.drdisagree.teledrive.presentation.platform.LocalPlatformCapabilities
import com.drdisagree.teledrive.presentation.preview.PreviewSequence
import com.drdisagree.teledrive.resources.Res
import com.drdisagree.teledrive.resources.app_backed_up
import com.drdisagree.teledrive.resources.app_name
import com.drdisagree.teledrive.resources.backup_age_days
import com.drdisagree.teledrive.resources.backup_age_hours
import com.drdisagree.teledrive.resources.backup_age_minutes
import com.drdisagree.teledrive.resources.collection_offline_on_device
import com.drdisagree.teledrive.resources.common_cancel
import com.drdisagree.teledrive.resources.common_pause
import com.drdisagree.teledrive.resources.common_resume
import com.drdisagree.teledrive.resources.file_count
import com.drdisagree.teledrive.resources.home_active_transfers
import com.drdisagree.teledrive.resources.home_back_up_pending
import com.drdisagree.teledrive.resources.home_backing_up
import com.drdisagree.teledrive.resources.home_backup_all_in_telegram
import com.drdisagree.teledrive.resources.home_backup_at
import com.drdisagree.teledrive.resources.home_backup_auto_off
import com.drdisagree.teledrive.resources.home_backup_just_now
import com.drdisagree.teledrive.resources.home_backup_never
import com.drdisagree.teledrive.resources.home_backup_nothing_to_back_up
import com.drdisagree.teledrive.resources.home_backup_paused
import com.drdisagree.teledrive.resources.home_backup_waiting_charger
import com.drdisagree.teledrive.resources.home_backup_waiting_wifi
import com.drdisagree.teledrive.resources.home_cancel_backup_action
import com.drdisagree.teledrive.resources.home_cancel_backup_title
import com.drdisagree.teledrive.resources.home_choose_folders
import com.drdisagree.teledrive.resources.home_deleted_files_kept_removal
import com.drdisagree.teledrive.resources.home_failed_count
import com.drdisagree.teledrive.resources.home_lock_app
import com.drdisagree.teledrive.resources.home_not_backed_up_count
import com.drdisagree.teledrive.resources.home_open_drives
import com.drdisagree.teledrive.resources.home_queued_uploads_discarded_files
import com.drdisagree.teledrive.resources.home_saving_changes
import com.drdisagree.teledrive.resources.home_saving_changes_left
import com.drdisagree.teledrive.resources.home_saving_folder_changes
import com.drdisagree.teledrive.resources.home_scan_now
import com.drdisagree.teledrive.resources.home_scanning
import com.drdisagree.teledrive.resources.home_section_favorites
import com.drdisagree.teledrive.resources.home_section_recent
import com.drdisagree.teledrive.resources.home_section_storage
import com.drdisagree.teledrive.resources.home_session_progress
import com.drdisagree.teledrive.resources.home_status_connected
import com.drdisagree.teledrive.resources.home_status_connecting
import com.drdisagree.teledrive.resources.home_status_offline
import com.drdisagree.teledrive.resources.home_status_syncing
import com.drdisagree.teledrive.resources.home_status_rebuilding
import com.drdisagree.teledrive.resources.home_sync_now
import com.drdisagree.teledrive.resources.home_transfer_history
import com.drdisagree.teledrive.resources.home_transfer_history_subtitle
import com.drdisagree.teledrive.resources.home_waiting_count
import com.drdisagree.teledrive.resources.trash
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun HomeScreen(
    onOpenFile: (String, PreviewSequence) -> Unit,
    onOpenFolder: (String) -> Unit,
    onOpenTransfers: () -> Unit,
    onOpenTrash: () -> Unit,
    onOpenChannels: () -> Unit,
    onOpenCollection: (CollectionType) -> Unit,
    onOpenAllFiles: () -> Unit,
    onOpenCategory: (FileCategory) -> Unit,
    onOpenBackupSettings: () -> Unit,
    onOpenSecuritySettings: () -> Unit,
    onOpenPro: () -> Unit = {},
    onOpenNotifications: () -> Unit = {},
    onOpenDuplicates: () -> Unit = {},
    onOpenStorageSettings: () -> Unit = {},
    onOpenTransfer: () -> Unit = {},
    onOpenGallery: () -> Unit = {},
    onOpenPeople: () -> Unit = {},
    onOpenPhoneFiles: () -> Unit = {},
    onOpenSearch: () -> Unit = onOpenAllFiles,
    onUpload: () -> Unit = onOpenAllFiles,
    onScan: () -> Unit = onOpenAllFiles,
    /** Guest (no Telegram yet): same interface; cloud actions prompt login. */
    cloudConnected: Boolean = true,
    onRequireLogin: () -> Unit = {},
    viewModel: HomeViewModel = koinViewModel()
) {
    val proRepository = koinInject<ProRepository>()
    val proStatus by proRepository.status.collectAsStateWithLifecycle()
    var showDailyPromo by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(proStatus.subscriptionOn, proStatus.isPro) {
        if (proRepository.shouldShowDailyPromo()) {
            showDailyPromo = true
            proRepository.markDailyPromoShown()
        }
    }
    val appUpdater = LocalAppUpdater.current
    val updaterState by appUpdater.state.collectAsStateWithLifecycle()
    val showUpdateCard = updaterState is UpdaterState.Available ||
        updaterState is UpdaterState.Downloading || updaterState is UpdaterState.Ready ||
        updaterState is UpdaterState.NeedsPermission ||
        (updaterState as? UpdaterState.Failed)?.version != null
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var lastConnectionStatus by remember { mutableStateOf<ConnectionStatus?>(null) }
    val scanning by viewModel.scanning.collectAsStateWithLifecycle()
    val pendingSync by viewModel.pendingSync.collectAsStateWithLifecycle()
    var shownSync by remember { mutableStateOf(pendingSync) }
    if (pendingSync.visible) shownSync = pendingSync
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val lifecycleOwner = LocalLifecycleOwner.current
    val permissionRequester = LocalPermissionRequester.current
    val systemScreens = com.drdisagree.teledrive.presentation.platform.LocalSystemScreens.current
    val capabilities = LocalPlatformCapabilities.current

    val lockedFiles by viewModel.lockedFilesPrompt.collectAsStateWithLifecycle()
    if (lockedFiles > 0) {
        EncryptedFilesDialog(
            count = lockedFiles,
            onOpenSettings = {
                viewModel.dismissLockedFilesPrompt()
                onOpenSecuritySettings()
            },
            onDismiss = viewModel::dismissLockedFilesPrompt
        )
    }

    var confirmCancelBackup by remember { mutableStateOf<String?>(null) }
    confirmCancelBackup?.let { sessionId ->
        ConfirmDialog(
            title = stringResource(Res.string.home_cancel_backup_title),
            message = stringResource(Res.string.home_queued_uploads_discarded_files),
            confirmLabel = stringResource(Res.string.home_cancel_backup_action),
            destructive = true,
            onConfirm = {
                confirmCancelBackup = null
                viewModel.cancelBackup(sessionId)
            },
            onDismiss = { confirmCancelBackup = null }
        )
    }

    // Junk cleaning is automatic for everyone now (no Cleanup
    // shortcut): start the once-a-minute lightweight check.
    val spaceCleanupScheduler =
        koinInject<com.drdisagree.teledrive.core.files.SpaceCleanupScheduler>()
    LaunchedEffect(spaceCleanupScheduler) {
        spaceCleanupScheduler.startAutoJunkCleanup()
    }
    // Warm Hidden's first-screen state in the background so tapping
    // Hidden files opens instantly (no loading, correct first screen).
    val hiddenVault =
        koinInject<com.drdisagree.teledrive.presentation.hidden.HiddenVaultRepository>()
    val recoveryBackend =
        koinInject<com.drdisagree.teledrive.presentation.security.HttpRecoveryBackend>()
    LaunchedEffect(hiddenVault, recoveryBackend) {
        // Persisted recovery state first (disk, instant) so Security
        // renders Ready + Gmail at once; server refresh follows.
        runCatching { recoveryBackend.persistedSetupStatus() }
        runCatching { hiddenVault.status() }
        runCatching { recoveryBackend.setupStatus() }
        runCatching { hiddenVault.refreshCloudVault() }
    }
    var showMusic by remember { mutableStateOf(false) }
    if (showMusic) {
        Dialog(
            onDismissRequest = { showMusic = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            com.drdisagree.teledrive.presentation.gochao.GMusicPage(
                onBack = { showMusic = false }
            )
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) viewModel.refreshPermissions()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val snackbarHostState = remember { SnackbarHostState() }
    val status = rememberConnectionStatus(
        offline = state.offline,
        connection = state.connection,
        known = !state.loading,
        claimFirstConnect = viewModel::claimFirstConnect
    )
    CollectSnackbarMessages(viewModel.messages, snackbarHostState)

    val userName by viewModel.userName.collectAsStateWithLifecycle()
    GlassScaffold(
        snackbarHost = { BottomBarSnackbarHost(snackbarHostState) },
    ) { padding ->
        // No Home skeleton: real interface straight away, values fill from cache.
        Box {
            val homeListState = rememberLazyListState()
            // No overscroll stretch and no animateItem fade/placement springs on
            // this list: both kept moving after a fast scroll stopped (shake).
            LazyColumn(
                state = homeListState,
                overscrollEffect = null,
                modifier = Modifier.fillMaxSize(),
                contentPadding = padding.add(
                    horizontal = 16.dp,
                    top = 8.dp,
                    bottom = 16.dp + LocalBottomBarInset.current
                ),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item(key = "g-header") {
                  Box(Modifier.meghRise(0)) {
                    val shown = status
                    val tgProfile = com.drdisagree.teledrive.presentation.gochao.rememberTelegramProfile(connected = true)
                    GHeader(
                        greeting = if (shown != null) stringResource(shown.labelRes) else gGreeting(),
                        title = userName ?: tr(AppLinks.APP_NAME),
                        leading = {
                            Box(Modifier.clip(CircleShape).gClickable(role = Role.Button, onClick = onOpenChannels)) {
                                // Guest (not connected): person-silhouette placeholder;
                                // the real Telegram photo replaces it after connect.
                                com.drdisagree.teledrive.presentation.gochao.GPhotoAvatar(
                                    tgProfile.photo,
                                    userName?.let { gInitials(it) } ?: "",
                                    50.dp,
                                    // Home ring: black in light, white in dark.
                                    if (com.drdisagree.teledrive.presentation.gochao.G.isDark)
                                        androidx.compose.ui.graphics.Color.White
                                    else androidx.compose.ui.graphics.Color.Black
                                )
                            }
                        },
                        trailing = {
                            com.drdisagree.teledrive.presentation.gochao.GNotifBell(onClick = onOpenNotifications)
                        }
                    )
                  }
                }
                item(key = "search") {
                    Column(Modifier.meghRise(1).animateItem(fadeInSpec = null, placementSpec = null, fadeOutSpec = null)) {
                        com.drdisagree.teledrive.presentation.gochao.GSearchPill(onClick = onOpenSearch)
                    }
                }
                if (state.missingPermissions.isNotEmpty()) {
                    item(key = "permissions") {
                        Column(Modifier.animateItem(fadeInSpec = null, placementSpec = null, fadeOutSpec = null)) {
                            PermissionWarningCard(
                                missing = state.missingPermissions,
                                onGrant = {
                                    // All-files access is not a runtime
                                    // permission: requesting it through the
                                    // runtime requester silently did
                                    // nothing, so the banner button looked
                                    // dead when it was the only missing
                                    // item. Ask the runtime ones together
                                    // first, then open its settings screen.
                                    val missing = state.missingPermissions
                                    val runtime = missing.filter {
                                        it != com.drdisagree.teledrive.core.permissions.AppPermission.ALL_FILES &&
                                            it != com.drdisagree.teledrive.core.permissions.AppPermission.UNRESTRICTED_BATTERY
                                    }
                                    val needsAllFiles = com.drdisagree.teledrive.core.permissions.AppPermission.ALL_FILES in missing
                                    permissionRequester.request(runtime) {
                                        viewModel.refreshPermissions()
                                        if (needsAllFiles) systemScreens.openAllFilesAccess()
                                    }
                                }
                            )
                        }
                    }
                }
                if (showUpdateCard) {
                    item(key = "app-update") {
                        Column(Modifier.animateItem(fadeInSpec = null, placementSpec = null, fadeOutSpec = null)) {
                            UpdateCard(state = updaterState, updater = appUpdater)
                        }
                    }
                }
                if (proStatus.showNotice) {
                    item(key = "owner-notice") {
                        Column(Modifier.animateItem(fadeInSpec = null, placementSpec = null, fadeOutSpec = null)) {
                            OwnerNoticeCard(text = proStatus.notice, onClose = { proRepository.dismissNotice() })
                        }
                    }
                }
                if (showDailyPromo && !proStatus.checking && proStatus.subscriptionOn && !proStatus.isPro) {
                    item(key = "daily-promo") {
                        Column(Modifier.animateItem(fadeInSpec = null, placementSpec = null, fadeOutSpec = null)) {
                            DailyProPromo(
                                status = proStatus,
                                onOpen = {
                                    showDailyPromo = false
                                    onOpenPro()
                                },
                                onDismiss = { showDailyPromo = false }
                            )
                        }
                    }
                }
                item(key = "hero") {
                    Column(Modifier.meghRise(2).animateItem(fadeInSpec = null, placementSpec = null, fadeOutSpec = null)) {
                        val backupOn = capabilities.supportsAutoBackup && state.autoBackupEnabled && !proStatus.locked(ProFeature.AUTO_BACKUP)
                        Row(
                            Modifier.height(androidx.compose.foundation.layout.IntrinsicSize.Min),
                            // Tighter gap so both storage boxes sit slightly wider.
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            GCloudMiniCard(
                                modifier = Modifier.weight(1f),
                                size = Formatters.bytes(state.remoteBytes),
                                filesLine = tr("${gCount(state.totalFiles)}টি ফাইল", "${gCount(state.totalFiles)} files"),
                                backupLine = if (!capabilities.supportsAutoBackup) null else when {
                                    state.backupLive.phase == BackupPhase.SCANNING ->
                                        tr("স্ক্যান হচ্ছে…", "Scanning…")
                                    state.backupLive.phase == BackupPhase.PAUSED ->
                                        tr("ব্যাকআপ থামানো", "Backup paused")
                                    state.backupLive.isActive -> tr("ব্যাকআপ চলছে…", "Backing up…")
                                    backupOn -> tr("ব্যাকআপ চালু", "Backup on") + (state.lastBackupAt?.let { " · " + gAgo(it) } ?: "")
                                    else -> tr("অটো ব্যাকআপ বন্ধ", "Auto backup off")
                                },
                                backupOn = backupOn || state.backupLive.isActive,
                                onClick = onOpenAllFiles,
                                planBadge = when {
                                    proStatus.isPro || proStatus.freeForever -> {
                                        {
                                            GProChip(
                                                label = if (proStatus.freeForever) compactPlanLabel(proStatus) else "PRO",
                                                onClick = onOpenPro, small = true
                                            )
                                        }
                                    }
                                    proStatus.subscriptionOn && !proStatus.checking -> {
                                        { PlanChip(status = proStatus, compact = true, onClick = onOpenPro) }
                                    }
                                    else -> null
                                }
                            )
                            com.drdisagree.teledrive.presentation.phone.PhoneStorageMiniHalf(
                                modifier = Modifier.weight(1f),
                                onOpen = onOpenPhoneFiles
                            )
                        }
                    }
                }
                item(key = "quick") {
                    Column(Modifier.meghRise(3).animateItem(fadeInSpec = null, placementSpec = null, fadeOutSpec = null)) {
                        GQuickRow {
                            GQuickAction(GIcons.Upload, tr("আপলোড", "Upload"), G.TgBlue, Modifier.weight(1f), onClick = onUpload)
                            GQuickAction(GIcons.Sync, tr("ব্যাকআপ", "Backup"), G.Green, Modifier.weight(1f),
                                onClick = if (!cloudConnected) onRequireLogin
                                else if (proStatus.locked(ProFeature.AUTO_BACKUP)) onOpenPro else onOpenBackupSettings)
                            GQuickAction(GIcons.Scan, tr("স্ক্যান", "Scan"), G.Amber, Modifier.weight(1f), onClick = onScan)
                            GQuickAction(Icons.Filled.SwapVert, tr("Transfers"), G.Pink, Modifier.weight(1f),
                                onClick = onOpenTransfers)
                        }
                    }
                }
                item(key = "shortcuts") {
                    Column(Modifier.meghRise(4).animateItem(fadeInSpec = null, placementSpec = null, fadeOutSpec = null)) {
                        com.drdisagree.teledrive.presentation.gochao.GShortcutsCard(
                            onOpenStarred = { onOpenCollection(CollectionType.FAVORITES) },
                            onOpenTrash = onOpenTrash
                        )
                    }
                }
                // Not while the plan is still being checked: the feature
                // is locked until verified, but the upsell must not flash
                // at a Pro user whose server answer has not landed yet.
                if (capabilities.supportsAutoBackup && proStatus.subscriptionOn && !proStatus.checking && proStatus.locked(ProFeature.AUTO_BACKUP)) {
                    item(key = "pro-teaser") {
                        Column(Modifier.animateItem(fadeInSpec = null, placementSpec = null, fadeOutSpec = null)) {
                            ProTeaserCard(onClick = onOpenPro)
                        }
                    }
                }
                if (pendingSync.visible) {
                    item(key = "pending-sync") {
                        Column(Modifier.animateItem(fadeInSpec = null, placementSpec = null, fadeOutSpec = null)) {
                            PendingSyncCard(pending = shownSync, onSyncNow = if (cloudConnected) viewModel::syncNow else onRequireLogin)
                        }
                    }
                }
                if (state.favoriteFolders.isNotEmpty()) {
                    item(key = "favorites") {
                        Column(Modifier.animateItem(fadeInSpec = null, placementSpec = null, fadeOutSpec = null)) {
                            SectionHeader(stringResource(Res.string.home_section_favorites))
                            Spacer(Modifier.height(8.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                state.favoriteFolders.take(5).forEach { folder ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(MaterialTheme.shapes.medium)
                                            .gClickable(role = Role.Button) { onOpenFolder(folder.id) }
                                            .padding(vertical = 8.dp, horizontal = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        GRoundIcon(
                                            Icons.Filled.Folder, size = 42.dp, iconSize = 22.dp,
                                            tint = com.drdisagree.teledrive.presentation.gochao.G.FolderBlue
                                        )
                                        Spacer(Modifier.width(12.dp))
                                        Text(
                                            folder.name,
                                            style = MaterialTheme.typography.bodyLarge,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                item(key = "collections") {
                    Column(Modifier.meghRise(5).animateItem(fadeInSpec = null, placementSpec = null, fadeOutSpec = null)) {
                        CollectionLinks(
                            showHidden = state.showHiddenSection,
                            offlineBytes = state.offlineBytes,
                            onOpenCollection = onOpenCollection,
                            onOpenMusic = { showMusic = true },
                            onOpenTransfer = onOpenTransfer,
                            showTransfer = proStatus.phoneTransferEnabled
                        )
                    }
                }
                // Backup card is permanent on Home; only its text/buttons
                // change with state (running, paused, done, not set up).
                if (capabilities.supportsAutoBackup) {
                    item(key = "backup") {
                        Column(Modifier.meghRise(6).animateItem(fadeInSpec = null, placementSpec = null, fadeOutSpec = null)) {
                            BackupCard(
                                state = state,
                                scanning = scanning,
                                onChooseFolders = onOpenBackupSettings,
                                onScanNow = if (cloudConnected) viewModel::scanNow else onRequireLogin,
                                onBackUpPending = if (cloudConnected) viewModel::backUpPending else onRequireLogin,
                                onPause = if (cloudConnected) viewModel::pauseBackup else ({ _: String -> onRequireLogin() }),
                                onResume = if (cloudConnected) viewModel::resumeBackup else ({ _: String -> onRequireLogin() }),
                                onCancel = if (cloudConnected) ({ confirmCancelBackup = it }) else ({ _: String -> onRequireLogin() }),
                                onOpenBackup = onOpenBackupSettings
                            )
                        }
                    }
                }
            }
            VerticalScrollbar(homeListState, PaddingValues(top = padding.calculateTopPadding(), bottom = padding.calculateBottomPadding()))
        }
    }
}

@Composable
private fun CollectionLinks(
    showHidden: Boolean,
    offlineBytes: Long,
    onOpenCollection: (CollectionType) -> Unit,
    onOpenMusic: () -> Unit,
    onOpenTransfer: () -> Unit = {},
    showTransfer: Boolean = true
) {
    // Final Home cards: Music | Share it, Hidden files | Offline files.
    val items = buildList {
        add(
            GCategory(
                GIcons.Music, G.Rose,
                tr("Music"),
                tr("All songs on this phone"),
                onOpenMusic
            )
        )
        if (showTransfer) add(
            GCategory(
                GIcons.Swap, G.Pink,
                tr("Share it"),
                tr("Send files to another phone"),
                onOpenTransfer
            )
        )
        if (showHidden) add(
            GCategory(
                CollectionType.HIDDEN.icon, G.Violet,
                stringResource(CollectionType.HIDDEN.titleRes),
                stringResource(CollectionType.HIDDEN.subtitleRes)
            ) {
                onOpenCollection(CollectionType.HIDDEN)
            }
        )
        add(
            GCategory(
                Icons.Filled.CloudDone, G.Green,
                tr("Offline files"),
                if (offlineBytes > 0) trf("%1\$s on this phone", Formatters.bytes(offlineBytes))
                else tr("Files saved on this phone"),
            ) {
                onOpenCollection(CollectionType.AVAILABLE_OFFLINE)
            }
        )
    }
    Column {
        GCategoryGrid(items)
    }
}

@Composable
private fun PendingSyncCard(pending: PendingSync, onSyncNow: () -> Unit) {
    GroupedList(horizontalPadding = 0.dp) {
        add {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                GRoundIcon(
                    Icons.Filled.CloudSync, size = 42.dp, iconSize = 22.dp,
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.width(16.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        stringResource(Res.string.home_saving_changes),
                        style = MaterialTheme.typography.bodyLarge
                    )
                    Text(
                        text = if (pending.files > 0) {
                            pluralStringResource(
                                Res.plurals.home_saving_changes_left,
                                pending.files,
                                pending.files
                            )
                        } else {
                            stringResource(Res.string.home_saving_folder_changes)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                TextButton(onClick = onSyncNow, shapes = ButtonDefaults.shapes()) {
                    Text(stringResource(Res.string.home_sync_now))
                }
            }
        }
    }
}

@Composable
private fun CollectionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .gClickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary
        )
        Spacer(Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun SectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.semantics { heading() }
    )
}

@Composable
private fun BackupCard(
    state: HomeUiState,
    scanning: Boolean,
    onChooseFolders: () -> Unit,
    onScanNow: () -> Unit,
    onBackUpPending: () -> Unit,
    onPause: (String) -> Unit,
    onResume: (String) -> Unit,
    onCancel: (String) -> Unit,
    onOpenBackup: () -> Unit = {}
) {
    // Running/paused/scanning: the approved card, same state and numbers
    // as the Backup page, big Pause/Resume + Open (mockup).
    if (state.backupLive.isActive) {
        val phoneState = PhoneBackupUiState(
            connected = true,
            live = state.backupLive,
            lastBackupAt = state.lastBackupAt,
            filesLeft = null,
            counting = false
        )
        BackupLiveCard(
            state = phoneState,
            buttons = {
                BackupHomeButtons(
                    state = phoneState,
                    onPause = { onPause(state.backupLive.sessionId ?: "") },
                    onResume = { onResume(state.backupLive.sessionId ?: "") },
                    onOpen = onOpenBackup
                )
            }
        )
        return
    }
    val session = state.activeBackup
    var optimisticPaused by remember(session?.id) { mutableStateOf<Boolean?>(null) }
    val paused = optimisticPaused ?: (session?.status == BackupSessionStatus.PAUSED)
    val autoOffPaused = paused && !state.autoBackupEnabled &&
        session?.trigger != com.drdisagree.teledrive.domain.model.BackupTrigger.MANUAL
    val title = when {
        scanning && session == null -> stringResource(Res.string.home_scanning)
        autoOffPaused -> stringResource(Res.string.home_backup_auto_off)
        session?.status == BackupSessionStatus.RUNNING -> stringResource(
            when (state.backupHold) {
                BackupHold.CHARGER -> Res.string.home_backup_waiting_charger
                BackupHold.WIFI -> Res.string.home_backup_waiting_wifi
                null -> Res.string.home_backing_up
            }
        )
        paused -> stringResource(Res.string.home_backup_paused)
        state.rebuilding -> stringResource(Res.string.home_status_rebuilding)
        // The shared live state + recounted files-left are the truth:
        // a failed finish, or phone files still left, never reads as
        // backed up just because the cloud counts look complete.
        state.backupLive.phase == BackupPhase.FAILED -> stringResource(
            Res.string.home_failed_count,
            maxOf(state.backupLive.failedFiles, state.failedCount, 1)
        )
        (state.backupFilesLeft ?: 0) > 0 -> stringResource(
            Res.string.home_not_backed_up_count, state.backupFilesLeft ?: 0
        )
        state.backupLive.phase == BackupPhase.DONE &&
            state.backupFilesLeft == null -> tr("Checking files…")
        state.totalFiles == 0 && state.backupFilesLeft == null ->
            stringResource(Res.string.home_backup_nothing_to_back_up)
        state.failedCount > 0 -> stringResource(Res.string.home_failed_count, state.failedCount)
        state.pendingCount > 0 -> stringResource(Res.string.home_waiting_count, state.pendingCount)
        state.backupFilesLeft == null && state.backedUpCount < state.totalFiles ->
            stringResource(
                Res.string.home_not_backed_up_count, state.totalFiles - state.backedUpCount
            )
        else -> stringResource(Res.string.app_backed_up)
    }
    // Never "No backup yet" while a session is running/paused with files done.
    val subtitle = when {
        session != null && state.lastBackupAt == null ->
            tr("প্রথম ব্যাকআপ চলছে", "First backup in progress")
        session != null -> backupFreshnessLabel(
            autoBackupEnabled = state.autoBackupEnabled,
            lastBackupAt = state.lastBackupAt,
            totalFiles = state.totalFiles,
            backedUpCount = state.backedUpCount
        )
        else -> backupFreshnessLabel(
            autoBackupEnabled = state.autoBackupEnabled,
            lastBackupAt = state.lastBackupAt,
            totalFiles = state.totalFiles,
            backedUpCount = state.backedUpCount
        )
    }
    val iconColor = when {
        state.backupLive.phase == BackupPhase.FAILED -> G.Danger
        state.failedCount > 0 && session == null -> G.Danger
        paused -> G.Ochre
        state.offline && session == null -> G.NavIdle
        else -> G.Green
    }
    val icon = when {
        state.rebuilding -> Icons.Filled.CloudSync
        state.backupLive.phase == BackupPhase.FAILED -> Icons.Outlined.ErrorOutline
        state.failedCount > 0 && session == null -> Icons.Outlined.ErrorOutline
        paused -> Icons.Filled.CloudSync
        session != null -> Icons.Filled.CloudUpload
        state.pendingCount > 0 -> Icons.Filled.CloudUpload
        state.offline -> Icons.Filled.CloudOff
        else -> Icons.Filled.CloudDone
    }
    if (session != null) {
        GBackupStatusCard(
            title = title,
            subtitle = subtitle,
            icon = icon,
            iconColor = iconColor,
            progress = session.progress,
            progressLine = stringResource(
                Res.string.home_session_progress, session.completedFiles, session.totalFiles
            ),
            primaryLabel = if (paused) tr("Resume") else tr("Pause"),
            onPrimary = {
                optimisticPaused = !paused
                if (paused) onResume(session.id) else onPause(session.id)
            },
            cancelLabel = stringResource(Res.string.common_cancel),
            onCancel = { onCancel(session.id) }
        )
    } else {
        val foldersSelected = state.backupFoldersSelected
        val pending = state.localOnlyCount
        GBackupStatusCard(
            title = title,
            subtitle = subtitle,
            icon = icon,
            iconColor = iconColor,
            // No fake progress: scanning/rebuilding show no bar until
            // real counts exist; done/failed show the real fraction.
            progress = when (state.backupLive.phase) {
                BackupPhase.DONE ->
                    if (state.backupFilesLeft == 0) 1f else null
                BackupPhase.FAILED -> state.backupLive.progress
                else -> null
            },
            primaryLabel = when {
                scanning -> stringResource(Res.string.home_scanning)
                pending > 0 -> pluralStringResource(Res.plurals.home_back_up_pending, pending, pending)
                foldersSelected -> stringResource(Res.string.home_scan_now)
                else -> stringResource(Res.string.home_choose_folders)
            },
            primaryEnabled = !scanning,
            onPrimary = when {
                pending > 0 -> onBackUpPending
                foldersSelected -> onScanNow
                else -> onChooseFolders
            }
        )
    }
}

/** Only shown when connectivity needs attention; a recovery shows briefly, then the row goes. */
@Composable
internal fun rememberConnectionStatus(
    offline: Boolean,
    connection: TelegramConnectionState,
    known: Boolean,
    claimFirstConnect: () -> Boolean
): ConnectionStatus? {
    val problem = when {
        !known -> null
        offline -> ConnectionStatus(
            ConnectionIndicator.OFFLINE,
            Res.string.home_status_offline
        )

        connection == TelegramConnectionState.READY -> null

        connection == TelegramConnectionState.UPDATING -> ConnectionStatus(
            ConnectionIndicator.WORKING,
            Res.string.home_status_syncing
        )

        else -> ConnectionStatus(
            ConnectionIndicator.WORKING,
            Res.string.home_status_connecting
        )
    }
    var shown by remember { mutableStateOf<ConnectionStatus?>(null) }
    var showRecovered by remember { mutableStateOf(false) }

    LaunchedEffect(problem, known) {
        if (problem != null) {
            showRecovered = false
            shown = problem
        } else if (shown != null || (known && claimFirstConnect())) {
            shown = null
            showRecovered = true
            delay(RECOVERED_VISIBLE_MS.milliseconds)
            showRecovered = false
        }
    }

    return shown ?: if (showRecovered) {
        ConnectionStatus(ConnectionIndicator.CONNECTED, Res.string.home_status_connected)
    } else {
        null
    }
}

@Composable
private fun StorageCard(
    slices: List<StorageSlice>,
    onOpenAllFiles: () -> Unit,
    onOpenCategory: (FileCategory) -> Unit,
    modifier: Modifier = Modifier
) {
    val totalBytes = remember(slices) { slices.sumOf { it.totalBytes } }
    val totalFiles = remember(slices) { slices.sumOf { it.fileCount } }
    if (totalBytes <= 0L) return

    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        ),
        shape = MaterialTheme.shapes.extraLarge
    ) {
        Column(modifier = Modifier.padding(vertical = 8.dp)) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .gClickable(role = Role.Button, onClick = onOpenAllFiles)
                    .semantics(mergeDescendants = true) {}
                    .padding(horizontal = 20.dp, vertical = 12.dp)
            ) {
                Text(
                    text = Formatters.bytes(totalBytes),
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = pluralStringResource(Res.plurals.file_count, totalFiles, totalFiles),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.height(4.dp))
            StorageBar(
                slices = slices,
                totalBytes = totalBytes,
                modifier = Modifier.padding(horizontal = 20.dp)
            )
            Spacer(Modifier.height(12.dp))
            StorageLegend(slices = slices, onOpenCategory = onOpenCategory)
        }
    }
}

/** Every slice keeps a sliver, so nothing vanishes entirely. */
@Composable
private fun StorageBar(
    slices: List<StorageSlice>,
    totalBytes: Long,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(BAR_HEIGHT),
        horizontalArrangement = Arrangement.spacedBy(BAR_GAP)
    ) {
        slices.forEach { slice ->
            val fraction = (slice.totalBytes.toFloat() / totalBytes).coerceAtLeast(MIN_SLICE)
            Box(
                modifier = Modifier
                    .weight(fraction)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(slice.category.chartColor())
            )
        }
    }
}

private val LegendTextStyle: TextStyle
    @Composable get() = MaterialTheme.typography.bodyLarge

@Composable
private fun StorageLegend(
    slices: List<StorageSlice>,
    onOpenCategory: (FileCategory) -> Unit
) {
    val counts = slices.map { slice ->
        pluralStringResource(Res.plurals.file_count, slice.fileCount, slice.fileCount)
    }
    val sizes = slices.map { Formatters.bytes(it.totalBytes) }
    val style = LegendTextStyle
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val countWidth = with(density) {
        counts.maxOf { measurer.measure(it, style).size.width }.toDp()
    }
    val sizeWidth = with(density) {
        sizes.maxOf { measurer.measure(it, style).size.width }.toDp()
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        slices.forEachIndexed { index, slice ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .gClickable(role = Role.Button) { onOpenCategory(slice.category) }
                    .semantics(mergeDescendants = true) {}
                    .padding(horizontal = 20.dp, vertical = LEGEND_ROW_GAP),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = iconFor(slice.category),
                    contentDescription = null,
                    tint = slice.category.chartColor(),
                    modifier = Modifier.size(LEGEND_ICON)
                )
                Spacer(Modifier.width(12.dp))
                Text(
                    text = slice.category.label(),
                    style = style,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(16.dp))
                Text(
                    text = counts[index],
                    style = style,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    textAlign = TextAlign.End,
                    modifier = Modifier.width(countWidth)
                )
                Spacer(Modifier.width(16.dp))
                Text(
                    text = sizes[index],
                    style = style,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    textAlign = TextAlign.End,
                    modifier = Modifier.width(sizeWidth)
                )
            }
        }
    }
}

@Composable
private fun backupFreshnessLabel(
    autoBackupEnabled: Boolean,
    lastBackupAt: Long?,
    totalFiles: Int,
    backedUpCount: Int
): String = when {
    !autoBackupEnabled -> stringResource(Res.string.home_backup_auto_off)
    /* Files indexed from an existing channel are already safe even though this
       device never ran a session, so claiming "no backup yet" would be wrong. */
    lastBackupAt == null && totalFiles > 0 && backedUpCount >= totalFiles ->
        stringResource(Res.string.home_backup_all_in_telegram)

    lastBackupAt == null -> stringResource(Res.string.home_backup_never)
    else -> when (val age = Formatters.relativeAge(lastBackupAt)) {
        AgeBucket.JustNow -> stringResource(Res.string.home_backup_just_now)
        is AgeBucket.Minutes -> stringResource(
            Res.string.home_backup_at,
            pluralStringResource(Res.plurals.backup_age_minutes, age.value, age.value)
        )

        is AgeBucket.Hours -> stringResource(
            Res.string.home_backup_at,
            pluralStringResource(Res.plurals.backup_age_hours, age.value, age.value)
        )

        is AgeBucket.Days -> stringResource(
            Res.string.home_backup_at,
            pluralStringResource(Res.plurals.backup_age_days, age.value, age.value)
        )

        is AgeBucket.Longer -> stringResource(
            Res.string.home_backup_at,
            Formatters.date(age.epochMillis)
        )
    }
}

private val AVATAR_SIZE = 32.dp
private const val RECOVERED_VISIBLE_MS = 2_000L
private val BAR_HEIGHT = 14.dp
private val BAR_GAP = 3.dp
private val LEGEND_ICON = 20.dp
private const val MIN_SLICE = 0.02f
private val LEGEND_ROW_GAP = 12.dp
