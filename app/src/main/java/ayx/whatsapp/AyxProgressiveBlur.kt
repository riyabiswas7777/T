package ayx.whatsapp

import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.pow

/**
 * Progressive edge blur (header = top, navigation bar = bottom). No library.
 *
 *  - TOP    : blur starts just below the vertical CENTRE of the header text and gets
 *             stronger the closer to the top edge of the screen. Deepest at the edge.
 *  - BOTTOM : blur starts just above the vertical CENTRE of the nav-button labels and
 *             gets stronger towards the bottom edge. Deepest at the edge.
 *
 * How it stays clean (no glow, no dark band):
 *  1. the content is recorded ONCE into a GraphicsLayer;
 *  2. outside the blur zones it is drawn sharp;
 *  3. inside a zone the content is NOT drawn sharp underneath. Instead K blurred copies
 *     (radius r*i/K) + the sharp copy are mixed with gradient masks whose weights always
 *     sum to 1, using BlendMode.Plus inside an offscreen layer = an exact cross-fade.
 */
@Stable
class AyxBlurAnchors {
    /** Y (root coordinates, px) of the header text centre. NaN until measured. */
    var topCenterY by mutableFloatStateOf(Float.NaN)
    /** Y (root coordinates, px) of the nav-label centre. NaN until measured. */
    var bottomCenterY by mutableFloatStateOf(Float.NaN)
}

@Composable
fun rememberAyxBlurAnchors(): AyxBlurAnchors = remember { AyxBlurAnchors() }

/**
 * Long-press context menu focus, shared between the overlay (which
 * sets it) and every screen's ayxChromeBlur content (which blurs).
 * The blur happens on the REAL content in the main window — the
 * overlay dialog above stays transparent over it, so the header
 * pill/name, navigation capsule and chat type box (siblings above
 * the content, never inside it) stay perfectly sharp.
 */
object AyxLongPressBlur {
    /** Window Y of the long-pressed item's centre. NaN = no menu open. */
    var centerY by mutableFloatStateOf(Float.NaN)
    /** 0..1 pop progress of the menu; scales the blur radius. */
    var progress by mutableFloatStateOf(0f)

    fun show(centerY: Float) {
        this.centerY = centerY
    }

    fun hide() {
        centerY = Float.NaN
        progress = 0f
    }
}

/** Put on the header pill (or its title Text). */
fun Modifier.ayxTopAnchor(a: AyxBlurAnchors): Modifier =
    onGloballyPositioned { a.topCenterY = it.positionInRoot().y + it.size.height / 2f }

/** Put on a nav-bar label Text (or the nav row if icon+label are centred together). */
fun Modifier.ayxBottomAnchor(a: AyxBlurAnchors): Modifier =
    onGloballyPositioned { a.bottomCenterY = it.positionInRoot().y + it.size.height / 2f }

/**
 * Apply to the container that holds the SCROLLING content (list / chat / wallpaper).
 * The header and the nav bar must be SIBLINGS drawn ABOVE this container, never inside it,
 * otherwise they get blurred too.
 *
 * @param maxRadius deepest blur at the screen edge (e.g. the "Header Background Blur" dp; 0 = off)
 * @param levels    number of blurred copies (3-5). 4 is smooth and still cheap.
 * @param gamma     >1 = gentler start near the text centre, stronger near the edge.
 */
