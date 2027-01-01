package ayx.whatsapp

import android.content.Context
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import javax.net.ssl.HttpsURLConnection

/**
 * Remote WhatsApp gateway hot-config fetcher (fail-open, SPKI-pinned) with
 * per-user targeted gateway update support pushed from the Admin Panel.
 *
 * Fetches non-executable JSON tuning parameters from:
 *   GET https://imayx.in/v1/gateway-config?install_id=<id>
 *
 * Also accepts targeted updates delivered via /v1/sync -> "gateway_update".
 */
object AyxGatewayConfig {
    private const val PREFS = "ayx_gateway_remote_cfg"
    private const val KEY_JSON = "last_json"
    private const val KEY_APPLIED_VER = "applied_ver"
    private const val KEY_PENDING_JSON = "pending_json"
    private const val KEY_LAST_CHECK = "last_check_ms"
    // 60s gap: pehle 15-min tha, isliye backend 403-fix push ke baad app
    // reopen karne par bhi config phone tak nahi gaya (remoteConfigVer 0).
    private const val MIN_CHECK_GAP_MS = 60L * 1000L

    data class PendingGatewayUpdate(
        val configVersion: Int,
        val note: String,
        val waVersionLabel: String,
        val targetInstall: String,
        val jsonRaw: String,
        val receivedAtMs: Long,
    )

    val pendingUpdate = mutableStateOf<PendingGatewayUpdate?>(null)
    val dismissedDialogVersion = mutableIntStateOf(-1)
    val applying = mutableStateOf(false)

    @Volatile
    private var lastAttemptMs: Long = 0L

