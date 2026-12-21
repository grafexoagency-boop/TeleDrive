package com.drdisagree.teledrive.presentation.security

import com.drdisagree.teledrive.presentation.common.trf

import com.drdisagree.teledrive.presentation.common.tr
import com.drdisagree.teledrive.presentation.gochao.GRoundIcon

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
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
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.drdisagree.teledrive.core.crypto.Totp
import com.drdisagree.teledrive.core.security.recovery.ForgotState
import com.drdisagree.teledrive.core.security.recovery.MaskedGmail
import com.drdisagree.teledrive.core.security.recovery.OtpEntry
import com.drdisagree.teledrive.core.security.recovery.PendingRecovery
import com.drdisagree.teledrive.core.security.recovery.ChangeRecoveryGmailGate
import com.drdisagree.teledrive.core.security.recovery.DecryptOldFilesProgress
import com.drdisagree.teledrive.core.security.recovery.LocalProofKind
import com.drdisagree.teledrive.core.security.recovery.RecoveryAvailability
import com.drdisagree.teledrive.core.security.recovery.RecoveryBackend
import com.drdisagree.teledrive.core.security.recovery.RecoveryGate
import com.drdisagree.teledrive.core.security.recovery.RecoveryGateDecision
import com.drdisagree.teledrive.core.security.recovery.RecoveryPreflight
import com.drdisagree.teledrive.core.security.recovery.RecoveryPurpose
import com.drdisagree.teledrive.core.security.recovery.RecoveryRequest
import com.drdisagree.teledrive.core.security.recovery.RecoverySetupStatus
import com.drdisagree.teledrive.core.security.recovery.RecoveryVerificationException
import com.drdisagree.teledrive.core.security.recovery.RecoveryWait
import com.drdisagree.teledrive.core.security.recovery.ResendCooldown
import com.drdisagree.teledrive.core.security.recovery.SetupState
import com.drdisagree.teledrive.core.security.recovery.SetupStep
import com.drdisagree.teledrive.core.security.recovery.TotpEnrollment
import com.drdisagree.teledrive.core.security.recovery.UnavailableRecoveryBackend
import com.drdisagree.teledrive.presentation.applock.SecureWindow
import com.drdisagree.teledrive.presentation.gochao.G
import com.drdisagree.teledrive.presentation.gochao.GButton
import com.drdisagree.teledrive.presentation.gochao.GCard
import com.drdisagree.teledrive.presentation.gochao.GIcons
import com.drdisagree.teledrive.presentation.gochao.GText
import com.drdisagree.teledrive.presentation.gochao.gCheckboxColors
import com.drdisagree.teledrive.presentation.gochao.gClickable
import com.drdisagree.teledrive.presentation.gochao.gSwitchColors
import com.drdisagree.teledrive.presentation.gochao.gTextFieldColors
import com.drdisagree.teledrive.presentation.platform.LocalTelegramLinkOpener
import com.drdisagree.teledrive.presentation.platform.LocalTextCopier
import com.drdisagree.teledrive.presentation.platform.LocalUrlOpener
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Security + recovery screens, approved mockups 2026-12-16
 * (security / recovery-setup / recovery-gmail / recovery-telegram /
 * recovery-authenticator / recovery-qr-large / encrypt-warning /
 * recovery-verify / recovery-wait, light + dark).
 *
 * Rules encoded here:
 * - One recovery setup (Gmail -> Telegram bot -> Authenticator) for both
 *   Hidden files and Encrypt all new files; no separate setups.
 * - No recovery code anywhere in this flow.
 * - Backend is not live yet: with [UnavailableRecoveryBackend] every send /
 *   verify fails closed and the screens say so. Nothing here fakes a sent
 *   code, a verified step, or a completed recovery.
 * - Existing Hidden/Encrypt users keep working (see [RecoveryGate]); this
 *   UI never removes the old path or bricks them.
 * - Light/dark only via [G] tokens; Telegram blue and the QR code keep
 *   their colours in both modes. Caller must keep FLAG_SECURE /
 *   SecureWindow on while these screens (setup key, QR, codes) are shown.
 */

private val TelegramBlue = Color(0xFF229ED9)
private val DangerRed = Color(0xFFE5484D)
private val AmberBorder = Color(0xFFF5A623)
private val AmberInk = Color(0xFF9A6200)
private val SuccessGreen = Color(0xFF1F9D55)

// ---------------------------------------------------------------------------
// Shared pieces
// ---------------------------------------------------------------------------

@Composable
private fun ScreenScaffold(
    title: String,
    subtitle: String,
    onBack: () -> Unit,
    backIcon: ImageVector = GIcons.Back,
    spacing: androidx.compose.ui.unit.Dp = 12.dp,
    content: @Composable () -> Unit,
) {
    Column(
        Modifier
            .fillMaxSize()
            .background(G.bg)
            .safeDrawingPadding()
            .imePadding()
            .verticalScroll(rememberScrollState(), overscrollEffect = null)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(spacing),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(G.innerBox)
                    .border(1.dp, G.innerBorder, RoundedCornerShape(14.dp))
                    .gClickable(role = Role.Button, onClick = onBack),
                contentAlignment = Alignment.Center,
            ) {
                Icon(backIcon, contentDescription = tr("Back"), tint = G.text, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column {
                GText(title, 19.sp, FontWeight.ExtraBold, lineHeight = 21.sp)
                if (subtitle.isNotEmpty()) GText(subtitle, 12.sp, color = G.muted)
            }
        }
        content()
        Spacer(Modifier.height(10.dp))
    }
}

@Composable
private fun Card(
    padding: androidx.compose.ui.unit.Dp = 14.dp,
    content: @Composable () -> Unit,
) {
    GCard(
        modifier = Modifier.fillMaxWidth(),
        padding = PaddingValues(padding),
        background = G.innerBox,
        borderColor = G.innerBorder,
    ) { content() }
}

@Composable
private fun IconBadge(icon: ImageVector, tint: Color? = null, innerBlue: Boolean = false, size: androidx.compose.ui.unit.Dp = 40.dp) {
    Box(
        // Style 3 small badge, latest round inner-box look.
        Modifier.size(size).clip(CircleShape).background(G.innerBox),
        contentAlignment = Alignment.Center,
    ) {
        if (innerBlue) {
            Box(
                Modifier.size(28.dp).clip(RoundedCornerShape(9.dp)).background(G.FolderBlue),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
            }
        } else {
            Icon(
                icon,
                contentDescription = null,
                tint = tint ?: G.text,
                modifier = Modifier.size(23.dp),
            )
        }
    }
}

@Composable
private fun TelegramBadge() {
    Box(
        // Style 3 small badge, latest round inner-box look.
        Modifier.size(40.dp).clip(CircleShape).background(G.innerBox),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.size(28.dp).clip(CircleShape).background(TelegramBlue),
            contentAlignment = Alignment.Center,
        ) {
            Icon(GIcons.Telegram, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
private fun CardHeader(icon: @Composable () -> Unit, title: String, body: String) {
    Row(verticalAlignment = Alignment.Top) {
        icon()
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            GText(title, 15.5.sp, FontWeight.ExtraBold, lineHeight = 18.sp)
            Spacer(Modifier.height(2.dp))
            GText(body, 12.sp, color = G.cardMuted, lineHeight = 15.5.sp)
        }
    }
}

@Composable
private fun Chip(text: String) {
    Box(
        Modifier
            .clip(CircleShape)
            .background(G.chip)
            .border(1.dp, G.innerBorder, CircleShape)
            .padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        GText(text, 12.sp, FontWeight.SemiBold, maxLines = 1)
    }
}

@Composable
private fun ToggleRow(
    title: String,
    body: String,
    checked: Boolean,
    enabled: Boolean = true,
    onChange: (Boolean) -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            GText(title, 14.sp, FontWeight.Bold)
            GText(body, 11.5.sp, color = G.cardMuted, lineHeight = 14.5.sp)
        }
        Spacer(Modifier.width(10.dp))
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            enabled = enabled,
            colors = gSwitchColors(),
        )
    }
}

@Composable
private fun SecondaryButton(text: String, enabled: Boolean = true, onClick: () -> Unit) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(44.dp)
            .clip(G.ButtonShape)
            .background(G.chip)
            .border(1.dp, G.innerBorder, G.ButtonShape)
            .gClickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        GText(text, 14.sp, FontWeight.SemiBold, color = if (enabled) G.text else G.muted, maxLines = 1)
    }
}

@Composable
private fun UnavailableBanner(message: String) {
    GCard(
        modifier = Modifier.fillMaxWidth(),
        padding = PaddingValues(14.dp),
        background = G.GoldSoft,
        borderColor = AmberBorder,
    ) {
        Row(verticalAlignment = Alignment.Top) {
            GRoundIcon(
                Icons.Filled.WarningAmber, size = 38.dp, iconSize = 20.dp,
                tint = if (G.isDark) AmberBorder else AmberInk,
            )
            Spacer(Modifier.width(10.dp))
            GText(message, 13.sp, FontWeight.SemiBold, lineHeight = 17.sp)
        }
    }
}

@Composable
private fun ErrorText(error: String?) {
    if (error != null) {
        GText(error, 13.sp, FontWeight.SemiBold, color = DangerRed, lineHeight = 17.sp)
    }
}

@Composable
private fun CodeSentLine(text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(22.dp).clip(CircleShape).background(SuccessGreen),
            contentAlignment = Alignment.Center,
        ) {
            Icon(GIcons.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
        }
        Spacer(Modifier.width(8.dp))
        GText(text, 13.sp, FontWeight.SemiBold)
    }
}

@Composable
private fun GmailSpamHelp(senderLabel: String?, onOpenGmail: () -> Unit) {
    if (senderLabel != null) {
        Spacer(Modifier.height(6.dp))
        GText(trf("From: %1\$s", senderLabel), 12.sp, color = G.cardMuted, lineHeight = 16.sp)
    }
    Spacer(Modifier.height(10.dp))
    GCard(
        modifier = Modifier.fillMaxWidth(),
        padding = PaddingValues(14.dp),
        background = G.GoldSoft,
        borderColor = AmberBorder,
    ) {
        GText(tr("Can't find it? Check Spam / Promotions."), 13.sp, FontWeight.Bold, lineHeight = 17.sp)
        GText(
            tr("Search Gmail for \"Megh Drive recovery code\"."),
            12.sp,
            color = G.cardMuted,
            lineHeight = 16.sp,
        )
    }
    Spacer(Modifier.height(10.dp))
    GButton(text = tr("Open Gmail"), enabled = true, onClick = onOpenGmail)
}

@Composable
private fun GmailLinkBackup(
    linkSent: Boolean,
    linkVerified: Boolean,
    enabled: Boolean,
    onSendLink: () -> Unit,
    onCheckLink: () -> Unit,
) {
    Spacer(Modifier.height(11.dp))
    GText(tr("Still no code?"), 13.sp, FontWeight.Bold)
    Spacer(Modifier.height(8.dp))
    if (linkVerified) {
        CodeSentLine(tr("Gmail verified by link."))
    } else if (linkSent) {
        GText(
            tr("Open the verification link in Gmail, return to Megh Drive, then tap below."),
            12.sp,
            color = G.cardMuted,
            lineHeight = 16.sp,
        )
        Spacer(Modifier.height(8.dp))
        GButton(text = tr("I opened the link"), enabled = enabled, onClick = onCheckLink)
    } else {
        GButton(text = tr("Send verification link instead"), enabled = enabled, onClick = onSendLink)
    }
}

/** Six OTP boxes; tapping anywhere focuses the hidden numeric field. */
@Composable
private fun OtpBoxes(code: String, enabled: Boolean = true, onChange: (String) -> Unit) {
    BasicTextField(
        value = code,
        onValueChange = { onChange(OtpEntry.sanitize(it)) },
        enabled = enabled,
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        textStyle = TextStyle(color = Color.Transparent, fontSize = 1.sp),
        cursorBrush = SolidColor(Color.Transparent),
        modifier = Modifier.fillMaxWidth().height(50.dp),
        decorationBox = {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                repeat(OtpEntry.LENGTH) { index ->
                    val digit = code.getOrNull(index)?.toString() ?: ""
                    Box(
                        Modifier
                            .weight(1f)
                            .height(50.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (G.isDark) Color(0xFF171A1F) else Color.White)
                            .border(
                                1.dp,
                                if (index == code.length && enabled) G.text else G.innerBorder,
                                RoundedCornerShape(14.dp),
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        GText(digit, 18.sp, FontWeight.Bold)
                    }
                }
            }
        },
    )
}

@Composable
private fun rememberNowTicking(): Long {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1000L)
            now = System.currentTimeMillis()
        }
    }
    return now
}


/** Style 3: risk line always visible on the card (amber or red strip). */
@Composable
private fun RiskStrip(text: String, danger: Boolean = false) {
    val bg = if (danger) {
        if (G.isDark) Color(0xFF3A1517) else Color(0xFFFDE8E9)
    } else {
        G.GoldSoft
    }
    val ink = if (danger) {
        if (G.isDark) Color(0xFFFF9AA0) else Color(0xFFB4232A)
    } else {
        if (G.isDark) AmberBorder else AmberInk
    }
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(bg)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(Icons.Filled.WarningAmber, contentDescription = null, tint = ink, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(7.dp))
        GText(text, 11.5.sp, FontWeight.SemiBold, color = ink, lineHeight = 14.5.sp, modifier = Modifier.weight(1f))
    }
}