@Composable
fun Modifier.ayxProgressiveBlur(
    anchors: AyxBlurAnchors,
    maxRadius: Dp,
    // Bottom-zone radius; defaults to maxRadius. The app's existing
    // separate "Navigation Bar Blur" setting passes its own value here.
    bottomMaxRadius: Dp = maxRadius,
    enabled: Boolean = true,
    top: Boolean = true,
    bottom: Boolean = true,
    levels: Int = 4,
    gamma: Float = 1.6f,
    topStartOffset: Dp = 4.dp,      // blur begins this far BELOW the header text centre
    bottomStartOffset: Dp = 4.dp,   // blur begins this far ABOVE the nav label centre
    // Long-press focus blur (middle zone): centre Y in window/root
    // coords + deepest radius. NaN / 0 = off.
    focusCenterY: Float = Float.NaN,
    focusRadius: Dp = 0.dp,
): Modifier {
    val focusOn = focusRadius.value > 0f && !focusCenterY.isNaN()
    if (!enabled || Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
        (maxRadius.value <= 0f && bottomMaxRadius.value <= 0f && !focusOn)
    ) return this
    val k = levels.coerceIn(2, 6)
    val src = rememberGraphicsLayer()
    val topLayers = List(k) { rememberGraphicsLayer() }
    val botLayers = List(k) { rememberGraphicsLayer() }
    val midLayers = List(k) { rememberGraphicsLayer() }
    var containerTop by remember { mutableFloatStateOf(0f) }
    return this
        .onGloballyPositioned { containerTop = it.positionInRoot().y }
        .drawWithContent {
            val w = size.width
            val h = size.height
            src.record(this, layoutDirection, IntSize(w.toInt(), h.toInt())) { this@drawWithContent.drawContent() }
            val r = maxRadius.toPx()
            val topH = if (top && maxRadius.value > 0f && !anchors.topCenterY.isNaN())
                (anchors.topCenterY - containerTop + topStartOffset.toPx()).coerceIn(0f, h) else 0f
            val botY = if (bottom && bottomMaxRadius.value > 0f && !anchors.bottomCenterY.isNaN())
                (anchors.bottomCenterY - containerTop - bottomStartOffset.toPx()).coerceIn(topH, h) else h
            // 1) sharp content between the zones. When the long-press
            //    focus blur is on it owns the middle zone instead (its
            //    cross-fade includes the sharp copy, weights sum to 1),
            //    so no sharp copy is drawn underneath to glow through.
            if (!focusOn) clipRect(0f, topH, w, botY) { drawLayer(src) }
            // 2) progressive edge zones (header / navigation)
            if (topH > 1f && r > 0f) blurZone(src, topLayers, r, 0f, topH, true, gamma)
            val rb = bottomMaxRadius.toPx()
            if (botY < h - 1f && rb > 0f) blurZone(src, botLayers, rb, botY, h - botY, false, gamma)
            // 3) long-press focus zone: same progressive cross-fade,
            //    strength halka near the focused item, deep away from
            //    it, and ramping from 0 at the header/nav text centre
            //    lines so it starts exactly where the edge blur ends.
            if (focusOn && botY > topH + 1f) {
                val focusY = (focusCenterY - containerTop).coerceIn(topH, botY)
                val topCenter = if (anchors.topCenterY.isNaN()) topH
                    else (anchors.topCenterY - containerTop).coerceIn(0f, h)
                val botCenter = if (anchors.bottomCenterY.isNaN()) botY
                    else (anchors.bottomCenterY - containerTop).coerceIn(0f, h)
                val rampPx = 140.dp.toPx()
                blurProfileZone(src, midLayers, focusRadius.toPx(), topH, botY - topH, gamma) { y ->
                    val dist = kotlin.math.abs(y - focusY)
                    val away = (dist / (h * 0.55f)).coerceIn(0f, 1f)
                    val focusS = 0.35f + 0.65f * away.pow(0.8f)
                    val rampTop = ((y - topCenter) / rampPx).coerceIn(0f, 1f)
                    val rampBot = ((botCenter - y) / rampPx).coerceIn(0f, 1f)
                    (focusS * rampTop * rampBot).coerceIn(0f, 1f)
                }
            }
        }
}

private fun DrawScope.blurZone(
    src: GraphicsLayer,
    layers: List<GraphicsLayer>,
    radius: Float,
    zoneTop: Float,
    zoneH: Float,
    fromTop: Boolean,
    gamma: Float,
) {
    val k = layers.size
    val w = size.width
    // blurred copies only cover the zone + a margin (so the blur sees real pixels below / above the zone)
    val margin = radius * 2f
    val regionTop = (if (fromTop) 0f else zoneTop - margin).coerceAtLeast(0f).toInt()
    val regionBottom = (if (fromTop) zoneH + margin else size.height).coerceAtMost(size.height).toInt()
    val regionH = (regionBottom - regionTop).coerceAtLeast(1)
    layers.forEachIndexed { idx, layer ->
        val rad = radius * (idx + 1) / k
        layer.record(this, layoutDirection, IntSize(w.toInt(), regionH)) {
            translate(top = -regionTop.toFloat()) { drawLayer(src) }
        }
        layer.topLeft = IntOffset(0, regionTop)
        layer.renderEffect = BlurEffect(rad, rad, TileMode.Clamp)
    }
    // level i reaches full weight at distance ts[i] from the start line (0 = start line, 1 = screen edge)
    val ts = FloatArray(k + 1) { (it / k.toFloat()).pow(1f / gamma) }
    val zone = Rect(0f, zoneTop, w, zoneTop + zoneH)
    drawIntoCanvas { canvas ->
        canvas.save()
        canvas.clipRect(zone)
        canvas.saveLayer(zone, Paint())                       // offscreen: the cross-faded result
        for (i in 0..k) {
            val layer = if (i == 0) src else layers[i - 1]    // i = 0 -> sharp copy
            canvas.saveLayer(zone, Paint().apply { blendMode = BlendMode.Plus })   // add = weighted sum
            drawLayer(layer)
            drawRect(
                brush = Brush.verticalGradient(*maskStops(i, k, ts, fromTop), startY = zoneTop, endY = zoneTop + zoneH),
                topLeft = Offset(0f, zoneTop),
                size = Size(w, zoneH),
                blendMode = BlendMode.DstIn,                  // keep only this level's weight
            )
            canvas.restore()
        }
        canvas.restore()
        canvas.restore()
    }
}

