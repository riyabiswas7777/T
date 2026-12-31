package ayx.whatsapp.ui

import ayx.whatsapp.core.AyxAnim
import ayx.whatsapp.core.AyxMotion
import ayx.whatsapp.core.AyxUiMotionState
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.animation.core.CubicBezierEasing

/**
 * Wiring for the Settings → User Interface options.
 *
 * BUG (fixed here): the settings screen + helpers existed, but NOTHING read
 * them — prefs changed, the UI never did. Every screen switch, list item
 * and glass surface below reads [UiAnimationSettings] live, so toggling a
 * setting visibly changes the UI immediately.
 *
 * - Page transitions: [AyxAnimatedScreen] wraps the main content and picks
 *   its transition from the saved [AnimationStyle] (Zoom / Fade / Slide /
 *   None). Zoom = scale 0.95 → 1.0 over 300ms + fade, FastOutSlowIn.
 * - Motion blur: APPROXIMATION — a RenderEffect blur whose radius is at max
 *   when the transition starts and decays to 0 over ~300ms. This is a
 *   visual approximation, not true optical motion blur.
 * - Frosted glass: [ayxGlassAlpha] lowers a glass surface's alpha when the
 *   Material Blur toggle applies to that element, so the frosted look
 *   appears/disappears with the toggle.
 * - Scroll fade-in: [AyxFadeInListItem] renders content directly when
 *   scroll animation is OFF, else delegates to [AyxFadeInItem].
 */

/** Glass-surface alpha: lower (more frosted) when blur applies to [element]. */
fun ayxGlassAlpha(baseAlpha: Float, element: BlurElement): Float =
    if (UiAnimationSettings.blurAppliesTo(element)) (baseAlpha - 0.30f).coerceAtLeast(0.45f)
    else baseAlpha

/** Menu container alpha: more translucent when blur applies to Menus. */
fun ayxMenuAlpha(baseAlpha: Float = 1f): Float =
    if (UiAnimationSettings.blurAppliesTo(BlurElement.MENUS)) (baseAlpha - 0.22f).coerceAtLeast(0.6f)
    else baseAlpha

/** Dialog container alpha: more translucent when blur applies to Dialogs. */
fun ayxDialogAlpha(baseAlpha: Float = 1f): Float =
    if (UiAnimationSettings.blurAppliesTo(BlurElement.DIALOGS)) (baseAlpha - 0.18f).coerceAtLeast(0.65f)
    else baseAlpha

/**
 * Wraps a whole screen switch with the saved page-transition animation.
 *
 * @param screenKey changes whenever the visible screen changes
 * (e.g. "chats|<openChat>|<settingsPage>") so every navigation animates.
 * @param isChat true for full-screen chat content: chat switches ALWAYS
 * use fade-only (no scale, no motion blur). AnimatedContent lays old +
 * new content out together during a scale transition, so a Zoom switch
 * between two chats showed both composers/bubbles overlapped and the
 * input field's old text ghosting over the new chat ("garbled leftover
 * text"). Fade-only keeps exactly one chat visible at a time.
 */
/**
 * State-driven variant: the content lambda receives the state OF ITS OWN
 * animation slot, not whatever the caller's live variable holds right now.
 *
 * This matters because AnimatedContent composes the outgoing AND incoming
 * slots at the same time during a transition. A caller whose content reads
 * a captured live variable (e.g. `storyView`) renders the SAME new content
 * in both slots — for the status viewer that meant two viewers (two video
 * players) stacked during every open, the hidden one ghosting/playing
 * behind the visible one. Callers whose content depends on per-state data
 * must use this variant; purely static content can keep the simple one.
 */
