package com.drdisagree.teledrive.presentation.gochao

import com.drdisagree.teledrive.presentation.common.tr

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.material3.LocalContentColor
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.lerp
import com.drdisagree.teledrive.presentation.theme.LocalMeghThemeKind
import com.drdisagree.teledrive.presentation.theme.MeghThemeKind
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Megh Drive design system: the exact colours, sizes and icons of the approved v3 mockups
 * (ui-mockup/v3.html). Sizes are in dp = mockup CSS px.
 */
object G {
    // Raw Megh (default) palette. The public tokens below return these ONLY in
    // the default theme; Black & white and every accent colour remap every
    // token, so changing theme recolours cards, tiles, chips, buttons, the
    // bottom bar and every page — nothing keeps the old colours.
    private val RawTgBlue = Color(0xFF229ED9)
    private val RawViolet = Color(0xFF7B6CFF)
    private val RawCardBlue = Color(0xFF1E96E0)
    private val RawCardViolet = Color(0xFF6A5BFF)
    private val RawPink = Color(0xFFFF6B8B)
    private val RawRose = Color(0xFFE5486D)
    private val RawGreen = Color(0xFF2BB660)
    private val RawMint = Color(0xFF14A877)
    private val RawAmber = Color(0xFFF5A623)
    private val RawOchre = Color(0xFFE0920F)
    private val RawDanger = Color(0xFFE5603D)
    private val RawGoldA = Color(0xFFFFD36E)
    private val RawGoldB = Color(0xFFF5A623)
    private val RawGoldText = Color(0xFF2A1A00)
    private val RawGoldStar = Color(0xFFFFC24B)
    private val RawGoldSoft = Color(0xFFFFF8E8)

    @Composable
    private fun pick(megh: Color, mono: Color, accent: Color): Color =
        when (LocalMeghThemeKind.current) {
            MeghThemeKind.MEGH -> megh
            MeghThemeKind.MONO -> mono
        }

    // Mono ink follows context so nothing ever vanishes: white inside the
    // black boxes (light), black inside the white boxes (dark), and the
    // background's own text colour outside boxes.
    @get:Composable private val monoInk: Color
        get() = when {
            LocalGHero.current -> heroText
            LocalGInCard.current -> MaterialTheme.colorScheme.onSurface
            else -> MaterialTheme.colorScheme.onBackground
        }
    @get:Composable private val grey: Color get() = muted
    @get:Composable private val mid: Color get() = monoInk

    /** Black & white in light mode: white background, black boxes, white inside. */
    @get:Composable val isMonoLight: Boolean
        get() = LocalMeghThemeKind.current == MeghThemeKind.MONO && !isDark
    /** Black & white in dark mode: black background, white boxes, black inside. */
    @get:Composable val isMonoDark: Boolean
        get() = LocalMeghThemeKind.current == MeghThemeKind.MONO && isDark

    /** Text/icon colour on hero gradients (navy/black/accent, white in mono dark). */
    @get:Composable val heroText: Color get() = if (isMonoDark) Color.Black else Color.White
    /** Foreground for a heroText-filled chip sitting on a hero gradient. */
    @get:Composable val heroChipFg: Color
        get() = when {
            isMonoDark -> Color.White
            isMonoLight -> Color(0xFF111111)
            else -> Color(0xFF1B2A4A)
        }
    /** Approximate hero surface colour (rings/borders drawn on a hero). */
    @get:Composable val heroSurface: Color
        get() = when {
            isMonoDark -> Color.White
            isMonoLight -> Color(0xFF111111)
            else -> Color(0xFF1B2A4A)
        }

    @get:Composable val TgBlue: Color get() = pick(RawTgBlue, monoInk, MaterialTheme.colorScheme.primary)
    /** Folder icons are always blue, in light and dark mode alike. */
    val FolderBlue: Color = Color(0xFF229ED9)
    @get:Composable val Violet: Color get() = pick(RawViolet, mid, MaterialTheme.colorScheme.tertiary)
    @get:Composable val CardBlue: Color get() = pick(RawCardBlue, monoInk, MaterialTheme.colorScheme.primary)
    @get:Composable val CardViolet: Color get() = pick(RawCardViolet, mid, MaterialTheme.colorScheme.tertiary)
    @get:Composable val Pink: Color get() = pick(RawPink, grey, MaterialTheme.colorScheme.secondary)
    @get:Composable val Rose: Color get() = pick(RawRose, monoInk, MaterialTheme.colorScheme.secondary)
    @get:Composable val Green: Color get() = pick(RawGreen, grey, MaterialTheme.colorScheme.tertiary)
    @get:Composable val Mint: Color get() = pick(RawMint, monoInk, MaterialTheme.colorScheme.primary)
    @get:Composable val Amber: Color get() = pick(RawAmber, grey, MaterialTheme.colorScheme.secondary)
    @get:Composable val Ochre: Color get() = pick(RawOchre, monoInk, MaterialTheme.colorScheme.secondary)
    @get:Composable val Danger: Color get() = pick(RawDanger, monoInk, MaterialTheme.colorScheme.error)
    // Gold surfaces are context-inverse in Black & white: a black pill/button
    // with white text on the white page (light), white with black text on the
    // black page (dark), and the opposite inside a box — so Get Pro, PRO
    // chips and Renew can never blend into what they sit on.
    @get:Composable private val goldSurface: Color
        get() = when {
            LocalGHero.current -> heroText
            LocalGInCard.current -> MaterialTheme.colorScheme.onSurface
            else -> MaterialTheme.colorScheme.onBackground
        }
    @get:Composable private val goldOnSurface: Color
        get() = when {
            LocalGHero.current -> heroChipFg
            LocalGInCard.current -> MaterialTheme.colorScheme.surface
            else -> MaterialTheme.colorScheme.background
        }
    @get:Composable val GoldA: Color get() = pick(RawGoldA, goldSurface, RawGoldA)
    @get:Composable val GoldB: Color get() = pick(RawGoldB, goldSurface, RawGoldB)
    @get:Composable val GoldText: Color get() = pick(RawGoldText, goldOnSurface, RawGoldText)
    @get:Composable val GoldStar: Color get() = pick(RawGoldStar, monoInk, RawGoldStar)
    @get:Composable val GoldSoft: Color get() = if (LocalMeghThemeKind.current == MeghThemeKind.MONO) MaterialTheme.colorScheme.surfaceContainerHigh else if (isDark) Color(0xFF3D2E05) else Color(0xFFFFF3D6)
    @get:Composable val Ink: Color get() = text
    @get:Composable val NavIdle: Color
        get() = when {
            isMonoLight -> Color(0xFFBDBDBD) // on the black bar
            isMonoDark -> Color(0xFF595959) // on the white bar
            !isDark -> Color(0xFF8A8A8A)
            else -> Color(0xFFA8A8B3)
        }

