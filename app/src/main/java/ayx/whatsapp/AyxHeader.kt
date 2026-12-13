package ayx.whatsapp

import android.content.Context
import android.os.Build
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DonutLarge
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * v310: floating "glass" header (avatar | title pill | 2 round buttons) and
 * the scroll blur under it, from the user's Revolut reference video. All
 * original code. Settings: Settings -> Chat style -> "Floating header".
 *
 * Edge blur: AyxProgressiveBlur.kt (progressive, anchored on the pill /
 * nav-label text centre lines, BlendMode.Plus cross-fade, no glow).
 * This file keeps the glass pieces, their Rounded Box backdrop frost
 * and the ayxChromeBlur wiring. Needs API 31+ (RenderEffect); older
 * devices just get the normal sharp content.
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
fun ayxNavigationBlurRadiusDp(): Dp = ayxHardBlurRadiusDp(ChatStyle.navigationBlurDp.value)

/** B. Rounded glass box radius: Home/chat/Settings pills (independent). */
fun ayxRoundedBoxBlurRadiusDp(): Dp = ayxHardBlurRadiusDp(ChatStyle.roundedBoxBlurDp.value)

/** C. Full-width header background radius (independent). */
fun ayxHeaderBackgroundBlurRadiusDp(): Dp =
    ayxHardBlurRadiusDp(ChatStyle.headerBackgroundBlurDp.value)

/** D. Long-press context menu background radius (independent). */
fun ayxLongPressBlurRadiusDp(): Dp =
    ayxHardBlurRadiusDp(ChatStyle.longPressBlurDp.value)

/** Legacy alias: header background strength. */
fun ayxHeaderBlurRadiusDp(): Dp = ayxHeaderBackgroundBlurRadiusDp()

/** D. Long-press context menu background radius (independent). */
fun ayxLongPressBlurRadiusDp(): Dp =
    ayxHardBlurRadiusDp(ChatStyle.longPressBlurDp.value)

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
    // Independent Navigation Bar Blur strength.
    val blurDp = ChatStyle.navigationBlurDp
    val scrollMotion = mutableStateOf(true)    // gentle shrink + motion blur while scrolling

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
        naviStyle.value = prefs!!.getString("naviStyle", "new")?.let {
            if (it == "classic") "classic" else "new"
        } ?: "new"
        scrollMotion.value = prefs!!.getBoolean("scrollMotion", true)
    }

    fun setStyle(s: String) {
        val v = if (s == "classic") "classic" else "new"
        naviStyle.value = v
        prefs?.edit()?.putString("naviStyle", v)?.apply()
    }

    fun setBlurDp(dp: Int) = ChatStyle.setNavigationBlurDp(dp)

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
     * Bumped when the bound layer changes. The Home header lives in the
     * Scaffold topBar and can draw BEFORE the content below it records
     * and binds this backdrop; without an observable version it kept the
     * first (empty) backdrop and the sharp list showed through the pill.
     * Pill draw reads this in the draw phase, so the first real bind
     * invalidates the pill and it redraws frosted.
     */
    val version = mutableIntStateOf(0)
    var contentLayer: GraphicsLayer? = null
    var originX: Float = 0f
    var originY: Float = 0f
    // Bumped on every content re-record; a pill's own backdrop slice is
    // only re-recorded when this (or its relative position) changes.
    var contentGeneration: Int = 0
    var ready: Boolean = false

    fun bind(layer: GraphicsLayer?) {
        val changed = contentLayer !== layer || ready != (layer != null)
        contentLayer = layer
        ready = layer != null
        if (changed) version.intValue++
    }

    fun clear() {
        val changed = ready || contentLayer != null
        ready = false
        contentLayer = null
        if (changed) version.intValue++
    }
}

val LocalAyxChromeBackdrop = compositionLocalOf<AyxChromeBackdropState?> { null }

/**
 * Progressive-blur anchors for the current screen (header pill centre +
 * nav label / composer text centre). Provided alongside the backdrop
 * state; AyxGlassPill and the Navi label register themselves, chat
 * headers/composers register explicitly.
 */
