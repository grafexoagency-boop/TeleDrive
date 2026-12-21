package com.drdisagree.teledrive.presentation.settings

import com.drdisagree.teledrive.presentation.common.trf

import com.drdisagree.teledrive.presentation.common.tr
import com.drdisagree.teledrive.presentation.gochao.GRoundIcon
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Recycling
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.foundation.Canvas
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import com.drdisagree.teledrive.domain.model.BackupPhase
import com.drdisagree.teledrive.domain.model.RestorePhase
import com.drdisagree.teledrive.presentation.common.AppBackHandler
import com.drdisagree.teledrive.presentation.common.toUiText
import com.drdisagree.teledrive.presentation.phone.BackupLiveCard
import com.drdisagree.teledrive.presentation.phone.PhoneBackupUiState
import com.drdisagree.teledrive.presentation.phone.backupEtaText
import com.drdisagree.teledrive.presentation.common.resolve
import com.drdisagree.teledrive.presentation.gochao.G
import com.drdisagree.teledrive.presentation.gochao.GIcons
import com.drdisagree.teledrive.presentation.gochao.GText
import com.drdisagree.teledrive.presentation.gochao.gCount
import com.drdisagree.teledrive.presentation.gochao.gRoundIconBg
import com.drdisagree.teledrive.presentation.phone.BackupClearDialogs
import com.drdisagree.teledrive.presentation.phone.PhoneBackupViewModel

import com.drdisagree.teledrive.presentation.gochao.gSwitchColors

import com.drdisagree.teledrive.presentation.gochao.gClickable
import androidx.compose.ui.text.font.FontWeight

