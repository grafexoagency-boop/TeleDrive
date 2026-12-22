package com.drdisagree.teledrive.presentation.pro

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.drdisagree.teledrive.presentation.onboarding.BrandConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.add
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.time.Instant

/**
 * Plan prices only (BDT + USD amounts for the view-only Packages page).
 * Buying happens on the website, so no payment method, number or pay id
 * is read, cached or shown in the app.
 */
data class PayConfig(
    val prices: Map<String, Long>,
    val usdPrices: Map<String, Double> = emptyMap()
) {
    companion object {
        /** Shown instantly before/without network; replaced by the panel config on refresh. */
        val DEFAULT = PayConfig(
            prices = mapOf("month" to 79L, "half" to 369L, "year" to 599L),
            usdPrices = mapOf("month" to 1.0, "half" to 4.0, "year" to 6.0)
        )
    }
}

/**
 * A panel price outside the sane range is a mistake, not a price:
 * fall back per plan to the default instead of showing ৳0 or ৳999999.
 */
private fun sanePrices(raw: Map<String, Long>): Map<String, Long> =
    PayConfig.DEFAULT.prices.mapValues { (id, fallback) ->
        raw[id]?.takeIf { it in 1..100_000 } ?: fallback
    }

private fun saneUsd(raw: Map<String, Double>): Map<String, Double> =
    PayConfig.DEFAULT.usdPrices.mapValues { (id, fallback) ->
        raw[id]?.takeIf { it.isFinite() && it > 0 && it <= 10_000 } ?: fallback
    }

/** [expiresAt] is null for a lifetime plan. */
data class Subscription(
    val plan: String,
    val startedAt: Long?,
    val expiresAt: Long?
) {
    val isActive: Boolean
        get() = expiresAt == null || expiresAt > ProClock.now()
}

/** Owner-controlled switches from Firestore config/app. Defaults mean "everything free". */
data class RemoteAppConfig(
    val subscriptionEnabled: Boolean = false,
    val subscriptionStartedAt: Long? = null,
    val proFeatures: Set<String> = ProFeature.BALANCED_KEYS,
    val freeMaxFileMb: Int = 500,
    val freeTrashDays: Int = 7,
    val trialDays: Int = 7,
    val notice: String = "",
    val maintenance: Boolean = false,
    val maintenanceMsg: String = "",
    val forceUpdate: Boolean = false,
    /** Refer & Earn switches from the panel (config/app referral* fields). */
    val referralEnabled: Boolean = false,
    /** Extra Pro days for the friend who enters a code, stacked after the
     *  free trial (trial 7 + 7 = 14 days). Panel: referralFriendDays. */
    val referralFriendDays: Int = 7,
    val referralFriendsNeeded: Int = 3,
    val referralRewardDays: Int = 30,
    /** Referral discounts (panel): entering a code saves [referralCodeDiscountPct]%
     *  off a later package; claiming a reward saves [referralRewardDiscountPct]%.
     *  [referralDiscountEnabled] off hides/stops using them; saved ones are kept. */
    val referralDiscountEnabled: Boolean = true,
    val referralCodeDiscountPct: Int = 10,
    val referralRewardDiscountPct: Int = 50,
    /** Phone-to-phone transfer is free for everyone; the panel can switch it off entirely. */
    val phoneTransferEnabled: Boolean = true,
    /** Tutorial videos: panel switch hides the whole section when off. */
    val tutorialEnabled: Boolean = true,
    val tutorialBnUrl: String = "",
    val tutorialEnUrl: String = "",
    /** Panel-uploaded thumbnails (small JPEG data URLs); preferred over YouTube's. */
    val tutorialBnThumb: String = "",
    val tutorialEnThumb: String = "",
    /** "Visit our website" target chosen in the panel: "home" or "buy"
     *  (mutually exclusive). While subscription is off the app always
     *  opens the homepage; the buy page only when subscription is on. */
    val websiteLinkTarget: String = "buy",
    /** Panel tutorial list (config/app.tutorials); legacy bn/en fields above stay as fallback. */
    val tutorials: List<TutorialItem> = emptyList(),
    /** Help & contact (panel-editable, guarded in [ProBackend.appConfig]). */
    val helpWhatsapp: String = "",
    val helpEmail: String = "",
    val helpFacebook: String = "",
    val helpWebsite: String = "",
    val helpAbout: String = "",
    val helpFaq: List<HelpFaqItem> = emptyList(),
    /** Tutorial language tabs (panel): each language can be switched off. */
    val tutorialLangEn: Boolean = true,
    val tutorialLangBn: Boolean = true,
    val tutorialLangHi: Boolean = true,
    /** App languages beyond English (panel); off = English only, no Language option. */
    val appLangBn: Boolean = false,
    val appLangHi: Boolean = false,
    /** Help & About company links (panel). */
    val grafexoAgencyWebsite: String = "",
    val grafexoAgencyFacebook: String = "",
    val grafexoGlobalWebsite: String = "",
    val grafexoGlobalFacebook: String = ""
)

/** One panel tutorial video. [lang] is "bn" or "en". */
data class TutorialItem(
    val id: String,
    val lang: String,
    val title: String,
    val url: String,
    val thumb: String = "",
    val duration: String = "",
    val order: Int = 0,
    val enabled: Boolean = true
)

data class HelpFaqItem(val question: String, val answer: String)

/** One referrals/{refereeId} document: who brought whom. */
data class ReferralRow(
    val referrerId: String,
    val referrerName: String,
    val refereeId: String,
    val refereeName: String,
    val code: String,
    val createdAt: Long?
)

/** One claimed referral reward cycle (referralClaims/{referrerId}_{cycle}). */
data class ReferralClaim(
    val cycle: Int,
    val days: Int,
    val claimedAt: Long?
)

/** Saved referral discounts (discounts/{telegramId}); see [ProBackend.syncDiscounts]. */
data class DiscountState(
    val queue: List<Int> = emptyList(),
    val grantedCode: Boolean = false,
    val grantedRewardCycles: Int = 0,
    /** Percent granted for the code / each reward cycle, at grant time,
     *  so panel percent changes never rewrite saved discounts. The panel
     *  checks a payment's percent against these marks before approving. */
    val grantedCodePct: Int = 0,
    val rewardGrantPcts: List<Int> = emptyList()
)

data class PaymentRow(
    val trxId: String,
    val plan: String,
    val amount: Long,
    val status: String,
    val createdAt: Long?
)

/**
 * Talks to the admin's Firebase project over plain HTTPS, so the app needs no Google services
 * plugin. It signs in anonymously and only ever touches the documents the Firestore rules allow.
 */
internal class ProBackend(private val dataStore: DataStore<Preferences>) {

    private val json = Json { ignoreUnknownKeys = true }
    private val lock = Mutex()
    private var idToken: String? = null
    private var tokenValidUntil = 0L
    private var uid: String = ""

    /** Server time from the last response's Date header; 0 if none seen. */
    @Volatile
    var lastServerTimeMs: Long = 0L
        private set

    private val projectPath get() = "projects/${BrandConfig.firebaseProjectId}/databases/(default)/documents"
    private val docsUrl get() = "https://firestore.googleapis.com/v1/$projectPath"

