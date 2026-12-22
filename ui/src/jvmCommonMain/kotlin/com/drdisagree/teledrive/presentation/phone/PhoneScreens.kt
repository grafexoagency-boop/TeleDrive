package com.drdisagree.teledrive.presentation.phone

import com.drdisagree.teledrive.presentation.common.trf

import com.drdisagree.teledrive.presentation.common.tr
import com.drdisagree.teledrive.presentation.gochao.GRoundIcon

import com.drdisagree.teledrive.presentation.gochao.progressColor

import com.drdisagree.teledrive.presentation.gochao.gClickable

import com.drdisagree.teledrive.presentation.gochao.tr
import com.drdisagree.teledrive.presentation.gochao.gCount
import com.drdisagree.teledrive.presentation.gochao.gGreeting
import com.drdisagree.teledrive.presentation.gochao.G
import com.drdisagree.teledrive.presentation.gochao.GText
import com.drdisagree.teledrive.presentation.gochao.GInfoCard
import com.drdisagree.teledrive.presentation.gochao.GIcons
import com.drdisagree.teledrive.presentation.gochao.GSegment
import com.drdisagree.teledrive.presentation.gochao.GCategory
import com.drdisagree.teledrive.presentation.gochao.GCloudConnectContent
import com.drdisagree.teledrive.presentation.gochao.GPhoneBarCard
import com.drdisagree.teledrive.presentation.gochao.GPhoneMiniCard
import com.drdisagree.teledrive.presentation.gochao.GPhoneRingCard
import com.drdisagree.teledrive.presentation.gochao.PhoneFilesLayout
import com.drdisagree.teledrive.presentation.gochao.GuestHomeLayout
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.SdStorage
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.drdisagree.teledrive.core.update.AppLinks
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.drdisagree.teledrive.presentation.home.OwnerNoticeCard
import com.drdisagree.teledrive.presentation.pro.ProRepository
import org.koin.compose.koinInject
import com.drdisagree.teledrive.presentation.common.Formatters
import com.drdisagree.teledrive.presentation.navigation.LocalBottomBarInset
import com.drdisagree.teledrive.presentation.platform.LocalPhoneStorage
import com.drdisagree.teledrive.presentation.platform.LocalPlatformScreens
import com.drdisagree.teledrive.presentation.platform.effectiveMimeType
import com.drdisagree.teledrive.presentation.platform.opensInAppViewer
import com.drdisagree.teledrive.presentation.platform.PhoneCategory
import com.drdisagree.teledrive.presentation.platform.PhoneFile
import com.drdisagree.teledrive.presentation.platform.PhoneSummary
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import com.drdisagree.teledrive.presentation.gallery.rememberPhoneOfflinePaths
import com.drdisagree.teledrive.presentation.gallery.setPhoneOffline
import com.drdisagree.teledrive.resources.Res
import com.drdisagree.teledrive.resources.common_make_available_offline
import com.drdisagree.teledrive.resources.common_remove_from_offline
import kotlinx.coroutines.launch
import com.drdisagree.teledrive.resources.common_back
import com.drdisagree.teledrive.resources.gphone_access_body
import com.drdisagree.teledrive.resources.gphone_access_button
import com.drdisagree.teledrive.resources.gphone_access_title
import com.drdisagree.teledrive.resources.gphone_almost_full
import com.drdisagree.teledrive.resources.gphone_cat_apks
import com.drdisagree.teledrive.resources.gphone_cat_audio
import com.drdisagree.teledrive.resources.gphone_cat_documents
import com.drdisagree.teledrive.resources.gphone_cat_downloads
import com.drdisagree.teledrive.resources.gphone_cat_images
import com.drdisagree.teledrive.resources.gphone_cat_other
import com.drdisagree.teledrive.resources.gphone_cat_videos
import com.drdisagree.teledrive.resources.gphone_cat_whatsapp
import com.drdisagree.teledrive.resources.gphone_categories_title
import com.drdisagree.teledrive.resources.gphone_cloud_benefit_1
import com.drdisagree.teledrive.resources.gphone_cloud_benefit_2
import com.drdisagree.teledrive.resources.gphone_cloud_benefit_3
import com.drdisagree.teledrive.resources.gphone_cloud_body
import com.drdisagree.teledrive.resources.gphone_cloud_button
import com.drdisagree.teledrive.resources.gphone_cloud_title
import com.drdisagree.teledrive.resources.gphone_connect_body
import com.drdisagree.teledrive.resources.gphone_connect_title
import com.drdisagree.teledrive.resources.gphone_count_files
import com.drdisagree.teledrive.resources.gphone_empty
import com.drdisagree.teledrive.resources.gphone_evening
import com.drdisagree.teledrive.resources.gphone_free_space
import com.drdisagree.teledrive.resources.gphone_largest
import com.drdisagree.teledrive.resources.gphone_largest_subtitle
import com.drdisagree.teledrive.resources.gphone_morning
import com.drdisagree.teledrive.resources.gphone_night
import com.drdisagree.teledrive.resources.gphone_noon
import com.drdisagree.teledrive.resources.gphone_of_total
import com.drdisagree.teledrive.resources.gphone_storage_title
import com.drdisagree.teledrive.resources.gphone_tile_cloud
import com.drdisagree.teledrive.resources.gphone_tile_files
import com.drdisagree.teledrive.resources.gphone_tile_largest
import com.drdisagree.teledrive.resources.gphone_tile_whatsapp
import com.drdisagree.teledrive.resources.gphone_title_files
import com.drdisagree.teledrive.resources.gphone_unavailable
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import java.util.Calendar
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.ui.unit.sp


