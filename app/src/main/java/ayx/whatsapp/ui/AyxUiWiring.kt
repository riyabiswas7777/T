package ayx.whatsapp.ui

import ayx.whatsapp.AyxAnim
import ayx.whatsapp.AyxMotion
import ayx.whatsapp.LookFeelStore
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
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
    content: @Composable (T) -> Unit,
) {
    val style = UiAnimationSettings.animationStyle.value
    val disabled = LookFeelStore.disableAnimations.value
    AnimatedContent(
        targetState = targetState,
        transitionSpec = {
            val base = if (disabled || instantWhenTarget(targetState) || instantWhen(initialState, targetState)) EnterTransition.None togetherWith ExitTransition.None
            else ayxTransitionFor(if (isChat) AnimationStyle.FADE else style)
            base.using(SizeTransform(clip = false) { _, _ -> snap() })
        },
        label = "ayxScreen",
    ) { slotState ->
        content(slotState)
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

private fun ayxTransitionFor(style: AnimationStyle, backwards: Boolean = false): ContentTransform {
    val enterMs = 185
    val exitMs = 135
    val ease = AyxMotion.EaseOutStrong
    return when (style) {
        AnimationStyle.ZOOM, AnimationStyle.MD_FADE_SCALE ->
            (scaleIn(tween(enterMs, easing = ease), initialScale = 0.93f) + fadeIn(tween(enterMs, easing = ease))) togetherWith
                (scaleOut(tween(exitMs, easing = ease), targetScale = 0.96f) + fadeOut(tween(exitMs)))
        AnimationStyle.FADE ->
            fadeIn(tween(165, easing = ease)) togetherWith fadeOut(tween(exitMs))
        AnimationStyle.SLIDE ->
            (slideInHorizontally(tween(enterMs, easing = ease)) { ((if (backwards) -it else it) * 0.28f).toInt() } + fadeIn(tween(enterMs, easing = ease))) togetherWith
                (slideOutHorizontally(tween(exitMs, easing = ease)) { (-it * 0.16f).toInt() } + fadeOut(tween(exitMs)))
        AnimationStyle.SLIDE_UP, AnimationStyle.MD_SLIDE_BOTTOM ->
            (slideInVertically(tween(enterMs, easing = ease)) { (it * 0.18f).toInt() } + fadeIn(tween(enterMs, easing = ease))) togetherWith
                (slideOutVertically(tween(exitMs, easing = ease)) { (it * 0.14f).toInt() } + fadeOut(tween(exitMs)))
        AnimationStyle.SCALE ->
            (scaleIn(tween(enterMs, easing = ease), initialScale = 0.94f) + fadeIn(tween(enterMs, easing = ease))) togetherWith
                (scaleOut(tween(exitMs, easing = ease), targetScale = 0.96f) + fadeOut(tween(exitMs)))
        AnimationStyle.FADE_SLIDE, AnimationStyle.MD_FRAGMENT ->
            (slideInVertically(tween(enterMs, easing = ease)) { (it * 0.14f).toInt() } + fadeIn(tween(enterMs, easing = ease))) togetherWith
                (fadeOut(tween(exitMs)) + slideOutVertically(tween(exitMs, easing = ease)) { (it * 0.14f).toInt() })
        AnimationStyle.MD_SLIDE_END ->
            (slideInHorizontally(tween(enterMs, easing = ease)) { ((if (backwards) -it else it) * 0.25f).toInt() } + fadeIn(tween(enterMs, easing = ease))) togetherWith
                (slideOutHorizontally(tween(exitMs, easing = ease)) { (-it * 0.14f).toInt() } + fadeOut(tween(exitMs)))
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
