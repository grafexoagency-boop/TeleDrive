package com.drdisagree.teledrive.presentation.preview

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.Rational
import android.view.WindowManager
import androidx.activity.compose.LocalActivity
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color as ComposeColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.mediacodec.MediaCodecDecoderException
import androidx.media3.exoplayer.mediacodec.MediaCodecRenderer
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil3.compose.AsyncImage
import com.drdisagree.teledrive.core.common.SafeLog
import com.drdisagree.teledrive.core.media.PipController
import com.drdisagree.teledrive.core.media.TelegramDataSourceFactory
import com.drdisagree.teledrive.core.media.ThumbnailModel
import com.drdisagree.teledrive.core.media.ThumbnailStore
import com.drdisagree.teledrive.presentation.common.tr
import com.drdisagree.teledrive.presentation.platform.rememberIsTv
import com.drdisagree.teledrive.resources.Res
import com.drdisagree.teledrive.resources.common_retry
import com.drdisagree.teledrive.resources.player_codec_unsupported
import com.drdisagree.teledrive.resources.player_playback_failed
import com.drdisagree.teledrive.resources.player_unlock_controls
import android.content.Context
import android.view.LayoutInflater
import androidx.compose.runtime.key
import com.drdisagree.teledrive.R
import com.drdisagree.teledrive.presentation.components.glass.LocalLiquidGlass
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

/**
 * PlayerView renders only the video; controls are Compose so they follow the theme and window
 * insets.
 */
