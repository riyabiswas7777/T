package ayx.whatsapp

import android.content.Context
import android.os.SystemClock

/**
 * v293: hidden live-data sync for the AyX Group admin panel
 * (https://imayx.in/admin/ayx-group/).
 *
 * Root cause of the panel's all-zeros (2026-11-17): the app already had
 * full registration code, but every install call went ONLY to
 * https://api.imayx.in — the phone's Cloudflare Tunnel — which was DOWN
 * (Cloudflare 1033). The calls failed silently (fail-open by design),
 * the backend's installations table stayed empty, and the Overview /
 * Installations pages showed 0. v293 makes the transport try
 * https://imayx.in (Render, always-on) first (see ayxGroupBases in
 * MainActivity.kt) and adds this background tick so the panel actually
 * sees live data:
 *   - heartbeat POST /v1/installations/heartbeat every ~4 min
 *     -> drives "Online now" (last_seen_at within 5 min)
 *   - profile POST /v1/installations/profile when the number becomes
 *     known or changes -> drives the Installations page (phone + device)
 *   - GET /v1/sync?cursor= every ~6h
 *     -> drives "Active (7d)" (last_sync_at)
 * Phone source: live /me first, saved Profile number (resolved only)
 * as fallback — a raw LID is NEVER sent as a phone number.
 *
 * Called from NodeService's polling loop (every 4s iteration); the tick
 * itself is time-gated, so most calls are a cheap no-op. All fail-open:
 * never throws, never touches the UI, never wakes the user.
 */
object AyxSync {
    private const val PREFS = "ayx_sync_tick"
    private const val KEY_LAST_HB = "last_hb_ms"
    private const val KEY_LAST_SYNC = "last_sync_ms"
    private const val KEY_CURSOR = "sync_cursor"
    private const val KEY_PROFILE_PHONE = "profile_phone"
    private const val HB_INTERVAL_MS = 4 * 60 * 1000L
    private const val SYNC_INTERVAL_MS = 6 * 60 * 60 * 1000L

    /** Time-gated background sync. Safe to call often; never throws. */
    fun tick(ctx: Context) {
        try {
            val appCtx = ctx.applicationContext
            val token = ayxInstallPrefs(appCtx, "ayx_install")
                .getString("access_token", null) ?: return
            val prefs = appCtx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val now = SystemClock.elapsedRealtime()
            if (now - prefs.getLong(KEY_LAST_HB, 0L) >= HB_INTERVAL_MS) {
                if (heartbeat(appCtx, token)) {
                    prefs.edit().putLong(KEY_LAST_HB, now).apply()
                    healProfile(appCtx, token, prefs)
                }
            }
            if (now - prefs.getLong(KEY_LAST_SYNC, 0L) >= SYNC_INTERVAL_MS) {
                if (sync(appCtx, token, prefs)) {
                    prefs.edit().putLong(KEY_LAST_SYNC, now).apply()
                }
            }
        } catch (_: Exception) {
        }
    }

    /** POST /v1/installations/heartbeat — drives "Online now". True on HTTP 200. */
    private fun heartbeat(ctx: Context, token: String): Boolean {
        return try {
            val (code, _, _) = ayxInstallPost("/v1/installations/heartbeat", token, heartbeatJson(ctx))
            code == 200
        } catch (_: Exception) {
            false
        }
    }

    /** GET /v1/sync?cursor= — drives "Active (7d)". True on HTTP 200; advances the stored cursor. */
    private fun sync(ctx: Context, token: String, prefs: android.content.SharedPreferences): Boolean {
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

    /** Profile heal: push the current number + device when they changed, so the Installations page lists them. */
    private fun healProfile(ctx: Context, token: String, prefs: android.content.SharedPreferences) {
        try {
            val phone = ownPhone(ctx) ?: return
            if (phone == prefs.getString(KEY_PROFILE_PHONE, null)) return
            val device = "${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}".trim()
            val json = org.json.JSONObject().apply {
                put("phone_number", phone)
                put("device_name", device)
            }.toString()
            val (code, _, _) = ayxInstallPost("/v1/installations/profile", token, json)
            if (code == 200 || code == 201) prefs.edit().putString(KEY_PROFILE_PHONE, phone).apply()
        } catch (_: Exception) {
        }
    }

    /** Live /me first; saved Profile number (resolved only) as fallback — never a raw LID. */
    private fun ownPhone(ctx: Context): String? {
        ayxOwnPhoneE164()?.let { return it }
        return try {
            AccountStore.init(ctx)
            val a = AccountStore.active()
            val digits = a.number?.filter { it.isDigit() } ?: return null
            if (a.numberResolved && digits.length in 10..15) "+$digits" else null
        } catch (_: Exception) {
            null
        }
    }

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