/** Category shown for "largest files" in the category screen. */
const val LARGEST_FILES = "LARGEST"

/** Cards composed per page on a phone category screen, same as Phone Gallery. */
private const val PHONE_CATEGORY_PAGE = 600
const val SYSTEM_APPS = "SYSTEM"

internal val PhoneCategory.label: StringResource
    get() = when (this) {
        PhoneCategory.IMAGES -> Res.string.gphone_cat_images
        PhoneCategory.VIDEOS -> Res.string.gphone_cat_videos
        PhoneCategory.AUDIO -> Res.string.gphone_cat_audio
        PhoneCategory.DOCUMENTS -> Res.string.gphone_cat_documents
        PhoneCategory.WHATSAPP -> Res.string.gphone_cat_whatsapp
        PhoneCategory.APKS -> Res.string.gphone_cat_apks
        PhoneCategory.DOWNLOADS -> Res.string.gphone_cat_downloads
        PhoneCategory.OTHER -> Res.string.gphone_cat_other
    }

internal val PhoneCategory.icon: ImageVector
    get() = when (this) {
        PhoneCategory.IMAGES -> GIcons.Image
        PhoneCategory.VIDEOS -> GIcons.Video
        PhoneCategory.AUDIO -> GIcons.Music
        PhoneCategory.DOCUMENTS -> GIcons.Doc
        PhoneCategory.WHATSAPP -> GIcons.Chat
        PhoneCategory.APKS -> GIcons.Package
        PhoneCategory.DOWNLOADS -> GIcons.Download
        PhoneCategory.OTHER -> GIcons.Folder
    }

internal val PhoneCategory.color: Color
    @androidx.compose.runtime.Composable get() = when (this) {
        PhoneCategory.IMAGES -> G.Rose
        PhoneCategory.VIDEOS -> G.Violet
        PhoneCategory.AUDIO -> G.Amber
        PhoneCategory.DOCUMENTS -> G.Ochre
        PhoneCategory.WHATSAPP -> G.Mint
        PhoneCategory.APKS -> G.Green
        PhoneCategory.DOWNLOADS -> G.TgBlue
        PhoneCategory.OTHER -> G.muted
    }

private class PhoneState {
    var access by mutableStateOf(false)
    // Cache-first: the last summary renders instantly on reopen while a
    // fresh one loads behind it (skeleton only on the very first load).
    var summary by mutableStateOf<PhoneSummary?>(PhoneSummaryCache.summary)
    var loading by mutableStateOf(PhoneSummaryCache.summary == null)
    var version by mutableIntStateOf(0)
}

/** Session cache of the phone summary and category file lists. */
private object PhoneSummaryCache {
    var summary: PhoneSummary? = null
    val categoryFiles = mutableMapOf<String, List<PhoneFile>>()
}

/** Loads the phone summary and re-checks access every time the app comes back to the front. */
@Composable
private fun rememberPhoneState(): PhoneState {
    val storage = LocalPhoneStorage.current
    val state = remember { PhoneState() }
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner, storage) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) state.version++
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(storage, state.version) {
        if (storage == null) {
            state.loading = false
            return@LaunchedEffect
        }
        state.access = storage.hasAccess()
        state.loading = state.summary == null
        state.summary = runCatching { storage.summary() }.getOrNull() ?: state.summary
        PhoneSummaryCache.summary = state.summary
        state.loading = false
    }
    return state
}

@Composable
private fun greeting(): String {
    val hour = remember { Calendar.getInstance().get(Calendar.HOUR_OF_DAY) }
    return stringResource(
        when (hour) {
            in 5..11 -> Res.string.gphone_morning
            in 12..15 -> Res.string.gphone_noon
            in 16..19 -> Res.string.gphone_evening
            else -> Res.string.gphone_night
        }
    )
}

