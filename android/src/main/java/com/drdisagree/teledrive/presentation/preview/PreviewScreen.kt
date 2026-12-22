package com.drdisagree.teledrive.presentation.preview

import com.drdisagree.teledrive.presentation.common.trf

import com.drdisagree.teledrive.presentation.common.tr

import com.drdisagree.teledrive.presentation.pro.LocalProGate
import com.drdisagree.teledrive.presentation.components.glassAwareTopAppBarColors
import com.drdisagree.teledrive.presentation.pro.ProFeature
import com.drdisagree.teledrive.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.map
import com.drdisagree.teledrive.presentation.components.glass.rememberGlassBackdrop
import com.drdisagree.teledrive.presentation.components.glass.glassSource
import com.drdisagree.teledrive.presentation.components.glass.LocalLiquidGlass
import com.drdisagree.teledrive.presentation.components.glass.LocalGlassMenuBackdrop
import com.drdisagree.teledrive.presentation.components.glass.LocalGlassBackdrop
import com.drdisagree.teledrive.presentation.components.glass.GlassToolbarTitle
import com.drdisagree.teledrive.presentation.components.glass.GlassToolbarItem
import com.drdisagree.teledrive.presentation.components.glass.GlassDropdownMenu
import androidx.compose.ui.graphics.Color
import androidx.compose.runtime.CompositionLocalProvider
import android.annotation.SuppressLint
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.net.Uri
import android.view.KeyEvent
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.OfflinePin
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.core.net.toUri
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import com.drdisagree.teledrive.core.files.MimeTypes
import com.drdisagree.teledrive.core.media.PipController
import com.drdisagree.teledrive.core.media.StreamingService
import com.drdisagree.teledrive.core.media.TelegramDataSourceFactory
import com.drdisagree.teledrive.domain.model.DriveFile
import com.drdisagree.teledrive.domain.model.FileCategory
import com.drdisagree.teledrive.domain.model.LinkMetadata
import com.drdisagree.teledrive.presentation.common.CollectSnackbarMessages
import com.drdisagree.teledrive.presentation.common.Formatters
import com.drdisagree.teledrive.presentation.common.LinkedText
import com.drdisagree.teledrive.presentation.common.MarkdownText
import com.drdisagree.teledrive.presentation.common.add
import com.drdisagree.teledrive.presentation.common.normalizeUrl
import com.drdisagree.teledrive.presentation.common.scaledBy
import com.drdisagree.teledrive.presentation.common.soleUrlOf
import com.drdisagree.teledrive.presentation.components.ConfirmDialog
import com.drdisagree.teledrive.presentation.components.EmptyState
import com.drdisagree.teledrive.presentation.components.ErrorState
import com.drdisagree.teledrive.presentation.components.FileInfoSheet
import com.drdisagree.teledrive.presentation.components.FocusRingHost
import com.drdisagree.teledrive.presentation.components.LoadingState
import com.drdisagree.teledrive.presentation.components.RenameDialog
import com.drdisagree.teledrive.presentation.components.iconFor
import com.drdisagree.teledrive.presentation.platform.rememberIsTv
import com.drdisagree.teledrive.resources.Res
import com.drdisagree.teledrive.resources.common_actions
import com.drdisagree.teledrive.resources.common_back
import com.drdisagree.teledrive.resources.common_collapse
import com.drdisagree.teledrive.resources.common_download
import com.drdisagree.teledrive.resources.common_expand
import com.drdisagree.teledrive.resources.common_free_space
import com.drdisagree.teledrive.resources.common_make_available_offline
import com.drdisagree.teledrive.resources.common_move_trash
import com.drdisagree.teledrive.resources.common_remove_from_offline
import com.drdisagree.teledrive.resources.common_rename
import com.drdisagree.teledrive.resources.common_rename_file
import com.drdisagree.teledrive.resources.common_upload
import com.drdisagree.teledrive.resources.file_count
import com.drdisagree.teledrive.resources.files_hide
import com.drdisagree.teledrive.resources.files_unhide
import com.drdisagree.teledrive.resources.folder_count
import com.drdisagree.teledrive.resources.item_count
import com.drdisagree.teledrive.resources.message_available_offline
import com.drdisagree.teledrive.resources.message_removed_from_offline
import com.drdisagree.teledrive.resources.note_edit_action
import com.drdisagree.teledrive.resources.preview_add_favorites
import com.drdisagree.teledrive.resources.preview_archive
import com.drdisagree.teledrive.resources.preview_archive_format_title
import com.drdisagree.teledrive.resources.preview_archive_packed_summary
import com.drdisagree.teledrive.resources.preview_archive_packed_summary_saved
import com.drdisagree.teledrive.resources.preview_chevron
import com.drdisagree.teledrive.resources.preview_confirm_trash_file_message
import com.drdisagree.teledrive.resources.preview_download_view
import com.drdisagree.teledrive.resources.preview_extraction_supported_yet_download
import com.drdisagree.teledrive.resources.preview_file_info
import com.drdisagree.teledrive.resources.preview_move_to_trash
import com.drdisagree.teledrive.resources.preview_no_player_app
import com.drdisagree.teledrive.resources.preview_no_preview
import com.drdisagree.teledrive.resources.preview_play_in_another_app
import com.drdisagree.teledrive.resources.preview_preparing
import com.drdisagree.teledrive.resources.preview_progress_bytes
import com.drdisagree.teledrive.resources.preview_remove_favorites
import com.drdisagree.teledrive.resources.preview_requires_download
import com.drdisagree.teledrive.resources.preview_share_chooser_title
import com.drdisagree.teledrive.resources.preview_share_copy
import com.drdisagree.teledrive.resources.preview_stream_failed
import com.drdisagree.teledrive.resources.preview_truncated_download_view
import com.drdisagree.teledrive.resources.preview_unarchive
import java.io.File
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel

