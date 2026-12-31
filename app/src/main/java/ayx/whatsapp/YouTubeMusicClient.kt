package ayx.whatsapp

import android.content.Context
import android.telephony.TelephonyManager
import android.util.Base64
import android.util.Log
import android.util.Xml
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import java.io.File
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.io.StringReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLDecoder
import java.net.URLEncoder
import java.security.MessageDigest
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.abs

/**
 * YouTube Music InnerTube client adapted from MetrolistGroup/Metrolist & innertubex patterns:
 * - Track search (with featured Top Result + Songs filter + fallback + error propagation)
 * - Fast preview stream resolution + chunked 512KB Range M4A/MP4 download & disk cache
 * - Optional Google Account cookie + SAPISIDHASH authentication captured via WebView login
 * - Multi-tier synced lyrics: YT Music native timedLyricsData -> BetterLyrics TTML -> LRCLIB -> KuGou
 */
object YouTubeMusicClient {
    const val URL_PREFIX = "ytm://video/"

    private const val PREFS_NAME = "ayx_ytm_auth"
    private const val WEB_REMIX_VERSION = "1.20260707.12.00"
    private const val WEB_REMIX_CLIENT_ID = "67"
    private const val USER_AGENT_WEB =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:140.0) Gecko/20100101 Firefox/140.0"

    private const val SONGS_SEARCH_PARAMS = "EgWKAQIIAWoQEAMQBBAJEAoQBRAREBAQFQ=="
    private const val CACHE_DIR_NAME = "ytm_audio"
    private const val MAX_CACHED_FILES = 12
    private const val MAX_CACHE_BYTES = 90L * 1024L * 1024L
    private const val TRENDING_TTL_MS = 10L * 60L * 1000L
    private const val LIBRARY_TTL_MS = 5L * 60L * 1000L
    private const val VISITOR_TTL_MS = 25L * 60L * 1000L
    private const val CHUNK_SIZE_BYTES = 512 * 1024

    data class PreviewSource(
        val url: String,
        val headers: Map<String, String>,
        val song: GatewayClient.Song,
        val isLocal: Boolean,
    )

    data class YtmPlaylist(
        val id: String,
        val title: String,
        val subtitle: String,
        val image: String?,
    )

    private data class PlaybackProfile(
        val id: String,
        val clientName: String,
        val clientVersion: String,
        val clientId: String,
        val userAgent: String,
        val osName: String,
        val osVersion: String,
        val deviceMake: String,
        val deviceModel: String,
        val platform: String? = null,
        val supportsCookies: Boolean = false,
        val androidSdkVersion: Int? = null,
        val skipVisitor: Boolean = false,
    )

    private val playbackProfiles = listOf(
        PlaybackProfile(
            id = "VISIONOS_0_1",
            clientName = "VISIONOS",
            clientVersion = "0.1",
            clientId = "101",
            userAgent =
                "Mozilla/5.0 (Macintosh; Intel Mac OS X 14_6) AppleWebKit/605.1.15 " +
                    "(KHTML, like Gecko) Version/17.5 Safari/605.1.15",
            osName = "VISION_OS",
            osVersion = "1.3",
            deviceMake = "Apple",
            deviceModel = "RealityDevice14,1",
            platform = "MOBILE",
        ),
        PlaybackProfile(
            id = "VISIONOS_1_02",
            clientName = "VISIONOS",
            clientVersion = "1.02",
            clientId = "101",
            userAgent =
                "Mozilla/5.0 (Macintosh; Intel Mac OS X 15_7_3) AppleWebKit/605.1.15 " +
                    "(KHTML, like Gecko) Version/26.0 Safari/605.1.15",
            osName = "visionOS",
            osVersion = "26.5.23O471",
            deviceMake = "Apple",
            deviceModel = "RealityDevice17,1",
        ),
        PlaybackProfile(
            id = "IOS_PRODUCER",
            clientName = "IOS_PRODUCER",
            clientVersion = "0.10",
            clientId = "92",
            userAgent = "com.google.ios.youtubeproducer/0.10 (iPhone16,2; U; CPU iOS 18_6_2 like Mac OS X;)",
            osName = "iPhone",
            osVersion = "18.6.2.22G100",
            deviceMake = "Apple",
            deviceModel = "iPhone16,2",
        ),
        PlaybackProfile(
            id = "ANDROID_VR",
            clientName = "ANDROID_VR",
            clientVersion = "1.60.19",
            clientId = "28",
            userAgent = "com.google.android.apps.youtube.vr.oculus/1.60.19 (Linux; U; Android 12L; eureka-user Build/SQ3A.220605.009.A1) gzip",
            osName = "Android",
            osVersion = "12L",
            deviceMake = "Oculus",
            deviceModel = "Quest 3",
            androidSdkVersion = 32,
            skipVisitor = true,
        ),
        PlaybackProfile(
            id = "TVHTML5",
            clientName = "TVHTML5",
            clientVersion = "7.20260714.12.00",
            clientId = "7",
            userAgent = "Mozilla/5.0 (ChromiumStylePlatform) Cobalt/Version",
            osName = "Cobalt",
            osVersion = "24.lts.13",
            deviceMake = "Google",
            deviceModel = "Chromecast",
            supportsCookies = true,
        ),
        PlaybackProfile(
            id = "WEB_REMIX",
            clientName = "WEB_REMIX",
            clientVersion = WEB_REMIX_VERSION,
            clientId = WEB_REMIX_CLIENT_ID,
            userAgent = USER_AGENT_WEB,
            osName = "Windows",
            osVersion = "10.0",
            deviceMake = "PC",
            deviceModel = "Web",
            supportsCookies = true,
        ),
    )

    @Volatile private var appContext: Context? = null
    @Volatile private var authInitialized = false
    @Volatile private var authCookie: String = ""
    @Volatile private var authVisitorData: String = ""
    @Volatile private var authDataSyncId: String = ""
    @Volatile private var authUserIdx: String = "0"
    @Volatile private var authAccountName: String = ""
    @Volatile private var authAccountEmail: String = ""

    private val visitorMutex = Mutex()
    @Volatile private var cachedVisitorData: String = ""
    @Volatile private var visitorFetchedAt: Long = 0L

    private val trendingMutex = Mutex()
    @Volatile private var cachedTrending: List<GatewayClient.Song> = emptyList()
    @Volatile private var trendingFetchedAt: Long = 0L

    private val likedMutex = Mutex()
    private val historyMutex = Mutex()
    private val playlistsMutex = Mutex()
    @Volatile private var cachedLikedSongs: List<GatewayClient.Song> = emptyList()
    @Volatile private var likedFetchedAt: Long = 0L
    @Volatile private var cachedHistorySongs: List<GatewayClient.Song> = emptyList()
    @Volatile private var historyFetchedAt: Long = 0L
    @Volatile private var cachedPlaylists: List<YtmPlaylist> = emptyList()
    @Volatile private var playlistsFetchedAt: Long = 0L
    private val playlistTracksCache = ConcurrentHashMap<String, List<GatewayClient.Song>>()
    // Unlimited scroll: har feed/search ka continuation token rakho,
    // scroll end par agli page aati rahegi, list kabhi khatm nahi hogi
    // jab tak server token deta hai.
    private val feedCont = ConcurrentHashMap<String, String>()
    private val feedSeenTokens = ConcurrentHashMap<String, MutableSet<String>>()
    private val feedSeenIds = ConcurrentHashMap<String, MutableSet<String>>()
    @Volatile private var searchSeenIds: MutableSet<String> = HashSet()
    @Volatile private var playlistCont: String? = null
    @Volatile private var playlistBrowseId: String = ""
    private val playlistSeenTokens: MutableSet<String> = HashSet()
    private val playlistSeenIds: MutableSet<String> = HashSet()
    @Volatile private var searchCont: String? = null
    @Volatile private var searchVisitor: String = ""
    @Volatile private var searchQuery: String = ""
    private val loadMoreMutex = Mutex()

    private val resolveLocks = ConcurrentHashMap<String, CompletableDeferred<GatewayClient.Song?>>()
    private val lyricsCache = ConcurrentHashMap<String, List<Pair<Long, String>>>()

    private val durationRegex = Regex("""^(?:(\d{1,2}):)?(\d{1,2}):(\d{2})$""")
    private val playsRegex = Regex("""\b(plays|views|listeners|subscribers)\b""", RegexOption.IGNORE_CASE)
    private val quotedVisitorRegex = Regex("\"(Cg[A-Za-z0-9_%-]{10,}={0,2})\"")
    private val rawVisitorRegex = Regex("""Cg[A-Za-z0-9_-]{10,}={0,2}""")
    private val thumbSizeRegex = Regex("""=w\d+-h\d+[^/?]*""")
    private val lrcLineRegex = Regex("""\[(\d{1,3}):(\d{2})(?:\.(\d{1,3}))?]""")

    @Synchronized
    fun init(ctx: Context) {
        appContext = ctx.applicationContext
        if (authInitialized) return
        val prefs = ctx.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        authCookie = prefs.getString("cookie", "") ?: ""
        authVisitorData = prefs.getString("visitor_data", "") ?: ""
        authDataSyncId = prefs.getString("data_sync_id", "") ?: ""
        authUserIdx = prefs.getString("auth_user", "0") ?: "0"
        authAccountName = prefs.getString("account_name", "") ?: ""
        authAccountEmail = prefs.getString("account_email", "") ?: ""
        authInitialized = true
    }

    fun isLoggedIn(ctx: Context): Boolean {
        init(ctx)
        return authCookie.contains("SAPISID=") || authCookie.contains("__Secure-3PAPISID=")
    }

    fun accountLabel(ctx: Context): String {
        init(ctx)
        return when {
            authAccountName.isNotBlank() -> authAccountName
            authAccountEmail.isNotBlank() -> authAccountEmail
            isLoggedIn(ctx) -> Lang.t("Signed in")
            else -> ""
        }
    }

    fun logout(ctx: Context) {
        init(ctx)
        authCookie = ""
        authVisitorData = ""
        authDataSyncId = ""
        authUserIdx = "0"
        authAccountName = ""
        authAccountEmail = ""
        cachedTrending = emptyList()
        trendingFetchedAt = 0L
        clearLibraryCaches()
        ctx.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().clear().apply()
    }

    private fun clearLibraryCaches() {
        cachedLikedSongs = emptyList()
        likedFetchedAt = 0L
        cachedHistorySongs = emptyList()
        historyFetchedAt = 0L
        cachedPlaylists = emptyList()
        playlistsFetchedAt = 0L
        playlistTracksCache.clear()
    }

    /**
     * Validates and persists Google/YT Music session cookies extracted from the WebView login screen.
     */
    suspend fun completeWebViewLogin(
        ctx: Context,
        cookie: String,
        visitorData: String,
        dataSyncId: String,
        authUser: String,
    ): String = withContext(Dispatchers.IO) {
        init(ctx)
        authCookie = cookie
        if (visitorData.isNotBlank()) {
            authVisitorData = visitorData
            cachedVisitorData = visitorData
            visitorFetchedAt = System.currentTimeMillis()
        }
        authDataSyncId = dataSyncId
        authUserIdx = authUser.ifBlank { "0" }

        var acctName = ""
        var acctEmail = ""
        runCatching {
            val res = postJson(
                url = "https://music.youtube.com/youtubei/v1/account/account_menu?prettyPrint=false",
                body = JSONObject().put("context", webRemixContextJson(visitorData)),
                headers = webRemixHeaders(visitorData),
            )
            val hdr = findObjectWithKeyRecursive(res, "activeAccountHeaderRenderer")
            if (hdr != null) {
                acctName = runsText(hdr.optJSONObject("accountName")?.optJSONArray("runs")).trim()
                acctEmail = runsText(hdr.optJSONObject("email")?.optJSONArray("runs")).trim()
                    .ifBlank { runsText(hdr.optJSONObject("channelHandle")?.optJSONArray("runs")).trim() }
            }
        }.onFailure {
            Log.w("YTM", "account_menu probe failed: ${it.message}")
        }

        authAccountName = acctName
        authAccountEmail = acctEmail
        cachedTrending = emptyList()
        trendingFetchedAt = 0L
        clearLibraryCaches()

        ctx.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putString("cookie", authCookie)
            .putString("visitor_data", authVisitorData)
            .putString("data_sync_id", authDataSyncId)
            .putString("auth_user", authUserIdx)
            .putString("account_name", authAccountName)
            .putString("account_email", authAccountEmail)
            .apply()

        acctName.ifBlank { acctEmail }.ifBlank { "Google Account" }
    }

    fun isYtMusicUrl(url: String?): Boolean = !url.isNullOrBlank() && url.startsWith(URL_PREFIX)

    fun extractVideoId(song: GatewayClient.Song): String? {
        if (song.videoId.isNotBlank()) return song.videoId.trim()
        if (song.url.startsWith(URL_PREFIX)) {
            return song.url.removePrefix(URL_PREFIX).trim().takeIf { it.isNotEmpty() }
        }
        return null
    }

    // User jis country se hai usi ka feed: SIM/network country pehle,
    // fir device locale country. Hardcoded India nahi — pata na chale
    // to gl bhejte hi nahi, account/IP se YT khud decide karega.
    private fun currentCountry(): String {
        val ctx = appContext
        if (ctx != null) {
            runCatching {
                val tm = ctx.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
                val sim = tm?.simCountryIso?.uppercase(Locale.US).orEmpty()
                if (sim.length == 2) return sim
                val net = tm?.networkCountryIso?.uppercase(Locale.US).orEmpty()
                if (net.length == 2) return net
            }
            runCatching {
                val locales = ctx.resources.configuration.locales
                for (i in 0 until locales.size()) {
                    val c = locales[i].country.uppercase(Locale.US)
                    if (c.length == 2) return c
                }
            }
        }
        return Locale.getDefault().country.uppercase(Locale.US).takeIf { it.length == 2 } ?: ""
    }

    private fun currentLanguage(): String {
        val ctx = appContext
        if (ctx != null) {
            runCatching {
                val locales = ctx.resources.configuration.locales
                if (locales.size() > 0) {
                    val lang = locales[0].language.lowercase(Locale.US)
                    if (lang.length in 2..3) return lang
                }
            }
        }
        return Locale.getDefault().language.lowercase(Locale.US).takeIf { it.length in 2..3 } ?: "en"
    }

    private fun acceptLanguage(): String {
        val lang = currentLanguage()
        val country = currentCountry()
        return if (country.isNotEmpty()) "$lang-$country,$lang;q=0.9,en;q=0.8" else "$lang,en;q=0.8"
    }

    private fun extractCookieValue(cookieHeader: String, name: String): String? {
        if (cookieHeader.isBlank()) return null
        for (part in cookieHeader.split(';')) {
            val eq = part.indexOf('=')
            if (eq <= 0) continue
            if (part.substring(0, eq).trim() == name) {
                return part.substring(eq + 1).trim().takeIf { it.isNotEmpty() }
            }
        }
        return null
    }

    private fun buildSapisidAuthHeader(cookieHeader: String, origin: String = "https://music.youtube.com"): String? {
        val sapisid = extractCookieValue(cookieHeader, "SAPISID")
            ?: extractCookieValue(cookieHeader, "__Secure-3PAPISID")
            ?: return null
        val ts = System.currentTimeMillis() / 1000L
        val hashInput = "$ts $sapisid $origin"
        val digest = MessageDigest.getInstance("SHA-1").digest(hashInput.toByteArray(Charsets.UTF_8))
        val hex = digest.joinToString("") { "%02x".format(it) }
        return "SAPISIDHASH ${ts}_$hex"
    }

    private suspend fun getVisitorData(forceRefresh: Boolean = false): String {
        if (authCookie.isNotEmpty() && authVisitorData.isNotEmpty()) return authVisitorData
        val now = System.currentTimeMillis()
        if (!forceRefresh && cachedVisitorData.isNotEmpty() && now - visitorFetchedAt < VISITOR_TTL_MS) {
            return cachedVisitorData
        }
        return visitorMutex.withLock {
            val recheckNow = System.currentTimeMillis()
            if (!forceRefresh && cachedVisitorData.isNotEmpty() && recheckNow - visitorFetchedAt < VISITOR_TTL_MS) {
                return@withLock cachedVisitorData
            }
            val fromSw = runCatching {
                val raw = httpGetString(
                    url = "https://www.youtube.com/sw.js_data",
                    headers = mapOf("User-Agent" to USER_AGENT_WEB),
                )
                val quoted = quotedVisitorRegex.find(raw)?.groupValues?.getOrNull(1)
                    ?.let { runCatching { URLDecoder.decode(it, "UTF-8") }.getOrDefault(it) }
                quoted?.takeIf { it.length in 16..512 } ?: ""
            }.getOrDefault("")
            val resolved = if (fromSw.isNotEmpty()) fromSw else runCatching {
                val html = httpGetString(
                    url = "https://music.youtube.com/",
                    headers = mapOf("User-Agent" to USER_AGENT_WEB, "Accept-Language" to acceptLanguage()),
                )
                val quoted = quotedVisitorRegex.find(html)?.groupValues?.getOrNull(1)
                    ?.let { runCatching { URLDecoder.decode(it, "UTF-8") }.getOrDefault(it) }
                quoted ?: rawVisitorRegex.find(html)?.value ?: ""
            }.getOrDefault("")
            if (resolved.isNotEmpty()) {
                cachedVisitorData = resolved
                visitorFetchedAt = System.currentTimeMillis()
            }
            cachedVisitorData
        }
    }

    /**
     * Searches YouTube Music songs and returns `(songs, errorMessage)` so failures are never silent in UI.
     */
    suspend fun searchSongsResult(ctx: Context, query: String): Pair<List<GatewayClient.Song>, String> =
        withContext(Dispatchers.IO) {
            init(ctx)
            val cleanQuery = query.trim()
            if (cleanQuery.isEmpty()) return@withContext emptyList<GatewayClient.Song>() to ""
            val filtered = executeSearch(cleanQuery, SONGS_SEARCH_PARAMS)
            if (filtered.first.isNotEmpty()) return@withContext filtered
            val unfiltered = executeSearch(cleanQuery, null)
            if (unfiltered.first.isNotEmpty()) return@withContext unfiltered
            val err = filtered.second.ifBlank { unfiltered.second }
            emptyList<GatewayClient.Song>() to err
        }

    private suspend fun executeSearch(query: String, params: String?): Pair<List<GatewayClient.Song>, String> {
        var lastErr = ""
        for (useVisitor in listOf(true, false)) {
            val res = runCatching {
                val visitor = if (useVisitor) getVisitorData() else ""
                val body = JSONObject().apply {
                    put("context", webRemixContextJson(visitor))
                    put("query", query)
                    if (!params.isNullOrEmpty()) put("params", params)
                }
                val json = postJson(
                    url = "https://music.youtube.com/youtubei/v1/search?prettyPrint=false",
                    body = body,
                    headers = webRemixHeaders(visitor),
                )
                // Search limited aata tha: pehla page hi ~20 gaane deta
                // hai. Continuation page by page aur lao (8 page tak),
                // dedupe videoId se. Page fail ho to jo mila wahi rakho.
                val collected = LinkedHashMap<String, GatewayClient.Song>()
                parseSearchResults(json).forEach { if (it.videoId.isNotBlank()) collected.putIfAbsent(it.videoId, it) }
                var cont = findContinuationToken(json)
                val seenTokens = HashSet<String>()
                var page = 1
                while (!cont.isNullOrBlank() && page < 8 && collected.size < 40 && seenTokens.add(cont)) {
                    val nextBody = JSONObject().apply {
                        put("context", webRemixContextJson(visitor))
                        put("continuation", cont)
                    }
                    val nextJson = runCatching {
                        postJson(
                            url = "https://music.youtube.com/youtubei/v1/search?prettyPrint=false",
                            body = nextBody,
                            headers = webRemixHeaders(visitor),
                        )
                    }.getOrNull() ?: break
                    val batch = ArrayList<GatewayClient.Song>()
                    collectSongsRecursive(nextJson, batch)
                    if (batch.isEmpty()) parseSearchResults(nextJson).forEach { batch.add(it) }
                    batch.forEach { if (it.videoId.isNotBlank()) collected.putIfAbsent(it.videoId, it) }
                    cont = findContinuationToken(nextJson)
                    page++
                }
                // Baaki pages scroll par: continuation save karo.
                // Seen ids bhi rakho taaki duplicate-only page par
                // pagination dead na ho (20-song limit wali galti).
                searchCont = cont; searchVisitor = visitor; searchQuery = query
                searchSeenIds = HashSet(collected.keys)
                collected.values.toList()
            }
            if (res.isSuccess) {
                return res.getOrDefault(emptyList()) to ""
            }
            val msg = res.exceptionOrNull()?.message ?: "connection error"
            Log.w("YTM", "search failed (visitor=$useVisitor): $msg")
            lastErr = msg
            if (useVisitor) cachedVisitorData = ""
        }
        return emptyList<GatewayClient.Song>() to lastErr
    }

    /**
     * Feed songs: login hai to user ka APNA home feed (FEmusic_home —
     * uske country/account ke hisab se), fir explore se supplement.
     * Pehle sirf explore ke 25 gaane aate the, feed song aata hi nahi
     * tha. Ab continuation page by page pura feed load hota hai,
     * koi take() cap nahi.
     */
    suspend fun getTrending(ctx: Context? = null): List<GatewayClient.Song> = withContext(Dispatchers.IO) {
        if (ctx != null) init(ctx)
        val now = System.currentTimeMillis()
        val existing = cachedTrending
        if (existing.isNotEmpty() && now - trendingFetchedAt < TRENDING_TTL_MS) {
            return@withContext existing
        }
        trendingMutex.withLock {
            val checkNow = System.currentTimeMillis()
            if (cachedTrending.isNotEmpty() && checkNow - trendingFetchedAt < TRENDING_TTL_MS) {
                return@withLock cachedTrending
            }
            val collected = LinkedHashMap<String, GatewayClient.Song>()
            fun addAll(items: List<GatewayClient.Song>) {
                items.forEach { song ->
                    if (song.videoId.isNotBlank()) collected.putIfAbsent(song.videoId, song)
                }
            }
            // 1) Apna feed (login pe personal, country account/device se)
            if (authCookie.isNotEmpty()) {
                runCatching { browsePagedSongs("FEmusic_home", maxPages = 6) }
                    .onSuccess { addAll(it) }
                    .onFailure { Log.w("YTM", "home feed failed: ${it.message}") }
            }
            // 2) Explore — feed ke sath supplement, akele bhi chalega
            runCatching { browsePagedSongs("FEmusic_explore", maxPages = 6) }
                .onSuccess { addAll(it) }
                .onFailure { Log.w("YTM", "explore failed: ${it.message}") }

            if (collected.size < 12) {
                addAll(executeSearch("top trending songs", SONGS_SEARCH_PARAMS).first)
            }

            val result = collected.values.toList()
            if (result.isNotEmpty()) {
                cachedTrending = result
                trendingFetchedAt = System.currentTimeMillis()
            }
            result
        }
    }

    /**
     * Loads the signed-in user's Liked Songs from YT Music (VLLM newest-liked-first + FEmusic_liked_videos fallback).
     */
    suspend fun getLikedSongs(ctx: Context, forceRefresh: Boolean = false): Pair<List<GatewayClient.Song>, String> =
        withContext(Dispatchers.IO) {
            init(ctx)
            if (!isLoggedIn(ctx)) return@withContext emptyList<GatewayClient.Song>() to "Sign in to view Liked songs"
            val now = System.currentTimeMillis()
            if (!forceRefresh && cachedLikedSongs.isNotEmpty() && now - likedFetchedAt < LIBRARY_TTL_MS) {
                return@withContext cachedLikedSongs to ""
            }
            likedMutex.withLock {
                val recheck = System.currentTimeMillis()
                if (!forceRefresh && cachedLikedSongs.isNotEmpty() && recheck - likedFetchedAt < LIBRARY_TTL_MS) {
                    return@withLock cachedLikedSongs to ""
                }
                // VLLM (VL + LM) is the real-time Liked Music auto-playlist ordered
                // newest-liked FIRST (even for older-release songs), whereas
                // FEmusic_liked_videos is a library shelf that often returns only page 1
                // or a sticky non-recent sort. Use VLLM primary + FEmusic_liked_videos supplement.
                val vllmRes = runCatching { browsePagedSongs("VLLM", maxPages = 6) }
                val vllmList = vllmRes.getOrDefault(emptyList())
                val shelfRes = if (vllmList.isEmpty()) {
                    runCatching { browsePagedSongs("FEmusic_liked_videos", maxPages = 6, preferRecentlyAdded = true) }
                } else null
                val shelfList = shelfRes?.getOrDefault(emptyList()).orEmpty()
                val finalList = if (vllmList.isNotEmpty()) vllmList else shelfList
                if (finalList.isNotEmpty()) {
                    cachedLikedSongs = finalList
                    likedFetchedAt = System.currentTimeMillis()
                    finalList to ""
                } else if (vllmRes.isSuccess || shelfRes?.isSuccess == true) {
                    // Server ne khali list di = asal me koi liked nahi
                    // (ya sab remove ho gaye). Purana cache saaf karo,
                    // warna TTL ke andar remove kiya gaana wapas dikhta tha.
                    cachedLikedSongs = emptyList()
                    likedFetchedAt = System.currentTimeMillis()
                    emptyList<GatewayClient.Song>() to ""
                } else {
                    val err = (vllmRes.exceptionOrNull() ?: shelfRes?.exceptionOrNull())?.message
                        ?: Lang.t("Could not load Liked songs")
                    Log.w(Lang.t("YTM"), Lang.f("liked failed: %s", err))
                    cachedLikedSongs to if (cachedLikedSongs.isEmpty()) err else ""
                }
            }
        }

    /**
     * Loads songs the signed-in user listens to on YT Music (History + Listen Again / Quick Picks).
     */
    suspend fun getListenHistorySongs(ctx: Context, forceRefresh: Boolean = false): Pair<List<GatewayClient.Song>, String> =
        withContext(Dispatchers.IO) {
            init(ctx)
            if (!isLoggedIn(ctx)) return@withContext emptyList<GatewayClient.Song>() to "Sign in to view listening history"
            val now = System.currentTimeMillis()
            if (!forceRefresh && cachedHistorySongs.isNotEmpty() && now - historyFetchedAt < LIBRARY_TTL_MS) {
                return@withContext cachedHistorySongs to ""
            }
            historyMutex.withLock {
                val recheck = System.currentTimeMillis()
                if (!forceRefresh && cachedHistorySongs.isNotEmpty() && recheck - historyFetchedAt < LIBRARY_TTL_MS) {
                    return@withLock cachedHistorySongs to ""
                }
                val collected = LinkedHashMap<String, GatewayClient.Song>()
                var lastErr = ""

                // 1) Recent listening history
                runCatching { browsePagedSongs("FEmusic_history", maxPages = 6) }
                    .onSuccess { items -> items.forEach { if (it.videoId.isNotBlank()) collected.putIfAbsent(it.videoId, it) } }
                    .onFailure { lastErr = it.message ?: "history failed"; Log.w("YTM", "history failed: $lastErr") }

                // 2) Home "Listen again" / "Quick picks" shelves if few history tracks
                runCatching { browseJson("FEmusic_home") }
                    .onSuccess { home ->
                        val personal = parsePersonalHomeShelves(home)
                        personal.forEach { if (it.videoId.isNotBlank()) collected.putIfAbsent(it.videoId, it) }
                    }
                    .onFailure { if (lastErr.isEmpty()) lastErr = it.message ?: "" }

                val out = collected.values.toList()
                if (out.isNotEmpty()) {
                    cachedHistorySongs = out
                    historyFetchedAt = System.currentTimeMillis()
                    out to ""
                } else {
                    cachedHistorySongs to (lastErr.ifBlank { "No recent listens found" })
                }
            }
        }

    /**
     * Loads the signed-in user's created and saved playlists (FEmusic_liked_playlists).
     */
    suspend fun getUserPlaylists(ctx: Context, forceRefresh: Boolean = false): Pair<List<YtmPlaylist>, String> =
        withContext(Dispatchers.IO) {
            init(ctx)
            if (!isLoggedIn(ctx)) return@withContext emptyList<YtmPlaylist>() to "Sign in to view playlists"
            val now = System.currentTimeMillis()
            if (!forceRefresh && cachedPlaylists.isNotEmpty() && now - playlistsFetchedAt < LIBRARY_TTL_MS) {
                return@withContext cachedPlaylists to ""
            }
            playlistsMutex.withLock {
                val recheck = System.currentTimeMillis()
                if (!forceRefresh && cachedPlaylists.isNotEmpty() && recheck - playlistsFetchedAt < LIBRARY_TTL_MS) {
                    return@withLock cachedPlaylists to ""
                }
                val found = LinkedHashMap<String, YtmPlaylist>()
                var lastErr = ""
                for (browseId in listOf("FEmusic_liked_playlists", "FEmusic_library_landing")) {
                    // Continuation page by page — saari playlists, pehle
                    // page pe rukna nahi.
                    val res = runCatching { browsePagedPlaylists(browseId) }
                    if (res.isSuccess) {
                        res.getOrThrow().forEach { pl ->
                            if (!pl.id.equals("VLSE", true) && !pl.id.equals("SE", true) && !pl.id.equals("VLLM", true)) {
                                found.putIfAbsent(pl.id, pl)
                            }
                        }
                        if (found.isNotEmpty()) break
                    } else {
                        lastErr = res.exceptionOrNull()?.message ?: "Could not load playlists"
                        Log.w("YTM", "playlists ($browseId) failed: $lastErr")
                    }
                }
                val out = found.values.toList()
                if (out.isNotEmpty()) {
                    cachedPlaylists = out
                    playlistsFetchedAt = System.currentTimeMillis()
                    out to ""
                } else {
                    cachedPlaylists to (if (cachedPlaylists.isEmpty()) lastErr else "")
                }
            }
        }

    /**
     * Loads tracks inside a selected YouTube Music playlist.
     */
    suspend fun getPlaylistTracks(
        ctx: Context,
        playlistId: String,
        forceRefresh: Boolean = false,
    ): Pair<List<GatewayClient.Song>, String> = withContext(Dispatchers.IO) {
        init(ctx)
        val normId = if (playlistId.startsWith("VL") || playlistId.startsWith("FE") || playlistId.startsWith("MPRE") || playlistId.startsWith("RD")) {
            playlistId
        } else {
            "VL$playlistId"
        }
        if (!forceRefresh) {
            playlistTracksCache[normId]?.takeIf { it.isNotEmpty() }?.let { return@withContext it to "" }
        }
        val res = runCatching { browsePagedSongs(normId, maxPages = 6) }
        if (res.isSuccess) {
            val tracks = res.getOrDefault(emptyList())
            if (tracks.isNotEmpty()) playlistTracksCache[normId] = tracks
            tracks to ""
        } else {
            val err = res.exceptionOrNull()?.message ?: Lang.t("Could not load playlist")
            Log.w(Lang.t("YTM"), Lang.f("playlist %s failed: %s", normId, err))
            (playlistTracksCache[normId] ?: emptyList()) to err
        }
    }

    private suspend fun browseJson(browseId: String?, continuation: String? = null, params: String? = null): JSONObject {
        var lastErr: Exception? = null
        for (useVisitor in listOf(true, false)) {
            try {
                val visitor = if (useVisitor) getVisitorData() else ""
                val body = JSONObject().apply {
                    put("context", webRemixContextJson(visitor))
                    if (!continuation.isNullOrBlank()) {
                        put("continuation", continuation)
                    } else if (!browseId.isNullOrBlank()) {
                        put("browseId", browseId)
                        if (!params.isNullOrBlank()) put("params", params)
                    }
                }
                val endpoint = "https://music.youtube.com/youtubei/v1/browse?prettyPrint=false"
                return postJson(endpoint, body, webRemixHeaders(visitor))
            } catch (e: Exception) {
                lastErr = e
                if (useVisitor) cachedVisitorData = ""
            }
        }
        throw lastErr ?: IllegalStateException("browse failed")
    }

    /** If a sort dropdown exposes an unselected "Recently added" option, return its continuation or (browseId, params). */
    private fun findRecentlyAddedSort(node: Any?): Pair<String?, String?>? {
        when (node) {
            is JSONObject -> {
                val item = node.optJSONObject("musicMultiSelectMenuItemRenderer")
                    ?: node.optJSONObject("menuNavigationItemRenderer")
                    ?: node.optJSONObject("sortFilterSubMenuItemRenderer")
                if (item != null) {
                    val label = (
                        item.optString("title").takeIf { it.isNotBlank() }
                            ?: runsText(item.optJSONObject("title")?.optJSONArray("runs"))
                            ?: runsText(item.optJSONObject("text")?.optJSONArray("runs"))
                    ).lowercase(Locale.US)
                    val selected = item.optBoolean("selected", false)
                    if (!selected && ("recently added" in label || "newest" in label)) {
                        val cont = item.optJSONObject("continuation")?.optJSONObject("reloadContinuationData")?.optString("continuation")
                            ?: item.optJSONObject("selectedCommand")?.optJSONObject("continuationCommand")?.optString("token")
                        if (!cont.isNullOrBlank()) return cont to null
                        val be = item.optJSONObject("navigationEndpoint")?.optJSONObject("browseEndpoint")
                            ?: item.optJSONObject("command")?.optJSONObject("browseEndpoint")
                        val p = be?.optString("params")?.takeIf { it.isNotBlank() }
                        if (p != null) return null to p
                    }
                }
                val keys = node.keys()
                while (keys.hasNext()) {
                    val found = findRecentlyAddedSort(node.opt(keys.next()))
                    if (found != null) return found
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    val found = findRecentlyAddedSort(node.opt(i))
                    if (found != null) return found
                }
            }
        }
        return null
    }

    private suspend fun browsePagedSongs(browseId: String, maxPages: Int = 25, preferRecentlyAdded: Boolean = false): List<GatewayClient.Song> {
        val collected = LinkedHashMap<String, GatewayClient.Song>()
        val seenTokens = HashSet<String>()
        var root = browseJson(browseId, null)
        if (preferRecentlyAdded) {
            val sortHint = findRecentlyAddedSort(root)
            if (sortHint != null) {
                val resorted = when {
                    !sortHint.first.isNullOrBlank() -> runCatching { browseJson(null, sortHint.first) }.getOrNull()
                    !sortHint.second.isNullOrBlank() -> runCatching { browseJson(browseId, null, sortHint.second) }.getOrNull()
                    else -> null
                }
                if (resorted != null) root = resorted
            }
        }
        val firstBatch = ArrayList<GatewayClient.Song>()
        val targetNode: Any = root.optJSONObject("contents")
            ?.optJSONObject("twoColumnBrowseResultsRenderer")
            ?.optJSONObject("secondaryContents")
            ?: root
        collectSongsRecursive(targetNode, firstBatch)
        firstBatch.forEach { if (it.videoId.isNotBlank()) collected.putIfAbsent(it.videoId, it) }

        var cont = findContinuationToken(targetNode) ?: findContinuationToken(root)
        var page = 1
        while (!cont.isNullOrBlank() && page < maxPages && seenTokens.add(cont)) {
            val nextRoot = runCatching { browseJson(null, cont) }.getOrNull() ?: break
            val nextBatch = ArrayList<GatewayClient.Song>()
            collectSongsRecursive(nextRoot, nextBatch)
            nextBatch.forEach {
                if (it.videoId.isNotBlank()) collected.putIfAbsent(it.videoId, it)
            }
            // Duplicate-only page pe rukna nahi — agli continuation page
            // pe naye gaane ho sakte hain (liked 1500+ wala case).
            cont = findContinuationToken(nextRoot)
            page++
        }
        feedSeenIds[browseId] = HashSet(collected.keys)
        if (!cont.isNullOrBlank()) {
            feedCont[browseId] = cont
            feedSeenTokens[browseId] = seenTokens
        } else feedCont.remove(browseId)
        return collected.values.toList()
    }

    /** Scroll end par agli pages — feed/search/liked/history/playlist sab unlimited. */
    suspend fun loadMoreBrowse(browseId: String, pages: Int = 3): List<GatewayClient.Song> = withContext(Dispatchers.IO) {
        loadMoreMutex.withLock {
            var cont = feedCont[browseId] ?: return@withLock emptyList()
            val seen = feedSeenTokens.getOrPut(browseId) { HashSet() }
            val seenIds = feedSeenIds.getOrPut(browseId) { HashSet() }
            val collected = LinkedHashMap<String, GatewayClient.Song>()
            var page = 0
            // Duplicate-only page aaye to rukna nahi: naye gaane milne
            // tak (ya token khatm hone tak) page badhate raho.
            while (cont.isNotBlank() && page < 10 && (collected.isEmpty() || page < pages) && seen.add(cont)) {
                val root = runCatching { browseJson(null, cont) }.getOrNull() ?: break
                val batch = ArrayList<GatewayClient.Song>()
                collectSongsRecursive(root, batch)
                batch.forEach { if (it.videoId.isNotBlank() && seenIds.add(it.videoId)) collected.putIfAbsent(it.videoId, it) }
                cont = findContinuationToken(root) ?: ""
                page++
            }
            if (cont.isNotBlank()) feedCont[browseId] = cont else feedCont.remove(browseId)
            collected.values.toList()
        }
    }

    suspend fun loadMoreTrending(): List<GatewayClient.Song> {
        val out = LinkedHashMap<String, GatewayClient.Song>()
        if (authCookie.isNotEmpty()) loadMoreBrowse("FEmusic_home").forEach { out.putIfAbsent(it.videoId, it) }
        loadMoreBrowse("FEmusic_explore").forEach { out.putIfAbsent(it.videoId, it) }
        if (out.isEmpty()) loadMoreSearch().forEach { out.putIfAbsent(it.videoId, it) }
        return out.values.toList()
    }

    suspend fun loadMoreSearch(pages: Int = 3): List<GatewayClient.Song> = withContext(Dispatchers.IO) {
        loadMoreMutex.withLock {
            var cont = searchCont ?: return@withLock emptyList()
            val collected = LinkedHashMap<String, GatewayClient.Song>()
            val seen = HashSet<String>()
            var page = 0
            while (cont.isNotBlank() && page < 10 && (collected.isEmpty() || page < pages) && seen.add(cont)) {
                val body = JSONObject().apply {
                    put("context", webRemixContextJson(searchVisitor))
                    put("continuation", cont)
                }
                val json = runCatching {
                    postJson("https://music.youtube.com/youtubei/v1/search?prettyPrint=false", body, webRemixHeaders(searchVisitor))
                }.getOrNull() ?: break
                val batch = ArrayList<GatewayClient.Song>()
                collectSongsRecursive(json, batch)
                if (batch.isEmpty()) parseSearchResults(json).forEach { batch.add(it) }
                batch.forEach { if (it.videoId.isNotBlank() && searchSeenIds.add(it.videoId)) collected.putIfAbsent(it.videoId, it) }
                cont = findContinuationToken(json) ?: ""
                page++
            }
            searchCont = cont.ifBlank { null }
            collected.values.toList()
        }
    }

    private suspend fun browsePagedPlaylists(browseId: String, maxPages: Int = 6): List<YtmPlaylist> {
        val collected = LinkedHashMap<String, YtmPlaylist>()
        val seenTokens = HashSet<String>()
        var root = browseJson(browseId, null)
        var page = 0
        var cont: String? = null
        while (true) {
            val batch = ArrayList<YtmPlaylist>()
            collectPlaylistsRecursive(root, batch)
            batch.forEach { collected.putIfAbsent(it.id, it) }
            page++
            cont = findContinuationToken(root)
            if (page >= maxPages || cont.isNullOrBlank() || !seenTokens.add(cont)) break
            root = runCatching { browseJson(null, cont) }.getOrNull() ?: break
        }
        // Baaki playlists scroll par (unlimited).
        playlistBrowseId = browseId
        playlistCont = cont?.takeIf { it.isNotBlank() && it !in seenTokens }
        playlistSeenTokens.clear(); playlistSeenTokens.addAll(seenTokens)
        playlistSeenIds.clear(); playlistSeenIds.addAll(collected.keys)
        return collected.values.toList()
    }

    suspend fun loadMorePlaylists(pages: Int = 3): List<YtmPlaylist> = withContext(Dispatchers.IO) {
        loadMoreMutex.withLock {
            var cont = playlistCont ?: return@withLock emptyList()
            val collected = LinkedHashMap<String, YtmPlaylist>()
            var page = 0
            while (cont.isNotBlank() && page < 10 && (collected.isEmpty() || page < pages) && playlistSeenTokens.add(cont)) {
                val root = runCatching { browseJson(null, cont) }.getOrNull() ?: break
                val batch = ArrayList<YtmPlaylist>()
                collectPlaylistsRecursive(root, batch)
                batch.forEach { if (playlistSeenIds.add(it.id)) collected.putIfAbsent(it.id, it) }
                cont = findContinuationToken(root) ?: ""
                page++
            }
            playlistCont = cont.ifBlank { null }
            collected.values.toList()
        }
    }

    /**
     * Resolves an instant playable preview stream URL (starts in ~0.3s in MediaPlayer without waiting
     * for full file download) or local disk file path if already cached.
     */
    suspend fun resolvePreviewSource(ctx: Context, song: GatewayClient.Song): PreviewSource? {
        init(ctx)
        val videoId = extractVideoId(song) ?: return null
        cachedAudioFile(ctx, videoId)?.let { file ->
            file.setLastModified(System.currentTimeMillis())
            val updated = song.copy(url = file.absolutePath, provider = MusicProviders.YTMUSIC, videoId = videoId)
            return PreviewSource(file.absolutePath, emptyMap(), updated, isLocal = true)
        }
        return withContext(Dispatchers.IO) {
            val resolved = resolvePlayableCandidate(videoId, song) ?: return@withContext null
            val headers = LinkedHashMap<String, String>().apply {
                put("User-Agent", resolved.profile.userAgent)
                if (resolved.profile.supportsCookies && authCookie.isNotEmpty()) {
                    put("Cookie", authCookie)
                }
            }
            PreviewSource(
                url = resolved.streamUrl,
                headers = headers,
                song = resolved.updatedSong,
                isLocal = false,
            )
        }
    }

    /**
     * Ensures a YouTube Music track has a locally cached M4A/MP4 audio file (downloaded via fast
     * 512KB Range chunks to bypass single-GET throttling) and returns an updated Song pointing to disk.
     */
    suspend fun resolveSongForUse(ctx: Context, song: GatewayClient.Song): GatewayClient.Song? {
        init(ctx)
        if (!isYtMusicUrl(song.url) && song.provider != MusicProviders.YTMUSIC && song.videoId.isBlank()) {
            return song
        }
        if (song.url.startsWith("/") && File(song.url).let { it.exists() && it.length() > 8192L }) {
            return song
        }
        val videoId = extractVideoId(song) ?: return null
        cachedAudioFile(ctx, videoId)?.let { file ->
            if (file.length() > 8192L) {
                file.setLastModified(System.currentTimeMillis())
                return song.copy(url = file.absolutePath, provider = MusicProviders.YTMUSIC, videoId = videoId)
            }
        }

        val mine = CompletableDeferred<GatewayClient.Song?>()
        val existing = resolveLocks.putIfAbsent(videoId, mine)
        if (existing != null) {
            return existing.await()
        }

        return try {
            val resolved = withContext(Dispatchers.IO) {
                downloadAndCacheTrack(ctx, videoId, song)
            }
            mine.complete(resolved)
            resolved
        } catch (t: Throwable) {
            mine.complete(null)
            throw t
        } finally {
            resolveLocks.remove(videoId, mine)
        }
    }

    private data class CandidateStream(
        val profile: PlaybackProfile,
        val streamUrl: String,
        val expectedLen: Long,
        val isMuxedMp4: Boolean,
        val updatedSong: GatewayClient.Song,
    )

    private suspend fun resolvePlayableCandidate(videoId: String, song: GatewayClient.Song): CandidateStream? {
        val hosts = listOf(
            "https://music.youtube.com/youtubei/v1/player?prettyPrint=false",
            "https://www.youtube.com/youtubei/v1/player?prettyPrint=false",
        )
        var visitor = getVisitorData()
        var refreshedVisitor = false

        for (endpoint in hosts) {
            for (profile in playbackProfiles) {
                if (profile.id == "WEB_REMIX" && authCookie.isEmpty()) continue
                var player = callPlayer(endpoint, profile, videoId, visitor)
                var status = player?.optJSONObject("playabilityStatus")?.optString("status").orEmpty()
                if (status == "LOGIN_REQUIRED" && !refreshedVisitor) {
                    visitor = getVisitorData(forceRefresh = true)
                    refreshedVisitor = true
                    player = callPlayer(endpoint, profile, videoId, visitor)
                    status = player?.optJSONObject("playabilityStatus")?.optString("status").orEmpty()
                }
                if (player == null || status != "OK") continue
                val bestFmt = pickBestAudioFormat(player) ?: continue
                val streamUrl = bestFmt.optString("url")
                if (streamUrl.isBlank()) continue
                val expectedLen = bestFmt.optString("contentLength").toLongOrNull() ?: 0L
                val isMuxedMp4 = bestFmt.optInt("itag") == 18 ||
                    bestFmt.optString("mimeType").startsWith("video/", ignoreCase = true)
                val exactDurSec = parseDurationFromPlayer(player, bestFmt, song.durationSec)
                return CandidateStream(
                    profile = profile,
                    streamUrl = streamUrl,
                    expectedLen = expectedLen,
                    isMuxedMp4 = isMuxedMp4,
                    updatedSong = song.copy(
                        durationSec = exactDurSec,
                        provider = MusicProviders.YTMUSIC,
                        videoId = videoId,
                    ),
                )
            }
        }
        return null
    }

    private suspend fun downloadAndCacheTrack(
        ctx: Context,
        videoId: String,
        song: GatewayClient.Song,
    ): GatewayClient.Song? {
        val dir = File(ctx.cacheDir, CACHE_DIR_NAME).apply { mkdirs() }
        pruneCache(dir)
        val hosts = listOf(
            "https://music.youtube.com/youtubei/v1/player?prettyPrint=false",
            "https://www.youtube.com/youtubei/v1/player?prettyPrint=false",
        )
        var visitor = getVisitorData()
        var refreshedVisitor = false

        for (endpoint in hosts) {
            for (profile in playbackProfiles) {
                if (profile.id == "WEB_REMIX" && authCookie.isEmpty()) continue
                var player = callPlayer(endpoint, profile, videoId, visitor)
                var status = player?.optJSONObject("playabilityStatus")?.optString("status").orEmpty()
                if (status == "LOGIN_REQUIRED" && !refreshedVisitor) {
                    visitor = getVisitorData(forceRefresh = true)
                    refreshedVisitor = true
                    player = callPlayer(endpoint, profile, videoId, visitor)
                    status = player?.optJSONObject("playabilityStatus")?.optString("status").orEmpty()
                }
                if (player == null || status != "OK") continue

                val bestFmt = pickBestAudioFormat(player) ?: continue
                val streamUrl = bestFmt.optString("url")
                if (streamUrl.isBlank()) continue

                val expectedLen = bestFmt.optString("contentLength").toLongOrNull() ?: 0L
                val isMuxedMp4 = bestFmt.optInt("itag") == 18 ||
                    bestFmt.optString("mimeType").startsWith("video/", ignoreCase = true)
                val ext = if (isMuxedMp4) "mp4" else "m4a"
                val outFile = File(dir, "$videoId.$ext")
                val tmpFile = File(dir, "$videoId.$ext.tmp")
                if (tmpFile.exists()) tmpFile.delete()

                val extraHeaders = if (profile.supportsCookies && authCookie.isNotEmpty()) {
                    mapOf("User-Agent" to profile.userAgent, "Cookie" to authCookie)
                } else {
                    mapOf("User-Agent" to profile.userAgent)
                }

                // Prefer 512KB chunked Range downloads when contentLength is known (avoids 50KB/s throttling on single GET).
                val ok = if (expectedLen > 0L) {
                    downloadChunkedToFile(streamUrl, extraHeaders, tmpFile, expectedLen) ||
                        run {
                            tmpFile.delete()
                            downloadStreamToFile(streamUrl, extraHeaders, tmpFile, expectedLen)
                        }
                } else {
                    downloadStreamToFile(streamUrl, extraHeaders, tmpFile, expectedLen)
                }

                if (ok && hasValidMp4Header(tmpFile)) {
                    if (outFile.exists()) outFile.delete()
                    if (tmpFile.renameTo(outFile)) {
                        val exactDurSec = parseDurationFromPlayer(player, bestFmt, song.durationSec)
                        return song.copy(
                            url = outFile.absolutePath,
                            durationSec = exactDurSec,
                            provider = MusicProviders.YTMUSIC,
                            videoId = videoId,
                        )
                    }
                }
                tmpFile.delete()
            }
        }
        return null
    }

    private fun callPlayer(
        endpoint: String,
        profile: PlaybackProfile,
        videoId: String,
        visitorData: String,
    ): JSONObject? {
        return runCatching {
            val gl = currentCountry()
            val effVisitor = if (profile.skipVisitor) "" else visitorData
            val clientObj = JSONObject().apply {
                put("clientName", profile.clientName)
                put("clientVersion", profile.clientVersion)
                put("userAgent", profile.userAgent)
                put("osName", profile.osName)
                put("osVersion", profile.osVersion)
                put("deviceMake", profile.deviceMake)
                put("deviceModel", profile.deviceModel)
                if (profile.androidSdkVersion != null) put("androidSdkVersion", profile.androidSdkVersion)
                if (profile.platform != null) put("platform", profile.platform)
                put("hl", currentLanguage())
                if (gl.isNotEmpty()) put("gl", gl)
                if (effVisitor.isNotEmpty()) put("visitorData", effVisitor)
            }
            val contextObj = JSONObject().put("client", clientObj)
            if (profile.supportsCookies && authDataSyncId.isNotEmpty()) {
                contextObj.put("user", JSONObject().put("onBehalfOfUser", authDataSyncId))
            }
            val body = JSONObject().apply {
                put("context", contextObj)
                put("videoId", videoId)
                put(
                    "playbackContext",
                    JSONObject().put(
                        "contentPlaybackContext",
                        JSONObject().put("html5Preference", "HTML5_PREF_WANTS"),
                    ),
                )
                put("contentCheckOk", true)
                put("racyCheckOk", true)
            }
            val headers = LinkedHashMap<String, String>().apply {
                put("User-Agent", profile.userAgent)
                put("X-YouTube-Client-Name", profile.clientId)
                put("X-YouTube-Client-Version", profile.clientVersion)
                if (effVisitor.isNotEmpty()) put("X-Goog-Visitor-Id", effVisitor)
                if (profile.supportsCookies && authCookie.isNotEmpty()) {
                    put("Cookie", authCookie)
                    put("Origin", "https://music.youtube.com")
                    put("X-Origin", "https://music.youtube.com")
                    put("Referer", "https://music.youtube.com/")
        put("Accept-Language", acceptLanguage())
                    buildSapisidAuthHeader(authCookie)?.let { put("Authorization", it) }
                    put("X-Goog-AuthUser", authUserIdx)
                }
            }
            postJson(endpoint, body, headers)
        }.onFailure {
            Log.w("YTM", "player ${profile.id} failed for $videoId: ${it.message}")
        }.getOrNull()
    }

    private fun pickBestAudioFormat(player: JSONObject): JSONObject? {
        val streamingData = player.optJSONObject("streamingData") ?: return null
        val candidates = ArrayList<JSONObject>()
        streamingData.optJSONArray("adaptiveFormats")?.let { arr ->
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val url = obj.optString("url")
                val mime = obj.optString("mimeType")
                val itag = obj.optInt("itag")
                if (url.isNotBlank() && (mime.startsWith("audio/mp4") || itag == 140 || itag == 139 || itag == 141)) {
                    candidates.add(obj)
                }
            }
        }
        if (candidates.isNotEmpty()) {
            candidates.firstOrNull { it.optInt("itag") == 140 }?.let { return it }
            return candidates.maxByOrNull { it.optInt("bitrate", 0) }
        }
        streamingData.optJSONArray("formats")?.let { arr ->
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                if (obj.optString("url").isNotBlank() && obj.optInt("itag") == 18) {
                    return obj
                }
            }
        }
        return null
    }

    private fun parseDurationFromPlayer(player: JSONObject, fmt: JSONObject, fallbackSec: Int): Int {
        val lenSec = player.optJSONObject("videoDetails")?.optString("lengthSeconds")?.toIntOrNull()
        if (lenSec != null && lenSec > 0) return lenSec
        val approxSec = (fmt.optString("approxDurationMs").toLongOrNull() ?: 0L) / 1000L
        return if (approxSec > 0L) approxSec.toInt() else fallbackSec
    }

    private fun downloadChunkedToFile(
        streamUrl: String,
        headers: Map<String, String>,
        dest: File,
        expectedLen: Long,
    ): Boolean {
        if (expectedLen <= 0L) return false
        val totalChunks = ((expectedLen + CHUNK_SIZE_BYTES - 1L) / CHUNK_SIZE_BYTES).toInt().coerceAtLeast(1)
        val workers = minOf(3, totalChunks)
        val nextIdx = AtomicInteger(0)
        val failed = AtomicBoolean(false)
        val downloaded = AtomicInteger(0)
        val pool = Executors.newFixedThreadPool(workers)
        return try {
            RandomAccessFile(dest, "rw").use { raf ->
                raf.setLength(expectedLen)
                val rafLock = Any()
                val tasks = (0 until workers).map {
                    pool.submit {
                        val buf = ByteArray(16 * 1024)
                        val chunkBuf = java.io.ByteArrayOutputStream(CHUNK_SIZE_BYTES)
                        while (!failed.get()) {
                            val idx = nextIdx.getAndIncrement()
                            if (idx >= totalChunks) break
                            val start = idx.toLong() * CHUNK_SIZE_BYTES
                            val end = minOf(start + CHUNK_SIZE_BYTES - 1L, expectedLen - 1L)
                            var okChunk = false
                            for (attempt in 0 until 3) {
                                if (failed.get()) break
                                chunkBuf.reset()
                                val res = runCatching {
                                    val conn = (URL(streamUrl).openConnection() as HttpURLConnection).apply {
                                        requestMethod = "GET"
                                        connectTimeout = 6_000
                                        readTimeout = 9_000
                                        instanceFollowRedirects = true
                                        headers.forEach { (k, v) -> setRequestProperty(k, v) }
                                        setRequestProperty("Range", "bytes=$start-$end")
                                    }
                                    try {
                                        val code = conn.responseCode
                                        if (code !in 200..299) {
                                            if (code == 403 || code == 404 || code == 410) {
                                                failed.set(true)
                                            }
                                            return@runCatching false
                                        }
                                        conn.inputStream.use { inp ->
                                            while (true) {
                                                val n = inp.read(buf)
                                                if (n < 0) break
                                                chunkBuf.write(buf, 0, n)
                                            }
                                        }
                                        chunkBuf.size() > 0
                                    } finally {
                                        conn.disconnect()
                                    }
                                }.getOrDefault(false)
                                if (res) {
                                    okChunk = true
                                    break
                                }
                                if (attempt < 2 && !failed.get()) {
                                    runCatching { Thread.sleep(250L * (attempt + 1)) }
                                }
                            }
                            if (!okChunk) {
                                failed.set(true)
                                break
                            }
                            val bytes = chunkBuf.toByteArray()
                            synchronized(rafLock) {
                                raf.seek(start)
                                raf.write(bytes)
                            }
                            downloaded.addAndGet(bytes.size)
                        }
                    }
                }
                for (t in tasks) t.get()
            }
            val got = downloaded.get().toLong()
            !failed.get() && got >= (expectedLen * 95L) / 100L && got >= 8192L
        } catch (t: Throwable) {
            Log.w("YTM", "chunked download failed: ${t.message}")
            false
        } finally {
            pool.shutdownNow()
        }
    }

    private fun downloadStreamToFile(
        streamUrl: String,
        headers: Map<String, String>,
        dest: File,
        expectedLen: Long,
    ): Boolean {
        return runCatching {
            val conn = (URL(streamUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 6_000
                readTimeout = 12_000
                instanceFollowRedirects = true
                headers.forEach { (k, v) -> setRequestProperty(k, v) }
            }
            try {
                if (conn.responseCode !in 200..299) return@runCatching false
                var total = 0L
                conn.inputStream.use { input ->
                    FileOutputStream(dest).use { out ->
                        val buf = ByteArray(16 * 1024)
                        while (true) {
                            val n = input.read(buf)
                            if (n < 0) break
                            out.write(buf, 0, n)
                            total += n
                        }
                    }
                }
                if (total < 8192L) return@runCatching false
                if (expectedLen > 0L && total < (expectedLen * 95L) / 100L) return@runCatching false
                true
            } finally {
                conn.disconnect()
            }
        }.onFailure {
            Log.w("YTM", "download failed: ${it.message}")
        }.getOrDefault(false)
    }

    private fun hasValidMp4Header(file: File): Boolean {
        if (!file.exists() || file.length() < 12L) return false
        return runCatching {
            file.inputStream().use { inp ->
                val header = ByteArray(12)
                if (inp.read(header) < 8) return@use false
                header[4] == 'f'.code.toByte() &&
                    header[5] == 't'.code.toByte() &&
                    header[6] == 'y'.code.toByte() &&
                    header[7] == 'p'.code.toByte()
            }
        }.getOrDefault(false)
    }

    private fun cachedAudioFile(ctx: Context, videoId: String): File? {
        val dir = File(ctx.cacheDir, CACHE_DIR_NAME)
        val m4a = File(dir, "$videoId.m4a")
        if (m4a.exists() && m4a.length() > 8192L) return m4a
        val mp4 = File(dir, "$videoId.mp4")
        if (mp4.exists() && mp4.length() > 8192L) return mp4
        return null
    }

    private fun pruneCache(dir: File) {
        val files = dir.listFiles()?.filter { it.isFile && !it.name.endsWith(".tmp") }?.sortedBy { it.lastModified() }
            ?: return
        var totalSize = files.sumOf { it.length() }
        var remaining = files.size
        for (f in files) {
            if (remaining <= MAX_CACHED_FILES && totalSize <= MAX_CACHE_BYTES) break
            totalSize -= f.length()
            remaining--
            f.delete()
        }
    }

    /**
     * Fetches time-synced lyrics for a YouTube Music song in priority order:
     * 1) YouTube Music native timedLyricsData (next -> ANDROID_MUSIC browse)
     * 2) BetterLyrics TTML word/line timing
     * 3) Existing LRCLIB gateway matcher (via GatewayClient.getLyrics, untouched)
     * 4) KuGou LRC fallback
     */
    suspend fun getSyncedLyrics(
        videoId: String?,
        title: String,
        artist: String,
        durationSec: Int = 0,
    ): List<Pair<Long, String>> = withContext(Dispatchers.IO) {
        val cleanId = videoId?.trim().orEmpty()
        val cacheKey = if (cleanId.isNotEmpty()) {
            "id:$cleanId"
        } else {
            "meta:${title.trim().lowercase(Locale.US)}|${artist.trim().lowercase(Locale.US)}"
        }
        lyricsCache[cacheKey]?.let { return@withContext it }

        val cleanTitle = cleanTitleForLyrics(title)
        val cleanArtist = cleanArtistForLyrics(artist)

        val resolved =
            (if (cleanId.isNotEmpty()) fetchYtMusicNativeTimedLyrics(cleanId) else emptyList())
                .takeIf { it.isNotEmpty() }
                ?: fetchBetterLyrics(cleanTitle, cleanArtist, durationSec).takeIf { it.isNotEmpty() }
                ?: GatewayClient.getLyrics(cleanTitle, cleanArtist, durationSec).takeIf { it.isNotEmpty() }
                ?: fetchKuGouLyrics(cleanTitle, cleanArtist, durationSec).takeIf { it.isNotEmpty() }
                ?: emptyList()

        if (resolved.isNotEmpty()) {
            lyricsCache[cacheKey] = resolved
        }
        resolved
    }

    private suspend fun fetchYtMusicNativeTimedLyrics(videoId: String): List<Pair<Long, String>> {
        return runCatching {
            val visitor = getVisitorData()
            val nextBody = JSONObject().apply {
                put("context", webRemixContextJson(visitor))
                put("videoId", videoId)
            }
            val nextRes = postJson(
                url = "https://music.youtube.com/youtubei/v1/next?prettyPrint=false",
                body = nextBody,
                headers = webRemixHeaders(visitor),
            )
            val browseId = findLyricsBrowseId(nextRes) ?: return@runCatching emptyList()

            val gl = currentCountry()
            val androidClient = JSONObject().apply {
                put("clientName", "ANDROID_MUSIC")
                put("clientVersion", "8.25.52")
                put("osName", "Android")
                put("osVersion", "14")
                put("androidSdkVersion", "34")
                put("hl", currentLanguage())
                if (gl.isNotEmpty()) put("gl", gl)
                if (visitor.isNotEmpty()) put("visitorData", visitor)
            }
            val browseBody = JSONObject().apply {
                put("context", JSONObject().put("client", androidClient))
                put("browseId", browseId)
            }
            val browseHeaders = LinkedHashMap<String, String>().apply {
                put("User-Agent", "com.google.android.apps.youtube.music/8.25.52 (Linux; U; Android 14) gzip")
                put("X-YouTube-Client-Name", "21")
                put("X-YouTube-Client-Version", "8.25.52")
                if (authCookie.isNotEmpty()) put("Cookie", authCookie)
            }
            val browseRes = postJson(
                url = "https://music.youtube.com/youtubei/v1/browse?prettyPrint=false",
                body = browseBody,
                headers = browseHeaders,
            )
            val arr = findJsonArrayRecursive(browseRes, "timedLyricsData") ?: return@runCatching emptyList()
            val lines = ArrayList<Pair<Long, String>>(arr.length())
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val text = obj.optString("lyricLine").trim()
                if (text.isEmpty()) continue
                val startMs = obj.optJSONObject("cueRange")?.optString("startTimeMilliseconds")?.toLongOrNull() ?: continue
                lines.add(startMs to text)
            }
            if (lines.any { it.first > 0L }) lines.sortedBy { it.first } else emptyList()
        }.onFailure {
            Log.w("YTM", "native lyrics failed for $videoId: ${it.message}")
        }.getOrDefault(emptyList())
    }

    private fun fetchBetterLyrics(title: String, artist: String, durationSec: Int): List<Pair<Long, String>> {
        if (title.isBlank()) return emptyList()
        return runCatching {
            val url = buildString {
                append("https://lyrics-api.boidu.dev/getLyrics?s=")
                append(URLEncoder.encode(title, "UTF-8"))
                if (artist.isNotBlank()) {
                    append("&a=").append(URLEncoder.encode(artist, "UTF-8"))
                }
                if (durationSec > 0) {
                    append("&d=").append(durationSec)
                }
            }
            val raw = httpGetString(url, mapOf("User-Agent" to "WhatsAyX/1.0", "Accept" to "application/json"))
            val ttml = JSONObject(raw).optString("ttml")
            if (ttml.isBlank()) return@runCatching emptyList()
            parseTtmlToLines(ttml)
        }.onFailure {
            Log.w("YTM", "betterlyrics failed: ${it.message}")
        }.getOrDefault(emptyList())
    }

    private fun parseTtmlToLines(ttml: String): List<Pair<Long, String>> {
        val result = ArrayList<Pair<Long, String>>()
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        parser.setInput(StringReader(ttml))

        var inP = false
        var pBeginMs = -1L
        val lineBuf = StringBuilder()
        var depthInsideP = 0
        var skipDepth = 0

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    val tag = parser.name?.lowercase(Locale.US).orEmpty()
                    if (!inP && tag == "p") {
                        inP = true
                        depthInsideP = 1
                        skipDepth = 0
                        lineBuf.setLength(0)
                        pBeginMs = parseTtmlTimestampMs(parser.getAttributeValue(null, "begin"))
                    } else if (inP) {
                        depthInsideP++
                        val role = parser.getAttributeValue(null, "ttm:role")
                        if (tag.contains("translation") || role == "x-translation" || role == "x-roman") {
                            skipDepth = depthInsideP
                        }
                    }
                }
                XmlPullParser.TEXT -> {
                    if (inP && skipDepth == 0) {
                        lineBuf.append(parser.text.orEmpty())
                    }
                }
                XmlPullParser.END_TAG -> {
                    val tag = parser.name?.lowercase(Locale.US).orEmpty()
                    if (inP) {
                        if (depthInsideP == skipDepth) skipDepth = 0
                        depthInsideP--
                        if (tag == "p" && depthInsideP == 0) {
                            val txt = lineBuf.toString().replace(Regex("\\s+"), " ").trim()
                            if (txt.isNotEmpty() && pBeginMs >= 0L) {
                                result.add(pBeginMs to txt)
                            }
                            inP = false
                        }
                    }
                }
            }
            event = parser.next()
        }
        return if (result.size >= 2) result.sortedBy { it.first } else emptyList()
    }

    private fun parseTtmlTimestampMs(raw: String?): Long {
        if (raw.isNullOrBlank()) return -1L
        val s = raw.trim()
        if (s.endsWith("ms")) return s.dropLast(2).toDoubleOrNull()?.toLong() ?: -1L
        if (s.endsWith("s")) return ((s.dropLast(1).toDoubleOrNull() ?: return -1L) * 1000.0).toLong()
        val parts = s.split(':')
        return when (parts.size) {
            1 -> ((parts[0].toDoubleOrNull() ?: return -1L) * 1000.0).toLong()
            2 -> {
                val mins = parts[0].toLongOrNull() ?: return -1L
                val secs = parts[1].toDoubleOrNull() ?: return -1L
                mins * 60_000L + (secs * 1000.0).toLong()
            }
            3 -> {
                val hrs = parts[0].toLongOrNull() ?: return -1L
                val mins = parts[1].toLongOrNull() ?: return -1L
                val secs = parts[2].toDoubleOrNull() ?: return -1L
                hrs * 3_600_000L + mins * 60_000L + (secs * 1000.0).toLong()
            }
            else -> -1L
        }
    }

    private fun fetchKuGouLyrics(title: String, artist: String, durationSec: Int): List<Pair<Long, String>> {
        if (title.isBlank()) return emptyList()
        return runCatching {
            val kw = listOf(title, artist).filter { it.isNotBlank() }.joinToString(" - ")
            val durMs = if (durationSec > 0) durationSec * 1000 else 0
            val searchUrl = "https://lyrics.kugou.com/search?ver=1&man=yes&client=pc&keyword=" +
                URLEncoder.encode(kw, "UTF-8") +
                if (durMs > 0) "&duration=$durMs" else ""
            val searchJson = JSONObject(httpGetString(searchUrl, mapOf("User-Agent" to USER_AGENT_WEB)))
            val candidates = searchJson.optJSONArray("candidates") ?: return@runCatching emptyList()
            if (candidates.length() == 0) return@runCatching emptyList()

            var bestObj: JSONObject? = null
            var bestDiff = Double.MAX_VALUE
            for (i in 0 until candidates.length()) {
                val c = candidates.optJSONObject(i) ?: continue
                val dRaw = c.optLong("duration", -1L)
                val diff = if (durationSec > 0 && dRaw > 0L) {
                    val dSec = abs(dRaw - durationSec).toDouble()
                    val dMs = abs(dRaw - durationSec * 1000L) / 1000.0
                    minOf(dSec, dMs)
                } else 0.0
                if (bestObj == null || diff < bestDiff) {
                    bestDiff = diff
                    bestObj = c
                }
            }
            val picked = bestObj ?: return@runCatching emptyList()
            if (durationSec > 0 && bestDiff > 8.0) return@runCatching emptyList()

            val id = picked.optString("id")
            val key = picked.optString("accesskey")
            if (id.isBlank() || key.isBlank()) return@runCatching emptyList()
            val dlUrl = "https://lyrics.kugou.com/download?ver=1&client=pc&id=$id&accesskey=$key&fmt=lrc&charset=utf8"
            val dlJson = JSONObject(httpGetString(dlUrl, mapOf("User-Agent" to USER_AGENT_WEB)))
            val encoded = dlJson.optString("content")
            if (encoded.isBlank()) return@runCatching emptyList()
            val lrcText = String(Base64.decode(encoded, Base64.DEFAULT), Charsets.UTF_8)
            parseLrcLines(lrcText)
        }.onFailure {
            Log.w("YTM", "kugou failed: ${it.message}")
        }.getOrDefault(emptyList())
    }

    private fun parseLrcLines(lrc: String): List<Pair<Long, String>> {
        val out = ArrayList<Pair<Long, String>>()
        for (rawLine in lrc.lineSequence()) {
            val line = rawLine.trim()
            val matches = lrcLineRegex.findAll(line).toList()
            if (matches.isEmpty()) continue
            val text = lrcLineRegex.replace(line, "").trim()
            if (text.isEmpty() || text.startsWith("ti:") || text.startsWith("ar:")) continue
            for (m in matches) {
                val mins = m.groupValues[1].toLongOrNull() ?: continue
                val secs = m.groupValues[2].toLongOrNull() ?: continue
                val msStr = m.groupValues[3]
                val ms = when (msStr.length) {
                    0 -> 0L
                    1 -> (msStr.toLongOrNull() ?: 0L) * 100L
                    2 -> (msStr.toLongOrNull() ?: 0L) * 10L
                    else -> msStr.take(3).toLongOrNull() ?: 0L
                }
                out.add((mins * 60_000L + secs * 1_000L + ms) to text)
            }
        }
        return if (out.size >= 2) out.sortedBy { it.first } else emptyList()
    }

    private fun parseSearchResults(root: JSONObject): List<GatewayClient.Song> {
        val out = ArrayList<GatewayClient.Song>()
        val seen = HashSet<String>()
        val tabs = root.optJSONObject("contents")
            ?.optJSONObject("tabbedSearchResultsRenderer")
            ?.optJSONArray("tabs")
        val secList = tabs?.optJSONObject(0)
            ?.optJSONObject("tabRenderer")
            ?.optJSONObject("content")
            ?.optJSONObject("sectionListRenderer")
            ?.optJSONArray("contents")
        if (secList != null) {
            for (i in 0 until secList.length()) {
                val section = secList.optJSONObject(i) ?: continue
                section.optJSONObject("musicCardShelfRenderer")?.let { card ->
                    parseCardShelf(card)?.let { song ->
                        if (seen.add(song.videoId)) out.add(song)
                    }
                    card.optJSONArray("contents")?.let { cc ->
                        for (j in 0 until cc.length()) {
                            cc.optJSONObject(j)?.optJSONObject("musicResponsiveListItemRenderer")?.let { r ->
                                parseResponsiveItem(r)?.let { s -> if (seen.add(s.videoId)) out.add(s) }
                            }
                        }
                    }
                }
                val shelf = section.optJSONObject("musicShelfRenderer") ?: continue
                val contents = shelf.optJSONArray("contents") ?: continue
                for (j in 0 until contents.length()) {
                    val renderer = contents.optJSONObject(j)?.optJSONObject("musicResponsiveListItemRenderer") ?: continue
                    val song = parseResponsiveItem(renderer) ?: continue
                    if (seen.add(song.videoId)) out.add(song)
                }
            }
        }
        if (out.isEmpty()) {
            val recursive = ArrayList<GatewayClient.Song>()
            collectSongsRecursive(root, recursive)
            for (s in recursive) {
                if (seen.add(s.videoId)) out.add(s)
            }
        }
        return out
    }

    private fun parseCardShelf(card: JSONObject): GatewayClient.Song? {
        val titleObj = card.optJSONObject("title") ?: return null
        val runs = titleObj.optJSONArray("runs") ?: return null
        val title = runsText(runs).trim()
        if (title.isBlank()) return null
        val videoId = runs.optJSONObject(0)
            ?.optJSONObject("navigationEndpoint")
            ?.optJSONObject("watchEndpoint")
            ?.optString("videoId")?.trim()
            ?.takeIf { it.length == 11 }
            ?: card.optJSONObject("onTap")?.optJSONObject("watchEndpoint")?.optString("videoId")?.trim()?.takeIf { it.length == 11 }
            ?: return null
        val sub = runsText(card.optJSONObject("subtitle")?.optJSONArray("runs"))
        val artist = sub.split("•", "·").firstOrNull { !playsRegex.containsMatchIn(it) && it.lowercase(Locale.US) != "song" }?.trim().orEmpty()
            .ifBlank { "YouTube Music" }
        val dur = sub.split("•", "·").firstNotNullOfOrNull { parseDurationSeconds(it).takeIf { d -> d > 0 } } ?: 0
        val thumb = extractHighResThumb(card.optJSONObject("thumbnail"))
        return GatewayClient.Song(
            title = title,
            artist = artist,
            image = thumb,
            url = "$URL_PREFIX$videoId",
            durationSec = dur,
            provider = MusicProviders.YTMUSIC,
            videoId = videoId,
        )
    }

    private fun parsePersonalHomeShelves(root: JSONObject): List<GatewayClient.Song> {
        val out = ArrayList<GatewayClient.Song>()
        val seen = HashSet<String>()
        val secList = root.optJSONObject("contents")
            ?.optJSONObject("singleColumnBrowseResultsRenderer")
            ?.optJSONArray("tabs")
            ?.optJSONObject(0)
            ?.optJSONObject("tabRenderer")
            ?.optJSONObject("content")
            ?.optJSONObject("sectionListRenderer")
            ?.optJSONArray("contents")
            ?: findJsonArrayRecursive(root.optJSONObject("contents"), "contents")
            ?: return out
        val personalHints = listOf("listen again", "quick picks", "forgotten", "favorites", "favourites", "your ")
        for (i in 0 until secList.length()) {
            val section = secList.optJSONObject(i) ?: continue
            val shelf = section.optJSONObject("musicCarouselShelfRenderer")
                ?: section.optJSONObject("musicShelfRenderer")
                ?: continue
            val headerRuns = shelf.optJSONObject("header")
                ?.optJSONObject("musicCarouselShelfBasicHeaderRenderer")
                ?.optJSONObject("title")?.optJSONArray("runs")
                ?: shelf.optJSONObject("title")?.optJSONArray("runs")
            val heading = runsText(headerRuns).trim().lowercase(Locale.US)
            if (heading.isNotBlank() && personalHints.none { heading.contains(it) }) continue
            val items = ArrayList<GatewayClient.Song>()
            collectSongsRecursive(shelf, items)
            items.forEach { if (it.videoId.isNotBlank() && seen.add(it.videoId)) out.add(it) }
        }
        return out
    }

    private fun collectPlaylistsRecursive(node: Any?, out: MutableList<YtmPlaylist>) {
        when (node) {
            is JSONObject -> {
                node.optJSONObject("musicTwoRowItemRenderer")?.let { r ->
                    parsePlaylistTwoRow(r)?.let(out::add)
                    return
                }
                node.optJSONObject("musicResponsiveListItemRenderer")?.let { r ->
                    parsePlaylistResponsiveRow(r)?.let(out::add)
                    return
                }
                val keys = node.keys()
                while (keys.hasNext()) {
                    collectPlaylistsRecursive(node.opt(keys.next()), out)
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    collectPlaylistsRecursive(node.opt(i), out)
                }
            }
        }
    }

    private fun parsePlaylistTwoRow(item: JSONObject): YtmPlaylist? {
        val browseId = item.optJSONObject("navigationEndpoint")
            ?.optJSONObject("browseEndpoint")
            ?.optString("browseId")?.trim()
            ?.takeIf { it.isPlaylistBrowseId() }
            ?: return null
        val title = runsText(item.optJSONObject("title")?.optJSONArray("runs")).trim()
        if (title.isBlank()) return null
        val subtitle = runsText(item.optJSONObject("subtitle")?.optJSONArray("runs")).trim()
        val thumb = extractHighResThumb(item.optJSONObject("thumbnailRenderer"))
        return YtmPlaylist(id = browseId, title = title, subtitle = subtitle, image = thumb)
    }

    private fun parsePlaylistResponsiveRow(item: JSONObject): YtmPlaylist? {
        val browseId = item.optJSONObject("navigationEndpoint")
            ?.optJSONObject("browseEndpoint")
            ?.optString("browseId")?.trim()
            ?.takeIf { it.isPlaylistBrowseId() }
            ?: return null
        val flex = item.optJSONArray("flexColumns") ?: return null
        val title = flexColumnText(flex.optJSONObject(0))
        if (title.isBlank()) return null
        val subtitle = flexColumnText(flex.optJSONObject(1))
        val thumb = extractHighResThumb(item.optJSONObject("thumbnail"))
        return YtmPlaylist(id = browseId, title = title, subtitle = subtitle, image = thumb)
    }

    private fun String.isPlaylistBrowseId(): Boolean =
        startsWith("VL") || startsWith("PL") || startsWith("OLAK") || startsWith("RDCLAK")

    private fun findContinuationToken(node: Any?): String? {
        when (node) {
            is JSONObject -> {
                node.optJSONObject("nextContinuationData")?.optString("continuation")
                    ?.takeIf { it.isNotBlank() }?.let { return it }
                node.optJSONObject("continuationCommand")?.optString("token")
                    ?.takeIf { it.isNotBlank() }?.let { return it }
                val keys = node.keys()
                while (keys.hasNext()) {
                    val found = findContinuationToken(node.opt(keys.next()))
                    if (found != null) return found
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    val found = findContinuationToken(node.opt(i))
                    if (found != null) return found
                }
            }
        }
        return null
    }

    private fun collectSongsRecursive(node: Any?, out: MutableList<GatewayClient.Song>) {
        when (node) {
            is JSONObject -> {
                node.optJSONObject("musicResponsiveListItemRenderer")?.let { r ->
                    parseResponsiveItem(r)?.let(out::add)
                    return
                }
                node.optJSONObject("musicTwoRowItemRenderer")?.let { r ->
                    parseTwoRowItem(r)?.let(out::add)
                    return
                }
                node.optJSONObject("musicCardShelfRenderer")?.let { card ->
                    parseCardShelf(card)?.let(out::add)
                    // card ke andar ke rows bhi lo, sirf header nahi
                    card.optJSONArray("contents")?.let { collectSongsRecursive(it, out) }
                    return
                }
                val keys = node.keys()
                while (keys.hasNext()) {
                    collectSongsRecursive(node.opt(keys.next()), out)
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    collectSongsRecursive(node.opt(i), out)
                }
            }
        }
    }

    private fun parseResponsiveItem(item: JSONObject): GatewayClient.Song? {
        val flexColumns = item.optJSONArray("flexColumns") ?: return null
        val videoId = extractRendererVideoId(item, flexColumns) ?: return null
        val title = flexColumnText(flexColumns.optJSONObject(0))
        if (title.isBlank()) return null

        val subtitleParts = ArrayList<String>()
        for (i in 1 until flexColumns.length()) {
            val raw = flexColumnText(flexColumns.optJSONObject(i))
            if (raw.isNotBlank()) {
                raw.split("•", "·").map { it.trim() }.filter { it.isNotEmpty() }.forEach(subtitleParts::add)
            }
        }

        var durationSec = 0
        val cleanMeta = ArrayList<String>()
        for (part in subtitleParts) {
            val parsedDur = parseDurationSeconds(part)
            if (parsedDur > 0) {
                durationSec = parsedDur
            } else if (!playsRegex.containsMatchIn(part) && part.lowercase(Locale.US) !in setOf("song", "video", "single")) {
                cleanMeta.add(part)
            }
        }
        if (durationSec > 7200) return null

        val artist = cleanMeta.firstOrNull().orEmpty().ifBlank { "YouTube Music" }
        val thumb = extractHighResThumb(item.optJSONObject("thumbnail"))
        return GatewayClient.Song(
            title = title,
            artist = artist,
            image = thumb,
            url = "$URL_PREFIX$videoId",
            durationSec = durationSec,
            provider = MusicProviders.YTMUSIC,
            videoId = videoId,
        )
    }

    private fun parseTwoRowItem(item: JSONObject): GatewayClient.Song? {
        val nav = item.optJSONObject("navigationEndpoint")?.optJSONObject("watchEndpoint") ?: return null
        val videoId = nav.optString("videoId").trim()
        if (videoId.length != 11) return null
        val title = runsText(item.optJSONObject("title")?.optJSONArray("runs")).trim()
        if (title.isBlank()) return null
        val sub = runsText(item.optJSONObject("subtitle")?.optJSONArray("runs"))
        val artist = sub.split("•", "·").firstOrNull { !playsRegex.containsMatchIn(it) }?.trim().orEmpty()
            .ifBlank { "YouTube Music" }
        val thumb = extractHighResThumb(item.optJSONObject("thumbnailRenderer"))
        return GatewayClient.Song(
            title = title,
            artist = artist,
            image = thumb,
            url = "$URL_PREFIX$videoId",
            durationSec = 0,
            provider = MusicProviders.YTMUSIC,
            videoId = videoId,
        )
    }

    private fun extractRendererVideoId(item: JSONObject, flexColumns: JSONArray): String? {
        val direct = item.optJSONObject("playlistItemData")?.optString("videoId")?.trim()
        if (!direct.isNullOrEmpty() && direct.length == 11) return direct
        val fromOverlay = item.optJSONObject("overlay")
            ?.optJSONObject("musicItemThumbnailOverlayRenderer")
            ?.optJSONObject("content")
            ?.optJSONObject("musicPlayButtonRenderer")
            ?.optJSONObject("playNavigationEndpoint")
            ?.optJSONObject("watchEndpoint")
            ?.optString("videoId")
            ?.trim()
        if (!fromOverlay.isNullOrEmpty() && fromOverlay.length == 11) return fromOverlay
        val fromTitleRun = flexColumns.optJSONObject(0)
            ?.optJSONObject("musicResponsiveListItemFlexColumnRenderer")
            ?.optJSONObject("text")
            ?.optJSONArray("runs")
            ?.optJSONObject(0)
            ?.optJSONObject("navigationEndpoint")
            ?.optJSONObject("watchEndpoint")
            ?.optString("videoId")
            ?.trim()
        if (!fromTitleRun.isNullOrEmpty() && fromTitleRun.length == 11) return fromTitleRun
        return findWatchVideoIdInObject(item)
    }

    private fun findWatchVideoIdInObject(node: Any?): String? {
        when (node) {
            is JSONObject -> {
                node.optJSONObject("watchEndpoint")?.optString("videoId")?.trim()
                    ?.takeIf { it.length == 11 }?.let { return it }
                node.optString("videoId").trim().takeIf { it.length == 11 }?.let { return it }
                val keys = node.keys()
                while (keys.hasNext()) {
                    val found = findWatchVideoIdInObject(node.opt(keys.next()))
                    if (found != null) return found
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    val found = findWatchVideoIdInObject(node.opt(i))
                    if (found != null) return found
                }
            }
        }
        return null
    }

    private fun flexColumnText(col: JSONObject?): String {
        val runs = col?.optJSONObject("musicResponsiveListItemFlexColumnRenderer")
            ?.optJSONObject("text")
            ?.optJSONArray("runs")
        return runsText(runs).trim()
    }

    private fun runsText(runs: JSONArray?): String {
        if (runs == null) return ""
        val sb = StringBuilder()
        for (i in 0 until runs.length()) {
            sb.append(runs.optJSONObject(i)?.optString("text").orEmpty())
        }
        return sb.toString()
    }

    private fun extractHighResThumb(thumbContainer: JSONObject?): String? {
        val arr = thumbContainer?.optJSONObject("musicThumbnailRenderer")
            ?.optJSONObject("thumbnail")
            ?.optJSONArray("thumbnails")
            ?: return null
        val raw = (arr.optJSONObject(arr.length() - 1))?.optString("url")?.takeIf { it.isNotBlank() } ?: return null
        return raw.replace(thumbSizeRegex, "=w544-h544-l90-rj")
    }

    private fun parseDurationSeconds(text: String): Int {
        val m = durationRegex.matchEntire(text.trim()) ?: return 0
        val h = m.groupValues[1].toIntOrNull() ?: 0
        val min = m.groupValues[2].toIntOrNull() ?: 0
        val sec = m.groupValues[3].toIntOrNull() ?: 0
        return h * 3600 + min * 60 + sec
    }

    private fun findLyricsBrowseId(node: Any?): String? {
        when (node) {
            is JSONObject -> {
                val bid = node.optString("browseId")
                if (bid.startsWith("MPLYt")) return bid
                val keys = node.keys()
                while (keys.hasNext()) {
                    val found = findLyricsBrowseId(node.opt(keys.next()))
                    if (found != null) return found
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    val found = findLyricsBrowseId(node.opt(i))
                    if (found != null) return found
                }
            }
        }
        return null
    }

    private fun findJsonArrayRecursive(node: Any?, key: String): JSONArray? {
        when (node) {
            is JSONObject -> {
                node.optJSONArray(key)?.let { return it }
                val keys = node.keys()
                while (keys.hasNext()) {
                    val found = findJsonArrayRecursive(node.opt(keys.next()), key)
                    if (found != null) return found
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    val found = findJsonArrayRecursive(node.opt(i), key)
                    if (found != null) return found
                }
            }
        }
        return null
    }

    private fun findObjectWithKeyRecursive(node: Any?, key: String): JSONObject? {
        when (node) {
            is JSONObject -> {
                node.optJSONObject(key)?.let { return it }
                val keys = node.keys()
                while (keys.hasNext()) {
                    val found = findObjectWithKeyRecursive(node.opt(keys.next()), key)
                    if (found != null) return found
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    val found = findObjectWithKeyRecursive(node.opt(i), key)
                    if (found != null) return found
                }
            }
        }
        return null
    }

    private fun cleanTitleForLyrics(title: String): String =
        title
            .replace(Regex("""\s*\((?:feat|ft|with|from|official|lyric|audio|video|remix|version)[^)]*\)""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\s*\[(?:official|lyric|audio|video|hd|4k)[^]]*]""", RegexOption.IGNORE_CASE), "")
            .trim()
            .ifBlank { title.trim() }

    private fun cleanArtistForLyrics(artist: String): String =
        artist
            .substringBefore(",")
            .substringBefore(" & ")
            .substringBefore(" x ")
            .trim()

    private fun webRemixContextJson(visitorData: String): JSONObject {
        val client = JSONObject().apply {
            put("clientName", "WEB_REMIX")
            put("clientVersion", WEB_REMIX_VERSION)
            put("hl", currentLanguage())
            val gl = currentCountry()
            if (gl.isNotEmpty()) put("gl", gl)
            if (visitorData.isNotEmpty()) put("visitorData", visitorData)
        }
        return JSONObject().apply {
            put("client", client)
            if (authCookie.isNotEmpty() && authDataSyncId.isNotEmpty()) {
                put("user", JSONObject().put("onBehalfOfUser", authDataSyncId))
            }
        }
    }

    private fun webRemixHeaders(visitorData: String): Map<String, String> = LinkedHashMap<String, String>().apply {
        put("User-Agent", USER_AGENT_WEB)
        put("Origin", "https://music.youtube.com")
        put("X-Origin", "https://music.youtube.com")
        put("Referer", "https://music.youtube.com/")
        put("X-YouTube-Client-Name", WEB_REMIX_CLIENT_ID)
        put("X-YouTube-Client-Version", WEB_REMIX_VERSION)
        if (visitorData.isNotEmpty()) put("X-Goog-Visitor-Id", visitorData)
        if (authCookie.isNotEmpty()) {
            put("Cookie", authCookie)
            buildSapisidAuthHeader(authCookie)?.let { put("Authorization", it) }
            put("X-Goog-AuthUser", authUserIdx)
        }
    }

    private fun postJson(url: String, body: JSONObject, headers: Map<String, String>): JSONObject {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            doOutput = true
            useCaches = false
            connectTimeout = 12_000
            readTimeout = 15_000
            setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            setRequestProperty("Cache-Control", "no-cache, no-store, max-age=0")
            setRequestProperty("Pragma", "no-cache")
            headers.forEach { (k, v) -> setRequestProperty(k, v) }
        }
        return try {
            conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (code !in 200..299) {
                throw IllegalStateException("HTTP $code")
            }
            JSONObject(text)
        } finally {
            conn.disconnect()
        }
    }

    private fun httpGetString(url: String, headers: Map<String, String> = emptyMap()): String {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 10_000
            readTimeout = 12_000
            instanceFollowRedirects = true
            headers.forEach { (k, v) -> setRequestProperty(k, v) }
        }
        return try {
            val code = conn.responseCode
            if (code !in 200..299) throw IllegalStateException("HTTP $code")
            conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }
}
