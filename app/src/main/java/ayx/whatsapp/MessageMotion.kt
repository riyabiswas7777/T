package ayx.whatsapp

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import java.util.Collections
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Message Motion — entrance animations for chat message bubbles, written
 * fresh for this app: a message animates the first time it appears within
 * one chat-open session, with a per-direction effect (incoming vs my
 * messages), a bottom-up "wave" when a chat opens, and a separate gentler
 * effect for bubbles that first appear while scrolling. Seen state is
 * scoped to ONE chat-open session — within a session, recycling, poll
 * refreshes and scroll-backs never re-animate a bubble; leaving the chat
 * ends the session, so reopening replays the open-cascade and new messages
 * always animate on arrival. Only graphicsLayer transforms are animated
 * (never layout size), so the list cannot jump, overlap or flicker because
 * of an animation.
 *
 * Everything is driven by [MessageMotionSettings] (SharedPreferences
 * "ayx_message_motion") and edited from
 * Settings → Appearance → Message Motion. Master off = stock bubbles.
 * Voice messages are excluded — they keep their usual behavior.
 */
object MessageMotionSettings {
    const val OFF = 0
    const val POP = 1
    const val SMOOTH = 2
    const val SLIDE = 3
    const val FADE = 4

    val enabled = mutableStateOf(true)

    // incoming
    val inStyle = mutableStateOf(POP)
    val inSpeed = mutableStateOf(1)        // index into SPEED_LABELS

    // my messages
    val outStyle = mutableStateOf(POP)
    val outSpeed = mutableStateOf(1)

    // chat opening
    val cascade = mutableStateOf(true)

    // scrolling
    val scrollStyle = mutableStateOf(SMOOTH)
    val scrollSpeed = mutableStateOf(0)

    val STYLE_LABELS = listOf(
        "Off",               // 0
        "Pop (spring)",      // 1
        "Smooth",            // 2
        "Slide",             // 3
        "Fade",              // 4
        "Velocity Blur",     // 5
        "Silk Glide",        // 6
        "Whiplash Snap",     // 7
        "Glass Drift",       // 8
        "Feather Drop",      // 9
        "Horizon Wipe",      // 10
        "Elastic Rise",      // 11
        "Mirror Fold",       // 12
        "Pendulum",          // 13
        "Rubber Band",       // 14
        "Zoom Pulse",        // 15
        "Cinema Pan",        // 16
        "Air Cushion",       // 17
        "Wave Ripple",       // 18
        "Magnetic Pull",     // 19
        "Aero Lift",         // 20
        "Flip Card X",       // 21
        "Flip Card Y",       // 22
        "Tilt Reveal",       // 23
        "Corner Swing",      // 24
        "Micro Bounce",      // 25
        "Hyper Ease",        // 26
        "Soft Curtain",      // 27
        "Gravity Drop",      // 28
        "Helix Spin",        // 29
        "Diagonal Glide",    // 30
        "Spring Shear",      // 31
        "Prism Scale",       // 32
        "Breath Fade",       // 33
        "Kinetic Zoom",      // 34
        "Whip Side",         // 35
        "Whip In",           // 36
        "Cascade Arc",       // 37
        "Snap Settle",       // 38
        "Cloud Float",       // 39
        "Velvet Shift",      // 40
        "Momentum",          // 41
        "Pulse Entry",       // 42
        "Kinetic Drop",      // 43
        "Orbit In",          // 44
        "Swipe Echo",        // 45
        "Focus Pull",        // 46
        "Parallax Rise",     // 47
        "Float Tilt",        // 48
        "Swell Pop",         // 49
        "Drift Swing",       // 50
        "Quick Whip",        // 51
        "Soft Zoom",         // 52
        "Liquid Slide",      // 53
        "Zero-G Float",      // 54
    )
    val SPEED_LABELS = listOf("Fast", "Normal", "Slow")
    private val SPEED_FACTORS = listOf(0.75f, 1.0f, 1.35f)

