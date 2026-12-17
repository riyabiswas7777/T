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
    val disabled = LookFeelStore.disableAnimations.value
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
        val iosPushSlot = !disabled && exiting && style == AnimationStyle.IOS_PUSH
        val exitBlur by animateFloatAsState(
            targetValue = if (iosPushSlot) 12f else 0f,
            animationSpec = tween(300, easing = AyxMotion.EaseOutStrong),
            label = "ayxExitBlur",
        )
        Box(
            Modifier.fillMaxSize().clipToBounds()
                .background(MaterialTheme.colorScheme.background)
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
    // iOS nav spec (GitHub reference implementations se pattern):
    // push/pop ~350ms, cubic (0.1878,0.0023)-(0.5399,0.9629),
    // outgoing parallax 30% + dim. Tween (spring nahi): spring ka
    // long tail AnimatedContent ko der tak dono heavy screens
    // compose rakhta tha = back lag + ghost. Tween fixed time par
    // khatam, outgoing slot dispose pakka.
    val iosEase = CubicBezierEasing(0.1878f, 0.0023f, 0.5399f, 0.9629f)
    val ease = AyxMotion.EaseOutStrong
    val dir = if (backwards) -1 else 1
    val z = if (backwards) -1f else 1f
    val tx = when (style) {
        // Kept original feel, direction-aware: back par ulta slide.
        AnimationStyle.FADE_SLIDE ->
            (slideInVertically(tween(240, easing = ease)) { dir * (it * 0.14f).toInt() } +
                fadeIn(tween(240, easing = ease))) togetherWith
                (fadeOut(tween(160, easing = ease)) +
                    slideOutVertically(tween(160, easing = ease)) { -dir * (it * 0.10f).toInt() })
        // iOS push/pop proper: forward naya page right se poora
        // slide, purana 30% parallax + dim 0.55. Back par purana
        // page right slide-out (upar), neeche wala -30% se wapas
        // aata hua dim se normal — bilkul iOS pop.
        AnimationStyle.IOS_PUSH -> if (!backwards) {
            slideInHorizontally(tween(350, easing = iosEase)) { it } togetherWith
                (slideOutHorizontally(tween(350, easing = iosEase)) { -(it * 0.30f).toInt() } +
                    fadeOut(keyframes<Float> {
                        durationMillis = 350
                        0.55f at 210
                        0f at 350
                    }))
        } else {
            (slideInHorizontally(tween(350, easing = iosEase)) { -(it * 0.30f).toInt() } +
                fadeIn(tween(350, easing = iosEase), initialAlpha = 0.55f)) togetherWith
                slideOutHorizontally(tween(350, easing = iosEase)) { it }
        }
        // iOS sheet: response ~0.5 damping ~0.85 feel, 380ms cap.
        // Forward sheet neeche se, peeche wala scale 0.94 + dim.
        // Back sheet neeche slide-out, peeche wala wapas normal.
        AnimationStyle.IOS_SHEET -> if (!backwards) {
            slideInVertically(tween(380, easing = iosEase)) { it } togetherWith
                (scaleOut(tween(380, easing = iosEase), targetScale = 0.94f) +
                    fadeOut(keyframes<Float> {
                        durationMillis = 380
                        0.65f at 230
                        0f at 380
                    }))
        } else {
            (scaleIn(tween(340, easing = iosEase), initialScale = 0.94f) +
                fadeIn(tween(340, easing = iosEase), initialAlpha = 0.65f)) togetherWith
                slideOutVertically(tween(340, easing = iosEase)) { it }
        }
        // Material shared axis X: dono ek direction, fade sath.
        AnimationStyle.MATERIAL_SHARED_X ->
            (slideInHorizontally(tween(300, easing = ease)) { dir * (it * 0.20f).toInt() } +
                fadeIn(tween(220, easing = ease))) togetherWith
                (slideOutHorizontally(tween(300, easing = ease)) { -dir * (it * 0.20f).toInt() } +
                    fadeOut(tween(160, easing = ease)))
        // Material fade through: purana pehle out, naya soft scale in.
        AnimationStyle.MATERIAL_FADE_THROUGH ->
            (fadeIn(tween(210, delayMillis = 70, easing = ease)) +
                scaleIn(tween(280, delayMillis = 70, easing = ease), initialScale = 0.96f)) togetherWith
                fadeOut(tween(130, easing = ease))
        AnimationStyle.NONE -> EnterTransition.None togetherWith ExitTransition.None
    }
    return ContentTransform(tx.targetContentEnter, tx.initialContentExit, z, tx.sizeTransform)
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