    @get:Composable val brandGradient: Brush
        get() = when (LocalMeghThemeKind.current) {
            MeghThemeKind.MONO -> Brush.linearGradient(
                if (isDark) listOf(Color.White, Color(0xFFE2E2E2))
                else listOf(Color(0xFF111111), Color(0xFF333333)))
            MeghThemeKind.MEGH -> Brush.linearGradient(
                if (isDark) listOf(Color.White, Color.White)
                else listOf(Color.Black, Color.Black))
        }
    @get:Composable val cloudGradient: Brush
        get() = when (LocalMeghThemeKind.current) {
            MeghThemeKind.MONO -> Brush.linearGradient(
                if (isDark) listOf(Color.White, Color(0xFFE2E2E2))
                else listOf(Color(0xFF111111), Color(0xFF262626)),
                start = Offset(0f, 0f), end = Offset(900f, 760f))
            MeghThemeKind.MEGH -> Brush.linearGradient(listOf(RawCardBlue, RawCardViolet), start = Offset(0f, 0f), end = Offset(900f, 760f))
        }
    @get:Composable val goldGradient: Brush
        get() = Brush.linearGradient(listOf(GoldA, GoldB))

    /** Home duo-card backgrounds (cloud / phone): dark brand gradients with
     *  white text; black in mono light, white in mono dark. */
    @get:Composable val duoCloudColors: List<Color>
        get() {
            return when (LocalMeghThemeKind.current) {
                MeghThemeKind.MEGH -> if (isDark) listOf(Color(0xFF0E2A44), Color(0xFF1B1B40))
                    else listOf(Color.Black, Color.Black)
                MeghThemeKind.MONO -> if (isDark) listOf(Color.White, Color(0xFFE8E8E8))
                    else listOf(Color(0xFF111111), Color(0xFF262626))
            }
        }
    @get:Composable val duoPhoneColors: List<Color>
        get() {
            return when (LocalMeghThemeKind.current) {
                MeghThemeKind.MEGH -> if (isDark) listOf(Color(0xFF211C47), Color(0xFF33182B))
                    else listOf(Color.Black, Color.Black)
                MeghThemeKind.MONO -> if (isDark) listOf(Color.White, Color(0xFFE8E8E8))
                    else listOf(Color(0xFF111111), Color(0xFF262626))
            }
        }

    /** Plan/Pro hero card background. */
    @get:Composable val heroColors: List<Color>
        get() {
            return when (LocalMeghThemeKind.current) {
                MeghThemeKind.MEGH -> if (isDark) listOf(Color(0xFF14263F), Color(0xFF241B45), Color(0xFF2E1B38))
                    else listOf(Color(0xFF1B2A4A), Color(0xFF1E3A66), Color(0xFF33255E))
                MeghThemeKind.MONO -> if (isDark) listOf(Color.White, Color(0xFFF2F2F2), Color(0xFFE8E8E8))
else listOf(Color(0xFF111111), Color(0xFF1C1C1C), Color(0xFF262626))
            }
        }
    /** Payment summary hero. */
    @get:Composable val payHeroColors: List<Color>
        get() {
            return when (LocalMeghThemeKind.current) {
                MeghThemeKind.MEGH -> listOf(Color(0xFF1C2238), Color(0xFF2B2350))
                MeghThemeKind.MONO -> if (isDark) listOf(Color.White, Color(0xFFE8E8E8))
                    else listOf(Color(0xFF111111), Color(0xFF262626))
            }
        }
    /** Inset panel inside the profile hero; always contrasts heroText. */
    @get:Composable val goldSoftColors: List<Color>
        get() = when (LocalMeghThemeKind.current) {
            MeghThemeKind.MONO -> if (isDark) listOf(Color(0xFFEDEDED), Color(0xFFE2E2E2))
                else listOf(Color(0xFF2A2A2A), Color(0xFF1C1C1C))
            else -> listOf(Color(0xFF4A3603), Color(0xFF3D2E05))
        }

    val CardShape = RoundedCornerShape(20.dp)
    val TileShape = RoundedCornerShape(14.dp)
    val QuickShape = RoundedCornerShape(16.dp)
    val ButtonShape = RoundedCornerShape(14.dp)

    @get:Composable val bg: Color get() = MaterialTheme.colorScheme.background
    // Cached: a fresh 49-stop gradient on every recomposition forced the
    // full-screen background to repaint constantly.
    @get:Composable val bgBrush: Brush
        get() {
            val dark = isDark
            val base = bg
            return remember(dark, base) {
                if (dark) Brush.verticalGradient(listOf(base, base))
                else LightBgBrush
            }
        }
    @get:Composable val card: Color get() = MaterialTheme.colorScheme.surfaceContainerLowest
    @get:Composable val border: Color get() = MaterialTheme.colorScheme.outlineVariant
    @get:Composable val chip: Color get() = MaterialTheme.colorScheme.surfaceContainerHigh
    /** Inner box on a card: light grey in light mode (never melts into the
     *  white card), dark grey in dark mode — the two are opposites. */
    @get:Composable val innerBox: Color
        get() = if (isDark) Color(0xFF2A2E35) else Color(0xFFF2F4F7)
    @get:Composable val innerBorder: Color
        get() = if (isDark) Color.White.copy(alpha = 0.16f) else Color(0xFFBFCEDC)
    // Text follows where it sits: hero gradient, card/box, or background.
    // Every combination is matched so text never blends into its surface.
    @get:Composable val text: Color
        get() = when {
            LocalGInverse.current -> inverseOnBox
            LocalGHero.current -> heroText
            LocalGInCard.current -> MaterialTheme.colorScheme.onSurface
            else -> MaterialTheme.colorScheme.onBackground
        }
    @get:Composable val muted: Color
        get() = when {
            LocalGInverse.current -> inverseOnBox.copy(alpha = 0.72f)
            LocalGHero.current -> heroText.copy(alpha = 0.72f)
            isMonoLight && LocalGInCard.current -> Color(0xFFBDBDBD)
            isMonoDark && LocalGInCard.current -> Color(0xFF595959)
            LocalGInCard.current -> MaterialTheme.colorScheme.onSurfaceVariant
            isMonoLight -> Color(0xFF5F5F5F)
            isMonoDark -> Color(0xFFA8A8A8)
            else -> MaterialTheme.colorScheme.onSurfaceVariant
        }
    /** Icon/text colour on a G.chip surface (search pill, round buttons). */
    @get:Composable val chipFg: Color
        get() = when {
            isMonoLight -> Color.White
            isMonoDark -> Color.Black
            else -> MaterialTheme.colorScheme.onSurfaceVariant
        }
    @get:Composable val chipIcon: Color get() = chipFg
    /** Text/icon colour guaranteed readable on a card/box surface. */
    @get:Composable val cardText: Color get() = MaterialTheme.colorScheme.onSurface
    @get:Composable val cardMuted: Color get() = MaterialTheme.colorScheme.onSurfaceVariant
    /** Accent for icons/text sitting ON a card: in Black & white the accent
     *  (black in light, white in dark) would vanish into the box, so the
     *  box's own text colour is used instead. */
    @get:Composable val accentOnCard: Color
        get() = if (LocalMeghThemeKind.current == MeghThemeKind.MONO) cardText
                else MaterialTheme.colorScheme.primary
    @get:Composable val isMono: Boolean
        get() = LocalMeghThemeKind.current == MeghThemeKind.MONO