/** Style 3 card header with a small "How it works" link at top-right. */
@Composable
private fun Style3Header(
    icon: @Composable () -> Unit,
    title: String,
    summary: String,
    onHowItWorks: () -> Unit,
) {
    Column {
    Row(verticalAlignment = Alignment.CenterVertically) {
        icon()
        Spacer(Modifier.width(8.dp))
        GText(title, 14.5.sp, FontWeight.ExtraBold, lineHeight = 18.sp, modifier = Modifier.weight(1f), maxLines = 1)
        Row(
            Modifier.clip(RoundedCornerShape(8.dp))
                .gClickable(role = Role.Button, onClick = onHowItWorks)
                .padding(horizontal = 4.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Filled.Info, contentDescription = null, tint = G.muted, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(3.dp))
            GText(tr("How it works"), 10.5.sp, FontWeight.SemiBold, color = G.muted, maxLines = 1)
            Icon(GIcons.ChevronRight, contentDescription = null, tint = G.muted, modifier = Modifier.size(14.dp))
        }
    }
    Spacer(Modifier.height(4.dp))
    GText(summary, 12.sp, color = G.cardMuted, lineHeight = 15.5.sp, modifier = Modifier.padding(start = 44.dp))
    }
}

/** Style 3: tappable row with chevron (Change Gmail / Decrypt old files). */
@Composable
private fun NavRow(title: String, summary: String, enabled: Boolean = true, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
            .gClickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            GText(title, 14.sp, FontWeight.Bold, color = if (enabled) G.text else G.muted)
            GText(summary, 11.5.sp, color = G.cardMuted, lineHeight = 14.5.sp)
        }
        Icon(GIcons.ChevronRight, contentDescription = null, tint = G.muted, modifier = Modifier.size(18.dp))
    }
}

private data class HowItWorks(val title: String, val risk: String, val danger: Boolean, val steps: List<String>, val whenToUse: String)

/** Style 3 "How it works" bottom sheet: risk, 1-2-3 steps, when to use. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HowItWorksSheet(info: HowItWorks, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = G.card) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                GText(info.title, 16.sp, FontWeight.ExtraBold, modifier = Modifier.weight(1f))
                Box(
                    Modifier.size(32.dp).clip(CircleShape).background(G.chip)
                        .gClickable(role = Role.Button, onClick = onDismiss),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(GIcons.X, contentDescription = tr("Close"), tint = G.text, modifier = Modifier.size(18.dp))
                }
            }
            RiskStrip(info.risk, danger = info.danger)
            info.steps.forEachIndexed { index, step ->
                Row(verticalAlignment = Alignment.Top) {
                    Box(
                        Modifier.size(22.dp).clip(CircleShape).background(G.inverseBox),
                        contentAlignment = Alignment.Center,
                    ) {
                        GText("${index + 1}", 12.sp, FontWeight.Bold, color = G.inverseOnBox)
                    }
                    Spacer(Modifier.width(10.dp))
                    GText(step, 13.sp, lineHeight = 17.sp, modifier = Modifier.weight(1f))
                }
            }
            GText(tr("When to use it"), 13.sp, FontWeight.Bold)
            GText(info.whenToUse, 12.sp, color = G.cardMuted, lineHeight = 16.sp)
            GButton(tr("Got it"), onClick = onDismiss)
        }
    }
}

@Composable
private fun Stepper(step: SetupStep) {
    val labels = listOf(tr("Gmail"), tr("Telegram"), tr("Authenticator"))
    val current = when (step) {
        SetupStep.GMAIL -> 0
        SetupStep.TELEGRAM -> 1
        SetupStep.AUTHENTICATOR -> 2
        SetupStep.DONE -> 3
    }
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            GText(
                if (current >= 3) tr("Done") else trf("Step %1\$s of 3", current + 1),
                12.sp, FontWeight.SemiBold, color = G.muted, modifier = Modifier.weight(1f),
            )
            if (current < 3) GText(labels[current], 12.sp, FontWeight.SemiBold, color = G.muted)
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            repeat(3) { index ->
                Box(
                    Modifier.weight(1f).height(5.dp).clip(CircleShape)
                        .background(if (index <= current) G.inverseBox else G.chip),
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Security screen (Style 3): App protection, Recovery, Hidden, Encrypt
// ---------------------------------------------------------------------------

data class SecurityUiState(
    val appLockEnabled: Boolean = false,
    val blockScreenshots: Boolean = false,
    val hiddenEnabled: Boolean = false,
    val hiddenFingerprintEnabled: Boolean = false,
    val encryptEnabled: Boolean = false,
    val encryptThumbnails: Boolean = false,
    val setupStatus: RecoverySetupStatus = RecoverySetupStatus(false, null),
    val encryptedOldFileCount: Int = 0,
    val decryptProgress: DecryptOldFilesProgress = DecryptOldFilesProgress(),
    val availability: RecoveryAvailability = UnavailableRecoveryBackend.availability,
    // App protection card rows (mockup 2026-12-19): Change App lock
    // PIN + Fingerprint (For App lock) live inside the card, never in
    // a generic "more options" group.
    val appLockOptionsVisible: Boolean = false,
    val appLockHasCredential: Boolean = false,
    val appLockBiometricAvailable: Boolean = false,
    val appLockBiometricEnabled: Boolean = false,
    /** Already-translated "PIN" / "password". */
    val appLockWord: String = "PIN",
    // Auto-lock row: title + value label from the caller (string
    // resources). Null hides the row. Shown once: under HIDDEN FILES
    // SECURITY when Hidden is on, else in App protection.
    val autoLockTitle: String? = null,
    val autoLockLabel: String? = null,
    // Encrypt card key-backup row; null title hides the row. There is
    // no Recovery code row: Hidden/Encrypt open via PIN / recovery setup.
    val passphraseTitle: String? = null,
    val passphraseSummary: String? = null,
)

