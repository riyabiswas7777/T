package ayx.whatsapp

import ayx.whatsapp.ui.safeAndroidBlurEffect
import ayx.whatsapp.ui.safeBlurEffect

import android.content.Context
import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DonutLarge
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.State
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * v310: floating "glass" header (avatar | title pill | 2 round buttons) and
 * the scroll blur under it, from the user's Revolut reference video. All
 * original code. Settings: Settings -> Chat style -> "Floating header".
 *
 * Scroll blur technique (no library): the screen content is recorded once
 * into a GraphicsLayer, drawn normally, then drawn again through a blur
 * RenderEffect only inside the strip under the header and faded out with a
 * gradient mask (two passes, soft + strong, so it reads as progressive).
 * Needs API 31+ (RenderEffect); older devices just get the normal content.
 */
/** Default Style Blur strength: the established hard-frost reference. */
const val AYX_HARD_BLUR_DP = 32

/**
 * Genuine Style Blur radius: the selected value IS the effective
 * full-resolution radius. No minimum floor and no offset — 5dp is a
 * light softness, 32dp is the established hard frost, 50dp is stronger.
 * Half-resolution strip/pill recording scales the radius by the same
 * 0.5 factor at record time, preserving this effective strength.
 */
fun ayxHardBlurRadiusDp(valueDp: Int): Dp =
    if (valueDp <= 0) 0.dp else valueDp.dp

/** A. Navigation capsule + bottom edge radius (independent). */
fun ayxNavigationBlurRadiusDp(): Dp = 0.dp // navigation blur removed

/** B. Rounded glass box radius: Home/chat/Settings pills (independent). */
fun ayxRoundedBoxBlurRadiusDp(): Dp = ayxHardBlurRadiusDp(ChatStyle.roundedBoxBlurDp.value)

/** C. Full-width header background radius (independent). */
fun ayxHeaderBackgroundBlurRadiusDp(): Dp {
    // Glass mode me header blur sirf 10dp fix — slider value zyada
    // ho tab bhi isse upar nahi jayega (user order 2026-12-22).
    val v = ChatStyle.headerBackgroundBlurDp.value
    return ayxHardBlurRadiusDp(if (AyxNaviSettings.liquidGlass.value) minOf(v, 10) else v)
}

/** Legacy alias: header background strength. */
fun ayxHeaderBlurRadiusDp(): Dp = ayxHeaderBackgroundBlurRadiusDp()

/** Legacy alias: header background strength. */
fun ayxHomeChromeBlurRadiusDp(): Dp = ayxHeaderBackgroundBlurRadiusDp()

/** Legacy alias: navigation strength. */
fun ayxNavBlurRadiusDp(): Dp = ayxNavigationBlurRadiusDp()

object AyxHeaderSettings {
    val floating = mutableStateOf(true)      // new floating header on home + chat
    // Alias of the header-background blur enabled state.
    val scrollBlur = ChatStyle.headerBackgroundEnabled
    fun radiusDp(): Dp = ayxHeaderBackgroundBlurRadiusDp()
    private var prefs: android.content.SharedPreferences? = null

    fun init(ctx: Context) {
        ChatStyle.init(ctx)
        if (prefs != null) return
        prefs = ctx.getSharedPreferences("ayxheader", Context.MODE_PRIVATE)
        floating.value = prefs!!.getBoolean("floating", true)
    }
    fun setFloating(on: Boolean) { floating.value = on; prefs?.edit()?.putBoolean("floating", on)?.apply() }
    fun setScrollBlur(on: Boolean) {
        if (on) {
            if (ChatStyle.headerBackgroundBlurDp.value <= 0) {
                ChatStyle.setHeaderBackgroundBlurDp(AYX_HARD_BLUR_DP)
            }
        } else {
            ChatStyle.setHeaderBackgroundBlurDp(0)
        }
    }
}

/**
 * Independent settings for the floating Home / Status Navi button bar
 * (Settings -> Appearance -> Navi button).
 * Style 1 ("new", default) = redesigned floating glass capsule with animated active indicator;
 * Style 2 ("classic") = minimal wide floating glass bar.
 * Navi blur is its own independent Style Blur strength
 * (ChatStyle.navigationBlurDp), rendered with the same real frosted
 * backdrop blur style as the headers.
 */
object AyxNaviSettings {
    val naviStyle = mutableStateOf("new")      // "new" (1 · Default) | "classic" (2)
    val navAnimStyle = mutableStateOf("fluid") // "fluid" (New liquid elastic pill) | "default" (Simple pill)
    // Independent Navigation Bar Blur strength.
    val blurDp = ChatStyle.navigationBlurDp
    val scrollMotion = mutableStateOf(true)    // gentle shrink + motion blur while scrolling
    // Group / Community alag tab (Appearance toggle, default OFF —
    // jab tak ON na karo navigation bar me show nahi hoga).
    val showGroupTab = mutableStateOf(false)
    val showCommunityTab = mutableStateOf(false)
    // Liquid Glass Navigation (exteraGram plugin look, user file
    // 2026-12-21): default OFF, ON par sirf navigation bar + search
    // button liquid glass style me. OFF = purana wala nav, koi change nahi.
    val liquidGlass = mutableStateOf(false)
    // Glass sirf Android 12+ (API 31, RenderEffect) par. Usse niche
    // setting allow hi nahi — chip disabled + wajah dikhegi.
    fun glassSupported(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    // Crash ke baad glass clear hua ho to agli baar message dikhao.
    val glassResetNotice = mutableStateOf(false)

    /** Navigation tabs order: Home, [Group], [Community], Status, Settings. */
    fun tabs(): List<String> = buildList {
        add("home")
        if (showGroupTab.value) add("group")
        if (showCommunityTab.value) add("community")
        add("status")
        add("settings")
    }
    fun tabIndex(kind: String): Int = tabs().indexOf(kind).coerceAtLeast(0)

    val styles: List<Pair<String, String>> = listOf(
        "new" to "New (Default)",
        "classic" to "Classic Pill",
    )
    val blurSteps: List<Int> = ChatStyle.styleBlurSteps

    private var prefs: android.content.SharedPreferences? = null

    fun init(ctx: Context) {
        ChatStyle.init(ctx)
        if (prefs != null) return
        prefs = ctx.getSharedPreferences("ayxnavi", Context.MODE_PRIVATE)
        naviStyle.value = "new" // Classic navigation removed ?: "new"
        navAnimStyle.value = prefs!!.getString("navAnimStyle", "fluid") ?: "fluid"
        scrollMotion.value = prefs!!.getBoolean("scrollMotion", true)
        showGroupTab.value = prefs!!.getBoolean("showGroupTab", false)
        showCommunityTab.value = prefs!!.getBoolean("showCommunityTab", false)
        liquidGlass.value = glassSupported() && prefs!!.getBoolean("liquidGlassNav", false)
        if (!glassSupported() && prefs!!.getBoolean("liquidGlassNav", false)) {
            prefs!!.edit().putBoolean("liquidGlassNav", false).apply()
        }
        val appVer = runCatching {
            @Suppress("DEPRECATION")
            ctx.packageManager.getPackageInfo(ctx.packageName, 0).let {
                if (Build.VERSION.SDK_INT >= 28) it.longVersionCode else it.versionCode.toLong()
            }
        }.getOrDefault(0L)
        val armedVer = prefs!!.getLong("glassArmedVer", appVer)
        // Crash-loop guard: pichli baar glass ON tha aur same APK version
        // startup ke 2.5s stable hone se pehle band ho gaya. Ek abnormal
        // exit swipe-kill / system-kill bhi ho sakta hai — us par setting
        // clear karna galat tha ("dono mode crash" report). Lagatar 2
        // abnormal exit = asal crash-loop, tabhi clear + blur default.
        // App update / normal Recents kill par reset nahi.
        if (liquidGlass.value && prefs!!.getBoolean("glassArmed", false) && armedVer == appVer) {
            val exits = prefs!!.getInt("glassAbnormalExits", 0) + 1
            if (exits >= 2) {
                clearGlassAfterCrash(ctx)
                liquidGlass.value = false
                glassResetNotice.value = true
                prefs!!.edit().putBoolean("glassResetNotice", false)
                    .putInt("glassAbnormalExits", 0).apply()
            } else {
                prefs!!.edit().putInt("glassAbnormalExits", exits).apply()
            }
        } else if (prefs!!.getBoolean("glassResetNotice", false)) {
            glassResetNotice.value = true
            prefs!!.edit().putBoolean("glassResetNotice", false).apply()
        } else if (prefs!!.getBoolean("glassArmed", false) && armedVer != appVer) {
            prefs!!.edit().putBoolean("glassArmed", false).putLong("glassArmedVer", appVer).apply()
        }
        if (liquidGlass.value) {
            prefs!!.edit().putBoolean("glassArmed", true).putLong("glassArmedVer", appVer).apply()
        }
    }

    /** Startup / background safe mark = crash nahi hua, guard disarm. */
    fun disarmCrashGuard() {
        prefs?.edit()?.putBoolean("glassArmed", false)?.apply()
    }

    /** App background gaya = crash nahi hua, guard disarm + counter reset. */
    fun onAppBackground() {
        disarmCrashGuard()
        prefs?.edit()?.putInt("glassAbnormalExits", 0)?.apply()
    }

    /**
     * Crash par glass setting clear + blur default (synchronous
     * commit, process marne se pehle likha jaye). CrashReporter
     * handler aur upar wala armed guard dono yahi bulate hain.
     */
    fun clearGlassAfterCrash(ctx: Context) {
        runCatching {
            ctx.getSharedPreferences("ayxnavi", Context.MODE_PRIVATE).edit()
                .putBoolean("liquidGlassNav", false)
                .putBoolean("glassArmed", false)
                .putBoolean("glassResetNotice", true)
                .commit()
            ctx.getSharedPreferences("chatstyle", Context.MODE_PRIVATE).edit()
                .putInt("roundedBoxBlurDp", 32)
                .putInt("headerBackgroundBlurDp", 32)
                .commit()
        }
        liquidGlass.value = false
        ChatStyle.roundedBoxBlurDp.value = 32
        ChatStyle.headerBackgroundBlurDp.value = 32
    }

    fun setStyle(s: String) {
        val v = "new" // Classic navigation removed
        naviStyle.value = v
        prefs?.edit()?.putString("naviStyle", v)?.apply()
    }

    fun setNavAnimStyle(s: String) {
        val v = if (s == "default") "default" else "fluid"
        navAnimStyle.value = v
        prefs?.edit()?.putString("navAnimStyle", v)?.apply()
    }

    fun setBlurDp(dp: Int) = ChatStyle.setNavigationBlurDp(dp)

    fun setShowGroupTab(on: Boolean) {
        showGroupTab.value = on
        prefs?.edit()?.putBoolean("showGroupTab", on)?.apply()
    }

    fun setShowCommunityTab(on: Boolean) {
        showCommunityTab.value = on
        prefs?.edit()?.putBoolean("showCommunityTab", on)?.apply()
    }

    fun setLiquidGlass(on: Boolean) {
        // Support nahi hai to ON allow hi nahi.
        val v = on && glassSupported()
        liquidGlass.value = v
        prefs?.edit()?.putBoolean("liquidGlassNav", v)
            ?.putBoolean("glassArmed", v)?.apply()
    }

    fun setScrollMotion(on: Boolean) {
        scrollMotion.value = on
        prefs?.edit()?.putBoolean("scrollMotion", on)?.apply()
    }

    fun radiusDp(): Dp = ayxNavBlurRadiusDp()

    /** Readable fallback alpha when blur is off / unavailable (pre-Android 12). */
    fun pillAlpha(): Float = 0.96f
}

/**
 * Shared real-time backdrop capture state for floating top Header & bottom Navi capsules.
 * [originX] and [originY] are plain Float fields (never Compose state) so layout updates
 * never trigger recomposition during scroll.
 */
class AyxChromeBackdropState {
    /**
     * Bumped when the bound layers/geometry change. The Home header lives in
     * the Scaffold topBar and can draw BEFORE the content below it records
     * and binds this backdrop; without an observable version it kept the
     * first (empty) backdrop and the sharp list showed through the pill —
     * the Status screenshot bug. Pill draw reads this in the draw phase, so
     * the first real bind invalidates the pill and it redraws hard-blurred.
     */
    val version = mutableIntStateOf(0)
    var contentLayer: GraphicsLayer? = null
    // Original progressive edge-blur strips, recorded at half resolution.
    // A pill may sample a strip only when its requested radius is exactly
    // the strip radius; otherwise it records its own half-resolution slice
    // at the original per-pill radius. This preserves the pre-#131 look
    // while avoiding duplicate work where the result is visually identical.
    var topBlurLayer: GraphicsLayer? = null
    var bottomBlurLayer: GraphicsLayer? = null
    var originX: Float = 0f
    var originY: Float = 0f
    var topStripHeightPx: Float = 0f
    var bottomStartYPx: Float = 0f
    var topBlurRadiusDp: Float = 0f
    var bottomBlurRadiusDp: Float = 0f
    // Record scale of each strip layer (0.25 / 0.5); pills scale back up
    // by 1/scale when sampling a pre-blurred strip.
    var topStripScale: Float = 0.5f
    var bottomStripScale: Float = 0.5f
    // Bumped on every content re-record; a pill's own backdrop slice is
    // only re-recorded when this (or its relative position) changes.
    var contentGeneration: Int = 0
    var ready: Boolean = false
    private val consumers = CopyOnWriteArrayList<() -> Unit>()

