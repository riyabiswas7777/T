package ayx.whatsapp

import androidx.compose.foundation.gestures.detectTapGestures
import android.net.Uri
import android.provider.Settings
import java.io.File
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.runtime.key
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.Animatable
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.ui.unit.IntSize
import androidx.media3.exoplayer.ExoPlayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Animation
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.Job
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale



/**
 * Pinch-zoom state for the full-screen media viewers (v144: chat image
 * viewer, profile photo viewer, status viewer). One instance per viewed
 * item — created via remember(...) keyed on the item, so switching
 * photos/statuses always starts unzoomed.
 *
 * [touchedAt] is the last transform-gesture activity (pinch or pan): the
 * status viewer's tap zones consult it (plus [zoomed]) so the tap that
 * ends a pinch never also navigates to the next/previous status.
 */
internal class ViewerZoom {
    var scale by mutableStateOf(1f)
    var offset by mutableStateOf(Offset.Zero)
    var touchedAt by mutableStateOf(0L)
    var animJob: kotlinx.coroutines.Job? = null
    val zoomed: Boolean get() = scale > 1.01f
    fun cancelAnim() { animJob?.cancel(); animJob = null }
    fun reset() { cancelAnim(); scale = 1f; offset = Offset.Zero }
    fun animateTo(scope: CoroutineScope, targetScale: Float, targetOffset: Offset) {
        animJob?.cancel()
        val s0 = scale
        val ox0 = offset.x
        val oy0 = offset.y
        animJob = scope.launch {
            val p = Animatable(0f)
            p.animateTo(1f, tween(280, easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f))) {
                val t = value
                scale = s0 + (targetScale - s0) * t
                offset = Offset(
                    ox0 + (targetOffset.x - ox0) * t,
                    oy0 + (targetOffset.y - oy0) * t,
                )
            }
        }
    }
    /** Status tap zones: swallow the tap while zoomed, or when it is the
     *  release of a pinch/pan that just happened. */
    fun blocksNav(): Boolean = zoomed || System.currentTimeMillis() - touchedAt < 400L
}


/**
 * Pinch-to-zoom + pan (plus smooth double-tap zoom toggle) for one
 * media element, rendered through a graphicsLayer.
 */
@Composable
internal fun Modifier.viewerGestures(zoom: ViewerZoom, doubleTap: Boolean): Modifier {
    val scope = rememberCoroutineScope()
    var m = this.pointerInput(zoom) {
        detectTransformGestures { centroid, pan, gestureZoom, _ ->
            zoom.cancelAnim()
            val old = zoom.scale
            val new = (old * gestureZoom).coerceIn(1f, 5f)
            zoom.touchedAt = System.currentTimeMillis()
            if (new <= 1f) {
                zoom.scale = 1f
                zoom.offset = Offset.Zero
            } else {
                // screen(p) = centre + offset + scale*(p - centre); keep
                // the content point under the pinch centroid fixed.
                val cx = size.width / 2f
                val cy = size.height / 2f
                val ratio = new / old
                val maxX = size.width * (new - 1f) / 2f
                val maxY = size.height * (new - 1f) / 2f
                zoom.scale = new
                zoom.offset = Offset(
                    ((centroid.x - cx) * (1f - ratio) + zoom.offset.x * ratio + pan.x).coerceIn(-maxX, maxX),
                    ((centroid.y - cy) * (1f - ratio) + zoom.offset.y * ratio + pan.y).coerceIn(-maxY, maxY),
                )
            }
        }
    }
    if (doubleTap) {
        m = m.pointerInput(zoom) {
            detectTapGestures(onDoubleTap = { tap ->
                zoom.touchedAt = System.currentTimeMillis()
                if (zoom.zoomed) {
                    zoom.animateTo(scope, 1f, Offset.Zero)
                } else {
                    val targetScale = 2.5f
                    val maxX = size.width * (targetScale - 1f) / 2f
                    val maxY = size.height * (targetScale - 1f) / 2f
                    val targetOffset = Offset(
                        ((size.width / 2f - tap.x) * targetScale).coerceIn(-maxX, maxX),
                        ((size.height / 2f - tap.y) * targetScale).coerceIn(-maxY, maxY),
                    )
                    zoom.animateTo(scope, targetScale, targetOffset)
                }
            })
        }
    }
    return m.graphicsLayer {
        scaleX = zoom.scale
        scaleY = zoom.scale
        translationX = zoom.offset.x
        translationY = zoom.offset.y
    }
}


