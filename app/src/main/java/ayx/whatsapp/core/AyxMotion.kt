package ayx.whatsapp.core

import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext

/**
 * v308: motion tokens + iOS-style press feedback (Emil Kowalski / Apple
 * fluid-interface rules translated to Compose). Rules: strong ease-out (never
 * ease-in) for UI, press 100-160ms, UI motion < 300ms, exit faster than enter,
 * springs for anything a finger touches, respond on press-down (not release).
 */
object AyxMotion {
    val EaseOutStrong = CubicBezierEasing(0.23f, 1f, 0.32f, 1f)
    val EaseInOutStrong = CubicBezierEasing(0.77f, 0f, 0.175f, 1f)
    const val PRESS_MS = 120
    const val CHIP_MS = 160
    const val MENU_MS = 200
    const val SHEET_MS = 280
    const val EXIT_MS = 140

    /** Default touch settle: critically damped, no overshoot. */
    fun <T> settle() = spring<T>(dampingRatio = 1f, stiffness = Spring.StiffnessMedium)
    /** Only after a flick/throw (momentum): a little bounce. */
    fun <T> bounce() = spring<T>(dampingRatio = 0.8f, stiffness = Spring.StiffnessMedium)

    @Volatile private var cachedReducedMotion: Boolean? = null
    fun isReducedMotion(ctx: android.content.Context): Boolean {
        cachedReducedMotion?.let { return it }
        val r = runCatching {
            Settings.Global.getFloat(ctx.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
        }.getOrDefault(false)
        cachedReducedMotion = r
        return r
    }
    fun refreshReducedMotion(ctx: android.content.Context) {
        cachedReducedMotion = null
        isReducedMotion(ctx)
    }
}

/**
 * Press feedback: scales to [pressedScale] the instant the finger goes down
 * (120ms strong ease-out), springs back on release. Only graphicsLayer is
 * touched (no recomposition, no relayout). Honors "remove animations".
 * NOTE: graphicsLayer scales what comes AFTER it in the chain, so place this
 * BEFORE background/padding modifiers you want to scale with the press.
 */
fun Modifier.ayxPress(
    source: MutableInteractionSource,
    pressedScale: Float = 0.97f,
    pressedAlpha: Float = 1f,
): Modifier = composed {
    val ctx = LocalContext.current
    val reduced = AyxMotion.isReducedMotion(ctx) || AyxUiMotionState.disableAnimations.value ||
        !AyxUiMotionState.pressEnabled.value
    if (reduced) return@composed this
    // Selected Animation Style drives press too (mirrored into
    // AyxUiMotionState by the theme). An explicit non-default scale /
    // alpha from the caller (e.g. FAB 0.92/0.95) still wins; the
    // style's press duration always applies. Release springs back.
    val styleScale = AyxUiMotionState.pressScale.floatValue
    val styleAlpha = AyxUiMotionState.pressAlpha.floatValue
    val styleMs = AyxUiMotionState.pressMs.intValue.coerceIn(1, 200)
    val effScale = if (pressedScale == 0.97f) styleScale else pressedScale
    val effAlpha = if (pressedAlpha >= 0.999f) styleAlpha else pressedAlpha
    val pressed by source.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (pressed) effScale else 1f,
        animationSpec = if (pressed) tween(styleMs, easing = AyxMotion.EaseOutStrong) else AyxMotion.settle(),
        label = "ayxPressScale",
    )
    if (effAlpha >= 0.999f) {
        graphicsLayer { scaleX = pressScale; scaleY = pressScale }
    } else {
        val pressAlpha by animateFloatAsState(
            targetValue = if (pressed) effAlpha else 1f,
            animationSpec = if (pressed) tween(styleMs, easing = AyxMotion.EaseOutStrong) else AyxMotion.settle(),
            label = "ayxPressAlpha",
        )
        graphicsLayer { scaleX = pressScale; scaleY = pressScale; alpha = pressAlpha }
    }
}

/** iOS-style clickable: no ripple, press-down scale, optional long-click. */
@OptIn(ExperimentalFoundationApi::class)
fun Modifier.ayxPressClick(
    pressedScale: Float = 0.97f,
    pressedAlpha: Float = 1f,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
): Modifier = composed {
    val src = remember { MutableInteractionSource() }
    this.ayxPress(src, pressedScale, pressedAlpha)
        .combinedClickable(interactionSource = src, indication = null, onClick = onClick, onLongClick = onLongClick)
}

/**
 * Tasteful first-appearance motion for chrome/settings surfaces.
 * GraphicsLayer-only (alpha + tiny rise + scale): no relayout, no blur,
 * no delayed visibility. Honors both animation-off settings.
 */
fun Modifier.ayxAppear(
    risePx: Float = 18f,
    initialScale: Float = 0.99f,
    removeLayerWhenDone: Boolean = false,
): Modifier = composed {
    val ctx = LocalContext.current
    val reduced = AyxMotion.isReducedMotion(ctx) || AyxUiMotionState.disableAnimations.value
    if (reduced) return@composed this
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        progress.animateTo(1f, tween(190, easing = AyxMotion.EaseOutStrong))
    }
    // The floating header samples a live blurred backdrop. Keeping it in a
    // permanent graphicsLayer after the appear animation can cache the
    // first (empty/sharp) backdrop draw, unlike the chat header which has
    // no such wrapper. Drop the layer once settled; animation is unchanged.
    val appearDone by remember { derivedStateOf { progress.value >= 0.999f } }
    if (removeLayerWhenDone && appearDone) return@composed this
    graphicsLayer {
        val t = progress.value
        alpha = t
        translationY = (1f - t) * risePx
        val s = initialScale + (1f - initialScale) * t
        scaleX = s
        scaleY = s
    }
}

/** v308: FAB with iOS-style press-down scale (0.92 small / 0.95 regular). */
@androidx.compose.runtime.Composable
fun AyxFab(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    containerColor: androidx.compose.ui.graphics.Color = androidx.compose.material3.FloatingActionButtonDefaults.containerColor,
    contentColor: androidx.compose.ui.graphics.Color = androidx.compose.material3.contentColorFor(containerColor),
    content: @androidx.compose.runtime.Composable () -> Unit,
) {
    val src = remember { MutableInteractionSource() }
    androidx.compose.material3.FloatingActionButton(
        onClick = onClick,
        modifier = modifier.ayxPress(src, 0.95f),
        containerColor = containerColor,
        contentColor = contentColor,
        interactionSource = src,
        content = content,
    )
}

@androidx.compose.runtime.Composable
fun AyxSmallFab(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    containerColor: androidx.compose.ui.graphics.Color = androidx.compose.material3.FloatingActionButtonDefaults.containerColor,
    contentColor: androidx.compose.ui.graphics.Color = androidx.compose.material3.contentColorFor(containerColor),
    content: @androidx.compose.runtime.Composable () -> Unit,
) {
    val src = remember { MutableInteractionSource() }
    androidx.compose.material3.SmallFloatingActionButton(
        onClick = onClick,
        modifier = modifier.ayxPress(src, 0.92f),
        containerColor = containerColor,
        contentColor = contentColor,
        interactionSource = src,
        content = content,
    )
}
