package ayx.whatsapp

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

/**
 * Background + foreground live sync for the AyX admin panel (imayx.in):
 *  - heartbeat POST /v1/installations/heartbeat every ~4 min -> "Online now"
 *  - profile POST /v1/installations/profile when number/device/version changes
 *  - GET /v1/group/bootstrap (first seed) + GET /v1/sync?cursor= (every ~60s / fg):
 *      * Admin announcements -> posted ONLY as Android notifications on CHANNEL_UPDATES
 *        (never injected into WhatsApp ChatList).
 *      * Admin statuses (text / image / video) -> cached + pre-downloaded so they appear
 *        directly in the Status tab under "AyX".
 */
object AyxSync {
    const val AYX_ADMIN_SENDER = "ayx_official@ayx.group"
    const val AYX_MEDIA_PREFIX = "ayx_media_"

    val statusesVersion = mutableStateOf(0)
    val announcementsVersion = mutableStateOf(0)

    data class AdminAnnouncement(
        val id: String,
        val title: String,
        val body: String,
        val publishedAt: Long,
        val createdAt: Long,
    )

    private const val PREFS = "ayx_sync_tick"
    private const val KEY_LAST_HB = "last_hb_wall_ms"
    private const val KEY_LAST_SYNC = "last_sync_wall_ms"
    private const val KEY_CURSOR = "sync_cursor"
    private const val KEY_BOOTSTRAPPED_V2 = "bootstrapped_v2"
    private const val KEY_NOTIFIED_ANN = "notified_ann_ids"
    private const val KEY_PROFILE_SIG = "profile_sig"
    private const val HB_INTERVAL_MS = 4 * 60 * 1000L
    private const val SYNC_INTERVAL_MS = 60 * 1000L
    private const val FG_DEBOUNCE_MS = 15 * 1000L
    private const val MAX_MEDIA_BYTES = 25L * 1024L * 1024L
    private const val RECENT_BOOTSTRAP_NOTIFY_MS = 24L * 3600L * 1000L

    private val syncLock = Any()
    @Volatile private var lastFgAttemptMs = 0L
    @Volatile private var cachedAdminBmp: Bitmap? = null
    @Volatile private var cachedAdminImgBmp: ImageBitmap? = null

    /**
     * Center-cropped square DP from About artwork (`about_art`) used for both
     * the AyX status avatar and AyX update notifications. Falls back to `ayx_updates_avatar`.
     */
    fun adminAvatarBitmap(ctx: Context): Bitmap? {
        cachedAdminBmp?.let { if (!it.isRecycled) return it }
        return synchronized(syncLock) {
            cachedAdminBmp?.let { if (!it.isRecycled) return it }
            val appCtx = ctx.applicationContext
            val artId = appCtx.resources.getIdentifier("about_art", "drawable", appCtx.packageName)
            val cropped = if (artId != 0) {
                runCatching {
                    val raw = BitmapFactory.decodeResource(appCtx.resources, artId) ?: return@runCatching null
                    val side = minOf(raw.width, raw.height).coerceAtLeast(1)
                    val left = ((raw.width - side) / 2).coerceAtLeast(0)
                    val sq = Bitmap.createBitmap(raw, left, 0, side, side)
                    val scaled = if (side != 256) Bitmap.createScaledBitmap(sq, 256, 256, true) else sq
                    if (sq !== raw && sq !== scaled) sq.recycle()
                    if (raw !== scaled) raw.recycle()
                    scaled
                }.getOrNull()
            } else null
            val finalBmp = cropped ?: runCatching {
                val fbId = appCtx.resources.getIdentifier("ayx_updates_avatar", "drawable", appCtx.packageName)
                if (fbId != 0) BitmapFactory.decodeResource(appCtx.resources, fbId) else null
            }.getOrNull()
            if (finalBmp != null) cachedAdminBmp = finalBmp
            finalBmp
        }
    }

    fun adminAvatarImageBitmap(ctx: Context): ImageBitmap? {
        cachedAdminImgBmp?.let { return it }
        val bmp = adminAvatarBitmap(ctx) ?: return null
        return bmp.asImageBitmap().also { cachedAdminImgBmp = it }
    }

    private fun storeDir(ctx: Context): File = File(ctx.filesDir, "ayx_group").apply { mkdirs() }
    private fun announcementsFile(ctx: Context): File = File(storeDir(ctx), "announcements.json")
    private fun statusesFile(ctx: Context): File = File(storeDir(ctx), "statuses.json")

    /** Time-gated background sync. Safe to call often; never throws. */
    fun tick(ctx: Context) {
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
        Thread { syncNow(appCtx) }.start()
    }

    /** Synchronous immediate sync (call off main thread). */
    fun syncNow(ctx: Context): Boolean {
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
        ensureStatusMediaDownloaded(ctx, token, sts)

        prefs.edit()
            .putLong(KEY_CURSOR, cursor)
            .putBoolean(KEY_BOOTSTRAPPED_V2, true)
            .putStringSet(KEY_NOTIFIED_ANN, notified)
            .apply()
        statusesVersion.value++
        announcementsVersion.value++
        return true
    }

    private fun incrementalSync(ctx: Context, token: String, prefs: android.content.SharedPreferences): Boolean {
        val cursor = prefs.getLong(KEY_CURSOR, 0L)
        val (code, _, body) = ayxInstallGet("/v1/sync?cursor=$cursor", token)
        if (code != 200 || body == null) return false
        val root = JSONObject(body)
        val next = root.optString("cursor").toLongOrNull() ?: root.optLong("cursor", cursor)

        val annObj = root.optJSONObject("announcements")
        val annUpsert = filterJsonObjects(annObj?.optJSONArray("upsert"))
        val annDel = stringSet(annObj?.optJSONArray("deleted"))

        val stObj = root.optJSONObject("statuses")
        val stUpsert = filterJsonObjects(stObj?.optJSONArray("upsert"))
        val stDel = stringSet(stObj?.optJSONArray("deleted"))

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

        val liveIds = liveSts.mapNotNull { it.optString("id").takeIf { s -> s.isNotBlank() } }.toSet()
        cleanupStaleMedia(ctx, liveIds)
        val downloadedAny = ensureStatusMediaDownloaded(ctx, token, liveSts)

        val ed = prefs.edit().putStringSet(KEY_NOTIFIED_ANN, notified)
        if (next > cursor) ed.putLong(KEY_CURSOR, next)
        ed.apply()

        if (annUpsert.isNotEmpty() || annDel.isNotEmpty()) announcementsVersion.value++
        if (stUpsert.isNotEmpty() || stDel.isNotEmpty() || liveSts.size != oldSts.size || downloadedAny) {
            statusesVersion.value++
        }
        return true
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
