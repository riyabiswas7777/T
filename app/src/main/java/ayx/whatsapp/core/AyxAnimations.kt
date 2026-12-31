package ayx.whatsapp.core

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.sin

/**
 * v309: single animation kit for WhatsAyX, implemented from
 * COMPLETE_ANIMATION_A2Z.md (parameters only; original code, no third-party
 * assets). Replaces the old per-style message motion and the ad-hoc
 * fadeIn()/scaleIn() defaults. Everything here is Compose-only: no Lottie
 * dependency (status icons / chart loading / confetti are Canvas-drawn).
 *
 * Sections follow the md: 2 fade+scale / slide, 3 shake + wobble, 4 splash
 * reveal, 5 status icons + chart loading (+ confetti), 6 shimmer skeleton,
 * 7 header + FAB show/hide.
 */
object AyxAnim {
    const val DUR = 200                 // md: every standard enter/exit is 200ms
    const val SHAKE_MS = 550            // md: error shake 550ms, 7dp
    const val WOBBLE_MS = 200           // md: tab wobble +-1.2deg, 200ms
    const val SPLASH_MS = 400           // md: splash reveal 400ms FastOutSlowIn
    const val SHIMMER_MS = 1200

    // 2. fade + scale (M3 motion fade enter: scale 0.8 -> 1.0 + fade)
    val fadeScaleEnter: EnterTransition
        get() = fadeIn(tween(DUR)) + scaleIn(initialScale = 0.8f, animationSpec = tween(DUR))
    val fadeExit: ExitTransition
        get() = fadeOut(tween(DUR))
    val fadeScaleExit: ExitTransition
        get() = fadeOut(tween(DUR)) + scaleOut(targetScale = 0.8f, animationSpec = tween(DUR))

    // 2. slide in from bottom (50% of height) + fade
    val slideBottomEnter: EnterTransition
        get() = slideInVertically(initialOffsetY = { it / 2 }, animationSpec = tween(DUR)) + fadeIn(tween(DUR))
    val slideBottomExit: ExitTransition
        get() = slideOutVertically(targetOffsetY = { it / 2 }, animationSpec = tween(DUR)) + fadeOut(tween(DUR))

    // 7. FAB show/hide: scale + fade, 200ms
    val fabEnter: EnterTransition get() = scaleIn(tween(DUR)) + fadeIn(tween(DUR))
    val fabExit: ExitTransition get() = scaleOut(tween(DUR)) + fadeOut(tween(DUR))
}

/** 2. generic visibility wrappers using the md specs. */
@Composable
fun AyxFadeScaleVisibility(visible: Boolean, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    AnimatedVisibility(visible = visible, modifier = modifier, enter = AyxAnim.fadeScaleEnter, exit = AyxAnim.fadeExit) { content() }
}

@Composable
fun AyxSlideBottomVisibility(visible: Boolean, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    AnimatedVisibility(visible = visible, modifier = modifier, enter = AyxAnim.slideBottomEnter, exit = AyxAnim.slideBottomExit) { content() }
}

/** 7. FAB / floating control show-hide: scale + fade, 200ms. */
@Composable
fun AyxFabVisibility(visible: Boolean, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    AnimatedVisibility(visible = visible, modifier = modifier, enter = AyxAnim.fabEnter, exit = AyxAnim.fabExit) { content() }
}

/** 3. one-shot error shake: 5 equal legs = 550ms total, +-7 then +-5 then 0 (dp-ish px). */
suspend fun Animatable<Float, AnimationVector1D>.ayxShake() {
    val leg = AyxAnim.SHAKE_MS / 5
    animateTo(7f, tween(leg)); animateTo(-7f, tween(leg))
    animateTo(5f, tween(leg)); animateTo(-5f, tween(leg))
    animateTo(0f, tween(leg))
}

/** 3. infinite tab wobble: rotate +-1.2deg (+ 2x translateX), 200ms reverse. */
@Composable
fun Modifier.ayxTabWobble(enabled: Boolean = true): Modifier {
    if (!enabled) return this
    val wobble = rememberInfiniteTransition(label = "wobble").animateFloat(
        initialValue = -1.2f, targetValue = 1.2f,
        animationSpec = infiniteRepeatable(tween(AyxAnim.WOBBLE_MS), RepeatMode.Reverse), label = "rot",
    )
    return this.graphicsLayer { rotationZ = wobble.value; translationX = wobble.value * 2f }
}

/** 4. splash logo: scale 0.8->1 (400ms FastOutSlowIn) + fade 300ms; exit fade 200ms. */
@Composable
fun AyxSplashLogo(visible: Boolean, modifier: Modifier = Modifier, logo: @Composable () -> Unit) {
    AnimatedVisibility(
        visible = visible, modifier = modifier,
        enter = scaleIn(initialScale = 0.8f, animationSpec = tween(AyxAnim.SPLASH_MS, easing = FastOutSlowInEasing)) + fadeIn(tween(300)),
        exit = fadeOut(tween(AyxAnim.DUR)),
    ) { logo() }
}