/** Home before Telegram is connected: the phone's own storage, analysed. */
@Composable
fun PhoneHomeScreen(
    onOpenTransfer: () -> Unit = {},
    onOpenCategory: (String) -> Unit,
    onOpenFilesTab: () -> Unit,
    onOpenCloud: () -> Unit,
    onSearch: () -> Unit = onOpenFilesTab
) {
    val phone = rememberPhoneState()
    val storage = LocalPhoneStorage.current
    val proRepository = koinInject<ProRepository>()
    val proStatus by proRepository.status.collectAsStateWithLifecycle()
    val summary = phone.summary
    GuestHomeLayout(
        greeting = gGreeting(),
        onSearch = onSearch,
        ring = { PhoneRing(summary) },
        onFiles = onOpenFilesTab,
        onCleanup = { onOpenCategory(LARGEST_FILES) },
        onTransfer = onOpenTransfer,
        showTransfer = proStatus.phoneTransferEnabled,
        onDuplicates = onOpenCloud,
        onScan = onOpenCloud,
        categories = listOf(PhoneCategory.IMAGES, PhoneCategory.VIDEOS, PhoneCategory.WHATSAPP, PhoneCategory.DOCUMENTS)
            .map { categoryCard(it, summary, onOpenCategory) },
        bottomInset = LocalBottomBarInset.current,
        extra = {
            if (proStatus.showNotice) {
                OwnerNoticeCard(text = proStatus.notice, onClose = { proRepository.dismissNotice() })
                Spacer(Modifier.height(14.dp))
            }
            if (storage == null) {
                InfoCard(stringResource(Res.string.gphone_unavailable)); Spacer(Modifier.height(14.dp))
            } else if (!phone.access) {
                AccessCard(onAllow = storage::requestAccess); Spacer(Modifier.height(14.dp))
            }
        }
    )
}

@Composable
private fun PhoneRing(summary: PhoneSummary?, inverse: Boolean = false) {
    val fraction = summary?.usedFraction ?: 0f
    GPhoneRingCard(
        fraction = fraction,
        used = summary?.let { Formatters.bytes(it.usedBytes) } ?: "—",
        ofTotal = summary?.let { stringResource(Res.string.gphone_of_total, Formatters.bytes(it.totalBytes)) } ?: "",
        statusText = summary?.let {
            if (fraction >= 0.8f) stringResource(Res.string.gphone_almost_full)
            else stringResource(Res.string.gphone_free_space, Formatters.bytes(it.freeBytes))
        },
        statusDanger = fraction >= 0.8f,
        inverse = inverse
    )
}

@Composable
private fun categoryCard(category: PhoneCategory, summary: PhoneSummary?, onOpen: (String) -> Unit): GCategory {
    val stat = summary?.stat(category)
    return GCategory(
        icon = category.icon,
        color = category.color,
        title = stringResource(category.label),
        subtitle = when {
            stat == null -> "—"
            stat.count > 0 && category != PhoneCategory.WHATSAPP -> "${Formatters.bytes(stat.bytes)} · ${String.format(java.util.Locale.US, "%,d", stat.count)}"
            else -> Formatters.bytes(stat.bytes)
        },
        onClick = { onOpen(category.name) }
    )
}

/** A compact phone-storage card for Home when Telegram is connected. */
@Composable
fun PhoneStorageMiniCard(onOpen: () -> Unit) {
    val phone = rememberPhoneState()
    val summary = phone.summary ?: return
    val total = summary.totalBytes.coerceAtLeast(1).toFloat()
    val main = listOf(PhoneCategory.IMAGES to G.Pink, PhoneCategory.VIDEOS to G.Violet, PhoneCategory.DOCUMENTS to G.Amber)
    val otherFiles = summary.filesBytes - main.sumOf { summary.stat(it.first).bytes }
    val segs = main.map { (c, color) ->
        GSegment(summary.stat(c).bytes / total, color,
            if (c == PhoneCategory.DOCUMENTS) tr("Docs") else stringResource(c.label))
    } + GSegment(otherFiles.coerceAtLeast(0) / total, G.Green, tr("Other files")) +
        GSegment(summary.systemAndAppsBytes / total, G.muted, tr("System & apps"))
    GPhoneBarCard(
        usedOfTotal = trf("%1\$s / %2\$s GB", gb(summary.usedBytes), gb(summary.totalBytes)),
        segments = segs,
        onClick = onOpen
    )
}

/**
 * Decimal GB (1000^3), one decimal — the same basis as the phone's own
 * Files/Settings apps, so free space matches them exactly. The total is
 * snapped to the marketed capacity (128 GB) in AndroidPhoneStorage.
 */
private fun gb(bytes: Long): String {
    val v = bytes / 1_000_000_000.0
    val text = "%.1f".format(java.util.Locale.US, v)
    return text.removeSuffix(".0")
}

