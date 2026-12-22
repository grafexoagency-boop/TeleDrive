package com.drdisagree.teledrive.presentation.onboarding

import com.drdisagree.teledrive.presentation.common.trf
import com.drdisagree.teledrive.core.common.normalizedDigits

import com.drdisagree.teledrive.presentation.common.tr

import com.drdisagree.teledrive.presentation.gochao.progressColor
import com.drdisagree.teledrive.presentation.gochao.progressTrack

import com.drdisagree.teledrive.presentation.gochao.gTextFieldColors

import com.drdisagree.teledrive.presentation.gochao.gSwitchColors

import com.drdisagree.teledrive.presentation.gochao.gClickable

import com.drdisagree.teledrive.presentation.gochao.tr
import com.drdisagree.teledrive.presentation.gochao.GText
import com.drdisagree.teledrive.presentation.gochao.GIcons
import com.drdisagree.teledrive.presentation.gochao.GSearchBarHeight
import com.drdisagree.teledrive.presentation.gochao.GSearchBarShape
import com.drdisagree.teledrive.presentation.gochao.GButton
import com.drdisagree.teledrive.presentation.gochao.G
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.graphics.Brush
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import com.drdisagree.teledrive.presentation.gochao.MeghConnectHero
import com.drdisagree.teledrive.presentation.gochao.meghFloat
import com.drdisagree.teledrive.presentation.gochao.meghRise
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Photo
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.drdisagree.teledrive.core.permissions.AppPermission
import com.drdisagree.teledrive.core.permissions.PermissionChecker
import com.drdisagree.teledrive.core.telegram.CodeDeliveryChannel
import com.drdisagree.teledrive.domain.model.Country
import com.drdisagree.teledrive.domain.model.DriveChannel
import com.drdisagree.teledrive.presentation.common.UiText
import com.drdisagree.teledrive.presentation.common.resolve
import com.drdisagree.teledrive.presentation.components.ChannelAvatar
import com.drdisagree.teledrive.presentation.components.FocusRingHost
import com.drdisagree.teledrive.presentation.components.QrCode
import com.drdisagree.teledrive.presentation.components.VerticalScrollbar
import com.drdisagree.teledrive.presentation.components.dpadExit
import com.drdisagree.teledrive.presentation.platform.LocalPermissionRequester
import com.drdisagree.teledrive.presentation.platform.LocalPlatformCapabilities
import com.drdisagree.teledrive.presentation.platform.LocalSystemScreens
import com.drdisagree.teledrive.presentation.platform.LocalTelegramLinkOpener
import com.drdisagree.teledrive.resources.Res
import com.drdisagree.teledrive.resources.app_name
import com.drdisagree.teledrive.resources.backup
import com.drdisagree.teledrive.resources.common_try_again
import com.drdisagree.teledrive.resources.ic_launcher_monochrome
import com.drdisagree.teledrive.resources.onboarding_action_continue
import com.drdisagree.teledrive.resources.onboarding_allow_all_files
import com.drdisagree.teledrive.resources.onboarding_allow_media
import com.drdisagree.teledrive.resources.onboarding_api_access
import com.drdisagree.teledrive.resources.onboarding_api_hash
import com.drdisagree.teledrive.resources.onboarding_api_id
import com.drdisagree.teledrive.resources.onboarding_channel_files_in_channel
import com.drdisagree.teledrive.resources.onboarding_choose_api_dev_tools
import com.drdisagree.teledrive.resources.onboarding_choose_country
import com.drdisagree.teledrive.resources.onboarding_choose_drive
import com.drdisagree.teledrive.resources.onboarding_choose_what_back_change
import com.drdisagree.teledrive.resources.onboarding_code
import com.drdisagree.teledrive.resources.onboarding_code_sent
import com.drdisagree.teledrive.resources.onboarding_code_via_call
import com.drdisagree.teledrive.resources.onboarding_code_via_email
import com.drdisagree.teledrive.resources.onboarding_code_via_flash_call
import com.drdisagree.teledrive.resources.onboarding_code_via_fragment
import com.drdisagree.teledrive.resources.onboarding_code_via_missed_call
import com.drdisagree.teledrive.resources.onboarding_code_via_sms
import com.drdisagree.teledrive.resources.onboarding_code_via_sms_phrase
import com.drdisagree.teledrive.resources.onboarding_code_via_sms_word
import com.drdisagree.teledrive.resources.onboarding_code_via_telegram
import com.drdisagree.teledrive.resources.onboarding_continue
import com.drdisagree.teledrive.resources.onboarding_continue_without
import com.drdisagree.teledrive.resources.onboarding_copy_api_keys
import com.drdisagree.teledrive.resources.onboarding_country
import com.drdisagree.teledrive.resources.onboarding_drive_created_desc
import com.drdisagree.teledrive.resources.onboarding_drive_ready
import com.drdisagree.teledrive.resources.onboarding_email_code_title
import com.drdisagree.teledrive.resources.onboarding_email_continue
import com.drdisagree.teledrive.resources.onboarding_email_description
import com.drdisagree.teledrive.resources.onboarding_email_label
import com.drdisagree.teledrive.resources.onboarding_email_title
import com.drdisagree.teledrive.resources.onboarding_enter_code
import com.drdisagree.teledrive.resources.onboarding_enter_password
import com.drdisagree.teledrive.resources.onboarding_files_access_covers_documents
import com.drdisagree.teledrive.resources.onboarding_files_live_own_private
import com.drdisagree.teledrive.resources.onboarding_get_api_keys
import com.drdisagree.teledrive.resources.onboarding_get_started
import com.drdisagree.teledrive.resources.onboarding_got
import com.drdisagree.teledrive.resources.onboarding_include_country_code_like
import com.drdisagree.teledrive.resources.onboarding_looking_for_drives
import com.drdisagree.teledrive.resources.onboarding_my_telegram_org
import com.drdisagree.teledrive.resources.onboarding_no_country_match
import com.drdisagree.teledrive.resources.onboarding_no_drive_yet
import com.drdisagree.teledrive.resources.onboarding_number
import com.drdisagree.teledrive.resources.onboarding_one_time_setup_keys
import com.drdisagree.teledrive.resources.onboarding_open_dev_page
import com.drdisagree.teledrive.resources.onboarding_opening
import com.drdisagree.teledrive.resources.onboarding_password
import com.drdisagree.teledrive.resources.onboarding_phone_number
import com.drdisagree.teledrive.resources.onboarding_phone_number_telegram_account
import com.drdisagree.teledrive.resources.onboarding_pick_drive_desc
import com.drdisagree.teledrive.resources.onboarding_qr_code_description
import com.drdisagree.teledrive.resources.onboarding_qr_confirm_instead
import com.drdisagree.teledrive.resources.onboarding_qr_description
import com.drdisagree.teledrive.resources.onboarding_qr_open_failed
import com.drdisagree.teledrive.resources.onboarding_qr_open_telegram
import com.drdisagree.teledrive.resources.onboarding_qr_same_device_description
import com.drdisagree.teledrive.resources.onboarding_qr_scan_instead
import com.drdisagree.teledrive.resources.onboarding_qr_sign_in
import com.drdisagree.teledrive.resources.onboarding_qr_step_1
import com.drdisagree.teledrive.resources.onboarding_qr_step_2
import com.drdisagree.teledrive.resources.onboarding_qr_step_3
import com.drdisagree.teledrive.resources.onboarding_qr_title
import com.drdisagree.teledrive.resources.onboarding_qr_use_phone
import com.drdisagree.teledrive.resources.onboarding_qr_waiting
import com.drdisagree.teledrive.resources.onboarding_resend_code
import com.drdisagree.teledrive.resources.onboarding_search_country
import com.drdisagree.teledrive.resources.onboarding_section_behavior
import com.drdisagree.teledrive.resources.onboarding_section_folders
import com.drdisagree.teledrive.resources.onboarding_send_code
import com.drdisagree.teledrive.resources.onboarding_set_up_proxy
import com.drdisagree.teledrive.resources.onboarding_sign
import com.drdisagree.teledrive.resources.onboarding_single_drive_desc
import com.drdisagree.teledrive.resources.onboarding_step
import com.drdisagree.teledrive.resources.onboarding_step_counter
import com.drdisagree.teledrive.resources.onboarding_storage_access
import com.drdisagree.teledrive.resources.onboarding_teledrive_needs_media_files
import com.drdisagree.teledrive.resources.onboarding_telegram_blocked
import com.drdisagree.teledrive.resources.onboarding_toggle_auto_backup
import com.drdisagree.teledrive.resources.onboarding_toggle_camera
import com.drdisagree.teledrive.resources.onboarding_toggle_movies
import com.drdisagree.teledrive.resources.onboarding_toggle_pictures
import com.drdisagree.teledrive.resources.onboarding_toggle_wifi_only
import com.drdisagree.teledrive.resources.onboarding_two_step_verification
import com.drdisagree.teledrive.resources.onboarding_verify
import com.drdisagree.teledrive.resources.onboarding_where_i_get_these
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun OnboardingScreen(
    onOpenProxy: () -> Unit,
    onFinished: () -> Unit,
    viewModel: OnboardingViewModel = koinViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    if (state.step == OnboardingStep.DONE) {
        // Side effect in an effect, not during composition (which can
        // recompose and call it repeatedly).
        LaunchedEffect(Unit) { onFinished() }
        return
    }

    var advancedPhone by rememberSaveable { mutableStateOf(false) }
    // System back walks the onboarding steps instead of leaving the app
    // mid-sign-in (which lost the entered phone/code state).
    com.drdisagree.teledrive.presentation.common.AppBackHandler(
        // Plain phone entry is the first real step: Back there leaves the
        // app normally instead of being swallowed with nowhere to go.
        enabled = state.step != OnboardingStep.WELCOME &&
            state.step != OnboardingStep.DONE && !state.finishing &&
            !(state.step == OnboardingStep.PHONE && !advancedPhone && !state.qrMode)
    ) {
        if (state.step == OnboardingStep.PHONE && advancedPhone && !state.qrMode) {
            advancedPhone = false
        } else {
            viewModel.onBack()
        }
    }
    // With built-in keys there is nothing to explain first: the Cloud tab already did.
    LaunchedEffect(state.step) {
        if (state.step == OnboardingStep.WELCOME && BrandConfig.hasKeys) viewModel.start()
    }
    val signInStep = state.step in SIGN_IN_STEPS

    Scaffold { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = padding.calculateTopPadding())
                .imePadding()
        ) {
            Spacer(Modifier.height(20.dp))
            BoxWithConstraints(modifier = Modifier.weight(1f)) {
                val availableHeight = maxHeight
                Box {
                    val pageScroll = rememberScrollState()
                    Column(
                        modifier = Modifier
                            .verticalScroll(pageScroll)
                            .heightIn(min = availableHeight),
                        verticalArrangement = Arrangement.Center
                    ) {
                        AnimatedContent(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.Center,
                            targetState = state.step,
                            transitionSpec = {
                                // Entry into the phone-number screen: the
                                // connecting steps (WELCOME, API_CREDENTIALS)
                                // can finish within a frame or two of each
                                // other, so sliding each one made the phone
                                // screen shake as slides overlapped. Fade
                                // instead, and animate the size change —
                                // snapping it re-centred the column in one
                                // frame, which read as a vertical jump.
                                val entry = initialState == OnboardingStep.WELCOME ||
                                    initialState == OnboardingStep.API_CREDENTIALS
                                if (entry) {
                                    (fadeIn(tween(280, easing = EmphasizedEasing)) togetherWith
                                        fadeOut(tween(180, easing = EmphasizedEasing)))
                                        .using(
                                            SizeTransform(clip = true) { _, _ ->
                                                tween(320, easing = EmphasizedEasing)
                                            }
                                        )
                                } else {
                                // Original premium step motion: fade, settle
                                // from 97% scale, drift only 5% of width.
                                val forward = targetState.ordinal >= initialState.ordinal
                                val spec = tween<IntOffset>(
                                    durationMillis = STEP_SLIDE_MS,
                                    easing = EmphasizedEasing
                                )
                                val fadeSpec = tween<Float>(
                                    durationMillis = STEP_SLIDE_MS,
                                    easing = EmphasizedEasing
                                )
                                (fadeIn(fadeSpec) +
                                    scaleIn(fadeSpec, initialScale = 0.97f) +
                                    slideInHorizontally(spec) { width ->
                                        val offset = (width * 0.05f).toInt()
                                        if (forward) offset else -offset
                                    }).togetherWith(
                                    fadeOut(fadeSpec) +
                                        scaleOut(fadeSpec, targetScale = 0.985f) +
                                        slideOutHorizontally(spec) { width ->
                                            val offset = (width * 0.035f).toInt()
                                            if (forward) -offset else offset
                                        }
                                ).using(
                                    SizeTransform(clip = true) { _, _ ->
                                        tween(STEP_SLIDE_MS, easing = EmphasizedEasing)
                                    }
                                )
                                }
                            },
                            label = stringResource(Res.string.onboarding_step)
                        ) { step ->
                            when (step) {
                                OnboardingStep.WELCOME -> if (BrandConfig.hasKeys) ConnectingStep(null) {}
                                else WelcomeStep(onContinue = viewModel::start)
                                OnboardingStep.API_CREDENTIALS -> if (BrandConfig.hasKeys) ConnectingStep(state.error) {
                                    viewModel.submitCredentials(BrandConfig.apiId, BrandConfig.apiHash)
                                } else CredentialsStep(
                                    working = state.working,
                                    error = state.error,
                                    onSubmit = viewModel::submitCredentials
                                )

                                OnboardingStep.EMAIL_ADDRESS -> EmailAddressStep(
                                    working = state.working,
                                    error = state.error,
                                    onSubmit = viewModel::submitEmailAddress
                                )

                                OnboardingStep.EMAIL_CODE -> EmailCodeStep(
                                    working = state.working,
                                    error = state.error,
                                    emailPattern = state.codePhoneNumber,
                                    codeLength = state.codeLength,
                                    onSubmit = viewModel::submitEmailCode
                                )

                                OnboardingStep.PHONE -> if (state.qrMode) {
                                    QrStep(
                                        working = state.working,
                                        error = state.error,
                                        link = state.qrLink,
                                        onCancel = viewModel::cancelQrLogin
                                    )
                                } else if (!advancedPhone) SimplePhoneStep(
                                    working = state.working,
                                    error = state.error,
                                    registrationRequired = state.registrationRequired,
                                    onUseQrCode = viewModel::startQrLogin,
                                    onOtherCountry = { advancedPhone = true },
                                    onOpenProxy = onOpenProxy,
                                    onSubmit = viewModel::submitPhone
                                ) else PhoneStep(
                                    countries = state.countries,
                                    selectedCountry = state.selectedCountry,
                                    countryLoadState = state.countryLoadState,
                                    onLoadCountries = viewModel::loadCountries,
                                    onSelectCountry = viewModel::selectCountry,
                                    onUseQrCode = viewModel::startQrLogin,
                                    onOpenProxy = onOpenProxy,
                                    working = state.working,
                                    error = state.error,
                                    registrationRequired = state.registrationRequired,
                                    onSubmit = viewModel::submitPhone
                                )

                                OnboardingStep.CODE -> CodeStep(
                                    working = state.working,
                                    error = state.error,
                                    phoneNumber = state.codePhoneNumber,
                                    channel = state.codeChannel,
                                    codeLength = state.codeLength,
                                    onSubmit = viewModel::submitCode,
                                    onResend = viewModel::resendCode
                                )

                                OnboardingStep.PASSWORD -> PasswordStep(
                                    working = state.working,
                                    error = state.error,
                                    hint = state.passwordHint,
                                    onSubmit = viewModel::submitPassword
                                )

                                OnboardingStep.PERMISSIONS -> PermissionsStep(
                                    working = state.working,
                                    onResolved = viewModel::onPermissionsResolved
                                )

                                OnboardingStep.CHANNEL_SELECT -> ChannelSelectStep(
                                    channels = state.channels,
                                    selectedChatId = state.selectedChatId,
                                    justCreated = state.channelCreated,
                                    working = state.working,
                                    error = state.error,
                                    onSelect = viewModel::selectChannel,
                                    onRetry = viewModel::retryDriveSetup,
                                    onContinue = viewModel::confirmChannel
                                )

                                OnboardingStep.BACKUP_SETUP -> BackupSetupStep(
                                    state = state,
                                    onDcim = viewModel::setBackupDcim,
                                    onPictures = viewModel::setBackupPictures,
                                    onMovies = viewModel::setBackupMovies,
                                    onAutoBackup = viewModel::setAutoBackup,
                                    onWifiOnly = viewModel::setWifiOnly,
                                    onFinish = viewModel::finishSetup,
                                    finishing = state.finishing
                                )

                                OnboardingStep.DONE -> Unit
                            }
                        }
                        Spacer(Modifier.height(32.dp + padding.calculateBottomPadding()))
                    }
                    VerticalScrollbar(pageScroll)
                }
            }
        }
    }
}

