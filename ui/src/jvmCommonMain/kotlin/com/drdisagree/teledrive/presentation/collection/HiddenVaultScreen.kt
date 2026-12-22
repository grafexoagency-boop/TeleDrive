package com.drdisagree.teledrive.presentation.collection

import com.drdisagree.teledrive.presentation.common.trf

import com.drdisagree.teledrive.presentation.common.tr
import com.drdisagree.teledrive.presentation.gochao.GRoundIcon

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.drdisagree.teledrive.domain.model.FileCategory
import com.drdisagree.teledrive.presentation.applock.GLockContent
import com.drdisagree.teledrive.presentation.applock.GochaoLock
import com.drdisagree.teledrive.presentation.applock.AuthBoundAliases
import com.drdisagree.teledrive.presentation.applock.AuthBoundKeyStore
import com.drdisagree.teledrive.presentation.applock.SecureWindow
import com.drdisagree.teledrive.presentation.common.Formatters
import com.drdisagree.teledrive.presentation.gochao.G
import com.drdisagree.teledrive.presentation.gochao.GButton
import com.drdisagree.teledrive.presentation.gochao.GCard
import com.drdisagree.teledrive.presentation.gochao.GIconTile
import com.drdisagree.teledrive.presentation.gochao.GIcons
import com.drdisagree.teledrive.presentation.gochao.GLinkCopiedBar
import com.drdisagree.teledrive.presentation.applock.GOutlineButton
import com.drdisagree.teledrive.presentation.applock.GPinDots
import com.drdisagree.teledrive.presentation.gochao.GText
import com.drdisagree.teledrive.presentation.gochao.gCheckboxColors
import com.drdisagree.teledrive.presentation.gochao.gClickable
import com.drdisagree.teledrive.presentation.gochao.gSwitchColors
import com.drdisagree.teledrive.presentation.hidden.HiddenVaultRepository
import com.drdisagree.teledrive.presentation.pro.LocalProGate
import com.drdisagree.teledrive.presentation.pro.ProFeature
import com.drdisagree.teledrive.core.security.recovery.PendingRecovery
import com.drdisagree.teledrive.presentation.security.HttpRecoveryBackend
import com.drdisagree.teledrive.presentation.platform.LocalBiometricUnlocker
import com.drdisagree.teledrive.presentation.platform.LocalPlatformScreens
import com.drdisagree.teledrive.presentation.platform.PhoneFile
import com.drdisagree.teledrive.presentation.platform.LocalTextCopier
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.compose.AsyncImage
import com.drdisagree.teledrive.presentation.gallery.GPhotoViewerTopBar
import com.drdisagree.teledrive.presentation.gallery.PhoneVideoPlayer
import com.drdisagree.teledrive.presentation.gallery.ViewerToast
import java.io.File
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

/**
 * Hidden files: its own 6-digit PIN (separate from the app lock), its own
 * fingerprint switch, encrypted vault entries in categories. Leaving the
 * screen or backgrounding the app locks it again; nothing about the unlock
 * is saved across process death.
 */