/** 4. circular-reveal variant: clip circle growing from centre. */
@Composable
fun AyxCircularReveal(visible: Boolean, modifier: Modifier = Modifier, logo: @Composable () -> Unit) {
    val reveal by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(AyxAnim.SPLASH_MS, easing = FastOutSlowInEasing), label = "reveal",
    )
    Box(modifier.clip(CircleShape).graphicsLayer { scaleX = reveal; scaleY = reveal; alpha = reveal }) { logo() }
}

// ------------------------------------------------------------------ 5. status icons

enum class AyxStatus { Success, Error, Pending, Warning }

/**
 * 5. status sheet icons, 36dp, Canvas-drawn replacements for the Lottie
 * originals. Lengths follow the md frame counts @30fps: error 22f (~0.7s),
 * pending 48f (~1.6s, loops while pending), success 26f (~0.9s), warning 22f.
 */
@Composable
fun AyxStatusIcon(status: AyxStatus, modifier: Modifier = Modifier, size: Dp = 36.dp, color: Color = Color.Unspecified) {
    val tint = if (color != Color.Unspecified) color else when (status) {
        AyxStatus.Success -> Color(0xFF25D366)
        AyxStatus.Error -> Color(0xFFE5484D)
        AyxStatus.Warning -> Color(0xFFF5A524)
        AyxStatus.Pending -> MaterialTheme.colorScheme.primary
    }
    val progress = remember(status) { Animatable(0f) }
    val spin = rememberInfiniteTransition(label = "pending")
    val spinAngle = spin.animateFloat(0f, 360f, infiniteRepeatable(tween(1600, easing = LinearEasing), RepeatMode.Restart), label = "spin")
    LaunchedEffect(status) {
        progress.snapTo(0f)
        val ms = when (status) { AyxStatus.Error -> 733; AyxStatus.Warning -> 733; AyxStatus.Success -> 867; AyxStatus.Pending -> 400 }
        progress.animateTo(1f, tween(ms, easing = FastOutSlowInEasing))
    }
    Canvas(modifier.size(size)) {
        val w = this.size.width
        val sw = w * 0.085f
        val st = Stroke(width = sw, cap = StrokeCap.Round)
        val p = progress.value
        val r = w / 2f - sw
        val c = Offset(w / 2f, w / 2f)
        if (status == AyxStatus.Pending) {
            rotate(spinAngle.value, pivot = c) {
                drawArc(tint, startAngle = 0f, sweepAngle = 270f * p.coerceAtLeast(0.15f), useCenter = false,
                    topLeft = Offset(c.x - r, c.y - r), size = Size(r * 2, r * 2), style = st)
            }
            return@Canvas
        }
        // ring draws first (0..60% of progress), glyph after
        val ring = (p / 0.6f).coerceIn(0f, 1f)
        drawArc(tint, startAngle = -90f, sweepAngle = 360f * ring, useCenter = false,
            topLeft = Offset(c.x - r, c.y - r), size = Size(r * 2, r * 2), style = st)
        val g = ((p - 0.6f) / 0.4f).coerceIn(0f, 1f)
        if (g <= 0f) return@Canvas
        val path = Path()
        when (status) {
            AyxStatus.Success -> { path.moveTo(w * 0.28f, w * 0.52f); path.lineTo(w * 0.44f, w * 0.67f); path.lineTo(w * 0.73f, w * 0.36f) }
            AyxStatus.Error -> { path.moveTo(w * 0.35f, w * 0.35f); path.lineTo(w * 0.65f, w * 0.65f) }
            AyxStatus.Warning -> { path.moveTo(w * 0.5f, w * 0.30f); path.lineTo(w * 0.5f, w * 0.56f) }
            else -> {}
        }
        val m1 = PathMeasure(); m1.setPath(path, false)
        val o1 = Path(); m1.getSegment(0f, m1.length * g, o1, true)
        drawPath(o1, tint, style = st)
        if (status == AyxStatus.Error) {
            val p2 = Path(); p2.moveTo(w * 0.65f, w * 0.35f); p2.lineTo(w * 0.35f, w * 0.65f)
            val m2 = PathMeasure(); m2.setPath(p2, false)
            val o2 = Path(); m2.getSegment(0f, m2.length * g, o2, true)
            drawPath(o2, tint, style = st)
        }
        if (status == AyxStatus.Warning && g > 0.85f) drawCircle(tint, radius = sw * 0.6f, center = Offset(w * 0.5f, w * 0.69f))
    }
}

