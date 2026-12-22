package com.drdisagree.teledrive.presentation.gochao

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.draw.drawBehind
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.drdisagree.teledrive.presentation.common.AppBackHandler
import com.drdisagree.teledrive.presentation.common.tr
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/** One automatic permission step on first launch. */
data class GWelcomeStep(
    val title: String,
    /** True when Android only allows this from its settings screen (all-files, battery). */
    val opensSettings: Boolean = false
)

/**
 * First install: the five-page Megh Drive onboarding (Cloud, Backup,
 * Library, Connect, Vault — matched to the approved HTML preview), ending
 * on "Allow Access", which then runs the existing permission sequence:
 * every missing runtime permission together in one system request, then
 * the settings-screen steps (notification access, all-files, battery) in
 * sequence, continuing when the user comes back from each settings screen.
 *
 * [showOnboarding] is true only on first install. After an app update the
 * gate passes false and this shows the plain "one quick step" permission
 * pass instead — onboarding never repeats on update. Shown once either
 * way (see TeleDriveApp gate); denying anything just moves on, the Home
 * banner remains the only reminder.
 */
@Composable
fun GWelcomeAuto(
    steps: List<GWelcomeStep>,
    onRunStep: (Int, () -> Unit) -> Unit,
    onFinish: () -> Unit,
    title: String = tr("Welcome to Megh Drive"),
    subtitle: String = tr("Your photos and files, safe in your own Telegram."),
    showOnboarding: Boolean = true,
    // False while the opening logo animation is still playing over this
    // screen: the update-time permission dialogs wait for it to finish.
    startPermissions: Boolean = true
) {
    var index by remember { mutableIntStateOf(0) }
    var permissionsStarted by remember { mutableStateOf(false) }
    var waitingResume by remember { mutableStateOf(false) }
    var finished by remember { mutableStateOf(false) }
    var handledStep by remember { mutableIntStateOf(-1) }

    fun finish() {
        if (!finished) {
            finished = true
            onFinish()
        }
    }
    fun advance() {
        waitingResume = false
        if (index + 1 >= steps.size) finish() else index += 1
    }

    // Returning from an Android settings screen continues the sequence.
    val lifecycleOwner = LocalLifecycleOwner.current
    var sawPauseForStep by remember { mutableStateOf(false) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) sawPauseForStep = true
            if (event == Lifecycle.Event.ON_RESUME && waitingResume) advance()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    // A settings screen that cannot open (OEM intent rejected, error
    // swallowed by the opener) never pauses the app and never resumes
    // it either: without this watchdog the sequence waited forever on
    // that step. If we are still resumed and never paused, move on.
    LaunchedEffect(waitingResume, index) {
        if (!waitingResume) return@LaunchedEffect
        sawPauseForStep = false
        delay(1_500)
        if (waitingResume && !sawPauseForStep &&
            lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        ) {
            advance()
        }
    }

    // Update path only: no onboarding pages, permissions start by themselves.
    LaunchedEffect(showOnboarding, startPermissions) {
        if (!showOnboarding && startPermissions) {
            delay(450) // brief splash before the first dialog
            permissionsStarted = true
        }
    }

    LaunchedEffect(permissionsStarted, index) {
        if (!permissionsStarted) return@LaunchedEffect
        if (steps.isEmpty() || index >= steps.size) {
            finish()
            return@LaunchedEffect
        }
        val runIndex = index
        val step = steps[runIndex]
        onRunStep(runIndex) {
            // A step callback firing twice must not skip the next step.
            if (handledStep == runIndex) return@onRunStep
            handledStep = runIndex
            if (step.opensSettings) waitingResume = true else advance()
        }
    }

    if (showOnboarding) {
        OnboardingPages(
            steps = steps,
            stepIndex = index,
            permissionsStarted = permissionsStarted,
            onAllowAccess = { permissionsStarted = true },
            onContinueWithout = ::finish
        )
    } else {
        PermissionsOnly(
            title = title,
            subtitle = subtitle,
            steps = steps,
            index = index,
            onContinueWithout = ::finish
        )
    }
}

