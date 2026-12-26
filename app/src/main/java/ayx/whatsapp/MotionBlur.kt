package ayx.whatsapp

import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import ayx.whatsapp.ui.safeBlurEffect
import kotlin.math.abs
import kotlin.math.min

/**
 * Fake motion blur — directional blur while a list scrolls, everywhere
 * (home chats, status tab, chat screen, settings).
 *
 * Behavioural reference: the exteraGram "fake motion blur" plugin
 * (no plugin code copied). Its parameters: smoothed scroll velocity
 * (0.5 lerp), strength multiplier 0.45 capped at 24px (medium), blur
 * removed 150ms after scrolling stops, GPU RenderEffect on Android 12+.
 *
 * Here the blur is vertical-only (lists scroll vertically) and driven
 * from LazyListState: each scroll frame's pixel delta feeds the same
 * smoothing, and the radius animates back to 0 over 150ms once the
 * list goes idle. Idle = no render effect at all, zero cost.
 * Below API 31 it is a no-op.
 *
 * Default ON (user order 2026-12-15: "default add kr"). Toggle lives in
 * Settings → Appearance → Motion blur. Persisted in SharedPreferences
 * ("ayx_motion_blur"), observable so lists update the moment it flips.
 */
object MotionBlurSettings {
    val enabled = androidx.compose.runtime.mutableStateOf(true)

    private var prefs: SharedPreferences? = null

    fun init(ctx: Context) {
        if (prefs != null) return
        val p = ctx.getSharedPreferences("ayx_motion_blur", Context.MODE_PRIVATE)
        prefs = p
        enabled.value = p.getBoolean("enabled", true)
    }

    fun setEnabled(v: Boolean) {
        enabled.value = v
        prefs?.edit()?.putBoolean("enabled", v)?.apply()
    }
}

/**
 * Apply scroll motion blur to a LazyColumn: `Modifier.motionBlur(listState)`.
 * Safe to chain with the long-press menu blur — that one is a separate
 * Modifier.blur applied only while a menu is open (list not scrolling then).
 */
@Composable
fun Modifier.motionBlur(state: LazyListState): Modifier {
    // Hooks run unconditionally (toggle flip must not change hook count);
    // the enabled/API gate is applied to the radius below instead.
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val active = Build.VERSION.SDK_INT >= 31 &&
        MotionBlurSettings.enabled.value &&
        !LookFeelStore.isCalm(ctx)

    var target by remember(state) { mutableFloatStateOf(0f) }
    // Smooth bina lag (owner 2026-12-17): while scrolling the radius
    // SNAPS to the smoothed velocity — the old 60ms tween restarted
    // every scroll frame, so the blur always chased stale values and
    // stuttered. Only the stop decay eases out over 150ms.
    val radius by animateFloatAsState(
        targetValue = target,
        animationSpec = if (target == 0f) tween(durationMillis = 150) else snap(),
        label = "motionBlur",
    )
    // One BlurEffect per quantized radius step, reused across frames:
    // allocating a new RenderEffect every frame forced the GPU layer
    // to rebuild its blur pipeline each scroll frame.
    val effectCache = remember(state) { HashMap<Int, BlurEffect>() }

    LaunchedEffect(state, active) {
        if (!active) { target = 0f; return@LaunchedEffect }
        var prevIndex = state.firstVisibleItemIndex
        var prevOffset = state.firstVisibleItemScrollOffset
        var smoothed = 0f
        snapshotFlow {
            Triple(
                state.firstVisibleItemIndex,
                state.firstVisibleItemScrollOffset,
                state.isScrollInProgress,
            )
        }.collect { (index, offset, scrolling) ->
            if (!scrolling) {
                // Clear immediately; the 150ms decay tween above is
                // the visible fade-out. The old delay(150) BLOCKED
                // this collector, so scroll frames queued up behind
                // it and the blur jumped in stale steps.
                smoothed = 0f
                target = 0f
                prevIndex = state.firstVisibleItemIndex
                prevOffset = state.firstVisibleItemScrollOffset
                return@collect
            }
            val itemSize = state.layoutInfo.visibleItemsInfo.firstOrNull()?.size ?: 0
            val delta = (index - prevIndex) * itemSize + (offset - prevOffset)
            prevIndex = index
            prevOffset = offset
            // Keep slow reading/chat scrolling at native 120Hz with zero offscreen pass;
            // only fast flicks engage the gentle vertical blur (capped at 12px, 4px steps).
            smoothed = smoothed * 0.5f + abs(delta.toFloat()) * 0.5f
            val r = min(smoothed * 0.30f, 12f)
            val q = (r / 4f).toInt() * 4f
            target = if (q < 4f) 0f else q
        }
    }

    return this.graphicsLayer {
        // Read inside the layer lambda: radius changes redraw the layer
        // without recomposing the list. Cached effect per step.
        renderEffect = if (radius > 0.5f) {
            val step = radius.toInt()
            effectCache[step] ?: safeBlurEffect(0f, step.toFloat())?.also { effectCache[step] = it }
        } else null
    }
}