@Composable
fun <T> AyxAnimatedScreen(
    targetState: T,
    isChat: Boolean = false,
    instantWhenTarget: (T) -> Boolean = { false },
    instantWhen: (T, T) -> Boolean = { _, _ -> false },
    backwardsWhen: (T, T) -> Boolean = { _, _ -> false },
    content: @Composable (T) -> Unit,
) {
    val style = UiAnimationSettings.animationStyle.value
    val disabled = AyxUiMotionState.disableAnimations.value
    AnimatedContent(
        targetState = targetState,
        transitionSpec = {
            // ONE engine har surface ke liye (owner 2026-12-17):
            // jo style select, wahi chat/group/status/media/settings
            // sab me, forward aur back dono direction me. Pehle chat
            // fade-only, settings forced iOS, back forward-animation
            // chalata tha — mismatch + ghosting wahi se tha.
            val base = if (disabled || instantWhenTarget(targetState) || instantWhen(initialState, targetState))
                EnterTransition.None togetherWith ExitTransition.None
            else ayxTransitionFor(style, backwards = backwardsWhen(initialState, targetState))
            // clip=true: sliding page apne bounds ke bahar paint nahi
            // karegi (preview/settings overlap ka ek root yahi tha).
            base.using(SizeTransform(clip = true) { _, _ -> snap() })
        },
        label = "ayxScreen",
    ) { slotState ->
        // Ghosting fix dono taraf se (2026-12-17): har slot ke peeche
        // opaque base + clipToBounds (transparent/glass screen ke
        // through outgoing page ghost nahi), aur outgoing iOS-push
        // slot blur/dim/scale ke sath alpha 0 tak exit. Blur radius
        // graphicsLayer me read (draw phase, recomposition nahi).
        val exiting = slotState != targetState
        // Avoid expensive per-frame full-screen Gaussian blur on exiting screens
        // during Back/push (was stalling mid-slide on 120Hz devices). Use lightweight
        // hardware-composited dim/micro-scale instead (Material 3 / Voyager pattern).
        val dimAlpha by animateFloatAsState(
            targetValue = if (!disabled && exiting) 0.22f else 0f,
            animationSpec = tween(180, easing = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)),
            label = "ayxExitDim",
        )
        Box(
            Modifier.fillMaxSize().clipToBounds()
                .background(MaterialTheme.colorScheme.background)
                .graphicsLayer {
                    if (exiting && !disabled) {
                        alpha = (1f - dimAlpha).coerceIn(0f, 1f)
                    }
                }
        ) {
            content(slotState)
        }
    }
}

@Composable
fun AyxAnimatedScreen(
    screenKey: Any,
    isChat: Boolean = false,
    instantWhenTarget: (Any) -> Boolean = { false },
    content: @Composable () -> Unit,
) {
    AyxAnimatedScreen(targetState = screenKey, isChat = isChat, instantWhenTarget = instantWhenTarget) { content() }
}

/** Only the incoming status animates. The outgoing player is disposed immediately. */
@Composable
internal fun StatusPageTransition(itemKey: Any, direction: Int, content: @Composable () -> Unit) {
    val style = UiAnimationSettings.animationStyle.value
    val disabled = AyxUiMotionState.disableAnimations.value
    androidx.compose.runtime.key(itemKey) {
        val visible = remember {
            androidx.compose.animation.core.MutableTransitionState(disabled || direction == 0)
                .apply { targetState = true }
        }
        val enterTransition = if (disabled) {
            EnterTransition.None
        } else if (direction != 0) {
            // Directional left/right swipe across users always uses a snappy GPU slide + fade
            slideInHorizontally(tween(185, easing = AyxMotion.EaseOutStrong)) { (direction * it * 0.36f).toInt() } +
                fadeIn(tween(155, easing = AyxMotion.EaseOutStrong))
        } else {
            ayxTransitionFor(style, backwards = false).targetContentEnter
        }
        androidx.compose.animation.AnimatedVisibility(
            visibleState = visible,
            enter = enterTransition,
            exit = ExitTransition.None,
        ) { content() }
    }
}