import com.drdisagree.teledrive.resources.gtheme_dark
import com.drdisagree.teledrive.resources.gtheme_light
import com.drdisagree.teledrive.resources.gtheme_mode
import com.drdisagree.teledrive.resources.gtheme_system
import com.drdisagree.teledrive.presentation.pro.LocalProGate
import com.drdisagree.teledrive.presentation.pro.ProFeature
import com.drdisagree.teledrive.presentation.pro.ProGate
import com.drdisagree.teledrive.resources.settings_auto_play_next
import com.drdisagree.teledrive.resources.settings_auto_play_next_summary
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.drdisagree.teledrive.core.telegram.TelegramConnectionState
import com.drdisagree.teledrive.domain.model.AppLanguage
import com.drdisagree.teledrive.domain.model.AppTheme
import com.drdisagree.teledrive.domain.model.ViewMode
import com.drdisagree.teledrive.presentation.common.CollectSnackbarMessages
import com.drdisagree.teledrive.presentation.common.Formatters
import com.drdisagree.teledrive.presentation.common.UiText
import com.drdisagree.teledrive.presentation.components.ChoiceDialog
import com.drdisagree.teledrive.presentation.components.ConfirmDialog
import com.drdisagree.teledrive.presentation.components.LoadingState
import com.drdisagree.teledrive.presentation.components.VerticalScrollbar
import com.drdisagree.teledrive.presentation.components.glass.GlassScaffold
import com.drdisagree.teledrive.presentation.components.glass.GlassToolbarItem
import com.drdisagree.teledrive.presentation.components.glass.GlassToolbarTitle
import com.drdisagree.teledrive.presentation.components.liftedTopAppBarColors
import com.drdisagree.teledrive.presentation.components.rememberToolbarLift
import com.drdisagree.teledrive.presentation.platform.LocalDeleteConsentLauncher
import com.drdisagree.teledrive.presentation.platform.LocalDeviceOwnerGate
import com.drdisagree.teledrive.presentation.platform.LocalDownloadLocationConfigurable
import com.drdisagree.teledrive.presentation.platform.LocalFileSharer
import com.drdisagree.teledrive.presentation.platform.LocalFolderPicker
import com.drdisagree.teledrive.presentation.platform.LocalPlatformCapabilities
import com.drdisagree.teledrive.presentation.platform.LocalStandardFolders
import com.drdisagree.teledrive.presentation.platform.PickResult
import com.drdisagree.teledrive.resources.Res
import com.drdisagree.teledrive.resources.gpro_fast_locked
import com.drdisagree.teledrive.resources.backup_folder_remove_message
import com.drdisagree.teledrive.resources.backup_folder_subtitle
import com.drdisagree.teledrive.resources.backup_interval_labels
import com.drdisagree.teledrive.resources.backup_interval_with_sweep
import com.drdisagree.teledrive.resources.backup_size_limit_labels
import com.drdisagree.teledrive.resources.common_back
import com.drdisagree.teledrive.resources.common_clear
import com.drdisagree.teledrive.resources.common_free_space
import com.drdisagree.teledrive.resources.common_storage_channels
import com.drdisagree.teledrive.resources.language_labels
import com.drdisagree.teledrive.resources.lock_timeout_labels
import com.drdisagree.teledrive.resources.rebuild_indexed_files
import com.drdisagree.teledrive.resources.settings_add_another_folder
import com.drdisagree.teledrive.resources.settings_app_lock
import com.drdisagree.teledrive.resources.settings_auto_clear_trash
import com.drdisagree.teledrive.resources.settings_auto_lock
import com.drdisagree.teledrive.resources.settings_automatic_backup
import com.drdisagree.teledrive.resources.settings_back_new_files_instantly
import com.drdisagree.teledrive.resources.settings_back_new_media_instantly
import com.drdisagree.teledrive.resources.settings_background_playback
import com.drdisagree.teledrive.resources.settings_backup_folders_title
import com.drdisagree.teledrive.resources.settings_group_schedule
import com.drdisagree.teledrive.resources.settings_group_rules
import com.drdisagree.teledrive.resources.settings_group_files
import com.drdisagree.teledrive.resources.settings_group_space
import com.drdisagree.teledrive.resources.settings_group_network
import com.drdisagree.teledrive.resources.settings_group_transfers
import com.drdisagree.teledrive.resources.settings_group_debugging
import com.drdisagree.teledrive.resources.settings_backup_interval
import com.drdisagree.teledrive.resources.settings_block_screenshots
import com.drdisagree.teledrive.resources.settings_block_screenshots_app_lock
import com.drdisagree.teledrive.resources.settings_cache_current_size
import com.drdisagree.teledrive.resources.settings_cache_limit
import com.drdisagree.teledrive.resources.settings_cached_previews_thumbnails_temporary
import com.drdisagree.teledrive.resources.settings_change_passphrase
import com.drdisagree.teledrive.resources.settings_choose_folder_device
import com.drdisagree.teledrive.resources.settings_clear_cache_action
import com.drdisagree.teledrive.resources.settings_clear_cache_title
import com.drdisagree.teledrive.resources.settings_clear_thumbnails_action
import com.drdisagree.teledrive.resources.settings_clear_thumbnails_title
import com.drdisagree.teledrive.resources.settings_confirm_removing_lock
import com.drdisagree.teledrive.resources.settings_debug_logging
import com.drdisagree.teledrive.resources.settings_debug_logging_subtitle
import com.drdisagree.teledrive.resources.settings_delete_after_upload
import com.drdisagree.teledrive.resources.settings_delete_after_upload_summary
import com.drdisagree.teledrive.resources.settings_download_location
import com.drdisagree.teledrive.resources.settings_download_location_default
import com.drdisagree.teledrive.resources.settings_download_location_reset
import com.drdisagree.teledrive.resources.settings_encrypt_thumbnails
import com.drdisagree.teledrive.resources.settings_encrypt_uploads
import com.drdisagree.teledrive.resources.settings_encryption_stays_off
import com.drdisagree.teledrive.resources.settings_exclusions
import com.drdisagree.teledrive.resources.settings_files_folders_skipped_backup
import com.drdisagree.teledrive.resources.settings_files_sealed_leaving_device
import com.drdisagree.teledrive.resources.settings_files_stay_telegram_channel
import com.drdisagree.teledrive.resources.settings_folder_unreadable
import com.drdisagree.teledrive.resources.settings_free_up_none
import com.drdisagree.teledrive.resources.settings_free_up_space_title
import com.drdisagree.teledrive.resources.settings_free_up_subtitle
import com.drdisagree.teledrive.resources.settings_gallery_previews_regenerated_browse
import com.drdisagree.teledrive.resources.settings_hides_app_screenshots_screen
import com.drdisagree.teledrive.resources.settings_keep_folder_structure
import com.drdisagree.teledrive.resources.settings_keep_folder_structure_summary
import com.drdisagree.teledrive.resources.settings_key_backup_stored
import com.drdisagree.teledrive.resources.language_bangla
import com.drdisagree.teledrive.resources.language_english
import com.drdisagree.teledrive.resources.language_hindi
import com.drdisagree.teledrive.resources.settings_language
import com.drdisagree.teledrive.resources.settings_local_copies_files_already
import com.drdisagree.teledrive.resources.settings_log
import com.drdisagree.teledrive.resources.settings_log_telegram
import com.drdisagree.teledrive.resources.settings_no_folders_selected
import com.drdisagree.teledrive.resources.settings_no_recovery_passphrase
import com.drdisagree.teledrive.resources.settings_only_charging
import com.drdisagree.teledrive.resources.settings_parallel_transfers
import com.drdisagree.teledrive.resources.settings_parallel_transfers_subtitle
import com.drdisagree.teledrive.resources.settings_play_videos_load_instead
import com.drdisagree.teledrive.resources.settings_protects_cached_previews_device
import com.drdisagree.teledrive.resources.settings_proxy
import com.drdisagree.teledrive.resources.settings_proxy_subtitle
import com.drdisagree.teledrive.resources.settings_reading_channel
import com.drdisagree.teledrive.resources.settings_rebuild_index_telegram
import com.drdisagree.teledrive.resources.settings_remove
import com.drdisagree.teledrive.resources.settings_remove_backup_folder
import com.drdisagree.teledrive.resources.settings_removes_session_stored_api
import com.drdisagree.teledrive.resources.settings_required_before_encrypt
import com.drdisagree.teledrive.resources.settings_restores_file_list
import com.drdisagree.teledrive.resources.settings_retry_attempts
import com.drdisagree.teledrive.resources.settings_retry_attempts_subtitle
import com.drdisagree.teledrive.resources.settings_set
import com.drdisagree.teledrive.resources.settings_set_passphrase
import com.drdisagree.teledrive.resources.settings_share_debug_log
import com.drdisagree.teledrive.resources.settings_share_debug_log_subtitle
import com.drdisagree.teledrive.resources.settings_shown_channels_private_owned
import com.drdisagree.teledrive.resources.settings_skip_files_larger_than
import com.drdisagree.teledrive.resources.settings_start_with_computer
import com.drdisagree.teledrive.resources.settings_start_with_computer_summary
import com.drdisagree.teledrive.resources.settings_state_connected
import com.drdisagree.teledrive.resources.settings_state_connecting
import com.drdisagree.teledrive.resources.settings_state_syncing
import com.drdisagree.teledrive.resources.settings_state_waiting_network
import com.drdisagree.teledrive.resources.settings_stream_downloading
import com.drdisagree.teledrive.resources.settings_switch_drives_create_another
import com.drdisagree.teledrive.resources.settings_telegram_account
import com.drdisagree.teledrive.resources.settings_transfers_wi_fi_only
import com.drdisagree.teledrive.resources.settings_transfers_wi_fi_only_summary
import com.drdisagree.teledrive.resources.settings_turn_off_app_lock
import com.drdisagree.teledrive.resources.settings_uploads_new_files_soon
import com.drdisagree.teledrive.resources.settings_uploads_photos_videos_soon
import com.drdisagree.teledrive.resources.settings_uploads_stay_unencrypted_set
import com.drdisagree.teledrive.resources.settings_wi_fi_only
import com.drdisagree.teledrive.resources.settings_wi_fi_only_summary
import com.drdisagree.teledrive.resources.theme_dark
import com.drdisagree.teledrive.resources.theme_light
import com.drdisagree.teledrive.resources.theme_system
import com.drdisagree.teledrive.resources.trash_clear_labels
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringArrayResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringArrayResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SettingsSectionScreen(
    section: SettingsSectionType,
    onOpenChannels: () -> Unit,
    onOpenDevices: () -> Unit = {},
    onBack: () -> Unit,
    onOpenExclusions: () -> Unit,
    onOpenProxy: () -> Unit,
    onOpenHidden: () -> Unit = {},
    onLoggedOut: () -> Unit,
    viewModel: SettingsViewModel = koinViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var confirmLogout by remember { mutableStateOf(false) }
    var showBackupRestore by remember { mutableStateOf(false) }
    var confirmClearCache by remember { mutableStateOf(false) }

    val deleteConsentLauncher = LocalDeleteConsentLauncher.current

    CollectSnackbarMessages(viewModel.messages, snackbarHostState)
    val fileSharer = LocalFileSharer.current
    val logChooserTitle = stringResource(Res.string.settings_share_debug_log)
    LaunchedEffect(Unit) {
        viewModel.shareRequests.collect { request ->
            fileSharer.share(request.paths, request.mimeType, logChooserTitle)
        }
    }
    LaunchedEffect(Unit) {
        viewModel.deleteConsentRequests.collect { request ->
            deleteConsentLauncher.launch(request) { granted ->
                if (granted) viewModel.freeUpSpace()
            }
        }
    }

    if (section == SettingsSectionType.SECURITY && !state.loading) {
        SecuritySection(state, viewModel, onBack, onOpenHidden)
        return
    }
    val scrollState = rememberScrollState()
    val lifted by rememberToolbarLift(scrollState)

    GlassScaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                colors = liftedTopAppBarColors(lifted),
                title = {
                    GlassToolbarTitle {
                        Text(
                            if (section == SettingsSectionType.BACKUP &&
                                showBackupRestore
                            ) {
                                tr("Restore")
                            } else {
                                stringResource(section.titleRes)
                            }
                        )
                    }
                },
                navigationIcon = {
                    GlassToolbarItem {
                        IconButton(
                            onClick = {
                                if (section == SettingsSectionType.BACKUP &&
                                    showBackupRestore
                                ) {
                                    showBackupRestore = false
                                } else {
                                    onBack()
                                }
                            }
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(Res.string.common_back)
                            )
                        }
                    }
                }
            )
        }
    ) { padding ->
        if (state.loading) {
            LoadingState(modifier = Modifier.padding(padding))
            return@GlassScaffold
        }
        Box {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState)
            ) {
                Spacer(Modifier.height(padding.calculateTopPadding() + 8.dp))
                // One-line subtitle under the header pill (mockups);
                // Advanced and other sections keep the plain header
                // (AdvancedSection's own 14dp top spacer keeps the
                // gap under the header balanced).
                val headerSubtitle = when (section) {
                    SettingsSectionType.STORAGE -> tr("Free up space on this phone")
                    else -> null
                }
                if (headerSubtitle != null) {
                    Text(
                        headerSubtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = G.muted,
                        modifier = Modifier.padding(start = 22.dp, end = 22.dp, bottom = 2.dp)
                    )
                }
                when (section) {
                    SettingsSectionType.ACCOUNT -> AccountSection(
                        onPickChannel = onOpenChannels,
                        onOpenDevices = onOpenDevices,
                        state = state,
                        viewModel = viewModel,
                        onLogout = { confirmLogout = true }
                    )

                    SettingsSectionType.BACKUP -> BackupSection(
                        state = state,
                        viewModel = viewModel,
                        onOpenExclusions = onOpenExclusions,
                        showRestore = showBackupRestore,
                        onShowRestoreChange = { showBackupRestore = it }
                    )

                    SettingsSectionType.STORAGE -> StorageSection(
                        state = state,
                        viewModel = viewModel,
                        onClearCache = { confirmClearCache = true }
                    )

                    SettingsSectionType.PERMISSIONS ->
                        PermissionsSection(viewModel.permissionChecker)

                    SettingsSectionType.SECURITY -> SecuritySection(state, viewModel, onBack, onOpenHidden)
                    SettingsSectionType.APPEARANCE -> AppearanceSection(state, viewModel)
                    SettingsSectionType.PLAYBACK -> PlaybackSection(state, viewModel)
                    SettingsSectionType.ADVANCED -> AdvancedSection(
                        state = state,
                        viewModel = viewModel,
                        onOpenProxy = onOpenProxy
                    )
                    SettingsSectionType.ABOUT -> AboutSection(state, viewModel)
                }
                Spacer(Modifier.height(24.dp + padding.calculateBottomPadding() + com.drdisagree.teledrive.presentation.navigation.LocalBottomBarInset.current))
            }
            VerticalScrollbar(scrollState, PaddingValues(top = padding.calculateTopPadding(), bottom = padding.calculateBottomPadding()))
        }
    }

    if (confirmLogout) {
        ConfirmDialog(
            title = stringResource(Res.string.settings_log_telegram),
            message = stringResource(Res.string.settings_files_stay_telegram_channel),
            confirmLabel = stringResource(Res.string.settings_log),
            destructive = true,
            onConfirm = {
                confirmLogout = false
                viewModel.logout(onLoggedOut)
            },
            onDismiss = { confirmLogout = false }
        )
    }
    if (confirmClearCache) {
        ConfirmDialog(
            title = stringResource(Res.string.settings_clear_cache_title),
            message = stringResource(Res.string.settings_cached_previews_thumbnails_temporary),
            confirmLabel = stringResource(Res.string.settings_clear_cache_action),
            onConfirm = {
                confirmClearCache = false
                viewModel.clearCache()
            },
            onDismiss = { confirmClearCache = false }
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun AccountSection(
    state: SettingsUiState,
    viewModel: SettingsViewModel,
    onPickChannel: () -> Unit,
    onOpenDevices: () -> Unit = {},
    onLogout: () -> Unit
) {
    val indexedSoFar by viewModel.indexedSoFar.collectAsStateWithLifecycle()

    SettingsGroup {
        add {
            SettingsClickRow(
                icon = Icons.Filled.Person,
                title = state.user?.let {
                    listOf(it.firstName, it.lastName).filter(String::isNotBlank)
                        .joinToString(" ")
                } ?: stringResource(Res.string.settings_telegram_account),
                subtitle = buildString {
                    state.user?.phoneNumber?.let { append("+$it · ") }
                    append(
                        when (state.connection) {
                            TelegramConnectionState.READY -> stringResource(Res.string.settings_state_connected)
                            TelegramConnectionState.UPDATING -> stringResource(Res.string.settings_state_syncing)
                            TelegramConnectionState.CONNECTING -> stringResource(Res.string.settings_state_connecting)
                            TelegramConnectionState.WAITING_FOR_NETWORK ->
                                stringResource(Res.string.settings_state_waiting_network)
                        }
                    )
                    if (state.user?.isPremium == true) append(tr(" · Premium (4 GB uploads)"))
                },
                onClick = null
            )
        }
        add {
            SettingsClickRow(
                icon = Icons.Filled.CloudSync,
                title = stringResource(Res.string.settings_rebuild_index_telegram),
                subtitle = when {
                    state.syncing && indexedSoFar > 0 -> pluralStringResource(
                        Res.plurals.rebuild_indexed_files,
                        indexedSoFar,
                        indexedSoFar
                    )
                    state.syncing -> stringResource(Res.string.settings_reading_channel)
                    else -> stringResource(Res.string.settings_restores_file_list)
                },
                onClick = { if (!state.syncing) viewModel.resync() },
                trailing = if (state.syncing) {
                    { LoadingIndicator(modifier = Modifier.size(24.dp)) }
                } else null
            )
        }
        add {
            SettingsClickRow(
                icon = Icons.Filled.Storage,
                title = stringResource(Res.string.common_storage_channels),
                subtitle = stringResource(Res.string.settings_switch_drives_create_another),
                onClick = onPickChannel
            )
        }
        add {
            SettingsClickRow(
                icon = Icons.Filled.PhoneAndroid,
                title = tr("Devices"),
                subtitle = tr("See every phone and computer logged in, log out ones you don't know"),
                onClick = onOpenDevices
            )
        }
    }
}

@Composable
private fun BackupSection(
    state: SettingsUiState,
    viewModel: SettingsViewModel,
    onOpenExclusions: () -> Unit,
    showRestore: Boolean = false,
    onShowRestoreChange: (Boolean) -> Unit = {},
    backupViewModel: PhoneBackupViewModel = koinViewModel()
) {
    AppBackHandler(enabled = showRestore) { onShowRestoreChange(false) }
    val prefs = state.preferences
    val proGate = LocalProGate.current
    val capabilities = LocalPlatformCapabilities.current
    val backupState by backupViewModel.state.collectAsStateWithLifecycle()
    var folderToRemove by remember { mutableStateOf<String?>(null) }
    var advancedOpen by remember { mutableStateOf(false) }
    val folderUnreadableMessage = UiText.Resource(Res.string.settings_folder_unreadable)
    val folderPicker = LocalFolderPicker.current
    val onPickBackupFolder = {
        folderPicker.pick { result ->
            when (result) {
                is PickResult.Canceled -> Unit
                is PickResult.Unreadable -> viewModel.notify(folderUnreadableMessage)
                is PickResult.Picked -> viewModel.addBackupFolder(result.path)
            }
        }
    }
    var showIntervalDialog by remember { mutableStateOf(false) }
    var showSizeLimitDialog by remember { mutableStateOf(false) }

    if (showIntervalDialog) {
        ChoiceDialog(
            title = stringResource(Res.string.settings_backup_interval),
            options = intervalOptions.map { it to intervalLabel(it) },
            selected = prefs.backupIntervalHours,
            onSelect = { hours ->
                showIntervalDialog = false
                viewModel.update { it.copy(backupIntervalHours = hours) }
            },
            onDismiss = { showIntervalDialog = false }
        )
    }
    if (showSizeLimitDialog) {
        ChoiceDialog(
            title = stringResource(Res.string.settings_skip_files_larger_than),
            options = sizeLimitOptions.map { it to sizeLimitLabel(it) },
            selected = prefs.backupMaxFileSizeMb,
            onSelect = { limit ->
                showSizeLimitDialog = false
                viewModel.update { it.copy(backupMaxFileSizeMb = limit) }
            },
            onDismiss = { showSizeLimitDialog = false }
        )
    }
    folderToRemove?.let { folder ->
        ConfirmDialog(
            title = stringResource(Res.string.settings_remove_backup_folder),
            message = stringResource(Res.string.backup_folder_remove_message, folder),
            confirmLabel = stringResource(Res.string.settings_remove),
            destructive = true,
            onConfirm = {
                folderToRemove = null
                viewModel.removeBackupFolder(folder)
            },
            onDismiss = { folderToRemove = null }
        )
    }
    BackupClearDialogs(backupState, backupViewModel)

    val backupFolders by viewModel.backupFolders.collectAsStateWithLifecycle()
    val pausedFolders by viewModel.pausedBackupFolders.collectAsStateWithLifecycle()
    val standardFolders = LocalStandardFolders.current
    val standardPaths = standardFolders.map { it.path }.toSet()
    val customFolders = backupFolders.filterNot { it in standardPaths }

    val live = backupState.live
    val active = live.isActive
    val paused = live.phase == BackupPhase.PAUSED

    // Delete finished: done card on this same Backup page (mockup).
    backupState.deleteDone?.let { done ->
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            GText(
                tr("Phone files, safe in your cloud"), 12.sp,
                color = G.muted, maxLines = 1
            )
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))
                    .background(G.card)
                    .border(1.dp, G.border, RoundedCornerShape(24.dp))
                    .padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    Modifier.size(72.dp).clip(CircleShape).background(G.Green),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        GIcons.Check, contentDescription = null,
                        tint = Color.White, modifier = Modifier.size(36.dp)
                    )
                }
                Spacer(Modifier.height(16.dp))
                GText(
                    tr("Deleted from phone"), 21.sp, FontWeight.Bold,
                    color = G.cardText, maxLines = 1
                )
                Spacer(Modifier.height(6.dp))
                GText(
                    trf("%1\$s files removed", gCount(done.count)), 14.sp,
                    color = G.cardMuted, maxLines = 1
                )
                Spacer(Modifier.height(18.dp))
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                        .background(
                            G.TgBlue.copy(alpha = if (G.isDark) 0.14f else 0.07f)
                        )
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        GText(
                            tr("Space freed"), 14.sp, color = G.cardMuted,
                            maxLines = 1, modifier = Modifier.weight(1f)
                        )
                        GText(
                            Formatters.bytes(done.bytes), 16.sp,
                            FontWeight.Bold, color = G.cardText, maxLines = 1
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        GText(
                            tr("Cloud copies"), 14.sp, color = G.cardMuted,
                            maxLines = 1, modifier = Modifier.weight(1f)
                        )
                        GText(
                            tr("Safe"), 15.sp, FontWeight.Bold,
                            color = G.Green, maxLines = 1
                        )
                    }
                }
                Spacer(Modifier.height(20.dp))
                Box(
                    Modifier.fillMaxWidth().height(54.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(G.inverseBox)
                        .gClickable(
                            role = Role.Button,
                            onClick = backupViewModel::dismissDeleteDone
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    GText(
                        tr("Done"), 16.sp, FontWeight.Bold,
                        color = G.inverseOnBox, maxLines = 1
                    )
                }
            }
        }
        return
    }

    if (showRestore) {
        RestoreSection(
            state = backupState,
            viewModel = backupViewModel,
            onClose = { onShowRestoreChange(false) }
        )
        return
    }

    Column(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        GText(
            tr("Phone files, safe in your cloud"), 12.sp,
            color = G.muted, maxLines = 1
        )

        // Status card: the same shared live state as Home / Files.
        BackupLiveCard(
            state = backupState,
            showProBadge = proGate.locked(ProFeature.PHONE_BACKUP)
        )
        if (backupState.connected && backupState.filesLeft == null &&
            !backupState.counting && !active
        ) {
            GText(
                tr("Pick at least one folder below, then tap Back up now."),
                11.5.sp, color = G.muted, lineHeight = 15.5.sp
            )
        }

        // Backup now / Pause / Resume + Restore to phone (mockup)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            BackupActionButton(
                label = when {
                    paused -> tr("Resume")
                    active -> tr("Pause")
                    else -> tr("Backup now")
                },
                icon = when {
                    paused -> Icons.Filled.PlayArrow
                    active -> Icons.Filled.Pause
                    else -> GIcons.Upload
                },
                primary = true,
                enabled = backupState.connected,
                modifier = Modifier.weight(1f)
            ) {
                when {
                    active && !paused -> backupViewModel.pause()
                    proGate.locked(ProFeature.PHONE_BACKUP) -> proGate.openPro()
                    else -> backupViewModel.backupNow()
                }
            }
            BackupActionButton(
                label = tr("Restore to phone"),
                icon = GIcons.Download,
                primary = false,
                enabled = backupState.connected && !backupState.busy,
                modifier = Modifier.weight(1f)
            ) {
                if (proGate.locked(ProFeature.PHONE_BACKUP)) {
                    proGate.openPro()
                } else {
                    backupViewModel.loadRestoreFolders()
                    onShowRestoreChange(true)
                }
            }
        }
        // Old messages never sit over a running backup.
        if (!active) {
            val message = backupState.message
                ?: live.notice?.toUiText()
                ?: live.noticeText?.let { UiText.Plain(tr(it)) }
            message?.let {
                GText(
                    it.resolve(), 11.5.sp, color = G.muted,
                    lineHeight = 15.5.sp
                )
            }
        }

        // Delete from phone: only verified backed-up files, confirm
        // first, never an automatic popup after backup. While the
        // background delete runs, this same row shows Deleting…; the
        // done card above appears on this page when it finishes.
        if (backupState.connected &&
            (backupState.backedUpCount > 0 || backupState.deletingCount > 0)
        ) {
            Row(
                Modifier.fillMaxWidth().height(52.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(G.card)
                    .border(1.dp, G.border, RoundedCornerShape(16.dp))
                    .gClickable(role = Role.Button) {
                        if (!backupState.busy) backupViewModel.askConfirmClear()
                    }
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    GIcons.Trash, contentDescription = null,
                    tint = if (backupState.busy) G.cardMuted else G.Danger,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(10.dp))
                GText(
                    if (backupState.deletingCount > 0) {
                        tr("Deleting…")
                    } else {
                        tr("Delete from phone")
                    },
                    14.5.sp, FontWeight.Bold,
                    color = if (backupState.busy) G.cardMuted else G.cardText,
                    maxLines = 1, modifier = Modifier.weight(1f)
                )
                GText(
                    trf(
                        "%1\$s backed-up files",
                        gCount(
                            if (backupState.deletingCount > 0) {
                                backupState.deletingCount
                            } else {
                                backupState.backedUpCount
                            }
                        )
                    ),
                    12.5.sp, color = G.cardMuted, maxLines = 1
                )
            }
        }

        // The one Auto backup switch
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
                .background(G.card)
                .border(1.dp, G.border, RoundedCornerShape(20.dp))
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            GRoundIcon(GIcons.Sync, size = 40.dp, iconSize = 20.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                GText(
                    tr("Auto backup"), 14.5.sp, FontWeight.Bold,
                    color = G.cardText, maxLines = 1
                )
                GText(
                    tr("New photos upload by themselves"), 11.5.sp,
                    color = G.cardMuted, maxLines = 1
                )
            }
            Switch(
                colors = gSwitchColors(),
                checked = prefs.autoBackupEnabled,
                onCheckedChange = { value ->
                    proOnly(proGate, ProFeature.AUTO_BACKUP, value) {
                        viewModel.update { it.copy(autoBackupEnabled = value) }
                    }
                }
            )
        }

        // What to back up: folder chips
        GText(
            tr("WHAT TO BACK UP"), 11.sp, FontWeight.Bold, color = G.muted,
            letterSpacing = 1.4.sp, maxLines = 1,
            modifier = Modifier.padding(top = 4.dp)
        )
        val chips = buildList {
            standardFolders.forEach { folder ->
                add(
                    BackupFolderChipData(
                        label = folder.label,
                        name = null,
                        selected = folder.path in backupFolders,
                        onTap = {
                            if (folder.path in backupFolders) {
                                viewModel.removeBackupFolder(folder.path)
                            } else {
                                viewModel.addBackupFolder(folder.path)
                            }
                        },
                        onRemove = null
                    )
                )
            }
            customFolders.forEach { folder ->
                add(
                    BackupFolderChipData(
                        label = null,
                        name = folder.trimEnd('/', '\\')
                            .substringAfterLast('/')
                            .substringAfterLast('\\'),
                        selected = folder !in pausedFolders,
                        onTap = {
                            viewModel.setBackupFolderPaused(
                                folder, paused = folder !in pausedFolders
                            )
                        },
                        onRemove = { folderToRemove = folder }
                    )
                )
            }
        }
        chips.chunked(2).forEach { rowChips ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                rowChips.forEach { chip ->
                    BackupFolderChip(chip, Modifier.weight(1f))
                }
                if (rowChips.size == 1) Spacer(Modifier.weight(1f))
            }
        }

        // Add another folder
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
                .background(G.card)
                .border(1.dp, G.border, RoundedCornerShape(20.dp))
                .gClickable(role = Role.Button) { onPickBackupFolder() }
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier.size(40.dp).gRoundIconBg(),
                contentAlignment = Alignment.Center
            ) {
                GText("+", 20.sp, FontWeight.Normal, color = G.cardText, maxLines = 1)
            }
            Spacer(Modifier.width(12.dp))
            GText(
                stringResource(Res.string.settings_add_another_folder),
                14.5.sp, FontWeight.Bold, color = G.cardText, maxLines = 1,
                modifier = Modifier.weight(1f)
            )
            Icon(
                GIcons.ChevronRight, contentDescription = null,
                tint = G.cardMuted, modifier = Modifier.size(20.dp)
            )
        }

        // Advanced (collapsed)
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
                .background(G.card)
                .border(1.dp, G.border, RoundedCornerShape(20.dp))
                .gClickable(role = Role.Button) { advancedOpen = !advancedOpen }
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            GRoundIcon(Icons.Filled.Tune, size = 40.dp, iconSize = 20.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                GText(
                    tr("Advanced"), 14.5.sp, FontWeight.Bold,
                    color = G.cardText, maxLines = 1
                )
                GText(
                    tr("Wi-Fi only, charging & more"), 11.5.sp,
                    color = G.cardMuted, maxLines = 1
                )
            }
            Icon(
                if (advancedOpen) Icons.Filled.KeyboardArrowUp
                else GIcons.ChevronRight,
                contentDescription = null,
                tint = G.cardMuted, modifier = Modifier.size(20.dp)
            )
        }
        if (advancedOpen) {
            Row(
                Modifier.clip(CircleShape).background(G.card)
                    .border(1.dp, G.border, CircleShape)
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    GIcons.Sync, contentDescription = null,
                    tint = G.TgBlue, modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(7.dp))
                GText(
                    tr("These rules are for Auto backup only"), 12.sp,
                    FontWeight.Bold, color = G.cardText, maxLines = 1
                )
            }
            if (capabilities.supportsBackupConditions) {
                BackupAdvancedRow(
                    icon = Icons.Filled.Wifi,
                    title = tr("Wi-Fi only"),
                    subtitle = tr("Don't use mobile data")
                ) {
                    Switch(
                        colors = gSwitchColors(),
                        checked = prefs.backupWifiOnly,
                        onCheckedChange = { value ->
                            viewModel.update { it.copy(backupWifiOnly = value) }
                        }
                    )
                }
                BackupAdvancedRow(
                    icon = Icons.Filled.Bolt,
                    title = stringResource(Res.string.settings_only_charging),
                    subtitle = tr("Save battery")
                ) {
                    Switch(
                        colors = gSwitchColors(),
                        checked = prefs.backupChargingOnly,
                        onCheckedChange = { value ->
                            viewModel.update { it.copy(backupChargingOnly = value) }
                        }
                    )
                }
            }
            BackupAdvancedRow(
                icon = GIcons.Zap,
                title = stringResource(
                    if (capabilities.supportsBackupConditions) {
                        Res.string.settings_back_new_media_instantly
                    } else {
                        Res.string.settings_back_new_files_instantly
                    }
                ),
                subtitle = stringResource(
                    if (capabilities.supportsBackupConditions) {
                        Res.string.settings_uploads_photos_videos_soon
                    } else {
                        Res.string.settings_uploads_new_files_soon
                    }
                )
            ) {
                Switch(
                    colors = gSwitchColors(),
                    checked = prefs.instantBackupEnabled,
                    onCheckedChange = { value ->
                        proOnly(proGate, ProFeature.AUTO_BACKUP, value) {
                            viewModel.update { it.copy(instantBackupEnabled = value) }
                        }
                    }
                )
            }
            if (capabilities.supportsStartWithComputer) {
                BackupAdvancedRow(
                    icon = GIcons.Phone,
                    title = stringResource(Res.string.settings_start_with_computer),
                    subtitle = stringResource(
                        Res.string.settings_start_with_computer_summary
                    )
                ) {
                    Switch(
                        colors = gSwitchColors(),
                        checked = prefs.startWithComputer,
                        onCheckedChange = { value ->
                            viewModel.update { it.copy(startWithComputer = value) }
                        }
                    )
                }
            }
            BackupAdvancedRow(
                icon = Icons.Filled.Schedule,
                title = stringResource(Res.string.settings_backup_interval),
                subtitle = tr("How often Auto backup checks"),
                onClick = { showIntervalDialog = true }
            ) {
                BackupValuePill(intervalLabel(prefs.backupIntervalHours))
            }
            BackupAdvancedRow(
                icon = Icons.Filled.Straighten,
                title = stringResource(Res.string.settings_skip_files_larger_than),
                subtitle = tr("Very big files stay on the phone"),
                onClick = { showSizeLimitDialog = true }
            ) {
                BackupValuePill(sizeLimitLabel(prefs.backupMaxFileSizeMb))
            }
        }
    }
}


