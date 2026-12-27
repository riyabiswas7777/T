package ayx.whatsapp

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Pure-Compose port of AyX's Material 3 Expressive visual primitives
 * Pure-Compose Material 3 Expressive visual primitives (zero extra AAR bloat).
 */
enum class AyxBadgeShape {
    CLOVER_4, COOKIE_6, COOKIE_12, FLOWER, PENTAGON, COOKIE_9, SUNNY, COOKIE_4, SOFT_BURST
}

private fun polarShape(
    lobes: Int,
    amp: Float,
    rotationDeg: Float = -90f,
    power: Float = 1f,
    samples: Int = 96,
): Shape = GenericShape { size, _ ->
    val w = size.width
    val h = size.height
    val cx = w * 0.5f
    val cy = h * 0.5f
    val maxR = minOf(w, h) * 0.5f
    val rot = rotationDeg * (PI / 180.0)
    val baseR = maxR / (1f + amp)
    for (i in 0..samples) {
        val theta = (2.0 * PI * i) / samples
        val wave = (0.5 + 0.5 * cos(lobes * theta))
        val shaped = if (power == 1f) wave else Math.pow(wave, power.toDouble())
        val r = baseR * (1f + amp * (shaped * 2.0 - 1.0)).toFloat()
        val a = theta + rot
        val x = cx + (cos(a) * r).toFloat()
        val y = cy + (sin(a) * r).toFloat()
        if (i == 0) moveTo(x, y) else lineTo(x, y)
    }
    close()
}

private fun roundedPentagonShape(): Shape = GenericShape { size, _ ->
    val cx = size.width * 0.5f
    val cy = size.height * 0.52f
    val r = minOf(size.width, size.height) * 0.49f
    val pts = Array(5) { i ->
        val a = (-90.0 + i * 72.0) * (PI / 180.0)
        Offset(cx + (cos(a) * r).toFloat(), cy + (sin(a) * r).toFloat())
    }
    val corner = 0.28f
    for (i in 0 until 5) {
        val prev = pts[(i + 4) % 5]
        val curr = pts[i]
        val next = pts[(i + 1) % 5]
        val p1 = Offset(curr.x + (prev.x - curr.x) * corner, curr.y + (prev.y - curr.y) * corner)
        val p2 = Offset(curr.x + (next.x - curr.x) * corner, curr.y + (next.y - curr.y) * corner)
        if (i == 0) moveTo(p1.x, p1.y) else lineTo(p1.x, p1.y)
        quadraticBezierTo(curr.x, curr.y, p2.x, p2.y)
    }
    close()
}

fun ayxBadgeShape(kind: AyxBadgeShape): Shape = when (kind) {
    AyxBadgeShape.CLOVER_4 -> polarShape(lobes = 4, amp = 0.14f, rotationDeg = -45f, power = 0.85f)
    AyxBadgeShape.COOKIE_6 -> polarShape(lobes = 6, amp = 0.09f, rotationDeg = -90f, power = 0.9f)
    AyxBadgeShape.COOKIE_12 -> polarShape(lobes = 12, amp = 0.075f, rotationDeg = -90f, power = 1.0f)
    AyxBadgeShape.FLOWER -> polarShape(lobes = 8, amp = 0.15f, rotationDeg = -90f, power = 0.72f)
    AyxBadgeShape.PENTAGON -> roundedPentagonShape()
    AyxBadgeShape.COOKIE_9 -> polarShape(lobes = 9, amp = 0.095f, rotationDeg = -90f, power = 0.95f)
    AyxBadgeShape.SUNNY -> polarShape(lobes = 8, amp = 0.10f, rotationDeg = -90f, power = 1.2f)
    AyxBadgeShape.COOKIE_4 -> polarShape(lobes = 4, amp = 0.11f, rotationDeg = -45f, power = 0.75f)
    AyxBadgeShape.SOFT_BURST -> polarShape(lobes = 10, amp = 0.115f, rotationDeg = -90f, power = 1.35f)
}

/** Expressive segmented row shape inside AyX Settings card stacks (2dp gap, 24dp outer corners). */
fun ayxSegmentedRowShape(index: Int, count: Int): Shape = when {
    count <= 1 -> RoundedCornerShape(24.dp)
    index == 0 -> RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 6.dp, bottomEnd = 6.dp)
    index == count - 1 -> RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp, bottomStart = 24.dp, bottomEnd = 24.dp)
    else -> RoundedCornerShape(6.dp)
}

