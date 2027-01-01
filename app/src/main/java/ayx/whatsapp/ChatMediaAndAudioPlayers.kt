package ayx.whatsapp

import ayx.whatsapp.ui.safeBlurEffect
import android.app.Activity
import android.content.Context
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.zIndex
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import android.media.MediaPlayer
import java.io.File
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.Animatable
import kotlinx.coroutines.flow.first
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Icon
import androidx.core.view.WindowCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext


@Composable
internal fun AudioPlayer(url: String, tint: Color, holdPause: Boolean = false, autoPlay: Boolean = false) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var playing by remember(url) { mutableStateOf(false) }
    var progress by remember(url) { mutableStateOf(0f) }
    var posMs by remember(url) { mutableStateOf(0) }
    var durMs by remember(url) { mutableStateOf(0) }
    var ready by remember(url) { mutableStateOf(false) }
    var loadFailed by remember(url) { mutableStateOf(false) }
    var wantPlay by remember(url) { mutableStateOf(autoPlay) }   // tapped before prepare finished → auto-start
    // Raju order: voice bhi auto download nahi. Gateway voice tabhi
    // aayegi jab user download/play tap kare (status viewer autoPlay
    // me user pehle hi status khol chuka hai, waha allowed).
    var fetchAllowed by remember(url) { mutableStateOf(autoPlay) }
    var downloaded by remember(url) {
        mutableStateOf(
            runCatching {
                val mn = if (url.startsWith("http") && url.contains("/media/"))
                    url.substringAfter("/media/").substringBefore("?").takeIf { it.isNotBlank() } else null
                when {
                    url.startsWith("file://") -> true
                    mn != null -> StatusMediaCache.fileFor(ctx, mn).let { it.isFile && it.length() > 0L }
                    else -> false
                }
            }.getOrDefault(false)
        )
    }
    var reloadNonce by remember(url) { mutableIntStateOf(0) }
    val player = remember(url) { MediaPlayer() }
    PauseOnBackground(player) { playing = false }
    val holdPauseNow by rememberUpdatedState(holdPause)
    var resumeAfterHold by remember(url) { mutableStateOf(false) }
    LaunchedEffect(holdPause) {
        if (holdPause) {
            if (playing) { resumeAfterHold = true; runCatching { player.pause() }; playing = false }
        } else if (resumeAfterHold) {
            resumeAfterHold = false
            if (ready) { runCatching { player.start() }; playing = true }
        }
    }
    LaunchedEffect(url, reloadNonce) {
        ready = false
        playing = false
        loadFailed = false
        progress = 0f
        posMs = 0
        runCatching { player.reset() }
        player.setAudioAttributes(
            android.media.AudioAttributes.Builder()
                .setContentType(android.media.AudioAttributes.CONTENT_TYPE_MUSIC)
                .setUsage(android.media.AudioAttributes.USAGE_MEDIA)
                .build()
        )
        player.setOnCompletionListener {
            playing = false
            progress = 0f
            posMs = 0
            runCatching { player.seekTo(0) }
        }
        player.setOnErrorListener { _, _, _ ->
            ready = false
            playing = false
            loadFailed = true
            true
        }

        val mediaName = if (url.startsWith("http") && url.contains("/media/")) {
            url.substringAfter("/media/").substringBefore("?").takeIf { it.isNotBlank() }
        } else null

        val localFile: File? = when {
            url.startsWith("file://") -> {
                val p = android.net.Uri.parse(url).path
                if (!p.isNullOrBlank()) File(p).takeIf { it.isFile && it.length() > 0L } else null
            }
            mediaName != null -> withContext(Dispatchers.IO) {
                val f = StatusMediaCache.fileFor(ctx, mediaName)
                if (f.isFile && f.length() > 0L) return@withContext f
                if (!fetchAllowed) return@withContext null
                for (attempt in 0 until 3) {
                    val bytes = runCatching { GatewayClient.mediaBytes(mediaName) }.getOrNull()
                    if (bytes != null && bytes.isNotEmpty()) {
                        val tmp = File(StatusMediaCache.dir(ctx), f.name + ".tmp")
                        runCatching {
                            tmp.writeBytes(bytes)
                            tmp.renameTo(f)
                        }
                        if (f.isFile && f.length() > 0L) return@withContext f
                    }
                    if (attempt < 2) delay(350L)
                }
                null
            }
            else -> null
        }

        if (localFile != null && localFile.isFile && localFile.length() > 0L) {
            val prepared = withContext(Dispatchers.IO) {
                runCatching {
                    java.io.FileInputStream(localFile).use { fis ->
                        player.setDataSource(fis.fd)
                    }
                    player.prepare()
                    true
                }.recoverCatching {
                    player.reset()
                    player.setDataSource(localFile.absolutePath)
                    player.prepare()
                    true
                }.getOrDefault(false)
            }
            if (prepared) {
                ready = true
                downloaded = true
                loadFailed = false
                durMs = runCatching { player.duration.coerceAtLeast(0) }.getOrDefault(0)
                if (wantPlay && holdPauseNow) {
                    resumeAfterHold = true
                } else if (wantPlay && lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                    runCatching { player.start(); playing = true }
                }
            } else {
                loadFailed = true
                wantPlay = false
            }
        } else if (mediaName != null) {
            // Local nahi + tap nahi hua = download pending state,
            // fail nahi. Tap par fetchAllowed + reload hoga.
            loadFailed = fetchAllowed
            wantPlay = false
        } else {
            // Non-gateway external stream URL fallback
            runCatching {
                val _ah = HashMap<String, String>()
                GatewayAuth.token()?.let { _ah["X-Api-Token"] = it }
                player.setDataSource(ctx, android.net.Uri.parse(url), _ah)
                player.setOnPreparedListener {
                    ready = true
                    loadFailed = false
                    runCatching { durMs = player.duration.coerceAtLeast(0) }
                    if (wantPlay && holdPauseNow) resumeAfterHold = true
                    else if (wantPlay && lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                        runCatching { player.start(); playing = true }
                    }
                }
                player.prepareAsync()
            }.onFailure {
                loadFailed = true
                wantPlay = false
            }
        }
    }
    DisposableEffect(url) {
        onDispose {
            // Defer blocking player teardown until after exit animation frame settles.
            runCatching { player.setVolume(0f, 0f); if (player.isPlaying) player.pause() }
            android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
                runCatching { player.stop() }
                runCatching { player.release() }
            }, 260L)
        }
    }
    LaunchedEffect(playing) {
        while (playing) {
            runCatching {
                if (player.duration > 0) {
                    durMs = player.duration
                    posMs = player.currentPosition.coerceIn(0, durMs)
                    progress = (posMs.toFloat() / durMs).coerceIn(0f, 1f)
                }
            }
            delay(60L)
        }
    }
    fun fmtDur(ms: Int): String {
        val s = (ms / 1000).coerceAtLeast(0)
        return "%d:%02d".format(s / 60, s % 60)
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.widthIn(min = 216.dp)) {
        val btnBg = if (playing) AYX_GREEN else tint.copy(alpha = 0.20f)
        val btnFg = if (playing) Color.White else tint
        Box(
            Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(btnBg)
                .clickable {
                    when {
                        !ready && !downloaded && !fetchAllowed -> {
                            // Tap = download (auto nahi). Download ke
                            // baad play alag tap se.
                            fetchAllowed = true
                            reloadNonce++
                        }
                        loadFailed -> {
                            wantPlay = true
                            fetchAllowed = true
                            reloadNonce++
                        }
                        playing -> {
                            runCatching { player.pause() }
                            playing = false
                            wantPlay = false
                        }
                        ready -> {
                            runCatching { player.start(); playing = true }
                            wantPlay = true
                        }
                        else -> {
                            wantPlay = true
                        }
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            when {
                !ready && fetchAllowed && !loadFailed -> {
                    CircularProgressIndicator(Modifier.size(20.dp), color = btnFg, strokeWidth = 2.dp)
                }
                !ready && !downloaded && !fetchAllowed -> {
                    Icon(Icons.Filled.Download, Lang.t("Tap to download"), tint = btnFg, modifier = Modifier.size(21.dp))
                }
                loadFailed -> {
                    Icon(Icons.Filled.Refresh, Lang.t("Retry"), tint = btnFg, modifier = Modifier.size(21.dp))
                }
                else -> {
                    Icon(
                        if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        if (playing) Lang.t("Pause") else Lang.t("Play"),
                        tint = btnFg,
                        modifier = Modifier.size(24.dp),
                    )
                }
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (ThemeStore.voiceNoteStyle.value == "wavy") {
                VoiceNoteWave(progress = progress, tint = if (playing) AYX_GREEN else tint, modifier = Modifier.fillMaxWidth().height(18.dp), playing = playing)
            } else {
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(99.dp)),
                    color = if (playing) AYX_GREEN else tint,
                    trackColor = tint.copy(alpha = 0.28f),
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                val statusText = when {
                    !ready && !downloaded && !fetchAllowed -> Lang.t("Tap to download")
                    !ready && fetchAllowed && !loadFailed -> Lang.t("Downloading…")
                    loadFailed -> Lang.t("Tap to retry")
                    durMs > 0 && (playing || posMs > 0) -> "${fmtDur(posMs)} / ${fmtDur(durMs)}"
                    durMs > 0 -> fmtDur(durMs)
                    else -> Lang.t("Voice note")
                }
                Text(
                    statusText,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (playing) AYX_GREEN else tint.copy(alpha = 0.78f),
                    fontWeight = if (playing) FontWeight.SemiBold else FontWeight.Normal,
                )
            }
        }
    }
}


/**
 * Photo/media viewer open-close effect (user order: image open and
 * back smooth, motion blur ke saath, lag nahi).
 *
 * Root causes of the old lag/ghost, fixed here:
 * 1. The whole viewer (black bg included) faded in from alpha 0.35,
 *    so the chat showed THROUGH it the whole transition — the double
 *    ghost image in the user's video. Now an opaque black backdrop
 *    fades in fast on its own layer and the content stays opaque.
 * 2. A full-screen BlurEffect (radius up to 16) re-rendered every
 *    frame over the pager with neighbouring full-res pages composed.
 *    Radius is capped at 10 and the pager composes only the current
 *    page until the enter animation settles.
 * 3. Full-res fetch+decode started on the animation's first frame
 *    and competed with it. Content receives [settled]; heavy loads
 *    wait for it, the thumb shows meanwhile.
 * Android 12+ RenderEffect blur; below that zoom only.
 */
@Composable
internal fun ViewerZoomBlur(
    onExitFinished: () -> Unit,
    content: @Composable (requestClose: () -> Unit, settled: Boolean) -> Unit,
) {
    val reduced = LookFeelStore.disableAnimations.value
    val progress = remember { Animatable(if (reduced) 1f else 0f) }
    val scope = rememberCoroutineScope()
    var closing by remember { mutableStateOf(false) }
    // Quantized pre-cached BlurEffects (zero per-frame shader allocation stall!).
    val blurLevels = remember {
        if (Build.VERSION.SDK_INT >= 31) listOf(
            safeBlurEffect(2f, 2f),
            safeBlurEffect(4f, 4f),
            safeBlurEffect(6f, 6f),
            safeBlurEffect(8f, 8f),
        ) else emptyList()
    }
    LaunchedEffect(Unit) {
        if (!reduced) {
            progress.animateTo(1f, spring(dampingRatio = 0.88f, stiffness = 440f))
        }
    }
    val requestClose: () -> Unit = {
        if (!closing) {
            closing = true
            if (reduced) onExitFinished()
            else scope.launch {
                progress.animateTo(0f, tween(180, easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)))
                onExitFinished()
            }
        }
    }
    val settled = progress.value >= 0.985f && !closing
    Box(Modifier.fillMaxSize().zIndex(100f)) {
        // Smooth dark backdrop fade (Claude style) — never flashes black underneath on close.
        Box(
            Modifier.fillMaxSize().graphicsLayer {
                alpha = (progress.value * 1.15f).coerceIn(0f, 1f)
            }.background(Color.Black),
        )
        Box(
            Modifier.fillMaxSize().graphicsLayer {
                val p = progress.value.coerceIn(0f, 1.05f)
                val q = (1f - p).coerceIn(0f, 1f)
                val sc = 0.88f + 0.12f * p
                scaleX = sc
                scaleY = sc
                alpha = p.coerceIn(0f, 1f)
                renderEffect = if (Build.VERSION.SDK_INT >= 31 && blurLevels.isNotEmpty() && q > 0.08f) {
                    val idx = ((q * 3.9f).toInt()).coerceIn(0, blurLevels.lastIndex)
                    blurLevels[idx]
                } else null
            },
        ) { content(requestClose, settled) }
    }
}