@Composable
fun HiddenVaultScreen(onBack: () -> Unit) {
    SecureWindow()
    val vault = koinInject<HiddenVaultRepository>()
    val proGate = LocalProGate.current
    val recoveryBackend = koinInject<HttpRecoveryBackend>()
    val biometric = LocalBiometricUnlocker.current
    val scope = rememberCoroutineScope()

    var status by remember {
        mutableStateOf<HiddenVaultRepository.Status?>(vault.cachedStatus)
    }
    val cachedUserId = when (val st = vault.cachedStatus) {
        is HiddenVaultRepository.Status.NeedsSetup -> st.userId
        is HiddenVaultRepository.Status.Ready -> st.userId
        is HiddenVaultRepository.Status.Blocked -> st.userId
        else -> null
    }
    var recoveryComplete by remember {
        mutableStateOf<Boolean?>(
            recoveryBackend.cachedSetupStatusFor(cachedUserId)?.complete
        )
    }
    var unlocked by remember { mutableStateOf(false) }
    var pendingSetup by remember { mutableStateOf<HiddenVaultRepository.PendingSetup?>(null) }
    var pendingRegenerate by remember { mutableStateOf<HiddenVaultRepository.PendingSetup?>(null) }
    var setupBiometric by remember { mutableStateOf(false) }
    var restoreMode by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf<String?>(null) }

    // Recovery-wait gate, cache-first: a running 24-hour timer goes
    // straight to the timer screen, a not-yet-verified challenge (or
    // none) goes to the normal screen, and while the state is unknown
    // only a neutral checking screen shows — setup/Restore must never
    // flash for a second before the timer. Null = still checking.
    // Exception: a vault already set up on this phone (Ready) always
    // goes straight to Enter PIN below — knowing the PIN opens it
    // offline whatever the recovery state is; the gate only guards
    // setup and the forgot-PIN path.
    var gate by remember {
        mutableStateOf<PendingRecovery?>(
            recoveryBackend.cachedPendingRecovery(cachedUserId)
        )
    }
    var gateCheckFailed by remember { mutableStateOf(false) }
    // Set when the user cancels/finishes the timer: a late background
    // check must never bring the timer screen back.
    var gateUserChanged by remember { mutableStateOf(false) }
    var gateRetryTick by remember { mutableStateOf(0) }
    LaunchedEffect(gateRetryTick) {
        // Local persisted gate first (fast, no network); the server
        // then confirms, which also covers a timer started before
        // the wait was cached (no marker on disk yet).
        val local = runCatching { recoveryBackend.persistedPendingRecovery() }
            .getOrDefault(PendingRecovery.Unknown)
        if (local == PendingRecovery.None) {
            // No session on THIS phone is not proof no wait is running:
            // it may belong to another phone/app install. Keep the
            // neutral checking screen (gate still null) until the
            // server answers, so Restore never flashes before a timer.
            val server = runCatching { recoveryBackend.pendingRecoveryState() }
                .getOrDefault(PendingRecovery.Unknown)
            if (server is PendingRecovery.Unknown) {
                if (gate == null) gateCheckFailed = true
            } else if (!gateUserChanged) {
                gate = server
                gateCheckFailed = false
            }
        } else if (local !is PendingRecovery.Unknown) {
            gate = local
            gateCheckFailed = false
            if (local is PendingRecovery.Waiting ||
                local is PendingRecovery.NotVerified
            ) {
                // Background confirm only; the cached screen is
                // already showing, so this never flashes a wrong one.
                val server = runCatching { recoveryBackend.pendingRecoveryState() }
                    .getOrDefault(PendingRecovery.Unknown)
                if (server !is PendingRecovery.Unknown && !gateUserChanged) {
                    gate = server
                }
            }
        } else {
            val server = runCatching { recoveryBackend.pendingRecoveryState() }
                .getOrDefault(PendingRecovery.Unknown)
            if (server is PendingRecovery.Unknown) {
                if (gate == null) gateCheckFailed = true
            } else if (!gateUserChanged) {
                gate = server
                gateCheckFailed = false
            }
        }
    }

    // Set the moment the user leaves: the exit transition must never
    // flip back to the unlock pane and fire a fingerprint prompt.
    var leaving by remember { mutableStateOf(false) }
    val leave: () -> Unit = { leaving = true; onBack() }
    var maskedGmail by remember {
        mutableStateOf(recoveryBackend.cachedSetupStatusFor(cachedUserId)?.maskedGmail)
    }
    var forgotMode by remember { mutableStateOf(false) }
    var showRecoverySetup by remember { mutableStateOf(false) }
    // System Back leaves the same way: no fingerprint prompt on exit.
    com.drdisagree.teledrive.presentation.common.AppBackHandler(
        enabled = !showRecoverySetup && !forgotMode
    ) { leave() }
    fun refreshStatus() {
        // Local status first (PIN screen shows at once); the network
        // recovery check runs beside it, never in front of it.
        scope.launch {
            status = vault.status()
            // Cloud-vault flag refreshes behind the first screen.
            status = vault.refreshCloudVault()
        }
        scope.launch {
            runCatching { recoveryBackend.setupStatus() }.onSuccess {
                recoveryComplete = it.complete
                maskedGmail = it.maskedGmail
            }.onFailure {
                // Transient failure proves nothing: keep the last known
                // state (or unknown). Inventing "not set up" here showed
                // the old-vault reset pane to recovery-Ready users.
            }
        }
    }
    LaunchedEffect(Unit) { refreshStatus() }
    LaunchedEffect(recoveryBackend) {
        recoveryBackend.escrowWarning.collect { warning ->
            if (warning != null) message = warning
        }
    }

    fun bindBiometric(userId: Long) {
        val cipher = vault.biometricBindCipher(userId) ?: return
        biometric.promptCrypto(
            tr("Turn on fingerprint for Hidden files"),
            cipher,
            onSuccess = { authed ->
                scope.launch {
                    if (!vault.storeBiometricWrap(userId, authed)) {
                        message = tr("Fingerprint unlock couldn't be turned on. Your PIN still works.")
                    }
                }
            },
            onFailed = { msg -> msg?.let { message = it } }
        )
    }

    // Auto-lock on background / leaving: session key is wiped.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                // Backgrounding locks the vault; navigating Back also
                // stops this screen, but then the unlock pane must not
                // reappear (it fired a useless fingerprint prompt).
                if (!leaving) unlocked = false
                vault.lock()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            vault.lock()
        }
    }

    val userId = when (val st = status) {
        is HiddenVaultRepository.Status.NeedsSetup -> st.userId
        is HiddenVaultRepository.Status.Ready -> st.userId
        is HiddenVaultRepository.Status.Blocked -> st.userId
        else -> null
    }
    var seenUserId by remember { mutableStateOf<Long?>(null) }
    LaunchedEffect(userId) {
        val prev = seenUserId
        if (prev != null && userId != null && prev != userId) {
            // Account switched under this screen: nothing from the old
            // account (unlock, gate, recovery state) may carry over.
            unlocked = false
            forgotMode = false
            restoreMode = false
            showRecoverySetup = false
            gate = null
            gateCheckFailed = false
            gateUserChanged = false
            recoveryComplete = null
            maskedGmail = null
            message = null
            vault.lock()
            refreshStatus()
            gateRetryTick++
        }
        if (userId != null) seenUserId = userId
    }

    if (showRecoverySetup) {
        com.drdisagree.teledrive.presentation.applock.GFullScreen(
            onDismiss = { showRecoverySetup = false }
        ) {
            com.drdisagree.teledrive.presentation.security.RecoverySetupScreen(
                backend = recoveryBackend,
                onBack = { showRecoverySetup = false },
                onComplete = { status ->
                    recoveryComplete = status.complete
                    maskedGmail = status.maskedGmail
                    showRecoverySetup = false
                    refreshStatus()
                },
                onRestoreOldVault = {
                    showRecoverySetup = false
                    restoreMode = true
                }
            )
        }
        return
    }
    Box(Modifier.fillMaxSize().background(G.bgBrush).safeDrawingPadding()) {
        when {
            forgotMode -> com.drdisagree.teledrive.presentation.security.ForgotRecoveryHost(
                backend = recoveryBackend,
                maskedGmail = maskedGmail,
                userIdHint = userId,
                onBack = { forgotMode = false },
                onCancelled = {
                    gateUserChanged = true
                    gate = PendingRecovery.NotVerified
                    forgotMode = false
                },
                onDone = { forgotMode = false },
                onSetNewPassword = { requestId, newPassword ->
                    // Null = success (host then closes); a message
                    // keeps the new-PIN screen open with the error.
                    runCatching {
                        recoveryBackend.finishRecovery(requestId, newPassword)
                    }.fold(
                        onSuccess = {
                            message = tr("Hidden PIN changed. Old sessions are closed.")
                            refreshStatus()
                            null
                        },
                        onFailure = {
                            it.message ?: tr("Recovery could not be finished.")
                        }
                    )
                }
            )
            busy != null -> BusyPane(busy!!)
            pendingSetup != null -> RecoveryPane(
                code = pendingSetup!!.code,
                onCancel = { pendingSetup = null },
                onDone = {
                    // B3: commit only after the user saved the code.
                    val pending = pendingSetup!!
                    busy = tr("Creating your encrypted vault…")
                    scope.launch {
                        vault.commitSetup(pending)
                            .onSuccess {
                                pendingSetup = null
                                unlocked = true
                                refreshStatus()
                                if (setupBiometric && userId != null &&
                                    AuthBoundKeyStore.available()
                                ) {
                                    bindBiometric(userId)
                                }
                            }
                            .onFailure {
                                message = it.message
                                refreshStatus()
                            }
                        busy = null
                    }
                }
            )
            pendingRegenerate != null -> RecoveryPane(
                code = pendingRegenerate!!.code,
                onCancel = { pendingRegenerate = null },
                onDone = {
                    val pending = pendingRegenerate!!
                    busy = tr("Saving your new recovery code…")
                    scope.launch {
                        vault.commitRegenerate(pending)
                            .onSuccess {
                                pendingRegenerate = null
                                message = tr("New recovery code saved. The old code no longer works.")
                            }
                            .onFailure { message = it.message }
                        busy = null
                    }
                }
            )
            // Known vault on this phone: Enter PIN first, always.
            // The correct PIN (or fingerprint) opens Hidden offline
            // even when the recovery state is unknown, an old
            // challenge is waiting, or the server cannot be reached —
            // the recovery gate guards setup/forgot-PIN, never a PIN
            // the user already knows. A wrong PIN still cannot open
            // it (GochaoLock lockout + PIN-unwrap), and Forgot PIN
            // still goes through full recovery below.
            status is HiddenVaultRepository.Status.Ready &&
                !unlocked && !restoreMode && !leaving -> UnlockPane(
                leaving = leaving,
                userId = userId ?: 0L,
                onBack = leave,
                onUnlocked = { unlocked = true },
                onUseRecovery = { forgotMode = true },
                onMessage = { message = it }
            )
            status is HiddenVaultRepository.Status.Blocked && !restoreMode && !leaving -> Column {
                InfoPane(
                    title = tr("Hidden files need attention"),
                    body = (status as HiddenVaultRepository.Status.Blocked).message,
                    onBack = leave
                )
                Box(Modifier.padding(horizontal = 16.dp)) {
                    GOutlineButton(tr("Forgot PIN?"), Icons.Filled.Lock) { forgotMode = true }
                }
                Spacer(Modifier.height(10.dp))
                Box(Modifier.padding(horizontal = 16.dp)) {
                    GOutlineButton(tr("Restore with recovery code"), Icons.Filled.Lock) {
                        restoreMode = true
                    }
                }
            }
            status == null -> Column(Modifier.fillMaxSize()) {
                TopBar(tr("Hidden files"), leave, centerTitle = true)
                // No spinner: local status lands in a frame or two, and
                // the cached status normally skips this entirely.
                Box(
                    Modifier.weight(1f).fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    GIconTile(GIcons.Lock, G.Violet, size = 64.dp, shape = RoundedCornerShape(20.dp), iconSize = 30.dp)
                }
            }
            // Timer running and no local PIN to enter (new phone /
            // not set up here): straight to the timer. Cancel returns
            // to the normal screen; Back leaves. Never setup first.
            (gate is PendingRecovery.Waiting ||
                gate is PendingRecovery.WaitingElsewhere) &&
                !unlocked && !restoreMode ->
                com.drdisagree.teledrive.presentation.security.ForgotRecoveryHost(
                    backend = recoveryBackend,
                    maskedGmail = maskedGmail,
                    userIdHint = userId ?: cachedUserId,
                    onBack = leave,
                    onCancelled = {
                        gateUserChanged = true
                        gate = PendingRecovery.NotVerified
                        refreshStatus()
                    },
                    onDone = {
                        gateUserChanged = true
                        gate = PendingRecovery.None
                        refreshStatus()
                    },
                    onSetNewPassword = { requestId, newPassword ->
                        runCatching {
                            recoveryBackend.finishRecovery(requestId, newPassword)
                        }.fold(
                            onSuccess = {
                                message = tr("Hidden PIN changed. Old sessions are closed.")
                                refreshStatus()
                                null
                            },
                            onFailure = {
                                it.message
                                    ?: tr("Recovery could not be finished.")
                            }
                        )
                    }
                )
            // State unknown (legacy challenge / offline) and no vault
            // exists yet: neutral checking only, never a guessed
            // setup screen while a recovery wait may be running.
            gate == null && !unlocked && !restoreMode &&
                status is HiddenVaultRepository.Status.NeedsSetup &&
                ((status as HiddenVaultRepository.Status.NeedsSetup)
                    .cloudVaultExists == false ||
                    ((status as HiddenVaultRepository.Status.NeedsSetup)
                        .cloudVaultExists == true && !gateCheckFailed)) ->
                Column(Modifier.fillMaxSize()) {
                TopBar(tr("Hidden files"), leave, centerTitle = true)
                Box(
                    Modifier.weight(1f).fillMaxWidth().padding(horizontal = 24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        GIconTile(GIcons.Lock, G.Violet, size = 64.dp, shape = RoundedCornerShape(20.dp), iconSize = 30.dp)
                        if (gateCheckFailed) {
                            Spacer(Modifier.height(16.dp))
                            GText(
                                tr("Couldn't check your recovery wait. Check your connection and try again."),
                                13.5.sp, color = G.muted, align = TextAlign.Center,
                                lineHeight = 18.sp,
                            )
                            Spacer(Modifier.height(14.dp))
                            GButton(tr("Try again")) {
                                gateCheckFailed = false
                                gateRetryTick++
                            }
                        }
                    }
                }
            }
            restoreMode -> RestorePane(
                onBack = { restoreMode = false },
                onRestore = { code, pin ->
                    busy = tr("Restoring your Hidden vault…")
                    scope.launch {
                        vault.restore(code, pin)
                            .onSuccess {
                                restoreMode = false
                                unlocked = true
                                message = tr("Hidden files restored on this phone.")
                                refreshStatus()
                            }
                            .onFailure { message = it.message }
                        busy = null
                    }
                }
            )
            leaving -> Box(Modifier.fillMaxSize())
            status is HiddenVaultRepository.Status.NotConnected -> InfoPane(
                title = tr("Connect Telegram first"),
                body = tr("Hidden files are encrypted and stored in your own Telegram. Connect your Telegram account, then come back here."),
                onBack = leave
            )
            // Pro gate: a brand-new vault is Pro when subscription is on
            // and the user is Free (panel key "vault"). An existing vault
            // (cloudVaultExists / Ready) always stays accessible, so Pro
            // expiry never traps the user's own files.
            status is HiddenVaultRepository.Status.NeedsSetup &&
                (status as HiddenVaultRepository.Status.NeedsSetup).cloudVaultExists == false &&
                proGate.locked(ProFeature.VAULT) -> Column {
                InfoPane(
                    title = tr("Hidden files is a Pro feature"),
                    body = tr("Get Pro to turn on Hidden files. Your existing files are not changed."),
                    onBack = leave
                )
                Box(Modifier.padding(horizontal = 16.dp)) {
                    GButton(tr("Get Pro")) { proGate.openPro() }
                }
            }
            // Vault existence not known yet (first open after relogin /
            // data clear, scan still running or offline): never guess.
            // Showing Create PIN here trapped existing-vault users with
            // "A Hidden vault already exists…" after they typed their PIN.
            status is HiddenVaultRepository.Status.NeedsSetup &&
                (status as HiddenVaultRepository.Status.NeedsSetup).cloudVaultExists == null -> Column {
                InfoPane(
                    title = tr("Checking your Hidden vault…"),
                    body = tr("We are checking whether this Telegram account already has a Hidden vault. Nothing is created until this check finishes."),
                    onBack = leave
                )
                Box(Modifier.padding(horizontal = 16.dp)) {
                    GButton(tr("Try again")) { refreshStatus() }
                }
                Spacer(Modifier.height(10.dp))
                Box(Modifier.padding(horizontal = 16.dp)) {
                    GOutlineButton(tr("Restore with recovery code"), Icons.Filled.Lock) {
                        restoreMode = true
                    }
                }
                Spacer(Modifier.height(10.dp))
                Box(Modifier.padding(horizontal = 16.dp)) {
                    GOutlineButton(tr("Forgot PIN?"), Icons.Filled.Lock) {
                        forgotMode = true
                    }
                }
            }
            // Recovery first for every new setup — even when an old cloud
            // vault exists (that bypass sent users straight to Create PIN
            // with no recovery setup). An existing PIN (Ready) still goes
            // straight to Enter PIN below, so nobody is trapped.
            status is HiddenVaultRepository.Status.NeedsSetup &&
                (status as HiddenVaultRepository.Status.NeedsSetup)
                    .cloudVaultExists == false &&
                recoveryComplete == null -> Column(Modifier.fillMaxSize()) {
                TopBar(tr("Hidden files"), leave, centerTitle = true)
                Box(
                    Modifier.weight(1f).fillMaxWidth().padding(horizontal = 24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        GIconTile(GIcons.Lock, G.Violet, size = 64.dp, shape = RoundedCornerShape(20.dp), iconSize = 30.dp)
                        Spacer(Modifier.height(16.dp))
                        GText(
                            tr("Couldn't check your recovery wait. Check your connection and try again."),
                            13.5.sp, color = G.muted, align = TextAlign.Center,
                            lineHeight = 18.sp,
                        )
                        Spacer(Modifier.height(14.dp))
                        GButton(tr("Try again")) { refreshStatus() }
                    }
                }
            }
            status is HiddenVaultRepository.Status.NeedsSetup &&
                (status as HiddenVaultRepository.Status.NeedsSetup).cloudVaultExists == true &&
                recoveryComplete == false -> TrappedOldVaultPane(
                onBack = leave,
                onRestore = { restoreMode = true },
                onReset = {
                    busy = tr("Deleting the old Hidden vault…")
                    scope.launch {
                        vault.resetOldVault()
                            .onSuccess {
                                message = tr("Old Hidden vault deleted. Now set up recovery, then create your Hidden PIN.")
                                refreshStatus()
                                showRecoverySetup = true
                            }
                            .onFailure { message = it.message }
                        busy = null
                    }
                }
            )
            // Existing cloud vault but this phone has no local PIN/key
            // wrap (relogin after data clear, new phone): restore flow
            // only — the PIN alone cannot unwrap the vault key on a
            // phone that never held it, so recovery (or the saved
            // recovery code) is still required here, and the same PIN
            // can be set again after it. Create PIN could never
            // succeed — prepareSetup finds the existing vault and
            // fails. Also shown while the recovery state is still
            // unknown (offline): restore/forgot are safe either way,
            // unlike the reset pane above.
            status is HiddenVaultRepository.Status.NeedsSetup &&
                (status as HiddenVaultRepository.Status.NeedsSetup).cloudVaultExists == true &&
                recoveryComplete != false -> ExistingVaultPane(
                onBack = leave,
                onForgot = { forgotMode = true },
                onRestore = { restoreMode = true }
            )
            status is HiddenVaultRepository.Status.NeedsSetup &&
                recoveryComplete != true -> Column {
                InfoPane(
                    title = tr("Set up recovery first"),
                    body = tr("Hidden files need the one-time Gmail, Telegram and Authenticator recovery setup before they can be turned on. Open More → Security to check recovery setup. Existing Hidden files are not changed."),
                    onBack = leave
                )
                Box(Modifier.padding(horizontal = 16.dp)) {
                    GButton(tr("Set up recovery")) { showRecoverySetup = true }
                }
            }
            status is HiddenVaultRepository.Status.NeedsSetup -> SetupPane(
                cloudVaultExists =
                    (status as HiddenVaultRepository.Status.NeedsSetup).cloudVaultExists == true,
                onBack = leave,
                onRestore = { restoreMode = true },
                onSetup = { pin, useBiometric ->
                    setupBiometric = useBiometric
                    busy = tr("Preparing your encrypted vault…")
                    scope.launch {
                        vault.prepareSetup(pin)
                            .onSuccess { pendingSetup = it }
                            .onFailure {
                                message = it.message
                                // If a vault turned up during the scan,
                                // re-route to restore instead of leaving
                                // the user on Create PIN.
                                refreshStatus()
                            }
                        busy = null
                    }
                }
            )
            !unlocked -> UnlockPane(
                leaving = leaving,
                userId = userId ?: 0L,
                onBack = leave,
                onUnlocked = { unlocked = true },
                onUseRecovery = { forgotMode = true },
                onMessage = { message = it }
            )
            else -> VaultPane(
                userId = userId ?: 0L,
                message = message,
                onMessage = { message = it },
                onBack = leave,
                onShowRecovery = { pendingRegenerate = it },
                onBusy = { busy = it },
                onBindBiometric = { uid -> bindBiometric(uid) }
            )
        }
    }
    if (message != null && !unlocked && pendingSetup == null &&
        pendingRegenerate == null && busy == null
    ) {
        AlertDialog(
            onDismissRequest = { message = null },
            title = { GText(tr("Hidden files"), 16.sp, FontWeight.Bold) },
            text = { GText(message!!, 14.sp, color = G.muted) },
            confirmButton = { TextButton(onClick = { message = null }) { GText(tr("OK"), 14.sp) } }
        )
    }
}