/**
 * Restore page (approved mockup): choose folders or Restore all, only
 * missing files come back, into their original folders. Progress,
 * countdown and Pause read the shared restore state.
 */
@Composable
private fun RestoreSection(
    state: PhoneBackupUiState,
    viewModel: PhoneBackupViewModel,
    onClose: () -> Unit
) {
    val restore = state.restore
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        GText(
            tr("Cloud files back to this phone"), 12.sp,
            color = G.muted, maxLines = 1
        )

        when {
            restore.phase == RestorePhase.DONE ||
                restore.phase == RestorePhase.FAILED -> {
                val failed = restore.phase == RestorePhase.FAILED
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))
                        .background(G.card)
                        .border(1.dp, G.border, RoundedCornerShape(24.dp))
                        .padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        Modifier.size(72.dp).clip(CircleShape)
                            .background(if (failed) G.Danger else G.Green),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            if (failed) GIcons.X else GIcons.Check,
                            contentDescription = null,
                            tint = Color.White, modifier = Modifier.size(36.dp)
                        )
                    }
                    Spacer(Modifier.height(16.dp))
                    GText(
                        if (failed) {
                            tr("Restore finished with problems")
                        } else {
                            tr("Restore complete")
                        },
                        21.sp, FontWeight.Bold, color = G.cardText, maxLines = 1
                    )
                    Spacer(Modifier.height(6.dp))
                    GText(
                        trf(
                            "%1\$s files are back on this phone",
                            gCount(restore.completedFiles)
                        ),
                        14.sp, color = G.cardMuted, maxLines = 1
                    )
                    Spacer(Modifier.height(18.dp))
                    Column(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                            .background(
                                G.TgBlue.copy(alpha = if (G.isDark) 0.14f else 0.07f)
                            )
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            GText(
                                tr("Files restored"), 14.sp, color = G.cardMuted,
                                maxLines = 1, modifier = Modifier.weight(1f)
                            )
                            GText(
                                gCount(restore.completedFiles), 16.sp,
                                FontWeight.Bold, color = G.cardText, maxLines = 1
                            )
                        }
                        if (failed) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                GText(
                                    tr("Files failed"), 14.sp, color = G.cardMuted,
                                    maxLines = 1, modifier = Modifier.weight(1f)
                                )
                                GText(
                                    gCount(restore.failedFiles), 16.sp,
                                    FontWeight.Bold, color = G.Danger, maxLines = 1
                                )
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            GText(
                                tr("Size"), 14.sp, color = G.cardMuted,
                                maxLines = 1, modifier = Modifier.weight(1f)
                            )
                            GText(
                                Formatters.bytes(restore.totalBytes), 16.sp,
                                FontWeight.Bold, color = G.cardText, maxLines = 1
                            )
                        }
                    }
                    Spacer(Modifier.height(20.dp))
                    Box(
                        Modifier.fillMaxWidth().height(54.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(G.inverseBox)
                            .gClickable(role = Role.Button) {
                                viewModel.dismissRestore()
                                onClose()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        GText(
                            tr("Done"), 16.sp, FontWeight.Bold,
                            color = G.inverseOnBox, maxLines = 1
                        )
                    }
                }
            }

            restore.isActive -> {
                val paused = restore.phase == RestorePhase.PAUSED
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))
                        .background(G.card)
                        .border(1.dp, G.border, RoundedCornerShape(24.dp))
                        .padding(16.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier.size(52.dp).clip(CircleShape)
                                .background(
                                    G.TgBlue.copy(alpha = if (G.isDark) 0.18f else 0.10f)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                GIcons.Folder, contentDescription = null,
                                tint = G.FolderBlue, modifier = Modifier.size(28.dp)
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            GText(
                                trf(
                                    "%1\$s files left",
                                    gCount(restore.filesLeft)
                                ),
                                19.sp, FontWeight.Bold,
                                color = G.cardText, maxLines = 1
                            )
                            Spacer(Modifier.height(2.dp))
                            GText(
                                when {
                                    paused -> tr("Paused")
                                    restore.phase == RestorePhase.WAITING ->
                                        tr("Waiting to continue")
                                    restore.speedBytesPerSecond > 0 -> trf(
                                        "%1\$s · downloading from Telegram",
                                        Formatters.speed(restore.speedBytesPerSecond)
                                    )
                                    else -> tr("Downloading from Telegram")
                                },
                                13.sp, color = G.cardMuted, maxLines = 1
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        val pillColor = if (paused ||
                            restore.phase == RestorePhase.WAITING
                        ) {
                            G.Ochre
                        } else {
                            G.TgBlue
                        }
                        Box(
                            Modifier.clip(CircleShape)
                                .background(pillColor.copy(alpha = 0.14f))
                                .padding(horizontal = 11.dp, vertical = 5.dp)
                        ) {
                            GText(
                                when {
                                    paused -> tr("Paused")
                                    restore.phase == RestorePhase.WAITING ->
                                        tr("Waiting")
                                    else -> tr("Restoring")
                                },
                                11.5.sp, FontWeight.Bold,
                                color = pillColor, maxLines = 1
                            )
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Box(
                        Modifier.fillMaxWidth().height(7.dp).clip(CircleShape)
                            .background(G.chip)
                    ) {
                        Box(
                            Modifier.fillMaxWidth(
                                restore.progress.coerceIn(0.02f, 1f)
                            ).height(7.dp).clip(CircleShape).background(G.TgBlue)
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                            .background(
                                G.TgBlue.copy(alpha = if (G.isDark) 0.14f else 0.07f)
                            )
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        GText(
                            trf(
                                "%1\$s of %2\$s files",
                                gCount(restore.completedFiles),
                                gCount(restore.totalFiles)
                            ),
                            13.5.sp, color = G.cardMuted, maxLines = 1,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(10.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            val eta = restore.etaSeconds
                            if (eta != null && !paused) {
                                Icon(
                                    Icons.Filled.Schedule,
                                    contentDescription = null,
                                    tint = G.TgBlue,
                                    modifier = Modifier.size(19.dp)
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
                                "${restore.percent}%", 16.sp, FontWeight.Bold,
                                color = G.cardText, maxLines = 1
                            )
                        }
                    }
                }
                BackupActionButton(
                    label = if (paused) tr("Resume") else tr("Pause"),
                    icon = if (paused) {
                        Icons.Filled.PlayArrow
                    } else {
                        Icons.Filled.Pause
                    },
                    primary = true,
                    enabled = true,
                    modifier = Modifier.fillMaxWidth().height(54.dp)
                ) {
                    if (paused) viewModel.resumeRestore() else viewModel.pauseRestore()
                }
                if (restore.currentFile != null) {
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
                            .background(G.card)
                            .border(1.dp, G.border, RoundedCornerShape(20.dp))
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            GIcons.Folder, contentDescription = null,
                            tint = G.FolderBlue, modifier = Modifier.size(28.dp)
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            GText(
                                if (restore.currentFolder.isNullOrBlank()) {
                                    tr("Restoring to this phone")
                                } else {
                                    trf(
                                        "Restoring to %1\$s",
                                        restore.currentFolder
                                    )
                                },
                                15.sp, FontWeight.Bold,
                                color = G.cardText, maxLines = 1
                            )
                            Spacer(Modifier.height(2.dp))
                            // File titles are never translated.
                            GText(
                                restore.currentFile ?: "", 12.5.sp,
                                color = G.cardMuted, maxLines = 1
                            )
                        }
                    }
                }
            }

            else -> {
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))
                        .background(G.card)
                        .border(1.dp, G.border, RoundedCornerShape(24.dp))
                        .padding(16.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            GIcons.Folder, contentDescription = null,
                            tint = G.FolderBlue, modifier = Modifier.size(34.dp)
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            GText(
                                trf(
                                    "%1\$s files in cloud backup",
                                    gCount(state.restoreTotalCloud)
                                ),
                                17.sp, FontWeight.Bold,
                                color = G.cardText, maxLines = 1
                            )
                            Spacer(Modifier.height(3.dp))
                            GText(
                                tr("Only files missing from this phone will be restored."),
                                13.sp, color = G.cardMuted, lineHeight = 17.sp
                            )
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Box(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                            .background(
                                G.TgBlue.copy(alpha = if (G.isDark) 0.14f else 0.07f)
                            )
                            .padding(horizontal = 14.dp, vertical = 11.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        GText(
                            tr("Files return to their original folders"),
                            13.sp, FontWeight.SemiBold,
                            color = G.TgBlue, maxLines = 1
                        )
                    }
                }

                if (state.restoreLoading) {
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        CircularProgressIndicator(
                            color = G.TgBlue, strokeWidth = 2.dp,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        GText(
                            tr("Checking files…"), 13.5.sp,
                            color = G.muted, maxLines = 1
                        )
                    }
                } else if (state.restoreFolders.isEmpty()) {
                    GText(
                        tr("Nothing to restore — all files are on this phone"),
                        13.5.sp, color = G.muted, lineHeight = 18.sp,
                        modifier = Modifier.padding(vertical = 10.dp)
                    )
                } else {
                    GText(
                        tr("CHOOSE WHAT TO RESTORE"), 11.sp, FontWeight.Bold,
                        color = G.muted, letterSpacing = 1.4.sp, maxLines = 1,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                    state.restoreFolders.forEach { folder ->
                        val selected = folder.key in state.restoreSelected
                        Row(
                            Modifier.fillMaxWidth()
                                .clip(RoundedCornerShape(20.dp))
                                .background(G.card)
                                .border(
                                    if (selected) 1.5.dp else 1.dp,
                                    if (selected) G.inverseBox else G.border,
                                    RoundedCornerShape(20.dp)
                                )
                                .gClickable(role = Role.Button) {
                                    viewModel.toggleRestoreFolder(folder.key)
                                }
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                GIcons.Folder, contentDescription = null,
                                tint = G.FolderBlue,
                                modifier = Modifier.size(30.dp)
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                // Folder titles are never translated.
                                GText(
                                    folder.name.ifBlank { tr("Phone files") },
                                    16.sp, FontWeight.Bold,
                                    color = G.cardText, maxLines = 1
                                )
                                Spacer(Modifier.height(2.dp))
                                GText(
                                    trf(
                                        "%1\$s files · %2\$s",
                                        gCount(folder.missingFiles),
                                        Formatters.bytes(folder.missingBytes)
                                    ),
                                    12.5.sp, color = G.cardMuted, maxLines = 1
                                )
                            }
                            if (selected) {
                                Box(
                                    Modifier.size(30.dp).clip(CircleShape)
                                        .background(G.Green),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        GIcons.Check, contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            } else {
                                Box(
                                    Modifier.size(30.dp).clip(CircleShape)
                                        .border(1.5.dp, G.border, CircleShape)
                                )
                            }
                        }
                    }
                    val selectedFolders = state.restoreFolders.filter {
                        it.key in state.restoreSelected
                    }
                    GText(
                        trf(
                            "%1\$s files selected · %2\$s",
                            gCount(selectedFolders.sumOf { it.missingFiles }),
                            Formatters.bytes(
                                selectedFolders.sumOf { it.missingBytes }
                            )
                        ),
                        13.sp, color = G.muted, maxLines = 1,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                    BackupActionButton(
                        label = tr("Restore selected"),
                        icon = GIcons.Download,
                        primary = true,
                        enabled = selectedFolders.isNotEmpty() && !state.busy,
                        modifier = Modifier.fillMaxWidth().height(54.dp)
                    ) { viewModel.restoreSelected(all = false) }
                    BackupActionButton(
                        label = tr("Restore all"),
                        icon = GIcons.Download,
                        primary = false,
                        enabled = !state.busy,
                        modifier = Modifier.fillMaxWidth().height(54.dp)
                    ) { viewModel.restoreSelected(all = true) }
                }
                state.message?.let { message ->
                    GText(
                        message.resolve(), 11.5.sp, color = G.muted,
                        lineHeight = 15.5.sp
                    )
                }
            }
        }
    }
}

private data class BackupFolderChipData(
    val label: org.jetbrains.compose.resources.StringResource?,
    val name: String?,
    val selected: Boolean,
    val onTap: () -> Unit,
    val onRemove: (() -> Unit)?
)

@Composable
private fun BackupFolderChip(chip: BackupFolderChipData, modifier: Modifier = Modifier) {
    Row(
        modifier.clip(RoundedCornerShape(16.dp))
            .background(G.card)
            .border(
                if (chip.selected) 1.5.dp else 1.dp,
                if (chip.selected) G.inverseBox else G.border,
                RoundedCornerShape(16.dp)
            )
            .gClickable(role = Role.Button, onClick = chip.onTap)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            GIcons.Folder, contentDescription = null,
            tint = G.FolderBlue, modifier = Modifier.size(24.dp)
        )
        Spacer(Modifier.width(9.dp))
        GText(
            chip.name ?: stringResource(chip.label!!).removeSuffix(" (DCIM)"),
            13.5.sp,
            if (chip.selected) FontWeight.Bold else FontWeight.Normal,
            color = G.cardText, maxLines = 1,
            modifier = Modifier.weight(1f)
        )
        if (chip.selected) {
            Box(
                Modifier.size(22.dp).clip(CircleShape).background(G.Green),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    GIcons.Check, contentDescription = null,
                    tint = androidx.compose.ui.graphics.Color.White,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
        chip.onRemove?.let { onRemove ->
            Spacer(Modifier.width(6.dp))
            Box(
                Modifier.size(22.dp).clip(CircleShape)
                    .gClickable(role = Role.Button, onClick = onRemove),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    GIcons.X, contentDescription = tr("Remove folder"),
                    tint = G.cardMuted, modifier = Modifier.size(15.dp)
                )
            }
        }
    }
}

@Composable
private fun BackupActionButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    primary: Boolean,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val fg = when {
        !enabled -> G.cardMuted
        primary -> G.inverseOnBox
        else -> G.cardText
    }
    Row(
        modifier.heightIn(min = 48.dp).clip(RoundedCornerShape(16.dp))
            .then(
                if (primary) {
                    Modifier.background(
                        if (enabled) G.inverseBox else G.chip
                    )
                } else {
                    Modifier.background(G.card)
                        .border(1.dp, G.border, RoundedCornerShape(16.dp))
                }
            )
            .gClickable(role = Role.Button, onClick = { if (enabled) onClick() }),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(8.dp))
        GText(label, 13.5.sp, FontWeight.Bold, color = fg, maxLines = 1)
    }
}