/**
 * v202: pinch-zoom + pan for ONE page of the swipeable media viewer.
 */
@Composable
internal fun Modifier.pagedViewerGestures(zoom: ViewerZoom): Modifier {
    val scope = rememberCoroutineScope()
    var m = this.pointerInput(zoom) {
        detectTapGestures(onDoubleTap = { tap ->
            zoom.touchedAt = System.currentTimeMillis()
            if (zoom.zoomed) {
                zoom.animateTo(scope, 1f, Offset.Zero)
            } else {
                val targetScale = 2.5f
                val maxX = size.width * (targetScale - 1f) / 2f
                val maxY = size.height * (targetScale - 1f) / 2f
                val targetOffset = Offset(
                    ((size.width / 2f - tap.x) * targetScale).coerceIn(-maxX, maxX),
                    ((size.height / 2f - tap.y) * targetScale).coerceIn(-maxY, maxY),
                )
                zoom.animateTo(scope, targetScale, targetOffset)
            }
        })
    }
    m = m.pointerInput(zoom) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false)
            zoom.cancelAnim()
            var pastTouchSlop = false
            var slopPan = Offset.Zero
            var slopZoom = 1f
            val touchSlop = viewConfiguration.touchSlop
            do {
                val event = awaitPointerEvent()
                if (event.changes.any { it.isConsumed }) break
                val pressed = event.changes.filter { it.pressed }
                if (pressed.size >= 2) {
                    val zoomChange = event.calculateZoom()
                    val panChange = event.calculatePan()
                    if (!pastTouchSlop) {
                        slopZoom *= zoomChange
                        slopPan += panChange
                        if (slopPan.getDistance() > touchSlop || kotlin.math.abs(slopZoom - 1f) > 0.02f) pastTouchSlop = true
                    }
                    if (pastTouchSlop) {
                        event.changes.forEach { it.consume() }
                        zoom.touchedAt = System.currentTimeMillis()
                        applyPagedZoom(zoom, event.calculateCentroid(useCurrent = false), panChange, zoomChange, size)
                    }
                } else if (pressed.size == 1) {
                    val c = pressed[0]
                    val drag = c.position - c.previousPosition
                    if (!pastTouchSlop) {
                        slopPan += drag
                        if (slopPan.getDistance() > touchSlop) pastTouchSlop = true
                    }
                    if (pastTouchSlop && zoom.zoomed) {
                        c.consume()
                        zoom.touchedAt = System.currentTimeMillis()
                        val sc = zoom.scale
                        val maxX = size.width * (sc - 1f) / 2f
                        val maxY = size.height * (sc - 1f) / 2f
                        zoom.offset = Offset(
                            (zoom.offset.x + drag.x).coerceIn(-maxX, maxX),
                            (zoom.offset.y + drag.y).coerceIn(-maxY, maxY),
                        )
                    }
                    // NOT zoomed: the drag is deliberately left unconsumed so
                    // the pager's scrollable wins it and swipes pages.
                }
            } while (event.changes.any { it.pressed })
        }
    }
    return m.graphicsLayer {
        scaleX = zoom.scale
        scaleY = zoom.scale
        translationX = zoom.offset.x
        translationY = zoom.offset.y
    }
}


/** Pinch math shared with [viewerGestures]: zoom anchored on the pinch centroid, pan clamped. */
private fun applyPagedZoom(zoom: ViewerZoom, centroid: Offset, pan: Offset, gestureZoom: Float, size: IntSize) {
    val old = zoom.scale
    val new = (old * gestureZoom).coerceIn(1f, 5f)
    if (new <= 1f) {
        zoom.scale = 1f
        zoom.offset = Offset.Zero
    } else {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val ratio = new / old
        val maxX = size.width * (new - 1f) / 2f
        val maxY = size.height * (new - 1f) / 2f
        zoom.scale = new
        zoom.offset = Offset(
            ((centroid.x - cx) * (1f - ratio) + zoom.offset.x * ratio + pan.x).coerceIn(-maxX, maxX),
            ((centroid.y - cy) * (1f - ratio) + zoom.offset.y * ratio + pan.y).coerceIn(-maxY, maxY),
        )
    }
}


