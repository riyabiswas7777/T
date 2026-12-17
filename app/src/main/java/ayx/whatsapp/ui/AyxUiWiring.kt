package ayx.whatsapp.ui

import ayx.whatsapp.AyxAnim
import ayx.whatsapp.AyxMotion
import ayx.whatsapp.LookFeelStore
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.snap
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
    // Settings sub-screens always iOS push/pop (owner 2026-12-17),
    // whatever page style is selected; backwards = pop direction.
    iosPushWhen: (T, T) -> Boolean = { _, _ -> false },
    backwardsWhen: (T, T) -> Boolean = { _, _ -> false },
    content: @Composable (T) -> Unit,
) {
    val style = UiAnimationSettings.animationStyle.value
    val disabled = LookFeelStore.disableAnimations.value
    AnimatedContent(
        targetState = targetState,
        transitionSpec = {
            val base = if (disabled || instantWhenTarget(targetState) || instantWhen(initialState, targetState)) EnterTransition.None togetherWith ExitTransition.None
            else if (iosPushWhen(initialState, targetState)) ayxTransitionFor(AnimationStyle.IOS_PUSH, backwards = backwardsWhen(initialState, targetState))
            // Chat switches stay fade-only (see doc above), independent
            // of the chosen page style.
            else if (isChat) fadeIn(tween(165, easing = AyxMotion.EaseOutStrong)) togetherWith fadeOut(tween(135))
            else ayxTransitionFor(style)
            base.using(SizeTransform(clip = false) { _, _ -> snap() })
        },
        label = "ayxScreen",
    ) { slotState ->
        // Ghosting fix (2026-12-17): the outgoing slot used to sit at
        // 55% alpha over the incoming screen (Settings back showed the
        // General screen mixed into the Settings list). Non-chat slots
        // now paint an opaque background so nothing shows through, and
        // the outgoing iOS-push slot blurs/dims/scales like iOS while
        // it exits to alpha 0. Blur radius is read inside graphicsLayer
        // (draw phase only, no per-frame recomposition = 144Hz-safe).
        val exiting = slotState != transition.targetState
        val iosPushSlot = !isChat && !disabled && exiting &&
            (style == AnimationStyle.IOS_PUSH || iosPushWhen(slotState, transition.targetState))
        val exitBlur by animateFloatAsState(
            targetValue = if (iosPushSlot) 12f else 0f,
            animationSpec = tween(300, easing = AyxMotion.EaseOutStrong),
            label = "ayxExitBlur",
        )
        Box(
            Modifier.fillMaxSize()
                .then(if (!isChat) Modifier.background(MaterialTheme.colorScheme.background) else Modifier)
                .graphicsLayer {
                    val r = exitBlur
                    if (r > 0.1f) {
                        val f = (r / 12f).coerceIn(0f, 1f)
                        scaleX = 1f - 0.01f * f
                        scaleY = 1f - 0.01f * f
                        if (android.os.Build.VERSION.SDK_INT >= 31) {
                            renderEffect = BlurEffect(r, r, TileMode.Clamp)
                        }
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
    val disabled = LookFeelStore.disableAnimations.value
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
internal fun ayxTransitionFor(style: AnimationStyle, backwards: Boolean = false): ContentTransform {
    val ease = AyxMotion.EaseOutStrong
    val dir = if (backwards) -1 else 1
    return when (style) {
        // Kept original, unchanged.
        AnimationStyle.FADE_SLIDE ->
            (slideInVertically(tween(220, easing = ease)) { (it * 0.18f).toInt() } + fadeIn(tween(220, easing = ease))) togetherWith
                (fadeOut(tween(150)) + slideOutVertically(tween(150, easing = ease)) { (it * 0.18f).toInt() })
        // iOS push: new page slides in from the right over the old,
        // old page parallaxes left at 30% and dims.
        AnimationStyle.IOS_PUSH -> {
            // iOS push/pop: new page full slide, old page 30% parallax
            // + dim + blur (slot graphicsLayer). Deterministic 330ms
            // tween (the old stiffness-340 spring settled in ~500ms+
            // and the exit fade stopped at 0.55 alpha, so the outgoing
            // screen ghosted over the incoming one). Exit now fades
            // 1 -> 0.55 (iOS dim) -> 0: fully gone, guaranteed disposal.
            slideInHorizontally(tween(330, easing = ease)) { dir * it } togetherWith
                (slideOutHorizontally(tween(330, easing = ease)) { -dir * (it * 0.30f).toInt() } +
                    fadeOut(keyframes<Float> {
                        durationMillis = 300
                        0.55f at 180
                        0f at 300
                    }))
        }
        // iOS sheet: new page rises from the bottom, old page scales
        // back slightly and dims, like a presented sheet.
        AnimationStyle.IOS_SHEET ->
            (slideInVertically(tween(300, easing = ease)) { it } + fadeIn(tween(200, easing = ease))) togetherWith
                (scaleOut(tween(300, easing = ease), targetScale = 0.92f) +
                    fadeOut(keyframes<Float> {
                        durationMillis = 300
                        0.6f at 180
                        0f at 300
                    }))
        // Material shared axis X: both pages slide the same direction
        // with a fade, incoming from the right.
        AnimationStyle.MATERIAL_SHARED_X ->
            (slideInHorizontally(tween(260, easing = ease)) { dir * (it * 0.22f).toInt() } +
                fadeIn(tween(210, easing = ease))) togetherWith
                (slideOutHorizontally(tween(260, easing = ease)) { -dir * (it * 0.22f).toInt() } +
                    fadeOut(tween(150, easing = ease)))
        // Material shared axis Y: same, vertical.
        AnimationStyle.MATERIAL_SHARED_Y ->
            (slideInVertically(tween(260, easing = ease)) { dir * (it * 0.16f).toInt() } +
                fadeIn(tween(210, easing = ease))) togetherWith
                (slideOutVertically(tween(260, easing = ease)) { -dir * (it * 0.16f).toInt() } +
                    fadeOut(tween(150, easing = ease)))
        // Material fade through: old fades out first, new fades in
        // with a soft 0.92 -> 1 scale.
        AnimationStyle.MATERIAL_FADE_THROUGH ->
            (fadeIn(tween(200, delayMillis = 60, easing = ease)) +
                scaleIn(tween(260, delayMillis = 60, easing = ease), initialScale = 0.92f)) togetherWith
                fadeOut(tween(120, easing = ease))
        // Material container transform feel: grow from 0.85 with fade,
        // old shrinks away under it.
        AnimationStyle.MATERIAL_CONTAINER ->
            (scaleIn(tween(280, easing = ease), initialScale = 0.85f) +
                fadeIn(tween(240, easing = ease))) togetherWith
                (scaleOut(tween(240, easing = ease), targetScale = 1.06f) +
                    fadeOut(tween(180, easing = ease)))
        // Spring pop: critically-soft spring scale, tiny overshoot.
        AnimationStyle.SPRING_POP ->
            (scaleIn(AyxMotion.bounce(), initialScale = 0.88f) +
                fadeIn(tween(160, easing = ease))) togetherWith
                (scaleOut(tween(150, easing = ease), targetScale = 0.94f) +
                    fadeOut(tween(130, easing = ease)))
        // Elastic slide: spring slide-up that settles, fade alongside.
        AnimationStyle.ELASTIC_SLIDE ->
            (slideInVertically(AyxMotion.settle()) { (it * 0.35f).toInt() } +
                fadeIn(tween(180, easing = ease))) togetherWith
                (slideOutVertically(tween(170, easing = ease)) { (it * 0.18f).toInt() } +
                    fadeOut(tween(140, easing = ease)))
        AnimationStyle.NONE -> EnterTransition.None togetherWith ExitTransition.None
    }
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
