package ayx.whatsapp.ui

import ayx.whatsapp.core.AyxMotion
import ayx.whatsapp.core.AyxUiMotionState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import java.util.Collections
import kotlinx.coroutines.delay

/**
 * Fresh scroll fade-in for list items.
 *
 * General technique: each item fades alpha 0 -> 1 and slides
 * translationY +16dp -> 0 over ~250ms with FastOutSlowIn easing.
 * The animation runs ONLY on first appearance for a given [key].
 *
 * BUG FIX (video: bubbles overlapping + lists flickering):
 * the old version used AnimatedVisibility (slideInVertically + fadeIn).
 * AnimatedVisibility animates LAYOUT SIZE: an item starts at 0 height and
 * expands while neighbours shift — inside a reverseLayout LazyColumn with
 * animateItem() that made bubbles overlap, jump and flicker, and every
 * poll-driven list rebuild re-triggered it. It also lost its "seen" state
 * when LazyColumn recycled an off-screen composition, so scroll-back
 * re-animated rows (flicker while scrolling).
 *
 * New version animates ONLY graphicsLayer alpha/translationY — the item
 * occupies its full layout size from frame 1, so neighbours NEVER move and
 * bubbles can NEVER overlap because of the animation. "Seen" keys live in
 * a process-wide set (not per-composition remember), so scroll-back,
 * recomposition and poll refreshes never re-animate an existing row.
 * No stagger delay: a delayed invisible-but-laid-out row reads as a
 * row that appears/disappears while scrolling.
 */
private object AyxSeenItems {
    private val keys = Collections.synchronizedSet(mutableSetOf<Any>())
    fun has(key: Any): Boolean = keys.contains(key)
    fun mark(key: Any) {
        // Evict the OLDEST ~1000 keys, never clear-all: a clear-all made
        // every row in a long chat re-animate at once (scroll jank) once
        // the set grew past the cap. mutableSetOf is a LinkedHashSet, so
        // iteration order is insertion order = oldest first.
        if (keys.size > 5000) {
            val it = keys.iterator()
            var n = 0
            while (it.hasNext() && n < 1000) { it.next(); it.remove(); n++ }
        }
        keys.add(key)
    }
}

@Composable
fun AyxFadeInItem(
    key: Any,
    index: Int = 0,
    delayMs: Int = 0,
    content: @Composable () -> Unit,
) {
    // Fast-path: seen items & reduced-motion users pay ZERO animation / graphicsLayer cost.
    val alreadySeen = remember(key) { AyxSeenItems.has(key) }
    if (alreadySeen || AyxUiMotionState.disableAnimations.value) {
        if (!alreadySeen) AyxSeenItems.mark(key)
        content()
        return
    }
    val progress = remember(key) { Animatable(0f) }
    LaunchedEffect(key) {
        AyxSeenItems.mark(key)
        if (delayMs > 0) delay(delayMs.toLong())
        progress.animateTo(1f, tween(160, easing = AyxMotion.EaseOutStrong))
    }
    Box(
        Modifier.graphicsLayer {
            val t = progress.value
            this.alpha = t
            translationY = (1f - t) * (size.height * 0.24f)
            val s = 0.985f + 0.015f * t
            scaleX = s
            scaleY = s
        }
    ) {
        content()
    }
}