@Composable
private fun TopBar(
    title: String,
    onBack: () -> Unit,
    centerTitle: Boolean = false,
    trailing: @Composable () -> Unit = {}
) {
    if (centerTitle) {
        Box(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
            contentAlignment = Alignment.Center
        ) {
            GText(title, 18.sp, FontWeight.Bold, align = TextAlign.Center)
            IconButton(onClick = onBack, modifier = Modifier.align(Alignment.CenterStart)) {
                GRoundIcon(Icons.AutoMirrored.Filled.ArrowBack, size = 40.dp, iconSize = 20.dp, contentDescription = tr("Back"), tint = G.text)
            }
        }
        return
    }
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack) {
            GRoundIcon(Icons.AutoMirrored.Filled.ArrowBack, size = 40.dp, iconSize = 20.dp, contentDescription = tr("Back"), tint = G.text)
        }
        GText(title, 18.sp, FontWeight.Bold, modifier = Modifier.weight(1f))
        trailing()
    }
}

@Composable
private fun BusyPane(text: String) {
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        CircularProgressIndicator(color = G.TgBlue)
        Spacer(Modifier.height(14.dp))
        GText(text, 14.5.sp, color = G.muted, align = TextAlign.Center)
    }
}

@Composable
private fun InfoPane(title: String, body: String, onBack: () -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        TopBar(tr("Hidden files"), onBack)
        Column(Modifier.padding(16.dp)) {
            GIconTile(Icons.Filled.Lock, G.Violet, size = 52.dp, iconSize = 25.dp)
            Spacer(Modifier.height(14.dp))
            GText(title, 18.sp, FontWeight.Bold)
            Spacer(Modifier.height(10.dp))
            GText(body, 14.sp, color = G.muted, lineHeight = 19.sp)
        }
    }
}