@OptIn(UnstableApi::class)
@Composable
fun MediaPlayer(
    content: PreviewContent,
    title: String,
    fileId: String,
    dataSourceFactory: TelegramDataSourceFactory,
    isActivePage: Boolean,
    controlsVisible: Boolean = true,
    controlsHeld: Boolean = false,
    allowBackgroundPlayback: Boolean = false,
    preferredAudioLanguage: String = "",
    preferredSubtitleLanguage: String = "",
    onPreferredAudioLanguage: (String) -> Unit = {},
    onPreferredSubtitleLanguage: (String) -> Unit = {},
    onControlsVisibilityChanged: (Boolean) -> Unit = {},
    session: PlayerSession = remember { PlayerSession() },
    // Existing file actions shown as audio bottom pills (favorite/share/download).
    audioFavorite: Boolean? = null,
    onAudioFavorite: (() -> Unit)? = null,
    onAudioShare: (() -> Unit)? = null,
    onAudioDownload: (() -> Unit)? = null,
    audioDownloadEnabled: Boolean = false,
    modifier: Modifier = Modifier,
    onEnded: () -> Unit = {},
    onNext: () -> Unit = onEnded,
    onPrevious: () -> Unit = {},
    // Local songs only: the folder queue as (path, name) pairs. When
    // present the player itself holds the whole queue, so Next /
    // Previous / shuffle / auto-next keep working after Back hands
    // the player to the notification service (the screen, and its
    // callbacks, are gone by then).
    localAudioQueue: List<Pair<String, String>> = emptyList(),
    // Cloud songs: the whole list as queue tracks, held by the player
    // itself like the local queue, so Next / auto-next keep working
    // from the notification after Back (pager callbacks die with the
    // screen). Parted/encrypted songs are excluded by the caller.
    cloudAudioQueue: List<CloudAudioTrack> = emptyList(),
    // Play-next-automatically (and its Pro gate) decided by the caller.
    autoAdvanceQueue: Boolean = false,
    onQueueTrackChanged: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val endedCallback by rememberUpdatedState(onEnded)
    val activePage by rememberUpdatedState(isActivePage)
    val notifyControls by rememberUpdatedState(onControlsVisibilityChanged)
    val audioLanguage by rememberUpdatedState(preferredAudioLanguage)
    val subtitleLanguage by rememberUpdatedState(preferredSubtitleLanguage)

    val isLocalAudio = (content as? PreviewContent.LocalMedia)?.isAudio == true
    val isAudioContentNow = when (content) {
        is PreviewContent.LocalMedia -> content.isAudio
        is PreviewContent.StreamedMedia -> content.isAudio
        else -> false
    }
    val localQueueMode = isLocalAudio && localAudioQueue.isNotEmpty()
    val cloudQueueMode = isAudioContentNow && cloudAudioQueue.size > 1 &&
        cloudAudioQueue.any { it.fileId == fileId }
    val queueMode = localQueueMode || cloudQueueMode
    val cloudQueueKey = if (cloudQueueMode) {
        cloudAudioQueue.joinToString(",") { it.fileId }
    } else {
        null
    }
    // In queue mode the same player survives track changes: keying the
    // holder on content recreated (and restarted) the player on every
    // Next, and after Back there was no screen left to recreate it.
    // The cloud queue player is shared through the session, because
    // auto-next moves the pager and the new page composes a fresh
    // MediaPlayer that must adopt the playing player, not restart it.
    val holderKey: Any = when {
        localQueueMode -> "local-audio-queue"
        cloudQueueMode -> "cloud-audio-queue"
        else -> content
    }
    val holder = remember(holderKey) {
        mutableStateOf<ExoPlayer?>(
            if (cloudQueueMode && session.queueKey == cloudQueueKey) {
                session.queuePlayer
            } else {
                null
            }
        )
    }
    val player = holder.value
    // Cover art / artist resolved before the player is built, so the
    // media session (and therefore the notification) has them from the
    // first post instead of only a bare file name.
    val artworkHolder = remember(holderKey) { mutableStateOf<ByteArray?>(null) }
    val artistHolder = remember(holderKey) { mutableStateOf<String?>(null) }
    val thumbnailStore = koinInject<ThumbnailStore>()
    val failedDecoders = remember(holderKey) { mutableSetOf<String>() }

    LaunchedEffect(holder, isActivePage) {
        if (!isActivePage || holder.value != null) return@LaunchedEffect
        // A queue player from a different list must not keep playing
        // under this screen.
        if (cloudQueueMode && session.queuePlayer != null &&
            session.queueKey != cloudQueueKey
        ) {
            com.drdisagree.teledrive.core.media.AudioPlaybackService
                .detach(context, session.queuePlayer)
            session.queuePlayer?.release()
            session.queuePlayer = null
            session.queueKey = null
        }
        val renderers = DefaultRenderersFactory(context)
            .setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON)
            .setEnableDecoderFallback(true)
            .setMediaCodecSelector { mimeType, requiresSecureDecoder, requiresTunnelingDecoder ->
                MediaCodecSelector.DEFAULT
                    .getDecoderInfos(mimeType, requiresSecureDecoder, requiresTunnelingDecoder)
                    .filterNot { it.name in failedDecoders }
            }
        val loadControl = DefaultLoadControl.Builder()
            .setTargetBufferBytes(MAX_BUFFER_BYTES)
            .build()
        val builder = ExoPlayer.Builder(context, renderers).setLoadControl(loadControl)
            // Explicit audio focus: another app's call/video pauses or
            // ducks the song instead of playing over it, and unplugging
            // headphones pauses instead of blasting the speaker.
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(
                        if (isLocalAudio || (content as? PreviewContent.StreamedMedia)?.isAudio == true)
                            C.AUDIO_CONTENT_TYPE_MUSIC
                        else C.AUDIO_CONTENT_TYPE_MOVIE
                    )
                    .build(),
                /* handleAudioFocus = */ true
            )
            .setHandleAudioBecomingNoisy(true)
        // Notification metadata: clean title (no ".mp3"), artist and
        // cover art. Local songs read their embedded tags/art; cloud
        // songs use the already-cached Telegram thumbnail, capped so a
        // slow thumbnail fetch can never hold up playback. Artwork is
        // shrunk before it goes into the session: multi-megabyte
        // embedded covers overflow the binder transaction to SystemUI
        // and the media notification silently fails to post.
        val isAudioContent = when (content) {
            is PreviewContent.LocalMedia -> content.isAudio
            is PreviewContent.StreamedMedia -> content.isAudio
            else -> false
        }
        var tagTitle: String? = null
        var tagArtist: String? = null
        var tagAlbum: String? = null
        var artwork: ByteArray? = null
        if (isAudioContent) {
            when (content) {
                is PreviewContent.LocalMedia -> {
                    val tags = withContext(Dispatchers.IO) {
                        extractLocalAudioTags(content.path)
                    }
                    tagTitle = tags.title
                    tagArtist = tags.artist
                    tagAlbum = tags.album
                    artwork = tags.artwork
                }

                is PreviewContent.StreamedMedia -> {
                    artwork = withTimeoutOrNull(ARTWORK_TIMEOUT_MS) {
                        withContext(Dispatchers.IO) {
                            runCatching { thumbnailStore.thumbnailBytes(fileId) }
                                .getOrNull()
                        }
                    }?.let(::shrinkArtwork)
                }

                else -> Unit
            }
        }
        artworkHolder.value = artwork
        artistHolder.value = tagArtist
        val mediaMetadata = if (isAudioContent) {
            MediaMetadata.Builder()
                // Embedded title when the song has one, else the file
                // name without its audio extension: this is the name
                // the lock screen and notification show.
                .setTitle(tagTitle ?: cleanAudioTitle(title))
                .setArtist(tagArtist ?: "Megh Drive")
                .setAlbumTitle(tagAlbum ?: "Megh Drive")
                .apply {
                    artwork?.let {
                        setArtworkData(it, MediaMetadata.PICTURE_TYPE_FRONT_COVER)
                    }
                }
                .build()
        } else {
            MediaMetadata.Builder().setTitle(title).build()
        }
        holder.value = builder.build().apply {
            trackSelectionParameters = trackSelectionParameters.buildUpon()
                .setPreferredAudioLanguage(audioLanguage.ifEmpty { null })
                .setPreferredTextLanguage(subtitleLanguage.ifEmpty { null })
                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, subtitleLanguage.isEmpty())
                .build()
            if (cloudQueueMode) {
                val sources = cloudAudioQueue.map { track ->
                    val item = MediaItem.Builder()
                        .setMediaId(track.fileId)
                        .setUri(
                            track.localPath?.let { Uri.fromFile(File(it)) }
                                ?: Uri.parse("telegram://stream/" + track.fileId)
                        )
                        .setMediaMetadata(
                            if (track.fileId == fileId) {
                                mediaMetadata
                            } else {
                                MediaMetadata.Builder()
                                    .setTitle(cleanAudioTitle(track.name))
                                    .setArtist("Megh Drive")
                                    .setAlbumTitle("Megh Drive")
                                    .build()
                            }
                        )
                        .build()
                    val factory = if (track.localPath != null) {
                        androidx.media3.datasource.DefaultDataSource.Factory(context)
                    } else {
                        dataSourceFactory.create(track.remoteFileId ?: "")
                    }
                    ProgressiveMediaSource.Factory(factory).createMediaSource(item)
                }
                setMediaSources(
                    sources,
                    cloudAudioQueue.indexOfFirst { it.fileId == fileId },
                    0L
                )
            } else when (content) {
                is PreviewContent.LocalMedia -> {
                    if (localQueueMode && localAudioQueue.size > 1 &&
                        localAudioQueue.any { it.first == content.path }
                    ) {
                        val items = localAudioQueue.map { (path, name) ->
                            if (path == content.path) {
                                MediaItem.Builder()
                                    .setMediaId(path)
                                    .setUri(Uri.fromFile(File(path)))
                                    .setMediaMetadata(mediaMetadata)
                                    .build()
                            } else {
                                queueMediaItem(path, name)
                            }
                        }
                        setMediaItems(
                            items,
                            localAudioQueue.indexOfFirst { it.first == content.path },
                            0L
                        )
                    } else {
                        setMediaItem(
                            MediaItem.Builder()
                                .setMediaId(content.path)
                                .setUri(Uri.fromFile(File(content.path)))
                                .setMediaMetadata(mediaMetadata)
                                .build()
                        )
                    }
                }

                is PreviewContent.StreamedMedia -> {
                    val factory = if (content.parts.isNotEmpty()) {
                        dataSourceFactory.createParted(
                            parts = content.parts,
                            encrypted = content.encrypted
                        )
                    } else {
                        dataSourceFactory.create(content.remoteFileId)
                    }
                    val source = ProgressiveMediaSource.Factory(factory)
                        .createMediaSource(
                            MediaItem.Builder().setUri("telegram://stream")
                                .setMediaMetadata(mediaMetadata)
                                .build()
                        )
                    setMediaSource(source)
                }

                else -> Unit
            }
            prepare()
            playWhenReady = true
        }
        if (cloudQueueMode) {
            session.queuePlayer = holder.value
            session.queueKey = cloudQueueKey
        }
    }

    // Latest values for the dispose decision below (Back vs swipe).
    val disposeAudioOnly by rememberUpdatedState(
        when (content) {
            is PreviewContent.LocalMedia -> content.isAudio
            is PreviewContent.StreamedMedia -> content.isAudio
            else -> false
        }
    )
    val disposeBackground by rememberUpdatedState(allowBackgroundPlayback)
    val disposeActive by rememberUpdatedState(isActivePage)
    val disposeCloudQueue by rememberUpdatedState(cloudQueueMode)
    DisposableEffect(holder) {
        onDispose {
            val leaving = holder.value
            // Shared cloud-queue player: a neighbouring pager page
            // disposing must not release the playing page's player.
            // Only the active page hands it to the service (Back) or
            // releases it.
            if (disposeCloudQueue && !disposeActive) return@onDispose
            if (disposeAudioOnly && disposeBackground && disposeActive &&
                leaving != null &&
                leaving.playbackState != Player.STATE_ENDED &&
                leaving.playbackState != Player.STATE_IDLE
            ) {
                // Back from the player: hand the song to the service.
                // It keeps playing with notification controls only
                // (no mini player); notification pause keeps the
                // notification, swipe/recents-kill stops it.
                com.drdisagree.teledrive.core.media.AudioPlaybackService
                    .adopt(leaving)
            } else {
                // Only detach our own player: a neighbouring pager page
                // being disposed must not kill the playing page's
                // service/notification.
                com.drdisagree.teledrive.core.media.AudioPlaybackService.detach(
                    context, leaving
                )
                leaving?.release()
            }
        }
    }

    var wasPlayingBeforeInactive by remember(holder) { mutableStateOf(false) }
    DisposableEffect(player, isActivePage) {
        if (!isActivePage && queueMode) {
            // Queue player is shared across pages; the next page (or
            // the notification) owns it now. Pausing here killed
            // auto-next the moment the pager moved.
        } else if (!isActivePage) {
            wasPlayingBeforeInactive = player?.isPlaying == true
            player?.pause()
        } else if (wasPlayingBeforeInactive) {
            player?.play()
        }
        onDispose { }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    val audioOnlyRef = rememberUpdatedState(
        when (content) {
            is PreviewContent.LocalMedia -> content.isAudio
            is PreviewContent.StreamedMedia -> content.isAudio
            else -> false
        }
    )
    val backgroundAllowed by rememberUpdatedState(allowBackgroundPlayback)
    val currentPlayer by rememberUpdatedState(player)
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            // Leaving the app: audio keeps playing only when Background
            // playback is on; video always pauses.
            if (event == Lifecycle.Event.ON_STOP &&
                (!backgroundAllowed || !audioOnlyRef.value)
            ) {
                currentPlayer?.pause()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val audioOnly = when (content) {
        is PreviewContent.LocalMedia -> content.isAudio
        is PreviewContent.StreamedMedia -> content.isAudio
        else -> false
    }

    val queueModeRef = rememberUpdatedState(queueMode)
    val autoAdvanceRef = rememberUpdatedState(autoAdvanceQueue)
    val queueTrackCallback = rememberUpdatedState(onQueueTrackChanged)
    var currentMediaId by remember(holderKey) { mutableStateOf<String?>(null) }

    // The folder scan lands after the player is built: insert the rest
    // of the queue around the playing song without interrupting it.
    LaunchedEffect(player, localAudioQueue) {
        val current = player ?: return@LaunchedEffect
        if (!localQueueMode || localAudioQueue.size < 2) return@LaunchedEffect
        if (current.mediaItemCount != 1) return@LaunchedEffect
        val currentId = current.currentMediaItem?.mediaId ?: return@LaunchedEffect
        val index = localAudioQueue.indexOfFirst { it.first == currentId }
        if (index < 0) return@LaunchedEffect
        val before = localAudioQueue.subList(0, index)
            .map { (path, name) -> queueMediaItem(path, name) }
        val after = localAudioQueue.subList(index + 1, localAudioQueue.size)
            .map { (path, name) -> queueMediaItem(path, name) }
        if (before.isNotEmpty()) current.addMediaItems(0, before)
        if (after.isNotEmpty()) current.addMediaItems(after)
    }

    // Auto-next is the caller's setting (with its Pro gate): when off,
    // the player pauses at the end of each song instead of advancing.
    // Repeat-one still repeats.
    LaunchedEffect(player, queueMode, autoAdvanceQueue) {
        val current = player ?: return@LaunchedEffect
        current.setPauseAtEndOfMediaItems(
            queueMode && !autoAdvanceQueue &&
                current.repeatMode != Player.REPEAT_MODE_ONE
        )
    }

    // Neighbouring songs get their embedded artist/cover before they
    // play, so the notification and lock screen are right on Next and
    // on auto-next, not just for the first song.
    val enrichedQueueItems = remember(holderKey) { mutableSetOf<String>() }
    LaunchedEffect(player, currentMediaId, localAudioQueue) {
        val current = player ?: return@LaunchedEffect
        if (!localQueueMode || localAudioQueue.size < 2) return@LaunchedEffect
        if (current.mediaItemCount != localAudioQueue.size) return@LaunchedEffect
        val playingId = currentMediaId ?: current.currentMediaItem?.mediaId
        val index = localAudioQueue.indexOfFirst { it.first == playingId }
        if (index < 0) return@LaunchedEffect
        for (neighbour in listOf(index - 1, index + 1)) {
            if (neighbour !in localAudioQueue.indices) continue
            val (path, name) = localAudioQueue[neighbour]
            if (!enrichedQueueItems.add(path)) continue
            val tags = withContext(Dispatchers.IO) { extractLocalAudioTags(path) }
            // Still the same queue and not the playing item: replacing
            // a non-current item never interrupts playback.
            if (current.mediaItemCount != localAudioQueue.size) continue
            if (current.currentMediaItemIndex == neighbour) continue
            if (current.getMediaItemAt(neighbour).mediaId != path) continue
            current.replaceMediaItem(
                neighbour,
                MediaItem.Builder()
                    .setMediaId(path)
                    .setUri(Uri.fromFile(File(path)))
                    .setMediaMetadata(
                        MediaMetadata.Builder()
                            .setTitle(tags.title ?: cleanAudioTitle(name))
                            .setArtist(tags.artist ?: "Megh Drive")
                            .setAlbumTitle(tags.album ?: "Megh Drive")
                            .apply {
                                tags.artwork?.let {
                                    setArtworkData(
                                        it,
                                        MediaMetadata.PICTURE_TYPE_FRONT_COVER
                                    )
                                }
                            }
                            .build()
                    )
                    .build()
            )
        }
    }

    // Next/Previous inside the queue (shuffle order included, wrapping
    // at the ends like before). Returns false when there is no queue,
    // so the caller's own track jump still runs. The lambda handed to
    // the notification service captures the player itself, so it keeps
    // working after Back removes this screen.
    fun jumpQueue(direction: Int): Boolean {
        val current = player ?: return false
        if (!queueMode || current.mediaItemCount < 2) return false
        val target = if (direction > 0) {
            current.nextMediaItemIndex
        } else {
            current.previousMediaItemIndex
        }
        if (target >= 0) {
            current.seekTo(target, 0L)
        } else {
            current.seekTo(
                if (direction > 0) 0 else current.mediaItemCount - 1,
                0L
            )
        }
        current.play()
        return true
    }

    // Audio keeps playing in the background with notification controls
    // (previous/play/pause/next) when Background playback is on.
    // Only the ACTIVE page may attach/detach: the pager also composes the
    // neighbouring pages (player == null there), and their unconditional
    // detach used to stop the service the moment a song opened, so the
    // notification never appeared and background playback died.
    val nextCallback by rememberUpdatedState(onNext)
    val previousCallback by rememberUpdatedState(onPrevious)
    // Notifications are asked once, upfront with every other
    // permission; playing a song never re-asks.
    LaunchedEffect(player, audioOnly, allowBackgroundPlayback, isActivePage, title) {
        if (!audioOnly || player == null) return@LaunchedEffect
        when {
            isActivePage && allowBackgroundPlayback -> {
                com.drdisagree.teledrive.core.media.AudioPlaybackService.attach(
                    context, player, title,
                    next = { if (!jumpQueue(1)) nextCallback() },
                    previous = { if (!jumpQueue(-1)) previousCallback() },
                    artist = artistHolder.value,
                    artwork = artworkHolder.value
                )
            }
            isActivePage ->
                com.drdisagree.teledrive.core.media.AudioPlaybackService.detach(context, player)
            else -> {
                if (queueMode) return@LaunchedEffect
                // Swiped away: give the next audio page a moment to attach
                // (then this detach is a no-op); if the user landed on a
                // photo/video instead, our paused player leaves the service.
                delay(600.milliseconds)
                com.drdisagree.teledrive.core.media.AudioPlaybackService.detach(context, player)
            }
        }
    }
    // Audio chrome never hides: tapping used to toggle it, collapsing the
    // controls column and shifting the cover/lower options. Restore it if a
    // previous photo/video page hid it.
    LaunchedEffect(isActivePage, audioOnly) {
        if (isActivePage && audioOnly) notifyControls(true)
    }
    var interactionTick by remember { mutableIntStateOf(0) }
    var locked by remember(holderKey) { mutableStateOf(false) }
    var lockHintVisible by remember(holderKey) { mutableStateOf(false) }
    val visibleControls by rememberUpdatedState(controlsVisible)
    var resizeMode by session::resizeMode
    LaunchedEffect(player) { player?.setPlaybackSpeed(session.speed) }
    var playing by remember(player) { mutableStateOf(player?.isPlaying == true) }
    var sized by remember(player) { mutableStateOf((player?.videoSize?.width ?: 0) > 0) }
    var videoRatio by remember(player) {
        mutableStateOf(player?.videoSize?.toRational())
    }
    var decoderFailed by remember(player) { mutableStateOf(false) }
    var playbackFailed by remember(player) { mutableStateOf(false) }

    // Consecutive broken songs skipped in queue mode; reset whenever
    // a song actually plays, so a queue of broken files stops instead
    // of looping forever.
    val errorStreak = remember(holderKey) { mutableIntStateOf(0) }
    DisposableEffect(player) {
        if (player == null) return@DisposableEffect onDispose { }
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                playing = isPlaying
                if (isPlaying) errorStreak.intValue = 0
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                // In queue mode the player advances by itself; ENDED is
                // only the last song, where there is nothing to jump to.
                if (playbackState == Player.STATE_ENDED && activePage &&
                    !queueModeRef.value
                ) {
                    endedCallback()
                }
            }

            override fun onMediaItemTransition(
                mediaItem: MediaItem?,
                reason: Int
            ) {
                currentMediaId = mediaItem?.mediaId
                if (queueModeRef.value) {
                    mediaItem?.mediaId?.let { queueTrackCallback.value(it) }
                }
            }

            override fun onRepeatModeChanged(repeatMode: Int) {
                player.setPauseAtEndOfMediaItems(
                    queueModeRef.value && !autoAdvanceRef.value &&
                        repeatMode != Player.REPEAT_MODE_ONE
                )
            }

            override fun onVideoSizeChanged(videoSize: VideoSize) {
                sized = videoSize.width > 0 && videoSize.height > 0
                videoRatio = videoSize.toRational()
            }

            override fun onTracksChanged(tracks: Tracks) {
                if (tracks.containsType(C.TRACK_TYPE_VIDEO) &&
                    !tracks.isTypeSupported(C.TRACK_TYPE_VIDEO, true)
                ) {
                    player.pause()
                    decoderFailed = true
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                SafeLog.w(TAG, "Playback error ${error.errorCodeName}", error)
                // A broken song must not stop the queue: skip to the
                // next one. The streak cap stops the skip loop when
                // every song in the queue is broken.
                if (queueModeRef.value && player.mediaItemCount > 1 &&
                    errorStreak.intValue < player.mediaItemCount - 1
                ) {
                    errorStreak.intValue++
                    val next = player.nextMediaItemIndex
                    if (next >= 0) {
                        player.seekTo(next, 0L)
                    } else {
                        player.seekTo(0, 0L)
                    }
                    player.prepare()
                    player.play()
                    return
                }
                when (error.errorCode) {
                    PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED -> {
                        decoderFailed = true
                    }

                    PlaybackException.ERROR_CODE_DECODER_INIT_FAILED,
                    PlaybackException.ERROR_CODE_DECODING_FAILED,
                    PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED,
                    PlaybackException.ERROR_CODE_DECODER_QUERY_FAILED -> {
                        val decoder = error.failedDecoderName()
                        if (decoder != null && failedDecoders.add(decoder)) {
                            player.prepare()
                        } else {
                            decoderFailed = true
                        }
                    }

                    else -> playbackFailed = true
                }
            }
        }
        player.addListener(listener)
        onDispose { player.removeListener(listener) }
    }

    LaunchedEffect(controlsVisible, controlsHeld, playing, interactionTick, activePage, audioOnly) {
        if (!controlsVisible || controlsHeld || !playing || !activePage || audioOnly) {
            return@LaunchedEffect
        }
        delay(CONTROLLER_TIMEOUT_MS.milliseconds)
        notifyControls(false)
    }

    LaunchedEffect(locked, lockHintVisible) {
        if (!locked) {
            lockHintVisible = false
            return@LaunchedEffect
        }
        if (!lockHintVisible) return@LaunchedEffect
        delay(CONTROLLER_TIMEOUT_MS.milliseconds)
        lockHintVisible = false
    }

    val pipController = koinInject<PipController>()
    val inPipMode by pipController.inPipMode.collectAsStateWithLifecycle()
    val pipAvailable by pipController.available.collectAsStateWithLifecycle()

    val pipOwner = remember { Any() }
    DisposableEffect(pipController, pipOwner, videoRatio, activePage, audioOnly) {
        pipController.offerVideo(pipOwner, videoRatio.takeIf { activePage && !audioOnly })
        onDispose { pipController.offerVideo(pipOwner, null) }
    }

    val activity = LocalActivity.current
    val glass = LocalLiquidGlass.current
    DisposableEffect(activity, playing, activePage, audioOnly) {
        val window = activity?.window
        val holding = playing && activePage && !audioOnly
        if (holding) window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            if (holding) window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    val darkTheme = MaterialTheme.colorScheme.surface.luminance() < LIGHT_LUMINANCE
    // Video stage is always black (Phone Gallery look), light theme too.
    val stageColor = if (audioOnly) ComposeColor.Transparent else ComposeColor.Black

    val tv = rememberIsTv()
    val stageFocus = remember { FocusRequester() }
    val playFocus = remember { FocusRequester() }
    var focusPlayOnShow by remember { mutableStateOf(false) }
    LaunchedEffect(tv, isActivePage, controlsVisible, player) {
        if (!tv || !isActivePage || player == null) return@LaunchedEffect
        if (!controlsVisible) {
            runCatching { stageFocus.requestFocus() }
        } else if (focusPlayOnShow) {
            focusPlayOnShow = false
            withFrameNanos { }
            runCatching { playFocus.requestFocus() }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(stageColor)
            .focusRequester(stageFocus)
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                interactionTick++
                val current = player ?: return@onPreviewKeyEvent false
                val action = RemoteKeys.playerAction(
                    event.nativeKeyEvent.keyCode,
                    controlsVisible = visibleControls || locked
                ) ?: return@onPreviewKeyEvent false
                when (action) {
                    RemoteAction.TOGGLE_PLAY ->
                        if (current.isPlaying) current.pause() else current.play()

                    RemoteAction.PLAY -> current.play()
                    RemoteAction.PAUSE -> current.pause()
                    RemoteAction.SEEK_BACK -> current.seekTo(
                        (current.currentPosition - SEEK_STEP_MS).coerceAtLeast(0)
                    )

                    RemoteAction.SEEK_FORWARD -> current.seekTo(
                        (current.currentPosition + SEEK_STEP_MS)
                            .coerceAtMost(current.duration.coerceAtLeast(0))
                    )

                    RemoteAction.SHOW_CONTROLS -> {
                        focusPlayOnShow = true
                        notifyControls(true)
                    }
                }
                true
            }
            .focusable()
    ) {
        if (!audioOnly && player != null) {
            key(glass) {
                AndroidView(
                    factory = { viewContext ->
                        createPlayerView(viewContext, glass).apply {
                            useController = false
                            this.player = player
                            setBackgroundColor(Color.TRANSPARENT)
                            setShutterBackgroundColor(Color.TRANSPARENT)
                        }
                    },
                    update = { view ->
                        view.player = player
                        view.resizeMode = when (resizeMode) {
                            PlayerResizeMode.FIT -> AspectRatioFrameLayout.RESIZE_MODE_FIT
                            PlayerResizeMode.ZOOM -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                            PlayerResizeMode.FILL -> AspectRatioFrameLayout.RESIZE_MODE_FILL
                        }
                    },
                    onRelease = { view -> view.player = null },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
        if (!audioOnly && !sized) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(stageColor)
            ) {
                AsyncImage(
                    model = ThumbnailModel(fileId),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
        if (decoderFailed || playbackFailed) {
            Column(
                modifier = Modifier
                    .matchParentSize()
                    .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.6f))
                    .padding(horizontal = 32.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = Icons.Outlined.ErrorOutline,
                    contentDescription = null,
                    modifier = Modifier.size(48.dp),
                    tint = MaterialTheme.colorScheme.error
                )
                Text(
                    text = stringResource(
                        if (decoderFailed) {
                            Res.string.player_codec_unsupported
                        } else {
                            Res.string.player_playback_failed
                        }
                    ),
                    modifier = Modifier.padding(top = 16.dp),
                    style = MaterialTheme.typography.bodyLarge,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (playbackFailed && player != null) {
                    Button(
                        onClick = {
                            playbackFailed = false
                            player.prepare()
                            player.play()
                        },
                        modifier = Modifier.padding(top = 20.dp),
                        shapes = ButtonDefaults.shapes()
                    ) {
                        Text(stringResource(Res.string.common_retry))
                    }
                }
            }
        }
        if (!inPipMode) {
            PlayerGestureArea(
                onTap = {
                    if (locked) {
                        lockHintVisible = !lockHintVisible
                    } else if (!audioOnly) {
                        // Audio: tap changes nothing, layout stays perfectly
                        // still (no chrome/system-bar toggle, no shifting).
                        notifyControls(!visibleControls)
                    }
                },
                onAdjustStart = { if (visibleControls) notifyControls(false) },
                dragEnabled = !locked && !audioOnly,
                chromeVisible = controlsVisible,
                modifier = Modifier.matchParentSize()
            )
        }
        if (player != null && audioOnly && !decoderFailed && !playbackFailed) {
            // Premium v2 audio: cover, title, seek, transport and pills in
            // one flow under the existing top bar (no second header).
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val coverSize = minOf(maxWidth - 56.dp, maxHeight * 0.34f, 252.dp)
                    .coerceAtLeast(150.dp)
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .padding(start = 28.dp, end = 28.dp, top = 70.dp, bottom = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Spacer(Modifier.weight(0.55f))
                    AudioStage(
                        player = player,
                        fallbackTitle = title,
                        coverSize = coverSize
                    )
                    Spacer(Modifier.height(14.dp))
                    PlayerControls(
                        player = player,
                        session = session,
                        visible = !locked && !inPipMode,
                        audioOnly = true,
                        audioInline = true,
                        audioFavorite = audioFavorite,
                        onAudioFavorite = onAudioFavorite,
                        onAudioShare = onAudioShare,
                        onAudioDownload = onAudioDownload,
                        audioDownloadEnabled = audioDownloadEnabled,
                        resizeMode = resizeMode,
                        onCycleResizeMode = { resizeMode = resizeMode.next() },
                        onInteraction = { interactionTick++ },
                        onPreferredAudioLanguage = onPreferredAudioLanguage,
                        onPreferredSubtitleLanguage = onPreferredSubtitleLanguage,
                        onPreviousTrack = { if (!jumpQueue(-1)) previousCallback() },
                        onNextTrack = { if (!jumpQueue(1)) nextCallback() },
                        playFocusRequester = playFocus,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.weight(0.45f))
                }
            }
        } else if (player != null) {
            PlayerControls(
                player = player,
                session = session,
                visible = controlsVisible &&
                        !locked &&
                        !inPipMode &&
                        !decoderFailed &&
                        !playbackFailed,
                audioOnly = audioOnly,
                resizeMode = resizeMode,
                onCycleResizeMode = { resizeMode = resizeMode.next() },
                onInteraction = { interactionTick++ },
                onEnterPip = activity
                    ?.takeIf { pipAvailable }
                    ?.let { host -> { pipController.enter(host) } },
                onLock = {
                    locked = true
                    lockHintVisible = true
                    notifyControls(false)
                },
                onPreferredAudioLanguage = onPreferredAudioLanguage,
                onPreferredSubtitleLanguage = onPreferredSubtitleLanguage,
                playFocusRequester = playFocus
            )
        }
        if (locked) {
            AnimatedVisibility(
                visible = lockHintVisible,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .navigationBarsPadding()
                    .padding(start = 24.dp)
            ) {
                FilledIconButton(
                    onClick = {
                        locked = false
                        lockHintVisible = false
                        notifyControls(true)
                    },
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = ComposeColor.Black.copy(alpha = LOCK_ALPHA),
                        contentColor = ComposeColor.White
                    )
                ) {
                    Icon(
                        imageVector = Icons.Filled.LockOpen,
                        contentDescription = stringResource(Res.string.player_unlock_controls)
                    )
                }
            }
        }
    }
}

/**
 * Premium v2 audio stage: large rounded blue-to-purple gradient cover with
 * soft circles, white music note and equalizer bars (animated while playing),
 * bold centered title and a muted artist/album/format subtitle. Embedded
 * cover art replaces the gradient when present; the equalizer stays.
 */
@Composable
private fun AudioStage(player: Player, fallbackTitle: String, coverSize: Dp) {
    var metadata by remember(player) { mutableStateOf(player.mediaMetadata) }
    var playing by remember(player) { mutableStateOf(player.isPlaying) }

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onMediaMetadataChanged(mediaMetadata: MediaMetadata) {
                metadata = mediaMetadata
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                playing = isPlaying
            }
        }
        player.addListener(listener)
        onDispose { player.removeListener(listener) }
    }

    val artwork = remember(metadata) {
        metadata.artworkData?.let { bytes ->
            runCatching {
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
            }.getOrNull()
        }
    }
    val format = fallbackTitle.substringAfterLast('.', "")
        .takeIf { it.lowercase() in AUDIO_EXTENSIONS }?.uppercase()
    val artist = metadata.artist?.toString()?.takeIf { it.isNotBlank() }
    val album = metadata.albumTitle?.toString()?.takeIf { it.isNotBlank() }
    val subtitle = listOfNotNull(
        artist,
        album,
        if (artist == null && album == null) tr("Megh Drive") else null,
        format
    ).joinToString(" \u2022 ")
    val displayTitle = metadata.title?.toString()?.takeIf { it.isNotBlank() }
        ?: cleanAudioTitle(fallbackTitle)

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .size(coverSize)
                .shadow(18.dp, RoundedCornerShape(24.dp))
                .clip(RoundedCornerShape(24.dp))
                .background(
                    Brush.linearGradient(
                        listOf(ComposeColor(0xFF2F6BFF), ComposeColor(0xFF7C3AED))
                    )
                )
        ) {
            if (artwork != null) {
                Image(
                    bitmap = artwork,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    ComposeColor.Transparent,
                                    ComposeColor.Black.copy(alpha = 0.35f)
                                )
                            )
                        )
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(coverSize * 0.72f)
                        .offset(x = coverSize * 0.42f, y = -coverSize * 0.28f)
                        .clip(CircleShape)
                        .background(ComposeColor.White.copy(alpha = 0.16f))
                )
                Box(
                    modifier = Modifier
                        .size(coverSize * 0.62f)
                        .offset(x = -coverSize * 0.24f, y = coverSize * 0.55f)
                        .clip(CircleShape)
                        .background(ComposeColor.White.copy(alpha = 0.14f))
                )
                Icon(
                    imageVector = Icons.Filled.MusicNote,
                    contentDescription = null,
                    tint = ComposeColor.White,
                    modifier = Modifier
                        .size(coverSize * 0.36f)
                        .align(Alignment.Center)
                        .offset(y = -coverSize * 0.06f)
                )
            }
            EqualizerBars(
                playing = playing,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 18.dp)
            )
        }
        Text(
            text = displayTitle,
            fontSize = 17.sp,
            lineHeight = 21.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            // Fixed two-line space: a one-line title (or metadata arriving
            // late) must not move the controls below.
            modifier = Modifier.padding(top = 18.dp).height(42.dp)
        )
        Text(
            text = subtitle,
            fontSize = 12.6.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 4.dp).height(18.dp)
        )
    }
}