val LocalAyxBlurAnchors = compositionLocalOf<AyxBlurAnchors?> { null }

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
    var generation = -1
    var src: GraphicsLayer? = null
    var relLeft = Float.NaN
    var relTop = Float.NaN
    var width = -1f
    var height = -1f
    var radiusDp = -1f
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
    return this
        .onGloballyPositioned { coords ->
            val p = coords.positionInRoot()
            myPos[0] = p.x
            myPos[1] = p.y
        }
        // drawWithContent (not drawWithCache/drawBehind): the Home header
        // lives in the Scaffold topBar and can draw before the content
        // binds its backdrop, unlike the chat header overlay which draws
        // after the chat content. Reading state.version in this draw node
        // subscribes the pill to the first real bind and forces the whole
        // glass piece (backdrop + tint + foreground) to redraw hard-blurred
        // instead of keeping the first sharp/empty frame.
        .drawWithContent {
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
            val effect = effRef[0] ?: BlurEffect(r, r, TileMode.Clamp).also { effRef[0] = it }
            runCatching {
                // Pill bounds relative to the backdrop capture origin.
                val relTop = myPos[1] - state.originY
                val src = state.contentLayer ?: return@runCatching
                if (blurLayer.renderEffect !== effect) blurLayer.renderEffect = effect
                // Record with a sampling margin around the pill so the
                // RenderEffect samples real neighbouring content at the
                // capsule edges instead of clamping the slice edge.
                // Margin is capped; the layer is still pill-sized,
                // never full-screen.
                val margin = blurRadiusDp.toPx().coerceIn(0f, 72.dp.toPx())
                val recW = ((w + margin * 2f) * recScale).toInt().coerceAtLeast(1)
                val recH = ((h + margin * 2f) * recScale).toInt().coerceAtLeast(1)
                // Re-record only when the captured content or the pill's
                // position relative to it actually changed; a pill-only
                // redraw (press, bind version) reuses the recorded slice.
                // During the chat slide the pill and content move
                // together, so the relative position is stable.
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
                        val up = 1f / recScale
                        scale(up, up, Offset.Zero) { drawLayer(blurLayer) }
                    }
                }
            }
            drawContent()
        }
}

/**
 * Glass look shared by every header piece. v311: NO sheen / light glow any more.
 * When a live [AyxChromeBackdropState] is provided and header blur is active (>0dp),
 * renders real Android 12+ RenderEffect Gaussian blur inside the pill/circle under the tint.
 */
@Composable
fun Modifier.ayxGlass(shape: Shape, transparent: Boolean = false, homeChrome: Boolean = false): Modifier {
    val backdrop = if (transparent) null else LocalAyxChromeBackdrop.current
    // Rounded Box Blur drives every floating glass piece identically:
    // Home WhatsAyX pill, chat username pill, Settings title pill and
    // the matching circles. It works even when Header Background Blur
    // is Off, and never blurs the foreground drawn on top.
    val roundedDp = ChatStyle.roundedBoxBlurDp.value
    val blurSettingOn = !transparent && roundedDp > 0
    val blurOn = blurSettingOn &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
        backdrop != null
    val raw = ChatStyle.headerAlpha()
    val a = when {
        transparent -> minOf(raw, 0.24f)
        // Fixed hard-frost tint whenever the rounded box itself blurs,
        // or when only the header background blurs (the translucent box
        // then shows that background frost through it, with no extra
        // blur pass of its own). All blur off, or below Android 12
        // where there is no RenderEffect, uses a readable near-solid
        // tint so sharp content can never bleed through the pill.
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            (roundedDp > 0 || ChatStyle.headerBackgroundBlurDp.value > 0) -> 0.42f
        else -> 0.96f
    }
    val tint = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = a)
    // No border, no glow, no shadow line around the name pill/circles
    // (user order: black shadow nahi hona chahiye) — the hard-frost tint
    // alone defines the piece, identically on every header.
    return this
        .clip(shape)
        .ayxGlassBackdrop(state = backdrop, blurRadiusDp = ayxRoundedBoxBlurRadiusDp(), enabled = blurOn)
        .background(tint)
}

/** 44dp round glass button with instant press-down response. */
@Composable
fun AyxGlassCircle(onClick: () -> Unit, modifier: Modifier = Modifier, transparent: Boolean = false, homeChrome: Boolean = false, enabled: Boolean = true, content: @Composable () -> Unit) {
    val src = remember { MutableInteractionSource() }
    Box(
        modifier
            .ayxPress(src, pressedScale = 0.93f)
            .size(44.dp)
            .ayxGlass(CircleShape, transparent, homeChrome)
            .then(if (enabled) Modifier.clickable(interactionSource = src, indication = null, onClick = onClick) else Modifier),
        contentAlignment = Alignment.Center,
    ) { content() }
}