/** Shown only when the account holds more than one drive, before anything is indexed. */
@Composable
internal fun ChannelSelectStep(
    channels: List<DriveChannel>,
    selectedChatId: Long?,
    justCreated: Boolean,
    working: Boolean,
    error: UiText?,
    onSelect: (Long) -> Unit,
    onRetry: () -> Unit,
    onContinue: () -> Unit
) {
    com.drdisagree.teledrive.presentation.gochao.GSetupDriveContent(
        channels = channels,
        selectedChatId = selectedChatId,
        justCreated = justCreated,
        working = working,
        errorText = error?.resolve(),
        onSelect = onSelect,
        onRetry = onRetry,
        onContinue = onContinue
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun StepHeader(step: OnboardingStep, modifier: Modifier = Modifier) {
    val capabilities = LocalPlatformCapabilities.current
    val counted = OnboardingStep.counted(
        includePermissions = capabilities.requiresPermissions,
        includeBackup = capabilities.supportsAutoBackup
    )
    val stepNumber = step.displayNumber(counted)
    val totalSteps = counted.size
    Column(modifier = modifier.semantics(mergeDescendants = true) {}) {
        Surface(
            shape = RoundedCornerShape(100),
            color = MaterialTheme.colorScheme.secondaryContainer
        ) {
            Text(
                text = stringResource(Res.string.onboarding_step_counter, stepNumber, totalSteps),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
            )
        }
        Spacer(Modifier.height(14.dp))
        LinearWavyProgressIndicator(color = G.progressColor, trackColor = G.progressTrack,
            progress = { stepNumber.toFloat() / totalSteps },
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun OnboardingPage(
    icon: ImageVector? = null,
    iconPainter: Painter? = null,
    title: String,
    description: String,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = PAGE_PADDING, vertical = PAGE_VERTICAL_PADDING)
    ) {
        HeroShape(icon = icon, iconPainter = iconPainter)
        Spacer(Modifier.height(24.dp))
        StepTitle(title = title, description = description)
        Spacer(Modifier.height(28.dp))
        content()
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun HeroShape(icon: ImageVector?, iconPainter: Painter?) {
    Box(
        modifier = Modifier
            .meghRise(0)
            .meghFloat(distancePx = 8f)
            .size(96.dp)
            .clip(MaterialShapes.Cookie9Sided.toShape())
            .background(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = MaterialShapes.Cookie9Sided.toShape()
            ),
        contentAlignment = Alignment.Center
    ) {
        when {
            iconPainter != null -> Icon(
                painter = iconPainter,
                contentDescription = null,
                modifier = Modifier.size(76.dp),
                tint = MaterialTheme.colorScheme.onPrimaryContainer
            )

            icon != null -> Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(44.dp),
                tint = MaterialTheme.colorScheme.onPrimaryContainer
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun StepTitle(title: String, description: String) {
    Column(
        modifier = Modifier
            .meghRise(1)
            .semantics(mergeDescendants = true) { heading() }
            .focusable(enabled = !LocalPlatformCapabilities.current.usesRemoteControl)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.displaySmallEmphasized,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(Modifier.height(12.dp))
        Text(
            text = description,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun WelcomeStep(onContinue: () -> Unit) {
    OnboardingPage(
        iconPainter = painterResource(Res.drawable.ic_launcher_monochrome),
        title = stringResource(Res.string.app_name),
        description = stringResource(Res.string.onboarding_files_live_own_private)
    ) {
        BigButton(label = stringResource(Res.string.onboarding_get_started), onClick = onContinue)
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun CredentialsStep(
    working: Boolean,
    error: UiText?,
    onSubmit: (String, String) -> Unit
) {
    var apiId by rememberSaveable { mutableStateOf("") }
    var apiHash by rememberSaveable { mutableStateOf("") }
    var showGuide by rememberSaveable { mutableStateOf(false) }

    OnboardingPage(
        icon = Icons.Filled.Key,
        title = stringResource(Res.string.onboarding_api_access),
        description = stringResource(Res.string.onboarding_one_time_setup_keys)
    ) {
        FilledTonalButton(
            onClick = { showGuide = true },
            shapes = ButtonDefaults.shapes()
        ) {
            Icon(
                Icons.AutoMirrored.Filled.HelpOutline,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.size(8.dp))
            Text(stringResource(Res.string.onboarding_where_i_get_these))
        }
        Spacer(Modifier.height(20.dp))
        OnboardingField(
            value = apiId,
            onChange = { apiId = it },
            label = stringResource(Res.string.onboarding_api_id),
            keyboardType = KeyboardType.Number,
            enabled = !working
        )
        Spacer(Modifier.height(12.dp))
        OnboardingField(
            value = apiHash,
            onChange = { apiHash = it },
            label = stringResource(Res.string.onboarding_api_hash),
            enabled = !working
        )
        ErrorAndAction(
            working = working,
            error = error,
            actionLabel = stringResource(Res.string.onboarding_action_continue),
            enabled = apiId.isNotBlank() && apiHash.isNotBlank(),
            onAction = { onSubmit(apiId, apiHash) }
        )
    }

    if (showGuide) {
        ApiGuideDialog(onDismiss = { showGuide = false })
    }
}

/**
 * Offered where users with a blocked network first stall, not in a screen they cannot reach yet.
 */
@Composable
private fun BlockedNetworkCard(onOpenProxy: () -> Unit) {
    val shape = MaterialTheme.shapes.extraLarge
    Surface(
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .gClickable(role = Role.Button, onClick = onOpenProxy)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.VpnKey,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onTertiaryContainer,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(Res.string.onboarding_telegram_blocked),
                    style = MaterialTheme.typography.titleSmall
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = stringResource(Res.string.onboarding_set_up_proxy),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.width(8.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ApiGuideDialog(onDismiss: () -> Unit) {
    val uriHandler = LocalUriHandler.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(Res.string.onboarding_get_api_keys)) },
        text = {
            FocusRingHost {
                Column {
                    InstructionCard(number = 1) {
                        Column {
                            Text(
                                stringResource(Res.string.onboarding_open_dev_page),
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Spacer(Modifier.height(10.dp))
                            FilledTonalButton(
                                onClick = { uriHandler.openUri("https://my.telegram.org") },
                                shapes = ButtonDefaults.shapes()
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Filled.OpenInNew,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.size(8.dp))
                                Text(stringResource(Res.string.onboarding_my_telegram_org))
                            }
                        }
                    }
                    InstructionCard(number = 2) {
                        Text(
                            stringResource(Res.string.onboarding_choose_api_dev_tools),
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    InstructionCard(number = 3) {
                        Text(
                            stringResource(Res.string.onboarding_copy_api_keys),
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }
        },
        confirmButton = {
            FocusRingHost {
                Button(
                    onClick = onDismiss,
                    shapes = ButtonDefaults.shapes()
                ) { Text(stringResource(Res.string.onboarding_got)) }
            }
        }
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun InstructionCard(number: Int, content: @Composable () -> Unit) {
    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp)
            .semantics(mergeDescendants = true) {}
            .focusable(enabled = !LocalPlatformCapabilities.current.usesRemoteControl)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.Top
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .background(
                        color = MaterialTheme.colorScheme.primary,
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = number.toString(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onPrimary
                )
            }
            Spacer(Modifier.size(14.dp))
            Box(modifier = Modifier.weight(1f)) { content() }
        }
    }
}

@Composable
private fun QrStep(
    working: Boolean,
    error: UiText?,
    link: String?,
    onCancel: () -> Unit
) {
    var openFailed by remember { mutableStateOf(false) }

    // The QR payload is a tg: link, so Telegram on this device can confirm directly.
    val telegramLinkOpener = LocalTelegramLinkOpener.current
    val canConfirmHere = telegramLinkOpener.canOpenTelegram
    // One route at a time: both at once reads like two required steps.
    var scanning by rememberSaveable(canConfirmHere) { mutableStateOf(!canConfirmHere) }

    OnboardingPage(
        icon = Icons.Filled.QrCode2,
        title = stringResource(Res.string.onboarding_qr_title),
        description = if (scanning) {
            stringResource(Res.string.onboarding_qr_description)
        } else {
            stringResource(Res.string.onboarding_qr_same_device_description)
        }
    ) {
        if (scanning) {
            Surface(
                color = QR_SURFACE,
                shape = MaterialTheme.shapes.extraLarge,
                modifier = Modifier
                    .fillMaxWidth(QR_WIDTH_FRACTION)
                    .align(Alignment.CenterHorizontally)
            ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(QR_PADDING)) {
                    if (link == null) {
                        CircularProgressIndicator(color = G.progressColor, modifier = Modifier.padding(QR_PADDING))
                    } else {
                        QrCode(
                            content = link,
                            contentDescription = stringResource(
                                Res.string.onboarding_qr_code_description
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
            QrInstruction(1, stringResource(Res.string.onboarding_qr_step_1))
            QrInstruction(2, stringResource(Res.string.onboarding_qr_step_2))
            QrInstruction(3, stringResource(Res.string.onboarding_qr_step_3))
        } else {
            BigButton(
                label = stringResource(Res.string.onboarding_qr_open_telegram),
                enabled = !working && link != null,
                onClick = {
                    openFailed = link == null || !telegramLinkOpener.open(link)
                }
            )
            if (openFailed) {
                Spacer(Modifier.height(12.dp))
                Text(
                    text = stringResource(Res.string.onboarding_qr_open_failed),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error
                )
            }
        }

        Spacer(Modifier.height(16.dp))
        if (error != null) {
            Text(
                text = error.resolve(),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error
            )
            Spacer(Modifier.height(8.dp))
        } else {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            ) {
                CircularProgressIndicator(color = G.progressColor,
                    modifier = Modifier.size(SPINNER_SIZE),
                    strokeWidth = SPINNER_STROKE
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = stringResource(Res.string.onboarding_qr_waiting),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.height(8.dp))
        }

        if (canConfirmHere) {
            TextButton(
                onClick = { scanning = !scanning },
                enabled = !working,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            ) {
                Text(
                    stringResource(
                        if (scanning) {
                            Res.string.onboarding_qr_confirm_instead
                        } else {
                            Res.string.onboarding_qr_scan_instead
                        }
                    )
                )
            }
        }
        TextButton(
            onClick = onCancel,
            enabled = !working,
            modifier = Modifier.align(Alignment.CenterHorizontally)
        ) { Text(stringResource(Res.string.onboarding_qr_use_phone)) }
    }
}

@Composable
private fun QrInstruction(number: Int, text: String) {
    Row(
        modifier = Modifier.padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            color = MaterialTheme.colorScheme.secondaryContainer,
            shape = CircleShape,
            modifier = Modifier.size(QR_STEP_BADGE)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = "$number",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }
        }
        Spacer(Modifier.width(14.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun PhoneStep(
    working: Boolean,
    error: UiText?,
    registrationRequired: Boolean,
    countries: List<Country>,
    selectedCountry: Country?,
    countryLoadState: CountryLoadState,
    onLoadCountries: () -> Unit,
    onSelectCountry: (Country) -> Unit,
    onUseQrCode: () -> Unit,
    onOpenProxy: () -> Unit,
    onSubmit: (String) -> Unit
) {
    var national by rememberSaveable { mutableStateOf("") }
    var picking by rememberSaveable { mutableStateOf(false) }
    var typedBeforeCountries by rememberSaveable { mutableStateOf(false) }
    val manual = countryLoadState == CountryLoadState.FAILED || typedBeforeCountries
    val callingCode = if (manual) "" else selectedCountry?.callingCode.orEmpty()

    LaunchedEffect(Unit) { onLoadCountries() }

    OnboardingPage(
        icon = Icons.Filled.PhoneAndroid,
        title = stringResource(Res.string.onboarding_number),
        description = stringResource(Res.string.onboarding_phone_number_telegram_account)
    ) {
        if (!manual) {
            CountryField(
                country = selectedCountry,
                loading = countryLoadState == CountryLoadState.LOADING,
                enabled = !working && countries.isNotEmpty(),
                onClick = { picking = true }
            )
            Spacer(Modifier.height(12.dp))
        }
        OnboardingField(
            value = national,
            onChange = { entry ->
                if (countryLoadState == CountryLoadState.LOADING) typedBeforeCountries = true
                national = entry.normalizedDigits().filter { it.isDigit() }
            },
            label = stringResource(Res.string.onboarding_phone_number),
            supportingText = if (manual) {
                stringResource(Res.string.onboarding_include_country_code_like)
            } else {
                null
            },
            keyboardType = KeyboardType.Phone,
            enabled = !working,
            prefix = "+$callingCode"
        )
        ErrorAndAction(
            working = working,
            error = error,
            actionLabel = stringResource(Res.string.onboarding_send_code),
            enabled = national.isNotBlank() && !registrationRequired,
            onAction = { onSubmit("+$callingCode$national") }
        )
        TextButton(
            onClick = onUseQrCode,
            enabled = !working,
            modifier = Modifier.align(Alignment.CenterHorizontally)
        ) {
            Icon(
                imageVector = Icons.Filled.QrCode2,
                contentDescription = null,
                modifier = Modifier.size(QR_BUTTON_ICON)
            )
            Spacer(Modifier.width(8.dp))
            Text(stringResource(Res.string.onboarding_qr_sign_in))
        }
        Spacer(Modifier.height(12.dp))
        BlockedNetworkCard(onOpenProxy = onOpenProxy)
    }

    if (picking) {
        CountryPickerSheet(
            countries = countries,
            onDismiss = { picking = false },
            onSelect = { country ->
                onSelectCountry(country)
                picking = false
            }
        )
    }
}

@Composable
private fun CountryField(
    country: Country?,
    loading: Boolean,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val fieldLabel = stringResource(Res.string.onboarding_country)
    val fieldDescription = country?.let { "$fieldLabel, ${countryDisplayName(it.isoCode, it.name)}" } ?: fieldLabel
    Box {
        OutlinedTextField(colors = gTextFieldColors(),
            value = country?.let { countryDisplayName(it.isoCode, it.name) }.orEmpty(),
            onValueChange = {},
            readOnly = true,
            enabled = enabled,
            label = { Text(stringResource(Res.string.onboarding_country)) },
            trailingIcon = {
                if (loading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(SPINNER_SIZE),
                        strokeWidth = SPINNER_STROKE
                    )
                } else {
                    Icon(Icons.Filled.ArrowDropDown, contentDescription = null)
                }
            },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .focusProperties { canFocus = false }
                .clearAndSetSemantics {}.dpadExit()
        )
        Box(
            modifier = Modifier
                .matchParentSize()
                .clip(OutlinedTextFieldDefaults.shape)
                .gClickable(enabled = enabled, role = Role.DropdownList, onClick = onClick)
                .semantics { contentDescription = fieldDescription }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CountryPickerSheet(
    countries: List<Country>,
    onDismiss: () -> Unit,
    onSelect: (Country) -> Unit
) {
    var query by rememberSaveable { mutableStateOf("") }
    val matches = remember(countries, query) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            countries
        } else {
            countries.filter { country ->
                country.name.contains(trimmed, ignoreCase = true) || countryDisplayName(country.isoCode, country.name).contains(trimmed, ignoreCase = true) ||
                        country.callingCode.contains(trimmed) ||
                        country.isoCode.equals(trimmed, ignoreCase = true)
            }
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        FocusRingHost {
            Column(modifier = Modifier.padding(horizontal = 20.dp)) {
                Text(
                    text = stringResource(Res.string.onboarding_choose_country),
                    style = MaterialTheme.typography.titleLarge
                )
                Spacer(Modifier.height(12.dp))
                OnboardingField(
                    value = query,
                    onChange = { query = it },
                    label = stringResource(Res.string.onboarding_search_country)
                )
                Spacer(Modifier.height(12.dp))
                if (matches.isEmpty()) {
                    Text(
                        text = stringResource(Res.string.onboarding_no_country_match),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 24.dp)
                    )
                }
                Box {
                    val countryListState = rememberLazyListState()
                    LazyColumn(state = countryListState, modifier = Modifier.fillMaxWidth()) {
                        items(matches, key = { "${it.isoCode}_${it.callingCode}" }) { country ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(MaterialTheme.shapes.large)
                                    .gClickable(role = Role.Button) { onSelect(country) }
                                    .padding(horizontal = 8.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(text = country.flag, style = MaterialTheme.typography.titleMedium)
                                Spacer(Modifier.width(14.dp))
                                Text(
                                    text = countryDisplayName(country.isoCode, country.name),
                                    style = MaterialTheme.typography.bodyLarge,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(Modifier.width(12.dp))
                                Text(
                                    text = "+${country.callingCode}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                    VerticalScrollbar(countryListState)
                }
            }
        }
    }
}


@Composable
private fun codeDeliveryText(channel: CodeDeliveryChannel, target: String): String =
    when (channel) {
        CodeDeliveryChannel.TELEGRAM_APP -> stringResource(Res.string.onboarding_code_via_telegram)
        CodeDeliveryChannel.SMS -> stringResource(Res.string.onboarding_code_via_sms, target)
        CodeDeliveryChannel.SMS_WORD -> stringResource(
            Res.string.onboarding_code_via_sms_word,
            target
        )

        CodeDeliveryChannel.SMS_PHRASE ->
            stringResource(Res.string.onboarding_code_via_sms_phrase, target)

        CodeDeliveryChannel.CALL -> stringResource(Res.string.onboarding_code_via_call, target)
        CodeDeliveryChannel.FLASH_CALL ->
            stringResource(Res.string.onboarding_code_via_flash_call, target)

        CodeDeliveryChannel.MISSED_CALL ->
            stringResource(Res.string.onboarding_code_via_missed_call, target)

        CodeDeliveryChannel.FRAGMENT -> stringResource(
            Res.string.onboarding_code_via_fragment,
            target
        )

        CodeDeliveryChannel.FIREBASE -> stringResource(Res.string.onboarding_code_via_sms, target)
        CodeDeliveryChannel.EMAIL -> stringResource(Res.string.onboarding_code_via_email, target)
        CodeDeliveryChannel.OTHER -> stringResource(Res.string.onboarding_code_sent)
    }

@Composable
private fun EmailAddressStep(
    working: Boolean,
    error: UiText?,
    onSubmit: (String) -> Unit
) {
    var email by rememberSaveable { mutableStateOf("") }
    OnboardingPage(
        icon = Icons.Filled.Email,
        title = stringResource(Res.string.onboarding_email_title),
        description = stringResource(Res.string.onboarding_email_description)
    ) {
        OnboardingField(
            value = email,
            onChange = { email = it },
            label = stringResource(Res.string.onboarding_email_label),
            keyboardType = KeyboardType.Email,
            enabled = !working
        )
        ErrorAndAction(
            working = working,
            error = error,
            actionLabel = stringResource(Res.string.onboarding_email_continue),
            enabled = email.isNotBlank(),
            onAction = { onSubmit(email) }
        )
    }
}

@Composable
private fun EmailCodeStep(
    working: Boolean,
    error: UiText?,
    emailPattern: String,
    codeLength: Int?,
    onSubmit: (String) -> Unit
) {
    var code by rememberSaveable { mutableStateOf("") }
    OnboardingPage(
        icon = Icons.Filled.Email,
        title = stringResource(Res.string.onboarding_email_code_title),
        description = codeDeliveryText(CodeDeliveryChannel.EMAIL, emailPattern)
    ) {
        OnboardingField(
            value = code,
            onChange = { input ->
                code = input.normalizedDigits().filter(Char::isDigit).let {
                    if (codeLength != null) it.take(codeLength) else it
                }
            },
            label = stringResource(Res.string.onboarding_code),
            keyboardType = KeyboardType.NumberPassword,
            enabled = !working
        )
        ErrorAndAction(
            working = working,
            error = error,
            actionLabel = stringResource(Res.string.onboarding_verify),
            enabled = code.isNotBlank(),
            onAction = { onSubmit(code) }
        )
    }
}

@Composable
private fun CodeStep(
    working: Boolean,
    error: UiText?,
    phoneNumber: String,
    channel: CodeDeliveryChannel,
    codeLength: Int?,
    onSubmit: (String) -> Unit,
    onResend: () -> Unit
) {
    var code by rememberSaveable { mutableStateOf("") }
    val systemScreens = LocalSystemScreens.current
    var hasAccess by remember { mutableStateOf(systemScreens.hasNotificationAccess()) }
    // Manual entry appears after a short wait, or at once if the user
    // declines notification access. Autofill runs the whole time.
    var showManual by rememberSaveable { mutableStateOf(false) }

    // Autofill only: a notification/clipboard code can be stale or meant for
    // another sign-in, so it is never submitted by itself. The user checks
    // the filled code and taps Verify.
    fun accept(candidate: String) {
        val digits = candidate.normalizedDigits().filter(Char::isDigit)
        if (working) return
        if (digits.length !in 5..6) return
        if (codeLength != null && digits.length != codeLength) return
        if (code.isNotBlank() && code != digits) return
        code = digits
        showManual = true
    }

    // Code read from the Telegram notification.
    LaunchedEffect(Unit) {
        systemScreens.loginCodes.collect { accept(it) }
    }
    // Clipboard fallback: user copies the code in Telegram, we pick it up.
    // Only a clip that changed after this screen opened counts, so a stale
    // code from before is never submitted.
    LaunchedEffect(Unit) {
        val initial = systemScreens.clipboardText()
        while (true) {
            kotlinx.coroutines.delay(1500)
            val clip = systemScreens.clipboardText()
            if (clip != null && clip != initial) {
                Regex("""(?:code|login)[^0-9]{0,20}(\d{5,6})""", RegexOption.IGNORE_CASE)
                    .find(clip)?.groupValues?.get(1)?.let { accept(it) }
                    ?: clip.trim().takeIf { it.all(Char::isDigit) }?.let { accept(it) }
            }
        }
    }
    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(10_000)
        showManual = true
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasAccess = systemScreens.hasNotificationAccess()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    // A wrong/expired code comes back with an error: show the field so the
    // user can correct it instead of waiting for another autofill.
    LaunchedEffect(error) { if (error != null) showManual = true }

    // Approved code pages (2026-12-18): the existing Telegram connect
    // animation (TelegramBadge / MeghConnectHero) keeps playing at the
    // top of BOTH the waiting page and the enter-code page.
    // Autofill, manual entry, resend and Open Telegram are unchanged.
    Column(
        // animateContentSize: "Other ways" expanding or an error appearing
        // grows the column smoothly instead of jumping the centred layout.
        Modifier.fillMaxWidth().animateContentSize()
            .padding(horizontal = PAGE_PADDING, vertical = PAGE_VERTICAL_PADDING),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        TelegramBadge()
        Spacer(Modifier.height(20.dp))
        if (!showManual) {
            GText(
                tr("Waiting for your code"), 28.sp, FontWeight.Bold,
                align = TextAlign.Center
            )
            Spacer(Modifier.height(10.dp))
            GText(
                if (channel == CodeDeliveryChannel.TELEGRAM_APP) {
                    tr("Telegram sent a code to your other devices. It will fill in by itself.")
                } else {
                    codeDeliveryText(channel, phoneNumber)
                },
                15.sp, color = G.muted, align = TextAlign.Center
            )
            Spacer(Modifier.height(26.dp))
            // Three waiting dots, centre one lit in turn.
            val dotTransition = rememberInfiniteTransition(label = "codeDots")
            val dotPhase by dotTransition.animateFloat(
                initialValue = 0f, targetValue = 3f,
                animationSpec = infiniteRepeatable(tween(1200, easing = LinearEasing)),
                label = "codeDotPhase"
            )
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                repeat(3) { i ->
                    Box(
                        Modifier.size(16.dp).clip(CircleShape).background(
                            if (dotPhase.toInt() % 3 == i) G.text else G.muted.copy(alpha = 0.55f)
                        )
                    )
                }
            }
            if (!hasAccess) {
                Spacer(Modifier.height(22.dp))
                GText(
                    tr("Megh Drive can read the login-code notification from Telegram ") +
                        tr("and fill the code for you. It only looks for that one code, only while you log in. Nothing is saved or sent anywhere."),
                    14.sp, color = G.muted, align = TextAlign.Center
                )
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = { systemScreens.openNotificationAccessSettings() },
                    enabled = !working,
                    modifier = Modifier.fillMaxWidth()
                ) { Text(tr("Allow notification access")) }
                TextButton(
                    onClick = { showManual = true },
                    enabled = !working
                ) { Text(tr("Enter the code myself")) }
            }
            Spacer(Modifier.height(30.dp))
            // Open Telegram: white card button in light, charcoal in dark.
            Box(
                Modifier.fillMaxWidth().height(64.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(
                        if (G.isDark) Color(0xFF1E1E24) else Color.White
                    )
                    .border(1.dp, G.border, RoundedCornerShape(20.dp))
                    .gClickable(role = Role.Button, enabled = !working) {
                        systemScreens.openTelegramApp()
                    },
                contentAlignment = Alignment.Center
            ) {
                GText(tr("Open Telegram"), 18.sp, FontWeight.Bold, color = G.text, maxLines = 1)
            }
            Spacer(Modifier.height(14.dp))
            TextButton(onClick = onResend, enabled = !working) {
                Text(tr("Resend code"), color = G.muted, fontWeight = FontWeight.SemiBold)
            }
        } else {
            GText(
                tr("Enter the code"), 28.sp, FontWeight.Bold,
                align = TextAlign.Center
            )
            Spacer(Modifier.height(10.dp))
            GText(
                if (channel == CodeDeliveryChannel.TELEGRAM_APP) {
                    tr("Telegram sent a code to your other devices.")
                } else {
                    codeDeliveryText(channel, phoneNumber)
                },
                15.sp, color = G.muted, align = TextAlign.Center
            )
            Spacer(Modifier.height(28.dp))
            // Digit boxes over one real text field: typing, paste and
            // autofill all land in the same code state as before.
            val boxes = (codeLength ?: 5).coerceIn(4, 6)
            BasicTextField(
                value = code,
                onValueChange = { input ->
                    code = input.normalizedDigits().filter(Char::isDigit).take(boxes)
                },
                enabled = !working,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                textStyle = TextStyle(color = Color.Transparent, fontSize = 1.sp),
                cursorBrush = SolidColor(Color.Transparent),
                modifier = Modifier.fillMaxWidth(),
                decorationBox = {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally)
                    ) {
                        repeat(boxes) { i ->
                            val active = i == code.length.coerceAtMost(boxes - 1)
                            Box(
                                Modifier.size(width = 52.dp, height = 64.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(
                                        if (G.isDark) Color(0xFF1E1E24) else Color.White
                                    )
                                    .border(
                                        if (active) 2.dp else 1.dp,
                                        if (active) G.text else G.border,
                                        RoundedCornerShape(16.dp)
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                GText(
                                    code.getOrNull(i)?.toString().orEmpty(),
                                    26.sp, FontWeight.Bold, color = G.text, maxLines = 1
                                )
                            }
                        }
                    }
                }
            )
            if (error != null) {
                Spacer(Modifier.height(14.dp))
                GText(
                    error.resolve(), 14.sp,
                    color = MaterialTheme.colorScheme.error, align = TextAlign.Center
                )
            }
            Spacer(Modifier.height(26.dp))
            // Verify: inverse button (black in light, white in dark).
            Box(
                Modifier.fillMaxWidth().height(64.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(
                        if (code.isNotBlank() && !working) G.inverseBox
                        else G.inverseBox.copy(alpha = 0.45f)
                    )
                    .gClickable(
                        role = Role.Button,
                        enabled = code.isNotBlank() && !working
                    ) { onSubmit(code) },
                contentAlignment = Alignment.Center
            ) {
                if (working) {
                    CircularProgressIndicator(
                        color = G.inverseOnBox, strokeWidth = 3.dp,
                        modifier = Modifier.size(26.dp)
                    )
                } else {
                    GText(
                        tr("Verify"), 18.sp, FontWeight.Bold,
                        color = G.inverseOnBox, maxLines = 1
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
            TextButton(
                onClick = { systemScreens.openTelegramApp() },
                enabled = !working
            ) {
                Text(tr("Open Telegram"), color = G.text, fontWeight = FontWeight.Bold)
            }
            TextButton(onClick = onResend, enabled = !working) {
                Text(tr("Resend code"), color = G.muted)
            }
        }
        if (error != null && !showManual) {
            Spacer(Modifier.height(8.dp))
            GText(
                error.resolve(), 14.sp,
                color = MaterialTheme.colorScheme.error, align = TextAlign.Center
            )
        }
    }
}

@Composable
private fun PasswordStep(
    working: Boolean,
    error: UiText?,
    hint: String?,
    onSubmit: (String) -> Unit
) {
    var password by rememberSaveable { mutableStateOf("") }
    OnboardingPage(
        icon = Icons.Filled.Lock,
        title = stringResource(Res.string.onboarding_two_step_verification),
        description = hint?.takeIf { it.isNotBlank() }?.let {
            trf("Enter your Telegram password. Hint: %1\$s", it)
        } ?: tr("এই অ্যাকাউন্টে ২-ধাপের পাসওয়ার্ড চালু আছে। টেলিগ্রাম-এর পাসওয়ার্ডটি দিন।", "This account has a two-step password. Enter your Telegram password.")
    ) {
        OnboardingField(
            value = password,
            onChange = { password = it },
            label = stringResource(Res.string.onboarding_password),
            keyboardType = KeyboardType.Password,
            password = true,
            enabled = !working
        )
        ErrorAndAction(
            working = working,
            error = error,
            actionLabel = stringResource(Res.string.onboarding_sign),
            enabled = password.isNotEmpty(),
            onAction = { onSubmit(password) }
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun PermissionsStep(working: Boolean, onResolved: () -> Unit) {
    var mediaRequested by rememberSaveable { mutableStateOf(false) }
    val mediaPermissions = listOf(
        AppPermission.MEDIA_IMAGES,
        AppPermission.MEDIA_VIDEO,
        AppPermission.MEDIA_AUDIO,
        AppPermission.NOTIFICATIONS
    )
    val permissionChecker = koinInject<PermissionChecker>()
    val permissionRequester = LocalPermissionRequester.current
    val systemScreens = LocalSystemScreens.current

    fun mediaAccess(): Boolean = mediaPermissions.all { permissionChecker.isGranted(it) }

    var mediaGranted by remember { mutableStateOf(mediaAccess()) }

    var allFilesGranted by remember { mutableStateOf(permissionChecker.hasAllFilesAccess()) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                mediaGranted = mediaAccess()
                allFilesGranted = permissionChecker.hasAllFilesAccess()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val askForMedia = !mediaGranted && !mediaRequested
    com.drdisagree.teledrive.presentation.gochao.GSetupPermissionsContent(
        working = working,
        primaryLabel = when {
            askForMedia -> stringResource(Res.string.onboarding_allow_media)
            !allFilesGranted -> stringResource(Res.string.onboarding_allow_all_files)
            else -> stringResource(Res.string.onboarding_continue)
        },
        showContinueWithout = (mediaRequested || mediaGranted) && !allFilesGranted,
        onPrimary = {
            when {
                askForMedia -> permissionRequester.request(mediaPermissions) { mediaRequested = true }
                !allFilesGranted -> systemScreens.openAllFilesAccess()
                else -> onResolved()
            }
        },
        onContinueWithout = onResolved
    )
}

@Composable
internal fun BackupSetupStep(
    state: OnboardingUiState,
    onDcim: (Boolean) -> Unit,
    onPictures: (Boolean) -> Unit,
    onMovies: (Boolean) -> Unit,
    onAutoBackup: (Boolean) -> Unit,
    onWifiOnly: (Boolean) -> Unit,
    onFinish: () -> Unit,
    finishing: Boolean
) {
    com.drdisagree.teledrive.presentation.gochao.GSetupBackupContent(
        cameraAvailable = state.cameraFolderAvailable,
        backupDcim = state.backupDcim,
        backupPictures = state.backupPictures,
        backupMovies = state.backupMovies,
        autoBackup = state.autoBackupEnabled,
        wifiOnly = state.wifiOnly,
        conditionsAvailable = state.backupConditionsAvailable,
        finishing = finishing,
        onDcim = onDcim,
        onPictures = onPictures,
        onMovies = onMovies,
        onAutoBackup = onAutoBackup,
        onWifiOnly = onWifiOnly,
        onFinish = onFinish
    )
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier
            .padding(start = 4.dp, bottom = 6.dp)
            .semantics { heading() }
    )
}

@Composable
private fun ToggleCard(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = if (checked) {
            MaterialTheme.colorScheme.secondaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier
                    .weight(1f)
                    .clearAndSetSemantics {}
            )
            Spacer(Modifier.width(16.dp))
            Switch(colors = gSwitchColors(),
                checked = checked,
                onCheckedChange = onChange,
                modifier = Modifier.semantics { contentDescription = label }
            )
        }
    }
}

@Composable
private fun OnboardingField(
    value: String,
    onChange: (String) -> Unit,
    label: String,
    supportingText: String? = null,
    keyboardType: KeyboardType = KeyboardType.Text,
    password: Boolean = false,
    enabled: Boolean = true,
    prefix: String? = null
) {
    OutlinedTextField(colors = gTextFieldColors(),
        value = value,
        onValueChange = onChange,
        enabled = enabled,
        label = { Text(label) },
        prefix = prefix?.let {
            {
                Text(text = it, modifier = Modifier.padding(end = PREFIX_GAP))
            }
        },
        supportingText = supportingText?.let { { Text(it) } },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        visualTransformation = if (password) {
            PasswordVisualTransformation()
        } else {
            VisualTransformation.None
        },
        modifier = Modifier.fillMaxWidth().dpadExit()
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun BigButton(
    label: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    loading: Boolean = false
) {
    Button(
        onClick = onClick,
        shapes = ButtonDefaults.shapes(),
        enabled = enabled,
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        if (loading) {
            LoadingIndicator(
                color = LocalContentColor.current,
                modifier = Modifier.size(26.dp)
            )
            Spacer(Modifier.size(10.dp))
        }
        Text(label, style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
private fun ErrorAndAction(
    working: Boolean,
    error: UiText?,
    actionLabel: String,
    enabled: Boolean,
    onAction: () -> Unit
) {
    Column {
        error?.let {
            Spacer(Modifier.height(14.dp))
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.errorContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = it.resolve(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                )
            }
        }
        Spacer(Modifier.height(28.dp))
        BigButton(
            label = actionLabel,
            onClick = onAction,
            enabled = enabled && !working,
            loading = working
        )
    }
}

private val EmphasizedEasing = CubicBezierEasing(0.2f, 0f, 0f, 1f)
private const val STEP_SLIDE_MS = 380

private val PAGE_PADDING = 28.dp
private val PAGE_VERTICAL_PADDING = 24.dp

private val PREFIX_GAP = 4.dp
private val SPINNER_SIZE = 20.dp
private val SPINNER_STROKE = 2.dp

// Scanners expect dark modules on light.
private val QR_SURFACE = Color.White
private const val QR_WIDTH_FRACTION = 0.8f
private val QR_PADDING = 16.dp
private val QR_STEP_BADGE = 28.dp
private val QR_BUTTON_ICON = 18.dp
private const val TELEGRAM_PROBE_URI = "tg://login"

private val SIGN_IN_STEPS = setOf(
    OnboardingStep.WELCOME,
    OnboardingStep.API_CREDENTIALS,
    OnboardingStep.PHONE,
    OnboardingStep.EMAIL_ADDRESS,
    OnboardingStep.EMAIL_CODE,
    OnboardingStep.CODE,
    OnboardingStep.PASSWORD
)


/** Country name in the chosen app language/script (ICU locale data). */
internal fun countryDisplayName(iso: String, fallback: String): String {
    val lang = com.drdisagree.teledrive.domain.model.AppLanguageState.current
    if (lang == com.drdisagree.teledrive.domain.model.AppLanguage.ENGLISH) return fallback
    val name = runCatching {
        java.util.Locale("", iso).getDisplayCountry(java.util.Locale(lang.code))
    }.getOrNull()
    return if (!name.isNullOrBlank() && name != iso) name else tr(fallback)
}

/** A selectable country for login, like Telegram: flag, name, dial code. */
internal data class LoginCountry(val name: String, val iso: String, val dial: String) {
    val flag: String get() = iso.uppercase().map { c ->
        String(Character.toChars(0x1F1E6 + (c - 'A')))
    }.joinToString("")
}

internal val LOGIN_COUNTRIES = listOf(
    LoginCountry("Bangladesh", "BD", "880"), LoginCountry("India", "IN", "91"),
    LoginCountry("Pakistan", "PK", "92"), LoginCountry("Nepal", "NP", "977"),
    LoginCountry("Sri Lanka", "LK", "94"), LoginCountry("Myanmar", "MM", "95"),
    LoginCountry("Bhutan", "BT", "975"), LoginCountry("Maldives", "MV", "960"),
    LoginCountry("Afghanistan", "AF", "93"), LoginCountry("Saudi Arabia", "SA", "966"),
    LoginCountry("United Arab Emirates", "AE", "971"), LoginCountry("Qatar", "QA", "974"),
    LoginCountry("Kuwait", "KW", "965"), LoginCountry("Oman", "OM", "968"),
    LoginCountry("Bahrain", "BH", "973"), LoginCountry("Malaysia", "MY", "60"),
    LoginCountry("Singapore", "SG", "65"), LoginCountry("Indonesia", "ID", "62"),
    LoginCountry("Thailand", "TH", "66"), LoginCountry("Vietnam", "VN", "84"),
    LoginCountry("Philippines", "PH", "63"), LoginCountry("China", "CN", "86"),
    LoginCountry("Japan", "JP", "81"), LoginCountry("South Korea", "KR", "82"),
    LoginCountry("United Kingdom", "GB", "44"), LoginCountry("United States", "US", "1"),
    LoginCountry("Canada", "CA", "1"), LoginCountry("Australia", "AU", "61"),
    LoginCountry("New Zealand", "NZ", "64"), LoginCountry("Germany", "DE", "49"),
    LoginCountry("France", "FR", "33"), LoginCountry("Italy", "IT", "39"),
    LoginCountry("Spain", "ES", "34"), LoginCountry("Portugal", "PT", "351"),
    LoginCountry("Netherlands", "NL", "31"), LoginCountry("Belgium", "BE", "32"),
    LoginCountry("Switzerland", "CH", "41"), LoginCountry("Austria", "AT", "43"),
    LoginCountry("Sweden", "SE", "46"), LoginCountry("Norway", "NO", "47"),
    LoginCountry("Denmark", "DK", "45"), LoginCountry("Finland", "FI", "358"),
    LoginCountry("Ireland", "IE", "353"), LoginCountry("Poland", "PL", "48"),
    LoginCountry("Czechia", "CZ", "420"), LoginCountry("Hungary", "HU", "36"),
    LoginCountry("Greece", "GR", "30"), LoginCountry("Turkey", "TR", "90"),
    LoginCountry("Russia", "RU", "7"), LoginCountry("Ukraine", "UA", "380"),
    LoginCountry("Egypt", "EG", "20"), LoginCountry("Nigeria", "NG", "234"),
    LoginCountry("Kenya", "KE", "254"), LoginCountry("South Africa", "ZA", "27"),
    LoginCountry("Brazil", "BR", "55"), LoginCountry("Mexico", "MX", "52"),
    LoginCountry("Argentina", "AR", "54"), LoginCountry("Chile", "CL", "56"),
    LoginCountry("Colombia", "CO", "57"), LoginCountry("Peru", "PE", "51"),
    LoginCountry("Iran", "IR", "98"), LoginCountry("Iraq", "IQ", "964"),
    LoginCountry("Israel", "IL", "972"), LoginCountry("Jordan", "JO", "962"),
    LoginCountry("Lebanon", "LB", "961"), LoginCountry("Yemen", "YE", "967"),
    LoginCountry("Uzbekistan", "UZ", "998"), LoginCountry("Kazakhstan", "KZ", "7"),
    LoginCountry("Kyrgyzstan", "KG", "996"), LoginCountry("Tajikistan", "TJ", "992"),
    LoginCountry("Turkmenistan", "TM", "993"), LoginCountry("Azerbaijan", "AZ", "994"),
    LoginCountry("Georgia", "GE", "995"), LoginCountry("Armenia", "AM", "374"),
    LoginCountry("Mongolia", "MN", "976"), LoginCountry("Cambodia", "KH", "855"),
    LoginCountry("Laos", "LA", "856"), LoginCountry("Brunei", "BN", "673"),
    LoginCountry("Hong Kong", "HK", "852"), LoginCountry("Taiwan", "TW", "886")
)

/** +880 by default: 01XXXXXXXXX, 1XXXXXXXXX, 8801…, or a full +number for another country. */
internal fun normalizeBdPhone(input: String, dial: String = "880"): String {
    val trimmed = input.trim()
    val digits = trimmed.normalizedDigits().filter(Char::isDigit)
    return when {
        trimmed.startsWith("+") -> "+$digits"
        digits.startsWith("00") -> "+${digits.drop(2)}"
        digits.startsWith(dial) && digits.length > dial.length + 6 -> "+$digits"
        digits.startsWith("0") -> "+$dial${digits.drop(1)}"
        else -> "+$dial$digits"
    }
}

/** Shown while the built-in keys start Telegram; only an error needs the user. */
@Composable
private fun ConnectingStep(error: UiText?, onRetry: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = PAGE_PADDING, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        TelegramBadge()
        Spacer(Modifier.height(20.dp))
        if (error == null) {
            CircularProgressIndicator(color = G.TgBlue, strokeWidth = 3.dp, modifier = Modifier.size(28.dp))
            Spacer(Modifier.height(14.dp))
            GText(tr("টেলিগ্রাম-এর সাথে যুক্ত হচ্ছে…", "Connecting to Telegram…"), 16.sp, color = G.muted)
        } else {
            GText(error.resolve(), 15.sp, color = MaterialTheme.colorScheme.error, align = TextAlign.Center)
            Spacer(Modifier.height(18.dp))
            GButton(tr("আবার চেষ্টা করুন", "Try again"), onClick = onRetry)
        }
    }
}

@Composable
private fun TelegramBadge() {
    // Animated connect hero: expanding rings + orbiting file chips.
    MeghConnectHero(size = 176.dp)
}

/** One field, Bangladesh by default. Everything else waits behind "অন্য উপায়". */
@Composable
private fun SimplePhoneStep(
    working: Boolean,
    error: UiText?,
    registrationRequired: Boolean,
    onUseQrCode: () -> Unit,
    onOtherCountry: () -> Unit,
    onOpenProxy: () -> Unit,
    onSubmit: (String) -> Unit
) {
    var number by rememberSaveable { mutableStateOf("") }
    var more by rememberSaveable { mutableStateOf(false) }
    val simCountry = com.drdisagree.teledrive.presentation.platform.LocalSimCountry.current
    var countryIso by rememberSaveable {
        mutableStateOf(
            com.drdisagree.teledrive.presentation.platform.detectCountryIso(simCountry)
                ?.takeIf { iso -> LOGIN_COUNTRIES.any { it.iso == iso } } ?: "BD"
        )
    }
    var pickingCountry by rememberSaveable { mutableStateOf(false) }
    val country = LOGIN_COUNTRIES.firstOrNull { it.iso == countryIso } ?: LOGIN_COUNTRIES.first()
    val digits = number.filter(Char::isDigit)
    val ready = digits.length >= 7 && !registrationRequired
    Column(
        Modifier.fillMaxWidth().padding(horizontal = PAGE_PADDING, vertical = PAGE_VERTICAL_PADDING),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        TelegramBadge()
        Spacer(Modifier.height(20.dp))
        GText(tr("আপনার ফোন নম্বর", "Your phone number"), 26.sp, FontWeight.Bold, align = TextAlign.Center, modifier = Modifier.meghRise(1))
        Spacer(Modifier.height(8.dp))
        GText(
            tr("যে নম্বরে টেলিগ্রাম খোলা আছে সেটা দিন। টেলিগ্রাম-এ একটি কোড আসবে।",
                "Enter the number your Telegram uses. A code will arrive in Telegram."),
            15.sp, color = G.muted, align = TextAlign.Center,
            modifier = Modifier.meghRise(2)
        )
        Spacer(Modifier.height(24.dp))
        OutlinedTextField(colors = gTextFieldColors(),
            value = number,
            onValueChange = { v -> number = v.filter { it.isDigit() || it == '+' || it == ' ' }.take(18) },
            enabled = !working,
            singleLine = true,
            placeholder = { Text(if (country.iso == "BD") "01XXXXXXXXX" else tr("Phone number")) },
            prefix = {
                Row(
                    Modifier.clip(RoundedCornerShape(10.dp))
                        .clickable(enabled = !working) { pickingCountry = true }
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(country.flag, fontSize = 18.sp)
                    Spacer(Modifier.width(5.dp))
                    Text("+${country.dial}", fontWeight = FontWeight.SemiBold)
                    Text("  ▾", color = G.muted)
                    Spacer(Modifier.width(4.dp))
                }
            },
            textStyle = MaterialTheme.typography.titleMedium,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth().meghRise(3).dpadExit()
        )
        error?.let {
            Spacer(Modifier.height(12.dp))
            GText(it.resolve(), 14.sp, color = MaterialTheme.colorScheme.error, align = TextAlign.Center)
        }
        Spacer(Modifier.height(20.dp))
        // Fixed 50dp slot (the button's height): swapping button <-> spinner
        // must not change the column height and shift everything up/down.
        Box(
            Modifier.fillMaxWidth().height(50.dp),
            contentAlignment = Alignment.Center
        ) {
            if (working) {
                CircularProgressIndicator(color = G.TgBlue, strokeWidth = 3.dp, modifier = Modifier.size(28.dp))
            } else {
                Box(Modifier.fillMaxWidth().meghRise(4)) { GButton(tr("কোড পাঠান", "Send code"), enabled = ready, onClick = { onSubmit(normalizeBdPhone(number, country.dial)) }) }
            }
        }
        Spacer(Modifier.height(10.dp))
        TextButton(onClick = { more = !more }, enabled = !working) {
            Text(tr("অন্য উপায়", "Other ways"), color = G.muted)
        }
        if (more) {
            TextButton(onClick = onOtherCountry) { Text(tr("অন্য দেশের নম্বর", "Number from another country")) }
            TextButton(onClick = onUseQrCode) {
                Icon(Icons.Filled.QrCode2, null, modifier = Modifier.size(QR_BUTTON_ICON))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(Res.string.onboarding_qr_sign_in))
            }
            Spacer(Modifier.height(8.dp))
            BlockedNetworkCard(onOpenProxy = onOpenProxy)
        }
    }
    if (pickingCountry) {
        CountryPickerDialog(
            selected = country,
            onDismiss = { pickingCountry = false },
            onPick = { countryIso = it.iso; pickingCountry = false }
        )
    }
}

/** Telegram-style country list: search by name or dial code, flag + name + code. */
@Composable
private fun CountryPickerDialog(
    selected: LoginCountry,
    onDismiss: () -> Unit,
    onPick: (LoginCountry) -> Unit
) {
    var query by rememberSaveable { mutableStateOf("") }
    val shown = LOGIN_COUNTRIES.filter {
        query.isBlank() || it.name.contains(query, ignoreCase = true) || countryDisplayName(it.iso, it.name).contains(query, ignoreCase = true) ||
            it.dial.startsWith(query.filter(Char::isDigit).ifBlank { " " })
    }
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("Choose country")) },
        text = {
            Column {
                OutlinedTextField(colors = gTextFieldColors(),
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    placeholder = { Text(tr("Search country or code")) },
                    leadingIcon = {
                        Icon(GIcons.Search, null, tint = G.muted, modifier = Modifier.size(20.dp))
                    },
                    shape = GSearchBarShape,
                    modifier = Modifier.fillMaxWidth().height(GSearchBarHeight)
                )
                Spacer(Modifier.height(10.dp))
                androidx.compose.foundation.lazy.LazyColumn(Modifier.height(380.dp)) {
                    items(shown.size) { i ->
                        val c = shown[i]
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                                .clickable { onPick(c) }
                                .padding(horizontal = 10.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(c.flag, fontSize = 22.sp)
                            Spacer(Modifier.width(12.dp))
                            Text(
                                countryDisplayName(c.iso, c.name), Modifier.weight(1f),
                                fontWeight = if (c.iso == selected.iso) FontWeight.Bold else FontWeight.Normal
                            )
                            Text("+${c.dial}", color = G.muted)
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Cancel")) } }
    )
}
