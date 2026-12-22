package com.drdisagree.teledrive.presentation.pro

import com.drdisagree.teledrive.presentation.common.tr
import com.drdisagree.teledrive.presentation.common.trf

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.drdisagree.teledrive.core.telegram.TelegramAuthState
import com.drdisagree.teledrive.core.telegram.TelegramClient
import com.drdisagree.teledrive.core.transfer.MaintenanceScheduler
import com.drdisagree.teledrive.domain.model.UserPreferences
import com.drdisagree.teledrive.domain.repository.SettingsRepository
import com.drdisagree.teledrive.presentation.onboarding.BrandConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put

/**
 * What the app knows about the plan right now. While the owner keeps [subscriptionOn] off, every
 * feature is open to everyone and nothing about plans or prices is shown.
 */
/**
 * Time for plan/trial expiry that a phone-clock change cannot extend.
 * Once a server response has been seen this process, "now" is that server
 * time plus monotonic elapsed time, ignoring the wall clock. Before that
 * (fresh start, offline) it is the wall clock but never below the last
 * server time persisted on this phone, so setting the clock back and
 * restarting cannot resurrect an expired plan/trial either.
 */
internal object ProClock {
    @Volatile private var floorMs: Long = 0L
    @Volatile private var anchorServerMs: Long = 0L
    @Volatile private var anchorElapsedMs: Long = 0L

    fun now(): Long {
        val anchor = anchorServerMs
        if (anchor > 0L) {
            val elapsed = (System.nanoTime() / 1_000_000L - anchorElapsedMs).coerceAtLeast(0L)
            return anchor + elapsed
        }
        return maxOf(System.currentTimeMillis(), floorMs)
    }

    /** A server Date header: trusted, replaces any wall-clock floor. */
    fun observeServer(serverMs: Long) {
        if (serverMs <= 0L) return
        anchorServerMs = serverMs
        anchorElapsedMs = System.nanoTime() / 1_000_000L
        floorMs = serverMs
    }

    /** Persisted last server time from a previous run. */
    fun observeFloor(persistedMs: Long) {
        if (persistedMs > floorMs && anchorServerMs == 0L) floorMs = persistedMs
    }

    fun floor(): Long = maxOf(floorMs, if (anchorServerMs > 0L) now() else 0L)
}

data class ProStatus(
    val plan: String? = null,
    val expiresAt: Long? = null,
    /** Start of the current (or last) paid plan, and the last plan even after it expired. */
    val startedAt: Long? = null,
    val lastPlan: String? = null,
    val lastExpiresAt: Long? = null,
    val known: Boolean = false,
    /**
     * True while the server has not answered for this account yet
     * (clear-data / fresh login, no cached account snapshot). UI must
     * show only loading/neutral then — never a false Free plan or a
     * buy prompt. Pro features stay locked until the server answer
     * that clears this flag, unless the cached panel config says the
     * subscription is off (launch: everything free). The
     * trial/paid/expired decision itself is unchanged.
     */
    val checking: Boolean = true,
    /**
     * True once a Telegram account is signed in (or its cached snapshot
     * was restored), even while [checking] still waits for the server.
     * Lets the More card show the cached Pro/trial state — or a neutral
     * checking state when there is no cached plan — instantly, instead
     * of looking subscription-off until the server answers. A guest
     * (signedIn=false, checking=true) still shows no plan inset.
     */
    val signedIn: Boolean = false,
    val subscriptionOn: Boolean = false,
    val trialUntil: Long? = null,
    val trialStartedAt: Long? = null,
    val freeForever: Boolean = false,
    val proFeatures: Set<String> = ProFeature.BALANCED_KEYS,
    val freeMaxFileMb: Int = 500,
    /** Recycle Bin days for free users when RECYCLE_BIN is a locked Pro feature (Pro keeps 30). */
    val freeTrashDays: Int = 7,
    val notice: String = "",
    val maintenance: Boolean = false,
    val maintenanceMsg: String = "",
    val forceUpdate: Boolean = false,
    /** The notice text the user closed; the card comes back only when the text changes. */
    val dismissedNotice: String = "",
    /** Refer & Earn (panel config/app referral* fields). */
    val referralEnabled: Boolean = false,
    val referralFriendDays: Int = 7,
    val referralFriendsNeeded: Int = 3,
    val referralRewardDays: Int = 30,
    /** Referral discounts (panel percents + saved queue, biggest first). */
    val referralDiscountEnabled: Boolean = true,
    val referralCodeDiscountPct: Int = 10,
    val referralRewardDiscountPct: Int = 50,
    val discountQueue: List<Int> = emptyList(),
    /** Panel free-trial length, for showing "trial + extra = total". */
    val trialDays: Int = 7,
    /** Friends who joined with my code, and reward cycles already claimed. */
    val referralCount: Int = 0,
    val referralClaimedCycles: Int = 0,
    /** Pro time earned from referrals (friend bonus and/or claimed rewards). */
    val referralUntil: Long? = null,
    /** True once a friend's code was applied to this account. */
    val referralCodeApplied: Boolean = false,
    /** Phone-to-phone transfer (free for all; panel can switch it off). */
    val phoneTransferEnabled: Boolean = true,
    /** Tutorial videos: panel switch hides the whole section when off. */
    val tutorialEnabled: Boolean = true,
    val tutorialBnUrl: String = "",
    val tutorialEnUrl: String = "",
    val tutorialBnThumb: String = "",
    val tutorialEnThumb: String = "",
    /** Panel choice for "Visit our website": "home" or "buy" (one only).
     *  Subscription off always opens the homepage (download). */
    val websiteLinkTarget: String = "buy",
    val tutorials: List<TutorialItem> = emptyList(),
    val helpWhatsapp: String = "",
    val helpEmail: String = "",
    val helpFacebook: String = "",
    val helpWebsite: String = "",
    val helpAbout: String = "",
    val helpFaq: List<HelpFaqItem> = emptyList(),
    val tutorialLangEn: Boolean = true,
    val tutorialLangBn: Boolean = true,
    val tutorialLangHi: Boolean = true,
    val appLangBn: Boolean = false,
    val appLangHi: Boolean = false,
    val grafexoAgencyWebsite: String = "",
    val grafexoAgencyFacebook: String = "",
    val grafexoGlobalWebsite: String = "",
    val grafexoGlobalFacebook: String = "",
    /** True only after a fresh panel config was read this run (not cache/defaults). */
    val configLoaded: Boolean = false,
    /**
     * True once the panel config has been read at least once on this
     * phone (fresh or cached), so [subscriptionOn] is a real panel
     * answer and not the built-in default. Until then the plan state
     * is unknown and Pro features stay locked (see [locked]).
     */
    val configKnown: Boolean = false
) {
    /** Where "Visit our website" goes right now. */
    val websiteUrl: String
        get() = if (subscriptionOn && websiteLinkTarget == "buy")
            com.drdisagree.teledrive.core.update.AppLinks.WEBSITE_BUY
        else com.drdisagree.teledrive.core.update.AppLinks.WEBSITE
    val referralActive: Boolean
        get() = referralUntil != null && referralUntil > ProClock.now()

    /** Reward cycles ready to claim right now. */
    /** Discount for the next package purchase, or null when none is saved
     *  (or the panel switched discounts off; saved ones are kept). */
    val nextDiscountPct: Int?
        get() = if (referralDiscountEnabled) discountQueue.firstOrNull() else null

    val referralClaimable: Int
        get() = (referralCount / referralFriendsNeeded.coerceAtLeast(1) - referralClaimedCycles)
            .coerceAtLeast(0)
    val showNotice: Boolean get() = notice.isNotBlank() && notice != dismissedNotice

    val hasPaidPlan: Boolean
        get() = !plan.isNullOrBlank() && (expiresAt == null || expiresAt > ProClock.now())

    val inTrial: Boolean
        get() = !hasPaidPlan && !freeForever && trialUntil != null && trialUntil > ProClock.now()

    val isPro: Boolean
        get() = freeForever || hasPaidPlan || inTrial || referralActive

    /** A paid plan that ran out (and nothing newer is active). */
    val planExpired: Boolean
        get() = !freeForever && !hasPaidPlan && lastPlan != null && lastExpiresAt != null &&
                lastExpiresAt <= ProClock.now()

    fun locked(feature: ProFeature): Boolean {
        // Scanner and the other free basics are free for everyone,
        // always: a panel tick, a cached tick, a missing config or a
        // new install still offline must never lock them. A basic
        // share link is free too; SHARE_LINKS locks only the
        // password/expiry choice on the share card.
        if (feature == ProFeature.SCANNER || feature == ProFeature.THEMES ||
            feature == ProFeature.FAST_UPLOAD || feature == ProFeature.OFFLINE_FILES
        ) return false
        if (feature.key !in proFeatures) return false
        // Cache not restored / plan not verified yet (new install,
        // offline, first frames): Pro stays locked until a verified
        // server answer or a cached snapshot of this account says
        // otherwise. Never a false Pro, and the free basics above
        // stay open while this waits.
        // Verified Pro for this account: a fresh server answer, or
        // the cached snapshot of the same account while offline
        // (checking is false then). A plan still being checked after
        // a fresh login does not count until the server answers.
        if (isPro && !checking) return false
        // Launch period: the panel config (cached or fresh) says the
        // subscription is off, so everything is free for everyone.
        if (configKnown && !subscriptionOn) return false
        // Subscription on and not verified Pro, or the panel state
        // was never verified on this phone: locked until it is.
        return true
    }

    /** Calendar days of Pro left (paid/trial/referral, latest end); null = no expiry. */
    val proRemainingDays: Int?
        get() {
            if (freeForever || (hasPaidPlan && expiresAt == null)) return null
            val until = listOfNotNull(
                expiresAt?.takeIf { hasPaidPlan },
                trialUntil?.takeIf { inTrial },
                referralUntil?.takeIf { referralActive }
            ).maxOrNull() ?: return null
            val now = ProClock.now()
            if (until <= now) return 0
            val zone = java.time.ZoneId.systemDefault()
            val today = java.time.Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
            val end = java.time.Instant.ofEpochMilli(until).atZone(zone).toLocalDate()
            return java.time.temporal.ChronoUnit.DAYS.between(today, end).toInt().coerceAtLeast(1)
        }

    /**
     * Recycle Bin retention: Free = [freeTrashDays]; Pro = the Pro days
     * actually left, capped at the advertised 30 (5 days left -> 5, never
     * 5+30). Buying/extending Pro raises it through the new remaining time.
     * Subscription off (launch, everything open) = 30.
     */
    val recycleRetentionDays: Int
        get() = when {
            locked(ProFeature.RECYCLE_BIN) -> freeTrashDays
            !subscriptionOn -> 30
            isPro -> minOf(30, proRemainingDays ?: 30)
            else -> 30
        }

    /** The Pro features in the owner's current setup, in a stable order. */
    val sellingFeatures: List<ProFeature>
        get() = ProFeature.entries.filter {
            it != ProFeature.SCANNER && it != ProFeature.THEMES && it != ProFeature.FAST_UPLOAD &&
                it != ProFeature.OFFLINE_FILES && it.key in proFeatures
        }
}

