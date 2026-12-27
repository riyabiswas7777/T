package ayx.whatsapp

import android.content.Context
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * Force-update check (v147; release API in v150, dialog-link flow in
 * v151). On each cold launch the app fetches the current release JSON
 * from the backend:
 *
 *   GET https://imayx.in/v1/release   (site base first; tunnel
 *   https://api.imayx.in/v1/release as fallback — v294)
 *
 *   {
 *     "versionCode": 151,
 *     "versionName": "6.91",
 *     "apkUrl": "https://imayx.in/ayx/whatsapp",   // dialog download link
 *     "changelog": "Fixed status upload\nFaster chats",
 *     "force": true
 *   }
 *
 * The release is published/deleted by the admin from the AyX Group panel
 * (App release page): he sets the download link + What's New there and
 * the dialog below appears directly in the app — no static file on the
 * website is involved. A 404 from the endpoint simply means "no release
 * published".
 *
 * If the remote versionCode is higher than the installed one, MainActivity
 * shows the update dialog (AyxUpdateDialog): the What's New lines + a
 * Download button that opens apkUrl — the user downloads the update from
 * the website, exactly where the admin's link points. "force" != false
 * makes the dialog non-dismissible — the app behind it stays unusable
 * until the user updates.
 *
 * The check is FAIL-OPEN by design: any network error, missing release or
 * malformed JSON returns null and the user is never locked out because
 * an update check could not run.
 */
object AyxUpdate {
    data class Highlight(
        val title: String,
        val desc: String = "",
        val icon: String = "",
    )

    data class Info(
        val versionCode: Int,
        val versionName: String,
        val apkUrl: String,
        val changelog: String,
        val force: Boolean,
        val icon: String = "",
        val releasedAt: String = "",
        val highlights: List<Highlight> = emptyList(),
    )

    // The site host is derived from the pinned API base (api.imayx.in ->
    // imayx.in) so no second endpoint literal is introduced.
    private fun siteBase(): String = AyxEndpoints.base().replace("://api.", "://")

    // Primary release URL (site base first). fetch() tries every base in
    // ayxGroupBases() in order; this is only the first one.
    fun releaseUrl(): String = ayxGroupBases().first() + "/v1/release"

    fun updatePageUrl(): String = siteBase() + "/ayx/whatsapp"

    fun installedVersionCode(ctx: Context): Int = CrashReporter.versionCode(ctx)

    /** Blocking fetch — call off the main thread. Null on ANY failure. */
    fun fetch(): Info? {
        // v294: dual-base release fetch — same pattern as the v293 install
        // transport (ayxGroupBases): site base (Render, always-on) first,
        // tunnel base as fallback. The check previously hit ONLY the tunnel
        // (api.imayx.in); when it went down (Cloudflare 1033) the fetch
        // failed silently and NO update dialog ever appeared, even with a
        // higher-version release published. Only a transport failure
        // (connect/pin/timeout) falls through to the next base — any HTTP
        // response counts as the answer.
        return try {
            for (base in ayxGroupBases()) {
                try {
                    return fetchFrom(base)
                } catch (e: java.io.IOException) {
                    // transport-class: try the next base
                }
            }
            null
        } catch (e: Exception) {
            null
        }
    }

    /** One pinned GET to a single base. Throws IOException on transport
     *  failure (connect/pin/timeout) so the caller can fall through; any
     *  HTTP response is an answer — non-200 / malformed JSON returns null
     *  (final, no fall-through). */
    private fun fetchFrom(base: String): Info? {
        if (!AyxTransportSecurity.requireHttpsBase(base)) throw java.io.IOException("insecure base url")
        AyxTransportSecurity.assertIntegrityAllowed()
        val conn = (URL("$base/v1/release").openConnection() as? javax.net.ssl.HttpsURLConnection)
            ?: throw java.io.IOException("https required")
        conn.apply {
            requestMethod = "GET"
            connectTimeout = 5000
            readTimeout = 5000
            setRequestProperty("Accept", "application/json")
            AyxTransportSecurity.harden(this)
            AyxTransportSecurity.signRequest(this, "GET", "/v1/release", null)
        }
        conn.connect()
        // v190 (B): shared SPKI pin + TLS 1.2+/1.3 + strict hostname check.
        if (!AyxTransportSecurity.pinOk(conn)) { conn.disconnect(); throw java.io.IOException("cert pin mismatch") }
        try {
            if (conn.responseCode != HttpURLConnection.HTTP_OK) return null
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val o = JSONObject(body)
            val code = o.optInt("versionCode", -1)
            if (code <= 0) return null
            val hlArr = o.optJSONArray("highlights")
            val highlights = ArrayList<Highlight>()
            if (hlArr != null) {
                for (i in 0 until hlArr.length()) {
                    val h = hlArr.optJSONObject(i) ?: continue
                    val t = h.optString("title").trim()
                    if (t.isNotBlank()) {
                        highlights.add(Highlight(t, h.optString("desc").trim(), h.optString("icon").trim()))
                    }
                }
            }
            return Info(
                versionCode = code,
                versionName = o.optString("versionName").ifBlank { code.toString() },
                apkUrl = o.optString("apkUrl").ifBlank { updatePageUrl() },
                changelog = o.optString("changelog").trim(),
                force = o.optBoolean("force", false),
                icon = o.optString("icon").trim(),
                releasedAt = o.optString("releasedAt").trim(),
                highlights = highlights,
            )
        } finally {
            conn.disconnect()
        }
    }
}