/**
 * v202: the swipeable chat media viewer. One HorizontalPager over the chat's
 * photo+video messages (oldest first); the top bar (title/caption/download/
 * share/forward) always binds to the CURRENT page's message. No wrap-around:
 * the pager clamps at both ends. Back closes the whole viewer.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun MediaPagerViewer(
    mediaList: List<GatewayClient.Msg>,
    startIndex: Int,
    title: String,
    // Chat bubble preview bitmaps (already decoded on screen) — the
    // viewer shows these instantly instead of a black screen while
    // the full-res image loads.
    previewCache: MutableMap<String, ImageBitmap?> = mutableMapOf(),
    onClose: () -> Unit,
    onDownload: (GatewayClient.Msg) -> Unit,
    onShare: (GatewayClient.Msg) -> Unit,
    onForward: (GatewayClient.Msg) -> Unit,
) {
    val pager = rememberPagerState(
        initialPage = startIndex.coerceIn(0, (mediaList.size - 1).coerceAtLeast(0))
    ) { mediaList.size }
    val curMsg = mediaList.getOrNull(pager.currentPage)
    ViewerZoomBlur(onExitFinished = onClose) { requestClose, settled ->
    BackHandler { requestClose() }
    Box(Modifier.fullscreenOverlay()) {
        // Animation ke dauraan sirf current page compose hota hai —
        // padosi full-res pages ka composition/blur enter-exit ko
        // lag nahi karta. Settle hote hi swipe ke liye 1 page ready.
        HorizontalPager(state = pager, beyondViewportPageCount = if (settled) 1 else 0, modifier = Modifier.fillMaxSize()) { pg ->
            val msg = mediaList[pg]
            if (msg.mediaType == "video") {
                PagerVideoPage(msg = msg, isCurrent = pg == pager.currentPage, previewCache = previewCache)
            } else {
                PagerImagePage(msg = msg, previewCache = previewCache, loadFull = settled)
            }
        }
        ViewerTopBar(
            title = title,
            caption = curMsg?.text ?: "",
            onBack = requestClose,
            onDownload = { curMsg?.let(onDownload) },
            onShare = { curMsg?.let(onShare) },
            onForward = { curMsg?.let(onForward) },
            modifier = Modifier.align(Alignment.TopCenter),
        )
    }
    }
}


/**
 * One image page: NEVER a black screen first. Placeholder order —
 * process full-res cache -> chat bubble preview (already on screen
 * when tapped) -> embedded thumb — shows on the first frame;
 * full-res swaps in when loaded (disk cache first, gateway fetch
 * only on a real miss, then disk-cached for the next open).
 * The old page showed only the embedded thumb (history-sync
 * messages often have none) and refetched+redecoded the full image
 * on every open behind black + spinner.
 */
@Composable
private fun PagerImagePage(msg: GatewayClient.Msg, previewCache: MutableMap<String, ImageBitmap?>, loadFull: Boolean = true) {
    val key = msg.id ?: "${msg.chat}:${msg.ts}:${msg.mediaName}"
    val ctx = LocalContext.current
    val zoom = remember(key) { ViewerZoom() }
    val thumb = remember(key) { decodeThumb(msg.thumb) }
    val placeholder = msg.mediaName?.let { previewCache[it] } ?: thumb
    var full by remember(key) { mutableStateOf(AyxViewerBitmapCache.get(msg.mediaName)) }
    // Full-res fetch+decode enter animation settle hone ke baad hi —
    // pehle frame se compete karke open ko lag nahi karta. Placeholder
    // upar dikh raha hai, isliye black screen nahi aata.
    LaunchedEffect(key, loadFull) {
        if (!loadFull || full != null) return@LaunchedEffect
        val name = msg.mediaName ?: return@LaunchedEffect
        val bmp = withContext(Dispatchers.IO) {
            // Disk first: the bubble preview path already cached the
            // file here; decode full-res straight from it.
            val file = StatusMediaCache.fileFor(ctx, name)
            if (file.isFile && file.length() > 0L) {
                MediaTools.decodeDisplayBitmap(file, 2048)?.asImageBitmap()?.let { return@withContext it }
            }
            val bytes = GatewayClient.mediaBytes(name) ?: return@withContext null
            runCatching {
                val tmp = File(StatusMediaCache.dir(ctx), file.name + ".tmp")
                tmp.writeBytes(bytes)
                tmp.renameTo(file)
            }
            MediaTools.decodeDisplayBitmap(bytes, 2048)?.asImageBitmap()
        }
        if (bmp != null) {
            AyxViewerBitmapCache.put(name, bmp)
            full = bmp
        }
    }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val show = full ?: placeholder
        if (show != null) {
            Image(show, "image", Modifier.fillMaxSize().pagedViewerGestures(zoom), contentScale = ContentScale.Fit)
        } else if (msg.mediaName == null) {
            Text(Lang.t("turn on Save media to view full image"), color = Color.White.copy(alpha = 0.7f))
        } else {
            CircularProgressIndicator(color = Color.White)
        }
    }
}