@Composable
private fun BackupAdvancedRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    onClick: (() -> Unit)? = null,
    trailing: @Composable () -> Unit
) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
            .background(G.card)
            .border(1.dp, G.border, RoundedCornerShape(20.dp))
            .then(
                if (onClick != null) {
                    Modifier.gClickable(role = Role.Button, onClick = onClick)
                } else Modifier
            )
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        GRoundIcon(icon, size = 40.dp, iconSize = 20.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            GText(
                title, 14.sp, FontWeight.Bold,
                color = G.cardText, lineHeight = 17.sp
            )
            GText(subtitle, 11.5.sp, color = G.cardMuted, lineHeight = 14.5.sp)
        }
        Spacer(Modifier.width(10.dp))
        trailing()
    }
}

@Composable
private fun BackupValuePill(text: String) {
    Box(
        Modifier.clip(CircleShape).background(G.chip)
            .padding(horizontal = 11.dp, vertical = 6.dp)
    ) {
        GText(text, 11.5.sp, FontWeight.Bold, color = G.cardText, maxLines = 1)
    }
}

@Composable
private fun StorageSection(
    state: SettingsUiState,
    viewModel: SettingsViewModel,
    onClearCache: () -> Unit
) {
    val prefs = state.preferences
    val proGate = LocalProGate.current
    val reclaimable by viewModel.reclaimableBytes.collectAsStateWithLifecycle()
    var showTrashDialog by remember { mutableStateOf(false) }
    var confirmFreeUpSpace by remember { mutableStateOf(false) }
    var confirmClearThumbnails by remember { mutableStateOf(false) }

    if (confirmClearThumbnails) {
        ConfirmDialog(
            title = stringResource(Res.string.settings_clear_thumbnails_title),
            message = stringResource(Res.string.settings_gallery_previews_regenerated_browse),
            confirmLabel = stringResource(Res.string.common_clear),
            onConfirm = {
                confirmClearThumbnails = false
                viewModel.clearThumbnails()
            },
            onDismiss = { confirmClearThumbnails = false }
        )
    }

    if (confirmFreeUpSpace) {
        ConfirmDialog(
            title = stringResource(
                Res.string.settings_free_up_space_title,
                Formatters.bytes(reclaimable)
            ),
            message = stringResource(Res.string.settings_local_copies_files_already),
            confirmLabel = stringResource(Res.string.common_free_space),
            destructive = true,
            onConfirm = {
                confirmFreeUpSpace = false
                viewModel.freeUpSpace()
            },
            onDismiss = { confirmFreeUpSpace = false }
        )
    }

    if (showTrashDialog) {
        ChoiceDialog(
            title = stringResource(Res.string.settings_auto_clear_trash),
            options = trashDayOptions.map { it to trashDaysLabel(it) },
            selected = prefs.trashAutoClearDays,
            onSelect = { days ->
                showTrashDialog = false
                val limit = proGate.status.freeTrashDays
                if (proGate.locked(ProFeature.RECYCLE_BIN) && (days == 0 || days > limit)) proGate.openPro()
                else viewModel.update { it.copy(trashAutoClearDays = days) }
            },
            onDismiss = { showTrashDialog = false }
        )
    }

    // Professional hero: how much can be freed + one Clean now button,
    // green ring on the right (mockup). Ring fill = local copies share
    // of the total shown; no new option, same Clean now action.
    val freeTotal = reclaimable + state.cacheStats.totalBytes
    Row(
        Modifier.padding(horizontal = 16.dp).fillMaxWidth()
            .clip(RoundedCornerShape(20.dp)).background(G.inverseBox)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            GText(tr("SPACE YOU CAN FREE"), 11.sp, FontWeight.Bold,
                color = G.inverseOnBox.copy(alpha = .7f), letterSpacing = 1.4.sp, maxLines = 1)
            Spacer(Modifier.height(6.dp))
            GText(
                Formatters.bytes(freeTotal),
                26.sp, FontWeight.ExtraBold, color = G.inverseOnBox, maxLines = 1
            )
            Spacer(Modifier.height(4.dp))
            GText(
                tr("Local copies and cache. Your cloud files stay safe."),
                12.sp, color = G.inverseOnBox.copy(alpha = .75f), maxLines = 2
            )
            Spacer(Modifier.height(12.dp))
            Box(
                Modifier.clip(CircleShape).background(G.Green)
                    .gClickable(role = Role.Button) {
                        if (proGate.locked(ProFeature.CLEANUP)) proGate.openPro()
                        else if (reclaimable > 0) confirmFreeUpSpace = true
                        else onClearCache()
                    }
                    .padding(horizontal = 26.dp, vertical = 10.dp)
            ) {
                GText(tr("Clean now"), 13.sp, FontWeight.Bold, color = Color.White, maxLines = 1)
            }
        }
        Spacer(Modifier.width(12.dp))
        Box(Modifier.size(78.dp), contentAlignment = Alignment.Center) {
            val ringTrack = G.inverseOnBox.copy(alpha = .18f)
            val ringGreen = G.Green
            val ringFraction = if (freeTotal > 0) {
                (reclaimable.toFloat() / freeTotal.toFloat()).coerceIn(0f, 1f)
            } else 0f
            Canvas(Modifier.size(78.dp)) {
                val stroke = 8.dp.toPx()
                val inset = stroke / 2f
                val arcSize = Size(size.width - stroke, size.height - stroke)
                drawArc(
                    ringTrack, 0f, 360f, false,
                    Offset(inset, inset), arcSize, style = Stroke(stroke)
                )
                if (ringFraction > 0f) drawArc(
                    ringGreen, -90f, 360f * ringFraction, false,
                    Offset(inset, inset), arcSize,
                    style = Stroke(stroke, cap = androidx.compose.ui.graphics.StrokeCap.Round)
                )
            }
            GText(
                Formatters.bytes(freeTotal), 12.sp, FontWeight.ExtraBold,
                color = G.inverseOnBox, maxLines = 1, align = androidx.compose.ui.text.style.TextAlign.Center
            )
        }
    }
    SettingsGroup(stringResource(Res.string.settings_group_space)) {
        add {
            SettingsClickRow(
                icon = GIcons.Spark,
                title = stringResource(Res.string.common_free_space),
                pro = proGate.locked(ProFeature.CLEANUP),
                subtitle = if (reclaimable > 0) {
                    stringResource(
                        Res.string.settings_free_up_subtitle,
                        Formatters.bytes(reclaimable)
                    )
                } else {
                    stringResource(Res.string.settings_free_up_none)
                },
                onClick = {
                    if (proGate.locked(ProFeature.CLEANUP)) {
                        proGate.openPro()
                    } else if (reclaimable > 0) {
                        confirmFreeUpSpace = true
                    } else {
                        viewModel.reportNothingToFree()
                    }
                }
            )
        }
        add {
            SettingsClickRow(
                icon = Icons.Filled.Recycling,
                title = stringResource(Res.string.settings_clear_cache_action),
                subtitle = stringResource(
                    Res.string.settings_cache_current_size,
                    Formatters.bytes(state.cacheStats.totalBytes)
                ),
                onClick = onClearCache
            )
        }
        add {
            SettingsClickRow(
                icon = Icons.Filled.GridView,
                title = stringResource(Res.string.settings_clear_thumbnails_action),
                subtitle = Formatters.bytes(state.cacheStats.thumbnailBytes),
                onClick = { confirmClearThumbnails = true }
            )
        }
        add {
            SettingsSliderRow(
                icon = Icons.Filled.PieChart,
                subtitle = tr("Old previews clear by themselves"),
                title = stringResource(Res.string.settings_cache_limit),
                value = prefs.maxCacheSizeMb / 256,
                range = 1..16,
                onChange = { value ->
                    viewModel.update { it.copy(maxCacheSizeMb = value * 256) }
                },
                valueLabel = { Formatters.bytes(it * 256L * 1024 * 1024) }
            )
        }
        add {
            SettingsClickRow(
                icon = Icons.Filled.Schedule,
                title = stringResource(Res.string.settings_auto_clear_trash),
                subtitle = tr("Recycle Bin empties itself"),
                pro = proGate.locked(ProFeature.RECYCLE_BIN),
                trailing = { BackupValuePill(trashDaysLabel(prefs.trashAutoClearDays)) },
                onClick = { showTrashDialog = true }
            )
        }
    }
    SettingsGroup(stringResource(Res.string.settings_group_files)) {
        add {
            SettingsSwitchRow(
                icon = GIcons.Upload,
                title = stringResource(Res.string.settings_delete_after_upload),
                subtitle = stringResource(Res.string.settings_delete_after_upload_summary),
                checked = prefs.deleteAfterUpload,
                pro = proGate.locked(ProFeature.CLEANUP),
                onChange = { value ->
                    proOnly(proGate, ProFeature.CLEANUP, value) { viewModel.update { it.copy(deleteAfterUpload = value) } }
                }
            )
        }
    }
}