/**
 * Original smooth transitions (owner 2026-12-17): Fade+Slide is the
 * kept original; the rest are iOS / Material-pattern transitions
 * written from scratch — spring physics where the pattern is
 * springy, strong ease-out curves elsewhere, short durations so
 * nothing feels laggy. Also drives the Animation Style preview.
 */
internal enum class AyxAxis { NONE, X, Y }

internal data class AyxAnimRecipe(
    val axis: AyxAxis,
    val enterFrac: Float,
    val exitFrac: Float,
    val enterScale: Float = 1f,
    val exitScale: Float = 1f,
    val fadeEnter: Boolean = true,
    val fadeExit: Boolean = true,
    val enterDelayMs: Int = 0,
    val exitDurMs: Int = 0,
    val ease: CubicBezierEasing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f),
    val overlayCover: Boolean = false,
)

private val EASE_IOS = CubicBezierEasing(0.05f, 0.70f, 0.10f, 1.0f)
private val EASE_SILK = CubicBezierEasing(0.20f, 0.00f, 0.00f, 1.0f)
private val EASE_VELVET = CubicBezierEasing(0.16f, 1.00f, 0.30f, 1.0f)
private val EASE_AIRY = CubicBezierEasing(0.22f, 0.90f, 0.25f, 1.0f)
private val EASE_BALANCED = CubicBezierEasing(0.20f, 0.00f, 0.00f, 1.0f)
private val EASE_CALM = CubicBezierEasing(0.32f, 0.72f, 0.00f, 1.0f)

