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
    /** Top status-bar & scroll blur radius follows Settings -> Chat Settings -> "Top status bar & scroll blur" (independent from header pill). */
    fun radiusDp(): Dp { val v = ChatStyle.scrollBlurDp.value; return if (v <= 0) 0.dp else (v + 6).dp }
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
    val raw = ChatStyle.headerAlpha()
    val a = if (transparent) minOf(raw, 0.24f) else raw
    val tint = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = a)
    val borderAlpha = if (ChatStyle.headerBlurDp.value == 0 && !transparent) 0.14f else 0.12f
    return this
        .clip(shape)
        .background(tint)
        .border(BorderStroke(1.dp, Color.White.copy(alpha = borderAlpha)), shape)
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
    val scrimColor = MaterialTheme.colorScheme.background
    return this.drawWithContent {
        content.record { this@drawWithContent.drawContent() }
        val h = stripHeight.toPx().coerceIn(0f, size.height)
        drawLayer(content)
        if (h <= 1f) return@drawWithContent
        val w = size.width
        // Two-pass soft Gaussian blur: top 42% (under status bar) is 100% covered
        // so sharp text never bleeds through, then fades out smoothly to 0 before y = h.
        val r = maxRadius.toPx().coerceAtLeast(8f)
        strong.record { drawLayer(content) }; strong.renderEffect = BlurEffect(r, r, TileMode.Clamp)
        soft.record { drawLayer(content) }; soft.renderEffect = BlurEffect(r * 0.5f, r * 0.5f, TileMode.Clamp)
        val passes = listOf(
            soft to arrayOf(0f to Color.Black, 0.55f to Color.Black, 0.96f to Color.Transparent, 1f to Color.Transparent),
            strong to arrayOf(0f to Color.Black, 0.38f to Color.Black, 0.78f to Color.Transparent, 1f to Color.Transparent),
        )
        for ((layer, stops) in passes) {
            drawIntoCanvas { canvas ->
                canvas.saveLayer(Rect(0f, 0f, w, h), Paint())
                drawLayer(layer)
                drawRect(
                    Brush.verticalGradient(*stops, startY = 0f, endY = h),
                    size = androidx.compose.ui.geometry.Size(w, h + 2f),
                    blendMode = BlendMode.DstIn,
                )
                canvas.restore()
            }
        }
        // Subtle soft scrim behind notification bar icons for clean readability
        drawRect(
            brush = Brush.verticalGradient(
                0f to scrimColor.copy(alpha = 0.36f),
                0.45f to scrimColor.copy(alpha = 0.14f),
                1f to Color.Transparent,
                startY = 0f,
                endY = h,
            ),
            size = androidx.compose.ui.geometry.Size(w, h),
        )
    }
}