    /**
     * Last panel config saved on this phone, or [PayConfig.DEFAULT] on first
     * run — the Pro screen renders plans/prices from this instantly while
     * [config] refreshes in the background.
     */
    suspend fun cachedConfig(): PayConfig {
        val raw = runCatching { dataStore.data.first()[PAY_CONFIG_CACHE] }.getOrNull()
            ?: return PayConfig.DEFAULT
        return runCatching {
            val obj = json.parseToJsonElement(raw) as JsonObject
            fun prices(name: String): Map<String, Long> =
                (obj[name] as? JsonObject)?.entries?.mapNotNull { (k, v) ->
                    (v as? JsonPrimitive)?.contentOrNull?.toLongOrNull()?.let { k to it }
                }?.toMap().orEmpty()
            fun usd(name: String): Map<String, Double> =
                (obj[name] as? JsonObject)?.entries?.mapNotNull { (k, v) ->
                    (v as? JsonPrimitive)?.contentOrNull?.toDoubleOrNull()?.let { k to it }
                }?.toMap().orEmpty()
            // Older caches may still carry payment fields; they are
            // ignored here and dropped on the next refresh write below.
            PayConfig(
                prices = sanePrices(prices("prices")),
                usdPrices = saneUsd(usd("usdPrices"))
            )
        }.getOrDefault(PayConfig.DEFAULT)
    }

    suspend fun config(): PayConfig? {
        val doc = get("config/pay") ?: return null
        val prices = doc.fieldsOf("prices")
        val config = PayConfig(
            prices = sanePrices(
                listOf("month", "half", "year").mapNotNull { id ->
                    prices?.number(id)?.let { id to it }
                }.toMap()
            ),
            usdPrices = saneUsd(
                listOf("month" to "usdMonth", "half" to "usdHalf", "year" to "usdYear")
                    .mapNotNull { (id, field) ->
                        doc.decimal(field)?.takeIf { it > 0 }?.let { id to it }
                    }
                    .toMap()
            )
        )
        runCatching {
            val encoded = buildJsonObject {
                putJsonObject("prices") { config.prices.forEach { (k, v) -> put(k, v) } }
                putJsonObject("usdPrices") { config.usdPrices.forEach { (k, v) -> put(k, v) } }
            }.toString()
            dataStore.edit { it[PAY_CONFIG_CACHE] = encoded }
        }
        return config
    }