/**
 * Progressive blur with an arbitrary strength profile: [strengthAt]
 * gives 0 (sharp) .. 1 (deepest) for a container Y inside the zone.
 * Same Plus cross-fade as [blurZone]; weights sum to 1 at every y.
 */
private fun DrawScope.blurProfileZone(
    src: GraphicsLayer,
    layers: List<GraphicsLayer>,
    radius: Float,
    zoneTop: Float,
    zoneH: Float,
    gamma: Float,
    strengthAt: (Float) -> Float,
) {
    val k = layers.size
    val w = size.width
    val margin = radius * 2f
    val regionTop = (zoneTop - margin).coerceAtLeast(0f).toInt()
    val regionBottom = (zoneTop + zoneH + margin).coerceAtMost(size.height).toInt()
    val regionH = (regionBottom - regionTop).coerceAtLeast(1)
    layers.forEachIndexed { idx, layer ->
        val rad = radius * (idx + 1) / k
        layer.record(this, layoutDirection, IntSize(w.toInt(), regionH)) {
            translate(top = -regionTop.toFloat()) { drawLayer(src) }
        }
        layer.topLeft = IntOffset(0, regionTop)
        layer.renderEffect = BlurEffect(rad, rad, TileMode.Clamp)
    }
    val ts = FloatArray(k + 1) { (it / k.toFloat()).pow(1f / gamma) }
    // Sample the profile; mask stops per level from the same samples.
    val samples = 25
    val fracs = FloatArray(samples) { it / (samples - 1f) }
    val strengths = FloatArray(samples) { strengthAt(zoneTop + fracs[it] * zoneH) }
    val zone = Rect(0f, zoneTop, w, zoneTop + zoneH)
    drawIntoCanvas { canvas ->
        canvas.save()
        canvas.clipRect(zone)
        canvas.saveLayer(zone, Paint())
        for (i in 0..k) {
            val layer = if (i == 0) src else layers[i - 1]
            canvas.saveLayer(zone, Paint().apply { blendMode = BlendMode.Plus })
            drawLayer(layer)
            val stops = Array(samples) { j ->
                fracs[j] to Color(0f, 0f, 0f, levelAlpha(i, k, ts, strengths[j]))
            }
            drawRect(
                brush = Brush.verticalGradient(*stops, startY = zoneTop, endY = zoneTop + zoneH),
                topLeft = Offset(0f, zoneTop),
                size = Size(w, zoneH),
                blendMode = BlendMode.DstIn,
            )
            canvas.restore()
        }
        canvas.restore()
        canvas.restore()
    }
}

/** Weight of blur level [i] at normalised strength [t] (0 sharp .. 1 deepest). */
private fun levelAlpha(i: Int, k: Int, ts: FloatArray, t: Float): Float {
    val c = ts[i]
    return if (t < c) {
        if (i == 0) 1f else ((t - ts[i - 1]) / (c - ts[i - 1])).coerceIn(0f, 1f)
    } else {
        if (i == k) 1f else (1f - (t - c) / (ts[i + 1] - c)).coerceIn(0f, 1f)
    }
}

/** Alpha mask of level i along the zone. Weights of all levels sum to 1 at every y. */
private fun maskStops(i: Int, k: Int, ts: FloatArray, fromTop: Boolean): Array<Pair<Float, Color>> {
    fun alphaAt(t: Float): Float = levelAlpha(i, k, ts, t)
    val bps = (ts.toList() + listOf(0f, 1f)).distinct().sorted()
    val pts = bps.map { t -> (if (fromTop) 1f - t else t) to Color(0f, 0f, 0f, alphaAt(t)) }
    return pts.sortedBy { it.first }.toTypedArray()
}
