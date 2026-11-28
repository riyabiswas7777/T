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
import androidx.compose.ui.graphics.drawscope.clipRect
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
    /** Blur radius follows Settings -> Chat style -> "Chat header blur" (Off = no blur). */
    fun radiusDp(): Dp { val v = ChatStyle.headerBlurDp.value; return if (v <= 0) 0.dp else (v + 6).dp }
    private var prefs: android.content.SharedPreferences? = null

    fun init(ctx: Context) {
        if (prefs != null) return
        prefs = ctx.getSharedPreferences("ayxheader", Context.MODE_PRIVATE)
        floating.value = prefs!!.getBoolean("floating", true)
        scrollBlur.value = prefs!!.getBoolean("scrollBlur", true)
    }
    fun setFloating(on: Boolean) { floating.value = on; prefs?.edit()?.putBoolean("floating", on)?.apply() }
    fun setScrollBlur(on: Boolean) { scrollBlur.value = on; prefs?.edit()?.putBoolean("scrollBlur", on)?.apply() }
}

/**
 * Glass look shared by every header piece. v311: NO sheen / light glow any more.
 * The tint follows "Chat header blur" (higher = more see-through); on settings
 * and sub-screens ([transparent]) it is even lighter. Only a thin outline stays.
 */
@Composable
fun Modifier.ayxGlass(shape: Shape, transparent: Boolean = false): Modifier {
    val a = (ChatStyle.headerAlpha() - 0.35f).coerceIn(0.12f, 0.65f)
    val tint = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = if (transparent) minOf(a, 0.16f) else a)
    return this
        .clip(shape)
        .background(tint)
        .border(BorderStroke(1.dp, Color.White.copy(alpha = 0.20f)), shape)
}

/** 44dp round glass button. */
@Composable
fun AyxGlassCircle(onClick: () -> Unit, modifier: Modifier = Modifier, transparent: Boolean = false, content: @Composable () -> Unit) {
    Box(
        modifier.size(44.dp).ayxGlass(CircleShape, transparent).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { content() }
}

/** Glass pill that holds the title / search field (centre of the header). */
@Composable
fun AyxGlassPill(modifier: Modifier = Modifier, transparent: Boolean = false, content: @Composable () -> Unit) {
    Box(
        modifier.height(44.dp).ayxGlass(RoundedCornerShape(24.dp), transparent),
        contentAlignment = Alignment.CenterStart,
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
    transparent: Boolean = false,
) {
    Row(
        Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        leading()
        Box(Modifier.weight(1f).padding(horizontal = 8.dp)) { AyxGlassPill(Modifier.fillMaxWidth(), transparent) { Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { center() } } }
        Row(horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) { trailing() }
    }
}

/**
 * Progressive blur of everything drawn by this node inside the top
 * [stripHeight]. v311: a true CROSSFADE (strong blur -> soft blur -> sharp) —
 * the sharp content is NOT drawn under the blur any more, which is what made
 * bright avatars / emoji "glow" in v310. Place it on the container that holds
 * the scrolling content. Android 12+ only (RenderEffect); older = plain content.
 */
@Composable
fun Modifier.ayxTopBlur(stripHeight: Dp, enabled: Boolean, maxRadius: Dp): Modifier {
    if (!enabled || Build.VERSION.SDK_INT < Build.VERSION_CODES.S || maxRadius.value <= 0f) return this
    val content = rememberGraphicsLayer()
    val soft = rememberGraphicsLayer()
    val strong = rememberGraphicsLayer()
    return this.drawWithContent {
        content.record { this@drawWithContent.drawContent() }
        val h = stripHeight.toPx().coerceIn(0f, size.height)
        if (h <= 1f) { drawLayer(content); return@drawWithContent }
        val w = size.width
        // 1) everything below the strip: sharp
        clipRect(left = 0f, top = h, right = w, bottom = size.height) { drawLayer(content) }
        // 2) inside the strip: draw bottom-to-top with full-opaque backing under each
        //    fade-out so Porter-Duff SrcOver never drops below 1.0 alpha (0.5 over 0.5
        //    would be 0.75 and let the dark window background bleed through as a band).
        val r = maxRadius.toPx()
        strong.record { drawLayer(content) }; strong.renderEffect = BlurEffect(r, r, TileMode.Clamp)
        soft.record { drawLayer(content) }; soft.renderEffect = BlurEffect(r * 0.4f, r * 0.4f, TileMode.Clamp)
        val passes = listOf(
            content to arrayOf(0f to Color.Transparent, 0.55f to Color.Transparent, 0.60f to Color.Black, 1f to Color.Black),
            soft to arrayOf(0f to Color.Transparent, 0.15f to Color.Transparent, 0.20f to Color.Black, 0.60f to Color.Black, 1f to Color.Transparent),
            strong to arrayOf(0f to Color.Black, 0.20f to Color.Black, 0.60f to Color.Transparent, 1f to Color.Transparent),
        )
        for ((layer, stops) in passes) {
            drawIntoCanvas { canvas ->
                canvas.saveLayer(Rect(0f, 0f, w, h), Paint())
                drawLayer(layer)
                drawRect(
                    Brush.verticalGradient(*stops, startY = 0f, endY = h),
                    size = androidx.compose.ui.geometry.Size(w, h),
                    blendMode = BlendMode.DstIn,
                )
                canvas.restore()
            }
        }
    }
}