    /** Null when the document can't be read; [RemoteAppConfig] defaults when it doesn't exist. */
    suspend fun appConfig(): RemoteAppConfig {
        val doc = get("config/app") ?: return RemoteAppConfig()
        val featureFields = doc.fieldsOf("proFeatures")?.get("fields") as? JsonObject
        val features = featureFields?.let { fields ->
            val on = fields.entries
                .filter { (key, value) ->
                    key in ProFeature.ALL_KEYS &&
                        ((value as? JsonObject)?.get("booleanValue") as? JsonPrimitive)?.contentOrNull == "true"
                }
                .map { it.key }
                .toMutableSet()
            // Scanner, Fast upload + Offline are free for everyone and
            // Themes is retired: never sold, even if the panel ticks them.
            // A basic share link stays free; share_links sells only
            // password + expiry, which the worker now enforces.
            on.remove(ProFeature.SCANNER.key)
            on.remove(ProFeature.FAST_UPLOAD.key)
            on.remove(ProFeature.OFFLINE_FILES.key)
            on.remove(ProFeature.THEMES.key)
            // New keys absent from an older panel config default to Pro (panel can turn off).
            listOf(
                ProFeature.ENCRYPT_ALL, ProFeature.PARALLEL_TRANSFERS,
                ProFeature.SHARE_LINKS
            ).forEach { f ->
                if (f.key !in fields.keys && f.key in ProFeature.BALANCED_KEYS) on.add(f.key)
            }
            on.toSet()
        }
        return RemoteAppConfig(
            subscriptionEnabled = doc.bool("subscriptionEnabled") ?: false,
            subscriptionStartedAt = doc.millis("subscriptionStartedAt"),
            proFeatures = features ?: ProFeature.BALANCED_KEYS,
            freeMaxFileMb = (doc.number("freeMaxFileMb") ?: 500L).toInt().coerceIn(1, 4000),
            freeTrashDays = (doc.number("freeTrashDays") ?: 7L).toInt().coerceIn(1, 30),
            trialDays = (doc.number("trialDays") ?: 7L).toInt().coerceIn(0, 365),
            notice = doc.string("notice").orEmpty().trim(),
            maintenance = doc.bool("maintenance") ?: false,
            maintenanceMsg = doc.string("maintenanceMsg").orEmpty().trim(),
            forceUpdate = doc.bool("forceUpdate") ?: false,
            referralEnabled = doc.bool("referralEnabled") ?: false,
            referralFriendDays = (doc.number("referralFriendDays") ?: 7L).toInt().coerceIn(0, 365),
            referralFriendsNeeded = (doc.number("referralFriendsNeeded") ?: 3L).toInt().coerceIn(1, 100),
            referralRewardDays = (doc.number("referralRewardDays") ?: 30L).toInt().coerceIn(0, 365),
            referralDiscountEnabled = doc.bool("referralDiscountEnabled") ?: true,
            referralCodeDiscountPct = (doc.number("referralCodeDiscountPct") ?: 10L).toInt().coerceIn(0, 90),
            referralRewardDiscountPct = (doc.number("referralRewardDiscountPct") ?: 50L).toInt().coerceIn(0, 90),
            phoneTransferEnabled = doc.bool("phoneTransferEnabled") ?: true,
            tutorialEnabled = doc.bool("tutorialEnabled") ?: true,
            tutorialBnUrl = doc.string("tutorialBnUrl").orEmpty().trim(),
            tutorialEnUrl = doc.string("tutorialEnUrl").orEmpty().trim(),
            tutorialBnThumb = doc.string("tutorialBnThumb").orEmpty().trim(),
            tutorialEnThumb = doc.string("tutorialEnThumb").orEmpty().trim(),
            websiteLinkTarget = doc.string("websiteLinkTarget")?.takeIf { it == "home" || it == "buy" } ?: "buy",
            tutorials = doc.tutorials(),
            helpWhatsapp = safeHelpLink(doc.string("helpWhatsapp")),
            helpEmail = doc.string("helpEmail").orEmpty().trim().take(120)
                .takeIf { it.matches(Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")) }.orEmpty(),
            helpFacebook = safeHelpLink(doc.string("helpFacebook")),
            helpWebsite = safeHelpLink(doc.string("helpWebsite")),
            helpAbout = cleanHelpText(doc.string("helpAbout"), 300),
            helpFaq = doc.helpFaq(),
            tutorialLangEn = doc.bool("tutorialLangEn") ?: true,
            tutorialLangBn = doc.bool("tutorialLangBn") ?: true,
            tutorialLangHi = doc.bool("tutorialLangHi") ?: true,
            appLangBn = doc.bool("appLangBn") ?: false,
            appLangHi = doc.bool("appLangHi") ?: false,
            grafexoAgencyWebsite = safeHelpLink(doc.string("grafexoAgencyWebsite")),
            grafexoAgencyFacebook = safeHelpLink(doc.string("grafexoAgencyFacebook")),
            grafexoGlobalWebsite = safeHelpLink(doc.string("grafexoGlobalWebsite")),
            grafexoGlobalFacebook = safeHelpLink(doc.string("grafexoGlobalFacebook"))
        )
    }

    /** True when the owner put this phone on the "free forever" list. */
    suspend fun isFreeForever(phoneDigits: String): Boolean {
        if (phoneDigits.isBlank()) return false
        return get("freeForever/$phoneDigits") != null
    }

    /**
     * Records one app open for the owner's dashboard: the user's own document (name, phone,
     * first/last seen, open count) and the day's counter. Returns when this user was first seen.
     */
    /**
     * Records an app open and returns the server-side trial start for this
     * Telegram account (users/{id}.trialStartedAt). It is written once, on
     * first connect, and never reset: reinstalling or signing in again finds
     * the same value, so the free trial can never restart. Existing records
     * without the field are backfilled from their earliest firstSeen.
     */
    suspend fun reportOpen(
        telegramId: Long,
        name: String,
        phoneDigits: String,
        appBuild: String,
        device: String
    ): Long? = reportOpenInternal(telegramId, name, phoneDigits, appBuild, device, includeTrial = true)

    private suspend fun reportOpenInternal(
        telegramId: Long,
        name: String,
        phoneDigits: String,
        appBuild: String,
        device: String,
        includeTrial: Boolean
    ): Long? {
        val token = token()
        // After a reinstall the phone has a new anonymous sign-in, and the rules hide the old
        // record from it (403). The record exists then, so it is updated, not created.
        val (getCode, getText) = request("GET", "$docsUrl/users/$telegramId", null, token)
        val denied = getCode == 403
        check(getCode in 200..299 || getCode == 404 || denied) { "HTTP $getCode" }
        val existing = if (getCode in 200..299) json.parseToJsonElement(getText) as? JsonObject else null
        val day = java.time.LocalDate.now(java.time.ZoneId.of("Asia/Dhaka")).toString()
        val isNew = existing == null && !denied
        // Backfill for records created before trialStartedAt existed: the
        // earliest known firstSeen becomes the trial start, once.
        val backfillTrial = if (includeTrial && existing != null &&
            existing.millis("trialStartedAt") == null
        ) existing.millis("firstSeen") else null
        val body = buildJsonObject {
            putJsonArray("writes") {
                addJsonObject {
                    putJsonObject("update") {
                        put("name", "$projectPath/users/$telegramId")
                        putJsonObject("fields") {
                            text("uid", uid)
                            text("tg", telegramId.toString())
                            text("name", name.take(80))
                            text("phone", phoneDigits.take(20))
                            text("appBuild", appBuild.take(20))
                            text("device", device.take(60))
                            if (backfillTrial != null) {
                                putJsonObject("trialStartedAt") {
                                    put("timestampValue", Instant.ofEpochMilli(backfillTrial).toString())
                                }
                            }
                        }
                    }
                    if (!isNew) {
                        putJsonObject("updateMask") {
                            putJsonArray("fieldPaths") {
                                val paths = mutableListOf("uid", "tg", "name", "phone", "appBuild", "device")
                                if (backfillTrial != null) paths.add("trialStartedAt")
                                paths.forEach { add(JsonPrimitive(it)) }
                            }
                        }
                    }
                    putJsonArray("updateTransforms") {
                        if (isNew) {
                            addJsonObject {
                                put("fieldPath", "firstSeen")
                                put("setToServerValue", "REQUEST_TIME")
                            }
                            if (includeTrial) {
                                addJsonObject {
                                    put("fieldPath", "trialStartedAt")
                                    put("setToServerValue", "REQUEST_TIME")
                                }
                            }
                        }
                        addJsonObject {
                            put("fieldPath", "lastSeen")
                            put("setToServerValue", "REQUEST_TIME")
                        }
                        addJsonObject {
                            put("fieldPath", "openCount")
                            putJsonObject("increment") { put("integerValue", "1") }
                        }
                    }
                    putJsonObject("currentDocument") { put("exists", !isNew) }
                }
                addJsonObject {
                    putJsonObject("update") {
                        put("name", "$projectPath/stats/$day")
                        putJsonObject("fields") {
                            putJsonObject("active") {
                                putJsonObject("mapValue") {
                                    putJsonObject("fields") {
                                        putJsonObject("u$telegramId") { put("booleanValue", true) }
                                    }
                                }
                            }
                        }
                    }
                    putJsonObject("updateMask") {
                        putJsonArray("fieldPaths") { add(JsonPrimitive("active.u$telegramId")) }
                    }
                    putJsonArray("updateTransforms") {
                        addJsonObject {
                            put("fieldPath", "opens")
                            putJsonObject("increment") { put("integerValue", "1") }
                        }
                        if (isNew) {
                            addJsonObject {
                                put("fieldPath", "newUsers")
                                putJsonObject("increment") { put("integerValue", "1") }
                            }
                        }
                    }
                }
            }
        }.toString()
        val (code, _) = request("POST", "$docsUrl:commit", body, token)
        if (code !in 200..299 && includeTrial) {
            // Older published rules do not know trialStartedAt yet: retry the
            // legacy write so usage/trial still work until rules are updated.
            return reportOpenInternal(telegramId, name, phoneDigits, appBuild, device, includeTrial = false)
        }
        check(code in 200..299) { "HTTP $code" }
        existing?.let { return it.millis("trialStartedAt") ?: it.millis("firstSeen") }
        if (denied) {
            // Reinstall: the write above moved the record to this sign-in, so
            // it can be read now and the original trial start comes back.
            val (reCode, reText) = request("GET", "$docsUrl/users/$telegramId", null, token)
            val doc = if (reCode in 200..299) json.parseToJsonElement(reText) as? JsonObject else null
            return doc?.millis("trialStartedAt") ?: doc?.millis("firstSeen")
        }
        return System.currentTimeMillis()
    }

    /** Server trial start for this account, or null if not recorded/reachable yet. */
    suspend fun trialStartedAt(telegramId: Long): Long? {
        val token = token()
        val (code, text) = request("GET", "$docsUrl/users/$telegramId", null, token)
        if (code !in 200..299) return null
        val doc = json.parseToJsonElement(text) as? JsonObject ?: return null
        return doc.millis("trialStartedAt") ?: doc.millis("firstSeen")
    }

    suspend fun subscription(telegramId: Long): Subscription? {
        val doc = get("subscriptions/$telegramId") ?: return null
        return Subscription(
            plan = doc.string("plan").orEmpty(),
            startedAt = doc.millis("startedAt"),
            expiresAt = doc.millis("expiresAt")
        )
    }

    suspend fun payments(): List<PaymentRow> {
        val token = token()
        val body = buildJsonObject {
            putJsonObject("structuredQuery") {
                putJsonArray("from") { addJsonObject { put("collectionId", "payments") } }
                putJsonObject("where") {
                    putJsonObject("fieldFilter") {
                        putJsonObject("field") { put("fieldPath", "uid") }
                        put("op", "EQUAL")
                        putJsonObject("value") { put("stringValue", uid) }
                    }
                }
            }
        }.toString()
        val (code, text) = request("POST", "$docsUrl:runQuery", body, token)
        check(code in 200..299) { "HTTP $code" }
        val rows = json.parseToJsonElement(text) as? JsonArray ?: return emptyList()
        return rows.mapNotNull { row ->
            val doc = (row as? JsonObject)?.get("document") as? JsonObject ?: return@mapNotNull null
            PaymentRow(
                trxId = (doc["name"] as? JsonPrimitive)?.contentOrNull.orEmpty().substringAfterLast('/'),
                plan = doc.string("plan").orEmpty(),
                amount = doc.number("amount") ?: 0L,
                status = doc.string("status").orEmpty(),
                createdAt = doc.millis("createdAt")
            )
        }.sortedByDescending { it.createdAt ?: 0L }
    }

    /** Friends who joined with my code (referrals where referrerId is me), oldest first. */
    suspend fun myReferrals(telegramId: Long): List<ReferralRow> =
        queryEquals("referrals", "referrerId", telegramId.toString()).mapNotNull { doc ->
            val referee = doc.string("refereeId") ?: return@mapNotNull null
            ReferralRow(
                referrerId = doc.string("referrerId").orEmpty(),
                referrerName = doc.string("referrerName").orEmpty(),
                refereeId = referee,
                refereeName = doc.string("refereeName").orEmpty(),
                code = doc.string("code").orEmpty(),
                createdAt = doc.millis("createdAt")
            )
        }.sortedBy { it.createdAt ?: 0L }

    /** The referral that brought me here, if I already used a friend's code. */
    suspend fun myReferral(telegramId: Long): ReferralRow? {
        val doc = get("referrals/$telegramId") ?: return null
        return ReferralRow(
            referrerId = doc.string("referrerId").orEmpty(),
            referrerName = doc.string("referrerName").orEmpty(),
            refereeId = doc.string("refereeId").orEmpty(),
            refereeName = doc.string("refereeName").orEmpty(),
            code = doc.string("code").orEmpty(),
            createdAt = doc.millis("createdAt")
        )
    }

    /**
     * Records that [refereeId] joined with [referrerId]'s code. The document id
     * is the referee, create-only in the rules, so a code can be used once per
     * account and never changed afterwards. Throws [DuplicateTrxException]
     * when a code was already applied to this account.
     */
    suspend fun createReferral(
        referrerId: Long,
        referrerName: String,
        refereeId: Long,
        refereeName: String,
        code: String
    ) {
        val token = token()
        val body = buildJsonObject {
            putJsonArray("writes") {
                addJsonObject {
                    putJsonObject("update") {
                        put("name", "$projectPath/referrals/$refereeId")
                        putJsonObject("fields") {
                            text("referrerId", referrerId.toString())
                            text("referrerName", referrerName.take(80))
                            text("refereeId", refereeId.toString())
                            text("refereeName", refereeName.take(80))
                            text("code", code.take(24))
                        }
                    }
                    putJsonArray("updateTransforms") {
                        addJsonObject {
                            put("fieldPath", "createdAt")
                            put("setToServerValue", "REQUEST_TIME")
                        }
                    }
                    putJsonObject("currentDocument") { put("exists", false) }
                }
            }
        }.toString()
        val (codeHttp, text) = request("POST", "$docsUrl:commit", body, token)
        if (codeHttp == 409 || codeHttp == 403 || text.contains("ALREADY_EXISTS") ||
            text.contains("FAILED_PRECONDITION")
        ) throw DuplicateTrxException()
        check(codeHttp in 200..299) { "HTTP $codeHttp" }
    }

    /** Reward cycles I already claimed, oldest first. */
    suspend fun referralClaims(telegramId: Long): List<ReferralClaim> =
        queryEquals("referralClaims", "referrerId", telegramId.toString()).mapNotNull { doc ->
            val cycle = doc.number("cycle")?.toInt() ?: return@mapNotNull null
            ReferralClaim(
                cycle = cycle,
                days = (doc.number("days") ?: 0L).toInt(),
                claimedAt = doc.millis("claimedAt")
            )
        }.sortedBy { it.cycle }

    /**
     * Claims one reward cycle. The document id is "{me}_{cycle}" and the rules
     * make it create-only, so the same cycle can never be claimed twice, even
     * from another phone. Throws [DuplicateTrxException] if already claimed.
     */
    suspend fun claimReferralReward(telegramId: Long, cycle: Int, days: Int) {
        val token = token()
        val body = buildJsonObject {
            putJsonArray("writes") {
                addJsonObject {
                    putJsonObject("update") {
                        put("name", "$projectPath/referralClaims/${telegramId}_$cycle")
                        putJsonObject("fields") {
                            text("referrerId", telegramId.toString())
                            putJsonObject("cycle") { put("integerValue", cycle.toString()) }
                            putJsonObject("days") { put("integerValue", days.toString()) }
                        }
                    }
                    putJsonArray("updateTransforms") {
                        addJsonObject {
                            put("fieldPath", "claimedAt")
                            put("setToServerValue", "REQUEST_TIME")
                        }
                    }
                    putJsonObject("currentDocument") { put("exists", false) }
                }
            }
        }.toString()
        val (codeHttp, text) = request("POST", "$docsUrl:commit", body, token)
        if (codeHttp == 409 || codeHttp == 403 || text.contains("ALREADY_EXISTS") ||
            text.contains("FAILED_PRECONDITION")
        ) throw DuplicateTrxException()
        check(codeHttp in 200..299) { "HTTP $codeHttp" }
    }

    /**
     * Saved referral discounts for one account (discounts/{telegramId}).
     * [queue] holds percent values, biggest first: the head is used on the
     * next approved package purchase, the rest stay saved for later ones
     * (code 10% + reward 50% -> first purchase 50% off, next 10% off;
     * buying before referring uses the 10% and the later 50% is next).
     * Only the admin panel consumes from the queue, inside the approval
     * transaction, after checking the referral/claim records — the app
     * and website only grant/display, they never spend a discount.
     * The document carries no name/phone, only the queue and grant marks.
     */
    suspend fun discountState(telegramId: Long): DiscountState {
        val doc = get("discounts/$telegramId") ?: return DiscountState()
        return parseDiscountState(doc)
    }

    private fun parseDiscountState(doc: JsonObject): DiscountState {
        val values = (doc.field("queue")?.get("arrayValue") as? JsonObject)
            ?.get("values") as? JsonArray
        val queue = values?.mapNotNull { entry ->
            ((entry as? JsonObject)?.get("integerValue") as? JsonPrimitive)
                ?.contentOrNull?.toIntOrNull()
        }?.filter { it in 1..90 }?.sortedDescending()?.take(50).orEmpty()
        val rewardPcts = ((doc.field("rewardGrantPcts")?.get("arrayValue") as? JsonObject)
            ?.get("values") as? JsonArray)?.mapNotNull { entry ->
            ((entry as? JsonObject)?.get("integerValue") as? JsonPrimitive)
                ?.contentOrNull?.toIntOrNull()
        }?.filter { it in 0..90 }?.take(10000).orEmpty()
        return DiscountState(
            queue = queue,
            grantedCode = doc.bool("grantedCode") ?: false,
            grantedRewardCycles = (doc.number("grantedRewardCycles") ?: 0L).toInt().coerceAtLeast(0),
            grantedCodePct = (doc.number("grantedCodePct") ?: 0L).toInt().coerceIn(0, 90),
            rewardGrantPcts = rewardPcts
        )
    }

    /**
     * Grants any referral discount this account has earned but not yet
     * stored (code applied once -> code percent; each claimed reward cycle
     * -> reward percent), then returns the saved queue. Idempotent: the
     * grant marks make re-runs and reinstalls grant nothing twice, and
     * accounts that redeemed/claimed before discounts existed are healed
     * on their next refresh. The write is preconditioned on the document
     * version just read, so a panel approval consuming a discount at the
     * same moment can never be overwritten/resurrected — on conflict the
     * fresh document is re-read once. Throws on network/rules failure;
     * callers treat that as "queue unknown" and keep the cached one.
     * The update mask below never touches consumed/testGrantPcts/
     * testGrants, so panel-spent entries and owner test grants stored
     * in the same document survive every app backfill.
     */
    suspend fun syncDiscounts(
        telegramId: Long,
        codeApplied: Boolean,
        claimedCycles: Int,
        config: RemoteAppConfig
    ): DiscountState {
        val token = token()
        repeat(2) { attempt ->
            val (getCode, getText) = request("GET", "$docsUrl/discounts/$telegramId", null, token)
            check(getCode in 200..299 || getCode == 404) { "HTTP $getCode" }
            val existing = if (getCode in 200..299) {
                json.parseToJsonElement(getText) as? JsonObject
            } else null
            val state = existing?.let { parseDiscountState(it) } ?: DiscountState()
            val grants = mutableListOf<Int>()
            var grantedCode = state.grantedCode
            var grantedCycles = state.grantedRewardCycles
            var grantedCodePct = state.grantedCodePct
            val rewardGrantPcts = state.rewardGrantPcts.toMutableList()
            // Pre-existing code entrants (referrals/{me} from before the
            // discount feature) are backfilled here on app open/refresh.
            // A 0% panel percent must never burn the grant: leave the
            // mark untouched so raising the percent later still
            // backfills, and heal a mark already burned at 0% by an
            // older build (grantedCode true, grantedCodePct 0, nothing
            // was ever queued for it). A recorded percent is never
            // re-granted, even after it was spent on a package.
            if (codeApplied && grantedCodePct == 0 &&
                config.referralCodeDiscountPct > 0
            ) {
                grants += config.referralCodeDiscountPct
                grantedCode = true
                grantedCodePct = config.referralCodeDiscountPct
            } else if (codeApplied && !grantedCode && grantedCodePct > 0) {
                grantedCode = true
            }
            // Reward cycles the same way: referrals from before this
            // build count toward the claim (referralState counts every
            // referrals doc, no date cut-off), claiming stacks the Pro
            // days, and each claimed cycle saves the reward percent
            // here. Zero-percent cycle marks are healed instead of
            // staying burned; ungranted cycles wait while the percent
            // is 0, so nobody loses earned progress.
            for (cycle in 1..claimedCycles) {
                val mark = rewardGrantPcts.getOrNull(cycle - 1)
                when {
                    mark != null && mark > 0 -> Unit
                    mark == 0 -> if (config.referralRewardDiscountPct > 0) {
                        grants += config.referralRewardDiscountPct
                        rewardGrantPcts[cycle - 1] = config.referralRewardDiscountPct
                        if (grantedCycles < cycle) grantedCycles = cycle
                    }
                    cycle > grantedCycles -> if (config.referralRewardDiscountPct > 0) {
                        grants += config.referralRewardDiscountPct
                        rewardGrantPcts += config.referralRewardDiscountPct
                        grantedCycles = cycle
                    }
                    else -> Unit // granted before per-cycle marks; panel falls back
                }
            }
            if (grants.isEmpty() && grantedCode == state.grantedCode &&
                grantedCycles == state.grantedRewardCycles &&
                grantedCodePct == state.grantedCodePct &&
                rewardGrantPcts == state.rewardGrantPcts
            ) return state
            val queue = (state.queue + grants).sortedDescending().take(50)
            val updateTime = (existing?.get("updateTime") as? JsonPrimitive)?.contentOrNull
            val body = buildJsonObject {
                putJsonArray("writes") {
                    addJsonObject {
                        putJsonObject("update") {
                            put("name", "$projectPath/discounts/$telegramId")
                            putJsonObject("fields") {
                                text("telegramId", telegramId.toString())
                                putJsonObject("queue") {
                                    putJsonObject("arrayValue") {
                                        putJsonArray("values") {
                                            queue.forEach { pct ->
                                                addJsonObject {
                                                    put("integerValue", pct.toString())
                                                }
                                            }
                                        }
                                    }
                                }
                                putJsonObject("grantedCode") { put("booleanValue", grantedCode) }
                                putJsonObject("grantedRewardCycles") {
                                    put("integerValue", grantedCycles.toString())
                                }
                                putJsonObject("grantedCodePct") {
                                    put("integerValue", grantedCodePct.toString())
                                }
                                putJsonObject("rewardGrantPcts") {
                                    putJsonObject("arrayValue") {
                                        putJsonArray("values") {
                                            rewardGrantPcts.forEach { pct ->
                                                addJsonObject {
                                                    put("integerValue", pct.toString())
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        putJsonObject("updateMask") {
                            putJsonArray("fieldPaths") {
                                listOf(
                                    "telegramId", "queue", "grantedCode",
                                    "grantedRewardCycles", "grantedCodePct", "rewardGrantPcts"
                                )
                                    .forEach { add(JsonPrimitive(it)) }
                            }
                        }
                        putJsonArray("updateTransforms") {
                            addJsonObject {
                                put("fieldPath", "updatedAt")
                                put("setToServerValue", "REQUEST_TIME")
                            }
                        }
                        putJsonObject("currentDocument") {
                            if (existing == null) put("exists", false)
                            else if (updateTime != null) put("updateTime", updateTime)
                            else put("exists", true)
                        }
                    }
                }
            }.toString()
            val (codeHttp, text) = request("POST", "$docsUrl:commit", body, token)
            if (codeHttp in 200..299) {
                return DiscountState(queue, grantedCode, grantedCycles, grantedCodePct, rewardGrantPcts)
            }
            val conflict = codeHttp == 409 || text.contains("FAILED_PRECONDITION") ||
                text.contains("ALREADY_EXISTS")
            if (!conflict || attempt == 1) check(false) { "HTTP $codeHttp" }
            // Conflict: someone (panel approval / another phone) changed the
            // document between read and write — loop re-reads and retries.
        }
        error("discount sync conflict")
    }

    enum class ShareCreate { CREATED, COLLISION, UNAVAILABLE }

    /**
     * Registers one short share code (shareLinks/<code>) pointing at the
     * public Telegram copy. Create-only: an existing code is never
     * overwritten, the caller retries with a fresh code on COLLISION.
     * UNAVAILABLE (no Firebase config, rules not published yet, network)
     * makes the caller fall back to the old long branded link, so sharing
     * never breaks because of the shortener.
     */
    suspend fun createShareLink(
        code: String,
        channel: String,
        messageId: Long,
        name: String,
        type: String,
        size: Long,
        previewOnly: Boolean,
        // Direct byte source for audio/PDF/generic files (Telegram's
        // embed publishes no file URL for them): the share page streams
        // the song / PDF / download from here. Null for photo/video.
        fileUrl: String? = null,
        // Password/expiry (Pro): PBKDF2 hash + salt only, never the
        // password; expiresAt is epoch millis. The website worker
        // enforces both on every route.
        passwordHash: String? = null,
        passwordSalt: String? = null,
        expiresAt: Long? = null
    ): ShareCreate {
        if (!BrandConfig.hasFirebase) return ShareCreate.UNAVAILABLE
        return try {
            val token = token()
            val body = buildJsonObject {
                putJsonArray("writes") {
                    addJsonObject {
                        putJsonObject("update") {
                            put("name", "$projectPath/shareLinks/$code")
                            putJsonObject("fields") {
                                text("uid", uid)
                                text("channel", channel)
                                putJsonObject("messageId") {
                                    put("integerValue", messageId.toString())
                                }
                                text("name", name.take(300))
                                text("type", type)
                                putJsonObject("size") {
                                    put("integerValue", size.coerceAtLeast(0).toString())
                                }
                                putJsonObject("previewOnly") {
                                    put("booleanValue", previewOnly)
                                }
                                // Preview-only: never register a direct
                                // fileUrl a visitor could download from.
                                // The byte source is previewFileUrl, which
                                // the website worker streams inline only
                                // (and the byte store refuses direct reads).
                                if (fileUrl != null) text(
                                    if (previewOnly) "previewFileUrl" else "fileUrl",
                                    fileUrl
                                )
                                if (passwordHash != null && passwordSalt != null) {
                                    text("passwordHash", passwordHash)
                                    text("passwordSalt", passwordSalt)
                                }
                                if (expiresAt != null) {
                                    putJsonObject("expiresAt") {
                                        put("integerValue", expiresAt.toString())
                                    }
                                }
                            }
                        }
                        putJsonArray("updateTransforms") {
                            addJsonObject {
                                put("fieldPath", "createdAt")
                                put("setToServerValue", "REQUEST_TIME")
                            }
                        }
                        putJsonObject("currentDocument") { put("exists", false) }
                    }
                }
            }.toString()
            val (codeHttp, text) = request("POST", "$docsUrl:commit", body, token)
            when {
                codeHttp in 200..299 -> ShareCreate.CREATED
                text.contains("ALREADY_EXISTS") ||
                    text.contains("FAILED_PRECONDITION") -> ShareCreate.COLLISION
                else -> ShareCreate.UNAVAILABLE
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            ShareCreate.UNAVAILABLE
        }
    }

    /** Best-effort: revoking already deletes the Telegram copy, which is
     *  what actually kills the link; removing the code doc is cleanup. */
    suspend fun deleteShareLink(code: String) {
        if (!BrandConfig.hasFirebase) return
        runCatching {
            val token = token()
            request("DELETE", "$docsUrl/shareLinks/$code", null, token)
        }
    }

    /**
     * Uploads one copy of an audio/PDF/generic file's bytes to the
     * gochao-push Worker's KV store and returns its direct fileUrl, or
     * null when unavailable (no Firebase, over 2 GB, network, Worker
     * storage not configured). Telegram's public embed has no file URL
     * for these types, so without this the share page cannot play a
     * song, show a PDF or offer a download. The Worker requires the
     * same anonymous Firebase ID token and records the uid, so only
     * this install can delete the copy again (see [deleteShareFile]).
     */
    suspend fun uploadShareFile(
        path: String,
        name: String,
        mimeType: String,
        previewOnly: Boolean = false,
        onProgress: ((Int) -> Unit)? = null
    ): String? {
        if (!BrandConfig.hasFirebase) return null
        val file = java.io.File(path)
        val length = file.length()
        // Worker caps: single POST <=20 MiB (SHARE_FILE_MAX_BYTES, a KV
        // value caps at 25 MiB); bigger files go chunked (8 MiB parts)
        // up to 2 GB (4000 x 512 KiB, the Telegram single-message
        // limit). ShareLinks.DIRECT_FILE_LIMIT mirrors this cap.
        val totalMax = 4000L * 512 * 1024
        if (!file.isFile || length <= 0 || length > totalMax) return null
        return try {
            val auth = token()
            withContext(Dispatchers.IO) {
                if (length <= SHARE_FILE_MAX_BYTES) {
                    uploadShareFileSingle(file, length, name, mimeType, previewOnly, auth, onProgress)
                } else {
                    uploadShareFileChunked(file, length, name, mimeType, previewOnly, auth, onProgress)
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            null
        }
    }

    private fun uploadShareFileSingle(
        file: java.io.File, length: Long, name: String, mimeType: String,
        previewOnly: Boolean, auth: String, onProgress: ((Int) -> Unit)?
    ): String? {
        val connection = URL(SHARE_FILE_ENDPOINT).openConnection() as HttpURLConnection
        try {
            connection.requestMethod = "POST"
            connection.connectTimeout = TIMEOUT_MS
            connection.readTimeout = 120_000
            connection.doOutput = true
            connection.setFixedLengthStreamingMode(length)
            connection.setRequestProperty("Authorization", "Bearer $auth")
            connection.setRequestProperty(
                "Content-Type",
                mimeType.takeIf { it.contains('/') } ?: "application/octet-stream"
            )
            connection.setRequestProperty(
                "X-File-Name", URLEncoder.encode(name.take(300), "UTF-8")
            )
            // Byte store refuses direct reads of preview-only copies;
            // only the website worker (shared secret) may stream them.
            if (previewOnly) connection.setRequestProperty("X-Preview-Only", "1")
            file.inputStream().use { input ->
                connection.outputStream.use { output ->
                    val buffer = ByteArray(64 * 1024)
                    var sent = 0L
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                        sent += read
                        onProgress?.invoke(
                            (sent * 100 / length).toInt().coerceIn(0, 100)
                        )
                    }
                }
            }
            val codeHttp = connection.responseCode
            val stream = if (codeHttp in 200..299) connection.inputStream
                else connection.errorStream
            val text = stream?.bufferedReader()?.use { it.readText() } ?: ""
            if (codeHttp !in 200..299) return null
            val url = (json.parseToJsonElement(text) as? JsonObject)?.pick("fileUrl")
            return url?.takeIf { it.startsWith("$SHARE_FILE_ENDPOINT/") }
        } finally {
            connection.disconnect()
        }
    }

    /** One small request to the share-file Worker; returns (HTTP code, body). */
    private fun shareHttp(
        method: String, url: String, auth: String,
        body: ByteArray?, contentType: String?
    ): Pair<Int, String> {
        val connection = URL(url).openConnection() as HttpURLConnection
        try {
            connection.requestMethod = method
            connection.connectTimeout = TIMEOUT_MS
            connection.readTimeout = 120_000
            connection.setRequestProperty("Authorization", "Bearer $auth")
            if (contentType != null) connection.setRequestProperty("Content-Type", contentType)
            if (body != null) {
                connection.doOutput = true
                connection.setFixedLengthStreamingMode(body.size)
                connection.outputStream.use { it.write(body) }
            }
            val codeHttp = connection.responseCode
            val stream = if (codeHttp in 200..299) connection.inputStream
                else connection.errorStream
            val text = stream?.bufferedReader()?.use { it.readText() } ?: ""
            return codeHttp to text
        } finally {
            connection.disconnect()
        }
    }

    /**
     * Chunked upload for >20 MiB audio/PDF/app/ZIP shares (up to
     * 2 GB = 250 chunks): init -> PUT each 8 MiB chunk (two retries
     * per chunk) -> complete. Any failure deletes the partial copy,
     * so no half file stays live.
     */
    private fun uploadShareFileChunked(
        file: java.io.File, length: Long, name: String, mimeType: String,
        previewOnly: Boolean, auth: String, onProgress: ((Int) -> Unit)?
    ): String? {
        val initBody = buildJsonObject {
            put("name", name.take(300))
            put("mime", mimeType.takeIf { it.contains('/') } ?: "application/octet-stream")
            put("size", length)
            put("previewOnly", previewOnly)
        }.toString().toByteArray(Charsets.UTF_8)
        val (initCode, initText) = shareHttp(
            "POST", "$SHARE_FILE_ENDPOINT/init", auth, initBody, "application/json"
        )
        if (initCode !in 200..299) return null
        val init = json.parseToJsonElement(initText) as? JsonObject ?: return null
        val key = init.pick("key")?.takeIf { it.matches(Regex("[A-Za-z0-9_-]{16,64}")) }
            ?: return null
        val fileUrl = init.pick("fileUrl")
            ?.takeIf { it == "$SHARE_FILE_ENDPOINT/$key" } ?: return null
        val chunkSize = 8 * 1024 * 1024
        var success = false
        try {
            file.inputStream().use { input ->
                var sent = 0L
                var index = 0
                while (sent < length) {
                    val want = minOf(chunkSize.toLong(), length - sent).toInt()
                    val chunk = ByteArray(want)
                    var filled = 0
                    while (filled < want) {
                        val read = input.read(chunk, filled, want - filled)
                        if (read < 0) return null
                        filled += read
                    }
                    var ok = false
                    repeat(3) {
                        if (!ok) {
                            val (code, _) = shareHttp(
                                "PUT", "$SHARE_FILE_ENDPOINT/$key/chunk/$index",
                                auth, chunk, "application/octet-stream"
                            )
                            ok = code in 200..299
                        }
                    }
                    if (!ok) return null
                    sent += want
                    index++
                    onProgress?.invoke((sent * 100 / length).toInt().coerceIn(0, 100))
                }
            }
            val (doneCode, doneText) = shareHttp(
                "POST", "$SHARE_FILE_ENDPOINT/$key/complete", auth, ByteArray(0),
                "application/json"
            )
            if (doneCode !in 200..299) return null
            val done = json.parseToJsonElement(doneText) as? JsonObject ?: return null
            val url = done.pick("fileUrl")?.takeIf { it == fileUrl } ?: return null
            success = true
            return url
        } finally {
            if (!success) {
                runCatching { shareHttp("DELETE", fileUrl, auth, null, null) }
            }
        }
    }

    /** Best-effort removal of the uploaded byte copy on revoke. */
    suspend fun deleteShareFile(fileUrl: String) {
        if (!BrandConfig.hasFirebase) return
        if (!fileUrl.startsWith("$SHARE_FILE_ENDPOINT/")) return
        runCatching {
            val auth = token()
            request("DELETE", fileUrl, null, auth)
        }
    }

    private suspend fun queryEquals(
        collection: String,
        field: String,
        value: String
    ): List<JsonObject> {
        val token = token()
        val body = buildJsonObject {
            putJsonObject("structuredQuery") {
                putJsonArray("from") { addJsonObject { put("collectionId", collection) } }
                putJsonObject("where") {
                    putJsonObject("fieldFilter") {
                        putJsonObject("field") { put("fieldPath", field) }
                        put("op", "EQUAL")
                        putJsonObject("value") { put("stringValue", value) }
                    }
                }
            }
        }.toString()
        val (code, text) = request("POST", "$docsUrl:runQuery", body, token)
        check(code in 200..299) { "HTTP $code" }
        val rows = json.parseToJsonElement(text) as? JsonArray ?: return emptyList()
        return rows.mapNotNull { row ->
            (row as? JsonObject)?.get("document") as? JsonObject
        }
    }

    private suspend fun get(path: String): JsonObject? {
        val token = token()
        val (code, text) = request("GET", "$docsUrl/$path", null, token)
        if (code == 404) return null
        check(code in 200..299) { "HTTP $code" }
        return json.parseToJsonElement(text) as? JsonObject
    }

    private suspend fun token(): String {
        return lock.withLock {
            val cached = idToken
            if (cached != null && System.currentTimeMillis() < tokenValidUntil) {
                return@withLock cached
            }
            val key = BrandConfig.firebaseApiKey
            val saved = dataStore.data.first()[REFRESH_TOKEN]
            var reply: JsonObject? = null
            if (saved != null) {
                val form = "grant_type=refresh_token&refresh_token=" + URLEncoder.encode(saved, "UTF-8")
                val (code, text) = request(
                    "POST", "https://securetoken.googleapis.com/v1/token?key=$key",
                    form, null, "application/x-www-form-urlencoded"
                )
                if (code in 200..299) reply = json.parseToJsonElement(text) as? JsonObject
            }
            if (reply == null) {
                val (code, text) = request(
                    "POST", "https://identitytoolkit.googleapis.com/v1/accounts:signUp?key=$key",
                    """{"returnSecureToken":true}""", null
                )
                check(code in 200..299) { "HTTP $code" }
                reply = json.parseToJsonElement(text) as JsonObject
            }
            val fresh = reply.pick("id_token", "idToken") ?: error("No token")
            val refresh = reply.pick("refresh_token", "refreshToken")
            val seconds = reply.pick("expires_in", "expiresIn")?.toLongOrNull() ?: 3600L
            uid = reply.pick("user_id", "localId") ?: error("No user")
            if (refresh != null) dataStore.edit { it[REFRESH_TOKEN] = refresh }
            idToken = fresh
            tokenValidUntil = System.currentTimeMillis() + (seconds - 120).coerceAtLeast(60) * 1000
            fresh
        }
    }

    private suspend fun request(
        method: String,
        url: String,
        body: String?,
        token: String?,
        contentType: String = "application/json"
    ): Pair<Int, String> = withContext(Dispatchers.IO) {
        val connection = URL(url).openConnection() as HttpURLConnection
        try {
            connection.requestMethod = method
            connection.connectTimeout = TIMEOUT_MS
            connection.readTimeout = TIMEOUT_MS
            connection.setRequestProperty("Content-Type", contentType)
            if (token != null) connection.setRequestProperty("Authorization", "Bearer $token")
            if (body != null) {
                connection.doOutput = true
                connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            }
            val code = connection.responseCode
            connection.getHeaderFieldDate("Date", 0L)
                .takeIf { it > 0L }?.let { lastServerTimeMs = it }
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            code to (stream?.bufferedReader()?.use { it.readText() } ?: "")
        } finally {
            connection.disconnect()
        }
    }

    private fun JsonObjectBuilder.text(key: String, value: String) {
        putJsonObject(key) { put("stringValue", value) }
    }

    private fun JsonObject.pick(vararg names: String): String? =
        names.firstNotNullOfOrNull { (this[it] as? JsonPrimitive)?.contentOrNull }

    private fun JsonObject.field(name: String): JsonObject? =
        (this["fields"] as? JsonObject)?.get(name) as? JsonObject

    private fun JsonObject.fieldsOf(name: String): JsonObject? =
        (field(name)?.get("mapValue") as? JsonObject)

    private fun JsonObject.string(name: String): String? =
        (field(name)?.get("stringValue") as? JsonPrimitive)?.contentOrNull

    private fun JsonObject.bool(name: String): Boolean? =
        (field(name)?.get("booleanValue") as? JsonPrimitive)?.contentOrNull?.toBooleanStrictOrNull()

    private fun JsonObject.number(name: String): Long? {
        val value = field(name) ?: return null
        val integer = (value["integerValue"] as? JsonPrimitive)?.contentOrNull?.toLongOrNull()
        val decimal = (value["doubleValue"] as? JsonPrimitive)?.contentOrNull?.toDoubleOrNull()
        return integer ?: decimal?.toLong()
    }

    private fun JsonObject.decimal(name: String): Double? {
        val value = field(name) ?: return null
        return (value["doubleValue"] as? JsonPrimitive)?.contentOrNull?.toDoubleOrNull()
            ?: (value["integerValue"] as? JsonPrimitive)?.contentOrNull?.toDoubleOrNull()
    }

    private fun JsonObject.millis(name: String): Long? {
        val text = (field(name)?.get("timestampValue") as? JsonPrimitive)?.contentOrNull ?: return null
        return runCatching { Instant.parse(text).toEpochMilli() }.getOrNull()
    }

    // ---- Panel tutorials / help: strict guards (audit H6/M1) ----
    // Panel text must never smuggle a payment hint or an unsafe link scheme
    // into the app, whatever is typed in the panel.
    private fun hasPayWord(text: String): Boolean {
        val lower = text.lowercase()
        return PAY_WORDS.any { it in lower }
    }

    private fun cleanHelpText(raw: String?, max: Int): String {
        val text = raw.orEmpty().trim().take(max)
        return if (hasPayWord(text)) "" else text
    }

    private fun safeHelpLink(raw: String?): String {
        val v = raw.orEmpty().trim().take(300)
        if (v.isEmpty()) return ""
        val lower = v.lowercase()
        val okScheme = lower.startsWith("https://") || lower.startsWith("mailto:") ||
            lower.startsWith("tel:") || lower.startsWith("https://wa.me/")
        if (!okScheme) return ""
        if ("buy.html" in lower || "checkout" in lower || hasPayWord(v)) return ""
        return v
    }

    private fun JsonObject.arrayMaps(name: String): List<JsonObject> {
        val values = (field(name)?.get("arrayValue") as? JsonObject)
            ?.get("values") as? JsonArray ?: return emptyList()
        return values.mapNotNull { entry ->
            ((entry as? JsonObject)?.get("mapValue") as? JsonObject)
                ?.get("fields") as? JsonObject
        }
    }

    private fun JsonObject.mapString(name: String): String =
        ((this[name] as? JsonObject)?.get("stringValue") as? JsonPrimitive)
            ?.contentOrNull.orEmpty()

    private fun JsonObject.mapBool(name: String): Boolean? =
        ((this[name] as? JsonObject)?.get("booleanValue") as? JsonPrimitive)
            ?.contentOrNull?.toBooleanStrictOrNull()

    private fun JsonObject.mapLong(name: String): Long? {
        val v = this[name] as? JsonObject ?: return null
        return (v["integerValue"] as? JsonPrimitive)?.contentOrNull?.toLongOrNull()
            ?: (v["doubleValue"] as? JsonPrimitive)?.contentOrNull?.toDoubleOrNull()?.toLong()
    }

    private fun JsonObject.tutorials(): List<TutorialItem> =
        arrayMaps("tutorials").take(24).mapIndexedNotNull { index, f ->
            val url = f.mapString("url").trim().take(300)
            val title = f.mapString("title").trim().take(120)
            if (!url.lowercase().startsWith("https://") || hasPayWord(title)) {
                null
            } else {
                val thumb = f.mapString("thumb").take(300_000)
                TutorialItem(
                    id = f.mapString("id").take(40).ifBlank { "t$index" },
                    lang = f.mapString("lang").takeIf { it == "en" || it == "hi" } ?: "bn",
                    title = title,
                    url = url,
                    thumb = thumb.takeIf {
                        it.startsWith("data:image/") || it.lowercase().startsWith("https://")
                    }.orEmpty(),
                    duration = f.mapString("duration").trim().take(12),
                    order = (f.mapLong("order") ?: index.toLong()).toInt(),
                    enabled = f.mapBool("enabled") ?: true
                )
            }
        }.filter { it.enabled }.sortedBy { it.order }

    private fun JsonObject.helpFaq(): List<HelpFaqItem> =
        arrayMaps("helpFaq").take(12).mapNotNull { f ->
            val q = cleanHelpText(f.mapString("question"), 160)
            val a = cleanHelpText(f.mapString("answer"), 600)
            if (q.isBlank() || a.isBlank()) null else HelpFaqItem(q, a)
        }

    private companion object {
        // Help/tutorial text from the panel must never turn into a
        // payment instruction in the app. Brand names are stored
        // reversed so no payment-method name ships readable in the APK.
        val PAY_WORDS = listOf(
            "hsakb", "dagan", "ecnanib", "tekcor", "yapu"
        ).map { it.reversed() } + listOf(
            "trxid", "transaction id", "send money", "pay now", "payment"
        )
        const val TIMEOUT_MS = 20_000
        // Share-file byte source on the existing push Worker (KV store);
        // workers.dev is on the share page Worker's fileUrl allowlist.
        const val SHARE_FILE_ENDPOINT =
            "https://gochao-push.grafexoagency.workers.dev/share-file"
        const val SHARE_FILE_MAX_BYTES = 20L * 1024 * 1024
        val PAY_CONFIG_CACHE = stringPreferencesKey("gochao_pay_config_cache")
        val REFRESH_TOKEN = stringPreferencesKey("gochao_refresh_token")
    }
}

/** Thrown when a create-only document (referral / reward claim) already exists. */
class DuplicateTrxException : Exception("already exists")

/**
 * Invite code for a Telegram account: "MD" + the id in base 36 + one check
 * character, e.g. MD8K2QX7. The friend's phone decodes the referrer id from
 * the code itself, so no lookup (and no guessing other people's codes) is
 * needed; the check character catches typing mistakes.
 */
/** Taka price after a referral discount, floored (599 at 50% -> 299). */
fun discountedBdt(price: Long, pct: Int): Long =
    if (pct <= 0) price else (price * (100 - pct.coerceIn(0, 90))) / 100

/** USD price after a referral discount, floored to cents (6 at 50% -> 3.0). */
fun discountedUsd(price: Double, pct: Int): Double =
    if (pct <= 0) price else kotlin.math.floor(price * (100 - pct.coerceIn(0, 90))) / 100.0

fun referralCodeFor(telegramId: Long): String {
    val body = telegramId.toString(36).uppercase()
    return "MD" + body + referralCheckChar(body)
}

fun decodeReferralCode(code: String): Long? {
    val clean = code.trim().uppercase().replace(" ", "").replace("-", "")
    if (!clean.startsWith("MD") || clean.length < 5) return null
    val body = clean.drop(2).dropLast(1)
    if (body.isEmpty() || clean.last() != referralCheckChar(body)) return null
    val id = body.toLongOrNull(36) ?: return null
    return id.takeIf { it > 0 }
}

private fun referralCheckChar(body: String): Char {
    val alphabet = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZ"
    var sum = 0
    body.forEachIndexed { i, c -> sum += (alphabet.indexOf(c).coerceAtLeast(0) + 1) * (i + 3) }
    return alphabet[sum % 36]
}
