package ayx.whatsapp.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import ayx.whatsapp.core.AyxMotion
import ayx.whatsapp.core.AyxUiMotionState

/**
 * Global button/row press feedback, driven by the Animation Style the
 * user selected in Settings (owner order: jo style select ho wahi
 * transition/button/back par lage).
 *
 * Installed once as LocalIndication in WhatsAyxTheme, so every
 * clickable / Button / IconButton / row that does not pass its own
 * indication gets the same smooth press: press-down eases with the
 * selected style's own curve + duration, release springs back
 * (AyxMotion.settle). Draw-phase only (scale/translate/alpha around
 * the centre): no recomposition, no relayout, no ripple, no blur —
 * motion blur setting is untouched (default OFF stays OFF).
 *
 * Style mapping (category of the selected AnimationStyle):
 * - NONE / animations disabled: no movement at all.
 * - DEPTH: deeper scale (0.95), the zoom family.
 * - SHEET: scale + tiny downward settle, like a sheet being pressed.
 * - SLIDE: scale + tiny leftward nudge, push direction.
 * - FADE: barely-there scale + alpha dip, dissolve family.
 * - FLUID / MINIMAL: classic 0.97 / 0.985 press scale; MINIMAL is
 *   also the fastest, matching its short transition durations.
 */
internal data class AyxPressRecipe(
    val scale: Float,
    val alpha: Float = 1f,
    val translateXFrac: Float = 0f,
    val translateYFrac: Float = 0f,
    val pressMs: Int = AyxMotion.PRESS_MS,
    val enabled: Boolean = true,
)

internal fun ayxPressRecipeFor(style: AnimationStyle): AyxPressRecipe {
    if (style == AnimationStyle.NONE || style.durationMs <= 0) {
        return AyxPressRecipe(scale = 1f, pressMs = 0, enabled = false)
    }
    // Press-in stays snappy (70-140ms) whatever the page duration is,
    // but longer/silkier styles still press a touch slower.
    val ms = (style.durationMs * 0.45f).toInt().coerceIn(70, 140)
    return when (style.category) {
        AnimCategory.DEPTH -> AyxPressRecipe(scale = 0.95f, pressMs = ms)
        AnimCategory.SHEET -> AyxPressRecipe(scale = 0.97f, translateYFrac = 0.012f, pressMs = ms)
        AnimCategory.SLIDE -> AyxPressRecipe(scale = 0.97f, translateXFrac = -0.008f, pressMs = ms)
        AnimCategory.FADE -> AyxPressRecipe(scale = 0.99f, alpha = 0.82f, pressMs = ms)
        AnimCategory.MINIMAL -> AyxPressRecipe(scale = 0.985f, pressMs = ms.coerceAtMost(90))
        else -> AyxPressRecipe(scale = 0.97f, pressMs = ms) // FLUID / ALL
    }
}

/**
 * Mirror the selected style into core motion state so ayxPress /
 * ayxPressClick / FABs (core package, cannot import ui) follow the
 * same style as this indication. Called from WhatsAyxTheme.
 */
fun ayxSyncPressStyle(style: AnimationStyle) {
    val rec = ayxPressRecipeFor(style)
    AyxUiMotionState.pressEnabled.value = rec.enabled
    AyxUiMotionState.pressScale.floatValue = rec.scale
    AyxUiMotionState.pressAlpha.floatValue = rec.alpha
    AyxUiMotionState.pressMs.intValue = rec.pressMs
}

/**
 * IndicationNodeFactory (foundation 1.7) — the old
 * IndicationInstance/rememberUpdatedInstance API is deprecated.
 * One node per clickable; press state comes from PressInteraction,
 * progress is an Animatable driven on the node coroutineScope:
 * press-down eases with the selected style's curve + duration,
 * release springs back (AyxMotion.settle). Recipe is read live in
 * draw, so changing Animation Style in Settings applies at once.
 */
object AyxPressIndication : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode =
        AyxPressNode(interactionSource)

    override fun equals(other: Any?): Boolean = other === this
    override fun hashCode(): Int = System.identityHashCode(this)
}

private class AyxPressNode(
    private val interactionSource: InteractionSource,
) : Modifier.Node(), DrawModifierNode {
    private val progress = Animatable(0f)
    private var animJob: Job? = null
    private var pressCount = 0

    private fun currentRecipe(): AyxPressRecipe =
        if (AyxUiMotionState.disableAnimations.value) {
            AyxPressRecipe(scale = 1f, pressMs = 0, enabled = false)
        } else {
            ayxPressRecipeFor(UiAnimationSettings.animationStyle.value)
        }

    override fun onAttach() {
        coroutineScope.launch {
            interactionSource.interactions.collect { interaction ->
                when (interaction) {
                    is PressInteraction.Press -> {
                        pressCount++
                        val rec = currentRecipe()
                        if (rec.enabled) {
                            animJob?.cancel()
                            val style = UiAnimationSettings.animationStyle.value
                            animJob = coroutineScope.launch {
                                progress.animateTo(
                                    1f,
                                    tween(rec.pressMs.coerceAtLeast(1), easing = ayxAnimRecipeFor(style).ease),
                                )
                            }
                        }
                    }
                    is PressInteraction.Release -> onPressEnd()
                    is PressInteraction.Cancel -> onPressEnd()
                }
            }
        }
    }

    private fun onPressEnd() {
        if (pressCount > 0) pressCount--
        if (pressCount > 0) return
        animJob?.cancel()
        animJob = coroutineScope.launch {
            // Release always springs back smooth, never a hard cut.
            progress.animateTo(0f, AyxMotion.settle())
        }
    }

    override fun ContentDrawScope.draw() {
        val rec = currentRecipe()
        val p = progress.value
        if (!rec.enabled || p <= 0.001f) {
            drawContent()
            return
        }
        val s = 1f - (1f - rec.scale) * p
        val tx = rec.translateXFrac * size.width * p
        val ty = rec.translateYFrac * size.height * p
        val a = 1f - (1f - rec.alpha) * p
        // withTransform's lambda receiver is DrawScope, not
        // ContentDrawScope — drawContent() must go through this@draw.
        withTransform({
            translate(tx, ty)
            scale(s, s, center)
        }) {
            if (a >= 0.999f) {
                this@draw.drawContent()
            } else {
                val paint = Paint().apply { alpha = a }
                drawContext.canvas.saveLayer(Rect(0f, 0f, size.width, size.height), paint)
                this@draw.drawContent()
                drawContext.canvas.restore()
            }
        }
    }
}