/**
 * One video page: its own ExoPlayer, released when the page leaves the
 * composition. Playback follows the pager — the newly current page plays,
 * a page that stopped being current pauses. (ExoVideoPlayer only reads
 * autoPlay at load time, so the play/pause is driven here via onPlayer.)
 */
@Composable
private fun PagerVideoPage(msg: GatewayClient.Msg, isCurrent: Boolean, previewCache: MutableMap<String, ImageBitmap?> = mutableMapOf()) {
    val ctx = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val url = remember(msg.id, msg.mediaName) {
        msg.mediaName?.let { name -> StatusMediaCache.localUri(ctx, name) ?: GatewayClient.mediaUrl(name) }
    }
    val thumbCover = remember(msg.id, msg.mediaName, msg.thumb) {
        msg.mediaName?.let { previewCache[it] } ?: decodeThumb(msg.thumb)
    }
    var firstFrame by remember(msg.id, msg.mediaName) { mutableStateOf(false) }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        if (url != null) {
            var player by remember { mutableStateOf<ExoPlayer?>(null) }
            ExoVideoPlayer(
                uri = Uri.parse(url),
                headers = buildMap { GatewayAuth.token()?.let { put("X-Api-Token", it) } },
                modifier = Modifier.fillMaxWidth(),
                autoPlay = isCurrent,
                showController = true,
                onPlayer = { player = it },
                onFirstFrame = { firstFrame = true },
            )
            // Keep cached preview frame visible until ExoPlayer renders frame 0 (eliminates black open flash).
            if (!firstFrame && thumbCover != null) {
                Image(thumbCover, null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
            }
            LaunchedEffect(isCurrent, player) {
                val p = player ?: return@LaunchedEffect
                if (isCurrent) {
                    if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) runCatching { p.play() }
                } else {
                    runCatching { p.pause() }
                }
            }
        } else {
            Text(Lang.t("turn on Save media to play video"), color = Color.White.copy(alpha = 0.7f))
        }
    }
}


@Composable
/**
 * One status progress segment drawn as a SQUIGGLY (wavy) track, after
 * the music-player style the user picked: a faint sine wave for the
 * unwatched part, the same wave in bright white up to the progress
 * point. While the segment is in its loading state, a bright chunk of
 * wave sweeps across instead (the previous shimmer's timing).
 * v146 polish (user: the styles "didn't look good"): the playhead tick
 * at the progress point is GONE — the bright wave simply ends there —
 * and the wave phase runs on a continuous frame-rate clock instead of
 * being derived from [frac] (the frac-derived phase advanced in the
 * viewer's 40/80 ms steps and visibly juddered). The fill edge is
 * animated between progress updates for the same reason, the stroke
 * is one consistent width for track and fill, and the sine is sampled
 * twice as densely so the curve is smooth, not polygonal.
 */