internal fun ayxAnimRecipeFor(style: AnimationStyle): AyxAnimRecipe = when (style) {
    // Classic 6
    AnimationStyle.FADE_SLIDE -> AyxAnimRecipe(AyxAxis.Y, 0.14f, -0.10f, ease = AyxMotion.EaseOutStrong, exitDurMs = 160)
    AnimationStyle.IOS_PUSH -> AyxAnimRecipe(AyxAxis.X, 1f, -0.30f, fadeEnter = false, fadeExit = true, ease = EASE_IOS, overlayCover = true)
    AnimationStyle.IOS_SHEET -> AyxAnimRecipe(AyxAxis.Y, 1f, 0f, exitScale = 0.94f, fadeEnter = false, fadeExit = true, ease = EASE_IOS, overlayCover = true)
    AnimationStyle.MATERIAL_SHARED_X -> AyxAnimRecipe(AyxAxis.X, 0.20f, -0.20f, ease = AyxMotion.EaseOutStrong, exitDurMs = 160)
    AnimationStyle.MATERIAL_FADE_THROUGH -> AyxAnimRecipe(AyxAxis.NONE, 0f, 0f, enterScale = 0.96f, enterDelayMs = 70, exitDurMs = 130, ease = AyxMotion.EaseOutStrong)
    AnimationStyle.NONE -> AyxAnimRecipe(AyxAxis.NONE, 0f, 0f, fadeEnter = false, fadeExit = false)
    // Fluid
    AnimationStyle.SILK_GLIDE -> AyxAnimRecipe(AyxAxis.Y, 0.08f, -0.05f, enterScale = 0.985f, ease = EASE_SILK, exitDurMs = 180)
    AnimationStyle.VELVET_FLOW -> AyxAnimRecipe(AyxAxis.X, 0.14f, -0.10f, enterScale = 0.99f, ease = EASE_VELVET, exitDurMs = 200)
    AnimationStyle.AIR_CUSHION -> AyxAnimRecipe(AyxAxis.Y, 0.10f, -0.06f, ease = EASE_AIRY, exitDurMs = 175)
    AnimationStyle.CLOUD_DRIFT -> AyxAnimRecipe(AyxAxis.Y, 0.06f, -0.04f, enterScale = 0.98f, exitScale = 1.01f, ease = EASE_CALM, exitDurMs = 220)
    AnimationStyle.DEW_SETTLE -> AyxAnimRecipe(AyxAxis.Y, 0.05f, 0f, enterScale = 0.97f, ease = EASE_SILK, exitDurMs = 155)
    AnimationStyle.SATIN_SWEEP -> AyxAnimRecipe(AyxAxis.X, 0.28f, -0.14f, ease = EASE_SILK, exitDurMs = 185)
    AnimationStyle.BREEZE_ARC -> AyxAnimRecipe(AyxAxis.X, 0.11f, -0.07f, enterScale = 0.99f, ease = EASE_AIRY, exitDurMs = 165)
    AnimationStyle.MIST_RESOLVE -> AyxAnimRecipe(AyxAxis.Y, 0.07f, -0.03f, enterScale = 0.975f, enterDelayMs = 35, exitDurMs = 170, ease = EASE_CALM)
    AnimationStyle.LUMEN_GLIDE -> AyxAnimRecipe(AyxAxis.X, 0.09f, -0.05f, ease = EASE_BALANCED, exitDurMs = 150)
    // Slide
    AnimationStyle.SOFT_PUSH -> AyxAnimRecipe(AyxAxis.X, 0.65f, -0.22f, ease = EASE_SILK, overlayCover = true)
    AnimationStyle.WHISPER_PARALLAX -> AyxAnimRecipe(AyxAxis.X, 0.85f, -0.18f, fadeEnter = false, ease = EASE_CALM, overlayCover = true)
    AnimationStyle.EDITORIAL_SLIDE -> AyxAnimRecipe(AyxAxis.X, 0.36f, -0.26f, ease = EASE_VELVET, exitDurMs = 220)
    AnimationStyle.RIBBON_PASS -> AyxAnimRecipe(AyxAxis.X, 0.45f, -0.45f, ease = EASE_BALANCED, exitDurMs = 240)
    AnimationStyle.CARD_DECK -> AyxAnimRecipe(AyxAxis.X, 1f, 0f, exitScale = 0.96f, fadeEnter = false, ease = EASE_VELVET, overlayCover = true)
    AnimationStyle.GLIDE_LEFT -> AyxAnimRecipe(AyxAxis.X, 0.12f, -0.12f, ease = EASE_SILK, exitDurMs = 160)
    AnimationStyle.PAN_SMOOTH -> AyxAnimRecipe(AyxAxis.X, 0.55f, -0.35f, fadeEnter = true, ease = EASE_AIRY, exitDurMs = 240)
    AnimationStyle.COAST_SLIDE -> AyxAnimRecipe(AyxAxis.X, 0.32f, -0.16f, ease = EASE_VELVET, exitDurMs = 210)
    // Sheet
    AnimationStyle.SOFT_SHEET -> AyxAnimRecipe(AyxAxis.Y, 0.32f, 0f, exitScale = 0.97f, ease = EASE_SILK, overlayCover = true)
    AnimationStyle.VELVET_DRAPE -> AyxAnimRecipe(AyxAxis.Y, 0.90f, 0f, exitScale = 0.95f, fadeEnter = false, ease = EASE_VELVET, overlayCover = true)
    AnimationStyle.PEEK_RISE -> AyxAnimRecipe(AyxAxis.Y, 0.18f, 0f, ease = EASE_SILK, exitDurMs = 160)
    AnimationStyle.FLOAT_PANEL -> AyxAnimRecipe(AyxAxis.Y, 0.42f, 0f, enterScale = 0.97f, exitScale = 0.95f, ease = EASE_CALM, overlayCover = true)
    AnimationStyle.DROP_CURTAIN -> AyxAnimRecipe(AyxAxis.Y, -0.16f, 0.08f, ease = EASE_CALM, exitDurMs = 175)
    AnimationStyle.CASCADE_RISE -> AyxAnimRecipe(AyxAxis.Y, 0.22f, -0.06f, enterScale = 0.965f, ease = EASE_SILK, exitDurMs = 180)
    AnimationStyle.GLASS_DRAWER -> AyxAnimRecipe(AyxAxis.Y, 0.78f, 0f, exitScale = 0.93f, fadeEnter = false, ease = EASE_IOS, overlayCover = true)
    AnimationStyle.PILLOW_LIFT -> AyxAnimRecipe(AyxAxis.Y, 0.25f, 0.05f, enterScale = 0.985f, ease = EASE_AIRY, exitDurMs = 170)
    // Depth
    AnimationStyle.SOFT_ZOOM -> AyxAnimRecipe(AyxAxis.NONE, 0f, 0f, enterScale = 0.94f, exitScale = 1.03f, ease = EASE_SILK, exitDurMs = 165)
    AnimationStyle.MICRO_ZOOM -> AyxAnimRecipe(AyxAxis.NONE, 0f, 0f, enterScale = 0.97f, exitScale = 1.015f, ease = EASE_BALANCED, exitDurMs = 140)
    AnimationStyle.VELVET_DEPTH -> AyxAnimRecipe(AyxAxis.NONE, 0f, 0f, enterScale = 0.92f, exitScale = 0.96f, ease = EASE_VELVET, exitDurMs = 200)
    AnimationStyle.APERTURE_PULL -> AyxAnimRecipe(AyxAxis.NONE, 0f, 0f, enterScale = 1.04f, exitScale = 0.95f, ease = EASE_VELVET, exitDurMs = 210)
    AnimationStyle.LENS_SETTLE -> AyxAnimRecipe(AyxAxis.NONE, 0f, 0f, enterScale = 1.04f, exitScale = 0.98f, ease = EASE_SILK, exitDurMs = 175)
    AnimationStyle.LAYER_TUCK -> AyxAnimRecipe(AyxAxis.NONE, 0f, 0f, enterScale = 0.98f, exitScale = 0.95f, ease = EASE_CALM, exitDurMs = 190)
    AnimationStyle.ZEN_RECEDE -> AyxAnimRecipe(AyxAxis.NONE, 0f, 0f, enterScale = 0.95f, exitScale = 0.93f, enterDelayMs = 40, ease = EASE_CALM, exitDurMs = 190)
    AnimationStyle.FOCUS_BLOOM -> AyxAnimRecipe(AyxAxis.NONE, 0f, 0f, enterScale = 0.90f, exitScale = 1.02f, ease = EASE_AIRY, exitDurMs = 160)
    AnimationStyle.PARALLAX_DEPTH -> AyxAnimRecipe(AyxAxis.X, 0.24f, -0.14f, enterScale = 0.98f, exitScale = 0.95f, ease = EASE_IOS, overlayCover = true)
    AnimationStyle.STAGE_ZOOM -> AyxAnimRecipe(AyxAxis.Y, 0.05f, 0f, enterScale = 0.93f, exitScale = 0.96f, ease = EASE_BALANCED, exitDurMs = 190)
    // Fade
    AnimationStyle.PURE_CROSSFADE -> AyxAnimRecipe(AyxAxis.NONE, 0f, 0f, ease = EASE_SILK, exitDurMs = 220)
    AnimationStyle.SILK_DISSOLVE -> AyxAnimRecipe(AyxAxis.NONE, 0f, 0f, ease = EASE_VELVET, exitDurMs = 280)
    AnimationStyle.FROST_FADE -> AyxAnimRecipe(AyxAxis.NONE, 0f, 0f, enterScale = 0.985f, exitScale = 0.985f, ease = EASE_CALM, exitDurMs = 220)
    AnimationStyle.TWILIGHT_FADE -> AyxAnimRecipe(AyxAxis.NONE, 0f, 0f, enterDelayMs = 30, ease = EASE_VELVET, exitDurMs = 210)
    AnimationStyle.WHISPER_FADE -> AyxAnimRecipe(AyxAxis.NONE, 0f, 0f, ease = EASE_AIRY, exitDurMs = 160)
    AnimationStyle.HORIZON_FADE -> AyxAnimRecipe(AyxAxis.X, 0.04f, -0.04f, ease = EASE_SILK, exitDurMs = 180)
    AnimationStyle.PILLOW_FADE -> AyxAnimRecipe(AyxAxis.Y, 0.04f, -0.02f, ease = EASE_AIRY, exitDurMs = 175)
    AnimationStyle.MIRROR_FADE -> AyxAnimRecipe(AyxAxis.NONE, 0f, 0f, enterDelayMs = 65, ease = EASE_BALANCED, exitDurMs = 130)
    AnimationStyle.AURA_FADE -> AyxAnimRecipe(AyxAxis.NONE, 0f, 0f, enterScale = 0.975f, exitScale = 1.015f, ease = EASE_CALM, exitDurMs = 200)
    // Minimal
    AnimationStyle.SNAP_FADE -> AyxAnimRecipe(AyxAxis.NONE, 0f, 0f, ease = EASE_BALANCED, exitDurMs = 110)
    AnimationStyle.QUICK_SLIDE -> AyxAnimRecipe(AyxAxis.X, 0.10f, -0.08f, ease = EASE_BALANCED, exitDurMs = 120)
    AnimationStyle.MICRO_LIFT -> AyxAnimRecipe(AyxAxis.Y, 0.06f, -0.04f, ease = EASE_BALANCED, exitDurMs = 120)
    AnimationStyle.SWIFT_PUSH -> AyxAnimRecipe(AyxAxis.X, 0.40f, -0.16f, ease = EASE_SILK, exitDurMs = 150)
    AnimationStyle.FEATHER_CUT -> AyxAnimRecipe(AyxAxis.NONE, 0f, 0f, ease = EASE_AIRY, exitDurMs = 90)
    AnimationStyle.CALM_STEP -> AyxAnimRecipe(AyxAxis.Y, 0.03f, 0f, ease = EASE_CALM, exitDurMs = 130)
}