/**
 * One shared source of truth for the plan, so every screen reads the same answer instantly from a
 * small cache instead of each screen hitting the network on its own.
 */
class ProRepository(
    private val telegramClient: TelegramClient,
    private val settingsRepository: SettingsRepository,
    private val maintenanceScheduler: MaintenanceScheduler,
    private val dataStore: DataStore<Preferences>
) {
    internal val backend = ProBackend(dataStore)

    /** For the background notification check. */
    suspend fun myPayments(): List<PaymentRow> = backend.payments()
    suspend fun telegramId(): Long? = runCatching { telegramClient.getCurrentUser().id }.getOrNull()

    /**
     * True only when TDLib says there is no signed-in account. A failed
     * GetMe (offline, still starting) is NOT signed out and must never
     * clear the previous account's push topics or cached plan.
     */
    fun isSignedOut(): Boolean = when (telegramClient.authState.value) {
        is TelegramAuthState.WaitingForPhoneNumber,
        is TelegramAuthState.WaitingForCode,
        is TelegramAuthState.WaitingForQrScan,
        is TelegramAuthState.WaitingForEmailAddress,
        is TelegramAuthState.WaitingForEmailCode,
        is TelegramAuthState.WaitingForPassword,
        is TelegramAuthState.RegistrationRequired,
        is TelegramAuthState.LoggingOut,
        is TelegramAuthState.Closed -> true
        else -> false
    }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val refreshLock = Mutex()
    private var lastRefreshAt = 0L
    private var lastOpenReportAt = 0L

    /** Set by the UI once, so the dashboard can show which build each user runs. */
    @Volatile
    var appVersion: String = ""

    /**
     * Completed once the cached plan has been enforced on this start
     * (applyLimits from cache, before any network answer). Background
     * workers await this so a plan that expired while the app was
     * closed cannot keep auto backup / old Recycle days running.
     */
    private val cacheEnforced = CompletableDeferred<Unit>()

    suspend fun awaitCacheEnforced() {
        runCatching {
            kotlinx.coroutines.withTimeoutOrNull(15_000L) { cacheEnforced.await() }
        }
    }

    private val _status = MutableStateFlow(ProStatus())
    val status: StateFlow<ProStatus> = _status.asStateFlow()

    /**
     * My invite code from the local cache, so Refer & Earn can show it on the
     * first frame. The code is deterministic from the Telegram id, so the
     * cached value never goes stale for the same account; it is refreshed
     * whenever the signed-in account is seen and cleared on sign-out.
     */
    private val _cachedReferralCode = MutableStateFlow<String?>(null)
    val cachedReferralCode: StateFlow<String?> = _cachedReferralCode.asStateFlow()

    /** Joined-friend names from the last server snapshot, shown instantly. */
    private val _cachedReferralFriends = MutableStateFlow<List<String>>(emptyList())
    val cachedReferralFriends: StateFlow<List<String>> = _cachedReferralFriends.asStateFlow()

    private suspend fun rememberReferralCode(telegramId: Long) {
        val code = referralCodeFor(telegramId)
        if (_cachedReferralCode.value == code) return
        _cachedReferralCode.value = code
        runCatching { dataStore.edit { it[CACHED_REF_CODE] = code } }
    }

    private suspend fun clearReferralCode() {
        _cachedReferralCode.value = null
        runCatching { dataStore.edit { it.remove(CACHED_REF_CODE) } }
    }

    /** Drops every account-owned cached value (plan, trial, referral), keeping panel config. */
    private suspend fun clearAccountCache() {
        _cachedReferralCode.value = null
        _cachedReferralFriends.value = emptyList()
        _status.value = _status.value.copy(
            plan = null, expiresAt = null, startedAt = null,
            lastPlan = null, lastExpiresAt = null,
            trialUntil = null, trialStartedAt = null, freeForever = false,
            referralCount = 0, referralClaimedCycles = 0,
            referralUntil = null, referralCodeApplied = false,
            discountQueue = emptyList(), checking = true, signedIn = false
        )
        runCatching {
            dataStore.edit {
                it.remove(CACHED_PLAN); it.remove(CACHED_EXPIRES)
                it.remove(CACHED_STARTED); it.remove(CACHED_LAST_PLAN)
                it.remove(CACHED_LAST_EXPIRES); it.remove(CACHED_TRIAL_UNTIL)
                it.remove(CACHED_FREE_FOREVER); it.remove(CACHED_FIRST_SEEN)
                it.remove(CACHED_TRIAL_START); it.remove(CACHED_REF_COUNT)
                it.remove(CACHED_REF_CLAIMED); it.remove(CACHED_REF_UNTIL)
                it.remove(CACHED_REF_APPLIED); it.remove(CACHED_REF_CODE)
                it.remove(CACHED_DISCOUNT_QUEUE)
                it.remove(CACHED_REF_FRIENDS); it.remove(CACHED_REF_OWNER)
                // Remembered Pro toggles belong to the old account too:
                // they must never switch back on for the next sign-in.
                it.remove(REMEMBER_AUTO_BACKUP); it.remove(REMEMBER_INSTANT_BACKUP)
                it.remove(REMEMBER_BG_PLAYBACK); it.remove(REMEMBER_AUTO_PLAY_NEXT)
                it.remove(REMEMBER_DELETE_AFTER_UPLOAD)
                it.remove(REMEMBER_ENCRYPT_FILES)
            }
        }
    }

    init {
        scope.launch {
            val saved = runCatching { dataStore.data.first() }.getOrNull()
            saved?.get(CLOCK_FLOOR)?.let { ProClock.observeFloor(it) }
            if (saved != null && telegramClient.authState.value !is TelegramAuthState.WaitingForPhoneNumber) {
                _cachedReferralCode.value = saved[CACHED_REF_CODE]?.takeIf { it.isNotBlank() }
                _cachedReferralFriends.value = saved[CACHED_REF_FRIENDS]
                    ?.split("\n")?.filter { it.isNotBlank() }.orEmpty()
            }
            if (saved != null && !_status.value.known) {
                val plan = saved[CACHED_PLAN]?.takeIf { it.isNotBlank() }
                val expires = saved[CACHED_EXPIRES]?.takeIf { it > 0 }
                _status.value = ProStatus(
                    plan = plan,
                    expiresAt = expires,
                    startedAt = saved[CACHED_STARTED]?.takeIf { it > 0 },
                    lastPlan = saved[CACHED_LAST_PLAN]?.takeIf { it.isNotBlank() },
                    lastExpiresAt = saved[CACHED_LAST_EXPIRES]?.takeIf { it > 0 },
                    known = true,
                    checking = saved[CACHED_ACCOUNT] == null,
                    signedIn = saved[CACHED_ACCOUNT] != null || _status.value.signedIn,
                    subscriptionOn = saved[CACHED_SUB_ON] ?: false,
                    trialUntil = saved[CACHED_TRIAL_UNTIL]?.takeIf { it > 0 },
                    freeForever = saved[CACHED_FREE_FOREVER] ?: false,
                    proFeatures = saved[CACHED_FEATURES]?.let(::splitKeys) ?: ProFeature.BALANCED_KEYS,
                    freeMaxFileMb = saved[CACHED_FREE_MB] ?: 500,
                    freeTrashDays = saved[CACHED_FREE_TRASH] ?: 7,
                    notice = saved[CACHED_NOTICE].orEmpty(),
                    maintenance = saved[CACHED_MAINTENANCE] ?: false,
                    maintenanceMsg = saved[CACHED_MAINTENANCE_MSG].orEmpty(),
                    forceUpdate = saved[CACHED_FORCE_UPDATE] ?: false,
                    dismissedNotice = saved[DISMISSED_NOTICE].orEmpty(),
                    referralEnabled = saved[CACHED_REF_ENABLED] ?: false,
                    referralFriendDays = saved[CACHED_REF_FRIEND_DAYS] ?: 7,
                    referralFriendsNeeded = saved[CACHED_REF_NEEDED] ?: 3,
                    referralRewardDays = saved[CACHED_REF_REWARD_DAYS] ?: 30,
                    referralDiscountEnabled = saved[CACHED_REF_DISCOUNT_ON] ?: true,
                    referralCodeDiscountPct = saved[CACHED_REF_CODE_PCT] ?: 10,
                    referralRewardDiscountPct = saved[CACHED_REF_REWARD_PCT] ?: 50,
                    discountQueue = saved[CACHED_DISCOUNT_QUEUE]
                        ?.split(",")?.mapNotNull { it.trim().toIntOrNull() }
                        ?.filter { it in 1..90 }.orEmpty(),
                    trialDays = saved[CACHED_TRIAL_DAYS] ?: 7,
                    referralCount = saved[CACHED_REF_COUNT] ?: 0,
                    referralClaimedCycles = saved[CACHED_REF_CLAIMED] ?: 0,
                    referralUntil = saved[CACHED_REF_UNTIL]?.takeIf { it > 0 },
                    referralCodeApplied = saved[CACHED_REF_APPLIED] ?: false,
                    phoneTransferEnabled = saved[CACHED_PHONE_TRANSFER] ?: true,
                    tutorialEnabled = saved[CACHED_TUTORIAL_ON] ?: true,
                    tutorialBnUrl = saved[CACHED_TUTORIAL_BN].orEmpty(),
                    tutorialEnUrl = saved[CACHED_TUTORIAL_EN].orEmpty(),
                    tutorialBnThumb = saved[CACHED_TUTORIAL_BN_THUMB].orEmpty(),
                    tutorialEnThumb = saved[CACHED_TUTORIAL_EN_THUMB].orEmpty(),
                    websiteLinkTarget = saved[CACHED_WEBSITE_TARGET] ?: "buy",
                    tutorials = decodeTutorials(saved[CACHED_TUTORIALS]),
                    helpWhatsapp = saved[CACHED_HELP_WHATSAPP].orEmpty(),
                    helpEmail = saved[CACHED_HELP_EMAIL].orEmpty(),
                    helpFacebook = saved[CACHED_HELP_FACEBOOK].orEmpty(),
                    helpWebsite = saved[CACHED_HELP_WEBSITE].orEmpty(),
                    helpAbout = saved[CACHED_HELP_ABOUT].orEmpty(),
                    helpFaq = decodeFaq(saved[CACHED_HELP_FAQ]),
                    tutorialLangEn = saved[CACHED_TUT_LANG_EN] ?: true,
                    tutorialLangBn = saved[CACHED_TUT_LANG_BN] ?: true,
                    tutorialLangHi = saved[CACHED_TUT_LANG_HI] ?: true,
                    appLangBn = saved[CACHED_APP_LANG_BN] ?: false,
                    appLangHi = saved[CACHED_APP_LANG_HI] ?: false,
                    grafexoAgencyWebsite = saved[CACHED_AGENCY_WEB].orEmpty(),
                    grafexoAgencyFacebook = saved[CACHED_AGENCY_FB].orEmpty(),
                    grafexoGlobalWebsite = saved[CACHED_GLOBAL_WEB].orEmpty(),
                    grafexoGlobalFacebook = saved[CACHED_GLOBAL_FB].orEmpty(),
                    // Older installs have no explicit flag; a cached
                    // subscription switch means the panel config was
                    // read at least once on this phone.
                    configKnown = saved[CACHED_CONFIG_KNOWN] ?: (saved[CACHED_SUB_ON] != null)
                )
                // Enforce the cached plan right away, before any
                // network answer: a plan/trial that expired while the
                // app was closed (or a fresh login still being
                // checked) must not keep auto backup / background
                // music running offline. Toggles switched off here
                // are remembered and restored on renewal (applyLimits).
                // Under the refresh lock so a login-triggered refresh
                // cannot apply limits at the same moment.
                refreshLock.withLock { applyLimits(_status.value) }
            }
            cacheEnforced.complete(Unit)
            refresh(force = true)
        }
        // A signed-out phone must never keep showing the previous account's code.
        scope.launch {
            telegramClient.authState.collect { state ->
                when (state) {
                    is TelegramAuthState.WaitingForPhoneNumber,
                    is TelegramAuthState.WaitingForCode,
                    is TelegramAuthState.WaitingForQrScan,
                    is TelegramAuthState.WaitingForEmailAddress,
                    is TelegramAuthState.WaitingForEmailCode,
                    is TelegramAuthState.WaitingForPassword,
                    is TelegramAuthState.RegistrationRequired,
                    is TelegramAuthState.LoggingOut,
                    is TelegramAuthState.Closed -> clearAccountCache()
                    is TelegramAuthState.Ready -> {
                        // Login just finished (or a signed-in start with
                        // no cached snapshot): mark signed-in now so the
                        // More card shows the cached/neutral plan state
                        // at once, and start the server check right away
                        // instead of waiting for the next navigation
                        // throttle, foreground, or 5-minute poll — that
                        // wait was the card popping in long after login.
                        if (!_status.value.signedIn) {
                            _status.value = _status.value.copy(signedIn = true)
                        }
                        if (_status.value.checking) refreshAsync(force = true)
                    }
                    else -> Unit
                }
            }
        }
    }

    /** Skipped if asked again within a few minutes. */
    fun refreshAsync(force: Boolean = false) {
        scope.launch { refresh(force) }
    }

    /** Called when the app comes to the front: counts an open (at most every 30 min) and refreshes. */
    fun onAppOpened() {
        scope.launch {
            val now = System.currentTimeMillis()
            if (now - lastOpenReportAt >= OPEN_REPORT_GAP_MS) {
                lastOpenReportAt = now
                reportOpen()
            }
            refresh(force = true)
        }
        startPolling()
    }

    private var pollJob: kotlinx.coroutines.Job? = null

    /** While the app is on screen, re-reads the owner's switches and plan every 5 minutes (open/resume refresh instantly). */
    private fun startPolling() {
        if (pollJob?.isActive == true) return
        pollJob = scope.launch {
            while (true) {
                kotlinx.coroutines.delay(FOREGROUND_POLL_MS)
                refresh(force = true)
            }
        }
    }

    /** Called when the app goes to the background. */
    fun onAppHidden() {
        pollJob?.cancel()
        pollJob = null
    }

    private suspend fun reportOpen() {
        try {
            if (!BrandConfig.hasFirebase) return
            val user = telegramClient.getCurrentUser()
            val name = listOf(user.firstName, user.lastName).filter(String::isNotBlank).joinToString(" ")
            val firstSeen = backend.reportOpen(
                telegramId = user.id,
                name = name,
                phoneDigits = phoneDigits(user.phoneNumber),
                appBuild = appVersion,
                device = deviceModel()
            )
            if (firstSeen != null) dataStore.edit { it[CACHED_FIRST_SEEN] = firstSeen; it[CACHED_TRIAL_START] = firstSeen }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Not signed in yet or offline: the next open tries again.
            lastOpenReportAt = 0L
        }
    }

    suspend fun refresh(force: Boolean = false): Boolean = refreshLock.withLock {
        val now = System.currentTimeMillis()
        if (!force && now - lastRefreshAt < MIN_REFRESH_GAP_MS) return@withLock true
        try {
            if (!BrandConfig.hasFirebase) return@withLock false
            val config = backend.appConfig()
            backend.lastServerTimeMs.takeIf { it > 0L }?.let { ProClock.observeServer(it) }
            val user = runCatching { telegramClient.getCurrentUser() }.getOrNull()
            if (user == null) {
                if (!isSignedOut()) {
                    // Still signed in (or still starting) but GetMe failed:
                    // keep the cached plan/trial and push topics untouched.
                    return@withLock false
                }
                runCatching { com.drdisagree.teledrive.presentation.gochao.GochaoPushBridge.onAccount?.invoke(null, false) }
                // Before sign-in only the owner's switches matter.
                publish(_status.value.copy(known = true, checking = true, signedIn = false).withConfig(config, firstSeen = null))
                return@withLock false
            }
            val cachedAccount = runCatching { dataStore.data.first()[CACHED_ACCOUNT] }.getOrNull()
            if (cachedAccount != null && cachedAccount != user.id) clearAccountCache()
            runCatching { dataStore.edit { it[CACHED_ACCOUNT] = user.id } }
            rememberReferralCode(user.id)
            val subscription = backend.subscription(user.id)
            val freeForever = runCatching { backend.isFreeForever(phoneDigits(user.phoneNumber)) }
                .getOrDefault(_status.value.freeForever)
            // Trial start lives on the server per Telegram account
            // (users/{id}.trialStartedAt, set once, never reset), so a
            // reinstall or new sign-in cannot restart the free trial.
            // Offline, the cached server value is used; with neither, no
            // trial is invented locally.
            val cachedTrial = dataStore.data.first()[CACHED_TRIAL_START]
                ?: dataStore.data.first()[CACHED_FIRST_SEEN]
            var firstSeen = runCatching { backend.trialStartedAt(user.id) }.getOrNull()
            if (firstSeen == null) {
                // Not recorded yet (first connect) or record still owned by a
                // previous sign-in (reinstall): recording the open creates /
                // reclaims it and returns the original trial start.
                reportOpen()
                firstSeen = runCatching { backend.trialStartedAt(user.id) }.getOrNull()
                    ?: dataStore.data.first()[CACHED_TRIAL_START]
            }
            if (firstSeen != null) {
                dataStore.edit { it[CACHED_TRIAL_START] = firstSeen; it[CACHED_FIRST_SEEN] = firstSeen }
            } else {
                firstSeen = cachedTrial
            }
            val active = subscription?.takeIf { it.isActive }
            val trialEnd = firstSeen?.let { start ->
                val trialStart = listOfNotNull(start, config.subscriptionStartedAt).maxOrNull() ?: start
                if (config.subscriptionEnabled && config.trialDays > 0) trialStart + config.trialDays * DAY_MS else null
            }
            val referral = runCatching {
                referralState(user.id, config, trialEnd, subscription?.expiresAt)
            }.getOrNull()
            publish(
                ProStatus(
                    plan = active?.plan,
                    expiresAt = active?.expiresAt,
                    startedAt = subscription?.startedAt,
                    lastPlan = subscription?.plan,
                    lastExpiresAt = subscription?.expiresAt,
                    known = true,
                    checking = false,
                    signedIn = true,
                    freeForever = freeForever,
                    dismissedNotice = _status.value.dismissedNotice,
                    referralCount = referral?.count ?: _status.value.referralCount,
                    referralClaimedCycles = referral?.claimedCycles
                        ?: _status.value.referralClaimedCycles,
                    referralUntil = referral?.until ?: _status.value.referralUntil,
                    referralCodeApplied = referral?.codeApplied
                        ?: _status.value.referralCodeApplied,
                    discountQueue = referral?.discountQueue
                        ?: _status.value.discountQueue
                ).withConfig(config, firstSeen)
            )
            lastRefreshAt = now
            runCatching { com.drdisagree.teledrive.presentation.gochao.GochaoPushBridge.onAccount?.invoke(user.id, _status.value.isPro) }
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            false
        }
    }

    /** After the Pro screen reads a fresh subscription. */
    internal suspend fun apply(subscription: Subscription?) {
        val active = subscription?.takeIf { it.isActive }
        publish(_status.value.copy(
            plan = active?.plan, expiresAt = active?.expiresAt, known = true, checking = false,
            startedAt = subscription?.startedAt, lastPlan = subscription?.plan, lastExpiresAt = subscription?.expiresAt
        ))
    }

    private fun ProStatus.withConfig(config: RemoteAppConfig, firstSeen: Long?): ProStatus {
        // Trial starts only once Telegram is connected (firstSeen is set then);
        // a guest who never connected must not show PRO Trial.
        val trialStart = firstSeen?.let { listOfNotNull(it, config.subscriptionStartedAt).maxOrNull() }
        val trialUntil = if (config.subscriptionEnabled && config.trialDays > 0 && trialStart != null) {
            trialStart + config.trialDays * DAY_MS
        } else if (firstSeen == null) {
            // Config-only update (signed out / not connected yet): keep
            // the cached trial instead of wiping it from memory and
            // disk on publish. A real sign-out or account switch has
            // already nulled it in clearAccountCache, so nothing stale
            // can reappear for a guest or the next account.
            this.trialUntil
        } else {
            null
        }
        return copy(
            subscriptionOn = config.subscriptionEnabled,
            trialUntil = trialUntil,
            trialStartedAt = if (trialUntil != null) trialStart ?: this.trialStartedAt else null,
            proFeatures = config.proFeatures,
            freeMaxFileMb = config.freeMaxFileMb,
            freeTrashDays = config.freeTrashDays,
            notice = config.notice,
            maintenance = config.maintenance,
            maintenanceMsg = config.maintenanceMsg,
            forceUpdate = config.forceUpdate,
            referralEnabled = config.referralEnabled,
            referralFriendDays = config.referralFriendDays,
            referralFriendsNeeded = config.referralFriendsNeeded,
            referralRewardDays = config.referralRewardDays,
            referralDiscountEnabled = config.referralDiscountEnabled,
            referralCodeDiscountPct = config.referralCodeDiscountPct,
            referralRewardDiscountPct = config.referralRewardDiscountPct,
            trialDays = config.trialDays,
            phoneTransferEnabled = config.phoneTransferEnabled,
            tutorialEnabled = config.tutorialEnabled,
            tutorialBnUrl = config.tutorialBnUrl,
            tutorialEnUrl = config.tutorialEnUrl,
            tutorialBnThumb = config.tutorialBnThumb,
            tutorialEnThumb = config.tutorialEnThumb,
            websiteLinkTarget = config.websiteLinkTarget,
            tutorials = config.tutorials,
            helpWhatsapp = config.helpWhatsapp,
            helpEmail = config.helpEmail,
            helpFacebook = config.helpFacebook,
            helpWebsite = config.helpWebsite,
            helpAbout = config.helpAbout,
            helpFaq = config.helpFaq,
            tutorialLangEn = config.tutorialLangEn,
            tutorialLangBn = config.tutorialLangBn,
            tutorialLangHi = config.tutorialLangHi,
            appLangBn = config.appLangBn,
            appLangHi = config.appLangHi,
            grafexoAgencyWebsite = config.grafexoAgencyWebsite,
            grafexoAgencyFacebook = config.grafexoAgencyFacebook,
            grafexoGlobalWebsite = config.grafexoGlobalWebsite,
            grafexoGlobalFacebook = config.grafexoGlobalFacebook,
            configLoaded = true,
            configKnown = true
        )
    }

    private suspend fun publish(next: ProStatus) {
        _status.value = next
        dataStore.edit {
            ProClock.floor().takeIf { it > 0L }?.let { floor -> it[CLOCK_FLOOR] = floor }
            it[CACHED_PLAN] = next.plan.orEmpty()
            it[CACHED_EXPIRES] = next.expiresAt ?: 0L
            it[CACHED_STARTED] = next.startedAt ?: 0L
            it[CACHED_LAST_PLAN] = next.lastPlan.orEmpty()
            it[CACHED_LAST_EXPIRES] = next.lastExpiresAt ?: 0L
            it[CACHED_SUB_ON] = next.subscriptionOn
            it[CACHED_TRIAL_UNTIL] = next.trialUntil ?: 0L
            it[CACHED_FREE_FOREVER] = next.freeForever
            it[CACHED_FEATURES] = next.proFeatures.sorted().joinToString(",")
            it[CACHED_FREE_MB] = next.freeMaxFileMb
            it[CACHED_FREE_TRASH] = next.freeTrashDays
            it[CACHED_NOTICE] = next.notice
            it[CACHED_MAINTENANCE] = next.maintenance
            it[CACHED_MAINTENANCE_MSG] = next.maintenanceMsg
            it[CACHED_FORCE_UPDATE] = next.forceUpdate
            it[CACHED_REF_ENABLED] = next.referralEnabled
            it[CACHED_REF_FRIEND_DAYS] = next.referralFriendDays
            it[CACHED_REF_NEEDED] = next.referralFriendsNeeded
            it[CACHED_REF_REWARD_DAYS] = next.referralRewardDays
            it[CACHED_REF_COUNT] = next.referralCount
            it[CACHED_REF_CLAIMED] = next.referralClaimedCycles
            it[CACHED_REF_UNTIL] = next.referralUntil ?: 0L
            it[CACHED_REF_APPLIED] = next.referralCodeApplied
            it[CACHED_REF_DISCOUNT_ON] = next.referralDiscountEnabled
            it[CACHED_REF_CODE_PCT] = next.referralCodeDiscountPct
            it[CACHED_REF_REWARD_PCT] = next.referralRewardDiscountPct
            it[CACHED_DISCOUNT_QUEUE] = next.discountQueue.joinToString(",")
            it[CACHED_TRIAL_DAYS] = next.trialDays
            it[CACHED_PHONE_TRANSFER] = next.phoneTransferEnabled
            it[CACHED_TUTORIAL_ON] = next.tutorialEnabled
            it[CACHED_TUTORIAL_BN] = next.tutorialBnUrl
            it[CACHED_TUTORIAL_EN] = next.tutorialEnUrl
            it[CACHED_TUTORIAL_BN_THUMB] = next.tutorialBnThumb
            it[CACHED_TUTORIAL_EN_THUMB] = next.tutorialEnThumb
            it[CACHED_WEBSITE_TARGET] = next.websiteLinkTarget
            it[CACHED_TUTORIALS] = encodeTutorials(next.tutorials)
            it[CACHED_HELP_WHATSAPP] = next.helpWhatsapp
            it[CACHED_HELP_EMAIL] = next.helpEmail
            it[CACHED_HELP_FACEBOOK] = next.helpFacebook
            it[CACHED_HELP_WEBSITE] = next.helpWebsite
            it[CACHED_HELP_ABOUT] = next.helpAbout
            it[CACHED_HELP_FAQ] = encodeFaq(next.helpFaq)
            it[CACHED_TUT_LANG_EN] = next.tutorialLangEn
            it[CACHED_TUT_LANG_BN] = next.tutorialLangBn
            it[CACHED_TUT_LANG_HI] = next.tutorialLangHi
            it[CACHED_APP_LANG_BN] = next.appLangBn
            it[CACHED_APP_LANG_HI] = next.appLangHi
            it[CACHED_AGENCY_WEB] = next.grafexoAgencyWebsite
            it[CACHED_AGENCY_FB] = next.grafexoAgencyFacebook
            it[CACHED_GLOBAL_WEB] = next.grafexoGlobalWebsite
            it[CACHED_GLOBAL_FB] = next.grafexoGlobalFacebook
            it[CACHED_CONFIG_KNOWN] = next.configKnown
        }
        applyLimits(next)
    }

    /**
     * One user toggle behind a Pro feature. The stored preference is
     * what the background workers read, so a lock must switch it off
     * in storage — but the user's own choice is remembered first
     * ([rememberKey]) and switched back on by itself when the lock
     * lifts (renewal, trial, subscription turned off, feature made
     * free in the panel). Same pattern as the Recycle Bin days.
     */
    private class ProToggle(
        val rememberKey: Preferences.Key<Boolean>,
        val locked: Boolean,
        val current: Boolean,
        // False while the plan is still unknown: a remembered toggle
        // must not switch back on before the lock is known to lift.
        val restoreAllowed: Boolean = true,
        val withValue: (UserPreferences, Boolean) -> UserPreferences
    )

    private fun proToggles(prefs: UserPreferences, status: ProStatus): List<ProToggle> {
        val backupLocked = status.locked(ProFeature.AUTO_BACKUP)
        val musicLocked = status.locked(ProFeature.MUSIC)
        // Encrypt is switched off only when Pro is definitively over
        // (subscription on, config known, plan verified, not Pro):
        // locked() is also true while the plan is still being
        // checked, and forcing encrypt off then would send queued
        // uploads plain. Existing encrypted files stay openable and
        // decryptable either way — that needs the key, not this
        // switch. Subscription off = free as before, and the
        // remembered switch comes back by itself on renewal.
        val encryptLocked = status.locked(ProFeature.ENCRYPT_ALL) &&
            status.configKnown && status.subscriptionOn &&
            !status.checking && !status.isPro
        val encryptRestoreAllowed = !status.locked(ProFeature.ENCRYPT_ALL) &&
            (ProFeature.ENCRYPT_ALL.key !in status.proFeatures ||
                (status.configKnown &&
                    (!status.subscriptionOn ||
                        (status.isPro && !status.checking))))
        return listOf(
            ProToggle(REMEMBER_AUTO_BACKUP, backupLocked, prefs.autoBackupEnabled) { p, v ->
                p.copy(autoBackupEnabled = v)
            },
            ProToggle(REMEMBER_INSTANT_BACKUP, backupLocked, prefs.instantBackupEnabled) { p, v ->
                p.copy(instantBackupEnabled = v)
            },
            ProToggle(REMEMBER_BG_PLAYBACK, musicLocked, prefs.backgroundPlayback) { p, v ->
                p.copy(backgroundPlayback = v)
            },
            ProToggle(REMEMBER_AUTO_PLAY_NEXT, musicLocked, prefs.autoPlayNext) { p, v ->
                p.copy(autoPlayNext = v)
            },
            ProToggle(
                REMEMBER_DELETE_AFTER_UPLOAD,
                status.locked(ProFeature.CLEANUP), prefs.deleteAfterUpload
            ) { p, v -> p.copy(deleteAfterUpload = v) },
            ProToggle(
                REMEMBER_ENCRYPT_FILES,
                encryptLocked, prefs.encryptFiles,
                restoreAllowed = encryptRestoreAllowed
            ) { p, v -> p.copy(encryptFiles = v) }
        )
    }

    /**
     * Keeps the stored limits in step with the plan: locked features switch back to free
     * defaults, and the upload limits follow the owner's settings. A toggle the lock switches
     * off is remembered and restored automatically when the lock lifts, so re-buying Pro
     * brings auto backup / background music back without the user hunting for the switches.
     * Files always stay viewable and downloadable; encrypted files keep opening because the
     * key restore stays free.
     */
    private suspend fun applyLimits(status: ProStatus) {
        applyTrashLimit(status)
        val prefs = settingsRepository.preferences.first()
        val store = dataStore.data.first()
        val toggles = proToggles(prefs, status)
        val remembered = toggles.associate { it.rememberKey to store[it.rememberKey] }
        // About to switch a user-enabled feature off for the lock:
        // remember the choice first, before forcing it off below.
        val toRemember = toggles.filter { it.locked && it.current }
        if (toRemember.isNotEmpty()) {
            dataStore.edit { edit -> toRemember.forEach { edit[it.rememberKey] = true } }
        }
        val limited = limitedFor(prefs, status, remembered)
        if (limited != prefs) {
            settingsRepository.update { current -> limitedFor(current, status, remembered) }
        }
        // Lock lifted and the remembered value restored above: forget
        // it so a later manual switch-off is never resurrected by a
        // future renewal. (Locked and already off keeps its memory.)
        val toForget = toggles.filter {
            !it.locked && it.restoreAllowed && remembered[it.rememberKey] != null
        }
        if (toForget.isNotEmpty()) {
            dataStore.edit { edit -> toForget.forEach { edit.remove(it.rememberKey) } }
        }
        // Re-arm (or disarm) the backup workers whenever the lock or
        // the restore changed the stored backup switches: expiry
        // stops them, renewal starts them again on its own.
        if (limited.autoBackupEnabled != prefs.autoBackupEnabled ||
            limited.instantBackupEnabled != prefs.instantBackupEnabled
        ) {
            runCatching {
                maintenanceScheduler.scheduleAll(
                    backupEnabled = limited.autoBackupEnabled && limited.backupIntervalHours > 0,
                    backupIntervalHours = limited.backupIntervalHours,
                    wifiOnly = limited.backupWifiOnly,
                    chargingOnly = limited.backupChargingOnly,
                    instantBackup = limited.instantBackupEnabled,
                    updateChecks = limited.updateCheckEnabled
                )
            }
        }
    }

    /**
     * Free users keep deleted items for [ProStatus.freeTrashDays] when the Recycle Bin is a Pro
     * feature. The user's own choice is remembered and comes back as soon as the lock lifts.
     */
    private suspend fun applyTrashLimit(status: ProStatus) {
        runCatching {
            val storedDays = settingsRepository.preferences.first().trashAutoClearDays
            // 90/365-day choices are gone (retention caps at 30); an old
            // stored value must not keep or come back as 90/365.
            val days = storedDays.coerceAtMost(30)
            val store = dataStore.data.first()
            val saved = store[TRASH_BEFORE_LIMIT]?.coerceAtMost(30)
            // The Pro-days-left value we wrote last time (e.g. 5). After
            // expiry it must become the Free days the bin shows (7), not
            // linger in storage clearing at 5. A value the user picked
            // themselves (1/7/30) never equals a stale marker once the
            // marker is cleared at the lock transition below.
            val proMarker = store[TRASH_PRO_DAYS]
            if (status.locked(ProFeature.RECYCLE_BIN)) {
                val limit = status.freeTrashDays
                if (days == 0 || days > limit || days == proMarker) {
                    if (saved == null && days != proMarker) {
                        dataStore.edit { it[TRASH_BEFORE_LIMIT] = days }
                    }
                    settingsRepository.update { it.copy(trashAutoClearDays = limit) }
                }
                if (proMarker != null) {
                    dataStore.edit { it.remove(TRASH_PRO_DAYS) }
                }
            } else if (status.isPro) {
                // Auto-clear uses the same days the Recycle Bin shows:
                // Pro days left, capped at 30 (5 left -> clear after 5).
                val proDays = status.recycleRetentionDays
                if (days != proDays) {
                    if (saved == null) dataStore.edit { it[TRASH_BEFORE_LIMIT] = days }
                    settingsRepository.update { it.copy(trashAutoClearDays = proDays) }
                }
                if (proMarker != proDays) {
                    dataStore.edit { it[TRASH_PRO_DAYS] = proDays }
                }
            } else if (saved != null) {
                dataStore.edit {
                    it.remove(TRASH_BEFORE_LIMIT)
                    it.remove(TRASH_PRO_DAYS)
                }
                settingsRepository.update { it.copy(trashAutoClearDays = saved) }
            } else if (storedDays > 30) {
                settingsRepository.update { it.copy(trashAutoClearDays = 30) }
            }
        }
    }

    private fun limitedFor(
        prefs: UserPreferences,
        status: ProStatus,
        remembered: Map<Preferences.Key<Boolean>, Boolean?>
    ): UserPreferences {
        var next = prefs.copy(
            gochaoMaxUploadMb = if (status.locked(ProFeature.BIG_FILES)) status.freeMaxFileMb else 0,
            gochaoMaxConcurrency = if (status.locked(ProFeature.PARALLEL_TRANSFERS)) 1 else 0,
            appLockEnabled = prefs.appLockEnabled, // never auto-off: existing lock stays until the user turns it off
            // encryptFiles is a ProToggle below: forced off only on
            // definitive Pro expiry, remembered and restored on
            // renewal / subscription off. Existing encrypted files
            // stay openable/decryptable regardless of the switch.
            themeColor = if (status.locked(ProFeature.THEMES)) null else prefs.themeColor
        )
        for (toggle in proToggles(prefs, status)) {
            val effective = when {
                toggle.locked -> false
                // The lock lifted and this toggle was on before it:
                // switch it back on exactly as the user left it.
                remembered[toggle.rememberKey] == true &&
                    toggle.restoreAllowed -> true
                else -> toggle.current
            }
            next = toggle.withValue(next, effective)
        }
        return next
    }


    /** Snapshot of my referral state, computed from the server documents. */
    data class ReferralState(
        val count: Int,
        val claimedCycles: Int,
        val until: Long?,
        val codeApplied: Boolean,
        val friends: List<ReferralRow> = emptyList(),
        val discountQueue: List<Int> = emptyList()
    )

    private suspend fun referralState(
        telegramId: Long,
        config: RemoteAppConfig,
        trialUntil: Long? = null,
        paidUntil: Long? = null
    ): ReferralState {
        val friends = backend.myReferrals(telegramId)
        val claims = backend.referralClaims(telegramId)
        val mine = backend.myReferral(telegramId)
        // Friend bonus stacks on what is still running: if the free trial
        // (or a paid plan) is still going when the code is applied, the
        // extra days start after it ends, so the total is trial + extra
        // days (7 + 15 = 22), never overlapped or lost.
        val friendUntil = mine?.createdAt?.let { appliedAt ->
            val from = maxOf(
                appliedAt,
                trialUntil?.takeIf { it > appliedAt } ?: 0L,
                paidUntil?.takeIf { it > appliedAt } ?: 0L
            )
            from + config.referralFriendDays * DAY_MS
        }
        // Only claims this account has actually earned are honoured.
        // Claim documents are written from a phone (anonymous sign-in
        // cannot prove the Telegram id), so a forged claim must buy
        // nothing: honoured cycles are capped at the cycles earned from
        // real referral documents, and each honoured cycle is worth the
        // panel's current reward days — the "days" stored in the claim
        // document is never trusted (same as the friend bonus above,
        // which also uses the current panel value). A forged claim for a
        // cycle that was genuinely earned still just grants that earned
        // reward; extra/forged cycles grant no days and no discount.
        val earnedCycles = friends.size / config.referralFriendsNeeded.coerceAtLeast(1)
        val honouredClaims = claims
            .filter { it.cycle in 1..earnedCycles }
            .distinctBy { it.cycle }
            .sortedBy { it.cycle }
        // Claimed rewards stack the same way: after trial, paid plan,
        // friend bonus and any earlier claim still running, so claiming
        // early never loses days.
        var claimedUntil: Long? = null
        honouredClaims.forEach { claim ->
            val at = claim.claimedAt ?: 0L
            val from = maxOf(
                claimedUntil ?: 0L, at,
                trialUntil?.takeIf { it > at } ?: 0L,
                paidUntil?.takeIf { it > at } ?: 0L,
                friendUntil?.takeIf { it > at } ?: 0L
            )
            claimedUntil = from + config.referralRewardDays.coerceAtLeast(0) * DAY_MS
        }
        // Saved discounts: grant anything earned but not yet stored (code
        // applied / reward cycles claimed). Failure (offline, rules not
        // published yet) keeps the cached queue instead of clearing it.
        // The count is honoured claims only, so a forged high cycle can
        // neither block real claiming nor mint saved discounts.
        val claimedCycles = honouredClaims.maxOfOrNull { it.cycle } ?: 0
        val queue = runCatching {
            backend.syncDiscounts(telegramId, mine != null, honouredClaims.size, config).queue
        }.getOrNull() ?: _status.value.discountQueue
        val names = friends.map { it.refereeName.ifBlank { tr("A friend") }.replace("\n", " ") }
        _cachedReferralFriends.value = names
        runCatching {
            dataStore.edit {
                it[CACHED_REF_FRIENDS] = names.joinToString("\n")
                it[CACHED_REF_OWNER] = telegramId
                it[CACHED_REF_COUNT] = friends.size
            }
        }
        return ReferralState(
            count = friends.size,
            claimedCycles = claimedCycles,
            until = listOfNotNull(friendUntil, claimedUntil).maxOrNull(),
            codeApplied = mine != null,
            friends = friends,
            discountQueue = queue
        )
    }

    /** Fresh referral details for the Refer & Earn screen and notifications. */
    suspend fun referralInfo(): ReferralState? {
        if (!BrandConfig.hasFirebase) return null
        val user = runCatching { telegramClient.getCurrentUser() }.getOrNull() ?: return null
        val config = runCatching { backend.appConfig() }.getOrNull() ?: return null
        val paidUntil = runCatching { backend.subscription(user.id)?.expiresAt }.getOrNull()
        return runCatching {
            referralState(user.id, config, _status.value.trialUntil, paidUntil)
        }.getOrNull()
    }

    /**
     * My own invite code, or null before Telegram is connected. Local only
     * (TDLib GetMe + deterministic code) — never waits on the panel/network,
     * and keeps the instant cache in step for the next open.
     */
    suspend fun myReferralCode(): String? {
        val user = runCatching { telegramClient.getCurrentUser() }.getOrNull() ?: return null
        rememberReferralCode(user.id)
        return _cachedReferralCode.value
    }

    sealed interface ReferralResult {
        data object Ok : ReferralResult
        data class Failed(val message: String) : ReferralResult
    }

    /** Applies a friend's invite code to this account (once, never my own). */
    suspend fun redeemReferralCode(rawCode: String): ReferralResult {
        if (!_status.value.referralEnabled) {
            return ReferralResult.Failed(tr("Refer & Earn is not available right now."))
        }
        val code = rawCode.trim().uppercase().replace(" ", "").replace("-", "")
        val referrerId = decodeReferralCode(code)
            ?: return ReferralResult.Failed(tr("That code doesn't look right. Please check and try again."))
        val user = runCatching { telegramClient.getCurrentUser() }.getOrNull()
            ?: return ReferralResult.Failed(tr("Connect Telegram first, then apply the code."))
        if (referrerId == user.id) {
            return ReferralResult.Failed(tr("You can't use your own code. Ask a friend for theirs."))
        }
        if (_status.value.referralCodeApplied) {
            return ReferralResult.Failed(tr("A friend's code was already applied to this account."))
        }
        val name = listOf(user.firstName, user.lastName)
            .filter(String::isNotBlank).joinToString(" ")
        return try {
            backend.createReferral(referrerId, "", user.id, name, code)
            refresh(force = true)
            runCatching {
                com.drdisagree.teledrive.presentation.gochao.recordNotif(
                    settingsRepository,
                    "referral_applied_${user.id}", "referral_applied",
                    tr("Referral code applied"),
                    if (_status.value.referralDiscountEnabled &&
                        _status.value.referralCodeDiscountPct > 0
                    ) {
                        trf(
                            "You got %1\$s extra days of Megh Drive Pro free, and %2\$s%% off is saved for your next package. Enjoy!",
                            _status.value.referralFriendDays,
                            _status.value.referralCodeDiscountPct
                        )
                    } else {
                        trf("You got %1\$s days of Megh Drive Pro free. Enjoy!", _status.value.referralFriendDays)
                    },
                    "referral"
                )
            }
            ReferralResult.Ok
        } catch (e: DuplicateTrxException) {
            refresh(force = true)
            ReferralResult.Failed(tr("A friend's code was already applied to this account."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            ReferralResult.Failed(tr("Couldn't apply the code. Check your internet and try again."))
        }
    }

    /** Claims the next ready reward cycle; Pro time stacks after current referral time. */
    suspend fun claimReferralReward(): ReferralResult {
        val status = _status.value
        if (!status.referralEnabled) {
            return ReferralResult.Failed(tr("Refer & Earn is not available right now."))
        }
        if (status.referralClaimable <= 0) {
            return ReferralResult.Failed(tr("No reward is ready to claim yet."))
        }
        val user = runCatching { telegramClient.getCurrentUser() }.getOrNull()
            ?: return ReferralResult.Failed(tr("Connect Telegram first."))
        val cycle = status.referralClaimedCycles + 1
        return try {
            backend.claimReferralReward(user.id, cycle, status.referralRewardDays)
            refresh(force = true)
            runCatching {
                com.drdisagree.teledrive.presentation.gochao.recordNotif(
                    settingsRepository,
                    "referral_reward_claimed_${user.id}_$cycle", "referral_reward",
                    tr("Referral reward claimed"),
                    if (status.referralDiscountEnabled && status.referralRewardDiscountPct > 0) {
                        trf(
                            "%1\$s days of Megh Drive Pro were added, and %2\$s%% off is saved for your next package.",
                            status.referralRewardDays, status.referralRewardDiscountPct
                        )
                    } else {
                        trf("%1\$s days of Megh Drive Pro were added to your account.", status.referralRewardDays)
                    },
                    "referral"
                )
            }
            ReferralResult.Ok
        } catch (e: DuplicateTrxException) {
            refresh(force = true)
            ReferralResult.Failed(tr("That reward was already claimed."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            ReferralResult.Failed(tr("Couldn't claim right now. Check your internet and try again."))
        }
    }

    /** At most one small Pro reminder a day, and only while the plan is visible and not owned. */
    suspend fun shouldShowDailyPromo(): Boolean {
        val status = _status.value
        if (!status.subscriptionOn || status.isPro) return false
        val today = java.time.LocalDate.now().toEpochDay()
        return (dataStore.data.first()[PROMO_DAY] ?: -1L) != today
    }

    fun markDailyPromoShown() {
        scope.launch { dataStore.edit { it[PROMO_DAY] = java.time.LocalDate.now().toEpochDay() } }
    }

    /** Hides the owner's notice until its text changes. */
    fun dismissNotice() {
        val text = _status.value.notice
        _status.value = _status.value.copy(dismissedNotice = text)
        scope.launch { dataStore.edit { it[DISMISSED_NOTICE] = text } }
    }

    private companion object {
        val CACHED_MAINTENANCE = booleanPreferencesKey("gochao_maintenance")
        val CACHED_MAINTENANCE_MSG = stringPreferencesKey("gochao_maintenance_msg")
        val CACHED_FORCE_UPDATE = booleanPreferencesKey("gochao_force_update")
        val DISMISSED_NOTICE = stringPreferencesKey("gochao_dismissed_notice")
        val CACHED_PLAN = stringPreferencesKey("gochao_pro_plan")
        val CACHED_EXPIRES = longPreferencesKey("gochao_pro_expires")
        val CACHED_STARTED = longPreferencesKey("gochao_pro_started")
        val CACHED_LAST_PLAN = androidx.datastore.preferences.core.stringPreferencesKey("gochao_pro_last_plan")
        val CACHED_LAST_EXPIRES = longPreferencesKey("gochao_pro_last_expires")
        val CACHED_SUB_ON = booleanPreferencesKey("gochao_sub_on")
        val CACHED_TRIAL_UNTIL = longPreferencesKey("gochao_trial_until")
        val CACHED_FREE_FOREVER = booleanPreferencesKey("gochao_free_forever")
        val CACHED_FEATURES = stringPreferencesKey("gochao_pro_features")
        val CACHED_FREE_MB = intPreferencesKey("gochao_free_mb")
        val CACHED_FREE_TRASH = intPreferencesKey("gochao_free_trash_days")
        val TRASH_BEFORE_LIMIT = intPreferencesKey("gochao_trash_days_before_limit")
        /** The Pro-days-left value we last wrote into trashAutoClearDays. */
        val TRASH_PRO_DAYS = intPreferencesKey("gochao_trash_pro_days")
        val CACHED_CONFIG_KNOWN = booleanPreferencesKey("gochao_config_known")
        /** User toggles a Pro lock switched off, restored when it lifts. */
        val REMEMBER_AUTO_BACKUP = booleanPreferencesKey("gochao_remember_auto_backup")
        val REMEMBER_INSTANT_BACKUP = booleanPreferencesKey("gochao_remember_instant_backup")
        val REMEMBER_BG_PLAYBACK = booleanPreferencesKey("gochao_remember_bg_playback")
        val REMEMBER_AUTO_PLAY_NEXT = booleanPreferencesKey("gochao_remember_auto_play_next")
        val REMEMBER_DELETE_AFTER_UPLOAD =
            booleanPreferencesKey("gochao_remember_delete_after_upload")
        val REMEMBER_ENCRYPT_FILES =
            booleanPreferencesKey("gochao_remember_encrypt_files")
        val CACHED_NOTICE = stringPreferencesKey("gochao_notice")
        val CACHED_FIRST_SEEN = longPreferencesKey("gochao_first_seen")
        val CACHED_TRIAL_START = longPreferencesKey("gochao_trial_started_at")
        val PROMO_DAY = longPreferencesKey("gochao_promo_day")
        val CACHED_REF_ENABLED = booleanPreferencesKey("gochao_ref_enabled")
        val CACHED_REF_FRIEND_DAYS = intPreferencesKey("gochao_ref_friend_days")
        val CACHED_REF_NEEDED = intPreferencesKey("gochao_ref_needed")
        val CACHED_REF_REWARD_DAYS = intPreferencesKey("gochao_ref_reward_days")
        val CACHED_REF_COUNT = intPreferencesKey("gochao_ref_count")
        val CACHED_REF_CLAIMED = intPreferencesKey("gochao_ref_claimed")
        val CACHED_REF_UNTIL = longPreferencesKey("gochao_ref_until")
        val CACHED_REF_APPLIED = booleanPreferencesKey("gochao_ref_applied")
        val CACHED_REF_DISCOUNT_ON = booleanPreferencesKey("gochao_ref_discount_on")
        val CACHED_REF_CODE_PCT = intPreferencesKey("gochao_ref_code_pct")
        val CACHED_REF_REWARD_PCT = intPreferencesKey("gochao_ref_reward_pct")
        val CACHED_DISCOUNT_QUEUE = stringPreferencesKey("gochao_discount_queue")
        val CACHED_TRIAL_DAYS = intPreferencesKey("gochao_trial_days")
        val CACHED_REF_CODE = stringPreferencesKey("gochao_ref_code")
        val CACHED_PHONE_TRANSFER = booleanPreferencesKey("gochao_phone_transfer")
        val CACHED_TUTORIAL_BN = stringPreferencesKey("gochao_tutorial_bn")
        val CACHED_TUTORIAL_EN = stringPreferencesKey("gochao_tutorial_en")
        val CACHED_TUTORIAL_ON = booleanPreferencesKey("gochao_tutorial_on")
        val CACHED_TUTORIAL_BN_THUMB = stringPreferencesKey("gochao_tutorial_bn_thumb")
        val CACHED_TUTORIAL_EN_THUMB = stringPreferencesKey("gochao_tutorial_en_thumb")
        val CACHED_WEBSITE_TARGET = stringPreferencesKey("gochao_website_target")
        val CACHED_ACCOUNT = longPreferencesKey("gochao_pro_account")
        val CLOCK_FLOOR = longPreferencesKey("gochao_clock_floor")
        val CACHED_REF_FRIENDS = stringPreferencesKey("gochao_ref_friends")
        val CACHED_REF_OWNER = longPreferencesKey("gochao_ref_owner")
        val CACHED_TUTORIALS = stringPreferencesKey("gochao_tutorials_json")
        val CACHED_HELP_WHATSAPP = stringPreferencesKey("gochao_help_whatsapp")
        val CACHED_HELP_EMAIL = stringPreferencesKey("gochao_help_email")
        val CACHED_HELP_FACEBOOK = stringPreferencesKey("gochao_help_facebook")
        val CACHED_HELP_WEBSITE = stringPreferencesKey("gochao_help_website")
        val CACHED_HELP_ABOUT = stringPreferencesKey("gochao_help_about")
        val CACHED_HELP_FAQ = stringPreferencesKey("gochao_help_faq_json")
        val CACHED_TUT_LANG_EN = booleanPreferencesKey("gochao_tut_lang_en")
        val CACHED_TUT_LANG_BN = booleanPreferencesKey("gochao_tut_lang_bn")
        val CACHED_TUT_LANG_HI = booleanPreferencesKey("gochao_tut_lang_hi")
        val CACHED_APP_LANG_BN = booleanPreferencesKey("gochao_app_lang_bn")
        val CACHED_APP_LANG_HI = booleanPreferencesKey("gochao_app_lang_hi")
        val CACHED_AGENCY_WEB = stringPreferencesKey("gochao_agency_web")
        val CACHED_AGENCY_FB = stringPreferencesKey("gochao_agency_fb")
        val CACHED_GLOBAL_WEB = stringPreferencesKey("gochao_global_web")
        val CACHED_GLOBAL_FB = stringPreferencesKey("gochao_global_fb")

        private val cacheJson = Json { ignoreUnknownKeys = true }

        fun encodeTutorials(items: List<TutorialItem>): String = buildJsonArray {
            items.forEach { t ->
                add(buildJsonObject {
                    put("id", t.id); put("lang", t.lang); put("title", t.title)
                    put("url", t.url); put("thumb", t.thumb)
                    put("duration", t.duration); put("order", t.order)
                    put("enabled", t.enabled)
                })
            }
        }.toString()

        fun decodeTutorials(raw: String?): List<TutorialItem> = runCatching {
            val arr = cacheJson.parseToJsonElement(raw.orEmpty()) as? JsonArray
                ?: return emptyList()
            arr.mapNotNull { e ->
                val o = e as? JsonObject ?: return@mapNotNull null
                fun str(k: String) = (o[k] as? JsonPrimitive)?.contentOrNull.orEmpty()
                TutorialItem(
                    id = str("id"), lang = str("lang"), title = str("title"),
                    url = str("url"), thumb = str("thumb"), duration = str("duration"),
                    order = str("order").toIntOrNull() ?: 0,
                    enabled = str("enabled") != "false"
                )
            }
        }.getOrDefault(emptyList())

        fun encodeFaq(items: List<HelpFaqItem>): String = buildJsonArray {
            items.forEach { f ->
                add(buildJsonObject { put("q", f.question); put("a", f.answer) })
            }
        }.toString()

        fun decodeFaq(raw: String?): List<HelpFaqItem> = runCatching {
            val arr = cacheJson.parseToJsonElement(raw.orEmpty()) as? JsonArray
                ?: return emptyList()
            arr.mapNotNull { e ->
                val o = e as? JsonObject ?: return@mapNotNull null
                val q = (o["q"] as? JsonPrimitive)?.contentOrNull.orEmpty()
                val a = (o["a"] as? JsonPrimitive)?.contentOrNull.orEmpty()
                if (q.isBlank() || a.isBlank()) null else HelpFaqItem(q, a)
            }
        }.getOrDefault(emptyList())
        const val MIN_REFRESH_GAP_MS = 10_000L
        const val FOREGROUND_POLL_MS = 300_000L
        const val OPEN_REPORT_GAP_MS = 30 * 60_000L
        const val DAY_MS = 86_400_000L

        fun splitKeys(text: String): Set<String> =
            text.split(',').map(String::trim)
                .filter { it in ProFeature.ALL_KEYS && it != ProFeature.SCANNER.key }
                .toSet()

        /** Telegram gives digits without "+": e.g. 8801XXXXXXXXX. */
        fun phoneDigits(phone: String): String {
            val d = phone.filter(Char::isDigit)
            return when {
                d.length == 11 && d.startsWith("01") -> "88$d"
                d.length == 10 && d.startsWith("1") -> "880$d"
                d.startsWith("00880") -> d.removePrefix("00")
                else -> d
            }
        }

        /** Android puts the model in the default user agent, e.g. "...; SM-A515F Build/...". */
        fun deviceModel(): String {
            val agent = System.getProperty("http.agent").orEmpty()
            val inside = agent.substringAfter('(', "").substringBefore(')')
            val part = inside.split(';').map(String::trim).lastOrNull().orEmpty()
            return part.substringBefore(" Build").ifBlank { System.getProperty("os.name").orEmpty() }
        }
    }
}

/** Lets any screen ask "is this feature open?" and send the user to the Pro screen when not. */
class ProGate(
    val status: ProStatus,
    val openPro: () -> Unit
) {
    /** Plans, prices and badges are only shown once the owner turns subscriptions on. */
    val showPlans: Boolean get() = status.subscriptionOn

    val isPro: Boolean get() = status.isPro

    fun locked(feature: ProFeature): Boolean = status.locked(feature)

    /** Runs [action] when [feature] is open for this user; otherwise opens the Pro screen. */
    inline fun guard(feature: ProFeature, action: () -> Unit) {
        if (locked(feature)) openPro() else action()
    }
}

val LocalProGate = staticCompositionLocalOf { ProGate(ProStatus(), openPro = {}) }