private fun SquigglyProgress(frac: Float, loading: Boolean, modifier: Modifier = Modifier) {
    var sweep = -1f
    if (loading) {
        val s by rememberInfiniteTransition(label = "squigsweep").animateFloat(
            initialValue = -0.45f, targetValue = 1.1f,
            animationSpec = infiniteRepeatable(tween(1100, easing = LinearEasing), RepeatMode.Restart),
            label = "squigsweep"
        )
        sweep = s
    }
    val phase by rememberInfiniteTransition(label = "squigphase").animateFloat(
        initialValue = 0f, targetValue = 6.28318f,
        animationSpec = infiniteRepeatable(tween(2600, easing = LinearEasing), RepeatMode.Restart),
        label = "squigphase"
    )
    val animFrac by animateFloatAsState(frac.coerceIn(0f, 1f), animationSpec = tween(140, easing = LinearEasing), label = "squigfrac")
    val wave = remember { Path() }
    Canvas(modifier) {
        val w = size.width
        val midY = size.height / 2f
        val amp = size.height * 0.24f
        val waveLen = 13.dp.toPx().coerceAtLeast(1f)
        val trackW = 2.dp.toPx()
        fun buildWave(x0: Float, x1: Float) {
            wave.rewind()
            var x = x0
            wave.moveTo(x, midY + amp * kotlin.math.sin((x / waveLen) * 6.28318f + phase))
            while (x < x1) {
                x = minOf(x + waveLen / 12f, x1)
                wave.lineTo(x, midY + amp * kotlin.math.sin((x / waveLen) * 6.28318f + phase))
            }
        }
        // faint full track
        buildWave(0f, w)
        drawPath(wave, Color.White.copy(alpha = 0.35f), style = Stroke(width = trackW, cap = StrokeCap.Round))
        if (loading) {
            val x0 = (sweep * w).coerceIn(0f, w)
            val x1 = ((sweep + 0.45f) * w).coerceIn(0f, w)
            if (x1 > x0) {
                buildWave(x0, x1)
                drawPath(wave, Color.White, style = Stroke(width = trackW, cap = StrokeCap.Round))
            }
        } else if (animFrac > 0f) {
            val fx = (animFrac * w).coerceIn(0f, w)
            buildWave(0f, fx)
            drawPath(wave, Color.White, style = Stroke(width = trackW, cap = StrokeCap.Round))
        }
    }
}


@Composable
/**
 * "Wavy" status progress segment (Settings → Appearance → Status style):
 * the same contract as SquigglyProgress — faint full track, bright wave
 * up to the progress point, a sweeping bright chunk while loading — but
 * drawn as one long, gentle sine wave instead of the squiggly's tight
 * music-player wave. Same v146 polish: no playhead tick, continuous
 * clock-driven phase, animated fill edge, one consistent stroke width,
 * denser sine sampling.
 */
internal fun WavyProgress(frac: Float, loading: Boolean, modifier: Modifier = Modifier) {
    var sweep = -1f
    if (loading) {
        val s by rememberInfiniteTransition(label = "wavysweep").animateFloat(
            initialValue = -0.45f, targetValue = 1.1f,
            animationSpec = infiniteRepeatable(tween(1100, easing = LinearEasing), RepeatMode.Restart),
            label = "wavysweep"
        )
        sweep = s
    }
    val phase by rememberInfiniteTransition(label = "wavyphase").animateFloat(
        initialValue = 0f, targetValue = 6.28318f,
        animationSpec = infiniteRepeatable(tween(3400, easing = LinearEasing), RepeatMode.Restart),
        label = "wavyphase"
    )
    val animFrac by animateFloatAsState(frac.coerceIn(0f, 1f), animationSpec = tween(140, easing = LinearEasing), label = "wavyfrac")
    val wave = remember { Path() }
    Canvas(modifier) {
        val w = size.width
        val midY = size.height / 2f
        val amp = size.height * 0.30f
        val waveLen = 34.dp.toPx().coerceAtLeast(1f)
        val trackW = 2.dp.toPx()
        fun buildWave(x0: Float, x1: Float) {
            wave.rewind()
            var x = x0
            wave.moveTo(x, midY + amp * kotlin.math.sin((x / waveLen) * 6.28318f + phase))
            while (x < x1) {
                x = minOf(x + waveLen / 24f, x1)
                wave.lineTo(x, midY + amp * kotlin.math.sin((x / waveLen) * 6.28318f + phase))
            }
        }
        // faint full track
        buildWave(0f, w)
        drawPath(wave, Color.White.copy(alpha = 0.35f), style = Stroke(width = trackW, cap = StrokeCap.Round))
        if (loading) {
            val x0 = (sweep * w).coerceIn(0f, w)
            val x1 = ((sweep + 0.45f) * w).coerceIn(0f, w)
            if (x1 > x0) {
                buildWave(x0, x1)
                drawPath(wave, Color.White, style = Stroke(width = trackW, cap = StrokeCap.Round))
            }
        } else if (animFrac > 0f) {
            val fx = (animFrac * w).coerceIn(0f, w)
            buildWave(0f, fx)
            drawPath(wave, Color.White, style = Stroke(width = trackW, cap = StrokeCap.Round))
        }
    }
}


@Composable
/**
 * "Default" status progress segment: the classic straight segmented
 * bar — a faint rounded track with a bright fill up to the progress
 * point. While loading, a bright chunk sweeps across (same timing as
 * the wave styles) instead of a fill.
 */