@Composable
private fun EqualizerBars(playing: Boolean, modifier: Modifier = Modifier) {
    val resting = listOf(0.35f, 0.75f, 0.5f, 1f, 0.6f, 0.85f, 0.4f)
    val fractions: List<Float> = if (playing) {
        val transition = rememberInfiniteTransition(label = "equalizer")
        resting.mapIndexed { index, rest ->
            val animated by transition.animateFloat(
                initialValue = rest * 0.45f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 420 + index * 55),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "bar$index"
            )
            animated
        }
    } else {
        resting
    }
    Row(
        modifier = modifier.height(24.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        fractions.forEach { fraction ->
            Box(
                modifier = Modifier
                    .width(5.dp)
                    .height((6 + 16 * fraction).dp)
                    .clip(CircleShape)
                    .background(ComposeColor.White)
            )
        }
    }
}

private fun VideoSize.toRational(): Rational? =
    if (width > 0 && height > 0) Rational(width, height) else null

private const val TAG = "MediaPlayer"
private const val CONTROLLER_TIMEOUT_MS = 3_000L
private const val SEEK_STEP_MS = 10_000L
private const val MAX_BUFFER_BYTES = 32 * 1024 * 1024
private const val LOCK_ALPHA = 0.7f
private const val LIGHT_LUMINANCE = 0.5f