@Composable
private fun SecuritySection(
    state: SettingsUiState,
    viewModel: SettingsViewModel,
    onBack: () -> Unit,
    onOpenHidden: () -> Unit,
) {
    val encryptionOffMessage = UiText.Resource(Res.string.settings_encryption_stays_off)
    val prefs = state.preferences
    val gochaoLock = org.koin.compose.koinInject<com.drdisagree.teledrive.presentation.applock.GochaoLock>()
    val lockState by gochaoLock.state.collectAsState(initial = com.drdisagree.teledrive.presentation.applock.GochaoLock.State())
    val biometricUnlocker = com.drdisagree.teledrive.presentation.platform.LocalBiometricUnlocker.current
    val lockScope = rememberCoroutineScope()
    var lockFlow by remember { mutableStateOf(GLockFlow.NONE) }
    var pendingBio by remember { mutableStateOf<Boolean?>(null) }
    val lockWord = if (lockState.kind == com.drdisagree.teledrive.presentation.applock.GochaoLock.Kind.PASSWORD) tr("password") else tr("PIN")
    val proGate = LocalProGate.current
    val deviceOwnerGate = LocalDeviceOwnerGate.current
    val keyBackupWorking by viewModel.keyBackupWorking.collectAsStateWithLifecycle()
    val lockPromptTitle = stringResource(Res.string.settings_turn_off_app_lock)
    val lockPromptSubtitle = stringResource(Res.string.settings_confirm_removing_lock)
    var showLockTimeoutDialog by remember { mutableStateOf(false) }
    var showKeyBackupDialog by remember { mutableStateOf(false) }
    var showKeyRestoreDialog by remember { mutableStateOf(false) }
    val keyHint by viewModel.keyHint.collectAsStateWithLifecycle()
    var enablingEncryption by remember { mutableStateOf(false) }
    var pendingBiometric by remember { mutableStateOf(false) }
    var showRecoverySetup by remember { mutableStateOf(false) }
    var showForgotRecovery by remember { mutableStateOf(false) }
    var showEncryptWarning by remember { mutableStateOf(false) }
    var showDecryptVerify by remember { mutableStateOf(false) }
    var showChangeGmail by remember { mutableStateOf(false) }
    var showChangeHiddenPin by remember { mutableStateOf(false) }
    val hiddenVault = org.koin.compose.koinInject<com.drdisagree.teledrive.presentation.hidden.HiddenVaultRepository>()
    val decryptService = org.koin.compose.koinInject<com.drdisagree.teledrive.core.transfer.DecryptOldFilesService>()
    val recoveryBackend = org.koin.compose.koinInject<com.drdisagree.teledrive.presentation.security.HttpRecoveryBackend>()
    // Start from the last known state (warmed on Home / persisted on
    // disk) so the page never flashes "Set up recovery" then flips
    // to Ready + Gmail; the server refresh below updates silently.
    var recoverySetupStatus by remember {
        mutableStateOf(
            recoveryBackend.cachedSetupStatusFor(state.user?.id)
                ?: com.drdisagree.teledrive.core.security.recovery.RecoverySetupStatus(false, null)
        )
    }
    var recoveryStatusTick by remember { mutableStateOf(0) }
    LaunchedEffect(recoveryStatusTick, state.user?.id) {
        runCatching { recoveryBackend.persistedSetupStatus(state.user?.id) }
            .getOrNull()?.let { recoverySetupStatus = it }
        recoverySetupStatus = runCatching { recoveryBackend.setupStatus() }
            .getOrDefault(recoverySetupStatus)
    }
    val decryptProgress by decryptService.progress.collectAsStateWithLifecycle()
    var encryptedOldCount by remember { mutableStateOf(0) }
    var decryptJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    var decryptAuthorized by remember { mutableStateOf(false) }
    LaunchedEffect(decryptProgress) {
        encryptedOldCount = runCatching { decryptService.encryptedCount() }.getOrDefault(0)
    }
    fun startDecryptJob() {
        if (decryptJob?.isActive == true) return
        decryptJob = lockScope.launch {
            runCatching { decryptService.decryptAll() }
            encryptedOldCount = runCatching { decryptService.encryptedCount() }.getOrDefault(0)
        }
    }
    var hiddenEnabled by remember { mutableStateOf(false) }
    var hiddenFingerprint by remember { mutableStateOf(false) }
    val telegramUserId = state.user?.id
    LaunchedEffect(telegramUserId) {
        if (telegramUserId == null) {
            hiddenEnabled = false
            hiddenFingerprint = false
        } else {
            launch { gochaoLock.hiddenHasPin(telegramUserId).collect { hiddenEnabled = it } }
            launch { gochaoLock.hiddenBiometric(telegramUserId).collect { hiddenFingerprint = it } }
        }
    }

    if (showKeyBackupDialog) {
        KeyBackupDialog(
            working = keyBackupWorking,
            onConfirm = { passphrase, hint ->
                showKeyBackupDialog = false
                // The old auto code is retired by the ViewModel only after
                // this passphrase backup is verified saved.
                viewModel.backUpEncryptionKey(passphrase, hint, enablingEncryption)
                enablingEncryption = false
            },
            onDismiss = {
                showKeyBackupDialog = false
                if (enablingEncryption) {
                    enablingEncryption = false
                    viewModel.notify(encryptionOffMessage)
                }
            }
        )
    }
    if (showKeyRestoreDialog) {
        KeyRestoreDialog(
            working = keyBackupWorking,
            hint = keyHint,
            onShowHint = viewModel::loadKeyHint,
            onConfirm = { passphrase ->
                showKeyRestoreDialog = false
                viewModel.restoreEncryptionKey(passphrase)
            },
            onDismiss = { showKeyRestoreDialog = false }
        )
    }

    if (prefs.encryptFiles && !prefs.keyBackupCreated && !prefs.recoveryBackupPending &&
        !recoverySetupStatus.complete
    ) {
        KeyBackupWarning(
            onSetPassphrase = {
                enablingEncryption = false
                showKeyBackupDialog = true
            }
        )
        Spacer(Modifier.height(12.dp))
    }

    if (showLockTimeoutDialog) {
        ChoiceDialog(
            title = stringResource(Res.string.settings_auto_lock),
            options = lockTimeoutOptions.map { it to lockTimeoutLabel(it) },
            selected = prefs.autoLockTimeoutMinutes,
            onSelect = { minutes ->
                showLockTimeoutDialog = false
                viewModel.update { it.copy(autoLockTimeoutMinutes = minutes) }
            },
            onDismiss = { showLockTimeoutDialog = false }
        )
    }


    if (lockFlow != GLockFlow.NONE) {
        com.drdisagree.teledrive.presentation.applock.GFullScreen(onDismiss = { lockFlow = GLockFlow.NONE }) {
            when (lockFlow) {
                GLockFlow.SETUP, GLockFlow.CHANGE_SETUP -> com.drdisagree.teledrive.presentation.applock.GLockSetupFlow(
                    title = if (lockFlow == GLockFlow.SETUP) tr("Set up app lock") else tr("New PIN or password"),
                    offerRecovery = lockFlow == GLockFlow.SETUP,
                    onFinished = {
                        if (lockFlow == GLockFlow.SETUP) viewModel.update { it.copy(appLockEnabled = true) }
                        lockFlow = GLockFlow.NONE
                    },
                    onCancel = { lockFlow = GLockFlow.NONE }
                )
                GLockFlow.VERIFY_OFF, GLockFlow.VERIFY_CHANGE,
                GLockFlow.VERIFY_BIO ->
                com.drdisagree.teledrive.presentation.applock.GochaoLockScreen(
                    title = when (lockFlow) {
                        GLockFlow.VERIFY_OFF -> tr("Turn off app lock")
                        GLockFlow.VERIFY_BIO -> trf("Confirm your %1\$s", lockWord)
                        else -> trf("Change %1\$s", lockWord)
                    },
                    autoBiometric = false,
                    allowForgot = false,
                    allowBiometric = false,
                    onUnlocked = {
                        if (lockFlow == GLockFlow.VERIFY_BIO) {
                            lockScope.launch { gochaoLock.setBiometric(pendingBiometric) }
                            lockFlow = GLockFlow.NONE
                        } else if (lockFlow == GLockFlow.VERIFY_OFF) {
                            lockScope.launch { gochaoLock.clear() }
                            viewModel.update { it.copy(appLockEnabled = false) }
                            lockFlow = GLockFlow.NONE
                        } else lockFlow = GLockFlow.CHANGE_SETUP
                    },
                    onCancel = { lockFlow = GLockFlow.NONE }
                )
                GLockFlow.NONE -> Unit
            }
        }
    }
    if (showRecoverySetup) {
        com.drdisagree.teledrive.presentation.applock.GFullScreen(
            onDismiss = { showRecoverySetup = false }
        ) {
            com.drdisagree.teledrive.presentation.security.RecoverySetupScreen(
                backend = recoveryBackend,
                onBack = { showRecoverySetup = false },
                onComplete = { status ->
                    recoverySetupStatus = status
                    recoveryStatusTick++
                    showRecoverySetup = false
                    viewModel.notify(UiText.Plain(tr("Recovery setup complete.")))
                }
            )
        }
        return
    }
    if (showForgotRecovery) {
        com.drdisagree.teledrive.presentation.applock.GFullScreen(
            onDismiss = { showForgotRecovery = false }
        ) {
            com.drdisagree.teledrive.presentation.security.ForgotRecoveryHost(
                backend = recoveryBackend,
                maskedGmail = recoverySetupStatus.maskedGmail,
                userIdHint = telegramUserId,
                onBack = { showForgotRecovery = false },
                onDone = { showForgotRecovery = false },
                onSetNewPassword = { requestId, newPassword ->
                    runCatching {
                        recoveryBackend.finishRecovery(requestId, newPassword)
                    }.fold(
                        onSuccess = {
                            viewModel.notify(UiText.Plain(tr("Hidden PIN changed. Old sessions are closed.")))
                            null
                        },
                        onFailure = {
                            it.message ?: tr("Recovery could not be finished.")
                        }
                    )
                }
            )
        }
        return
    }
    if (showEncryptWarning) {
        com.drdisagree.teledrive.presentation.applock.GFullScreen(
            onDismiss = { showEncryptWarning = false }
        ) {
            com.drdisagree.teledrive.presentation.security.EncryptWarningScreen(
                setupComplete = recoverySetupStatus.complete,
                onBack = { showEncryptWarning = false },
                onCancel = { showEncryptWarning = false },
                onTurnOnEncryption = {
                    showEncryptWarning = false
                    if (recoverySetupStatus.complete) {
                        viewModel.enableEncryption()
                    } else {
                        showRecoverySetup = true
                    }
                }
            )
        }
        return
    }

    if (showDecryptVerify) {
        com.drdisagree.teledrive.presentation.applock.GFullScreen(
            onDismiss = { showDecryptVerify = false }
        ) {
            com.drdisagree.teledrive.presentation.security.DecryptVerificationHost(
                backend = recoveryBackend,
                maskedGmail = recoverySetupStatus.maskedGmail,
                onBack = { showDecryptVerify = false },
                onReadyToDecrypt = { requestId ->
                    lockScope.launch {
                        runCatching { recoveryBackend.finishDecryptVerification(requestId) }
                            .onSuccess {
                                decryptAuthorized = true
                                showDecryptVerify = false
                                startDecryptJob()
                            }
                            .onFailure {
                                showDecryptVerify = false
                                viewModel.notify(UiText.Plain(it.message ?: tr("Decrypt could not start.")))
                            }
                    }
                }
            )
        }
        return
    }
    if (showChangeGmail) {
        com.drdisagree.teledrive.presentation.applock.GFullScreen(
            onDismiss = { showChangeGmail = false }
        ) {
            com.drdisagree.teledrive.presentation.security.ChangeRecoveryGmailHost(
                backend = recoveryBackend,
                maskedGmail = recoverySetupStatus.maskedGmail,
                appLoggedIn = telegramUserId != null,
                hiddenSetup = hiddenEnabled,
                appLockSetup = lockState.hasCredential,
                onVerifyLocalProof = { kind, secret ->
                    when (kind) {
                        com.drdisagree.teledrive.core.security.recovery.LocalProofKind.HIDDEN ->
                            telegramUserId?.let {
                                gochaoLock.verifyHiddenPin(it, secret) ==
                                    com.drdisagree.teledrive.presentation.applock.GochaoLock.Check.Ok
                            } ?: false
                        com.drdisagree.teledrive.core.security.recovery.LocalProofKind.APP_LOCK ->
                            gochaoLock.verify(secret) ==
                                com.drdisagree.teledrive.presentation.applock.GochaoLock.Check.Ok
                        com.drdisagree.teledrive.core.security.recovery.LocalProofKind.NONE -> true
                    }
                },
                onBack = { showChangeGmail = false },
                onReadyToApply = { requestId ->
                    lockScope.launch {
                        runCatching { recoveryBackend.finishChangeRecoveryGmail(requestId) }
                            .onSuccess { status ->
                                recoverySetupStatus = status
                                recoveryStatusTick++
                                viewModel.notify(UiText.Plain(tr("Recovery Gmail changed.")))
                            }
                            .onFailure {
                                viewModel.notify(UiText.Plain(it.message ?: tr("Gmail could not be changed.")))
                            }
                        showChangeGmail = false
                    }
                }
            )
        }
        return
    }

    if (showChangeHiddenPin && telegramUserId != null) {
        ChangeHiddenPinFlow(
            userId = telegramUserId,
            vault = hiddenVault,
            onFinished = { message ->
                showChangeHiddenPin = false
                message?.let { viewModel.notify(UiText.Plain(it)) }
            },
        )
        return
    }

    val capabilities = LocalPlatformCapabilities.current
    com.drdisagree.teledrive.presentation.security.SecurityScreen(
        state = com.drdisagree.teledrive.presentation.security.SecurityUiState(
            appLockEnabled = prefs.appLockEnabled,
            blockScreenshots = prefs.blockScreenCapture || prefs.appLockEnabled,
            hiddenEnabled = hiddenEnabled,
            hiddenFingerprintEnabled = hiddenFingerprint,
            encryptEnabled = prefs.encryptFiles,
            encryptThumbnails = prefs.encryptThumbnails,
            encryptedOldFileCount = encryptedOldCount,
            decryptProgress = decryptProgress,
            setupStatus = recoverySetupStatus,
            availability = recoveryBackend.availability,
            appLockOptionsVisible = capabilities.supportsAppLock && prefs.appLockEnabled,
            appLockHasCredential = lockState.hasCredential,
            appLockBiometricAvailable = biometricUnlocker.available(),
            appLockBiometricEnabled = lockState.biometric,
            appLockWord = lockWord,
            autoLockTitle = if (capabilities.supportsAppLock && prefs.appLockEnabled) {
                stringResource(Res.string.settings_auto_lock)
            } else null,
            autoLockLabel = if (capabilities.supportsAppLock && prefs.appLockEnabled) {
                lockTimeoutLabel(prefs.autoLockTimeoutMinutes)
            } else null,
            passphraseTitle = if (prefs.encryptFiles) {
                if (prefs.keyBackupCreated) {
                    stringResource(Res.string.settings_change_passphrase)
                } else {
                    stringResource(Res.string.settings_set_passphrase)
                }
            } else null,
            passphraseSummary = if (prefs.encryptFiles) {
                if (prefs.keyBackupCreated) {
                    stringResource(Res.string.settings_key_backup_stored)
                } else {
                    stringResource(Res.string.settings_required_before_encrypt)
                }
            } else null,
        ),
        onBack = onBack,
        onAppLockChange = { value ->
            if (value && proGate.locked(ProFeature.APP_LOCK)) {
                proGate.openPro()
            } else if (value) {
                lockFlow = GLockFlow.SETUP
            } else if (lockState.hasCredential) {
                lockFlow = GLockFlow.VERIFY_OFF
            } else {
                deviceOwnerGate.require(
                    title = lockPromptTitle,
                    subtitle = lockPromptSubtitle,
                    onDenied = { error -> error?.let { viewModel.notify(UiText.Plain(it)) } }
                ) {
                    viewModel.update { it.copy(appLockEnabled = false) }
                }
            }
        },
        onBlockScreenshotsChange = { value ->
            if (!prefs.appLockEnabled) {
                viewModel.update { it.copy(blockScreenCapture = value) }
            }
        },
        onSetupRecovery = {
            // Recovery setup only serves Hidden + Encrypt: when both are
            // Pro-locked for a Free user and setup is not done yet, send
            // them to Pro instead. Existing setup/recovery stays usable.
            if (recoverySetupStatus.complete != true &&
                proGate.locked(ProFeature.VAULT) && proGate.locked(ProFeature.ENCRYPT_ALL)
            ) proGate.openPro() else showRecoverySetup = true
        },
        onOpenHidden = {
            // New Hidden setup is Pro; an existing PIN/vault always opens.
            if (!hiddenEnabled && proGate.locked(ProFeature.VAULT)) proGate.openPro()
            else onOpenHidden()
        },
        onHiddenFingerprintChange = {
            // Secure bind/unbind lives inside Hidden files (CryptoObject);
            // never flip the switch here without that proof.
            if (!hiddenEnabled && proGate.locked(ProFeature.VAULT)) proGate.openPro()
            else onOpenHidden()
        },
        onForgotHiddenPassword = { showForgotRecovery = true },
        onEncryptChangeRequest = { wanted ->
            if (!wanted) {
                viewModel.disableEncryption()
            } else if (proGate.locked(ProFeature.ENCRYPT_ALL)) {
                proGate.openPro()
            } else {
                showEncryptWarning = true
            }
        },
        onEncryptThumbnailsChange = { value ->
            viewModel.update { it.copy(encryptThumbnails = value) }
        },
        onChangeRecoveryGmail = { showChangeGmail = true },
        onDecryptOldFiles = { showDecryptVerify = true },
        onCancelDecrypt = { decryptJob?.cancel() },
        onRetryDecrypt = {
            if (decryptAuthorized) startDecryptJob() else showDecryptVerify = true
        },
        onSetAppLockPin = { lockFlow = GLockFlow.SETUP },
        onChangeAppLockPin = { lockFlow = GLockFlow.VERIFY_CHANGE },
        onAppLockFingerprintChange = { value ->
            // Changing biometric unlock needs the PIN itself.
            pendingBiometric = value
            lockFlow = GLockFlow.VERIFY_BIO
        },
        onChangeHiddenPin = {
            // Timer running: straight to the timer, never a PIN
            // screen the user cannot pass. Otherwise verify the
            // current Hidden PIN, then set the new one.
            if (recoveryBackend.cachedPendingRecovery(telegramUserId).let {
                    it is com.drdisagree.teledrive.core.security.recovery.PendingRecovery.Waiting ||
                        it is com.drdisagree.teledrive.core.security.recovery.PendingRecovery.WaitingElsewhere
                }
            ) {
                showForgotRecovery = true
            } else if (telegramUserId != null) {
                showChangeHiddenPin = true
            } else {
                onOpenHidden()
            }
        },
        onAutoLockClick = { showLockTimeoutDialog = true },
        onPassphraseClick = {
            enablingEncryption = false
            showKeyBackupDialog = true
        },
    )
}

