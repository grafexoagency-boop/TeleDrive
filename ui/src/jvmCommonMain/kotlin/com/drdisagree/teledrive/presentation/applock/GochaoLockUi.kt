package com.drdisagree.teledrive.presentation.applock

import com.drdisagree.teledrive.presentation.common.trf
import com.drdisagree.teledrive.core.security.recovery.OtpEntry

import com.drdisagree.teledrive.presentation.common.tr

import kotlinx.coroutines.flow.first
import com.drdisagree.teledrive.presentation.gochao.progressColor

import com.drdisagree.teledrive.presentation.gochao.gSwitchColors

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.drdisagree.teledrive.presentation.gochao.G
import com.drdisagree.teledrive.presentation.gochao.GButton
import com.drdisagree.teledrive.presentation.gochao.GCard
import com.drdisagree.teledrive.presentation.gochao.GIconTile
import com.drdisagree.teledrive.presentation.gochao.GIcons
import com.drdisagree.teledrive.presentation.gochao.MeghMark
import com.drdisagree.teledrive.presentation.gochao.GText
import com.drdisagree.teledrive.presentation.gochao.gClickable
import com.drdisagree.teledrive.presentation.gochao.gEnter
import com.drdisagree.teledrive.presentation.platform.LocalBiometricUnlocker
import com.drdisagree.teledrive.presentation.platform.LocalTelegramLinkOpener
import com.drdisagree.teledrive.presentation.platform.LocalTextCopier
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

// ============================================================================================
//  Lock screen (unlock with Megh Drive PIN/password or fingerprint, with "Forgot?" flow)
// ============================================================================================

/**
 * Full-screen Megh Drive lock. [title] e.g. "Megh Drive is locked" or "Vault". [onCancel] shows a
 * back/cancel button (used when confirming the PIN from Settings or the vault).
 */