    fun factor(speedIdx: Int): Float = SPEED_FACTORS[speedIdx.coerceIn(0, SPEED_FACTORS.lastIndex)]

    /** Duration (ms, before speed factor) per style — tuned tight for silky zero-lag chat scrolling. */
    fun alphaDurationMs(style: Int): Int = when (style % 5) {
        1 -> 185
        2 -> 220
        3 -> 195
        4 -> 240
        else -> 210
    }

    /** Scale a bubble starts from, per style (1f = no scale track). */
    fun startScale(style: Int): Float = when (style) {
        POP -> 0.72f
        SMOOTH -> 0.90f
        15, 32, 34, 49, 52 -> 0.80f
        11, 14, 25 -> 0.84f
        else -> 0.94f
    }

    private var prefs: SharedPreferences? = null

    fun init(ctx: Context) {
        if (prefs != null) return
        val p = ctx.getSharedPreferences("ayx_message_motion", Context.MODE_PRIVATE)
        prefs = p
        enabled.value = p.getBoolean("enabled", true)
        inStyle.value = p.getInt("in_style", POP)
        inSpeed.value = p.getInt("in_speed", 1)
        outStyle.value = p.getInt("out_style", POP)
        outSpeed.value = p.getInt("out_speed", 1)
        cascade.value = p.getBoolean("cascade", true)
        scrollStyle.value = p.getInt("scroll_style", SMOOTH)
        scrollSpeed.value = p.getInt("scroll_speed", 0)
        // A stored style outside the known range (older/newer build) falls
        // back to Fade instead of breaking the settings page or the list.
        val maxIdx = STYLE_LABELS.lastIndex
        if (inStyle.value !in OFF..maxIdx) inStyle.value = FADE
        if (outStyle.value !in OFF..maxIdx) outStyle.value = FADE
        if (scrollStyle.value !in OFF..maxIdx) scrollStyle.value = FADE
        inSpeed.value = inSpeed.value.coerceIn(0, SPEED_LABELS.lastIndex)
        outSpeed.value = outSpeed.value.coerceIn(0, SPEED_LABELS.lastIndex)
        scrollSpeed.value = scrollSpeed.value.coerceIn(0, SPEED_LABELS.lastIndex)
    }

    private fun putB(key: String, v: Boolean) { prefs?.edit()?.putBoolean(key, v)?.apply() }
    private fun putI(key: String, v: Int) { prefs?.edit()?.putInt(key, v)?.apply() }

    fun setEnabled(v: Boolean) { enabled.value = v; putB("enabled", v) }
    fun setInStyle(v: Int) { inStyle.value = v; putI("in_style", v) }
    fun setInSpeed(v: Int) { inSpeed.value = v; putI("in_speed", v) }
    fun setOutStyle(v: Int) { outStyle.value = v; putI("out_style", v) }
    fun setOutSpeed(v: Int) { outSpeed.value = v; putI("out_speed", v) }
    fun setCascade(v: Boolean) { cascade.value = v; putB("cascade", v) }
    fun setScrollStyle(v: Int) { scrollStyle.value = v; putI("scroll_style", v) }
    fun setScrollSpeed(v: Int) { scrollSpeed.value = v; putI("scroll_speed", v) }
}

/** Ease-out quint — the "settle" curve for the Smooth and Slide tracks. */
private val MotionEaseOutQuint = Easing { t ->
    val u = 1f - t
    1f - u * u * u * u * u
}

/**
 * Decides, once per message per chat-open session, whether and how it
 * animates. "Seen" keys are scoped to ONE chat-open session (per chat, not
 * process-wide and not per-composition): within a session, LazyColumn
 * recycling, poll refreshes and scroll-backs never re-animate a bubble;
 * leaving the chat ends the session, so reopening replays the open-cascade
 * and new messages always animate on arrival. Chat-open state and live
 * scroll state are fed in by the chat screen.
 */
object MessageMotionTracker {
    class Plan(val style: Int, val factor: Float, val delayMs: Int) {
        val animated: Boolean get() = style != MessageMotionSettings.OFF
    }