/**
 * Change Hidden PIN from Security (mockup 2026-12-19): verify the
 * current PIN with the existing unlock mechanism, then set the new
 * one with the existing rewrap. The vault session opened by the
 * verify is always locked again on the way out, changed or not.
 */
@Composable
private fun ChangeHiddenPinFlow(
    userId: Long,
    vault: com.drdisagree.teledrive.presentation.hidden.HiddenVaultRepository,
    onFinished: (String?) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var step by remember { mutableStateOf(0) } // 0 current, 1 new, 2 again
    var firstPin by remember { mutableStateOf<String?>(null) }
    var entry by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    fun close(message: String?) {
        vault.lock()
        onFinished(message)
    }
    com.drdisagree.teledrive.presentation.applock.GFullScreen(
        onDismiss = { if (!busy) close(null) }
    ) {
        com.drdisagree.teledrive.presentation.applock.GLockContent(
            title = when (step) {
                0 -> tr("Enter your current Hidden PIN")
                1 -> tr("New 6-digit Hidden PIN")
                else -> tr("Enter it again")
            },
            kind = com.drdisagree.teledrive.presentation.applock.GochaoLock.Kind.PIN,
            pinLength = 6,
            entry = entry,
            error = error,
            enabled = !busy,
            showBiometric = false,
            subtitle = if (step == 0) tr("To confirm it's you")
            else tr("Only for Hidden files"),
            folderHeader = true,
            onCancel = { if (!busy) close(null) },
            onEntry = { value ->
                entry = value
                error = null
                if (value.length == 6 && !busy) {
                    entry = ""
                    when (step) {
                        0 -> {
                            busy = true
                            scope.launch {
                                when (val check = vault.unlockWithPin(userId, value)) {
                                    com.drdisagree.teledrive.presentation.applock.GochaoLock.Check.Ok -> {
                                        step = 1
                                    }
                                    is com.drdisagree.teledrive.presentation.applock.GochaoLock.Check.Wrong ->
                                        error = trf("Wrong PIN · %1\$s tries left", check.attemptsLeft)
                                    is com.drdisagree.teledrive.presentation.applock.GochaoLock.Check.LockedOut ->
                                        error = tr("Too many wrong tries. Wait and try again.")
                                }
                                busy = false
                            }
                        }
                        1 -> {
                            firstPin = value
                            step = 2
                        }
                        else -> {
                            if (value == firstPin) {
                                busy = true
                                scope.launch {
                                    val result = vault.changePin(userId, value)
                                    busy = false
                                    close(
                                        result.fold(
                                            onSuccess = { tr("Hidden PIN changed.") },
                                            onFailure = { it.message },
                                        )
                                    )
                                }
                            } else {
                                error = tr("PINs don't match. Start again.")
                                firstPin = null
                                step = 1
                            }
                        }
                    }
                }
            },
        )
    }
}

