package ayx.whatsapp

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.OpenableColumns
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

private const val DEFAULT_AUDIENCE_AD_URL = "https://imayx.in/watch/"
private val DEFAULT_AUDIENCE_AD_DURATIONS = listOf(30, 15, 15)

/**
 * Background + foreground live sync for the AyX admin panel (imayx.in):
 *  - heartbeat POST /v1/installations/heartbeat every ~4 min -> "Online now"
 *  - profile POST /v1/installations/profile when number/device/version changes
 *  - GET /v1/group/bootstrap (first seed) + GET /v1/sync?cursor= (every ~60s / fg):
 *      * Admin announcements -> posted ONLY as Android notifications on CHANNEL_UPDATES
 *        (never injected into WhatsApp ChatList).
 *      * Admin statuses (text / image / video) -> cached + pre-downloaded so they appear
 *        directly in the Status tab under "AyX".
 *      * User messages + admin replies -> cached locally and new admin replies notify
 *        on CHANNEL_UPDATES even when the app is closed (via AyxUpdatesWorker).
 */
object AyxSync {
    const val AYX_ADMIN_SENDER = "ayx_official@ayx.group"
    const val AYX_MEDIA_PREFIX = "ayx_media_"

    val statusesVersion = mutableStateOf(0)
    /** Bumps whenever backend app_config (DP/about/support/feedback) changes. */
    val configVersion = mutableStateOf(0)
    /** True when backend says feedback is OFF (config or feedback_unavailable). */
    val feedbackUnavailable = mutableStateOf(false)
    @Volatile private var cachedConfig: AppConfig? = null
    @Volatile private var cachedConfigLoaded = false
    private val configBitmapCache = HashMap<String, ImageBitmap>()
    /** Message-button prefill: status viewer sets it, AyX chat consumes it. */
    val pendingChatDraft = mutableStateOf<String?>(null)
    val announcementsVersion = mutableStateOf(0)
    val messagesVersion = mutableStateOf(0)

    private val mainHandler = Handler(Looper.getMainLooper())