    private val none = Plan(MessageMotionSettings.OFF, 1f, 0)

    private const val CASCADE_LIMIT = 8
    private const val CASCADE_STEP_MS = 22
    private const val CASCADE_WINDOW_MS = 900L
    private const val ECHO_GUARD_MS = 20_000L

    private val seenByChat = ConcurrentHashMap<String, MutableSet<String>>()
    private val sessionIds = ConcurrentHashMap<String, Int>()
    private val openedAt = ConcurrentHashMap<String, Long>()
    private val cascadeSlots = ConcurrentHashMap<String, AtomicInteger>()
    private val scrollingChats = Collections.synchronizedSet(mutableSetOf<String>())
    // chat|textHash -> when an outgoing bubble with that text last animated.
    // The gateway echo of a just-sent message arrives under a NEW id; without
    // this guard the same bubble would pop twice (optimistic + echo).
    private val recentOut = ConcurrentHashMap<String, Long>()

    /** Monotonic per-chat session counter — bumped on every (re)open so
     *  MessageMotionItem can key its animation state by session. */
    fun sessionId(chat: String): Int = sessionIds[chat] ?: 0

    /** Called by the chat screen when a chat is (re)opened. */
    fun chatOpened(chat: String) {
        openedAt[chat] = System.currentTimeMillis()
        cascadeSlots[chat] = AtomicInteger(0)
        // Fresh session: forget everything this chat has shown so the
        // open-cascade replays and new messages animate again.
        seenByChat[chat] = Collections.synchronizedSet(mutableSetOf())
        sessionIds[chat] = (sessionIds[chat] ?: 0) + 1
    }

    /** Called by the chat screen when it leaves the composition: the next
     *  open starts a fresh motion session for this chat. */
    fun chatClosed(chat: String) {
        seenByChat.remove(chat)
        openedAt.remove(chat)
        cascadeSlots.remove(chat)
        scrollingChats.remove(chat)
    }

    /** Called by the chat screen whenever its list's scroll state changes. */
    fun setScrolling(chat: String, scrolling: Boolean) {
        if (scrolling) scrollingChats.add(chat) else scrollingChats.remove(chat)
    }

    fun planFor(chat: String, key: String, fromMe: Boolean, text: String): Plan {
        val cfg = MessageMotionSettings
        val full = "$chat|$key"
        val seen = seenByChat.computeIfAbsent(chat) { Collections.synchronizedSet(mutableSetOf()) }
        synchronized(seen) {
            if (full in seen) return none
            // Evict the OLDEST ~500 keys past this chat's cap (never
            // clear-all — that would re-animate everything on screen).
            if (seen.size > 3000) {
                val it = seen.iterator()
                var n = 0
                while (it.hasNext() && n < 500) { it.next(); it.remove(); n++ }
            }
            seen.add(full)
        }
        val ownStyle = if (fromMe) cfg.outStyle.value else cfg.inStyle.value
        val ownFactor = cfg.factor(if (fromMe) cfg.outSpeed.value else cfg.inSpeed.value)
        val now = System.currentTimeMillis()

        // Chat just opened: the first CASCADE_LIMIT bubbles compose in
        // newest-first order (bottom-up on screen) and get a stagger.
        val opened = openedAt[chat]
        if (cfg.cascade.value && opened != null && now - opened < CASCADE_WINDOW_MS) {
            val slot = cascadeSlots[chat]?.getAndIncrement() ?: Int.MAX_VALUE
            if (slot < CASCADE_LIMIT) {
                val plan = Plan(ownStyle, ownFactor, slot * CASCADE_STEP_MS)
                if (fromMe && plan.animated) recentOut["$chat|${text.hashCode()}"] = now
                return plan
            }
        }

        // Gateway echo of a message whose optimistic bubble just animated:
        // same text, outgoing, fresh server id — show it settled.
        if (fromMe && !key.startsWith("opt-")) {
            val last = recentOut["$chat|${text.hashCode()}"]
            if (last != null && now - last < ECHO_GUARD_MS) return none
        }

        val plan = if (scrollingChats.contains(chat)) {
            Plan(cfg.scrollStyle.value, cfg.factor(cfg.scrollSpeed.value), 0)
        } else {
            Plan(ownStyle, ownFactor, 0)
        }
        if (fromMe && plan.animated) recentOut["$chat|${text.hashCode()}"] = now
        return plan
    }
}

