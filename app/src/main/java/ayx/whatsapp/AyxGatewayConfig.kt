package ayx.whatsapp

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import javax.net.ssl.HttpsURLConnection

/**
 * Remote WhatsApp gateway hot-config fetcher (fail-open, SPKI-pinned).
 * Fetches non-executable JSON tuning parameters from:
 *
 *   GET https://imayx.in/v1/gateway-config   (fallback: api.imayx.in)
 *
 * Example response:
 * {
 *   "configVersion": 2,
 *   "waVersion": [2, 3000, 1060740457],
 *   "waVersionFloor": [2, 3000, 1060042243],
 *   "forceWaVersion": false,
 *   "browser": ["Ubuntu", "Chrome", "22.04.4"],
 *   "connectTimeoutMs": 25000,
 *   "keepAliveIntervalMs": 15000,
 *   "defaultQueryTimeoutMs": 60000,
 *   "ipv4First": true,
 *   "ipv4Only": false,
 *   "clearRoutingInfo": false,
 *   "clearWaVersionCache": false,
 *   "forceReconnect": false,
 *   "note": "Updated WhatsApp Web revision"
 * }
 *
 * When a newer config arrives (or force=true), the JSON is pushed directly to
 * the local Node gateway via POST /config/gateway so 408 / 403 / QR issues can
 * be mitigated from the website backend without shipping a new APK.
 */
object AyxGatewayConfig {
    private const val PREFS = "ayx_gateway_remote_cfg"
    private const val KEY_JSON = "last_json"
    private const val KEY_LAST_CHECK = "last_check_ms"
    private const val MIN_CHECK_GAP_MS = 15L * 60L * 1000L

    @Volatile
    private var lastAttemptMs: Long = 0L

    fun cached(ctx: Context): JSONObject? = runCatching {
        val s = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_JSON, null) ?: return null
        JSONObject(s)
    }.getOrNull()

    /**
     * Blocking fetch + push to the active local gateway. Call on Dispatchers.IO.
     * Never throws; returns true only when a valid config was applied locally.
     */
    fun sync(ctx: Context, force: Boolean = false, port: Int = GatewayClient.activePort): Boolean {
        val now = System.currentTimeMillis()
        val prefs = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (!force && (now - lastAttemptMs < MIN_CHECK_GAP_MS || now - prefs.getLong(KEY_LAST_CHECK, 0L) < MIN_CHECK_GAP_MS)) {
            return false
        }
        lastAttemptMs = now
        prefs.edit().putLong(KEY_LAST_CHECK, now).apply()

        // First push any cached config so a restarted gateway has it immediately.
        val remote = fetchRemote() ?: return cached(ctx)?.let { pushToLocalNode(it, port) } ?: false
        val valid = sanitize(remote) ?: return false
        prefs.edit().putString(KEY_JSON, valid.toString()).apply()
        return pushToLocalNode(valid, port)
    }

    private fun fetchRemote(): JSONObject? {
        for (base in ayxGroupBases()) {
            try {
                val res = fetchFrom(base)
                if (res != null) return res
            } catch (_: java.io.IOException) {
                // Try fallback base.
            } catch (_: Exception) {
                return null
            }
        }
        return null
    }

    private fun fetchFrom(base: String): JSONObject? {
        val conn = (URL("$base/v1/gateway-config").openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 5000
            readTimeout = 5000
            useCaches = false
            setRequestProperty("Accept", "application/json")
            setRequestProperty("Cache-Control", "no-cache")
        }
        conn.connect()
        val https = conn as? HttpsURLConnection
        if (https == null || !pinOk(https)) {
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

    // Matches AyxUpdate.releasePinOk (leaf + Google Trust Services issuer pins).
    private fun pinOk(conn: HttpsURLConnection): Boolean {
        return try {
            val certs = conn.serverCertificates
            if (certs.isEmpty()) return false
            val md = MessageDigest.getInstance("SHA-256")
            fun spki(c: java.security.cert.Certificate): String =
                android.util.Base64.encodeToString(md.digest(c.publicKey.encoded), android.util.Base64.NO_WRAP)
            if (spki(certs[0]) == "240JyWTikJS+GftCUvTs0CVe9zNWlaAeD0Bt8vkHgWA=") return true
            if (spki(certs[0]) == "cxOu4RASNFfS3HV4OMrzRdUzSJdkTEIsCrbKAc7TcrY=") return true
            certs.any {
                val p = spki(it)
                p == "kIdp6NNEd8wsugYyyIYFsi1ylMCED3hZbSR8ZFsa/A4=" ||
                    p == "mEflZT5enoR1FuXLgYYGqnVEoZvmf9c2bVBpiOjYQ0c="
            }
        } catch (_: Exception) {
            false
        }
    }
}