/** 5. chart loading: 369x57, 5s (301 frames @60fps) loop — sweeping wave line. */
@Composable
fun AyxChartLoading(modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.primary) {
    val t = rememberInfiniteTransition(label = "chart")
    val x = t.animateFloat(0f, 1f, infiniteRepeatable(tween(5000, easing = LinearEasing), RepeatMode.Restart), label = "sweep")
    Canvas(modifier.size(369.dp, 57.dp)) {
        val w = size.width; val h = size.height
        val path = Path()
        val steps = 60
        for (i in 0..steps) {
            val fx = i / steps.toFloat()
            val y = h * 0.5f + h * 0.28f * sin((fx * 2.2f + x.value * 2f) * 2f * PI.toFloat()) * (0.6f + 0.4f * sin(fx * 5f))
            if (i == 0) path.moveTo(fx * w, y) else path.lineTo(fx * w, y)
        }
        val head = x.value
        drawPath(path, color.copy(alpha = 0.25f), style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round))
        drawPath(path, Brush.horizontalGradient(
            0f to Color.Transparent, (head - 0.25f).coerceIn(0f, 1f) to Color.Transparent,
            head.coerceIn(0f, 1f) to color, (head + 0.001f).coerceIn(0f, 1f) to Color.Transparent, 1f to Color.Transparent,
        ), style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round))
    }
}

/** 5. confetti burst: 58 particles, 5s fall (md: 58 layers, 299f @60fps). */
@Composable
fun AyxConfettiBurst(modifier: Modifier = Modifier, play: Boolean = true) {
    val t = remember { Animatable(0f) }
    LaunchedEffect(play) { if (play) { t.snapTo(0f); t.animateTo(1f, tween(5000, easing = LinearEasing)) } }
    val colors = remember { listOf(Color(0xFF25D366), Color(0xFF4F8CFF), Color(0xFFF5A524), Color(0xFFE5484D), Color(0xFFB36CFF)) }
    Canvas(modifier.size(374.dp, 452.dp)) {
        val p = t.value
        if (p <= 0f || p >= 1f) return@Canvas
        for (i in 0 until 58) {
            val sx = ((i * 37) % 100) / 100f
            val vx = (((i * 53) % 100) / 100f - 0.5f) * 0.5f
            val delay = ((i * 17) % 30) / 100f
            val lp = ((p - delay) / (1f - delay)).coerceIn(0f, 1f)
            if (lp <= 0f) continue
            val x = (sx + vx * lp) * size.width
            val y = lp * lp * size.height * 1.1f - 20f
            val alpha = (1f - lp).coerceIn(0f, 1f).let { if (lp < 0.1f) lp * 10f else it }
            rotate((i * 40 + lp * 720f) % 360f, pivot = Offset(x, y)) {
                drawRect(colors[i % colors.size].copy(alpha = alpha), topLeft = Offset(x, y), size = Size(7.dp.toPx(), 11.dp.toPx()))
            }
        }
    }
}

// ------------------------------------------------------------------ 6. shimmer + skeleton

/** 6. shimmer without a lib; animated value read in the draw phase (no recomposition per frame). */
@Composable
fun Modifier.ayxShimmer(cornerDp: Dp = 8.dp): Modifier {
    val t = rememberInfiniteTransition(label = "shimmer")
    val x = t.animateFloat(0f, 1f, infiniteRepeatable(tween(AyxAnim.SHIMMER_MS), RepeatMode.Restart), label = "x")
    val base = Color.LightGray
    return this.drawBehind {
        val start = x.value * size.width * 2f - size.width * 0.5f
        drawRoundRect(
            brush = Brush.linearGradient(
                listOf(base.copy(0.4f), base, base.copy(0.4f)),
                start = Offset(start, 0f), end = Offset(start + size.width * 0.5f, 0f),
            ),
            cornerRadius = CornerRadius(cornerDp.toPx()),
        )
    }
}

/** 6. every header has a loading twin. */
@Composable
fun AyxHeaderSkeleton() {
    Column(Modifier.padding(16.dp)) {
        Box(Modifier.size(120.dp, 28.dp).ayxShimmer())   // H1 placeholder
        Spacer(Modifier.height(8.dp))
        Box(Modifier.size(80.dp, 16.dp).ayxShimmer())    // subtitle placeholder
    }
}

/** 7. header H1 (display) + H3 (title) with the skeleton while loading. */
@Composable
fun AyxBalanceHeader(balance: String, currency: String, loading: Boolean) {
    if (loading) { AyxHeaderSkeleton(); return }
    Column {
        Text(balance, style = MaterialTheme.typography.displayLarge)
        Text(currency, style = MaterialTheme.typography.titleMedium)
    }
}