/**
 * Wraps one chat bubble and plays its entrance motion the first time it
 * appears. When the master switch is off (or the message is a voice note)
 * the content renders untouched.
 */
/**
 * GPU-only zero-lag graphicsLayer transform for all 54 smooth message motion styles.
 * Never triggers layout passes or heavy per-bubble RenderEffect blurs during scroll —
 * motion-blur feel comes from velocity-scaled stretch + silky settle easing.
 */
internal fun androidx.compose.ui.graphics.GraphicsLayerScope.applyMessageMotion(
    style: Int,
    rawT: Float,
    fromMe: Boolean,
    densityPx: Float,
) {
    val dir = if (fromMe) 1f else -1f
    val t = rawT.coerceIn(0f, 1.2f)
    val inv = (1f - t).coerceAtLeast(0f)
    val u = (1f - rawT.coerceIn(0f, 1f))
    val settle = 1f - u * u * u
    val vel = kotlin.math.sin(rawT.coerceIn(0f, 1f) * Math.PI).toFloat()

    // Base alpha ramp tuned crisp so bubbles never flash blank.
    alpha = (rawT * 1.45f).coerceIn(0f, 1f)
    cameraDistance = 14f * densityPx
    transformOrigin = TransformOrigin(if (fromMe) 0.85f else 0.15f, 0.72f)
    translationX = 0f
    translationY = 0f
    scaleX = 1f
    scaleY = 1f
    rotationX = 0f
    rotationY = 0f
    rotationZ = 0f

    when (style) {
        MessageMotionSettings.OFF -> {
            alpha = 1f
        }
        MessageMotionSettings.POP -> {
            val sc = 0.74f + 0.26f * t
            scaleX = sc; scaleY = sc
            translationY = 12f * densityPx * inv
        }
        MessageMotionSettings.SMOOTH -> {
            val sc = 0.92f + 0.08f * settle
            scaleX = sc; scaleY = sc
            translationY = 18f * densityPx * u * u
        }
        MessageMotionSettings.SLIDE -> {
            translationX = dir * 42f * densityPx * u * u
            scaleX = 1f + 0.045f * vel
            scaleY = 1f - 0.02f * vel
        }
        MessageMotionSettings.FADE -> {
            alpha = rawT.coerceIn(0f, 1f)
            scaleX = 0.97f + 0.03f * settle
            scaleY = 0.97f + 0.03f * settle
        }
        // 5: Velocity Blur (stretch + silky horizontal snap)
        5 -> { translationX = dir * 56f * densityPx * u * u; scaleX = 1f + 0.14f * vel; scaleY = 1f - 0.05f * vel }
        // 6: Silk Glide
        6 -> { translationX = dir * 28f * densityPx * u; translationY = 14f * densityPx * u * u; scaleX = 0.96f + 0.04f * settle }
        // 7: Whiplash Snap
        7 -> { translationX = dir * 64f * densityPx * u * u * u; scaleX = 1f + 0.16f * vel * u; rotationZ = -dir * 3.5f * u }
        // 8: Glass Drift
        8 -> { translationY = 26f * densityPx * u * u; scaleX = 0.91f + 0.09f * settle; scaleY = 0.95f + 0.05f * settle }
        // 9: Feather Drop
        9 -> { translationY = -26f * densityPx * u * u; rotationZ = dir * 3f * u; scaleX = 0.96f + 0.04f * settle }
        // 10: Horizon Wipe
        10 -> { scaleX = 0.65f + 0.35f * settle; scaleY = 0.96f + 0.04f * settle; translationX = dir * 24f * densityPx * u }
        // 11: Elastic Rise
        11 -> { translationY = 34f * densityPx * inv; scaleX = 0.90f + 0.10f * t; scaleY = 1.06f - 0.06f * settle }
        // 12: Mirror Fold
        12 -> { rotationY = -dir * 32f * u; scaleX = 0.88f + 0.12f * settle }
        // 13: Pendulum
        13 -> { transformOrigin = TransformOrigin(if (fromMe) 1f else 0f, 0f); rotationZ = dir * 10f * u * kotlin.math.cos(u * 4f).toFloat() }
        // 14: Rubber Band
        14 -> { scaleX = 1f + 0.18f * (1f - t); scaleY = 1f - 0.12f * (1f - t) }
        // 15: Zoom Pulse
        15 -> { val sc = 0.78f + 0.22f * t + 0.06f * vel; scaleX = sc; scaleY = sc }
        // 16: Cinema Pan
        16 -> { translationX = dir * 70f * densityPx * u * u; scaleX = 1.08f - 0.08f * settle }
        // 17: Air Cushion
        17 -> { translationY = 22f * densityPx * u * u * u; scaleY = 0.92f + 0.08f * t; scaleX = 1.03f - 0.03f * settle }
        // 18: Wave Ripple
        18 -> { translationY = 16f * densityPx * u + kotlin.math.sin(u * 6f).toFloat() * 6f * densityPx * u; scaleX = 0.95f + 0.05f * settle }
        // 19: Magnetic Pull
        19 -> { translationX = -dir * 30f * densityPx * u * u; scaleX = 0.88f + 0.12f * t }
        // 20: Aero Lift
        20 -> { translationY = 30f * densityPx * u * u; scaleX = 0.95f + 0.05f * settle; scaleY = 1f + 0.06f * vel }
        // 21: Flip Card X
        21 -> { rotationX = 28f * u; translationY = 16f * densityPx * u }
        // 22: Flip Card Y
        22 -> { rotationY = dir * 38f * u; translationX = dir * 18f * densityPx * u }
        // 23: Tilt Reveal
        23 -> { rotationX = -18f * u; rotationZ = -dir * 4f * u; translationY = 18f * densityPx * u }
        // 24: Corner Swing
        24 -> { transformOrigin = TransformOrigin(if (fromMe) 1f else 0f, 1f); rotationZ = dir * 8f * u; scaleX = 0.90f + 0.10f * t }
        // 25: Micro Bounce
        25 -> { translationY = 18f * densityPx * (1f - t); scaleX = 0.93f + 0.07f * t; scaleY = 0.93f + 0.07f * t }
        // 26: Hyper Ease
        26 -> { val e = u * u * u * u; translationY = 36f * densityPx * e; scaleX = 0.92f + 0.08f * (1f - e) }
        // 27: Soft Curtain
        27 -> { transformOrigin = TransformOrigin(0.5f, 0f); scaleY = 0.72f + 0.28f * settle; translationY = -10f * densityPx * u }
        // 28: Gravity Drop
        28 -> { translationY = -36f * densityPx * u * u; scaleY = 1f + 0.09f * vel; scaleX = 1f - 0.04f * vel }
        // 29: Helix Spin
        29 -> { rotationZ = -dir * 11f * u; scaleX = 0.86f + 0.14f * settle; scaleY = 0.86f + 0.14f * settle }
        // 30: Diagonal Glide
        30 -> { translationX = dir * 34f * densityPx * u; translationY = 24f * densityPx * u }
        // 31: Spring Shear
        31 -> { translationX = dir * 28f * densityPx * u; rotationZ = dir * 4.5f * vel; scaleX = 1f + 0.08f * vel }
        // 32: Prism Scale
        32 -> { transformOrigin = TransformOrigin(0.5f, 0.5f); val sc = 0.82f + 0.18f * t; scaleX = sc; scaleY = sc * (1f + 0.05f * vel) }
        // 33: Breath Fade
        33 -> { alpha = rawT.coerceIn(0f, 1f); val sc = 0.94f + 0.06f * settle; scaleX = sc; scaleY = sc }
        // 34: Kinetic Zoom
        34 -> { val sc = 1.14f - 0.14f * settle; scaleX = sc; scaleY = sc; alpha = rawT.coerceIn(0f, 1f) }
        // 35: Whip Side
        35 -> { translationX = dir * 50f * densityPx * u * u; scaleX = 1f + 0.12f * vel }
        // 36: Whip In
        36 -> { translationX = -dir * 46f * densityPx * u * u; scaleX = 1f + 0.11f * vel }
        // 37: Cascade Arc
        37 -> { translationX = dir * 24f * densityPx * u; translationY = 22f * densityPx * u * u; rotationZ = -dir * 3f * u }
        // 38: Snap Settle
        38 -> { translationY = 14f * densityPx * u * u * u; scaleX = 1.06f - 0.06f * settle; scaleY = 0.94f + 0.06f * settle }
        // 39: Cloud Float
        39 -> { translationY = 24f * densityPx * u; alpha = rawT.coerceIn(0f, 1f); scaleX = 0.97f + 0.03f * settle }
        // 40: Velvet Shift
        40 -> { translationX = dir * 22f * densityPx * u * u; translationY = 10f * densityPx * u; alpha = rawT.coerceIn(0f, 1f) }
        // 41: Momentum
        41 -> { translationX = dir * 48f * densityPx * u * u; scaleY = 1f - 0.04f * vel; scaleX = 1f + 0.10f * vel }
        // 42: Pulse Entry
        42 -> { val sc = 0.90f + 0.10f * settle + 0.05f * vel; scaleX = sc; scaleY = sc }
        // 43: Kinetic Drop
        43 -> { translationY = -28f * densityPx * u; scaleY = 1f + 0.10f * vel; scaleX = 0.96f + 0.04f * settle }
        // 44: Orbit In
        44 -> { val ang = dir * 6f * u; rotationZ = ang; translationX = dir * 20f * densityPx * u; translationY = 16f * densityPx * u }
        // 45: Swipe Echo
        45 -> { translationX = dir * 38f * densityPx * u; alpha = (rawT * 1.15f).coerceIn(0f, 1f); scaleX = 1f + 0.08f * vel }
        // 46: Focus Pull
        46 -> { val sc = 1.10f - 0.10f * settle; scaleX = sc; scaleY = sc; translationY = 8f * densityPx * u }
        // 47: Parallax Rise
        47 -> { translationY = 38f * densityPx * u * u; scaleX = 0.95f + 0.05f * settle }
        // 48: Float Tilt
        48 -> { rotationX = 14f * u; rotationY = -dir * 12f * u; translationY = 16f * densityPx * u }
        // 49: Swell Pop
        49 -> { val sc = 0.80f + 0.20f * t; scaleX = sc; scaleY = sc * (0.95f + 0.05f * t) }
        // 50: Drift Swing
        50 -> { rotationZ = dir * 5f * u; translationY = 20f * densityPx * u * u; scaleX = 0.95f + 0.05f * settle }
        // 51: Quick Whip
        51 -> { translationX = dir * 60f * densityPx * u * u * u; scaleX = 1f + 0.18f * vel }
        // 52: Soft Zoom
        52 -> { val sc = 0.84f + 0.16f * settle; scaleX = sc; scaleY = sc; alpha = rawT.coerceIn(0f, 1f) }
        // 53: Liquid Slide
        53 -> { translationX = dir * 34f * densityPx * u; scaleX = 0.94f + 0.06f * settle + 0.06f * vel; scaleY = 1f - 0.03f * vel }
        // 54: Zero-G Float
        else -> { translationY = 28f * densityPx * u * u; translationX = -dir * 10f * densityPx * u; rotationZ = -dir * 2.2f * u }
    }
}