/** Deterministic AyX M3E badge shape across all Settings sub-pages (Image 4 style). */
fun ayxShapeForKey(key: String): AyxBadgeShape {
    val all = AyxBadgeShape.values()
    val h = (key.hashCode() and 0x7FFFFFFF)
    return all[h % all.size]
}

/** Deterministic AyX M3E monochrome container tone (0=dark charcoal, 1=white, 2=slate). */
fun ayxToneForKey(key: String): Int {
    val h = (key.hashCode() and 0x7FFFFFFF)
    return (h / 7) % 3
}

/**
 * AyX Settings row icon badge matching the monochrome Expressive container alternation
 * (0 = dark charcoal / primary off, 1 = crisp white / high contrast, 2 = soft slate).
 */
@Composable
fun AyxSettingsIconBadge(
    icon: ImageVector,
    badgeShape: AyxBadgeShape,
    tone: Int,
    size: Dp = 44.dp,
) {
    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val (bg, fg) = if (dark) {
        when (tone % 3) {
            1 -> Color(0xFFFFFFFF) to Color(0xFF121214)
            2 -> Color(0xFF3E3E44) to Color(0xFFFFFFFF)
            else -> Color(0xFF28282C) to Color(0xFFFFFFFF)
        }
    } else {
        when (tone % 3) {
            1 -> Color(0xFF1A1C1E) to Color(0xFFFFFFFF)
            2 -> Color(0xFFDDE3EA) to Color(0xFF1A1C1E)
            else -> Color(0xFFE9EDF2) to Color(0xFF1A1C1E)
        }
    }
    val shape = remember(badgeShape) { ayxBadgeShape(badgeShape) }
    Box(
        modifier = Modifier
            .size(size)
            .clip(shape)
            .background(bg),
        contentAlignment = Alignment.Center,
    ) {
        AyxIcon(icon, null, tint = fg, modifier = Modifier.size(22.dp))
    }
}

/**
 * Direct Compose port of AyX's Material 3 Expressive circular wavy progress ring
 * Direct Compose port of Material 3 Expressive circular wavy progress ring:
 * traveling sine wave (15dp wavelength, 4dp end gaps, 1000ms wave period).
 */
@Composable
fun AyxWavyProgressRing(
    modifier: Modifier = Modifier,
    progress: Float? = null,
    indicatorColor: Color = Color.White,
    trackColor: Color = Color.White.copy(alpha = 0.28f),
    strokeWidth: Dp = 3.dp,
) {
    val inf = rememberInfiniteTransition(label = "ayxWavy")
    val wavePhase by inf.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(1000, easing = LinearEasing), RepeatMode.Restart),
        label = "wavePhase",
    )
    val spinDeg by inf.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(1500, easing = LinearEasing), RepeatMode.Restart),
        label = "spinDeg",
    )
    val breathT by inf.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1500, easing = LinearEasing), RepeatMode.Reverse),
        label = "breathT",
    )
    val density = LocalDensity.current
    val strokePx = with(density) { strokeWidth.toPx() }
    val wavelengthPx = with(density) { 15.dp.toPx() }
    val gapPx = with(density) { 4.dp.toPx() }
    val maxAmpPx = minOf(with(density) { 1.5.dp.toPx() }, strokePx * 0.4f)
    val path = remember { Path() }

    Canvas(modifier = modifier) {
        val cx = size.width * 0.5f
        val cy = size.height * 0.5f
        val radius = (minOf(size.width, size.height) * 0.5f) - strokePx - maxAmpPx
        if (radius <= 1f) return@Canvas

        val p = progress?.coerceIn(0f, 1f)
        val sweep = if (p != null) 360f * p else (90f + 180f * (0.5f - 0.5f * cos(breathT * PI).toFloat()))
        val startDeg = if (p != null) -90f else (-90f + spinDeg)
        val gapDeg = Math.toDegrees(((gapPx + strokePx) / radius).toDouble()).toFloat()

        val arcTL = Offset(cx - radius, cy - radius)
        val arcSz = Size(radius * 2f, radius * 2f)
        val stroke = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round)

        if (trackColor.alpha > 0f && (p == null || p < 1f)) {
            val trackSweep = 360f - sweep - gapDeg * 2f
            if (p != null && sweep <= 0f) {
                drawCircle(color = trackColor, radius = radius, center = Offset(cx, cy), style = stroke)
            } else if (trackSweep > 0f) {
                drawArc(
                    color = trackColor,
                    startAngle = startDeg + sweep + gapDeg,
                    sweepAngle = trackSweep,
                    useCenter = false,
                    topLeft = arcTL,
                    size = arcSz,
                    style = stroke,
                )
            }
        }

        if (sweep <= 0f) return@Canvas
        val ampFactor = if (p == null) 1f else when {
            p <= 0f || p >= 1f -> 0f
            p < 0.1f -> p / 0.1f
            p > 0.95f -> (1f - p) / 0.05f
            else -> 1f
        }
        val amp = maxAmpPx * ampFactor
        val waves = max(3, ((2.0 * PI * radius) / wavelengthPx).roundToInt())
        val steps = max(8, ceil(sweep / 2f).toInt())
        path.reset()
        for (i in 0..steps) {
            val deg = sweep * i / steps.toFloat()
            val ang = Math.toRadians((startDeg + deg).toDouble())
            val r = radius + amp * sin(waves * Math.toRadians(deg.toDouble()) - wavePhase).toFloat()
            val x = cx + (r * cos(ang)).toFloat()
            val y = cy + (r * sin(ang)).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(path = path, color = indicatorColor, style = stroke)
    }
}