@Composable
fun GochaoLockScreen(
    title: String,
    onUnlocked: () -> Unit,
    onCancel: (() -> Unit)? = null,
    autoBiometric: Boolean = true,
    /** False in Settings verify flows: turning the lock off / changing the
     *  PIN requires the PIN itself — no fingerprint, no forgot shortcut. */
    allowForgot: Boolean = true,
    allowBiometric: Boolean = true
) {
    val lock = koinInject<GochaoLock>()
    val biometric = LocalBiometricUnlocker.current
    val scope = rememberCoroutineScope()
    val state by lock.state.collectAsState(initial = null)
    val s = state ?: return
    var entry by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var checking by remember { mutableStateOf(false) }
    var forgot by remember { mutableStateOf(false) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val bioOn = allowBiometric && s.biometric && biometric.available() &&
        AuthBoundKeyStore.available()
    val lockedOut = s.lockoutUntil > now

    LaunchedEffect(lockedOut) {
        while (lockedOut && s.lockoutUntil > System.currentTimeMillis()) { delay(500); now = System.currentTimeMillis() }
        now = System.currentTimeMillis()
    }
    // CryptoObject-bound unlock: the prompt must decrypt the app-lock
    // token wrapped by the auth-bound Keystore key (separate alias from
    // Hidden). A new fingerprint enrollment invalidates the key, so the
    // PIN is required again and biometric must be re-enabled.
    val askBio: () -> Unit = {
        scope.launch {
            val wrapped = lock.appBioWrapped.first()
                ?.let { runCatching { java.util.Base64.getDecoder().decode(it) }.getOrNull() }
            if (wrapped == null) {
                // First biometric unlock after enabling: bind a token now.
                val cipher = AuthBoundKeyStore.encryptCipher(AuthBoundAliases.APP_LOCK)
                if (cipher == null) {
                    error = tr("Fingerprint unlock isn't available. Enter your PIN.")
                } else {
                    biometric.promptCrypto(
                        tr("Unlock Megh Drive"), cipher,
                        onSuccess = { authed ->
                            scope.launch {
                                val token = ByteArray(32).also {
                                    java.security.SecureRandom().nextBytes(it)
                                }
                                val sealed = runCatching {
                                    AuthBoundKeyStore.ivOf(authed) + authed.doFinal(token)
                                }.getOrNull()
                                if (sealed != null) {
                                    lock.setAppBioWrapped(
                                        java.util.Base64.getEncoder().encodeToString(sealed)
                                    )
                                    onUnlocked()
                                } else {
                                    error = tr("Fingerprint unlock failed. Enter your PIN.")
                                }
                            }
                        },
                        onFailed = { msg -> msg?.let { error = it } }
                    )
                }
            } else {
                val cipher = AuthBoundKeyStore.decryptCipher(AuthBoundAliases.APP_LOCK, wrapped)
                if (cipher == null) {
                    lock.setAppBioWrapped(null)
                    lock.setBiometric(false)
                    error = tr("Fingerprint changed, so enter your PIN. You can turn fingerprint back on in Security.")
                } else {
                    biometric.promptCrypto(
                        tr("Unlock Megh Drive"), cipher,
                        onSuccess = { authed ->
                            val ok = runCatching {
                                authed.doFinal(wrapped, 12, wrapped.size - 12)
                            }.isSuccess
                            if (ok) onUnlocked()
                            else error = tr("Fingerprint unlock failed. Enter your PIN.")
                        },
                        onFailed = { msg -> msg?.let { error = it } }
                    )
                }
            }
        }
        Unit
    }
    LaunchedEffect(Unit) { if (bioOn && autoBiometric) askBio() }

    if (forgot) {
        GForgotFlow(onDone = { forgot = false; onUnlocked() }, onBack = { forgot = false })
        return
    }

    fun submit(value: String) {
        if (checking || lockedOut) return
        checking = true
        scope.launch {
            when (val r = lock.verify(value)) {
                GochaoLock.Check.Ok -> { error = null; onUnlocked() }
                is GochaoLock.Check.Wrong -> {
                    error = trf("Wrong %1\$s · %2\$s tries left", tr(if (s.kind == GochaoLock.Kind.PIN) tr("PIN") else tr("password")), r.attemptsLeft)
                    entry = ""
                }
                is GochaoLock.Check.LockedOut -> { error = null; entry = ""; now = System.currentTimeMillis() }
            }
            checking = false
        }
    }

    GLockContent(
        title = title,
        kind = s.kind ?: GochaoLock.Kind.PIN,
        pinLength = s.pinLength.coerceIn(4, 6),
        entry = entry,
        error = if (lockedOut) trf("Too many wrong tries. Try again in %1\$s s", (s.lockoutUntil - now) / 1000 + 1) else error,
        enabled = !lockedOut && !checking,
        showBiometric = bioOn,
        onEntry = { v ->
            entry = v; error = null
            if (s.kind == GochaoLock.Kind.PIN && v.length == s.pinLength) submit(v)
        },
        onSubmit = { submit(entry) },
        onBiometric = askBio,
        onForgot = if (allowForgot) ({ forgot = true }) else null,
        onCancel = onCancel
    )
}

/** Stateless look of the lock screen (also used by the design renders). */
@Composable
fun GLockContent(
    title: String,
    kind: GochaoLock.Kind,
    pinLength: Int,
    entry: String,
    error: String?,
    enabled: Boolean,
    showBiometric: Boolean,
    onEntry: (String) -> Unit = {},
    onSubmit: () -> Unit = {},
    onBiometric: () -> Unit = {},
    onForgot: (() -> Unit)? = null,
    onCancel: (() -> Unit)? = null,
    subtitle: String = if (kind == GochaoLock.Kind.PIN) tr("Enter your Megh Drive PIN") else tr("Enter your Megh Drive password"),
    forgotLabel: String = if (kind == GochaoLock.Kind.PIN) tr("Forgot PIN?") else tr("Forgot password?"),
    folderHeader: Boolean = false,
    modifier: Modifier = Modifier,
    /** Extra row under the keypad (Hidden setup fingerprint switch). */
    extraContent: @Composable () -> Unit = {}
) {
    if (folderHeader && kind == GochaoLock.Kind.PIN) {
        HiddenCompactLock(
            title = title, pinLength = pinLength, entry = entry, error = error,
            enabled = enabled, showBiometric = showBiometric, subtitle = subtitle,
            forgotLabel = forgotLabel, onEntry = onEntry, onBiometric = onBiometric,
            onForgot = onForgot, onCancel = onCancel, modifier = modifier,
            extraContent = extraContent
        )
        return
    }
    Box(modifier.fillMaxSize().background(G.bgBrush).safeDrawingPadding().imePadding()) {
        Column(
            Modifier.fillMaxSize().padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(Modifier.fillMaxWidth().height(if (folderHeader) 8.dp else 56.dp), verticalAlignment = Alignment.CenterVertically) {
                if (onCancel != null) GText(tr("Cancel"), 14.sp, FontWeight.SemiBold, color = G.TgBlue,
                    modifier = Modifier.clip(RoundedCornerShape(10.dp)).gClickable(onClick = onCancel).padding(8.dp))
            }
            Spacer(Modifier.weight(0.6f))
            if (folderHeader) {
                HiddenFolderMark()
            } else {
                GIconTile(GIcons.Lock, G.TgBlue, size = 52.dp, shape = RoundedCornerShape(16.dp), iconSize = 25.dp,
                    background = androidx.compose.ui.graphics.SolidColor(G.inverseBox), iconColor = G.inverseOnBox)
            }
            Spacer(Modifier.height(if (folderHeader) 12.dp else 20.dp))
            GText(title, 18.sp, FontWeight.ExtraBold, align = TextAlign.Center, modifier = Modifier.gEnter(0))
            Spacer(Modifier.height(8.dp))
            GText(subtitle, 12.sp, color = G.muted, align = TextAlign.Center, modifier = Modifier.gEnter(1))
            Spacer(Modifier.height(if (folderHeader) 14.dp else 20.dp))
            if (kind == GochaoLock.Kind.PIN) {
                var showPin by remember { mutableStateOf(false) }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    GPinDots(
                        pinLength, entry.length, error != null,
                        entry = entry, showDigits = showPin
                    )
                    PinEyeToggle(showPin) { showPin = !showPin }
                }
            } else {
                var showPassword by remember { mutableStateOf(false) }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(Modifier.weight(1f)) {
                        GSecretInput(
                            entry, tr("Password"), isPin = false,
                            error = error != null, enabled = enabled,
                            reveal = showPassword, onChange = onEntry
                        )
                    }
                    PinEyeToggle(showPassword) { showPassword = !showPassword }
                }
            }
            Spacer(Modifier.height(14.dp))
            Box(Modifier.height(if (folderHeader) 28.dp else 40.dp), contentAlignment = Alignment.Center) {
                if (error != null) GText(error, 14.sp, FontWeight.Medium, color = G.Danger, align = TextAlign.Center)
            }
            Spacer(Modifier.weight(0.4f))
            if (kind == GochaoLock.Kind.PIN) {
                GKeypad(
                    enabled = enabled,
                    leftKey = if (showBiometric) Icons.Filled.Fingerprint else null,
                    onLeft = onBiometric,
                    onDigit = { d -> if (entry.length < pinLength) onEntry(entry + d) },
                    onBackspace = { if (entry.isNotEmpty()) onEntry(entry.dropLast(1)) }
                )
            } else {
                GButton(tr("Unlock"), enabled = enabled && entry.isNotEmpty(), onClick = onSubmit)
                if (showBiometric) {
                    Spacer(Modifier.height(14.dp))
                    GOutlineButton(tr("Use fingerprint"), Icons.Filled.Fingerprint, onClick = onBiometric)
                }
            }
            Spacer(Modifier.height(18.dp))
            if (onForgot != null) {
                Box(
                    Modifier.clip(CircleShape).background(G.chip).border(1.dp, G.innerBorder, CircleShape)
                        .gClickable(onClick = onForgot).padding(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    GText(forgotLabel, 13.sp, FontWeight.SemiBold, color = G.text)
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

/**
 * Hidden files lock, compact one-screen card (mockup 2026-12-17):
 * white/dark card with border, small blue folder, Enter your PIN,
 * one-line subtitle, 6 PIN boxes, circular keypad, blue Forgot PIN?
 * No scroll; folder animation, fingerprint and error/lockout unchanged.
 * App lock (folderHeader=false) keeps its previous look.
 */
@Composable
private fun HiddenCompactLock(
    title: String,
    pinLength: Int,
    entry: String,
    error: String?,
    enabled: Boolean,
    showBiometric: Boolean,
    subtitle: String,
    forgotLabel: String,
    onEntry: (String) -> Unit,
    onBiometric: () -> Unit,
    onForgot: (() -> Unit)?,
    onCancel: (() -> Unit)?,
    modifier: Modifier = Modifier,
    extraContent: @Composable () -> Unit = {}
) {
    val blue = if (G.isDark) Color(0xFF6FB1FF) else Color(0xFF2563EB)
    Box(
        modifier.fillMaxSize().background(G.bgBrush).safeDrawingPadding().imePadding()
            .padding(horizontal = 18.dp, vertical = 16.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(G.card)
                .border(1.dp, G.innerBorder, RoundedCornerShape(24.dp))
                .padding(horizontal = 20.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (onCancel != null) {
                Row(Modifier.fillMaxWidth()) {
                    GText(tr("Cancel"), 14.sp, FontWeight.SemiBold, color = blue,
                        modifier = Modifier.clip(RoundedCornerShape(10.dp))
                            .gClickable(onClick = onCancel).padding(8.dp))
                }
            }
            // Balanced weights centre folder+title+PIN+keypad as one
            // block on one screen (no scroll); Forgot PIN stays pinned
            // at the very bottom. Before, a single weight above the
            // keypad pushed the buttons to the bottom (build 220 video).
            Box(Modifier.height(92.dp), contentAlignment = Alignment.Center) {
                Box(Modifier.graphicsLayer { scaleX = 0.85f; scaleY = 0.85f }) {
                    HiddenFolderMark()
                }
            }
            Spacer(Modifier.height(6.dp))
            GText(title, 18.sp, FontWeight.ExtraBold, align = TextAlign.Center, modifier = Modifier.gEnter(0))
            Spacer(Modifier.height(4.dp))
            GText(subtitle, 12.6.sp, color = G.muted, align = TextAlign.Center, modifier = Modifier.gEnter(1))
            Spacer(Modifier.height(14.dp))
            var showPin by remember { mutableStateOf(false) }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                GPinDots(
                    pinLength, entry.length, error != null, activeBlue = true,
                    entry = entry, showDigits = showPin
                )
                PinEyeToggle(showPin) { showPin = !showPin }
            }
            Spacer(Modifier.height(8.dp))
            Box(Modifier.height(24.dp), contentAlignment = Alignment.Center) {
                if (error != null) GText(error, 13.sp, FontWeight.Medium, color = G.Danger, align = TextAlign.Center)
            }
            GKeypad(
                enabled = enabled,
                leftKey = if (showBiometric) Icons.Filled.Fingerprint else null,
                onLeft = onBiometric,
                onDigit = { d -> if (entry.length < pinLength) onEntry(entry + d) },
                onBackspace = { if (entry.isNotEmpty()) onEntry(entry.dropLast(1)) },
                compact = true
            )
            extraContent()
            // Forgot PIN directly below with a small gap (mockups
            // 49-52); absent entirely while creating a PIN.
            if (onForgot != null) {
                Spacer(Modifier.height(14.dp))
                Box(contentAlignment = Alignment.Center) {
                    GText(
                        forgotLabel, 14.sp, FontWeight.Bold, color = blue,
                        modifier = Modifier.clip(RoundedCornerShape(10.dp))
                            .gClickable(onClick = onForgot)
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }
        }
    }
}

/** Smooth 0..1 progress of the [start]..[end] slice, eased both ends. */
private fun lockSeg(t: Float, start: Float, end: Float): Float {
    val x = ((t - start) / (end - start)).coerceIn(0f, 1f)
    return x * x * (3f - 2f * x)
}

/**
 * Hidden lock mark (user-final 2026-12-17): a small proper blue folder
 * (about a quarter of the old mark's area); many small Megh Drive logos
 * fall in from above, the folder closes over them and a lock badge pops
 * on the front, then it gently reopens and loops. Pure Compose, same in
 * light and dark (folder always blue, badges always white).
 */
@Composable
private fun HiddenFolderMark() {
    val transition = rememberInfiniteTransition(label = "hiddenFolder")
    val t by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(4200, easing = LinearEasing), RepeatMode.Restart),
        label = "hiddenFolderT",
    )
    // Folder open while logos fall, closes, lock shows, reopens to loop.
    val open = 1f - lockSeg(t, 0.58f, 0.72f) + lockSeg(t, 0.93f, 1f)
    val lockIn = lockSeg(t, 0.70f, 0.80f)
    val lockOut = lockSeg(t, 0.90f, 0.96f)
    val pulse = if (t in 0.80f..0.90f) kotlin.math.sin((t - 0.80f) / 0.10f * Math.PI).toFloat() * 0.08f else 0f
    val lockScale = (0.4f + 0.6f * lockIn + pulse) * (1f - lockOut)
    val lockAlpha = lockIn * (1f - lockOut)
    // Smoothness: static objects remembered (not rebuilt every frame);
    // motion below uses graphicsLayer translation/scale, never layout
    // offset/size/padding, so the loop does no relayout per frame.
    val pxPerDp = with(LocalDensity.current) { 1.dp.toPx() }
    val backBrush = remember { Brush.verticalGradient(listOf(Color(0xFF2B6FE0), Color(0xFF1D5FD1))) }
    val frontBrush = remember {
        Brush.verticalGradient(0f to Color(0xFF6FB1FF), 0.55f to Color(0xFF2F7CF6), 1f to Color(0xFF2568D8))
    }
    val logos = remember {
        listOf(
            Triple(-24f, 16f, 0.00f), Triple(-13f, 19f, 0.07f),
            Triple(-4f, 15f, 0.14f), Triple(6f, 18f, 0.05f),
            Triple(16f, 15f, 0.17f), Triple(25f, 17f, 0.11f),
            Triple(0f, 20f, 0.24f),
        )
    }

    Box(Modifier.size(width = 132.dp, height = 108.dp), contentAlignment = Alignment.BottomCenter) {
        // Soft ground shadow, wider while the folder is open.
        Box(
            Modifier.padding(bottom = 1.dp)
                .size(width = 56.dp, height = 7.dp)
                .graphicsLayer { alpha = 0.10f; scaleX = (48f + 8f * open) / 56f }
                .clip(CircleShape).background(Color.Black),
        )
        // Back panel + tab (darker blue), paper sheet peeking inside.
        Box(Modifier.padding(bottom = 6.dp).size(width = 58.dp, height = 46.dp)) {
            Box(
                Modifier.align(Alignment.TopStart).size(width = 25.dp, height = 11.dp)
                    .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 7.dp))
                    .background(Color(0xFF1D5FD1)),
            )
            Box(
                Modifier.align(Alignment.BottomCenter).size(width = 58.dp, height = 40.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(backBrush),
            )
            Box(
                Modifier.align(Alignment.TopCenter).padding(top = 7.dp)
                    .graphicsLayer { translationY = 7f * (1f - open) * pxPerDp }
                    .size(width = 46.dp, height = 30.dp)
                    .clip(RoundedCornerShape(4.dp)).background(Color(0xFFF4F8FF)),
            ) {
                Column(
                    Modifier.padding(horizontal = 7.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    repeat(3) {
                        Box(Modifier.fillMaxWidth(if (it == 2) 0.55f else 1f).height(2.dp)
                            .clip(CircleShape).background(Color(0xFFC9D9F2)))
                    }
                }
            }
        }
        // Many small Megh logos falling into the folder mouth.
        logos.forEach { (x0, size, delay) ->
            val p = lockSeg(t, 0.04f + delay, 0.34f + delay)
            val alpha = lockSeg(t, 0.02f + delay, 0.08f + delay) * (1f - lockSeg(p, 0.82f, 1f))
            if (alpha > 0.01f) {
                Box(
                    Modifier.align(Alignment.TopCenter)
                        .padding(top = 2.dp)
                        .size(size.dp)
                        .graphicsLayer {
                            this.alpha = alpha
                            rotationZ = x0 * 0.35f * (1f - p)
                            translationX = x0 * (1f - 0.72f * p) * pxPerDp
                            translationY = 56f * p * pxPerDp
                        }
                        .clip(RoundedCornerShape(5.dp)).background(Color.White)
                        .border(1.dp, Color(0xFFDCE9FB), RoundedCornerShape(5.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    MeghMark(width = (size - 5f).dp)
                }
            }
        }
        // Front panel: gradient, highlight edge, tilts open from its base.
        Box(
            Modifier.padding(bottom = 6.dp).size(width = 58.dp, height = 38.dp)
                .graphicsLayer {
                    rotationX = -30f * open
                    transformOrigin = TransformOrigin(0.5f, 1f)
                    cameraDistance = 900f
                    shadowElevation = 6f
                    shape = RoundedCornerShape(8.dp)
                    clip = true
                }
                .background(frontBrush)
                .border(1.dp, Color.White.copy(alpha = 0.45f), RoundedCornerShape(8.dp)),
        ) {
            Box(Modifier.fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = 0.35f)))
        }
        // Lock badge pops on the closed folder.
        if (lockAlpha > 0.01f) {
            Box(
                Modifier.padding(bottom = 17.dp).size(24.dp)
                    .graphicsLayer { scaleX = lockScale; scaleY = lockScale; alpha = lockAlpha; shadowElevation = 8f; shape = CircleShape; clip = true }
                    .background(Color.White)
                    .border(1.dp, Color(0xFFDCE9FB), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(GIcons.Lock, contentDescription = null, tint = Color(0xFF123A7A), modifier = Modifier.size(14.dp))
            }
        }
    }
}

@Composable
private fun PinEyeToggle(show: Boolean, onToggle: () -> Unit) {
    Box(
        Modifier.size(40.dp).clip(CircleShape)
            .background(G.innerBox)
            .border(1.dp, G.innerBorder, CircleShape)
            .gClickable(onClick = onToggle),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            if (show) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
            contentDescription = if (show) tr("Hide PIN") else tr("Show PIN"),
            tint = G.text, modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
fun GPinDots(length: Int, filled: Int, error: Boolean, activeBlue: Boolean = false, entry: String = "", showDigits: Boolean = false) {
    val shake = remember { Animatable(0f) }
    LaunchedEffect(error) {
        if (error) for (x in listOf(10f, -10f, 7f, -7f, 3f, 0f)) shake.animateTo(x, tween(45))
    }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.offset(x = shake.value.dp)) {
        repeat(length) { i ->
            val on = i < filled
            val active = i == filled && !error
            Box(
                Modifier.size(width = 38.dp, height = 48.dp).clip(RoundedCornerShape(12.dp))
                    .background(when { error -> G.Danger; on -> G.inverseBox; activeBlue -> G.innerBox; else -> G.card })
                    .border(
                        if (active) 2.dp else 1.dp,
                        when {
                            error -> G.Danger
                            active && activeBlue -> if (G.isDark) Color(0xFF6FB1FF) else Color(0xFF2563EB)
                            active -> G.text
                            else -> G.innerBorder
                        },
                        RoundedCornerShape(12.dp),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                if (on && showDigits && i < entry.length) {
                    // Eye on: the typed digit itself, inverse on the box.
                    GText(
                        entry[i].toString(), 18.sp, FontWeight.Bold,
                        color = if (error) Color.White else G.inverseOnBox
                    )
                } else if (on || error) {
                    // Inverse dot: white on the black filled box (light),
                    // black on the white filled box (dark).
                    Box(
                        Modifier.size(8.dp).clip(CircleShape)
                            .background(if (error) Color.White else G.inverseOnBox)
                    )
                }
            }
        }
    }
}

@Composable
fun GKeypad(
    enabled: Boolean,
    leftKey: ImageVector?,
    onLeft: () -> Unit,
    onDigit: (Char) -> Unit,
    onBackspace: () -> Unit,
    compact: Boolean = false
) {
    val rows = listOf("123", "456", "789")
    val keySize = if (compact) 56.dp else KEY
    val blue = if (G.isDark) Color(0xFF6FB1FF) else Color(0xFF2563EB)
    Column(
        verticalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        rows.forEach { r ->
            Row(horizontalArrangement = Arrangement.spacedBy(if (compact) 16.dp else 18.dp)) {
                r.forEach { d -> KeyButton(d.toString(), enabled, keySize) { onDigit(d) } }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(if (compact) 16.dp else 18.dp)) {
            if (leftKey != null) {
                KeyIcon(
                    leftKey, if (compact) blue else G.TgBlue, enabled, onLeft,
                    size = keySize, bordered = compact
                )
            } else Spacer(Modifier.size(keySize))
            KeyButton("0", enabled, keySize) { onDigit('0') }
            KeyIcon(
                Icons.AutoMirrored.Filled.Backspace,
                if (compact) G.text else G.muted,
                enabled, onBackspace, filled = false, size = keySize, bordered = compact
            )
        }
    }
}

private val KEY: Dp = 60.dp

@Composable
private fun KeyButton(label: String, enabled: Boolean, size: Dp = KEY, onClick: () -> Unit) {
    Box(
        // Compact (Hidden card) keys sit on the card, so use innerBox
        // for clear light/dark contrast against it.
        Modifier.size(size).clip(CircleShape)
            .background(if (size < KEY) G.innerBox else G.card)
            .border(1.dp, if (size < KEY) G.innerBorder else G.border, CircleShape)
            .gClickable(enabled = enabled, pressedScale = 0.9f, onClick = onClick),
        contentAlignment = Alignment.Center
    ) { GText(label, if (size < KEY) 21.sp else 23.sp, FontWeight.Medium) }
}

@Composable
private fun KeyIcon(
    icon: ImageVector,
    tint: Color,
    enabled: Boolean,
    onClick: () -> Unit,
    filled: Boolean = true,
    size: Dp = KEY,
    bordered: Boolean = false
) {
    Box(
        Modifier.size(size).clip(CircleShape)
            .background(
                when {
                    bordered -> G.innerBox
                    filled -> tint.copy(alpha = .10f)
                    G.isDark -> Color(0xFF2A2E35)
                    else -> Color(0xFFEEF2F7)
                }
            )
            .then(if (bordered) Modifier.border(1.dp, G.innerBorder, CircleShape) else Modifier)
            .gClickable(enabled = enabled, pressedScale = 0.9f, onClick = onClick),
        contentAlignment = Alignment.Center
    ) { Icon(icon, null, tint = tint, modifier = Modifier.size(25.dp)) }
}

@Composable
fun GSecretInput(
    value: String,
    hint: String,
    isPin: Boolean,
    error: Boolean,
    enabled: Boolean = true,
    reveal: Boolean = false,
    onChange: (String) -> Unit
) {
    val shape = RoundedCornerShape(14.dp)
    Box(
        Modifier.fillMaxWidth().height(56.dp).clip(shape).background(G.card)
            .border(if (error) 1.5.dp else 1.dp, if (error) G.Danger else if (value.isNotEmpty()) G.TgBlue.copy(alpha = .7f) else G.border, shape)
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        if (value.isEmpty()) GText(hint, 16.sp, color = G.muted.copy(alpha = .6f))
        BasicTextField(
            value = value,
            onValueChange = { v -> onChange(if (isPin) OtpEntry.sanitize(v) else v.take(64)) },
            enabled = enabled,
            singleLine = true,
            visualTransformation = if (reveal) VisualTransformation.None else PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = if (isPin) KeyboardType.NumberPassword else KeyboardType.Password),
            textStyle = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = G.text, fontFamily = MaterialTheme.typography.bodyLarge.fontFamily),
            cursorBrush = SolidColor(G.TgBlue),
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
fun GOutlineButton(text: String, icon: ImageVector?, color: Color = G.TgBlue, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Row(
        modifier.fillMaxWidth().height(52.dp).clip(G.ButtonShape).background(color.copy(alpha = .08f))
            .border(1.dp, color.copy(alpha = .25f), G.ButtonShape).gClickable(role = Role.Button, onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) { Icon(icon, null, tint = color, modifier = Modifier.size(20.dp)); Spacer(Modifier.width(8.dp)) }
        GText(text, 16.sp, FontWeight.SemiBold, color = color, maxLines = 1)
    }
}

// ============================================================================================
//  "Saved Messages" guidance card
// ============================================================================================

/** Friendly card: where to find the code in Telegram, with an Open Telegram button. */
@Composable
fun GSavedMessagesCard(title: String, line: String, modifier: Modifier = Modifier, onOpenTelegram: (() -> Unit)? = null) {
    val open: () -> Unit = onOpenTelegram ?: run {
        val opener = LocalTelegramLinkOpener.current
        { opener.openTelegramApp(); Unit }
    }
    GCard(modifier.fillMaxWidth(), padding = PaddingValues(16.dp), background = G.TgBlue.copy(alpha = .06f), borderColor = G.TgBlue.copy(alpha = .22f)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(44.dp).clip(CircleShape).background(G.TgBlue), contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.Send, null, tint = Color.White, modifier = Modifier.size(22.dp).offset(x = 1.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                GText(title, 16.sp, FontWeight.SemiBold)
                Spacer(Modifier.height(4.dp))
                GText(line, 13.5.sp, color = G.muted, lineHeight = 18.sp)
            }
        }
        Spacer(Modifier.height(14.dp))
        // Mini illustration of the chat row to look for.
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(G.card).border(1.dp, G.border, RoundedCornerShape(14.dp))
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(Modifier.size(40.dp).clip(CircleShape).background(G.CardBlue), contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.Bookmark, null, tint = Color.White, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                GText(tr("Saved Messages"), 15.sp, FontWeight.SemiBold)
                Spacer(Modifier.height(3.dp))
                GText(tr("Megh Drive code: ••••••"), 13.sp, color = G.muted, maxLines = 1)
            }
            GText(tr("now"), 12.sp, color = G.muted)
        }
        Spacer(Modifier.height(10.dp))
        GText(tr("Open Telegram → tap the blue bookmark chat “Saved Messages”."), 13.sp, color = G.muted, lineHeight = 18.sp)
        Spacer(Modifier.height(14.dp))
        GButton(tr("Open Telegram"), onClick = open)
    }
}

// ============================================================================================
//  Forgot PIN / password
// ============================================================================================

@Composable
fun GForgotFlow(onDone: () -> Unit, onBack: () -> Unit) {
    val lock = koinInject<GochaoLock>()
    val scope = rememberCoroutineScope()
    var step by remember { mutableStateOf(ForgotStep.CHOOSE) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var code by remember { mutableStateOf("") }

    if (step == ForgotStep.NEW_PIN) {
        GLockSetupFlow(
            title = tr("Set a new PIN"),
            offerRecovery = false,
            onFinished = onDone,
            onCancel = onBack
        )
        return
    }
    GForgotContent(
        step = step,
        code = code,
        busy = busy,
        error = error,
        onBack = { if (step == ForgotStep.CHOOSE) onBack() else { step = ForgotStep.CHOOSE; code = ""; error = null } },
        onSendCode = {
            busy = true; error = null
            scope.launch {
                val e = lock.sendResetCode()
                busy = false
                if (e == null) { step = ForgotStep.TELEGRAM_CODE; code = "" } else error = e
            }
        },
        onUseRecovery = { step = ForgotStep.RECOVERY_CODE; code = ""; error = null },
        onCode = { code = it; error = null },
        onVerify = {
            busy = true; error = null
            scope.launch {
                val ok = if (step == ForgotStep.TELEGRAM_CODE) lock.checkResetCode(code) else lock.checkRecoveryCode(code)
                busy = false
                if (ok) step = ForgotStep.NEW_PIN
                else error = if (step == ForgotStep.TELEGRAM_CODE) tr("That code is wrong or expired. Send a new one.") else tr("That recovery code doesn't match.")
            }
        }
    )
}

enum class ForgotStep { CHOOSE, TELEGRAM_CODE, RECOVERY_CODE, NEW_PIN }

/** Stateless look of the forgot flow (also used by the design renders). */
@Composable
fun GForgotContent(
    step: ForgotStep,
    code: String,
    busy: Boolean,
    error: String?,
    onBack: () -> Unit = {},
    onSendCode: () -> Unit = {},
    onUseRecovery: () -> Unit = {},
    onCode: (String) -> Unit = {},
    onVerify: () -> Unit = {},
    onOpenTelegram: (() -> Unit)? = null
) {
    Column(
        Modifier.fillMaxSize().background(G.bgBrush).safeDrawingPadding().imePadding().verticalScroll(rememberScrollState(), overscrollEffect = null).padding(horizontal = 22.dp)
    ) {
        Row(Modifier.fillMaxWidth().height(56.dp), verticalAlignment = Alignment.CenterVertically) {
            GText(tr("Back"), 16.sp, FontWeight.SemiBold, color = G.TgBlue,
                modifier = Modifier.clip(RoundedCornerShape(10.dp)).gClickable(onClick = onBack).padding(8.dp))
        }
        Spacer(Modifier.height(8.dp))
        AnimatedContent(step, transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(120)) }, label = "forgot") { st ->
            Column {
                when (st) {
                    ForgotStep.CHOOSE -> {
                        GText(tr("Reset your PIN"), 24.sp, FontWeight.Bold)
                        Spacer(Modifier.height(8.dp))
                        GText(tr("Prove it's your account. Your files stay safe — only the lock is reset."), 15.sp, color = G.muted, lineHeight = 21.sp)
                        Spacer(Modifier.height(22.dp))
                        ChoiceCard(Icons.Filled.Send, G.TgBlue, tr("Send a code to my Telegram"),
                            tr("We'll send a 6-digit code to your Saved Messages"), busy, onSendCode)
                        Spacer(Modifier.height(12.dp))
                        ChoiceCard(Icons.Filled.Key, G.Ochre, tr("Use my recovery code"),
                            tr("Find your recovery code in Telegram → Saved Messages"), false, onUseRecovery)
                    }
                    ForgotStep.TELEGRAM_CODE, ForgotStep.RECOVERY_CODE -> {
                        val tg = st == ForgotStep.TELEGRAM_CODE
                        GText(if (tg) tr("Enter the code") else tr("Enter recovery code"), 24.sp, FontWeight.Bold)
                        Spacer(Modifier.height(8.dp))
                        GText(
                            if (tg) tr("The code expires in 10 minutes.") else tr("It looks like ABCDE-FGHJK-LMNPQ-RSTUV."),
                            15.sp, color = G.muted
                        )
                        Spacer(Modifier.height(18.dp))
                        GSavedMessagesCard(
                            title = if (tg) tr("We sent a code to your Telegram") else tr("Your recovery code is in Telegram"),
                            line = if (tg) tr("Look in Telegram → Saved Messages for “Megh Drive reset code”.")
                            else tr("Find your recovery code in Telegram → Saved Messages (“Megh Drive recovery code”)."),
                            onOpenTelegram = onOpenTelegram
                        )
                        Spacer(Modifier.height(18.dp))
                        CodeInput(code, if (tg) tr("6-digit code") else tr("Recovery code"), digits = tg, error = error != null, onChange = onCode)
                        Box(Modifier.height(34.dp).fillMaxWidth(), contentAlignment = Alignment.CenterStart) {
                            if (error != null) GText(error, 13.5.sp, FontWeight.Medium, color = G.Danger)
                        }
                        GButton(if (busy) tr("Checking…") else tr("Verify"), enabled = !busy && (if (tg) code.length == 6 else code.length >= 8), onClick = onVerify)
                        if (tg) {
                            Spacer(Modifier.height(12.dp))
                            GText(tr("Send a new code"), 15.sp, FontWeight.SemiBold, color = G.TgBlue,
                                modifier = Modifier.align(Alignment.CenterHorizontally).clip(RoundedCornerShape(10.dp)).gClickable(enabled = !busy, onClick = onSendCode).padding(8.dp))
                        }
                    }
                    ForgotStep.NEW_PIN -> Unit
                }
            }
        }
        if (step == ForgotStep.CHOOSE && error != null) {
            Spacer(Modifier.height(14.dp))
            GText(error, 13.5.sp, color = G.Danger, lineHeight = 19.sp)
        }
        Spacer(Modifier.height(28.dp))
    }
}

@Composable
private fun ChoiceCard(icon: ImageVector, color: Color, title: String, line: String, busy: Boolean, onClick: () -> Unit) {
    GCard(Modifier.fillMaxWidth(), padding = PaddingValues(16.dp), onClick = if (busy) null else onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(44.dp).clip(G.TileShape).background(color.copy(alpha = .12f)), contentAlignment = Alignment.Center) {
                if (busy) CircularProgressIndicator(Modifier.size(20.dp), color = color, strokeWidth = 2.dp)
                else Icon(icon, null, tint = color, modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                GText(title, 16.sp, FontWeight.SemiBold)
                Spacer(Modifier.height(4.dp))
                GText(line, 13.sp, color = G.muted, lineHeight = 18.sp)
            }
        }
    }
}

@Composable
private fun CodeInput(value: String, hint: String, digits: Boolean, error: Boolean, onChange: (String) -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Box(
        Modifier.fillMaxWidth().height(58.dp).clip(shape).background(G.card)
            .border(if (error) 1.5.dp else 1.dp, if (error) G.Danger else if (value.isNotEmpty()) G.TgBlue.copy(alpha = .7f) else G.border, shape)
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        if (value.isEmpty()) GText(hint, 17.sp, color = G.muted.copy(alpha = .6f))
        BasicTextField(
            value = value,
            onValueChange = { v -> onChange(if (digits) OtpEntry.sanitize(v) else v.uppercase().take(40)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = if (digits) KeyboardType.NumberPassword else KeyboardType.Ascii),
            textStyle = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = G.text, letterSpacing = if (digits) 6.sp else 1.sp,
                fontFamily = MaterialTheme.typography.bodyLarge.fontFamily),
            cursorBrush = SolidColor(G.TgBlue),
            modifier = Modifier.fillMaxWidth()
        )
    }
}

// ============================================================================================
//  Setup: choose PIN or password → confirm → fingerprint → recovery code
// ============================================================================================

enum class SetupStep { ENTER, CONFIRM, BIOMETRIC, RECOVERY }

@Composable
fun GLockSetupFlow(
    title: String = tr("Set up app lock"),
    offerRecovery: Boolean = true,
    onFinished: () -> Unit,
    onCancel: () -> Unit
) {
    val lock = koinInject<GochaoLock>()
    val biometric = LocalBiometricUnlocker.current
    val copier = LocalTextCopier.current
    val scope = rememberCoroutineScope()
    var kind by remember { mutableStateOf(GochaoLock.Kind.PIN) }
    var first by remember { mutableStateOf("") }
    var second by remember { mutableStateOf("") }
    var step by remember { mutableStateOf(SetupStep.ENTER) }
    var error by remember { mutableStateOf<String?>(null) }
    var bio by remember { mutableStateOf(true) }
    var busy by remember { mutableStateOf(false) }
    var recovery by remember { mutableStateOf<GochaoLock.Recovery?>(null) }
    var copied by remember { mutableStateOf(false) }
    var resending by remember { mutableStateOf(false) }

    fun afterSaved() {
        if (biometric.available()) step = SetupStep.BIOMETRIC else finishBio(lock, scope, false, offerRecovery,
            onRecovery = { step = SetupStep.RECOVERY; busy = true }, onRecoveryResult = { recovery = it; busy = false }, onFinished = onFinished)
    }

    GSetupContent(
        title = title,
        step = step,
        kind = kind,
        first = first,
        second = second,
        error = error,
        bio = bio,
        busy = busy,
        recovery = recovery,
        copied = copied,
        onCancel = onCancel,
        onKind = { kind = it; first = ""; second = ""; error = null },
        onFirst = { first = it; error = null },
        onSecond = { second = it; error = null },
        onNext = {
            when (step) {
                SetupStep.ENTER -> {
                    error = validate(kind, first)
                    if (error == null) step = SetupStep.CONFIRM
                }
                SetupStep.CONFIRM -> {
                    if (second != first) { error = tr("They don't match. Try again."); second = "" }
                    else {
                        busy = true
                        scope.launch { lock.setCredential(first, kind); busy = false; afterSaved() }
                    }
                }
                SetupStep.BIOMETRIC -> finishBio(lock, scope, bio, offerRecovery,
                    onRecovery = { step = SetupStep.RECOVERY; busy = true }, onRecoveryResult = { recovery = it; busy = false }, onFinished = onFinished)
                SetupStep.RECOVERY -> onFinished()
            }
        },
        onBio = { bio = it },
        onCopy = { (recovery as? GochaoLock.Recovery.Created)?.let { copier.copy(it.code); copied = true } },
        resending = resending,
        onResend = {
            val created = recovery as? GochaoLock.Recovery.Created
            if (created != null && !resending) {
                resending = true
                scope.launch {
                    lock.retryRecoveryDelivery()
                    recovery = created.copy(sentToTelegram = lock.sendRecoveryToTelegram(created.code))
                    resending = false
                }
            }
        }
    )
}

private fun finishBio(
    lock: GochaoLock,
    scope: kotlinx.coroutines.CoroutineScope,
    bio: Boolean,
    offerRecovery: Boolean,
    onRecovery: () -> Unit,
    onRecoveryResult: (GochaoLock.Recovery) -> Unit,
    onFinished: () -> Unit
) {
    scope.launch {
        lock.setBiometric(bio)
        if (!offerRecovery) { onFinished(); return@launch }
        onRecovery()
        when (val r = lock.ensureRecoveryCode()) {
            is GochaoLock.Recovery.Created -> onRecoveryResult(r)
            // Own passphrase already set, or Telegram not connected: nothing to show.
            else -> onFinished()
        }
    }
}

private fun validate(kind: GochaoLock.Kind, value: String): String? = when (kind) {
    GochaoLock.Kind.PIN -> if (value.length !in 4..6) tr("Use 4 to 6 digits.") else null
    GochaoLock.Kind.PASSWORD -> when {
        value.length < 6 -> tr("Use at least 6 characters.")
        value.none(Char::isLetter) || value.none(Char::isDigit) -> tr("Use letters and numbers.")
        else -> null
    }
}

/** Stateless look of the setup flow (also used by the design renders). */
@Composable
fun GSetupContent(
    title: String,
    step: SetupStep,
    kind: GochaoLock.Kind,
    first: String,
    second: String,
    error: String?,
    bio: Boolean,
    busy: Boolean,
    recovery: GochaoLock.Recovery?,
    copied: Boolean,
    onCancel: () -> Unit = {},
    onKind: (GochaoLock.Kind) -> Unit = {},
    onFirst: (String) -> Unit = {},
    onSecond: (String) -> Unit = {},
    onNext: () -> Unit = {},
    onBio: (Boolean) -> Unit = {},
    onCopy: () -> Unit = {},
    onOpenTelegram: (() -> Unit)? = null,
    onResend: (() -> Unit)? = null,
    resending: Boolean = false
) {
    val isPin = kind == GochaoLock.Kind.PIN
    Column(
        Modifier.fillMaxSize().background(G.bgBrush).safeDrawingPadding().imePadding().verticalScroll(rememberScrollState(), overscrollEffect = null).padding(horizontal = 22.dp)
    ) {
        Row(Modifier.fillMaxWidth().height(56.dp), verticalAlignment = Alignment.CenterVertically) {
            if (step != SetupStep.RECOVERY) GText(tr("Cancel"), 14.sp, FontWeight.SemiBold, color = G.TgBlue,
                modifier = Modifier.clip(RoundedCornerShape(10.dp)).gClickable(onClick = onCancel).padding(8.dp))
            Spacer(Modifier.weight(1f))
            StepDots(step.ordinal, if (step == SetupStep.RECOVERY) 4 else 3)
        }
        Spacer(Modifier.height(8.dp))
        when (step) {
            SetupStep.ENTER, SetupStep.CONFIRM -> {
                GText(if (step == SetupStep.ENTER) title else trf("Confirm your %1\$s", tr(if (isPin) tr("PIN") else tr("password"))), 24.sp, FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                GText(
                    if (step == SetupStep.ENTER) tr("This lock is only for Megh Drive — it's separate from your phone's screen lock.")
                    else tr("Type it again to make sure."),
                    15.sp, color = G.muted, lineHeight = 21.sp
                )
                Spacer(Modifier.height(22.dp))
                if (step == SetupStep.ENTER) {
                    Segmented(isPin, onKind)
                    Spacer(Modifier.height(18.dp))
                }
                var showSecret by remember(step, kind) { mutableStateOf(false) }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(Modifier.weight(1f)) {
                        GSecretInput(
                            if (step == SetupStep.ENTER) first else second,
                            if (isPin) tr("4–6 digit PIN") else tr("Password (letters + numbers)"),
                            isPin = isPin, error = error != null, reveal = showSecret,
                            onChange = if (step == SetupStep.ENTER) onFirst else onSecond
                        )
                    }
                    PinEyeToggle(showSecret) { showSecret = !showSecret }
                }
                Box(Modifier.height(36.dp).fillMaxWidth(), contentAlignment = Alignment.CenterStart) {
                    if (error != null) GText(error, 13.5.sp, FontWeight.Medium, color = G.Danger)
                    else if (step == SetupStep.ENTER) GText(if (isPin) tr("Easy to type, 4 to 6 numbers.") else tr("At least 6 characters with letters and numbers."), 13.sp, color = G.muted)
                }
                Spacer(Modifier.height(8.dp))
                GButton(if (busy) tr("Saving…") else if (step == SetupStep.ENTER) tr("Continue") else tr("Save"),
                    enabled = !busy && (if (step == SetupStep.ENTER) first.isNotEmpty() else second.isNotEmpty()), onClick = onNext)
            }
            SetupStep.BIOMETRIC -> {
                Spacer(Modifier.height(20.dp))
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Box(Modifier.size(96.dp).clip(CircleShape).background(G.TgBlue.copy(alpha = .10f)), contentAlignment = Alignment.Center) {
                        Icon(Icons.Filled.Fingerprint, null, tint = G.TgBlue, modifier = Modifier.size(52.dp))
                    }
                }
                Spacer(Modifier.height(22.dp))
                GText(tr("Unlock with fingerprint?"), 24.sp, FontWeight.Bold, align = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                GText(trf("Use your fingerprint or face to open Megh Drive faster. Your %1\$s always works too.", if (isPin) tr("PIN") else tr("password")),
                    15.sp, color = G.muted, align = TextAlign.Center, lineHeight = 21.sp, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(24.dp))
                GCard(Modifier.fillMaxWidth(), padding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        GText(tr("Fingerprint / face unlock"), 16.sp, FontWeight.Medium, modifier = Modifier.weight(1f))
                        Switch(colors = gSwitchColors(), checked = bio, onCheckedChange = onBio)
                    }
                }
                Spacer(Modifier.height(24.dp))
                GButton(if (busy) tr("Finishing…") else tr("Done"), enabled = !busy, onClick = onNext)
            }
            SetupStep.RECOVERY -> {
                GText(tr("Your recovery code"), 24.sp, FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                GText(tr("Use it to reset your PIN or to open your encrypted files on a new phone."), 15.sp, color = G.muted, lineHeight = 21.sp)
                Spacer(Modifier.height(20.dp))
                val created = recovery as? GochaoLock.Recovery.Created
                if (created == null) {
                    Box(Modifier.fillMaxWidth().height(120.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = G.TgBlue)
                    }
                } else {
                    GCard(Modifier.fillMaxWidth(), padding = PaddingValues(18.dp), background = G.GoldSoft, borderColor = G.GoldB.copy(alpha = .4f)) {
                        GText(created.code, 22.sp, FontWeight.Bold, color = G.text, align = TextAlign.Center, modifier = Modifier.fillMaxWidth(), maxLines = 1)
                        Spacer(Modifier.height(14.dp))
                        GOutlineButton(if (copied) tr("Copied") else tr("Copy code"), GIcons.Copy, G.Ochre, onClick = onCopy)
                    }
                    Spacer(Modifier.height(14.dp))
                    if (created.sentToTelegram && created.backupSaved) {
                        GSavedMessagesCard(
                            tr("Saved in Telegram"),
                            tr("Your recovery code is in Telegram → Saved Messages and the key backup is saved. Anyone with your Telegram can read that message, so keep your Telegram account safe."),
                            onOpenTelegram = onOpenTelegram
                        )
                    } else {
                        GText(
                            tr("Saving in the background — you can continue now. ") +
                                tr("Copy the code and keep it somewhere safe. If this phone and the code are both lost, encrypted files cannot be opened again."),
                            13.5.sp, color = G.muted, lineHeight = 19.sp
                        )
                        if (onResend != null) {
                            Spacer(Modifier.height(12.dp))
                            GOutlineButton(if (resending) tr("Sending…") else tr("Send to Telegram again"), GIcons.Telegram, G.TgBlue, onClick = { if (!resending) onResend() })
                        }
                    }
                    Spacer(Modifier.height(18.dp))
                    GButton(tr("I saved it"), onClick = onNext)
                }
            }
        }
        Spacer(Modifier.height(28.dp))
    }
}

@Composable
private fun Segmented(isPin: Boolean, onKind: (GochaoLock.Kind) -> Unit) {
    Row(Modifier.fillMaxWidth().height(46.dp).clip(RoundedCornerShape(14.dp)).background(G.chip).padding(4.dp)) {
        listOf(GochaoLock.Kind.PIN to tr("PIN"), GochaoLock.Kind.PASSWORD to tr("Password")).forEach { (k, label) ->
            val on = (k == GochaoLock.Kind.PIN) == isPin
            Box(
                Modifier.weight(1f).fillMaxSize().clip(RoundedCornerShape(11.dp))
                    .background(if (on) G.card else Color.Transparent)
                    .gClickable(onClick = { onKind(k) }),
                contentAlignment = Alignment.Center
            ) { GText(label, 15.sp, if (on) FontWeight.SemiBold else FontWeight.Medium, color = if (on) G.text else G.muted) }
        }
    }
}

@Composable
private fun StepDots(index: Int, count: Int) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        repeat(count) { i ->
            val w by animateFloatAsState(if (i == index) 22f else 8f, tween(220), label = "step")
            Box(Modifier.height(8.dp).width(w.dp).clip(CircleShape).background(if (i <= index) G.TgBlue else G.border))
        }
    }
}

// ============================================================================================
//  Recovery code on its own (when turning on encryption)
// ============================================================================================

/**
 * Recovery code for turning on encryption (plan A, 2026-12-16): the code is
 * created on this phone and shown IMMEDIATELY — no blank loading. Saving
 * the sealed key backup and sending the code to Saved Messages run in the
 * background with a visible status and Retry; a failure there never turns
 * encryption back off. "I saved it" is what enables encryption.
 */
@Composable
fun GRecoveryCodeScreen(onResult: (Boolean, String?) -> Unit) {
    val lock = koinInject<GochaoLock>()
    val copier = LocalTextCopier.current
    var code by remember { mutableStateOf<String?>(null) }
    var copied by remember { mutableStateOf(false) }
    var backedUp by remember { mutableStateOf<Boolean?>(null) }
    var sent by remember { mutableStateOf<Boolean?>(null) }
    var retrying by remember { mutableStateOf(false) }
    var saveError by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    fun saveAndSend(c: String) {
        scope.launch {
            backedUp = lock.saveKeyBackup(c)
            sent = lock.sendRecoveryToTelegram(c)
            retrying = false
        }
    }
    LaunchedEffect(Unit) {
        val c = lock.prepareRecoveryCode()
        code = c
        retrying = true
        saveAndSend(c)
    }
    val recovery = code?.let { GochaoLock.Recovery.Created(it, sent == true) }
    GSetupContent(
        title = "", step = SetupStep.RECOVERY, kind = GochaoLock.Kind.PIN, first = "", second = "",
        error = saveError ?: when {
            backedUp == false ->
                tr("Your code is ready above, but saving it to your cloud did not finish. Encryption stays off until the save is verified — tap retry below.")
            backedUp == null ->
                tr("Saving your recovery code to your cloud… encryption turns on only after that save is verified.")
            else -> null
        },
        bio = false, busy = code == null, recovery = recovery, copied = copied,
        onNext = {
            if (backedUp == true) {
                scope.launch { lock.confirmRecoverySaved() }
                onResult(true, null)
            } else {
                // Never enable encryption on an unverified backup.
                saveError = tr("Please wait for the cloud save to finish, or tap retry if it failed. Encryption is still off.")
                if (backedUp == false && !retrying) {
                    val c = code
                    if (c != null) {
                        retrying = true
                        backedUp = null
                        sent = null
                        saveAndSend(c)
                    }
                }
            }
        },
        onCopy = { code?.let { copier.copy(it); copied = true } },
        resending = retrying,
        onResend = {
            val c = code
            if (c != null && !retrying) {
                retrying = true
                backedUp = null
                sent = null
                saveAndSend(c)
            }
        }
    )
}

/** Full-screen host for the lock flows inside Settings. */
@Composable
fun GFullScreen(onDismiss: () -> Unit, content: @Composable () -> Unit) {
    androidx.compose.ui.window.Dialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(Modifier.fillMaxSize().background(G.bgBrush)) { content() }
    }
}
