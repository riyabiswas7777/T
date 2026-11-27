package ayx.whatsapp

import android.content.Context
import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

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
object AyxHeaderSettings {
    val floating = mutableStateOf(true)      // new floating header on home + chat
    val scrollBlur = mutableStateOf(true)    // blur content under the header
    val blurDp = mutableIntStateOf(18)       // strongest blur radius
    val steps = listOf(8, 12, 18, 24)
    private var prefs: android.content.SharedPreferences? = null

    fun init(ctx: Context) {
        if (prefs != null) return
        prefs = ctx.getSharedPreferences("ayxheader", Context.MODE_PRIVATE)
        floating.value = prefs!!.getBoolean("floating", true)
        scrollBlur.value = prefs!!.getBoolean("scrollBlur", true)
        blurDp.intValue = prefs!!.getInt("blurDp", 18)
    }
    fun setFloating(on: Boolean) { floating.value = on; prefs?.edit()?.putBoolean("floating", on)?.apply() }
    fun setScrollBlur(on: Boolean) { scrollBlur.value = on; prefs?.edit()?.putBoolean("scrollBlur", on)?.apply() }
    fun setBlurDp(dp: Int) { blurDp.intValue = dp; prefs?.edit()?.putInt("blurDp", dp)?.apply() }
}

/** Frosted glass look shared by every piece: tint + diagonal sheen + 1dp white outline. */
@Composable
fun Modifier.ayxGlass(shape: Shape): Modifier {
    val tint = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.55f)
    return this
        .clip(shape)
        .background(tint)
        .background(Brush.linearGradient(listOf(Color.White.copy(alpha = 0.14f), Color.Transparent, Color.White.copy(alpha = 0.03f))))
        .border(BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)), shape)
}

/** 44dp round glass button. */
@Composable
fun AyxGlassCircle(onClick: () -> Unit, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(
        modifier.size(44.dp).ayxGlass(CircleShape).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { content() }
}

/** Glass pill that holds the title (centre of the header). */
@Composable
fun AyxGlassPill(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(
        modifier.height(44.dp).ayxGlass(RoundedCornerShape(24.dp)),
        contentAlignment = Alignment.Center,
    ) { content() }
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
) {
    Row(
        Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        leading()
        Box(Modifier.weight(1f).padding(horizontal = 8.dp)) { AyxGlassPill(Modifier.fillMaxWidth()) { center() } }
        Row(horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) { trailing() }
    }
}

/**
 * Progressive blur of everything drawn by this node inside the top
 * [stripHeight]. Place it on the container that holds the scrolling content.
 */
@Composable
fun Modifier.ayxTopBlur(stripHeight: Dp, enabled: Boolean, maxRadius: Dp): Modifier {
    if (!enabled || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return this
    val content = rememberGraphicsLayer()
    val soft = rememberGraphicsLayer()
    val strong = rememberGraphicsLayer()
    return this.drawWithContent {
        content.record { this@drawWithContent.drawContent() }
        drawLayer(content)
        val h = stripHeight.toPx().coerceAtMost(size.height)
        if (h <= 0f) return@drawWithContent
        // (layer, radius, mask-fade-end as a fraction of the strip)
        val passes = listOf(Triple(soft, maxRadius.toPx() * 0.4f, 1f), Triple(strong, maxRadius.toPx(), 0.65f))
        for ((layer, radius, fadeEnd) in passes) {
            layer.record { drawLayer(content) }
            layer.renderEffect = BlurEffect(radius, radius, TileMode.Clamp)
            drawIntoCanvas { canvas ->
                val bounds = Rect(0f, 0f, size.width, h)
                canvas.saveLayer(bounds, Paint())
                drawLayer(layer)
                // mask: opaque at the very top, transparent by the end of the strip
                drawRect(
                    Brush.verticalGradient(0f to Color.Black, fadeEnd to Color.Transparent, 1f to Color.Transparent, startY = 0f, endY = h),
                    size = androidx.compose.ui.geometry.Size(size.width, h),
                    blendMode = BlendMode.DstIn,
                )
                canvas.restore()
            }
        }
    }
}