/** Right half of the Home storage row (round 9): phone storage beside the Telegram cloud card. */
@Composable
fun PhoneStorageMiniHalf(modifier: Modifier = Modifier, onOpen: () -> Unit) {
    val phone = rememberPhoneState()
    val summary = phone.summary
    if (summary == null) {
        GPhoneMiniCard(
            modifier = modifier,
            usedOfTotal = "—",
            percentUsed = 0,
            freeLine = tr("Phone storage"),
            segments = emptyList(),
            onClick = onOpen
        )
        return
    }
    val total = summary.totalBytes.coerceAtLeast(1).toFloat()
    val main = listOf(PhoneCategory.IMAGES to G.Pink, PhoneCategory.VIDEOS to G.Violet, PhoneCategory.DOCUMENTS to G.Amber)
    val otherFiles = summary.filesBytes - main.sumOf { summary.stat(it.first).bytes }
    val segs = main.map { (c, color) ->
        GSegment(summary.stat(c).bytes / total, color,
            if (c == PhoneCategory.DOCUMENTS) tr("Docs") else stringResource(c.label))
    } + GSegment(otherFiles.coerceAtLeast(0) / total, G.Green, tr("Other files")) +
        GSegment(summary.systemAndAppsBytes / total, G.muted, tr("System & apps"))
    val free = (summary.totalBytes - summary.usedBytes).coerceAtLeast(0)
    GPhoneMiniCard(
        modifier = modifier,
        usedOfTotal = trf("%1\$s / %2\$s GB", gb(summary.usedBytes), gb(summary.totalBytes)),
        percentUsed = Math.round(summary.usedFraction * 100),
        freeLine = trf("%1\$s GB free", gb(free)),
        segments = segs,
        onClick = onOpen
    )
}

/** The "ফাইল" tab: everything on the phone, by category. */
@Composable
fun PhoneFilesScreen(onOpenCategory: (String) -> Unit, onConnect: () -> Unit = {}, onOpenBackup: () -> Unit = {}) {
    val phone = rememberPhoneState()
    val storage = LocalPhoneStorage.current
    val summary = phone.summary
    PhoneFilesLayout(
        // Storage ring, with the Backup card directly under it.
        ring = {
            Column {
                PhoneRing(summary, inverse = true)
                Spacer(Modifier.height(14.dp))
                PhoneBackupCard(onConnect = onConnect, onOpenBackup = onOpenBackup, inverse = true)
            }
        },
        rows = buildList {
            add(GCategory(GIcons.Spark, G.Rose, stringResource(Res.string.gphone_largest), stringResource(Res.string.gphone_largest_subtitle)) {
                onOpenCategory(LARGEST_FILES)
            })
            PhoneCategory.entries.forEach { category ->
                val stat = summary?.stat(category)
                add(GCategory(
                    category.icon, category.color, stringResource(category.label),
                    if (stat == null) "—" else "${Formatters.bytes(stat.bytes)} · ${stringResource(Res.string.gphone_count_files, stat.count)}"
                ) { onOpenCategory(category.name) })
            }
            add(GCategory(GIcons.Phone, G.muted, tr("System & apps"),
                if (summary == null) "—"
                else trf("%1\$s · Android, apps and app data", Formatters.bytes(summary.systemAndAppsBytes))) {
                onOpenCategory(SYSTEM_APPS)
            })
        },
        bottomInset = LocalBottomBarInset.current,
        extra = {
            if (storage == null) {
                InfoCard(stringResource(Res.string.gphone_unavailable)); Spacer(Modifier.height(14.dp))
            } else if (!phone.access) {
                AccessCard(onAllow = storage::requestAccess); Spacer(Modifier.height(14.dp))
            }
        }
    )
}