@SuppressLint("UnusedMaterial3ScaffoldPaddingParameter")
@androidx.annotation.OptIn(UnstableApi::class)
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PreviewScreen(
    onBack: () -> Unit,
    onEditNote: (String, String) -> Unit,
    viewModel: PreviewViewModel = koinViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val infoTarget by viewModel.infoTarget.collectAsStateWithLifecycle()
    val backgroundPlayback by viewModel.backgroundPlayback.collectAsStateWithLifecycle()
    val proGate = LocalProGate.current
    val settingsRepository = koinInject<SettingsRepository>()
    val autoPlayNextFlow = remember(settingsRepository) {
        settingsRepository.preferences.map { it.autoPlayNext }
    }
    val autoPlayNext by autoPlayNextFlow.collectAsStateWithLifecycle(false)
    val preferredAudioLanguage by viewModel.preferredAudioLanguage.collectAsStateWithLifecycle()
    val preferredSubtitleLanguage by
    viewModel.preferredSubtitleLanguage.collectAsStateWithLifecycle()
    val storedTextScale by viewModel.textScale.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val playScope = rememberCoroutineScope()
    val noPlayerMessage = stringResource(Res.string.preview_no_player_app)
    val streamFailedMessage = stringResource(Res.string.preview_stream_failed)
    val shareChooserTitle = stringResource(Res.string.preview_share_chooser_title)
    val dataSourceFactory = koinInject<TelegramDataSourceFactory>()

    var renameTarget by remember { mutableStateOf<DriveFile?>(null) }
    var deleteTarget by remember { mutableStateOf<DriveFile?>(null) }
    var showOverflow by remember { mutableStateOf(false) }
    // Cloud photo viewer state: same chrome and panel as Phone Gallery.
    var viewerMessage by remember { mutableStateOf<String?>(null) }
    var viewerMore by remember { mutableStateOf(false) }
    var viewerDownloadOff by remember { mutableStateOf(false) } // Download ON by default; user turns Download off in the viewer menu
    var viewerLinkBusy by remember { mutableStateOf(false) }
    var viewerLinkCopyTick by remember { mutableStateOf(0) }
    // Recycle Bin viewer: permanent-delete warning + busy guard so a
    // double tap can never restore/delete twice.
    var confirmPermanentDelete by remember { mutableStateOf(false) }
    var trashActionBusy by remember { mutableStateOf(false) }
    val shareLinks = koinInject<com.drdisagree.teledrive.presentation.pro.ShareLinks>()
    val textCopier = com.drdisagree.teledrive.presentation.platform.LocalTextCopier.current
    val textSharer = com.drdisagree.teledrive.presentation.platform.LocalTextSharer.current

    val deleteConsentLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) viewModel.retryLocalCopyRemoval()
    }

    CollectSnackbarMessages(viewModel.messages, snackbarHostState)
    LaunchedEffect(Unit) {
        viewModel.deleteConsentRequests.collect { request ->
            deleteConsentLauncher.launch(IntentSenderRequest.Builder(request).build())
        }
    }
    LaunchedEffect(state.closed) {
        if (state.closed) onBack()
    }

    if (!state.ready) {
        LoadingState()
        return
    }
    if (state.files.isEmpty()) {
        onBack()
        return
    }

    val pagerState = rememberPagerState(
        initialPage = state.initialIndex.coerceAtMost(state.files.lastIndex),
        pageCount = { state.files.size }
    )
    val pagedFile = state.files[pagerState.currentPage.coerceAtMost(state.files.lastIndex)]
    // The pager holds a snapshot, so the open row is read live and edits made elsewhere show at
    // once.
    val liveFile by remember(pagedFile.id) { viewModel.observeFile(pagedFile.id) }
        .collectAsStateWithLifecycle(initialValue = pagedFile)
    val currentFile = liveFile ?: pagedFile

    val isPhoto = currentFile.category == FileCategory.IMAGE || currentFile.category == FileCategory.VIDEO
    val isImage = currentFile.category == FileCategory.IMAGE
    val currentMime = MimeTypes.effective(currentFile.mimeType, currentFile.name)
    val isAudio = currentFile.category == FileCategory.AUDIO || MimeTypes.isAudio(currentMime)
    val isPdf = MimeTypes.isPdf(currentMime)
    // Song player / document & PDF viewer / app file get the approved
    // 3-item ⋮ menu (Copy share link, Share file, Favorite; no Download).
    val shareMenuType = isAudio || currentFile.category == FileCategory.DOCUMENT ||
        MimeTypes.isApk(currentMime, currentFile.name)
    var pdfPages by remember(currentFile.id) { mutableStateOf<Int?>(null) }
    var chromeVisible by remember { mutableStateOf(true) }
    LaunchedEffect(currentFile.id) {
        viewerMessage = null
        viewerMore = false
        viewerLinkBusy = false
        viewerLinkCopyTick = 0
        confirmPermanentDelete = false
        trashActionBusy = false
        chromeVisible = true
    }
    // Opened from the Recycle Bin: view only. Bottom = Restore only,
    // permanent delete = top menu only (with warning). No Copy link,
    // Share, Favorite, Delete or More anywhere in this state.
    val inTrash = currentFile.isTrashed
    val immersive = currentFile.category == FileCategory.IMAGE ||
            currentFile.category == FileCategory.VIDEO
    val playerSession = remember { PlayerSession() }
    val inPipMode by koinInject<PipController>().inPipMode.collectAsStateWithLifecycle()
    val chromeShown = (chromeVisible || !immersive) && !inPipMode
    LaunchedEffect(isPhoto) {
        if (isPhoto) chromeVisible = true
    }

    val view = LocalView.current
    val activity = LocalActivity.current

    LaunchedEffect(chromeShown, activity) {
        val window = activity?.window ?: return@LaunchedEffect
        val controller = WindowInsetsControllerCompat(window, view)
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        if (chromeShown) controller.show(WindowInsetsCompat.Type.systemBars())
        else controller.hide(WindowInsetsCompat.Type.systemBars())
    }

    DisposableEffect(activity) {
        onDispose {
            val window = activity?.window ?: return@onDispose
            WindowInsetsControllerCompat(window, view)
                .show(WindowInsetsCompat.Type.systemBars())
            if (activity?.requestedOrientation != ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED) {
                activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            }
            if (window.attributes.screenBrightness >= 0f) {
                window.attributes = window.attributes.apply {
                    screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                }
            }
        }
    }

    val tv = rememberIsTv()
    val stageFocus = remember { FocusRequester() }
    val backFocus = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val pageScope = rememberCoroutineScope()
    // Music queue = the audio files of whatever list opened this preview
    // (cloud folder, favorites, offline, recycle, hidden, search, gallery):
    // next/previous jump to the neighbouring song in that list, wrapping at
    // the ends, and never seek inside the current song.
    fun isAudioFile(index: Int): Boolean {
        val candidate = state.files[index]
        return candidate.category == FileCategory.AUDIO ||
            MimeTypes.isAudio(MimeTypes.effective(candidate.mimeType, candidate.name))
    }
    // The player holds the cloud queue itself (like phone songs), so
    // Next/auto-next survive Back. Encrypted and parted (>2 GB)
    // songs cannot stream from a plain queue source and stay on the
    // old pager-callback path.
    val cloudAudioQueue = remember(state.files) {
        state.files.mapIndexedNotNull { index, candidate ->
            if (!isAudioFile(index) || candidate.isEncrypted) {
                null
            } else if (candidate.localPath == null &&
                candidate.remoteFileId == null
            ) {
                null
            } else {
                CloudAudioTrack(
                    fileId = candidate.id,
                    name = candidate.name,
                    remoteFileId = candidate.remoteFileId,
                    localPath = candidate.localPath
                )
            }
        }
    }
    fun jumpToTrack(fromPage: Int, direction: Int, wrap: Boolean = true) {
        if (pagerState.currentPage != fromPage) return
        val count = state.files.size
        for (step in 1 until count) {
            val raw = fromPage + direction * step
            if (!wrap && raw !in 0 until count) return
            val target = Math.floorMod(raw, count)
            if (isAudioFile(target)) {
                pageScope.launch { pagerState.scrollToPage(target) }
                return
            }
        }
        // Only one song in this list: stay put (never seek).
    }
    var stageFocused by remember { mutableStateOf(false) }
    var focusTopBarOnShow by remember { mutableStateOf(false) }
    LaunchedEffect(tv) {
        if (tv) runCatching { stageFocus.requestFocus() }
    }
    LaunchedEffect(chromeShown, focusTopBarOnShow) {
        if (!chromeShown || !focusTopBarOnShow) return@LaunchedEffect
        focusTopBarOnShow = false
        withFrameNanos { }
        runCatching { backFocus.requestFocus() }
    }

    val previewBackdrop = if (LocalLiquidGlass.current) rememberGlassBackdrop() else null
    // Stable stage insets: hiding the chrome also hides the system bars,
    // so live window insets drop to 0 and the photo used to resize/jump.
    // Remember the largest seen insets and always reserve the same space.
    var stableStatusTop by remember { mutableStateOf(0.dp) }
    var stableNavBottom by remember { mutableStateOf(0.dp) }
    val statusTopNow = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBottomNow = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    if (statusTopNow > stableStatusTop) stableStatusTop = statusTopNow
    if (navBottomNow > stableNavBottom) stableNavBottom = navBottomNow
    // Copy share link for the ⋮ menu (music/PDF/app): cloud files copy
    // directly inside Telegram, phone-only files upload automatically
    // first; the percentage bar + "Link copied" fade confirms it.
    fun copyShareLink() {
        if (viewerLinkBusy) return
        viewerLinkBusy = true
        val target = currentFile
        Toast.makeText(context, tr("Creating link…"), Toast.LENGTH_SHORT).show()
        playScope.launch {
            when (val r = shareLinks.create(target) { percent ->
                if (percent in 1..99 && percent % 25 == 0) {
                    android.os.Handler(android.os.Looper.getMainLooper()).post {
                        Toast.makeText(
                            context, trf("Uploading for link… %1\$s%%", percent),
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            }) {
                is com.drdisagree.teledrive.presentation.pro.ShareLinks.Result.Ok -> {
                    textCopier.copy(r.url)
                    viewerLinkCopyTick++
                }
                is com.drdisagree.teledrive.presentation.pro.ShareLinks.Result.Error ->
                    Toast.makeText(context, r.message, Toast.LENGTH_LONG).show()
            }
            viewerLinkBusy = false
        }
    }
    Scaffold(
        contentWindowInsets = WindowInsets(0),
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { _ ->
        // Photo/video stage is black edge to edge like Phone Gallery: the
        // pager is padded between the bars, so without this the status-bar
        // strip and side margins showed the light scaffold background as a
        // gap above/around the black viewer.
        Box(
            modifier = Modifier.fillMaxSize()
                .then(if (isPhoto) Modifier.background(androidx.compose.ui.graphics.Color.Black) else Modifier)
        ) {
            HorizontalPager(
                state = pagerState,
                beyondViewportPageCount = 1,
                modifier = Modifier
                    .fillMaxSize()
                    .then(
                        // Photo sits between the top bar and bottom panel,
                        // exactly like Phone Gallery (not behind the bars).
                        // Reserved ALWAYS (chrome shown or hidden) with the
                        // panel's real height, so toggling chrome or the
                        // message toast never resizes/moves the photo.
                        if (isImage) Modifier
                            .padding(
                                start = 8.dp, end = 8.dp,
                                top = stableStatusTop + 72.dp,
                                bottom = stableNavBottom + 116.dp
                            )
                        else if (isPhoto) Modifier // video always fullscreen, chrome overlays
                        else Modifier
                    )
                    .glassSource(previewBackdrop)
                    // Photos open on the same black stage as Phone Gallery.
                    .background(
                        when {
                            isPhoto -> androidx.compose.ui.graphics.Color.Black
                            // Audio/PDF premium stage: light grey / black.
                            isAudio || isPdf -> MaterialTheme.colorScheme.background
                            else -> MaterialTheme.colorScheme.surfaceContainerLowest
                        }
                    )
                    .focusRequester(stageFocus)
                    .onFocusChanged { stageFocused = it.isFocused }
                    .onKeyEvent { event ->
                        if (!stageFocused || event.type != KeyEventType.KeyDown) {
                            return@onKeyEvent false
                        }
                        val keyCode = event.nativeKeyEvent.keyCode
                        val target = when (keyCode) {
                            KeyEvent.KEYCODE_DPAD_LEFT -> pagerState.currentPage - 1
                            KeyEvent.KEYCODE_DPAD_RIGHT -> pagerState.currentPage + 1
                            else -> null
                        }
                        when {
                            target != null -> {
                                if (target in state.files.indices) {
                                    pageScope.launch { pagerState.animateScrollToPage(target) }
                                }
                                true
                            }

                            keyCode == KeyEvent.KEYCODE_DPAD_UP -> {
                                chromeVisible = true
                                focusTopBarOnShow = true
                                true
                            }

                            RemoteKeys.isSelect(keyCode) -> {
                                chromeVisible = !chromeVisible
                                true
                            }

                            else -> false
                        }
                    }
                    .focusable(),
                key = { state.files[it].id }
            ) { page ->
                val file = state.files[page]
                val content by viewModel.contentFor(file).collectAsStateWithLifecycle()
                PreviewPage(
                    loadLinkMetadata = { url -> if (file.isEncrypted) null else viewModel.linkPreview(url) },
                    storedTextScale = storedTextScale,
                    onTextScaleChange = viewModel::setTextScale,
                    file = file,
                    content = content,
                    isActivePage = pagerState.currentPage == page,
                    dataSourceFactory = dataSourceFactory,
                    onDownload = { viewModel.download(file) },
                    chromeVisible = chromeVisible,
                    chromeHeld = showOverflow || viewerMore,
                    allowBackgroundPlayback = backgroundPlayback,
                    preferredAudioLanguage = preferredAudioLanguage,
                    preferredSubtitleLanguage = preferredSubtitleLanguage,
                    onPreferredAudioLanguage = viewModel::setPreferredAudioLanguage,
                    onPreferredSubtitleLanguage = viewModel::setPreferredSubtitleLanguage,
                    audioFavorite = if (file.isTrashed) null else if (file.id == currentFile.id) {
                        currentFile.isFavorite
                    } else {
                        file.isFavorite
                    },
                    onAudioFavorite = if (file.isTrashed) null else ({
                        val target = if (file.id == currentFile.id) currentFile else file
                        viewModel.setFavorite(target, !target.isFavorite)
                    }),
                    onAudioShare = if (file.isTrashed) null else ({
                        if (file.hasLocalCopy) {
                            shareFile(context, file, shareChooserTitle)
                        } else {
                            viewModel.download(file)
                            Toast.makeText(
                                context,
                                tr("Downloading first — tap Share again when it's ready."),
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    }),
                    onAudioDownload = { viewModel.download(file) },
                    audioDownloadEnabled = !file.isTrashed && file.hasRemoteCopy && !file.hasLocalCopy,
                    onPdfPageCount = { count ->
                        if (file.id == currentFile.id) pdfPages = count
                    },
                    onToggleChrome = { chromeVisible = !chromeVisible },
                    onChromeRequested = { visible -> chromeVisible = visible },
                    playerSession = playerSession,
                    onMediaEnded = {
                        // Pro playlist: a finished song advances to the next
                        // song in this list (no wrap, no jump into a video);
                        // a finished video keeps the old next-playable rule.
                        if (autoPlayNext && !proGate.locked(ProFeature.MUSIC) && pagerState.currentPage == page) {
                            if (isAudioFile(page)) {
                                jumpToTrack(page, direction = 1, wrap = false)
                            } else {
                                val next = (page + 1 until state.files.size).firstOrNull { index ->
                                    state.files[index].category == FileCategory.AUDIO ||
                                        state.files[index].category == FileCategory.VIDEO
                                }
                                if (next != null) pageScope.launch { pagerState.scrollToPage(next) }
                            }
                        }
                    },
                    onNextMedia = {
                        // Next button / notification Next always changes
                        // track, even when Play next automatically is off.
                        jumpToTrack(page, direction = 1)
                    },
                    onPreviousMedia = { jumpToTrack(page, direction = -1) },
                    cloudAudioQueue = cloudAudioQueue,
                    autoAdvanceQueue = autoPlayNext &&
                        !proGate.locked(ProFeature.MUSIC),
                    onQueueTrackChanged = { fileId ->
                        val target = state.files.indexOfFirst { it.id == fileId }
                        if (target >= 0 && target != pagerState.currentPage) {
                            pageScope.launch { pagerState.scrollToPage(target) }
                        }
                    }
                )
            }

            AnimatedVisibility(
                // Photos use the Phone Gallery viewer chrome below instead.
                visible = chromeShown && !isPhoto,
                enter = slideInVertically { height -> -height } + fadeIn(),
                exit = slideOutVertically { height -> -height } + fadeOut(),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .onPreviewKeyEvent { event ->
                        val down = event.type == KeyEventType.KeyDown &&
                                event.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_DPAD_DOWN
                        if (!down || focusManager.moveFocus(FocusDirection.Down)) {
                            return@onPreviewKeyEvent down
                        }
                        runCatching { stageFocus.requestFocus() }
                        true
                    }
            ) {
                CompositionLocalProvider(
                    LocalGlassBackdrop provides previewBackdrop,
                    LocalGlassMenuBackdrop provides previewBackdrop
                ) {
                    TopAppBar(
                        title = {
                            if (isAudio) {
                                // Mockup header inside the existing chrome:
                                // back circle, NOW PLAYING, overflow circle.
                                Text(
                                    tr("Now playing").uppercase(),
                                    maxLines = 1,
                                    fontSize = 12.sp,
                                    letterSpacing = 1.2.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            } else {
                                GlassToolbarTitle {
                                    Column {
                                        Text(
                                            currentFile.name,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            style = MaterialTheme.typography.titleMedium
                                        )
                                        if (isPdf) {
                                            Text(
                                                pdfPages?.let { pages ->
                                                    trf(
                                                        "%1\$s pages \u2022 %2\$s",
                                                        pages,
                                                        Formatters.bytes(currentFile.sizeBytes)
                                                    )
                                                } ?: Formatters.bytes(currentFile.sizeBytes),
                                                maxLines = 1,
                                                fontSize = 11.5.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        },
                        navigationIcon = {
                            GlassToolbarItem {
                                IconButton(
                                    onClick = onBack,
                                    modifier = Modifier.focusRequester(backFocus)
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Filled.ArrowBack,
                                        contentDescription = stringResource(Res.string.common_back)
                                    )
                                }
                            }
                        },
                        actions = {
                            GlassToolbarItem {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (!inTrash && MimeTypes.isText(currentFile.mimeType)) {
                                        IconButton(
                                            onClick = {
                                                onEditNote(
                                                    currentFile.id,
                                                    currentFile.name.substringBeforeLast('.')
                                                )
                                            }
                                        ) {
                                            Icon(
                                                Icons.Filled.Edit,
                                                contentDescription = stringResource(Res.string.note_edit_action)
                                            )
                                        }
                                    }
                                    if (!inTrash && isPdf && currentFile.hasLocalCopy) {
                                        IconButton(onClick = {
                                            shareFile(context, currentFile, shareChooserTitle)
                                        }) {
                                            Icon(
                                                Icons.Filled.Share,
                                                contentDescription = tr("Share")
                                            )
                                        }
                                    }
                                    if (!isAudio) {
                                        IconButton(onClick = { viewModel.showInfo(currentFile) }) {
                                            Icon(
                                                Icons.Filled.Info,
                                                contentDescription = stringResource(Res.string.preview_file_info)
                                            )
                                        }
                                    }
                                    Box {
                                        IconButton(onClick = { showOverflow = true }) {
                                            Icon(
                                                Icons.Filled.MoreVert,
                                                contentDescription = stringResource(Res.string.common_actions)
                                            )
                                        }
                                        GlassDropdownMenu(
                                            expanded = showOverflow,
                                            onDismissRequest = { showOverflow = false }
                                        ) {
                                            FocusRingHost {
                                                if (inTrash) {
                                                    // View only in the Bin: Restore +
                                                    // permanent delete, nothing else.
                                                    DropdownMenuItem(
                                                        text = { Text(tr("Restore")) },
                                                        enabled = !trashActionBusy,
                                                        onClick = {
                                                            showOverflow = false
                                                            trashActionBusy = true
                                                            viewModel.restoreFromTrash(currentFile)
                                                        }
                                                    )
                                                    DropdownMenuItem(
                                                        text = {
                                                            Text(
                                                                tr("Delete permanently"),
                                                                color = MaterialTheme.colorScheme.error
                                                            )
                                                        },
                                                        enabled = !trashActionBusy,
                                                        onClick = {
                                                            showOverflow = false
                                                            confirmPermanentDelete = true
                                                        }
                                                    )
                                                } else if (shareMenuType) {
                                                    ShareLinkMenuItems(
                                                        favorite = currentFile.isFavorite,
                                                        linkBusy = viewerLinkBusy,
                                                        onCopyLink = {
                                                            showOverflow = false
                                                            copyShareLink()
                                                        },
                                                        onShareFile = {
                                                            showOverflow = false
                                                            if (currentFile.hasLocalCopy) {
                                                                shareFile(context, currentFile, shareChooserTitle)
                                                            } else {
                                                                viewModel.download(currentFile)
                                                                Toast.makeText(
                                                                    context,
                                                                    tr("Downloading first — tap Share again when it's ready."),
                                                                    Toast.LENGTH_SHORT
                                                                ).show()
                                                            }
                                                        },
                                                        onFavorite = {
                                                            showOverflow = false
                                                            viewModel.setFavorite(
                                                                currentFile, !currentFile.isFavorite
                                                            )
                                                        },
                                                        offlineLabel = if (currentFile.isAvailableOffline) {
                                                            stringResource(Res.string.common_remove_from_offline)
                                                        } else {
                                                            stringResource(Res.string.common_make_available_offline)
                                                        },
                                                        onOffline = {
                                                            showOverflow = false
                                                            viewModel.setAvailableOffline(
                                                                currentFile,
                                                                !currentFile.isAvailableOffline
                                                            )
                                                        }
                                                    )
                                                } else {
                                                if (isAudio) {
                                                    DropdownMenuItem(
                                                        text = {
                                                            Text(stringResource(Res.string.preview_file_info))
                                                        },
                                                        onClick = {
                                                            showOverflow = false
                                                            viewModel.showInfo(currentFile)
                                                        }
                                                    )
                                                }
                                                DropdownMenuItem(
                                                    text = {
                                                        Text(
                                                            if (currentFile.isFavorite) stringResource(Res.string.preview_remove_favorites)
                                                            else stringResource(Res.string.preview_add_favorites)
                                                        )
                                                    },
                                                    onClick = {
                                                        showOverflow = false
                                                        viewModel.setFavorite(
                                                            currentFile,
                                                            !currentFile.isFavorite
                                                        )
                                                    }
                                                )
                                                DropdownMenuItem(
                                                    text = {
                                                        Text(
                                                            if (currentFile.isAvailableOffline) stringResource(Res.string.common_remove_from_offline)
                                                            else stringResource(Res.string.common_make_available_offline)
                                                        )
                                                    },
                                                    onClick = {
                                                        showOverflow = false
                                                        viewModel.setAvailableOffline(
                                                            currentFile,
                                                            !currentFile.isAvailableOffline
                                                        )
                                                    }
                                                )
                                                if (currentFile.category == FileCategory.VIDEO ||
                                                    currentFile.category == FileCategory.AUDIO
                                                ) {
                                                    DropdownMenuItem(
                                                        text = {
                                                            Text(stringResource(Res.string.preview_play_in_another_app))
                                                        },
                                                        onClick = {
                                                            showOverflow = false
                                                            val target = currentFile
                                                            playScope.launch {
                                                                val failure = playInAnotherApp(
                                                                    context,
                                                                    target,
                                                                    viewModel
                                                                )
                                                                when (failure) {
                                                                    PlayFailure.NO_APP -> noPlayerMessage
                                                                    PlayFailure.NO_STREAM -> streamFailedMessage
                                                                    null -> null
                                                                }?.let { message ->
                                                                    Toast
                                                                        .makeText(context, message, Toast.LENGTH_SHORT)
                                                                        .show()
                                                                }
                                                            }
                                                        }
                                                    )
                                                }
                                                if (currentFile.hasLocalCopy) {
                                                    DropdownMenuItem(
                                                        text = { Text(stringResource(Res.string.preview_share_copy)) },
                                                        onClick = {
                                                            showOverflow = false
                                                            shareFile(context, currentFile, shareChooserTitle)
                                                        }
                                                    )
                                                }
                                                if (currentFile.hasRemoteCopy && !currentFile.hasLocalCopy) {
                                                    DropdownMenuItem(
                                                        text = { Text(stringResource(Res.string.common_download)) },
                                                        onClick = {
                                                            showOverflow = false
                                                            viewModel.download(currentFile)
                                                        }
                                                    )
                                                }
                                                if (!currentFile.hasRemoteCopy) {
                                                    DropdownMenuItem(
                                                        text = { Text(stringResource(Res.string.common_upload)) },
                                                        onClick = {
                                                            showOverflow = false
                                                            viewModel.upload(currentFile)
                                                        }
                                                    )
                                                }
                                                if (currentFile.hasRemoteCopy && currentFile.hasLocalCopy) {
                                                    DropdownMenuItem(
                                                        text = { Text(stringResource(Res.string.common_free_space)) },
                                                        onClick = {
                                                            showOverflow = false
                                                            viewModel.freeUpSpace(currentFile)
                                                        }
                                                    )
                                                }
                                                DropdownMenuItem(
                                                    text = {
                                                        Text(
                                                            if (currentFile.isHidden) stringResource(Res.string.files_unhide)
                                                            else stringResource(Res.string.files_hide)
                                                        )
                                                    },
                                                    onClick = {
                                                        showOverflow = false
                                                        viewModel.setHidden(currentFile, !currentFile.isHidden)
                                                    }
                                                )
                                                DropdownMenuItem(
                                                    text = {
                                                        Text(
                                                            if (currentFile.isArchived) stringResource(Res.string.preview_unarchive)
                                                            else stringResource(Res.string.preview_archive)
                                                        )
                                                    },
                                                    onClick = {
                                                        showOverflow = false
                                                        viewModel.setArchived(
                                                            currentFile,
                                                            !currentFile.isArchived
                                                        )
                                                    }
                                                )
                                                DropdownMenuItem(
                                                    text = { Text(stringResource(Res.string.common_rename)) },
                                                    onClick = {
                                                        showOverflow = false
                                                        renameTarget = currentFile
                                                    }
                                                )
                                                DropdownMenuItem(
                                                    text = { Text(stringResource(Res.string.common_move_trash)) },
                                                    onClick = {
                                                        showOverflow = false
                                                        deleteTarget = currentFile
                                                    }
                                                )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        },
                        colors = glassAwareTopAppBarColors()
                    )
                }
            }

            // Cloud photo: exactly the Phone Gallery viewer — same top bar,
            // same bottom panel — wired to the real cloud actions.
            if (isPhoto && chromeShown) {
                Column(
                    Modifier.fillMaxSize()
                        .windowInsetsPadding(WindowInsets.statusBars)
                        .windowInsetsPadding(WindowInsets.navigationBars)
                        .padding(horizontal = 8.dp, vertical = 12.dp)
                ) {
                    com.drdisagree.teledrive.presentation.gallery.GPhotoViewerTopBar(
                        title = currentFile.name,
                        onBack = onBack,
                        onInfo = {
                            viewerMessage = currentFile.name + " \u00b7 " +
                                Formatters.bytes(currentFile.sizeBytes) + " \u00b7 " +
                                Formatters.date(currentFile.addedAt)
                        },
                        // Recycle Bin: permanent delete lives ONLY in
                        // this top menu, behind a warning dialog.
                        onOverflow = if (inTrash) ({ showOverflow = true }) else null
                    )
                    if (inTrash) {
                        Box(Modifier.align(Alignment.End)) {
                            GlassDropdownMenu(
                                expanded = showOverflow,
                                onDismissRequest = { showOverflow = false }
                            ) {
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            tr("Delete permanently"),
                                            color = MaterialTheme.colorScheme.error
                                        )
                                    },
                                    enabled = !trashActionBusy,
                                    onClick = {
                                        showOverflow = false
                                        confirmPermanentDelete = true
                                    }
                                )
                            }
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    // Copy link and Share both make the Megh link directly:
                    // cloud files copy inside Telegram, phone-only files
                    // upload automatically with progress. Never an
                    // "upload/download first" dead end.
                    fun makeViewerLink(share: Boolean) {
                        if (viewerLinkBusy) return
                        viewerLinkBusy = true
                        viewerMessage = tr("Creating link…")
                        val target = currentFile
                        val previewOnly = viewerDownloadOff
                        playScope.launch {
                            when (val r = shareLinks.create(target, previewOnly) { percent ->
                                viewerMessage = trf("Uploading for link… %1\$s%%", percent)
                            }) {
                                is com.drdisagree.teledrive.presentation.pro.ShareLinks.Result.Ok -> {
                                    textCopier.copy(r.url)
                                    if (share) textSharer?.shareText(r.url)
                                    viewerMessage = null; viewerLinkCopyTick++
                                }
                                is com.drdisagree.teledrive.presentation.pro.ShareLinks.Result.Error ->
                                    viewerMessage = r.message
                            }
                            viewerLinkBusy = false
                        }
                    }
                    val offlineOnMessage =
                        stringResource(Res.string.message_available_offline)
                    val offlineOffMessage =
                        stringResource(Res.string.message_removed_from_offline)
                    if (inTrash) {
                        // View only: bottom is ONLY the Restore button.
                        com.drdisagree.teledrive.presentation.gallery.GPhotoViewerRestorePanel(
                            message = viewerMessage,
                            busy = trashActionBusy,
                            onRestore = {
                                trashActionBusy = true
                                viewModel.restoreFromTrash(currentFile)
                            }
                        )
                    } else com.drdisagree.teledrive.presentation.gallery.GPhotoViewerBottomPanel(
                        message = viewerMessage,
                        linkCopyTick = viewerLinkCopyTick,
                        showMore = viewerMore,
                        onToggleMore = { viewerMore = !viewerMore },
                        moreContent = {
                            com.drdisagree.teledrive.presentation.gallery.GViewerSwitchRow(
                                tr("Download off"), viewerDownloadOff
                            ) { viewerDownloadOff = it }
                            if (currentFile.hasRemoteCopy && !currentFile.hasLocalCopy) {
                                com.drdisagree.teledrive.presentation.gallery.GViewerMoreRow(tr("Download")) {
                                    viewModel.download(currentFile)
                                    viewerMessage = tr("Downloading…")
                                }
                            }
                            if (!currentFile.hasRemoteCopy) {
                                com.drdisagree.teledrive.presentation.gallery.GViewerMoreRow(tr("Upload")) {
                                    viewModel.upload(currentFile)
                                    viewerMessage = tr("Uploading…")
                                }
                            }
                            if (currentFile.hasRemoteCopy && currentFile.hasLocalCopy) {
                                com.drdisagree.teledrive.presentation.gallery.GViewerMoreRow(tr("Free up space")) {
                                    viewModel.freeUpSpace(currentFile)
                                }
                            }
                            com.drdisagree.teledrive.presentation.gallery.GViewerMoreRow(
                                if (currentFile.isAvailableOffline) {
                                    stringResource(Res.string.common_remove_from_offline)
                                } else {
                                    stringResource(Res.string.common_make_available_offline)
                                }
                            ) {
                                val next = !currentFile.isAvailableOffline
                                viewModel.setAvailableOffline(currentFile, next)
                                viewerMessage =
                                    if (next) offlineOnMessage else offlineOffMessage
                            }
                            com.drdisagree.teledrive.presentation.gallery.GViewerMoreRow(
                                if (currentFile.isHidden) tr("Unhide") else tr("Hide")
                            ) { viewModel.setHidden(currentFile, !currentFile.isHidden) }
                            com.drdisagree.teledrive.presentation.gallery.GViewerMoreRow(tr("Rename")) {
                                renameTarget = currentFile
                            }
                        },
                        onCopyLink = { makeViewerLink(share = false) },
                        onShare = { makeViewerLink(share = true) },
                        favorite = currentFile.isFavorite,
                        onFavorite = {
                            viewModel.setFavorite(currentFile, !currentFile.isFavorite)
                            viewerMessage = if (currentFile.isFavorite) {
                                tr("Removed from favorites")
                            } else {
                                tr("Added to favorites")
                            }
                        },
                        onDelete = { deleteTarget = currentFile }
                    )
                }
            }
        }
    }

    renameTarget?.let { file ->
        RenameDialog(
            title = stringResource(Res.string.common_rename_file),
            initialValue = file.name,
            confirmLabel = stringResource(Res.string.common_rename),
            onConfirm = {
                viewModel.rename(file, it)
                renameTarget = null
            },
            onDismiss = { renameTarget = null }
        )
    }
    deleteTarget?.let { file ->
        ConfirmDialog(
            title = stringResource(Res.string.preview_move_to_trash),
            message = stringResource(Res.string.preview_confirm_trash_file_message, file.name),
            confirmLabel = stringResource(Res.string.common_move_trash),
            destructive = true,
            onConfirm = {
                viewModel.moveToTrash(file)
                deleteTarget = null
            },
            onDismiss = { deleteTarget = null }
        )
    }
    if (confirmPermanentDelete) {
        ConfirmDialog(
            title = tr("Delete permanently?"),
            message = trf(
                "\"%1\$s\" will be deleted forever. This cannot be undone.",
                currentFile.name
            ),
            confirmLabel = tr("Delete permanently"),
            destructive = true,
            onConfirm = {
                confirmPermanentDelete = false
                if (!trashActionBusy) {
                    trashActionBusy = true
                    val target = currentFile
                    playScope.launch {
                        // Public share copies must die with the file;
                        // if a link cannot be revoked, nothing deletes.
                        when (val revoked = shareLinks.revokeAll(listOf(target.id))) {
                            is com.drdisagree.teledrive.presentation.pro.ShareLinks.Result.Ok ->
                                viewModel.deletePermanently(target)
                            is com.drdisagree.teledrive.presentation.pro.ShareLinks.Result.Error -> {
                                trashActionBusy = false
                                val msg = trf(
                                    "Share link could not be removed, so nothing was deleted. %1\$s",
                                    revoked.message
                                )
                                viewerMessage = msg
                                Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                            }
                        }
                    }
                }
            },
            onDismiss = { confirmPermanentDelete = false }
        )
    }
    // Music/PDF/app viewer: same floating percentage bar after a
    // link copy (photo/video shows it above its bottom panel instead).
    if (shareMenuType && !inTrash) {
        Box(Modifier.fillMaxSize()) {
            com.drdisagree.teledrive.presentation.gochao.GLinkCopiedBar(
                viewerLinkCopyTick,
                Modifier.align(Alignment.BottomCenter)
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 88.dp),
                boxed = true
            )
        }
    }

    infoTarget?.let { file ->
        FileInfoSheet(file = file, onDismiss = viewModel::dismissInfo)
    }
}

@androidx.annotation.OptIn(UnstableApi::class)
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PreviewPage(
    file: DriveFile,
    content: PreviewContent,
    isActivePage: Boolean,
    dataSourceFactory: TelegramDataSourceFactory,
    onDownload: () -> Unit,
    chromeVisible: Boolean,
    chromeHeld: Boolean,
    allowBackgroundPlayback: Boolean,
    preferredAudioLanguage: String,
    preferredSubtitleLanguage: String,
    onPreferredAudioLanguage: (String) -> Unit,
    onPreferredSubtitleLanguage: (String) -> Unit,
    onToggleChrome: () -> Unit,
    onChromeRequested: (Boolean) -> Unit,
    loadLinkMetadata: suspend (String) -> LinkMetadata?,
    audioFavorite: Boolean? = null,
    onAudioFavorite: (() -> Unit)? = null,
    onAudioShare: (() -> Unit)? = null,
    onAudioDownload: (() -> Unit)? = null,
    audioDownloadEnabled: Boolean = false,
    onPdfPageCount: (Int) -> Unit = {},
    playerSession: PlayerSession,
    storedTextScale: Float,
    onTextScaleChange: (Float) -> Unit,
    onMediaEnded: () -> Unit = {},
    onNextMedia: () -> Unit = {},
    onPreviousMedia: () -> Unit = {},
    cloudAudioQueue: List<CloudAudioTrack> = emptyList(),
    autoAdvanceQueue: Boolean = false,
    onQueueTrackChanged: (String) -> Unit = {}
) {
    // One state for the screen's life: re-creating it on save would leave the gesture writing to a
    // state nothing renders.
    var textScale by remember { mutableFloatStateOf(storedTextScale) }
    LaunchedEffect(storedTextScale) {
        if (storedTextScale != textScale) textScale = storedTextScale
    }
    val pinchToScale = Modifier.pointerInput(file.id) {
        awaitEachGesture {
            do {
                val event = awaitPointerEvent()
                if (event.changes.count { it.pressed } >= 2) {
                    val zoom = event.calculateZoom()
                    if (zoom != 1f) {
                        textScale = (textScale * zoom).coerceIn(TEXT_SCALE_MIN, TEXT_SCALE_MAX)
                        event.changes.forEach { it.consume() }
                    }
                }
            } while (event.changes.any { it.pressed })
        }
    }
    // Written once the pinch settles, not on every frame of the gesture.
    LaunchedEffect(textScale) {
        if (textScale != storedTextScale) {
            delay(TEXT_SCALE_SAVE_DELAY_MS.milliseconds)
            onTextScaleChange(textScale)
        }
    }
    when (content) {
        is PreviewContent.Loading -> {
            // Thumbnail first, spinner over it: opening a photo/video
            // never sits on a blank stage while content resolves.
            if (file.category == FileCategory.IMAGE ||
                file.category == FileCategory.VIDEO
            ) {
                Box(Modifier.fillMaxSize()) {
                    coil3.compose.AsyncImage(
                        model = com.drdisagree.teledrive.core.media.ThumbnailModel(file.id),
                        contentDescription = null,
                        contentScale = androidx.compose.ui.layout.ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )
                    LoadingState()
                }
            } else {
                LoadingState()
            }
        }
        is PreviewContent.DownloadProgress -> Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 48.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = stringResource(Res.string.preview_preparing, file.name),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(bottom = 20.dp)
            )
            if (content.total > 0) {
                LinearWavyProgressIndicator(
                    progress = {
                        (content.transferred.toFloat() / content.total).coerceIn(0f, 1f)
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            } else {
                LinearWavyProgressIndicator(modifier = Modifier.fillMaxWidth())
            }
            Text(
                text = stringResource(
                    Res.string.preview_progress_bytes,
                    Formatters.bytes(content.transferred),
                    Formatters.bytes(content.total)
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 12.dp)
            )
        }

        is PreviewContent.Image -> ZoomableImage(
            model = content.model,
            contentDescription = file.name,
            thumbnailFileId = file.id,
            onTap = onToggleChrome
        )

        is PreviewContent.LocalMedia,
        is PreviewContent.StreamedMedia ->
            MediaPlayer(
                content = content,
                title = file.name,
                fileId = file.id,
                dataSourceFactory = dataSourceFactory,
                isActivePage = isActivePage,
                controlsVisible = chromeVisible,
                controlsHeld = chromeHeld,
                allowBackgroundPlayback = allowBackgroundPlayback,
                preferredAudioLanguage = preferredAudioLanguage,
                preferredSubtitleLanguage = preferredSubtitleLanguage,
                onPreferredAudioLanguage = onPreferredAudioLanguage,
                onPreferredSubtitleLanguage = onPreferredSubtitleLanguage,
                onControlsVisibilityChanged = onChromeRequested,
                audioFavorite = audioFavorite,
                onAudioFavorite = onAudioFavorite,
                onAudioShare = onAudioShare,
                onAudioDownload = onAudioDownload,
                audioDownloadEnabled = audioDownloadEnabled,
                session = playerSession,
                onEnded = onMediaEnded,
                onNext = onNextMedia,
                onPrevious = onPreviousMedia,
                cloudAudioQueue = cloudAudioQueue,
                autoAdvanceQueue = autoAdvanceQueue,
                onQueueTrackChanged = onQueueTrackChanged
            )

        is PreviewContent.Pdf -> PdfPreview(path = content.path, onPageCount = onPdfPageCount)
        is PreviewContent.PlainText -> if (soleUrlOf(content.text) != null) {
            val url = normalizeUrl(soleUrlOf(content.text).orEmpty())
            val linkContext = LocalContext.current
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState(), overscrollEffect = null)
                    .then(pinchToScale)
                    .padding(previewContentPadding())
            ) {
                SavedLink(
                    textScale = textScale,
                    url = url,
                    onOpen = { openUrl(linkContext, url) },
                    loadMetadata = loadLinkMetadata
                )
            }
        } else Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState(), overscrollEffect = null)
                .then(pinchToScale)
                .padding(previewContentPadding())
        ) {
            val linkContext = LocalContext.current
            if (MimeTypes.isMarkdown(file.mimeType)) {
                MarkdownText(
                    text = content.text,
                    textScale = textScale,
                    onOpenUrl = { url -> openUrl(linkContext, url) }
                )
            } else {
                LinkedText(
                    text = content.text,
                    style = MaterialTheme.typography.bodySmall
                        .copy(fontFamily = FontFamily.Monospace)
                        .copy(color = MaterialTheme.colorScheme.onSurface)
                        .scaledBy(textScale),
                    linkColor = MaterialTheme.colorScheme.primary,
                    onOpenUrl = { url -> openUrl(linkContext, url) }
                )
            }
            if (content.truncated) {
                Text(
                    text = stringResource(Res.string.preview_truncated_download_view),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        is PreviewContent.Archive -> ArchiveList(content)
        is PreviewContent.Document -> {
            val linkContext = LocalContext.current
            DocumentPreview(
                content = content.content,
                contentPadding = previewContentPadding(),
                onOpenUrl = { url -> openUrl(linkContext, url) },
                textScale = textScale,
                modifier = pinchToScale
            )
        }

        is PreviewContent.Spreadsheet -> SpreadsheetPreview(
            sheets = content.sheets,
            contentPadding = previewContentPadding()
        )

        is PreviewContent.RequiresDownload -> EmptyState(
            icon = Icons.Filled.Download,
            title = stringResource(Res.string.preview_download_view),
            description = stringResource(
                Res.string.preview_requires_download,
                Formatters.bytes(content.sizeBytes)
            ),
            actionLabel = stringResource(Res.string.common_download),
            onAction = onDownload
        )

        is PreviewContent.Unsupported -> EmptyState(
            icon = Icons.Outlined.Description,
            title = stringResource(Res.string.preview_no_preview),
            description = stringResource(content.reasonRes),
            actionLabel = if (file.hasLocalCopy) null else stringResource(Res.string.common_download),
            onAction = if (file.hasLocalCopy) null else onDownload
        )

        is PreviewContent.Failed -> ErrorState(message = stringResource(content.messageRes))
    }
}

/**
 * Previews draw edge to edge under the toolbar and system bars, so scrollable ones pad themselves.
 */
@Composable
private fun previewContentPadding(): PaddingValues =
    WindowInsets.systemBars
        .asPaddingValues()
        .add(horizontal = 16.dp, top = PreviewTopBarHeight + 8.dp, bottom = 16.dp)

@Composable
private fun ArchiveList(archive: PreviewContent.Archive) {
    val root = remember(archive) { buildArchiveTree(archive.entries) }
    var expanded by remember(archive) { mutableStateOf(emptySet<String>()) }
    val rows = remember(root, expanded) { flattenArchive(root, expanded) }
    val files = remember(archive) { archive.entries.filterNot { it.isDirectory } }
    val folderCount = remember(root) { countFolders(root) }
    val originalBytes = remember(files) { files.sumOf { it.sizeBytes } }
    val storedBytes = remember(files) { files.sumOf { it.compressedBytes } }
    val saved = remember(originalBytes, storedBytes) {
        if (originalBytes <= 0) 0 else (100 - storedBytes * 100 / originalBytes).toInt()
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = previewContentPadding(),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp)
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text(
                        text = stringResource(
                            Res.string.preview_archive_format_title,
                            archive.format
                        ),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = buildString {
                            append(
                                pluralStringResource(
                                    Res.plurals.file_count,
                                    files.size,
                                    files.size
                                )
                            )
                            if (folderCount > 0) {
                                append(", ")
                                append(
                                    pluralStringResource(
                                        Res.plurals.folder_count,
                                        folderCount,
                                        folderCount
                                    )
                                )
                            }
                        },
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                    Text(
                        text = if (saved > 0) {
                            stringResource(
                                Res.string.preview_archive_packed_summary_saved,
                                Formatters.bytes(storedBytes),
                                Formatters.bytes(originalBytes),
                                saved
                            )
                        } else {
                            stringResource(
                                Res.string.preview_archive_packed_summary,
                                Formatters.bytes(storedBytes),
                                Formatters.bytes(originalBytes)
                            )
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
            }
        }
        items(rows, key = { it.node.path }) { row ->
            ArchiveRow(
                row = row,
                onToggle = {
                    expanded = if (row.node.path in expanded) {
                        expanded - row.node.path
                    } else {
                        expanded + row.node.path
                    }
                },
modifier = Modifier.animateItem(fadeInSpec = null, placementSpec = null, fadeOutSpec = null)
            )
        }
        item {
            Text(
                text = stringResource(Res.string.preview_extraction_supported_yet_download),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 16.dp)
            )
        }
    }
}

@Composable
private fun ArchiveRow(
    row: ArchiveRowState,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val node = row.node
    val icon = if (node.isDirectory) {
        if (row.expanded) Icons.Outlined.FolderOpen else Icons.Outlined.Folder
    } else {
        iconFor(node.name)
    }
    val chevronRotation by animateFloatAsState(
        targetValue = if (row.expanded) 180f else 0f,
        animationSpec = tween(CHEVRON_ROTATE_MS),
        label = stringResource(Res.string.preview_chevron)
    )

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .padding(start = INDENT_STEP * row.depth)
            .clip(MaterialTheme.shapes.large)
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .then(
                if (node.isDirectory) {
                    Modifier.clickable(role = Role.Button) { onToggle() }
                } else {
                    Modifier
                }
            )
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(
                    if (node.isDirectory) {
                        MaterialTheme.colorScheme.secondaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHighest
                    }
                )
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (node.isDirectory) {
                    MaterialTheme.colorScheme.onSecondaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                modifier = Modifier.size(20.dp)
            )
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(start = 14.dp)
        ) {
            Text(
                text = node.name,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (node.isDirectory) {
                    val items = node.children.size
                    val label = pluralStringResource(Res.plurals.item_count, items, items)
                    "$label · ${Formatters.bytes(node.sizeBytes)}"
                } else {
                    Formatters.bytes(node.sizeBytes)
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
        if (node.isDirectory) {
            Icon(
                imageVector = Icons.Filled.ExpandMore,
                contentDescription = if (row.expanded) stringResource(Res.string.common_collapse) else stringResource(
                    Res.string.common_expand
                ),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.rotate(chevronRotation)
            )
        } else {
            Text(
                text = Formatters.bytes(node.compressedBytes),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/**
 * ZIP stores flat paths, so folders without their own entry are created from the paths below them.
 */
private fun buildArchiveTree(entries: List<ArchiveEntry>): ArchiveNode {
    val root = ArchiveNode(path = "", name = "", isDirectory = true)
    for (entry in entries) {
        val segments = entry.name.split(SEPARATOR).filter { it.isNotEmpty() }
        if (segments.isEmpty()) continue
        var current = root
        segments.forEachIndexed { index, segment ->
            val leaf = index == segments.lastIndex && !entry.isDirectory
            val path = if (current.path.isEmpty()) segment else current.path + SEPARATOR + segment
            val child = current.children.getOrPut(segment) {
                ArchiveNode(path = path, name = segment, isDirectory = !leaf)
            }
            if (leaf) {
                child.sizeBytes = entry.sizeBytes
                child.compressedBytes = entry.compressedBytes
            }
            current = child
        }
    }
    aggregateSizes(root)
    return root
}

private fun aggregateSizes(node: ArchiveNode): Pair<Long, Long> {
    if (!node.isDirectory) return node.sizeBytes to node.compressedBytes
    var size = 0L
    var packed = 0L
    node.children.values.forEach { child ->
        val (childSize, childPacked) = aggregateSizes(child)
        size += childSize
        packed += childPacked
    }
    node.sizeBytes = size
    node.compressedBytes = packed
    return size to packed
}

private fun countFolders(node: ArchiveNode): Int =
    node.children.values.sumOf { child ->
        if (child.isDirectory) 1 + countFolders(child) else 0
    }

private fun flattenArchive(
    root: ArchiveNode,
    expanded: Set<String>,
    depth: Int = 0,
    out: MutableList<ArchiveRowState> = mutableListOf()
): List<ArchiveRowState> {
    val sorted = root.children.values.sortedWith(
        compareByDescending<ArchiveNode> { it.isDirectory }
            .thenBy { it.name.lowercase() }
    )
    for (child in sorted) {
        val isOpen = child.isDirectory && child.path in expanded
        out.add(ArchiveRowState(child, depth, isOpen))
        if (isOpen) flattenArchive(child, expanded, depth + 1, out)
    }
    return out
}

private const val SEPARATOR = "/"
private const val ROW_FADE_MS = 180
private const val CHEVRON_ROTATE_MS = 220
private val INDENT_STEP = 16.dp

private suspend fun playInAnotherApp(
    context: Context,
    file: DriveFile,
    viewModel: PreviewViewModel
): PlayFailure? {
    val local = file.localPath?.let(::File)?.takeIf { it.isFile }
    val uri = if (local != null) {
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", local)
    } else {
        val url = viewModel.externalStreamUrl(file) ?: return PlayFailure.NO_STREAM
        StreamingService.start(context, file.name)
        Uri.parse(url)
    }
    val intent = Intent(Intent.ACTION_VIEW)
        .setDataAndType(uri, file.mimeType.ifBlank { "video/*" })
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    return try {
        context.startActivity(intent)
        null
    } catch (_: ActivityNotFoundException) {
        PlayFailure.NO_APP
    }
}

private fun shareFile(context: Context, file: DriveFile, chooserTitle: String) {
    val localPath = file.localPath ?: return
    val uri = FileProvider.getUriForFile(
        context,
        "${context.packageName}.fileprovider",
        File(localPath)
    )
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = file.mimeType
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(
        Intent.createChooser(
            intent,
            chooserTitle
        )
    )
}

val PreviewTopBarHeight = 64.dp

private fun openUrl(context: Context, url: String) {
    runCatching {
        context.startActivity(Intent(Intent.ACTION_VIEW, url.toUri()))
    }
}

private const val TEXT_SCALE_MIN = 0.7f
private const val TEXT_SCALE_MAX = 3f
private const val TEXT_SCALE_SAVE_DELAY_MS = 400L

/**
 * Top-right ⋮ menu for the song player, document/PDF viewer and app
 * file (approved mockup): Copy share link (first, inverse highlighted —
 * black on light, white on dark), Share file, Favorite, and — when the
 * caller passes [offlineLabel]/[onOffline] — Make/Remove offline last.
 * No Download and no other options in this menu.
 */
@Composable
internal fun ShareLinkMenuItems(
    favorite: Boolean,
    linkBusy: Boolean,
    onCopyLink: () -> Unit,
    onShareFile: () -> Unit,
    onFavorite: () -> Unit,
    offlineLabel: String? = null,
    onOffline: (() -> Unit)? = null
) {
    Column(Modifier.width(248.dp).padding(8.dp)) {
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.inverseSurface)
                .clickable(enabled = !linkBusy, role = Role.Button, onClick = onCopyLink)
                .padding(horizontal = 14.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                Icons.Filled.Link, contentDescription = null,
                tint = MaterialTheme.colorScheme.inverseOnSurface,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(12.dp))
            Text(
                tr("Copy share link"), fontSize = 15.sp, fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.inverseOnSurface, maxLines = 1
            )
        }
        Spacer(Modifier.height(4.dp))
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                .clickable(role = Role.Button, onClick = onShareFile)
                .padding(horizontal = 14.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                Icons.Filled.Share, contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(12.dp))
            Text(
                tr("Share file"), fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface, maxLines = 1
            )
        }
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                .clickable(role = Role.Button, onClick = onFavorite)
                .padding(horizontal = 14.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                if (favorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                contentDescription = null,
                tint = if (favorite) Color(0xFFE5484D) else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(12.dp))
            Text(
                tr("Favorite"), fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface, maxLines = 1
            )
        }
        if (offlineLabel != null && onOffline != null) {
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                    .clickable(role = Role.Button, onClick = onOffline)
                    .padding(horizontal = 14.dp, vertical = 13.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    Icons.Filled.OfflinePin, contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(12.dp))
                Text(
                    offlineLabel, fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface, maxLines = 1
                )
            }
        }
    }
}