private fun DefaultProgress(frac: Float, loading: Boolean, modifier: Modifier = Modifier) {
    var sweep = -1f
    if (loading) {
        val s by rememberInfiniteTransition(label = "defsweep").animateFloat(
            initialValue = -0.45f, targetValue = 1.1f,
            animationSpec = infiniteRepeatable(tween(1100, easing = LinearEasing), RepeatMode.Restart),
            label = "defsweep"
        )
        sweep = s
    }
    Canvas(modifier) {
        val w = size.width
        val barH = 3.dp.toPx()
        val y = (size.height - barH) / 2f
        val corner = CornerRadius(barH / 2f, barH / 2f)
        // faint full track
        drawRoundRect(Color.White.copy(alpha = 0.35f), topLeft = Offset(0f, y), size = Size(w, barH), cornerRadius = corner)
        if (loading) {
            val x0 = (sweep * w).coerceIn(0f, w)
            val x1 = ((sweep + 0.45f) * w).coerceIn(0f, w)
            if (x1 > x0) drawRoundRect(Color.White, topLeft = Offset(x0, y), size = Size(x1 - x0, barH), cornerRadius = corner)
        } else if (frac > 0f) {
            val fx = (frac * w).coerceIn(0f, w)
            drawRoundRect(Color.White, topLeft = Offset(0f, y), size = Size(fx, barH), cornerRadius = corner)
        }
    }
}


private val STATUS_URL_RE = Regex(
    """https?://[^\s]+|www\.[^\s]+|(?<![@/\w.])(?:[a-z0-9-]+\.)+(?:in|com|org|net|edu|gov|io|app|dev|co|me|xyz|info|biz|tv|cc|gg|ly|be|gl|to|sh|ai|cloud|tech|site|online|store|live|link|pro|top|us|uk)(?::\d{2,5})?(?:/[^\s]*)?""",
    RegexOption.IGNORE_CASE,
)


/** Status text with URLs annotated (href stored in the "URL" annotation,
 * trailing sentence punctuation excluded from the link itself). */
private fun buildStatusLinks(raw: String): AnnotatedString = buildAnnotatedString {
    var last = 0
    for (m in STATUS_URL_RE.findAll(raw)) {
        append(raw.substring(last, m.range.first))
        val full = m.value
        val href = full.trimEnd('.', ',', '!', '?', ')', ']', '"', '\'', ';')
        val tail = full.substring(href.length)
        if (href.isNotEmpty()) {
            pushStringAnnotation("URL", normalizeWebUrl(href))
            withStyle(SpanStyle(color = Color(0xFF6EC1FF), textDecoration = TextDecoration.Underline)) { append(href) }
            pop()
        }
        append(tail)
        last = m.range.last + 1
    }
    append(raw.substring(last))
}



/**
 * Status caption / text-status body with tappable links (v146). A tap
 * on a URL opens it in the browser / starts downloads; a tap anywhere else reports its
 * x-fraction via [onNavTap] so the caller can reproduce the viewer's
 * prev/next tap zones (the text itself sits above those zones, so it
 * must forward plain taps itself); a long press anywhere — including
 * starting on a link — reports via [onHoldChange] (hold-to-pause wins
 * over the link: the link only ever fires on a clean tap).
 */
@Composable
internal fun StatusLinkText(
    text: String,
    style: androidx.compose.ui.text.TextStyle,
    color: Color,
    fontWeight: FontWeight? = null,
    textAlign: TextAlign = TextAlign.Center,
    maxLines: Int = Int.MAX_VALUE,
    onNavTap: (Float) -> Unit,
    onHoldChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    onOverflowChange: (Boolean) -> Unit = {},
) {
    val ctx = LocalContext.current
    val annotated = remember(text) { buildStatusLinks(text) }
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    Text(
        text = annotated,
        color = color,
        style = style,
        fontWeight = fontWeight,
        textAlign = textAlign,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        onTextLayout = { layout = it; onOverflowChange(it.hasVisualOverflow) },
        modifier = modifier.pointerInput(annotated) {
            detectTapGestures(
                onTap = { pos ->
                    val l = layout
                    val url = if (l != null) {
                        val off = l.getOffsetForPosition(pos)
                        annotated.getStringAnnotations("URL", off, off).firstOrNull()?.item
                            ?: if (off > 0 && runCatching { l.getBoundingBox(off - 1).contains(pos) }.getOrDefault(false)) {
                                annotated.getStringAnnotations("URL", off - 1, off - 1).firstOrNull()?.item
                            } else null
                    } else null
                    if (url != null) openUrl(ctx, url)
                    else onNavTap(if (size.width > 0) pos.x / size.width.toFloat() else 1f)
                },
                onLongPress = { onHoldChange(true) },
                onPress = { tryAwaitRelease(); onHoldChange(false) },
            )
        },
    )
}