    internal fun runOnMain(block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            block()
        } else {
            mainHandler.post { Snapshot.withMutableSnapshot { block() } }
        }
    }

    private fun bumpVersion(state: MutableState<Int>) {
        runOnMain { state.value++ }
    }

    data class AdminAnnouncement(
        val id: String,
        val title: String,
        val body: String,
        val publishedAt: Long,
        val createdAt: Long,
    )

    data class AdminReplyItem(
        val id: String,
        val body: String,
        val createdAt: Long,
    )

    data class UserMessageItem(
        val id: String,
        val body: String,
        val kind: String,
        val status: String,
        val mediaId: String?,
        val mediaUrl: String?,
        val mediaThumbUrl: String?,
        val mediaMime: String?,
        /** 'in' = user wrote it, 'out' = admin wrote it (backend direction). */
        val direction: String,
        val statusId: String?,
        val statusText: String?,
        val createdAt: Long,
        val replies: List<AdminReplyItem>,
    )

    private const val PREFS = "ayx_sync_tick"
    private const val KEY_LAST_HB = "last_hb_wall_ms"
    private const val KEY_LAST_SYNC = "last_sync_wall_ms"
    private const val KEY_CURSOR = "sync_cursor"
    private const val KEY_BOOTSTRAPPED_V2 = "bootstrapped_v2"
    private const val KEY_NOTIFIED_ANN = "notified_ann_ids"
    private const val KEY_NOTIFIED_STATUS = "notified_status_ids"
    private const val KEY_NOTIFIED_REPLIES = "notified_reply_ids"
    private const val KEY_LAST_READ_REPLY_MS = "last_read_reply_ms"
    private const val KEY_PROFILE_SIG = "profile_sig"
    private const val HB_INTERVAL_MS = 4 * 60 * 1000L
    private const val SYNC_INTERVAL_MS = 60 * 1000L
    private const val FG_DEBOUNCE_MS = 15 * 1000L
    private const val MAX_MEDIA_BYTES = 25L * 1024L * 1024L
    private const val RECENT_BOOTSTRAP_NOTIFY_MS = 24L * 3600L * 1000L

    private val syncLock = Any()
    private val avatarLock = Any()
    @Volatile private var lastFgAttemptMs = 0L
    @Volatile private var cachedAdminBmp: Bitmap? = null
    @Volatile private var cachedAdminImgBmp: ImageBitmap? = null

    /**
     * Center-cropped square DP from backend app_config.dp_url (cached image),
     * used for the AyX status avatar and AyX update notifications. Null when
     * the backend has not sent a DP — callers show an initial placeholder.
     */
    fun adminAvatarBitmap(ctx: Context): Bitmap? {
        cachedAdminBmp?.let { if (!it.isRecycled) return it }
        return synchronized(avatarLock) {
            cachedAdminBmp?.let { if (!it.isRecycled) return it }
            val appCtx = ctx.applicationContext
            // Backend DP only (app_config.dp_url cached image).
            val backendDp = configImageFileOrNull(appCtx, "dp")?.let { f ->
                runCatching {
                    val raw = BitmapFactory.decodeFile(f.absolutePath) ?: return@runCatching null
                    val side = minOf(raw.width, raw.height).coerceAtLeast(1)
                    val left = ((raw.width - side) / 2).coerceAtLeast(0)
                    val top = ((raw.height - side) / 2).coerceAtLeast(0)
                    val sq = Bitmap.createBitmap(raw, left, top, side, side)
                    val scaled = if (side != 256) Bitmap.createScaledBitmap(sq, 256, 256, true) else sq
                    if (sq !== raw && sq !== scaled) sq.recycle()
                    if (raw !== scaled) raw.recycle()
                    scaled
                }.getOrNull()
            }
            if (backendDp != null) cachedAdminBmp = backendDp
            backendDp
        }
    }

    fun adminAvatarImageBitmap(ctx: Context): ImageBitmap? {
        cachedAdminImgBmp?.let { return it }
        val bmp = adminAvatarBitmap(ctx) ?: return null
        return bmp.asImageBitmap().also { cachedAdminImgBmp = it }
    }

    // ---- Backend app_config (DP / about photo / support / feedback) ----
    // Persisted in filesDir so it survives app updates; only a backend
    // change replaces it. Images are cached on-device and re-downloaded
    // only when their URL changes.
    data class SupportCrypto(val label: String, val address: String)
    data class SupportConfig(
        val upiId: String, val upiName: String, val qrUrl: String,
        val crypto: List<SupportCrypto>, val email: String, val note: String,
        val binanceUrl: String = "",
    )
    data class LinksConfig(
        val instagram: String = "", val telegram: String = "",
        val website: String = "", val privacyPolicy: String = "",
    )
    data class AboutConfig(
        val title: String = "", val subtitle: String = "", val body: String = "", val greeting: String = "",
    )

    /**
     * Audience-picker save ad gate, backend-controlled via
     * app_config.audience_ads {enabled, durations:[30,15,15], ad_url,
     * cooldown_minutes}. Defaults (missing/invalid config): enabled,
     * 30+15+15 seconds, https://imayx.in/watch/, cooldown 0 (ads every
     * time). enabled=false removes the gate from the app entirely
     * (save goes through immediately, no ad session). Durations are
     * clamped to 0..300s, at most 3 steps; a 0 duration skips that
     * step, and an enabled config whose durations are all zero (or
     * empty) means no gate.
     */
    data class AudienceAdsConfig(
        val enabled: Boolean = true,
        val durations: List<Int> = DEFAULT_AUDIENCE_AD_DURATIONS,
        val adUrl: String = DEFAULT_AUDIENCE_AD_URL,
        val cooldownMinutes: Int = 0,
    ) {
        /** Steps that actually run (zero-length steps are skipped). */
        val gateDurations: List<Int> get() = if (!enabled) emptyList() else durations.filter { it > 0 }
    }

    data class AppConfig(
        val dpUrl: String, val aboutUrl: String, val feedbackEnabled: Boolean,
        val support: SupportConfig?, val version: String,
        val links: LinksConfig? = null, val about: AboutConfig? = null,
        val audienceAds: AudienceAdsConfig = AudienceAdsConfig(),
    )

    private fun appConfigFile(ctx: Context): File = File(storeDir(ctx), "app_config.json")
    private fun configImageFile(ctx: Context, name: String): File = File(storeDir(ctx), "config_$name.img")

    /** Last backend app_config, or null if the backend never sent one. */
    fun appConfig(ctx: Context): AppConfig? {
        if (cachedConfigLoaded) return cachedConfig
        val f = appConfigFile(ctx.applicationContext)
        val cfg = if (!f.exists()) null else try {
            val root = JSONObject(f.readText())
            root.optJSONObject("config")?.let { parseAppConfig(it) }
        } catch (_: Exception) { null }
        cachedConfig = cfg
        cachedConfigLoaded = true
        if (cfg != null) runOnMain { feedbackUnavailable.value = !cfg.feedbackEnabled }
        return cfg
    }

    /** Force a fresh sync now (live config); call off main thread. */
    fun refreshConfigNow(ctx: Context): Boolean = syncNow(ctx)

    /** Non-blocking fresh config fetch for screen-open hooks. */
    fun refreshConfigAsync(ctx: Context) {
        val appCtx = ctx.applicationContext
        Thread {
            runCatching { syncNow(appCtx) }
            ensureConfigImages(appCtx)
        }.start()
    }

    private val configImageRetryRunning = java.util.concurrent.atomic.AtomicBoolean(false)

    /** True when backend DP + cover are both saved app-private and valid. */
    private fun configImagesSaved(ctx: Context): Boolean {
        val cfg = appConfig(ctx) ?: return false
        val dpOk = cfg.dpUrl.isEmpty() || isValidImageFile(configImageFile(ctx, "dp"))
        val aboutOk = cfg.aboutUrl.isEmpty() || isValidImageFile(configImageFile(ctx, "about"))
        return dpOk && aboutOk
    }

    /**
     * First-launch guarantee (owner 2026-12-31): cover/profile backend se
     * upload hota hai, app install/open hote hi download karke app-private
     * (filesDir/ayx_group/config_*.img) save ho jaye, fir offline bhi dikhe.
     * Register/sync late ya pehla download fail ho to backoff ke sath retry
     * karta hai jab tak dono image save na ho jayein. Single-flight: baar
     * baar resume par thread nahi bhadakta. Privacy gate syncNow ke andar
     * hi hai — accept se pehle kuch download nahi hota, accept ke baad
     * wala resume/register sync is loop ko fir chala deta hai.
     */
    fun ensureConfigImages(ctx: Context) {
        val appCtx = ctx.applicationContext
        if (configImagesSaved(appCtx)) return
        if (!configImageRetryRunning.compareAndSet(false, true)) return
        Thread {
            try {
                for (delayMs in longArrayOf(0L, 5_000L, 15_000L, 45_000L, 120_000L)) {
                    if (delayMs > 0L) Thread.sleep(delayMs)
                    if (configImagesSaved(appCtx)) break
                    runCatching { syncNow(appCtx) }
                    if (configImagesSaved(appCtx)) break
                }
            } catch (_: InterruptedException) {
            } finally {
                configImageRetryRunning.set(false)
            }
        }.start()
    }

    private fun parseAppConfig(o: JSONObject): AppConfig {
        val sup = o.optJSONObject("support")
        val crypto = ArrayList<SupportCrypto>()
        val cArr = sup?.optJSONArray("crypto")
        if (cArr != null) for (i in 0 until cArr.length()) {
            val c = cArr.optJSONObject(i) ?: continue
            val addr = cleanStr(c, "address")
            if (addr.isNotEmpty()) crypto.add(SupportCrypto(cleanStr(c, "label").ifEmpty { "Crypto" }, addr))
        }
        return AppConfig(
            dpUrl = cleanStr(o, "dp_url"),
            aboutUrl = cleanStr(o, "about_url"),
            feedbackEnabled = if (o.has("feedback_enabled") && !o.isNull("feedback_enabled"))
                o.optBoolean("feedback_enabled", true) else true,
            support = sup?.let {
                SupportConfig(
                    upiId = cleanStr(it, "upi_id"), upiName = cleanStr(it, "upi_name"),
                    qrUrl = cleanStr(it, "qr_url"), crypto = crypto,
                    email = cleanStr(it, "email"), note = cleanStr(it, "note"),
                    binanceUrl = cleanStr(it, "binance_url"),
                )
            },
            version = cleanStr(o, "version"),
            links = o.optJSONObject("links")?.let {
                LinksConfig(
                    instagram = cleanStr(it, "instagram"),
                    telegram = cleanStr(it, "telegram"),
                    website = cleanStr(it, "website"),
                    privacyPolicy = cleanStr(it, "privacy_policy"),
                )
            },
            about = o.optJSONObject("about")?.let {
                AboutConfig(
                    title = cleanStr(it, "title"),
                    subtitle = cleanStr(it, "subtitle"),
                    body = cleanStr(it, "body"),
                    greeting = cleanStr(it, "greeting"),
                )
            },
            audienceAds = parseAudienceAds(o.optJSONObject("audience_ads")),
        )
    }

    /** Robust audience_ads parse: anything missing/invalid falls back to defaults. */
    private fun parseAudienceAds(o: JSONObject?): AudienceAdsConfig {
        if (o == null) return AudienceAdsConfig()
        val enabled = if (o.has("enabled") && !o.isNull("enabled"))
            o.optBoolean("enabled", true) else true
        return AudienceAdsConfig(
            enabled = enabled,
            durations = parseAudienceDurations(o.optJSONArray("durations"))
                ?: DEFAULT_AUDIENCE_AD_DURATIONS,
            adUrl = validAudienceAdUrl(cleanStr(o, "ad_url")),
            cooldownMinutes = o.optInt("cooldown_minutes", 0).coerceIn(0, 1440),
        )
    }

    /**
     * Durations array -> at most 3 steps, each clamped to 0..300s.
     * Null (caller uses defaults) when the array is missing or any of
     * the first 3 entries is not a number / numeric string. An empty
     * array is respected as "no steps".
     */
    private fun parseAudienceDurations(arr: JSONArray?): List<Int>? {
        if (arr == null) return null
        val out = ArrayList<Int>()
        for (i in 0 until minOf(arr.length(), 3)) {
            val v = arr.opt(i)
            val secs = when (v) {
                is Number -> v.toInt()
                is String -> v.trim().toIntOrNull() ?: return null
                else -> return null
            }
            out.add(secs.coerceIn(0, 300))
        }
        return out
    }

    private fun validAudienceAdUrl(raw: String): String =
        if (raw.startsWith("https://") || raw.startsWith("http://")) raw
        else DEFAULT_AUDIENCE_AD_URL

    fun feedbackEnabled(ctx: Context): Boolean = appConfig(ctx)?.feedbackEnabled ?: true

    /** Live audience ad-gate config; defaults when no config was ever received. */
    fun audienceAds(ctx: Context): AudienceAdsConfig =
        appConfig(ctx)?.audienceAds ?: AudienceAdsConfig()

    // ---- Server-verified audience ad sessions (instant open) ----
    // Owner order 2026-12-17: save tap opens the browser IMMEDIATELY,
    // zero network wait. The app generates a random client key (UUID)
    // locally and opens <ad_url>?feature=..&installation_id=..&
    // client_key=.. ; the backend creates/binds the session on page
    // load (same key = same session on reload/resume) and the app
    // polls the verdict by client key (installation-authenticated, so
    // a forged key or another installation's key can never approve).
    // Config + cooldown state are prefetched when the audience picker
    // opens (GET /v1/ayx/ads/config): cached OFF / all-zero durations
    // / inside cooldown = direct save with no browser; cached ON or
    // unknown = instant browser, and if the backend then says
    // OFF/cooldown the page shows already-verified and polling
    // auto-saves. The selection is saved ONLY after backend approval.

    /** Prefetched gate state (picker-open); cooldownUntilMs 0 = none. */
    data class AudienceAdGateState(
        val config: AudienceAdsConfig,
        val cooldownUntilMs: Long = 0L,
        val fetchedAtMs: Long = 0L,
        // Per-feature backend state (features map): feature ->
        // cooldown-until epoch ms (0 = none), and features the
        // backend says skip ads for (cooldown/disabled/no_steps).
        val featureCooldownUntilMs: Map<String, Long> = emptyMap(),
        val featureSkipAds: Set<String> = emptySet(),
    ) {
        val inCooldown: Boolean get() = cooldownUntilMs > System.currentTimeMillis()
        /** True when this state alone allows a direct save. */
        val skipAds: Boolean
            get() = !config.enabled || config.gateDurations.isEmpty() || inCooldown
        /** Per-feature direct save (own verification, own free time). */
        fun skipAdsFor(feature: String): Boolean =
            skipAds || feature in featureSkipAds ||
                (featureCooldownUntilMs[feature] ?: 0L) > System.currentTimeMillis()
    }

    // Persisted per-feature cooldown lock (owner 2026-12-18): backend
    // sends cooldown_until, app locks it locally — inside the lock a
    // save is direct, browser NEVER opens, no new session/notification
    // (har request par cost badh raha tha). Expire hone par hi ads.
    private fun adLockPrefs(ctx: Context) =
        ayxInstallPrefs(ctx.applicationContext, "ayx_ad_lock")

    fun audienceCooldownLockUntilMs(ctx: Context, feature: String): Long =
        runCatching { adLockPrefs(ctx).getLong("until_$feature", 0L) }.getOrDefault(0L)

    fun storeAudienceCooldownLock(ctx: Context, feature: String, untilMs: Long) {
        if (untilMs <= System.currentTimeMillis()) return
        runCatching {
            val prefs = adLockPrefs(ctx)
            if (untilMs > prefs.getLong("until_$feature", 0L)) {
                prefs.edit().putLong("until_$feature", untilMs).apply()
            }
        }
    }

    /** True once per key — duplicate verification notification guard. */
    fun markAudienceAdNotified(ctx: Context, key: String): Boolean {
        if (key.isEmpty()) return false
        return runCatching {
            val prefs = adLockPrefs(ctx)
            if (prefs.getBoolean("notified_$key", false)) false
            else { prefs.edit().putBoolean("notified_$key", true).apply(); true }
        }.getOrDefault(false)
    }

    @Volatile private var prefetchedGateState: AudienceAdGateState? = null

    private fun audienceAdToken(ctx: Context): String? =
        ayxInstallPrefs(ctx.applicationContext, "ayx_install").getString("access_token", null)

    /** This installation's backend id (local prefs read, no network). */
    fun audienceInstallationId(ctx: Context): String =
        ayxInstallPrefs(ctx.applicationContext, "ayx_install_id")
            .getString("installation_id", null)?.trim().orEmpty()

    /**
     * Prefetch fresh audience_ads config + cooldown state. Blocking —
     * call off main thread when the picker/settings opens, never on
     * the save-tap path. Also warms the local config cache. Never
     * throws; on failure the previous/cached state simply stays.
     */
    fun prefetchAudienceAdGate(ctx: Context): AudienceAdGateState? {
        // Warm the on-disk config cache first so the save tap can read
        // it synchronously with no file/network wait.
        runCatching { audienceAds(ctx) }
        val token = audienceAdToken(ctx) ?: return prefetchedGateState
        return try {
            val (code, _, respBody) = ayxInstallGet("/v1/ayx/ads/config", token)
            if (code !in 200..299 || respBody.isNullOrBlank()) return prefetchedGateState
            val o = JSONObject(respBody)
            val fallback = audienceAds(ctx)
            // Per-feature state is the real one; top-level legacy
            // cooldown_active is always false (old-build safety), so
            // reading only that opened the browser on every save.
            val featureCooldowns = mutableMapOf<String, Long>()
            val featureSkips = mutableSetOf<String>()
            val featuresObj = o.optJSONObject("features")
            if (featuresObj != null) {
                val keys = featuresObj.keys()
                while (keys.hasNext()) {
                    val f = keys.next()
                    val fo = featuresObj.optJSONObject(f) ?: continue
                    val until = parseIsoOrEpoch(fo.opt("cooldown_until"))
                    if (fo.optBoolean("cooldown_active", false) && until > 0L) {
                        featureCooldowns[f] = until
                    }
                    if (fo.optBoolean("skip_ads", false)) featureSkips.add(f)
                }
            }
            val state = AudienceAdGateState(
                config = AudienceAdsConfig(
                    enabled = if (o.has("enabled") && !o.isNull("enabled"))
                        o.optBoolean("enabled", true) else fallback.enabled,
                    durations = parseAudienceDurations(o.optJSONArray("durations"))
                        ?: fallback.durations,
                    adUrl = validAudienceAdUrl(cleanStr(o, "ad_url")),
                    cooldownMinutes = o.optInt("cooldown_minutes", fallback.cooldownMinutes)
                        .coerceIn(0, 1440),
                ),
                cooldownUntilMs = if (o.optBoolean("cooldown_active", false))
                    parseIsoOrEpoch(o.opt("cooldown_until")) else 0L,
                fetchedAtMs = System.currentTimeMillis(),
                featureCooldownUntilMs = featureCooldowns,
                featureSkipAds = featureSkips,
            )
            // Lock every feature's cooldown locally right away.
            featureCooldowns.forEach { (f, until) ->
                storeAudienceCooldownLock(ctx, f, until)
            }
            prefetchedGateState = state
            state
        } catch (_: Exception) {
            prefetchedGateState
        }
    }

    /** What a save tap should do, decided with NO network call. */
    sealed class AudienceGateLaunch {
        /** Cached OFF / all-zero / in-cooldown: save directly. */
        object DirectSave : AudienceGateLaunch()
        /** Open [watchUrl] in the browser right now; poll [clientKey]. */
        data class OpenBrowser(
            val clientKey: String,
            val watchUrl: String,
            val totalSteps: Int,
        ) : AudienceGateLaunch()
        /** Cannot even start (no installation id yet): error, no save. */
        data class Unavailable(val reason: String) : AudienceGateLaunch()
    }

    /**
     * Decide + build the instant browser launch for a save tap.
     * CRITICAL: no network call here — only the prefetched gate state
     * (fresh within 5 minutes) or the locally cached config, a random
     * UUID, and local prefs. Unknown config = OpenBrowser (the page
     * auto-approves if the backend says OFF/cooldown).
     */
    fun audienceGateLaunch(ctx: Context, feature: String): AudienceGateLaunch {
        // Persisted cooldown lock wins over everything: direct save,
        // browser bilkul nahi, chahe prefetch stale/missing ho.
        if (audienceCooldownLockUntilMs(ctx, feature) > System.currentTimeMillis()) {
            return AudienceGateLaunch.DirectSave
        }
        val prefetched = prefetchedGateState
            ?.takeIf { System.currentTimeMillis() - it.fetchedAtMs < 5 * 60 * 1000L }
        if (prefetched != null && prefetched.skipAdsFor(feature)) {
            return AudienceGateLaunch.DirectSave
        }
        val cfg = prefetched?.config
            ?: cachedConfig?.audienceAds
            ?: runCatching { audienceAds(ctx) }.getOrNull()
            ?: AudienceAdsConfig()
        if (prefetched == null && (!cfg.enabled || cfg.gateDurations.isEmpty())) {
            return AudienceGateLaunch.DirectSave
        }
        val installationId = audienceInstallationId(ctx)
        if (installationId.isEmpty()) return AudienceGateLaunch.Unavailable("not_registered")
        val clientKey = java.util.UUID.randomUUID().toString()
        val watchUrl = Uri.parse(cfg.adUrl).buildUpon()
            .appendQueryParameter("feature", feature)
            .appendQueryParameter("installation_id", installationId)
            .appendQueryParameter("client_key", clientKey)
            .build().toString()
        return AudienceGateLaunch.OpenBrowser(
            clientKey = clientKey,
            watchUrl = watchUrl,
            totalSteps = cfg.gateDurations.size.coerceAtLeast(1),
        )
    }

    /** Backend verdict + secure confirmation code (completed only). */
    data class AudienceAdVerdict(
        /** True = approved, false = not yet, null = unreachable/unknown. */
        val completed: Boolean?,
        /**
         * 6-char code the backend reveals only after server-verified
         * completion — same code shown big on the /watch/ page, so
         * the user can match app code = page code at a glance.
         * Null when the backend does not send one (older backend).
         */
        val confirmCode: String? = null,
        /** Backend step progress for the waiting screen. */
        val stepsCompleted: Int = 0,
        val currentStep: Int = 1,
        /** Active steps on the backend (zero durations excluded). */
        val totalSteps: Int = 3,
        /** disabled|cooldown|no_steps when auto-approved, else null. */
        val skipReason: String? = null,
        /** Session expired/abandoned: retry UI, never a save. */
        val expired: Boolean = false,
        /** Panel-editable notification text, rendered by the backend
         *  ({code}/{next_ads} already substituted). Null on old
         *  backend — app falls back to its English default. */
        val notifyTitle: String? = null,
        val notifyBody: String? = null,
        /** Backend cooldown-until (epoch ms) to lock locally; 0 = none. */
        val cooldownUntilMs: Long = 0L,
        val feature: String = "",
    )

    /**
     * Backend verdict for a client key. Blocking — call off main
     * thread. Completed true = backend approved (watched, or
     * auto-approved OFF/cooldown/no-steps); null = unreachable,
     * unknown, or the page has not loaded yet (404) — keep polling,
     * never treated as done.
     */
    fun audienceAdClientKeyVerdict(ctx: Context, clientKey: String): AudienceAdVerdict {
        val token = audienceAdToken(ctx) ?: return AudienceAdVerdict(null)
        return try {
            val (code, _, respBody) = ayxInstallGet(
                "/v1/ayx/ads/session/by-client-key/${Uri.encode(clientKey)}", token,
            )
            if (code !in 200..299 || respBody.isNullOrBlank()) return AudienceAdVerdict(null)
            val root = JSONObject(respBody)
            val o = root.optJSONObject("data") ?: root.optJSONObject("session") ?: root
            val status = cleanStr(o, "status").lowercase(Locale.US)
            val completed = if (o.has("completed") && !o.isNull("completed")) {
                o.optBoolean("completed", false)
            } else {
                when (status) {
                    "completed", "complete", "verified", "approved", "done" -> true
                    "pending", "in_progress", "started", "active", "failed", "expired", "rejected", "abandoned" -> false
                    else -> null
                }
            }
            val totalSteps = o.optInt("total_steps", 3).coerceIn(0, 3)
            AudienceAdVerdict(
                completed = completed,
                confirmCode = cleanStr(o, "confirm_code").takeIf { it.isNotEmpty() },
                stepsCompleted = o.optInt("steps_completed", 0).coerceIn(0, 3),
                currentStep = o.optInt("current_step", 1).coerceIn(1, 3),
                totalSteps = totalSteps,
                skipReason = cleanStr(o, "skip_reason").takeIf { it.isNotEmpty() },
                expired = status == "abandoned" || status == "expired" ||
                    o.optBoolean("abandoned", false),
                notifyTitle = cleanStr(o, "notify_title").takeIf { it.isNotEmpty() },
                notifyBody = cleanStr(o, "notify_body").takeIf { it.isNotEmpty() },
                cooldownUntilMs = parseIsoOrEpoch(o.opt("cooldown_until")),
                feature = cleanStr(o, "feature"),
            ).also { v ->
                // Approval ke sath hi lock store: agli save direct.
                if (v.completed == true && v.feature.isNotEmpty()) {
                    storeAudienceCooldownLock(ctx, v.feature, v.cooldownUntilMs)
                }
            }
        } catch (_: Exception) {
            AudienceAdVerdict(null)
        }
    }

    /** Cached backend image file ("dp" / "about" / "qr"), null if not downloaded yet. */
    fun configImageFileOrNull(ctx: Context, name: String): File? {
        val f = configImageFile(ctx.applicationContext, name)
        return if (f.exists() && f.length() > 0L) f else null
    }

    fun configImageBitmap(ctx: Context, name: String, maxEdge: Int = 1024): ImageBitmap? {
        val f = configImageFileOrNull(ctx, name) ?: return null
        val key = "$name:${f.lastModified()}:${f.length()}:$maxEdge"
        synchronized(configBitmapCache) { configBitmapCache[key]?.let { return it } }
        val bmp = runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(f.absolutePath, bounds)
            var ss = 1
            while (bounds.outWidth / ss > maxEdge || bounds.outHeight / ss > maxEdge) ss *= 2
            BitmapFactory.decodeFile(f.absolutePath, BitmapFactory.Options().apply { inSampleSize = ss })
                ?.asImageBitmap()
        }.getOrNull() ?: return null
        synchronized(configBitmapCache) {
            if (configBitmapCache.size > 8) configBitmapCache.clear()
            configBitmapCache[key] = bmp
        }
        return bmp
    }

    /**
     * Save app_config from a sync/bootstrap response and refresh cached
     * images whose URL changed. Call off main thread. Never throws; a
     * missing app_config leaves the previous config untouched.
     */
    private fun applyAppConfig(ctx: Context, token: String, root: JSONObject) {
        try {
            // Per-user targeted gateway update pushed from Admin Panel (top-level or nested under app_config).
            val gwUpd = root.optJSONObject("gateway_update")
                ?: root.optJSONObject("app_config")?.optJSONObject("gateway_update")
            if (gwUpd != null) {
                AyxGatewayConfig.setPendingFromSync(ctx, gwUpd)
            }
            val o = root.optJSONObject("app_config") ?: return
            val cfg = parseAppConfig(o)
            val f = appConfigFile(ctx)
            val prev = if (f.exists()) runCatching { JSONObject(f.readText()) }.getOrNull() else null
            val prevCfg = prev?.optJSONObject("config")?.let { parseAppConfig(it) }
            val cachedUrls = prev?.optJSONObject("cached_urls") ?: JSONObject()
            val changed = prevCfg != cfg
            var imagesChanged = false
            fun ensureImage(name: String, url: String) {
                if (url.isEmpty()) {
                    // Backend removed it: drop the cached copy too.
                    val dest = configImageFile(ctx, name)
                    if (dest.exists()) { dest.delete(); imagesChanged = true }
                    if (cachedUrls.has(name)) { cachedUrls.remove(name); imagesChanged = true }
                    return
                }
                val dest = configImageFile(ctx, name)
                // Sirf file hona kaafi nahi: kharab/adhoori cached image
                // (purana failed download) valid na ho to dobara download
                // karo, warna cover/DP hamesha ke liye gayab reh jata tha.
                if (cachedUrls.optString(name) == url && isValidImageFile(dest)) return
                if (downloadConfigImage(ctx, token, url, dest)) {
                    cachedUrls.put(name, url)
                    imagesChanged = true
                }
            }
            ensureImage("dp", cfg.dpUrl)
            ensureImage("about", cfg.aboutUrl)
            ensureImage("qr", cfg.support?.qrUrl ?: "")
            val wrapper = JSONObject().apply {
                put("config", o)
                put("cached_urls", cachedUrls)
            }
            val tmp = File(f.parentFile, f.name + ".tmp")
            tmp.writeText(wrapper.toString())
            if (!tmp.renameTo(f)) { f.delete(); tmp.renameTo(f) }
            cachedConfig = cfg
            cachedConfigLoaded = true
            runOnMain { feedbackUnavailable.value = !cfg.feedbackEnabled }
            if (changed || imagesChanged) {
                synchronized(avatarLock) { cachedAdminBmp = null; cachedAdminImgBmp = null }
                synchronized(configBitmapCache) { configBitmapCache.clear() }
                bumpVersion(configVersion)
            }
        } catch (_: Exception) {
        }
    }

    private fun isValidImageFile(f: File): Boolean {
        if (!f.exists() || f.length() <= 0L) return false
        return runCatching {
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(f.absolutePath, opts)
            opts.outWidth > 0 && opts.outHeight > 0
        }.getOrDefault(false)
    }

    private fun downloadConfigImage(ctx: Context, token: String, url: String, dest: File): Boolean {
        // Pehle side file me download + validate, fir hi asal cache badlo —
        // kharab payload purani achhi image ko kabhi na mitaye.
        dest.parentFile?.mkdirs()
        val staging = File(dest.parentFile, dest.name + ".dl")
        val ok = try {
            val mediaPath = mediaPathOf(url)
            when {
                mediaPath != null -> ayxInstallDownload(mediaPath, token, staging, MAX_MEDIA_BYTES)
                url.startsWith("https://") -> {
                    val conn = (java.net.URL(url).openConnection() as javax.net.ssl.HttpsURLConnection).apply {
                        requestMethod = "GET"; connectTimeout = 10000; readTimeout = 20000
                    }
                    try {
                        if (conn.responseCode !in 200..299) false else {
                            val tmp = File(dest.parentFile, dest.name + ".tmp")
                            var total = 0L
                            conn.inputStream.use { input ->
                                tmp.outputStream().use { out ->
                                    val buf = ByteArray(64 * 1024)
                                    while (true) {
                                        val n = input.read(buf)
                                        if (n < 0) break
                                        total += n
                                        if (total > MAX_MEDIA_BYTES) break
                                        out.write(buf, 0, n)
                                    }
                                }
                            }
                            if (total in 1..MAX_MEDIA_BYTES) {
                                if (!tmp.renameTo(staging)) { staging.delete(); tmp.renameTo(staging) } else true
                            } else { tmp.delete(); false }
                        }
                    } finally { runCatching { conn.disconnect() } }
                }
                else -> false
            }
        } catch (_: Exception) { false }
        // Reject non-image payloads so a bad URL never replaces a good cache.
        if (!ok || !isValidImageFile(staging)) {
            runCatching { staging.delete() }
            return false
        }
        if (!staging.renameTo(dest)) {
            dest.delete()
            if (!staging.renameTo(dest)) { runCatching { staging.delete() }; return false }
        }
        return true
    }

    private fun storeDir(ctx: Context): File = File(ctx.filesDir, "ayx_group").apply { mkdirs() }
    private fun announcementsFile(ctx: Context): File = File(storeDir(ctx), "announcements.json")
    private fun statusesFile(ctx: Context): File = File(storeDir(ctx), "statuses.json")
    private fun messagesFile(ctx: Context): File = File(storeDir(ctx), "messages.json")

    /** Time-gated background sync. Safe to call often; never throws. */
    fun tick(ctx: Context) {
        if (!AyxPrivacy.accepted(ctx)) return
        try {
            val appCtx = ctx.applicationContext
            val installPrefs = ayxInstallPrefs(appCtx, "ayx_install")
            val token = installPrefs.getString("access_token", null) ?: return
            val prefs = appCtx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val now = System.currentTimeMillis()
            val lastHb = prefs.getLong(KEY_LAST_HB, 0L)
            if (lastHb <= 0L || now < lastHb || (now - lastHb) >= HB_INTERVAL_MS) {
                val hb = heartbeat(appCtx, token)
                when {
                    hb.first == 200 -> {
                        prefs.edit().putLong(KEY_LAST_HB, now).apply()
                        healProfile(appCtx, token, prefs)
                    }
                    hb.first == 401 && (hb.second == null || hb.second == "invalid_token" || hb.second == "unauthorized") -> {
                        installPrefs.edit().remove("access_token").apply()
                        prefs.edit().remove(KEY_PROFILE_SIG).apply()
                        return
                    }
                }
            }
            val lastSync = prefs.getLong(KEY_LAST_SYNC, 0L)
            if (lastSync <= 0L || now < lastSync || (now - lastSync) >= SYNC_INTERVAL_MS || !prefs.getBoolean(KEY_BOOTSTRAPPED_V2, false)) {
                if (sync(appCtx, token, prefs)) {
                    prefs.edit().putLong(KEY_LAST_SYNC, System.currentTimeMillis()).apply()
                }
            }
        } catch (_: Exception) {
        }
    }

    /** Immediate non-blocking sync triggered on foreground / Status tab / registration. */
    fun foregroundSync(ctx: Context, force: Boolean = false) {
        val now = System.currentTimeMillis()
        if (!force && lastFgAttemptMs > 0L && now >= lastFgAttemptMs && (now - lastFgAttemptMs) < FG_DEBOUNCE_MS) return
        lastFgAttemptMs = now
        val appCtx = ctx.applicationContext
        Thread {
            syncNow(appCtx)
            // First launch: DP/cover save na ho to retry loop pakka chalao.
            ensureConfigImages(appCtx)
        }.start()
    }

    /** Synchronous immediate sync (call off main thread). */
    fun syncNow(ctx: Context): Boolean {
        if (!AyxPrivacy.accepted(ctx)) return false
        return try {
            val appCtx = ctx.applicationContext
            val token = ayxInstallPrefs(appCtx, "ayx_install").getString("access_token", null) ?: return false
            val prefs = appCtx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val ok = sync(appCtx, token, prefs)
            if (ok) prefs.edit().putLong(KEY_LAST_SYNC, System.currentTimeMillis()).apply()
            ok
        } catch (_: Exception) {
            false
        }
    }

    /** Force a profile push immediately if phone is now known (called on connect). */
    fun syncProfileNow(ctx: Context) {
        if (!AyxPrivacy.accepted(ctx)) return
        try {
            val appCtx = ctx.applicationContext
            val token = ayxInstallPrefs(appCtx, "ayx_install").getString("access_token", null) ?: return
            val prefs = appCtx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            healProfile(appCtx, token, prefs)
        } catch (_: Exception) {
        }
    }

    /** Cached non-expired admin panel statuses converted into UI StatusItems. */
    fun cachedStatusItems(ctx: Context): List<GatewayClient.StatusItem> {
        val now = System.currentTimeMillis()
        val arr = readJsonArray(statusesFile(ctx))
        val out = ArrayList<GatewayClient.StatusItem>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val rawId = o.optString("id").trim()
            if (rawId.isEmpty()) continue
            val expMs = parseIsoOrEpoch(o.opt("expires_at"))
            if (expMs in 1..now) continue
            val kind = cleanStr(o, "kind").ifEmpty { "text" }.lowercase(Locale.US)
            val text = cleanStr(o, "text")
            val createdMs = parseIsoOrEpoch(o.opt("published_at")).takeIf { it > 0L }
                ?: parseIsoOrEpoch(o.opt("created_at")).takeIf { it > 0L }
                ?: now
            val buttons = ArrayList<GatewayClient.StatusButton>()
            val bArr = o.optJSONArray("buttons")
            if (bArr != null) for (bi in 0 until minOf(bArr.length(), 3)) {
                val bo = bArr.optJSONObject(bi) ?: continue
                val label = cleanStr(bo, "label")
                val type = cleanStr(bo, "type").lowercase(Locale.US)
                val value = cleanStr(bo, "value")
                if (label.isNotEmpty() && value.isNotEmpty() && (type == "url" || type == "message"))
                    buttons.add(GatewayClient.StatusButton(label, type, value))
            }
            val mediaKey = "$AYX_MEDIA_PREFIX$rawId"
            val hasMedia = kind == "image" || kind == "video"
            if (!hasMedia && text.isBlank()) continue
            out.add(
                GatewayClient.StatusItem(
                    sender = AYX_ADMIN_SENDER,
                    name = "AyX",
                    text = text,
                    mediaName = if (hasMedia) mediaKey else null,
                    mediaType = if (hasMedia) kind else null,
                    thumb = null,
                    ts = createdMs,
                    mine = false,
                    id = "ayx_$rawId",
                    bg = if (!hasMedia) "#000000" else null,
                    deleted = false,
                    songTitle = "",
                    songArtist = "",
                    buttons = buttons,
                )
            )
        }
        return out.sortedByDescending { it.ts }
    }

    /** Cached admin announcements (shown ONLY when tapping notification, never in WhatsApp chats). */
    fun cachedAnnouncements(ctx: Context): List<AdminAnnouncement> {
        val arr = readJsonArray(announcementsFile(ctx))
        val out = ArrayList<AdminAnnouncement>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val id = o.optString("id").trim()
            if (id.isEmpty()) continue
            out.add(
                AdminAnnouncement(
                    id = id,
                    title = cleanStr(o, "title"),
                    body = cleanStr(o, "body"),
                    publishedAt = parseIsoOrEpoch(o.opt("published_at")).takeIf { it > 0L }
                        ?: parseIsoOrEpoch(o.opt("created_at")),
                    createdAt = parseIsoOrEpoch(o.opt("created_at")),
                )
            )
        }
        return out.sortedByDescending { it.publishedAt }
    }

    @Volatile private var cachedMsgs: List<UserMessageItem>? = null
    @Volatile private var cachedMsgsStamp: String = ""

    /** Cached user <-> admin message thread (parsed-list cache by file stamp). */
    fun cachedMessages(ctx: Context): List<UserMessageItem> {
        val mf = messagesFile(ctx)
        val stamp = "${mf.lastModified()}:${mf.length()}"
        cachedMsgs?.let { if (stamp == cachedMsgsStamp) return it }
        val arr = readJsonArray(mf)
        val out = ArrayList<UserMessageItem>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val id = o.optString("id").trim()
            if (id.isEmpty()) continue
            val rArr = o.optJSONArray("replies")
            val replies = ArrayList<AdminReplyItem>()
            if (rArr != null) {
                for (ri in 0 until rArr.length()) {
                    val ro = rArr.optJSONObject(ri) ?: continue
                    val rid = ro.optString("id").trim()
                    if (rid.isEmpty()) continue
                    replies.add(
                        AdminReplyItem(
                            id = rid,
                            body = cleanStr(ro, "body"),
                            createdAt = parseIsoOrEpoch(ro.opt("created_at")),
                        )
                    )
                }
            }
            out.add(
                UserMessageItem(
                    id = id,
                    body = cleanStr(o, "body"),
                    kind = cleanStr(o, "kind").ifEmpty { "feedback" },
                    status = cleanStr(o, "status").ifEmpty { "pending" },
                    mediaId = cleanStr(o, "media_id").ifEmpty { null },
                    mediaUrl = cleanStr(o, "media_url").ifEmpty { null },
                    mediaThumbUrl = cleanStr(o, "media_thumb_url").ifEmpty { null },
                    mediaMime = cleanStr(o, "media_mime").ifEmpty { null },
                    direction = cleanStr(o, "direction").ifEmpty { "in" },
                    statusId = cleanStr(o, "status_id").ifEmpty { null },
                    statusText = cleanStr(o, "status_text").ifEmpty { null },
                    createdAt = parseIsoOrEpoch(o.opt("created_at")),
                    replies = replies.sortedBy { it.createdAt },
                )
            )
        }
        val sorted = out.sortedBy { it.createdAt }
        cachedMsgs = sorted
        cachedMsgsStamp = stamp
        return sorted
    }

    /** Pull user's own messages + admin replies now (call off main thread). */
    fun refreshMessages(ctx: Context): Boolean = synchronized(syncLock) {
        val appCtx = ctx.applicationContext
        val token = ayxInstallPrefs(appCtx, "ayx_install").getString("access_token", null) ?: return@synchronized false
        val prefs = appCtx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        refreshMessagesLocked(appCtx, token, prefs, notifyNew = true)
    }

    private fun refreshMessagesLocked(
        ctx: Context,
        token: String,
        prefs: android.content.SharedPreferences,
        notifyNew: Boolean,
    ): Boolean {
        return try {
            val (code, _, body) = ayxInstallGet("/v1/messages/mine?page=1&per_page=50", token)
            if (code != 200 || body == null) return false
            val root = JSONObject(body)
            val rows = filterJsonObjects(root.optJSONArray("data"))
            val sorted = rows.sortedBy { parseIsoOrEpoch(it.opt("created_at")) }
            writeJsonObjects(messagesFile(ctx), sorted)
            notifyUnseenReplies(ctx, prefs, sorted, notifyNew = notifyNew)
            bumpVersion(messagesVersion)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun unreadReplyCount(ctx: Context, messages: List<UserMessageItem> = cachedMessages(ctx)): Int {
        val appCtx = ctx.applicationContext
        val lastRead = ayxInstallPrefs(appCtx, PREFS).getLong(KEY_LAST_READ_REPLY_MS, 0L)
        return messages.sumOf { msg ->
            msg.replies.count { r -> r.createdAt > lastRead }
        }
    }

    fun markMessagesRead(ctx: Context) {
        val appCtx = ctx.applicationContext
        val prefs = ayxInstallPrefs(appCtx, PREFS)
        val prev = prefs.getLong(KEY_LAST_READ_REPLY_MS, 0L)
        val maxReply = cachedMessages(appCtx)
            .flatMap { it.replies }
            .maxOfOrNull { it.createdAt } ?: 0L
        val mark = maxOf(System.currentTimeMillis(), maxReply)
        if (mark <= prev) return
        prefs.edit().putLong(KEY_LAST_READ_REPLY_MS, mark).apply()
        // No messagesVersion bump here: bumping on every read re-triggered
        // the chat's LaunchedEffect(msgVersion) -> markMessagesRead loop,
        // reparsing the whole thread on the main thread (chat open lag).
        // Unread badges recompute on the next real message sync.
    }

    /**
     * Automatically sends ONLY the plain-text crash report to the in-app AyX support chat
     * once per unique crash (never attaches chats, messages, contacts, or media).
     */
    fun sendCrashLogSilently(ctx: Context, report: String): Boolean {
        val appCtx = ctx.applicationContext
        if (report.isBlank() || !CrashReporter.shouldAutoSend(appCtx, report)) return false
        val token = ayxInstallPrefs(appCtx, "ayx_install").getString("access_token", null) ?: return false
        return try {
            val resetFlag = if (CrashReporter.wasUiReset(appCtx)) " [UI reset to Default]" else ""
            val payload = JSONObject().apply {
                put("body", "[Auto Crash Log]$resetFlag\n${report.take(3500)}")
                put("kind", "feedback")
            }.toString()
            val (code, _, _) = ayxInstallPost("/v1/messages", token, payload)
            if (code in 200..299) {
                CrashReporter.markAutoSent(appCtx, report)
                true
            } else {
                false
            }
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Send a message (or reply to an AyX Admin status) optionally with an image or video attachment.
     * Call off main thread.
     */
    fun sendUserMessage(
        ctx: Context,
        body: String,
        kind: String = "feedback",
        mediaUri: Uri? = null,
        statusId: String? = null,
        statusText: String? = null,
    ): Pair<Boolean, String> {
        val appCtx = ctx.applicationContext
        val token = ayxInstallPrefs(appCtx, "ayx_install").getString("access_token", null)
            ?: return false to "Connecting to AyX… please try again in a second"
        val trimmed = body.trim()
        val rawStatusId = statusId?.removePrefix("ayx_")?.trim()?.take(120)?.ifEmpty { null }
        val cleanStatusText = statusText?.trim()?.take(500)?.ifEmpty { null }

        if (trimmed.isEmpty() && mediaUri == null) {
            return false to "Write a message or pick an image/video"
        }

        // Live feedback gate: fresh config first, so an admin-side OFF
        // takes effect immediately instead of creating a ticket.
        runCatching { syncNow(appCtx) }
        if (appConfig(appCtx)?.feedbackEnabled == false) {
            runOnMain { feedbackUnavailable.value = true }
            return false to "feedback_unavailable"
        }

        var tmpFile: File? = null
        return try {
            val formattedBody = if (trimmed.isNotEmpty() && cleanStatusText != null) {
                "[Status: \"${cleanStatusText.take(120)}\"]\n$trimmed"
            } else {
                trimmed
            }
            val result: Triple<Int, String?, String?> = if (mediaUri != null) {
                val prepared = prepareUploadFile(appCtx, mediaUri)
                    ?: return false to "Could not read selected image/video (max 25 MB)"
                tmpFile = prepared.first
                val fields = LinkedHashMap<String, String>()
                if (formattedBody.isNotEmpty()) fields["body"] = formattedBody
                fields["kind"] = kind
                if (!rawStatusId.isNullOrBlank()) fields["status_id"] = rawStatusId
                if (!cleanStatusText.isNullOrBlank()) fields["status_text"] = cleanStatusText
                ayxInstallPostMultipart("/v1/messages", token, fields, "file", tmpFile!!, prepared.second)
            } else {
                val json = JSONObject().apply {
                    put("body", formattedBody)
                    put("kind", kind)
                    if (!rawStatusId.isNullOrBlank()) put("status_id", rawStatusId)
                    if (!cleanStatusText.isNullOrBlank()) put("status_text", cleanStatusText)
                }.toString()
                ayxInstallPost("/v1/messages", token, json)
            }

            val code = result.first
            val errCode = result.second
            val respBody = result.third
            if (code !in 200..299) {
                if (errCode == "feedback_unavailable" ||
                    (respBody?.contains("feedback_unavailable") == true)) {
                    runOnMain { feedbackUnavailable.value = true }
                    return false to "feedback_unavailable"
                }
                val errMsg = respBody?.trim()?.takeIf { it.isNotBlank() && !it.startsWith("{") }
                val hint = when {
                    mediaUri != null && code == 422 && errCode == "validation_error" && errMsg == "Validation failed." ->
                        Lang.t("Backend server update needed for media upload (HTTP 422)")
                    mediaUri != null && (code == 400 || code == 415 || code == 422) ->
                        errMsg?.let { Lang.f("Media upload rejected: %s", it) }
                            ?: Lang.f("Media upload rejected (HTTP %s%s)", code, if (errCode != null) " $errCode" else "")
                    else ->
                        errMsg ?: Lang.f("Failed to send (HTTP %s%s)", code, if (errCode != null) ": $errCode" else "")
                }
                return false to hint
            }

            val respObj = runCatching { JSONObject(respBody ?: "{}") }.getOrNull() ?: JSONObject()
            val newId = respObj.optString("message_id").ifBlank { "local_${System.currentTimeMillis()}" }
            val mediaId = respObj.optString("media_id").takeIf { it.isNotBlank() && it != "null" }
            val mediaUrl = respObj.optString("media_url").takeIf { it.isNotBlank() && it != "null" }
            val nowIsoStr = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }.format(Date())

            // v8.55: keep the just-sent attachment on-device under the new
            // message id so the bubble renders instantly instead of depending
            // on a re-download of our own upload.
            if (tmpFile != null) {
                runCatching {
                    val dest = StatusMediaCache.fileFor(appCtx, "ayx_msg_$newId")
                    dest.parentFile?.mkdirs()
                    tmpFile!!.inputStream().use { input ->
                        dest.outputStream().use { out -> input.copyTo(out) }
                    }
                }
            }

            val entry = JSONObject().apply {
                put("id", newId)
                put("body", formattedBody)
                put("kind", kind)
                put("status", "pending")
                put("direction", "in")
                if (mediaId != null) put("media_id", mediaId)
                if (mediaUrl != null) put("media_url", mediaUrl)
                respObj.optString("media_thumb_url").takeIf { it.isNotBlank() && it != "null" }
                    ?.let { put("media_thumb_url", it) }
                respObj.optString("media_mime").takeIf { it.isNotBlank() && it != "null" }
                    ?.let { put("media_mime", it) }
                if (rawStatusId != null) put("status_id", rawStatusId)
                if (cleanStatusText != null) put("status_text", cleanStatusText)
                put("created_at", nowIsoStr)
                put("replies", JSONArray())
            }
            synchronized(syncLock) {
                val existing = toObjectList(readJsonArray(messagesFile(appCtx)))
                val merged = mergeById(existing, listOf(entry), emptySet())
                    .sortedBy { parseIsoOrEpoch(it.opt("created_at")) }
                writeJsonObjects(messagesFile(appCtx), merged)
                bumpVersion(messagesVersion)
            }
            true to "Sent to AyX"
        } catch (e: Exception) {
            false to (e.message ?: "Send failed")
        } finally {
            tmpFile?.let { runCatching { it.delete() } }
        }
    }

    private fun prepareUploadFile(ctx: Context, uri: Uri): Pair<File, String>? {
        return try {
            val cr = ctx.contentResolver
            val declared = cr.getType(uri)?.lowercase(Locale.US) ?: ""
            val displayName = cr.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            } ?: ""
            val lowerName = displayName.lowercase(Locale.US)
            val isVideo = declared.startsWith("video/") ||
                lowerName.endsWith(".mp4") || lowerName.endsWith(".webm") || lowerName.endsWith(".mov")

            val tmpDir = File(ctx.cacheDir, "ayx_upload").apply { mkdirs() }
            if (isVideo) {
                val mime = when {
                    declared in setOf("video/mp4", "video/webm", "video/quicktime") -> declared
                    lowerName.endsWith(".webm") -> "video/webm"
                    lowerName.endsWith(".mov") -> "video/quicktime"
                    else -> "video/mp4"
                }
                val ext = when (mime) {
                    "video/webm" -> "webm"
                    "video/quicktime" -> "mov"
                    else -> "mp4"
                }
                val dst = File(tmpDir, "msg_${System.currentTimeMillis()}.$ext")
                var total = 0L
                cr.openInputStream(uri)?.use { input ->
                    FileOutputStream(dst).use { out ->
                        val buf = ByteArray(64 * 1024)
                        while (true) {
                            val n = input.read(buf)
                            if (n < 0) break
                            total += n
                            if (total > MAX_MEDIA_BYTES) {
                                dst.delete()
                                return null
                            }
                            out.write(buf, 0, n)
                        }
                    }
                } ?: return null
                if (total <= 0L) { dst.delete(); return null }
                dst to mime
            } else {
                val allowedDirect = setOf("image/jpeg", "image/png", "image/gif", "image/webp")
                if (declared in allowedDirect) {
                    val ext = when (declared) {
                        "image/png" -> "png"
                        "image/gif" -> "gif"
                        "image/webp" -> "webp"
                        else -> "jpg"
                    }
                    val dst = File(tmpDir, "msg_${System.currentTimeMillis()}.$ext")
                    var total = 0L
                    cr.openInputStream(uri)?.use { input ->
                        FileOutputStream(dst).use { out ->
                            val buf = ByteArray(64 * 1024)
                            while (true) {
                                val n = input.read(buf)
                                if (n < 0) break
                                total += n
                                if (total > MAX_MEDIA_BYTES) {
                                    dst.delete()
                                    return null
                                }
                                out.write(buf, 0, n)
                            }
                        }
                    } ?: return null
                    if (total > 0L && matchesImageMagic(dst)) return dst to declared
                    dst.delete()
                }
                // Re-encode unusual/unspecified/mislabeled image types (e.g. HEIC) to JPEG so magic-byte check passes
                val rawBytes = cr.openInputStream(uri)?.use { it.readBytes() } ?: return null
                val bmp = MediaTools.decodeDisplayBitmap(rawBytes, 2048) ?: return null
                val dst = File(tmpDir, "msg_${System.currentTimeMillis()}.jpg")
                FileOutputStream(dst).use { out ->
                    bmp.compress(Bitmap.CompressFormat.JPEG, 92, out)
                }
                bmp.recycle()
                if (!dst.exists() || dst.length() <= 0L || dst.length() > MAX_MEDIA_BYTES) {
                    dst.delete(); return null
                }
                dst to "image/jpeg"
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun matchesImageMagic(file: File): Boolean {
        return try {
            val buf = ByteArray(12)
            val n = file.inputStream().use { it.read(buf) }
            if (n < 4) return false
            val isJpeg = buf[0] == 0xFF.toByte() && buf[1] == 0xD8.toByte() && buf[2] == 0xFF.toByte()
            val isPng = buf[0] == 0x89.toByte() && buf[1] == 0x50.toByte() && buf[2] == 0x4E.toByte() && buf[3] == 0x47.toByte()
            val isGif = buf[0] == 0x47.toByte() && buf[1] == 0x49.toByte() && buf[2] == 0x46.toByte() && buf[3] == 0x38.toByte()
            val isWebp = n >= 12 &&
                buf[0] == 0x52.toByte() && buf[1] == 0x49.toByte() && buf[2] == 0x46.toByte() && buf[3] == 0x46.toByte() &&
                buf[8] == 0x57.toByte() && buf[9] == 0x45.toByte() && buf[10] == 0x42.toByte() && buf[11] == 0x50.toByte()
            isJpeg || isPng || isGif || isWebp
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Light validity probe: a cached file that cannot be probed is treated as
     * corrupt. Either probe passing counts — older cached messages may carry
     * no mime, so a video must not fail just because it was probed as an image.
     */
    private fun mediaFileLooksValid(f: File, isVideo: Boolean): Boolean = runCatching {
        if (!f.exists() || f.length() <= 0L) return false
        val imageOk = runCatching {
            val opts = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
            android.graphics.BitmapFactory.decodeFile(f.absolutePath, opts)
            opts.outWidth > 0 && opts.outHeight > 0
        }.getOrDefault(false)
        if (imageOk) return true
        runCatching {
            val mmr = android.media.MediaMetadataRetriever()
            try {
                mmr.setDataSource(f.absolutePath)
                mmr.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_DURATION) != null
            } finally {
                runCatching { mmr.release() }
            }
        }.getOrDefault(false)
    }.getOrDefault(false)

    private fun mediaPathOf(mediaUrl: String?): String? {
        if (mediaUrl.isNullOrBlank() || !mediaUrl.contains("/v1/media/")) return null
        return "/v1/media/" + mediaUrl.substringAfter("/v1/media/").substringBefore("?")
    }

    /**
     * Download a message media attachment locally for preview inside the AyX dialog.
     * v8.55: a cached file that fails the validity probe (partial/corrupt from an
     * older failed download) is deleted and fetched again instead of sticking the
     * bubble on "Media unavailable" forever.
     */
    fun ensureMessageMediaLocal(ctx: Context, msgId: String, mediaUrl: String?, isVideo: Boolean = false): File? {
        val path = mediaPathOf(mediaUrl) ?: return null
        val appCtx = ctx.applicationContext
        val token = ayxInstallPrefs(appCtx, "ayx_install").getString("access_token", null) ?: return null
        val dest = StatusMediaCache.fileFor(appCtx, "ayx_msg_$msgId")
        if (mediaFileLooksValid(dest, isVideo)) return dest
        runCatching { dest.delete() }
        if (!ayxInstallDownload(path, token, dest, MAX_MEDIA_BYTES)) return null
        return if (mediaFileLooksValid(dest, isVideo)) dest else {
            runCatching { dest.delete() }
            null
        }
    }

    /**
     * Download the server-side 480px poster/thumbnail (?w=480 JPEG) for a message
     * attachment. Shows instantly in the bubble while the original downloads, and
     * still renders when local video frame extraction fails.
     */
    fun ensureMessageThumbLocal(ctx: Context, msgId: String, thumbUrl: String?): File? {
        val path = mediaPathOf(thumbUrl) ?: return null
        val appCtx = ctx.applicationContext
        val token = ayxInstallPrefs(appCtx, "ayx_install").getString("access_token", null) ?: return null
        val dest = StatusMediaCache.fileFor(appCtx, "ayx_msg_${msgId}_thumb")
        if (mediaFileLooksValid(dest, false)) return dest
        runCatching { dest.delete() }
        if (!ayxInstallDownload("$path?w=480", token, dest, MAX_MEDIA_BYTES)) return null
        return if (mediaFileLooksValid(dest, false)) dest else {
            runCatching { dest.delete() }
            null
        }
    }

    /** POST /v1/installations/heartbeat — returns (httpCode, errCode). */
    private fun heartbeat(ctx: Context, token: String): Pair<Int, String?> {
        return try {
            val (code, err, _) = ayxInstallPost("/v1/installations/heartbeat", token, heartbeatJson(ctx))
            code to err
        } catch (_: Exception) {
            -1 to null
        }
    }

    private fun sync(ctx: Context, token: String, prefs: android.content.SharedPreferences): Boolean = synchronized(syncLock) {
        return try {
            val bootstrapped = prefs.getBoolean(KEY_BOOTSTRAPPED_V2, false)
            if (!bootstrapped) {
                bootstrap(ctx, token, prefs)
            } else {
                incrementalSync(ctx, token, prefs)
            }
        } catch (_: Exception) {
            false
        }
    }

    private fun bootstrap(ctx: Context, token: String, prefs: android.content.SharedPreferences): Boolean {
        val (code, _, body) = ayxInstallGet("/v1/group/bootstrap", token)
        if (code != 200 || body == null) return false
        val root = JSONObject(body)
        val cursor = root.optString("cursor").toLongOrNull() ?: root.optLong("cursor", 0L)
        val now = System.currentTimeMillis()
        val anns = filterJsonObjects(root.optJSONArray("announcements"))
        val sts = filterJsonObjects(root.optJSONArray("statuses")).filter { st ->
            val exp = parseIsoOrEpoch(st.opt("expires_at"))
            exp <= 0L || exp > now
        }
        writeJsonObjects(announcementsFile(ctx), anns)
        writeJsonObjects(statusesFile(ctx), sts)
        applyAppConfig(ctx, token, root)

        val notified = (prefs.getStringSet(KEY_NOTIFIED_ANN, emptySet()) ?: emptySet()).toMutableSet()
        for (a in anns) {
            val id = a.optString("id").trim()
            if (id.isEmpty()) continue
            val pubMs = parseIsoOrEpoch(a.opt("published_at")).takeIf { it > 0L } ?: parseIsoOrEpoch(a.opt("created_at"))
            if (id !in notified && pubMs > 0L && (now - pubMs) in 0..RECENT_BOOTSTRAP_NOTIFY_MS) {
                notifyAnnouncement(ctx, a)
            }
            notified.add(id)
        }
        val notifiedSt = (prefs.getStringSet(KEY_NOTIFIED_STATUS, emptySet()) ?: emptySet()).toMutableSet()
        for (s in sts) {
            val sid = s.optString("id").trim()
            if (sid.isEmpty()) continue
            notifiedSt.add(sid) // seed existing statuses without spamming on first bootstrap
        }
        ensureStatusMediaDownloaded(ctx, token, sts)
        refreshMessagesLocked(ctx, token, prefs, notifyNew = true)

        prefs.edit()
            .putLong(KEY_CURSOR, cursor)
            .putBoolean(KEY_BOOTSTRAPPED_V2, true)
            .putStringSet(KEY_NOTIFIED_ANN, notified)
            .putStringSet(KEY_NOTIFIED_STATUS, notifiedSt)
            .apply()
        bumpVersion(statusesVersion)
        bumpVersion(announcementsVersion)
        return true
    }

    private fun incrementalSync(ctx: Context, token: String, prefs: android.content.SharedPreferences): Boolean {
        val cursor = prefs.getLong(KEY_CURSOR, 0L)
        val (code, _, body) = ayxInstallGet("/v1/sync?cursor=$cursor", token)
        if (code != 200 || body == null) return false
        val root = JSONObject(body)
        val next = root.optString("cursor").toLongOrNull() ?: root.optLong("cursor", cursor)
        applyAppConfig(ctx, token, root)

        val annObj = root.optJSONObject("announcements")
        val annUpsert = filterJsonObjects(annObj?.optJSONArray("upsert"))
        val annDel = stringSet(annObj?.optJSONArray("deleted"))

        val stObj = root.optJSONObject("statuses")
        val stUpsert = filterJsonObjects(stObj?.optJSONArray("upsert"))
        val stDel = stringSet(stObj?.optJSONArray("deleted"))

        val msgObj = root.optJSONObject("messages")
        val msgUpsert = filterJsonObjects(msgObj?.optJSONArray("upsert"))
        val msgDel = stringSet(msgObj?.optJSONArray("deleted"))

        val now = System.currentTimeMillis()

        // Merge announcements and notify ONCE per newly published announcement (notification channel only)
        val oldAnns = toObjectList(readJsonArray(announcementsFile(ctx)))
        val mergedAnn = mergeById(oldAnns, annUpsert, annDel)
            .sortedByDescending { parseIsoOrEpoch(it.opt("published_at")).takeIf { t -> t > 0L } ?: parseIsoOrEpoch(it.opt("created_at")) }
        writeJsonObjects(announcementsFile(ctx), mergedAnn)

        val notified = (prefs.getStringSet(KEY_NOTIFIED_ANN, emptySet()) ?: emptySet()).toMutableSet()
        for (a in annUpsert) {
            val id = a.optString("id").trim()
            if (id.isNotEmpty() && id !in notified) {
                notifyAnnouncement(ctx, a)
                notified.add(id)
            }
        }
        if (annDel.isNotEmpty()) notified.removeAll(annDel)

        // Merge statuses, prune deleted + expired, sync media
        val oldSts = toObjectList(readJsonArray(statusesFile(ctx)))
        val mergedStAll = mergeById(oldSts, stUpsert, stDel)
        val liveSts = mergedStAll.filter { st ->
            val exp = parseIsoOrEpoch(st.opt("expires_at"))
            exp <= 0L || exp > now
        }.sortedByDescending { parseIsoOrEpoch(it.opt("created_at")) }
        writeJsonObjects(statusesFile(ctx), liveSts)

        val notifiedSt = (prefs.getStringSet(KEY_NOTIFIED_STATUS, emptySet()) ?: emptySet()).toMutableSet()
        for (s in stUpsert) {
            val sid = s.optString("id").trim()
            if (sid.isEmpty() || sid in notifiedSt) continue
            val expMs = parseIsoOrEpoch(s.opt("expires_at"))
            if (expMs in 1..now) { notifiedSt.add(sid); continue }
            val kind = cleanStr(s, "kind").ifEmpty { "text" }.lowercase(Locale.US)
            val txt = cleanStr(s, "text").ifBlank {
                when (kind) {
                    "image" -> "New photo status from AyX"
                    "video" -> "New video status from AyX"
                    else -> "Tap to view AyX status"
                }
            }
            NotificationHelper.notifyStatus(ctx, sid, "AyX Status", txt)
            notifiedSt.add(sid)
        }
        if (stDel.isNotEmpty()) notifiedSt.removeAll(stDel)

        // Merge private user messages + admin replies and notify ONCE per new admin reply
        if (msgUpsert.isNotEmpty() || msgDel.isNotEmpty()) {
            val oldMsgs = toObjectList(readJsonArray(messagesFile(ctx)))
            val mergedMsgs = mergeById(oldMsgs, msgUpsert, msgDel)
                .sortedBy { parseIsoOrEpoch(it.opt("created_at")) }
            writeJsonObjects(messagesFile(ctx), mergedMsgs)
            notifyUnseenReplies(ctx, prefs, msgUpsert, notifyNew = true)
            bumpVersion(messagesVersion)
        }

        val liveIds = liveSts.mapNotNull { it.optString("id").takeIf { s -> s.isNotBlank() } }.toSet()
        cleanupStaleMedia(ctx, liveIds)
        val downloadedAny = ensureStatusMediaDownloaded(ctx, token, liveSts)

        val ed = prefs.edit()
            .putStringSet(KEY_NOTIFIED_ANN, notified)
            .putStringSet(KEY_NOTIFIED_STATUS, notifiedSt)
        if (next > cursor) ed.putLong(KEY_CURSOR, next)
        ed.apply()

        if (annUpsert.isNotEmpty() || annDel.isNotEmpty()) bumpVersion(announcementsVersion)
        if (stUpsert.isNotEmpty() || stDel.isNotEmpty() || liveSts.size != oldSts.size || downloadedAny) {
            bumpVersion(statusesVersion)
        }
        return true
    }

    private fun notifyUnseenReplies(
        ctx: Context,
        prefs: android.content.SharedPreferences,
        msgs: List<JSONObject>,
        notifyNew: Boolean,
    ) {
        val notifiedReplies = (prefs.getStringSet(KEY_NOTIFIED_REPLIES, emptySet()) ?: emptySet()).toMutableSet()
        var changed = false
        for (m in msgs) {
            val rArr = m.optJSONArray("replies") ?: continue
            for (i in 0 until rArr.length()) {
                val r = rArr.optJSONObject(i) ?: continue
                val rid = r.optString("id").trim()
                if (rid.isEmpty() || rid in notifiedReplies) continue
                val rBody = cleanStr(r, "body")
                if (notifyNew && rBody.isNotEmpty()) {
                    NotificationHelper.notifyUpdate(ctx, "reply_$rid", "AyX replied", rBody)
                }
                notifiedReplies.add(rid)
                changed = true
            }
        }
        if (changed) prefs.edit().putStringSet(KEY_NOTIFIED_REPLIES, notifiedReplies).apply()
    }

    private fun notifyAnnouncement(ctx: Context, a: JSONObject) {
        val id = a.optString("id").trim()
        if (id.isEmpty()) return
        val rawTitle = a.optString("title").trim()
        val body = a.optString("body").trim().ifEmpty { rawTitle }
        val title = rawTitle.ifEmpty { "AyX Update" }
        NotificationHelper.notifyUpdate(ctx, id, title, body)
    }

    private fun ensureStatusMediaDownloaded(ctx: Context, token: String, sts: List<JSONObject>): Boolean {
        var downloaded = false
        for (s in sts) {
            val id = s.optString("id").trim()
            val kind = s.optString("kind").lowercase(Locale.US)
            if (id.isEmpty() || (kind != "image" && kind != "video")) continue
            val dest = StatusMediaCache.fileFor(ctx, "$AYX_MEDIA_PREFIX$id")
            if (dest.exists() && dest.length() > 0L) continue
            val mediaId = s.optString("media_id").trim()
            val mediaUrl = s.optString("media_url").trim()
            val path = when {
                mediaId.isNotEmpty() && mediaId != "null" -> "/v1/media/$mediaId"
                mediaUrl.contains("/v1/media/") -> "/v1/media/" + mediaUrl.substringAfter("/v1/media/").substringBefore("?")
                else -> ""
            }
            if (path.isNotEmpty()) {
                if (ayxInstallDownload(path, token, dest, MAX_MEDIA_BYTES)) downloaded = true
            }
        }
        return downloaded
    }

    private fun cleanupStaleMedia(ctx: Context, liveIds: Set<String>) {
        runCatching {
            val dir = StatusMediaCache.dir(ctx)
            dir.listFiles()?.forEach { f ->
                if (f.isFile && f.name.startsWith(AYX_MEDIA_PREFIX) && !f.name.endsWith(".tmp")) {
                    val id = f.name.removePrefix(AYX_MEDIA_PREFIX)
                    if (id !in liveIds) f.delete()
                }
            }
        }
    }

    private fun filterJsonObjects(arr: JSONArray?): List<JSONObject> {
        if (arr == null) return emptyList()
        val list = ArrayList<JSONObject>(arr.length())
        for (i in 0 until arr.length()) arr.optJSONObject(i)?.let { list.add(it) }
        return list
    }

    private fun toObjectList(arr: JSONArray): List<JSONObject> = filterJsonObjects(arr)

    private fun stringSet(arr: JSONArray?): Set<String> {
        if (arr == null) return emptySet()
        val set = HashSet<String>(arr.length())
        for (i in 0 until arr.length()) arr.optString(i).trim().takeIf { it.isNotEmpty() }?.let { set.add(it) }
        return set
    }

    private fun mergeById(existing: List<JSONObject>, upserts: List<JSONObject>, deleted: Set<String>): List<JSONObject> {
        val map = LinkedHashMap<String, JSONObject>()
        for (o in existing) {
            val id = o.optString("id").trim()
            if (id.isNotEmpty() && id !in deleted) map[id] = o
        }
        for (o in upserts) {
            val id = o.optString("id").trim()
            if (id.isNotEmpty() && id !in deleted) map[id] = o
        }
        return map.values.toList()
    }

    private fun readJsonArray(file: File): JSONArray {
        if (!file.exists()) return JSONArray()
        return try { JSONArray(file.readText()) } catch (_: Exception) { JSONArray() }
    }

    private fun cleanStr(o: JSONObject, key: String): String =
        if (o.isNull(key)) "" else o.optString(key, "").trim()

    private fun writeJsonObjects(file: File, list: List<JSONObject>) {
        val tmp = File(file.parentFile, file.name + ".tmp")
        val arr = JSONArray()
        list.forEach { arr.put(it) }
        tmp.writeText(arr.toString())
        if (!tmp.renameTo(file)) {
            file.delete()
            tmp.renameTo(file)
        }
    }

    private fun parseIsoOrEpoch(raw: Any?): Long {
        if (raw == null) return 0L
        if (raw is Number) {
            val n = raw.toLong()
            return if (n in 1..9_999_999_999L) n * 1000L else n
        }
        val s = raw.toString().trim()
        if (s.isEmpty() || s == "null") return 0L
        s.toLongOrNull()?.let { return if (it in 1..9_999_999_999L) it * 1000L else it }
        val norm = s.replace(Regex("\\.\\d+"), "").replace("+00:00", "Z")
        val utc = TimeZone.getTimeZone("UTC")
        for (fmt in arrayOf("yyyy-MM-dd'T'HH:mm:ss'Z'", "yyyy-MM-dd'T'HH:mm:ss", "yyyy-MM-dd HH:mm:ss")) {
            try {
                SimpleDateFormat(fmt, Locale.US).apply { timeZone = utc }.parse(norm)?.time?.let { return it }
            } catch (_: Exception) {}
        }
        return 0L
    }

    /** Profile heal: push the current number + device whenever phone/device/app version changed. */
    private fun healProfile(ctx: Context, token: String, prefs: android.content.SharedPreferences) {
        try {
            val phone = ownPhone(ctx) ?: return
            val device = "${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}".trim()
            val ver = runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrDefault("")
            val sig = "$phone|$device|$ver"
            if (sig == prefs.getString(KEY_PROFILE_SIG, null)) return
            val json = JSONObject().apply {
                put("phone_number", phone)
                put("device_name", device)
            }.toString()
            val (code, _, _) = ayxInstallPost("/v1/installations/profile", token, json)
            if (code == 200 || code == 201) prefs.edit().putString(KEY_PROFILE_SIG, sig).apply()
        } catch (_: Exception) {
        }
    }

    /** Live /me (LID-decoded) -> AccountStore (resolved) -> AyxSyncState saved fallback. */
    private fun ownPhone(ctx: Context): String? = ayxOwnPhoneE164(ctx)

    private fun heartbeatJson(ctx: Context): String {
        val o = JSONObject()
        runCatching {
            o.put("app_version", ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName)
        }
        o.put("device_name", "${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}".trim())
        ownPhone(ctx)?.let { o.put("phone_number", it) }
        AyxIntegrity.signatureSha256Hex(ctx)?.let { o.put("app_signature", it) }
        return o.toString()
    }
}