@Composable
private fun PinEntry(
    title: String,
    subtitle: String,
    error: String?,
    onComplete: (String) -> Unit
) {
    var entry by remember(title) { mutableStateOf("") }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        GText(title, 17.sp, FontWeight.Bold, align = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        GText(subtitle, 13.sp, color = G.muted, align = TextAlign.Center)
        Spacer(Modifier.height(18.dp))
        GPinDots(6, entry.length, error != null)
        Spacer(Modifier.height(12.dp))
        Box(Modifier.height(30.dp), contentAlignment = Alignment.Center) {
            if (error != null) GText(error, 13.sp, color = G.Danger, align = TextAlign.Center)
        }
        com.drdisagree.teledrive.presentation.applock.GKeypad(
            enabled = true,
            leftKey = null,
            onLeft = {},
            onDigit = { d ->
                if (entry.length < 6) {
                    entry += d
                    if (entry.length == 6) {
                        val pin = entry
                        entry = ""
                        onComplete(pin)
                    }
                }
            },
            onBackspace = { if (entry.isNotEmpty()) entry = entry.dropLast(1) }
        )
    }
}

@Composable
private fun SetupPane(
    cloudVaultExists: Boolean,
    onBack: () -> Unit,
    onRestore: () -> Unit,
    onSetup: (String, Boolean) -> Unit
) {
    val biometric = LocalBiometricUnlocker.current
    var first by remember { mutableStateOf<String?>(null) }
    var entry by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var useBiometric by remember { mutableStateOf(false) }
    // Create-password uses the exact same first interface as unlock
    // (folder card, centred keypad, Forgot PIN at the bottom) instead
    // of the old separate second page (build 220 video).
    Column(Modifier.fillMaxSize()) {
        TopBar(tr("Hidden files"), onBack, centerTitle = true)
        GLockContent(
            title = if (first == null) tr("Create a 6-digit Hidden PIN")
            else tr("Enter it again"),
            kind = GochaoLock.Kind.PIN,
            pinLength = 6,
            entry = entry,
            error = error,
            enabled = true,
            showBiometric = false,
            subtitle = if (first == null) tr("Only for Hidden files")
            else tr("Confirm your Hidden PIN"),
            forgotLabel = tr("Forgot PIN?"),
            folderHeader = true,
            modifier = Modifier.weight(1f),
            onEntry = { v ->
                entry = v; error = null
                if (v.length == 6) {
                    entry = ""
                    if (first == null) {
                        first = v
                    } else if (v == first) {
                        onSetup(v, useBiometric)
                    } else {
                        error = tr("PINs don't match. Start again.")
                        first = null
                    }
                }
            },
            onForgot = if (cloudVaultExists) onRestore else null,
            extraContent = {
                if (biometric.available()) {
                    Spacer(Modifier.height(12.dp))
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        GRoundIcon(Icons.Filled.Fingerprint, size = 36.dp, iconSize = 19.dp, tint = G.TgBlue)
                        Spacer(Modifier.size(10.dp))
                        Column(Modifier.weight(1f)) {
                            GText(tr("Fingerprint / face unlock"), 13.5.sp, FontWeight.SemiBold)
                            GText(tr("For Hidden files only"), 11.5.sp, color = G.muted)
                        }
                        Switch(
                            checked = useBiometric,
                            onCheckedChange = { useBiometric = it },
                            colors = gSwitchColors()
                        )
                    }
                }
            }
        )
    }
}

/**
 * Existing cloud vault + recovery setup Ready + no local PIN/key wrap
 * on this phone. The vault auto-restores from Telegram/server through
 * the recovery verification (Forgot PIN path, where the same PIN can
 * be set again) or the saved recovery code — never through Create PIN,
 * which cannot open an existing vault.
 */
@Composable
private fun ExistingVaultPane(
    onBack: () -> Unit,
    onForgot: () -> Unit,
    onRestore: () -> Unit
) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState(), overscrollEffect = null)) {
        TopBar(tr("Hidden files"), onBack, centerTitle = true)
        Column(Modifier.padding(horizontal = 16.dp)) {
            GIconTile(GIcons.Lock, G.Violet, size = 52.dp, iconSize = 25.dp)
            Spacer(Modifier.height(14.dp))
            GText(tr("Restore Hidden files"), 18.sp, FontWeight.Bold)
            Spacer(Modifier.height(10.dp))
            GText(
                tr("A Hidden vault already exists for this Telegram account.") + " " +
                    tr("It is not set up on this phone yet, so restore it to open your hidden files. You can set the same PIN again after recovery checks."),
                14.sp, color = G.muted, lineHeight = 19.sp
            )
            Spacer(Modifier.height(16.dp))
            GButton(tr("Restore Hidden files")) { onForgot() }
            Spacer(Modifier.height(10.dp))
            GOutlineButton(tr("Restore with recovery code"), Icons.Filled.Lock) {
                onRestore()
            }
            Spacer(Modifier.height(10.dp))
            GText(tr("Forgot PIN?"), 15.sp, FontWeight.SemiBold, color = G.TgBlue,
                modifier = Modifier.align(Alignment.CenterHorizontally)
                    .clip(RoundedCornerShape(10.dp))
                    .gClickable(onClick = onForgot)
                    .padding(horizontal = 12.dp, vertical = 8.dp))
            Spacer(Modifier.height(22.dp))
        }
    }
}

/**
 * Trapped state: old cloud vault + no local PIN + recovery incomplete.
 * Restore keeps the files; reset deletes them forever and only runs
 * after the explicit warning + tick + confirm. Never silent.
 */
@Composable
private fun TrappedOldVaultPane(
    onBack: () -> Unit,
    onRestore: () -> Unit,
    onReset: () -> Unit
) {
    var confirmReset by remember { mutableStateOf(false) }
    var understood by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState(), overscrollEffect = null)) {
        TopBar(tr("Hidden files"), onBack, centerTitle = true)
        Column(Modifier.padding(horizontal = 16.dp)) {
            GIconTile(Icons.Filled.Lock, G.Violet, size = 52.dp, iconSize = 25.dp)
            Spacer(Modifier.height(14.dp))
            GText(tr("Old Hidden files found"), 18.sp, FontWeight.Bold)
            Spacer(Modifier.height(10.dp))
            GText(
                tr("An old Hidden vault exists for this Telegram account, but it is not set up on this phone. Recovery setup cannot finish until you restore it or reset it."),
                14.sp, color = G.muted, lineHeight = 19.sp
            )
            Spacer(Modifier.height(10.dp))
            GText(
                tr("Restore keeps your old hidden files. Reset deletes them forever — they cannot be recovered."),
                13.5.sp, color = G.Danger, lineHeight = 18.sp
            )
            Spacer(Modifier.height(16.dp))
            GButton(tr("Restore with recovery code")) { onRestore() }
            Spacer(Modifier.height(10.dp))
            if (!confirmReset) {
                GOutlineButton(tr("Reset old Hidden vault"), Icons.Filled.Delete) {
                    confirmReset = true
                }
            } else {
                GText(
                    tr("Reset deletes the old Hidden vault and every file hidden in it, forever. This cannot be undone."),
                    13.5.sp, color = G.Danger, lineHeight = 18.sp
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = understood,
                        onCheckedChange = { understood = it },
                        colors = gCheckboxColors()
                    )
                    Spacer(Modifier.size(6.dp))
                    GText(
                        tr("I understand my old hidden files will be deleted forever."),
                        13.sp, modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(10.dp))
                GButton(tr("Delete old vault and continue"), enabled = understood) {
                    onReset()
                }
                Spacer(Modifier.height(10.dp))
                GOutlineButton(tr("Cancel"), Icons.AutoMirrored.Filled.ArrowBack) {
                    confirmReset = false
                    understood = false
                }
            }
            Spacer(Modifier.height(22.dp))
        }
    }
}