/**
 * Upload time of the CURRENT status item, for the viewer header (under
 * the name): "12:48 pm" for today; older items get a day prefix —
 * "Yesterday, 9:15 am" / "Mon, 9:15 am" / "21 Oct, 9:15 am" — the same
 * day labels StatusView.viewTime uses. Explicit Locale.US "h:mm a" so
 * the AM/PM marker ALWAYS renders, whatever the device locale is (a
 * getDefault() pattern can silently drop it).
 */
internal fun statusTimeLabel(ts: Long): String {
    if (ts <= 0L) return ""
    val time = SimpleDateFormat(Lang.t("h:mm a"), Locale.US).format(Date(ts)).lowercase(Locale.US)
    fun midnight(millis: Long): Long {
        val c = java.util.Calendar.getInstance()
        c.timeInMillis = millis
        c.set(java.util.Calendar.HOUR_OF_DAY, 0); c.set(java.util.Calendar.MINUTE, 0)
        c.set(java.util.Calendar.SECOND, 0); c.set(java.util.Calendar.MILLISECOND, 0)
        return c.timeInMillis
    }
    val dayDiff = ((midnight(System.currentTimeMillis()) - midnight(ts)) / 86_400_000L).toInt()
    return when {
        dayDiff <= 0 -> time
        dayDiff == 1 -> "Yesterday, $time"
        dayDiff < 7 -> SimpleDateFormat("EEE", Locale.US).format(Date(ts)) + ", " + time
        else -> SimpleDateFormat("d MMM", Locale.US).format(Date(ts)) + ", " + time
    }
}


