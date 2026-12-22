package com.drdisagree.teledrive.presentation.gochao

import com.drdisagree.teledrive.core.common.normalizedDigits

import com.drdisagree.teledrive.presentation.common.trf

import com.drdisagree.teledrive.presentation.common.tr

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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.drdisagree.teledrive.presentation.common.Formatters
import com.drdisagree.teledrive.presentation.components.QrCode
import com.drdisagree.teledrive.presentation.platform.LocalMultiFilePicker
import com.drdisagree.teledrive.presentation.platform.LocalPhoneTransferPlatform
import com.drdisagree.teledrive.presentation.platform.LocalQrScanner
import com.drdisagree.teledrive.presentation.platform.PhoneTransferPlatform
import com.drdisagree.teledrive.presentation.platform.TransferFileInfo
import com.drdisagree.teledrive.presentation.pro.ProRepository
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.security.MessageDigest
import java.util.Base64
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.koin.compose.koinInject

/**
 * Phone-to-phone transfer, free for everyone: both phones on the same Wi-Fi,
 * the receiver shows a QR code, the sender scans it (or types the address and
 * PIN) and files stream directly phone to phone over a local socket — no
 * internet, no cloud, nothing leaves the Wi-Fi network. Received files land
 * in Downloads/Megh Drive.
 */
private enum class TransferMode { CHOOSE, SEND, RECEIVE }

private enum class TransferPhase {
    IDLE, WAITING, CONNECTING, INCOMING, TRANSFERRING, DONE, FAILED
}

private class TransferState {
    var mode by mutableStateOf(TransferMode.CHOOSE)
    var phase by mutableStateOf(TransferPhase.IDLE)
    var files by mutableStateOf<List<TransferFileInfo>>(emptyList())
    var peerName by mutableStateOf("")
    var currentFile by mutableStateOf("")
    var doneBytes by mutableLongStateOf(0L)
    var totalBytes by mutableLongStateOf(0L)
    var startedAt by mutableLongStateOf(0L)
    var message by mutableStateOf("")
    var savedTo by mutableStateOf<List<String>>(emptyList())
    var qrPayload by mutableStateOf("")
    var myAddress by mutableStateOf("")
    var myPin by mutableStateOf("")
    var incomingFiles by mutableStateOf<List<TransferFileInfo>>(emptyList())
    var decision: CompletableDeferred<Boolean>? = null
    var job: Job? = null
    var socket: Socket? = null
    var server: ServerSocket? = null

    fun reset(keepMode: Boolean = true) {
        job?.cancel()
        runCatching { socket?.close() }
        runCatching { server?.close() }
        socket = null
        server = null
        decision = null
        phase = TransferPhase.IDLE
        peerName = ""
        currentFile = ""
        doneBytes = 0L
        totalBytes = 0L
        message = ""
        savedTo = emptyList()
        incomingFiles = emptyList()
        qrPayload = ""
        myAddress = ""
        myPin = ""
        if (!keepMode) {
            mode = TransferMode.CHOOSE
            files = emptyList()
        }
    }
}

