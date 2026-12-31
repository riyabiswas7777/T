package ayx.whatsapp

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.Bitmap
import android.net.Uri
import android.util.Base64
import android.media.MediaPlayer
import java.io.FileOutputStream
import java.io.File
import androidx.compose.foundation.background
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.key
import androidx.compose.foundation.Canvas
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.filled.Group
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import kotlinx.coroutines.delay


internal suspend fun romanizeLyricPairs(lines: List<Pair<Long, String>>): List<Pair<Long, String>> {
    val texts = lines.map { it.second }
    val rom = romanizeStrings(texts)
    return if (rom === texts) lines else lines.mapIndexed { i, pr -> pr.first to rom[i] }
}


/**
 * In-memory lyrics cache (item 6): fetched + romanized lyrics per song,
 * keyed by normalized title|artist|duration. Re-selecting an already-fetched song
 * (e.g. tapping "replace" then picking the same song) reuses the cache —
 * no spinner, no refetch. A genuinely different song misses the cache
 * and fetches normally. Capped at 60 entries, never persisted.
 * LYRICS LOCK (2026-10-20): do not modify without user approval — the duration in the
 * key matters: the same title+artist can be a different cut of the song with different
 * lyrics timing, and a title|artist-only key pinned the wrong release's lyrics across
 * song replaces (part of the recurring "lyrics mismatch").
 */
internal object LyricsCache {
    private val map = LinkedHashMap<String, List<Pair<Long, String>>>(64, 0.75f, true)
    fun key(title: String, artist: String, durationSec: Int = 0) =
        title.trim().lowercase() + "|" + artist.trim().lowercase() + if (durationSec > 0) "|$durationSec" else ""
    @Synchronized fun get(title: String, artist: String, durationSec: Int = 0): List<Pair<Long, String>>? = map[key(title, artist, durationSec)]
    @Synchronized fun put(title: String, artist: String, lyrics: List<Pair<Long, String>>, durationSec: Int = 0) {
        map[key(title, artist, durationSec)] = lyrics
        while (map.size > 60) { val k = map.keys.firstOrNull() ?: break; map.remove(k) }
    }
}


/** Cached lyrics fetch: returns the cached romanized lyrics, else fetches + romanizes + caches. */
private suspend fun getCachedLyrics(title: String, artist: String, durationSec: Int = 0): List<Pair<Long, String>> {
    LyricsCache.get(title, artist, durationSec)?.let { return it }
    val lyrics = romanizeLyricPairs(GatewayClient.getLyrics(title, artist, durationSec))
    // Cache even empty results briefly? No — only cache non-empty so a
    // transient failure doesn't poison the song; the caller shows "not found".
    if (lyrics.isNotEmpty()) LyricsCache.put(title, artist, lyrics, durationSec)
    return lyrics
}


/**
 * v335 lyrics-timing guard (user order 2026-12-21, rare-case "lyrics bigad
 * jata hai"): some providers hand back timestamps in SECONDS instead of
 * milliseconds, or plain untimed lines stamped i*4000ms. Against a
 * millisecond playback position every seconds-stamped line is already
 * "past", so the trimmer/editor froze on the LAST lines no matter where
 * the clip was moved; untimed lines re-anchored to the trim start showed
 * the same first lines at every clip position. Normalize once, at fetch:
 *  - sort + drop exact duplicates / negative stamps,
 *  - seconds-unit stamps (whole song fits inside durationSec as a plain
 *    number) are scaled to ms,
 *  - untimed plain lines are spread evenly across the REAL song length,
 *    so moving the clip shows the lines of that part of the song.
 * Genuine synced ms timestamps pass through untouched — no added delay.
 */
private fun normalizeLyricTimestamps(lyrics: List<Pair<Long, String>>, durationSec: Int): List<Pair<Long, String>> {
    if (lyrics.isEmpty()) return lyrics
    val clean = lyrics.filter { it.first >= 0L && it.second.isNotBlank() }
        .sortedBy { it.first }
        .distinctBy { it.first to it.second }
    if (clean.isEmpty() || durationSec < 30) return clean
    val durationMs = durationSec.toLong() * 1000L
    val last = clean.last().first
    if (isUntimedLyrics(clean) && clean.size > 1) {
        val step = durationMs / clean.size
        return clean.mapIndexed { i, pr -> (i * step) to pr.second }
    }
    if (clean.size >= 4 && last in 10L..(durationSec * 115L / 100L)) {
        return clean.map { (it.first * 1000L) to it.second }
    }
    return clean
}