// K: full-screen viewers are drawn as an overlay INSIDE the (edge-to-edge) activity window instead of a Dialog.
// Some phones lay Dialog windows out inside the system-bar area (status/nav bar zones stayed see-through and the
// Home/Status bar peeked out underneath). The activity window itself already draws behind both bars, so an
// opaque black top-z Box covers everything. The tap blocker stops touches reaching the screen underneath.
internal fun Modifier.fullscreenOverlay(): Modifier =
    this.fillMaxSize().zIndex(100f).background(Color.Black).pointerInput(Unit) { detectTapGestures { } }


// light (white) status/nav bar icons while a black viewer is open; previous look restored on close
@Composable
internal fun ForceLightSystemBarIcons() {
    val view = LocalView.current
    DisposableEffect(view) {
        var c: Context? = view.context
        while (c is android.content.ContextWrapper && c !is Activity) c = c.baseContext
        val win = (c as? Activity)?.window
        val ctl = win?.let { WindowCompat.getInsetsController(it, view) }
        val prevStatus = ctl?.isAppearanceLightStatusBars ?: false
        val prevNav = ctl?.isAppearanceLightNavigationBars ?: false
        ctl?.isAppearanceLightStatusBars = false
        ctl?.isAppearanceLightNavigationBars = false
        onDispose {
            ctl?.isAppearanceLightStatusBars = prevStatus
            ctl?.isAppearanceLightNavigationBars = prevNav
        }
    }
}


