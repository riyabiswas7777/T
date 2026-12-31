package ayx.whatsapp

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import android.media.MediaMetadataRetriever
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.foundation.BorderStroke
import kotlinx.coroutines.launch


/** One staged item in the multi-select batch preview strip (composer). */
@Composable
internal fun BatchThumb(uri: android.net.Uri, type: String, onClick: () -> Unit = {}) {
    val ctx = LocalContext.current
    val bmp = remember(uri) {
        runCatching {
            if (type == "image") {
                val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, o) }
                var ss = 1
                while (o.outWidth / ss > 300 || o.outHeight / ss > 300) ss *= 2
                val o2 = BitmapFactory.Options().apply { inSampleSize = ss }
                ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, o2)?.asImageBitmap() }
            } else {
                val mmr = android.media.MediaMetadataRetriever()
                try { mmr.setDataSource(ctx, uri); mmr.getFrameAtTime(0)?.asImageBitmap() } finally { runCatching { mmr.release() } }
            }
        }.getOrNull()
    }
    Box(
        Modifier
            .size(68.dp)
            .clip(uiShapeFor(12))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .border(0.8.dp, Color.White.copy(alpha = 0.14f), uiShapeFor(12))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (bmp != null) Image(bmp, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        else if (type != "video") AyxIcon(Icons.Filled.Image, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        if (type == "video") {
            AyxIcon(
                Icons.Filled.PlayArrow,
                "play",
                tint = Color.White,
                modifier = Modifier.size(26.dp).background(Color.Black.copy(alpha = 0.58f), CircleShape).padding(3.dp),
            )
        } else {
            Box(
                Modifier
                    .align(Alignment.BottomEnd)
                    .padding(3.dp)
                    .size(18.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.58f)),
                contentAlignment = Alignment.Center,
            ) {
                AyxIcon(androidx.compose.material.icons.Icons.Filled.Visibility, "preview", tint = Color.White, modifier = Modifier.size(11.dp))
            }
        }
    }
}


/** Full-screen dark preview & video player for staged composer photos/videos BEFORE sending. */
@Composable
internal fun AyxStagedMediaPreviewDialog(
    items: List<Pair<android.net.Uri, String>>,
    initialIndex: Int,
    onRemoveAt: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    if (items.isEmpty()) return
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val safeStart = initialIndex.coerceIn(0, items.lastIndex)
    val pager = androidx.compose.foundation.pager.rememberPagerState(
        initialPage = safeStart,
        pageCount = { items.size },
    )
    val entry = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        entry.animateTo(1f, tween(210, easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)))
    }
    fun closeSmooth() {
        scope.launch {
            entry.animateTo(0f, tween(180, easing = CubicBezierEasing(0.32f, 0f, 0.2f, 1f)))
            onDismiss()
        }
    }
    androidx.compose.ui.window.Dialog(
        onDismissRequest = { closeSmooth() },
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        BackHandler { closeSmooth() }
        val p = entry.value.coerceIn(0f, 1f)
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    alpha = p
                    val sc = 0.94f + 0.06f * p
                    scaleX = sc
                    scaleY = sc
                }
                .background(Color.Black)
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            androidx.compose.foundation.pager.HorizontalPager(
                state = pager,
                modifier = Modifier.fillMaxSize(),
            ) { page ->
                val (uri, mtype) = items[page]
                if (mtype == "video") {
                    Box(Modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) {
                        ExoVideoPlayer(
                            uri = uri,
                            modifier = Modifier.fillMaxSize(),
                            autoPlay = page == pager.currentPage,
                            looping = true,
                            showController = true,
                        )
                    }
                } else {
                    val bmp = remember(uri) {
                        runCatching {
                            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                            ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
                            var ss = 1
                            while (opts.outWidth / ss > 1600 || opts.outHeight / ss > 1600) ss *= 2
                            ctx.contentResolver.openInputStream(uri)?.use {
                                BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = ss })?.asImageBitmap()
                            }
                        }.getOrNull()
                    }
                    var scale by remember(uri) { mutableFloatStateOf(1f) }
                    var ox by remember(uri) { mutableFloatStateOf(0f) }
                    var oy by remember(uri) { mutableFloatStateOf(0f) }
                    Box(
                        Modifier
                            .fillMaxSize()
                            .pointerInput(uri) {
                                detectTransformGestures { _, pan, zoom, _ ->
                                    val ns = (scale * zoom).coerceIn(1f, 4f)
                                    scale = ns
                                    if (ns > 1f) {
                                        ox = (ox + pan.x).coerceIn(-600f, 600f)
                                        oy = (oy + pan.y).coerceIn(-600f, 600f)
                                    } else {
                                        ox = 0f; oy = 0f
                                    }
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (bmp != null) {
                            Image(
                                bmp,
                                "preview",
                                Modifier
                                    .fillMaxSize()
                                    .graphicsLayer {
                                        scaleX = scale
                                        scaleY = scale
                                        translationX = ox
                                        translationY = oy
                                    },
                                contentScale = ContentScale.Fit,
                            )
                        } else {
                            CircularProgressIndicator(color = Color.White)
                        }
                    }
                }
            }

            // Top bar: Back, count pill, Remove button
            Row(
                Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    onClick = { closeSmooth() },
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.56f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                    modifier = Modifier.size(42.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        AyxIcon(Icons.AutoMirrored.Filled.ArrowBack, "back", tint = Color.White, modifier = Modifier.size(20.dp))
                    }
                }
                Spacer(Modifier.weight(1f))
                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.56f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                ) {
                    val cur = (pager.currentPage + 1).coerceIn(1, items.size)
                    val curType = items.getOrNull(pager.currentPage)?.second ?: "image"
                    Text(
                        if (items.size > 1) "$cur / ${items.size}" else if (curType == "video") Lang.t("Video preview") else Lang.t("Photo preview"),
                        color = Color.White,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                    )
                }
                Spacer(Modifier.weight(1f))
                Surface(
                    onClick = {
                        val rem = pager.currentPage.coerceIn(0, items.lastIndex)
                        onRemoveAt(rem)
                        if (items.size <= 1) closeSmooth()
                    },
                    shape = CircleShape,
                    color = Color(0xCC2A1517),
                    border = BorderStroke(1.dp, Color(0xFFFF6B6B).copy(alpha = 0.35f)),
                    modifier = Modifier.size(42.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        AyxIcon(Icons.Filled.Delete, "remove", tint = Color(0xFFFF6B6B), modifier = Modifier.size(19.dp))
                    }
                }
            }

            // Bottom bar: Ready to send + Done button
            Surface(
                shape = CircleShape,
                color = Color(0xE014161B),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 18.dp, vertical = 18.dp),
            ) {
                Row(
                    Modifier.padding(start = 18.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Text(
                        Lang.t("Ready to send"),
                        color = Color.White.copy(alpha = 0.85f),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                    )
                    Surface(
                        onClick = { closeSmooth() },
                        shape = CircleShape,
                        color = AYX_GREEN,
                    ) {
                        Text(
                            Lang.t("Done"),
                            color = Color(0xFF04140B),
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 9.dp),
                        )
                    }
                }
            }
        }
    }
}