/** Provider-aware lyrics fetch: routes YT Music tracks through YouTubeMusicClient synced sources without altering JioSaavn. */
internal suspend fun getSongLyrics(song: GatewayClient.Song, durationSec: Int = song.durationSec): List<Pair<Long, String>> {
    val isYtm = song.provider == MusicProviders.YTMUSIC || song.videoId.isNotBlank() || YouTubeMusicClient.isYtMusicUrl(song.url)
    if (!isYtm) return normalizeLyricTimestamps(getCachedLyrics(song.title, song.artist, durationSec), durationSec)
    val vid = YouTubeMusicClient.extractVideoId(song)
    val cacheKeyTitle = if (!vid.isNullOrBlank()) "ytm:$vid" else song.title
    LyricsCache.get(cacheKeyTitle, song.artist, durationSec)?.let { return normalizeLyricTimestamps(it, durationSec) }
    val fetched = YouTubeMusicClient.getSyncedLyrics(vid, song.title, song.artist, durationSec)
    val romanized = normalizeLyricTimestamps(romanizeLyricPairs(fetched), durationSec)
    if (romanized.isNotEmpty()) LyricsCache.put(cacheKeyTitle, song.artist, romanized, durationSec)
    return romanized
}


/**
 * Item 8 helpers: stock WhatsApp is strict about status media formats.
 * JPEG magic bytes (FF D8 FF); anything else (PNG/WebP) is re-encoded to
 * JPEG so the photo never renders as broken on the official app.
 */
internal fun isJpeg(bytes: ByteArray): Boolean =
    bytes.size >= 3 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xD8.toByte() && bytes[2] == 0xFF.toByte()


internal fun convertToJpeg(bytes: ByteArray): ByteArray? = runCatching {
    val src = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return@runCatching null
    val rgb = if (src.hasAlpha()) {
        android.graphics.Bitmap.createBitmap(src.width, src.height, android.graphics.Bitmap.Config.ARGB_8888).also { dst ->
            android.graphics.Canvas(dst).apply {
                drawColor(android.graphics.Color.BLACK)
                drawBitmap(src, 0f, 0f, null)
            }
            src.recycle()
        }
    } else src
    val out = java.io.ByteArrayOutputStream()
    rgb.compress(Bitmap.CompressFormat.JPEG, 100, out)
    if (rgb !== src) rgb.recycle() else src.recycle()
    out.toByteArray()
}.getOrNull()


internal fun makeMicroJpegThumbB64(bytes: ByteArray): String = runCatching {
    val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
    var sample = 1
    while (maxOf(opts.outWidth, opts.outHeight) / (sample * 2) >= 96) sample *= 2
    val o2 = BitmapFactory.Options().apply { inSampleSize = sample }
    val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, o2) ?: return@runCatching ""
    val scale = (48f / maxOf(bmp.width, bmp.height).coerceAtLeast(1)).coerceAtMost(1f)
    val thumb = if (scale < 1f) {
        android.graphics.Bitmap.createScaledBitmap(bmp, (bmp.width * scale).toInt().coerceAtLeast(1), (bmp.height * scale).toInt().coerceAtLeast(1), true)
    } else bmp
    val out = java.io.ByteArrayOutputStream()
    thumb.compress(Bitmap.CompressFormat.JPEG, 70, out)
    if (thumb !== bmp) thumb.recycle()
    bmp.recycle()
    Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
}.getOrDefault("")


/**
 * OOM fix (2026-11-12): copy a content-URI to a cache temp file so the
 * status upload can STREAM it instead of readBytes()ing a whole video
 * into RAM. Returns the temp file, or null if it could not be read.
 */
internal fun copyUriToTempFile(ctx: android.content.Context, uri: android.net.Uri): java.io.File? = runCatching {
    val tmp = java.io.File(ctx.cacheDir, "vorig_${System.currentTimeMillis()}.mp4")
    ctx.contentResolver.openInputStream(uri)?.use { input ->
        java.io.FileOutputStream(tmp).use { out -> input.copyTo(out, 262144) }
    } ?: return null
    if (tmp.exists() && tmp.length() > 0L) tmp else null
}.getOrNull()


/**
 * Untimed (plain/manual) lyrics carry fabricated `i * 4000ms` timestamps anchored at song start (0).
 * Playback, however, starts at the trim window — so without re-anchoring, the karaoke/preview shows
 * lines from the wrong part of the song ("another"/wrong lyrics) whenever trimStart > 0.
 * This shifts them so line 0 lands exactly on trimStart (4s cadence kept). Synced lyrics, whose
 * timestamps are real, pass through untouched. Idempotent: already-shifted lists never match the
 * fabricated pattern, so double-application is impossible.
 */
