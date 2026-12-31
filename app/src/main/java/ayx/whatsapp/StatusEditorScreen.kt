package ayx.whatsapp

import ayx.whatsapp.ui.ayxDialogAlpha
import ayx.whatsapp.ui.safeBlur
import android.app.Activity
import android.content.Context
import androidx.compose.foundation.gestures.detectTapGestures
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.widget.Toast
import android.media.MediaMetadataRetriever
import android.media.MediaPlayer
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.key
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.unit.sp
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.Animatable
import androidx.compose.ui.graphics.drawscope.translate
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import androidx.compose.foundation.layout.offset
import androidx.media3.exoplayer.ExoPlayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.alpha
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.material3.Icon
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext


@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
internal fun StatusEditor(uri: Uri, type: String, contacts: List<DeviceContact>, dpCache: MutableMap<String, ImageBitmap?>, onUpload: (String, String, List<String>, GatewayClient.Song?, Long, Long, List<Pair<Long, String>>, Float, Float, Int, Boolean, ByteArray?, Long, Long, Boolean, Uri?, String, Boolean, Long) -> Unit, onCancel: () -> Unit) {
    val ctx = LocalContext.current
    var caption by remember { mutableStateOf("") }
    var audience by remember { mutableStateOf("all") }
    var selected by remember { mutableStateOf(setOf<String>()) }
    var pickAudience by remember { mutableStateOf(false) }
    var song by remember { mutableStateOf<GatewayClient.Song?>(null) }
    var trimStart by remember { mutableStateOf(0L) }
    var trimEnd by remember { mutableStateOf(15000L) }
    var songToTrim by remember { mutableStateOf<GatewayClient.Song?>(null) }
    var songLyrics by remember { mutableStateOf<List<Pair<Long, String>>>(emptyList()) }
    var lyricY by remember { mutableStateOf(0.18f) }      // Instagram-style text sits near the top
    var lyricScale by remember { mutableStateOf(1f) }
    // Lyrics display style — chosen by double-tapping the preview (or the
    // song panel's "Lyrics style" button), persisted in LyricsStyleStore,
    // and the SAME style id drives the send-time render (MediaTools), so
    // the editor preview matches what a photo status bakes in.
    val animStyle = LyricsStyleStore.style.value
    var lyricsHidden by remember { mutableStateOf(false) }   // per-post: lyrics off in the preview AND in the posted status
    var lyricsStyleOpen by remember { mutableStateOf(false) }
    var previewPos by remember { mutableStateOf(0L) }
    // ---- Media (Image 2): re-pickable + removable inside the editor ----
    var mediaUri by remember { mutableStateOf<Uri?>(uri) }
    var mediaType by remember { mutableStateOf(type) }
    var editedBytes by remember { mutableStateOf<ByteArray?>(null) }   // AI-edited photo bytes (posted instead of the raw file)
    var aiEditOpen by remember { mutableStateOf(false) }
    var showAiPausedMsg by remember { mutableStateOf(false) }   // V5: AI Edit temporarily paused
    var cropOpen by remember { mutableStateOf(false) }          // V4: photo crop dialog
    // ---- AI Lyrics Translate: opens the translate sheet (language choice, real backend) ----
    var translatedLyrics by remember { mutableStateOf<List<Pair<Long, String>>?>(null) }
    var translatedActive by remember { mutableStateOf(false) }
    // Translated-lyrics cache keyed by song URL: trimming the same song
    // (or re-picking it) restores the translation instead of forcing a
    // fresh translate every time.
    val translatedCache = remember { mutableMapOf<String, List<Pair<Long, String>>>() }
    var translateOpen by remember { mutableStateOf(false) }
    var showAiSettingsDlg by remember { mutableStateOf(false) }
    var showGroqDlg by remember { mutableStateOf(false) }
    val displayLyrics = if (translatedActive) (translatedLyrics ?: songLyrics) else songLyrics
    // Lyrics are romanized at fetch time; this is a safety net for any native script that slipped through.
    val romanize = displayLyrics.any { hasNativeScript(it.second) }
    // ---- Video: trim + mute (honest — applied to the posted file) ----
    var videoMuted by remember { mutableStateOf(false) }
    var videoDuration by remember { mutableStateOf(0L) }
    var vTrimStart by remember { mutableStateOf(0L) }
    var vTrimEnd by remember { mutableStateOf(0L) }
    var videoPos by remember { mutableStateOf(0L) }
    var videoPlaying by remember { mutableStateOf(false) }
    var exoPlayer by remember { mutableStateOf<androidx.media3.exoplayer.ExoPlayer?>(null) }
    var videoTrimOpen by remember { mutableStateOf(false) }   // V3: trimmer panel toggled from the ✂ Trim button in the video header
    var trimScrubbing by remember { mutableStateOf(false) }   // true while a trim handle/window drag is in progress — the preview loop must not fight the drag
    // ---- Song tap toggles the AI Lyrics Translate button below the song row ----
    var showTranslateRow by remember { mutableStateOf(false) }
    var songQuery by remember { mutableStateOf("") }   // last song-search query (preserved across replace)
    // v280: re-pick inside the editor uses the same in-app picker sheet
    // (AyxStatusPickerSheet below) — no more system gallery here either.
    var pickerOpen by remember { mutableStateOf(false) }
    // Video duration + trim defaults: always release MediaMetadataRetriever and skip redundant
    // file open when ExoPlayer already knows the duration (prevents 5-6s video codec contention).
    var videoFirstFrame by remember(mediaUri, mediaType) { mutableStateOf(false) }
    LaunchedEffect(mediaUri, mediaType) {
        val localUri = mediaUri
        if (mediaType != "video" || localUri == null) {
            videoDuration = 0L; vTrimStart = 0L; vTrimEnd = 0L; videoPlaying = false; videoTrimOpen = false; videoFirstFrame = false
            return@LaunchedEffect
        }
        videoTrimOpen = false
        videoPlaying = true
        // Wait briefly for ExoPlayer onReady to supply duration natively; fall back cleanly if still 0.
        kotlinx.coroutines.delay(900L)
        if (videoDuration <= 0L) {
            val dur = withContext(Dispatchers.IO) {
                val r = MediaMetadataRetriever()
                try {
                    r.setDataSource(ctx, localUri)
                    r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
                } catch (_: Throwable) { 0L } finally { runCatching { r.release() } }
            }
            if (dur > 0L) {
                videoDuration = dur
                if (vTrimEnd <= 0L) vTrimEnd = minOf(60000L, dur)
            }
        }
    }
    var musicOpen by remember { mutableStateOf(false) }
    val editorBlur by animateDpAsState(if (musicOpen) 18.dp else 0.dp, label = "editorblur")   // blur editor behind the music sheet
    val player = remember { MediaPlayer() }
    var playing by remember { mutableStateOf(false) }
    var preparedSongUrl by remember { mutableStateOf<String?>(null) }
    var pendingSongAutoStart by remember { mutableStateOf(false) }
    var songPreviewGen by remember { mutableStateOf(0) }
    var songPreviewPending by remember { mutableStateOf(false) }
    fun startSongSynced(sg: GatewayClient.Song, seekMs: Long, restartVideo: Boolean) {
        runCatching {
            val canQuickResume = !restartVideo && preparedSongUrl == sg.url && runCatching { player.duration }.getOrDefault(0) > 0
            if (canQuickResume) {
                songPreviewPending = false
                player.seekTo(seekMs.toInt())
                player.start()
                playing = true
                previewPos = seekMs
                return
            }
            preparedSongUrl = null
            player.reset()
            player.setDataSource(sg.url)
            val gen = ++songPreviewGen
            songPreviewPending = true
            player.setOnPreparedListener {
                if (gen == songPreviewGen) {
                    preparedSongUrl = sg.url
                    songPreviewPending = false
                    it.seekTo(seekMs.toInt())
                    it.start()
                    playing = true
                    previewPos = seekMs
                    if (restartVideo && mediaType == "video") {
                        runCatching {
                            exoPlayer?.seekTo(vTrimStart)
                            exoPlayer?.play()
                        }
                        videoPos = vTrimStart
                        videoPlaying = true
                    }
                }
            }
            player.setOnCompletionListener { playing = false }
            player.setOnErrorListener { _, _, _ ->
                if (gen == songPreviewGen) {
                    songPreviewPending = false
                    preparedSongUrl = null
                }
                playing = false
                true
            }
            player.prepareAsync()
        }
    }
    // Video preview loop: loop continuously inside the trim window (sync song start too).
    LaunchedEffect(videoPlaying) {
        while (videoPlaying) {
            videoPos = runCatching { exoPlayer?.currentPosition ?: 0L }.getOrDefault(videoPos)
            // While the user is scrubbing a trim handle, the seek target sits ON
            // (or past) the window end — enforcing the end-stop mid-drag paused
            // the preview and yanked it back to the start, which is exactly why
            // end-handle drags felt broken. The loop applies only when not scrubbing.
            if (!trimScrubbing && vTrimEnd > 0L && videoPos >= vTrimEnd) {
                runCatching {
                    exoPlayer?.seekTo(vTrimStart)
                    if (exoPlayer?.playWhenReady != true) exoPlayer?.play()
                }
                videoPos = vTrimStart
                if (playing && song != null) {
                    runCatching { player.seekTo(trimStart.toInt()) }
                    previewPos = trimStart
                }
            }
            delay(90)
        }
    }
    DisposableEffect(Unit) { onDispose { runCatching { player.release() }; runCatching { exoPlayer?.release() } } }
    // Pause the song preview when the app goes to background (user leaves WhatsAyX mid-preview).
    PauseOnBackground(player) { playing = false }
    LaunchedEffect(playing) { while (playing) { previewPos = runCatching { player.currentPosition.toLong() }.getOrDefault(previewPos); if (trimEnd > 0 && previewPos >= trimEnd) { runCatching { player.seekTo(trimStart.toInt()) }; previewPos = trimStart }; delay(50) } }
    // Song–video trim sync (Instagram/WhatsApp behaviour): with a video AND
    // a song attached, the song window's LENGTH follows the video trim
    // length — a 60 s video selection means 60 s of song, never a fixed
    // 15 s. The song's START stays where the user put it (song trimmer /
    // default); only the end moves, live, as the video trim changes. If
    // start + video length runs past the song's own end, the end clamps to
    // the song end — the song plays out its remainder, no looping is
    // invented. The effect pauses while the song trimmer itself is open
    // (its Done applies the same fit via this effect when it closes), and
    // it fires on video (re)load too, so attaching a song to an already
    // trimmed video fits immediately. Lyrics timing is untouched: preview
    // and send both read the song position against the same absolute lyric
    // timestamps — only the window LENGTH's source changes.
    LaunchedEffect(vTrimStart, vTrimEnd, trimStart, song, mediaType, songToTrim) {
        val sg = song ?: return@LaunchedEffect
        if (mediaType != "video" || songToTrim != null) return@LaunchedEffect
        val vLen = vTrimEnd - vTrimStart
        if (vLen <= 0L) return@LaunchedEffect
        val songDurMs = sg.durationSec.toLong() * 1000L
        val target = if (songDurMs > 0L) minOf(trimStart + vLen, songDurMs) else trimStart + vLen
        if (target > trimStart && target != trimEnd) trimEnd = target
    }
    // videoPlaying is a MIRROR of the real player, never a free-running
    // guess. ExoVideoPlayer can pause the player on its own — its internal
    // ON_PAUSE lifecycle observer fires on any activity pause (picker,
    // system overlay, interruptions while the song sheet/trimmer dialogs
    // are up) — and before this listener existed, nothing ever wrote that
    // pause back: the UI kept showing the pause glyph over a frozen frame,
    // the trim-window loop polled a paused player forever, and no path
    // re-asserted play (the 961bcff desync class, hit via video+song).
    // The listener keeps the icon and the loop truthful from now on.
    DisposableEffect(exoPlayer) {
        val pl = exoPlayer
        var listener: androidx.media3.common.Player.Listener? = null
        if (pl != null) {
            videoPlaying = pl.playWhenReady
            listener = object : androidx.media3.common.Player.Listener {
                override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) { videoPlaying = playWhenReady }
            }
            pl.addListener(listener)
        }
        onDispose { if (pl != null && listener != null) runCatching { pl.removeListener(listener) } }
    }
    // The song flow (search sheet / AudioTrimmer) must not strand the
    // video: if the preview was playing when the flow opened, re-assert
    // play when it closes — with a song attached the video plays exactly
    // like it does without one. A deliberate pause before the flow is
    // respected (nothing is force-played).
    var resumeAfterSong by remember { mutableStateOf(false) }
    val songFlowOpen = musicOpen || songToTrim != null
    LaunchedEffect(songFlowOpen) {
        if (songFlowOpen) {
            if (exoPlayer?.playWhenReady == true) {
                resumeAfterSong = true
                runCatching { exoPlayer?.pause() }
                videoPlaying = false
            }
        } else if (resumeAfterSong) {
            resumeAfterSong = false
            val sg = song
            if (sg != null && playing) runCatching { exoPlayer?.play() }
            else if (sg == null) runCatching { exoPlayer?.play() }
        }
    }
    // ---- AudioTrimmer audio exclusivity ----
    // The trimmer runs its OWN MediaPlayer. Before this, opening it left
    // the editor's players running underneath: the song preview kept
    // playing (double / echo audio against the trimmer's own preview)
    // and a video status kept sounding its own track under the dialog
    // too. While the trimmer is open it owns the audio alone: both
    // editor players pause on open, and what was playing is remembered
    // so closing the trimmer hands control straight back — the video
    // replays (here, or via the resumeAfterSong effect above; a double
    // play() is harmless), and the song preview restarts on the —
    // possibly re-trimmed — window, exactly like a fresh press of its
    // play button. Cancel out of the trimmer returns to the music sheet
    // (musicOpen): the flow is still open then, the sheet owns the
    // audio, and nothing resumes early underneath it.
    var trimPausedSong by remember { mutableStateOf(false) }
    var trimPausedVideo by remember { mutableStateOf(false) }
    LaunchedEffect(songToTrim != null) {
        if (songToTrim != null) {
            trimPausedSong = playing || songPreviewPending
            songPreviewGen++   // a prepare landing mid-trimmer must not start the editor preview under it
            songPreviewPending = false
            if (playing) { runCatching { player.pause() }; playing = false }
            trimPausedVideo = exoPlayer?.playWhenReady == true
            if (trimPausedVideo) runCatching { exoPlayer?.pause() }
        } else {
            val sg = song
            if (pendingSongAutoStart && !musicOpen && sg != null) {
                pendingSongAutoStart = false
                trimPausedVideo = false
                trimPausedSong = false
                startSongSynced(sg, trimStart, restartVideo = mediaType == "video")
            } else {
                if (trimPausedVideo) {
                    trimPausedVideo = false
                    if (!musicOpen) runCatching { exoPlayer?.play() }
                }
                if (trimPausedSong) {
                    trimPausedSong = false
                    if (!musicOpen && sg != null) startSongSynced(sg, trimStart, restartVideo = false)
                }
            }
        }
    }
    // Transient pause glyph flashed on a center-tap pause (WhatsApp-style);
    // while the video is actually playing there is NO center icon at all.
    var centerFlash by remember { mutableStateOf(false) }
    LaunchedEffect(centerFlash) { if (centerFlash) { delay(600); centerFlash = false } }

    // ---- Frosted-sheet backdrop (bottom controls panel) ----
    // The video renders on a SurfaceView, OUTSIDE the Compose canvas, so a
    // live backdrop blur of it is not possible. Closest real equivalent: a
    // PixelCopy snapshot of the window region behind the panel (PixelCopy
    // DOES capture SurfaceView pixels), downscaled + blurred. Any failure
    // leaves the translucent scrim alone — still frosted, never a crash.
    //
    // STABLE BY DESIGN (user: "blur permanently set kar — keyboard open
    // rahe ya na rahe"): the snapshot is captured ONCE per media, when the
    // sheet has first settled over it, and NEVER re-captured on layout
    // changes. The old effect was keyed on panelRect, and the IME opening
    // or closing moves the sheet (imePadding) → new rect → fresh capture:
    // the backdrop layers hid for the capture frames and the new snapshot
    // landed at a shifted crop — the sheet flashed and jumped ("disco
    // dance") on every keyboard toggle. The one bitmap now stays put: the
    // sheet draws it Crop-filled at whatever height/position the IME gives
    // the sheet, with no hide-show cycle in the IME path. Only a media
    // change (new photo/video picked) earns ONE fresh capture.
    var sheetBackdrop by remember { mutableStateOf<android.graphics.Bitmap?>(null) }
    var panelRect by remember { mutableStateOf<androidx.compose.ui.geometry.Rect?>(null) }
    var capturingSheet by remember { mutableStateOf(false) }
    // Header frost: the top bar gets the SAME treatment as the sheet —
    // its own frozen snapshot, captured with the same once-per-media
    // discipline (see the header capture effect below), so the top of
    // the screen can never disco either.
    var headerBackdrop by remember { mutableStateOf<android.graphics.Bitmap?>(null) }
    var headerRect by remember { mutableStateOf<androidx.compose.ui.geometry.Rect?>(null) }
    var capturingHeader by remember { mutableStateOf(false) }
    // v161: backdrop-capture discipline. mediaRendered flips when the
    // media has ACTUALLY rendered (image decoded / video first frame);
    // the capture effects below wait for it — a blind timer froze
    // whatever was under the editor (the home screen showing through a
    // not-yet-drawn video surface) into the frost for the whole
    // session. *Live marks a bitmap captured after the render; *H is
    // the fixed on-screen height each backdrop is drawn at (its
    // capture-rect height), so an IME-driven sheet resize can never
    // re-crop / re-blur it per frame (the visible "disco").
    var mediaRendered by remember(mediaUri, mediaType) { mutableStateOf(false) }
    var sheetBackdropFor by remember { mutableStateOf<Uri?>(null) }
    var headerBackdropFor by remember { mutableStateOf<Uri?>(null) }
    var sheetBackdropLive by remember { mutableStateOf(false) }
    var headerBackdropLive by remember { mutableStateOf(false) }
    var sheetBackdropH by remember { mutableStateOf(0.dp) }
    var headerBackdropH by remember { mutableStateOf(0.dp) }
    val backdropDensity = LocalDensity.current
    val sheetView = LocalView.current
    LaunchedEffect(mediaUri, mediaType, mediaRendered) {
        if (mediaUri == null) { sheetBackdrop = null; sheetBackdropFor = null; return@LaunchedEffect }
        // New media: never show the previous media's snapshot behind it.
        if (sheetBackdropFor != mediaUri) { sheetBackdrop = null; sheetBackdropFor = mediaUri; sheetBackdropLive = false }
        // v169: IMAGE media never reaches the PixelCopy capture below.
        // The old capture froze the PANEL'S SCREEN REGION — but the
        // photo is ContentScale.Fit (letterboxed), so wherever the
        // panel didn't overlap the fitted photo the snapshot was the
        // black letterbox, and with the tall song panel open the WHOLE
        // backdrop came out black ("blur invisible ho gaya" — user).
        // The image branch now derives the backdrop from the decoded
        // bitmap itself (race-free, letterbox-proof); PixelCopy stays
        // for VIDEO only, whose SurfaceView pixels exist nowhere else.
        if (mediaType == "image") return@LaunchedEffect
        // v161 capture gating (see the state comment above): a LIVE
        // (post-render) capture for this media is final — keep it. A
        // pre-render capture is kept only until the render lands; the
        // mediaRendered flip then restarts this effect and it
        // re-captures exactly once, live.
        if (sheetBackdrop != null && sheetBackdropLive) return@LaunchedEffect
        if (sheetBackdrop != null && !mediaRendered) return@LaunchedEffect
        if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.O) return@LaunchedEffect
        var ctx: Context = sheetView.context
        var hops = 0
        while (ctx is android.content.ContextWrapper && ctx !is Activity && hops < 5) { ctx = ctx.baseContext; hops++ }
        val win = (ctx as? Activity)?.window ?: return@LaunchedEffect
        // Wait for the sheet's first settled layout (panelRect is fed by
        // onGloballyPositioned in the sheet below). Rect changes AFTER this
        // (IME, trimmer, song row) are deliberately ignored — this effect
        // does not re-capture for them.
        var settled = panelRect
        var tries = 0
        while ((settled == null || settled.width < 10f || settled.height < 10f) && tries < 24) { delay(50); settled = panelRect; tries++ }
        val settledRect = settled ?: return@LaunchedEffect
        if (settledRect.width < 10f || settledRect.height < 10f) return@LaunchedEffect
        // Wait (bounded) for the media itself to render before freezing
        // the backdrop; on timeout capture anyway (previous behavior).
        var rw = 0
        while (!mediaRendered && rw < 70) { delay(50); rw++ }
        delay(300)   // let the media render real frames behind the sheet first
        var attempt = 0
        var gotSheet = false
        while (attempt < 2 && !gotSheet) {
            attempt++
            capturingSheet = true
            try {
                androidx.compose.runtime.withFrameNanos { }
                androidx.compose.runtime.withFrameNanos { }
                delay(40)
                // Freshest rect at capture time (the sheet may have grown
                // since settle, e.g. a song row appeared). After this ONE
                // capture the bitmap is fixed for this media.
                val capRect = panelRect ?: settledRect
                val bmp = captureWindowRegion(win, capRect)
                if (bmp != null) {
                    sheetBackdrop = bmp; gotSheet = true
                    sheetBackdropLive = mediaRendered
                    sheetBackdropH = with(backdropDensity) { capRect.height.toDp() }
                } else if (attempt < 2) delay(400)
            } catch (e: Exception) {
                // Snapshot is best-effort decoration; the scrim carries the look.
                if (attempt < 2) delay(400)
            } finally {
                capturingSheet = false
            }
        }
    }
    // ---- Frosted-header backdrop (top bar) ----
    // Captured with the IDENTICAL discipline as the sheet's: once per
    // media, after the bar's first settled layout, ONE retry on failure,
    // and never re-captured on IME/layout changes (the effect is keyed
    // on the media only). While a capture runs, the header's backdrop
    // layers hide (capturingHeader), so the snapshot sees the media
    // itself, not the bar's own rendering — same trick as the sheet.
    LaunchedEffect(mediaUri, mediaType, mediaRendered) {
        if (mediaUri == null) { headerBackdrop = null; headerBackdropFor = null; return@LaunchedEffect }
        // New media: never show the previous media's snapshot behind it.
        if (headerBackdropFor != mediaUri) { headerBackdrop = null; headerBackdropFor = mediaUri; headerBackdropLive = false }
        // v169: images derive the header backdrop from the bitmap too
        // (see the sheet capture above) — PixelCopy is video-only now.
        if (mediaType == "image") return@LaunchedEffect
        // Same v161 gating as the sheet capture: a live (post-render)
        // capture is final; a pre-render capture is upgraded once when
        // the render lands.
        if (headerBackdrop != null && headerBackdropLive) return@LaunchedEffect
        if (headerBackdrop != null && !mediaRendered) return@LaunchedEffect
        if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.O) return@LaunchedEffect
        var hctx: Context = sheetView.context
        var hhops = 0
        while (hctx is android.content.ContextWrapper && hctx !is Activity && hhops < 5) { hctx = hctx.baseContext; hhops++ }
        val hwin = (hctx as? Activity)?.window ?: return@LaunchedEffect
        // Wait for the header's first settled layout (headerRect is fed
        // by onGloballyPositioned on the top bar below).
        var hsettled = headerRect
        var htries = 0
        while ((hsettled == null || hsettled.width < 10f || hsettled.height < 10f) && htries < 24) { delay(50); hsettled = headerRect; htries++ }
        val hsettledRect = hsettled ?: return@LaunchedEffect
        if (hsettledRect.width < 10f || hsettledRect.height < 10f) return@LaunchedEffect
        // Bounded wait for the media render (see the sheet effect).
        var hrw = 0
        while (!mediaRendered && hrw < 70) { delay(50); hrw++ }
        delay(300)   // let the media render real frames behind the header first
        var hattempt = 0
        var hgot = false
        while (hattempt < 2 && !hgot) {
            hattempt++
            capturingHeader = true
            try {
                androidx.compose.runtime.withFrameNanos { }
                androidx.compose.runtime.withFrameNanos { }
                delay(40)
                val hcapRect = headerRect ?: hsettledRect
                val hbmp = captureWindowRegion(hwin, hcapRect)
                if (hbmp != null) {
                    headerBackdrop = hbmp; hgot = true
                    headerBackdropLive = mediaRendered
                    headerBackdropH = with(backdropDensity) { hcapRect.height.toDp() }
                } else if (hattempt < 2) delay(400)
            } catch (e: Exception) {
                // Snapshot is best-effort decoration; the scrim carries the look.
                if (hattempt < 2) delay(400)
            } finally {
                capturingHeader = false
            }
        }
    }
    // LYRICS CLOCK = REAL PLAYBACK ONLY — never a free-running timer.
    // Drivers: (1) the song-preview MediaPlayer poll above (photo statuses,
    // and video statuses while the song preview itself is playing);
    // (2) THIS binding for video statuses: the lyric position follows the
    // VIDEO player's real position, mapped into the song window. videoPos
    // advances only while the video actually plays (the preview-loop poll
    // stops when paused; trimmer seeks also move it, so scrubbing the
    // trimmer moves the lyric line too) — a paused/frozen video freezes
    // the lyrics on the current line.
    // DELETED here: the old auto-scrub loop that advanced previewPos on a
    // timer whenever the song preview wasn't playing. It animated the
    // lyrics on their own with nothing playing at all (user: "song off ha
    // uske baad bhi lyrics chalta hai") and, on video statuses, ran them
    // at a made-up pace unrelated to the video. Song removed → the remove
    // handler clears songLyrics, the overlay unmounts, and no driver is
    // left with anything to advance.
    LaunchedEffect(videoPos, mediaType, song, playing, trimStart, trimEnd) {
        if (mediaType != "video" || song == null || playing) return@LaunchedEffect
        previewPos = (trimStart + (videoPos - vTrimStart)).coerceIn(trimStart, maxOf(trimStart, trimEnd))
    }
    val audLabel = when (audience) { "except" -> "Except " + selected.size; "only" -> "Only " + selected.size; else -> "My contacts" }
    // L: drawn as an overlay INSIDE the edge-to-edge activity window (not a Dialog). On some phones a Dialog window
    // sits inside the status/nav-bar zones, so the IME inset it saw was too small and the caption box + green send
    // button stayed hidden behind the keyboard (→ "status with caption can't be uploaded"). The activity delivers
    // the real IME inset, so only the bottom controls row is lifted and the media stays fixed.
    BackHandler(onBack = onCancel)
    ForceLightSystemBarIcons()
    Box(Modifier.fullscreenOverlay()) {
        val focusManager = LocalFocusManager.current
        val view = LocalView.current
        Surface(Modifier.fillMaxSize(), color = Color.Black) {
            // ---- Full-bleed overlay layout: media fills the screen; top bar + controls float above it ----
            // v191b (user: blur showed the image in header + navigation):
            // the music-open blur no longer wraps the WHOLE editor —
            // it now lives on the MEDIA layer only (below), so the
            // header bar + bottom sheet stay sharp and clean.
            val editorBackdrop = rememberAyxChromeBackdropState()
            val decodedImageState by produceState<Pair<Boolean, ImageBitmap?>>(false to null, mediaUri, mediaType, editedBytes) {
                value = if (mediaUri != null && mediaType == "image") {
                    withContext(Dispatchers.IO) {
                        val eb = editedBytes
                        val img = if (eb != null) {
                            MediaTools.decodeDisplayBitmap(eb, 2048)?.asImageBitmap()
                        } else {
                            MediaTools.decodeDisplayBitmap(ctx, mediaUri!!, 2048)?.asImageBitmap()
                        }
                        true to img
                    }
                } else {
                    false to null
                }
            }
            // Instant 0ms cover from shared MediaThumbCache (no duplicate MediaMetadataRetriever stall).
            val cachedVideoThumb = remember(mediaUri, mediaType) {
                val localUri = mediaUri
                if (localUri != null && mediaType == "video") MediaThumbCache.getAnyForUri(localUri) else null
            }
            val videoBackdropBmp by produceState<ImageBitmap?>(cachedVideoThumb, mediaUri, mediaType) {
                if (cachedVideoThumb != null) {
                    value = cachedVideoThumb
                    return@produceState
                }
                val localUri = mediaUri
                value = if (localUri != null && mediaType == "video") {
                    withContext(Dispatchers.IO) {
                        val mmr = android.media.MediaMetadataRetriever()
                        try {
                            mmr.setDataSource(ctx, localUri)
                            val scaled = if (Build.VERSION.SDK_INT >= 27) {
                                mmr.getScaledFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC, 360, 360)
                            } else {
                                mmr.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)?.let { raw ->
                                    val s = 360f / maxOf(raw.width, raw.height).coerceAtLeast(1)
                                    if (s < 1f) Bitmap.createScaledBitmap(raw, (raw.width * s).toInt().coerceAtLeast(1), (raw.height * s).toInt().coerceAtLeast(1), true) else raw
                                }
                            }
                            scaled?.asImageBitmap()
                        } catch (_: Throwable) { null } finally { runCatching { mmr.release() } }
                    }
                } else null
            }
            val editorEnter = remember(mediaUri) { Animatable(0f) }
            LaunchedEffect(mediaUri) {
                editorEnter.animateTo(1f, tween(260, easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)))
            }
            val videoCoverAlpha by animateFloatAsState(
                targetValue = if (videoFirstFrame) 0f else 1f,
                animationSpec = tween(260, easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)),
                label = "vidCoverA",
            )
            val videoCoverBlur by animateDpAsState(
                targetValue = if (videoFirstFrame) 0.dp else 14.dp,
                animationSpec = tween(260, easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)),
                label = "vidCoverB",
            )
            CompositionLocalProvider(LocalAyxChromeBackdrop provides editorBackdrop) {
            Box(Modifier.fillMaxSize()) {
                val statusTop = WindowInsets.statusBars.union(WindowInsets.displayCutout).asPaddingValues().calculateTopPadding()
                val floatingHdr = AyxHeaderSettings.floating.value
                val headerClearPad = statusTop + if (floatingHdr) 66.dp else 60.dp
                // Backdrop layer for real Liquid Glass on top X, header pills, Add a caption..., and Send button.
                // Videos record the extracted cover frame here while ExoVideoPlayer renders above untouched.
                val editorGlassActive = AyxNaviSettings.liquidGlass.value || ChatStyle.roundedBoxBlurDp.value > 0
                Box(
                    Modifier.fillMaxSize().ayxEdgeBlurs(
                        topStripHeight = 0.dp,
                        topEnabled = false,
                        topMaxRadius = 0.dp,
                        backdropState = editorBackdrop,
                        backdropCaptureEnabled = editorGlassActive,
                        backdropBackground = Color.Black,
                    ).safeBlur(editorBlur),
                ) {
                    if (mediaType == "image" && decodedImageState.second != null) {
                        Box(Modifier.fillMaxSize().padding(top = headerClearPad, bottom = 76.dp), contentAlignment = Alignment.Center) {
                            Image(decodedImageState.second!!, null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                        }
                    } else if (mediaType == "video" && videoBackdropBmp != null) {
                        Box(Modifier.fillMaxSize().padding(top = headerClearPad, bottom = 76.dp), contentAlignment = Alignment.Center) {
                            Image(videoBackdropBmp!!, null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                        }
                    }
                }
                // ---- Media layer: framed cleanly below the top header + cutout bar so screenshots never bleed behind notification icons or New Story ----
                Box(Modifier.fillMaxSize().padding(top = headerClearPad, bottom = 76.dp).safeBlur(editorBlur).clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { focusManager.clearFocus() }, contentAlignment = Alignment.Center) {
                    val curUri = mediaUri
                    if (curUri == null) {
                            // Empty state: add a photo or video again.
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(Lang.t("Add a photo or video"), color = Color.White.copy(alpha = 0.7f))
                                Spacer(Modifier.height(10.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    TextButton(onClick = { pickerOpen = true }) { Text(Lang.t("Add photo"), color = Color.White) }
                                    TextButton(onClick = { pickerOpen = true }) { Text(Lang.t("Add video"), color = Color.White) }
                                }
                            }
                        }
                        else if (mediaType == "image") {
                            val decodeDone = decodedImageState.first
                            val bmp = decodedImageState.second
                            LaunchedEffect(bmp) {
                                if (bmp != null) {
                                    mediaRendered = true   // v161: gates the backdrop captures
                                    val ab = bmp.asAndroidBitmap()
                                    val small = runCatching { android.graphics.Bitmap.createScaledBitmap(ab, (ab.width / 6).coerceAtLeast(1), (ab.height / 6).coerceAtLeast(1), true) }.getOrNull()
                                    if (small != null) {
                                        sheetBackdrop = small; sheetBackdropFor = curUri; sheetBackdropLive = true
                                        panelRect?.let { sheetBackdropH = with(backdropDensity) { it.height.toDp() } }
                                    }
                                }
                            }
                            if (bmp == null && !decodeDone) CircularProgressIndicator(color = Color.White)
                            else if (bmp == null) Text(Lang.t("Preview unavailable"), color = Color.White)
                            if (editedBytes != null) Text(Lang.t("Edited ✓"), color = Color.White, style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.align(Alignment.TopStart).padding(top = 12.dp, start = 12.dp).background(Color.Black.copy(alpha = 0.65f), uiShapeFor(8)).padding(horizontal = 8.dp, vertical = 4.dp))
                            // L: Crop moved to the header (icon); "Edit image with AI" removed for now.
                        }
                        else {
                            // Video preview (instant blurred cover -> razor-sharp live ExoPlayer fade on first frame).
                            key(curUri) {
                                ExoVideoPlayer(
                                    uri = curUri,
                                    modifier = Modifier.fillMaxSize().graphicsLayer {
                                        val p = editorEnter.value
                                        alpha = p
                                        val sc = 1.035f - 0.035f * p
                                        scaleX = sc
                                        scaleY = sc
                                    },
                                    autoPlay = true,
                                    looping = true,
                                    muted = videoMuted,
                                    onPlayer = { exoPlayer = it; runCatching { it.seekTo(vTrimStart) } },
                                    onReady = {
                                        mediaRendered = true
                                        val d = runCatching { exoPlayer?.duration ?: 0L }.getOrDefault(0L)
                                        if (d > 0L && videoDuration <= 0L) {
                                            videoDuration = d
                                            if (vTrimEnd <= 0L) vTrimEnd = minOf(60000L, d)
                                        }
                                    },
                                    onFirstFrame = {
                                        videoFirstFrame = true
                                        mediaRendered = true
                                    },
                                    onError = { msg ->
                                        runCatching { exoPlayer?.pause() }
                                        videoPlaying = false
                                        runCatching { AyxToast.show(ctx, Lang.t("Video preview failed — try re-selecting the video"), Toast.LENGTH_LONG) }
                                    },
                                    onCompletion = {
                                        runCatching { exoPlayer?.seekTo(vTrimStart); exoPlayer?.play() }
                                        videoPlaying = true
                                        videoPos = vTrimStart
                                    },
                                )
                            }
                            if (videoBackdropBmp != null && videoCoverAlpha > 0.02f) {
                                Image(
                                    videoBackdropBmp!!,
                                    null,
                                    Modifier
                                        .fillMaxSize()
                                        .graphicsLayer { alpha = videoCoverAlpha * editorEnter.value }
                                        .then(if (videoCoverBlur > 0.5.dp) Modifier.safeBlur(videoCoverBlur) else Modifier),
                                    contentScale = ContentScale.Fit,
                                )
                            }
                            // Center tap layer (WhatsApp-style): the WHOLE video
                            // area toggles play/pause directly — previously only
                            // the small center button did, and taps on the video
                            // body merely dismissed the keyboard over a frozen
                            // frame. The toggle reads the player's REAL state
                            // (playWhenReady); the glyph follows the player
                            // mirror (videoPlaying): playing → NO icon at all;
                            // tap-to-pause → pause glyph flashes briefly, then
                            // the steady play glyph; paused → play glyph, and
                            // tapping hides it as playback resumes.
                            Box(Modifier.fillMaxSize().clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {
                                focusManager.clearFocus()
                                // Keyboard up (caption typing): the tap ONLY
                                // dismisses the keyboard — it must not ALSO
                                // pause the video (user: "just keyboard down
                                // hoga; agar firse tap kya to video pause
                                // hoga"). IME visibility is read imperatively
                                // at tap time from the window insets — a
                                // WindowInsets.ime composition read here would
                                // recompose this whole video branch on every
                                // frame of the keyboard animation (the storm
                                // CaptionFieldTint's leaf-scope read avoids).
                                val imeUp = androidx.core.view.ViewCompat.getRootWindowInsets(view)
                                    ?.isVisible(androidx.core.view.WindowInsetsCompat.Type.ime()) == true
                                val pl = exoPlayer
                                if (!imeUp && pl != null) {
                                    runCatching {
                                        if (pl.playWhenReady) {
                                            pl.pause()
                                            videoPlaying = false
                                            centerFlash = true
                                            // Pause song in lockstep when video is paused by tap.
                                            songPreviewGen++
                                            songPreviewPending = false
                                            if (playing) {
                                                runCatching { player.pause() }
                                                playing = false
                                            }
                                        } else {
                                            // Recover a player that never prepared (or was reset):
                                            // reload + prepare instead of flipping UI state blindly.
                                            if (pl.playbackState == androidx.media3.common.Player.STATE_IDLE) {
                                                pl.setMediaItem(androidx.media3.common.MediaItem.fromUri(curUri))
                                                pl.prepare()
                                            }
                                            if (pl.currentPosition < vTrimStart || (vTrimEnd > 0L && pl.currentPosition >= vTrimEnd)) pl.seekTo(vTrimStart)
                                            pl.play()
                                            videoPlaying = true
                                            val sg = song
                                            if (sg != null) {
                                                val mapped = (trimStart + (pl.currentPosition - vTrimStart).coerceAtLeast(0L))
                                                    .coerceIn(trimStart, maxOf(trimStart, trimEnd - 150L))
                                                startSongSynced(sg, mapped, restartVideo = false)
                                            }
                                        }
                                    }
                                }
                            }, contentAlignment = Alignment.Center) {
                                val flashAlpha by animateFloatAsState(if (centerFlash) 1f else 0f, animationSpec = tween(280), label = "centerFlashAlpha")
                                if (flashAlpha > 0.03f) {
                                    AyxIcon(Icons.Filled.Pause, "pause video", tint = Color.White.copy(alpha = flashAlpha),
                                        modifier = Modifier.background(Color.Black.copy(alpha = 0.5f * flashAlpha), CircleShape).padding(12.dp))
                                } else if (!videoPlaying) {
                                    AyxIcon(Icons.Filled.PlayArrow, "play video", tint = Color.White,
                                        modifier = Modifier.background(Color.Black.copy(alpha = 0.5f), CircleShape).padding(12.dp))
                                }
                            }
                            // L: Trim moved to the header (icon).
                        }
                    if (displayLyrics.isNotEmpty() && !lyricsHidden) {
                        val active = displayLyrics.lastOrNull { it.first <= previewPos + 200L }
                        val line = active?.second ?: displayLyrics.firstOrNull { it.first in trimStart..trimEnd }?.second ?: ""
                        // NO full-screen gesture layer anymore: this container
                        // hit-tests nothing itself, so taps outside the lyric
                        // lines fall through to the video tap layer beneath
                        // (play/pause works everywhere else again). ONLY the
                        // lyric box — the lines' own bounds + grab padding —
                        // owns drag / pinch / double-tap. (The old overlay was
                        // one fillMaxSize pointerInput box: it swallowed every
                        // tap on the preview, so with lyrics showing, the
                        // video underneath could never be tapped to play.)
                        var lyricAreaH by remember { mutableStateOf(0) }
                        // v169: the STABLE full height of the media area —
                        // the tallest height the overlay area ever reports.
                        // The IME only ever shrinks the area, so the max is
                        // the no-keyboard height; the lyric block is
                        // anchored against THIS, never against the shrunk
                        // current height, so opening/closing the keyboard
                        // cannot move the text.
                        var lyricAreaFullH by remember { mutableStateOf(0) }
                        Box(Modifier.fillMaxSize().onGloballyPositioned { lyricAreaH = it.size.height; if (it.size.height > lyricAreaFullH) lyricAreaFullH = it.size.height }.pointerInput(Unit) {
                            // TWO-FINGER pinch for the lyrics, tracked at the
                            // WHOLE preview area. It used to live only on the
                            // lyric-lines box below — a box barely one line
                            // tall, so a natural pinch (fingers centimetres
                            // apart) almost always put the second finger
                            // OUTSIDE the box's bounds, that pointer was never
                            // delivered to it, and the transform gesture never
                            // formed: pinch-to-resize simply did not exist on
                            // the photo path the user tried (same shared
                            // overlay serves video). This tracker stays out
                            // of the way until a second finger lands: taps,
                            // single-finger drags and the video centre tap
                            // pass through unconsumed exactly as before, and
                            // when a pinch starts ON the lyric box, that
                            // box's own transform detector consumes the moves
                            // first (it sits deeper in the hit order) — when
                            // it has consumed BOTH pointers it is running the
                            // transform itself and this tracker defers, so
                            // the zoom is never applied twice; a pinch that
                            // STRADDLES the box edge (only one pointer
                            // consumed) is rescued in the tracking loop
                            // below. The state
                            // written here (lyricScale / lyricY) is the same
                            // state the box detector writes and the send /
                            // bake path reads: preview == posted.
                            awaitEachGesture {
                                val first = awaitFirstDown(requireUnconsumed = false)
                                var second: androidx.compose.ui.input.pointer.PointerInputChange? = null
                                var firstGone = false
                                // No arming timeout: a deliberate pinch often lands
                                // its second finger well after the first (touch,
                                // look, then spread). The old 300ms window killed
                                // the gesture block in that case, and it could not
                                // re-arm until BOTH fingers had lifted — slow
                                // pinches simply never formed. Waiting costs
                                // nothing: this tracker consumes nothing meanwhile.
                                while (second == null && !firstGone) {
                                    val ev = awaitPointerEvent()
                                    second = ev.changes.firstOrNull { it.id != first.id && it.pressed }
                                    if (ev.changes.firstOrNull { it.id == first.id }?.pressed != true) firstGone = true
                                }
                                val s0 = second ?: return@awaitEachGesture
                                var prevDist = (s0.position - first.position).getDistance()
                                var prevCy = (s0.position.y + first.position.y) / 2f
                                while (true) {
                                    val ev = awaitPointerEvent()
                                    val a = ev.changes.firstOrNull { it.id == first.id }
                                    val b = ev.changes.firstOrNull { it.id == s0.id }
                                    if (a == null || b == null || !a.pressed || !b.pressed) break
                                    val dist = (b.position - a.position).getDistance()
                                    val cy = (b.position.y + a.position.y) / 2f
                                    // Who else has claimed these pointers decides what
                                    // this tracker may do:
                                    // - BOTH consumed: the lyric box sees both fingers
                                    //   and is running its own transform (zoom + pan)
                                    //   — defer, never double-apply.
                                    // - NEITHER consumed: nobody else wants them —
                                    //   full pinch here (scale + centroid pan).
                                    // - EXACTLY ONE consumed: the STRADDLE pinch —
                                    //   one finger on the lyric box, the other off
                                    //   it. The box only ever receives its own finger,
                                    //   so it pans lyricY with that finger as a plain
                                    //   drag and consumes just that one change; the
                                    //   old blanket both-unconsumed check then
                                    //   refused the zoom for the WHOLE gesture —
                                    //   and a natural pinch centred on the lines
                                    //   almost always straddles (the box is ~one
                                    //   line tall, the fingers land above/below
                                    //   it), which is why pinch-to-resize still
                                    //   felt dead. Here the span still drives the
                                    //   SCALE; only the pan is left to the box's
                                    //   own finger, so lyricY is never doubled.
                                    val consumedCount = (if (a.isConsumed) 1 else 0) + (if (b.isConsumed) 1 else 0)
                                    if (consumedCount < 2 && prevDist > 1f && dist > 1f) {
                                        lyricScale = (lyricScale * (dist / prevDist)).coerceIn(0.5f, 2.5f)
                                        if (consumedCount == 0) {
                                            // v169: pan divides by the FULL area
                                            // height (not the possibly
                                            // IME-shrunk detector height), so a
                                            // drag means the same lyricY delta
                                            // with the keyboard up or down.
                                            lyricY = (lyricY + (cy - prevCy) / (if (lyricAreaFullH > 0) lyricAreaFullH else size.height).toFloat()).coerceIn(0.06f, 0.9f)
                                        }
                                        ev.changes.forEach { runCatching { it.consume() } }
                                    }
                                    prevDist = dist; prevCy = cy
                                }
                            }
                        }) {
                            if (line.isNotBlank()) {
                                // v169 (user: "dono mein text upar jaata ha"):
                                // the block's TOP edge is pinned at lyricY ×
                                // the media area's FULL height, and the block
                                // grows DOWNWARD from there. The old
                                // BiasAlignment positioned the block by
                                // proportional interpolation between the
                                // area's top and bottom, so (a) a line that
                                // wrapped to more rows — a TALLER block —
                                // rode UP (and dropped back for short lines),
                                // and (b) when the keyboard shrank the area,
                                // the same lyricY landed higher on screen.
                                // Top-edge anchoring kills both, and matches
                                // the photo bake, whose block also starts at
                                // h * lyricY and stacks downward.
                                Box(Modifier.align(if (animStyle == LyricsStyleStore.REVEAL) Alignment.TopStart else Alignment.TopCenter)
                                    .offset(y = with(LocalDensity.current) { (lyricY * (if (lyricAreaFullH > lyricAreaH) lyricAreaFullH else lyricAreaH)).toDp() })
                                    .fillMaxWidth(0.92f)
                                    .pointerInput(Unit) {
                                        detectTransformGestures { _, pan, zoom, _ ->
                                            // Pan scales by the PREVIEW height, not this
                                            // box's height (the box is only as tall as
                                            // the lyric lines — dividing by it would
                                            // fling lyricY across the screen). The
                                            // preview height is the area's FULL
                                            // height (lyricAreaFullH, v169 — the
                                            // IME-shrunk current height would
                                            // over-pan with the keyboard open).
                                            val hPx = when { lyricAreaFullH > 0 -> lyricAreaFullH.toFloat(); lyricAreaH > 0 -> lyricAreaH.toFloat(); else -> size.height.toFloat() }
                                            lyricY = (lyricY + pan.y / hPx).coerceIn(0.06f, 0.9f)
                                            lyricScale = (lyricScale * zoom).coerceIn(0.5f, 2.5f)
                                        }
                                    }.pointerInput(Unit) {
                                        // double-tap the LYRICS -> style chooser
                                        detectTapGestures(onDoubleTap = { lyricsStyleOpen = true })
                                    }
                                    .padding(vertical = 12.dp)) {
                                    if (animStyle == LyricsStyleStore.REVEAL) {
                                        // Reveal (the default style): words build left→right, newest word in the accent color (v169; was grey), UPPERCASE bold, no shadow
                                        val lineStart = active?.first ?: 0L
                                        val nextStart = displayLyrics.firstOrNull { it.first > lineStart }?.first ?: (lineStart + 3000L)
                                        val dur = (nextStart - lineStart).coerceIn(700L, 6000L)
                                        val ph = ((previewPos - lineStart).toFloat() / (dur * 0.82f)).coerceIn(0f, 1f)
                                        val words = line.trim().uppercase().split(Regex("\\s+")).filter { it.isNotEmpty() }
                                        val shown = kotlin.math.ceil(ph * words.size).toInt().coerceIn(1, words.size)
                                        FlowRow(Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp),
                                            horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                            for (i in 0 until shown) {
                                                Text(words[i], color = if (i == shown - 1) Color(LyricsStyleStore.activeColorArgb()) else Color.White,
                                                    fontSize = (LyricsStyleStore.LYRIC_BASE_SP * lyricScale).sp, fontWeight = FontWeight.Black, lineHeight = (LyricsStyleStore.LYRIC_LINE_SP * lyricScale).sp)
                                            }
                                        }

                                    } else {
                                        // Letters (9) needs the line's window end:
                                        // the next line's start, or the trim end
                                        // for the last line. Other styles get
                                        // the same value and ignore it.
                                        val ls = active?.first ?: 0L
                                        val le = displayLyrics.firstOrNull { it.first > ls }?.first ?: trimEnd
                                        StyledLyricLine(line, ls, previewPos, animStyle, lyricScale,
                                            Modifier.fillMaxWidth().padding(horizontal = 8.dp), lineEndMs = le)
                                    }
                                }
                            }
                            Text(Lang.t("drag • pinch to resize lyrics"), color = Color.White.copy(alpha = 0.5f), style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.align(Alignment.TopCenter).padding(top = 6.dp))
                        }
                    }
                    // v276: music sticker preview — what viewers will see
                    // (top, under the header; lyrics default to 18% height,
                    // so the two never overlap at rest).
                    // v276: capture to a local val — `song` is a delegated
                    // state property, so Kotlin can't smart-cast it after
                    // the null check (build #641 failed on this).
                    val sng = song
                    if (sng != null) {
                        MusicStickerChip(sng.title, sng.artist, Modifier.align(Alignment.TopCenter).padding(top = headerClearPad + 12.dp))
                    }
                }
                // Unified Smoked Dark-Glass X button (top-end below header) over photo or video — outside backdrop capture so it stays crisp over bright areas.
                if (mediaUri != null) {
                    AyxDarkGlassCircle(
                        onClick = {
                            runCatching { exoPlayer?.stop() }
                            videoPlaying = false
                            mediaUri = null
                            editedBytes = null
                            videoDuration = 0L; vTrimStart = 0L; vTrimEnd = 0L; videoPos = 0L; videoTrimOpen = false
                        },
                        size = 38.dp,
                        modifier = Modifier.align(Alignment.TopEnd).padding(top = headerClearPad + 12.dp, end = 14.dp),
                    ) {
                        Icon(Icons.Filled.Close, Lang.t("Remove media"), tint = Color.White, modifier = Modifier.size(19.dp))
                    }
                }
                // Keep top header zone pure solid black so status media never bleeds behind "New Story"
                Box(Modifier.align(Alignment.TopCenter).fillMaxWidth().height(headerClearPad).background(Color.Black))
                // ---- Top bar: matches WhatsAyX's original floating glass header or clean solid rounded header bar ----
                if (floatingHdr) {
                    Row(
                        Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth()
                            .onGloballyPositioned { headerRect = it.boundsInWindow() }
                            .statusBarsPadding()
                            .displayCutoutPadding()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AyxDarkGlassCircle(onClick = onCancel) {
                            AyxIcon(Icons.AutoMirrored.Filled.ArrowBack, "close", tint = Color.White)
                        }
                        Spacer(Modifier.width(8.dp))
                        AyxDarkGlassPill(
                            modifier = Modifier.weight(1f).clickable { pickAudience = true },
                        ) {
                            Column(
                                Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Text(Lang.t("New Story"), color = Color.White, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1)
                                Text(Lang.f("%s ▾", audLabel), color = IOS_BLUE, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        Spacer(Modifier.width(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            if (mediaType == "image" && mediaUri != null) {
                                AyxDarkGlassCircle(onClick = { cropOpen = true }) { AyxIcon(Icons.Filled.Crop, "crop", tint = Color.White) }
                            }
                            if (mediaType == "video" && mediaUri != null) {
                                AyxDarkGlassCircle(onClick = { videoTrimOpen = !videoTrimOpen }) { AyxIcon(Icons.Filled.ContentCut, "trim", tint = if (videoTrimOpen) AYX_GREEN else Color.White) }
                            }
                            AyxDarkGlassCircle(onClick = { musicOpen = true }) { AyxIcon(Icons.Filled.MusicNote, "add music", tint = if (song != null) AYX_GREEN else Color.White) }
                            if (mediaType == "video" && mediaUri != null) {
                                AyxDarkGlassCircle(onClick = {
                                    videoMuted = !videoMuted
                                    val v = if (videoMuted) 0f else 1f
                                    runCatching { exoPlayer?.volume = v }
                                }) { AyxIcon(if (videoMuted) Icons.Filled.VolumeOff else Icons.Filled.VolumeUp, "sound", tint = if (videoMuted) AYX_GREEN else Color.White) }
                            }
                        }
                    }
                } else {
                    val headerShape = RoundedCornerShape(bottomStart = 24.dp, bottomEnd = 24.dp)
                    Box(Modifier.align(Alignment.TopCenter).fillMaxWidth()
                        .onGloballyPositioned { headerRect = it.boundsInWindow() }
                        .then(
                            if (AyxNaviSettings.liquidGlass.value) Modifier.ayxDarkGlass(headerShape, allowLiquidGlass = true)
                            else Modifier.clip(headerShape).background(Color(0xFF0E1115).copy(alpha = 0.94f))
                        )) {
                        Box(Modifier.fillMaxWidth().height(1.dp).align(Alignment.BottomCenter)
                            .background(Color.White.copy(alpha = 0.12f)))
                        Row(Modifier.fillMaxWidth().statusBarsPadding().displayCutoutPadding().padding(horizontal = 4.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = onCancel) { AyxIcon(Icons.AutoMirrored.Filled.ArrowBack, "close", tint = Color.White) }
                            Text(Lang.t("New Story"), color = Color.White, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f).padding(start = 4.dp))
                            if (mediaType == "image" && mediaUri != null) {
                                IconButton(onClick = { cropOpen = true }) { AyxIcon(Icons.Filled.Crop, "crop", tint = Color.White) }
                            }
                            if (mediaType == "video" && mediaUri != null) {
                                IconButton(onClick = { videoTrimOpen = !videoTrimOpen }) { AyxIcon(Icons.Filled.ContentCut, "trim", tint = if (videoTrimOpen) AYX_GREEN else Color.White) }
                            }
                            IconButton(onClick = { musicOpen = true }) { AyxIcon(Icons.Filled.MusicNote, "add music", tint = if (song != null) AYX_GREEN else Color.White) }
                            if (mediaType == "video" && mediaUri != null) {
                                IconButton(onClick = {
                                    videoMuted = !videoMuted
                                    val v = if (videoMuted) 0f else 1f
                                    runCatching { exoPlayer?.volume = v }
                                }) { AyxIcon(if (videoMuted) Icons.Filled.VolumeOff else Icons.Filled.VolumeUp, "sound", tint = if (videoMuted) AYX_GREEN else Color.White) }
                            }
                            TextButton(onClick = { pickAudience = true }) { Text(audLabel, color = IOS_BLUE) }
                        }
                    }
                }
                // ---- Bottom controls: rounded SHEET over the media (v191b) ----
                // Sheet look: large rounded top corners + a translucent
                // dark scrim — but NO photo bitmap behind the panel any
                // more (user: blurred photo bled into the navigation
                // area). The caption FIELD keeps its own frost below,
                // untouched. Same treatment with the IME open or closed.
                val sheetShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
                Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                    .onGloballyPositioned { panelRect = it.boundsInWindow() }
                    .clip(sheetShape)) {
                    // Frosted backdrop layers (hidden for the one frame a
                    // capture runs, so the snapshot sees the video itself,
                    // not the sheet's own rendering).
                    Box(Modifier.matchParentSize().alpha(if (capturingSheet) 0f else 1f)) {
                        val liquidBottom = AyxNaviSettings.liquidGlass.value
                        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(
                            if (liquidBottom) listOf(Color.Black.copy(alpha = 0.14f), Color.Black.copy(alpha = 0.34f))
                            else listOf(Color.Black.copy(alpha = 0.40f), Color.Black.copy(alpha = 0.58f)))))
                        // Glass lip: a faint light line on the sheet's top edge.
                        Box(Modifier.fillMaxWidth().height(1.dp).align(Alignment.TopCenter)
                            .background(Color.White.copy(alpha = 0.12f)))
                    }
                    // L: real IME inset (+ small gap) — only this column rises, the media stays fixed.
                    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                        .navigationBarsPadding().imePadding().padding(bottom = 10.dp)) {
                        Spacer(Modifier.height(10.dp))
                        // ---- Video trimmer panel (V3): toggled from the ✂ Trim button in the video header.
                        // Draggable left/right edges set the range; the selection itself IS the length (no Length slider).
                        // FULL-WIDTH by structure: the strip is a direct child of this
                        // UNPADDED column, so it spans exactly the preview's width,
                        // edge to edge. (It used to sit inside the 12dp-padded column
                        // behind a layout{} "bleed" hack — the -12dp placement
                        // applied but the strip's measured width stayed the padded
                        // width, so on device the strip stopped short of the right
                        // edge and the frames/selection sat squeezed to the left
                        // of the full-bleed preview. The padded rows now live in
                        // the inner column below; the trimmer needs no hack.)
                        if (mediaType == "video" && mediaUri != null && videoDuration > 0L && videoTrimOpen) {
                            // key(mediaUri): a different video always gets a FRESH
                            // trimmer (frames + gesture state) — nothing stale survives.
                            key(mediaUri) {
                                VideoFilmstripTrimmer(ctx, mediaUri!!, videoDuration, vTrimStart, vTrimEnd, videoPos,
                                    onChange = { ns, ne -> vTrimStart = ns; vTrimEnd = ne },
                                    onSeek = { ms -> videoPos = ms; runCatching { exoPlayer?.seekTo(ms) } },
                                    onScrubChange = { trimScrubbing = it })
                            }
                            val vSelSec = ((vTrimEnd - vTrimStart).coerceAtLeast(0L) / 1000L)
                            Text(fmtMs(vTrimStart) + "  →  " + fmtMs(vTrimEnd) + "   •   (" + vSelSec + Lang.t("s)"), color = Color.White, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = 12.dp).padding(top = 4.dp))
                            Text(Lang.t("drag the edges to trim, or drag the selection to move it"), color = Color.White.copy(alpha = 0.55f), style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 12.dp))
                            Spacer(Modifier.height(6.dp))
                        }
                        Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
                            // ---- SONG row gestures: SINGLE tap toggles the AI Lyrics
                            // Translate button below (as before); DOUBLE-TAP the song
                            // opens the song trimmer on the current (video-synced)
                            // window — AudioTrimmer below reads trimStart/trimEnd via
                            // its initialStart/initialEnd. The row's IconButtons
                            // consume their own presses, which cancels these tap
                            // detectors for button taps, so play/replace/remove are
                            // untouched. (Was a plain clickable: single-tap only.)
                            Row(Modifier.fillMaxWidth().pointerInput(song) {
                                detectTapGestures(
                                    onTap = { if (song != null) showTranslateRow = !showTranslateRow },
                                    onDoubleTap = { val sg = song; if (sg != null) songToTrim = sg }
                                )
                            }, verticalAlignment = Alignment.CenterVertically) {
                                val sg = song
                                if (sg == null) {
                                    /* L: "Add music" is a header icon now */
                                } else {
                                    IconButton(onClick = {
                                        if (playing) {
                                            songPreviewGen++
                                            songPreviewPending = false
                                            runCatching { player.pause() }; playing = false
                                            if (mediaType == "video") {
                                                runCatching { exoPlayer?.pause() }
                                                videoPlaying = false
                                            }
                                        } else {
                                            startSongSynced(sg, trimStart, restartVideo = mediaType == "video")
                                        }
                                    }) { AyxIcon(if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow, "play", tint = Color.White) }
                                    Column(Modifier.weight(1f)) {
                                        Text("♪ " + sg.title, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(sg.artist, color = Color.White.copy(alpha = 0.6f), style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    if (songLyrics.isNotEmpty()) Text(Lang.t("© lyrics"), color = Color.White.copy(alpha = 0.7f), style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(end = 4.dp))
                                    IconButton(onClick = { musicOpen = true }) { AyxIcon(Icons.Filled.Refresh, "Replace song", tint = Color.White) }
                                    IconButton(onClick = {
                                        runCatching { player.reset() }; playing = false
                                        preparedSongUrl = null
                                        songPreviewGen++; songPreviewPending = false   // a pending prepare of the removed song must never start
                                        song = null; songLyrics = emptyList(); translatedLyrics = null; translatedActive = false
                                        trimStart = 0L; trimEnd = 15000L; previewPos = 0L; showTranslateRow = false
                                    }) { AyxIcon(Icons.Filled.Delete, "Remove song", tint = Color.White) }
                                }
                            }
                            // ---- AI Lyrics Translate: appears below the song row on song tap ----
                            if (showTranslateRow && song != null) {
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    TextButton(onClick = {
                                        if (songLyrics.isEmpty()) { AyxToast.show(ctx, Lang.t("Add a song first"), Toast.LENGTH_SHORT) }
                                        else translateOpen = true
                                    }) { Text(if (translatedActive) Lang.t("✓ AI Lyrics Translated") else Lang.t("🌐 AI Lyrics Translate"), color = Color.White) }
                                }
                                if (translatedActive) Text(Lang.t("Translated ✓ — translated lyrics will be posted"), color = Color.White.copy(alpha = 0.8f), style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(start = 8.dp))
                            }
                            // ---- Lyrics style + hide: the style button opens the same
                            // chooser as double-tapping the preview; Hide drops the
                            // lyrics from the preview AND from the posted status. ----
                            if (song != null && songLyrics.isNotEmpty()) {
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    TextButton(onClick = { lyricsStyleOpen = true }) { Text(Lang.t("🎨 Lyrics style: ") + LyricsStyleStore.label(animStyle), color = Color.White) }
                                    Spacer(Modifier.weight(1f))
                                    TextButton(onClick = { lyricsHidden = !lyricsHidden }) { Text(if (lyricsHidden) Lang.t("👁 Show lyrics") else Lang.t("🙈 Hide lyrics"), color = if (lyricsHidden) AYX_GREEN else Color.White) }
                                }
                            }
                            // (AI Edit now lives on the image header; AI Lyrics Translate toggles under the song row.)
                            // (Sound/mute is the header speaker icon now — the
                            // bottom "Sound — Video audio will be kept" row was
                            // removed on the user's word. videoMuted still
                            // reaches onUpload and the send-time mux as before.)
                            if (mediaUri == null) Text(Lang.t("Add a photo or video to post"), color = Color.White.copy(alpha = 0.6f), style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(start = 4.dp, top = 8.dp))
                            // Caption + send — ONE row: text field + green send button attached at its right end.
                            // Explicit Row (not trailingIcon) so the button can never detach or misalign when the
                            // keyboard opens; the overlay's imePadding() keeps the whole row just above the keyboard.
                            Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                val capShape = uiShapeFor(24)
                                Box(
                                    Modifier
                                        .weight(1f)
                                        .ayxDarkGlass(capShape, allowLiquidGlass = true)
                                        .then(if (AyxNaviSettings.liquidGlass.value) Modifier.background(ayxLiquidGlassSheen(), capShape) else Modifier),
                                ) {
                                    if (!AyxNaviSettings.liquidGlass.value) {
                                        Box(Modifier.matchParentSize().background(CaptionFieldTint()))
                                    }
                                    if (TextAnimSettings.enabled.value) {
                                        AnimatedOutlinedField(caption, { caption = it }, placeholderText = Lang.t("Add a caption…"), maxLines = 3, shape = uiShapeFor(24),
                                            textColor = Color.White, hintColor = Color.White.copy(alpha = 0.6f), accentColor = Color.White,
                                            borderColor = Color.Transparent, focusedBorderColor = Color.Transparent,
                                            modifier = Modifier.fillMaxWidth())
                                    } else {
                                        OutlinedTextField(caption, { caption = it }, placeholder = { Text(Lang.t("Add a caption…"), color = Color.White.copy(alpha = 0.6f)) }, maxLines = 3, shape = uiShapeFor(24),
                                            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Color.Transparent, unfocusedBorderColor = Color.Transparent,
                                                focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent,
                                                focusedTextColor = Color.White, unfocusedTextColor = Color.White, cursorColor = Color.White),
                                            modifier = Modifier.fillMaxWidth())
                                    }
                                }
                                Spacer(Modifier.width(8.dp))
                                // v339: status upload send button Liquid Glass ON par green glass, same 48dp size.
                                Box(Modifier.size(48.dp)) {
                                FilledIconButton(enabled = mediaUri != null,
                                    onClick = {
                                        val effTrimEnd = if (vTrimStart == 0L && (videoDuration == 0L || vTrimEnd >= videoDuration - 400L)) 0L else vTrimEnd
                                        onUpload(caption.trim(), audience, selected.toList(), song, trimStart, trimEnd, if (lyricsHidden) emptyList() else displayLyrics, lyricY, lyricScale, animStyle, romanize, editedBytes, vTrimStart, effTrimEnd, videoMuted, mediaUri, mediaType, lyricsHidden, 0L)
                                    },
                                    modifier = Modifier.size(48.dp).ayxLiquidGlassButton(CircleShape, AYX_GREEN),
                                    colors = IconButtonDefaults.filledIconButtonColors(
                                        containerColor = if (AyxNaviSettings.liquidGlass.value) Color.Transparent else AYX_GREEN,
                                        disabledContainerColor = if (AyxNaviSettings.liquidGlass.value) Color.Transparent else AYX_GREEN.copy(alpha = 0.4f),
                                    )) { AyxIcon(Icons.AutoMirrored.Filled.Send, "upload", tint = Color.White) }
                                // Schedule status: LONG-PRESS = pick date/time;
                                // tap posts now exactly as before.
                                Box(Modifier.matchParentSize().combinedClickable(
                                    interactionSource = remember { MutableInteractionSource() }, indication = null,
                                    onClick = {
                                        if (mediaUri != null) {
                                            val effTrimEnd = if (vTrimStart == 0L && (videoDuration == 0L || vTrimEnd >= videoDuration - 400L)) 0L else vTrimEnd
                                            onUpload(caption.trim(), audience, selected.toList(), song, trimStart, trimEnd, if (lyricsHidden) emptyList() else displayLyrics, lyricY, lyricScale, animStyle, romanize, editedBytes, vTrimStart, effTrimEnd, videoMuted, mediaUri, mediaType, lyricsHidden, 0L)
                                        }
                                    },
                                    onLongClick = {
                                        if (mediaUri == null) {
                                            AyxToast.show(ctx, Lang.t("Add a photo or video first"), Toast.LENGTH_SHORT)
                                        } else {
                                            pickScheduleDateTime(ctx) { at ->
                                                val effTrimEnd = if (vTrimStart == 0L && (videoDuration == 0L || vTrimEnd >= videoDuration - 400L)) 0L else vTrimEnd
                                                onUpload(caption.trim(), audience, selected.toList(), song, trimStart, trimEnd, if (lyricsHidden) emptyList() else displayLyrics, lyricY, lyricScale, animStyle, romanize, editedBytes, vTrimStart, effTrimEnd, videoMuted, mediaUri, mediaType, lyricsHidden, at)
                                            }
                                        }
                                    },
                                ))
                                }
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                    }
                }
            }
            }
        }
    }
    if (pickAudience) AudienceSheet(contacts, dpCache, audience, selected) { a, sset -> audience = a; selected = sset; pickAudience = false }
    if (lyricsStyleOpen) {
        val sampleLyricLine = remember(songLyrics, previewPos) {
            songLyrics.lastOrNull { it.first <= previewPos + 200L }?.second
                ?: songLyrics.firstOrNull()?.second
                ?: "Dil Ban Giaa Saolaa"
        }
        LyricsStyleChooserDialog(
            sampleLine = sampleLyricLine,
            onDismiss = { lyricsStyleOpen = false },
        )
    }
    if (musicOpen) MusicSearchSheet(initialQuery = songQuery, autoFocus = false, onQueryChange = { songQuery = it }, onSelect = { songToTrim = it; musicOpen = false }, onClose = { musicOpen = false })
    // v280: in-app media picker sheet (same as the FAB entry). The old
    // GetContent callbacks' anti-leak reset runs here on every pick.
    if (pickerOpen) AyxStatusPickerSheet(
        onPick = { u, t ->
            pickerOpen = false
            mediaUri = u; mediaType = t; editedBytes = null
            videoDuration = 0L; vTrimStart = 0L; vTrimEnd = 0L; videoPos = 0L; videoTrimOpen = false; videoPlaying = false
        },
        onDismiss = { pickerOpen = false },
    )
    if (aiEditOpen && mediaUri != null) AiImageEditSheet(ctx, mediaUri!!, onDone = { editedBytes = it; aiEditOpen = false }, onCancel = { aiEditOpen = false }, onOpenSettings = { aiEditOpen = false; showAiSettingsDlg = true })
    // V5: AI Edit temporarily paused — show the exact paused message.
    if (showAiPausedMsg) AlertDialog(tonalElevation = 0.dp, 
        onDismissRequest = { showAiPausedMsg = false },
        containerColor = dialogBg().copy(alpha = ayxDialogAlpha()),
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        textContentColor = MaterialTheme.colorScheme.onSurface,
        title = { Text(Lang.t("✨ Edit image with AI")) },
        text = { Text(Lang.t("Due to Technical error developer finding tools to use this mode.")) },
        confirmButton = { TextButton(onClick = { showAiPausedMsg = false }) { Text(Lang.t("OK")) } }
    )
    // V4: photo crop dialog.
    if (cropOpen && mediaUri != null) PhotoCropDialog(ctx, mediaUri!!,
        onApply = { cropped -> editedBytes = cropped; cropOpen = false },
        onCancel = { cropOpen = false })
    if (showAiSettingsDlg) AiSettingsDialog(ctx, onClose = { showAiSettingsDlg = false })
    if (showGroqDlg) LyricsApiDialog(onClose = { showGroqDlg = false })
    if (translateOpen) AiLyricsTranslateSheet(
        songTitle = song?.title ?: "",
        lyrics = songLyrics,
        songArtist = song?.artist ?: "",
        songImage = song?.image,
        backdropUri = mediaUri,
        backdropType = mediaType,
        backdropBytes = editedBytes,
        onApply = { translatedLyrics = it; translatedActive = true; translateOpen = false; song?.url?.let { u -> translatedCache[u] = it } },
        onCancel = { translateOpen = false },
        onOpenApiSettings = { translateOpen = false; showGroqDlg = true },
    )
    songToTrim?.let { sng ->
        AudioTrimmer(
            song = sng,
            initialStart = trimStart,
            initialEnd = trimEnd,
            backdropUri = mediaUri,
            backdropType = mediaType,
            backdropBytes = editedBytes,
            onDone = { st, en, ly ->
                // Keep the translation when trimming: same song = cached
                // translated lyrics come straight back, no re-translate.
                val cached = translatedCache[sng.url]
                song = sng; trimStart = st; trimEnd = en; songLyrics = ly
                translatedLyrics = cached; translatedActive = cached != null
                showTranslateRow = false; songToTrim = null
                previewPos = st
                pendingSongAutoStart = true
            },
            onCancel = { songToTrim = null; musicOpen = true },
        )
    }
}