@Composable
fun MessageMotionItem(
    chatKey: String,
    motionKey: String,
    fromMe: Boolean,
    isAudio: Boolean,
    text: String,
    content: @Composable () -> Unit,
) {
    val cfg = MessageMotionSettings
    if (!cfg.enabled.value || LookFeelStore.disableAnimations.value || isAudio) { content(); return }
    val session = MessageMotionTracker.sessionId(chatKey)
    val plan = remember(chatKey, motionKey, session) {
        MessageMotionTracker.planFor(chatKey, motionKey, fromMe, text)
    }
    if (!plan.animated) { content(); return }

    val densityPx = LocalDensity.current.density
    val progress = remember(chatKey, motionKey, session) { Animatable(0f) }
    val useSpring = plan.style in listOf(MessageMotionSettings.POP, 11, 13, 14, 15, 25, 38, 49)
    val dur = (MessageMotionSettings.alphaDurationMs(plan.style) * plan.factor).toInt().coerceIn(110, 320)
    LaunchedEffect(chatKey, motionKey, session) {
        if (plan.delayMs > 0) delay(plan.delayMs.toLong())
        if (useSpring) {
            progress.animateTo(1f, spring(dampingRatio = 0.68f, stiffness = 360f / plan.factor))
        } else {
            progress.animateTo(1f, tween(dur, easing = MotionEaseOutQuint))
        }
    }
    Box(
        Modifier.graphicsLayer {
            applyMessageMotion(plan.style, progress.value, fromMe, densityPx)
        },
    ) { content() }
}

