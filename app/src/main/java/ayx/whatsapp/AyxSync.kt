package ayx.whatsapp

import android.content.Context

/**
 * Background live-data sync for the AyX admin panel:
 *  - heartbeat POST /v1/installations/heartbeat every ~4 min -> "Online now"
 *  - profile POST /v1/installations/profile when number/device/version changes
 *  - GET /v1/sync?cursor= every ~6h -> "Active (7d)"
 */
object AyxSync {
    private const val PREFS = "ayx_sync_tick"
    private const val KEY_LAST_HB = "last_hb_wall_ms"
    private const val KEY_LAST_SYNC = "last_sync_wall_ms"
    private const val KEY_CURSOR = "sync_cursor"
    private const val KEY_PROFILE_SIG = "profile_sig"
    private const val HB_INTERVAL_MS = 4 * 60 * 1000L
    private const val SYNC_INTERVAL_MS = 6 * 60 * 60 * 1000L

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
                    }
                }
            }
            val lastSync = prefs.getLong(KEY_LAST_SYNC, 0L)
            if (lastSync <= 0L || now < lastSync || (now - lastSync) >= SYNC_INTERVAL_MS) {
                if (sync(token, prefs)) {
                    prefs.edit().putLong(KEY_LAST_SYNC, now).apply()
                }
            }
        } catch (_: Exception) {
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

    /** POST /v1/installations/heartbeat — returns (httpCode, errCode). */
    private fun heartbeat(ctx: Context, token: String): Pair<Int, String?> {
        return try {
            val (code, err, _) = ayxInstallPost("/v1/installations/heartbeat", token, heartbeatJson(ctx))
            code to err
        } catch (_: Exception) {
            -1 to null
        }
    }

    /** GET /v1/sync?cursor= — drives "Active (7d)". True on HTTP 200; advances the stored cursor. */
    private fun sync(token: String, prefs: android.content.SharedPreferences): Boolean {
        return try {
            val cursor = prefs.getLong(KEY_CURSOR, 0L)
            val (code, _, body) = ayxInstallGet("/v1/sync?cursor=$cursor", token)
            if (code != 200 || body == null) return false
            val next = runCatching { org.json.JSONObject(body).optLong("cursor", cursor) }.getOrDefault(cursor)
            if (next > cursor) prefs.edit().putLong(KEY_CURSOR, next).apply()
            true
        } catch (_: Exception) {
            false
        }
    }

    /** Profile heal: push the current number + device whenever phone/device/app version changed. */
    private fun healProfile(ctx: Context, token: String, prefs: android.content.SharedPreferences) {
        try {
            val phone = ownPhone(ctx) ?: return
            val device = "${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}".trim()
            val ver = runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrDefault("")
            val sig = "$phone|$device|$ver"
            if (sig == prefs.getString(KEY_PROFILE_SIG, null)) return
            val json = org.json.JSONObject().apply {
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
        val o = org.json.JSONObject()
        runCatching {
            o.put("app_version", ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName)
        }
        o.put("device_name", "${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}".trim())
        ownPhone(ctx)?.let { o.put("phone_number", it) }
        AyxIntegrity.signatureSha256Hex(ctx)?.let { o.put("app_signature", it) }
        return o.toString()
    }
}