/** Files in one category (or the largest files), each can be opened or shared. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PhoneCategoryScreen(category: String, onBack: () -> Unit) {
    val storage = LocalPhoneStorage.current
    val dataStore = koinInject<DataStore<Preferences>>()
    val offlinePaths = rememberPhoneOfflinePaths()
    val scope = rememberCoroutineScope()
    val type = PhoneCategory.entries.firstOrNull { it.name == category }
    var files by remember(category) {
        mutableStateOf(PhoneSummaryCache.categoryFiles[category])
    }
    var viewing by remember { mutableStateOf<PhoneFile?>(null) }
    var viewingDoc by remember { mutableStateOf<PhoneFile?>(null) }
    LaunchedEffect(storage, category) {
        val fresh = if (storage == null || !storage.hasAccess()) emptyList()
        else runCatching {
            // No 500 cut-off: the whole category, rendered a page at a
            // time below (same paging as Phone Gallery) so it stays fast.
            if (type == null) storage.largest(60)
            else storage.files(type, limit = Int.MAX_VALUE)
        }.getOrNull()
        if (fresh != null) {
            files = fresh
            PhoneSummaryCache.categoryFiles[category] = fresh
        } else if (files == null) {
            files = emptyList()
        }
    }
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        if (category == SYSTEM_APPS) tr("System & apps")
                        else if (type == null) stringResource(Res.string.gphone_largest) else stringResource(type.label),
                        fontWeight = FontWeight.SemiBold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        GRoundIcon(Icons.AutoMirrored.Filled.ArrowBack, size = 40.dp, iconSize = 20.dp, contentDescription = stringResource(Res.string.common_back))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background, scrolledContainerColor = MaterialTheme.colorScheme.background, titleContentColor = MaterialTheme.colorScheme.onBackground, navigationIconContentColor = MaterialTheme.colorScheme.onBackground, actionIconContentColor = MaterialTheme.colorScheme.onBackground)
            )
        }
    ) { padding ->
        val list = files
        when {
            category == SYSTEM_APPS -> SystemAppsPane(
                storage = storage,
                modifier = Modifier.padding(padding)
            )
            list == null ->
                com.drdisagree.teledrive.presentation.components.skeleton.MediaGridSkeleton(
                    contentPadding = PaddingValues(
                        start = 14.dp,
                        end = 14.dp,
                        top = padding.calculateTopPadding() + 4.dp,
                        bottom = 24.dp + padding.calculateBottomPadding()
                    ),
                    withName = type != null &&
                            type != PhoneCategory.IMAGES &&
                            type != PhoneCategory.VIDEOS
                )
            list.isEmpty() -> Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                Text(
                    stringResource(Res.string.gphone_empty),
                    color = G.muted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(32.dp)
                )
            }
            else -> {
                // Paged rendering, same as Phone Gallery: only the first
                // pages are composed/grouped, scrolling near the end
                // reveals the next page, so every file is reachable
                // without composing thousands of cards at once.
                var visibleCount by remember(category) {
                    mutableIntStateOf(PHONE_CATEGORY_PAGE)
                }
                val gridState = remember(category) {
                    androidx.compose.foundation.lazy.grid.LazyGridState()
                }
                LaunchedEffect(gridState, list.size) {
                    snapshotFlow {
                        val info = gridState.layoutInfo
                        (info.visibleItemsInfo.lastOrNull()?.index ?: -1) to
                            info.totalItemsCount
                    }.collect { (last, total) ->
                        if (last >= total - 24 && visibleCount < list.size) {
                            visibleCount += PHONE_CATEGORY_PAGE
                        }
                    }
                }
                val sorted = remember(list) {
                    list.sortedByDescending { it.modifiedAt }
                }
                val grouped = remember(sorted, visibleCount) {
                    sorted.take(visibleCount)
                        .groupBy { Formatters.dayStart(it.modifiedAt) }
                }
                androidx.compose.foundation.lazy.grid.LazyVerticalGrid(
                state = gridState,
                columns = androidx.compose.foundation.lazy.grid.GridCells.Fixed(3),
                // No overscroll stretch: it sprang back as a shake when a fast scroll stopped.
                overscrollEffect = null,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 14.dp,
                    end = 14.dp,
                    top = padding.calculateTopPadding() + 4.dp,
                    bottom = 24.dp + padding.calculateBottomPadding()
                ),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Date sections only: Today / Yesterday / date on top,
                // the cards themselves carry no date and no size.
                grouped.forEach { (day, dayFiles) ->
                    item(
                        span = {
                            androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan)
                        },
                        key = "day-$day"
                    ) {
                        val label = when (
                            val bucket = Formatters.dayBucket(day)
                        ) {
                            is com.drdisagree.teledrive.presentation.common.DayBucket.Today ->
                                tr("Today")
                            is com.drdisagree.teledrive.presentation.common.DayBucket.Yesterday ->
                                tr("Yesterday")
                            is com.drdisagree.teledrive.presentation.common.DayBucket.DaysAgo ->
                                trf("%1\$s days ago", bucket.days)
                            is com.drdisagree.teledrive.presentation.common.DayBucket.Absolute ->
                                bucket.text
                        }
                        GText(
                            label, 14.sp, FontWeight.SemiBold, color = G.muted,
                            modifier = Modifier.padding(start = com.drdisagree.teledrive.presentation.components.MeghLayout.DayHeaderStartPadding, top = com.drdisagree.teledrive.presentation.components.MeghLayout.DayHeaderTopPadding, bottom = com.drdisagree.teledrive.presentation.components.MeghLayout.DayHeaderBottomPadding).heightIn(min = com.drdisagree.teledrive.presentation.components.MeghLayout.DayHeaderTextHeight)
                        )
                    }
                    items(dayFiles.size, key = { dayFiles[it].path }) { index ->
                    val file = dayFiles[index]
                    FileGridTile(
                        file = file,
                        category = type,
                        // Photos/videos open in the Phone Gallery viewer;
                        // audio/PDF/documents open inside Megh Drive too.
                        // Only types with no in-app preview use the system.
                        onOpen = {
                            val mime = file.effectiveMimeType
                            when {
                                mime.startsWith("image/") || mime.startsWith("video/") ->
                                    viewing = file

                                file.opensInAppViewer() -> viewingDoc = file
                                else -> storage?.open(file)
                            }
                        },
                        onShare = { storage?.share(file) },
                        offline = file.path in offlinePaths,
                        onToggleOffline = {
                            val next = file.path !in offlinePaths
                            scope.launch {
                                runCatching {
                                    dataStore.setPhoneOffline(listOf(file.path), next)
                                }
                            }
                        }
                    )
                    }
                }
                }
            }
        }
    }
    viewing?.let { file ->
        com.drdisagree.teledrive.presentation.gallery.PhonePhotoViewerDialog(
            file = file,
            storage = storage,
            onDismiss = { viewing = null },
            onDeleted = { deleted ->
                files = files?.filterNot { it.path == deleted.path }
            },
            files = files.orEmpty().filter {
                it.effectiveMimeType.startsWith("image/") ||
                    it.effectiveMimeType.startsWith("video/")
            }
        )
    }
    viewingDoc?.let { file ->
        LocalPlatformScreens.current.PhoneFileViewer(
            file = file,
            onDismiss = { viewingDoc = null }
        )
    }
}

/** The Cloud tab before Telegram is connected. */
@Composable
fun CloudConnectScreen(onConnect: () -> Unit) {
    GCloudConnectContent(bottomInset = LocalBottomBarInset.current, onConnect = onConnect)
}