@Composable
fun SecurityScreen(
    state: SecurityUiState,
    onBack: () -> Unit,
    onAppLockChange: (Boolean) -> Unit,
    onBlockScreenshotsChange: (Boolean) -> Unit,
    onSetupRecovery: () -> Unit,
    onOpenHidden: () -> Unit,
    onHiddenFingerprintChange: (Boolean) -> Unit,
    onForgotHiddenPassword: () -> Unit,
    /** Caller shows [EncryptWarningScreen] before actually turning it on. */
    onEncryptChangeRequest: (Boolean) -> Unit,
    onEncryptThumbnailsChange: (Boolean) -> Unit,
    onChangeRecoveryGmail: () -> Unit = {},
    onDecryptOldFiles: () -> Unit = {},
    onCancelDecrypt: () -> Unit = {},
    onRetryDecrypt: () -> Unit = {},
    onSetAppLockPin: () -> Unit = {},
    onChangeAppLockPin: () -> Unit = {},
    onAppLockFingerprintChange: (Boolean) -> Unit = {},
    onChangeHiddenPin: () -> Unit = {},
    onAutoLockClick: () -> Unit = {},
    onPassphraseClick: () -> Unit = {},
) {
    val backendAvailable = state.availability is RecoveryAvailability.Available
    val hiddenGate = RecoveryGate.decide(state.hiddenEnabled, state.setupStatus.complete, state.availability)
    val encryptGate = RecoveryGate.decide(state.encryptEnabled, state.setupStatus.complete, state.availability)
    var sheet by androidx.compose.runtime.remember { mutableStateOf<HowItWorks?>(null) }

    ScreenScaffold(tr("Security"), "", onBack, spacing = 9.dp) {
        // 1) App protection
        Card(padding = 11.dp) {
            Style3Header(
                icon = { IconBadge(GIcons.Lock, size = 36.dp) },
                title = tr("App protection"),
                summary = tr("Keep others out of the app."),
                onHowItWorks = {
                    sheet = HowItWorks(
                        title = tr("App protection"),
                        risk = tr("App lock does not lock Hidden files."),
                        danger = false,
                        steps = listOf(
                            tr("Turn on App lock and set a PIN or fingerprint."),
                            tr("Megh Drive asks for it every time the app opens."),
                            tr("Block screenshots also hides the app in recent apps."),
                        ),
                        whenToUse = tr("Use it if other people can touch your phone."),
                    )
                },
            )
            Spacer(Modifier.height(7.dp))
            RiskStrip(tr("App lock does not lock Hidden files."))
            Spacer(Modifier.height(7.dp))
            ToggleRow(
                title = tr("App lock"),
                body = tr("PIN or fingerprint"),
                checked = state.appLockEnabled,
                onChange = onAppLockChange,
            )
            if (state.appLockOptionsVisible) {
                Spacer(Modifier.height(7.dp))
                HorizontalDivider(color = G.innerBorder)
                Spacer(Modifier.height(7.dp))
                if (state.appLockHasCredential) {
                    NavRow(
                        title = trf("Change App lock %1\$s", state.appLockWord),
                        summary = trf("You'll need your current %1\$s", state.appLockWord),
                        onClick = onChangeAppLockPin,
                    )
                } else {
                    NavRow(
                        title = tr("Set a Megh Drive PIN"),
                        summary = tr("Use a PIN or password just for Megh Drive instead of the phone lock"),
                        onClick = onSetAppLockPin,
                    )
                }
                if (state.appLockHasCredential && state.appLockBiometricAvailable) {
                    Spacer(Modifier.height(7.dp))
                    HorizontalDivider(color = G.innerBorder)
                    Spacer(Modifier.height(7.dp))
                    ToggleRow(
                        title = tr("Fingerprint / face unlock"),
                        body = trf("For App lock · %1\$s always works too", state.appLockWord),
                        checked = state.appLockBiometricEnabled,
                        onChange = onAppLockFingerprintChange,
                    )
                }
                // Auto-lock sits under HIDDEN FILES SECURITY in the
                // mockup; with Hidden off it stays here so the option
                // never disappears for App-lock-only users.
                if (!state.hiddenEnabled &&
                    state.autoLockTitle != null && state.autoLockLabel != null
                ) {
                    Spacer(Modifier.height(7.dp))
                    HorizontalDivider(color = G.innerBorder)
                    Spacer(Modifier.height(7.dp))
                    NavRow(
                        title = state.autoLockTitle,
                        summary = state.autoLockLabel,
                        onClick = onAutoLockClick,
                    )
                }
            }
            Spacer(Modifier.height(7.dp))
            HorizontalDivider(color = G.innerBorder)
            Spacer(Modifier.height(7.dp))
            ToggleRow(
                title = tr("Block screenshots"),
                body = tr("Whole app · also hidden in recent apps"),
                checked = state.blockScreenshots,
                onChange = onBlockScreenshotsChange,
            )
        }

        // 2) Recovery setup (one setup for Hidden + Encrypt)
        Card(padding = 11.dp) {
            Style3Header(
                icon = { IconBadge(if (state.setupStatus.complete) GIcons.Check else GIcons.Shield, tint = if (state.setupStatus.complete) SuccessGreen else null, size = 36.dp) },
                title = tr("Recovery setup"),
                summary = if (state.setupStatus.complete) {
                    trf("Ready · %1\$s", state.setupStatus.maskedGmail ?: tr("Gmail verified"))
                } else {
                    tr("Needed before Hidden files or Encrypt.")
                },
                onHowItWorks = {
                    sheet = HowItWorks(
                        title = tr("Recovery setup"),
                        risk = tr("Lose Gmail, Telegram or Authenticator = no recovery."),
                        danger = true,
                        steps = listOf(
                            tr("Verify your Gmail with a 6-digit code."),
                            tr("Verify Telegram with a code from the Megh Drive bot."),
                            tr("Add Megh Drive to your Authenticator app."),
                        ),
                        whenToUse = tr("Set it up once. It protects Hidden files and encrypted uploads, and helps if you forget your PIN."),
                    )
                },
            )
            Spacer(Modifier.height(7.dp))
            RiskStrip(tr("Lose Gmail, Telegram or Authenticator = no recovery."), danger = true)
            Spacer(Modifier.height(7.dp))
            if (state.setupStatus.complete) {
                NavRow(
                    title = tr("Change recovery Gmail"),
                    summary = tr("Verify first, then wait 24 hours"),
                    onClick = onChangeRecoveryGmail,
                )
            } else {
                if (state.hiddenEnabled || state.encryptEnabled) {
                    GText(
                        tr("Your current protection keeps working until setup is done."),
                        11.5.sp, color = G.cardMuted, lineHeight = 14.5.sp,
                    )
                    Spacer(Modifier.height(7.dp))
                }
                GButton(
                    text = if (backendAvailable) tr("Set up recovery") else tr("Recovery setup not available yet"),
                    enabled = backendAvailable,
                    onClick = onSetupRecovery,
                )
            }
        }
        if (!backendAvailable) {
            UnavailableBanner((state.availability as RecoveryAvailability.Unavailable).userMessage)
        }

        // 3) Hidden files (own PIN + fingerprint, separate from App lock)
        Card(padding = 11.dp) {
            Style3Header(
                icon = { IconBadge(Icons.Filled.VisibilityOff, innerBlue = true, size = 36.dp) },
                title = tr("Hidden files"),
                summary = tr("Only selected files, locked separately."),
                onHowItWorks = {
                    sheet = HowItWorks(
                        title = tr("Hidden files"),
                        risk = tr("Forgot PIN? Verify all 3 + wait 24 hours."),
                        danger = false,
                        steps = listOf(
                            tr("Choose the files you want to hide."),
                            tr("They lock with their own PIN, separate from App lock."),
                            tr("In Telegram they show as unreadable locked files."),
                        ),
                        whenToUse = tr("Use it for private photos, videos and documents."),
                    )
                },
            )
            Spacer(Modifier.height(7.dp))
            RiskStrip(tr("Forgot PIN? Verify all 3 + wait 24 hours."))
            Spacer(Modifier.height(7.dp))
            if (state.hiddenEnabled) {
                GButton(tr("Open Hidden files"), onClick = onOpenHidden)
                Spacer(Modifier.height(8.dp))
                SecondaryButton(tr("Forgot Hidden password?"), onClick = onForgotHiddenPassword)
                Spacer(Modifier.height(12.dp))
                GText(
                    tr("Hidden files security").uppercase(),
                    11.sp, FontWeight.Bold, color = G.muted, letterSpacing = 1.2.sp,
                )
                Spacer(Modifier.height(7.dp))
                NavRow(
                    title = tr("Change Hidden PIN"),
                    summary = tr("You'll need your current Hidden PIN"),
                    onClick = onChangeHiddenPin,
                )
                Spacer(Modifier.height(7.dp))
                HorizontalDivider(color = G.innerBorder)
                Spacer(Modifier.height(7.dp))
                ToggleRow(
                    title = tr("Hidden fingerprint / face unlock"),
                    body = tr("For Hidden files · PIN always works too"),
                    checked = state.hiddenFingerprintEnabled,
                    onChange = onHiddenFingerprintChange,
                )
                if (state.autoLockTitle != null && state.autoLockLabel != null) {
                    Spacer(Modifier.height(7.dp))
                    HorizontalDivider(color = G.innerBorder)
                    Spacer(Modifier.height(7.dp))
                    NavRow(
                        title = state.autoLockTitle,
                        summary = state.autoLockLabel,
                        onClick = onAutoLockClick,
                    )
                }
            } else {
                GButton(
                    text = when (hiddenGate) {
                        RecoveryGateDecision.BACKEND_UNAVAILABLE -> tr("Not available yet")
                        RecoveryGateDecision.SETUP_REQUIRED -> tr("Set up recovery to continue")
                        else -> tr("Open Hidden files")
                    },
                    enabled = hiddenGate == RecoveryGateDecision.ALLOWED ||
                        hiddenGate == RecoveryGateDecision.SETUP_REQUIRED,
                    onClick = {
                        if (hiddenGate == RecoveryGateDecision.SETUP_REQUIRED) {
                            onSetupRecovery()
                        } else {
                            onOpenHidden()
                        }
                    },
                )
            }
        }

        // 4) Encrypt all new files — Advanced
        Card(padding = 11.dp) {
            Style3Header(
                icon = { IconBadge(GIcons.Cloud, size = 36.dp) },
                title = tr("Encrypt all new files"),
                summary = tr("Advanced · Locked before Telegram."),
                onHowItWorks = {
                    sheet = HowItWorks(
                        title = tr("Encrypt all new files"),
                        risk = tr("NOT open in Telegram — Megh Drive only."),
                        danger = true,
                        steps = listOf(
                            tr("Every new upload is locked before it reaches Telegram."),
                            tr("Telegram sees a locked file it cannot open."),
                            tr("Open these files only inside Megh Drive."),
                        ),
                        whenToUse = tr("Use it only if you want every new cloud file locked. Old files do not change."),
                    )
                },
            )
            Spacer(Modifier.height(7.dp))
            RiskStrip(tr("NOT open in Telegram — Megh Drive only."), danger = true)
            Spacer(Modifier.height(7.dp))
            ToggleRow(
                title = tr("Encrypt new uploads"),
                body = when {
                    state.encryptEnabled -> tr("Every new cloud file")
                    encryptGate == RecoveryGateDecision.BACKEND_UNAVAILABLE -> tr("Not available yet")
                    encryptGate == RecoveryGateDecision.SETUP_REQUIRED -> tr("Finish recovery setup first")
                    else -> tr("You will see a warning first")
                },
                checked = state.encryptEnabled,
                enabled = state.encryptEnabled ||
                    encryptGate == RecoveryGateDecision.ALLOWED ||
                    encryptGate == RecoveryGateDecision.SETUP_REQUIRED,
                onChange = { wanted ->
                    if (wanted && encryptGate == RecoveryGateDecision.SETUP_REQUIRED) {
                        onSetupRecovery()
                    } else {
                        onEncryptChangeRequest(wanted)
                    }
                },
            )
            Spacer(Modifier.height(7.dp))
            ToggleRow(
                title = tr("Encrypt thumbnails"),
                body = tr("Protect image previews too"),
                checked = state.encryptThumbnails,
                enabled = state.encryptEnabled,
                onChange = onEncryptThumbnailsChange,
            )
            if (state.passphraseTitle != null && state.passphraseSummary != null) {
                Spacer(Modifier.height(7.dp))
                HorizontalDivider(color = G.innerBorder)
                Spacer(Modifier.height(7.dp))
                NavRow(
                    title = state.passphraseTitle,
                    summary = state.passphraseSummary,
                    onClick = onPassphraseClick,
                )
            }
            val progress = state.decryptProgress
            // Decrypt old files only appears when old encrypted files
            // actually exist (or a decrypt run is in progress/finished);
            // otherwise the row stays hidden, no greyed placeholder.
            if (state.encryptedOldFileCount > 0 || progress.running || progress.total > 0) {
                Spacer(Modifier.height(7.dp))
                HorizontalDivider(color = G.innerBorder)
                Spacer(Modifier.height(6.dp))
                NavRow(
                    title = trf("Decrypt old files (%1\$s)", state.encryptedOldFileCount),
                    summary = tr("Verify first, then open in Telegram again"),
                    enabled = state.encryptedOldFileCount > 0 &&
                        !progress.running &&
                        progress.failed == 0 && !progress.cancelled,
                    onClick = onDecryptOldFiles,
                )
            }
            if (progress.running || progress.total > 0) {
                Spacer(Modifier.height(7.dp))
                Box(
                    Modifier.fillMaxWidth().height(10.dp).clip(CircleShape).background(G.chip),
                ) {
                    if (progress.fraction > 0f) {
                        Box(
                            Modifier.fillMaxWidth(progress.fraction).height(10.dp)
                                .clip(CircleShape).background(G.inverseBox),
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                GText(
                    buildString {
                        append(trf("%1\$s of %2\$s decrypted", progress.completed, progress.total))
                        if (progress.failed > 0) append(trf(" · %1\$s failed (locked original kept)", progress.failed))
                        if (progress.cancelled) append(tr(" · cancelled"))
                        progress.currentFileName?.let { append("\n" + trf("Now: %1\$s", it)) }
                    },
                    12.sp,
                    color = G.cardMuted,
                    lineHeight = 16.sp,
                )
            }
            Spacer(Modifier.height(7.dp))
            if (progress.running) {
                SecondaryButton(tr("Cancel decrypt"), onClick = onCancelDecrypt)
            } else if (progress.failed > 0 || progress.cancelled) {
                GButton(tr("Retry decrypt"), onClick = onRetryDecrypt)
            }
        }
    }
    sheet?.let { info -> HowItWorksSheet(info) { sheet = null } }
}

// ---------------------------------------------------------------------------
// Encrypt warning ("I understand" gate)
// ---------------------------------------------------------------------------

@Composable
fun EncryptWarningScreen(
    setupComplete: Boolean,
    onBack: () -> Unit,
    onCancel: () -> Unit,
    onTurnOnEncryption: () -> Unit,
) {
    var understood by remember { mutableStateOf(false) }
    ScreenScaffold(tr("Encrypt all new files"), "", onBack) {
        Card {
            CardHeader(
                icon = { IconBadge(GIcons.Check) },
                title = if (setupComplete) tr("Recovery setup complete") else tr("Recovery setup needed"),
                body = if (setupComplete) {
                    tr("You do not need to set it up again.")
                } else {
                    tr("Finish recovery setup before turning this on.")
                },
            )
        }

        GCard(
            modifier = Modifier.fillMaxWidth(),
            padding = PaddingValues(14.dp),
            background = G.GoldSoft,
            borderColor = AmberBorder,
        ) {
            Row(verticalAlignment = Alignment.Top) {
                Box(
                    Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(if (G.isDark) AmberBorder else Color(0xFFB77900)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Filled.WarningAmber,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(23.dp),
                    )
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    GText(
                        tr("ADVANCED"),
                        11.5.sp,
                        FontWeight.Bold,
                        color = if (G.isDark) AmberBorder else AmberInk,
                    )
                    GText(
                        tr("Files will no longer open in Telegram"),
                        18.sp,
                        FontWeight.ExtraBold,
                        lineHeight = 20.sp,
                    )
                }
            }
            Spacer(Modifier.height(11.dp))
            GText(
                tr("Every new file is locked before Telegram. Open it only in ") +
                    tr("Megh Drive. You can turn this off later and decrypt old files."),
                13.sp,
                lineHeight = 18.sp,
            )
            Spacer(Modifier.height(11.dp))
            HorizontalDivider(color = AmberBorder.copy(alpha = 0.6f))
            Spacer(Modifier.height(11.dp))
            RiskStrip(tr("Old files will not change. New uploads only."))
            Spacer(Modifier.height(11.dp))
            GText(tr("•  In Telegram"), 14.sp, FontWeight.Bold)
            GText(
                tr("Locked file only — it will not open."),
                13.sp,
                color = G.cardMuted,
                modifier = Modifier.padding(start = 16.dp),
            )
            Spacer(Modifier.height(8.dp))
            GText(tr("•  In Megh Drive"), 14.sp, FontWeight.Bold)
            GText(
                tr("Opens normally after you unlock it."),
                13.sp,
                color = G.cardMuted,
                modifier = Modifier.padding(start = 16.dp),
            )
        }

        Card {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .gClickable(role = Role.Checkbox) { understood = !understood }
                    .padding(vertical = 4.dp),
            ) {
                Checkbox(
                    checked = understood,
                    onCheckedChange = { understood = it },
                    colors = gCheckboxColors(),
                )
                Spacer(Modifier.width(6.dp))
                Column {
                    GText(tr("I understand"), 14.sp, FontWeight.Bold)
                    GText(tr("Tick this to continue."), 12.sp, color = G.cardMuted)
                }
            }
        }

        GButton(
            text = tr("Turn on encryption"),
            enabled = understood && setupComplete,
            onClick = onTurnOnEncryption,
        )
        SecondaryButton(tr("Cancel"), onClick = onCancel)
        GText(
            tr("Encryption stays off until you confirm."),
            12.sp,
            color = G.muted,
            modifier = Modifier.fillMaxWidth(),
            align = TextAlign.Center,
        )
    }
}

// ---------------------------------------------------------------------------
// Recovery setup: Step 1 Gmail, Step 2 Telegram, Step 3 Authenticator
// ---------------------------------------------------------------------------

@Composable
fun RecoverySetupScreen(
    backend: RecoveryBackend = UnavailableRecoveryBackend,
    onBack: () -> Unit,
    onComplete: (RecoverySetupStatus) -> Unit,
    /** Trapped old vault: open the restore-with-recovery-code flow. */
    onRestoreOldVault: (() -> Unit)? = null,
) {
    val scope = rememberCoroutineScope()
    val now = rememberNowTicking()
    var state by remember { mutableStateOf(SetupState()) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    var gmail by remember { mutableStateOf("") }
    var gmailCode by remember { mutableStateOf("") }
    var gmailSentAt by remember { mutableStateOf<Long?>(null) }
    var gmailLinkSent by remember { mutableStateOf(false) }
    var gmailLinkVerified by remember { mutableStateOf(false) }

    var telegramCode by remember { mutableStateOf("") }
    var telegramSentAt by remember { mutableStateOf<Long?>(null) }

    var enrollment by remember { mutableStateOf<TotpEnrollment?>(null) }
    // Preflight runs before any code is sent: an old unrestored Hidden
    // vault cannot be escrowed, so setup must not start (it used to
    // fail only at the last step and loop forever).
    var preflight by remember {
        mutableStateOf<RecoveryPreflight>(RecoveryPreflight.Checking)
    }
    var completedStatus by remember { mutableStateOf<RecoverySetupStatus?>(null) }
    var resetUnderstood by remember { mutableStateOf(false) }
    var confirmReset by remember { mutableStateOf(false) }
    var authenticatorCode by remember { mutableStateOf("") }
    var qrEnlarged by remember { mutableStateOf(false) }
    var showIntro by remember { mutableStateOf(true) }

    val backendAvailable = backend.availability is RecoveryAvailability.Available

    fun run(block: suspend () -> Unit) {
        if (busy) return
        busy = true
        error = null
        scope.launch {
            try {
                block()
            } catch (e: Exception) {
                error = e.message ?: tr("Something went wrong. Please try again.")
            } finally {
                busy = false
            }
        }
    }

    LaunchedEffect(Unit) {
        if (backendAvailable) {
            preflight = runCatching { backend.preflightRecoverySetup() }
                .getOrElse {
                    RecoveryPreflight.Failed(
                        it.message ?: tr("Couldn't check your Telegram storage completely. Try again on a better connection.")
                    )
                }
        }
    }

    // Fetch Authenticator enrollment only when step 3 is reached. The
    // secret lives in memory for this screen only; never persisted.
    LaunchedEffect(state.step) {
        if (state.step == SetupStep.AUTHENTICATOR && enrollment == null && backendAvailable) {
            run {
                enrollment = backend.beginAuthenticatorEnrollment(MaskedGmail.mask(gmail))
            }
        }
    }

    if (qrEnlarged && enrollment != null) {
        QrLargeScreen(
            enrollment = enrollment!!,
            onClose = { qrEnlarged = false },
        )
        return
    }

    ScreenScaffold(tr("Recovery setup"), "", onBack) {
        if (showIntro && state.step == SetupStep.GMAIL &&
            preflight !is RecoveryPreflight.Ready && backendAvailable
        ) {
            when (val pf = preflight) {
                is RecoveryPreflight.Checking -> Card {
                    CardHeader(
                        icon = { IconBadge(GIcons.Shield) },
                        title = tr("Checking Hidden files…"),
                        body = tr("One moment — checking before setup starts."),
                    )
                    Spacer(Modifier.height(12.dp))
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = G.text)
                    }
                }
                is RecoveryPreflight.OldVault -> Card {
                    CardHeader(
                        icon = { IconBadge(Icons.Filled.WarningAmber, tint = G.Danger) },
                        title = tr("Old Hidden files found"),
                        body = tr("An old Hidden vault exists for this Telegram account, but it is not set up on this phone. Recovery setup cannot finish until you restore it or reset it."),
                    )
                    Spacer(Modifier.height(11.dp))
                    RiskStrip(
                        tr("Restore keeps your old hidden files. Reset deletes them forever — they cannot be recovered."),
                        danger = true,
                    )
                    Spacer(Modifier.height(12.dp))
                    if (onRestoreOldVault != null) {
                        GButton(tr("Restore with recovery code")) { onRestoreOldVault() }
                        Spacer(Modifier.height(10.dp))
                    } else {
                        GText(
                            tr("To restore, open Hidden files and use your recovery code."),
                            12.5.sp, color = G.cardMuted, lineHeight = 17.sp,
                        )
                        Spacer(Modifier.height(10.dp))
                    }
                    if (!confirmReset) {
                        SecondaryButton(tr("Reset old Hidden vault")) {
                            confirmReset = true
                        }
                    } else {
                        RiskStrip(
                            tr("Reset deletes the old Hidden vault and every file hidden in it, forever. This cannot be undone."),
                            danger = true,
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(
                            Modifier.fillMaxWidth()
                                .gClickable(role = Role.Checkbox) {
                                    resetUnderstood = !resetUnderstood
                                }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(
                                checked = resetUnderstood,
                                onCheckedChange = { resetUnderstood = it },
                                colors = gCheckboxColors(),
                            )
                            Spacer(Modifier.width(6.dp))
                            GText(
                                tr("I understand my old hidden files will be deleted forever."),
                                13.sp, modifier = Modifier.weight(1f),
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        GButton(
                            text = tr("Delete old vault and continue"),
                            enabled = resetUnderstood && !busy,
                            onClick = {
                                run {
                                    backend.resetOldHiddenVault()
                                    confirmReset = false
                                    resetUnderstood = false
                                    preflight = backend.preflightRecoverySetup()
                                }
                            },
                        )
                        Spacer(Modifier.height(10.dp))
                        SecondaryButton(tr("Cancel")) {
                            confirmReset = false
                            resetUnderstood = false
                        }
                    }
                    ErrorText(error)
                }
                is RecoveryPreflight.Locked -> Card {
                    CardHeader(
                        icon = { IconBadge(GIcons.Shield) },
                        title = tr("Unlock Hidden files first"),
                        body = pf.message,
                    )
                }
                is RecoveryPreflight.Failed -> Card {
                    CardHeader(
                        icon = { IconBadge(Icons.Filled.WarningAmber, tint = G.Danger) },
                        title = tr("Setup cannot start yet"),
                        body = pf.message,
                    )
                    Spacer(Modifier.height(12.dp))
                    GButton(tr("Try again"), enabled = !busy) {
                        run { preflight = backend.preflightRecoverySetup() }
                    }
                    ErrorText(error)
                }
                is RecoveryPreflight.AlreadyComplete -> Card {
                    CardHeader(
                        icon = { IconBadge(GIcons.Check) },
                        title = tr("Recovery is already set up"),
                        body = tr("You do not need to set it up again."),
                    )
                    Spacer(Modifier.height(12.dp))
                    GButton(tr("Done")) { onComplete(pf.status) }
                }
                is RecoveryPreflight.Ready -> Unit
            }
            return@ScreenScaffold
        }
        if (showIntro && state.step == SetupStep.GMAIL) {
            Card {
                CardHeader(
                    icon = { IconBadge(GIcons.Shield) },
                    title = tr("Protect your private files"),
                    body = tr("One setup for Hidden files and Encrypt."),
                )
                Spacer(Modifier.height(11.dp))
                listOf(
                    tr("Gmail") to tr("We email you a 6-digit code."),
                    tr("Telegram") to tr("The Megh Drive bot sends a code."),
                    tr("Authenticator") to tr("Your app makes a new code every 30 seconds."),
                ).forEachIndexed { index, (name, body) ->
                    Row(verticalAlignment = Alignment.Top) {
                        Box(
                            Modifier.size(22.dp).clip(CircleShape).background(G.inverseBox),
                            contentAlignment = Alignment.Center,
                        ) {
                            GText("${index + 1}", 12.sp, FontWeight.Bold, color = G.inverseOnBox)
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            GText(name, 14.sp, FontWeight.Bold)
                            GText(body, 11.5.sp, color = G.cardMuted, lineHeight = 14.5.sp)
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                }
                RiskStrip(tr("Lose Gmail, Telegram or Authenticator = no recovery."), danger = true)
            }
            if (!backendAvailable) {
                UnavailableBanner((backend.availability as RecoveryAvailability.Unavailable).userMessage)
            }
            GButton(
                text = tr("Start setup"),
                enabled = backendAvailable,
                onClick = { showIntro = false },
            )
            return@ScreenScaffold
        }
        Stepper(state.step)
        if (!backendAvailable) {
            UnavailableBanner((backend.availability as RecoveryAvailability.Unavailable).userMessage)
        }

        when (state.step) {
            SetupStep.GMAIL -> Card {
                CardHeader(
                    icon = { IconBadge(Icons.Filled.Email) },
                    title = tr("Verify your Gmail"),
                    body = tr("We will email you a 6-digit code."),
                )
                Spacer(Modifier.height(12.dp))
                GText(tr("Your Gmail"), 12.sp, FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = gmail,
                    onValueChange = { gmail = it.trim() },
                    placeholder = { GText("yourname@gmail.com", 14.sp, color = G.muted) },
                    singleLine = true,
                    enabled = !busy && gmailSentAt == null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    colors = gTextFieldColors(),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(11.dp))
                GButton(
                    text = tr("Send code"),
                    enabled = backendAvailable && !busy &&
                        MaskedGmail.isPlausibleGmail(gmail) &&
                        ResendCooldown.canResend(gmailSentAt, now),
                    onClick = {
                        run {
                            backend.sendGmailCode(gmail, RecoveryPurpose.SETUP)
                            gmailSentAt = System.currentTimeMillis()
                            gmailCode = ""
                        }
                    },
                )
                if (gmailSentAt != null) {
                    Spacer(Modifier.height(12.dp))
                    HorizontalDivider(color = G.innerBorder)
                    Spacer(Modifier.height(12.dp))
                    CodeSentLine(tr("Code sent"))
                    val urlOpener = LocalUrlOpener.current
                    GmailSpamHelp(backend.gmailOtpSenderLabel) {
                        urlOpener.open("https://mail.google.com/mail/u/0/#search/Megh%20Drive%20recovery%20code")
                    }
                    Spacer(Modifier.height(11.dp))
                    GText(tr("Enter the 6-digit code"), 13.sp, FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    OtpBoxes(gmailCode, enabled = !busy) { gmailCode = it }
                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val remaining = ResendCooldown.remainingMs(gmailSentAt, now)
                        if (remaining > 0) {
                            GText(
                                trf("Resend code in %1\$s", ResendCooldown.format(remaining)),
                                12.sp,
                                color = G.cardMuted,
                                modifier = Modifier.weight(1f),
                            )
                        } else {
                            GText(
                                tr("Resend code"),
                                12.sp,
                                FontWeight.Bold,
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(8.dp))
                                    .gClickable(role = Role.Button) {
                                        run {
                                            backend.sendGmailCode(gmail, RecoveryPurpose.SETUP)
                                            gmailSentAt = System.currentTimeMillis()
                                            gmailCode = ""
                                        }
                                    }
                                    .padding(vertical = 4.dp),
                            )
                        }
                        GText(
                            tr("Change Gmail"),
                            12.sp,
                            FontWeight.Bold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .gClickable(role = Role.Button) {
                                    state = state.onGmailChanged()
                                    gmailSentAt = null
                                    gmailCode = ""
                                    gmailLinkSent = false
                                    gmailLinkVerified = false
                                    error = null
                                }
                                .padding(4.dp),
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    GButton(
                        text = tr("Verify Gmail"),
                        enabled = backendAvailable && !busy && OtpEntry.isComplete(gmailCode),
                        onClick = {
                            run {
                                backend.verifyGmailCode(gmail, gmailCode, RecoveryPurpose.SETUP)
                                state = state.onGmailVerified()
                            }
                        },
                    )
                    GmailLinkBackup(
                        linkSent = gmailLinkSent,
                        linkVerified = gmailLinkVerified,
                        enabled = backendAvailable && !busy,
                        onSendLink = {
                            run {
                                backend.sendGmailVerificationLink(gmail, RecoveryPurpose.SETUP)
                                gmailLinkSent = true
                            }
                        },
                        onCheckLink = {
                            run {
                                gmailLinkVerified = backend.checkGmailLinkVerified(RecoveryPurpose.SETUP)
                                if (gmailLinkVerified) state = state.onGmailVerified()
                                else error = tr("Link not verified yet. Open it in Gmail and return to Megh Drive.")
                            }
                        },
                    )
                }
                ErrorText(error)
            }

            SetupStep.TELEGRAM -> Card {
                val telegramOpener = LocalTelegramLinkOpener.current
                val bot = backend.telegramBotUsername
                CardHeader(
                    icon = { TelegramBadge() },
                    title = tr("Verify Telegram"),
                    body = tr("Open the bot, tap Start, then come back."),
                )
                Spacer(Modifier.height(12.dp))
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (G.isDark) Color(0xFF171A1F) else Color.White)
                        .border(1.dp, G.innerBorder, RoundedCornerShape(14.dp))
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    GText(tr("Bot"), 13.sp, color = G.cardMuted, modifier = Modifier.weight(1f))
                    GText(
                        if (bot != null) "@$bot" else tr("Not available yet"),
                        14.sp,
                        FontWeight.Bold,
                    )
                }
                Spacer(Modifier.height(11.dp))
                GButton(
                    text = tr("Open Telegram bot"),
                    color = TelegramBlue,
                    textColor = Color.White,
                    enabled = bot != null && !busy,
                    onClick = {
                        // Bind link from enrollment; plain bot link does
                        // not bind the account to this setup session.
                        val link = backend.telegramBotDeepLink
                            ?: bot?.let { "https://t.me/$it" }
                        if (link != null) telegramOpener.open(link)
                    },
                )
                Spacer(Modifier.height(10.dp))
                GButton(
                    text = tr("Send Telegram code"),
                    enabled = backendAvailable && bot != null && !busy &&
                        ResendCooldown.canResend(telegramSentAt, now),
                    onClick = {
                        run {
                            backend.sendTelegramCode(RecoveryPurpose.SETUP)
                            telegramSentAt = System.currentTimeMillis()
                            telegramCode = ""
                        }
                    },
                )
                if (telegramSentAt != null) {
                    Spacer(Modifier.height(12.dp))
                    HorizontalDivider(color = G.innerBorder)
                    Spacer(Modifier.height(12.dp))
                    CodeSentLine(tr("Code sent to your Telegram."))
                    Spacer(Modifier.height(11.dp))
                    GText(tr("Enter the 6-digit code"), 13.sp, FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    OtpBoxes(telegramCode, enabled = !busy) { telegramCode = it }
                    Spacer(Modifier.height(10.dp))
                    val remaining = ResendCooldown.remainingMs(telegramSentAt, now)
                    if (remaining > 0) {
                        GText(
                            trf("Resend code in %1\$s", ResendCooldown.format(remaining)),
                            12.sp,
                            color = G.cardMuted,
                        )
                    } else {
                        GText(
                            tr("Resend code"),
                            12.sp,
                            FontWeight.Bold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .gClickable(role = Role.Button) {
                                    run {
                                        backend.sendTelegramCode(RecoveryPurpose.SETUP)
                                        telegramSentAt = System.currentTimeMillis()
                                        telegramCode = ""
                                    }
                                }
                                .padding(vertical = 4.dp),
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    GButton(
                        text = tr("Verify Telegram"),
                        enabled = backendAvailable && !busy && OtpEntry.isComplete(telegramCode),
                        onClick = {
                            run {
                                backend.verifyTelegramCode(telegramCode, RecoveryPurpose.SETUP)
                                state = state.onTelegramVerified()
                            }
                        },
                    )
                }
                ErrorText(error)
            }

            SetupStep.AUTHENTICATOR -> Card {
                CardHeader(
                    icon = { IconBadge(Icons.Filled.Fingerprint) },
                    title = tr("Authenticator app"),
                    body = trf("Scan the QR, or copy the setup key. Account: %1\$s", MaskedGmail.mask(gmail)),
                )
                Spacer(Modifier.height(12.dp))
                val current = enrollment
                if (current == null) {
                    if (busy) {
                        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = G.text)
                        }
                    } else {
                        GText(
                            if (backendAvailable) {
                                tr("Could not load the setup key.")
                            } else {
                                tr("Authenticator setup is not available yet.")
                            },
                            13.sp,
                            color = G.cardMuted,
                            lineHeight = 18.sp,
                        )
                        if (backendAvailable) {
                            Spacer(Modifier.height(12.dp))
                            SecondaryButton(tr("Try again")) {
                                run {
                                    enrollment = backend.beginAuthenticatorEnrollment(
                                        MaskedGmail.mask(gmail),
                                    )
                                }
                            }
                        }
                    }
                } else {
                    AuthenticatorKeyBlock(
                        enrollment = current,
                        onEnlargeQr = { qrEnlarged = true },
                        onError = { error = it },
                    )
                    Spacer(Modifier.height(12.dp))
                    GText(tr("Enter the 6-digit Authenticator code"), 13.sp, FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    OtpBoxes(authenticatorCode, enabled = !busy) { authenticatorCode = it }
                    Spacer(Modifier.height(11.dp))
                    GButton(
                        text = tr("Verify & finish"),
                        enabled = backendAvailable && !busy &&
                            OtpEntry.isComplete(authenticatorCode),
                        onClick = {
                            if (!busy) {
                            busy = true
                            error = null
                            scope.launch {
                                try {
                                    backend.verifyAuthenticatorCode(
                                        authenticatorCode,
                                        RecoveryPurpose.SETUP,
                                    )
                                    completedStatus = backend.completeSetup()
                                    state = state.onAuthenticatorVerified()
                                } catch (e: Exception) {
                                    // Stay here, clearly not finished: setup
                                    // is complete only on the Done screen.
                                    error = tr("Setup is not finished yet.") + " " +
                                        (e.message ?: tr("Something went wrong. Please try again."))
                                } finally {
                                    busy = false
                                }
                            }
                            }
                        },
                    )
                }
                ErrorText(error)
            }

            SetupStep.DONE -> Card {
                CardHeader(
                    icon = { IconBadge(GIcons.Check, tint = SuccessGreen) },
                    title = tr("Recovery setup complete"),
                    body = trf("Ready · %1\$s", MaskedGmail.mask(gmail)),
                )
                Spacer(Modifier.height(12.dp))
                listOf(tr("Gmail verified"), tr("Telegram verified"), tr("Authenticator verified")).forEach {
                    CodeSentLine(it)
                    Spacer(Modifier.height(8.dp))
                }
                RiskStrip(tr("Lose Gmail, Telegram or Authenticator = no recovery."), danger = true)
                Spacer(Modifier.height(12.dp))
                GButton(tr("Done")) {
                    val done = completedStatus
                    if (done != null) onComplete(done) else onBack()
                }
            }
        }

        if (state.step != SetupStep.DONE) {
            RiskStrip(tr("Keep all three safe. Lose one = no recovery."), danger = true)
        }
        GText(
            when (state.step) {
                SetupStep.GMAIL ->
                    tr("Use a Gmail account only you can open. You will need it again for recovery.")
                SetupStep.TELEGRAM ->
                    tr("The bot can send the code only after you tap Start.")
                else ->
                    tr("Never share the setup key or QR code with anyone.")
            },
            12.sp,
            color = G.muted,
            modifier = Modifier.fillMaxWidth(),
            align = TextAlign.Center,
        )
    }
}

/** QR + manual setup key + Copy + Open Authenticator (shared by step 3). */
@Composable
private fun AuthenticatorKeyBlock(
    enrollment: TotpEnrollment,
    onEnlargeQr: () -> Unit,
    onError: (String) -> Unit,
) {
    val copier = LocalTextCopier.current
    val urlOpener = LocalUrlOpener.current
    var copied by remember { mutableStateOf(false) }

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier
                .clip(RoundedCornerShape(18.dp))
                .background(Color.White)
                .border(1.dp, G.innerBorder, RoundedCornerShape(18.dp))
                .gClickable(role = Role.Button, onClick = onEnlargeQr)
                .padding(14.dp),
        ) {
            QrCode(enrollment.otpauthUri, size = 170.dp)
        }
        Spacer(Modifier.height(10.dp))
        Box(
            Modifier
                .clip(CircleShape)
                .background(G.chip)
                .border(1.dp, G.innerBorder, CircleShape)
                .gClickable(role = Role.Button, onClick = onEnlargeQr)
                .padding(horizontal = 14.dp, vertical = 7.dp),
        ) {
            GText(tr("Tap QR to enlarge"), 12.sp, FontWeight.SemiBold, maxLines = 1)
        }
    }
    Spacer(Modifier.height(14.dp))
    GText(tr("Using the same phone?"), 14.5.sp, FontWeight.Bold)
    GText(
        tr("Copy this setup key and paste it into your Authenticator app."),
        12.sp,
        color = G.cardMuted,
        lineHeight = 16.sp,
    )
    Spacer(Modifier.height(12.dp))
    SetupKeyRow(
        enrollment = enrollment,
        copied = copied,
        onCopy = {
            copier.copy(enrollment.secretBase32)
            copied = true
        },
    )
    Spacer(Modifier.height(12.dp))
    SecondaryButton(tr("Open Authenticator app")) {
        try {
            val opener = urlOpener
            opener.open(enrollment.otpauthUri)
        } catch (e: Exception) {
            onError(
                tr("No Authenticator app found. Copy the setup key and paste it into your Authenticator app."),
            )
        }
    }
    Spacer(Modifier.height(12.dp))
    GText(
        tr("Never share this setup key with anyone."),
        13.sp,
        FontWeight.Bold,
        color = if (G.isDark) AmberBorder else Color(0xFFD96C00),
        modifier = Modifier.fillMaxWidth(),
        align = TextAlign.Center,
    )
}

@Composable
private fun SetupKeyRow(
    enrollment: TotpEnrollment,
    copied: Boolean,
    onCopy: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(if (G.isDark) Color(0xFF171A1F) else Color.White)
            .border(1.dp, G.innerBorder, RoundedCornerShape(14.dp))
            .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Masked on screen; Copy puts the full key on the clipboard.
        androidx.compose.material3.Text(
            text = Totp.maskedSetupKey(enrollment.secretBase32),
            style = TextStyle(
                fontFamily = FontFamily.Monospace,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = G.text,
            ),
            modifier = Modifier.weight(1f),
            maxLines = 1,
        )
        Box(
            Modifier
                .clip(RoundedCornerShape(12.dp))
                .background(G.inverseBox)
                .gClickable(role = Role.Button, onClick = onCopy)
                .padding(horizontal = 16.dp, vertical = 10.dp),
        ) {
            GText(
                if (copied) tr("Copied") else tr("Copy key"),
                13.sp,
                FontWeight.Bold,
                color = G.inverseOnBox,
                maxLines = 1,
            )
        }
    }
}

/** Full-screen large QR (tap QR to enlarge), with setup key below. */
@Composable
private fun QrLargeScreen(enrollment: TotpEnrollment, onClose: () -> Unit) {
    val copier = LocalTextCopier.current
    val urlOpener = LocalUrlOpener.current
    var copied by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    ScreenScaffold(
        tr("Scan QR code"),
        tr("Use Google Authenticator or Authy on another phone."),
        onBack = onClose,
        backIcon = GIcons.X,
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(Color.White)
                .border(1.dp, G.innerBorder, RoundedCornerShape(22.dp))
                .padding(14.dp),
            contentAlignment = Alignment.Center,
        ) {
            QrCode(enrollment.otpauthUri, size = 300.dp)
        }
        GText(
            tr("Keep this QR code private. Anyone who scans it can make your ") +
                tr("Authenticator codes."),
            14.sp,
            FontWeight.SemiBold,
            lineHeight = 18.sp,
            modifier = Modifier.fillMaxWidth(),
            align = TextAlign.Center,
        )
        GText(tr("On the same phone, use the setup key:"), 13.sp, FontWeight.Bold)
        SetupKeyRow(enrollment, copied) {
            copier.copy(enrollment.secretBase32)
            copied = true
        }
        SecondaryButton(tr("Open Authenticator app")) {
            try {
                val opener = urlOpener
            opener.open(enrollment.otpauthUri)
            } catch (e: Exception) {
                error = tr("No Authenticator app found. Copy the setup key and paste it into your Authenticator app.")
            }
        }
        ErrorText(error)
        GButton(tr("Done"), onClick = onClose)
    }
}

/** Real scannable QR from the otpauth URI. Always black on white. */
@Composable
private fun QrCode(content: String, size: androidx.compose.ui.unit.Dp) {
    val matrix = remember(content) {
        runCatching {
            QRCodeWriter().encode(
                content,
                BarcodeFormat.QR_CODE,
                0,
                0,
                mapOf(
                    EncodeHintType.MARGIN to 1,
                    EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
                ),
            )
        }.getOrNull()
    }
    Canvas(Modifier.size(size)) {
        drawRect(Color.White, size = this.size)
        val m = matrix ?: return@Canvas
        val cellW = this.size.width / m.width
        val cellH = this.size.height / m.height
        for (y in 0 until m.height) {
            for (x in 0 until m.width) {
                if (m.get(x, y)) {
                    drawRect(
                        Color.Black,
                        topLeft = Offset(x * cellW, y * cellH),
                        size = Size(cellW + 0.5f, cellH + 0.5f),
                    )
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Forgot password: masked Gmail + 3 verifications
// ---------------------------------------------------------------------------

@Composable
fun ForgotPasswordScreen(
    backend: RecoveryBackend = UnavailableRecoveryBackend,
    maskedGmail: String?,
    targetLabel: String = tr("Hidden files"),
    purpose: RecoveryPurpose = RecoveryPurpose.FORGOT_PASSWORD,
    screenTitle: String = tr("Forgot password"),
    screenSubtitle: String? = null,
    startButtonText: String = tr("Start recovery"),
    waitExplanation: String = tr("After verification, recovery waits 24 hours. A warning is sent to Gmail and Telegram."),
    onStart: (suspend (gmailCode: String?, telegramCode: String, authenticatorCode: String) -> RecoveryRequest)? = null,
    onBack: () -> Unit,
    /** [deviceNowAtResponseMs] anchors the server-time countdown. */
    onWaiting: (request: RecoveryRequest, deviceNowAtResponseMs: Long) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val now = rememberNowTicking()
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var gmailCode by remember { mutableStateOf("") }
    var telegramCode by remember { mutableStateOf("") }
    var authenticatorCode by remember { mutableStateOf("") }
    var gmailSentAt by remember { mutableStateOf<Long?>(null) }
    var gmailLinkSent by remember { mutableStateOf(false) }
    var gmailLinkVerified by remember { mutableStateOf(false) }
    var telegramSentAt by remember { mutableStateOf<Long?>(null) }
    // One-time Authenticator re-setup (forgot-password only): offered
    // only after the server says Gmail + Telegram passed but the
    // Authenticator code failed (old/replaced entry).
    var lastServerCode by remember { mutableStateOf<String?>(null) }
    var resetEnrollment by remember { mutableStateOf<TotpEnrollment?>(null) }
    var resetCode by remember { mutableStateOf("") }
    var resetQrEnlarged by remember { mutableStateOf(false) }
    val backendAvailable = backend.availability is RecoveryAvailability.Available

    fun run(block: suspend () -> Unit) {
        if (busy) return
        busy = true
        error = null
        lastServerCode = null
        scope.launch {
            try {
                block()
            } catch (e: Exception) {
                lastServerCode = (e as? RecoveryVerificationException)?.serverCode
                error = e.message ?: tr("Something went wrong. Please try again.")
            } finally {
                busy = false
            }
        }
    }

    SecureWindow()
    if (resetQrEnlarged && resetEnrollment != null) {
        QrLargeScreen(
            enrollment = resetEnrollment!!,
            onClose = { resetQrEnlarged = false },
        )
        return
    }

    ScreenScaffold(
        screenTitle,
        screenSubtitle ?: trf("Verify all three to recover %1\$s.", tr(targetLabel)),
        onBack,
    ) {
        Card {
            CardHeader(
                icon = { IconBadge(GIcons.Lock) },
                title = tr("Verify it is you"),
                body = tr("All 3 checks are needed."),
            )
            Spacer(Modifier.height(10.dp))
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(G.chip)
                    .border(1.dp, G.innerBorder, RoundedCornerShape(10.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Filled.Email, contentDescription = null, tint = G.text, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    GText(tr("Code will go to"), 11.5.sp, color = G.cardMuted)
                    GText(maskedGmail ?: tr("Not set up"), 14.5.sp, FontWeight.ExtraBold, maxLines = 1)
                }
            }
            Spacer(Modifier.height(10.dp))
            RiskStrip(tr("After all 3 checks, you wait 24 hours. A warning goes to Gmail and Telegram."), danger = true)
        }
        if (!backendAvailable) {
            UnavailableBanner((backend.availability as RecoveryAvailability.Unavailable).userMessage)
        }

        Card {
            CardHeader(
                icon = { IconBadge(Icons.Filled.Email) },
                title = tr("Step 1 · Gmail"),
                body = tr("Code sent to your recovery email."),
            )
            Spacer(Modifier.height(11.dp))
            OtpBoxes(gmailCode, enabled = !busy) { gmailCode = it }
            Spacer(Modifier.height(10.dp))
            SendResendRow(
                sentAt = gmailSentAt,
                now = now,
                enabled = backendAvailable && !busy,
                sendLabel = tr("Send Gmail code"),
                onSend = {
                    run {
                        backend.sendGmailCode(null, purpose)
                        gmailSentAt = System.currentTimeMillis()
                        gmailCode = ""
                    }
                },
            )
            if (gmailSentAt != null) {
                val urlOpener = LocalUrlOpener.current
                GmailSpamHelp(backend.gmailOtpSenderLabel) {
                    urlOpener.open("https://mail.google.com/mail/u/0/#search/Megh%20Drive%20recovery%20code")
                }
                // No Gmail-link backup here: completing a Firebase
                // email link in-app needs the exact address and this
                // screen only knows the masked one, so the button
                // could only error. Resend above is the working path.
            }
        }

        Card {
            CardHeader(
                icon = { TelegramBadge() },
                title = tr("Step 2 · Telegram"),
                body = tr("Code sent by the Megh Drive bot."),
            )
            Spacer(Modifier.height(11.dp))
            OtpBoxes(telegramCode, enabled = !busy) { telegramCode = it }
            Spacer(Modifier.height(10.dp))
            SendResendRow(
                sentAt = telegramSentAt,
                now = now,
                enabled = backendAvailable && !busy,
                sendLabel = tr("Send Telegram code"),
                onSend = {
                    run {
                        backend.sendTelegramCode(purpose)
                        telegramSentAt = System.currentTimeMillis()
                        telegramCode = ""
                    }
                },
            )
        }

        Card {
            CardHeader(
                icon = { IconBadge(Icons.Filled.Fingerprint) },
                title = tr("Step 3 · Authenticator"),
                body = tr("Enter the current 6-digit code."),
            )
            Spacer(Modifier.height(11.dp))
            OtpBoxes(authenticatorCode, enabled = !busy) { authenticatorCode = it }
        }

        if (purpose == RecoveryPurpose.FORGOT_PASSWORD &&
            lastServerCode == "totp_failed" && resetEnrollment == null
        ) {
            SecondaryButton(
                tr("Set up Authenticator again"),
                enabled = backendAvailable && !busy &&
                    (gmailLinkVerified || OtpEntry.isComplete(gmailCode)) &&
                    OtpEntry.isComplete(telegramCode),
            ) {
                run {
                    resetEnrollment = backend.beginAuthenticatorReset(
                        if (gmailLinkVerified) null else gmailCode,
                        telegramCode,
                    )
                    resetCode = ""
                }
            }
        }

        val currentReset = resetEnrollment
        if (currentReset != null) {
            Card {
                CardHeader(
                    icon = { IconBadge(Icons.Filled.Fingerprint) },
                    title = tr("Set up Authenticator again"),
                    body = tr("Gmail and Telegram are correct. Add this new Megh Drive entry to your Authenticator app, then enter its code. The old entry will stop working after recovery finishes."),
                )
                Spacer(Modifier.height(12.dp))
                AuthenticatorKeyBlock(
                    enrollment = currentReset,
                    onEnlargeQr = { resetQrEnlarged = true },
                    onError = { error = it },
                )
                Spacer(Modifier.height(12.dp))
                RiskStrip(
                    tr("After the 24-hour wait, only this new Authenticator entry will work. Keep it safe.")
                )
                Spacer(Modifier.height(12.dp))
                GText(tr("Enter the 6-digit Authenticator code"), 13.sp, FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                OtpBoxes(resetCode, enabled = !busy) { resetCode = it }
                Spacer(Modifier.height(11.dp))
                GButton(
                    text = tr("Confirm and start recovery"),
                    enabled = backendAvailable && !busy && OtpEntry.isComplete(resetCode),
                    onClick = {
                        run {
                            val request = backend.confirmAuthenticatorReset(resetCode)
                            onWaiting(request, System.currentTimeMillis())
                        }
                    },
                )
                Spacer(Modifier.height(10.dp))
                SecondaryButton(tr("Cancel"), enabled = !busy) {
                    // Local only: the pending secret stays on the server
                    // challenge; tapping setup again returns the same one.
                    // Restore the offer (begin cleared lastServerCode).
                    resetEnrollment = null
                    resetCode = ""
                    lastServerCode = "totp_failed"
                }
            }
        }

        RiskStrip(waitExplanation)
        ErrorText(error)
        GButton(
            text = startButtonText,
            enabled = backendAvailable && !busy && resetEnrollment == null &&
                (gmailLinkVerified || OtpEntry.isComplete(gmailCode)) &&
                OtpEntry.isComplete(telegramCode) &&
                OtpEntry.isComplete(authenticatorCode),
            onClick = {
                run {
                    val gmail = if (gmailLinkVerified) null else gmailCode
                    val request = onStart?.invoke(gmail, telegramCode, authenticatorCode)
                        ?: backend.startRecovery(gmail, telegramCode, authenticatorCode)
                    onWaiting(request, System.currentTimeMillis())
                }
            },
        )
    }
}

@Composable
private fun SendResendRow(
    sentAt: Long?,
    now: Long,
    enabled: Boolean,
    sendLabel: String,
    onSend: () -> Unit,
) {
    val remaining = ResendCooldown.remainingMs(sentAt, now)
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (sentAt != null) {
            GText(
                tr("Code sent."),
                12.sp,
                FontWeight.SemiBold,
                color = SuccessGreen,
                modifier = Modifier.weight(1f),
            )
        } else {
            Spacer(Modifier.weight(1f))
        }
        if (remaining > 0) {
            GText(
                trf("Resend code in %1\$s", ResendCooldown.format(remaining)),
                12.sp,
                color = G.cardMuted,
            )
        } else {
            GText(
                if (sentAt == null) sendLabel else tr("Resend code"),
                12.sp,
                FontWeight.Bold,
                color = if (enabled) G.text else G.muted,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .gClickable(enabled = enabled, role = Role.Button, onClick = onSend)
                    .padding(vertical = 4.dp, horizontal = 2.dp),
            )
        }
    }
}

// ---------------------------------------------------------------------------
// Recovery wait: 24 hours, warning sent, cancel
// ---------------------------------------------------------------------------

@Composable
fun RecoveryWaitScreen(
    backend: RecoveryBackend = UnavailableRecoveryBackend,
    request: RecoveryRequest,
    deviceNowAtResponseMs: Long,
    targetLabel: String = tr("Hidden"),
    screenTitle: String = tr("Recovery"),
    readyButtonText: String = tr("Set new password"),
    afterWaitTitle: String = tr("After 24 hours"),
    afterWaitBody: String? = null,
    cancelButtonText: String = tr("Cancel recovery"),
    onCancelRequest: (suspend (requestId: String) -> Unit)? = null,
    /** Wait started on another phone/app: timer + this note only; no
     *  finish and no in-app cancel (no local session/device key). */
    elsewhereNote: String? = null,
    /** Restart here by verifying all 3 checks (same-kind wait only). */
    onVerifyHere: (() -> Unit)? = null,
    onBack: () -> Unit,
    onCancelled: () -> Unit,
    onReadyToSetPassword: (requestId: String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val now = rememberNowTicking()
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val remaining = RecoveryWait.remainingMs(request, deviceNowAtResponseMs, now)
    val ready = remaining == 0L
    val elapsedFraction =
        (1f - remaining.toFloat() / RecoveryWait.WAIT_MS.toFloat()).coerceIn(0f, 1f)

    ScreenScaffold(screenTitle, tr("Your request is being checked safely."), onBack) {
        Card {
            Column(
                Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    Modifier.size(60.dp).clip(CircleShape).background(G.inverseBox),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Filled.Schedule,
                        contentDescription = null,
                        tint = G.inverseOnBox,
                        modifier = Modifier.size(34.dp),
                    )
                }
                Spacer(Modifier.height(12.dp))
                GText(
                    RecoveryWait.formatCountdown(remaining),
                    26.sp,
                    FontWeight.ExtraBold,
                    lineHeight = 30.sp,
                )
                GText(
                    if (ready) tr("Recovery is ready") else tr("until recovery is ready"),
                    13.sp,
                    color = G.cardMuted,
                )
            }
        }

        Column {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .clip(CircleShape)
                    .background(G.chip),
            ) {
                if (elapsedFraction > 0f) {
                    Box(
                        Modifier
                            .fillMaxWidth(elapsedFraction)
                            .height(10.dp)
                            .clip(CircleShape)
                            .background(G.inverseBox),
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Row {
                GText(
                    tr("Verification complete"),
                    13.sp,
                    FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                GText(tr("24 hours"), 12.sp, color = G.muted)
            }
        }

        Card {
            CardHeader(
                icon = { IconBadge(Icons.Filled.WarningAmber) },
                title = tr("Warning sent"),
                body = tr("Sent to Gmail and Telegram. Not you? Cancel now."),
            )
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (request.gmailWarningSent) Chip(tr("Gmail warning"))
                if (request.telegramWarningSent) Chip(tr("Telegram warning"))
            }
        }

        Card {
            CardHeader(
                icon = { IconBadge(Icons.Filled.LockOpen) },
                title = afterWaitTitle,
                body = afterWaitBody ?: trf("Set a new %1\$s password. Old sessions will be closed for safety.", tr(targetLabel)),
            )
        }

        ErrorText(error)
        if (elsewhereNote != null && onVerifyHere != null) {
            GButton(
                text = tr("Verify on this phone"),
                enabled = !busy,
                onClick = onVerifyHere,
            )
        }
        if (ready && elsewhereNote == null) {
            GButton(
                text = readyButtonText,
                enabled = !busy,
                onClick = { onReadyToSetPassword(request.requestId) },
            )
        }
        if (elsewhereNote == null) Box(
            Modifier
                .fillMaxWidth()
                .height(50.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(G.innerBox)
                .border(1.5.dp, DangerRed, RoundedCornerShape(16.dp))
                .gClickable(enabled = !busy, role = Role.Button) {
                    if (busy) return@gClickable
                    busy = true
                    error = null
                    scope.launch {
                        try {
                            (onCancelRequest ?: { id -> backend.cancelRecovery(id) })(request.requestId)
                            onCancelled()
                        } catch (e: Exception) {
                            error = e.message
                                ?: tr("Could not cancel. Please try again.")
                        } finally {
                            busy = false
                        }
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            GText(cancelButtonText, 14.5.sp, FontWeight.Bold, color = DangerRed, maxLines = 1)
        }
        GText(
            elsewhereNote ?: tr("Cancelling stops this request immediately."),
            12.sp,
            color = G.muted,
            modifier = Modifier.fillMaxWidth(),
            align = TextAlign.Center,
        )
    }
}

// ---------------------------------------------------------------------------
// New password after the wait
// ---------------------------------------------------------------------------

/**
 * Caller must first call [RecoveryBackend.finishRecovery] (key release),
 * re-wrap the Hidden/Encrypt key under [onSubmit]'s password, and close
 * old sessions. This screen only collects and validates the new secret:
 * a 6-digit PIN, or a password of 8+ characters.
 */
@Composable
fun NewRecoveryPasswordScreen(
    targetLabel: String = tr("Hidden"),
    busy: Boolean = false,
    error: String? = null,
    onBack: () -> Unit,
    onSubmit: (newPassword: String) -> Unit,
) {
    var password by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    // Hidden PIN is always 6 digits (separate from App lock).
    val validShape = password.length == 6 && password.all { it.isDigit() }
    val matches = password.isNotEmpty() && password == confirm

    ScreenScaffold(trf("New %1\$s PIN", tr(targetLabel)), "", onBack) {
        Card {
            CardHeader(
                icon = { IconBadge(GIcons.Lock) },
                title = tr("Set a new 6-digit PIN"),
                body = tr("Separate from App lock. Old sessions close."),
            )
            Spacer(Modifier.height(12.dp))
            GText(tr("New PIN"), 12.sp, FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = password,
                onValueChange = { password = it.filter { c -> c.isDigit() }.take(6) },
                singleLine = true,
                enabled = !busy,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                colors = gTextFieldColors(),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(11.dp))
            GText(tr("Enter PIN again"), 12.sp, FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = confirm,
                onValueChange = { confirm = it.filter { c -> c.isDigit() }.take(6) },
                singleLine = true,
                enabled = !busy,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                colors = gTextFieldColors(),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            )
            if (password.isNotEmpty() && !validShape) {
                Spacer(Modifier.height(10.dp))
                GText(
                    tr("Use a 6-digit PIN."),
                    12.sp,
                    color = DangerRed,
                )
            } else if (confirm.isNotEmpty() && !matches) {
                Spacer(Modifier.height(10.dp))
                GText(tr("The two entries do not match."), 12.sp, color = DangerRed)
            }
            ErrorText(error)
        }
        GButton(
            text = tr("Save new PIN"),
            enabled = !busy && validShape && matches,
            onClick = { onSubmit(password) },
        )
    }
}

/**
 * Maps forgot-flow state to a screen; convenience for the nav host.
 *
 * First frame is cache-first: a running 24-hour timer shows the timer
 * at once, a not-yet-verified challenge shows verification, and while
 * the state is still unknown a neutral checking screen shows — the
 * setup/verification screen must never flash before the timer.
 */
@Composable
fun ForgotRecoveryHost(
    backend: RecoveryBackend = UnavailableRecoveryBackend,
    maskedGmail: String?,
    targetLabel: String = tr("Hidden files"),
    /** Signed-in Telegram id, so another account's cache never seeds. */
    userIdHint: Long? = null,
    onBack: () -> Unit,
    onDone: () -> Unit,
    /** Timer cancelled; defaults to leaving, like Back. */
    onCancelled: () -> Unit = onBack,
    /**
     * Finish key release + re-wrap + close old sessions. Returns
     * null on success, or the failure message: the new-PIN screen
     * stays open with that error and only closes on success, so a
     * failed submit is never silently lost.
     */
    onSetNewPassword: suspend (requestId: String, newPassword: String) -> String?,
) {
    val scope = rememberCoroutineScope()
    var newPinBusy by remember { mutableStateOf(false) }
    var newPinError by remember { mutableStateOf<String?>(null) }
    // Null = still checking (neutral). Seeded from the in-memory gate
    // so a known timer / known not-verified shows on the first frame.
    var state by remember {
        mutableStateOf<ForgotState?>(
            when (val gate = backend.cachedPendingRecovery(userIdHint)) {
                is PendingRecovery.Waiting -> ForgotState.Waiting(gate.request)
                is PendingRecovery.WaitingElsewhere -> ForgotState.WaitingElsewhere(
                    gate.request, canVerifyHere = gate.kind == "recovery",
                )
                PendingRecovery.NotVerified, PendingRecovery.None ->
                    ForgotState.Verifying
                else -> null
            }
        )
    }
    var deviceNowAtResponse by remember {
        mutableLongStateOf(
            when (val gate = backend.cachedPendingRecovery(userIdHint)) {
                is PendingRecovery.Waiting -> gate.deviceNowAtResponseMs
                is PendingRecovery.WaitingElsewhere -> gate.deviceNowAtResponseMs
                else -> 0L
            }
        )
    }
    var checkFailed by remember { mutableStateOf(false) }
    var retryTick by remember { mutableStateOf(0) }
    // Once the user acts (verified, cancelled, ready), a late check
    // result must never override the screen they are on.
    var userMovedOn by remember { mutableStateOf(false) }
    LaunchedEffect(retryTick) {
        fun apply(gate: PendingRecovery): Boolean {
            if (userMovedOn) return true
            return when (gate) {
                is PendingRecovery.Waiting -> {
                    deviceNowAtResponse = gate.deviceNowAtResponseMs
                    state = ForgotState.Waiting(gate.request)
                    checkFailed = false
                    true
                }
                is PendingRecovery.WaitingElsewhere -> {
                    deviceNowAtResponse = gate.deviceNowAtResponseMs
                    state = ForgotState.WaitingElsewhere(
                        gate.request, canVerifyHere = gate.kind == "recovery",
                    )
                    checkFailed = false
                    true
                }
                PendingRecovery.NotVerified, PendingRecovery.None -> {
                    state = ForgotState.Verifying
                    checkFailed = false
                    true
                }
                PendingRecovery.Unknown -> false
            }
        }
        // Local persisted gate first (fast, no network), then the
        // server confirms / catches a legacy challenge with no cache.
        val local = runCatching { backend.persistedPendingRecovery() }
            .getOrDefault(PendingRecovery.Unknown)
        // Local None only means no session on THIS phone: a wait from
        // another phone/app must still be found on the server before
        // the verification screen shows, or its first code-send fails
        // with "already waiting" and no timer/cancel anywhere.
        if (local == PendingRecovery.None) {
            val server = runCatching { backend.pendingRecoveryState() }
                .getOrDefault(PendingRecovery.Unknown)
            if (!apply(server) && state == null) checkFailed = true
        } else if (!apply(local)) {
            val server = runCatching { backend.pendingRecoveryState() }
                .getOrDefault(PendingRecovery.Unknown)
            if (!apply(server) && state == null) checkFailed = true
        } else if (state is ForgotState.Waiting ||
            state is ForgotState.WaitingElsewhere
        ) {
            // Cached timer: refresh silently; only a definitive
            // "no timer" from the server replaces it.
            val server = runCatching { backend.pendingRecoveryState() }
                .getOrDefault(PendingRecovery.Unknown)
            if (server !is PendingRecovery.Unknown) apply(server)
        }
    }
    when (val current = state) {
        null -> ScreenScaffold(tr("Recovery"), "", onBack) {
            Card {
                Column(
                    Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    if (checkFailed) {
                        GText(
                            tr("Couldn't check your recovery wait. Check your connection and try again."),
                            13.sp, color = G.cardMuted, lineHeight = 17.sp,
                            align = TextAlign.Center,
                        )
                        Spacer(Modifier.height(12.dp))
                        GButton(tr("Try again")) {
                            checkFailed = false
                            retryTick++
                        }
                    } else {
                        CircularProgressIndicator(color = G.inverseBox)
                        Spacer(Modifier.height(12.dp))
                        GText(
                            tr("Checking your recovery wait…"),
                            13.sp, color = G.cardMuted, align = TextAlign.Center,
                        )
                    }
                }
            }
        }
        ForgotState.Verifying -> ForgotPasswordScreen(
            backend = backend,
            maskedGmail = maskedGmail,
            targetLabel = targetLabel,
            onBack = onBack,
            onWaiting = { request, deviceNow ->
                userMovedOn = true
                deviceNowAtResponse = deviceNow
                state = ForgotState.Waiting(request)
            },
        )

        is ForgotState.Waiting -> RecoveryWaitScreen(
            backend = backend,
            request = current.request,
            deviceNowAtResponseMs = deviceNowAtResponse,
            onBack = onBack,
            onCancelled = {
                userMovedOn = true
                state = ForgotState.Cancelled
                onCancelled()
            },
            onReadyToSetPassword = { requestId ->
                userMovedOn = true
                state = ForgotState.ReadyToSetPassword(requestId)
            },
        )

        is ForgotState.WaitingElsewhere -> RecoveryWaitScreen(
            backend = backend,
            request = current.request,
            deviceNowAtResponseMs = deviceNowAtResponse,
            onBack = onBack,
            onCancelled = {},
            onReadyToSetPassword = {},
            elsewhereNote = if (current.canVerifyHere) {
                tr("This recovery was started on another phone or app, so it cannot finish or be cancelled here. Verify all 3 checks on this phone to restart it here, or cancel it from the Gmail or Telegram warning.")
            } else {
                tr("This wait was started on another phone or app and cannot finish or be cancelled here. Cancel it from the Gmail or Telegram warning, or wait for it to finish.")
            },
            onVerifyHere = if (current.canVerifyHere) {
                {
                    userMovedOn = true
                    state = ForgotState.Verifying
                }
            } else {
                null
            },
        )

        is ForgotState.ReadyToSetPassword -> NewRecoveryPasswordScreen(
            busy = newPinBusy,
            error = newPinError,
            onBack = { if (!newPinBusy) onBack() },
            onSubmit = { newPassword ->
                if (newPinBusy) return@NewRecoveryPasswordScreen
                newPinBusy = true
                newPinError = null
                scope.launch {
                    val failure = runCatching {
                        onSetNewPassword(current.requestId, newPassword)
                    }.getOrElse {
                        it.message ?: tr("Recovery could not be finished.")
                    }
                    newPinBusy = false
                    if (failure == null) {
                        state = ForgotState.Done
                        onDone()
                    } else {
                        // Stay on this screen: the user sees why it
                        // failed and can submit again.
                        newPinError = failure
                    }
                }
            },
        )

        ForgotState.Cancelled, ForgotState.Done -> Unit
    }
}

// ---------------------------------------------------------------------------
/**
 * Timer return path for Decrypt old files / Change recovery Gmail:
 * leaving the 24-hour wait screen with Back and opening the same
 * row again must show the running timer, not verification again
 * (starting over would only hit the one-pending rule). First frame
 * is a neutral checking screen until the persisted/server wait is
 * known; unknown shows retry, never a guessed verification screen.
 */
private class PendingWaitState {
    var request by mutableStateOf<RecoveryRequest?>(null)
    var deviceNowAtResponse by mutableLongStateOf(0L)
    var elsewhere by mutableStateOf(false)
    var checking by mutableStateOf(true)
    var checkFailed by mutableStateOf(false)
    var retryTick by mutableStateOf(0)
    var userMovedOn by mutableStateOf(false)
}

@Composable
private fun rememberPendingWait(
    backend: RecoveryBackend,
    purpose: RecoveryPurpose,
): PendingWaitState {
    val state = remember { PendingWaitState() }
    LaunchedEffect(state.retryTick) {
        if (state.userMovedOn) return@LaunchedEffect
        when (val gate = runCatching { backend.pendingWait(purpose) }
            .getOrDefault(PendingRecovery.Unknown)) {
            is PendingRecovery.Waiting -> {
                if (!state.userMovedOn) {
                    state.deviceNowAtResponse = gate.deviceNowAtResponseMs
                    state.elsewhere = false
                    state.request = gate.request
                    state.checking = false
                    state.checkFailed = false
                }
            }
            is PendingRecovery.WaitingElsewhere -> {
                if (!state.userMovedOn) {
                    state.deviceNowAtResponse = gate.deviceNowAtResponseMs
                    state.elsewhere = true
                    state.request = gate.request
                    state.checking = false
                    state.checkFailed = false
                }
            }
            PendingRecovery.NotVerified, PendingRecovery.None -> {
                if (!state.userMovedOn) {
                    state.checking = false
                    state.checkFailed = false
                }
            }
            PendingRecovery.Unknown -> {
                if (!state.userMovedOn) state.checkFailed = true
            }
        }
    }
    return state
}

@Composable
private fun PendingWaitChecking(
    title: String,
    checkFailed: Boolean,
    onBack: () -> Unit,
    onRetry: () -> Unit,
) {
    ScreenScaffold(title, "", onBack) {
        Card {
            Column(
                Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (checkFailed) {
                    GText(
                        tr("Couldn't check your recovery wait. Check your connection and try again."),
                        13.sp, color = G.cardMuted, lineHeight = 17.sp,
                        align = TextAlign.Center,
                    )
                    Spacer(Modifier.height(12.dp))
                    GButton(tr("Try again"), onClick = onRetry)
                } else {
                    CircularProgressIndicator(color = G.inverseBox)
                    Spacer(Modifier.height(12.dp))
                    GText(
                        tr("Checking your recovery wait…"),
                        13.sp, color = G.cardMuted, align = TextAlign.Center,
                    )
                }
            }
        }
    }
}

// Decrypt old files: verify all three, 24h wait, then automatic decrypt
// ---------------------------------------------------------------------------

@Composable
fun DecryptVerificationHost(
    backend: RecoveryBackend = UnavailableRecoveryBackend,
    maskedGmail: String?,
    onBack: () -> Unit,
    /** Called only after wait; caller finishes verification then decrypts. */
    onReadyToDecrypt: (requestId: String) -> Unit,
) {
    val wait = rememberPendingWait(
        backend, RecoveryPurpose.DECRYPT_OLD_FILES
    )
    val current = wait.request
    if (wait.checking && current == null) {
        PendingWaitChecking(
            title = tr("Decrypt old files"),
            checkFailed = wait.checkFailed,
            onBack = onBack,
            onRetry = {
                wait.checkFailed = false
                wait.retryTick++
            },
        )
    } else if (current == null) {
        ForgotPasswordScreen(
            backend = backend,
            maskedGmail = maskedGmail,
            purpose = RecoveryPurpose.DECRYPT_OLD_FILES,
            screenTitle = tr("Decrypt old files"),
            screenSubtitle = tr("Verify it is you before old files become normal."),
            startButtonText = tr("Verify and start safety wait"),
            waitExplanation = tr("After verification, decrypt waits 24 hours. A warning is sent to Gmail and Telegram. You can cancel during the wait. Then decrypt starts automatically."),
            onStart = { gmail, telegram, authenticator ->
                backend.startDecryptVerification(gmail, telegram, authenticator)
            },
            onBack = onBack,
            onWaiting = { req, deviceNow ->
                wait.userMovedOn = true
                wait.deviceNowAtResponse = deviceNow
                wait.elsewhere = false
                wait.request = req
            },
        )
    } else {
        RecoveryWaitScreen(
            backend = backend,
            request = current,
            deviceNowAtResponseMs = wait.deviceNowAtResponse,
            screenTitle = tr("Decrypt old files"),
            readyButtonText = tr("Decrypt old files now"),
            afterWaitBody = tr("Your old encrypted files will automatically decrypt, become normal, and open in Telegram again."),
            cancelButtonText = tr("Cancel decrypt"),
            onCancelRequest = { id -> backend.cancelDecryptVerification(id) },
            elsewhereNote = if (wait.elsewhere) {
                tr("This wait was started on another phone or app and cannot finish or be cancelled here. Cancel it from the Gmail or Telegram warning, or wait for it to finish.")
            } else {
                null
            },
            onBack = onBack,
            onCancelled = onBack,
            onReadyToSetPassword = onReadyToDecrypt,
        )
    }
}

// ---------------------------------------------------------------------------
// Change recovery Gmail (old Gmail may be lost; login alone is not enough)
// ---------------------------------------------------------------------------

@Composable
fun ChangeRecoveryGmailHost(
    backend: RecoveryBackend = UnavailableRecoveryBackend,
    maskedGmail: String?,
    appLoggedIn: Boolean,
    hiddenSetup: Boolean,
    appLockSetup: Boolean,
    /** Verify Hidden PIN/password or App lock PIN/password in-app. */
    onVerifyLocalProof: suspend (kind: LocalProofKind, secret: String) -> Boolean,
    onBack: () -> Unit,
    /** Called only after wait; caller finishes change then refreshes status. */
    onReadyToApply: (requestId: String) -> Unit,
) {
    val wait = rememberPendingWait(
        backend, RecoveryPurpose.CHANGE_GMAIL
    )
    val current = wait.request
    if (wait.checking && current == null) {
        PendingWaitChecking(
            title = tr("Change recovery Gmail"),
            checkFailed = wait.checkFailed,
            onBack = onBack,
            onRetry = {
                wait.checkFailed = false
                wait.retryTick++
            },
        )
    } else if (current == null) {
        ChangeRecoveryGmailScreen(
            backend = backend,
            maskedGmail = maskedGmail,
            appLoggedIn = appLoggedIn,
            hiddenSetup = hiddenSetup,
            appLockSetup = appLockSetup,
            onVerifyLocalProof = onVerifyLocalProof,
            onBack = onBack,
            onWaiting = { req, deviceNow ->
                wait.userMovedOn = true
                wait.deviceNowAtResponse = deviceNow
                wait.elsewhere = false
                wait.request = req
            },
        )
    } else {
        RecoveryWaitScreen(
            backend = backend,
            request = current,
            deviceNowAtResponseMs = wait.deviceNowAtResponse,
            screenTitle = tr("Change recovery Gmail"),
            readyButtonText = tr("Apply new recovery Gmail"),
            afterWaitBody = tr("Your recovery Gmail will change to the new address. The old Gmail will no longer be used for recovery."),
            cancelButtonText = tr("Cancel Gmail change"),
            onCancelRequest = { id -> backend.cancelChangeRecoveryGmail(id) },
            elsewhereNote = if (wait.elsewhere) {
                tr("This wait was started on another phone or app and cannot finish or be cancelled here. Cancel it from the Gmail or Telegram warning, or wait for it to finish.")
            } else {
                null
            },
            onBack = onBack,
            onCancelled = onBack,
            onReadyToSetPassword = onReadyToApply,
        )
    }
}

@Composable
fun ChangeRecoveryGmailScreen(
    backend: RecoveryBackend = UnavailableRecoveryBackend,
    maskedGmail: String?,
    appLoggedIn: Boolean,
    hiddenSetup: Boolean,
    appLockSetup: Boolean,
    onVerifyLocalProof: suspend (kind: LocalProofKind, secret: String) -> Boolean,
    onBack: () -> Unit,
    onWaiting: (request: RecoveryRequest, deviceNowAtResponseMs: Long) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val now = rememberNowTicking()
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var newGmail by remember { mutableStateOf("") }
    var gmailCode by remember { mutableStateOf("") }
    var gmailSentAt by remember { mutableStateOf<Long?>(null) }
    var gmailVerified by remember { mutableStateOf(false) }
    var gmailLinkSent by remember { mutableStateOf(false) }
    var telegramCode by remember { mutableStateOf("") }
    var telegramSentAt by remember { mutableStateOf<Long?>(null) }
    var authenticatorCode by remember { mutableStateOf("") }
    var localSecret by remember { mutableStateOf("") }
    var localProofVerified by remember { mutableStateOf(LocalProofKind.NONE) }
    val backendAvailable = backend.availability is RecoveryAvailability.Available
    val requiredProof = ChangeRecoveryGmailGate.requiredLocalProof(hiddenSetup, appLockSetup)

    fun run(block: suspend () -> Unit) {
        if (busy) return
        busy = true
        error = null
        scope.launch {
            try {
                block()
            } catch (e: Exception) {
                error = e.message ?: tr("Something went wrong. Please try again.")
            } finally {
                busy = false
            }
        }
    }

    ScreenScaffold(
        tr("Change recovery Gmail"),
        tr("Use this if you lost your old recovery Gmail."),
        onBack,
    ) {
        Card {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconBadge(Icons.Filled.Email)
                Spacer(Modifier.width(14.dp))
                Column {
                    GText(tr("Current recovery email"), 12.sp, color = G.cardMuted)
                    GText(maskedGmail ?: tr("Not set up"), 18.sp, FontWeight.ExtraBold)
                }
            }
            Spacer(Modifier.height(10.dp))
            GText(
                tr("Being logged in is not enough. You must verify the new Gmail, ") +
                    tr("Telegram and Authenticator") +
                    when (requiredProof) {
                        LocalProofKind.HIDDEN -> tr(", and your Hidden password or PIN")
                        LocalProofKind.APP_LOCK -> tr(", and your App lock PIN or password")
                        LocalProofKind.NONE -> ""
                    } +
                    tr(". If any one fails, the Gmail will not change. A warning goes to your old Gmail and Telegram, and the change starts only after a 24-hour wait."),
                12.sp,
                color = G.cardMuted,
                lineHeight = 16.sp,
            )
            Spacer(Modifier.height(8.dp))
            GText(
                ChangeRecoveryGmailGate.ALL_LOST_WARNING,
                12.sp,
                FontWeight.SemiBold,
                lineHeight = 16.sp,
            )
        }
        if (!appLoggedIn) {
            UnavailableBanner(tr("Log in to Megh Drive first. Then you can change your recovery Gmail here."))
        }
        if (!backendAvailable) {
            UnavailableBanner((backend.availability as RecoveryAvailability.Unavailable).userMessage)
        }

        Card {
            CardHeader(
                icon = { IconBadge(Icons.Filled.Email) },
                title = tr("1 · New Gmail"),
                body = tr("Enter the new Gmail. We will send a 6-digit code to it."),
            )
            Spacer(Modifier.height(11.dp))
            OutlinedTextField(
                value = newGmail,
                onValueChange = {
                    newGmail = it.trim()
                    gmailVerified = false
                },
                placeholder = { GText("yourname@gmail.com", 14.sp, color = G.muted) },
                singleLine = true,
                enabled = !busy,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                colors = gTextFieldColors(),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(12.dp))
            GButton(
                text = tr("Send code to new Gmail"),
                enabled = backendAvailable && appLoggedIn && !busy &&
                    MaskedGmail.isPlausibleGmail(newGmail) &&
                    ResendCooldown.canResend(gmailSentAt, now),
                onClick = {
                    run {
                        backend.sendGmailCode(newGmail, RecoveryPurpose.CHANGE_GMAIL)
                        gmailSentAt = System.currentTimeMillis()
                        gmailCode = ""
                        gmailVerified = false
                    }
                },
            )
            if (gmailSentAt != null) {
                val urlOpener = LocalUrlOpener.current
                GmailSpamHelp(backend.gmailOtpSenderLabel) {
                    urlOpener.open("https://mail.google.com/mail/u/0/#search/Megh%20Drive%20recovery%20code")
                }
                Spacer(Modifier.height(12.dp))
                OtpBoxes(gmailCode, enabled = !busy && !gmailVerified) { gmailCode = it }
                Spacer(Modifier.height(10.dp))
                if (gmailVerified) {
                    CodeSentLine(tr("New Gmail verified."))
                } else {
                    SecondaryButton(
                        text = tr("Verify new Gmail"),
                        enabled = backendAvailable && !busy && OtpEntry.isComplete(gmailCode),
                        onClick = {
                            run {
                                backend.verifyGmailCode(newGmail, gmailCode, RecoveryPurpose.CHANGE_GMAIL)
                                gmailVerified = true
                            }
                        },
                    )
                    GmailLinkBackup(
                        linkSent = gmailLinkSent,
                        linkVerified = gmailVerified,
                        enabled = backendAvailable && !busy,
                        onSendLink = {
                            run {
                                backend.sendGmailVerificationLink(newGmail, RecoveryPurpose.CHANGE_GMAIL)
                                gmailLinkSent = true
                            }
                        },
                        onCheckLink = {
                            run {
                                gmailVerified = backend.checkGmailLinkVerified(RecoveryPurpose.CHANGE_GMAIL)
                                if (!gmailVerified) {
                                    error = tr("Link not verified yet. Open it in Gmail and return to Megh Drive.")
                                }
                            }
                        },
                    )
                }
            }
        }

        Card {
            CardHeader(
                icon = { TelegramBadge() },
                title = tr("Step 2 · Telegram"),
                body = tr("Code sent by the Megh Drive bot."),
            )
            Spacer(Modifier.height(11.dp))
            OtpBoxes(telegramCode, enabled = !busy) { telegramCode = it }
            Spacer(Modifier.height(10.dp))
            SendResendRow(
                sentAt = telegramSentAt,
                now = now,
                enabled = backendAvailable && appLoggedIn && !busy,
                sendLabel = tr("Send Telegram code"),
                onSend = {
                    run {
                        backend.sendTelegramCode(RecoveryPurpose.CHANGE_GMAIL)
                        telegramSentAt = System.currentTimeMillis()
                        telegramCode = ""
                    }
                },
            )
        }

        Card {
            CardHeader(
                icon = { IconBadge(Icons.Filled.Fingerprint) },
                title = tr("Step 3 · Authenticator"),
                body = tr("Enter the current 6-digit code."),
            )
            Spacer(Modifier.height(11.dp))
            OtpBoxes(authenticatorCode, enabled = !busy) { authenticatorCode = it }
        }

        if (requiredProof != LocalProofKind.NONE) {
            Card {
                CardHeader(
                    icon = { IconBadge(GIcons.Lock) },
                    title = if (requiredProof == LocalProofKind.HIDDEN) {
                        tr("4 · Hidden password")
                    } else {
                        tr("4 · App lock")
                    },
                    body = if (requiredProof == LocalProofKind.HIDDEN) {
                        tr("Enter your Hidden password or PIN. This proves the phone is really yours, not just logged in.")
                    } else {
                        tr("Enter your App lock PIN or password. This proves the phone is really yours, not just logged in.")
                    },
                )
                Spacer(Modifier.height(11.dp))
                OutlinedTextField(
                    value = localSecret,
                    onValueChange = {
                        localSecret = it
                        localProofVerified = LocalProofKind.NONE
                    },
                    placeholder = {
                        GText(
                            if (requiredProof == LocalProofKind.HIDDEN) tr("Hidden password or PIN") else tr("App lock PIN or password"),
                            14.sp,
                            color = G.muted,
                        )
                    },
                    singleLine = true,
                    enabled = !busy && localProofVerified == LocalProofKind.NONE,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    colors = gTextFieldColors(),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(12.dp))
                if (localProofVerified == requiredProof) {
                    CodeSentLine(tr("Verified."))
                } else {
                    SecondaryButton(
                        text = tr("Verify"),
                        enabled = !busy && localSecret.isNotEmpty(),
                        onClick = {
                            run {
                                val ok = onVerifyLocalProof(requiredProof, localSecret)
                                if (ok) {
                                    localProofVerified = requiredProof
                                    localSecret = ""
                                } else {
                                    error = tr("Wrong password or PIN. The Gmail will not change.")
                                }
                            }
                        },
                    )
                }
            }
        }

        ErrorText(error)
        GButton(
            text = tr("Start 24-hour safety wait"),
            enabled = backendAvailable && !busy &&
                ChangeRecoveryGmailGate.canStart(
                    appLoggedIn = appLoggedIn,
                    newGmailVerified = gmailVerified,
                    telegramVerified = OtpEntry.isComplete(telegramCode),
                    authenticatorVerified = OtpEntry.isComplete(authenticatorCode),
                    hiddenSetup = hiddenSetup,
                    appLockSetup = appLockSetup,
                    localProofVerified = localProofVerified,
                ),
            onClick = {
                run {
                    val request = backend.startChangeRecoveryGmail(
                        newGmail = newGmail,
                        telegramCode = telegramCode,
                        authenticatorCode = authenticatorCode,
                        localProof = when (localProofVerified) {
                            LocalProofKind.HIDDEN -> "hidden"
                            LocalProofKind.APP_LOCK -> "app_lock"
                            LocalProofKind.NONE -> null
                        },
                    )
                    onWaiting(request, System.currentTimeMillis())
                }
            },
        )
    }
}