private fun isUntimedLyrics(lyrics: List<Pair<Long, String>>): Boolean {
    if (lyrics.isEmpty()) return false
    return lyrics.indices.all { i -> lyrics[i].first == i * 4000L }
}

internal fun reanchorUntimedLyrics(lyrics: List<Pair<Long, String>>, trimStart: Long): List<Pair<Long, String>> {
    if (trimStart <= 0L || !isUntimedLyrics(lyrics)) return lyrics
    return lyrics.map { (it.first + trimStart) to it.second }
}


/**
 * Pauses a [MediaPlayer] when the app goes to background (Lifecycle ON_PAUSE) — e.g. the user
 * picks a song and leaves WhatsAyX: the preview audio stops instead of playing on. [onPaused]
 * syncs the caller's UI state (play/pause icon). Disposal still releases the player (verified).
 */
@Composable
internal fun PauseOnBackground(player: MediaPlayer, onPaused: () -> Unit = {}) {
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner, player) {
        val obs = LifecycleEventObserver { _, e ->
            if (e == Lifecycle.Event.ON_PAUSE) { runCatching { if (player.isPlaying) player.pause() }; onPaused() }
        }
        owner.lifecycle.addObserver(obs)
        onDispose { owner.lifecycle.removeObserver(obs) }
    }
}


/** AyX public API base URL, retrieved from the obfuscated native C++ vault
 *  so the endpoint never appears in DEX or plain strings. */
object AyxEndpoints {
    fun base(): String = runCatching { NodeBridge.nativeVault(null, 0) }.getOrDefault("")
}


// ===== AyX JSON Configuration Integration (Firebase-style) =====
// Loads app/ayx-services.json config (packaged via Gradle task into
// res/values/ayx_config.xml) and provides the migrated connection
// functionality (AyX Group feature removed).
// come from the JSON config — no hardcoded values.

/** Holds the AyX service configuration loaded from packaged JSON resources. */
data class AyxServiceConfig(

    val projectId: String = "ayx-whatsapp",

    val applicationId: String = "ayx.whatsapp",

    val apiBaseUrl: String = AyxEndpoints.base(),

    val publicApiBaseUrl: String = AyxEndpoints.base(),

    val connectionTimeoutMs: Int = 15000,

    val readTimeoutMs: Int = 15000,

    val maxRetryAttempts: Int = 4,

    val featureGroupApi: Boolean = true,

    val featureGroupSync: Boolean = true,

    val featureHealthStatus: Boolean = true,
) {
    fun apiUrl(path: String): String {
        val p = if (path.startsWith("/")) path else "/$path"
        return apiBaseUrl.trimEnd('/') + p
    }
}


/** Loads AyX config from generated resources. Thread-safe, cached, never crashes. */
object AyxServiceConfigLoader {
    @Volatile private var cached: AyxServiceConfig? = null

    @Synchronized
    fun load(ctx: android.content.Context): AyxServiceConfig {
        cached?.let { return it }
        return try {
            val res = ctx.resources
            val pkg = ctx.packageName
            fun str(name: String, def: String): String {
                val id = res.getIdentifier(name, "string", pkg)
                return if (id != 0) res.getString(id) else def
            }
            fun bool(name: String, def: Boolean): Boolean {
                val id = res.getIdentifier(name, "bool", pkg)
                return if (id != 0) res.getBoolean(id) else def
            }
            fun intVal(name: String, def: Int): Int {
                val id = res.getIdentifier(name, "integer", pkg)
                return if (id != 0) res.getInteger(id) else def
            }
            AyxServiceConfig(
                projectId = str("ayx_project_id", "ayx-whatsapp"),
                applicationId = str("ayx_application_id", "ayx.whatsapp"),
                apiBaseUrl = str("ayx_api_base_url", AyxEndpoints.base()),
                publicApiBaseUrl = str("ayx_public_api_base_url", AyxEndpoints.base()),
                connectionTimeoutMs = intVal("ayx_connection_timeout_sec", 15) * 1000,
                readTimeoutMs = intVal("ayx_read_timeout_sec", 15) * 1000,
                maxRetryAttempts = intVal("ayx_max_retry_attempts", 4),
                featureGroupApi = bool("ayx_feature_group_api", true),
                featureGroupSync = bool("ayx_feature_group_sync", true),
                featureHealthStatus = bool("ayx_feature_health_status", true),
            ).also { cached = it }
        } catch (_: Exception) {
            AyxServiceConfig().also { cached = it }
        }
    }

}