/**
 * Page movement spec: critically-damped spring (smooth, no overshoot,
 * no hard stop) whose stiffness is derived from the style's duration,
 * so every selected Animation Style keeps its own pace/feel while
 * forward AND back glide on spring physics. Stiffness is bounded so
 * outgoing heavy screens still settle + dispose promptly (zero
 * back-lag). Styles with an enter delay keep their tween (springs
 * have no delay); fade stays on the style's easing curve.
 */
private fun <T> ayxPageSpring(durMs: Int, delayMs: Int, ease: CubicBezierEasing): FiniteAnimationSpec<T> =
    if (delayMs > 0) {
        tween(durMs, delayMillis = delayMs, easing = ease)
    } else {
        val omega = 6600f / durMs.coerceAtLeast(80)
        spring(dampingRatio = 1f, stiffness = (omega * omega).coerceIn(350f, 2600f))
    }

/**
 * Curated smooth & soft transitions (56 presets).
 * Slide/scale on bounded springs (above), fade on finite tweens.
 */
internal fun ayxTransitionFor(style: AnimationStyle, backwards: Boolean = false): ContentTransform {
    if (style == AnimationStyle.NONE || style.durationMs <= 0) {
        return ContentTransform(EnterTransition.None, ExitTransition.None, 0f)
    }
    val rec = ayxAnimRecipeFor(style)
    val rawDur = style.durationMs
    val dur = if (backwards) (rawDur * 0.76f).toInt().coerceIn(110, 240) else rawDur.coerceAtMost(290)
    val exitDur = if (rec.exitDurMs > 0) minOf(rec.exitDurMs, dur) else (dur * 0.78f).toInt().coerceIn(90, 220)
    val dir = if (backwards) -1 else 1
    val z = if (backwards) -1f else 1f
    val ease = rec.ease
    // Movement (slide/scale) on spring, fade on the style curve.
    val enterMove = ayxPageSpring<androidx.compose.ui.unit.IntOffset>(dur, rec.enterDelayMs, ease)
    val enterScaleSpec = ayxPageSpring<Float>(dur, rec.enterDelayMs, ease)
    val exitMove = ayxPageSpring<androidx.compose.ui.unit.IntOffset>(exitDur, 0, ease)
    val exitScaleSpec = ayxPageSpring<Float>(exitDur, 0, ease)
    val backMove = ayxPageSpring<androidx.compose.ui.unit.IntOffset>(dur, 0, ease)
    val backScaleSpec = ayxPageSpring<Float>(dur, 0, ease)

    if (rec.overlayCover && backwards) {
        var enter: EnterTransition = when (rec.axis) {
            AyxAxis.X -> slideInHorizontally(backMove) { (rec.exitFrac * it).toInt() }
            AyxAxis.Y -> slideInVertically(backMove) { (rec.exitFrac * it).toInt() }
            AyxAxis.NONE -> EnterTransition.None
        }
        if (rec.exitScale != 1f) enter += scaleIn(backScaleSpec, initialScale = rec.exitScale)
        if (rec.fadeExit) enter += fadeIn(tween(dur, easing = ease), initialAlpha = 0.58f)
        if (enter == EnterTransition.None) enter = fadeIn(tween(dur, easing = ease))

        var exit: ExitTransition = when (rec.axis) {
            AyxAxis.X -> slideOutHorizontally(backMove) { (rec.enterFrac * it).toInt() }
            AyxAxis.Y -> slideOutVertically(backMove) { (rec.enterFrac * it).toInt() }
            AyxAxis.NONE -> ExitTransition.None
        }
        if (rec.enterScale != 1f) exit += scaleOut(backScaleSpec, targetScale = rec.enterScale)
        if (rec.fadeEnter) exit += fadeOut(tween(dur, easing = ease))
        if (exit == ExitTransition.None) exit = fadeOut(tween(dur, easing = ease))
        return ContentTransform(enter, exit, z)
    }

    var enter: EnterTransition = when (rec.axis) {
        AyxAxis.X -> slideInHorizontally(enterMove) { (dir * rec.enterFrac * it).toInt() }
        AyxAxis.Y -> slideInVertically(enterMove) { (dir * rec.enterFrac * it).toInt() }
        AyxAxis.NONE -> EnterTransition.None
    }
    if (rec.enterScale != 1f) {
        enter += scaleIn(enterScaleSpec, initialScale = rec.enterScale)
    }
    if (rec.fadeEnter || enter == EnterTransition.None) {
        enter += fadeIn(tween(dur, delayMillis = rec.enterDelayMs, easing = ease))
    }

    var exit: ExitTransition = when (rec.axis) {
        AyxAxis.X -> slideOutHorizontally(exitMove) { (dir * rec.exitFrac * it).toInt() }
        AyxAxis.Y -> slideOutVertically(exitMove) { (dir * rec.exitFrac * it).toInt() }
        AyxAxis.NONE -> ExitTransition.None
    }
    if (rec.exitScale != 1f) {
        exit += scaleOut(exitScaleSpec, targetScale = rec.exitScale)
    }
    if (rec.overlayCover && rec.fadeExit) {
        exit += fadeOut(keyframes {
            durationMillis = exitDur
            0.58f at (exitDur * 0.6f).toInt().coerceAtLeast(1)
            0f at exitDur
        })
    } else if (rec.fadeExit || exit == ExitTransition.None) {
        exit += fadeOut(tween(exitDur, easing = ease))
    }
    return ContentTransform(enter, exit, z)
}

/**
 * List-item wrapper: fade-in + slide-up on first appearance when scroll
 * animation is ON, plain content when OFF. Use for chat-list rows and
 * message bubbles so the Scroll Animation toggle visibly changes lists.
 */
@Composable
fun AyxFadeInListItem(
    key: Any,
    index: Int = 0,
    delayMs: Int = 0,
    content: @Composable () -> Unit,
) {
    if (UiAnimationSettings.scrollAnimationEnabled.value) {
        AyxFadeInItem(key = key, index = index, delayMs = delayMs, content = content)
    } else {
        content()
    }
}