@Composable
private fun KeyBackupWarning(onSetPassphrase: () -> Unit) {
    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.errorContainer,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            GRoundIcon(
                Icons.Filled.Warning, size = 42.dp, iconSize = 22.dp,
                tint = MaterialTheme.colorScheme.onErrorContainer
            )
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(Res.string.settings_no_recovery_passphrase),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onErrorContainer
                )
                Text(
                    text = stringResource(Res.string.settings_uploads_stay_unencrypted_set),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer
                )
            }
            Spacer(Modifier.width(12.dp))
            TextButton(onClick = onSetPassphrase) {
                Text(
                    text = stringResource(Res.string.settings_set),
                    color = MaterialTheme.colorScheme.onErrorContainer
                )
            }
        }
    }
}

@Composable
private fun AppearanceSection(state: SettingsUiState, viewModel: SettingsViewModel) {
    val prefs = state.preferences
    val proGate = LocalProGate.current
    val capabilities = LocalPlatformCapabilities.current
    var showLanguageDialog by remember { mutableStateOf(false) }
    val proStatus by org.koin.compose.koinInject<com.drdisagree.teledrive.presentation.pro.ProRepository>().status.collectAsState()
    // Only the Megh default theme (light/dark); no theme colours.

    if (showLanguageDialog) {
        ChoiceDialog(
            title = stringResource(Res.string.settings_language),
            options = AppLanguage.entries.zip(stringArrayResource(Res.array.language_labels)).filter { (lang, _) -> lang == AppLanguage.ENGLISH || (lang == AppLanguage.BANGLA && proStatus.appLangBn) || (lang == AppLanguage.HINDI && proStatus.appLangHi) },
            selected = prefs.language,
            onSelect = { choice ->
                showLanguageDialog = false
                viewModel.update { it.copy(language = choice) }
            },
            onDismiss = { showLanguageDialog = false }
        )
    }


    SettingsGroup(stringResource(Res.string.gtheme_mode)) {
        add {
            ThemeModeCards(
                selected = prefs.theme,
                onSelect = { choice -> viewModel.update { it.copy(theme = choice) } }
            )
        }
        if (proStatus.appLangBn || proStatus.appLangHi) add {
            SettingsClickRow(
                icon = Icons.Filled.Translate,
                title = stringResource(Res.string.settings_language),
                subtitle = when (prefs.language) {
                    AppLanguage.BANGLA -> stringResource(Res.string.language_bangla)
                    AppLanguage.ENGLISH -> stringResource(Res.string.language_english)
                    AppLanguage.HINDI -> stringResource(Res.string.language_hindi)
                },
                onClick = { showLanguageDialog = true }
            )
        }
    }
}