@Composable
private fun RestorePane(onBack: () -> Unit, onRestore: (String, String) -> Unit) {
    var code by remember { mutableStateOf("") }
    var pinStep by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState(), overscrollEffect = null)) {
        TopBar(tr("Restore Hidden files"), onBack)
        Column(Modifier.padding(horizontal = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            if (!pinStep) {
                GText(
                    tr("On a new phone your PIN alone is not enough — enter the ") +
                        tr("Hidden recovery code you saved when you set up Hidden files."),
                    13.5.sp, color = G.muted, align = TextAlign.Center, lineHeight = 18.sp
                )
                Spacer(Modifier.height(15.dp))
                OutlinedTextField(
                    value = code,
                    onValueChange = { code = it.uppercase() },
                    label = { GText(tr("Recovery code"), 13.sp) },
                    singleLine = false,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(14.dp))
                GButton(tr("Continue"), enabled = code.isNotBlank()) { pinStep = true }
            } else {
                PinEntry(
                    tr("Create a 6-digit Hidden PIN"),
                    tr("For this phone"),
                    null
                ) { pin -> onRestore(code, pin) }
            }
            Spacer(Modifier.height(22.dp))
        }
    }
}

@Composable
private fun RecoveryPane(code: String, onCancel: () -> Unit, onDone: () -> Unit) {
    val copier = LocalTextCopier.current
    var copied by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState(), overscrollEffect = null)) {
        TopBar(tr("Save your recovery code"), onCancel)
        Column(Modifier.padding(horizontal = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            GIconTile(Icons.Filled.Lock, G.Violet, size = 52.dp, iconSize = 25.dp)
            Spacer(Modifier.height(14.dp))
            GText(
                tr("This code is the only way back into Hidden files on a new phone. ") +
                    tr("Your PIN alone will not be enough. We do not send this code anywhere — copy it and keep it somewhere safe, outside this phone."),
                13.5.sp, color = G.muted, align = TextAlign.Center, lineHeight = 18.sp
            )
            Spacer(Modifier.height(16.dp))
            GCard(Modifier.fillMaxWidth()) {
                GText(code, 18.sp, FontWeight.Bold, align = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth())
            }
            Spacer(Modifier.height(12.dp))
            GOutlineButton(
                if (copied) tr("Copied") else tr("Copy code"),
                Icons.Filled.ContentCopy
            ) { copier.copy(code); copied = true }
            Spacer(Modifier.height(11.dp))
            GButton(tr("I saved it"), onClick = onDone)
            Spacer(Modifier.height(10.dp))
            GText(
                tr("Nothing is created until you tap \"I saved it\". If you go back now, this code is cancelled and nothing changes."),
                11.5.sp, color = G.muted, align = TextAlign.Center, lineHeight = 16.sp
            )
            Spacer(Modifier.height(22.dp))
        }
    }
}