    fun init(ctx: Context) {
        val prefs = ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_PENDING_JSON, null) ?: return
        val parsed = runCatching { JSONObject(raw) }.getOrNull() ?: return
        val ver = parsed.optInt("configVersion", -1)
        val applied = prefs.getInt(KEY_APPLIED_VER, -1)
        if (ver > applied) {
            pendingUpdate.value = toPending(parsed)
        } else {
            prefs.edit().remove(KEY_PENDING_JSON).apply()
            pendingUpdate.value = null
        }
    }

    fun cached(ctx: Context): JSONObject? = runCatching {
        val s = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_JSON, null) ?: return null
        JSONObject(s)
    }.getOrNull()

    fun dismissDialog() {
        val cur = pendingUpdate.value ?: return
        dismissedDialogVersion.intValue = cur.configVersion
    }

    private fun toPending(o: JSONObject): PendingGatewayUpdate {
        val ver = o.optInt("configVersion", 0)
        val note = o.optString("note", "").trim()
        val waArr = o.optJSONArray("waVersion")
        val waStr = if (waArr != null && waArr.length() == 3) {
            "${waArr.optInt(0)}.${waArr.optInt(1)}.${waArr.optInt(2)}"
        } else ""
        val target = o.optString("target_install", "").ifBlank { o.optString("targetInstall", "") }.trim()
        val ts = o.optLong("receivedAtMs", System.currentTimeMillis())
        return PendingGatewayUpdate(ver, note, waStr, target, o.toString(), ts)
    }

    private fun matchesThisInstall(ctx: Context, o: JSONObject): Boolean {
        val target = o.optString("target_install", "")
            .ifBlank { o.optString("targetInstall", "") }
            .ifBlank { o.optString("installation_id", "") }
            .trim()
        if (target.isEmpty() || target.equals("all", ignoreCase = true)) return true
        val myId = AyxSync.audienceInstallationId(ctx)
        return myId.isNotEmpty() && myId.equals(target, ignoreCase = true)
    }

    /**
     * Records a targeted gateway update delivered by /v1/sync or /v1/group/bootstrap.
     * Shows the dialog AND "Update pending" in Settings -> Updates until user applies it.
     */
    fun setPendingFromSync(ctx: Context, rawObj: JSONObject): Boolean {
        val appCtx = ctx.applicationContext
        if (!matchesThisInstall(appCtx, rawObj)) return false
        val valid = sanitize(rawObj) ?: return false
        val ver = valid.optInt("configVersion", -1)
        if (ver < 0) return false
        val prefs = appCtx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val applied = prefs.getInt(KEY_APPLIED_VER, -1)
        val curPendingVer = pendingUpdate.value?.configVersion ?: -1
        if (ver <= applied) return false
        valid.put("receivedAtMs", System.currentTimeMillis())
        val target = rawObj.optString("target_install", "")
            .ifBlank { rawObj.optString("targetInstall", "") }.trim()
        if (target.isNotEmpty()) valid.put("target_install", target)
        prefs.edit().putString(KEY_PENDING_JSON, valid.toString()).apply()
        val info = toPending(valid)
        AyxSync.runOnMain {
            pendingUpdate.value = info
            if (ver != curPendingVer) dismissedDialogVersion.intValue = -1
        }
        if (ver != curPendingVer) {
            NotificationHelper.notifyGatewayUpdate(appCtx, ver, info.note)
        }
        return true
    }

    /**
     * Applies the pending targeted gateway update to the local Node gateway and reconnects.
     * Call on Dispatchers.IO.
     */
    fun applyPending(ctx: Context, port: Int = GatewayClient.activePort): Boolean {
        val appCtx = ctx.applicationContext
        val pend = pendingUpdate.value ?: return false
        val valid = runCatching { JSONObject(pend.jsonRaw) }.getOrNull()?.let { sanitize(it) } ?: return false
        AyxSync.runOnMain { applying.value = true }
        return try {
            val ok = pushToLocalNode(valid, port)
            if (ok) {
                appCtx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                    .putString(KEY_JSON, valid.toString())
                    .putInt(KEY_APPLIED_VER, pend.configVersion)
                    .remove(KEY_PENDING_JSON)
                    .apply()
                AyxSync.runOnMain {
                    pendingUpdate.value = null
                    dismissedDialogVersion.intValue = -1
                }
            }
            ok
        } finally {
            AyxSync.runOnMain { applying.value = false }
        }
    }

    /**
     * Blocking fetch + push (or queue targeted pending update) to the active local gateway.
     * Call on Dispatchers.IO. Never throws.
     */
    fun sync(ctx: Context, force: Boolean = false, port: Int = GatewayClient.activePort): Boolean {
        val appCtx = ctx.applicationContext
        val now = System.currentTimeMillis()
        val prefs = appCtx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (!force && (now - lastAttemptMs < MIN_CHECK_GAP_MS || now - prefs.getLong(KEY_LAST_CHECK, 0L) < MIN_CHECK_GAP_MS)) {
            return false
        }
        lastAttemptMs = now
        prefs.edit().putLong(KEY_LAST_CHECK, now).apply()

        val remote = fetchRemote(appCtx) ?: return cached(appCtx)?.let { pushToLocalNode(it, port) } ?: false
        if (!matchesThisInstall(appCtx, remote)) return false
        val valid = sanitize(remote) ?: return false
        val ver = valid.optInt("configVersion", -1)
        val applied = prefs.getInt(KEY_APPLIED_VER, -1)
        val hasTarget = remote.optString("target_install", "")
            .ifBlank { remote.optString("targetInstall", "") }.isNotBlank()
        // Targeted per-user update from Admin Panel: surface as dialog + pending card unless force=true.
        if (hasTarget && ver > applied && !force) {
            return setPendingFromSync(appCtx, remote)
        }
        // Applied tabhi mark karo jab node ko push safal ho — pehle applied
        // pehle save ho jata tha, node us waqt up na ho to config kho jata tha.
        val ok = pushToLocalNode(valid, port)
        prefs.edit()
            .putString(KEY_JSON, valid.toString())
            .apply {
                if (ok) {
                    putInt(KEY_APPLIED_VER, maxOf(applied, ver))
                    remove(KEY_PENDING_JSON)
                }
            }
            .apply()
        if (ok) {
            AyxSync.runOnMain {
                pendingUpdate.value = null
                dismissedDialogVersion.intValue = -1
            }
        }
        return ok
    }

    private fun fetchRemote(ctx: Context): JSONObject? {
        val installId = AyxSync.audienceInstallationId(ctx)
        for (base in ayxGroupBases()) {
            try {
                val res = fetchFrom(base, installId)
                if (res != null) return res
            } catch (_: java.io.IOException) {
            } catch (_: Exception) {
                return null
            }
        }
        return null
    }

    private fun fetchFrom(base: String, installId: String): JSONObject? {
        if (!AyxTransportSecurity.requireHttpsBase(base)) throw java.io.IOException("insecure base url")
        AyxTransportSecurity.assertIntegrityAllowed()
        val qs = if (installId.isNotBlank()) "?install_id=" + URLEncoder.encode(installId, "UTF-8") else ""
        val pathWithQs = "/v1/gateway-config$qs"
        val conn = (URL("$base$pathWithQs").openConnection() as? HttpsURLConnection)
            ?: throw java.io.IOException("https required")
        conn.apply {
            requestMethod = "GET"
            connectTimeout = 5000
            readTimeout = 5000
            setRequestProperty("Accept", "application/json")
            setRequestProperty("Cache-Control", "no-cache")
            if (installId.isNotBlank()) setRequestProperty("X-Install-Id", installId)
            AyxTransportSecurity.harden(this)
            AyxTransportSecurity.signRequest(this, "GET", "/v1/gateway-config", null)
        }
        conn.connect()
        if (!AyxTransportSecurity.pinOk(conn)) {
            conn.disconnect()
            throw java.io.IOException("cert pin mismatch")
        }
        return try {
            if (conn.responseCode != HttpURLConnection.HTTP_OK) return null
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            if (body.length > 16_384) return null
            JSONObject(body)
        } finally {
            conn.disconnect()
        }
    }

    private fun pushToLocalNode(cfg: JSONObject, port: Int): Boolean {
        // Node startup ke pehle seconds me up nahi hota — kuch retry rakho,
        // warna startup sync ka config chup-chaap kho jata tha.
        repeat(4) { attempt ->
            if (pushToLocalNodeOnce(cfg, port)) return true
            if (attempt < 3) runCatching { Thread.sleep(2000L) }
        }
        return false
    }

    private fun pushToLocalNodeOnce(cfg: JSONObject, port: Int): Boolean {
        return try {
            val url = URL(Env.gatewayBase(port) + "/config/gateway")
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                connectTimeout = 3000
                readTimeout = 5000
                setRequestProperty("Content-Type", "application/json")
                GatewayAuth.token()?.let { setRequestProperty("X-Api-Token", it) }
            }
            try {
                conn.outputStream.use { it.write(cfg.toString().toByteArray(Charsets.UTF_8)) }
                if (conn.responseCode != HttpURLConnection.HTTP_OK) return false
                val resp = conn.inputStream.bufferedReader().use { it.readText() }
                JSONObject(resp).optBoolean("ok", false)
            } finally {
                conn.disconnect()
            }
        } catch (_: Exception) {
            false
        }
    }

    private fun sanitize(o: JSONObject): JSONObject? {
        val ver = o.optInt("configVersion", -1)
        if (ver < 0) return null
        val out = JSONObject().put("configVersion", ver)
        sanitizeTuple(o.optJSONArray("waVersion"))?.let { out.put("waVersion", it) }
        sanitizeTuple(o.optJSONArray("waVersionFloor"))?.let { out.put("waVersionFloor", it) }
        if (o.has("forceWaVersion")) out.put("forceWaVersion", o.optBoolean("forceWaVersion", false))
        val browser = o.optJSONArray("browser")
        if (browser != null && browser.length() == 3) {
            val clean = JSONArray()
            var ok = true
            for (i in 0..2) {
                val s = browser.optString(i, "").trim()
                if (s.isEmpty() || s.length > 32) { ok = false; break }
                clean.put(s)
            }
            if (ok) out.put("browser", clean)
        }
        val cto = o.optInt("connectTimeoutMs", -1)
        if (cto in 10_000..90_000) out.put("connectTimeoutMs", cto)
        val ka = o.optInt("keepAliveIntervalMs", -1)
        if (ka in 8_000..45_000) out.put("keepAliveIntervalMs", ka)
        val qto = o.optInt("defaultQueryTimeoutMs", -1)
        if (qto in 15_000..120_000) out.put("defaultQueryTimeoutMs", qto)
        if (o.has("ipv4First")) out.put("ipv4First", o.optBoolean("ipv4First", true))
        if (o.has("ipv4Only")) out.put("ipv4Only", o.optBoolean("ipv4Only", false))
        if (o.has("clearRoutingInfo")) out.put("clearRoutingInfo", o.optBoolean("clearRoutingInfo", false))
        if (o.has("clearWaVersionCache")) out.put("clearWaVersionCache", o.optBoolean("clearWaVersionCache", false))
        if (o.has("forceReconnect")) out.put("forceReconnect", o.optBoolean("forceReconnect", false))
        val note = o.optString("note", "").trim()
        if (note.isNotEmpty()) out.put("note", note.take(160))
        return out
    }

    private fun sanitizeTuple(arr: JSONArray?): JSONArray? {
        if (arr == null || arr.length() != 3) return null
        val a = arr.optInt(0, -1)
        val b = arr.optInt(1, -1)
        val c = arr.optInt(2, -1)
        if (a < 2 || b < 1000 || c < 100_000_000) return null
        return JSONArray().put(a).put(b).put(c)
    }
}