@Composable
private fun PlaybackSection(
    state: SettingsUiState,
    viewModel: SettingsViewModel,
    // True only inside Advanced: coloured icon circles. No group title
    // in either place (Advanced inner headings removed, item 2).
    premium: Boolean = false
) {
    val prefs = state.preferences
    val proGate = LocalProGate.current
    val playbackContent: com.drdisagree.teledrive.presentation.components.GroupedListScope.() -> Unit = {
        add {
            SettingsSwitchRow(
                icon = if (premium) Icons.Filled.PlayArrow else GIcons.Play,
                moreIcon = premium,
                checkThumb = premium,
                title = stringResource(Res.string.settings_stream_downloading),
                subtitle = stringResource(Res.string.settings_play_videos_load_instead),
                checked = prefs.streamBeforeDownload,
                onChange = { value ->
                    viewModel.update { it.copy(streamBeforeDownload = value) }
                }
            )
        }
        add {
            SettingsSwitchRow(
                icon = if (premium) Icons.Filled.Headphones else GIcons.Music,
                moreIcon = premium,
                checkThumb = premium,
                subtitle = if (premium) tr("Keep songs playing with the screen off") else null,
                title = stringResource(Res.string.settings_background_playback),
                checked = prefs.backgroundPlayback,
                pro = proGate.locked(ProFeature.MUSIC),
                onChange = { value ->
                    proOnly(proGate, ProFeature.MUSIC, value) { viewModel.update { it.copy(backgroundPlayback = value) } }
                }
            )
        }
        add {
            SettingsSwitchRow(
                icon = if (premium) Icons.Filled.SkipNext else GIcons.Next,
                moreIcon = premium,
                checkThumb = premium,
                title = stringResource(Res.string.settings_auto_play_next),
                subtitle = stringResource(Res.string.settings_auto_play_next_summary),
                checked = prefs.autoPlayNext,
                pro = proGate.locked(ProFeature.MUSIC),
                onChange = { value ->
                    proOnly(proGate, ProFeature.MUSIC, value) { viewModel.update { it.copy(autoPlayNext = value) } }
                }
            )
        }
    }
    SettingsGroup(playbackContent)
}

@Composable
private fun AdvancedSection(
    state: SettingsUiState,
    viewModel: SettingsViewModel,
    onOpenProxy: () -> Unit
) {
    val prefs = state.preferences
    val proGate = LocalProGate.current
    Spacer(Modifier.height(14.dp))
    SettingsGroup {
        add {
            SettingsSwitchRow(
                icon = Icons.Filled.Wifi,
                moreIcon = true,
                checkThumb = true,
                title = stringResource(Res.string.settings_transfers_wi_fi_only),
                subtitle = stringResource(Res.string.settings_transfers_wi_fi_only_summary),
                checked = !prefs.allowMeteredTransfers,
                onChange = { value ->
                    viewModel.update { it.copy(allowMeteredTransfers = !value) }
                }
            )
        }
    }
    // Same 14dp gap between every Advanced group now that the PLAYBACK
    // heading is gone — balanced, not cramped (item 2).
    Spacer(Modifier.height(14.dp))
    PlaybackSection(state, viewModel, premium = true)
    Spacer(Modifier.height(14.dp))
    SettingsGroup {
        add(visible = proGate.locked(ProFeature.PARALLEL_TRANSFERS)) {
            SettingsClickRow(
                icon = Icons.Filled.Layers,
                moreIcon = true,
                title = stringResource(Res.string.settings_parallel_transfers),
                subtitle = stringResource(Res.string.gpro_fast_locked),
                pro = true,
                onClick = proGate.openPro
            )
        }
        add(visible = !proGate.locked(ProFeature.PARALLEL_TRANSFERS)) {
            SettingsSliderRow(
                icon = Icons.Filled.Layers,
                premium = true,
                title = stringResource(Res.string.settings_parallel_transfers),
                subtitle = stringResource(Res.string.settings_parallel_transfers_subtitle),
                value = prefs.transferConcurrency,
                range = 1..6,
                onChange = { value ->
                    viewModel.update { it.copy(transferConcurrency = value) }
                }
            )
        }
        add {
            SettingsSliderRow(
                icon = Icons.Filled.Replay,
                premium = true,
                title = stringResource(Res.string.settings_retry_attempts),
                subtitle = stringResource(Res.string.settings_retry_attempts_subtitle),
                value = prefs.transferRetryCount,
                range = 0..10,
                onChange = { value ->
                    viewModel.update { it.copy(transferRetryCount = value) }
                }
            )
        }
    }
    val downloadLocationConfigurable = LocalDownloadLocationConfigurable.current
    val downloadFolderPicker = LocalFolderPicker.current
    Spacer(Modifier.height(14.dp))
    SettingsGroup {
        add(visible = downloadLocationConfigurable) {
            SettingsClickRow(
                icon = Icons.Filled.Folder,
                moreIcon = true,
                title = stringResource(Res.string.settings_download_location),
                subtitle = prefs.downloadDirectory
                    ?: stringResource(Res.string.settings_download_location_default),
                onClick = {
                    downloadFolderPicker.pick { result ->
                        if (result is PickResult.Picked) {
                            viewModel.update { it.copy(downloadDirectory = result.path) }
                        }
                    }
                }
            )
        }
        // Existing setting, moved here from Storage cleanup (which is
        // gone from More): same preference, same wording.
        add {
            SettingsSwitchRow(
                icon = Icons.Filled.FolderOpen,
                moreIcon = true,
                checkThumb = true,
                title = stringResource(Res.string.settings_keep_folder_structure),
                subtitle = stringResource(Res.string.settings_keep_folder_structure_summary),
                checked = prefs.keepFolderStructure,
                onChange = { value ->
                    viewModel.update { it.copy(keepFolderStructure = value) }
                }
            )
        }
        add(visible = downloadLocationConfigurable && prefs.downloadDirectory != null) {
            SettingsClickRow(
                title = stringResource(Res.string.settings_download_location_reset),
                subtitle = stringResource(Res.string.settings_download_location_default),
                onClick = { viewModel.update { it.copy(downloadDirectory = null) } }
            )
        }
    }
    // No notification on/off switches here: notification permission is
    // asked once, together with the other permissions, at onboarding.
}

private val intervalOptions = listOf(1, 2, 4, 6, 12, 24, 48)

@Composable
private fun intervalLabel(hours: Int): String =
    labelFor(Res.array.backup_interval_labels, intervalOptions, hours) { trf("%1\$s h", it) }

private val sizeLimitOptions = listOf(0, 100, 500, 1000, 2000, 4000)

@Composable
private fun sizeLimitLabel(mb: Int): String =
    labelFor(Res.array.backup_size_limit_labels, sizeLimitOptions, mb) { trf("%1\$s MB", it) }

private val lockTimeoutOptions = listOf(0, 1, 5, 10, 15, 30)

private enum class GLockFlow { NONE, SETUP, VERIFY_OFF, VERIFY_CHANGE, CHANGE_SETUP, VERIFY_BIO }

@Composable
private fun lockTimeoutLabel(minutes: Int): String =
    labelFor(Res.array.lock_timeout_labels, lockTimeoutOptions, minutes) { trf("%1\$s min", it) }

// Retention caps at 30 days (Pro days left, Free freeTrashDays,
// subscription off 30), so 90/365 choices must not be offered.
private val trashDayOptions = listOf(0, 1, 7, 30)

@Composable
private fun trashDaysLabel(days: Int): String =
    labelFor(Res.array.trash_clear_labels, trashDayOptions, days) { trf("%1\$s d", it) }

/**
 * Labels live in arrays.xml so translations can reword them; a value outside the set shows as a
 * number.
 */
@Composable
private fun labelFor(
    arrayId: StringArrayResource,
    values: List<Int>,
    value: Int,
    fallback: (Int) -> String
): String {
    val labels = stringArrayResource(arrayId)
    val index = values.indexOf(value)
    return labels.getOrNull(index) ?: fallback(value)
}

@Composable
private fun ChannelCriteria() {
    Text(
        text = stringResource(Res.string.settings_shown_channels_private_owned),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

/** Turning a Pro switch on needs Pro; turning it off is always allowed. */
private inline fun proOnly(gate: ProGate, feature: ProFeature, value: Boolean, action: () -> Unit) {
    if (!value || !gate.locked(feature)) action() else gate.openPro()
}


/** Light / Dark / System as three tappable preview cards. */
@Composable
private fun ThemeModeCards(selected: AppTheme, onSelect: (AppTheme) -> Unit) {
    androidx.compose.foundation.layout.Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(10.dp)
    ) {
        listOf(
            AppTheme.LIGHT to Res.string.gtheme_light,
            AppTheme.DARK to Res.string.gtheme_dark,
            AppTheme.SYSTEM to Res.string.gtheme_system
        ).forEach { (mode, label) ->
            val isSelected = mode == selected
            val accent = if (com.drdisagree.teledrive.presentation.gochao.G.isMono) com.drdisagree.teledrive.presentation.gochao.G.text else MaterialTheme.colorScheme.primary
            androidx.compose.foundation.layout.Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(MaterialTheme.shapes.large)
                    .border(
                        width = if (isSelected) 2.5.dp else 1.dp,
                        color = if (isSelected) com.drdisagree.teledrive.presentation.gochao.G.text else MaterialTheme.colorScheme.outline,
                        shape = MaterialTheme.shapes.large
                    )
                    .gClickable(role = androidx.compose.ui.semantics.Role.RadioButton) { onSelect(mode) }
                    .padding(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                val (bg, card) = when (mode) {
                    AppTheme.LIGHT -> androidx.compose.ui.graphics.Color(0xFFF5F7FB) to androidx.compose.ui.graphics.Color.White
                    AppTheme.DARK -> androidx.compose.ui.graphics.Color(0xFF0A0D16) to androidx.compose.ui.graphics.Color(0xFF1A2032)
                    AppTheme.SYSTEM -> androidx.compose.ui.graphics.Color(0xFF9AA3B5) to androidx.compose.ui.graphics.Color(0xFFE3E7EF)
                }
                androidx.compose.foundation.layout.Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .clip(MaterialTheme.shapes.medium)
                        .background(bg)
                        .padding(8.dp)
                ) {
                    androidx.compose.foundation.layout.Box(
                        Modifier
                            .fillMaxWidth()
                            .height(14.dp)
                            .clip(MaterialTheme.shapes.small)
                            .background(card)
                    )
                    androidx.compose.foundation.layout.Box(
                        Modifier
                            .align(Alignment.BottomStart)
                            .size(width = 28.dp, height = 8.dp)
                            .clip(MaterialTheme.shapes.small)
                            .background(accent)
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    stringResource(label),
                    style = MaterialTheme.typography.labelLarge,
                    color = com.drdisagree.teledrive.presentation.gochao.G.text, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                )
            }
        }
    }
}