    fun addConsumer(invalidate: () -> Unit) {
        if (!consumers.contains(invalidate)) consumers.add(invalidate)
    }

    fun removeConsumer(invalidate: () -> Unit) {
        consumers.remove(invalidate)
    }

    fun invalidateConsumers() {
        for (fn in consumers) fn()
    }

    fun bind(
        layer: GraphicsLayer?,
        topBlur: GraphicsLayer? = null,
        bottomBlur: GraphicsLayer? = null,
        topStripHeightPx: Float = 0f,
        bottomStartYPx: Float = 0f,
        topBlurRadiusDp: Float = 0f,
        bottomBlurRadiusDp: Float = 0f,
        topStripScale: Float = 0.5f,
        bottomStripScale: Float = 0.5f,
    ) {
        val changed = contentLayer !== layer ||
            topBlurLayer !== topBlur ||
            bottomBlurLayer !== bottomBlur ||
            this.topStripHeightPx != topStripHeightPx ||
            this.bottomStartYPx != bottomStartYPx ||
            this.topBlurRadiusDp != topBlurRadiusDp ||
            this.bottomBlurRadiusDp != bottomBlurRadiusDp ||
            this.topStripScale != topStripScale ||
            this.bottomStripScale != bottomStripScale ||
            ready != (layer != null)
        contentLayer = layer
        topBlurLayer = topBlur
        bottomBlurLayer = bottomBlur
        this.topStripHeightPx = topStripHeightPx
        this.bottomStartYPx = bottomStartYPx
        this.topBlurRadiusDp = topBlurRadiusDp
        this.bottomBlurRadiusDp = bottomBlurRadiusDp
        this.topStripScale = topStripScale
        this.bottomStripScale = bottomStripScale
        ready = layer != null
        if (changed) version.intValue++
    }