/**
 * AyX-style chat upload bubble: shows actual local image/video thumbnail preview
 * behind a dark frosted scrim with the traveling wavy circular progress ring.
 */
@Composable
fun AyxMediaUploadBubble(
    uri: Uri,
    mediaType: String,
) {
    val ctx = LocalContext.current
    if (mediaType == "audio") {
        Row(
            Modifier
                .clip(RoundedCornerShape(20.dp))
                .background(MaterialTheme.colorScheme.primaryContainer)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            AyxWavyProgressRing(
                modifier = Modifier.size(22.dp),
                indicatorColor = MaterialTheme.colorScheme.onPrimaryContainer,
                trackColor = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.25f),
                strokeWidth = 2.4.dp,
            )
            AyxIcon(Icons.Filled.Mic, "voice", tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(18.dp))
            Text(
                Lang.t("Sending voice note…"),
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Medium,
            )
        }
        return
    }

    var thumb by remember(uri, mediaType) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(uri, mediaType) {
        thumb = withContext(Dispatchers.IO) {
            runCatching {
                val bmp: Bitmap? = if (mediaType == "video") {
                    val mmr = MediaMetadataRetriever()
                    try {
                        mmr.setDataSource(ctx, uri)
                        mmr.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                    } finally {
                        runCatching { mmr.release() }
                    }
                } else {
                    val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
                    var sample = 1
                    while (opts.outWidth / sample > 720 || opts.outHeight / sample > 720) sample *= 2
                    val dec = BitmapFactory.Options().apply { inSampleSize = sample }
                    ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, dec) }
                }
                bmp?.asImageBitmap()
            }.getOrNull()
        }
    }

    val bubbleCorner = AyxUiPrefs.bubbleCornerDp.intValue.dp
    val enterAnim = remember { androidx.compose.animation.core.Animatable(0f) }
    LaunchedEffect(Unit) {
        enterAnim.animateTo(1f, tween(220, easing = androidx.compose.animation.core.FastOutSlowInEasing))
    }
    Box(
        modifier = Modifier
            .graphicsLayer {
                val p = enterAnim.value
                alpha = p
                translationY = (1f - p) * 34.dp.toPx()
                val sc = 0.90f + 0.10f * p
                scaleX = sc; scaleY = sc
            }
            .width(236.dp)
            .height(210.dp)
            .clip(RoundedCornerShape(bubbleCorner))
            .background(Color(0xFF14161B)),
        contentAlignment = Alignment.Center,
    ) {
        val t = thumb
        if (t != null) {
            Image(
                bitmap = t,
                contentDescription = "uploading",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.34f)))
        } else {
            AyxIcon(
                if (mediaType == "video") Icons.Filled.Videocam else Icons.Filled.Image,
                "uploading",
                tint = Color.White.copy(alpha = 0.45f),
                modifier = Modifier.size(44.dp),
            )
        }
        // Centered AyX Expressive circular wavy loader disc
        Box(
            Modifier
                .size(58.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.56f)),
            contentAlignment = Alignment.Center,
        ) {
            AyxWavyProgressRing(
                modifier = Modifier.size(42.dp),
                indicatorColor = Color.White,
                trackColor = Color.White.copy(alpha = 0.28f),
                strokeWidth = 3.2.dp,
            )
        }
        // Compact bottom-right AyX upload status pill
        Box(
            Modifier
                .align(Alignment.BottomEnd)
                .padding(8.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.56f))
                .padding(horizontal = 10.dp, vertical = 4.dp),
        ) {
            Text(
                if (mediaType == "video") Lang.t("Uploading video…") else Lang.t("Uploading…"),
                color = Color.White,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Medium,
            )
        }
    }
}