@Composable
private fun ViewerRoundBtn(onClick: () -> Unit, content: @Composable () -> Unit) {
    Box(Modifier.size(40.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.14f)).clickable(onClick = onClick), contentAlignment = Alignment.Center) { content() }
}


// J: header of the full-screen photo/video viewer — one rounded frosted box that starts at the very top of the
// screen (behind the notification bar) and holds round back / download / share / 3-dot buttons + the chat name.
@Composable
internal fun ViewerTopBar(
    title: String,
    caption: String,
    onBack: () -> Unit,
    onDownload: () -> Unit,
    onShare: () -> Unit,
    onForward: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ctx = LocalContext.current
    var menu by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp)
    Box(
        modifier.fillMaxWidth()
            .clip(shape)
            .background(Color.Black.copy(alpha = 0.58f))
            .border(0.5.dp, Color.White.copy(alpha = 0.10f), shape)
            .statusBarsPadding()
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ViewerRoundBtn(onBack) { AyxIcon(Icons.AutoMirrored.Filled.ArrowBack, "back", tint = Color.White) }
            Spacer(Modifier.width(10.dp))
            Text(Lang.t(title), color = Color.White, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            ViewerRoundBtn(onDownload) { AyxIcon(Icons.Filled.Download, "download", tint = Color.White) }
            Spacer(Modifier.width(8.dp))
            ViewerRoundBtn(onShare) { AyxIcon(Icons.Filled.Share, "share", tint = Color.White) }
            Spacer(Modifier.width(8.dp))
            Box {
                ViewerRoundBtn({ menu = true }) { AyxIcon(Icons.Filled.MoreVert, "menu", tint = Color.White) }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }, shape = RoundedCornerShape(22.dp), containerColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.94f), tonalElevation = 0.dp, shadowElevation = 0.dp, border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f))) {
                    DropdownMenuItem(text = { Text(Lang.t("Forward")) }, onClick = { menu = false; onForward() })
                    if (caption.isNotBlank()) DropdownMenuItem(text = { Text(Lang.t("Copy caption")) }, onClick = {
                        menu = false
                        runCatching {
                            val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                            cm.setPrimaryClip(android.content.ClipData.newPlainText("caption", caption))
                            AyxToast.show(ctx, Lang.t("Copied"), Toast.LENGTH_SHORT)
                        }
                    })
                    DropdownMenuItem(text = { Text(Lang.t("Download")) }, onClick = { menu = false; onDownload() })
                    DropdownMenuItem(text = { Text(Lang.t("Share")) }, onClick = { menu = false; onShare() })
                }
            }
        }
    }
}


