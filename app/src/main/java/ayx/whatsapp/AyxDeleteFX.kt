package ayx.whatsapp

import ayx.whatsapp.core.AyxMotion

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

private data class DustParticle(
    val xFrac: Float,
    val yFrac: Float,
    val driftX: Float,
    val driftY: Float,
    val sizeDp: Float,
    val startAt: Float,
    val spinAmp: Float,
    val bright: Boolean,
)

/**
 * Smooth GPU particle-dissolve ("snap dust") animation when a chat message is deleted.
 * Zero wrapper/allocation overhead while [deleting] is false.
 */
@Composable
fun AyxDeleteDustBox(
    deleting: Boolean,
    tint: Color,
    fromMe: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    if (!deleting) {
        content()
        return
    }
    val ctx = LocalContext.current
    val reduce = AyxMotion.isReducedMotion(ctx)
    val progress = remember { Animatable(0f) }
    val particles = remember {
        val rng = Random(System.nanoTime())
        List(56) {
            val bias = if (fromMe) rng.nextFloat() * 0.52f + 0.44f else rng.nextFloat() * 0.54f + 0.04f
            DustParticle(
                xFrac = bias.coerceIn(0.05f, 0.95f),
                yFrac = 0.14f + rng.nextFloat() * 0.72f,
                driftX = (if (fromMe) -1f else 1f) * (28f + rng.nextFloat() * 88f) + (rng.nextFloat() - 0.5f) * 28f,
                driftY = -(18f + rng.nextFloat() * 58f) + (rng.nextFloat() - 0.5f) * 22f,
                sizeDp = 1.8f + rng.nextFloat() * 3.0f,
                startAt = rng.nextFloat() * 0.34f,
                spinAmp = 4f + rng.nextFloat() * 14f,
                bright = rng.nextFloat() < 0.36f,
            )
        }
    }

    LaunchedEffect(Unit) {
        if (reduce) {
            progress.snapTo(1f)
        } else {
            progress.animateTo(
                targetValue = 1f,
                animationSpec = tween(420, easing = CubicBezierEasing(0.22f, 0f, 0.36f, 1f)),
            )
        }
    }

    Box(
        modifier
            .fillMaxWidth()
            .layout { measurable, constraints ->
                val placeable = measurable.measure(constraints)
                val p = progress.value
                // Collapse height smoothly only during the final 30% so neighbors glide up cleanly.
                val collapse = ((p - 0.68f) / 0.32f).coerceIn(0f, 1f)
                val h = (placeable.height * (1f - collapse * collapse)).roundToInt().coerceAtLeast(0)
                layout(placeable.width, h) {
                    placeable.placeRelative(0, 0)
                }
            },
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    val p = progress.value
                    val fade = ((p - 0.04f) / 0.56f).coerceIn(0f, 1f)
                    alpha = (1f - fade).coerceIn(0f, 1f)
                    val sc = 1f - 0.06f * fade
                    scaleX = sc
                    scaleY = sc
                    translationX = (if (fromMe) -10f else 10f) * fade * density
                },
        ) {
            content()
        }
        if (!reduce) {
            Canvas(Modifier.matchParentSize()) {
                val p = progress.value
                if (p <= 0.01f || p >= 0.99f) return@Canvas
                val w = size.width
                val h = size.height.coerceAtLeast(1f)
                val baseColor = tint
                val shimmer = Color.White
                for (pt in particles) {
                    val local = ((p - pt.startAt) / (1f - pt.startAt)).coerceIn(0f, 1f)
                    if (local <= 0f || local >= 1f) continue
                    val eased = 1f - (1f - local) * (1f - local)
                    val cx = w * pt.xFrac + pt.driftX * density * eased + sin(local * PI * 2.0).toFloat() * pt.spinAmp
                    val cy = h * pt.yFrac + pt.driftY * density * eased + cos(local * PI * 1.5).toFloat() * (pt.spinAmp * 0.4f)
                    val a = (1f - local).let { it * it } * 0.92f
                    val r = pt.sizeDp * density * (1f - 0.48f * local)
                    if (r > 0.4f && a > 0.02f) {
                        drawCircle(
                            color = (if (pt.bright) shimmer else baseColor).copy(alpha = a),
                            radius = r,
                            center = Offset(cx, cy),
                        )
                    }
                }
            }
        }
    }
}