/**
 * Live preview for the Message Motion settings page: two sample bubbles on
 * a stage. The demo plays when the page opens, whenever a motion setting
 * changes, and on tap — incoming first, outgoing a beat later.
 */
@Composable
fun MessageMotionPreview() {
    val cfg = MessageMotionSettings
    var replay by remember { mutableStateOf(0) }
    LaunchedEffect(cfg.enabled.value, cfg.inStyle.value, cfg.inSpeed.value, cfg.outStyle.value, cfg.outSpeed.value) {
        replay++
    }
    Column {
        Box(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .clickable { replay++ }
                .padding(12.dp),
        ) {
            Column {
                Row(Modifier.fillMaxWidth()) {
                    DemoMotionBubble(Lang.t("Hey! How does this look?"), out = false, startDelayMs = 0, replay = replay)
                }
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth()) {
                    Spacer(Modifier.weight(1f))
                    DemoMotionBubble(Lang.t("Super smooth ✨"), out = true, startDelayMs = 380, replay = replay)
                }
            }
        }
        Text(
            Lang.t("Tap to see it again"),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 4.dp, top = 8.dp),
        )
    }
}

@Composable
private fun DemoMotionBubble(text: String, out: Boolean, startDelayMs: Int, replay: Int) {
    val cfg = MessageMotionSettings
    val active = cfg.enabled.value
    val style = if (out) cfg.outStyle.value else cfg.inStyle.value
    val factor = cfg.factor(if (out) cfg.outSpeed.value else cfg.inSpeed.value)
    val densityPx = LocalDensity.current.density
    val progress = remember(replay, out, style, factor) { Animatable(if (active && style != MessageMotionSettings.OFF) 0f else 1f) }
    val useSpring = style in listOf(MessageMotionSettings.POP, 11, 13, 14, 15, 25, 38, 49)
    val dur = (MessageMotionSettings.alphaDurationMs(style) * factor).toInt().coerceIn(120, 380)
    LaunchedEffect(replay, active, style, factor) {
        if (!active || style == MessageMotionSettings.OFF) return@LaunchedEffect
        if (startDelayMs > 0) delay(startDelayMs.toLong())
        if (useSpring) progress.animateTo(1f, spring(dampingRatio = 0.68f, stiffness = 340f / factor))
        else progress.animateTo(1f, tween(dur, easing = MotionEaseOutQuint))
    }
    val shape = if (out) RoundedCornerShape(16.dp, 16.dp, 4.dp, 16.dp)
    else RoundedCornerShape(16.dp, 16.dp, 16.dp, 4.dp)
    Box(
        Modifier.graphicsLayer {
            if (active) applyMessageMotion(style, progress.value, out, densityPx)
        }
            .clip(shape)
            .background(if (out) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface)
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        Text(
            text,
            color = if (out) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}
