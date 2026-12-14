package ayx.whatsapp

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * iOS chat-list swipe actions (home left-swipe) — behavioural reference:
 * the "iOS Chat List" exteraGram plugin (Telegram iOS 26 multi-swipe,
 * round buttons, spring physics, full-swipe overswipe). No plugin code
 * copied. Chat-screen right-swipe reply gets the same spring + round
 * button treatment in MainActivity. Status list: untouched (user order).
 *
 * Default ON. Toggle: Settings → Appearance → iOS swipe. OFF = purana
 * behaviour (home row pe koi swipe nahi, chat reply swipe instant reset).
 */
object IosSwipeSettings {
    val enabled = mutableStateOf(true)

    private var prefs: SharedPreferences? = null

    fun init(ctx: Context) {
        if (prefs != null) return
        val p = ctx.getSharedPreferences("ayx_ios_swipe", Context.MODE_PRIVATE)
        prefs = p
        enabled.value = p.getBoolean("enabled", true)
    }

    fun setEnabled(v: Boolean) {
        enabled.value = v
        prefs?.edit()?.putBoolean("enabled", v)?.apply()
    }
}

data class IosSwipeAction(
    val icon: ImageVector,
    val label: String,
    val color: Color,
    val onClick: () -> Unit,
)

private val BUTTON = 52.dp
private val GAP = 10.dp

/**
 * Left-swipe row: content slides left with spring physics, round action
 * buttons pop in one-by-one (spring scale) on the right. Overswipe past
 * the full-swipe threshold consolidates to [onFullSwipe] and closes.
 * Buttons stay open until tapped or the row is swiped/tapped back.
 */
@Composable
fun IosSwipeRow(
    actions: List<IosSwipeAction>,
    onFullSwipe: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val openPx = with(density) { (BUTTON * actions.size + GAP * (actions.size + 1)).toPx() }
    val fullPx = openPx + with(density) { 90.dp.toPx() }
    val offset = remember { Animatable(0f) }
    val springSpec = spring<Float>(dampingRatio = 0.88f, stiffness = 300f)

    fun close() { scope.launch { offset.animateTo(0f, springSpec) } }

    val dragState = rememberDraggableState { delta ->
        scope.launch {
            val cur = offset.value
            // Overswipe resistance past the open width (iOS rubber-band),
            // but still reachable for the full-swipe trigger.
            val eff = if (cur < -openPx && delta < 0) delta * 0.32f else delta
            offset.snapTo((cur + eff).coerceIn(-fullPx - 60f, 0f))
        }
    }

    Box(modifier.fillMaxWidth()) {
        // Round buttons behind the row, right side.
        Row(
            Modifier.align(Alignment.CenterEnd).padding(end = GAP),
            horizontalArrangement = Arrangement.spacedBy(GAP),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            actions.forEachIndexed { i, action ->
                // Each button pops with its own spring as the reveal
                // passes its slot — iOS stagger feel.
                val slot = (i + 1).toFloat() / actions.size
                val target = if (-offset.value / openPx >= slot - 0.35f) 1f else 0.65f
                val scale by animateFloatAsState(
                    targetValue = target,
                    animationSpec = spring(dampingRatio = 0.85f, stiffness = 320f),
                    label = "iosSwipeBtn$i",
                )
                // Round button + label neeche (screenshot style).
                Column(
                    Modifier.graphicsLayer { scaleX = scale; scaleY = scale; alpha = scale },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        Modifier.size(BUTTON)
                            .clip(CircleShape)
                            .background(action.color)
                            .clickable(enabled = offset.value < -openPx / 2) {
                                close()
                                action.onClick()
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(action.icon, action.label, tint = Color.White, modifier = Modifier.size(24.dp))
                    }
                    Spacer(Modifier.height(3.dp))
                    Text(
                        action.label,
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
            }
        }
        Box(
            Modifier.fillMaxWidth()
                .offset { IntOffset(offset.value.roundToInt(), 0) }
                .background(MaterialTheme.colorScheme.background)
                .draggable(
                    state = dragState,
                    orientation = Orientation.Horizontal,
                    onDragStopped = { velocity ->
                        scope.launch {
                            when {
                                offset.value < -fullPx -> {
                                    offset.animateTo(0f, springSpec)
                                    onFullSwipe()
                                }
                                offset.value < -openPx / 2 || velocity < -900f ->
                                    offset.animateTo(-openPx, springSpec)
                                else -> offset.animateTo(0f, springSpec)
                            }
                        }
                    },
                ),
        ) { content() }
    }
}
