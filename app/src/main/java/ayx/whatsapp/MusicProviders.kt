package ayx.whatsapp

import android.content.Context
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import javax.crypto.Cipher
import javax.crypto.spec.SecretKeySpec

/**
 * Multi-provider song search for the status editor's music picker (v159).
 *
 * Providers (user order): YT Music first/default (YouTubeMusicClient),
 * then JioSaavn — full-length streams via the public web API + the
 * standard encrypted_media_url DES decryption every open-source
 * client uses. Catalog picks resolve to real audio by matching on
 * JioSaavn (closest duration wins).
 *
 * Every result is a GatewayClient.Song, so the rest of the pipeline
 * (preview player, AudioTrimmer, download/trim/bake at send time) is
 * completely unchanged — only the URL's origin differs per provider.
 * All calls run on Dispatchers.IO with the same browser UA + timeout
 * discipline as MediaTools' song download (v146).
 */
object MusicProviders {
    const val SAAVN = "saavn"
    const val YTMUSIC = "ytmusic"
    // Order user ka hai: YT Music pehle (default), fir JioSaavn.
    val PROVIDERS: List<Pair<String, String>> = listOf(
        YTMUSIC to "YT Music", SAAVN to "JioSaavn")

    private const val UA = "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0 Mobile Safari/537.36"

    // One-time cleanup: delete the leftover encrypted prefs file of
    // removed music providers so no orphaned keys sit on the device.
    fun wipeLegacyMusicKeys(ctx: Context) {
        try {
            val guard = ctx.getSharedPreferences("ayx_music", Context.MODE_PRIVATE)
            if (!guard.getBoolean("spotify_keys_wiped", false)) {
                ctx.deleteSharedPreferences("music_providers")
                guard.edit().putBoolean("spotify_keys_wiped", true).apply()
            }
        } catch (e: Exception) {}
    }

