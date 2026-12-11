package ayx.whatsapp

import android.content.Context
import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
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
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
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

/** Dark-canvas glass look used on full-bleed dark media screens (Status Editor / Viewer / Trimmer). */
@Composable
fun Modifier.ayxDarkGlass(shape: Shape): Modifier {
    val a = maxOf(ChatStyle.headerAlpha(), 0.62f)
    val tint = Color(0xFF1A1E24).copy(alpha = a)
    val borderAlpha = if (ChatStyle.headerBlurDp.value == 0) 0.18f else 0.14f
    return this
        .clip(shape)
        .background(tint)
        .border(BorderStroke(1.dp, Color.White.copy(alpha = borderAlpha)), shape)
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
    Box(
        modifier
            .size(size)
            .ayxDarkGlass(CircleShape)
            .clickable(enabled = enabled, onClick = onClick),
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
) {
    Row(
        Modifier.fillMaxWidth().statusBarsPadding().displayCutoutPadding().padding(horizontal = 10.dp, vertical = 8.dp),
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
/**
 * Alight Motion style progressive Gaussian blur inside the top [stripHeight].
 * True complementary cross-fade (sharp content fades out at the top while
 * a single clean Gaussian BlurEffect fades in) — ZERO double-layer glow light,
 * ZERO scrim haze, and ZERO sharp text bleeding behind notification icons.
 * Android 12+ only (RenderEffect); older devices get plain content.
 */
@Composable
fun Modifier.ayxTopBlur(stripHeight: Dp, enabled: Boolean, maxRadius: Dp): Modifier {
    if (!enabled || Build.VERSION.SDK_INT < Build.VERSION_CODES.S || maxRadius.value <= 0f) return this
    val content = rememberGraphicsLayer()
    val blurred = rememberGraphicsLayer()
    return this.drawWithContent {
        content.record { this@drawWithContent.drawContent() }
        val h = stripHeight.toPx().coerceIn(0f, size.height)
        if (h <= 1f) {
            drawLayer(content)
            return@drawWithContent
        }
        val w = size.width
        val r = maxRadius.toPx().coerceAtLeast(10f)
        // Boot-lag fix: the blurred layer is STRIP-sized, not full-screen.
        // Before, the blur RenderEffect + both saveLayers processed the
        // whole 1080x2400 surface every frame (scroll + every poll
        // recomposition during gateway history sync) — the top strip is
        // only ~15% of the height, so this cuts the blur GPU cost ~6x
        // with identical visuals.
        blurred.record(density, layoutDirection, IntSize(w.toInt().coerceAtLeast(1), h.toInt().coerceAtLeast(1))) { drawLayer(content) }
        blurred.renderEffect = BlurEffect(r, r, TileMode.Clamp)

        // 0. Sharp content below the strip: plain clipped layer draw,
        // no saveLayer at all.
        drawIntoCanvas { canvas ->
            canvas.save()
            canvas.clipRect(Rect(0f, h, w, size.height))
            drawLayer(content)
            canvas.restore()
        }
        // 1. Sharp content in the strip: cut out top 0..38% and smoothly fade in from 38%..100%
        drawIntoCanvas { canvas ->
            canvas.saveLayer(Rect(0f, 0f, w, h), Paint())
            drawLayer(content)
            drawRect(
                Brush.verticalGradient(
                    0f to Color.Black,
                    0.38f to Color.Black,
                    0.72f to Color.Black.copy(alpha = 0.45f),
                    1f to Color.Transparent,
                    startY = 0f,
                    endY = h,
                ),
                size = androidx.compose.ui.geometry.Size(w, h + 2f),
                blendMode = BlendMode.DstOut,
            )
            canvas.restore()
        }

        // 2. Pure Gaussian-blurred layer: 100% opaque on top 0..38%, smoothly fades to 0% at 100%
        drawIntoCanvas { canvas ->
            canvas.saveLayer(Rect(0f, 0f, w, h), Paint())
            drawLayer(blurred)
            drawRect(
                Brush.verticalGradient(
                    0f to Color.Black,
                    0.38f to Color.Black,
                    0.72f to Color.Black.copy(alpha = 0.55f),
                    1f to Color.Transparent,
                    startY = 0f,
                    endY = h,
                ),
                size = androidx.compose.ui.geometry.Size(w, h + 2f),
                blendMode = BlendMode.DstIn,
            )
            canvas.restore()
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
    return this
        .onGloballyPositioned { coords ->
            val pos = coords.positionInRoot()
            capX = pos.x
            capY = pos.y
        }
        .drawBehind {
            val w = size.width
            val h = size.height
            if (w <= 0f || h <= 0f) return@drawBehind
            val mLayer = state.mediaLayer
            val bLayer = state.blurLayer
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && mLayer != null && bLayer != null && state.ready > 0f) {
                val r = blurRadiusDp.toPx().coerceAtLeast(8f)
                bLayer.renderEffect = BlurEffect(r, r, TileMode.Clamp)
                bLayer.record {
                    translate(left = state.originX - capX, top = state.originY - capY) {
                        drawLayer(mLayer)
                    }
                }
                clipRect(0f, 0f, w, h) {
                    drawLayer(bLayer)
                }
            }
            drawRect(
                Brush.verticalGradient(
                    listOf(
                        Color(0xFF141820).copy(alpha = tintAlpha),
                        Color(0xFF0A0D12).copy(alpha = (tintAlpha + 0.14f).coerceAtMost(0.86f)),
                    ),
                ),
            )
            val borderPx = 0.75.dp.toPx()
            drawRect(Color.White.copy(alpha = 0.16f), size = androidx.compose.ui.geometry.Size(w, borderPx))
            drawRect(
                Color.White.copy(alpha = 0.12f),
                topLeft = androidx.compose.ui.geometry.Offset(0f, (h - borderPx).coerceAtLeast(0f)),
                size = androidx.compose.ui.geometry.Size(w, borderPx),
            )
        }
}