    /** Icon-box / button surface: black box in light mode, white in dark. */
    @get:Composable val inverseBox: Color get() = if (isDark) Color.White else Color.Black
    /** Icon/text inside an [inverseBox]: white in light mode, black in dark. */
    @get:Composable val inverseOnBox: Color get() = if (isDark) Color.Black else Color.White
    @get:Composable val isDark: Boolean get() = MaterialTheme.colorScheme.background.luminance() < 0.5f

    /** Thin card outline: black on a white/light page, white on a dark page,
     *  so photo/file cards never melt into the background. */
    @get:Composable val thinBorder: Color
        get() = if (isDark) Color.White.copy(alpha = 0.45f) else Color.Black.copy(alpha = 0.28f)

    /** The current theme's accent (Megh blue by default, black in Black & white). */
    @get:Composable val accent: Color get() = MaterialTheme.colorScheme.primary
    @get:Composable val onAccent: Color get() = MaterialTheme.colorScheme.onPrimary

    /** Accent gradient for the active bottom-bar pill and avatars. */
    @get:Composable val accentGradient: Brush
        get() = when (LocalMeghThemeKind.current) {
            MeghThemeKind.MEGH -> Brush.linearGradient(
                if (isDark) listOf(Color.White, Color.White)
                else listOf(Color.Black, Color.Black))
            // Black & white: black pill in light mode, white pill in dark.
            MeghThemeKind.MONO -> Brush.linearGradient(
                if (isDark) listOf(Color.White, Color.White)
                else listOf(Color(0xFF111111), Color(0xFF111111)))
        }

    /** Active pill/toggle surface: contrasts both the bar and activePillFg.
     *  Mono light: white pill on the black bar; mono dark: black pill on
     *  the white bar. */
    @get:Composable val activePillBrush: Brush
        get() = Brush.linearGradient(listOf(inverseBox, inverseBox))
    @get:Composable val activePillFg: Color
        get() = inverseOnBox
}

/** True while composing inside a card/box surface. */
val LocalGInCard = compositionLocalOf { false }

/** True while composing on a hero gradient (dark, or white in mono dark). */
val LocalGHero = compositionLocalOf { false }

/** True inside an inverse card (black in light, white in dark). */
val LocalGInverse = compositionLocalOf { false }

/** Marks content as on an inverse card so text/icons flip with the card. */
@Composable
fun GOnInverse(content: @Composable () -> Unit) {
    CompositionLocalProvider(
        LocalGInCard provides true,
        LocalGInverse provides true,
        LocalContentColor provides G.inverseOnBox,
        content = content
    )
}

/** Content on the opposite surface (white card in light, black in dark):
 *  text flips back to the page colour so it never merges. */
@Composable
fun GOnOpposite(content: @Composable () -> Unit) {
    CompositionLocalProvider(
        LocalGInCard provides true,
        LocalGInverse provides false,
        LocalGHero provides false,
        LocalContentColor provides G.inverseBox,
        content = content
    )
}

/** Marks content as inside a card/box so themed text flips correctly. */
@Composable
fun GOnCard(content: @Composable () -> Unit) {
    CompositionLocalProvider(
        LocalGInCard provides true,
        // G.text here would still read the OUTER context (page), so plain
        // Material Text inside a white/black box got the page colour and
        // vanished. The box's own onSurface is the correct content colour.
        LocalContentColor provides MaterialTheme.colorScheme.onSurface,
        content = content
    )
}

/** Marks content as on a hero gradient so text/icons use heroText. */
@Composable
fun GOnHero(content: @Composable () -> Unit) {
    CompositionLocalProvider(
        LocalGInCard provides true,
        LocalGHero provides true,
        LocalContentColor provides G.heroText,
        content = content
    )
}

/** 1dp thin outline (black in light, white in dark) around a card/tile. */
@Composable
fun Modifier.gThinBorder(shape: Shape): Modifier = this.border(1.dp, G.thinBorder, shape)

/** Text in the app font at an exact mockup size. */
@Composable
fun GText(
    text: String,
    size: TextUnit = 16.sp,
    weight: FontWeight = FontWeight.Normal,
    color: Color = G.text,
    modifier: Modifier = Modifier,
    align: TextAlign? = null,
    maxLines: Int = Int.MAX_VALUE,
    lineHeight: TextUnit = TextUnit.Unspecified,
    letterSpacing: TextUnit = TextUnit.Unspecified
) {
    Text(
        text = text,
        modifier = modifier,
        style = TextStyle(
            fontFamily = MaterialTheme.typography.bodyLarge.fontFamily,
            fontSize = size,
            fontWeight = if (weight == FontWeight.Bold || weight == FontWeight.ExtraBold) FontWeight.SemiBold else weight,
            color = color,
            letterSpacing = letterSpacing,
            lineHeight = if (lineHeight == TextUnit.Unspecified) (size.value * 1.18f).sp else lineHeight,
            lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.Both)
        ),
        textAlign = align,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis
    )
}

/** White mockup card: 22dp radius, 1dp border, soft shadow. */
@Composable
fun GCard(
    modifier: Modifier = Modifier,
    padding: PaddingValues = PaddingValues(14.dp),
    shape: Shape = G.CardShape,
    background: Color = G.card,
    borderColor: Color = G.border,
    borderWidth: Dp = 1.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = modifier
            .shadow(6.dp, shape, ambientColor = Color(0x14141E3C), spotColor = Color(0x14141E3C))
            .clip(shape)
            .background(background)
            .border(borderWidth, borderColor, shape)
            .then(if (onClick != null) Modifier.gClickable(role = Role.Button, onClick = onClick) else Modifier)
            .padding(padding)
    ) {
        GOnCard { content() }
    }
}

/** 44dp rounded tile: soft tinted background, coloured icon (original look). */
@Composable
fun GIconTile(
    icon: ImageVector,
    color: Color,
    size: Dp = 42.dp,
    shape: Shape = G.TileShape,
    alpha: Float = 0.12f,
    iconSize: Dp = 21.dp,
    background: Brush? = null,
    iconColor: Color = color
) {
    val mono = LocalMeghThemeKind.current == MeghThemeKind.MONO
    val hero = LocalGHero.current
    val inCard = LocalGInCard.current
    // Owner rule: every icon box is black with a white icon in light mode,
    // white with a black icon in dark mode. Gradient tiles (gold crown,
    // Telegram plane) keep their gradient.
    val tileBg: Modifier = when {
        background != null -> Modifier.background(background)
        // Halka round background behind every icon, consistent light/dark.
        else -> Modifier.background(if (G.isDark) Color(0xFF2A2E35) else Color(0xFFEEF2F7))
    }
    val tint: Color = when {
        background != null -> iconColor
        else -> if (G.isDark) Color.White else Color(0xFF0A0A0A)
    }
    Box(
        modifier = Modifier.size(size).clip(CircleShape).then(tileBg)
            .border(1.dp, if (G.isDark) Color.White.copy(alpha = 0.10f)
                else Color(0xFFD8DEE6), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(iconSize))
    }
}