@Composable
private fun UnlockPane(
    leaving: Boolean,
    userId: Long,
    onBack: () -> Unit,
    onUnlocked: () -> Unit,
    onUseRecovery: () -> Unit,
    onMessage: (String?) -> Unit
) {
    val lock = koinInject<GochaoLock>()
    val vault = koinInject<HiddenVaultRepository>()
    val proGate = LocalProGate.current
    val biometric = LocalBiometricUnlocker.current
    val scope = rememberCoroutineScope()
    val bioOn by lock.hiddenBiometric(userId).collectAsState(initial = false)
    var entry by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var lockoutUntil by remember { mutableLongStateOf(0L) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val lockedOut = lockoutUntil > now

    LaunchedEffect(lockedOut) {
        while (lockoutUntil > System.currentTimeMillis()) {
            delay(500); now = System.currentTimeMillis()
        }
        now = System.currentTimeMillis()
    }
    val askBio = {
        scope.launch {
            val wrapped = vault.biometricWrapped(userId)
            val cipher = wrapped?.let {
                AuthBoundKeyStore.decryptCipher(AuthBoundAliases.hidden(userId), it)
            }
            if (cipher == null) {
                // Key invalidated (new fingerprint enrolled) or missing:
                // biometric copy is dead, PIN is required.
                vault.clearBiometric(userId)
                error = tr("Fingerprint changed, so enter your Hidden PIN. You can turn fingerprint back on in Hidden settings.")
            } else {
                biometric.promptCrypto(
                    tr("Unlock Hidden files"),
                    cipher,
                    onSuccess = { authed ->
                        scope.launch {
                            if (vault.unlockWithBiometricCipher(userId, authed)) {
                                onUnlocked()
                            } else {
                                vault.clearBiometric(userId)
                                error = tr("Fingerprint unlock failed. Enter your Hidden PIN.")
                            }
                        }
                    },
                    onFailed = { msg -> msg?.let { error = it } }
                )
            }
        }
        Unit
    }
    // Fingerprint asks once, only for actually entering Hidden — never
    // again on recomposition, and never while leaving to Home.
    var bioAsked by remember { mutableStateOf(false) }
    LaunchedEffect(bioOn, leaving) {
        if (!leaving && !bioAsked && bioOn && biometric.available() &&
            AuthBoundKeyStore.available()
        ) {
            bioAsked = true
            askBio()
        }
    }

    Column(Modifier.fillMaxSize()) {
        TopBar(tr("Hidden files"), onBack, centerTitle = true)
        GLockContent(
            title = tr("Enter your PIN"),
            kind = GochaoLock.Kind.PIN,
            pinLength = 6,
            entry = entry,
            error = if (lockedOut) {
                trf("Too many wrong tries. Try again in %1\$s s", (lockoutUntil - now) / 1000 + 1)
            } else error,
            enabled = !lockedOut,
            showBiometric = bioOn && biometric.available() && AuthBoundKeyStore.available(),
            onEntry = { v ->
                entry = v; error = null
                if (v.length == 6) {
                    scope.launch {
                        when (val r = vault.unlockWithPin(userId, v)) {
                            GochaoLock.Check.Ok -> onUnlocked()
                            is GochaoLock.Check.Wrong -> {
                                error = if (r.attemptsLeft > 0) {
                                    trf("Wrong PIN · %1\$s tries left", r.attemptsLeft)
                                } else {
                                    tr("Couldn't unlock. Use your recovery code if the PIN is lost.")
                                }
                                entry = ""
                            }
                            is GochaoLock.Check.LockedOut -> {
                                lockoutUntil = r.until
                                now = System.currentTimeMillis()
                                entry = ""
                            }
                        }
                    }
                }
            },
            onBiometric = askBio,
            onForgot = onUseRecovery,
            subtitle = tr("Only for Hidden files"),
            forgotLabel = tr("Forgot PIN?"),
            folderHeader = true,
            modifier = Modifier.weight(1f)
        )
    }
}

private enum class VaultTab(val label: String, val categories: List<FileCategory>?) {
    ALL("All", null),
    PHOTOS("Photos", listOf(FileCategory.IMAGE)),
    VIDEOS("Videos", listOf(FileCategory.VIDEO)),
    AUDIO("Music", listOf(FileCategory.AUDIO)),
    DOCUMENTS("Documents", listOf(FileCategory.DOCUMENT, FileCategory.ARCHIVE, FileCategory.OTHER))
}

@Composable
private fun VaultPane(
    userId: Long,
    message: String?,
    onMessage: (String?) -> Unit,
    onBack: () -> Unit,
    onShowRecovery: (HiddenVaultRepository.PendingSetup) -> Unit,
    onBusy: (String?) -> Unit,
    onBindBiometric: (Long) -> Unit
) {
    val vault = koinInject<HiddenVaultRepository>()
    val proGate = LocalProGate.current
    val lock = koinInject<GochaoLock>()
    val phoneStorage =
        com.drdisagree.teledrive.presentation.platform.LocalPhoneStorage.current
    val shareLinks =
        koinInject<com.drdisagree.teledrive.presentation.pro.ShareLinks>()
    val fileRepository =
        koinInject<com.drdisagree.teledrive.domain.repository.FileRepository>()
    val copier = LocalTextCopier.current
    val scope = rememberCoroutineScope()
    // Warm cache first: the grid is there the moment Hidden opens.
    var entries by remember { mutableStateOf(vault.cachedEntries) }
    // Busy is a local overlay, never a full-screen swap: swapping the
    // whole screen disposed this pane and cancelled its coroutine scope
    // mid-open, so tapping a hidden file always "couldn't be opened".
    var localBusy by remember { mutableStateOf<String?>(null) }
    var confirmShare by remember { mutableStateOf(false) }
    // Bumped when an unhide-and-share copy lands, so the same
    // percentage bar as the share card plays here too.
    var linkCopyTick by remember { mutableStateOf(0) }
    var legacyAttempted by remember { mutableStateOf(false) }
    var tab by remember { mutableStateOf(VaultTab.ALL) }
    var selected by remember { mutableStateOf<Set<String>>(emptySet()) }
    var confirmDelete by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    // Swipeable Hidden viewer: snapshot of the visible entries (grid
    // order) plus the tapped one. Plain temp copies live and die inside
    // the viewer; nothing is decrypted before it opens.
    var viewing by remember {
        mutableStateOf<Pair<List<HiddenVaultRepository.Entry>, String>?>(null)
    }

    fun reload() {
        scope.launch {
            runCatching { vault.entries() }
                .onSuccess { entries = it }
                .onFailure {
                    onMessage(it.message)
                    if (entries == null) entries = emptyList()
                }
        }
    }
    LaunchedEffect(Unit) {
        // Old plain-hidden files secure themselves into the vault —
        // no "Old hidden files found" banner, no tap. A failure keeps
        // the file untouched and retries next time Hidden opens.
        if (!legacyAttempted) {
            legacyAttempted = true
            val migrated = runCatching { vault.migrateLegacyHidden() }
                .getOrDefault(emptyList())
            val failed = migrated.filter { !it.ok }
            if (failed.isNotEmpty()) {
                onMessage(
                    failed.first().message
                        ?: tr("An old hidden file couldn't be secured yet. It stays as it was and will retry next time.")
                )
            }
        }
        reload()
    }

    viewing?.let { (viewerEntries, startId) ->
        HiddenViewer(
            initialEntries = viewerEntries,
            startId = startId,
            onDismiss = { viewing = null },
            onUnhide = { entry, done ->
                // Same unhide as the selection bar: phone-origin goes
                // back to the phone (+ official gallery), cloud-origin
                // back to Cloud. Failure keeps it hidden safely.
                scope.launch {
                    val result = vault.unhide(
                        listOf(entry),
                        restorePhone = { e, plain ->
                            phoneStorage?.restoreToPhone(
                                plain.absolutePath, e.name,
                                e.record.mimeType,
                                e.record.originalPath
                            )
                        }
                    ).firstOrNull()
                    val ok = result?.ok == true
                    val text = if (ok) tr("Back where it was.")
                    else result?.message
                        ?: tr("Couldn't unhide this file. It stays hidden safely.")
                    onMessage(text)
                    if (ok) reload()
                    done(ok, text)
                }
            }
        )
    }

    val tabCategories = tab.categories
    val visible = entries.orEmpty().filter {
        tabCategories == null || it.fileCategory in tabCategories
    }
    val selectedEntries = entries.orEmpty().filter { it.id in selected }

    Column(Modifier.fillMaxSize()) {
        TopBar(
            if (selected.isEmpty()) tr("Hidden files") else trf("%1\$s selected", selected.size),
            onBack = { if (selected.isNotEmpty()) selected = emptySet() else onBack() }
        ) {
            IconButton(onClick = { showSettings = true }) {
                GRoundIcon(Icons.Filled.Settings, size = 40.dp, iconSize = 20.dp, contentDescription = tr("Hidden settings"), tint = G.text)
            }
        }
        com.drdisagree.teledrive.presentation.gochao.CategoryChipsRow(
            labels = VaultTab.entries.map { tr(it.label) },
            selectedIndex = VaultTab.entries.indexOf(tab),
            modifier = Modifier.padding(horizontal = 16.dp)
        ) { tab = VaultTab.entries[it] }
        Spacer(Modifier.height(12.dp))
        when {
            entries == null ->
                com.drdisagree.teledrive.presentation.components.skeleton.MediaGridSkeleton(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                    verticalSpacing = 10.dp,
                    withName = tab == VaultTab.AUDIO || tab == VaultTab.DOCUMENTS
                )
            visible.isEmpty() -> Column(
                Modifier.fillMaxWidth().padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                GIconTile(Icons.Filled.VisibilityOff, G.Violet, size = 52.dp, iconSize = 25.dp)
                Spacer(Modifier.height(12.dp))
                GText(tr("Nothing hidden here yet"), 15.5.sp, FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                GText(
                    tr("Select a file in Files or Gallery and choose Hide. ") +
                        tr("It will be encrypted and kept here, behind your Hidden PIN."),
                    13.sp, color = G.muted, align = TextAlign.Center, lineHeight = 18.sp
                )
            }
            else -> LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                val grouped = visible.sortedByDescending { it.createdAt }
                    .groupBy {
                        com.drdisagree.teledrive.presentation.common.Formatters
                            .dayStart(it.createdAt)
                    }
                grouped.forEach { (day, dayEntries) ->
                item(
                    span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) },
                    key = "day-$day"
                ) {
                    val label = when (
                        val bucket = com.drdisagree.teledrive.presentation.common
                            .Formatters.dayBucket(day)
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
                items(dayEntries, key = { it.id }) { entry ->
                    VaultCell(
                        entry = entry,
                        selected = entry.id in selected,
                        onClick = {
                            if (selected.isNotEmpty()) {
                                selected = if (entry.id in selected) selected - entry.id
                                else selected + entry.id
                            } else {
                                // Tap opens the swipeable Hidden viewer at
                                // this file (same order as the grid);
                                // long-press selects.
                                viewing = visible.sortedByDescending { it.createdAt } to entry.id
                            }
                        },
                        onLongClick = {
                            selected = if (entry.id in selected) selected - entry.id
                            else selected + entry.id
                        }
                    )
                }
                }
            }
        }
        GLinkCopiedBar(
            linkCopyTick,
            Modifier.padding(horizontal = 20.dp)
        )
        if (message != null) {
            GText(
                message, 12.5.sp, color = G.muted, align = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp)
            )
        }
        if (selected.isNotEmpty()) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(Modifier.weight(1f)) {
                    GOutlineButton(tr("Unhide"), Icons.Filled.Visibility) {
                        localBusy = tr("Unhiding…")
                        scope.launch {
                            val results = vault.unhide(
                                selectedEntries,
                                restorePhone = { entry, plain ->
                                    phoneStorage?.restoreToPhone(
                                        plain.absolutePath, entry.name,
                                        entry.record.mimeType,
                                        entry.record.originalPath
                                    )
                                }
                            )
                            val ok = results.count { it.ok }
                            onMessage(
                                if (ok == results.size) trf("%1\$s file(s) back in your files.", ok)
                                else trf("%1\$s unhidden. %2\$s stayed hidden safely.", ok, results.size - ok)
                            )
                            selected = emptySet()
                            localBusy = null
                            reload()
                        }
                    }
                }
                Box(Modifier.weight(1f)) {
                    GOutlineButton(
                        tr("Share"),
                        com.drdisagree.teledrive.presentation.gochao.GIcons.Upload
                    ) { confirmShare = true }
                }
                Box(Modifier.weight(1f)) {
                    GButton(tr("Delete"), color = G.Danger) { confirmDelete = true }
                }
            }
        }
    }

    if (localBusy != null) {
        AlertDialog(
            onDismissRequest = {},
            title = { GText(tr("Hidden files"), 16.sp, FontWeight.Bold) },
            text = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(color = G.TgBlue, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.size(12.dp))
                    GText(localBusy!!, 14.sp, color = G.muted)
                }
            },
            confirmButton = {}
        )
    }
    if (confirmShare) {
        // Hidden files are never shared encrypted: unhide first, then
        // the link is created from the restored plain file.
        AlertDialog(
            onDismissRequest = { confirmShare = false },
            title = { GText(tr("Share hidden file?"), 16.sp, FontWeight.Bold) },
            text = {
                GText(
                    tr("Hidden files can't be shared while hidden. Unhide it first, then a share link will be created."),
                    14.sp, color = G.muted
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmShare = false
                    localBusy = tr("Unhiding…")
                    val toShare = selectedEntries
                    scope.launch {
                        val results = vault.unhide(
                            toShare,
                            restorePhone = { entry, plain ->
                                phoneStorage?.restoreToPhone(
                                    plain.absolutePath, entry.name,
                                    entry.record.mimeType,
                                    entry.record.originalPath
                                )
                            }
                        )
                        val urls = mutableListOf<String>()
                        var failure: String? = null
                        // Share failed after unhide: hide it again
                        // through the same verified vault path, so a
                        // failed share never leaves the file unhidden.
                        suspend fun rehide(
                            r: HiddenVaultRepository.OpResult,
                            entry: HiddenVaultRepository.Entry?
                        ): Boolean = when {
                            r.restoredFileId != null -> {
                                val f = fileRepository
                                    .getFiles(listOf(r.restoredFileId))
                                    .firstOrNull()
                                f != null && vault.hide(listOf(f))
                                    .firstOrNull()?.ok == true
                            }
                            r.restoredPath != null && entry != null ->
                                vault.hidePhoneFiles(
                                    listOf(
                                        PhoneFile(
                                            path = r.restoredPath,
                                            name = r.name,
                                            bytes = entry.sizeBytes,
                                            modifiedAt = entry.createdAt,
                                            mimeType = entry.record.mimeType
                                        )
                                    ),
                                    deleteOriginal = {
                                        phoneStorage?.delete(it) == true
                                    },
                                    // Already-hidden file going back in:
                                    // never blocked by the Pro gate.
                                    allowWhenProLocked = true
                                ).firstOrNull()?.ok == true
                            else -> false
                        }
                        for ((index, r) in results.withIndex()) {
                            if (!r.ok) { failure = r.message; continue }
                            val entry = toShare.getOrNull(index)
                            val link = when {
                                r.restoredFileId != null -> {
                                    val f = fileRepository
                                        .getFiles(listOf(r.restoredFileId)).firstOrNull()
                                    if (f == null) null else shareLinks.create(f)
                                }
                                r.restoredPath != null -> shareLinks.createFromLocal(
                                    r.restoredPath,
                                    r.name,
                                    entry?.record?.mimeType ?: ""
                                )
                                else -> null
                            }
                            when (link) {
                                is com.drdisagree.teledrive.presentation.pro
                                    .ShareLinks.Result.Ok -> urls += link.url
                                else -> {
                                    val reason = (link as? com.drdisagree
                                        .teledrive.presentation.pro
                                        .ShareLinks.Result.Error)?.message
                                        ?: tr("Couldn't create a share link. Try again.")
                                    failure = if (rehide(r, entry)) {
                                        reason + " " + tr(
                                            "It stays hidden safely."
                                        )
                                    } else {
                                        tr(
                                            "Couldn't create a share link, and the file could not be hidden again. It is no longer hidden — hide it again from your files."
                                        )
                                    }
                                }
                            }
                        }
                        selected = emptySet()
                        localBusy = null
                        when {
                            urls.isNotEmpty() -> {
                                copier.copy(urls.joinToString("\n"))
                                linkCopyTick++
                                onMessage(
                                    tr("Share link copied. The file is no longer hidden.") +
                                        (failure?.let { " " + it } ?: "")
                                )
                            }
                            failure != null -> onMessage(failure)
                            else -> onMessage(
                                tr("Couldn't create a share link. The file stays hidden safely.")
                            )
                        }
                        reload()
                    }
                }) { GText(tr("Unhide & Share"), 14.sp, FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { confirmShare = false }) {
                    GText(tr("Cancel"), 14.sp)
                }
            }
        )
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { GText(tr("Delete permanently?"), 16.sp, FontWeight.Bold) },
            text = {
                GText(
                    trf("%1\$s hidden file(s) will be deleted forever. They will not go to the Recycle Bin and cannot be recovered.", selectedEntries.size),
                    14.sp, color = G.muted
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    localBusy = tr("Deleting…")
                    scope.launch {
                        val results = vault.deletePermanently(selectedEntries)
                        val failed = results.filter { !it.ok }
                        onMessage(
                            if (failed.isEmpty()) {
                                trf("%1\$s file(s) deleted permanently.", results.count { it.ok })
                            } else {
                                failed.first().message
                                    ?: tr("Couldn't delete this file.")
                            }
                        )
                        selected = emptySet()
                        localBusy = null
                        reload()
                    }
                }) { GText(tr("Delete"), 14.sp, color = G.Danger) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { GText(tr("Cancel"), 14.sp) }
            }
        )
    }
    if (showSettings) {
        HiddenSettingsDialog(
            userId = userId,
            onDismiss = { showSettings = false },
            onMessage = onMessage,
            onShowRecovery = { pending ->
                showSettings = false
                onShowRecovery(pending)
            },
            onBusy = { localBusy = it },
            onBindBiometric = onBindBiometric
        )
    }
    // keep lock referenced for settings dialog injection symmetry
    LaunchedEffect(lock) { }
}