@OptIn(UnstableApi::class)
private fun PlaybackException.failedDecoderName(): String? =
    generateSequence<Throwable>(this) { it.cause }
        .firstNotNullOfOrNull { cause ->
            when (cause) {
                is MediaCodecRenderer.DecoderInitializationException -> cause.codecInfo?.name
                is MediaCodecDecoderException -> cause.codecInfo?.name
                else -> null
            }
        }

private class LocalAudioTags(
    val title: String?,
    val artist: String?,
    val album: String?,
    val artwork: ByteArray?
)

private val AUDIO_EXTENSIONS = setOf(
    "mp3", "m4a", "m4b", "flac", "wav", "wave", "ogg", "oga", "opus",
    "aac", "amr", "awb", "mid", "midi", "wma", "aif", "aiff", "alac",
    "mp4", "3gp", "3gpp", "caf", "dsf", "dff", "ape", "mpc", "wv"
)

/**
 * Song name for the player, notification and lock screen: only a real
 * audio extension is stripped. "Mr. Brightside" and "Vol.1" keep their
 * full name instead of being cut at the last dot.
 */
private fun cleanAudioTitle(name: String): String {
    val extension = name.substringAfterLast('.', "")
    val cleaned = if (extension.lowercase() in AUDIO_EXTENSIONS) {
        name.dropLast(extension.length + 1)
    } else {
        name
    }
    return cleaned.ifBlank { name }
}