/** Grey square search/close button from the mockup header. */
@Composable
fun GRoundButton(icon: ImageVector, size: Dp = 48.dp, contentDescription: String? = null, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            // One size everywhere (back/search/close) and never below the
            // 48dp minimum touch target, whatever size a caller asks for.
            .size(if (size < 48.dp) 48.dp else size)
            .clip(CircleShape)
            .background(if (G.isDark) Color(0xFF2A2E35) else Color(0xFFEEF2F7))
            .border(1.dp, if (G.isDark) Color.White.copy(alpha = 0.10f)
                else Color(0xFFD8DEE6), CircleShape)
            .gClickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = contentDescription, tint = if (G.isDark) Color.White else Color(0xFF0A0A0A), modifier = Modifier.size(22.dp))
    }
}

/** Same three background colours, many interpolated stops so the
 *  gradient finishing is smooth with no visible band/dag. */
val smoothBgColors: List<Color> = run {
    val stops = listOf(Color(0xFFEAEFF2), Color(0xFFDEE5EB), Color(0xFF8A97A7))
    (0..48).map { i ->
        val f = i / 48f * (stops.size - 1)
        val idx = f.toInt().coerceAtMost(stops.size - 2)
        lerp(stops[idx], stops[idx + 1], f - idx)
    }
}

/** Halka round background behind an icon, same on every page. */
@Composable
fun Modifier.gRoundIconBg(): Modifier = this
    // Pill shape: a circle on square icons, a clean pill on wide bars
    // (search bar sides were clipped by CircleShape).
    .clip(RoundedCornerShape(percent = 50))
    .background(if (G.isDark) Color(0xFF2A2E35) else Color(0xFFEEF2F7))
    .border(1.dp, if (G.isDark) Color.White.copy(alpha = 0.10f) else Color(0xFFD8DEE6), RoundedCornerShape(percent = 50))

/** Bare icon wrapped in the halka round background. */
@Composable
fun GRoundIcon(
    icon: ImageVector,
    size: Dp = 44.dp,
    iconSize: Dp = 22.dp,
    tint: Color = if (G.isDark) Color.White else Color(0xFF0A0A0A),
    contentDescription: String? = null,
    modifier: Modifier = Modifier
) {
    Box(modifier.size(size).gRoundIconBg(), contentAlignment = Alignment.Center) {
        Icon(icon, contentDescription = contentDescription, tint = tint, modifier = Modifier.size(iconSize))
    }
}

/** Header row: leading badge, greeting line, bold title, trailing actions. */
@Composable
fun GHeader(
    greeting: String,
    title: String,
    leading: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    trailing: @Composable RowScope.() -> Unit = {}
) {
    Row(
        modifier = modifier.fillMaxWidth().padding(top = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        leading()
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
            GText(title, 21.sp, FontWeight.ExtraBold, maxLines = 1, lineHeight = 24.sp)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically, content = trailing)
    }
}

/** App badge with the Megh Drive logo mark, used before login. */
@Composable
fun GAppBadge() {
    Box(
        Modifier.size(42.dp).clip(G.TileShape).background(Color.White)
            .border(1.dp, if (G.isMono) G.text.copy(alpha = 0.35f) else Color.Transparent, G.TileShape),
        contentAlignment = Alignment.Center
    ) {
        MeghMark(width = 32.dp)
    }
}

/** Gradient initials avatar used after login. Blank initials = guest placeholder. */
@Composable
fun GAvatar(initials: String, size: Dp = 42.dp, borderColor: Color? = null) {
    if (initials.isBlank()) { GPlaceholderAvatar(size, borderColor); return }
    val hero = LocalGHero.current
    Box(
        Modifier.size(size)
            .border(1.5.dp, borderColor ?: if (G.isDark) Color.White else Color.Black, CircleShape)
            .clip(CircleShape)
            .background(Color.Black),
        contentAlignment = Alignment.Center
    ) {
        GText(initials, (size.value * 0.36f).sp, FontWeight.Bold, color = Color.White)
    }
}

/**
 * Friendly default avatar (person silhouette in a gradient circle), shown
 * before Telegram is connected and anywhere a profile photo is missing.
 * The real Telegram photo replaces it after connect.
 */
@Composable
fun GPlaceholderAvatar(size: Dp = 42.dp, borderColor: Color? = null) {
    val hero = LocalGHero.current
    val silhouette = Color.Black
    Box(
        Modifier.size(size)
            .border(1.5.dp, borderColor ?: if (G.isDark) Color.White else Color.Black, CircleShape)
            .clip(CircleShape)
            .background(Color(0xFFFFFFFF))
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val w = this.size.width
            val h = this.size.height
            // Head
            drawCircle(
                color = silhouette.copy(alpha = 0.95f),
                radius = w * 0.185f,
                center = Offset(w * 0.5f, h * 0.40f)
            )
            // Shoulders: a wide half-ellipse rising from the bottom edge.
            drawOval(
                color = silhouette.copy(alpha = 0.95f),
                topLeft = Offset(w * 0.16f, h * 0.64f),
                size = Size(w * 0.68f, h * 0.62f)
            )
        }
    }
}

/** Gold PRO pill. */
@Composable
fun GProChip(label: String = tr("PRO"), onClick: (() -> Unit)? = null, small: Boolean = false) {
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(G.goldGradient)
            .gShimmer()
            .then(if (onClick != null) Modifier.gClickable(role = Role.Button, onClick = onClick) else Modifier)
            .padding(horizontal = if (small) 8.dp else 11.dp, vertical = if (small) 4.dp else 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(GIcons.Crown, null, tint = G.GoldText, modifier = Modifier.size(if (small) 12.dp else 15.dp))
        Spacer(Modifier.width(3.dp))
        GText(label, if (small) 11.sp else 13.sp, FontWeight.Bold, color = G.GoldText, maxLines = 1)
    }
}

/** Small rounded chip. */
@Composable
fun GChip(text: String, bg: Color, fg: Color, size: TextUnit = 13.sp, modifier: Modifier = Modifier) {
    Box(modifier.clip(CircleShape).background(bg).padding(horizontal = 11.dp, vertical = 5.dp)) {
        GText(text, size, FontWeight.SemiBold, color = fg, maxLines = 1)
    }
}