/** Glass pill that holds the title / search field (centre of the header). */
@Composable
fun AyxGlassPill(modifier: Modifier = Modifier, transparent: Boolean = false, homeChrome: Boolean = false, content: @Composable () -> Unit) {
    val anchors = LocalAyxBlurAnchors.current
    Box(
        modifier.height(44.dp)
            .then(if (anchors != null) Modifier.ayxTopAnchor(anchors) else Modifier)
            .ayxGlass(RoundedCornerShape(24.dp), transparent, homeChrome),
        contentAlignment = Alignment.CenterStart,
    ) { content() }
}

/** Dark-canvas glass look used on full-bleed dark media screens (Status Editor / Viewer / Trimmer). */
@Composable
fun Modifier.ayxDarkGlass(shape: Shape): Modifier {
    val a = maxOf(ChatStyle.headerAlpha(), 0.62f)
    val tint = Color(0xFF1A1E24).copy(alpha = a)
    return this
        .clip(shape)
        .background(tint)
        .border(BorderStroke(1.dp, Color.White.copy(alpha = 0.10f)), shape)
}

/** Round dark-glass action button for dark media overlays, matching [AyxGlassCircle] geometry. */
@Composable
fun AyxDarkGlassCircle(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 42.dp,
    enabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    val src = remember { MutableInteractionSource() }
    Box(
        modifier
            .ayxPress(src, pressedScale = 0.93f)
            .size(size)
            .ayxDarkGlass(CircleShape)
            .clickable(interactionSource = src, indication = null, enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { content() }
}

/** Dark-glass center header pill for Status screens, matching [AyxGlassPill]. */
@Composable
fun AyxDarkGlassPill(
    modifier: Modifier = Modifier,
    height: Dp = 42.dp,
    content: @Composable () -> Unit,
) {
    Box(
        modifier
            .height(height)
            .ayxDarkGlass(RoundedCornerShape(24.dp)),
        contentAlignment = Alignment.CenterStart,
    ) { content() }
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
                    Text(
                        title,
                        color = Color.White,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (subtitle.isNotBlank()) {
                        Text(
                            subtitle,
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
                Text(title, color = Color.White, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (subtitle.isNotBlank()) {
                    Text(subtitle, color = Color.White.copy(alpha = 0.65f), style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
    // Style Blur preview reuses this exact header geometry without the
    // real status-bar inset (the preview box has no status bar).
    applyInsets: Boolean = true,
) {
    Row(
        modifier.ayxAppear(risePx = 0f, initialScale = 1f, removeLayerWhenDone = true)
            .fillMaxWidth()
            .then(if (applyInsets) Modifier.statusBarsPadding().displayCutoutPadding() else Modifier)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        leading()
        Box(Modifier.weight(1f).padding(horizontal = 8.dp)) { AyxGlassPill(Modifier.fillMaxWidth(), transparent, homeChrome) { Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { center() } } }
        Row(horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) { trailing() }
    }
}

/**
 * Records the scrolling content ONCE per frame and binds it to [state]
 * so the floating glass pills (Rounded Box Blur) can sample a blurred
 * slice of what is behind them. Draws the recorded content sharp.
 * [background] is the opaque page colour already behind the content:
 * recorded under it so neither the pill slice nor the progressive
 * zones stay semi-transparent and let sharp content bleed through
 * (the Home header bug; chat never showed it, its wallpaper is inside
 * the recording). API < 31: plain content, no capture.
 */
@Composable
fun Modifier.ayxBackdropCapture(
    state: AyxChromeBackdropState?,
    enabled: Boolean,
    background: Color = Color.Transparent,
): Modifier {
    if (!enabled || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return this
    if (state != null) {
        DisposableEffect(state) {
            onDispose { state.clear() }
        }
    }
    val content = rememberGraphicsLayer()
    return this
        .onGloballyPositioned { coords ->
            val pos = coords.positionInRoot()
            state?.originX = pos.x
            state?.originY = pos.y
        }
        .drawWithContent {
            content.record {
                if (background.alpha > 0f) drawRect(background)
                this@drawWithContent.drawContent()
            }
            state?.let {
                it.contentGeneration++
                it.bind(content)
            }
            drawLayer(content)
        }
}

/**
 * The ONE chrome blur for a screen's scrolling content: progressive
 * edge blur (AyxProgressiveBlur.kt — header zone from the pill text
 * centre up to the status bar, bottom zone from the nav-label /
 * composer text centre down to the screen edge) over a backdrop
 * capture that feeds the Rounded Box pill frost. The header and nav
 * bar are siblings ABOVE this container and register their centres in
 * [anchors]; they are never inside it, so they stay sharp.
 *
 * Capture runs when any visible effect needs it (a progressive zone
 * or the pill frost); each setting can be Off independently.
 */
@Composable
fun Modifier.ayxChromeBlur(
    anchors: AyxBlurAnchors,
    topEnabled: Boolean,
    topRadius: Dp,
    bottomEnabled: Boolean = false,
    bottomRadius: Dp = 0.dp,
    backdropState: AyxChromeBackdropState? = null,
    backdropCaptureEnabled: Boolean = false,
    backdropBackground: Color = Color.Transparent,
    // Style Blur preview overrides; null = live long-press state.
    focusCenterYOverride: Float? = null,
    focusRadiusOverride: Dp? = null,
): Modifier {
    // Long-press focus blur on the real content (see AyxLongPressBlur):
    // radius scales with the menu pop progress.
    val focusCenterY = focusCenterYOverride ?: AyxLongPressBlur.centerY
    val focusRadius = focusRadiusOverride
        ?: (ayxLongPressBlurRadiusDp() * AyxLongPressBlur.progress.coerceIn(0f, 1f))
    val focusOn = focusRadius.value > 0f && !focusCenterY.isNaN()
    val progressive = (topEnabled && topRadius.value > 0f) ||
        (bottomEnabled && bottomRadius.value > 0f) || focusOn
    return this
        .ayxProgressiveBlur(
            anchors = anchors,
            maxRadius = if (topEnabled) topRadius else 0.dp,
            bottomMaxRadius = if (bottomEnabled) bottomRadius else 0.dp,
            enabled = progressive,
            top = topEnabled,
            bottom = bottomEnabled,
            focusCenterY = focusCenterY,
            focusRadius = focusRadius,
        )
        .ayxBackdropCapture(
            state = backdropState,
            enabled = backdropCaptureEnabled || progressive,
            background = backdropBackground,
        )
}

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
    modifier: Modifier = Modifier,
) {
    val navStyle by AyxNaviSettings.naviStyle
    val navHaptics = LocalHapticFeedback.current
    val selC = MaterialTheme.colorScheme.primary
    val dimC = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.74f)
    val pillAlpha = AyxNaviSettings.pillAlpha()
    val backdrop = LocalAyxChromeBackdrop.current
    val blurAnchors = LocalAyxBlurAnchors.current
    val navBlurRadius = ayxNavigationBlurRadiusDp()
    val navBlurSettingOn = ChatStyle.navigationBlurDp.value > 0
    val navBlurActive = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
        backdrop != null &&
        navBlurSettingOn &&
        navBlurRadius.value > 0f
    // Drop the compact graphicsLayer at rest, like the header: a permanent
    // layer can cache the first sharp/empty backdrop draw. The compact
    // animation itself is unchanged while scrolling.
    val compactActive by remember { derivedStateOf { compactProgress() > 0.001f } }
    val motionMod = if (compactActive) {
        modifier.graphicsLayer {
            val p = compactProgress().coerceIn(0f, 1f)
            val scale = 1f - p * 0.08f
            scaleX = scale
            scaleY = scale
            translationY = p * 4f
        }
    } else modifier
    // Real-time pager position (currentPage + offsetFraction) when the
    // caller provides it. The indicator/icon scale read it in layout/draw
    // phase, so a swipe moves the Navi in the same frame — no settled-page
    // wait and no second spring chasing the pager. Settings previews have
    // no pager, so they keep a spring between selected tabs.
    val fallbackPositionState = animateFloatAsState(
        targetValue = selectedTab.coerceIn(0, 2).toFloat(),
        animationSpec = spring(dampingRatio = 0.80f, stiffness = Spring.StiffnessMedium),
        label = "naviPillSlide",
    )
    val positionState: State<Float> = pagerPositionState ?: fallbackPositionState
    val nearestTab by remember(positionState) {
        derivedStateOf { positionState.value.roundToInt().coerceIn(0, 2) }
    }

    if (navStyle == "new") {
        val activeIdx = nearestTab
        val capsuleShape = RoundedCornerShape(31.dp)
        // Same fixed hard-frost tint as the chat/Home header pill; Off
        // or below Android 12 (no RenderEffect) uses the readable
        // near-solid fallback instead of see-through sharp content.
        val tintAlpha = if (navBlurActive) 0.42f else pillAlpha
        Box(
            // No shadow / gradient glow border — flat hairline over hard frost.
            motionMod
                .clip(capsuleShape)
                .ayxGlassBackdrop(backdrop, navBlurRadius, enabled = navBlurActive)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = tintAlpha))
                .border(
                    BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)),
                    capsuleShape,
                ),
        ) {
            Box(
                Modifier
                    .width(242.dp)
                    .height(62.dp)
                    .padding(horizontal = 7.dp, vertical = 6.dp),
            ) {
                Box(
                    Modifier
                        .offset {
                            IntOffset(
                                x = (positionState.value.coerceIn(0f, 2f) * 76.dp.toPx()).roundToInt(),
                                y = 0,
                            )
                        }
                        .width(76.dp)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(25.dp))
                        .background(selC.copy(alpha = 0.18f))
                        .border(1.dp, selC.copy(alpha = 0.30f), RoundedCornerShape(25.dp)),
                )
                Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                    Column(
                        Modifier
                            .width(76.dp)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(25.dp))
                            .ayxPressClick(pressedScale = 0.96f, onClick = { onSelectPage(0) }),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        AyxIcon(
                            Icons.Filled.Home,
                            "Home",
                            tint = if (activeIdx == 0) selC else dimC,
                            modifier = Modifier.size(21.dp).graphicsLayer {
                                val proximity = (1f - abs(positionState.value - 0f)).coerceIn(0f, 1f)
                                val s = 0.96f + 0.12f * proximity
                                scaleX = s
                                scaleY = s
                            },
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            "Home",
                            modifier = if (blurAnchors != null) Modifier.ayxBottomAnchor(blurAnchors) else Modifier,
                            color = if (activeIdx == 0) selC else dimC,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (activeIdx == 0) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                        )
                    }
                    Column(
                        Modifier
                            .width(76.dp)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(25.dp))
                            .ayxPressClick(
                                pressedScale = 0.96f,
                                onClick = { onSelectPage(1) },
                                onLongClick = {
                                    navHaptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onStatusLongPress()
                                },
                            ),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        AyxIcon(
                            Icons.Filled.DonutLarge,
                            "Status",
                            tint = if (activeIdx == 1) selC else dimC,
                            modifier = Modifier.size(21.dp).graphicsLayer {
                                val proximity = (1f - abs(positionState.value - 1f)).coerceIn(0f, 1f)
                                val s = 0.96f + 0.12f * proximity
                                scaleX = s
                                scaleY = s
                            },
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            "Status",
                            color = if (activeIdx == 1) selC else dimC,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (activeIdx == 1) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                        )
                    }
                    Column(
                        Modifier
                            .width(76.dp)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(25.dp))
                            .ayxPressClick(pressedScale = 0.96f, onClick = onOpenSettings),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        AyxIcon(
                            Icons.Filled.Settings,
                            "Settings",
                            tint = if (activeIdx == 2) selC else dimC,
                            modifier = Modifier.size(21.dp).graphicsLayer {
                                val proximity = (1f - abs(positionState.value - 2f)).coerceIn(0f, 1f)
                                val s = 0.96f + 0.12f * proximity
                                scaleX = s
                                scaleY = s
                            },
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            "Settings",
                            color = if (activeIdx == 2) selC else dimC,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (activeIdx == 2) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    } else {
        val classicActiveIdx = nearestTab.coerceIn(0, 1)
        val classicShape = RoundedCornerShape(29.dp)
        val classicAlpha = if (navBlurActive) 0.42f else pillAlpha
        Box(
            motionMod
                .clip(classicShape)
                .ayxGlassBackdrop(backdrop, navBlurRadius, enabled = navBlurActive)
                .background(MaterialTheme.colorScheme.surface.copy(alpha = classicAlpha))
                .border(BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)), classicShape),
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
                    Text("Home", modifier = if (blurAnchors != null) Modifier.ayxBottomAnchor(blurAnchors) else Modifier, color = if (classicActiveIdx == 0) selC else dimC, style = MaterialTheme.typography.labelSmall, fontWeight = if (classicActiveIdx == 0) FontWeight.SemiBold else FontWeight.Normal)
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
                    Text("Status", color = if (classicActiveIdx == 1) selC else dimC, style = MaterialTheme.typography.labelSmall, fontWeight = if (classicActiveIdx == 1) FontWeight.SemiBold else FontWeight.Normal)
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
            val effect = cachedEffect[0] ?: BlurEffect(r, r, TileMode.Clamp).also { cachedEffect[0] = it }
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