@Composable
private fun TelegramLogo(size: Int) {
    Box(
        modifier = Modifier
            .size(size.dp)
            .clip(CircleShape)
            .background(G.TgBlue),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            Icons.AutoMirrored.Filled.Send,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier
                .size((size * 0.48f).dp)
                .rotate(-25f)
        )
    }
}

@Composable
private fun StorageCard(summary: PhoneSummary?, loading: Boolean) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.extraLarge)
            .background(MaterialTheme.colorScheme.surface)
            .padding(20.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(104.dp), contentAlignment = Alignment.Center) {
                val track = if (G.isMono) G.cardText.copy(alpha = 0.18f) else MaterialTheme.colorScheme.surfaceVariant
                val segments = summary?.let { s ->
                    PhoneCategory.entries.filter { it != PhoneCategory.WHATSAPP }.map { it.color to (if (s.totalBytes > 0) s.stat(it).bytes.toFloat() / s.totalBytes else 0f) }
                }.orEmpty()
                val used = summary?.usedFraction ?: 0f
                val primary = if (G.isMono) G.cardText else MaterialTheme.colorScheme.primary
                val segmentColors = segments.mapIndexed { i, (c, _) ->
                    com.drdisagree.teledrive.presentation.gochao.gSegmentColor(i, c)
                }
                Canvas(Modifier.size(104.dp)) {
                    val stroke = 12.dp.toPx()
                    val inset = stroke / 2
                    val arcSize = Size(size.width - stroke, size.height - stroke)
                    drawArc(track, 0f, 360f, false, Offset(inset, inset), arcSize, style = Stroke(stroke))
                    var start = -90f
                    var drawn = 0f
                    segments.forEachIndexed { segIndex, (_, fraction) ->
                        val color = segmentColors[segIndex]
                        if (fraction <= 0f) return@forEachIndexed
                        val sweep = fraction * 360f
                        drawArc(color, start, sweep, false, Offset(inset, inset), arcSize, style = Stroke(stroke, cap = StrokeCap.Butt))
                        start += sweep
                        drawn += fraction
                    }
                    val rest = (used - drawn).coerceAtLeast(0f)
                    if (rest > 0f) {
                        drawArc(primary.copy(alpha = 0.35f), start, rest * 360f, false, Offset(inset, inset), arcSize, style = Stroke(stroke))
                    }
                }
                Text(
                    if (summary == null) "—" else "${Math.round(used * 100)}%",
                    color = MaterialTheme.colorScheme.onSurface,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(Modifier.width(20.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    stringResource(Res.string.gphone_storage_title),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (summary == null) {
                    if (loading) CircularProgressIndicator(color = G.accentOnCard, modifier = Modifier.padding(top = 8.dp).size(24.dp), strokeWidth = 2.dp)
                    else Text("—", style = MaterialTheme.typography.headlineSmall)
                } else {
                    Text(
                        Formatters.bytes(summary.usedBytes),
                        color = MaterialTheme.colorScheme.onSurface,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        stringResource(Res.string.gphone_of_total, Formatters.bytes(summary.totalBytes)),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(6.dp))
                    if (summary.usedFraction >= 0.85f) {
                        Text(
                            "● " + stringResource(Res.string.gphone_almost_full),
                            style = MaterialTheme.typography.labelMedium,
                            color = G.Danger
                        )
                    } else {
                        Text(
                            stringResource(Res.string.gphone_free_space, Formatters.bytes(summary.freeBytes)),
                            style = MaterialTheme.typography.labelMedium,
                            color = G.Mint
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun UsageBar(summary: PhoneSummary) {
    val track = MaterialTheme.colorScheme.surfaceVariant
    val colors = PhoneCategory.entries.associateWith { it.color }
    Canvas(
        Modifier
            .fillMaxWidth()
            .height(6.dp)
            .clip(RoundedCornerShape(3.dp))
    ) {
        drawRect(track)
        var x = 0f
        PhoneCategory.entries.filter { it != PhoneCategory.WHATSAPP }.forEach { category ->
            val fraction = if (summary.totalBytes > 0) summary.stat(category).bytes.toFloat() / summary.totalBytes else 0f
            val w = fraction * size.width
            if (w > 0f) {
                drawRect(colors.getValue(category), Offset(x, 0f), Size(w, size.height))
                x += w
            }
        }
    }
}

@Composable
private fun QuickTile(icon: ImageVector, label: String, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier = modifier
            .clip(MaterialTheme.shapes.large)
            .background(MaterialTheme.colorScheme.surface)
            .gClickable(role = Role.Button, onClick = onClick)
            .padding(vertical = 14.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(if (G.isDark) Color(0xFF2A2A34) else Color(0xFFFFFFFF)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, null, tint = if (G.isDark) Color.White else Color(0xFF0A0A0A), modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.height(8.dp))
        Text(label, color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun CategoryGrid(summary: PhoneSummary?, onOpenCategory: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            stringResource(Res.string.gphone_categories_title),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold
        )
        val shown = listOf(PhoneCategory.IMAGES, PhoneCategory.VIDEOS, PhoneCategory.WHATSAPP, PhoneCategory.DOCUMENTS)
        shown.chunked(2).forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                pair.forEach { category ->
                    val stat = summary?.stat(category)
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(MaterialTheme.shapes.large)
                            .background(MaterialTheme.colorScheme.surface)
                            .gClickable(role = Role.Button) { onOpenCategory(category.name) }
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (G.isDark) Color(0xFF2A2A34) else Color(0xFFFFFFFF)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(category.icon, null, tint = if (G.isDark) Color.White else Color(0xFF0A0A0A), modifier = Modifier.size(20.dp))
                        }
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(stringResource(category.label), color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                            Text(
                                if (stat == null) "—" else Formatters.bytes(stat.bytes),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ConnectCard(onConnect: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.extraLarge)
            .background(G.TgBlue.copy(alpha = 0.12f))
            .gClickable(role = Role.Button, onClick = onConnect)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TelegramLogo(size = 44)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(stringResource(Res.string.gphone_connect_title), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(
                stringResource(Res.string.gphone_connect_body),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun AccessCard(onAllow: () -> Unit) {
    GInfoCard(
        icon = GIcons.Folder, color = G.TgBlue,
        title = stringResource(Res.string.gphone_access_title),
        body = stringResource(Res.string.gphone_access_body),
        action = stringResource(Res.string.gphone_access_button),
        onAction = onAllow
    )
}

@Composable
private fun InfoCard(text: String) {
    GInfoCard(icon = GIcons.Phone, color = G.NavIdle, title = text, body = "")
}

@Composable
private fun ListCard(content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.extraLarge)
            .background(MaterialTheme.colorScheme.surface)
            .padding(vertical = 4.dp)
    ) { content() }
}

@Composable
private fun ListRow(icon: ImageVector, tint: Color, title: String, subtitle: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .gClickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(if (G.isDark) Color(0xFF2A2A34) else Color(0xFFFFFFFF)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, null, tint = if (G.isDark) Color.White else Color(0xFF0A0A0A), modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun BenefitRow(icon: ImageVector, text: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = G.TgBlue, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(14.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
fun rememberApkIcon(file: PhoneFile): androidx.compose.ui.graphics.ImageBitmap? {
    val storage = com.drdisagree.teledrive.presentation.platform.LocalPhoneStorage.current
    val isApk = file.name.endsWith(".apk", ignoreCase = true)
    var icon by remember(file.path) { mutableStateOf<androidx.compose.ui.graphics.ImageBitmap?>(null) }
    LaunchedEffect(file.path, isApk) {
        if (isApk && storage != null) icon = storage.apkIcon(file.path)
    }
    return icon
}

@Composable
private fun FileRow(file: PhoneFile, category: PhoneCategory?, onOpen: () -> Unit, onShare: () -> Unit) {
    val type = category ?: guessCategory(file)
    val apkIcon = rememberApkIcon(file)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .background(MaterialTheme.colorScheme.surface)
            .gClickable(role = Role.Button, onClick = onOpen)
            .padding(start = 12.dp, top = 10.dp, bottom = 10.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(G.inverseBox),
            contentAlignment = Alignment.Center
        ) {
            if (apkIcon != null) {
                androidx.compose.foundation.Image(
                    bitmap = apkIcon, contentDescription = null,
                    modifier = Modifier.size(34.dp)
                )
            } else {
                Icon(type.icon, null, tint = if (type.icon.name.contains("folder", ignoreCase = true)) G.FolderBlue else G.inverseOnBox, modifier = Modifier.size(22.dp))
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(file.name, color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                "${Formatters.bytes(file.bytes)} · ${Formatters.date(file.modifiedAt)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        IconButton(onClick = onShare) {
            Icon(Icons.Filled.Share, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

private fun guessCategory(file: PhoneFile): PhoneCategory = when {
    file.mimeType.startsWith("image/") -> PhoneCategory.IMAGES
    file.mimeType.startsWith("video/") -> PhoneCategory.VIDEOS
    file.mimeType.startsWith("audio/") -> PhoneCategory.AUDIO
    file.name.endsWith(".apk", ignoreCase = true) -> PhoneCategory.APKS
    file.mimeType.startsWith("application/pdf") || file.mimeType.startsWith("text/") -> PhoneCategory.DOCUMENTS
    else -> PhoneCategory.OTHER
}

/** One file in a category grid: approved compact card, preview first. */
@Composable
private fun FileGridTile(
    file: PhoneFile,
    category: PhoneCategory?,
    onOpen: () -> Unit,
    onShare: () -> Unit,
    offline: Boolean,
    onToggleOffline: () -> Unit
) {
    val mime = file.effectiveMimeType
    val kind = when {
        mime.startsWith("image/") ->
            com.drdisagree.teledrive.presentation.components.MeghCardKind.PHOTO
        mime.startsWith("video/") ->
            com.drdisagree.teledrive.presentation.components.MeghCardKind.VIDEO
        mime.startsWith("audio/") ->
            com.drdisagree.teledrive.presentation.components.MeghCardKind.MUSIC
        else -> com.drdisagree.teledrive.presentation.components.MeghCardKind.DOCUMENT
    }
    val apkIcon = rememberApkIcon(file)
    // Long-press opens the one-item Make/Remove offline menu; the card
    // itself (and its Share overlay) looks exactly as before.
    var showMenu by remember(file.path) { mutableStateOf(false) }
    Box(Modifier.fillMaxWidth()) {
    com.drdisagree.teledrive.presentation.components.MeghMediaCard(
        kind = kind,
        name = file.name,
        durationMs = file.durationMs,
        typeLabel = com.drdisagree.teledrive.presentation.components.meghTypeLabel(file.name),
        onClick = onOpen,
        onLongClick = { showMenu = true }
    ) {
        when (kind) {
            com.drdisagree.teledrive.presentation.components.MeghCardKind.MUSIC ->
                com.drdisagree.teledrive.presentation.components.MusicCoverFallback()
            com.drdisagree.teledrive.presentation.components.MeghCardKind.DOCUMENT ->
                com.drdisagree.teledrive.presentation.components.DocumentCoverFallback(
                    com.drdisagree.teledrive.presentation.components.meghTypeLabel(file.name)
                )
            else -> Box(Modifier.fillMaxSize().background(G.innerBox))
        }
        if (apkIcon != null) {
            androidx.compose.foundation.Image(
                bitmap = apkIcon, contentDescription = null,
                modifier = Modifier.align(Alignment.Center).size(52.dp)
            )
        } else {
            coil3.compose.AsyncImage(
                model = com.drdisagree.teledrive.presentation.components
                    .rememberPhoneThumbRequest(
                        file.path, file.modifiedAt,
                        mimeType = file.mimeType, fileName = file.name
                    ),
                contentDescription = file.name,
                contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
        Box(
            Modifier.align(Alignment.TopEnd).padding(4.dp).size(26.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.85f))
                .gClickable(role = Role.Button, onClick = onShare),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Filled.Share, contentDescription = tr("Share"),
                tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(14.dp)
            )
        }
    }
    DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
        DropdownMenuItem(
            text = {
                GText(
                    stringResource(
                        if (offline) Res.string.common_remove_from_offline
                        else Res.string.common_make_available_offline
                    ),
                    15.sp
                )
            },
            onClick = {
                showMenu = false
                onToggleOffline()
            }
        )
    }
    }
}


/** System & apps: Android manages these, so show the size and open
 *  Android's own storage settings instead of a file list. */
@Composable
private fun SystemAppsPane(
    storage: com.drdisagree.teledrive.presentation.platform.PhoneStorage?,
    modifier: Modifier = Modifier
) {
    val phone = rememberPhoneState()
    val summary = phone.summary
    Column(
        modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))
                .background(G.inverseBox).padding(20.dp)
        ) {
            GRoundIcon(GIcons.Phone, size = 52.dp, iconSize = 26.dp, tint = G.inverseOnBox)
            Spacer(Modifier.height(14.dp))
            GText(
                summary?.let { Formatters.bytes(it.systemAndAppsBytes) } ?: "—",
                28.sp, FontWeight.ExtraBold, color = G.inverseOnBox
            )
            GText(
                tr("Android, apps and app data"),
                13.sp, color = G.inverseOnBox.copy(alpha = 0.75f)
            )
            if (summary != null && summary.totalBytes > 0) {
                Spacer(Modifier.height(14.dp))
                val frac = (summary.systemAndAppsBytes.toFloat() / summary.totalBytes)
                    .coerceIn(0f, 1f)
                Box(
                    Modifier.fillMaxWidth().height(8.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(G.inverseOnBox.copy(alpha = 0.25f))
                ) {
                    Box(
                        Modifier.fillMaxWidth(frac).height(8.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(com.drdisagree.teledrive.presentation.gochao.MeghLogo.Blue)
                    )
                }
                Spacer(Modifier.height(6.dp))
                GText(
                    trf("%1\$s of %2\$s", Formatters.bytes(summary.systemAndAppsBytes),
                        Formatters.bytes(summary.totalBytes)),
                    12.sp, color = G.inverseOnBox.copy(alpha = 0.75f)
                )
            }
        }
        InfoCard(
            tr("These are Android itself, your installed apps and their data. " +
                "Android does not let Megh Drive list or delete them here — " +
                "manage them in the phone's storage settings.")
        )
        com.drdisagree.teledrive.presentation.gochao.GButton(
            tr("Open phone storage settings")
        ) { storage?.openSystemStorage() }
    }
}