/** 54dp pastel quick-action tile with a label under it. */
@Composable
fun GQuickAction(icon: ImageVector, label: String, color: Color, modifier: Modifier = Modifier, alpha: Float = 0.14f, onClick: () -> Unit) {
    Column(
        modifier = modifier.clip(RoundedCornerShape(14.dp)).gClickable(role = Role.Button, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        GIconTile(icon, color, size = 50.dp, shape = G.QuickShape, alpha = alpha, background = Brush.linearGradient(listOf(if (G.isDark) Color.White else Color.Black, if (G.isDark) Color.White else Color.Black)), iconColor = if (G.isDark) Color.Black else Color.White)
        Spacer(Modifier.height(6.dp))
        GText(label, 12.sp, maxLines = 1, align = TextAlign.Center, lineHeight = 14.sp)
    }
}

@Composable
fun GQuickRow(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), content = content)
}

/** Section title row with optional link at the right. */
@Composable
fun GSectionTitle(title: String, action: String? = null, onAction: (() -> Unit)? = null) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        GText(title, 17.sp, FontWeight.SemiBold, modifier = Modifier.weight(1f))
        if (action != null && onAction != null) {
            GText(action, 14.sp, color = if (LocalGHero.current) G.heroText else if (LocalGInCard.current) G.accentOnCard else G.accent, modifier = Modifier.clip(RoundedCornerShape(8.dp)).gClickable(onClick = onAction).padding(4.dp))
        }
    }
}

/** Storage ring with a blue→violet arc and the percent in the middle. */
@Composable
fun GStorageRing(fraction: Float, label: String, size: Dp = 104.dp) {
    // On the card: bright arc (pure white in mono light, pure black in mono
    // dark) over a faint track, so the filled part is unmistakable.
    val track = if (G.isDark) Color(0xFF2E3238) else Color(0xFFE1E5EA)
    val arcA = if (G.isDark) Color.White else Color.Black
    val arcB = if (G.isDark) Color.White else Color.Black
    val shown = animatedFill(fraction.coerceIn(0f, 1f))
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(size)) {
            val stroke = this.size.minDimension * 10f / 120f
            val inset = this.size.minDimension * 10f / 120f
            val arcSize = Size(this.size.width - inset * 2, this.size.height - inset * 2)
            val topLeft = Offset(inset, inset)
            drawArc(Color.Black.copy(alpha = 0.05f), 0f, 360f, false, Offset(inset, inset + stroke * 0.16f), arcSize, style = Stroke(stroke))
            drawArc(track, 0f, 360f, false, topLeft, arcSize, style = Stroke(stroke))
            drawArc(
                Brush.linearGradient(listOf(arcA, arcB)),
                -90f, 360f * shown, false, topLeft, arcSize,
                style = Stroke(stroke, cap = StrokeCap.Round)
            )
        }
        GText(label, 22.sp, FontWeight.Bold)
    }
}

@Immutable
data class GSegment(val fraction: Float, val color: Color, val label: String)

/**
 * Segment colour by position. In Black & white every category colour would
 * collapse to the same grey, so segments get a clear light-to-dark scale
 * against the surface they sit on (hero, card, or background).
 */
@Composable
fun gSegmentColor(index: Int, color: Color): Color {
    // Phone storage bar is always blue (shades per category).
    val alphas = listOf(1f, 0.78f, 0.58f, 0.42f, 0.3f, 0.2f)
    return G.FolderBlue.copy(alpha = alphas[index % alphas.size])
}

/** 10dp segmented usage bar + dot legend. */
@Composable
fun GSegmentBar(segments: List<GSegment>, modifier: Modifier = Modifier) {
    val grow = animatedFill(1f, 800)
    // Track flips with mode: white in light, black in dark; blue fill both.
    Row(
        modifier = modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(9.dp))
            .background(G.inverseOnBox)
            .border(1.dp, G.thinBorder, RoundedCornerShape(9.dp))
    ) {
        val filled = segments.sumOf { it.fraction.toDouble() }.toFloat().coerceIn(0f, 1f) * grow
        if (filled > 0f) Box(Modifier.fillMaxHeight().weight(filled.coerceAtLeast(0.0001f)).background(G.FolderBlue))
        val rest = 1f - segments.sumOf { it.fraction.toDouble() }.toFloat() * grow
        if (rest > 0.0001f) Spacer(Modifier.weight(rest))
    }
}

@Composable
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
fun GLegend(segments: List<GSegment>) {
    androidx.compose.foundation.layout.FlowRow(
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        segments.forEachIndexed { i, s ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(7.dp).clip(CircleShape).background(gSegmentColor(i, s.color)))
                Spacer(Modifier.width(5.dp))
                GText(s.label, 13.sp, color = G.muted, maxLines = 1)
            }
        }
    }
}

/** Big solid button (Telegram blue or gold). */
@Composable
fun GButton(
    text: String,
    modifier: Modifier = Modifier,
    color: Color? = null,
    brush: Brush? = null,
    textColor: Color? = null,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    // Black & white: the accent equals the box/page it sits on (white button
    // on the white card in dark mode read as plain text), so flip with context.
    val buttonColor = color ?: G.inverseBox
    val labelColor = textColor ?: if (brush != null) G.GoldText else G.inverseOnBox
    Box(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 50.dp)
            .shadow(if (enabled) 8.dp else 0.dp, G.ButtonShape, ambientColor = buttonColor.copy(alpha = .35f), spotColor = buttonColor.copy(alpha = .35f))
            .clip(G.ButtonShape)
            .then(if (brush != null) Modifier.background(brush) else Modifier.background(if (enabled) buttonColor else buttonColor.copy(alpha = .45f)))
            .gClickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        GText(text, 16.sp, FontWeight.SemiBold, color = labelColor, maxLines = 1)
    }
}

/** Bottom-bar tab icon; the Cloud tab is the Megh Drive logo mark, monochrome. */
@Composable
private fun GTabIcon(icon: ImageVector, label: String, tint: Color, size: Dp) {
    if (icon == GIcons.Cloud) {
        MeghMark(width = size * 1.35f, cloudColor = tint, mColor = tint)
    } else {
        Icon(icon, tr(label), tint = tint, modifier = Modifier.size(size))
    }
}

/**
 * Floating bottom bar: every tab is the same size, on the same line —
 * Gallery included, nothing round or raised. The active tab is a filled
 * pill with icon + label; inactive tabs are grey icons only.
 * Colours: white bar (black in mono light, white in mono dark), themed
 * active pill, grey inactive icons — matched in light and dark.
 */