@Composable
fun PhoneTransferScreen(onBack: () -> Unit) {
    val platform = LocalPhoneTransferPlatform.current
    val proStatus by koinInject<ProRepository>().status.collectAsStateWithLifecycle()
    val state = remember { TransferState() }
    DisposableEffect(Unit) { onDispose { state.reset(keepMode = false) } }

    Column(
        Modifier.fillMaxSize().background(G.bgBrush).statusBarsPadding().navigationBarsPadding()
            .verticalScroll(rememberScrollState(), overscrollEffect = null)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            GRoundButton(GIcons.Back, contentDescription = tr("Back"), onClick = {
                if (state.mode == TransferMode.CHOOSE) onBack() else state.reset(keepMode = false)
            })
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                GText(tr("Send to another phone"), 20.sp, FontWeight.Bold, maxLines = 1)
                GText(tr("Free · same Wi-Fi · no internet"), 12.sp, color = G.muted, maxLines = 1)
            }
            GChip(tr("FREE"), G.Mint.copy(alpha = 0.16f), G.Mint, 11.sp)
        }

        when {
            platform == null -> InfoCard(
                tr("Not available here"),
                tr("Sending to another phone works in the Megh Drive Android app.")
            )
            !proStatus.phoneTransferEnabled -> InfoCard(
                tr("Turned off"),
                tr("This is switched off right now. Please try again later.")
            )
            else -> when (state.mode) {
                TransferMode.CHOOSE -> ChooseMode(state)
                TransferMode.SEND -> SendMode(state, platform)
                TransferMode.RECEIVE -> ReceiveMode(state, platform)
            }
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun InfoCard(title: String, body: String) {
    GCard(Modifier.fillMaxWidth()) {
        GIconTile(GIcons.Swap, G.TgBlue, size = 46.dp, shape = RoundedCornerShape(14.dp), iconSize = 23.dp)
        Spacer(Modifier.height(10.dp))
        GText(title, 17.sp, FontWeight.Bold)
        Spacer(Modifier.height(4.dp))
        GText(body, 14.sp, color = G.muted)
    }
}

@Composable
private fun ChooseMode(state: TransferState) {
    GCard(Modifier.fillMaxWidth().gEnter(0)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            GIconTile(GIcons.Zap, G.Amber, size = 42.dp, shape = RoundedCornerShape(13.dp), iconSize = 21.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                GText(tr("Fast, direct, private"), 15.sp, FontWeight.Bold)
                GText(
                    tr("Both phones on the same Wi-Fi. Files go straight phone to phone — no internet needed."),
                    13.sp, color = G.muted
                )
            }
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        ModeCard(
            icon = GIcons.Upload, color = G.TgBlue, title = tr("Send"),
            body = tr("Pick files, then scan the other phone's QR"),
            modifier = Modifier.weight(1f).gEnter(1)
        ) { state.mode = TransferMode.SEND }
        ModeCard(
            icon = GIcons.Download, color = G.Mint, title = tr("Receive"),
            body = tr("Show your QR code and accept the files"),
            modifier = Modifier.weight(1f).gEnter(2)
        ) { state.mode = TransferMode.RECEIVE }
    }
    GCard(Modifier.fillMaxWidth().gEnter(3)) {
        GText(tr("How it works"), 15.sp, FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        StepLine(1, tr("Connect both phones to the same Wi-Fi"))
        StepLine(2, tr("Receiver taps Receive and shows its QR code"))
        StepLine(3, tr("Sender picks files and scans the QR code"))
        StepLine(4, tr("Files arrive in Downloads/Megh Drive"), last = true)
    }
}

@Composable
private fun ModeCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    color: androidx.compose.ui.graphics.Color,
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    GCard(modifier, padding = PaddingValues(14.dp), onClick = onClick) {
        GIconTile(icon, color, size = 48.dp, shape = RoundedCornerShape(15.dp), iconSize = 24.dp)
        Spacer(Modifier.height(10.dp))
        GText(title, 18.sp, FontWeight.Bold)
        Spacer(Modifier.height(3.dp))
        GText(body, 13.sp, color = G.muted)
    }
}

@Composable
private fun StepLine(number: Int, text: String, last: Boolean = false) {
    Row(verticalAlignment = Alignment.Top) {
        Box(
            Modifier.size(22.dp).clip(CircleShape).background(G.accentOnCard.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            GText(number.toString(), 12.sp, FontWeight.Bold, color = G.accentOnCard)
        }
        Spacer(Modifier.width(10.dp))
        GText(text, 13.sp, modifier = Modifier.weight(1f).padding(top = 2.dp))
    }
    if (!last) Spacer(Modifier.height(8.dp))
}

@Composable
private fun SendMode(state: TransferState, platform: PhoneTransferPlatform) {
    val picker = LocalMultiFilePicker.current
    val qrScanner = LocalQrScanner.current
    val scope = rememberCoroutineScope()
    var manualIp by remember { mutableStateOf("") }
    var manualPin by remember { mutableStateOf("") }
    val busy = state.phase == TransferPhase.CONNECTING || state.phase == TransferPhase.TRANSFERRING

    if (state.phase == TransferPhase.DONE) {
        DoneCard(
            title = tr("Sent successfully"),
            body = trf("%1\$s file(s) sent to %2\$s.", state.files.size, state.peerName.ifBlank { tr("the other phone") }),
            onAgain = { state.reset(keepMode = false) }
        )
        return
    }
    if (busy) {
        ProgressCard(state, sending = true, onCancel = { state.reset() })
        return
    }

    GCard(Modifier.fillMaxWidth().gEnter(0)) {
        GText(tr("1 · Choose files"), 15.sp, FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        GText(tr("Photos, videos, documents — any size."), 13.sp, color = G.muted)
        Spacer(Modifier.height(12.dp))
        GButton(if (state.files.isEmpty()) tr("Choose files") else tr("Choose more files")) {
            picker.pick { refs ->
                if (refs.isNotEmpty()) scope.launch {
                    val picked = platform.describe(refs)
                    state.files = (state.files + picked).distinctBy { it.ref }
                }
            }
        }
        if (state.files.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            state.files.forEach { file ->
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 5.dp)) {
                    GIconTile(GIcons.Doc, G.TgBlue, size = 36.dp, shape = RoundedCornerShape(11.dp), iconSize = 18.dp)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        GText(file.name, 14.sp, FontWeight.SemiBold, maxLines = 1)
                        GText(Formatters.bytes(file.bytes), 12.sp, color = G.muted)
                    }
                    Icon(
                        GIcons.X, contentDescription = tr("Remove"), tint = G.muted,
                        modifier = Modifier.size(36.dp).gRoundIconBg().padding(8.dp)
                            .gClickable(role = Role.Button) {
                                state.files = state.files.filterNot { it.ref == file.ref }
                            }
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            GText(
                trf("%1\$s file(s) · %2\$s total", state.files.size, Formatters.bytes(state.files.sumOf { it.bytes })),
                13.sp, FontWeight.SemiBold, color = G.muted
            )
        }
    }

    GCard(Modifier.fillMaxWidth().gEnter(1)) {
        GText(tr("2 · Connect to the other phone"), 15.sp, FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        GText(
            tr("On the other phone, open Share it → Receive, then scan its QR code."),
            13.sp, color = G.muted
        )
        Spacer(Modifier.height(12.dp))
        if (qrScanner != null) {
            GButton(tr("Scan QR code"), enabled = state.files.isNotEmpty()) {
                qrScanner.scan { scanned ->
                    val target = scanned?.let(::parseTransferPayload)
                    if (scanned == null) {
                        state.message =
                            tr("Scanning was cancelled or the camera could not open. Allow camera permission, or type the address and PIN below.")
                    } else if (target == null) {
                        state.message = tr("That QR code is not a Megh Drive transfer code.")
                    } else {
                        startSending(state, platform, target.first, target.second, target.third)
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            GText(tr("Or type the address and PIN shown on the other phone:"), 13.sp, color = G.muted)
            Spacer(Modifier.height(10.dp))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
                colors = gTextFieldColors(),
                value = manualIp,
                onValueChange = { manualIp = it.normalizedDigits().filter { c -> c.isDigit() || c == '.' }.take(15) },
                label = { GText(tr("Address"), 13.sp, color = G.muted) },
                placeholder = { GText("192.168.1.5", 14.sp, color = G.muted) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1.4f)
            )
            OutlinedTextField(
                colors = gTextFieldColors(),
                value = manualPin,
                onValueChange = { manualPin = it.normalizedDigits().filter(Char::isDigit).take(6) },
                label = { GText(tr("PIN"), 13.sp, color = G.muted) },
                placeholder = { GText("123456", 14.sp, color = G.muted) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(Modifier.height(12.dp))
        GButton(
            tr("Connect and send"),
            enabled = state.files.isNotEmpty() && manualIp.isNotBlank() && manualPin.length == 6
        ) {
            startSending(state, platform, manualIp.trim(), 0, manualPin.trim())
        }
        if (state.files.isEmpty()) {
            Spacer(Modifier.height(8.dp))
            GText(tr("Choose at least one file first."), 13.sp, color = G.muted, align = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        }
    }
    if (state.message.isNotBlank()) {
        GCard(Modifier.fillMaxWidth(), borderColor = G.Danger.copy(alpha = 0.5f)) {
            GText(state.message, 14.sp, color = G.Danger)
        }
    }
}

@Composable
private fun ReceiveMode(state: TransferState, platform: PhoneTransferPlatform) {
    val scope = rememberCoroutineScope()
    if (state.phase == TransferPhase.DONE) {
        DoneCard(
            title = tr("Received successfully"),
            body = buildString {
                append(trf("%1\$s file(s) saved", state.savedTo.size))
                if (state.peerName.isNotBlank()) append(trf(" from %1\$s", state.peerName))
                append(".\nFind them in Downloads/Megh Drive.")
            },
            onAgain = { state.reset(keepMode = false) }
        )
        return
    }
    if (state.phase == TransferPhase.TRANSFERRING) {
        ProgressCard(state, sending = false, onCancel = { state.reset() })
        return
    }
    if (state.phase == TransferPhase.INCOMING) {
        GCard(Modifier.fillMaxWidth().gEnter(0)) {
            GIconTile(GIcons.Download, G.Mint, size = 52.dp, shape = RoundedCornerShape(16.dp), iconSize = 26.dp)
            Spacer(Modifier.height(12.dp))
            GText(trf("%1\$s wants to send you files", state.peerName.ifBlank { tr("A nearby phone") }), 18.sp, FontWeight.Bold)
            Spacer(Modifier.height(10.dp))
            state.incomingFiles.take(6).forEach { file ->
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 4.dp)) {
                    GIconTile(GIcons.Doc, G.TgBlue, size = 34.dp, shape = RoundedCornerShape(10.dp), iconSize = 17.dp)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        GText(file.name, 14.sp, FontWeight.SemiBold, maxLines = 1)
                        GText(Formatters.bytes(file.bytes), 12.sp, color = G.muted)
                    }
                }
            }
            if (state.incomingFiles.size > 6) {
                GText(trf("and %1\$s more…", state.incomingFiles.size - 6), 13.sp, color = G.muted)
            }
            Spacer(Modifier.height(6.dp))
            GText(
                trf("%1\$s file(s) · %2\$s total", state.incomingFiles.size, Formatters.bytes(state.incomingFiles.sumOf { it.bytes })),
                13.sp, FontWeight.SemiBold, color = G.muted
            )
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    Modifier.weight(1f).height(50.dp).clip(RoundedCornerShape(15.dp))
                        .border(1.5.dp, G.border, RoundedCornerShape(15.dp))
                        .gClickable(role = Role.Button) { state.decision?.complete(false) },
                    contentAlignment = Alignment.Center
                ) { GText(tr("Decline"), 16.sp, FontWeight.SemiBold, color = G.Danger) }
                Box(Modifier.weight(1.4f)) {
                    GButton(tr("Accept")) { state.decision?.complete(true) }
                }
            }
        }
        return
    }

    // Waiting: start the server once.
    androidx.compose.runtime.LaunchedEffect(Unit) {
        if (state.phase == TransferPhase.IDLE || state.phase == TransferPhase.FAILED) {
            startReceiving(state, platform, scope)
        }
    }
    GCard(Modifier.fillMaxWidth().gEnter(0)) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            GText(tr("Show this QR code to the sender"), 16.sp, FontWeight.Bold, align = TextAlign.Center)
            Spacer(Modifier.height(6.dp))
            GText(
                tr("On the other phone: Share it → Send → choose files → Scan QR code."),
                13.sp, color = G.muted, align = TextAlign.Center
            )
            Spacer(Modifier.height(16.dp))
            if (state.qrPayload.isNotBlank()) {
                // QR stays on white in every theme so the other phone can read it.
                Box(
                    Modifier.clip(RoundedCornerShape(18.dp))
                        .background(androidx.compose.ui.graphics.Color.White)
                        .border(1.dp, G.border, RoundedCornerShape(18.dp))
                        .padding(12.dp)
                ) {
                    QrCode(state.qrPayload, tr("Transfer QR code"), Modifier.size(200.dp))
                }
                Spacer(Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    AddressChip(tr("Address"), state.myAddress)
                    AddressChip(tr("PIN"), state.myPin)
                }
            } else {
                CircularProgressIndicator(color = G.progressColor, modifier = Modifier.size(34.dp))
            }
            Spacer(Modifier.height(16.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(color = G.progressColor, modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                Spacer(Modifier.width(8.dp))
                GText(tr("Waiting for the sender… keep this screen open"), 13.sp, color = G.muted)
            }
        }
    }
    if (state.message.isNotBlank()) {
        GCard(Modifier.fillMaxWidth(), borderColor = G.Danger.copy(alpha = 0.5f)) {
            GText(state.message, 14.sp, color = G.Danger)
            if (state.phase == TransferPhase.FAILED) {
                Spacer(Modifier.height(12.dp))
                GButton(tr("Try again")) {
                    state.qrPayload = ""
                    state.phase = TransferPhase.IDLE
                    startReceiving(state, platform, scope)
                }
            }
        }
    }
}

@Composable
private fun AddressChip(label: String, value: String) {
    Column(
        Modifier.clip(RoundedCornerShape(14.dp)).background(G.chip).padding(horizontal = 16.dp, vertical = 9.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        GText(label.uppercase(), 10.sp, FontWeight.Bold, color = G.chipFg, letterSpacing = 1.2.sp)
        GText(value, 17.sp, FontWeight.Bold, color = G.chipFg, maxLines = 1)
    }
}

@Composable
private fun ProgressCard(state: TransferState, sending: Boolean, onCancel: () -> Unit) {
    val fraction = if (state.totalBytes > 0) {
        (state.doneBytes.toFloat() / state.totalBytes).coerceIn(0f, 1f)
    } else 0f
    val elapsed = (System.currentTimeMillis() - state.startedAt).coerceAtLeast(1)
    val speed = if (state.startedAt > 0 && state.doneBytes > 0) {
        state.doneBytes * 1000 / elapsed
    } else 0L
    GCard(Modifier.fillMaxWidth().gEnter(0)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            GIconTile(
                if (sending) GIcons.Upload else GIcons.Download,
                if (sending) G.TgBlue else G.Mint,
                size = 50.dp, shape = RoundedCornerShape(15.dp), iconSize = 25.dp
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                GText(
                    when {
                        state.phase == TransferPhase.CONNECTING -> tr("Connecting…")
                        sending -> trf("Sending to %1\$s", state.peerName.ifBlank { tr("nearby phone") })
                        else -> trf("Receiving from %1\$s", state.peerName.ifBlank { tr("nearby phone") })
                    },
                    17.sp, FontWeight.Bold, maxLines = 1
                )
                GText(state.currentFile.ifBlank { tr("Please wait…") }, 13.sp, color = G.muted, maxLines = 1)
            }
            GText(Formatters.percent(fraction), 19.sp, FontWeight.Bold, color = G.accentOnCard)
        }
        Spacer(Modifier.height(16.dp))
        Box(Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(5.dp)).background(G.progressTrack)) {
            Box(
                Modifier.fillMaxWidth(fraction).height(10.dp)
                    .clip(RoundedCornerShape(5.dp)).background(G.brandGradient)
            )
        }
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            GText(
                trf("%1\$s of %2\$s", Formatters.bytes(state.doneBytes), Formatters.bytes(state.totalBytes)),
                13.sp, color = G.muted
            )
            if (speed > 0) GText(Formatters.speed(speed), 13.sp, FontWeight.SemiBold, color = G.muted)
        }
        Spacer(Modifier.height(8.dp))
        GText(tr("Keep both phones on this screen until it finishes."), 12.sp, color = G.muted)
        Spacer(Modifier.height(14.dp))
        Box(
            Modifier.fillMaxWidth().height(48.dp).clip(RoundedCornerShape(14.dp))
                .border(1.5.dp, G.border, RoundedCornerShape(14.dp))
                .gClickable(role = Role.Button, onClick = onCancel),
            contentAlignment = Alignment.Center
        ) { GText(tr("Cancel transfer"), 15.sp, FontWeight.SemiBold, color = G.Danger) }
    }
}

@Composable
private fun DoneCard(title: String, body: String, onAgain: () -> Unit) {
    GCard(Modifier.fillMaxWidth().gEnter(0)) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            GIconTile(GIcons.Check, G.Mint, size = 64.dp, shape = CircleShape, iconSize = 32.dp)
            Spacer(Modifier.height(14.dp))
            GText(title, 20.sp, FontWeight.Bold, align = TextAlign.Center)
            Spacer(Modifier.height(6.dp))
            GText(body, 14.sp, color = G.muted, align = TextAlign.Center)
            Spacer(Modifier.height(18.dp))
            GButton(tr("Done"), onClick = onAgain)
        }
    }
}

// ---------------------------------------------------------------------------
// Local socket protocol. Lines are tab-separated; names are Base64 so any
// file name survives. File bytes follow their header line exactly.
//   HELLO <pin> <deviceB64> <fileCount> <totalBytes>
//   META  <nameB64> <bytes> <mimeB64>          (one per file)
//   READY
//   -> ACCEPT | DECLINE | ERR <reason>
//   FILE  <index>  then raw bytes               (one per file)
//   DONE
//   -> OK
// ---------------------------------------------------------------------------

private const val DEFAULT_PORT = 47821
private const val BUFFER = 256 * 1024
private const val MAX_PIN_TRIES = 5

private fun b64(text: String): String =
    Base64.getUrlEncoder().withoutPadding().encodeToString(text.toByteArray(Charsets.UTF_8))

private fun unb64(text: String): String =
    runCatching { String(Base64.getUrlDecoder().decode(text), Charsets.UTF_8) }.getOrDefault(text)

/** "meghdrive://transfer?v=1&ip=192.168.1.5&port=47821&pin=123456&name=..." */
private fun parseTransferPayload(payload: String): Triple<String, Int, String>? {
    if (!payload.startsWith("meghdrive://transfer")) return null
    val query = payload.substringAfter('?', "")
    val params = query.split('&').mapNotNull { part ->
        val eq = part.indexOf('=')
        if (eq <= 0) null else part.take(eq) to part.drop(eq + 1)
    }.toMap()
    val ip = params["ip"]?.takeIf { isPrivateIp(it) } ?: return null
    val pin = params["pin"]?.takeIf { it.length == 6 } ?: return null
    return Triple(ip, params["port"]?.toIntOrNull() ?: DEFAULT_PORT, pin)
}

/** Only same-Wi-Fi addresses: a QR/manual address must never reach the internet. */
private fun isPrivateIp(ip: String): Boolean {
    val parts = ip.trim().split('.')
    if (parts.size != 4) return false
    val nums = parts.map { it.toIntOrNull() ?: return false }
    if (nums.any { it !in 0..255 }) return false
    return nums[0] == 10 ||
        (nums[0] == 172 && nums[1] in 16..31) ||
        (nums[0] == 192 && nums[1] == 168) ||
        (nums[0] == 169 && nums[1] == 254) ||
        (nums[0] == 100 && nums[1] in 64..127)
}

private fun startSending(
    state: TransferState,
    platform: PhoneTransferPlatform,
    ip: String,
    port: Int,
    pin: String
) {
    if (state.files.isEmpty()) {
        state.message = tr("Choose at least one file first.")
        return
    }
    if (!isPrivateIp(ip)) {
        state.message = tr("That address is not on your Wi-Fi. Both phones must be on the same Wi-Fi.")
        return
    }
    state.message = ""
    state.phase = TransferPhase.CONNECTING
    state.totalBytes = state.files.sumOf { it.bytes }
    state.doneBytes = 0L
    val files = state.files
    state.job = kotlinx.coroutines.CoroutineScope(Dispatchers.IO).launch {
        try {
            // Hash first (streamed): the receiver verifies every file, so
            // a corrupted transfer is reported, never saved as good.
            val hashes = files.map { file ->
                val input = platform.openInput(file.ref)
                    ?: throw TransferFailed(trf("Could not read %1\$s.", file.name))
                input.use { stream ->
                    val digest = MessageDigest.getInstance("SHA-256")
                    val buf = ByteArray(BUFFER)
                    var readTotal = 0L
                    while (true) {
                        val read = stream.read(buf)
                        if (read < 0) break
                        digest.update(buf, 0, read)
                        readTotal += read
                    }
                    if (readTotal != file.bytes) {
                        throw TransferFailed(trf("%1\$s changed while sending. Try again.", file.name))
                    }
                    digest.digest().joinToString("") { "%02x".format(it) }
                }
            }
            val socket = Socket()
            state.socket = socket
            socket.tcpNoDelay = true
            socket.receiveBufferSize = 1024 * 1024
            socket.sendBufferSize = 1024 * 1024
            socket.connect(InetSocketAddress(ip, if (port == 0) DEFAULT_PORT else port), 10_000)
            val out = BufferedOutputStream(socket.getOutputStream(), BUFFER)
            val rawIn = BufferedInputStream(socket.getInputStream(), BUFFER)
            fun writeLine(text: String) {
                out.write((text + "\n").toByteArray(Charsets.UTF_8))
                out.flush()
            }
            fun readLine(): String? {
                val bytes = java.io.ByteArrayOutputStream()
                while (true) {
                    val b = rawIn.read()
                    if (b < 0) return if (bytes.size() == 0) null
                        else bytes.toString(Charsets.UTF_8.name())
                    if (b == '\n'.code) {
                        return bytes.toString(Charsets.UTF_8.name()).trimEnd('\r')
                    }
                    bytes.write(b)
                    if (bytes.size() > 8192) return null
                }
            }
            // Encrypted handshake: ECDH + PIN proof both ways. The PIN
            // and the file list/bytes never cross the Wi-Fi in plain.
            val handshake = TransferCrypto.handshake()
            socket.soTimeout = 30_000
            writeLine("HELLO2\t${handshake.publicKeyB64}\t${handshake.nonceB64}")
            val reply = readLine()?.split('\t')
            if (reply == null || reply.size < 4 || reply[0] != "HELLO2") {
                throw TransferFailed(
                    tr("Update Megh Drive on both phones, then try again.")
                )
            }
            val session = handshake.session(reply[1], reply[2], sender = true)
                ?: throw TransferFailed(
                    tr("Could not connect. Make sure both phones are on the same Wi-Fi.")
                )
            if (!MessageDigest.isEqual(
                    reply[3].toByteArray(Charsets.UTF_8),
                    TransferCrypto.pinProof(session.authKey, "receiver", pin)
                        .toByteArray(Charsets.UTF_8)
                )
            ) {
                throw TransferFailed(
                    tr("Wrong PIN. Check the PIN on the other phone and try again.")
                )
            }
            session.writeFrame(
                out, TransferCrypto.FRAME_PROOF,
                TransferCrypto.pinProof(session.authKey, "sender", pin)
                    .toByteArray(Charsets.UTF_8)
            )
            val metaText = buildString {
                append(b64(platform.deviceName())).append('\t')
                append(files.size).append('\t')
                append(files.sumOf { it.bytes })
                files.forEachIndexed { index, file ->
                    append('\n').append(b64(file.name)).append('\t')
                    append(file.bytes).append('\t')
                    append(b64(file.mimeType)).append('\t')
                    append(hashes[index])
                }
            }
            session.writeFrame(
                out, TransferCrypto.FRAME_META,
                metaText.toByteArray(Charsets.UTF_8)
            )
            state.currentFile = tr("Waiting for the other phone to accept…")
            socket.soTimeout = 120_000
            when (session.readFrame(rawIn)?.first) {
                TransferCrypto.FRAME_ACCEPT -> Unit
                TransferCrypto.FRAME_DECLINE ->
                    throw TransferFailed(tr("The other phone declined the transfer."))
                else -> throw TransferFailed(
                    tr("Wrong PIN. Check the PIN on the other phone and try again.")
                )
            }
            socket.soTimeout = 0
            state.phase = TransferPhase.TRANSFERRING
            state.startedAt = System.currentTimeMillis()
            val buffer = ByteArray(64 * 1024)
            files.forEachIndexed { index, file ->
                state.currentFile = file.name
                session.writeFrame(
                    out, TransferCrypto.FRAME_FILE_START,
                    index.toString().toByteArray(Charsets.UTF_8)
                )
                val input = platform.openInput(file.ref)
                    ?: throw TransferFailed(trf("Could not read %1\$s.", file.name))
                input.use { stream ->
                    var remaining = file.bytes
                    while (remaining > 0) {
                        val read = stream.read(
                            buffer, 0,
                            minOf(buffer.size.toLong(), remaining).toInt()
                        )
                        if (read < 0) break
                        session.writeFrame(
                            out, TransferCrypto.FRAME_DATA,
                            buffer.copyOf(read)
                        )
                        remaining -= read
                        state.doneBytes += read
                    }
                    if (remaining > 0) {
                        throw TransferFailed(
                            trf("%1\$s changed while sending. Try again.", file.name)
                        )
                    }
                }
            }
            session.writeFrame(out, TransferCrypto.FRAME_DONE, ByteArray(0))
            state.currentFile = tr("Finishing…")
            if (session.readFrame(rawIn)?.first != TransferCrypto.FRAME_OK) {
                throw TransferFailed(
                    tr("The other phone could not verify the files. Try again.")
                )
            }
            state.phase = TransferPhase.DONE
        } catch (e: Exception) {
            if (state.phase != TransferPhase.DONE) {
                state.phase = TransferPhase.FAILED
                state.message = (e as? TransferFailed)?.message
                    ?: tr("Transfer failed. Make sure both phones are on the same Wi-Fi and try again.")
                state.phase = TransferPhase.IDLE
            }
        } finally {
            runCatching { state.socket?.close() }
            state.socket = null
        }
    }
}

private fun startReceiving(
    state: TransferState,
    platform: PhoneTransferPlatform,
    scope: kotlinx.coroutines.CoroutineScope
) {
    state.message = ""
    state.phase = TransferPhase.WAITING
    state.job = scope.launch(Dispatchers.IO) {
        try {
            val ip = platform.localIp()
                ?: throw TransferFailed(
                    tr("This phone is not connected to Wi-Fi. Connect to the same Wi-Fi as the sender, then try again.")
                )
            val server = ServerSocket(DEFAULT_PORT)
            state.server = server
            val pin = (100000..999999).random().toString()
            state.myAddress = ip
            state.myPin = pin
            state.qrPayload = "meghdrive://transfer?v=1&ip=$ip&port=$DEFAULT_PORT&pin=$pin" +
                "&name=${b64(platform.deviceName())}"
            var wrongPinTries = 0
            while (true) {
                val socket = server.accept()
                state.socket = socket
                socket.tcpNoDelay = true
                socket.receiveBufferSize = 1024 * 1024
                socket.sendBufferSize = 1024 * 1024
                val result = handleReceiverConnection(state, platform, socket, pin)
                runCatching { socket.close() }
                state.socket = null
                if (result == ReceiverResult.DONE) break
                if (result == ReceiverResult.WRONG_PIN) {
                    wrongPinTries++
                    if (wrongPinTries >= MAX_PIN_TRIES) {
                        // A 6-digit PIN must not be guessable all day.
                        state.message =
                            tr("Too many wrong PIN tries. Receiving stopped — start again for a new PIN.")
                        state.phase = TransferPhase.FAILED
                        break
                    }
                    state.message =
                        trf("A phone tried a wrong PIN (%1\$s tries left).", MAX_PIN_TRIES - wrongPinTries)
                }
                // Wrong PIN or declined: keep waiting for the next try.
                state.phase = TransferPhase.WAITING
                state.incomingFiles = emptyList()
            }
        } catch (e: Exception) {
            if (state.phase != TransferPhase.DONE) {
                state.message = (e as? TransferFailed)?.message
                    ?: tr("Could not start receiving. Check Wi-Fi and try again.")
                state.phase = TransferPhase.FAILED
            }
        } finally {
            runCatching { state.server?.close() }
            state.server = null
        }
    }
}

/** Returns true when a transfer finished (successfully or not) and waiting should stop. */
private enum class ReceiverResult { DONE, WRONG_PIN, RETRY }

private suspend fun handleReceiverConnection(
    state: TransferState,
    platform: PhoneTransferPlatform,
    socket: Socket,
    pin: String
): ReceiverResult {
    val rawIn = BufferedInputStream(socket.getInputStream(), BUFFER)
    val out = BufferedOutputStream(socket.getOutputStream(), BUFFER)
    fun line(text: String) {
        out.write((text + "\n").toByteArray(Charsets.UTF_8))
        out.flush()
    }
    // Header lines are read byte by byte from the same buffered stream the
    // file bytes will come from, so nothing is swallowed by a reader buffer.
    fun readLine(): String? {
        val bytes = java.io.ByteArrayOutputStream()
        while (true) {
            val b = rawIn.read()
            if (b < 0) return if (bytes.size() == 0) null else bytes.toString(Charsets.UTF_8.name())
            if (b == '\n'.code) return bytes.toString(Charsets.UTF_8.name()).trimEnd('\r')
            bytes.write(b)
            if (bytes.size() > 8192) return null
        }
    }
    socket.soTimeout = 30_000
    val hello = readLine()?.split('\t') ?: return ReceiverResult.RETRY
    if (hello.size < 3 || hello[0] != "HELLO2") {
        // Old plain protocol: never accept unencrypted files or a
        // plain PIN again.
        line("ERR\tupgrade")
        return ReceiverResult.RETRY
    }
    val handshake = TransferCrypto.handshake()
    val session = handshake.session(hello[1], hello[2], sender = false)
    if (session == null) {
        line("ERR\tbad")
        return ReceiverResult.RETRY
    }
    line(
        "HELLO2\t${handshake.publicKeyB64}\t${handshake.nonceB64}\t" +
            TransferCrypto.pinProof(session.authKey, "receiver", pin)
    )
    val proofFrame = session.readFrame(rawIn)
    if (proofFrame == null || proofFrame.first != TransferCrypto.FRAME_PROOF ||
        !MessageDigest.isEqual(
            proofFrame.second,
            TransferCrypto.pinProof(session.authKey, "sender", pin)
                .toByteArray(Charsets.UTF_8)
        )
    ) {
        return ReceiverResult.WRONG_PIN
    }
    val metaFrame = session.readFrame(rawIn)
    if (metaFrame == null || metaFrame.first != TransferCrypto.FRAME_META) {
        return ReceiverResult.RETRY
    }
    val metaLines = String(metaFrame.second, Charsets.UTF_8).split('\n')
    val head = metaLines.firstOrNull()?.split('\t') ?: return ReceiverResult.RETRY
    if (head.size < 3) return ReceiverResult.RETRY
    state.peerName = unb64(head[0]).take(80)
    val count = head[1].toIntOrNull() ?: 0
    val declaredTotal = head[2].toLongOrNull() ?: -1L
    if (count !in 1..500 || declaredTotal < 0 || metaLines.size != count + 1) {
        return ReceiverResult.RETRY
    }
    val metas = mutableListOf<TransferFileInfo>()
    val hashes = mutableListOf<String>()
    var total = 0L
    for (metaLine in metaLines.drop(1)) {
        val parts = metaLine.split('\t')
        val bytes = parts.getOrNull(1)?.toLongOrNull() ?: -1L
        val hash = parts.getOrNull(3).orEmpty()
        if (parts.size < 4 || bytes < 0 || total > Long.MAX_VALUE - bytes ||
            hash.length != 64 || hash.any { it !in '0'..'9' && it !in 'a'..'f' }
        ) {
            return ReceiverResult.RETRY
        }
        total += bytes
        hashes += hash
        metas += TransferFileInfo(
            ref = "",
            name = unb64(parts[0]).take(255).ifBlank { "file" },
            bytes = bytes,
            mimeType = unb64(parts[2]).take(120)
        )
    }
    if (total != declaredTotal) return ReceiverResult.RETRY
    state.incomingFiles = metas
    state.totalBytes = metas.sumOf { it.bytes }
    state.doneBytes = 0L
    val decision = CompletableDeferred<Boolean>()
    state.decision = decision
    state.phase = TransferPhase.INCOMING
    val accepted = withTimeoutOrNull(120_000) { decision.await() } ?: false
    state.decision = null
    if (!accepted) {
        session.writeFrame(out, TransferCrypto.FRAME_DECLINE, ByteArray(0))
        state.message = tr("You declined the transfer. Still waiting if they try again.")
        return ReceiverResult.RETRY
    }
    session.writeFrame(out, TransferCrypto.FRAME_ACCEPT, ByteArray(0))
    socket.soTimeout = 60_000
    state.phase = TransferPhase.TRANSFERRING
    state.startedAt = System.currentTimeMillis()
    val saved = mutableListOf<String>()
    try {
        metas.forEachIndexed { index, meta ->
            val header = session.readFrame(rawIn)
            if (header == null || header.first != TransferCrypto.FRAME_FILE_START ||
                String(header.second, Charsets.UTF_8).toIntOrNull() != index
            ) {
                throw TransferFailed(tr("The connection was lost during transfer."))
            }
            state.currentFile = meta.name
            val where = platform.saveReceived(meta.name, meta.mimeType) { fileOut ->
                val digest = MessageDigest.getInstance("SHA-256")
                var remaining = meta.bytes
                while (remaining > 0) {
                    val frame = session.readFrame(rawIn)
                        ?: throw TransferFailed(
                            tr("The connection was lost during transfer.")
                        )
                    if (frame.first != TransferCrypto.FRAME_DATA ||
                        frame.second.size.toLong() > remaining
                    ) {
                        throw TransferFailed(
                            tr("The connection was lost during transfer.")
                        )
                    }
                    fileOut.write(frame.second)
                    digest.update(frame.second)
                    remaining -= frame.second.size
                    state.doneBytes += frame.second.size
                }
                fileOut.flush()
                val receivedHash = digest.digest()
                    .joinToString("") { "%02x".format(it) }
                if (receivedHash != hashes[index]) {
                    throw TransferFailed(
                        trf("%1\$s arrived corrupted and was not saved. Try again.", meta.name)
                    )
                }
            }
            saved += where
        }
        if (session.readFrame(rawIn)?.first != TransferCrypto.FRAME_DONE) {
            throw TransferFailed(tr("The connection was lost during transfer."))
        }
        session.writeFrame(out, TransferCrypto.FRAME_OK, ByteArray(0))
        state.savedTo = saved
        state.phase = TransferPhase.DONE
    } catch (e: Exception) {
        state.message = (e as? TransferFailed)?.message
            ?: tr("Transfer failed. Make sure both phones stay on the same Wi-Fi.")
        state.phase = TransferPhase.FAILED
    }
    return ReceiverResult.DONE
}

private class TransferFailed(message: String) : Exception(message)

/**
 * Encrypted phone-to-phone protocol (v2). Ephemeral EC P-256 ECDH,
 * session keys via HKDF, PIN proven by HMAC (the PIN itself never
 * crosses the Wi-Fi), every message after the handshake an AES-GCM
 * frame. A listener on the same Wi-Fi sees only ciphertext; a
 * man-in-the-middle without the PIN cannot pass either proof.
 */
internal object TransferCrypto {
    class Session(
        private val sendKey: ByteArray,
        private val receiveKey: ByteArray,
        val authKey: ByteArray
    ) {
        private var sendCounter = 0L
        private var receiveCounter = 0L

        fun writeFrame(out: OutputStream, type: Byte, payload: ByteArray) {
            val plain = ByteArray(1 + payload.size)
            plain[0] = type
            payload.copyInto(plain, 1)
            val cipher = javax.crypto.Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(
                javax.crypto.Cipher.ENCRYPT_MODE,
                javax.crypto.spec.SecretKeySpec(sendKey, "AES"),
                javax.crypto.spec.GCMParameterSpec(128, nonce(sendCounter++))
            )
            val sealed = cipher.doFinal(plain)
            out.write(
                byteArrayOf(
                    (sealed.size ushr 24).toByte(), (sealed.size ushr 16).toByte(),
                    (sealed.size ushr 8).toByte(), sealed.size.toByte()
                )
            )
            out.write(sealed)
            out.flush()
        }

        /** (type, payload), or null on EOF/corruption/tampering. */
        fun readFrame(input: InputStream): Pair<Byte, ByteArray>? {
            val header = ByteArray(4)
            if (!readFully(input, header)) return null
            val size = ((header[0].toInt() and 0xFF) shl 24) or
                ((header[1].toInt() and 0xFF) shl 16) or
                ((header[2].toInt() and 0xFF) shl 8) or
                (header[3].toInt() and 0xFF)
            if (size !in 17..(1024 * 1024)) return null
            val sealed = ByteArray(size)
            if (!readFully(input, sealed)) return null
            val plain = runCatching {
                val cipher = javax.crypto.Cipher.getInstance("AES/GCM/NoPadding")
                cipher.init(
                    javax.crypto.Cipher.DECRYPT_MODE,
                    javax.crypto.spec.SecretKeySpec(receiveKey, "AES"),
                    javax.crypto.spec.GCMParameterSpec(128, nonce(receiveCounter))
                )
                cipher.doFinal(sealed)
            }.getOrNull() ?: return null
            receiveCounter++
            return plain[0] to plain.copyOfRange(1, plain.size)
        }

        private fun nonce(counter: Long): ByteArray {
            val nonce = ByteArray(12)
            for (i in 0 until 8) nonce[11 - i] = (counter ushr (8 * i)).toByte()
            return nonce
        }

        private fun readFully(input: InputStream, buffer: ByteArray): Boolean {
            var offset = 0
            while (offset < buffer.size) {
                val read = input.read(buffer, offset, buffer.size - offset)
                if (read < 0) return false
                offset += read
            }
            return true
        }
    }

    class Handshake(val publicKeyB64: String, val nonceB64: String, private val privateKey: java.security.PrivateKey, private val nonce: ByteArray) {
        fun session(peerPublicKeyB64: String, peerNonceB64: String, sender: Boolean): Session? {
            val shared = runCatching {
                val keyFactory = java.security.KeyFactory.getInstance("EC")
                val peerKey = keyFactory.generatePublic(
                    java.security.spec.X509EncodedKeySpec(
                        Base64.getUrlDecoder().decode(peerPublicKeyB64)
                    )
                )
                val agreement = javax.crypto.KeyAgreement.getInstance("ECDH")
                agreement.init(privateKey)
                agreement.doPhase(peerKey, true)
                agreement.generateSecret()
            }.getOrNull() ?: return null
            val peerNonce = runCatching {
                Base64.getUrlDecoder().decode(peerNonceB64)
            }.getOrNull() ?: return null
            val salt = if (sender) nonce + peerNonce else peerNonce + nonce
            val authKey = hkdf(shared, salt, "megh-transfer-auth")
            val s2r = hkdf(shared, salt, "megh-transfer-s2r")
            val r2s = hkdf(shared, salt, "megh-transfer-r2s")
            return if (sender) Session(s2r, r2s, authKey)
            else Session(r2s, s2r, authKey)
        }
    }

    fun handshake(): Handshake {
        val generator = java.security.KeyPairGenerator.getInstance("EC")
        generator.initialize(java.security.spec.ECGenParameterSpec("secp256r1"))
        val pair = generator.generateKeyPair()
        val nonce = ByteArray(16).also { java.security.SecureRandom().nextBytes(it) }
        return Handshake(
            Base64.getUrlEncoder().withoutPadding()
                .encodeToString(pair.public.encoded),
            Base64.getUrlEncoder().withoutPadding().encodeToString(nonce),
            pair.private, nonce
        )
    }

    fun pinProof(authKey: ByteArray, role: String, pin: String): String {
        val mac = javax.crypto.Mac.getInstance("HmacSHA256")
        mac.init(javax.crypto.spec.SecretKeySpec(authKey, "HmacSHA256"))
        return Base64.getUrlEncoder().withoutPadding().encodeToString(
            mac.doFinal("$role:$pin".toByteArray(Charsets.UTF_8))
        )
    }

    private fun hkdf(secret: ByteArray, salt: ByteArray, info: String): ByteArray {
        val mac = javax.crypto.Mac.getInstance("HmacSHA256")
        mac.init(javax.crypto.spec.SecretKeySpec(salt, "HmacSHA256"))
        val prk = mac.doFinal(secret)
        mac.init(javax.crypto.spec.SecretKeySpec(prk, "HmacSHA256"))
        mac.update(info.toByteArray(Charsets.UTF_8))
        mac.update(1.toByte())
        return mac.doFinal()
    }

    const val FRAME_META: Byte = 1
    const val FRAME_FILE_START: Byte = 2
    const val FRAME_DATA: Byte = 3
    const val FRAME_DONE: Byte = 4
    const val FRAME_ACCEPT: Byte = 5
    const val FRAME_DECLINE: Byte = 6
    const val FRAME_OK: Byte = 7
    const val FRAME_PROOF: Byte = 8
}