    fun clear() {
        val changed = ready || contentLayer != null || topBlurLayer != null || bottomBlurLayer != null
        ready = false
        contentLayer = null
        topBlurLayer = null
        bottomBlurLayer = null
        topStripHeightPx = 0f
        bottomStartYPx = 0f
        topBlurRadiusDp = 0f
        bottomBlurRadiusDp = 0f
        topStripScale = 0.5f
        bottomStripScale = 0.5f
        if (changed) version.intValue++
    }
}

val LocalAyxChromeBackdrop = compositionLocalOf<AyxChromeBackdropState?> { null }

private class AyxBackdropConsumerNode(
    var state: AyxChromeBackdropState?,
) : Modifier.Node(), DrawModifierNode {
    private val invalidateCallback: () -> Unit = { invalidateDraw() }
    private var attachedState: AyxChromeBackdropState? = null

    override fun onAttach() {
        attachedState = state
        attachedState?.addConsumer(invalidateCallback)
    }

    override fun onDetach() {
        attachedState?.removeConsumer(invalidateCallback)
        attachedState = null
    }

    fun updateState(next: AyxChromeBackdropState?) {
        if (attachedState !== next) {
            attachedState?.removeConsumer(invalidateCallback)
            state = next
            attachedState = next
            if (isAttached) next?.addConsumer(invalidateCallback)
        }
    }

    override fun ContentDrawScope.draw() {
        drawContent()
    }
}

private data class AyxBackdropConsumerElement(
    val state: AyxChromeBackdropState?,
) : ModifierNodeElement<AyxBackdropConsumerNode>() {
    override fun create() = AyxBackdropConsumerNode(state)
    override fun update(node: AyxBackdropConsumerNode) { node.updateState(state) }
    override fun InspectorInfo.inspectableProperties() {
        name = "ayxBackdropConsumer"
    }
}

/** Isolates consumer draw invalidation into its own layer and wakes it when [state] records new frames. */
internal fun Modifier.ayxBackdropConsumer(state: AyxChromeBackdropState?): Modifier =
    if (state == null) this else this.graphicsLayer().then(AyxBackdropConsumerElement(state))

@Composable
fun rememberAyxChromeBackdropState(): AyxChromeBackdropState = remember { AyxChromeBackdropState() }

/**
 * Record scale for blurred strips/slices. A >=12dp radius hides the
 * downscale completely, so quarter resolution (1/16 the pixels of full,
 * 1/4 of the old half-res) keeps the exact same frost at a fraction of
 * the raster cost; small radii stay at half resolution so a light 5dp
 * softness does not turn chunky. Radius is scaled by the same factor.
 */
internal fun ayxBlurRecordScale(radiusDp: Float): Float =
    if (radiusDp >= 12f) 0.25f else 0.5f

/** Last recorded pill slice key; skip re-recording an unchanged slice. */
private class AyxPillSliceCache {
    var stateRef: AyxChromeBackdropState? = null
    var generation = -1
    var src: GraphicsLayer? = null
    var relLeft = Float.NaN
    var relTop = Float.NaN
    var width = -1f
    var height = -1f
    var radiusDp = -1f
    // v338: last good slice geometry, taaki page change (Home<->Status)
    // ke beech backdrop ek frame ke liye ready na ho to purana blurred
    // slice hi dikhe — glass blur gayab/flicker nahi, smooth rahe.
    var hasSlice = false
    var lastMargin = 0f
    var lastRecScale = 0.25f
}

/**
 * Clips & draws a real hardware Gaussian-blurred slice of [state] (`Android 12+ RenderEffect`)
 * behind a glass pill or circle. Caller should apply `.clip(shape)` before this modifier.
 */
@Composable
fun Modifier.ayxGlassBackdrop(
    state: AyxChromeBackdropState?,
    blurRadiusDp: Dp,
    enabled: Boolean = true,
): Modifier {
    if (!enabled || state == null || blurRadiusDp.value <= 0f || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
        return this
    }
    val blurLayer = rememberGraphicsLayer()
    val sliceCache = remember { AyxPillSliceCache() }
    val myPos = remember { FloatArray(2) }
    val effRef = remember(blurRadiusDp) { arrayOfNulls<BlurEffect>(1) }
    val sliceFade = remember { Animatable(1f) }
    val firstState = remember { BooleanArray(1) { true } }
    LaunchedEffect(state) {
        if (firstState[0]) {
            firstState[0] = false
        } else {
            sliceFade.snapTo(0f)
            sliceFade.animateTo(1f, tween(210, easing = CubicBezierEasing(0.20f, 0f, 0f, 1f)))
        }
    }
    return this
        .ayxBackdropConsumer(state)
        .onGloballyPositioned { coords ->
            val p = coords.positionInRoot()
            myPos[0] = p.x
            myPos[1] = p.y
        }
        .drawWithContent {
            if (sliceCache.stateRef !== state) {
                sliceCache.stateRef = state
                sliceCache.hasSlice = false
                sliceCache.src = null
                sliceCache.generation = -1
            }
            val backdropVersion = state.version.intValue
            if (backdropVersion < 0 || !state.ready) {
                drawContent()
                return@drawWithContent
            }
            val w = size.width
            val h = size.height
            if (w <= 1f || h <= 1f) {
                drawContent()
                return@drawWithContent
            }
            // Reduced-resolution recording (see ayxBlurRecordScale);
            // scaling the radius by the same factor keeps visual blur
            // strength unchanged. The explicit record size is essential —
            // without it the layer had no pill-sized bounds and the
            // backdrop could draw nothing. No minimum radius floor: a 5dp
            // setting must stay a light 5dp softness, not jump to hard.
            val recScale = ayxBlurRecordScale(blurRadiusDp.value)
            val r = (blurRadiusDp.toPx() * recScale).coerceAtLeast(0.5f)
            val effect = effRef[0] ?: safeBlurEffect(r, r).also { effRef[0] = it }
            runCatching {
                // Pill bounds relative to the backdrop capture origin.
                val relTop = myPos[1] - state.originY
                val relBottom = relTop + h
                val topStrip = state.topBlurLayer
                val bottomStrip = state.bottomBlurLayer
                when {
                    // A pre-blurred edge strip may be reused ONLY when the
                    // radius matches exactly AND the recorded strip covers
                    // the pill's entire height. A different rounded-box
                    // strength records its own cropped slice from the
                    // original backdrop — never a reused strip blurred at
                    // another radius, never double blur.
                    topStrip != null &&
                        abs(state.topBlurRadiusDp - blurRadiusDp.value) < 0.01f &&
                        relTop >= -1f && relBottom <= state.topStripHeightPx + 1f -> {
                        clipRect(0f, 0f, w, h) {
                            translate(left = state.originX - myPos[0], top = state.originY - myPos[1]) {
                                val up = 1f / state.topStripScale
                                scale(up, up, Offset.Zero) { drawLayer(topStrip) }
                            }
                        }
                    }
                    bottomStrip != null &&
                        abs(state.bottomBlurRadiusDp - blurRadiusDp.value) < 0.01f &&
                        relTop >= state.bottomStartYPx - 1f -> {
                        clipRect(0f, 0f, w, h) {
                            translate(
                                left = state.originX - myPos[0],
                                top = state.originY + state.bottomStartYPx - myPos[1],
                            ) {
                                val up = 1f / state.bottomStripScale
                                scale(up, up, Offset.Zero) { drawLayer(bottomStrip) }
                            }
                        }
                    }
                    else -> {
                        val src = state.contentLayer ?: return@runCatching
                        if (blurLayer.renderEffect !== effect) blurLayer.renderEffect = effect
                        // Record with a sampling margin around the pill so
                        // the RenderEffect samples real neighbouring
                        // content at the capsule edges instead of clamping
                        // the slice edge. Margin is capped; the layer is
                        // still pill-sized, never full-screen.
                        val margin = blurRadiusDp.toPx().coerceIn(0f, 72.dp.toPx())
                        val recW = ((w + margin * 2f) * recScale).toInt().coerceAtLeast(1)
                        val recH = ((h + margin * 2f) * recScale).toInt().coerceAtLeast(1)
                        // Re-record only when the captured content or the
                        // pill's position relative to it actually changed;
                        // a pill-only redraw (press, bind version) reuses
                        // the recorded slice. During the chat slide the
                        // pill and content move together, so the relative
                        // position is stable frame to frame.
                        val relLeft = myPos[0] - state.originX
                        val cacheHit = sliceCache.generation == state.contentGeneration &&
                            sliceCache.src === src &&
                            sliceCache.relLeft == relLeft &&
                            sliceCache.relTop == relTop &&
                            sliceCache.width == w &&
                            sliceCache.height == h &&
                            sliceCache.radiusDp == blurRadiusDp.value
                        if (!cacheHit) {
                            blurLayer.record(this, layoutDirection, IntSize(recW, recH)) {
                                scale(recScale, recScale, Offset.Zero) {
                                    translate(
                                        left = state.originX - myPos[0] + margin,
                                        top = state.originY - myPos[1] + margin,
                                    ) {
                                        drawLayer(src)
                                    }
                                }
                            }
                            sliceCache.generation = state.contentGeneration
                            sliceCache.src = src
                            sliceCache.relLeft = relLeft
                            sliceCache.relTop = relTop
                            sliceCache.width = w
                            sliceCache.height = h
                            sliceCache.radiusDp = blurRadiusDp.value
                        }
                        clipRect(0f, 0f, w, h) {
                            translate(left = -margin, top = -margin) {
                                blurLayer.alpha = sliceFade.value
                                val up = 1f / recScale
                                scale(up, up, Offset.Zero) { drawLayer(blurLayer) }
                            }
                        }
                    }
                }
            }
            drawContent()
        }
}


/**
 * Real Liquid Glass backdrop (user plugin liquid_glass_nav + GitHub
 * QWEA0/Liquid-Glass-Android (MIT) technique, original Compose
 * implementation — View-system library hai wo, code copy nahi):
 * recorded backdrop slice -> Gaussian blur 14dp (plugin
 * GLASS_BLUR_RADIUS, downscaled record) -> AGSL RuntimeShader SDF
 * edge refraction (plugin shader math: smoothstep(r*0.55, r, d),
 * offset -n*e*e*r*0.6*k, STRENGTH 0.5) + vibrancy saturation and
 * angle-aware rim light. API 33+ gets refraction; API 31-32 blur
 * only; below that caller tint fallback. Never blurs foreground.
 */
private const val AYX_LIQUID_GLASS_AGSL = """
uniform shader content;
uniform float2 size;
uniform float inset;
uniform float radius;
uniform float refractPx;
float ayxSd(float2 p, float2 halfSize, float r) {
    float2 q = abs(p) - (halfSize - r);
    return length(max(q, float2(0.0))) + min(max(q.x, q.y), 0.0) - r;
}
half4 main(float2 p) {
    float2 halfSize = size * 0.5 - inset;
    float r = min(radius, min(halfSize.x, halfSize.y));
    float2 c = p - size * 0.5;
    float sd = ayxSd(c, halfSize, r);
    float depth = max(-sd, 0.0);
    float2 n = float2(
        ayxSd(c + float2(1.0, 0.0), halfSize, r) - ayxSd(c - float2(1.0, 0.0), halfSize, r),
        ayxSd(c + float2(0.0, 1.0), halfSize, r) - ayxSd(c - float2(0.0, 1.0), halfSize, r));
    float nl = length(n);
    n = nl > 0.0001 ? n / nl : float2(0.0, -1.0);
    // Repo bevel: short side x 0.36 so lens bending & edge compression stay clearly visible inside the rim.
    float minDim = min(halfSize.x, halfSize.y) * 2.0;
    float bevel = clamp(minDim * 0.36, 8.0, 88.0);
    float t = clamp(depth / bevel, 0.0, 1.0);
    // Smooth inverse-power falloff (p=2): visible meniscus around the rim while keeping center clear.
    float gB = pow(3.4, -2.0);
    float slope = (pow(1.0 + 2.4 * t, -2.0) - gB) / (1.0 - gB);
    // Inward sampling (refractDir=-1, iOS style): curved background refraction inside bevel.
    float2 offset = -n * slope * refractPx;
    // Prismatic RGB dispersion around bevel curve.
    float2 lo = float2(1.0);
    float2 hi = size - 1.0;
    float2 cR = clamp(p + offset * (1.0 - 0.16 * slope), lo, hi);
    float2 cG = clamp(p + offset, lo, hi);
    float2 cB = clamp(p + offset * (1.0 + 0.16 * slope), lo, hi);
    // Soft 3-tap normal smooth so refraction stays silky.
    float2 sm = n * (1.6 * slope);
    float3 col = float3(
        (content.eval(cR).r + content.eval(clamp(cR - sm, lo, hi)).r + content.eval(clamp(cR + sm, lo, hi)).r) / 3.0,
        (content.eval(cG).g + content.eval(clamp(cG - sm, lo, hi)).g + content.eval(clamp(cG + sm, lo, hi)).g) / 3.0,
        (content.eval(cB).b + content.eval(clamp(cB - sm, lo, hi)).b + content.eval(clamp(cB + sm, lo, hi)).b) / 3.0);
    // Vibrancy boost so underlying colors/DPs pop through glass.
    float lum = dot(col, float3(0.2126, 0.7152, 0.0722));
    float satNow = max(col.r, max(col.g, col.b)) - min(col.r, min(col.g, col.b));
    float room = 1.0 - smoothstep(0.18, 0.85, satNow);
    float hl = 1.0 - smoothstep(0.75, 0.98, lum);
    float amount = 1.0 + 0.42 * mix(0.3, 1.0, room * hl);
    col = clamp(mix(float3(lum), col, amount), float3(0.0), float3(1.0));
    // Clear dark obsidian glass with NO white/grey milky haze (Image 2 fix).
    float lumT = dot(col, float3(0.2126, 0.7152, 0.0722));
    float e = smoothstep(0.42, 0.80, lumT);
    float darkLift = 0.008 + 0.018 * slope;
    col = mix(col, float3(1.0), darkLift * (1.0 - e));
    col = mix(col, float3(0.0), 0.10 * e);
    // Crisp restrained edge catchlight only (no hazy glow).
    float2 lightDir = float2(0.866, 0.5);
    float facing = dot(n, -lightDir);
    float lobe = pow(max(facing, 0.0), 4.0) + pow(max(-facing, 0.0), 4.0);
    float rim = smoothstep(2.4, 0.0, depth) * step(-0.5, -sd);
    col += float3(rim * 0.16 * lobe);
    col = clamp(col, float3(0.0), float3(1.0));
    return half4(half3(col), 1.0);
}
"""

private class AyxLiquidEffectCache {
    var key = ""
    var effect: androidx.compose.ui.graphics.RenderEffect? = null
}

@Composable
fun Modifier.ayxLiquidGlassBackdrop(
    state: AyxChromeBackdropState?,
    cornerRadiusDp: Dp,
    refractionK: () -> Float = { 1f },
    blurRadiusDp: Float = 4f,
    // Clear material (Rounded Box Blur Off): blur bilkul nahi,
    // sirf SDF refraction/dispersion sharp backdrop par.
    clearGlass: Boolean = false,
): Modifier {
    if (state == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return this
    val blurLayer = rememberGraphicsLayer()
    val sliceCache = remember { AyxPillSliceCache() }
    val myPos = remember { FloatArray(2) }
    val shader = remember {
        if (Build.VERSION.SDK_INT >= 33) {
            runCatching { android.graphics.RuntimeShader(AYX_LIQUID_GLASS_AGSL) }.getOrNull()
        } else null
    }
    val effectCache = remember { AyxLiquidEffectCache() }
    // Smooth GPU-alpha fade when the header switches backdrop sources
    // (e.g. SettingsHome <-> sub-page) so the old Bento card never flashes harshly.
    val sliceFade = remember { Animatable(1f) }
    val firstState = remember { BooleanArray(1) { true } }
    LaunchedEffect(state) {
        if (firstState[0]) {
            firstState[0] = false
        } else {
            sliceFade.snapTo(0f)
            sliceFade.animateTo(1f, tween(210, easing = CubicBezierEasing(0.20f, 0f, 0f, 1f)))
        }
    }
    return this
        .ayxBackdropConsumer(state)
        .onGloballyPositioned { coords ->
            val pos = coords.positionInRoot()
            myPos[0] = pos.x
            myPos[1] = pos.y
        }
        .drawWithContent {
            if (sliceCache.stateRef !== state) {
                sliceCache.stateRef = state
                sliceCache.hasSlice = false
                sliceCache.src = null
                sliceCache.generation = -1
            }
            val backdropVersion = state.version.intValue
            val w = size.width
            val h = size.height
            if (backdropVersion < 0 || !state.ready) {
                if (sliceCache.hasSlice && w > 1f && h > 1f) {
                    runCatching {
                        clipRect(0f, 0f, w, h) {
                            translate(left = -sliceCache.lastMargin, top = -sliceCache.lastMargin) {
                                val up = 1f / sliceCache.lastRecScale
                                scale(up, up, Offset.Zero) { drawLayer(blurLayer) }
                            }
                        }
                    }
                }
                drawContent()
                return@drawWithContent
            }
            if (w <= 1f || h <= 1f) {
                drawContent()
                return@drawWithContent
            }
            val blurDp = if (clearGlass) 0f else blurRadiusDp.coerceIn(0f, 10f)
            val effClear = clearGlass || blurDp < 0.5f
            // 0.75x when blurred cuts GPU fill-rate by 44% with identical frosted optics;
            // keep native 1x resolution when clear for razor-sharp edge refraction.
            val recScale = if (effClear || blurDp < 2f) 1f else 0.75f
            val margin = if (effClear) 16.dp.toPx() else maxOf(blurDp.dp.toPx() * 2f, 12.dp.toPx())
            val recW = ((w + margin * 2f) * recScale).toInt().coerceAtLeast(1)
            val recH = ((h + margin * 2f) * recScale).toInt().coerceAtLeast(1)
            val k = refractionK().coerceIn(0f, 1.4f)
            val minDimPx = minOf(w, h)
            val refPx110 = 110.dp.toPx()
            val refractCapPx = 0.68f * minDimPx * minOf(1f, minDimPx / refPx110)
            val refractPx = refractCapPx * k * recScale
            val radiusPx = cornerRadiusDp.toPx() * recScale
            val effectKey = "$recW,$recH,${refractPx.toInt()},${radiusPx.toInt()},$blurDp,$effClear"
            if (effectCache.key != effectKey) {
                effectCache.key = effectKey
                val blurFx = if (effClear) null else safeAndroidBlurEffect(blurDp.dp.toPx() * recScale)
                effectCache.effect = when {
                    shader != null && k > 0.02f -> runCatching {
                        shader.setFloatUniform("size", recW.toFloat(), recH.toFloat())
                        shader.setFloatUniform("inset", margin * recScale)
                        shader.setFloatUniform("radius", radiusPx)
                        shader.setFloatUniform("refractPx", refractPx)
                        val lensFx = android.graphics.RenderEffect
                            .createRuntimeShaderEffect(shader, "content")
                        if (blurFx != null) {
                            android.graphics.RenderEffect.createChainEffect(lensFx, blurFx)
                                .asComposeRenderEffect()
                        } else lensFx.asComposeRenderEffect()
                    }.getOrElse { blurFx?.asComposeRenderEffect() }
                    blurFx != null -> blurFx.asComposeRenderEffect()
                    else -> null
                }
            }
            if (blurLayer.renderEffect !== effectCache.effect) {
                blurLayer.renderEffect = effectCache.effect
            }
            runCatching {
                val src = state.contentLayer ?: return@runCatching
                val relLeft = myPos[0] - state.originX
                val relTop = myPos[1] - state.originY
                val cacheHit = sliceCache.generation == state.contentGeneration &&
                    sliceCache.src === src &&
                    sliceCache.relLeft == relLeft &&
                    sliceCache.relTop == relTop &&
                    sliceCache.width == w &&
                    sliceCache.height == h &&
                    sliceCache.radiusDp == blurDp &&
                    sliceCache.lastRecScale == recScale &&
                    sliceCache.lastMargin == margin
                if (!cacheHit) {
                    blurLayer.record(this, layoutDirection, IntSize(recW, recH)) {
                        scale(recScale, recScale, Offset.Zero) {
                            translate(
                                left = state.originX - myPos[0] + margin,
                                top = state.originY - myPos[1] + margin,
                            ) {
                                drawLayer(src)
                            }
                        }
                    }
                    sliceCache.generation = state.contentGeneration
                    sliceCache.src = src
                    sliceCache.relLeft = relLeft
                    sliceCache.relTop = relTop
                    sliceCache.width = w
                    sliceCache.height = h
                    sliceCache.radiusDp = blurDp
                    sliceCache.hasSlice = true
                    sliceCache.lastMargin = margin
                    sliceCache.lastRecScale = recScale
                }
                clipRect(0f, 0f, w, h) {
                    translate(left = -margin, top = -margin) {
                        blurLayer.alpha = sliceFade.value
                        val up = 1f / recScale
                        scale(up, up, Offset.Zero) { drawLayer(blurLayer) }
                    }
                }
            }
            drawContent()
        }
}

const val AYX_GLASS_TINT_ALPHA = 0.04f
const val AYX_GLASS_TINT_ALPHA_NO_BACKDROP = 0.34f

@Composable
internal fun ayxLiquidBlurDp(blurOverrideDp: Int? = null): Float {
    if (blurOverrideDp != null) return blurOverrideDp.toFloat().coerceIn(0f, 10f)
    val rb = ChatStyle.roundedBoxBlurDp.value
    return if (rb <= 0) 0f else minOf(rb.toFloat(), 5f)
}

@Composable
internal fun ayxGlassTintAlpha(hasBackdrop: Boolean): Float {
    if (!hasBackdrop) return AYX_GLASS_TINT_ALPHA_NO_BACKDROP
    if (Build.VERSION.SDK_INT < 33) return 0.24f
    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    return if (dark) AYX_GLASS_TINT_ALPHA else 0.16f
}

/** Zero white/grey haze on dark themes so glass stays crystal clear with no glow. */
@Composable
internal fun ayxLiquidGlassBodyColor(hasBackdrop: Boolean): Color {
    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    return if (dark) {
        Color.Transparent
    } else {
        Color.White.copy(alpha = if (hasBackdrop) 0.08f else 0.18f)
    }
}

/** Subtle restrained rim hairline: no bright glow ring. */
fun ayxLiquidGlassRim(): Brush = Brush.verticalGradient(
    0f to Color.White.copy(alpha = 0.28f),
    0.25f to Color.White.copy(alpha = 0.11f),
    0.7f to Color.White.copy(alpha = 0.06f),
    1f to Color.White.copy(alpha = 0.18f),
)

/** Liquid glass specular sheen: upar tez safed chamak, beech saaf, niche halki. */
fun ayxLiquidGlassSheen(): Brush = Brush.verticalGradient(
    // Sheen/glow poora hataya — only real glass (user order
    // 2026-12-22). Function callers ke liye rakha hai.
    0f to Color.Transparent,
    1f to Color.Transparent,
)

/**
 * Glass look shared by every header piece. v311: NO sheen / light glow any more.
 * When a live [AyxChromeBackdropState] is provided and header blur is active (>0dp),
 * renders real Android 12+ RenderEffect Gaussian blur inside the pill/circle under the tint.
 */
@Composable
fun Modifier.ayxGlass(
    shape: Shape,
    transparent: Boolean = false,
    homeChrome: Boolean = false,
    headerGate: Boolean = true,
    blurOverrideDp: Int? = null,
    sliceBackdrop: Boolean = true,
    refractionK: Float = 1f,
    cornerDp: Dp? = null,
): Modifier {
    val backdrop = if (transparent || !sliceBackdrop) null else LocalAyxChromeBackdrop.current
    val roundedDp = blurOverrideDp ?: ChatStyle.roundedBoxBlurDp.value
    // Independent slider control: Header Background Blur = 0 must NOT kill header pill glass!
    val pillBlurOn = !transparent && roundedDp > 0
    if (AyxNaviSettings.liquidGlass.value && !transparent) {
        val corner = cornerDp ?: if (shape == CircleShape) 22.dp else 24.dp
        val liquidBlurDp = ayxLiquidBlurDp(blurOverrideDp)
        val clearGlass = liquidBlurDp <= 0f
        val base = this.clip(shape)
        val withBackdrop = base.ayxLiquidGlassBackdrop(
            backdrop, corner, refractionK = { refractionK },
            blurRadiusDp = liquidBlurDp, clearGlass = clearGlass,
        )
        return withBackdrop
            .background(
                MaterialTheme.colorScheme.surfaceContainerHigh.copy(
                    alpha = ayxGlassTintAlpha(backdrop != null),
                ),
            )
            .background(ayxLiquidGlassBodyColor(backdrop != null))
            .background(ayxLiquidGlassSheen())
            .border(BorderStroke(0.9.dp, ayxLiquidGlassRim()), shape)
    }
    // Clear optical glass even at 0dp blur (NO flat missing dark box!):
    // - When roundedDp > 0: real frosted Gaussian backdrop blur + subtle rim.
    // - When roundedDp == 0: crystal-clear unblurred liquid-glass refraction + crisp rim hairline.
    val blurOn = pillBlurOn &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
        backdrop != null
    val clearOpticsOn = !pillBlurOn && !transparent &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
        backdrop != null
    val corner = cornerDp ?: if (shape == CircleShape) 22.dp else 24.dp
    val raw = ChatStyle.headerAlpha()
    val a = when {
        transparent -> minOf(raw, 0.24f)
        pillBlurOn && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> 0.38f
        clearOpticsOn -> 0.14f
        else -> 0.26f
    }
    val tint = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = a)
    return this
        .clip(shape)
        .then(
            when {
                blurOn -> Modifier.ayxGlassBackdrop(
                    state = backdrop,
                    blurRadiusDp = ayxHardBlurRadiusDp(roundedDp),
                    enabled = true,
                )
                clearOpticsOn -> Modifier.ayxLiquidGlassBackdrop(
                    state = backdrop,
                    cornerRadiusDp = corner,
                    refractionK = { refractionK },
                    blurRadiusDp = 0f,
                    clearGlass = true,
                )
                else -> Modifier
            }
        )
        .background(tint)
        .border(BorderStroke(if (clearOpticsOn) 0.9.dp else 0.7.dp, ayxLiquidGlassRim()), shape)
}

/**
 * Pehle Header Blur Off par solid band lagta tha — header kaala
 * ho gaya, user ne mana kiya. Ab kuch nahi lagta, clear glass hi
 * header hai.
 */
@Composable
fun Modifier.ayxHeaderOffBand(): Modifier {
    // Header Blur Off par solid black band NAHI (user bug
    // 2026-12-22). Header clear glass hai, piche ka content
    // halka dikhta hai — band lagane se poora header kaala
    // ho jata tha. Function callers ke liye rakha hai.
    return this
}

/** 44dp round glass button with instant press-down response. */
@Composable
fun AyxGlassCircle(onClick: () -> Unit, modifier: Modifier = Modifier, transparent: Boolean = false, homeChrome: Boolean = false, enabled: Boolean = true, headerGate: Boolean = true, blurOverrideDp: Int? = null, refractionK: Float = 1f, content: @Composable () -> Unit) {
    val src = remember { MutableInteractionSource() }
    Box(
        modifier
            .ayxPress(src, pressedScale = 0.93f)
            .size(44.dp)
            .ayxGlass(CircleShape, transparent, homeChrome, headerGate, blurOverrideDp, refractionK = refractionK)
            .then(if (enabled) Modifier.clickable(interactionSource = src, indication = null, onClick = onClick) else Modifier),
        contentAlignment = Alignment.Center,
    ) { content() }
}

/** Glass pill that holds the title / search field (centre of the header). */
@Composable
fun AyxGlassPill(modifier: Modifier = Modifier, transparent: Boolean = false, homeChrome: Boolean = false, headerGate: Boolean = true, blurOverrideDp: Int? = null, content: @Composable () -> Unit) {
    Box(
        modifier.height(44.dp).ayxGlass(RoundedCornerShape(24.dp), transparent, homeChrome, headerGate, blurOverrideDp),
        contentAlignment = Alignment.CenterStart,
    ) { content() }
}

/** Dark-canvas glass look used on full-bleed dark media screens (Status Editor / Crop / Trimmer). */
@Composable
fun Modifier.ayxDarkGlass(
    shape: Shape,
    statusState: StatusBackdropState? = null,
    allowLiquidGlass: Boolean = true,
): Modifier {
    val liquid = allowLiquidGlass && AyxNaviSettings.liquidGlass.value
    val backdrop = if (allowLiquidGlass) LocalAyxChromeBackdrop.current else null
    val corner = if (shape == CircleShape) 22.dp else 24.dp
    val liquidBlurDp = ayxLiquidBlurDp(null)
    val clearGlass = liquidBlurDp <= 0f
    val a = if (liquid) (if (statusState != null) 0f
        else if (backdrop != null) maxOf(ayxGlassTintAlpha(true), 0.50f)
        else maxOf(AYX_GLASS_TINT_ALPHA_NO_BACKDROP, 0.66f))
        else maxOf(ChatStyle.headerAlpha(), 0.72f)
    val tint = if (liquid) Color(0xFF101318).copy(alpha = a.coerceAtMost(0.42f))
        else Color(0xFF101318).copy(alpha = a)
    val withStatus = if (liquid && statusState != null)
        this.ayxStatusLiquidGlass(statusState, shape) else this
    return withStatus
        .clip(shape)
        .then(
            if (liquid && statusState == null && backdrop != null)
                Modifier.ayxLiquidGlassBackdrop(backdrop, corner, blurRadiusDp = liquidBlurDp, clearGlass = clearGlass)
            else Modifier
        )
        .background(tint)
        .border(
            BorderStroke(
                if (liquid) 0.9.dp else 1.dp,
                if (liquid) ayxLiquidGlassRim()
                else Brush.verticalGradient(
                    listOf(Color.White.copy(alpha = 0.10f), Color.White.copy(alpha = 0.10f)),
                ),
            ),
            shape,
        )
}

/** Round dark-glass action button for dark media overlays, matching [AyxGlassCircle] geometry. */
@Composable
fun AyxDarkGlassCircle(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 42.dp,
    enabled: Boolean = true,
    statusState: StatusBackdropState? = null,
    allowLiquidGlass: Boolean = true,
    content: @Composable () -> Unit,
) {
    val src = remember { MutableInteractionSource() }
    Box(
        modifier
            .ayxPress(src, pressedScale = 0.93f)
            .size(size)
            .ayxDarkGlass(CircleShape, statusState, allowLiquidGlass = allowLiquidGlass)
            .clickable(interactionSource = src, indication = null, enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { content() }
}

/** Dark-glass center header pill for dark media overlays, matching [AyxGlassPill]. */
@Composable
fun AyxDarkGlassPill(
    modifier: Modifier = Modifier,
    height: Dp = 42.dp,
    allowLiquidGlass: Boolean = true,
    content: @Composable () -> Unit,
) {
    Box(
        modifier
            .height(height)
            .ayxDarkGlass(RoundedCornerShape(24.dp), allowLiquidGlass = allowLiquidGlass),
        contentAlignment = Alignment.CenterStart,
    ) { content() }
}

@Composable
fun Modifier.ayxLiquidGlassButton(shape: Shape, tint: Color? = null, refractionK: Float = 1f): Modifier {
    if (!AyxNaviSettings.liquidGlass.value) return this
    val backdrop = LocalAyxChromeBackdrop.current
    val base = tint ?: MaterialTheme.colorScheme.surfaceContainerHigh
    val btnBlurDp = ayxLiquidBlurDp()
    val alpha = when {
        tint != null && backdrop != null -> 0.42f
        tint != null -> 0.62f
        backdrop != null -> ayxGlassTintAlpha(true)
        else -> AYX_GLASS_TINT_ALPHA_NO_BACKDROP
    }
    return this
        .clip(shape)
        .ayxLiquidGlassBackdrop(
            backdrop, 24.dp,
            refractionK = { refractionK },
            blurRadiusDp = btnBlurDp,
            clearGlass = btnBlurDp <= 0f,
        )
        .background(base.copy(alpha = alpha))
        .background(ayxLiquidGlassSheen())
        .border(BorderStroke(0.9.dp, ayxLiquidGlassRim()), shape)
}

/** Shared WhatsAyX-style modal header row used by fullscreen Status modals (Crop / Translate / Trimmer). */
@Composable
fun AyxDarkModalHeader(
    title: String,
    subtitle: String = "",
    onLeading: () -> Unit,
    leadingIcon: @Composable () -> Unit,
    trailing: (@Composable () -> Unit)? = null,
) {
    if (AyxHeaderSettings.floating.value) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AyxDarkGlassCircle(onClick = onLeading) { leadingIcon() }
            Spacer(Modifier.width(8.dp))
            AyxDarkGlassPill(Modifier.weight(1f)) {
                Column(
                    Modifier.fillMaxWidth().padding(horizontal = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(Lang.t(title),
                        color = Color.White,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (subtitle.isNotBlank()) {
                        Text(Lang.t(subtitle),
                            color = Color.White.copy(alpha = 0.72f),
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            if (trailing != null) {
                Spacer(Modifier.width(8.dp))
                trailing()
            } else {
                Spacer(Modifier.size(42.dp + 8.dp))
            }
        }
    } else {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.clickable(onClick = onLeading).padding(8.dp)) { leadingIcon() }
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(Lang.t(title), color = Color.White, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (subtitle.isNotBlank()) {
                    Text(Lang.t(subtitle), color = Color.White.copy(alpha = 0.65f), style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            if (trailing != null) trailing() else Spacer(Modifier.size(48.dp))
        }
    }
}

/**
 * The floating header row: [leading] [pill (weight 1)] [trailing buttons].
 * No bar behind it — the blurred strip + the glass pieces ARE the header.
 */
@Composable
fun AyxFloatingHeader(
    leading: @Composable () -> Unit,
    center: @Composable () -> Unit,
    trailing: @Composable RowScope.() -> Unit,
    transparent: Boolean = false,
    homeChrome: Boolean = false,
    modifier: Modifier = Modifier,
    applyInsets: Boolean = true,
    blurOverrideDp: Int? = null,
    screenKind: String = "home",
) {
    val roundBar = AyxUiPrefs.roundActiveFor(screenKind)
    val effStyle = AyxUiPrefs.effectiveHeaderStyle(screenKind)
    val corner = AyxUiPrefs.cornerDp.intValue.dp
    if (roundBar) {
        // Exact Image 1 & 2 top frame: solid edge-to-edge bar above rounded content sheet.
        val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
        val barBg = AyxUiPrefs.frameBg(dark)
        Row(
            modifier.ayxAppear(risePx = 0f, initialScale = 1f, removeLayerWhenDone = true)
                .fillMaxWidth()
                .background(barBg)
                .then(if (applyInsets) Modifier.statusBarsPadding().displayCutoutPadding() else Modifier)
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            leading()
            Box(Modifier.weight(1f).padding(horizontal = 8.dp), contentAlignment = Alignment.Center) { center() }
            Row(horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) { trailing() }
        }
        return
    }
    val forcePlain = effStyle == "default"
    Row(
        modifier.ayxAppear(risePx = 0f, initialScale = 1f, removeLayerWhenDone = true)
            .fillMaxWidth()
            .then(if (applyInsets) Modifier.statusBarsPadding().displayCutoutPadding() else Modifier)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        leading()
        if (forcePlain) {
            val customHdr = AyxCustomThemeStore.headerColorOrNull()
            Box(
                Modifier.weight(1f).padding(horizontal = 8.dp).height(44.dp)
                    .clip(RoundedCornerShape(corner))
                    .background((customHdr ?: MaterialTheme.colorScheme.surfaceContainerHigh).copy(alpha = if (customHdr != null) 0.96f else 0.92f))
                    .border(BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)), RoundedCornerShape(corner)),
                contentAlignment = Alignment.Center,
            ) { center() }
        } else {
            Box(Modifier.weight(1f).padding(horizontal = 8.dp)) { AyxGlassPill(Modifier.fillMaxWidth(), transparent, homeChrome, blurOverrideDp = blurOverrideDp) { Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { center() } } }
        }
        Row(horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) { trailing() }
    }
}

/** Manual effect/mask cache for [ayxEdgeBlurs], keyed by size + radii. */
private class AyxEdgeBlurCache {
    var width = -1f
    var height = -1f
    var density = -1f
    var topH = -1f
    var bottomH = -1f
    var topRadiusDp = -1f
    var bottomRadiusDp = -1f
    var topCenterPx = -1f
    var bottomCenterPx = -1f
    var topEdgePx = -1f
    var bottomEdgePx = -1f
    var topEffect: BlurEffect? = null
    var bottomEffect: BlurEffect? = null
    var topMask: Brush? = null
    var bottomMask: Brush? = null
    var recordedW = -1f
    var recordedH = -1f
    var hasTopRecorded = false
    var hasBotRecorded = false
}

/**
 * Single-pass top + bottom progressive Gaussian edge blur
 * (`Android 12+ RenderEffect`). Records child content ONCE per frame, then
 * crossfades blurred top (Header) and bottom (Navi) strips over the sharp
 * content. The blur always runs — it is never paused for transitions.
 *
 * Gradient design: ORIGINAL build-100/120 era mask (803869b
 * "Hard frosted blur" / d269d54 "one shared hard blur", restored
 * verbatim in c6163e9) — header full strength from the notification
 * bar through 62% of the strip, fading only in the last part;
 * navigation/composer mirrored, full strength from 38% of the strip
 * to the screen bottom. Deep wala blur, halka fade nahi.
 *
 * Strips record at reduced resolution (see ayxBlurRecordScale: quarter
 * res at the default 32dp radius), radius scaled by the same factor, so
 * the frost is identical at a fraction of the raster cost.
 */
@Composable
fun Modifier.ayxEdgeBlurs(
    topStripHeight: Dp,
    topEnabled: Boolean,
    topMaxRadius: Dp,
    bottomStripHeight: Dp = 0.dp,
    bottomEnabled: Boolean = false,
    bottomMaxRadius: Dp = 0.dp,
    // TEXT center-line positions anchoring the gradients. Defaults match
    // the real chrome geometry: header pill is 44dp tall at status+8dp,
    // so its text center is status+30dp (48dp above the strip bottom,
    // strip = status + 78dp). Navi capsule (new style) is 62dp tall at
    // nav+12dp; icon 21dp + 2dp + label line 16dp centered in the 50dp
    // inner box puts the label text center 42.5dp below the capsule top
    // = nav+31.5dp above the bottom (strip = nav + 98dp).
    topCenterFromTop: Dp? = null,
    bottomCenterFromBottom: Dp? = null,
    // Distance from the text center line to the box edge (gradient is
    // deep/strong there, ~0.95): header pill half-height 22dp; Navi
    // label center to capsule bottom edge 19.5dp (62 - 42.5). Composer
    // passes 32dp (64dp card, text center = card center).
    topBoxEdgeOffset: Dp = 22.dp,
    bottomBoxEdgeOffset: Dp = 19.5.dp,
    backdropState: AyxChromeBackdropState? = null,
    backdropCaptureEnabled: Boolean = false,
    overlayEdgeBlur: Boolean = true,
    bottomOverlayEnabled: Boolean = true,
    // Opaque page background recorded UNDER the content before blurring.
    // The Home Scaffold background is drawn OUTSIDE this recording, so
    // without it the recorded list sits on transparent pixels: the
    // blurred strip/pill slice stays semi-transparent and the sharp
    // names/messages/DPs underneath bleed straight through (the Home
    // header bug). The chat screen never showed it because its opaque
    // wallpaper is inside the recording. Callers pass the exact colour
    // already behind the content, so the sharp draw is unchanged.
    backdropBackground: Color = Color.Transparent,
    // During the chat open/back slide Home is static behind the chat:
    // re-recording its full-screen content + strips every frame (while
    // the chat records its own) was the transition jank. Frozen = draw
    // the last recorded layers, identical pixels, no re-record.
    freezeCapture: Boolean = false,
    // Set true only when multiple screens share the same backdropState (e.g.
    // Home + SettingsHome sharing homeBackdrop) so an exiting slot does not
    // overwrite the settled slot's originX. Single-owner backdrops like
    // chatBackdrop MUST stay false so swipe-back keeps the pill locked at 0px error.
    sharedBackdrop: Boolean = false,
): Modifier {
    val activeTop = topEnabled && topMaxRadius.value > 0f && topStripHeight.value > 0f
    val activeBot = bottomEnabled && bottomMaxRadius.value > 0f && bottomStripHeight.value > 0f
    // Capture for an active original edge strip, or for an active pill
    // backdrop when the edge radius itself is zero. A non-null
    // backdropState alone must not force a full-screen record every frame
    // when every blur setting is off.
    val needRecord = (activeTop || activeBot || (backdropState != null && backdropCaptureEnabled))
    if (!needRecord || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return this
    val content = rememberGraphicsLayer()
    if (backdropState != null) {
        DisposableEffect(backdropState) {
            // Clear only if the shared backdrop still points at THIS
            // recorder's layer. Settings search records into the same
            // backdrop over the frozen settings page; disposing the
            // search recorder must not wipe the page's binding (that
            // was a one-frame header flicker on close).
            onDispose {
                if (backdropState.contentLayer === content) backdropState.clear()
            }
        }
    }
    val topBlurred = rememberGraphicsLayer()
    val botBlurred = rememberGraphicsLayer()
    val p2 = remember { Paint() }
    val p4 = remember { Paint() }
    val cache = remember { AyxEdgeBlurCache() }
    val myOrigX = remember { floatArrayOf(Float.NaN) }
    val wasSliding = remember { BooleanArray(1) }
    // Bumped only once when a horizontal slide lands at x == 0 so drawWithContent
    // runs once to capture strips and bind backdropState (never bumped mid-scroll/slide).
    val settleTick = remember { mutableIntStateOf(0) }
    val rootMod = if (backdropState != null) {
        this.onGloballyPositioned { coords ->
            val p = coords.positionInRoot()
            val wasUnknown = myOrigX[0].isNaN()
            myOrigX[0] = p.x
            if (!sharedBackdrop) {
                val moved = backdropState.originX != p.x || backdropState.originY != p.y
                backdropState.originX = p.x
                backdropState.originY = p.y
                if (wasUnknown) {
                    settleTick.intValue++
                } else if (moved) {
                    backdropState.invalidateConsumers()
                }
            } else if (abs(p.x) <= 2f) {
                val moved = backdropState.originX != p.x || backdropState.originY != p.y
                backdropState.originX = p.x
                backdropState.originY = p.y
                if (wasUnknown || wasSliding[0] || moved) {
                    wasSliding[0] = false
                    settleTick.intValue++
                }
            } else {
                wasSliding[0] = true
            }
        }
    } else this
    // drawWithContent + manual cache (not drawWithCache): drawWithCache only
    // re-runs its block on size change, so a blur-setting change kept the
    // stale radius/mask captured on first composition. Here the current
    // radii are read every draw and effects/masks rebuild only when the
    // size or radius actually changes — same look, no per-frame allocation.
    return rootMod.drawWithContent {
        val w = size.width
        val totalH = size.height
        val tH = if (activeTop) topStripHeight.toPx().coerceIn(0f, totalH * 0.45f) else 0f
        val bH = if (activeBot) bottomStripHeight.toPx().coerceIn(0f, (totalH - tH).coerceAtLeast(0f)) else 0f
        // Bottom strip bleed: record/overlay starts above the nominal
        // strip top with a fully transparent mask. The old hard strip
        // boundary drew a full-width horizontal line above the Navi bar
        // (user image 3); the bleed removes that seam without changing
        // the Navi pill design or the hard-frost style.
        val botBleed = if (activeBot) {
            minOf(56.dp.toPx(), (totalH - tH - bH).coerceAtLeast(0f))
        } else 0f
        val bRecordH = bH + botBleed
        // Round-box centers anchoring the gradients (see parameter doc).
        val topCenterPx = if (activeTop) {
            (topCenterFromTop?.toPx() ?: (tH - 48.dp.toPx())).coerceIn(1f, tH)
        } else 0f
        val botCenterFromBottomPx = if (activeBot) {
            (bottomCenterFromBottom?.toPx() ?: (bH - 66.5.dp.toPx())).coerceIn(1f, bH)
        } else 0f
        val topEdgePx = if (activeTop) topBoxEdgeOffset.toPx() else 0f
        val botEdgePx = if (activeBot) bottomBoxEdgeOffset.toPx() else 0f
        // Center height inside the recorded bottom layer (bleed included).
        val botCenterPx = if (activeBot) bRecordH - botCenterFromBottomPx else 0f
        val topScale = ayxBlurRecordScale(topMaxRadius.value)
        val botScale = ayxBlurRecordScale(bottomMaxRadius.value)
        if (cache.width != w || cache.height != totalH || cache.density != density ||
            cache.topH != tH || cache.bottomH != bRecordH ||
            cache.topRadiusDp != topMaxRadius.value || cache.bottomRadiusDp != bottomMaxRadius.value ||
            cache.topCenterPx != topCenterPx || cache.bottomCenterPx != botCenterPx ||
            cache.topEdgePx != topEdgePx || cache.bottomEdgePx != botEdgePx
        ) {
            cache.width = w
            cache.height = totalH
            cache.density = density
            cache.topH = tH
            cache.bottomH = bRecordH
            cache.topRadiusDp = topMaxRadius.value
            cache.bottomRadiusDp = bottomMaxRadius.value
            cache.topCenterPx = topCenterPx
            cache.bottomCenterPx = botCenterPx
            cache.topEdgePx = topEdgePx
            cache.bottomEdgePx = botEdgePx
            cache.topEffect = if (activeTop) {
                val r = (topMaxRadius.toPx() * topScale).coerceAtLeast(0.5f)
                safeBlurEffect(r, r)
            } else null
            cache.bottomEffect = if (activeBot) {
                val r = (bottomMaxRadius.toPx() * botScale).coerceAtLeast(0.5f)
                safeBlurEffect(r, r)
            } else null
            // Header gradient: ORIGINAL build-100/120 era mask
            // (803869b "Hard frosted blur" / d269d54, restored verbatim
            // in c6163e9) — full strength from the notification bar
            // through 62% of the strip, fading only in the last part.
            // Deep wala blur, halka fade nahi (user order).
            cache.topMask = if (activeTop) Brush.verticalGradient(
                0f to Color.Black,
                0.62f to Color.Black,
                0.86f to Color.Black.copy(alpha = 0.62f),
                1f to Color.Transparent,
                startY = 0f,
                endY = tH.coerceAtLeast(1f),
            ) else null
            // Navigation/composer gradient: original era mirror mask
            // (same commits) — transparent through the bleed, 0.62 at
            // 14% into the strip, full strength from 38% to the bottom.
            cache.bottomMask = if (activeBot) {
                val bleedFrac =
                    if (bRecordH > 0f) botBleed / bRecordH else 0f
                Brush.verticalGradient(
                    0f to Color.Transparent,
                    bleedFrac to Color.Transparent,
                    (bleedFrac + (1f - bleedFrac) * 0.14f)
                        to Color.Black.copy(alpha = 0.62f),
                    (bleedFrac + (1f - bleedFrac) * 0.38f)
                        to Color.Black,
                    1f to Color.Black,
                    startY = 0f,
                    endY = bRecordH.coerceAtLeast(1f),
                )
            } else null
            topBlurred.renderEffect = cache.topEffect
            botBlurred.renderEffect = cache.bottomEffect
        }
        val topEffect = cache.topEffect
        val botEffect = cache.bottomEffect
        val topBlurMask = cache.topMask
        val botBlurMask = cache.bottomMask
        // Reduced-resolution strips (quarter res at 32dp): blur hides
        // the downscale, raster cost drops ~4x vs the old half-res, and
        // pills/overlay scale the result back up by 1/scale.
        val tIntW = (w * topScale).toInt().coerceAtLeast(1)
        val bIntW = (w * botScale).toInt().coerceAtLeast(1)
        val tIntH = (tH * topScale).toInt().coerceAtLeast(1)
        val bIntH = (bRecordH * botScale).toInt().coerceAtLeast(1)
        // Overlay saveLayers cover the full strip like the original
        // era — the mask fade lives in the strip's last part.
        val topRect = Rect(0f, 0f, w, tH)
        val topSize = androidx.compose.ui.geometry.Size(w, tH + 2f)
        val botStartY = (totalH - bH).coerceAtLeast(tH)
        val botLayerStartY = (botStartY - botBleed).coerceAtLeast(tH)
        val botRect = Rect(0f, botLayerStartY, w, totalH)
        val botSize = androidx.compose.ui.geometry.Size(w, bRecordH + 2f)

        // Observe settle landing once so strips & backdrop bind immediately at x == 0.
        if (settleTick.intValue < 0) return@drawWithContent
        val hasTop = tH > 1f && topEffect != null
        val hasBot = bH > 1f && botEffect != null
        val haveValidLayer = cache.recordedW == w && cache.recordedH == totalH
        val posUnknown = backdropState != null && myOrigX[0].isNaN()
        val offAxis = backdropState != null && !posUnknown && abs(myOrigX[0]) > 2f
        val slidingShared = sharedBackdrop && offAxis
        // NEVER freeze an unrecorded layer (prevents black screens when entering a new page mid-slide).
        val frozen = haveValidLayer && (offAxis || freezeCapture)
        if (!frozen) {
        content.record {
            if (backdropBackground.alpha > 0f) drawRect(backdropBackground)
            this@drawWithContent.drawContent()
        }
        backdropState?.let { it.contentGeneration++ }
        if (hasTop && (!offAxis || !cache.hasTopRecorded)) {
            topBlurred.record(this, layoutDirection, IntSize(tIntW, tIntH)) {
                scale(topScale, topScale, Offset.Zero) { drawLayer(content) }
            }
            if (topBlurred.renderEffect !== topEffect) topBlurred.renderEffect = topEffect
            cache.hasTopRecorded = true
        }
        if (hasBot && (!offAxis || !cache.hasBotRecorded)) {
            botBlurred.record(this, layoutDirection, IntSize(bIntW, bIntH)) {
                scale(botScale, botScale, Offset.Zero) {
                    translate(top = -botLayerStartY) { drawLayer(content) }
                }
            }
            if (botBlurred.renderEffect !== botEffect) botBlurred.renderEffect = botEffect
            cache.hasBotRecorded = true
        }
        // Bind AFTER recording the strips so sibling header/Navi pills
        // drawn later in this same frame sample current-frame blur; pills
        // drawn earlier (Scaffold topBar) redraw via the version bump.
        cache.recordedW = w
        cache.recordedH = totalH
        }
        if (!slidingShared && !posUnknown && (!offAxis || !haveValidLayer)) {
            backdropState?.bind(
                layer = content,
                topBlur = if (hasTop && cache.hasTopRecorded) topBlurred else null,
                bottomBlur = if (hasBot && cache.hasBotRecorded) botBlurred else null,
                topStripHeightPx = if (hasTop) tH else 0f,
                // Layer top includes the transparent bleed above the nominal
                // strip, so the Navi pill samples the correct slice.
                bottomStartYPx = if (hasBot) botLayerStartY else 0f,
                topBlurRadiusDp = if (hasTop) topMaxRadius.value else 0f,
                bottomBlurRadiusDp = if (hasBot) bottomMaxRadius.value else 0f,
                topStripScale = topScale,
                bottomStripScale = botScale,
            )
        }
        if (!frozen && !slidingShared && !posUnknown) backdropState?.invalidateConsumers()
        drawLayer(content)
        // Always keep top & bottom frosted blur strips visible even during horizontal swipe-back!
        if (overlayEdgeBlur && hasTop && cache.hasTopRecorded && topBlurMask != null) {
            drawIntoCanvas { canvas ->
                canvas.saveLayer(topRect, p2)
                val up = 1f / topScale
                scale(up, up, Offset.Zero) { drawLayer(topBlurred) }
                drawRect(topBlurMask, size = topSize, blendMode = BlendMode.DstIn)
                canvas.restore()
            }
        }
        if (overlayEdgeBlur && bottomOverlayEnabled && hasBot && cache.hasBotRecorded && botBlurMask != null) {
            drawIntoCanvas { canvas ->
                canvas.saveLayer(botRect, p4)
                translate(top = botLayerStartY) {
                    val up = 1f / botScale
                    scale(up, up, Offset.Zero) { drawLayer(botBlurred) }
                    drawRect(botBlurMask, size = botSize, blendMode = BlendMode.DstIn)
                }
                canvas.restore()
            }
        }
    }
}

@Composable
fun Modifier.ayxTopBlur(
    stripHeight: Dp,
    enabled: Boolean,
    maxRadius: Dp,
    centerFromTop: Dp? = null,
    boxEdgeOffset: Dp = 22.dp,
    backdropState: AyxChromeBackdropState? = null,
    backdropCaptureEnabled: Boolean = false,
    overlayEdgeBlur: Boolean = true,
    backdropBackground: Color = Color.Transparent,
): Modifier = ayxEdgeBlurs(
    topStripHeight = stripHeight,
    topEnabled = enabled,
    topMaxRadius = maxRadius,
    topCenterFromTop = centerFromTop,
    topBoxEdgeOffset = boxEdgeOffset,
    backdropState = backdropState,
    backdropCaptureEnabled = backdropCaptureEnabled,
    overlayEdgeBlur = overlayEdgeBlur,
    backdropBackground = backdropBackground,
)

@Composable
fun Modifier.ayxBottomBlur(
    stripHeight: Dp,
    enabled: Boolean,
    maxRadius: Dp,
    centerFromBottom: Dp? = null,
    boxEdgeOffset: Dp = 19.5.dp,
    backdropState: AyxChromeBackdropState? = null,
    backdropCaptureEnabled: Boolean = false,
    overlayEdgeBlur: Boolean = true,
    backdropBackground: Color = Color.Transparent,
): Modifier = ayxEdgeBlurs(
    topStripHeight = 0.dp,
    topEnabled = false,
    topMaxRadius = 0.dp,
    bottomStripHeight = stripHeight,
    bottomEnabled = enabled,
    bottomMaxRadius = maxRadius,
    bottomCenterFromBottom = centerFromBottom,
    bottomBoxEdgeOffset = boxEdgeOffset,
    backdropState = backdropState,
    backdropCaptureEnabled = backdropCaptureEnabled,
    overlayEdgeBlur = overlayEdgeBlur,
    backdropBackground = backdropBackground,
)

/**
 * Floating bottom navigation pill shared by Home screen and Settings preview.
 * Style 1 ("new", default): sleek 3-tab frosted glass capsule (Home · Status · Settings) with
 * animated sliding active highlight pill and razor-sharp foreground text/icons.
 * Style 2 ("classic"): minimal 2-tab floating glass pill (Home · Status).
 * Compacts gently while scrolling ([compactProgress]) without recomposing or blurring foreground icons.
 */
@Composable
fun AyxFloatingNaviBar(
    chatsPage: Int,
    onSelectPage: (Int) -> Unit,
    onStatusLongPress: () -> Unit,
    onOpenSettings: () -> Unit = {},
    selectedTab: Int = chatsPage,
    compactProgress: () -> Float = { 0f },
    pagerPositionState: State<Float>? = null,
    onNewChatClick: () -> Unit = {},
    onStatusTextClick: () -> Unit = {},
    onStatusCameraClick: () -> Unit = {},
    statusMenuExpanded: Boolean = false,
    onToggleStatusMenu: () -> Unit = {},
    externalMotion: Boolean = false,
    modifier: Modifier = Modifier,
) {
    if (!AyxUiPrefs.showNavBar.value) return
    val navStyle by AyxNaviSettings.naviStyle
    val roundNav = AyxUiPrefs.useRoundNavBar()
    val liquidGlass = AyxUiPrefs.useGlassNavBar()
    val corner = AyxUiPrefs.cornerDp.intValue.dp
    val embedAction = AyxUiPrefs.embedActionInNavBar()
    val navHaptics = LocalHapticFeedback.current
    val customNavText = AyxCustomThemeStore.navTextColorOrNull()
    val selC = customNavText ?: MaterialTheme.colorScheme.primary
    val dimC = customNavText?.copy(alpha = 0.62f) ?: MaterialTheme.colorScheme.onSurface.copy(alpha = if (liquidGlass) 0.55f else 0.74f)
    val pillAlpha = AyxNaviSettings.pillAlpha()
    val backdrop = if (roundNav && !liquidGlass) null else LocalAyxChromeBackdrop.current
    val navBlurRadius = ayxNavigationBlurRadiusDp()
    val navBlurSettingOn = ChatStyle.navigationBlurDp.value > 0
    val navBlurActive = (!roundNav || liquidGlass) && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
        backdrop != null &&
        navBlurSettingOn &&
        navBlurRadius.value > 0f
    // Drop the compact graphicsLayer at rest, like the header: a permanent
    // layer can cache the first sharp/empty backdrop draw. The compact
    // animation itself is unchanged while scrolling.
    val navScrollMode = AyxUiPrefs.ayxNavScroll.value
    val compactActive by remember { derivedStateOf { compactProgress() > 0.001f } }
    val sideFabSlot = !embedAction
    val navTabsCount = AyxNaviSettings.tabs().size
    val motionMod = if (!externalMotion && compactActive) {
        modifier.graphicsLayer {
            val p = compactProgress().coerceIn(0f, 1f)
            when (navScrollMode) {
                "hide" -> {
                    translationY = p * 96.dp.toPx()
                    alpha = (1f - p * 1.15f).coerceIn(0f, 1f)
                }
                "collapse" -> {
                    val sc = 1f - p * if (sideFabSlot && navTabsCount >= 5) 0.16f else 0.14f
                    scaleX = sc; scaleY = 1f - p * 0.12f
                    translationX = if (sideFabSlot) -p * (if (navTabsCount >= 5) 34.dp else 26.dp).toPx() else 0f
                    translationY = p * 8.dp.toPx()
                    alpha = 1f - p * 0.10f
                }
                else -> { // "shrink": AyX side-by-side dock with compact circular FAB
                    val scX = 1f - p * if (sideFabSlot && navTabsCount >= 5) 0.14f else 0.06f
                    val scY = 1f - p * 0.06f
                    scaleX = scX; scaleY = scY
                    translationX = if (sideFabSlot) -p * (if (navTabsCount >= 5) 32.dp else 26.dp).toPx() else 0f
                    translationY = p * 2.dp.toPx()
                }
            }
        }
    } else modifier
    val navTabs = AyxNaviSettings.tabs()
    val lastTab = (navTabs.size - 1).coerceAtLeast(0)
    val statusTabIdx = navTabs.indexOf("status")
    val fallbackPositionState = animateFloatAsState(
        targetValue = selectedTab.coerceIn(0, lastTab).toFloat(),
        animationSpec = spring(dampingRatio = 0.85f, stiffness = 380f),
        label = "naviPillSlide",
    )
    val positionState: State<Float> = pagerPositionState ?: fallbackPositionState
    val nearestTab by remember(positionState, lastTab) {
        derivedStateOf { positionState.value.roundToInt().coerceIn(0, lastTab) }
    }

    if (roundNav) {
        // AyX Round navigation bar: supports BOTH Liquid Glass backdrop/rim/sheen AND Fluid elastic pill animation.
        val activeIdx = nearestTab
        val isStatusTab = activeIdx == statusTabIdx
        val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
        val barCornerDp = corner.coerceAtLeast(24.dp)
        val barShape = RoundedCornerShape(barCornerDp)
        val barBg = AyxCustomThemeStore.navBarColorOrNull() ?: AyxUiPrefs.frameBg(dark)
        val navLiquidBlurDp = ayxLiquidBlurDp()
        val navTintAlpha = ayxGlassTintAlpha(backdrop != null)
        val fluidAnim = AyxNaviSettings.navAnimStyle.value == "fluid"
        val midTravel = abs(positionState.value - positionState.value.roundToInt()) * 2f
        val stretch = if (fluidAnim) midTravel.coerceIn(0f, 1f) else 0f
        val tabW = when { navTabs.size <= 3 -> 74.dp; navTabs.size == 4 -> 64.dp; else -> 56.dp }
        Column(
            modifier = motionMod,
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            AnimatedVisibility(
                visible = embedAction && isStatusTab && statusMenuExpanded,
                enter = fadeIn(tween(150)) + slideInVertically(tween(180)) { it / 2 },
                exit = fadeOut(tween(110)) + slideOutVertically(tween(120)) { it / 2 },
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(end = 8.dp),
                ) {
                    Box(
                        Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(AyxUiPrefs.cardBg(dark))
                            .border(BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f)), CircleShape)
                            .ayxPressClick(pressedScale = 0.90f, onClick = onStatusTextClick),
                        contentAlignment = Alignment.Center,
                    ) {
                        AyxIcon(Icons.Filled.Edit, "Text status", tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(21.dp))
                    }
                    Box(
                        Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF25D366))
                            .ayxPressClick(pressedScale = 0.90f, onClick = onStatusCameraClick),
                        contentAlignment = Alignment.Center,
                    ) {
                        AyxIcon(Icons.Filled.CameraAlt, "Camera status", tint = Color.Black, modifier = Modifier.size(21.dp))
                    }
                }
            }
            Row(
                Modifier
                    .clip(barShape)
                    .then(
                        if (liquidGlass) Modifier.ayxLiquidGlassBackdrop(
                            backdrop, barCornerDp,
                            blurRadiusDp = navLiquidBlurDp,
                            clearGlass = navLiquidBlurDp <= 0f,
                        ) else Modifier
                    )
                    .background(if (liquidGlass) barBg.copy(alpha = navTintAlpha) else barBg)
                    .then(
                        if (liquidGlass) Modifier
                            .background(ayxLiquidGlassBodyColor(backdrop != null))
                            .background(ayxLiquidGlassSheen())
                        else Modifier
                    )
                    .then(
                        if (liquidGlass) Modifier.border(BorderStroke(0.9.dp, ayxLiquidGlassRim()), barShape)
                        else Modifier.border(BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)), barShape)
                    )
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(Modifier.width(tabW * navTabs.size).height(56.dp)) {
                    // Fluid elastic tonal active indicator pill positioned behind icon.
                    val pillFillTop = when {
                        liquidGlass && fluidAnim -> Color.White.copy(alpha = 0.22f)
                        liquidGlass -> Color.White.copy(alpha = 0.18f)
                        fluidAnim -> selC.copy(alpha = 0.26f)
                        else -> selC.copy(alpha = 0.22f)
                    }
                    val pillFillBot = when {
                        liquidGlass && fluidAnim -> Color.White.copy(alpha = 0.10f)
                        liquidGlass -> Color.White.copy(alpha = 0.10f)
                        fluidAnim -> selC.copy(alpha = 0.16f)
                        else -> selC.copy(alpha = 0.22f)
                    }
                    val pillRim = when {
                        liquidGlass && fluidAnim -> Color.White.copy(alpha = 0.36f)
                        liquidGlass -> Color.White.copy(alpha = 0.24f)
                        fluidAnim -> selC.copy(alpha = 0.38f)
                        else -> Color.Transparent
                    }
                    Box(
                        Modifier
                            .offset {
                                IntOffset(
                                    x = (positionState.value.coerceIn(0f, lastTab.toFloat()) * tabW.toPx() + (tabW.toPx() - 56.dp.toPx()) * 0.5f).roundToInt(),
                                    y = 3.dp.toPx().roundToInt(),
                                )
                            }
                            .width(56.dp)
                            .height(30.dp)
                            .graphicsLayer {
                                if (fluidAnim) {
                                    scaleX = 1f + stretch * 0.26f
                                    scaleY = 1f - stretch * 0.16f
                                }
                            }
                            .clip(CircleShape)
                            .background(Brush.verticalGradient(listOf(pillFillTop, pillFillBot)))
                            .then(
                                if (pillRim != Color.Transparent) Modifier.border(BorderStroke(0.9.dp, pillRim), CircleShape)
                                else Modifier
                            ),
                    )
                    Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                        navTabs.forEachIndexed { idx, kind ->
                            val label = when (kind) {
                                "group" -> Lang.t("groups"); "community" -> Lang.t("community")
                                "status" -> Lang.t("status"); "settings" -> Lang.t("settings"); else -> Lang.t("home")
                            }
                            val icon = when (kind) {
                                "group" -> Icons.Filled.Group; "community" -> Icons.Filled.Groups
                                "status" -> Icons.Filled.DonutLarge; "settings" -> Icons.Filled.Settings
                                else -> Icons.Filled.Home
                            }
                            Column(
                                Modifier
                                    .width(tabW)
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(18.dp))
                                    .ayxPressClick(
                                        pressedScale = 0.94f,
                                        onClick = { if (kind == "settings") onOpenSettings() else onSelectPage(idx) },
                                        onLongClick = if (kind == "status") {
                                            { navHaptics.performHapticFeedback(HapticFeedbackType.LongPress); onStatusLongPress() }
                                        } else null,
                                    ),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                            ) {
                                AyxIcon(
                                    icon,
                                    label,
                                    tint = if (activeIdx == idx) selC else dimC,
                                    modifier = Modifier.size(21.dp).graphicsLayer {
                                        val prox = (1f - abs(positionState.value - idx)).coerceIn(0f, 1f)
                                        val sc = if (fluidAnim) 0.90f + 0.22f * prox else 0.96f + 0.12f * prox
                                        scaleX = sc; scaleY = sc
                                        if (fluidAnim) translationY = -1.5.dp.toPx() * prox
                                    },
                                )
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    Lang.t(label),
                                    color = if (activeIdx == idx) selC else dimC,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (activeIdx == idx) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
                if (embedAction && activeIdx != navTabs.indexOf("settings")) {
                    Box(
                        Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(if (isStatusTab) Color(0xFF25D366) else selC)
                            .ayxPressClick(
                                pressedScale = 0.90f,
                                onClick = {
                                    if (isStatusTab) onToggleStatusMenu()
                                    else onNewChatClick()
                                },
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        AyxIcon(
                            when {
                                isStatusTab && statusMenuExpanded -> Icons.Filled.Close
                                isStatusTab -> Icons.Filled.CameraAlt
                                else -> Icons.Filled.Add
                            },
                            if (isStatusTab) "Status actions" else "New chat",
                            tint = if (isStatusTab) Color.Black else MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            }
        }
        return
    }

    if (navStyle == "new") {
        val activeIdx = nearestTab
        val capsuleShape = RoundedCornerShape(if (liquidGlass) 30.dp else 31.dp)
        val navLiquidBlurDp = ayxLiquidBlurDp()
        val navTintAlpha = ayxGlassTintAlpha(backdrop != null)
        val tintAlpha = if (liquidGlass) navTintAlpha else if (navBlurActive) 0.42f else pillAlpha
        Box(
            motionMod
                .clip(capsuleShape)
                .then(
                    if (liquidGlass) Modifier.ayxLiquidGlassBackdrop(
                        backdrop, 30.dp,
                        blurRadiusDp = navLiquidBlurDp,
                        clearGlass = navLiquidBlurDp <= 0f,
                    ) else Modifier.ayxGlassBackdrop(backdrop, navBlurRadius, enabled = navBlurActive)
                )
                .background((AyxCustomThemeStore.navBarColorOrNull() ?: MaterialTheme.colorScheme.surfaceContainerHigh).copy(alpha = tintAlpha))
                .then(if (liquidGlass) Modifier.background(ayxLiquidGlassBodyColor(backdrop != null)).background(ayxLiquidGlassSheen()) else Modifier)
                .then(
                    if (liquidGlass) Modifier.border(
                        BorderStroke(0.9.dp, ayxLiquidGlassRim()),
                        capsuleShape,
                    ) else Modifier.border(
                        BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)),
                        capsuleShape,
                    )
                ),
        ) {
            val tabW = when { navTabs.size <= 3 -> 80.dp; navTabs.size == 4 -> 68.dp; else -> 64.dp } // 5 tab: pill kinaro se alag rahe
            Box(
                Modifier
                    .width(tabW * navTabs.size + 14.dp)
                    .height(64.dp)
                    .padding(horizontal = 7.dp, vertical = 4.dp),
            ) {
                val fluidAnim = AyxNaviSettings.navAnimStyle.value == "fluid"
                val midTravel = abs(positionState.value - positionState.value.roundToInt()) * 2f
                val stretch = if (fluidAnim) midTravel.coerceIn(0f, 1f) else 0f
                Box(
                    Modifier
                        .offset {
                            IntOffset(
                                x = (positionState.value.coerceIn(0f, lastTab.toFloat()) * tabW.toPx()).roundToInt(),
                                y = 0,
                            )
                        }
                        .width(tabW)
                        .fillMaxHeight()
                        .graphicsLayer {
                            if (fluidAnim) {
                                scaleX = 1f + stretch * 0.24f
                                scaleY = 1f - stretch * 0.14f
                            }
                        },
                ) {
                    val pillFillTop = when {
                        liquidGlass && fluidAnim -> Color.White.copy(alpha = 0.22f)
                        fluidAnim -> selC.copy(alpha = 0.24f)
                        else -> selC.copy(alpha = 0.18f)
                    }
                    val pillFillBot = when {
                        liquidGlass && fluidAnim -> Color.White.copy(alpha = 0.10f)
                        fluidAnim -> selC.copy(alpha = 0.14f)
                        else -> selC.copy(alpha = 0.18f)
                    }
                    val pillRim = when {
                        liquidGlass && fluidAnim -> Color.White.copy(alpha = 0.36f)
                        fluidAnim -> selC.copy(alpha = 0.40f)
                        else -> selC.copy(alpha = 0.30f)
                    }
                    Box(
                        Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(25.dp))
                            .background(Brush.verticalGradient(listOf(pillFillTop, pillFillBot)))
                            .border(BorderStroke(if (fluidAnim) 0.9.dp else 1.dp, pillRim), RoundedCornerShape(25.dp)),
                    )
                }
                Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                    navTabs.forEachIndexed { idx, kind ->
                        val label = when (kind) {
                            "group" -> Lang.t("groups"); "community" -> Lang.t("community")
                            "status" -> Lang.t("status"); "settings" -> Lang.t("settings"); else -> Lang.t("home")
                        }
                        val icon = when (kind) {
                            "group" -> Icons.Filled.Group; "community" -> Icons.Filled.Groups
                            "status" -> Icons.Filled.DonutLarge; "settings" -> Icons.Filled.Settings
                            else -> Icons.Filled.Home
                        }
                        Column(
                            Modifier
                                .width(tabW)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(25.dp))
                                .ayxPressClick(
                                    pressedScale = 0.96f,
                                    onClick = { if (kind == "settings") onOpenSettings() else onSelectPage(idx) },
                                    onLongClick = if (kind == "status") {
                                        { navHaptics.performHapticFeedback(HapticFeedbackType.LongPress); onStatusLongPress() }
                                    } else null,
                                ),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            AyxIcon(
                                icon,
                                label,
                                tint = if (activeIdx == idx) selC else dimC,
                                modifier = Modifier.size(23.dp).graphicsLayer {
                                    val proximity = (1f - abs(positionState.value - idx)).coerceIn(0f, 1f)
                                    val sc = if (fluidAnim) 0.90f + 0.22f * proximity else 0.94f + 0.18f * proximity
                                    scaleX = sc
                                    scaleY = sc
                                    if (fluidAnim) translationY = -1.5.dp.toPx() * proximity
                                },
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(Lang.t(label),
                                color = if (activeIdx == idx) selC else dimC,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (activeIdx == idx) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    } else {
        val classicActiveIdx = nearestTab.coerceIn(0, 1)
        val classicShape = RoundedCornerShape(29.dp)
        val classicLiquidBlurDp = ayxLiquidBlurDp()
        val classicAlpha = if (liquidGlass) ayxGlassTintAlpha(backdrop != null) else if (navBlurActive) 0.42f else pillAlpha
        Box(
            motionMod
                .clip(classicShape)
                .then(
                    if (liquidGlass) Modifier.ayxLiquidGlassBackdrop(
                        backdrop, 29.dp,
                        blurRadiusDp = classicLiquidBlurDp,
                        clearGlass = classicLiquidBlurDp <= 0f,
                    ) else Modifier.ayxGlassBackdrop(backdrop, navBlurRadius, enabled = navBlurActive)
                )
                .background(MaterialTheme.colorScheme.surface.copy(alpha = classicAlpha))
                .then(if (liquidGlass) Modifier.background(ayxLiquidGlassBodyColor(backdrop != null)).background(ayxLiquidGlassSheen()) else Modifier)
                .border(
                    BorderStroke(
                        if (liquidGlass) 0.9.dp else 1.dp,
                        if (liquidGlass) ayxLiquidGlassRim()
                        else Brush.verticalGradient(
                            listOf(
                                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f),
                                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f),
                            ),
                        ),
                    ),
                    classicShape,
                ),
        ) {
            Row(Modifier.padding(horizontal = 6.dp).height(58.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(
                    Modifier.width(104.dp).fillMaxHeight().clip(RoundedCornerShape(24.dp))
                        .ayxPressClick(pressedScale = 0.97f, onClick = { onSelectPage(0) }),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    AyxIcon(Icons.Filled.Home, "Home", tint = if (classicActiveIdx == 0) selC else dimC, modifier = Modifier.size(22.dp).graphicsLayer {
                        val proximity = (1f - abs(positionState.value)).coerceIn(0f, 1f)
                        val s = 0.96f + 0.10f * proximity
                        scaleX = s
                        scaleY = s
                    })
                    Spacer(Modifier.height(2.dp))
                    Text(Lang.t(Lang.t("home")), color = if (classicActiveIdx == 0) selC else dimC, style = MaterialTheme.typography.labelSmall, fontWeight = if (classicActiveIdx == 0) FontWeight.SemiBold else FontWeight.Normal)
                }
                Column(
                    Modifier.width(104.dp).fillMaxHeight().clip(RoundedCornerShape(24.dp))
                        .ayxPressClick(
                            pressedScale = 0.97f,
                            onClick = { onSelectPage(1) },
                            onLongClick = {
                                navHaptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                onStatusLongPress()
                            },
                        ),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    AyxIcon(Icons.Filled.DonutLarge, "Status", tint = if (classicActiveIdx == 1) selC else dimC, modifier = Modifier.size(22.dp).graphicsLayer {
                        val proximity = (1f - abs(positionState.value - 1f)).coerceIn(0f, 1f)
                        val s = 0.96f + 0.10f * proximity
                        scaleX = s
                        scaleY = s
                    })
                    Spacer(Modifier.height(2.dp))
                    Text(Lang.t(Lang.t("status")), color = if (classicActiveIdx == 1) selC else dimC, style = MaterialTheme.typography.labelSmall, fontWeight = if (classicActiveIdx == 1) FontWeight.SemiBold else FontWeight.Normal)
                }
            }
        }
    }
}

class StatusBackdropState(
    val mediaLayer: GraphicsLayer?,
    val blurLayer: GraphicsLayer?,
) {
    var originX by mutableFloatStateOf(0f)
    var originY by mutableFloatStateOf(0f)
    var ready by mutableFloatStateOf(0f)
}

@Composable
fun rememberStatusBackdropState(): StatusBackdropState {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
        return remember { StatusBackdropState(null, null) }
    }
    val media = rememberGraphicsLayer()
    val blur = rememberGraphicsLayer()
    return remember(media, blur) { StatusBackdropState(media, blur) }
}

fun Modifier.ayxRecordMediaBackdrop(state: StatusBackdropState, enabled: Boolean): Modifier {
    if (!enabled || Build.VERSION.SDK_INT < Build.VERSION_CODES.S || state.mediaLayer == null) {
        return this
    }
    return this
        .onGloballyPositioned { coords ->
            val pos = coords.positionInRoot()
            state.originX = pos.x
            state.originY = pos.y
        }
        .drawWithContent {
            state.mediaLayer.record { this@drawWithContent.drawContent() }
            if (state.ready == 0f) state.ready = 1f
            drawLayer(state.mediaLayer)
        }
}

@Composable
fun Modifier.ayxCaptionGlassBlur(
    state: StatusBackdropState,
    blurRadiusDp: Dp = 24.dp,
    tintAlpha: Float = 0.44f,
): Modifier {
    var capX by remember { mutableFloatStateOf(0f) }
    var capY by remember { mutableFloatStateOf(0f) }
    val cachedEffect = remember(blurRadiusDp) { arrayOfNulls<BlurEffect>(1) }
    val scrimColors = remember(tintAlpha) {
        listOf(
            Color(0xFF141820).copy(alpha = tintAlpha),
            Color(0xFF0A0D12).copy(alpha = (tintAlpha + 0.14f).coerceAtMost(0.86f)),
        )
    }
    return this
        .onGloballyPositioned { coords ->
            val pos = coords.positionInRoot()
            capX = pos.x
            capY = pos.y
        }
        .drawWithCache {
            val w = size.width
            val h = size.height
            val r = blurRadiusDp.toPx().coerceAtLeast(8f)
            val effect = cachedEffect[0] ?: safeBlurEffect(r, r).also { cachedEffect[0] = it }
            val scrimBrush = Brush.verticalGradient(scrimColors)
            val borderPx = 0.75.dp.toPx()
            val topLineCol = Color.White.copy(alpha = 0.16f)
            val botLineCol = Color.White.copy(alpha = 0.12f)
            val lineSize = androidx.compose.ui.geometry.Size(w, borderPx)
            val botTopLeft = androidx.compose.ui.geometry.Offset(0f, (h - borderPx).coerceAtLeast(0f))
            onDrawBehind {
                if (w <= 0f || h <= 0f) return@onDrawBehind
                val mLayer = state.mediaLayer
                val bLayer = state.blurLayer
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && mLayer != null && bLayer != null && state.ready > 0f) {
                    if (bLayer.renderEffect !== effect) bLayer.renderEffect = effect
                    bLayer.record {
                        translate(left = state.originX - capX, top = state.originY - capY) {
                            drawLayer(mLayer)
                        }
                    }
                    clipRect(0f, 0f, w, h) {
                        drawLayer(bLayer)
                    }
                }
                drawRect(scrimBrush)
                drawRect(topLineCol, size = lineSize)
                drawRect(botLineCol, topLeft = botTopLeft, size = lineSize)
            }
        }
}

/**
 * Status viewer ke glass piece (header pill/circle + reply box ke
 * right wale repost / like / send button): media backdrop slice ->
 * blur 10dp -> AGSL refraction + rim. Ye WAHI ek material hai jo
 * Home/Chat/Settings header ka hai — alag frosted variant nahi
 * (user order 2026-12-22). Toggle OFF = modifier unchanged.
 * Caller Surface ka color liquid ON par Transparent rakhe.
 */
@Composable
fun Modifier.ayxStatusLiquidGlass(
    state: StatusBackdropState,
    shape: Shape,
    tint: Color = Color(0xFF141820),
): Modifier {
    if (!AyxNaviSettings.liquidGlass.value) return this
    // Status header par media slice BAND (user bug 2026-12-22,
    // har push ek hi mistake): video status ka slice record hi
    // nahi hota (ExoPlayer surface GraphicsLayer me kaala aata
    // hai) isliye header flat grey padta tha, aur image status
    // par wahi slice sharp ghaas dikhata tha — har media par
    // alag look, yahi mismatch tha. Ab slice bilkul nahi:
    // saaf frosted glass, har media (image/video/text) par ek
    // jaisa, naam/time saaf padhega. Baki screens (Home/Chat/
    // Settings) ka backdrop glass waisa hi hai — wahan content
    // Compose ka hai, slice sahi record hota hai. Status header
    // jaan-bujh kar frosted hai, wajah yahi video slice hai.
    return this
        .clip(shape)
        .background(tint.copy(alpha = 0.55f))
        .border(BorderStroke(1.dp, ayxLiquidGlassRim()), shape)
}

/**
 * Saare toast ek jagah se (user order 2026-12-22): Glass mode me
 * glass pill toast, Normal me purana system toast. System text
 * toast Android 11+ par style nahi hota, isliye Glass ke liye
 * apna host hai jo MainActivity root me laga hai.
 */
object AyxAppState {
    @Volatile var isForeground: Boolean = false
}

/**
 * Always delegates straight to native Android Toast.makeText (works identically inside and
 * outside the app, zero tap handlers, zero overlay permissions, zero in-app pill).
 */
object AyxToast {
    fun show(ctx: Context, msg: CharSequence, duration: Int) {
        val text = msg.toString()
        if (text.isBlank()) return
        val durationMs = if (duration == android.widget.Toast.LENGTH_LONG) 3500L else 2800L
        AyxOverlayToast.show(ctx, "WhatsAyX", text, durationMs = durationMs)
    }
}

@Composable
fun AyxGlassToastHost(@Suppress("UNUSED_PARAMETER") modifier: Modifier = Modifier) {
    // In-app toast pill intentionally removed — all toasts use native android.widget.Toast.
    if (AyxNaviSettings.glassResetNotice.value) {
        AlertDialog(
            onDismissRequest = { AyxNaviSettings.glassResetNotice.value = false },
            containerColor = AyxCustomThemeStore.settingsUiColorOrNull() ?: MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text(Lang.t("Glass setting cleared")) },
            text = {
                Text(
                    Lang.t("The app closed unexpectedly while Glass was on, so Glass ") +
                        Lang.t("has been turned off and the blur settings are back to ") +
                        Lang.t("default. You can turn Glass on again from ") +
                        Lang.t("Settings > Appearance.")
                )
            },
            confirmButton = {
                TextButton(onClick = { AyxNaviSettings.glassResetNotice.value = false }) {
                    Text(Lang.t("OK"))
                }
            },
        )
    }
}
