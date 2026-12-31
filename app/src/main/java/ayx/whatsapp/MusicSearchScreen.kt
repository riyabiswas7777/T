package ayx.whatsapp

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import android.widget.Toast
import android.media.MediaPlayer
import java.io.File
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.key
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import kotlinx.coroutines.flow.first
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.ButtonDefaults
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext



@Composable
@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
internal fun MusicSearchSheet(initialQuery: String = "", autoFocus: Boolean = false, onQueryChange: (String) -> Unit = {}, onSelect: (GatewayClient.Song) -> Unit, onClose: () -> Unit) {
    var q by remember { mutableStateOf(initialQuery) }
    val qState = rememberUpdatedState(q)
    var results by remember { mutableStateOf<List<GatewayClient.Song>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var previewUrl by remember { mutableStateOf<String?>(null) }
    val player = remember { MediaPlayer() }
    val lyricsAvail = remember { mutableStateMapOf<String, Boolean>() }
    // Pause the song preview when the app goes to background (user leaves WhatsAyX mid-preview).
    PauseOnBackground(player) { previewUrl = null }
    val searchFocus = remember { FocusRequester() }
    // "Replace song" opens the search directly — focus the field immediately.
    LaunchedEffect(autoFocus) { if (autoFocus) { kotlinx.coroutines.delay(350); runCatching { searchFocus.requestFocus() } } }
    // ---- multi-provider search (YT Music first/default, then JioSaavn) ----
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val musicPrefs = remember { ctx.getSharedPreferences("ayx_music", android.content.Context.MODE_PRIVATE) }
    // v191 favourites: starred songs, persisted in the same "ayx_music"
    // prefs as the provider choice (mirrors its putString pattern).
    // One entry per line, "title|artist" — the same key the picker
    // already uses for song identity. Titles are not sensitive, so
    // plain prefs (not encrypted) is fine.
    fun loadFavourites(): MutableList<Pair<String, String>> =
        (musicPrefs.getString("favourites", "") ?: "").lines()
            .mapNotNull { line -> val i = line.lastIndexOf("|"); if (i > 0) line.substring(0, i) to line.substring(i + 1) else null }
            .toMutableList()
    var favourites by remember { mutableStateOf(loadFavourites()) }
    fun saveFavourites() {
        runCatching { musicPrefs.edit().putString("favourites", favourites.joinToString("\n") { it.first + "|" + it.second }).apply() }
    }
    fun isFav(sg: GatewayClient.Song) = favourites.any { it.first == sg.title && it.second == sg.artist }
    // v192: Saved songs page state (own screen, opened from the icon
    // beside the provider chips).
    var showSaved by remember { mutableStateOf(false) }
    // v192: Saved page opens — if Drive is signed in and this phone
    // has no favourites yet, adopt Drive's saved list (first-run
    // restore). A non-empty local list always wins, so a debounced
    // upload can never resurrect a song the user just unstarred.
    LaunchedEffect(showSaved) {
        if (!showSaved) return@LaunchedEffect
        if (favourites.isNotEmpty()) return@LaunchedEffect
        if (GoogleDriveAuth.signedInAccount(ctx) == null) return@LaunchedEffect
        scope.launch {
            val remote = withContext(Dispatchers.IO) { SavedSongsDrive.download(ctx) }
            if (!remote.isNullOrEmpty()) { favourites = remote.toMutableList(); saveFavourites() }
        }
    }
    var provider by remember {
        // A persisted provider that no longer exists (Deezer, removed in
        // v161) must not strand the picker on a dead tab — fall back to JioSaavn.
        // YT Music first/default; purana saved Spotify (removed) ya
        // unknown provider YT Music pe land karega.
        val savedProv = musicPrefs.getString("provider", MusicProviders.YTMUSIC) ?: MusicProviders.YTMUSIC
        mutableStateOf(if (MusicProviders.PROVIDERS.any { it.first == savedProv }) savedProv else MusicProviders.YTMUSIC)
    }
    // One-time cleanup: delete leftover encrypted prefs of removed
    // music providers.
    var ytLoginOpen by remember { mutableStateOf(false) }
    var ytLoggedIn by remember { mutableStateOf(false) }
    var ytAccountText by remember { mutableStateOf("") }
    var ytRefreshSeq by remember { mutableStateOf(0) }
    LaunchedEffect(Unit) {
        MusicProviders.wipeLegacyMusicKeys(ctx)
        withContext(Dispatchers.IO) { YouTubeMusicClient.init(ctx) }
        ytLoggedIn = YouTubeMusicClient.isLoggedIn(ctx)
        ytAccountText = YouTubeMusicClient.accountLabel(ctx)
    }
    val sheetHaptics = LocalHapticFeedback.current
    val inflightYtm = remember { mutableMapOf<String, kotlinx.coroutines.Deferred<GatewayClient.Song?>>() }
    var previewKey by remember { mutableStateOf<String?>(null) }
    var previewReqId by remember { mutableStateOf(0) }
    var selectReqId by remember { mutableStateOf(0) }
    // Catalog rows may carry no audio URL; resolved audio is cached per
    // song so preview + apply share one resolution.
    val resolvedSongs = remember { mutableStateMapOf<String, GatewayClient.Song>() }
    var resolvingKey by remember { mutableStateOf<String?>(null) }
    // v255: cover-art cache for song rows (URL -> bitmap). No image
    // library in the app — small hand-rolled loader following the
    // dpCache pattern: IO download + decode, memory cache only.
    val coverCache = remember { mutableStateMapOf<String, ImageBitmap?>() }
    suspend fun loadCoverBitmap(url: String): ImageBitmap? = withContext(Dispatchers.IO) {
        runCatching {
            val conn = (java.net.URL(url).openConnection() as java.net.HttpURLConnection).apply {
                connectTimeout = 10_000
                readTimeout = 15_000
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36")
            }
            if (conn.responseCode !in 200..299) return@runCatching null
            val out = java.io.ByteArrayOutputStream()
            val buf = ByteArray(16 * 1024)
            var total = 0
            conn.inputStream.use { input ->
                while (true) {
                    val n = input.read(buf)
                    if (n <= 0) break
                    total += n
                    if (total > 2 * 1024 * 1024) return@runCatching null
                    out.write(buf, 0, n)
                }
            }
            val bytes = out.toByteArray()
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
        }.getOrNull()
    }
    // v257: resolved cover URLs for catalog rows (title|artist -> image
    // URL; null = looked up, none found). Bitmaps live in coverCache.
    val coverUrlCache = remember { mutableStateMapOf<String, String?>() }
    // v257: pull-to-refresh state — fresh trending songs + reshuffled
    // Popular order. Standard Material3 pull-to-refresh animation.
    var trending by remember { mutableStateOf<List<GatewayClient.Song>>(emptyList()) }
    var ytDefaultSongs by remember { mutableStateOf<List<GatewayClient.Song>>(emptyList()) }
    var ytDefaultLoading by remember { mutableStateOf(false) }
    var ytFolder by remember { mutableStateOf("default") } // "default" | "liked" | "playlists" | "recent"
    var ytLikedSongs by remember { mutableStateOf<List<GatewayClient.Song>>(emptyList()) }
    var ytHistorySongs by remember { mutableStateOf<List<GatewayClient.Song>>(emptyList()) }
    var ytPlaylists by remember { mutableStateOf<List<YouTubeMusicClient.YtmPlaylist>>(emptyList()) }
    var selectedYtPlaylist by remember { mutableStateOf<YouTubeMusicClient.YtmPlaylist?>(null) }
    var ytPlaylistTracks by remember { mutableStateOf<List<GatewayClient.Song>>(emptyList()) }
    val ytPlaylistTracksCache = remember { mutableStateMapOf<String, List<GatewayClient.Song>>() }
    var ytLibLoading by remember { mutableStateOf(false) }
    var ytLibError by remember { mutableStateOf("") }
    var popularOrder by remember { mutableStateOf(PopularSongs.LIST) }
    var loadingMore by remember { mutableStateOf(false) }
    var pendingLoadMore by remember { mutableStateOf<String?>(null) }
    val musicListState = rememberLazyListState()
    fun mergeSongs(old: List<GatewayClient.Song>, more: List<GatewayClient.Song>): List<GatewayClient.Song> {
        if (more.isEmpty()) return old
        val seen = HashSet<String>(); val out = ArrayList<GatewayClient.Song>(old.size + more.size)
        for (sg in old + more) { val k = sg.videoId.ifBlank { sg.url.ifBlank { sg.title + "|" + sg.artist } }; if (seen.add(k)) out.add(sg) }
        return out
    }
    fun loadMoreSongs(kind: String) {
        // Chal raha ho to request girayegi nahi — khatm hote hi chalegi.
        // Pehle yahi drop pagination ko hamesha ke liye band kar deta tha.
        if (loadingMore) { pendingLoadMore = kind; return }
        loadingMore = true
        scope.launch {
            runCatching {
                when (kind) {
                    "trending" -> ytDefaultSongs = mergeSongs(ytDefaultSongs, YouTubeMusicClient.loadMoreTrending())
                    "search" -> results = mergeSongs(results, MusicProviders.searchMore(provider, ctx))
                    "liked" -> ytLikedSongs = mergeSongs(ytLikedSongs, YouTubeMusicClient.loadMoreBrowse("VLLM").ifEmpty { YouTubeMusicClient.loadMoreBrowse("FEmusic_liked_videos") })
                    "recent" -> ytHistorySongs = mergeSongs(ytHistorySongs, YouTubeMusicClient.loadMoreBrowse("FEmusic_history"))
                    "playlist" -> selectedYtPlaylist?.let { pl ->
                        val norm = if (pl.id.startsWith("VL") || pl.id.startsWith("FE") || pl.id.startsWith("MPRE") || pl.id.startsWith("RD")) pl.id else "VL" + pl.id
                        ytPlaylistTracks = mergeSongs(ytPlaylistTracks, YouTubeMusicClient.loadMoreBrowse(norm))
                    }
                    "playlists" -> {
                        val seenPl = ytPlaylists.map { it.id }.toHashSet()
                        ytPlaylists = ytPlaylists + YouTubeMusicClient.loadMorePlaylists().filter { seenPl.add(it.id) }
                    }
                    else -> Unit // unknown kind: nothing to load
                }
            }
            loadingMore = false
            pendingLoadMore?.let { pendingLoadMore = null; loadMoreSongs(it) }
        }
    }
    // Scroll end ke paas pahuncho to agli page — har list ke liye.
    // (Purana end-item LaunchedEffect ek baar miss/duplicate par dead
    // ho jata tha, isliye 20 gaane par ruk jata tha.)
    LaunchedEffect(q, provider, ytFolder, selectedYtPlaylist?.id) {
        snapshotFlow {
            val info = musicListState.layoutInfo
            (info.visibleItemsInfo.lastOrNull()?.index ?: -1) to info.totalItemsCount
        }.collect { (lastVisible, total) ->
            if (total <= 0 || lastVisible < total - 6) return@collect
            val kind = when {
                q.trim().length >= 2 -> "search"
                provider != MusicProviders.YTMUSIC -> null
                ytFolder == "default" -> if (ytDefaultSongs.isNotEmpty()) "trending" else null
                ytFolder == "playlists" -> if (selectedYtPlaylist != null) "playlist" else "playlists"
                ytFolder == "recent" -> "recent"
                else -> "liked"
            }
            if (kind != null) loadMoreSongs(kind)
        }
    }
    var isRefreshing by remember { mutableStateOf(false) }
    val pullRefreshState = rememberPullToRefreshState()

    suspend fun loadYtLibrary(force: Boolean = false) {
        if (!ytLoggedIn) return
        val hasCached = when (ytFolder) {
            "playlists" -> ytPlaylists.isNotEmpty()
            "recent" -> ytHistorySongs.isNotEmpty()
            "liked" -> ytLikedSongs.isNotEmpty()
            else -> true
        }
        if (!hasCached || force) ytLibLoading = true
        ytLibError = ""
        kotlinx.coroutines.coroutineScope {
            launch {
                val likedRes = YouTubeMusicClient.getLikedSongs(ctx, forceRefresh = force)
                ytLikedSongs = likedRes.first
                if (ytFolder == "liked") {
                    ytLibLoading = false
                    if (likedRes.first.isEmpty()) ytLibError = likedRes.second
                }
            }
            launch {
                val plRes = YouTubeMusicClient.getUserPlaylists(ctx, forceRefresh = force)
                ytPlaylists = plRes.first
                if (ytFolder == "playlists") {
                    ytLibLoading = false
                    if (plRes.first.isEmpty()) ytLibError = plRes.second
                }
            }
            launch {
                val histRes = YouTubeMusicClient.getListenHistorySongs(ctx, forceRefresh = force)
                ytHistorySongs = histRes.first
                if (ytFolder == "recent") {
                    ytLibLoading = false
                    if (histRes.first.isEmpty()) ytLibError = histRes.second
                }
            }
        }
        ytLibLoading = false
    }

    LaunchedEffect(provider, ytLoggedIn, ytRefreshSeq) {
        if (provider == MusicProviders.YTMUSIC) {
            if (ytDefaultSongs.isEmpty() || ytRefreshSeq > 0) {
                ytDefaultLoading = true
                val def = runCatching { YouTubeMusicClient.getTrending(ctx) }.getOrDefault(emptyList())
                if (def.isNotEmpty()) ytDefaultSongs = def
                ytDefaultLoading = false
            }
            if (ytLoggedIn) {
                // Load cache immediately (0ms folder display); force refresh only on explicit sync / pull-to-refresh / app return.
                loadYtLibrary(force = ytRefreshSeq > 0)
            } else {
                ytLikedSongs = emptyList()
                ytHistorySongs = emptyList()
                ytPlaylists = emptyList()
                selectedYtPlaylist = null
                ytPlaylistTracks = emptyList()
                ytLibError = ""
                ytFolder = "default"
            }
        }
    }

    // Auto-sync YT Music library whenever returning from YouTube Music app while this sheet is open.
    val pickerLifecycleOwner = androidx.compose.ui.platform.LocalLifecycleOwner.current
    DisposableEffect(pickerLifecycleOwner, provider, ytLoggedIn) {
        var leftApp = false
        val obs = androidx.lifecycle.LifecycleEventObserver { _, event ->
            when (event) {
                androidx.lifecycle.Lifecycle.Event.ON_PAUSE -> leftApp = true
                androidx.lifecycle.Lifecycle.Event.ON_RESUME -> {
                    if (leftApp && provider == MusicProviders.YTMUSIC && ytLoggedIn) {
                        leftApp = false
                        ytRefreshSeq++
                    }
                }
                else -> {}
            }
        }
        pickerLifecycleOwner.lifecycle.addObserver(obs)
        onDispose { pickerLifecycleOwner.lifecycle.removeObserver(obs) }
    }
    LaunchedEffect(selectedYtPlaylist?.id, ytRefreshSeq) {
        val pl = selectedYtPlaylist
        if (pl == null) {
            ytPlaylistTracks = emptyList()
            return@LaunchedEffect
        }
        val mem = if (ytRefreshSeq == 0) ytPlaylistTracksCache[pl.id] else null
        if (!mem.isNullOrEmpty()) {
            ytPlaylistTracks = mem
            ytLibLoading = false
            ytLibError = ""
            return@LaunchedEffect
        }
        ytLibLoading = true
        ytLibError = ""
        val res = YouTubeMusicClient.getPlaylistTracks(ctx, pl.id, forceRefresh = ytRefreshSeq > 0)
        if (res.first.isNotEmpty()) ytPlaylistTracksCache[pl.id] = res.first
        ytPlaylistTracks = res.first
        if (res.first.isEmpty()) ytLibError = res.second
        ytLibLoading = false
    }

    fun doRefresh() {
        if (isRefreshing) return
        isRefreshing = true
        scope.launch {
            if (q.trim().length >= 2) {
                val r = MusicProviders.search(provider, q.trim(), ctx)
                results = r.first; error = r.second
            } else if (provider == MusicProviders.YTMUSIC) {
                val pl = selectedYtPlaylist
                if (ytLoggedIn && pl != null) {
                    ytLibError = ""
                    val res = YouTubeMusicClient.getPlaylistTracks(ctx, pl.id, forceRefresh = true)
                    ytPlaylistTracks = res.first
                    if (res.first.isEmpty()) ytLibError = res.second
                } else if (ytLoggedIn && ytFolder != "default") {
                    loadYtLibrary(force = true)
                } else {
                    ytDefaultLoading = true
                    val def = runCatching { YouTubeMusicClient.getTrending(ctx) }.getOrDefault(emptyList())
                    if (def.isNotEmpty()) ytDefaultSongs = def else popularOrder = PopularSongs.LIST.shuffled()
                    ytDefaultLoading = false
                }
            } else {
                val fresh = runCatching { MusicProviders.getTrendingSongs() }.getOrNull()
                if (!fresh.isNullOrEmpty()) trending = fresh
                else popularOrder = PopularSongs.LIST.shuffled()
            }
            isRefreshing = false
        }
    }
    suspend fun resolveYtmCached(sg: GatewayClient.Song): GatewayClient.Song? {
        val k = sg.title + "|" + sg.artist + "|" + sg.videoId
        inflightYtm[k]?.let { return it.await() }
        val def = scope.async(Dispatchers.IO) { YouTubeMusicClient.resolveSongForUse(ctx, sg) }
        inflightYtm[k] = def
        return try { def.await() } finally { inflightYtm.remove(k) }
    }
    suspend fun resolveFavAudio(sg: GatewayClient.Song): String? {
        val key = sg.title + "|" + sg.artist
        resolvedSongs[key]?.url?.takeIf { it.isNotBlank() && !YouTubeMusicClient.isYtMusicUrl(it) }?.let { return it }
        if (sg.provider == MusicProviders.YTMUSIC || sg.videoId.isNotBlank() || YouTubeMusicClient.isYtMusicUrl(sg.url)) {
            return resolveYtmCached(sg)?.url
        }
        if (provider == MusicProviders.SAAVN && sg.url.isNotBlank()) return sg.url
        val r = MusicProviders.resolveFullAudio(ctx, sg)
        return r?.url?.takeIf { it.isNotBlank() } ?: sg.url.takeIf { it.isNotBlank() }
    }
    fun toggleFav(sg: GatewayClient.Song) {
        val wasFav = isFav(sg)
        favourites = if (wasFav) (favourites - (sg.title to sg.artist)).toMutableList()
            else (listOf(sg.title to sg.artist) + favourites).toMutableList()
        saveFavourites()
        // v192: debounced Drive upload of the saved-songs list
        // (silent when Drive is not signed in).
        SavedSongsDrive.onFavouritesChanged(ctx, favourites)
        // v255: favouriting ALSO saves the song audio itself to Drive
        // (AyX Backup folder, "Title - Artist.m4a"). Silent when
        // Drive is not signed in or the audio can't be resolved.
        if (!wasFav) {
            scope.launch(Dispatchers.IO) {
                val url = resolveFavAudio(sg)
                if (!url.isNullOrBlank()) {
                    runCatching { SavedSongsDrive.saveSongAudio(ctx, sg.title, sg.artist, url) }
                }
            }
        }
    }
    fun playPreview(url: String, songKey: String = url, headers: Map<String, String> = emptyMap(), onRemoteFail: (() -> Unit)? = null) {
        runCatching {
            player.reset()
            if (url.startsWith("http", ignoreCase = true) && headers.isNotEmpty()) {
                player.setDataSource(ctx, Uri.parse(url), headers)
            } else {
                player.setDataSource(url)
            }
            player.setOnPreparedListener { p -> if (previewUrl == url) runCatching { p.start() } }
            player.setOnCompletionListener { if (previewUrl == url) { previewUrl = null; previewKey = null } }
            player.setOnErrorListener { _, _, _ ->
                val wasThis = previewUrl == url
                if (wasThis && onRemoteFail != null && url.startsWith("http", ignoreCase = true)) {
                    previewUrl = null
                    onRemoteFail()
                } else {
                    previewUrl = null
                    previewKey = null
                }
                true
            }
            player.prepareAsync()
            previewUrl = url
            previewKey = songKey
        }.onFailure {
            previewUrl = null
            previewKey = null
            if (onRemoteFail != null && url.startsWith("http", ignoreCase = true)) onRemoteFail()
        }
    }
    fun previewSong(sg: GatewayClient.Song) {
        val key = sg.title + "|" + sg.artist
        val cached = resolvedSongs[key]?.takeIf { !it.url.startsWith("/") || File(it.url).exists() }
        val eff = cached ?: sg
        val isYtm = sg.provider == MusicProviders.YTMUSIC || sg.videoId.isNotBlank() || YouTubeMusicClient.isYtMusicUrl(eff.url)
        if (previewKey == key || (eff.url.isNotBlank() && previewUrl == eff.url)) {
            previewReqId++
            if (resolvingKey == key) resolvingKey = null
            runCatching { player.pause() }
            previewUrl = null
            previewKey = null
            return
        }
        if (eff.url.isNotBlank() && !YouTubeMusicClient.isYtMusicUrl(eff.url) && (!eff.url.startsWith("/") || File(eff.url).exists())) {
            previewReqId++
            playPreview(eff.url, key)
            return
        }
        val myReq = ++previewReqId
        resolvingKey = key
        scope.launch {
            if (isYtm) {
                // Instant streaming preview (~0.3s) while pre-caching full file in background for 0ms Select.
                val pv = YouTubeMusicClient.resolvePreviewSource(ctx, sg)
                if (resolvingKey == key) resolvingKey = null
                if (myReq != previewReqId) return@launch
                if (pv != null) {
                    if (pv.isLocal) resolvedSongs[key] = pv.song
                    playPreview(pv.url, key, pv.headers) {
                        scope.launch {
                            val dl = resolveYtmCached(sg)
                            if (dl != null) {
                                resolvedSongs[key] = dl
                                if (previewKey == key) playPreview(dl.url, key)
                            }
                        }
                    }
                    if (!pv.isLocal) {
                        scope.launch(Dispatchers.IO) {
                            runCatching { resolveYtmCached(sg) }.getOrNull()?.let { dl ->
                                withContext(Dispatchers.Main) { resolvedSongs[key] = dl }
                            }
                        }
                    }
                } else {
                    AyxToast.show(
                        ctx,
                        if (ytLoggedIn) Lang.t("Couldn't play this track on YT Music") else Lang.t("Couldn't play track — sign in & retry"),
                        Toast.LENGTH_LONG,
                    )
                }
            } else {
                val r = MusicProviders.resolveFullAudio(ctx, sg)
                if (resolvingKey == key) resolvingKey = null
                if (myReq != previewReqId) return@launch
                if (r != null) { resolvedSongs[key] = r; playPreview(r.url, key) }
                else AyxToast.show(ctx, Lang.t("Couldn't find audio for this song"), Toast.LENGTH_LONG)
            }
        }
    }
    fun selectSong(sg: GatewayClient.Song) {
        val key = sg.title + "|" + sg.artist
        val cached = resolvedSongs[key]?.takeIf { !it.url.startsWith("/") || File(it.url).exists() }
        if (cached != null) { previewReqId++; selectReqId++; runCatching { player.stop() }; previewUrl = null; previewKey = null; onSelect(cached); return }
        val isYtm = sg.provider == MusicProviders.YTMUSIC || sg.videoId.isNotBlank() || YouTubeMusicClient.isYtMusicUrl(sg.url)
        // JioSaavn rows already carry the full-length song — apply directly.
        if (!isYtm && provider == MusicProviders.SAAVN && sg.url.isNotBlank()) {
            previewReqId++; selectReqId++; runCatching { player.stop() }; previewUrl = null; previewKey = null; onSelect(sg); return
        }
        val myReq = ++selectReqId
        resolvingKey = key
        scope.launch {
            val r = when {
                isYtm -> resolveYtmCached(sg)
                else -> MusicProviders.resolveFullAudio(ctx, sg)
            }
            if (resolvingKey == key) resolvingKey = null
            if (myReq != selectReqId) return@launch
            if (r != null) { resolvedSongs[key] = r; runCatching { player.stop() }; previewUrl = null; previewKey = null; onSelect(r) }
            else if (isYtm) AyxToast.show(ctx, if (ytLoggedIn) Lang.t("Couldn't load YT Music audio") else Lang.t("Couldn't load YT Music audio — sign in & retry"), Toast.LENGTH_LONG)
            else { runCatching { player.stop() }; previewUrl = null; previewKey = null; onSelect(sg) }
        }
    }
    // v191: popular + favourite rows carry title+artist only (no audio
    // URL) — resolve them through the EXISTING JioSaavn matcher
    // (resolveFullAudio), the same path iTunes rows use on apply.
    // No new audio pipeline; the provider tab is irrelevant here.
    fun selectCatalogSong(sg: GatewayClient.Song) {
        val key = sg.title + "|" + sg.artist
        val cached = resolvedSongs[key]
        if (cached != null) { runCatching { player.stop() }; onSelect(cached); return }
        if (resolvingKey != null) return
        resolvingKey = key
        scope.launch {
            val r = MusicProviders.resolveFullAudio(ctx, sg)
            resolvingKey = null
            if (r != null) { resolvedSongs[key] = r; runCatching { player.stop() }; onSelect(r) }
            else AyxToast.show(ctx, Lang.t("Couldn't find audio for this song"), Toast.LENGTH_LONG)
        }
    }
    // v257: shared cover tile (picker rows + Saved page). The cover
    // photo IS the play/pause control (v255); catalog rows with no
    // artwork resolve it once per title+artist and cache the URL.
    @Composable
    fun CoverTile(sg: GatewayClient.Song) {
        val sKey = sg.title + "|" + sg.artist
        val effUrl = (resolvedSongs[sKey] ?: sg).url
        val isPlaying = previewKey == sKey || (previewUrl != null && effUrl.isNotBlank() && previewUrl == effUrl)
        val coverUrl = sg.image ?: coverUrlCache[sKey]
        if (sg.image.isNullOrBlank() && !coverUrlCache.containsKey(sKey)) {
            LaunchedEffect(sKey) { coverUrlCache[sKey] = MusicProviders.resolveCoverArt(sg.title, sg.artist) }
        }
        val coverBmp = coverUrl?.let { coverCache[it] }
        if (!coverUrl.isNullOrBlank() && !coverCache.containsKey(coverUrl)) {
            LaunchedEffect(coverUrl) { coverCache[coverUrl] = loadCoverBitmap(coverUrl) }
        }
        Box(
            Modifier.size(48.dp)
                .clip(uiShapeFor(8))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .then(if (isPlaying) Modifier.border(2.dp, IOS_BLUE, uiShapeFor(8)) else Modifier)
                .clickable { previewSong(sg) },
            contentAlignment = Alignment.Center
        ) {
            if (coverBmp != null) {
                Image(coverBmp, contentDescription = "cover", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            } else {
                AyxIcon(Icons.Filled.MusicNote, "no cover", tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (resolvingKey == sKey) {
                CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = IOS_BLUE)
            }
        }
    }
    // v191: shared song row. Search rows keep the existing "© lyrics"
    // indicator; popular/favourite rows hide it (their lyrics probe
    // never runs — the probe below still covers search results only).
    // The star toggles the Favourites section; the row tap is the
    // caller's existing select flow, unchanged.
    @Composable
    fun SongRow(sg: GatewayClient.Song, showLyrics: Boolean, onTap: () -> Unit) {
        Row(Modifier.fillMaxWidth().clickable { onTap() }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            val sKey = sg.title + "|" + sg.artist
            val effUrl = (resolvedSongs[sKey] ?: sg).url
            // v255: NO play/pause icon — the cover photo IS the
            // play/pause control (CoverTile). Playing row: blue
            // border + blue title.
            val isPlaying = previewKey == sKey || (previewUrl != null && effUrl.isNotBlank() && previewUrl == effUrl)
            CoverTile(sg)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(sg.title, maxLines = 1, overflow = TextOverflow.Ellipsis, color = if (isPlaying) IOS_BLUE else Color.Unspecified)
                Text(sg.artist, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (showLyrics) {
                when (lyricsAvail[sg.title + "|" + sg.artist]) {
                    true -> Text(Lang.t("© lyrics"), color = IOS_BLUE, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(end = 4.dp))
                    null -> CircularProgressIndicator(Modifier.size(12.dp), strokeWidth = 1.5.dp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    else -> {}
                }
            }
            IconButton(onClick = { toggleFav(sg) }) {
                AyxIcon(if (isFav(sg)) Icons.Filled.Star else Icons.Filled.StarBorder, "favourite", tint = if (isFav(sg)) IOS_BLUE else MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(Lang.t("Use"), color = IOS_BLUE, modifier = Modifier.padding(horizontal = 6.dp))
        }
    }
    // v192: Saved songs — its OWN screen (separate Dialog), not another
    // picker section. Lists the ★ favourites; tap a row to use it
    // (same catalog select flow), star button unstarring removes it
    // (and debounced-uploads the new list via toggleFav).
    @Composable
    fun SavedSongsPage() {
        Dialog(onDismissRequest = { showSaved = false }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
                Surface(shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp), color = dialogBg(),
                    tonalElevation = 0.dp, shadowElevation = 0.dp,
                    modifier = Modifier.fillMaxWidth().fillMaxHeight(0.92f)) {
                    Column(Modifier.fillMaxSize().navigationBarsPadding().padding(horizontal = 14.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(Lang.t("Saved songs"), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                                Text(Lang.t("tap a song to use it"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            IconButton(onClick = { showSaved = false }) { AyxIcon(Icons.Filled.Close, "close") }
                        }
                        Spacer(Modifier.height(8.dp))
                        if (favourites.isEmpty()) {
                            Text(Lang.t("No saved songs yet — tap ★ on any song to save it."), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 8.dp))
                        } else {
                            LazyColumn(Modifier.fillMaxSize()) {
                                items(favourites) { fav ->
                                    val sg = GatewayClient.Song(fav.first, fav.second, null, "", 0)
                                    Row(Modifier.fillMaxWidth().clickable { showSaved = false; selectCatalogSong(sg) }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                                        CoverTile(sg)
                                        Spacer(Modifier.width(10.dp))
                                        Column(Modifier.weight(1f)) {
                                            Text(sg.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(sg.artist, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                        IconButton(onClick = { toggleFav(sg) }) {
                                            AyxIcon(Icons.Filled.Star, "remove from saved", tint = IOS_BLUE)
                                        }
                                        Text(Lang.t("Use"), color = IOS_BLUE, modifier = Modifier.padding(horizontal = 6.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    DisposableEffect(Unit) { onDispose { runCatching { player.release() }; onQueryChange(qState.value) } }
    LaunchedEffect(q, provider, ytRefreshSeq) {
        val query = q.trim()
        // Provider search lives inside MusicProviders —
        // no keys, no login, no gate here (v162).
        if (query.length >= 2) { loading = true; delay(450); val r = MusicProviders.search(provider, query, ctx); results = r.first; error = r.second; loading = false }
        else { results = emptyList(); error = ""; loading = false }   // v191: no default search — picker shows Favourites + Popular instead
    }
    // check lyrics availability for the visible songs (cached, throttled)
    // v192-probe (user-approved 2026-10-27): probe with the SAME duration-gated
    // criteria the trimmer fetch uses. The old loose no-duration query could match
    // a different cut, so the badge said yes and the trimmer then said "not found".
    LaunchedEffect(results, provider) {
        for (sg in results.take(14)) {
            val key = sg.title + "|" + sg.artist
            if (!lyricsAvail.containsKey(key)) {
                val isYtm = sg.provider == MusicProviders.YTMUSIC || sg.videoId.isNotBlank() || YouTubeMusicClient.isYtMusicUrl(sg.url)
                lyricsAvail[key] = if (isYtm) {
                    runCatching { getSongLyrics(sg, sg.durationSec).isNotEmpty() }.getOrDefault(false)
                } else if (sg.durationSec > 0) {
                    LyricsCache.get(sg.title, sg.artist, sg.durationSec)?.isNotEmpty()
                        ?: runCatching { GatewayClient.getLyrics(sg.title, sg.artist, sg.durationSec).isNotEmpty() }.getOrDefault(false)
                } else {
                    false
                }
                delay(60)
            }
        }
    }
    // Full-screen bottom sheet. Back dismisses (Dialog), stepping out of a YT playlist folder first if open.
    Dialog(
        onDismissRequest = {
            if (provider == MusicProviders.YTMUSIC && q.trim().length < 2 && selectedYtPlaylist != null) {
                selectedYtPlaylist = null
            } else if (provider == MusicProviders.YTMUSIC && q.trim().length < 2 && ytFolder != "default") {
                ytFolder = "default"
            } else {
                runCatching { player.stop() }
                onClose()
            }
        },
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
            Surface(shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp), color = dialogBg(),
                tonalElevation = 0.dp, shadowElevation = 0.dp,
                modifier = Modifier.fillMaxWidth().fillMaxHeight(0.92f)) {
                Column(Modifier.fillMaxSize().navigationBarsPadding().padding(horizontal = 14.dp)) {
                    // drag handle + title — swipe DOWN here to close
                    Column(Modifier.fillMaxWidth().pointerInput(Unit) {
                        var acc = 0f
                        detectVerticalDragGestures(onDragEnd = { if (acc > 120f) { runCatching { player.stop() }; onClose() }; acc = 0f }) { _, dy -> acc += dy }
                    }) {
                        Box(Modifier.fillMaxWidth().padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
                            Box(Modifier.size(width = 42.dp, height = 5.dp).clip(uiShapeFor(3)).background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.25f)))
                        }
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(Lang.t("Add music"), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                                Text(Lang.t("tap cover to preview, tap song to use"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            IconButton(onClick = { runCatching { player.stop() }; onClose() }) { AyxIcon(Icons.Filled.Close, "close") }
                        }
                        Spacer(Modifier.height(8.dp))
                        // Provider selector — persisted; results below always come from the picked provider.
                        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            MusicProviders.PROVIDERS.forEach { p ->
                                if (p.first == MusicProviders.YTMUSIC) {
                                    val sel = provider == p.first
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = if (sel) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent,
                                        border = if (sel) null else androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                        modifier = Modifier.height(32.dp).clip(RoundedCornerShape(8.dp)).combinedClickable(
                                            onClick = {
                                                if (provider != p.first) {
                                                    provider = p.first
                                                    runCatching { musicPrefs.edit().putString("provider", p.first).apply() }
                                                    runCatching { player.stop() }; previewUrl = null; previewKey = null
                                                }
                                            },
                                            onLongClick = {
                                                sheetHaptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                ytLoginOpen = true
                                            }
                                        )
                                    ) {
                                        Row(Modifier.padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                            Text(
                                                p.second,
                                                style = MaterialTheme.typography.labelLarge,
                                                color = if (sel) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            if (ytLoggedIn) {
                                                Box(Modifier.size(6.dp).clip(CircleShape).background(AYX_GREEN))
                                            }
                                        }
                                    }
                                } else {
                                    FilterChip(selected = provider == p.first, onClick = {
                                        if (provider != p.first) {
                                            provider = p.first
                                            runCatching { musicPrefs.edit().putString("provider", p.first).apply() }
                                            runCatching { player.stop() }; previewUrl = null; previewKey = null
                                        }
                                    }, label = { Text(p.second) })
                                }
                            }
                            // v192: saved-songs page (own screen) — icon beside the provider chips.
                            IconButton(onClick = { showSaved = true }) { AyxIcon(Icons.Filled.Bookmark, "Saved songs", tint = MaterialTheme.colorScheme.primary) }
                        }
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(q, { q = it }, placeholder = { Text(Lang.t("Search songs…")) }, leadingIcon = { AyxIcon(Icons.Filled.Search, null) }, singleLine = true, shape = uiShapeFor(16), modifier = Modifier.fillMaxWidth().focusRequester(searchFocus))
                        if (provider == MusicProviders.YTMUSIC) {
                            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    if (ytLoggedIn) Lang.t("Your YT Music • tap to select") else Lang.t("YouTube Music • sign in for Liked & Playlists"),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                if (ytLoggedIn) {
                                    IconButton(
                                        onClick = { scope.launch { loadYtLibrary(force = true) } },
                                        modifier = Modifier.size(30.dp),
                                    ) {
                                        AyxIcon(Icons.Filled.Refresh, Lang.t("Sync YT Music"), tint = AYX_GREEN, modifier = Modifier.size(18.dp))
                                    }
                                }
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (ytLoggedIn) AYX_GREEN.copy(alpha = 0.14f) else IOS_BLUE.copy(alpha = 0.14f),
                                    modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable { ytLoginOpen = true }
                                ) {
                                    Text(
                                        if (ytLoggedIn) ytAccountText.ifBlank { Lang.t("Signed in") } else Lang.t("Sign in"),
                                        color = if (ytLoggedIn) AYX_GREEN else IOS_BLUE,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                            if (ytLoggedIn && q.trim().length < 2) {
                                Spacer(Modifier.height(4.dp))
                                Row(
                                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    val ytmFolders = listOf(
                                        Triple("liked", "Liked", Icons.Filled.Favorite to ytLikedSongs.size),
                                        Triple("playlists", "Playlists", Icons.Filled.FolderOpen to ytPlaylists.size),
                                        Triple("recent", "Recent", Icons.Filled.GraphicEq to ytHistorySongs.size),
                                    )
                                    ytmFolders.forEach { (id, title, meta) ->
                                        val (icon, count) = meta
                                        val active = ytFolder == id
                                        Surface(
                                            shape = uiShapeFor(12),
                                            color = if (active) AYX_GREEN.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceContainerHigh,
                                            border = androidx.compose.foundation.BorderStroke(
                                                1.dp,
                                                if (active) AYX_GREEN.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                                            ),
                                            modifier = Modifier.height(34.dp).clip(uiShapeFor(12)).clickable {
                                                ytFolder = if (ytFolder == id) "default" else id
                                                if (ytFolder != "playlists") selectedYtPlaylist = null
                                                // Liked/Recent kholte hi asal YT Music se
                                                // force sync: original app me like remove
                                                // ya dobara like (upar aana) turant dikhe,
                                                // 5-min cache wala purana order na rahe.
                                                if (ytFolder == "liked" || ytFolder == "recent") {
                                                    scope.launch { loadYtLibrary(force = true) }
                                                }
                                            },
                                        ) {
                                            Row(
                                                Modifier.padding(horizontal = 11.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                            ) {
                                                AyxIcon(
                                                    icon,
                                                    null,
                                                    tint = if (active) AYX_GREEN else MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.size(15.dp),
                                                )
                                                Text(Lang.t(title),
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                                                    color = if (active) AYX_GREEN else MaterialTheme.colorScheme.onSurface,
                                                )
                                                if (count > 0) {
                                                    Text(
                                                        count.toString(),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = if (active) AYX_GREEN else MaterialTheme.colorScheme.onSurfaceVariant,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        if (loading || (provider == MusicProviders.YTMUSIC && q.trim().length < 2 && ((ytFolder == "default" && ytDefaultLoading && ytDefaultSongs.isEmpty()) || (ytFolder != "default" && ytLibLoading)))) {
                            LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 6.dp))
                        }
                        // v161: a failed search shows its REAL reason in EVERY
                        // state — the Suggested (default) list used to fail
                        // silently, so a broken provider (e.g. a search
                        // rate limit) looked like a dead, empty tab.
                        if (!loading && results.isEmpty() && error.isNotBlank()) {
                            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(Lang.t("No songs (") + error.take(120) + ")", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error, modifier = Modifier.weight(1f))
                                if (provider == MusicProviders.YTMUSIC && !ytLoggedIn) {
                                    TextButton(onClick = { ytLoginOpen = true }) { Text(Lang.t("Sign in")) }
                                }
                            }
                        } else if (!loading && results.isEmpty() && q.trim().length >= 2) {
                            Text(Lang.t("No results"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(vertical = 8.dp))
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    // v257: pull down to refresh — standard Material3
                    // pull-to-refresh animation; refresh brings new
                    // songs (search re-runs, or fresh library/Trending).
                    PullToRefreshBox(
                        isRefreshing = isRefreshing,
                        onRefresh = { doRefresh() },
                        state = pullRefreshState,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        LazyColumn(Modifier.fillMaxSize(), state = musicListState) {
                            if (q.trim().length < 2) {
                                if (provider == MusicProviders.YTMUSIC) {
                                    if (ytFolder == "default") {
                                        if (ytDefaultSongs.isNotEmpty()) {
                                            item { Text(Lang.t("Trending on YT Music"), style = MaterialTheme.typography.labelMedium, color = AYX_GREEN, modifier = Modifier.padding(top = 8.dp, start = 2.dp)) }
                                            items(ytDefaultSongs) { sg ->
                                                SongRow(sg, showLyrics = false, onTap = { selectSong(sg) })
                                            }
                                            item { if (loadingMore) LinearProgressIndicator(Modifier.fillMaxWidth().padding(8.dp)) }
                                        } else if (!ytDefaultLoading) {
                                            item { Text(Lang.t("Popular"), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 8.dp, start = 2.dp)) }
                                            items(popularOrder) { entry ->
                                                val sg = GatewayClient.Song(entry.first, entry.second, null, "", 0)
                                                SongRow(sg, showLyrics = false, onTap = { selectCatalogSong(sg) })
                                            }
                                        }
                                    } else if (!ytLoggedIn) {
                                        item {
                                            Surface(
                                                shape = uiShapeFor(18),
                                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                                                modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                                            ) {
                                                Column(
                                                    Modifier.padding(18.dp),
                                                    horizontalAlignment = Alignment.CenterHorizontally,
                                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                                ) {
                                                    AyxIcon(Icons.Filled.MusicNote, null, tint = AYX_GREEN, modifier = Modifier.size(30.dp))
                                                    Text(Lang.t("Connect YouTube Music"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                                    Text(
                                                        Lang.t("Sign in with Google to open your Liked songs, saved Playlists & songs you listen to — or search any track above."),
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        textAlign = TextAlign.Center,
                                                    )
                                                    Spacer(Modifier.height(2.dp))
                                                    Button(
                                                        onClick = { ytLoginOpen = true },
                                                        shape = uiShapeFor(14),
                                                        colors = ButtonDefaults.buttonColors(containerColor = AYX_GREEN, contentColor = Color.Black),
                                                    ) { Text(Lang.t("Sign in with Google"), fontWeight = FontWeight.SemiBold) }
                                                }
                                            }
                                        }
                                    } else if (ytFolder == "playlists") {
                                        val activePl = selectedYtPlaylist
                                        if (activePl != null) {
                                            item {
                                                Row(
                                                    Modifier.fillMaxWidth().padding(vertical = 6.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                ) {
                                                    Surface(
                                                        shape = uiShapeFor(10),
                                                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                                        modifier = Modifier.clip(uiShapeFor(10)).clickable { selectedYtPlaylist = null },
                                                    ) {
                                                        Row(
                                                            Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                                        ) {
                                                            AyxIcon(Icons.AutoMirrored.Filled.ArrowBack, "Back", modifier = Modifier.size(16.dp))
                                                            Text(Lang.t("Playlists"), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                                                        }
                                                    }
                                                    Text(
                                                        activePl.title,
                                                        style = MaterialTheme.typography.titleSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                        modifier = Modifier.weight(1f),
                                                    )
                                                }
                                            }
                                            if (ytPlaylistTracks.isNotEmpty()) {
                                                items(ytPlaylistTracks) { sg ->
                                                    SongRow(sg, showLyrics = false, onTap = { selectSong(sg) })
                                                }
                                                item { if (loadingMore) LinearProgressIndicator(Modifier.fillMaxWidth().padding(8.dp)) }
                                            } else if (!ytLibLoading) {
                                                item {
                                                    Text(
                                                        ytLibError.ifBlank { Lang.t("No songs found in this playlist") },
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        modifier = Modifier.padding(vertical = 14.dp, horizontal = 4.dp),
                                                    )
                                                }
                                            }
                                        } else {
                                            if (ytPlaylists.isNotEmpty()) {
                                                item { Text(Lang.t("Your Playlists"), style = MaterialTheme.typography.labelMedium, color = AYX_GREEN, modifier = Modifier.padding(top = 8.dp, bottom = 4.dp, start = 2.dp)) }
                                                items(ytPlaylists) { pl ->
                                                    val plImgUrl = pl.image
                                                    val plBmp = plImgUrl?.let { coverCache[it] }
                                                    if (!plImgUrl.isNullOrBlank() && !coverCache.containsKey(plImgUrl)) {
                                                        LaunchedEffect(plImgUrl) { coverCache[plImgUrl] = loadCoverBitmap(plImgUrl) }
                                                    }
                                                    Surface(
                                                        shape = uiShapeFor(14),
                                                        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.72f),
                                                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp).clip(uiShapeFor(14)).clickable {
                                                            selectedYtPlaylist = pl
                                                        },
                                                    ) {
                                                        Row(
                                                            Modifier.fillMaxWidth().padding(10.dp),
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                                                        ) {
                                                            Box(
                                                                Modifier.size(48.dp).clip(uiShapeFor(10)).background(AYX_GREEN.copy(alpha = 0.14f)),
                                                                contentAlignment = Alignment.Center,
                                                            ) {
                                                                if (plBmp != null) {
                                                                    Image(plBmp, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                                                                } else {
                                                                    AyxIcon(Icons.Filled.FolderOpen, null, tint = AYX_GREEN, modifier = Modifier.size(22.dp))
                                                                }
                                                            }
                                                            Column(Modifier.weight(1f)) {
                                                                Text(pl.title, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                                Text(
                                                                    pl.subtitle.ifBlank { Lang.t("YouTube Music Playlist") },
                                                                    style = MaterialTheme.typography.bodySmall,
                                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                                    maxLines = 1,
                                                                    overflow = TextOverflow.Ellipsis,
                                                                )
                                                            }
                                                            AyxIcon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Open playlist", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                                        }
                                                    }
                                                }
                                            } else if (!ytLibLoading) {
                                                item {
                                                    Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                                        Text(
                                                            ytLibError.ifBlank { Lang.t("No playlists found on your account") },
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                            modifier = Modifier.weight(1f),
                                                        )
                                                        TextButton(onClick = { ytRefreshSeq++ }) { Text(Lang.t("Retry")) }
                                                    }
                                                }
                                            }
                                        }
                                    } else {
                                        val activeList = if (ytFolder == "recent") ytHistorySongs else ytLikedSongs
                                        val sectionLabel = if (ytFolder == "recent") "Songs you listen to" else "Liked Songs"
                                        if (activeList.isNotEmpty()) {
                                            item { Text(sectionLabel, style = MaterialTheme.typography.labelMedium, color = AYX_GREEN, modifier = Modifier.padding(top = 8.dp, start = 2.dp)) }
                                            items(activeList) { sg ->
                                                SongRow(sg, showLyrics = false, onTap = { selectSong(sg) })
                                            }
                                            item { if (loadingMore) LinearProgressIndicator(Modifier.fillMaxWidth().padding(8.dp)) }
                                        } else if (!ytLibLoading) {
                                            item {
                                                Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                                    Text(
                                                        ytLibError.ifBlank { if (ytFolder == "recent") Lang.t("No recent listens found") else Lang.t("No liked songs found") },
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        modifier = Modifier.weight(1f),
                                                    )
                                                    TextButton(onClick = { ytRefreshSeq++ }) { Text(Lang.t("Retry")) }
                                                }
                                            }
                                        }
                                    }
                                } else {
                                    if (trending.isNotEmpty()) {
                                        item { Text(Lang.t("Trending"), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 8.dp, start = 2.dp)) }
                                        items(trending) { sg ->
                                            SongRow(sg, showLyrics = false, onTap = { runCatching { player.stop() }; onSelect(sg) })
                                        }
                                    }
                                    item { Text(Lang.t("Popular"), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 8.dp, start = 2.dp)) }
                                    items(popularOrder) { entry ->
                                        val sg = GatewayClient.Song(entry.first, entry.second, null, "", 0)
                                        SongRow(sg, showLyrics = false, onTap = { selectCatalogSong(sg) })
                                    }
                                }
                            } else {
                                itemsIndexed(results) { _, sg ->
                                    SongRow(sg, showLyrics = true, onTap = { selectSong(sg) })
                                }
                                item { if (loadingMore) LinearProgressIndicator(Modifier.fillMaxWidth().padding(8.dp)) }
                            }
                        }
                    }
            }
        }
    }
    }
    // v192: Saved songs page renders above the picker while open.
    if (showSaved) SavedSongsPage()
    if (ytLoginOpen) {
        YouTubeMusicLoginDialog(
            onLoggedIn = { label ->
                ytLoginOpen = false
                ytLoggedIn = true
                ytAccountText = label
                ytRefreshSeq++
            },
            onDismiss = {
                ytLoginOpen = false
                ytLoggedIn = YouTubeMusicClient.isLoggedIn(ctx)
                ytAccountText = YouTubeMusicClient.accountLabel(ctx)
            }
        )
    }
}


// v272: REAL waveform amplitudes — decodes the audio file (MediaExtractor
// + MediaCodec) and returns RMS per bucket, normalized to 0.18..1. Runs
// off the UI thread with a 20s guard; ANY failure returns null and the
// trimmer keeps the seeded fallback bars, so a bad URL can never break
// trimming. Codec/extractor are always released (try/finally).
internal suspend fun ayxWaveformBars(url: String, count: Int): FloatArray? = withContext(Dispatchers.IO) {
    var extractor: android.media.MediaExtractor? = null
    var codec: android.media.MediaCodec? = null
    try {
        extractor = android.media.MediaExtractor()
        extractor.setDataSource(url)
        var track = -1
        var format: android.media.MediaFormat? = null
        for (i in 0 until extractor.trackCount) {
            val f = extractor.getTrackFormat(i)
            if ((f.getString(android.media.MediaFormat.KEY_MIME) ?: "").startsWith("audio/")) { track = i; format = f; break }
        }
        if (track < 0 || format == null) return@withContext null
        val mime = format.getString(android.media.MediaFormat.KEY_MIME) ?: return@withContext null
        val durationUs = try { format.getLong(android.media.MediaFormat.KEY_DURATION) } catch (_: Exception) { 0L }
        if (durationUs <= 0L) return@withContext null
        extractor.selectTrack(track)
        codec = android.media.MediaCodec.createDecoderByType(mime)
        codec.configure(format, null, null, 0)
        codec.start()
        val buckets = DoubleArray(count)
        val bucketSamples = LongArray(count)
        val info = android.media.MediaCodec.BufferInfo()
        val deadline = android.os.SystemClock.uptimeMillis() + 20000L
        var inputEos = false
        var outputEos = false
        while (!outputEos && android.os.SystemClock.uptimeMillis() < deadline) {
            if (!inputEos) {
                val inIdx = codec.dequeueInputBuffer(10000L)
                if (inIdx >= 0) {
                    val inBuf = codec.getInputBuffer(inIdx)
                    if (inBuf == null) { codec.queueInputBuffer(inIdx, 0, 0, 0, android.media.MediaCodec.BUFFER_FLAG_END_OF_STREAM); inputEos = true }
                    else {
                        val n = extractor.readSampleData(inBuf, 0)
                        if (n < 0) { codec.queueInputBuffer(inIdx, 0, 0, 0, android.media.MediaCodec.BUFFER_FLAG_END_OF_STREAM); inputEos = true }
                        else { codec.queueInputBuffer(inIdx, 0, n, extractor.sampleTime, 0); extractor.advance() }
                    }
                }
            }
            val outIdx = codec.dequeueOutputBuffer(info, 10000L)
            if (outIdx >= 0) {
                val outBuf = codec.getOutputBuffer(outIdx)
                if (outBuf != null && info.size > 0) {
                    val bi = ((info.presentationTimeUs.toDouble() / durationUs) * count).toInt().coerceIn(0, count - 1)
                    outBuf.order(java.nio.ByteOrder.LITTLE_ENDIAN)
                    val samples = info.size / 2
                    var sum = 0.0
                    var s = 0
                    while (s < samples) {
                        val v = outBuf.getShort(info.offset + s * 2).toDouble() / 32768.0
                        sum += v * v
                        s++
                    }
                    buckets[bi] += sum
                    bucketSamples[bi] += samples.toLong()
                }
                codec.releaseOutputBuffer(outIdx, false)
                if (info.flags and android.media.MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) outputEos = true
            }
        }
        if (bucketSamples.sum() == 0L) return@withContext null
        val rms = DoubleArray(count) { i -> if (bucketSamples[i] > 0) kotlin.math.sqrt(buckets[i] / bucketSamples[i]) else 0.0 }
        val peak = rms.maxOrNull() ?: 0.0
        if (peak <= 0.0) return@withContext null
        FloatArray(count) { i -> (0.18f + 0.82f * (rms[i] / peak)).toFloat().coerceIn(0.12f, 1f) }
    } catch (_: Exception) {
        null
    } finally {
        runCatching { codec?.stop() }
        runCatching { codec?.release() }
        runCatching { extractor?.release() }
    }
}