/** A queued song before its embedded tags are read. */
private fun queueMediaItem(path: String, name: String): MediaItem =
    MediaItem.Builder()
        .setMediaId(path)
        .setUri(Uri.fromFile(File(path)))
        .setMediaMetadata(
            MediaMetadata.Builder()
                .setTitle(cleanAudioTitle(name))
                .setArtist("Megh Drive")
                .setAlbumTitle("Megh Drive")
                .build()
        )
        .build()

/** Embedded artist/album/cover of a local song; all optional. */
private fun extractLocalAudioTags(path: String): LocalAudioTags {
    val retriever = MediaMetadataRetriever()
    return try {
        retriever.setDataSource(path)
        LocalAudioTags(
            title = retriever
                .extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
                ?.takeIf { it.isNotBlank() },
            artist = retriever
                .extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
                ?.takeIf { it.isNotBlank() },
            album = retriever
                .extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)
                ?.takeIf { it.isNotBlank() },
            artwork = retriever.embeddedPicture?.let(::shrinkArtwork)
        )
    } catch (error: Exception) {
        LocalAudioTags(null, null, null, null)
    } finally {
        runCatching { retriever.release() }
    }
}

/**
 * Downscales cover art to at most [ARTWORK_MAX_EDGE]px JPEG. Raw
 * embedded covers can be several megabytes; putting those in the media
 * session metadata overflows the binder transaction to SystemUI and
 * the notification (and lock-screen controls) silently never post.
 */
