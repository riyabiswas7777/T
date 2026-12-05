package ayx.whatsapp.ui

import ayx.whatsapp.AyxAnim
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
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
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import kotlinx.coroutines.delay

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
    // v268: when true for the incoming target, the switch is instant (no
    // enter/exit animation, no motion blur). Used for returning to the
    // home chat list from Settings/Profile: the full-screen scale+fade
    // ran on every return and the list inside the animating container
    // dropped the first scroll gestures — read as a scroll "lock".
    instantWhenTarget: (T) -> Boolean = { false },
    content: @Composable (T) -> Unit,
) {
    val style = UiAnimationSettings.animationStyle.value
    val motionBlur = UiAnimationSettings.motionBlurEnabled.value && !isChat
    val instant = instantWhenTarget(targetState)
    // Transient motion-blur: max radius at switch, decays to 0 over ~300ms.
    // Skipped for chat screens (see isChat), for non-Zoom styles, and for
    // instant targets (no transition = nothing to blur).
    var blurActive by remember(targetState) { mutableStateOf(motionBlur && style == AnimationStyle.ZOOM && !instant) }
    LaunchedEffect(targetState) {
        if (motionBlur && style == AnimationStyle.ZOOM && !instant) {
            blurActive = true
            delay(300)
            blurActive = false
        } else {
            blurActive = false
        }
    }
    AnimatedContent(
        targetState = targetState,
        transitionSpec = {
            if (instantWhenTarget(targetState)) EnterTransition.None togetherWith ExitTransition.None
            else ayxTransitionFor(if (isChat) AnimationStyle.FADE else style)
        },
        label = "ayxScreen",
    ) { slotState ->
        Box(
            Modifier.then(
                if (blurActive) Modifier.blur(AyxMotionBlurMaxRadius) else Modifier,
            ),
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
    androidx.compose.runtime.key(itemKey) {
        val visible = remember {
            androidx.compose.animation.core.MutableTransitionState(direction == 0 || style == AnimationStyle.NONE)
                .apply { targetState = true }
        }
        androidx.compose.animation.AnimatedVisibility(
            visibleState = visible,
            enter = ayxTransitionFor(style, backwards = direction < 0).targetContentEnter,
            exit = ExitTransition.None,
        ) { content() }
    }
}

private fun ayxTransitionFor(style: AnimationStyle, backwards: Boolean = false): ContentTransform {
    // v309: every style is now one of the COMPLETE_ANIMATION_A2Z.md transitions
    // (200ms standard; fragment transitions 200ms alpha + 250ms translate).
    val d = AyxAnim.DUR
    return when (style) {
        // md m3_motion_fade_enter: scale 0.8 -> 1.0 + fade
        AnimationStyle.ZOOM -> AyxAnim.fadeScaleEnter togetherWith AyxAnim.fadeScaleExit
        // md fade_in / fade_out
        AnimationStyle.FADE -> fadeIn(tween(d)) togetherWith fadeOut(tween(d))
        // md slide_in_end / slide_out_start (translate + alpha)
        AnimationStyle.SLIDE -> (slideInHorizontally(tween(d)) { if (backwards) -it else it } + fadeIn(tween(d))) togetherWith
            (slideOutHorizontally(tween(d)) { -it } + fadeOut(tween(d)))
        // md slide_in_bottom / slide_out_bottom (50%p + alpha)
        AnimationStyle.SLIDE_UP -> AyxAnim.slideBottomEnter togetherWith AyxAnim.slideBottomExit
        // md grow_fade_in_from_bottom-like scale 0.9 -> 1 + fade
        AnimationStyle.SCALE -> (scaleIn(tween(d), initialScale = 0.9f) + fadeIn(tween(d))) togetherWith
            (scaleOut(tween(d), targetScale = 0.9f) + fadeOut(tween(d)))
        // md fade_in_fragments / fade_out_fragments: alpha 200 + translate 250 (40%p in, 60%p out)
        AnimationStyle.FADE_SLIDE -> (slideInVertically(tween(250)) { (it * 0.4f).toInt() } + fadeIn(tween(d))) togetherWith
            (fadeOut(tween(d)) + slideOutVertically(tween(250)) { (it * 0.6f).toInt() })
        AnimationStyle.MD_FADE_SCALE -> AyxAnim.fadeScaleEnter togetherWith AyxAnim.fadeScaleExit
        AnimationStyle.MD_SLIDE_BOTTOM -> AyxAnim.slideBottomEnter togetherWith AyxAnim.slideBottomExit
        AnimationStyle.MD_SLIDE_END -> (slideInHorizontally(tween(d)) { (if (backwards) -it else it) / 2 } + fadeIn(tween(d))) togetherWith
            (slideOutHorizontally(tween(d)) { -it / 2 } + fadeOut(tween(d)))
        AnimationStyle.MD_FRAGMENT -> (slideInVertically(tween(250)) { (it * 0.4f).toInt() } + fadeIn(tween(d))) togetherWith
            (fadeOut(tween(d)) + slideOutVertically(tween(250)) { (it * 0.6f).toInt() })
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