/**
 * Opened Hidden file: swipe left/right through the Hidden list (grid
 * order), Unhide fixed at the bottom. Photo/video render inline;
 * audio/PDF/documents open in the in-app file viewer from their page
 * (share/open-in-another-app stay off — a plain temp copy must never
 * leave the app). Decrypted temps are deleted when the viewer closes,
 * including when backgrounding relocks the vault and disposes it.
 * After a successful unhide the viewer moves to the next Hidden file,
 * or back to the Hidden list when none are left.
 */
@Composable
private fun HiddenViewer(
    initialEntries: List<HiddenVaultRepository.Entry>,
    startId: String,
    onDismiss: () -> Unit,
    onUnhide: (HiddenVaultRepository.Entry, (Boolean, String) -> Unit) -> Unit
) {
    var pages by remember { mutableStateOf(initialEntries) }
    val pagerState = rememberPagerState(
        initialPage = initialEntries.indexOfFirst { it.id == startId }.coerceAtLeast(0)
    ) { pages.size }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    // Decrypted plain copies by entry id; wiped with the viewer.
    val plainFiles = remember { mutableStateMapOf<String, File>() }
    DisposableEffect(Unit) {
        onDispose {
            plainFiles.values.forEach { file ->
                runCatching { file.parentFile?.deleteRecursively() }
            }
            plainFiles.clear()
        }
    }
    LaunchedEffect(pages.size) {
        if (pages.isNotEmpty() && pagerState.currentPage >= pages.size) {
            pagerState.scrollToPage(pages.lastIndex)
        }
    }
    val current = pages.getOrNull(
        pagerState.currentPage.coerceAtMost(pages.lastIndex.coerceAtLeast(0))
    )

    Dialog(
        onDismissRequest = { if (!busy) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            Modifier.fillMaxSize().background(Color.Black)
                .safeDrawingPadding()
                .padding(horizontal = 8.dp, vertical = 12.dp)
        ) {
            GPhotoViewerTopBar(
                title = current?.name ?: "",
                onBack = { if (!busy) onDismiss() }
            )
            Spacer(Modifier.height(12.dp))
            HorizontalPager(
                state = pagerState,
                userScrollEnabled = !busy,
                modifier = Modifier.fillMaxWidth().weight(1f)
            ) { page ->
                val entry = pages.getOrNull(page)
                if (entry != null) {
                    HiddenViewerPage(
                        entry = entry,
                        active = page == pagerState.currentPage ||
                            page == pagerState.targetPage,
                        plainFiles = plainFiles
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Box(Modifier.fillMaxWidth()) {
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))
                        .background(Color(0xFF1C1C1E))
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    Box(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                            .background(
                                if (busy) Color.White.copy(alpha = 0.35f) else Color.White
                            )
                            .gClickable(role = Role.Button, enabled = !busy && current != null) {
                                val target = current ?: return@gClickable
                                busy = true
                                message = tr("Unhiding…")
                                onUnhide(target) { ok, text ->
                                    busy = false
                                    message = text
                                    if (ok) {
                                        plainFiles.remove(target.id)?.let { file ->
                                            runCatching {
                                                file.parentFile?.deleteRecursively()
                                            }
                                        }
                                        pages = pages.filterNot { it.id == target.id }
                                        if (pages.isEmpty()) onDismiss()
                                    }
                                }
                            }
                            .padding(vertical = 14.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (busy) {
                                CircularProgressIndicator(
                                    color = Color.Black.copy(alpha = 0.55f),
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.size(10.dp))
                            }
                            GText(
                                if (busy) tr("Unhiding…") else tr("Unhide"),
                                16.sp, FontWeight.Bold,
                                color = Color.Black.copy(alpha = if (busy) 0.55f else 1f)
                            )
                        }
                    }
                }
                ViewerToast(
                    message,
                    Modifier.align(Alignment.TopCenter).offset(y = (-54).dp)
                )
            }
        }
    }
}