private fun shrinkArtwork(bytes: ByteArray): ByteArray? {
    if (bytes.isEmpty()) return null
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
        return bytes.takeIf { it.size <= ARTWORK_MAX_BYTES }
    }
    var sample = 1
    while (bounds.outWidth / (sample * 2) >= ARTWORK_MAX_EDGE &&
        bounds.outHeight / (sample * 2) >= ARTWORK_MAX_EDGE
    ) {
        sample *= 2
    }
    val decoded = BitmapFactory.decodeByteArray(
        bytes,
        0,
        bytes.size,
        BitmapFactory.Options().apply { inSampleSize = sample }
    ) ?: return bytes.takeIf { it.size <= ARTWORK_MAX_BYTES }
    val scaled = if (decoded.width > ARTWORK_MAX_EDGE ||
        decoded.height > ARTWORK_MAX_EDGE
    ) {
        val scale = ARTWORK_MAX_EDGE.toFloat() /
            maxOf(decoded.width, decoded.height)
        Bitmap.createScaledBitmap(
            decoded,
            (decoded.width * scale).toInt().coerceAtLeast(1),
            (decoded.height * scale).toInt().coerceAtLeast(1),
            true
        )
    } else {
        decoded
    }
    val output = ByteArrayOutputStream()
    val compressed = scaled.compress(Bitmap.CompressFormat.JPEG, 82, output)
    if (scaled !== decoded) scaled.recycle()
    decoded.recycle()
    return if (compressed) output.toByteArray() else null
}

private const val ARTWORK_TIMEOUT_MS = 900L
private const val ARTWORK_MAX_EDGE = 512
private const val ARTWORK_MAX_BYTES = 300 * 1024

private fun createPlayerView(context: Context, textureSurface: Boolean): PlayerView =
    if (textureSurface) {
        LayoutInflater.from(context).inflate(R.layout.texture_player_view, null) as PlayerView
    } else {
        PlayerView(context)
    }


/** One cloud song in the player's own queue (see MediaPlayer). */
data class CloudAudioTrack(
    val fileId: String,
    val name: String,
    val remoteFileId: String?,
    val localPath: String?
)