    // ---------- HTTP ----------
    private fun httpText(url: String, method: String = "GET", formBody: String? = null,
                         headers: Map<String, String> = emptyMap(), readTimeoutMs: Int = 20000): String {
        val c = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 8000
            readTimeout = readTimeoutMs
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", UA)
            headers.forEach { (k, v) -> setRequestProperty(k, v) }
            if (formBody != null) {
                requestMethod = "POST"
                doOutput = true
                setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
            } else if (method != "GET") {
                requestMethod = method
            }
        }
        if (formBody != null) c.outputStream.use { it.write(formBody.toByteArray(Charsets.UTF_8)) }
        val code = c.responseCode
        val txt = (if (code in 200..299) c.inputStream else c.errorStream)?.bufferedReader()?.use { it.readText() } ?: ""
        if (code !in 200..299) throw java.io.IOException("HTTP $code " + txt.take(160))
        return txt
    }

    // Canonical RFC 3986 query encoding: URLEncoder is form encoding and
    // emits "+" for spaces; the provider APIs expect "%20" (v160). A literal
    // "+" in the input is already "%2B" by the time the replace runs, so
    // only space-derived pluses are rewritten.
    private fun enc(s: String): String = URLEncoder.encode(s, "UTF-8").replace("+", "%20")

    // JioSaavn titles/artists arrive HTML-entity-encoded — same replacements the gateway applies.
    private fun deEnt(s: String): String = s.replace("&amp;", "&").replace("&quot;", "\"")
        .replace("&#039;", "'").replace("&lt;", "<").replace("&gt;", ">")

    // ---------- dispatch ----------
    suspend fun search(provider: String, q: String, ctx: Context): Pair<List<GatewayClient.Song>, String> =
        withContext(Dispatchers.IO) {
            try {
                when (provider) {
                    YTMUSIC -> YouTubeMusicClient.searchSongsResult(ctx, q)
                    else -> searchSaavnList(q) to ""   // JioSaavn; unknown/persisted ids bhi yahi
                }
            } catch (e: Exception) {
                emptyList<GatewayClient.Song>() to (e.message ?: "connection error")
            }
        }

    // ---------- JioSaavn (full-length) ----------
    // v191: a singer search returns hundreds of matches, but the API
    // hands out one page at a time — the old code fetched page 1 only
    // (30 rows), so singer results always looked capped. Fetch up to
    // 5 pages (150 rows); a short page means the catalog is exhausted.
    // The 5-page bound keeps a keystroke search fast instead of
    // paging forever. No matcher/filtering change — pages are only
    // deduped by audio URL (exact same file twice).
    private const val MAX_SEARCH_PAGES = 5
    private const val SEARCH_PAGE_SIZE = 30

    @Volatile private var saavnQuery: String = ""
    @Volatile private var saavnNextPage: Int = 0
    @Volatile private var saavnSeenUrls: MutableSet<String> = HashSet()
    // trackState=false: matcher/cover jaise side search asal search ki
    // pagination state ko na chhuein, warna scroll pagination mar jati thi.
    private fun searchSaavnList(q: String, trackState: Boolean = true): List<GatewayClient.Song> {
        val out = ArrayList<GatewayClient.Song>()
        val seen = HashSet<String>()
        if (trackState) { saavnQuery = q; saavnNextPage = 0 }
        for (page in 1..2) {
            val (rows, hasMore) = runCatching { searchSaavnPage(q, page) }.getOrDefault(emptyList<GatewayClient.Song>() to false)
            for (s in rows) if (seen.add(s.url)) out.add(s)
            if (trackState) saavnNextPage = if (hasMore) page + 1 else 0
            if (!hasMore) break
        }
        if (trackState) saavnSeenUrls = HashSet(seen)
        return out
    }
    /** Scroll par aur pages, unlimited — duplicate-only page par bhi aage badho. */
    suspend fun searchMore(provider: String, ctx: Context): List<GatewayClient.Song> = withContext(Dispatchers.IO) {
        if (provider == YTMUSIC) return@withContext YouTubeMusicClient.loadMoreSearch()
        val q = saavnQuery; var page = saavnNextPage
        if (q.isBlank() || page <= 0) return@withContext emptyList()
        val out = ArrayList<GatewayClient.Song>()
        var fetched = 0
        while (page > 0 && fetched < 6 && (out.isEmpty() || fetched < 2)) {
            val (rows, hasMore) = runCatching { searchSaavnPage(q, page) }.getOrDefault(emptyList<GatewayClient.Song>() to false)
            for (s in rows) if (saavnSeenUrls.add(s.url)) out.add(s)
            fetched++
            page = if (hasMore) page + 1 else 0
        }
        saavnNextPage = page
        out
    }

    private fun searchSaavnPage(q: String, page: Int): Pair<List<GatewayClient.Song>, Boolean> {
        val url = Env.JIOSAAVN_API + "?__call=search.getResults&_format=json&_marker=0&api_version=4&ctx=web6dot0&q=" +
            enc(q) + "&p=" + page + "&n=" + SEARCH_PAGE_SIZE
        val body = httpText(url, headers = mapOf("Referer" to Env.JIOSAAVN_REFERER, "Accept" to "application/json"))
        val data = try { JSONObject(body) } catch (pe: Exception) { JSONObject(body.replace(Regex("^[^\\{\\[]*"), "")) }
        val results = data.optJSONArray("results") ?: return emptyList<GatewayClient.Song>() to false
        // hasMore RAW results/total par hai: kuch gaane decrypt na hon
        // to playable count page size se kam padta tha aur pagination
        // wahi band ho jati thi (limited songs wali galti).
        val total = data.optInt("total", 0)
        val hasMore = results.length() > 0 && (if (total > 0) page * SEARCH_PAGE_SIZE < total else results.length() >= SEARCH_PAGE_SIZE)
        val out = ArrayList<GatewayClient.Song>()
        for (i in 0 until results.length()) {
            val it = results.optJSONObject(i) ?: continue
            val mi = it.optJSONObject("more_info")
            val encUrl = (mi?.optString("encrypted_media_url") ?: "").ifBlank { it.optString("encrypted_media_url") }
            if (encUrl.isBlank()) continue
            val audio = saavnDecrypt(encUrl) ?: continue
            var artist = ""
            try {
                val prim = mi?.optJSONObject("artistMap")?.optJSONArray("primary_artists")
                if (prim != null && prim.length() > 0) {
                    artist = (0 until prim.length()).mapNotNull { j -> prim.optJSONObject(j)?.optString("name") }.joinToString(", ")
                }
            } catch (e: Exception) {}
            if (artist.isBlank()) artist = it.optString("primary_artists").ifBlank { it.optString("subtitle") }
            val dur = (mi?.optString("duration") ?: "").toIntOrNull() ?: it.optInt("duration", 0)
            out.add(GatewayClient.Song(
                deEnt(it.optString("title").ifBlank { it.optString("song") }),
                deEnt(artist),
                it.optString("image").replace("150x150", "500x500").ifEmpty { null },
                audio,
                dur))
        }
        return out to hasMore
    }

    // The standard route used by open-source JioSaavn clients: DES-ECB
    // (PKCS#7) with the web player's well-known key, Base64 ciphertext,
    // then upgrade the 96 kbps filename suffix to 320 kbps.
    private fun saavnDecrypt(encUrl: String): String? = try {
        val key = SecretKeySpec("38346591".toByteArray(Charsets.UTF_8), "DES")
        val cipher = Cipher.getInstance("DES/ECB/PKCS5Padding")
        cipher.init(Cipher.DECRYPT_MODE, key)
        val plain = String(cipher.doFinal(Base64.decode(encUrl, Base64.DEFAULT)), Charsets.UTF_8)
        plain.replace("_96.mp4", "_320.mp4").takeIf { it.startsWith("http") }
    } catch (e: Exception) { null }

    // ---------- v257: cover art for catalog rows + trending ----------
    // Catalog rows (Popular / Favourites / Saved) carry title+artist
    // only — no artwork URL. Resolve one from a JioSaavn single-page
    // search (v276: the iTunes leg was removed with the provider).
    // Null when nothing matches; the caller keeps its placeholder tile.
    suspend fun resolveCoverArt(title: String, artist: String): String? = withContext(Dispatchers.IO) {
        runCatching {
            val q = (title + " " + artist).trim()
            if (q.isBlank()) return@runCatching null
            val rows = runCatching { searchSaavnPage(q, 1).first }.getOrDefault(emptyList())
            rows.firstOrNull()?.image?.takeIf { it.isNotBlank() }
        }.getOrNull()
    }

    // v257: fresh songs for pull-to-refresh — JioSaavn trending,
    // song items only (albums/playlists need a second fetch each).
    // Same mapping as the search parser (decrypted audio, 500px art).
    suspend fun getTrendingSongs(): List<GatewayClient.Song> = withContext(Dispatchers.IO) {
        try {
            val url = Env.JIOSAAVN_API + "?__call=content.getTrending&ctx=web6dot0&api_version=4&_format=json&_marker=0"
            val body = httpText(url, headers = mapOf("Referer" to Env.JIOSAAVN_REFERER, "Accept" to "application/json"))
            val arr = JSONArray(body)
            val out = ArrayList<GatewayClient.Song>()
            for (i in 0 until arr.length()) {
                val it = arr.optJSONObject(i) ?: continue
                if (it.optString("type") != "song") continue
                val mi = it.optJSONObject("more_info") ?: continue
                val audio = saavnDecrypt(mi.optString("encrypted_media_url")) ?: continue
                var artist = ""
                try {
                    val prim = mi.optJSONObject("artistMap")?.optJSONArray("primary_artists")
                    if (prim != null && prim.length() > 0) {
                        artist = (0 until prim.length()).mapNotNull { j -> prim.optJSONObject(j)?.optString("name") }.joinToString(", ")
                    }
                } catch (e: Exception) {}
                if (artist.isBlank()) artist = it.optString("subtitle")
                val dur = (mi.optString("duration") ?: "").toIntOrNull() ?: 0
                out.add(GatewayClient.Song(
                    deEnt(it.optString("title")),
                    deEnt(artist),
                    it.optString("image").replace("150x150", "500x500").ifEmpty { null },
                    audio,
                    dur))
            }
            out
        } catch (e: Exception) {
            emptyList()
        }
    }

    /**
     * Catalog rows carry no full audio — on APPLY, the JioSaavn
     * matcher finds the full-length song. Null = no match.
     */
    suspend fun resolveFullAudio(ctx: Context, song: GatewayClient.Song): GatewayClient.Song? =
        withContext(Dispatchers.IO) {
            try {
                val q = (song.title + " " + song.artist).trim()
                val saavn = runCatching { searchSaavnList(q, trackState = false) }.getOrDefault(emptyList())
                val best = pickMatch(song, saavn) ?: return@withContext null
                song.copy(url = best.url,
                    durationSec = if (best.durationSec > 0) best.durationSec else song.durationSec)
            } catch (e: Exception) { null }
        }

    // Base-title comparison: "(From …)" / "[…]" suffixes and punctuation
    // differ across catalogs for the very same recording.
    private fun normTitle(s: String): String = s.lowercase()
        .replace(Regex("\\(.*?\\)"), " ").replace(Regex("\\[.*?\\]"), " ")
        .replace(Regex("[^a-z0-9 ]"), " ").replace(Regex("\\s+"), " ").trim()

    // Gateway's normArtist, mirrored (v176 main.js): lowercase, strip
    // brackets + feat/ft suffixes, punctuation-insensitive, no leading
    // "the". Used ONLY by the audio matcher below — lyrics code untouched.
    private fun normArtist(s: String): String {
        var r = s.lowercase()
            .replace(Regex("\\(.*?\\)|\\[.*?\\]"), "")
            .replace(Regex("\\b(feat\\.?|ft\\.?|featuring)\\b.*"), "")
            .replace(Regex("[^a-z0-9]+"), " ")
            .replace(Regex("\\s+"), " ").trim()
        if (r.startsWith("the ")) r = r.substring(4)
        return r.trim()
    }

    private fun artistAgrees(want: String, got: String): Boolean {
        val w = normArtist(want); val g = normArtist(got)
        if (w.isEmpty()) return true
        if (g.isEmpty()) return false
        return g == w || g.startsWith("$w ") || w.startsWith("$g ")
    }

    private fun pickMatch(target: GatewayClient.Song, cands: List<GatewayClient.Song>): GatewayClient.Song? {
        val t = normTitle(target.title)
        if (t.isBlank()) return null
        val hits = cands.filter {
            val c = normTitle(it.title)
            c == t || (c.length >= 4 && t.contains(c)) || (t.length >= 4 && c.contains(t))
        }
        if (hits.isEmpty()) return null
        // v180: the matcher never compared artist, so a different
        // artist's same-title hit (same duration band) could become the
        // applied audio while the lyrics belong to the target artist —
        // a constant shift no rescale can repair. Prefer artist-agreeing
        // hits when the target names an artist AND at least one hit
        // agrees; a blank target artist (or zero agreeing hits) keeps
        // the old title+duration behaviour instead of rejecting
        // everything on a blank artist.
        val artistPool = if (normArtist(target.artist).isNotEmpty()) {
            val agreeing = hits.filter { artistAgrees(target.artist, it.artist) }
            if (agreeing.isNotEmpty()) agreeing else hits
        } else hits
        // v166 hardening: when an exact-title hit exists, a hit whose KNOWN
        // duration sits >10s from the target's is almost certainly a different
        // VERSION (reprise / unplugged / movie cut) whose intro length differs
        // — substituting it shifts every lyric line by a constant offset that
        // no proportional rescale can repair. Reject those; the usual
        // closest-duration tie-break runs over the survivors. Unknown-duration
        // hits (<=0) can't be convicted, so they stay. No exact-title hit (or
        // no target duration to judge against) → pre-v166 behavior, unchanged.
        val hasExact = artistPool.any { normTitle(it.title) == t }
        val pool = if (hasExact && target.durationSec > 0)
            artistPool.filter { it.durationSec <= 0 || kotlin.math.abs(it.durationSec - target.durationSec) <= 10 }
        else artistPool
        if (pool.isEmpty()) return null
        return if (target.durationSec > 0) pool.minByOrNull { kotlin.math.abs(it.durationSec - target.durationSec) } else pool.first()
    }
}
