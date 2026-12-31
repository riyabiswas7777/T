package ayx.whatsapp

import ayx.whatsapp.ui.safeBlur
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.media.MediaMetadataRetriever
import android.media.MediaPlayer
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.key
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlinx.coroutines.flow.first
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Gesture
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.*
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.foundation.BorderStroke
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext


@Composable
internal fun AudioTrimmer(
    song: GatewayClient.Song,
    initialStart: Long = 0L,
    initialEnd: Long = 0L,
    backdropUri: Uri? = null,
    backdropType: String = "",
    backdropBytes: ByteArray? = null,
    onDone: (Long, Long, List<Pair<Long, String>>) -> Unit,
    onCancel: () -> Unit,
) {
    val ctx = LocalContext.current
    val player = remember { MediaPlayer() }
    val scope = rememberCoroutineScope()
    var durationMs by remember { mutableStateOf(0L) }
    var ready by remember { mutableStateOf(false) }
    var startMs by remember { mutableStateOf(initialStart) }
    var endMs by remember { mutableStateOf(if (initialEnd > initialStart) initialEnd else 15000L) }
    var posMs by remember { mutableStateOf(initialStart) }
    var playing by remember { mutableStateOf(false) }
    PauseOnBackground(player) { playing = false }
    var lyrics by remember { mutableStateOf<List<Pair<Long, String>>>(emptyList()) }
    var lyricsLoaded by remember { mutableStateOf(false) }
    var lyricsAttempt by remember { mutableStateOf(0) }
    var lyricsFetchDurSec by remember { mutableStateOf(song.durationSec) }
    var manualOpen by remember { mutableStateOf(false) }

    // Async cover artwork + picked status media background (shared helper, off UI thread)
    val (songArtBmp, statusMediaBmp) = rememberMusicOrMediaBackdrops(
        songImage = song.image,
        songTitle = song.title,
        songArtist = song.artist,
        backdropUri = backdropUri,
        backdropType = backdropType,
        backdropBytes = backdropBytes,
    )
    val bgBitmap = statusMediaBmp ?: songArtBmp

    val fakeBars = remember(song.url) { val r = java.util.Random(song.url.hashCode().toLong()); FloatArray(64) { 0.22f + r.nextFloat() * 0.78f } }
    var realBars by remember { mutableStateOf<FloatArray?>(null) }
    LaunchedEffect(song.url) {
        realBars = null
        realBars = ayxWaveformBars(song.url, 64)
    }
    val bars = realBars ?: fakeBars
    DisposableEffect(Unit) {
        runCatching {
            player.setDataSource(song.url)
            player.setOnPreparedListener { durationMs = it.duration.toLong().coerceAtLeast(1000L); startMs = initialStart.coerceIn(0L, (durationMs - 1000L).coerceAtLeast(0L)); endMs = (if (initialEnd > initialStart) minOf(initialEnd, durationMs) else minOf(15000L, durationMs)).coerceIn(startMs + 500L, durationMs); ready = true }
            player.setOnCompletionListener { playing = false }
            player.setOnErrorListener { _, _, _ -> true }
            player.prepareAsync()
        }
        onDispose {
            runCatching { player.setVolume(0f, 0f); if (player.isPlaying) player.pause() }
            android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
                runCatching { player.stop(); player.release() }
            }, 260L)
        }
    }
    LaunchedEffect(lyricsAttempt, lyricsFetchDurSec) {
        if (lyrics.isEmpty()) lyricsLoaded = false
        val fetchedLyrics = getSongLyrics(song, lyricsFetchDurSec)
        if (fetchedLyrics.isNotEmpty() || lyrics.isEmpty()) lyrics = fetchedLyrics
        lyricsLoaded = true
    }
    LaunchedEffect(ready) {
        if (!ready) return@LaunchedEffect
        val measuredSec = (durationMs / 1000L).toInt()
        if (measuredSec > 0 && kotlin.math.abs(measuredSec - lyricsFetchDurSec) >= 1) lyricsFetchDurSec = measuredSec
    }
    LaunchedEffect(playing) {
        while (playing) {
            posMs = runCatching { player.currentPosition.toLong() }.getOrDefault(posMs)
            if (posMs >= endMs) { runCatching { player.seekTo(startMs.toInt()) }; posMs = startMs }
            delay(50)
        }
    }
    val karaokeLyrics = remember(lyrics, startMs) { reanchorUntimedLyrics(lyrics, startMs) }
    val curLyric = karaokeLyrics.indexOfLast { it.first <= posMs }
    val hasLyrics = karaokeLyrics.isNotEmpty()
    val selLen = (endMs - startMs).coerceAtLeast(0L)

    Dialog(onDismissRequest = onCancel, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize().background(Color(0xFF090B0F))) {
            // Subtle blurred background artwork / picked photo — slightly soft-blurred when lyrics show
            if (bgBitmap != null) {
                val bgBlur = if (hasLyrics) 16.dp else 5.dp
                Image(
                    bitmap = bgBitmap,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    alpha = if (hasLyrics) 0.56f else 0.70f,
                    modifier = Modifier.fillMaxSize().safeBlur(bgBlur),
                )
            }
            Box(
                Modifier.fillMaxSize().background(
                    Brush.verticalGradient(
                        listOf(
                            Color(0xFF0A0D12).copy(alpha = 0.52f),
                            Color(0xFF090B10).copy(alpha = if (hasLyrics) 0.36f else 0.52f),
                            Color(0xFF07090D).copy(alpha = 0.90f),
                        )
                    )
                )
            )
            Column(
                Modifier.fillMaxSize()
                    .statusBarsPadding()
                    .displayCutoutPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
            ) {
                // ---- Redesigned Floating Glass Song Header ----
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    AyxDarkGlassCircle(
                        onClick = { runCatching { player.stop() }; onCancel() },
                        size = 42.dp,
                    ) {
                        AyxIcon(Icons.AutoMirrored.Filled.ArrowBack, "close", tint = Color.White, modifier = Modifier.size(20.dp))
                    }
                    Spacer(Modifier.width(8.dp))
                    Row(
                        Modifier.weight(1f)
                            .height(48.dp)
                            .ayxDarkGlass(RoundedCornerShape(24.dp))
                            .padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val thumb = songArtBmp ?: bgBitmap
                        Box(
                            Modifier.size(34.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color.White.copy(alpha = 0.12f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (thumb != null) {
                                Image(thumb, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                            } else {
                                AyxIcon(Icons.Filled.MusicNote, null, tint = AYX_GREEN, modifier = Modifier.size(18.dp))
                            }
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                song.title,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                buildString {
                                    if (song.artist.isNotBlank()) append(song.artist)
                                    if (durationMs > 0L) {
                                        if (isNotEmpty()) append(" · ")
                                        append(fmtMs(selLen))
                                    }
                                },
                                color = Color.White.copy(alpha = 0.72f),
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                    AyxDarkGlassCircle(
                        onClick = { runCatching { player.stop() }; onDone(startMs, endMs, reanchorUntimedLyrics(lyrics, startMs)) },
                        enabled = ready,
                        size = 42.dp,
                    ) {
                        AyxIcon(
                            Icons.Filled.Check,
                            "Done",
                            tint = if (ready) AYX_GREEN else Color.White.copy(alpha = 0.35f),
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }

                // ---- Blurred Frosted Lyrics Stage ----
                Box(
                    Modifier.weight(1f).fillMaxWidth().padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    if (!lyricsLoaded) {
                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = Color.Black.copy(alpha = 0.38f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
                        ) {
                            Row(Modifier.padding(horizontal = 18.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                                CircularProgressIndicator(Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                                Spacer(Modifier.width(12.dp))
                                Text(Lang.t("Loading synced lyrics…"), color = Color.White.copy(alpha = 0.9f), style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    } else if (karaokeLyrics.isEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = Color.Black.copy(alpha = 0.42f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.padding(horizontal = 20.dp, vertical = 22.dp),
                            ) {
                                AyxIcon(Icons.Filled.MusicNote, null, tint = Color.White.copy(alpha = 0.72f), modifier = Modifier.size(30.dp))
                                Spacer(Modifier.height(8.dp))
                                Text(Lang.t("Lyrics not found"), color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    Lang.t("You can still trim the audio or add custom lyrics manually."),
                                    color = Color.White.copy(alpha = 0.65f),
                                    style = MaterialTheme.typography.labelSmall,
                                    textAlign = TextAlign.Center,
                                )
                                Spacer(Modifier.height(14.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    OutlinedButton(
                                        onClick = { lyricsAttempt++ },
                                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
                                    ) { Text(Lang.t("Retry"), color = Color.White) }
                                    FilledTonalButton(onClick = { manualOpen = true }) { Text(Lang.t("Enter lyrics")) }
                                }
                            }
                        }
                    } else {
                        Box(
                            Modifier.fillMaxWidth()
                                .clip(RoundedCornerShape(26.dp))
                                .background(Color.Black.copy(alpha = 0.30f))
                                .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(26.dp))
                                .padding(horizontal = 16.dp, vertical = 18.dp),
                        ) {
                            Row(
                                Modifier.align(Alignment.TopCenter).fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    Lang.t("SYNCED LYRICS"),
                                    color = Color.White.copy(alpha = 0.56f),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    letterSpacing = 1.1.sp,
                                )
                                Text(
                                    Lang.t("Edit"),
                                    color = IOS_BLUE,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.clip(CircleShape).clickable { manualOpen = true }.padding(horizontal = 8.dp, vertical = 2.dp),
                                )
                            }
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.fillMaxWidth().padding(top = 24.dp, bottom = 6.dp),
                            ) {
                                for (off in -2..2) {
                                    val idx = curLyric + off
                                    if (idx in karaokeLyrics.indices) {
                                        val isCur = off == 0
                                        val alpha = when (kotlin.math.abs(off)) {
                                            0 -> 1f
                                            1 -> 0.56f
                                            else -> 0.24f
                                        }
                                        Text(
                                            text = karaokeLyrics[idx].second,
                                            color = Color.White.copy(alpha = alpha),
                                            fontWeight = if (isCur) FontWeight.ExtraBold else FontWeight.Medium,
                                            fontSize = if (isCur) 22.sp else if (kotlin.math.abs(off) == 1) 15.sp else 13.sp,
                                            lineHeight = if (isCur) 28.sp else 20.sp,
                                            textAlign = TextAlign.Center,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.padding(vertical = if (isCur) 8.dp else 4.dp, horizontal = 6.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // ---- Modern Glass Bottom Waveform & Length Trimmer Dock ----
                Surface(
                    shape = RoundedCornerShape(26.dp),
                    color = Color(0xFF0E1218).copy(alpha = 0.78f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp)) {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Box(
                                    Modifier.size(40.dp)
                                        .clip(CircleShape)
                                        .background(if (ready) IOS_BLUE.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.08f))
                                        .border(1.dp, if (ready) IOS_BLUE.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.16f), CircleShape)
                                        .clickable(enabled = ready) {
                                            if (playing) {
                                                runCatching { player.pause() }; playing = false
                                            } else runCatching {
                                                player.seekTo(startMs.toInt()); posMs = startMs; player.start(); playing = true
                                            }
                                        },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    AyxIcon(
                                        if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                        "play",
                                        tint = if (ready) IOS_BLUE else Color.White.copy(alpha = 0.4f),
                                        modifier = Modifier.size(22.dp),
                                    )
                                }
                                Surface(
                                    shape = CircleShape,
                                    color = Color.White.copy(alpha = 0.09f),
                                ) {
                                    Text(
                                        Lang.f("%s → %s", fmtMs(startMs), fmtMs(endMs)),
                                        color = Color.White,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    )
                                }
                            }
                            Text(
                                Lang.f("%s / %s", fmtMs(posMs), fmtMs(durationMs)),
                                color = Color.White.copy(alpha = 0.80f),
                                style = MaterialTheme.typography.labelMedium,
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        Box(
                            Modifier.fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color.White.copy(alpha = 0.05f))
                                .padding(horizontal = 4.dp, vertical = 4.dp),
                        ) {
                            WaveformTrimmer(bars, durationMs, startMs, endMs, posMs, edgeHandles = true) { ns, ne ->
                                startMs = ns; endMs = ne
                                // v335: lyric position follows the clip move
                                // IMMEDIATELY, ready or not — gating posMs on
                                // `ready` left the synced-lyrics card frozen
                                // on stale lines while dragging the clip.
                                posMs = ns
                                if (ready) runCatching { player.seekTo(ns.toInt()) }
                            }
                        }
                        if (durationMs > 6000L) {
                            val clampedLen = selLen.coerceIn(1000L, durationMs)
                            val maxLen = minOf(60000L, durationMs)
                            Spacer(Modifier.height(8.dp))
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Text(Lang.t("Length"), color = Color.White.copy(alpha = 0.72f), style = MaterialTheme.typography.labelMedium)
                                Slider(
                                    value = clampedLen.toFloat().coerceIn(5000f, maxLen.toFloat()),
                                    onValueChange = { nl ->
                                        val newLen = nl.toLong().coerceIn(5000L, maxLen)
                                        endMs = (startMs + newLen).coerceAtMost(durationMs)
                                        if (endMs - startMs < newLen) startMs = (endMs - newLen).coerceAtLeast(0L)
                                        posMs = startMs
                                        if (ready) runCatching { player.seekTo(startMs.toInt()) }
                                    },
                                    valueRange = 5000f..maxLen.toFloat(),
                                    modifier = Modifier.weight(1f).padding(horizontal = 10.dp),
                                    colors = SliderDefaults.colors(
                                        thumbColor = IOS_BLUE,
                                        activeTrackColor = IOS_BLUE,
                                        inactiveTrackColor = Color.White.copy(alpha = 0.22f),
                                    ),
                                )
                                Surface(shape = CircleShape, color = IOS_BLUE.copy(alpha = 0.18f)) {
                                    Text(
                                        fmtMs(clampedLen),
                                        color = IOS_BLUE,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                                    )
                                }
                            }
                        }
                        Text(
                            Lang.t("Drag edges to trim • Swipe track to move clip"),
                            color = Color.White.copy(alpha = 0.50f),
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(top = 4.dp).align(Alignment.CenterHorizontally),
                        )
                    }
                }
            }
        }
        if (manualOpen) ManualLyricsDialog(
            onDone = { lines ->
                val base = lines.mapIndexed { i, s -> (i * 4000L) to s }
                lyrics = base
                scope.launch { lyrics = romanizeLyricPairs(base) }
                manualOpen = false
            },
            onCancel = { manualOpen = false },
        )
    }
}


/**
 * WhatsApp-style VIDEO trimmer: filmstrip of real frame thumbnails, two
 * draggable edge handles, dimmed unselected regions, moving playhead.
 * Replaces the waveform UI for VIDEO only (the song trimmer keeps the
 * waveform). Trim semantics are unchanged — [onChange] reports start/end ms
 * exactly like the waveform did, and the send-time trim is untouched.
 *
 * Gesture model (rewritten after device testing of the first version):
 * the drag target is chosen from the EXACT down position and the down is
 * consumed immediately, so (a) no touch-slop offset can mis-pick a handle,
 * (b) the parent column's vertical scroll can never steal a mixed-axis drag,
 * and (c) values track the finger 1:1 from the TOTAL displacement since the
 * down — no per-event deltas to lose or truncate. The container carries
 * [systemGestureExclusion] so an edge-starting handle drag is never stolen
 * by Android's gesture-navigation Back. [onScrubChange] tells the host a
 * drag is live so its playback loop doesn't fight the seek targets.
 */
@Composable
internal fun VideoFilmstripTrimmer(
    ctx: android.content.Context,
    uri: Uri,
    durationMs: Long,
    startMs: Long,
    endMs: Long,
    posMs: Long,
    onChange: (Long, Long) -> Unit,
    onSeek: (Long) -> Unit,
    onScrubChange: (Boolean) -> Unit = {},
) {
    // Frame thumbnails spread across the whole duration, decoded once per
    // video on IO (MediaMetadataRetriever is slow — never on the UI thread).
    val frames = remember(uri, durationMs) { mutableStateOf<List<ImageBitmap>>(emptyList()) }
    LaunchedEffect(uri, durationMs) {
        if (durationMs <= 0L) return@LaunchedEffect
        val list = withContext(Dispatchers.IO) {
            runCatching {
                val mmr = MediaMetadataRetriever()
                try {
                    mmr.setDataSource(ctx, uri)
                    val n = 14
                    val out = ArrayList<ImageBitmap>(n)
                    for (i in 0 until n) {
                        val tUs = durationMs * 1000L * i / (n - 1)
                        val f = mmr.getFrameAtTime(tUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                        if (f != null) {
                            val targetW = 120
                            val targetH = (targetW * f.height / f.width.coerceAtLeast(1)).coerceIn(40, 200)
                            out.add(android.graphics.Bitmap.createScaledBitmap(f, targetW, targetH, false).asImageBitmap())
                        }
                    }
                    out
                } finally { runCatching { mmr.release() } }
            }.getOrDefault(emptyList())
        }
        frames.value = list
    }
    val curStart by rememberUpdatedState(startMs)
    val curEnd by rememberUpdatedState(endMs)
    val curChange by rememberUpdatedState(onChange)
    val curSeek by rememberUpdatedState(onSeek)
    val curScrub by rememberUpdatedState(onScrubChange)
    val grabPx = with(LocalDensity.current) { 24.dp.toPx() }
    // systemGestureExclusion: the strip's bounds are excluded from Android's
    // edge gesture zones — dragging a handle that sits at the screen edge can
    // no longer be hijacked into a Back navigation.
    Box(Modifier.fillMaxWidth().height(72.dp).systemGestureExclusion().clip(RoundedCornerShape(10.dp)).background(Color(0xFF1C1C1E))) {
        // Filmstrip of real frames.
        Row(Modifier.fillMaxSize()) {
            val fs = frames.value
            if (fs.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(Lang.t("Loading frames…"), color = Color.White.copy(alpha = 0.6f), style = MaterialTheme.typography.labelSmall)
                }
            } else {
                fs.forEach { img -> Image(img, null, Modifier.weight(1f).fillMaxSize(), contentScale = ContentScale.Crop) }
            }
        }
        // Overlay: dimmed unselected regions, selection frame + white grip
        // handles, moving playhead — plus ALL drag handling. Target picking
        // uses the exact down position: within the grab zone of an edge =
        // resize that edge (nearer edge wins when both are in range); anywhere
        // else (inside OR outside the selection) = move the whole window by
        // the finger delta — no dead zones anywhere on the strip.
        Canvas(Modifier.fillMaxSize().pointerInput(uri, durationMs) {
            val w = size.width.toFloat().coerceAtLeast(1f)
            if (durationMs <= 0L) return@pointerInput
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                val startX = curStart.toFloat() / durationMs * w
                val endX = curEnd.toFloat() / durationMs * w
                val dStart = kotlin.math.abs(down.position.x - startX)
                val dEnd = kotlin.math.abs(down.position.x - endX)
                val mode = when {
                    dStart <= grabPx && dStart <= dEnd -> 1   // left edge
                    dEnd <= grabPx -> 2                        // right edge
                    else -> 3                                  // move window
                }
                // Claim the gesture NOW: every change from here on is consumed,
                // so the parent vertical scroll (and any other ancestor handler)
                // can never take this drag over mid-flight.
                down.consume()
                val startAtDown = curStart
                val endAtDown = curEnd
                val downX: Float = down.position.x
                val minLen = 1000L
                curScrub(true)
                try {
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (change.previousPressed && !change.pressed) { change.consume(); break }  // up or canceled (inlined changedToUpOrCanceled — that import does not resolve on this classpath)
                        val totalDx: Float = change.position.x - downX
                        if (totalDx != 0f) {
                            change.consume()
                            // 1:1 mapping from TOTAL displacement — immune to
                            // dropped/coalesced events and per-event truncation.
                            val dMs: Long = (totalDx / w * durationMs).toLong()
                            when (mode) {
                                1 -> { val ns = (startAtDown + dMs).coerceIn(0L, (endAtDown - minLen).coerceAtLeast(0L)); curChange(ns, endAtDown); curSeek(ns) }
                                // Seek a hair BEFORE the end: landing exactly on it
                                // (or on the media end) reads as "window finished"
                                // to the player and yanks the preview back mid-drag.
                                2 -> { val ne = (endAtDown + dMs).coerceIn((startAtDown + minLen).coerceAtMost(durationMs), durationMs); curChange(startAtDown, ne); curSeek((ne - 400L).coerceAtLeast(startAtDown)) }
                                else -> { val len = (endAtDown - startAtDown).coerceAtLeast(minLen); val ns = (startAtDown + dMs).coerceIn(0L, (durationMs - len).coerceAtLeast(0L)); curChange(ns, ns + len); curSeek(ns) }
                            }
                        }
                    }
                } finally {
                    curScrub(false)
                }
            }
        }) {
            if (durationMs > 0) {
                val selStartX = startMs.toFloat() / durationMs * size.width
                val selEndX = endMs.toFloat() / durationMs * size.width
                drawRect(Color.Black.copy(alpha = 0.55f), topLeft = Offset(0f, 0f), size = Size(selStartX.coerceAtLeast(0f), size.height))
                drawRect(Color.Black.copy(alpha = 0.55f), topLeft = Offset(selEndX, 0f), size = Size((size.width - selEndX).coerceAtLeast(0f), size.height))
                drawRoundRect(Color.White, topLeft = Offset(selStartX, 0f), size = Size((selEndX - selStartX).coerceAtLeast(2f), size.height), cornerRadius = CornerRadius(10f, 10f), style = Stroke(width = 3f))
                val hw = 14f
                for (hx in listOf(selStartX, selEndX)) {
                    drawRoundRect(Color.White, topLeft = Offset(hx - hw / 2f, 0f), size = Size(hw, size.height), cornerRadius = CornerRadius(7f, 7f))
                    for (dy in listOf(0.38f, 0.5f, 0.62f)) drawCircle(Color(0xFF1C1C1E), radius = 2.4f, center = Offset(hx, size.height * dy))
                }
                if (posMs in 0..durationMs) {
                    val px = posMs.toFloat() / durationMs * size.width
                    drawRect(Color.White, topLeft = Offset(px - 1.5f, 0f), size = Size(3f, size.height))
                }
            }
        }
    }
}


@Composable
private fun WaveformTrimmer(bars: FloatArray, durationMs: Long, startMs: Long, endMs: Long, posMs: Long, edgeHandles: Boolean = false, onChange: (Long, Long) -> Unit) {
    val selLen = (endMs - startMs).coerceAtLeast(1000L)
    val curStart by rememberUpdatedState(startMs)
    val curLen by rememberUpdatedState(selLen)
    val grabPx = with(LocalDensity.current) { 30.dp.toPx() }
    Column(Modifier.fillMaxWidth()) {
        Canvas(Modifier.fillMaxWidth().height(88.dp).clip(RoundedCornerShape(14.dp)).background(Color(0xFF1C1C1E)).pointerInput(durationMs, edgeHandles) {
            val w = size.width.toFloat().coerceAtLeast(1f)
            var accS = 0L
            var accE = 0L
            var mode = 0   // 0 = move whole window, 1 = drag LEFT edge, 2 = drag RIGHT edge
            detectHorizontalDragGestures(
                onDragStart = { off ->
                    accS = curStart; accE = curStart + curLen; mode = 0
                    if (edgeHandles && durationMs > 0) {
                        val sx = curStart.toFloat() / durationMs * w
                        val ex = (curStart + curLen).toFloat() / durationMs * w
                        mode = when {
                            kotlin.math.abs(off.x - sx) <= grabPx -> 1
                            kotlin.math.abs(off.x - ex) <= grabPx -> 2
                            else -> 0
                        }
                    }
                },
                onHorizontalDrag = { _, dragAmount ->
                    if (durationMs <= 0) return@detectHorizontalDragGestures
                    val dMs = (dragAmount / w * durationMs).toLong()
                    val minLen = 1000L
                    when (mode) {
                        1 -> { accS = (accS + dMs).coerceIn(0L, (accE - minLen).coerceAtLeast(0L)); onChange(accS, accE) }
                        2 -> { accE = (accE + dMs).coerceIn((accS + minLen).coerceAtMost(durationMs), durationMs); onChange(accS, accE) }
                        else -> {
                            val len = (accE - accS).coerceAtLeast(minLen)
                            accS = (accS + dMs).coerceIn(0L, (durationMs - len).coerceAtLeast(0L))
                            accE = accS + len
                            onChange(accS, accE)
                        }
                    }
                }
            )
        }) {
            val n = bars.size
            val barW = size.width / n
            val selStartX = if (durationMs > 0) startMs.toFloat() / durationMs * size.width else 0f
            val selEndX = if (durationMs > 0) endMs.toFloat() / durationMs * size.width else size.width
            // Instagram-style: GREY bars outside, BRIGHT WHITE bars inside the window.
            for (i in 0 until n) {
                val bx = i * barW
                val h = bars[i] * size.height
                val inSel = bx + barW / 2 in selStartX..selEndX
                drawRoundRect(if (inSel) Color.White else Color(0xFF8E8E93),
                    topLeft = androidx.compose.ui.geometry.Offset(bx + 1f, (size.height - h) / 2f),
                    size = androidx.compose.ui.geometry.Size((barW - 2f).coerceAtLeast(1f), h),
                    cornerRadius = CornerRadius(3f, 3f))
            }
            // Dim outside the selection.
            drawRect(Color.Black.copy(alpha = 0.45f), topLeft = androidx.compose.ui.geometry.Offset(0f, 0f), size = androidx.compose.ui.geometry.Size(selStartX.coerceAtLeast(0f), size.height))
            drawRect(Color.Black.copy(alpha = 0.45f), topLeft = androidx.compose.ui.geometry.Offset(selEndX, 0f), size = androidx.compose.ui.geometry.Size((size.width - selEndX).coerceAtLeast(0f), size.height))
            // Rounded selection window: WHITE border, subtle white fill.
            // V3 (edgeHandles): LEFT and RIGHT edges are draggable handles (the selection itself sets the length);
            // otherwise the window has a fixed length and you swipe the waveform to move it.
            drawRoundRect(Color.White.copy(alpha = 0.08f), topLeft = androidx.compose.ui.geometry.Offset(selStartX, 0f),
                size = androidx.compose.ui.geometry.Size((selEndX - selStartX).coerceAtLeast(2f), size.height), cornerRadius = CornerRadius(14f, 14f))
            drawRoundRect(Color.White, topLeft = androidx.compose.ui.geometry.Offset(selStartX, 0f),
                size = androidx.compose.ui.geometry.Size((selEndX - selStartX).coerceAtLeast(2f), size.height), cornerRadius = CornerRadius(14f, 14f), style = Stroke(width = 3f))
            if (edgeHandles) {
                // Draggable edge handles: white grip bars with dark dots.
                val hw = 13f
                for (hx in listOf(selStartX, selEndX)) {
                    drawRoundRect(Color.White, topLeft = Offset(hx - hw / 2f, 0f), size = Size(hw, size.height), cornerRadius = CornerRadius(6f, 6f))
                    for (dy in listOf(0.38f, 0.5f, 0.62f)) drawCircle(Color(0xFF1C1C1E), radius = 2.4f, center = Offset(hx, size.height * dy))
                }
            }
            if (posMs in startMs..endMs && durationMs > 0) {
                val px = posMs.toFloat() / durationMs * size.width
                drawRect(Color.Yellow, topLeft = androidx.compose.ui.geometry.Offset(px - 1.5f, 0f), size = androidx.compose.ui.geometry.Size(3f, size.height))
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(fmtMs(startMs), color = Color.White.copy(alpha = 0.7f), style = MaterialTheme.typography.labelSmall)
            Text(fmtMs(endMs), color = Color.White.copy(alpha = 0.7f), style = MaterialTheme.typography.labelSmall)
        }
    }
}


internal fun fmtMs(ms: Long): String { val s = (ms / 1000).coerceAtLeast(0); return (s / 60).toString() + ":" + (s % 60).toString().padStart(2, '0') }


/** Devanagari (Hindi) script detector — U+0900..U+097F. */
/** Any native Indic script (Devanagari, Gurmukhi, Bengali, Tamil, …) — mirrors Node's NATIVE range
 *  (U+0900–U+0D7F). Devanagari + Gurmukhi are transliterated deterministically on-device-side via
 *  Node (no AI key needed); other scripts fall back to the AI path when a key exists. */
internal fun hasNativeScript(s: String): Boolean = s.any { it in '\u0900'..'\u0D7F' }


/**
 * Romanize any native-script lines via the EXISTING backend ([GatewayClient.translateLines] with romanize=true).
 * Devanagari + Gurmukhi are transliterated deterministically (no AI key needed); other native scripts
 * use the AI path when a key exists. English (non-native) lines are left untouched. On any failure the
 * ORIGINAL lines come back — never a crash, never fake text.
 */
internal suspend fun romanizeStrings(lines: List<String>): List<String> {
    if (lines.none { hasNativeScript(it) }) return lines
    val rom = runCatching { GatewayClient.translateLines(lines, romanize = true) }.getOrNull()
    if (rom == null || rom.size != lines.size) return lines
    return lines.mapIndexed { i, s -> rom[i].ifBlank { s } }
}