// delivery ticks for sent messages: clock -> single -> double -> blue double (read)
@Composable
internal fun MsgTicks(status: Int, base: Color) {
    val c = base.copy(alpha = 0.75f)
    // Single tick mode hides ticks from OTHER people only — my own
    // outgoing messages always show their real ticks to me.
    val s = status
    when {
        s <= 1 -> AyxIcon(Icons.Filled.Schedule, "sending", modifier = Modifier.size(12.dp), tint = base.copy(alpha = 0.55f))
        s == 2 -> AyxIcon(Icons.Filled.Done, "sent", modifier = Modifier.size(15.dp), tint = c)
        s == 3 -> AyxIcon(Icons.Filled.DoneAll, "delivered", modifier = Modifier.size(15.dp), tint = c)
        else -> AyxIcon(Icons.Filled.DoneAll, "read", modifier = Modifier.size(15.dp), tint = Color(0xFF34B7F1))
    }
}


// bubble color/text/shape for the selected chat bubble style (reads ChatStyle live)
internal fun bubbleSpec(fromMe: Boolean, dark: Boolean): Triple<Color, Color, Shape> {
    val recvGrey = if (dark) Color(0xFF2C2C2E) else Color(0xFFE9E9EB)
    val recvText = if (dark) Color.White else Color.Black
    val base = styleSpec(fromMe, dark, recvGrey, recvText)
    // custom color override (keeps the style's shape); 0 = follow the style default
    val custom = if (fromMe) ChatStyle.sentColor.value else ChatStyle.recvColor.value
    if (custom != 0) return Triple(Color(custom), ChatStyle.textOn(custom), base.third)
    return base
}