/** Update-time permission pass: the previous plain welcome, unchanged. */
@Composable
private fun PermissionsOnly(
    title: String,
    subtitle: String,
    steps: List<GWelcomeStep>,
    index: Int,
    onContinueWithout: () -> Unit
) {
    Column(
        Modifier.fillMaxSize().background(G.bg)
            .windowInsetsPadding(WindowInsets.systemBars)
            .padding(horizontal = 28.dp, vertical = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            Modifier.size(88.dp).clip(RoundedCornerShape(26.dp)).background(Color.White),
            contentAlignment = Alignment.Center
        ) {
            MeghMark(width = 64.dp)
        }
        Spacer(Modifier.height(14.dp))
        GText(title, 27.sp, FontWeight.ExtraBold, align = TextAlign.Center, lineHeight = 33.sp)
        Spacer(Modifier.height(10.dp))
        GText(subtitle, 15.sp, color = G.muted, align = TextAlign.Center)
        Spacer(Modifier.height(34.dp))
        if (steps.isNotEmpty() && index < steps.size) {
            CircularProgressIndicator(color = G.TgBlue, strokeWidth = 3.dp, modifier = Modifier.size(28.dp))
            Spacer(Modifier.height(16.dp))
            GText(steps[index].title, 15.sp, FontWeight.SemiBold, align = TextAlign.Center)
            Spacer(Modifier.height(18.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                steps.forEachIndexed { i, _ ->
                    Box(
                        Modifier.size(if (i == index) 22.dp else 8.dp, 8.dp).clip(CircleShape)
                            .background(if (i <= index) G.TgBlue else G.border)
                    )
                }
            }
        }
        Spacer(Modifier.height(40.dp))
        // Safety exit only, in case a settings screen cannot open.
        GText(
            tr("Continue without these"), 13.sp, color = G.muted,
            modifier = Modifier.clip(RoundedCornerShape(8.dp))
                .gClickable(role = Role.Button, onClick = onContinueWithout)
                .padding(horizontal = 12.dp, vertical = 8.dp)
        )
        Spacer(Modifier.height(8.dp))
        GText(
            tr("Nothing is uploaded until you connect Telegram and turn backup on."),
            12.sp, color = G.muted, align = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

// ---------------------------------------------------------------------------
// Onboarding — matched to megh-onboarding-perfect.html (FINAL12).
// Light colours are the HTML values exactly; dark mode keeps the same
// layout with the inverse surfaces the rest of the app uses.
// ---------------------------------------------------------------------------

private val Accent = Color(0xFF2E8BFF)
private val AccentLight = Color(0xFF8CC2FF)
private val CardDark = Color(0xFF191A1F)
private val TgCircle = Color(0xFF2AABEE)
private val GreenDot = Color(0xFF22C55E)

private data class ObColors(
    val dark: Boolean,
    val ink: Color,
    val muted: Color,
    val eyebrow: Color,
    val surface: Color,
    val surfaceBorder: Color,
    val segTrack: Color,
    val btnBg: Color,
    val btnFg: Color,
    val logoBox: Color,
    val logoCloud: Color,
    val track: Color,
    val skeleton: Color,
    val pillBg: Color,
    val pillFg: Color,
    val skip: Color,
    val backBorder: Color
)

@Composable
private fun obColors(): ObColors = if (G.isDark) ObColors(
    dark = true,
    ink = Color.White,
    muted = Color(0xFFA7B0C0),
    eyebrow = Color(0xFF7CC4FF),
    surface = Color(0xFF1D2129),
    surfaceBorder = Color.White.copy(alpha = 0.10f),
    segTrack = Color.White.copy(alpha = 0.25f),
    btnBg = Color.White,
    btnFg = Color(0xFF12141A),
    logoBox = Color.White,
    logoCloud = MeghLogo.Navy,
    track = Color(0xFF24344A),
    skeleton = Color(0xFF2A3A52),
    pillBg = Color.White,
    pillFg = Color(0xFF12141A),
    skip = Color(0xFFA7B0C0),
    backBorder = Color.White.copy(alpha = 0.35f)
) else ObColors(
    dark = false,
    ink = Color(0xFF101318),
    muted = Color(0xFF6B7488),
    eyebrow = Color(0xFF0F6FDE),
    surface = Color.White,
    surfaceBorder = Color(0xFF12141A).copy(alpha = 0.07f),
    segTrack = Color.White.copy(alpha = 0.55f),
    btnBg = CardDark,
    btnFg = Color.White,
    logoBox = Color.Black,
    logoCloud = Color.White,
    track = Color(0xFFDCE9FF),
    skeleton = Color(0xFFD7E3F5),
    pillBg = CardDark,
    pillFg = Color.White,
    skip = Color(0xFF3E4C63),
    backBorder = Color(0xFFA9B4C2)
)

private data class ObPage(
    val number: String,
    val label: String,
    val titleLines: List<String>,
    val description: String
)

private val ObPages = listOf(
    ObPage("01", "CLOUD", listOf("Your cloud,", "no limit."),
        "Photos, videos and files, kept safely in your own Telegram account."),
    ObPage("02", "BACKUP", listOf("Your memories,", "always safe."),
        "Automatic backup keeps every photo and video safe, always within reach."),
    ObPage("03", "LIBRARY", listOf("Everything,", "neatly organized."),
        "Photos, videos and documents sorted neatly, so anything you need is easy to find."),
    ObPage("04", "CONNECT", listOf("Your Telegram.", "Your cloud."),
        "Connect your Telegram account and start using Megh Drive in moments."),
    ObPage("05", "VAULT", listOf("Your privacy", "comes first."),
        "Keep private photos and files locked away in a dedicated, protected vault.")
)

private val WipeEasing = CubicBezierEasing(0.65f, 0f, 0.2f, 1f)
private val EnterEasing = CubicBezierEasing(0.2f, 0.9f, 0.2f, 1f)
private val TileEasing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
private val LineEasing = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)
private val SegEasing = CubicBezierEasing(0.3f, 1f, 0.3f, 1f)
private val MergeEasing = CubicBezierEasing(0.6f, 0f, 0.3f, 1f)
/** CSS `ease` (the default timing function). */
private val EaseCss = CubicBezierEasing(0.25f, 0.1f, 0.25f, 1f)
/** CSS `ease-in-out`. */
private val EaseInOutCss = CubicBezierEasing(0.42f, 0f, 0.58f, 1f)

/** Eased 0..1 for the [startMs]..[endMs] slice of a page entrance. */
private fun slice(
    elapsedMs: Float,
    startMs: Float,
    endMs: Float,
    easing: CubicBezierEasing = EnterEasing
): Float =
    easing.transform(((elapsedMs - startMs) / (endMs - startMs)).coerceIn(0f, 1f))

/** Looping 0..1 clock for the ambient scene animations. */
@Composable
private fun loopT(durationMs: Int): Float {
    val transition = rememberInfiniteTransition(label = "obLoop")
    val value by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMs, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "obT"
    )
    return if (GMotion.reduced) 0.5f else value
}

/** CSS floaty: 0 -> -8dp -> 0, ease-in-out per half, [phase] shifts the start. */
@Composable
private fun floatY(durationMs: Int, phase: Float = 0f): Float {
    val t = (loopT(durationMs) + phase) % 1f
    if (GMotion.reduced) return 0f
    val p = if (t < 0.5f) EaseInOutCss.transform(t * 2f)
    else 1f - EaseInOutCss.transform((t - 0.5f) * 2f)
    return -8f * p
}

/**
 * Piecewise keyframe interpolation over a 0..1 loop. As in CSS, [easing]
 * applies between each pair of keyframes, not across the whole loop.
 */
private fun kf(
    t: Float,
    easing: CubicBezierEasing,
    vararg points: Pair<Float, Float>
): Float {
    if (t <= points.first().first) return points.first().second
    for (i in 1 until points.size) {
        val (x1, y1) = points[i]
        if (t <= x1) {
            val (x0, y0) = points[i - 1]
            val f = if (x1 == x0) 1f else (t - x0) / (x1 - x0)
            return y0 + (y1 - y0) * easing.transform(f)
        }
    }
    return points.last().second
}

/** CSS linear-gradient at [angleDeg] (0 = to top, clockwise), size-aware. */
private fun Modifier.cssGradient(
    angleDeg: Float,
    vararg stops: Pair<Float, Color>
): Modifier = drawBehind {
    val rad = angleDeg * PI.toFloat() / 180f
    val dir = Offset(sin(rad), -cos(rad))
    val half = (abs(size.width * dir.x) + abs(size.height * dir.y)) / 2f
    val center = Offset(size.width / 2f, size.height / 2f)
    drawRect(
        Brush.linearGradient(
            *stops,
            start = center - dir * half,
            end = center + dir * half
        )
    )
}

/**
 * The HTML prototype's exact SVG symbols (24-unit viewBox), drawn locally so
 * the onboarding matches it stroke for stroke instead of reusing app icons.
 */
private object ObIcons {
    private fun icon(
        name: String,
        strokeWidth: Float,
        vararg paths: String,
        filled: Boolean = false
    ): ImageVector =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
            paths.forEach { d ->
                addPath(
                    pathData = addPathNodes(d),
                    fill = if (filled) SolidColor(Color.White) else null,
                    stroke = if (filled) null else SolidColor(Color.Black),
                    strokeLineWidth = strokeWidth,
                    strokeLineCap = StrokeCap.Round,
                    strokeLineJoin = StrokeJoin.Round
                )
            }
        }.build()

    private val photoPaths = arrayOf(
        "M6 4h12a3 3 0 0 1 3 3v10a3 3 0 0 1-3 3H6a3 3 0 0 1-3-3V7a3 3 0 0 1 3-3Z",
        "M9 8.3a1.7 1.7 0 1 0 0 3.4 1.7 1.7 0 1 0 0-3.4Z",
        "M4 18l5-5 4 4 3-3 4 4"
    )
    private val videoPaths = arrayOf(
        "M6 5h12a3 3 0 0 1 3 3v8a3 3 0 0 1-3 3H6a3 3 0 0 1-3-3V8a3 3 0 0 1 3-3Z",
        "M10 9.5v5l4.5-2.5z"
    )
    private val docPaths = arrayOf(
        "M7 3h7l4 4v14H7z",
        "M14 3v4h4M10 12h5M10 16h5"
    )

    // svg.i default stroke 1.8 (mini chips), tile stroke 1.7.
    val MiniPhoto = icon("obPhoto", 1.8f, *photoPaths)
    val MiniVideo = icon("obVideo", 1.8f, *videoPaths)
    val MiniDoc = icon("obDoc", 1.8f, *docPaths)
    val TilePhoto = icon("obTilePhoto", 1.7f, *photoPaths)
    val TileVideo = icon("obTileVideo", 1.7f, *videoPaths)
    val TileDoc = icon("obTileDoc", 1.7f, *docPaths)
    val Arrow = icon("obArrow", 2.4f, "M5 12h14M13 6l6 6-6 6")
    val BackChevron = icon("obBack", 2.2f, "M15 5l-7 7 7 7")
    val Plane = icon(
        "obPlane", 0f,
        "M20.7 4.2L3.4 10.9c-.9.4-.9 1.1-.2 1.3l4.4 1.4 1.7 5.2c.2.5.4.7.8.7s.6-.2.9-.5l2.1-2 4.4 3.2c.8.5 1.4.2 1.6-.8l2.9-13.6c.3-1.2-.4-1.7-1.3-1.2zM9 13.4l8.9-5.6c.4-.3.8-.1.5.2l-7.2 6.7-.3 3z",
        filled = true
    )
    val Cloud = icon(
        "obCloud", 1.5f,
        "M7 18a4 4 0 0 1-.6-7.9 5.5 5.5 0 0 1 10.7 1A3.5 3.5 0 0 1 16.5 18z"
    )
    val ShieldLock = icon(
        "obShield", 1.5f,
        "M12 3l7 3v6c0 4.5-3 7.5-7 9-4-1.5-7-4.5-7-9V6z",
        "M10.5 11h3a1.5 1.5 0 0 1 1.5 1.5v2A1.5 1.5 0 0 1 13.5 16h-3A1.5 1.5 0 0 1 9 14.5v-2A1.5 1.5 0 0 1 10.5 11Z",
        "M10.5 11V9.5a1.5 1.5 0 0 1 3 0V11"
    )
}

private data class PageVisit(val page: Int, val key: Int)

@Composable
private fun OnboardingPages(
    steps: List<GWelcomeStep>,
    stepIndex: Int,
    permissionsStarted: Boolean,
    onAllowAccess: () -> Unit,
    onContinueWithout: () -> Unit
) {
    val colors = obColors()
    val scope = rememberCoroutineScope()
    var current by remember { mutableStateOf(PageVisit(0, 0)) }
    var busy by remember { mutableStateOf(false) }
    var wipeCenter by remember { mutableStateOf<Offset?>(null) }
    // Single-layer fade: only ONE page is ever composed, so two scenes,
    // headlines or eyebrows can never overlap in any frame.
    val fade = remember { Animatable(1f) }
    val page = current.page

    fun go(target: Int) {
        val next = target.coerceIn(0, ObPages.lastIndex)
        if (next == page || busy || permissionsStarted) return
        if (GMotion.reduced) {
            current = PageVisit(next, current.key + 1)
            return
        }
        busy = true
        val from = current
        scope.launch {
            // Fade the old page fully out, swap while invisible, then
            // fade the new page in. The button label also swaps at the
            // invisible moment, so labels never overlap either.
            fade.animateTo(0f, tween(220, easing = EaseCss))
            current = PageVisit(next, from.key + 1)
            delay(30)
            fade.animateTo(1f, tween(340, easing = EaseCss))
            busy = false
        }
    }

    AppBackHandler(enabled = page > 0 && !permissionsStarted) { go(page - 1) }

    Box(Modifier.fillMaxSize()) {
        // Opaque base so sequential fade never flashes white/blank.
        PageBackground(connectPage = false, colors = colors)
        PageLayer(
            visit = current, settled = false, wipe = { fade.value },
            wipeCenter = wipeCenter, colors = colors
        )

        // Fixed chrome over the wiping pages: brand + Skip, segments, buttons.
        Column(
            Modifier.fillMaxSize()
                .windowInsetsPadding(WindowInsets.systemBars)
        ) {
            // .top: height 64, padding 24 top / 26 sides, centred content.
            Row(
                Modifier.fillMaxWidth().height(64.dp)
                    .padding(horizontal = 26.dp)
                    .padding(top = 24.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    Modifier.size(28.dp)
                        .shadow(10.dp, RoundedCornerShape(10.dp))
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.logoBox),
                    contentAlignment = Alignment.Center
                ) {
                    MeghMark(width = 20.dp, cloudColor = colors.logoCloud, mColor = Color(0xFF1293D8))
                }
                Spacer(Modifier.width(9.dp))
                GText(tr("Megh Drive"), 15.5.sp, FontWeight.Bold, color = colors.ink, letterSpacing = (-0.2).sp)
                Spacer(Modifier.weight(1f))
                val skipAlpha by animateFloatAsState(
                    if (page == ObPages.lastIndex || permissionsStarted) 0f else 1f,
                    tween(300, easing = EaseCss), label = "skipAlpha"
                )
                Box(
                    Modifier.height(44.dp)
                        .graphicsLayer { alpha = skipAlpha }
                        .clip(RoundedCornerShape(14.dp))
                        .gClickable(
                            enabled = page < ObPages.lastIndex && !permissionsStarted,
                            role = Role.Button
                        ) { go(ObPages.lastIndex) }
                        .padding(start = 14.dp, end = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    GText(tr("Skip"), 14.sp, FontWeight(650), color = colors.skip, maxLines = 1)
                }
            }
            Spacer(Modifier.height(12.dp))
            // Swipe anywhere on the stage/copy area, like the HTML prototype.
            var dragTotal by remember { mutableStateOf(0f) }
            Box(
                Modifier.weight(1f).fillMaxWidth()
                    .pointerInput(page, busy, permissionsStarted) {
                        detectHorizontalDragGestures(
                            onDragStart = { dragTotal = 0f },
                            onDragEnd = {
                                val threshold = 55.dp.toPx()
                                if (dragTotal < -threshold) go(page + 1)
                                else if (dragTotal > threshold) go(page - 1)
                            },
                            onHorizontalDrag = { _, amount -> dragTotal += amount }
                        )
                    }
            )
            // Segments
            Row(
                Modifier.width(136.dp).align(Alignment.CenterHorizontally),
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                ObPages.indices.forEach { i ->
                    val fill by animateFloatAsState(
                        if (i <= page) 1f else 0f,
                        tween(700, easing = SegEasing), label = "segFill"
                    )
                    Box(
                        Modifier.weight(1f).height(4.dp).clip(RoundedCornerShape(4.dp))
                            .background(colors.segTrack)
                            .border(1.dp, colors.ink.copy(alpha = 0.06f), RoundedCornerShape(4.dp))
                    ) {
                        Box(
                            Modifier.fillMaxSize()
                                .graphicsLayer {
                                    scaleX = fill
                                    transformOrigin = TransformOrigin(0f, 0.5f)
                                }
                                .background(colors.ink)
                        )
                    }
                }
            }
            Spacer(Modifier.height(19.dp))
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 28.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val backWidth by animateDpAsState(
                    if (page > 0) 58.dp else 0.dp, tween(500, easing = SegEasing), label = "backW"
                )
                val backGap by animateDpAsState(
                    if (page > 0) 10.dp else 0.dp, tween(500, easing = SegEasing), label = "backGap"
                )
                val backAlpha by animateFloatAsState(
                    if (page > 0) 1f else 0f, tween(500, easing = SegEasing), label = "backA"
                )
                if (backWidth > 0.dp) {
                    Box(
                        Modifier.width(backWidth).height(58.dp)
                            .graphicsLayer { alpha = backAlpha }
                            .clip(RoundedCornerShape(19.dp))
                            .border(1.5.dp, colors.backBorder, RoundedCornerShape(19.dp))
                            .gClickable(
                                enabled = page > 0 && !permissionsStarted,
                                role = Role.Button
                            ) { go(page - 1) },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            ObIcons.BackChevron, contentDescription = tr("Previous"),
                            tint = colors.ink,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(Modifier.width(backGap))
                }
                PrimaryButton(
                    label = if (page == ObPages.lastIndex) tr("Allow Access") else tr("Continue"),
                    working = permissionsStarted,
                    colors = colors,
                    modifier = Modifier.weight(1f).onGloballyPositioned { coords ->
                        wipeCenter = coords.positionInRoot() + Offset(
                            coords.size.width / 2f, coords.size.height / 2f
                        )
                    }
                ) {
                    if (page < ObPages.lastIndex) go(page + 1) else onAllowAccess()
                }
            }
            Spacer(Modifier.height(28.dp))
        }

        // Permission guidance floats over page 5 while the system dialogs run,
        // so nothing jumps to a different screen after Allow Access.
        if (permissionsStarted && steps.isNotEmpty() && stepIndex < steps.size) {
            Column(
                Modifier.align(Alignment.BottomCenter)
                    .windowInsetsPadding(WindowInsets.systemBars)
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 132.dp)
                    .shadow(16.dp, RoundedCornerShape(16.dp))
                    .clip(RoundedCornerShape(16.dp))
                    .background(CardDark)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(
                        color = AccentLight, strokeWidth = 2.5.dp,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    GText(
                        steps[stepIndex].title, 13.5.sp, color = Color.White,
                        align = TextAlign.Center, lineHeight = 19.sp,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                }
                Spacer(Modifier.height(6.dp))
                // Safety exit only, in case a settings screen cannot open.
                GText(
                    tr("Continue without these"), 12.5.sp,
                    color = Color.White.copy(alpha = 0.65f),
                    modifier = Modifier.clip(RoundedCornerShape(8.dp))
                        .gClickable(role = Role.Button, onClick = onContinueWithout)
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }
    }
}

@Composable
private fun PrimaryButton(
    label: String,
    working: Boolean,
    colors: ObColors,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    // Shine sweep: 3.6 s ease-in-out, done by 60%, then rests off-button.
    val shimmer = kf(loopT(3600), EaseInOutCss, 0f to 0f, 0.6f to 1f, 1f to 1f)
    Box(
        modifier.height(58.dp)
            .shadow(
                18.dp, RoundedCornerShape(19.dp),
                ambientColor = colors.btnBg.copy(alpha = 0.45f),
                spotColor = colors.btnBg.copy(alpha = 0.45f)
            )
            .clip(RoundedCornerShape(19.dp))
            .background(colors.btnBg)
            .drawWithContent {
                drawContent()
                // 100deg band, transparent 35% / rgba(120,150,255,.25) 50% /
                // transparent 65%, translated -100% -> 100% of the button.
                val shift = (shimmer * 2f - 1f) * size.width
                drawRect(
                    brush = Brush.linearGradient(
                        colorStops = arrayOf(
                            0.35f to Color.Transparent,
                            0.5f to Color(0xFF7896FF).copy(alpha = 0.25f),
                            0.65f to Color.Transparent
                        ),
                        start = Offset(shift, size.height),
                        end = Offset(shift + size.width, 0f)
                    )
                )
            }
            .gClickable(enabled = !working, role = Role.Button, pressedScale = 0.96f, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (working) {
                CircularProgressIndicator(
                    color = colors.btnFg, strokeWidth = 2.5.dp,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(10.dp))
            }
            key(label) {
                val labelAlpha = remember { Animatable(0f) }
                LaunchedEffect(label) {
                    labelAlpha.animateTo(1f, tween(220, easing = EaseCss))
                }
                GText(
                    label, 16.sp, FontWeight(650), color = colors.btnFg,
                    letterSpacing = (-0.16).sp, maxLines = 1,
                    modifier = Modifier.graphicsLayer {
                        alpha = labelAlpha.value
                        translationY = (1f - labelAlpha.value) * 8.dp.toPx()
                    }
                )
            }
            Spacer(Modifier.width(10.dp))
            Icon(
                ObIcons.Arrow, contentDescription = null, tint = colors.btnFg,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

/** One onboarding page (stage + copy), revealed by the circular wipe. */
@Composable
private fun PageLayer(
    visit: PageVisit,
    settled: Boolean,
    wipe: () -> Float,
    wipeCenter: Offset?,
    colors: ObColors,
    exiting: Boolean = false
) {
    val data = ObPages[visit.page]
    val clock = remember(visit.key, settled) {
        Animatable(if (settled || GMotion.reduced) 2900f else 0f)
    }
    LaunchedEffect(visit.key, settled) {
        if (!settled && !GMotion.reduced) {
            clock.animateTo(2900f, tween(2900, easing = LinearEasing))
        }
    }
    // Previous page copy fades out fast so two pages' text never overlap
    // during the circular wipe.
    val copyAlpha = 1f
    val elapsed = clock.value

    Box(
        Modifier.fillMaxSize().graphicsLayer {
            val t = wipe()
            alpha = t.coerceIn(0f, 1f)
            translationY = (1f - alpha) * 18.dp.toPx()
        }
    ) {
        PageBackground(connectPage = visit.page == 3, colors = colors)
        // .sl padding: 76 top, 28 sides, 146 bottom (+ safe areas).
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val compact = maxHeight.value <= 700f
            Column(
                Modifier.fillMaxSize()
                    .windowInsetsPadding(WindowInsets.systemBars)
                    .padding(horizontal = 28.dp)
            ) {
                Spacer(Modifier.height(76.dp))
                BoxWithConstraints(
                    Modifier.weight(1f).fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    val scale = minOf(1f, maxWidth.value / 330f, maxHeight.value / 300f)
                        .coerceIn(0.55f, 1f)
                    val sceneP = slice(elapsed, 300f, 1300f)
                    Box(
                        Modifier.size(320.dp, 290.dp).graphicsLayer {
                            val sc = scale * (0.88f + 0.12f * sceneP)
                            scaleX = sc
                            scaleY = sc
                            alpha = if (visit.page == 2 || visit.page == 4) sceneP.coerceAtLeast(0.18f) else sceneP
                            // si keyframes: blur(6px) -> none. Pages 3-4 skip
                            // renderEffect entirely (defensive: no blank scene).
                            renderEffect = if (sceneP < 1f && visit.page != 2 && visit.page != 4) {
                                val r = (1f - sceneP) * 6.dp.toPx()
                                BlurEffect(r, r, TileMode.Decal)
                            } else null
                        }
                    ) {
                        when (visit.page) {
                            0 -> CloudScene(colors)
                            1 -> BackupScene(colors)
                            2 -> LibraryScene(colors, frozen = settled || exiting)
                            3 -> ConnectScene(colors)
                            else -> VaultScene(colors)
                        }
                    }
                }
                Box(Modifier.graphicsLayer { alpha = copyAlpha }) {
                    // New page kinetic text starts only as the wipe is
                    // nearly done, so it never garbles over the old copy.
                    CopyBlock(
                        data = data,
                        elapsed = if (settled) elapsed else (elapsed - 650f).coerceAtLeast(0f),
                        compact = compact, colors = colors
                    )
                }
                Spacer(Modifier.height(146.dp))
            }
        }
    }
}

@Composable
private fun PageBackground(connectPage: Boolean, colors: ObColors) {
    Canvas(Modifier.fillMaxSize()) {
        if (connectPage) {
            // The Connect page sits on plain white in the HTML.
            drawRect(if (colors.dark) Color(0xFF0E1116) else Color.White)
            return@Canvas
        }
        val stops = if (colors.dark) {
            listOf(
                0f to Color(0xFF141922), 0.42f to Color(0xFF10151F),
                0.75f to Color(0xFF0D1622), 1f to Color(0xFF12233A)
            )
        } else {
            listOf(
                0f to Color.White, 0.18f to Color(0xFFFBFCFE),
                0.42f to Color(0xFFF3F7FA), 0.68f to Color(0xFFE9F0F5),
                0.88f to Color(0xFFDCE7EF), 1f to Color(0xFFCFDEE9)
            )
        }
        drawRect(Brush.verticalGradient(*stops.toTypedArray()))
        // The HTML's three elliptical radial glows, in paint order (last
        // listed in CSS paints first, so bottom-left goes down first).
        fun glow(
            center: Offset,
            radiusX: Float,
            radiusY: Float,
            colorStops: Array<Pair<Float, Color>>
        ) {
            withTransform({ scale(1f, radiusY / radiusX, center) }) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colorStops = colorStops,
                        center = center,
                        radius = radiusX
                    ),
                    radius = radiusX,
                    center = center
                )
            }
        }
        val white = if (colors.dark) Color.White.copy(alpha = 0.10f) else Color.White
        glow(
            Offset(size.width * 0.04f, size.height * 0.78f),
            size.width * 0.80f, size.height * 0.40f,
            arrayOf(
                0f to white.copy(alpha = white.alpha * 0.45f),
                0.75f to Color.Transparent
            )
        )
        glow(
            Offset(size.width * 0.92f, size.height * 0.34f),
            size.width * 0.75f, size.height * 0.36f,
            arrayOf(
                0f to Color(0xFF78AADC).copy(alpha = 0.12f),
                0.72f to Color.Transparent
            )
        )
        glow(
            Offset(size.width / 2f, -size.height * 0.08f),
            size.width * 0.95f, size.height * 0.40f,
            arrayOf(
                0f to white,
                0.45f to white.copy(alpha = white.alpha * 0.55f),
                0.75f to Color.Transparent
            )
        )
    }
}

@Composable
private fun CopyBlock(data: ObPage, elapsed: Float, compact: Boolean, colors: ObColors) {
    val density = LocalDensity.current
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        // h1 clamp(27px, 7.6vw, 31px); vw is the full screen width, which
        // is this 28dp-padded column plus 56dp.
        val titleSize = if (compact) 26f
        else ((maxWidth.value + 56f) * 0.076f).coerceIn(27f, 31f)
        // .cp height: padding 2 top / 20 bottom (10 compact) around
        // eyebrow, title (min-height 2.28em) and description (min 43).
        val copyHeight = (2f + 13f + 12f + titleSize * 2.28f + 10f + 43.4f +
            if (compact) 10f else 20f).dp
        Column(Modifier.fillMaxWidth().height(copyHeight).padding(top = 2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    data.number, fontFamily = FontFamily.Monospace, fontSize = 11.sp,
                    fontWeight = FontWeight.Bold, letterSpacing = 1.98.sp,
                    color = colors.eyebrow
                )
                Spacer(Modifier.width(10.dp))
                // Fixed 30dp slot: the line scaleX-grows inside it, so the
                // label never shifts (a growing width would push it right).
                Box(Modifier.width(30.dp).height(2.dp)) {
                    Box(
                        Modifier.fillMaxSize()
                            .graphicsLayer {
                                scaleX = slice(elapsed, 400f, 1300f, LineEasing)
                                transformOrigin = TransformOrigin(0f, 0.5f)
                            }
                            .background(Accent)
                    )
                }
                Spacer(Modifier.width(10.dp))
                Text(
                    tr(data.label), fontFamily = FontFamily.Monospace, fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    // Letter spacing breaks Bangla/Hindi letter joining.
                    letterSpacing = if (tr(data.label).any { it.code > 127 }) 0.sp else 1.98.sp,
                    color = colors.eyebrow
                )
            }
            Spacer(Modifier.height(12.dp))
            Column {
                var charIndex = 0
                data.titleLines.forEach { rawLine ->
                    val line = tr(rawLine)
                    // .wd padding .06em top / .18em bottom (negative margins
                    // cancel it in layout) lets descenders show while the
                    // rising letters stay clipped.
                    val clipTop = with(density) { (titleSize * 0.06f).dp.toPx() }
                    val clipBottom = with(density) { (titleSize * 0.18f).dp.toPx() }
                    Row(
                        Modifier.height((titleSize * 1.14f).dp)
                            .drawWithContent {
                                clipRect(
                                    left = -clipBottom,
                                    top = -clipTop,
                                    right = size.width + clipBottom,
                                    bottom = size.height + clipBottom
                                ) { this@drawWithContent.drawContent() }
                            }
                            // First word's .06em margin + .04em padding.
                            .padding(start = (titleSize * 0.10f).dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        line.split(' ').forEachIndexed { wordIndex, word ->
                            if (wordIndex > 0) {
                                // Word gap: .2em of margins/padding, no space
                                // glyph, and spaces take no stagger slot.
                                Spacer(Modifier.width((titleSize * 0.20f).dp))
                            }
                            // Bangla/Hindi words rise whole: splitting
                            // them per letter breaks letter joining.
                            val pieces = if (word.any { it.code > 127 }) listOf(word)
                                else word.map { it.toString() }
                            pieces.forEach { piece ->
                                val p = slice(
                                    elapsed,
                                    360f + charIndex * 26f,
                                    360f + charIndex * 26f + 850f
                                )
                                charIndex += piece.length
                                Text(
                                    text = piece,
                                    fontFamily = MaterialTheme.typography.bodyLarge.fontFamily,
                                    fontSize = titleSize.sp,
                                    lineHeight = (titleSize * 1.14f).sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = if (piece.any { it.code > 127 }) 0.sp
                                        else (-titleSize * 0.032f).sp,
                                    color = colors.ink,
                                    maxLines = 1,
                                    modifier = Modifier.graphicsLayer {
                                        translationY = (1f - p) *
                                            (titleSize * 1.14f * 1.12f).dp.toPx()
                                        rotationZ = (1f - p) * 9f
                                    }
                                )
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            val descP = slice(elapsed, 1000f, 1800f, EaseCss)
            GText(
                tr(data.description),
                if (compact) 13.5.sp else 14.sp,
                color = colors.muted,
                lineHeight = if (compact) 20.9.sp else 21.7.sp,
                letterSpacing = if (tr(data.description).any { it.code > 127 }) 0.sp else (-0.07).sp,
                modifier = Modifier.width(314.dp).height(43.4.dp).graphicsLayer {
                    alpha = descP
                    translationY = (1f - descP) * 14.dp.toPx()
                }
            )
        }
    }
}

// ---------------------------------------------------------------------------
// Scenes. Each is drawn in the HTML's 320x290 stage coordinates.
// ---------------------------------------------------------------------------

@Composable
private fun MiniChip(
    icon: ImageVector,
    label: String,
    sub: String,
    colors: ObColors,
    modifier: Modifier = Modifier
) {
    Row(
        modifier
            .shadow(18.dp, RoundedCornerShape(16.dp), ambientColor = Color(0xFF1E3264).copy(alpha = 0.35f))
            .clip(RoundedCornerShape(16.dp))
            .background(colors.surface.copy(alpha = 0.94f))
            .border(1.dp, colors.surfaceBorder, RoundedCornerShape(16.dp))
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = Accent, modifier = Modifier.size(19.dp))
        Spacer(Modifier.width(8.dp))
        Column {
            GText(label, 12.sp, FontWeight.Bold, color = colors.ink, maxLines = 1)
            GText(sub, 10.5.sp, FontWeight.SemiBold, color = colors.muted, maxLines = 1)
        }
    }
}

/** 01 Cloud: logo core in orbiting rings, feature chips, ∞ NO LIMIT. */
@Composable
private fun BoxScope.CloudScene(colors: ObColors) {
    val spin = loopT(28000) * 360f
    val coreFloat = floatY(4200)
    // Logo stroke-draw, 3.2 s ease-in-out there and back. The CSS dash
    // lengths (cloud 1600, M 520) exceed the path lengths (~1425, ~445),
    // so each part only starts appearing part-way into the sweep.
    val drawT = loopT(3200)
    val drawHalf = if (drawT < 0.5f) EaseInOutCss.transform(drawT * 2f)
    else 1f - EaseInOutCss.transform((drawT - 0.5f) * 2f)
    val cloudP = ((1600f * drawHalf - 175f) / 1425f).coerceIn(0f, 1f)
    val mP = ((520f * drawHalf - 75f) / 445f).coerceIn(0f, 1f)
    val barFrac = kf(
        loopT(3200), EaseInOutCss, 0f to 0.38f, 0.5f to 0.82f, 1f to 0.38f
    )

    Canvas(Modifier.fillMaxSize()) {
        val center = Offset(160.dp.toPx(), 122.dp.toPx())
        drawCircle(
            color = Accent.copy(alpha = 0.28f), radius = 109.dp.toPx(),
            center = center, style = Stroke(width = 1.dp.toPx())
        )
        rotate(spin, center) {
            drawCircle(
                color = Accent.copy(alpha = 0.154f), radius = 136.dp.toPx(),
                center = center,
                style = Stroke(
                    width = 1.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(
                        floatArrayOf(6.dp.toPx(), 8.dp.toPx())
                    )
                )
            )
        }
    }
    Box(
        Modifier.align(Alignment.TopStart)
            .offset(x = 91.dp, y = (53f + coreFloat).dp)
            .size(138.dp)
            .shadow(
                26.dp, RoundedCornerShape(44.dp),
                ambientColor = Color(0xFF1559B8).copy(alpha = 0.55f),
                spotColor = Color(0xFF1559B8).copy(alpha = 0.55f)
            )
            .clip(RoundedCornerShape(44.dp))
            .cssGradient(
                150f, 0f to Accent, 0.62f to Color(0xFF1559B8), 1f to CardDark
            ),
        contentAlignment = Alignment.Center
    ) {
        MeghMark(
            width = 96.dp,
            cloudProgress = cloudP, mProgress = mP,
            cloudColor = Color.White, mColor = Color(0xFF7CC4FF)
        )
    }
    MiniChip(
        ObIcons.MiniPhoto, tr("Photos"), tr("Backed up"), colors,
        Modifier.align(Alignment.TopStart).offset(x = 10.dp, y = (28f + floatY(5000)).dp)
    )
    MiniChip(
        ObIcons.MiniVideo, tr("Videos"), tr("Safe in cloud"), colors,
        Modifier.align(Alignment.TopEnd).offset(x = (-10).dp, y = (66f + floatY(5000, 0.14f)).dp)
    )
    MiniChip(
        ObIcons.MiniDoc, tr("Files"), tr("Any size"), colors,
        Modifier.align(Alignment.BottomStart).offset(x = 18.dp, y = (-44f + floatY(5000, 0.24f)).dp)
    )
    Row(
        Modifier.align(Alignment.BottomEnd).offset(x = (-14).dp, y = (-32).dp)
            .shadow(14.dp, RoundedCornerShape(999.dp))
            .clip(RoundedCornerShape(999.dp))
            .background(colors.pillBg)
            .padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        GText("∞", 16.sp, FontWeight.ExtraBold, color = AccentLight, maxLines = 1)
        Spacer(Modifier.width(4.dp))
        GText(
            tr("NO LIMIT"), 12.sp, FontWeight.ExtraBold, color = colors.pillFg,
            // Letter spacing breaks Bangla/Hindi letter joining.
            letterSpacing = if (tr("NO LIMIT").any { it.code > 127 }) 0.sp else 1.2.sp,
            maxLines = 1
        )
    }
    Box(
        Modifier.align(Alignment.BottomCenter).offset(y = (-6).dp)
            .width(220.dp).height(8.dp).clip(RoundedCornerShape(99.dp))
            .background(colors.track)
    ) {
        Box(
            Modifier.fillMaxHeight().fillMaxWidth(if (GMotion.reduced) 0.6f else barFrac)
                .clip(RoundedCornerShape(99.dp))
                .background(Brush.horizontalGradient(listOf(AccentLight, Accent)))
        )
    }
}

/** 02 Backup: phone mockup with grid + progress, logo badge, auto-backup tag. */
@Composable
private fun BoxScope.BackupScene(colors: ObColors) {
    val phoneFloat = floatY(4500)
    val progFrac = kf(
        loopT(3000), EaseInOutCss, 0f to 0.72f, 0.5f to 0.92f, 1f to 0.72f
    )

    Box(
        Modifier.align(Alignment.Center).offset(y = phoneFloat.dp)
            .size(150.dp, 258.dp)
            .shadow(34.dp, RoundedCornerShape(34.dp), ambientColor = Color.Black.copy(alpha = 0.45f))
            .clip(RoundedCornerShape(34.dp))
            .background(CardDark)
            .padding(10.dp)
    ) {
        Column(
            Modifier.fillMaxSize().clip(RoundedCornerShape(26.dp))
                .background(
                    Brush.verticalGradient(
                        if (colors.dark) listOf(Color(0xFF1C2733), Color(0xFF12202F))
                        else listOf(Color.White, Color(0xFFE8F1FF))
                    )
                )
                .padding(horizontal = 12.dp, vertical = 16.dp)
        ) {
            Box(
                Modifier.align(Alignment.CenterHorizontally)
                    .width(46.dp).height(5.dp).clip(RoundedCornerShape(9.dp))
                    .background(CardDark.copy(alpha = 0.85f))
            )
            Spacer(Modifier.height(16.dp))
            val tiles = listOf(
                AccentLight to Accent,
                CardDark to CardDark,
                colors.track to colors.track,
                Color(0xFF34363F) to CardDark
            )
            tiles.chunked(2).forEachIndexed { rowIndex, rowTiles ->
                if (rowIndex > 0) Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    rowTiles.forEach { (from, to) ->
                        Box(
                            Modifier.weight(1f).height(48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .cssGradient(145f, 0f to from, 1f to to)
                        )
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            Box(
                Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(9.dp))
                    .background(colors.track)
            ) {
                Box(
                    Modifier.fillMaxHeight()
                        .fillMaxWidth(if (GMotion.reduced) 0.82f else progFrac)
                        .clip(RoundedCornerShape(9.dp)).background(Accent)
                )
            }
            Spacer(Modifier.height(14.dp))
            Box(
                Modifier.fillMaxWidth().height(9.dp).clip(RoundedCornerShape(9.dp))
                    .background(colors.skeleton)
            )
            Spacer(Modifier.height(14.dp))
            Box(
                Modifier.fillMaxWidth(0.62f).height(9.dp).clip(RoundedCornerShape(9.dp))
                    .background(colors.skeleton)
            )
        }
    }
    Box(
        Modifier.align(Alignment.Center)
            .offset(x = 89.dp, y = (-57f + phoneFloat + floatY(2600)).dp)
            .size(76.dp)
            .shadow(20.dp, CircleShape, ambientColor = Accent.copy(alpha = 0.6f))
            .clip(CircleShape)
            .background(Accent)
            .border(6.dp, if (colors.dark) Color(0xFF12202F) else Color(0xFFE8F1FF), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        MeghMark(width = 48.dp, cloudColor = Color.White, mColor = Color(0xFFBFE3FF))
    }
    Column(
        Modifier.align(Alignment.BottomStart)
            .offset(x = 27.dp, y = (-68f + phoneFloat + floatY(3000)).dp)
            .shadow(16.dp, RoundedCornerShape(16.dp), ambientColor = Color(0xFF1E3264).copy(alpha = 0.35f))
            .clip(RoundedCornerShape(16.dp))
            .background(colors.surface)
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(8.dp).clip(CircleShape).background(GreenDot))
            Spacer(Modifier.width(6.dp))
            GText(tr("Auto backup"), 12.sp, FontWeight.Bold, color = colors.ink, maxLines = 1, lineHeight = 16.2.sp)
        }
        GText(
            tr("Photos & videos"), 12.sp, FontWeight.Bold, color = colors.ink,
            maxLines = 1, lineHeight = 16.2.sp
        )
    }
}

/** 03 Library: nine tiles scatter, then sort into the glass grid, on a loop. */
@Composable
private fun BoxScope.LibraryScene(colors: ObColors, frozen: Boolean = false) {
    // Frozen while this page is exiting: the previous-page layer remounts
    // during the wipe, and restarting unsorted made scattered, clipped
    // tiles flash before the next page arrived. Stay sorted and still.
    var sorted by remember { mutableStateOf(GMotion.reduced || frozen) }
    LaunchedEffect(Unit) {
        if (GMotion.reduced || frozen) return@LaunchedEffect
        // Scatter stays clearly visible on entry before sorting.
        delay(1100)
        sorted = true
        while (true) {
            delay(4600)
            sorted = false
            // Fast unsort (550ms, no stagger) + hold, so the scatter
            // state is fully reached and seen every cycle.
            delay(1500)
            sorted = true
        }
    }
    val panelAlpha by animateFloatAsState(
        if (sorted) 1f else 0f, tween(1000, easing = EaseCss), label = "panelA"
    )
    val dotsAlpha by animateFloatAsState(
        if (sorted) 0.55f else 0f,
        tween(1200, delayMillis = 200, easing = EaseCss), label = "dotsA"
    )
    val panelScale by animateFloatAsState(
        if (sorted) 1f else 0.97f, tween(1200, easing = TileEasing), label = "panelS"
    )

    Box(
        Modifier.offset(x = 6.dp, y = 19.dp).size(308.dp, 252.dp)
            .graphicsLayer { alpha = panelAlpha; scaleX = panelScale; scaleY = panelScale }
            .clip(RoundedCornerShape(30.dp))
            .cssGradient(
                160f,
                0f to Color.White.copy(alpha = 0.78f),
                1f to Color.White.copy(alpha = 0.38f)
            )
            .border(1.dp, Color.White.copy(alpha = 0.85f), RoundedCornerShape(30.dp))
            .drawWithContent {
                drawContent()
                // Reference inset top highlight: inset 0 1px 0 #fff.
                drawLine(
                    Color.White, Offset(30.dp.toPx(), 1.dp.toPx()),
                    Offset(size.width - 30.dp.toPx(), 1.dp.toPx()),
                    strokeWidth = 1.dp.toPx(), cap = StrokeCap.Round
                )
            }
    ) {
        Canvas(Modifier.fillMaxSize().graphicsLayer { alpha = dotsAlpha }) {
            val step = 22.dp.toPx()
            var y = step / 2f
            while (y < size.height) {
                var x = step / 2f
                while (x < size.width) {
                    drawCircle(Accent.copy(alpha = 0.16f), radius = 1.dp.toPx(), center = Offset(x, y))
                    x += step
                }
                y += step
            }
        }
    }

    // Curated small offsets: tiles drift a short way into the grid —
    // smooth and professional, never flying across the stage.
    // Reference scatter offsets/rotations, hubahu.
    // Offsets stay inside the 320x290 stage (tile 86x66), so scattered
    // tiles are never clipped at the right/bottom edge.
    val offsets = listOf(
        Triple(-18f, -24f, -8f), Triple(14f, -30f, 7f), Triple(18f, -14f, -6f),
        Triple(-18f, 16f, 7f), Triple(0f, 26f, -5f), Triple(18f, 12f, 8f),
        Triple(-16f, 32f, -7f), Triple(12f, 32f, 6f), Triple(16f, 24f, -8f)
    )
    val icons = listOf(ObIcons.TilePhoto, ObIcons.TileVideo, ObIcons.TileDoc)
    val labels = listOf(tr("Photos"), tr("Videos"), tr("Files"))
    for (k in 0 until 9) {
        val row = k / 3
        val col = k % 3
        val gridX = 20f + col * 97f
        val gridY = 35f + row * 77f
        val (ox, oy, rotation) = offsets[k]
        val spec = if (sorted) tween<androidx.compose.ui.unit.Dp>(750, delayMillis = k * 70, easing = TileEasing) else tween(550, easing = TileEasing)
        val x by animateDpAsState((if (sorted) gridX else gridX + ox).dp, spec, label = "tileX$k")
        val y by animateDpAsState((if (sorted) gridY else gridY + oy).dp, spec, label = "tileY$k")
        val rot by animateFloatAsState(
            if (sorted) 0f else rotation,
            if (sorted) tween(750, delayMillis = k * 70, easing = TileEasing) else tween(550, easing = TileEasing), label = "tileR$k"
        )
        val tileScale by animateFloatAsState(
            if (sorted) 1f else 0.94f,
            if (sorted) tween(1450, delayMillis = k * 70, easing = TileEasing) else tween(550, easing = TileEasing), label = "tileS$k"
        )
        // Unsorted: linear-gradient(160deg, #fff, #F2F6FC). Sorted rows
        // recolour to 145deg blue / near-black gradients; row 3 stays.
        val plainFrom = Color.White
        val plainTo = Color(0xFFF2F6FC)
        val sortedFrom = when (row) {
            0 -> AccentLight
            1 -> Color(0xFF2C2E36)
            else -> plainFrom
        }
        val sortedTo = when (row) {
            0 -> Accent
            1 -> Color(0xFF15161A)
            else -> plainTo
        }
        val bgFrom by animateColorAsState(
            if (sorted) sortedFrom else plainFrom,
            tween(900, delayMillis = k * 70, easing = EaseCss), label = "tileBgF$k"
        )
        val bgTo by animateColorAsState(
            if (sorted) sortedTo else plainTo,
            tween(900, delayMillis = k * 70, easing = EaseCss), label = "tileBgT$k"
        )
        val bgAngle by animateFloatAsState(
            if (sorted && row < 2) 145f else 160f,
            tween(900, delayMillis = k * 70, easing = EaseCss), label = "tileBgA$k"
        )
        val fg by animateColorAsState(
            if (sorted && row < 2) Color.White else CardDark,
            tween(900, delayMillis = k * 70, easing = EaseCss), label = "tileFg$k"
        )
        val tileAlpha by animateFloatAsState(
            if (sorted) 1f else 0.88f,
            tween(900, delayMillis = k * 70, easing = EaseCss), label = "tileAlpha$k"
        )
        val kind = (k * 2 + row) % 3
        Column(
            Modifier.offset(x = x, y = y).size(86.dp, 66.dp)
                .graphicsLayer {
                    rotationZ = rot
                    scaleX = tileScale
                    scaleY = tileScale
                    alpha = tileAlpha
                }
                .clip(RoundedCornerShape(18.dp))
                .cssGradient(bgAngle, 0f to bgFrom, 1f to bgTo)
                .border(1.dp, Color(0xFF12141A).copy(alpha = 0.06f), RoundedCornerShape(18.dp))
                .drawWithContent {
                    drawContent()
                    drawLine(
                        Color.White.copy(alpha = if (sorted && row < 2) 0.55f else 1f),
                        Offset(18.dp.toPx(), 1.dp.toPx()),
                        Offset(size.width - 18.dp.toPx(), 1.dp.toPx()),
                        strokeWidth = 1.dp.toPx(), cap = StrokeCap.Round
                    )
                },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(icons[kind], contentDescription = null, tint = fg, modifier = Modifier.size(24.dp))
            Spacer(Modifier.height(4.dp))
            GText(
                labels[kind].uppercase(), 9.5.sp, FontWeight.Bold,
                color = fg.copy(alpha = 0.72f),
                // Letter spacing breaks Bangla/Hindi letter joining.
                letterSpacing = if (labels[kind].any { it.code > 127 }) 0.sp else 0.76.sp,
                maxLines = 1
            )
        }
    }
}

/**
 * 04 Connect: clean professional logo merge (reference FINAL11 style).
 * Equal Telegram and Megh Drive circular badges slide together on a
 * dotted link; Telegram shrinks and fades behind, the exact Megh logo
 * settles in the centre with a soft ring pulse and green check.
 * Pure transform/alpha animation — no gooey filter, no canvas math,
 * so the scene can never paint blank or crash.
 */
@Composable
private fun BoxScope.ConnectScene(colors: ObColors) {
    val t = loopT(5600)
    val merge = CubicBezierEasing(0.65f, 0f, 0.25f, 1f)
    // Badge distance from centre: apart -> merged -> hold -> apart.
    val dx = kf(t, merge, 0f to 82f, 0.24f to 82f, 0.54f to 0f, 0.82f to 0f, 0.96f to 82f, 1f to 82f)
    val tgScale = kf(t, merge, 0f to 1f, 0.24f to 1f, 0.44f to 0.82f, 0.54f to 0.55f, 0.82f to 0.55f, 0.96f to 1f, 1f to 1f)
    val tgAlpha = kf(t, EaseInOutCss, 0f to 1f, 0.44f to 1f, 0.54f to 0f, 0.86f to 0f, 0.96f to 1f, 1f to 1f)
    val meghScale = kf(t, merge, 0f to 1f, 0.24f to 1f, 0.44f to 1.02f, 0.54f to 1.16f, 0.64f to 1.10f, 0.82f to 1.10f, 0.96f to 1f, 1f to 1f)
    val linkAlpha = kf(t, EaseInOutCss, 0f to 0f, 0.16f to 1f, 0.34f to 1f, 0.44f to 0f, 1f to 0f)
    val ringScale = kf(t, EaseCss, 0f to 0.72f, 0.46f to 0.72f, 0.76f to 1.28f, 1f to 1.28f)
    val ringAlpha = kf(t, EaseCss, 0f to 0f, 0.46f to 0f, 0.56f to 0.85f, 0.76f to 0f, 1f to 0f)
    val checkP = kf(t, TileEasing, 0f to 0f, 0.52f to 0f, 0.62f to 1f, 0.82f to 1f, 0.90f to 0f, 1f to 0f)
    val blink = kf(loopT(1600), EaseCss, 0f to 1f, 0.5f to 0.3f, 1f to 1f)

    Box(Modifier.offset(y = 6.dp).size(320.dp, 232.dp)) {
        // Dotted link between the badges while they approach.
        Canvas(Modifier.fillMaxSize().graphicsLayer { alpha = linkAlpha }) {
            drawLine(
                color = Color(0xFF1B2A4A).copy(alpha = 0.35f),
                start = Offset(85.dp.toPx(), 104.dp.toPx()),
                end = Offset(235.dp.toPx(), 104.dp.toPx()),
                strokeWidth = 2.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 6.dp.toPx()))
            )
        }
        // Soft ring pulse when the merge completes.
        Box(
            Modifier.align(Alignment.TopCenter).offset(y = 38.dp).size(132.dp)
                .graphicsLayer { alpha = ringAlpha; scaleX = ringScale; scaleY = ringScale }
                .border(2.dp, Accent.copy(alpha = 0.55f), CircleShape)
        )
        // Telegram badge (behind).
        Box(
            Modifier.align(Alignment.TopCenter).offset(x = (-dx).dp, y = 54.dp).size(100.dp)
                .graphicsLayer { alpha = tgAlpha; scaleX = tgScale; scaleY = tgScale }
                .clip(CircleShape)
                .cssGradient(145f, 0f to Color(0xFF37B6F2), 1f to Color(0xFF229ED9)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                ObIcons.Plane, contentDescription = null, tint = Color.White,
                modifier = Modifier.offset(x = (-2).dp).size(54.dp)
            )
        }
        // Megh Drive badge (front): exact logo on white. Outer Box is
        // unclipped so the green check is never cut by the circle clip.
        Box(
            Modifier.align(Alignment.TopCenter).offset(x = dx.dp, y = 54.dp).size(100.dp)
                .graphicsLayer { scaleX = meghScale; scaleY = meghScale }
        ) {
            Box(
                Modifier.fillMaxSize()
                    .clip(CircleShape)
                    .background(Color.White)
                    .border(1.dp, Color(0xFF1B2A4A).copy(alpha = 0.08f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                MeghMark(width = 76.dp)
            }
            if (checkP > 0f) {
                Box(
                    Modifier.align(Alignment.BottomEnd).offset(x = 2.dp, y = 2.dp).size(30.dp)
                        .graphicsLayer { alpha = checkP; scaleX = 0.5f + 0.5f * checkP; scaleY = 0.5f + 0.5f * checkP }
                        .clip(CircleShape).background(GreenDot)
                        .border(3.dp, Color.White, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(Modifier.size(15.dp)) {
                        drawLine(Color.White, Offset(size.width * 0.22f, size.height * 0.55f),
                            Offset(size.width * 0.42f, size.height * 0.75f), strokeWidth = 2.4.dp.toPx(), cap = StrokeCap.Round)
                        drawLine(Color.White, Offset(size.width * 0.42f, size.height * 0.75f),
                            Offset(size.width * 0.80f, size.height * 0.28f), strokeWidth = 2.4.dp.toPx(), cap = StrokeCap.Round)
                    }
                }
            }
        }
    }
    Row(
        Modifier.align(Alignment.BottomCenter).offset(y = (-10).dp)
            .shadow(14.dp, RoundedCornerShape(16.dp), ambientColor = Color(0xFF283C6E).copy(alpha = 0.3f))
            .clip(RoundedCornerShape(16.dp))
            .background(colors.surface)
            .padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(8.dp).graphicsLayer { alpha = blink }
                .clip(CircleShape).background(GreenDot)
        )
        Spacer(Modifier.width(8.dp))
        GText(tr("Ready to connect"), 12.5.sp, FontWeight(650), color = colors.ink, maxLines = 1)
    }
}

/** 05 Vault: dark protected card, shield, blurred rows, privacy pill. */
@Composable
private fun BoxScope.VaultScene(colors: ObColors) {
    val shieldFloat = floatY(2000)
    val lockIn = remember { Animatable(if (GMotion.reduced) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (!GMotion.reduced) lockIn.animateTo(1f, tween(1200, easing = TileEasing))
    }
    val glowPulse = kf(loopT(2000), EaseInOutCss, 0f to 0f, 0.5f to 1f, 1f to 0f)

    // Reference geometry in the 320x290 stage: 238x250 card centred,
    // pill overlapping its bottom edge by 13dp (bottom:-13px).
    Box(Modifier.align(Alignment.Center).size(238.dp, 263.dp)) {
        // Soft blue halo behind the shield end of the card.
        Box(
            Modifier.align(Alignment.TopCenter).offset(y = 2.dp).size(150.dp)
                .graphicsLayer {
                    alpha = 0.35f + 0.35f * glowPulse
                    val sc = 0.92f + 0.10f * glowPulse
                    scaleX = sc
                    scaleY = sc
                }
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        listOf(Accent.copy(alpha = 0.28f), Color.Transparent)
                    )
                )
        )
        Box(
            Modifier.align(Alignment.TopCenter).size(238.dp, 250.dp)
                .shadow(34.dp, RoundedCornerShape(34.dp), ambientColor = Color.Black.copy(alpha = 0.55f))
                .clip(RoundedCornerShape(34.dp))
                .cssGradient(160f, 0f to Color(0xFF22242E), 1f to Color(0xFF14151A))
                .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(34.dp))
                .drawWithContent {
                    drawContent()
                    // Reference inset top highlight.
                    drawLine(
                        Color.White.copy(alpha = 0.14f),
                        Offset(34.dp.toPx(), 1.dp.toPx()),
                        Offset(size.width - 34.dp.toPx(), 1.dp.toPx()),
                        strokeWidth = 1.dp.toPx(), cap = StrokeCap.Round
                    )
                }
                .padding(22.dp)
        ) {
            Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(contentAlignment = Alignment.Center) {
                    Box(
                        Modifier.offset(y = shieldFloat.dp).size(96.dp)
                            .graphicsLayer {
                                alpha = 0.25f + 0.45f * glowPulse
                                val sc = 0.94f + 0.08f * glowPulse
                                scaleX = sc
                                scaleY = sc
                            }
                            .border(1.dp, Accent.copy(alpha = 0.35f), RoundedCornerShape(34.dp))
                    )
                    Box(
                        Modifier.offset(y = shieldFloat.dp).size(82.dp)
                            .shadow(18.dp, RoundedCornerShape(28.dp), ambientColor = Accent.copy(alpha = 0.35f))
                            .clip(RoundedCornerShape(28.dp))
                            .background(Accent.copy(alpha = 0.14f))
                            .border(1.dp, Accent.copy(alpha = 0.45f), RoundedCornerShape(28.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            ObIcons.ShieldLock, contentDescription = null,
                            tint = AccentLight,
                            modifier = Modifier.size(42.dp).graphicsLayer {
                                val sc = 0.6f + 0.4f * lockIn.value
                                scaleX = sc
                                scaleY = sc
                                alpha = lockIn.value.coerceAtLeast(0.18f)
                            }
                        )
                    }
                }
                // Shield margin-bottom 14 + first row margin-top 10.
                Spacer(Modifier.height(24.dp))
                repeat(2) { row ->
                    if (row > 0) Spacer(Modifier.height(10.dp))
                    val rowIn = slice(lockIn.value * 1200f, 250f + row * 180f, 950f + row * 180f)
                    Row(
                        Modifier.fillMaxWidth().height(38.dp)
                            .graphicsLayer {
                                alpha = rowIn.coerceAtLeast(0.18f)
                                translationY = (1f - rowIn) * 10.dp.toPx()
                            }
                            .clip(RoundedCornerShape(13.dp))
                            .background(Color.White.copy(alpha = 0.07f))
                            .border(1.dp, Color.White.copy(alpha = 0.07f), RoundedCornerShape(13.dp))
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            Modifier.size(22.dp).clip(RoundedCornerShape(7.dp))
                                .background(Color.White.copy(alpha = 0.14f))
                        )
                        Spacer(Modifier.width(10.dp))
                        Box(
                            Modifier.weight(1f).height(7.dp).clip(RoundedCornerShape(9.dp))
                                .cssGradient(
                                    90f,
                                    0f to Color.White.copy(alpha = 0.34f),
                                    1f to Color.White.copy(alpha = 0.18f)
                                )
                        )
                    }
                }
            }
        }
        Box(
            Modifier.align(Alignment.BottomCenter)
                .shadow(16.dp, RoundedCornerShape(999.dp), ambientColor = Color.Black.copy(alpha = 0.4f))
                .clip(RoundedCornerShape(999.dp))
                .background(Color.White)
                .padding(horizontal = 15.dp, vertical = 9.dp)
        ) {
            GText(
                tr("Private & protected"), 12.sp, FontWeight(750),
                color = Color(0xFF12141A), maxLines = 1
            )
        }
    }
}