/** One Hidden page: decrypts on becoming current/incoming, then shows it. */
@Composable
private fun HiddenViewerPage(
    entry: HiddenVaultRepository.Entry,
    active: Boolean,
    plainFiles: MutableMap<String, File>
) {
    val vault = koinInject<HiddenVaultRepository>()
    var failed by remember(entry.id) { mutableStateOf(false) }
    var opening by remember(entry.id) { mutableStateOf(false) }
    val plain = plainFiles[entry.id]
    LaunchedEffect(entry.id, active) {
        if (!active || plain != null || opening) return@LaunchedEffect
        opening = true; failed = false
        val decrypted = vault.openForPreview(entry)
        opening = false
        if (decrypted == null) failed = true else plainFiles[entry.id] = decrypted
    }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        when {
            failed -> GText(
                tr("This hidden file couldn't be opened. It stays hidden safely."),
                14.sp, color = Color.White, align = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 32.dp)
            )
            plain == null -> CircularProgressIndicator(color = G.TgBlue)
            entry.fileCategory == FileCategory.IMAGE -> AsyncImage(
                model = plain,
                contentDescription = entry.name,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize()
            )
            entry.fileCategory == FileCategory.VIDEO -> if (active) {
                PhoneVideoPlayer(plain.absolutePath, Modifier.fillMaxSize())
            } else {
                GText(entry.name, 14.sp, color = Color.White, maxLines = 1)
            }
            else -> {
                // Audio/PDF/document: page card, tap opens the in-app
                // viewer (no share, no open-in-another-app).
                var showFile by remember(entry.id) { mutableStateOf(false) }
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(horizontal = 32.dp)
                        .gClickable(role = Role.Button) { showFile = true }
                        .padding(16.dp)
                ) {
                    GIconTile(GIcons.File, G.Violet, size = 64.dp, iconSize = 30.dp)
                    Spacer(Modifier.height(14.dp))
                    GText(
                        entry.name, 15.sp, FontWeight.SemiBold,
                        color = Color.White, align = TextAlign.Center
                    )
                    Spacer(Modifier.height(6.dp))
                    GText(
                        Formatters.bytes(entry.sizeBytes),
                        13.sp, color = Color.White.copy(alpha = 0.7f)
                    )
                    Spacer(Modifier.height(14.dp))
                    GText(tr("Open"), 14.sp, FontWeight.Bold, color = G.TgBlue)
                }
                if (showFile) {
                    LocalPlatformScreens.current.PhoneFileViewer(
                        file = PhoneFile(
                            path = plain.absolutePath,
                            name = entry.name,
                            bytes = plain.length(),
                            modifiedAt = plain.lastModified(),
                            mimeType = entry.record.mimeType
                        ),
                        allowShare = false,
                        onDismiss = { showFile = false }
                    )
                }
            }
        }
    }
}

@Composable
private fun VaultCell(
    entry: HiddenVaultRepository.Entry,
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit = onClick
) {
    val vault = koinInject<HiddenVaultRepository>()
    // Preview only ever loads here, inside the unlocked vault; nothing
    // hidden is cached or shown outside this screen.
    val thumb by produceState<ImageBitmap?>(null, entry.id) {
        value = if (entry.fileCategory == FileCategory.IMAGE) {
            vault.previewBytes(entry)?.let { bytes ->
                decodeVaultThumb(bytes)
            }
        } else null
    }
    val kind = when (entry.fileCategory) {
        FileCategory.IMAGE ->
            com.drdisagree.teledrive.presentation.components.MeghCardKind.PHOTO
        FileCategory.VIDEO ->
            com.drdisagree.teledrive.presentation.components.MeghCardKind.VIDEO
        FileCategory.AUDIO ->
            com.drdisagree.teledrive.presentation.components.MeghCardKind.MUSIC
        else -> com.drdisagree.teledrive.presentation.components.MeghCardKind.DOCUMENT
    }
    com.drdisagree.teledrive.presentation.components.MeghMediaCard(
        kind = kind,
        name = entry.name,
        typeLabel = com.drdisagree.teledrive.presentation.components
            .meghTypeLabel(entry.name),
        selected = selected,
        onClick = onClick,
        onLongClick = onLongClick
    ) {
        if (thumb != null) {
            Image(
                bitmap = thumb!!,
                contentDescription = entry.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else when (kind) {
            com.drdisagree.teledrive.presentation.components.MeghCardKind.MUSIC ->
                com.drdisagree.teledrive.presentation.components.MusicCoverFallback()
            com.drdisagree.teledrive.presentation.components.MeghCardKind.DOCUMENT ->
                com.drdisagree.teledrive.presentation.components.DocumentCoverFallback(
                    com.drdisagree.teledrive.presentation.components
                        .meghTypeLabel(entry.name)
                )
            else -> Box(
                Modifier.fillMaxSize().background(G.innerBox),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    categoryIcon(entry.fileCategory), null,
                    tint = G.chipFg, modifier = Modifier.size(30.dp)
                )
            }
        }
    }
}

private fun categoryIcon(category: FileCategory): ImageVector = when (category) {
    FileCategory.IMAGE -> GIcons.Image
    FileCategory.VIDEO -> GIcons.Video
    FileCategory.AUDIO -> GIcons.Music
    else -> GIcons.Doc
}

@Composable
private fun HiddenSettingsDialog(
    userId: Long,
    onDismiss: () -> Unit,
    onMessage: (String?) -> Unit,
    onShowRecovery: (HiddenVaultRepository.PendingSetup) -> Unit,
    onBusy: (String?) -> Unit,
    onBindBiometric: (Long) -> Unit
) {
    val lock = koinInject<GochaoLock>()
    val vault = koinInject<HiddenVaultRepository>()
    val proGate = LocalProGate.current
    val biometric = LocalBiometricUnlocker.current
    val scope = rememberCoroutineScope()
    val bioOn by lock.hiddenBiometric(userId).collectAsState(initial = false)
    var step by remember { mutableStateOf("menu") } // menu | verify | newpin
    var pendingAction by remember { mutableStateOf("") }
    var firstPin by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    fun requirePin(action: String) {
        pendingAction = action
        step = "verify"
        error = null
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { GText(tr("Hidden settings"), 16.sp, FontWeight.Bold) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState(), overscrollEffect = null)) {
                when (step) {
                    "menu" -> {
                        SettingsRow(tr("Change Hidden PIN"), tr("Needs your current PIN")) {
                            requirePin("pin")
                        }
                        if (biometric.available() && AuthBoundKeyStore.available()) {
                            Row(
                                Modifier.fillMaxWidth().padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f)) {
                                    GText(tr("Fingerprint / face unlock"), 14.sp, FontWeight.SemiBold)
                                    GText(tr("Changing this needs your Hidden PIN"), 11.5.sp, color = G.muted)
                                }
                                Switch(
                                    checked = bioOn,
                                    onCheckedChange = { requirePin(if (it) "bioOn" else "bioOff") },
                                    colors = gSwitchColors()
                                )
                            }
                        }
                        SettingsRow(
                            tr("New recovery code"),
                            tr("Shown first; the old code stops working only after you save the new one")
                        ) { requirePin("recovery") }
                        Spacer(Modifier.height(8.dp))
                        GText(
                            tr("There is no Telegram-code reset for Hidden files. ") +
                                tr("Only your PIN (this phone), fingerprint (this phone) or recovery code (new phone) opens it. In Telegram, hidden files appear as generic locked files — names and contents stay encrypted."),
                            11.5.sp, color = G.muted, lineHeight = 16.sp
                        )
                    }
                    "verify" -> PinEntry(
                        tr("Enter your current Hidden PIN"),
                        tr("To confirm it's you"),
                        error
                    ) { pin ->
                        scope.launch {
                            when (val r = lock.verifyHiddenPin(userId, pin)) {
                                GochaoLock.Check.Ok -> {
                                    error = null
                                    when (pendingAction) {
                                        "pin" -> { step = "newpin"; firstPin = null }
                                        "bioOn" -> {
                                            onDismiss()
                                            onBindBiometric(userId)
                                        }
                                        "bioOff" -> {
                                            vault.clearBiometric(userId)
                                            onMessage(tr("Fingerprint / face unlock turned off for Hidden files."))
                                            onDismiss()
                                        }
                                        "recovery" -> {
                                            vault.prepareRegenerate()
                                                .onSuccess { pending -> onShowRecovery(pending) }
                                                .onFailure {
                                                    onMessage(it.message)
                                                    onDismiss()
                                                }
                                        }
                                    }
                                }
                                is GochaoLock.Check.Wrong ->
                                    error = trf("Wrong PIN · %1\$s tries left", r.attemptsLeft)
                                is GochaoLock.Check.LockedOut ->
                                    error = tr("Too many wrong tries. Wait and try again.")
                            }
                        }
                    }
                    "newpin" -> PinEntry(
                        if (firstPin == null) tr("New 6-digit Hidden PIN") else tr("Enter it again"),
                        tr("Only for Hidden files"),
                        error
                    ) { pin ->
                        if (firstPin == null) {
                            firstPin = pin; error = null
                        } else if (pin == firstPin) {
                            scope.launch {
                                vault.changePin(userId, pin)
                                    .onSuccess {
                                        onMessage(tr("Hidden PIN changed."))
                                        onDismiss()
                                    }
                                    .onFailure {
                                        // Stay open with the error so
                                        // the user can try again; the
                                        // old PIN still works.
                                        error = it.message
                                            ?: tr("Hidden PIN could not be changed.")
                                        firstPin = null
                                    }
                            }
                        } else {
                            error = tr("PINs don't match. Start again.")
                            firstPin = null
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { GText(tr("Close"), 14.sp) }
        }
    )
}

@Composable
private fun SettingsRow(title: String, subtitle: String, onClick: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
            .gClickable(onClick = onClick).padding(vertical = 8.dp)
    ) {
        GText(title, 14.sp, FontWeight.SemiBold)
        GText(subtitle, 11.5.sp, color = G.muted)
    }
}