@Composable
fun GBottomBar(
    items: List<Pair<ImageVector, String>>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val barBg = G.card
    Box(
        modifier
            .fillMaxWidth()
            .clickable(interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, indication = null) {}
            .background(Brush.verticalGradient(listOf(Color.Transparent, MaterialTheme.colorScheme.background.copy(alpha = 0.92f), MaterialTheme.colorScheme.background)))
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 16.dp)
            .padding(top = 28.dp, bottom = 10.dp)
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .height(60.dp)
                .shadow(10.dp, CircleShape, clip = false, ambientColor = Color(0x26141E3C), spotColor = Color(0x26141E3C))
                .background(barBg, CircleShape)
                .border(1.dp, G.border, CircleShape)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEachIndexed { i, (icon, label) ->
                val active = i == selected
                // Sera tab motion, formal + smooth: pill width, fill, icon
                // tint/lift and label settle together in one soft glide.
                // High damping = no wobble, higher stiffness = fewer layout
                // frames, so the bar stays buttery even at 120 Hz. Only the
                // five tab weights animate layout; the rest is layer-only.
                val weight by animateFloatAsState(
                    targetValue = if (active) 1.9f else 0.95f,
                    animationSpec = spring(dampingRatio = 0.94f, stiffness = 460f),
                    label = "gTabWeight"
                )
                val pillAlpha by animateFloatAsState(
                    targetValue = if (active) 1f else 0f,
                    animationSpec = tween(200, easing = GMotion.Easing),
                    label = "gTabPill"
                )
                val pillScale by animateFloatAsState(
                    targetValue = if (active) 1f else 0.9f,
                    animationSpec = spring(dampingRatio = 0.9f, stiffness = 460f),
                    label = "gTabPillScale"
                )
                val iconTint by animateColorAsState(
                    targetValue = if (active) G.activePillFg else G.NavIdle,
                    animationSpec = tween(200, easing = GMotion.Easing),
                    label = "gTabTint"
                )
                val iconScale by animateFloatAsState(
                    targetValue = if (active) 1.04f else 0.92f,
                    animationSpec = spring(dampingRatio = 0.68f, stiffness = 560f),
                    label = "gTabIcon"
                )
                val iconLift by animateFloatAsState(
                    targetValue = if (active) -2f else 0f,
                    animationSpec = spring(dampingRatio = 0.85f, stiffness = 500f),
                    label = "gTabLift"
                )
                Box(
                    Modifier.weight(weight).fillMaxHeight(),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 2.dp)
                            .height(48.dp)
                            .clip(CircleShape)
                            .gClickable(role = Role.Tab) { onSelect(i) },
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    alpha = pillAlpha
                                    scaleX = pillScale
                                    scaleY = pillScale
                                }
                                .background(G.activePillBrush, CircleShape)
                        )
                        Row(
                            Modifier.padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Box(Modifier.graphicsLayer {
                                scaleX = iconScale; scaleY = iconScale
                                translationY = iconLift
                            }) {
                                GTabIcon(icon, label, iconTint, 20.dp)
                            }
                            AnimatedVisibility(
                                visible = active,
                                enter = expandHorizontally(spring(dampingRatio = 0.95f, stiffness = 500f)) +
                                    fadeIn(tween(180, easing = GMotion.Easing)),
                                exit = shrinkHorizontally(spring(dampingRatio = 0.95f, stiffness = 560f)) +
                                    fadeOut(tween(120, easing = GMotion.Easing))
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Spacer(Modifier.width(6.dp))
                                    GText(tr(label), 13.sp, FontWeight.Bold, color = G.activePillFg, maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** 60dp bar + 10dp bottom margin; the 28dp top fade is overlay only (see BottomBarHeight). */
val GBottomBarHeight: Dp = 70.dp

/** Lucide-style stroke icons, same paths as the mockup's SVG symbols. */
object GIcons {
    private fun icon(name: String, vararg paths: String): ImageVector =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
            paths.forEach { d ->
                addPath(
                    pathData = addPathNodes(d),
                    fill = null,
                    stroke = SolidColor(Color.Black),
                    strokeLineWidth = 2f,
                    strokeLineCap = StrokeCap.Round,
                    strokeLineJoin = StrokeJoin.Round
                )
            }
        }.build()

    private fun rect(x: Float, y: Float, w: Float, h: Float, r: Float) =
        "M${x + r} ${y}H${x + w - r}A$r $r 0 0 1 ${x + w} ${y + r}V${y + h - r}A$r $r 0 0 1 ${x + w - r} ${y + h}H${x + r}A$r $r 0 0 1 $x ${y + h - r}V${y + r}A$r $r 0 0 1 ${x + r} ${y}Z"

    private fun circle(cx: Float, cy: Float, r: Float) =
        "M${cx - r} ${cy}A$r $r 0 1 0 ${cx + r} ${cy}A$r $r 0 1 0 ${cx - r} ${cy}Z"

    val Home = icon("home", "M3 10a2 2 0 0 1 .7-1.5l7-6a2 2 0 0 1 2.6 0l7 6A2 2 0 0 1 21 10v9a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z", "M9 21v-8h6v8")
    val Folder = icon("folder", "M20 20a2 2 0 0 0 2-2V8a2 2 0 0 0-2-2h-7.9a2 2 0 0 1-1.7-.9L9.6 3.9A2 2 0 0 0 7.9 3H4a2 2 0 0 0-2 2v13a2 2 0 0 0 2 2Z")
    val Cloud = icon("cloud", "M17.5 19H9a7 7 0 1 1 6.7-9h1.8a4.5 4.5 0 1 1 0 9Z", "M9.3 16.6v-3.9l2.7 2.6 2.7-2.6v3.9")
    val Grid = icon("grid", rect(3f, 3f, 7f, 7f, 2f), rect(14f, 3f, 7f, 7f, 2f), rect(3f, 14f, 7f, 7f, 2f), rect(14f, 14f, 7f, 7f, 2f))
    val Image = icon("img", rect(3f, 3f, 18f, 18f, 3f), circle(9f, 9f, 2f), "m21 15-3-3a2 2 0 0 0-2.8 0L6 21")
    val Video = icon("vid", rect(2f, 6f, 14f, 12f, 2f), "m16 13 5 3.5V7.5L16 11")
    val Doc = icon("doc", "M15 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V7Z", "M14 2v5h6M8 13h8M8 17h5")
    val Chat = icon("chat", "M7.9 20A9 9 0 1 0 4 16.1L2 22Z")
    val Upload = icon("up", "M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4M17 8l-5-5-5 5M12 3v12")
    val Sync = icon("sync", "M21 12a9 9 0 1 1-9-9c2.5 0 4.9 1 6.7 2.7L21 8", "M21 3v5h-5")
    val Scan = icon("scan", "M3 7V5a2 2 0 0 1 2-2h2M17 3h2a2 2 0 0 1 2 2v2M21 17v2a2 2 0 0 1-2 2h-2M7 21H5a2 2 0 0 1-2-2v-2M7 12h10")
    val Spark = icon("spark", "M12 3l1.9 5.8L20 11l-6.1 2.2L12 19l-1.9-5.8L4 11l6.1-2.2z")
    val Search = icon("search", circle(11f, 11f, 7f), "m20 20-3.5-3.5")
    val Lock = icon("lock", rect(3f, 11f, 18f, 11f, 2f), "M7 11V7a5 5 0 0 1 10 0v4")
    val Crown = icon("crown", "M2 6l4 11h12l4-11-6 5-4-7-4 7z", "M6 21h12")
    val Check = icon("check", "M20 6 9 17l-5-5")
    val Zap = icon("zap", "M13 2 3 14h9l-1 8 10-12h-9z")
    val Bell = icon("bell", "M6 8a6 6 0 0 1 12 0c0 7 3 9 3 9H3s3-2 3-9 M10.3 21a1.94 1.94 0 0 0 3.4 0")
    val X = icon("x", "M18 6 6 18M6 6l12 12")
    val Copy = icon("copy", rect(9f, 9f, 12f, 12f, 2f), "M5 15H4a2 2 0 0 1-2-2V4a2 2 0 0 1 2-2h9a2 2 0 0 1 2 2v1")
    val Music = icon("music", "M9 18V5l12-2v13", circle(6f, 18f, 3f), circle(18f, 16f, 3f))
    val Palette = icon("pal", circle(12f, 12f, 9f), circle(8f, 10f, 1f), circle(12f, 7f, 1f), circle(16f, 10f, 1f))
    val Phone = icon("phone", rect(5f, 2f, 14f, 20f, 3f), "M11 18h2")
    val Download = icon("download", "M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4M7 10l5 5 5-5M12 15V3")
    val Package = icon("package", "M21 8 12 3 3 8v8l9 5 9-5Z", "M3 8l9 5 9-5M12 13v8")
    val File = icon("file", "M15 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V7Z", "M14 2v5h6")
    val ChevronRight = icon("chev", "m9 18 6-6-6-6")
    val Back = icon("back", "M19 12H5M12 19l-7-7 7-7")
    val Link = icon("link", "M10 13a5 5 0 0 0 7.5.5l3-3a5 5 0 0 0-7-7l-1.7 1.7", "M14 11a5 5 0 0 0-7.5-.5l-3 3a5 5 0 0 0 7 7l1.7-1.7")
    val Share = icon("share", "M4 12v8a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2v-8", "m16 6-4-4-4 4", "M12 2v13")
    val Heart = icon("heart", "M19 14c1.5-1.5 3-3.2 3-5.5A5.5 5.5 0 0 0 16.5 3c-1.8 0-3.4 1-4.5 2.5C10.9 4 9.3 3 7.5 3A5.5 5.5 0 0 0 2 8.5c0 2.3 1.5 4 3 5.5l7 7z")
    val MoreDots = icon("more", circle(12f, 5f, 1f), circle(12f, 12f, 1f), circle(12f, 19f, 1f))
    val Wifi = icon("wifi", "M5 12.5a10 10 0 0 1 14 0M8.5 16a5 5 0 0 1 7 0", circle(12f, 19.5f, 1f))
    val Play = icon("play", "M7 4.5v15l13-7.5z")
    val Next = icon("next", "M6 5v14l9-7zM18 5v14")
    val Star = icon("star", "M12 2l3.1 6.3 6.9 1-5 4.9 1.2 6.8L12 17.8 5.8 21l1.2-6.8-5-4.9 6.9-1z")
    val Trash = icon("trash", "M3 6h18M8 6V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2M19 6l-1 14a2 2 0 0 1-2 2H8a2 2 0 0 1-2-2L5 6M10 11v6M14 11v6")
    val Shield = icon("shield", "M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z")
    val Swap = icon("swap", "M4 7h13M13 3l4 4-4 4M20 17H7M11 13l-4 4 4 4")
    val Qr = icon("qr", rect(3f, 3f, 7f, 7f, 1f), rect(14f, 3f, 7f, 7f, 1f), rect(3f, 14f, 7f, 7f, 1f), "M14 14h3v3h-3zM21 14v.01M14 21v.01M18 18h3v3h-3z")
    val Gift = icon("gift", rect(3f, 8f, 18f, 4f, 1f), "M5 12v9h14v-9M12 8v13M12 8s-4.5.2-4.5-2.6C7.5 3 12 3.4 12 8zM12 8s4.5.2 4.5-2.6C16.5 3 12 3.4 12 8z")

    /** Note (design A): folded paper page + writing lines + small pencil. */
    val Note = icon(
        "note",
        "M13 3H6a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h9a2 2 0 0 0 2-2V8Z",
        "M13 3v5h4",
        "M7.5 12h5M7.5 15.5h3.5",
        "m14.5 20.5 4.8-4.8a1.6 1.6 0 0 1 2.3 2.3l-4.8 4.8-3 .7Z"
    )

    /** Filled Telegram paper plane. */
    val Telegram: ImageVector = ImageVector.Builder("tg", 24.dp, 24.dp, 24f, 24f).apply {
        path(fill = SolidColor(Color.White)) {
            // M21.9 4.3 18.7 19.4c-.2 1-.9 1.3-1.7.8l-4.8-3.5-2.3 2.2c-.3.3-.5.5-1 .5l.3-4.9 8.9-8c.4-.3-.1-.5-.6-.2L6.5 13.2l-4.7-1.5c-1-.3-1-1 .2-1.5L20.5 3c.9-.3 1.6.2 1.4 1.3z
            moveTo(21.9f, 4.3f); lineTo(18.7f, 19.4f)
            curveToRelative(-.2f, 1f, -.9f, 1.3f, -1.7f, .8f)
            lineToRelative(-4.8f, -3.5f); lineToRelative(-2.3f, 2.2f)
            curveToRelative(-.3f, .3f, -.5f, .5f, -1f, .5f)
            lineToRelative(.3f, -4.9f); lineToRelative(8.9f, -8f)
            curveToRelative(.4f, -.3f, -.1f, -.5f, -.6f, -.2f)
            lineTo(6.5f, 13.2f); lineToRelative(-4.7f, -1.5f)
            curveToRelative(-1f, -.3f, -1f, -1f, .2f, -1.5f)
            lineTo(20.5f, 3f)
            curveToRelative(.9f, -.3f, 1.6f, .2f, 1.4f, 1.3f)
            close()
        }
    }.build()
}

/** Soft radial glow behind the connect / Pro screens. */
@Composable
fun BoxScope.GGlow(color: Color, centerYFraction: Float, radiusDp: Dp = 300.dp, alpha: Float = 0.16f) {
    Canvas(Modifier.matchParentSize()) {
        val r = radiusDp.toPx()
        drawCircle(
            Brush.radialGradient(
                listOf(color.copy(alpha = alpha), Color.Transparent),
                center = Offset(size.width / 2f, size.height * centerYFraction),
                radius = r
            ),
            radius = r,
            center = Offset(size.width / 2f, size.height * centerYFraction)
        )
    }
}

@Suppress("unused")
private val unusedOffset = Modifier.offset(0.dp)

/**
 * Material control colours that stay visible in Black & white, where the
 * default primary (black in light, white in dark) blends into black/white
 * boxes. In the default theme these are exactly the Material defaults.
 * Controls follow where they sit: inside a box they flip with the box,
 * on the page they flip with the page.
 */
@Composable
fun gSwitchColors(): androidx.compose.material3.SwitchColors {
    val ink = G.text
    val paper = if (LocalGInCard.current) MaterialTheme.colorScheme.surface
        else MaterialTheme.colorScheme.background
    return androidx.compose.material3.SwitchDefaults.colors(
        checkedThumbColor = paper,
        checkedTrackColor = ink,
        checkedBorderColor = ink,
        checkedIconColor = ink,
        uncheckedThumbColor = G.muted,
        uncheckedTrackColor = paper,
        uncheckedBorderColor = ink.copy(alpha = 0.55f),
        uncheckedIconColor = paper,
        disabledCheckedThumbColor = paper.copy(alpha = 0.6f),
        disabledCheckedTrackColor = ink.copy(alpha = 0.35f),
        disabledCheckedBorderColor = ink.copy(alpha = 0.35f),
        disabledUncheckedThumbColor = G.muted.copy(alpha = 0.5f),
        disabledUncheckedTrackColor = paper,
        disabledUncheckedBorderColor = G.muted.copy(alpha = 0.5f)
    )
}

@Composable
fun gSliderColors(): androidx.compose.material3.SliderColors {
    val ink = G.text
    return androidx.compose.material3.SliderDefaults.colors(
        thumbColor = ink,
        activeTrackColor = ink,
        activeTickColor = Color.Transparent,
        inactiveTrackColor = ink.copy(alpha = 0.25f),
        inactiveTickColor = Color.Transparent,
        disabledThumbColor = ink.copy(alpha = 0.4f),
        disabledActiveTrackColor = ink.copy(alpha = 0.4f),
        disabledInactiveTrackColor = ink.copy(alpha = 0.15f)
    )
}

@Composable
fun gRadioColors(): androidx.compose.material3.RadioButtonColors {
    return androidx.compose.material3.RadioButtonDefaults.colors(
        selectedColor = G.text,
        unselectedColor = G.muted,
        disabledSelectedColor = G.text.copy(alpha = 0.4f),
        disabledUnselectedColor = G.muted.copy(alpha = 0.4f)
    )
}

@Composable
fun gCheckboxColors(): androidx.compose.material3.CheckboxColors {
    val paper = if (LocalGInCard.current) MaterialTheme.colorScheme.surface
        else MaterialTheme.colorScheme.background
    return androidx.compose.material3.CheckboxDefaults.colors(
        checkedColor = G.text,
        checkmarkColor = paper,
        uncheckedColor = G.muted,
        disabledCheckedColor = G.text.copy(alpha = 0.4f),
        disabledUncheckedColor = G.muted.copy(alpha = 0.4f),
        disabledIndeterminateColor = G.text.copy(alpha = 0.4f)
    )
}

/** Progress colour: brand blue normally, page/box ink in Black & white. */
@get:Composable
val G.progressColor: Color
    get() = inverseBox

@get:Composable
val G.progressTrack: Color
    get() = text.copy(alpha = 0.18f)

/**
 * Outlined text fields follow where they sit, so typed text never vanishes
 * (the Material default is onSurface: white text on the white page in
 * Black & white light mode).
 */
@Composable
fun gTextFieldColors(): androidx.compose.material3.TextFieldColors {
    val paper = if (LocalGInCard.current) MaterialTheme.colorScheme.surface
        else MaterialTheme.colorScheme.background
    return androidx.compose.material3.OutlinedTextFieldDefaults.colors(
        focusedContainerColor = paper,
        unfocusedContainerColor = paper,
        disabledContainerColor = paper,
        errorContainerColor = paper,
        focusedTextColor = G.text,
        unfocusedTextColor = G.text,
        disabledTextColor = G.muted,
        cursorColor = G.text,
        errorCursorColor = MaterialTheme.colorScheme.error,
        focusedBorderColor = G.text,
        unfocusedBorderColor = G.muted,
        disabledBorderColor = G.muted.copy(alpha = 0.5f),
        errorBorderColor = MaterialTheme.colorScheme.error,
        focusedLabelColor = G.text,
        unfocusedLabelColor = G.muted,
        disabledLabelColor = G.muted,
        errorLabelColor = MaterialTheme.colorScheme.error,
        focusedPlaceholderColor = G.muted,
        unfocusedPlaceholderColor = G.muted,
        focusedSupportingTextColor = G.muted,
        unfocusedSupportingTextColor = G.muted,
        errorSupportingTextColor = MaterialTheme.colorScheme.error,
        focusedLeadingIconColor = G.muted,
        unfocusedLeadingIconColor = G.muted,
        focusedTrailingIconColor = G.muted,
        unfocusedTrailingIconColor = G.muted
    )
}

/** Filter chips: unselected label/border follow the page or box they sit on. */
@Composable
fun gFilterChipColors(): androidx.compose.material3.SelectableChipColors {
    val ink = G.text
    val paper = if (LocalGInCard.current) MaterialTheme.colorScheme.surface
        else MaterialTheme.colorScheme.background
    return androidx.compose.material3.FilterChipDefaults.filterChipColors(
        containerColor = paper,
        labelColor = ink,
        iconColor = ink,
        selectedContainerColor = ink,
        selectedLabelColor = paper,
        selectedLeadingIconColor = paper,
        disabledContainerColor = paper,
        disabledLabelColor = G.muted,
        disabledLeadingIconColor = G.muted,
        disabledSelectedContainerColor = ink.copy(alpha = 0.35f)
    )
}

/** Text/outlined button colours that follow page vs box in Black & white. */
@Composable
fun gTextButtonColors(): androidx.compose.material3.ButtonColors {
    return androidx.compose.material3.ButtonDefaults.textButtonColors(
        contentColor = G.text, disabledContentColor = G.muted.copy(alpha = 0.6f)
    )
}

@Composable
fun gOutlinedButtonColors(): androidx.compose.material3.ButtonColors {
    return androidx.compose.material3.ButtonDefaults.outlinedButtonColors(
        contentColor = G.text, disabledContentColor = G.muted.copy(alpha = 0.6f)
    )
}

/**
 * AlertDialog on the card surface with card-context content, so titles,
 * labels, fields and buttons stay readable in Black & white light/dark
 * (the Material default dialog left white text on the white box).
 */
@Composable
fun GAlertDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    dismissButton: (@Composable () -> Unit)? = null,
    title: (@Composable () -> Unit)? = null,
    text: (@Composable () -> Unit)? = null,
    properties: androidx.compose.ui.window.DialogProperties =
        androidx.compose.ui.window.DialogProperties()
) {
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismissRequest,
        confirmButton = { GOnCard { confirmButton() } },
        modifier = modifier.imePadding(),
        dismissButton = dismissButton?.let { { GOnCard { it() } } },
        title = title?.let { { GOnCard { it() } } },
        text = text?.let { { GOnCard { it() } } },
        properties = properties,
        containerColor = if (G.isDark) Color(0xFF17191D) else Color.White,
        titleContentColor = G.cardText,
        textContentColor = G.cardText,
        shape = RoundedCornerShape(24.dp),
        tonalElevation = 0.dp
    )
}

/** Cached light background gradient (see [G.bgBrush]). */
private val LightBgBrush: Brush by lazy { Brush.verticalGradient(smoothBgColors) }