// v276: official-WhatsApp-style music sticker — ♪ title — artist chip
// over the status media. Same chip in the editor preview (what viewers
// will see) and in the viewer. Tap in the viewer just names the song
// (v1 — no in-viewer audio player yet).
@Composable
internal fun MusicStickerChip(title: String, artist: String, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) {
    Row(
        modifier.clip(RoundedCornerShape(20.dp)).background(Color.Black.copy(alpha = 0.55f))
            .then(if (onClick != null) Modifier.clickable(
                interactionSource = remember { MutableInteractionSource() }, indication = null
            ) { onClick() } else Modifier)
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AyxIcon(Icons.Filled.MusicNote, "music", tint = Color.White, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(
            (title + if (artist.isNotBlank()) " — " + artist else "").trim(),
            color = Color.White, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis
        )
    }
}


internal data class RepostTarget(

    val senderJid: String,

    val senderName: String,

    val item: GatewayClient.StatusItem,

    val isAdmin: Boolean,
)


@Composable
internal fun SingleLineStatusProgress(
    total: Int,
    currentIndex: Int,
    currentFrac: Float,
    loading: Boolean,
    style: String = ThemeStore.statusProgressStyle.value,
    modifier: Modifier = Modifier,
) {
    val safeTotal = total.coerceAtLeast(1)
    val rawTarget = if (loading) {
        ((currentIndex + 0.5f) / safeTotal.toFloat()).coerceIn(0f, 1f)
    } else {
        ((currentIndex + currentFrac.coerceIn(0f, 1f)) / safeTotal.toFloat()).coerceIn(0f, 1f)
    }
    val animatedFrac by animateFloatAsState(
        targetValue = rawTarget,
        animationSpec = tween(durationMillis = 120, easing = LinearEasing),
        label = "singleStatusLine",
    )
    val isWave = style == "wavy" || style == "squiggly"
    val wavePhase = if (!isWave) 0f else {
        val inf = rememberInfiniteTransition(label = "singleStatusWavePhase")
        inf.animateFloat(
            initialValue = 0f,
            targetValue = 6.28318f,
            animationSpec = infiniteRepeatable(tween(if (style == "wavy") 3200 else 2500, easing = LinearEasing), RepeatMode.Restart),
            label = "singleStatusPhase",
        ).value
    }
    val sweepFrac = if (!loading) 0f else {
        val inf = rememberInfiniteTransition(label = "singleStatusLoad")
        inf.animateFloat(
            initialValue = -0.25f,
            targetValue = 1.25f,
            animationSpec = infiniteRepeatable(tween(1100, easing = FastOutSlowInEasing), RepeatMode.Restart),
            label = "singleStatusSweep",
        ).value
    }
    val wavePath = remember { Path() }
    androidx.compose.foundation.Canvas(modifier) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas
        if (isWave) {
            val midY = h * 0.5f
            val amp = (h * (if (style == "wavy") 0.30f else 0.25f)).coerceAtLeast(1.8.dp.toPx())
            val waveLen = (if (style == "wavy") 32.dp else 14.dp).toPx().coerceAtLeast(4f)
            val step = (waveLen / 20f).coerceAtLeast(1.5f)
            val strokeW = 2.4.dp.toPx()
            val haloW = 4.2.dp.toPx()
            fun fillWavePath(x0: Float, x1: Float) {
                wavePath.rewind()
                var x = x0
                wavePath.moveTo(x, midY + amp * kotlin.math.sin((x / waveLen) * 6.28318f + wavePhase))
                while (x < x1) {
                    x = minOf(x + step, x1)
                    wavePath.lineTo(x, midY + amp * kotlin.math.sin((x / waveLen) * 6.28318f + wavePhase))
                }
            }
            // ONE complete full-width shadow wave track (zero gaps)
            fillWavePath(0f, w)
            drawPath(
                wavePath,
                Color.Black.copy(alpha = 0.32f),
                style = Stroke(width = haloW, cap = StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round),
            )
            drawPath(
                wavePath,
                Color.White.copy(alpha = 0.34f),
                style = Stroke(width = strokeW, cap = StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round),
            )
            if (loading) {
                val x0 = (w * sweepFrac).coerceIn(0f, w)
                val x1 = (w * (sweepFrac + 0.32f)).coerceIn(0f, w)
                if (x1 > x0 + 1f) {
                    fillWavePath(x0, x1)
                    drawPath(wavePath, Color.White, style = Stroke(width = strokeW, cap = StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
                }
            } else {
                val fillW = (w * animatedFrac).coerceIn(0f, w)
                if (fillW > 1f) {
                    fillWavePath(0f, fillW)
                    drawPath(wavePath, Color.White, style = Stroke(width = strokeW, cap = StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
                }
            }
        } else {
            val barH = (3.4.dp.toPx()).coerceAtMost(h)
            val haloH = (5.dp.toPx()).coerceAtMost(h)
            val topY = (h - barH) * 0.5f
            val haloTopY = (h - haloH) * 0.5f
            val barRadius = androidx.compose.ui.geometry.CornerRadius(barH * 0.5f, barH * 0.5f)
            val haloRadius = androidx.compose.ui.geometry.CornerRadius(haloH * 0.5f, haloH * 0.5f)
            // Complete full-width dark outer shadow + translucent complete shadow line
            drawRoundRect(
                color = Color.Black.copy(alpha = 0.34f),
                topLeft = androidx.compose.ui.geometry.Offset(0f, haloTopY),
                size = androidx.compose.ui.geometry.Size(w, haloH),
                cornerRadius = haloRadius,
            )
            drawRoundRect(
                color = Color.White.copy(alpha = 0.32f),
                topLeft = androidx.compose.ui.geometry.Offset(0f, topY),
                size = androidx.compose.ui.geometry.Size(w, barH),
                cornerRadius = barRadius,
            )
            // Crisp bright white progress fill on top of the shadow line
            val fillW = (w * animatedFrac).coerceIn(0f, w)
            if (fillW > 0.5f) {
                drawRoundRect(
                    color = Color.White,
                    topLeft = androidx.compose.ui.geometry.Offset(0f, topY),
                    size = androidx.compose.ui.geometry.Size(fillW, barH),
                    cornerRadius = barRadius,
                )
            }
            if (loading) {
                val segW = w * 0.28f
                val start = (w * sweepFrac).coerceIn(0f, w)
                val end = (w * sweepFrac + segW).coerceIn(0f, w)
                if (end > start + 0.5f) {
                    drawRoundRect(
                        color = Color.White,
                        topLeft = androidx.compose.ui.geometry.Offset(start, topY),
                        size = androidx.compose.ui.geometry.Size(end - start, barH),
                        cornerRadius = barRadius,
                    )
                }
            }
        }
    }
}