// v272: style is a parameter (default = current) so the Chat Settings
// preview cards can draw EVERY style's real shape/colors without
// touching the live chat rendering path (bubbleSpec unchanged).
internal fun styleSpec(fromMe: Boolean, dark: Boolean, recvGrey: Color, recvText: Color, style: String = ChatStyle.bubbleStyle.value): Triple<Color, Color, Shape> {
    fun pair(
        sentBg: Color,
        sentFg: Color = Color.White,
        recvBg: Color = recvGrey,
        recvFg: Color = recvText,
        outShape: Shape,
        inShape: Shape = outShape,
    ): Triple<Color, Color, Shape> =
        if (fromMe) Triple(sentBg, sentFg, outShape) else Triple(recvBg, recvFg, inShape)

    fun tail(r: Int, t: Int) = if (fromMe) RoundedCornerShape(r.dp, r.dp, t.dp, r.dp) else RoundedCornerShape(r.dp, r.dp, r.dp, t.dp)
    fun leaf(a: Int, b: Int) = if (fromMe) RoundedCornerShape(a.dp, b.dp, b.dp, a.dp) else RoundedCornerShape(b.dp, a.dp, a.dp, b.dp)
    fun topCut(r: Int, t: Int) = if (fromMe) RoundedCornerShape(r.dp, t.dp, r.dp, r.dp) else RoundedCornerShape(t.dp, r.dp, r.dp, r.dp)

    return when (style) {
        "whatsapp" ->
            if (fromMe) Triple(if (dark) Color(0xFF005C4B) else Color(0xFFD9FDD3), if (dark) Color.White else Color.Black, tail(8, 2))
            else Triple(if (dark) Color(0xFF202C33) else Color.White, recvText, tail(8, 2))
        "material" ->
            if (fromMe) Triple(ThemeStore.accentColor(), ChatStyle.textOn(ThemeStore.accentColor().hashCode()), uiShapeFor(14))
            else Triple(if (dark) Color(0xFF2A2A2E) else Color(0xFFE7E0EC), recvText, uiShapeFor(14))
        "rounded" -> pair(IOS_BLUE, Color.White, recvGrey, recvText, uiShapeFor(22))
        "compact" -> pair(IOS_BLUE, Color.White, recvGrey, recvText, uiShapeFor(9))
        "gb" -> pair(Color(0xFF128C7E), Color.White, if (dark) Color(0xFF1F2C34) else Color(0xFFEAEAEA), recvText, tail(14, 4))
        "iosround" -> pair(IOS_BLUE, Color.White, recvGrey, recvText, tail(24, 8))
        "iostail" -> pair(IOS_BLUE, Color.White, recvGrey, recvText, tail(18, 2))
        "telegram" -> pair(Color(0xFF2B5278), Color.White, if (dark) Color(0xFF182533) else Color(0xFFFFFFFF), recvText, tail(16, 4))
        "signal" -> pair(Color(0xFF2C6BED), Color.White, if (dark) Color(0xFF303134) else Color(0xFFEBECEF), recvText, RoundedCornerShape(18.dp))
        "discord" -> pair(Color(0xFF5865F2), Color.White, if (dark) Color(0xFF2B2D31) else Color(0xFFF2F3F5), recvText, RoundedCornerShape(10.dp))
        "imessage" -> pair(Color(0xFF007AFF), Color.White, if (dark) Color(0xFF262629) else Color(0xFFE5E5EA), recvText, tail(20, 4))
        "amoled" -> pair(Color(0xFF1A1B1E), Color.White, if (dark) Color(0xFF0F1012) else Color(0xFFEAECEF), recvText, RoundedCornerShape(20.dp))
        "aurora" -> pair(Color(0xFF0E7490), Color.White, if (dark) Color(0xFF142129) else Color(0xFFE0F2FE), recvText, leaf(22, 6))
        "sunset" -> pair(Color(0xFFEA580C), Color.White, if (dark) Color(0xFF2B1D19) else Color(0xFFFFEDD5), recvText, tail(20, 5))
        "ocean" -> pair(Color(0xFF0284C7), Color.White, if (dark) Color(0xFF132230) else Color(0xFFE0F2FE), recvText, tail(18, 6))
        "sakura" -> pair(Color(0xFFDB2777), Color.White, if (dark) Color(0xFF2A1822) else Color(0xFFFCE7F3), recvText, leaf(20, 8))
        "cyber" -> pair(Color(0xFF06B6D4), Color(0xFF062026), if (dark) Color(0xFF10242B) else Color(0xFFCFFAFE), recvText, topCut(16, 2))
        "nord" -> pair(Color(0xFF5E81AC), Color.White, if (dark) Color(0xFF2E3440) else Color(0xFFE5E9F0), recvText, RoundedCornerShape(14.dp))
        "dracula" -> pair(Color(0xFF6272A4), Color.White, if (dark) Color(0xFF282A36) else Color(0xFFEEEBF7), recvText, tail(16, 4))
        "espresso" -> pair(Color(0xFF5D4037), Color.White, if (dark) Color(0xFF261D1A) else Color(0xFFEFEBE9), recvText, RoundedCornerShape(16.dp))
        "matcha" -> pair(Color(0xFF4D7C0F), Color.White, if (dark) Color(0xFF1E2616) else Color(0xFFECFCCB), recvText, leaf(18, 6))
        "mint" -> pair(Color(0xFF059669), Color.White, if (dark) Color(0xFF122620) else Color(0xFFD1FAE5), recvText, tail(20, 6))
        "coral" -> pair(Color(0xFFF43F5E), Color.White, if (dark) Color(0xFF2B171B) else Color(0xFFFFE4E6), recvText, tail(22, 5))
        "lavender" -> pair(Color(0xFF7C3AED), Color.White, if (dark) Color(0xFF211A30) else Color(0xFFEDE9FE), recvText, RoundedCornerShape(22.dp))
        "slate" -> pair(Color(0xFF334155), Color.White, if (dark) Color(0xFF1E293B) else Color(0xFFE2E8F0), recvText, RoundedCornerShape(12.dp))
        "gold" -> pair(Color(0xFFB48A1E), Color.White, if (dark) Color(0xFF241F13) else Color(0xFFFEF3C7), recvText, tail(18, 4))
        "graphite" -> pair(Color(0xFF3F3F46), Color.White, if (dark) Color(0xFF18181B) else Color(0xFFE4E4E7), recvText, RoundedCornerShape(10.dp))
        "velvet" -> pair(Color(0xFF6D28D9), Color.White, if (dark) Color(0xFF1E142D) else Color(0xFFF3E8FF), recvText, leaf(22, 6))
        "arctic" -> pair(Color(0xFF0369A1), Color.White, if (dark) Color(0xFF14212C) else Color(0xFFE0F2FE), recvText, RoundedCornerShape(16.dp))
        "ember" -> pair(Color(0xFFC2410C), Color.White, if (dark) Color(0xFF281813) else Color(0xFFFFEDD5), recvText, topCut(18, 4))
        "berry" -> pair(Color(0xFFBE185D), Color.White, if (dark) Color(0xFF291420) else Color(0xFFFCE7F3), recvText, tail(20, 6))
        "obsidian" -> pair(Color(0xFF27272A), Color.White, if (dark) Color(0xFF111113) else Color(0xFFE5E7EB), recvText, tail(12, 2))
        "moss" -> pair(Color(0xFF3F6212), Color.White, if (dark) Color(0xFF1B2414) else Color(0xFFE7F5D4), recvText, RoundedCornerShape(18.dp))
        "plum" -> pair(Color(0xFF7E22CE), Color.White, if (dark) Color(0xFF23152E) else Color(0xFFF3E8FF), recvText, tail(16, 4))
        "copper" -> pair(Color(0xFF9A3412), Color.White, if (dark) Color(0xFF261914) else Color(0xFFFDE6D8), recvText, leaf(18, 4))
        "glacier" -> pair(Color(0xFF0891B2), Color.White, if (dark) Color(0xFF122329) else Color(0xFFCFFAFE), recvText, RoundedCornerShape(24.dp))
        "dusk" -> pair(Color(0xFF4338CA), Color.White, if (dark) Color(0xFF1A1B2E) else Color(0xFFE0E7FF), recvText, topCut(20, 6))
        "iris" -> pair(Color(0xFF4F46E5), Color.White, if (dark) Color(0xFF1A1B33) else Color(0xFFE0E7FF), recvText, tail(22, 4))
        "sage" -> pair(Color(0xFF2F6F5E), Color.White, if (dark) Color(0xFF162420) else Color(0xFFDCEEE8), recvText, RoundedCornerShape(18.dp))
        "crimson" -> pair(Color(0xFFB91C1C), Color.White, if (dark) Color(0xFF2A1414) else Color(0xFFFEE2E2), recvText, tail(16, 3))
        "indigo" -> pair(Color(0xFF3730A3), Color.White, if (dark) Color(0xFF171630) else Color(0xFFE0E7FF), recvText, RoundedCornerShape(14.dp))
        "mocha" -> pair(Color(0xFF6B4F3B), Color.White, if (dark) Color(0xFF241D18) else Color(0xFFEFE6DF), recvText, tail(18, 5))
        "pearl" -> pair(Color(0xFFE2E8F0), Color(0xFF0F172A), if (dark) Color(0xFF20252C) else Color(0xFFFFFFFF), recvText, RoundedCornerShape(22.dp))
        "jade" -> pair(Color(0xFF047857), Color.White, if (dark) Color(0xFF10241D) else Color(0xFFD1FAE5), recvText, leaf(20, 6))
        "amber" -> pair(Color(0xFFD97706), Color.White, if (dark) Color(0xFF291F11) else Color(0xFFFEF3C7), recvText, tail(16, 4))
        "steel" -> pair(Color(0xFF475569), Color.White, if (dark) Color(0xFF1E242B) else Color(0xFFE2E8F0), recvText, topCut(14, 3))
        "rose" -> pair(Color(0xFFE11D48), Color.White, if (dark) Color(0xFF2A1419) else Color(0xFFFFE4E6), recvText, RoundedCornerShape(22.dp))
        "cobalt" -> pair(Color(0xFF1D4ED8), Color.White, if (dark) Color(0xFF121D33) else Color(0xFFDBEAFE), recvText, tail(18, 3))
        "lime" -> pair(Color(0xFF65A30D), Color(0xFF101905), if (dark) Color(0xFF1C2412) else Color(0xFFECFCCB), recvText, RoundedCornerShape(20.dp))
        "peach" -> pair(Color(0xFFFB7185), Color.White, if (dark) Color(0xFF2B1C1E) else Color(0xFFFFE8EB), recvText, leaf(22, 8))
        "onyx" -> pair(Color(0xFF1F2937), Color.White, if (dark) Color(0xFF111827) else Color(0xFFE5E7EB), recvText, tail(14, 2))
        "teal" -> pair(Color(0xFF0F766E), Color.White, if (dark) Color(0xFF112422) else Color(0xFFCCFBF1), recvText, RoundedCornerShape(16.dp))
        "sand" -> pair(Color(0xFFA16207), Color.White, if (dark) Color(0xFF261F13) else Color(0xFFFEF3C7), recvText, leaf(18, 6))
        "orchid" -> pair(Color(0xFFC026D3), Color.White, if (dark) Color(0xFF28142B) else Color(0xFFFAE8FF), recvText, tail(20, 5))
        "storm" -> pair(Color(0xFF334155), Color.White, if (dark) Color(0xFF18202B) else Color(0xFFE2E8F0), recvText, topCut(16, 4))
        "cloud" -> pair(Color(0xFF2563EB), Color.White, if (dark) Color(0xFF1A2230) else Color(0xFFEDF2FA), recvText, leaf(24, 8))
        "ruby" -> pair(Color(0xFF9F1239), Color.White, if (dark) Color(0xFF27131A) else Color(0xFFFFE4E6), recvText, tail(16, 4))
        "denim" -> pair(Color(0xFF1E40AF), Color.White, if (dark) Color(0xFF141D30) else Color(0xFFDBEAFE), recvText, RoundedCornerShape(14.dp))
        "forest" -> pair(Color(0xFF166534), Color.White, if (dark) Color(0xFF122319) else Color(0xFFDCFCE7), recvText, tail(18, 4))
        "wine" -> pair(Color(0xFF881337), Color.White, if (dark) Color(0xFF26131A) else Color(0xFFFFE4E6), recvText, leaf(18, 4))
        "champagne" -> pair(Color(0xFF92714A), Color.White, if (dark) Color(0xFF241E17) else Color(0xFFF7EFE4), recvText, RoundedCornerShape(20.dp))
        else -> {
            val bc = AyxUiPrefs.bubbleCornerDp.intValue.dp
            if (fromMe) Triple(IOS_BLUE, Color.White, RoundedCornerShape(bc, bc, 5.dp, bc))
            else Triple(recvGrey, recvText, RoundedCornerShape(bc, bc, bc, 5.dp))
        }
    }
}


/** WhatsApp-style inline time + double-tick, bottom-right of the bubble. */
@Composable
internal fun BubbleTimeTicks(m: GatewayClient.Msg, textColor: Color, modifier: Modifier = Modifier) {
    val tickCtx = LocalContext.current
    val pinned = PinnedStore.isMessagePinned(m.chat, m)
    val isDeletedTag = m.deleted || remember(m.chat, m.id, m.deleted) {
        DeletedMsgs.isAntiDeleted(tickCtx, m.chat, m.id)
    }
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        if (isDeletedTag) {
            AyxInlineDeletedTag()
        }
        if (pinned) {
            AyxIcon(
                Icons.Filled.PushPin,
                "pinned",
                modifier = Modifier.size(11.dp).graphicsLayer { rotationZ = 45f },
                tint = if (m.fromMe) Color.White.copy(alpha = 0.72f) else textColor.copy(alpha = 0.62f),
            )
        }
        Text(fmt(m.ts), style = MaterialTheme.typography.labelSmall,
            color = if (m.fromMe) Color.White.copy(alpha = 0.7f) else textColor.copy(alpha = 0.6f))
        if (m.fromMe && !m.deleted) MsgTicks(m.status, textColor)
    }
}