// v203: per-chat reading position — open-at-last-seen instead of always
// jumping to the bottom. Stored as "msgId|ts" in the ayx_chatpos prefs,
// keyed by chat JID. Written on chat leave, read on chat open.
// Read-marking / unread-count logic is untouched.
internal fun saveChatPos(ctx: Context, chat: String, msgId: String?, ts: Long) {
    ctx.getSharedPreferences("ayx_chatpos", Context.MODE_PRIVATE).edit()
        .putString(chat, "${msgId.orEmpty()}|$ts").apply()
}

internal fun loadChatPos(ctx: Context, chat: String): Pair<String, Long>? {
    val s = ctx.getSharedPreferences("ayx_chatpos", Context.MODE_PRIVATE).getString(chat, null) ?: return null
    val i = s.lastIndexOf('|')
    if (i < 0) return null
    return s.substring(0, i) to (s.substring(i + 1).toLongOrNull() ?: 0L)
}


/** U2: actions ChatDetail hands up so the glass header can drive selection mode. */
internal data class SelActions(val selectAll: () -> Unit, val deleteSelected: () -> Unit)


// Animated 3-dot typing bubble — shown above the composer (left side) while the other side is composing.
@Composable
internal fun TypingDotsBubble() {
    val transition = rememberInfiniteTransition(label = "typingDots")
    Row(
        Modifier.padding(top = 2.dp, bottom = 2.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.92f))
            .padding(horizontal = 13.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        repeat(3) { i ->
            val phase by transition.animateFloat(
                initialValue = 0f, targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(520, delayMillis = i * 150, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Reverse
                ), label = "typingDot$i"
            )
            val dotScale = 0.78f + 0.28f * phase
            val dotOffsetY = (-3f * phase).dp
            val dotAlpha = 0.38f + 0.62f * phase
            Box(
                Modifier.offset(y = dotOffsetY)
                    .size(7.dp)
                    .graphicsLayer(scaleX = dotScale, scaleY = dotScale)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = dotAlpha))
            )
        }
    }
}
