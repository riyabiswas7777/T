package ayx.whatsapp

import ayx.whatsapp.core.ayxPress

import android.os.Build
import android.view.WindowManager
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

enum class IosGlyph {
    REPLY,
    FORWARD,
    COPY,
    PIN,
    UNPIN,
    EDIT,
    INFO,
    SELECT,
    DELETE,
    MUTE,
    UNMUTE,
    HIDE,
    UNHIDE,
    LOCK,
    UNLOCK,
    VIEW,
    OPEN_CHAT,
    SAVE,
}

data class IosMenuAction(
    val label: String,
    val glyph: IosGlyph,
    val destructive: Boolean = false,
    val accentTint: Color? = null,
    // M3 material icon (Translate jaisi action ke liye); null = glyph.
    val materialIcon: ImageVector? = null,
    val onClick: () -> Unit,
)

// Long-press surfaces follow the APP theme (light/dusk/dark/OLED + palette),
// never the system dark-mode flag: in a light app theme on a dark-mode phone
// these used to stay black with unreadable dark text on top.
@Composable
private fun iosFrostedBg(): Color =
    if (MaterialTheme.colorScheme.surface.luminance() < 0.5f) Color(0xDC242329)
    else MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.94f)

@Composable
private fun iosPluginGlassBg(): Color =
    if (MaterialTheme.colorScheme.surface.luminance() < 0.5f) Color(0xD4242329)
    else MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.88f)

@Composable
private fun iosFrostedBorder(): Color =
    if (MaterialTheme.colorScheme.surface.luminance() < 0.5f) Color.White.copy(alpha = 0.14f)
    else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)

@Composable
private fun iosDividerColor(): Color =
    if (MaterialTheme.colorScheme.surface.luminance() < 0.5f) Color.White.copy(alpha = 0.06f)
    else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.07f)

@Composable
private fun iosTextColor(): Color = MaterialTheme.colorScheme.onSurface

private val IOS_DESTRUCTIVE_RED = Color(0xFFFF453A)

/**
 * Crisp 24x24 virtual canvas vector strokes matching iOS context-menu iconography
 * (paper-plane Forward, curved Reply, overlapping-sheets Copy, sleek Trash, tilted Pin, etc.).
 */
@Composable
fun IosMenuGlyph(
    glyph: IosGlyph,
    tint: Color,
    modifier: Modifier = Modifier.size(19.dp),
) {
    Canvas(modifier) {
        val u = size.minDimension / 24f
        val stroke = Stroke(width = 1.75f * u, cap = StrokeCap.Round, join = StrokeJoin.Round)
        fun p(x: Float, y: Float) = Offset(x * u, y * u)

        when (glyph) {
            IosGlyph.REPLY -> {
                val arrow = Path().apply {
                    moveTo(9.5f * u, 7.5f * u)
                    lineTo(4.2f * u, 12f * u)
                    lineTo(9.5f * u, 16.5f * u)
                }
                drawPath(arrow, tint, style = stroke)
                val tail = Path().apply {
                    moveTo(4.6f * u, 12f * u)
                    lineTo(14.5f * u, 12f * u)
                    cubicTo(18.5f * u, 12f * u, 20f * u, 14.3f * u, 20f * u, 18f * u)
                }
                drawPath(tail, tint, style = stroke)
            }

            IosGlyph.FORWARD -> {
                val plane = Path().apply {
                    moveTo(20.5f * u, 4f * u)
                    lineTo(3.5f * u, 10.6f * u)
                    lineTo(10.8f * u, 13.4f * u)
                    lineTo(13.6f * u, 20.5f * u)
                    close()
                }
                drawPath(plane, tint, style = stroke)
                drawLine(tint, p(20.2f, 4.3f), p(10.8f, 13.4f), strokeWidth = stroke.width, cap = StrokeCap.Round)
            }

            IosGlyph.COPY -> {
                drawRoundRect(
                    color = tint,
                    topLeft = p(8.5f, 8.5f),
                    size = Size(11.5f * u, 12f * u),
                    cornerRadius = CornerRadius(2.4f * u, 2.4f * u),
                    style = stroke,
                )
                val back = Path().apply {
                    moveTo(5.8f * u, 15.5f * u)
                    lineTo(5f * u, 15.5f * u)
                    cubicTo(4.2f * u, 15.5f * u, 4f * u, 15f * u, 4f * u, 14f * u)
                    lineTo(4f * u, 5.5f * u)
                    cubicTo(4f * u, 4.3f * u, 4.5f * u, 3.8f * u, 5.7f * u, 3.8f * u)
                    lineTo(14f * u, 3.8f * u)
                    cubicTo(15f * u, 3.8f * u, 15.5f * u, 4.3f * u, 15.5f * u, 5.3f * u)
                }
                drawPath(back, tint, style = stroke)
            }

            IosGlyph.PIN, IosGlyph.UNPIN -> {
                drawTiltedPin(u, tint, stroke)
                if (glyph == IosGlyph.UNPIN) {
                    drawLine(tint, p(4f, 4f), p(20f, 20f), strokeWidth = 1.9f * u, cap = StrokeCap.Round)
                }
            }

            IosGlyph.EDIT -> {
                val pencil = Path().apply {
                    moveTo(16.6f * u, 4.4f * u)
                    lineTo(19.6f * u, 7.4f * u)
                    lineTo(8.5f * u, 18.5f * u)
                    lineTo(4.2f * u, 19.8f * u)
                    lineTo(5.5f * u, 15.5f * u)
                    close()
                }
                drawPath(pencil, tint, style = stroke)
                drawLine(tint, p(14.5f, 6.5f), p(17.5f, 9.5f), strokeWidth = stroke.width, cap = StrokeCap.Round)
            }

            IosGlyph.INFO -> {
                drawCircle(tint, radius = 9f * u, center = p(12f, 12f), style = stroke)
                drawLine(tint, p(12f, 11f), p(12f, 16.5f), strokeWidth = stroke.width, cap = StrokeCap.Round)
                drawCircle(tint, radius = 1.05f * u, center = p(12f, 7.8f))
            }

            IosGlyph.SELECT -> {
                drawCircle(tint, radius = 9f * u, center = p(12f, 12f), style = stroke)
                val check = Path().apply {
                    moveTo(8.2f * u, 12.2f * u)
                    lineTo(10.8f * u, 14.8f * u)
                    lineTo(16f * u, 9.4f * u)
                }
                drawPath(check, tint, style = stroke)
            }

            IosGlyph.DELETE -> {
                drawLine(tint, p(4.5f, 6.5f), p(19.5f, 6.5f), strokeWidth = stroke.width, cap = StrokeCap.Round)
                val topHandle = Path().apply {
                    moveTo(9.2f * u, 6.5f * u)
                    lineTo(9.2f * u, 4.4f * u)
                    lineTo(14.8f * u, 4.4f * u)
                    lineTo(14.8f * u, 6.5f * u)
                }
                drawPath(topHandle, tint, style = stroke)
                val body = Path().apply {
                    moveTo(6.3f * u, 6.7f * u)
                    lineTo(7.4f * u, 19.2f * u)
                    cubicTo(7.5f * u, 20f * u, 8.2f * u, 20.5f * u, 9f * u, 20.5f * u)
                    lineTo(15f * u, 20.5f * u)
                    cubicTo(15.8f * u, 20.5f * u, 16.5f * u, 20f * u, 16.6f * u, 19.2f * u)
                    lineTo(17.7f * u, 6.7f * u)
                }
                drawPath(body, tint, style = stroke)
                drawLine(tint, p(10.2f, 10.2f), p(10.5f, 16.8f), strokeWidth = stroke.width, cap = StrokeCap.Round)
                drawLine(tint, p(13.8f, 10.2f), p(13.5f, 16.8f), strokeWidth = stroke.width, cap = StrokeCap.Round)
            }

            IosGlyph.MUTE, IosGlyph.UNMUTE -> {
                val bell = Path().apply {
                    moveTo(6.5f * u, 16f * u)
                    lineTo(6.5f * u, 10.5f * u)
                    cubicTo(6.5f * u, 7f * u, 8.8f * u, 4.8f * u, 12f * u, 4.8f * u)
                    cubicTo(15.2f * u, 4.8f * u, 17.5f * u, 7f * u, 17.5f * u, 10.5f * u)
                    lineTo(17.5f * u, 16f * u)
                    lineTo(19.4f * u, 17.5f * u)
                    lineTo(4.6f * u, 17.5f * u)
                    close()
                }
                drawPath(bell, tint, style = stroke)
                val clapper = Path().apply {
                    moveTo(10f * u, 18.2f * u)
                    cubicTo(10.4f * u, 20f * u, 13.6f * u, 20f * u, 14f * u, 18.2f * u)
                }
                drawPath(clapper, tint, style = stroke)
                if (glyph == IosGlyph.MUTE) {
                    drawLine(tint, p(4f, 4f), p(20f, 20f), strokeWidth = 1.9f * u, cap = StrokeCap.Round)
                }
            }

            IosGlyph.HIDE, IosGlyph.UNHIDE, IosGlyph.VIEW -> {
                val eye = Path().apply {
                    moveTo(3f * u, 12f * u)
                    cubicTo(6.2f * u, 6.8f * u, 17.8f * u, 6.8f * u, 21f * u, 12f * u)
                    cubicTo(17.8f * u, 17.2f * u, 6.2f * u, 17.2f * u, 3f * u, 12f * u)
                    close()
                }
                drawPath(eye, tint, style = stroke)
                drawCircle(tint, radius = 2.7f * u, center = p(12f, 12f), style = stroke)
                if (glyph == IosGlyph.HIDE) {
                    drawLine(tint, p(4f, 4f), p(20f, 20f), strokeWidth = 1.9f * u, cap = StrokeCap.Round)
                }
            }

            IosGlyph.LOCK, IosGlyph.UNLOCK -> {
                drawRoundRect(
                    color = tint,
                    topLeft = p(5.5f, 10.5f),
                    size = Size(13f * u, 9.8f * u),
                    cornerRadius = CornerRadius(2.6f * u, 2.6f * u),
                    style = stroke,
                )
                val shackle = Path().apply {
                    moveTo(8.3f * u, 10.5f * u)
                    lineTo(8.3f * u, 7.6f * u)
                    cubicTo(8.3f * u, 4.4f * u, 15.7f * u, 4.4f * u, 15.7f * u, if (glyph == IosGlyph.UNLOCK) 6.3f * u else 7.6f * u)
                    if (glyph == IosGlyph.LOCK) lineTo(15.7f * u, 10.5f * u)
                }
                drawPath(shackle, tint, style = stroke)
            }

            IosGlyph.OPEN_CHAT -> {
                val bubble = Path().apply {
                    moveTo(12f * u, 4.5f * u)
                    cubicTo(17.3f * u, 4.5f * u, 20.5f * u, 7.6f * u, 20.5f * u, 11.7f * u)
                    cubicTo(20.5f * u, 15.8f * u, 17.3f * u, 18.8f * u, 12f * u, 18.8f * u)
                    lineTo(8.4f * u, 18.8f * u)
                    lineTo(4.3f * u, 20.4f * u)
                    lineTo(5.6f * u, 16.5f * u)
                    cubicTo(4.2f * u, 15f * u, 3.5f * u, 13.4f * u, 3.5f * u, 11.7f * u)
                    cubicTo(3.5f * u, 7.6f * u, 6.7f * u, 4.5f * u, 12f * u, 4.5f * u)
                    close()
                }
                drawPath(bubble, tint, style = stroke)
            }

            IosGlyph.SAVE -> {
                drawLine(tint, p(12f, 4f), p(12f, 15f), strokeWidth = stroke.width, cap = StrokeCap.Round)
                val arrow = Path().apply {
                    moveTo(7.8f * u, 11.2f * u)
                    lineTo(12f * u, 15.5f * u)
                    lineTo(16.2f * u, 11.2f * u)
                }
                drawPath(arrow, tint, style = stroke)
                val tray = Path().apply {
                    moveTo(5f * u, 16.2f * u)
                    lineTo(5f * u, 19.2f * u)
                    lineTo(19f * u, 19.2f * u)
                    lineTo(19f * u, 16.2f * u)
                }
                drawPath(tray, tint, style = stroke)
            }
        }
    }
}

private fun DrawScope.drawTiltedPin(u: Float, tint: Color, stroke: Stroke) {
    // 45-degree tilted pushpin silhouette: top cap, tapered neck, base flange, needle tip
    val head = Path().apply {
        moveTo(13.2f * u, 4.2f * u)
        lineTo(19.8f * u, 10.8f * u)
        lineTo(18.2f * u, 12.4f * u)
        lineTo(17.1f * u, 11.3f * u)
        lineTo(13.8f * u, 14.6f * u)
        lineTo(15.2f * u, 16f * u)
        lineTo(13.8f * u, 17.4f * u)
        lineTo(6.6f * u, 10.2f * u)
        lineTo(8f * u, 8.8f * u)
        lineTo(9.4f * u, 10.2f * u)
        lineTo(12.7f * u, 6.9f * u)
        lineTo(11.6f * u, 5.8f * u)
        close()
    }
    drawPath(head, tint, style = stroke)
    drawLine(tint, Offset(10.2f * u, 13.8f * u), Offset(4.5f * u, 19.5f * u), strokeWidth = stroke.width, cap = StrokeCap.Round)
}

/** Telegram iOS right-side "pinned messages list" icon: tilted pushpin + 3 horizontal lines. */
@Composable
fun TelegramPinListGlyph(
    tint: Color,
    modifier: Modifier = Modifier.size(22.dp),
) {
    Canvas(modifier) {
        val u = size.minDimension / 24f
        val stroke = Stroke(width = 1.65f * u, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val pinBody = Path().apply {
            moveTo(9.8f * u, 5.2f * u)
            lineTo(14.5f * u, 9.9f * u)
            lineTo(13.3f * u, 11.1f * u)
            lineTo(12.4f * u, 10.2f * u)
            lineTo(10.1f * u, 12.5f * u)
            lineTo(11.2f * u, 13.6f * u)
            lineTo(10.1f * u, 14.7f * u)
            lineTo(4.8f * u, 9.4f * u)
            lineTo(5.9f * u, 8.3f * u)
            lineTo(7f * u, 9.4f * u)
            lineTo(9.3f * u, 7.1f * u)
            lineTo(8.5f * u, 6.3f * u)
            close()
        }
        drawPath(pinBody, tint, style = stroke)
        drawLine(tint, Offset(7.4f * u, 12.1f * u), Offset(3.5f * u, 16f * u), strokeWidth = stroke.width, cap = StrokeCap.Round)

        // Three stacked list lines beside/to the right
        drawLine(tint, Offset(16.6f * u, 8.2f * u), Offset(20.8f * u, 8.2f * u), strokeWidth = 1.75f * u, cap = StrokeCap.Round)
        drawLine(tint, Offset(15.2f * u, 12.5f * u), Offset(20.8f * u, 12.5f * u), strokeWidth = 1.75f * u, cap = StrokeCap.Round)
        drawLine(tint, Offset(12.8f * u, 16.8f * u), Offset(20.8f * u, 16.8f * u), strokeWidth = 1.75f * u, cap = StrokeCap.Round)
    }
}

/**
 * Shared iOS frosted-glass floating context menu overlay.
 *
 * Used identically across Chat messages, Home chat rows, and Status rows so
 * long-pressing anywhere feels cohesive: dimmed blurred backdrop behind, crisp
 * floating preview copy anchored smoothly inside viewport bounds, optional top
 * reaction capsule, and compact iOS frosted popover card with right-aligned icons.
 */
private val LocalIosPillExpanded = compositionLocalOf<MutableState<Boolean>?> { null }
private val QUICK_EMOJIS = listOf("❤️", "😂", "😮", "😢", "😡", "👍")
private val EXTRA_EMOJI_ROWS = listOf(
    "❤️", "😂", "😮", "😢", "😡", "👍",
    "🙏", "🔥", "🎉", "💯", "👏", "🥰",
    "🤯", "😭", "💀", "🤣", "🤔", "😍",
    "🥳", "👌", "🙌", "✨", "💔", "🤩",
    "😎", "🥺", "👀", "🤝", "⚡", "🕊️",
).chunked(6)

@Composable
fun IosContextOverlay(
    anchor: Rect?,
    alignEnd: Boolean = false,
    anchored: Boolean = IosSelectionSettings.enabled.value && anchor != null,
    headerLabel: String? = null,
    actions: List<IosMenuAction>,
    onDismiss: () -> Unit,
    menuWidth: Dp = 236.dp,
    horizontalPadding: Dp = 16.dp,
    showTopPill: Boolean = false,
    // Plugin style (chat message long-press): menu radius 26, Liquid
    // Glass 85%, spring bounce halka. Home/status pe false = halka wala.
    pluginStyle: Boolean = false,
    topPill: @Composable (progress: Float) -> Unit = {},
    preview: @Composable (progress: Float) -> Unit,
) {
    val density = LocalDensity.current

    val popAnim = remember { Animatable(0f) }
    val pop = popAnim.value
    fun stag(start: Float, end: Float): Float = ((pop - start) / (end - start)).coerceIn(0f, 1f)
    val pillP = stag(0f, 0.56f)
    val copyP = stag(0.04f, 0.66f)
    val menuP = stag(0.12f, 1f)
    val originX = if (alignEnd) 1f else 0f

    val rxExpandedState = remember { mutableStateOf(false) }
    val estRowH = 44
    val estHeaderH = if (!headerLabel.isNullOrBlank()) 34 else 0
    // Estimate target pill height from rxExpandedState (zero onSizeChanged feedback loop during expand!).
    val targetPillHPx = with(density) { (if (!showTopPill) 0 else if (rxExpandedState.value) 276 else 50).dp.roundToPx() }
    var previewHPx by remember { mutableIntStateOf(anchor?.height?.roundToInt() ?: with(density) { 64.dp.roundToPx() }) }
    var menuHPx by remember { mutableIntStateOf(with(density) { (estHeaderH + actions.size * estRowH).dp.roundToPx() }) }
    var previewMeasured by remember { mutableStateOf(false) }
    var menuMeasured by remember { mutableStateOf(false) }
    var rootWinTop by remember { mutableFloatStateOf(0f) }
    var viewportHPx by remember { mutableIntStateOf(0) }

    val statusTopPx = WindowInsets.statusBars.getTop(density).toFloat()
    val navBottomPx = WindowInsets.navigationBars.getBottom(density).toFloat()
    val bottomInsetPx = maxOf(navBottomPx, WindowInsets.ime.getBottom(density).toFloat())
    val gapPx = with(density) { 10.dp.toPx() }
    val minTopPx = statusTopPx + with(density) { 10.dp.toPx() }
    val maxBottom = (viewportHPx - bottomInsetPx - with(density) { 12.dp.toPx() }).coerceAtLeast(minTopPx + 120f)
    val pillBlockH = if (showTopPill) targetPillHPx + gapPx else 0f
    val menuBlockH = menuHPx + gapPx

    var spacerPlaced by remember { mutableStateOf(false) }
    var lockedFlipAbove by remember { mutableStateOf(false) }
    var lockedPillBelow by remember { mutableStateOf(false) }

    val (computedFlipAbove, computedPillBelow, desiredTopPx) = if (anchored && anchor != null && viewportHPx > 0) {
        val anchorPreviewTop = anchor.top - rootWinTop
        val spaceBelow = maxBottom - (anchorPreviewTop + previewHPx + gapPx)
        val spaceAbove = (anchorPreviewTop - gapPx) - minTopPx
        val flip = if (spacerPlaced) {
            lockedFlipAbove
        } else {
            val fitsMenuBelow = spaceBelow >= menuHPx
            !fitsMenuBelow && spaceAbove > spaceBelow
        }
        val pillBelow = if (spacerPlaced) {
            lockedPillBelow
        } else {
            flip && showTopPill && spaceBelow >= targetPillHPx
        }
        val totalH = pillBlockH + previewHPx + menuBlockH
        val wantTop = when {
            !flip -> anchorPreviewTop - pillBlockH
            pillBelow -> anchorPreviewTop - menuBlockH
            else -> anchorPreviewTop - menuBlockH - pillBlockH
        }
        val clampedPx = wantTop.coerceAtMost(maxBottom - totalH).coerceAtLeast(minTopPx)
        Triple(flip, pillBelow, clampedPx)
    } else {
        Triple(false, false, 0f)
    }
    val rawTopSpacerDp = with(density) { desiredTopPx.toDp() }
    // Lock menu position on the exact pressed message before showing a single visible frame
    // (eliminates any frame-1 flash or drop from y = 0). Later height changes (reaction expand)
    // spring smoothly without flipping menu order.
    val topSpacerAnim = remember { Animatable(0f) }
    val readyToPlace = !anchored || anchor == null || (viewportHPx > 0 && previewMeasured && menuMeasured)
    LaunchedEffect(rawTopSpacerDp, readyToPlace) {
        if (!spacerPlaced) {
            if (readyToPlace) {
                lockedFlipAbove = computedFlipAbove
                lockedPillBelow = computedPillBelow
                topSpacerAnim.snapTo(rawTopSpacerDp.value)
                spacerPlaced = true
            }
        } else {
            topSpacerAnim.animateTo(rawTopSpacerDp.value, spring(dampingRatio = 0.84f, stiffness = 380f))
        }
    }
    LaunchedEffect(spacerPlaced) {
        if (spacerPlaced) {
            popAnim.animateTo(
                targetValue = 1f,
                animationSpec = if (pluginStyle) spring(dampingRatio = 0.78f, stiffness = 460f)
                else spring(dampingRatio = 0.86f, stiffness = 480f),
            )
        }
    }
    val topSpacerDp = topSpacerAnim.value.dp
    val effFlip = if (spacerPlaced) lockedFlipAbove else computedFlipAbove
    val effPillBelow = if (spacerPlaced) lockedPillBelow else computedPillBelow

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        val win = (LocalView.current.parent as? DialogWindowProvider)?.window
        SideEffect {
            win?.let { w ->
                w.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT)
                WindowCompat.setDecorFitsSystemWindows(w, false)
                w.setDimAmount(0f)
                w.setWindowAnimations(0)
                w.setBackgroundDrawableResource(android.R.color.transparent)
                if (Build.VERSION.SDK_INT >= 28) {
                    val lp = w.attributes
                    val targetMode = if (Build.VERSION.SDK_INT >= 30) {
                        WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                    } else {
                        WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                    }
                    if (lp.layoutInDisplayCutoutMode != targetMode) {
                        lp.layoutInDisplayCutoutMode = targetMode
                        w.attributes = lp
                    }
                }
                if (Build.VERSION.SDK_INT >= 31) {
                    w.clearFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                }
            }
        }
        val scrimMax = (if (anchored) 0.34f else 0.42f) * pop.coerceIn(0f, 1f)
        Box(
            Modifier
                .fillMaxSize()
                .drawBehind {
                    // Keep top header, bottom navigation capsule (Home/Status), and bottom
                    // type box (Chat) crisp, bright, and un-hidden; dim only the middle area
                    // with soft vertical ramps.
                    val headerZone = statusTopPx + 74.dp.toPx()
                    val ramp = 44.dp.toPx()
                    val navZoneTop = size.height - bottomInsetPx - 80.dp.toPx()
                    val fHeader = (headerZone / size.height).coerceIn(0f, 1f)
                    val fDimTop = ((headerZone + ramp) / size.height).coerceIn(fHeader, 1f)
                    val fDimBottom = ((navZoneTop - ramp) / size.height).coerceIn(fDimTop, 1f)
                    val fNav = (navZoneTop / size.height).coerceIn(fDimBottom, 1f)
                    val brush = Brush.verticalGradient(
                        colorStops = arrayOf(
                            0f to Color.Transparent,
                            fHeader to Color.Transparent,
                            fDimTop to Color.Black.copy(alpha = scrimMax),
                            fDimBottom to Color.Black.copy(alpha = scrimMax),
                            fNav to Color.Transparent,
                            1f to Color.Transparent,
                        ),
                    )
                    drawRect(brush)
                }
                .onGloballyPositioned { rootWinTop = it.positionInWindow().y }
                .onSizeChanged { viewportHPx = it.height }
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onDismiss() },
            contentAlignment = if (anchored && anchor != null) Alignment.TopCenter else Alignment.Center,
        ) {
            val pillContent: @Composable () -> Unit = {
                Box(
                    Modifier
                        .graphicsLayer {
                            scaleX = 0.86f + 0.14f * pillP
                            scaleY = 0.86f + 0.14f * pillP
                            val dir = if (effPillBelow) -1f else 1f
                            translationY = dir * (1f - pillP) * 8.dp.toPx()
                            alpha = pillP
                            transformOrigin = TransformOrigin(originX, if (effPillBelow) 0f else 1f)
                        },
                ) {
                    CompositionLocalProvider(LocalIosPillExpanded provides rxExpandedState) {
                        topPill(pillP)
                    }
                }
            }
            val previewContent: @Composable () -> Unit = {
                Box(
                    Modifier
                        .onSizeChanged {
                            previewHPx = it.height
                            previewMeasured = true
                        }
                        .graphicsLayer {
                            scaleX = (if (pluginStyle) 0.96f else 0.98f) + (if (pluginStyle) 0.04f else 0.02f) * copyP
                            scaleY = (if (pluginStyle) 0.96f else 0.98f) + (if (pluginStyle) 0.04f else 0.02f) * copyP
                            alpha = 0.94f + 0.06f * copyP
                            transformOrigin = TransformOrigin(originX, 0.5f)
                        },
                ) {
                    preview(copyP)
                }
            }
            val menuContent: @Composable () -> Unit = {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = if (pluginStyle) iosPluginGlassBg() else iosFrostedBg(),
                    shadowElevation = 0.dp,
                    tonalElevation = 0.dp,
                    border = BorderStroke(0.75.dp, iosFrostedBorder()),
                    modifier = Modifier
                        .width(menuWidth)
                        .onSizeChanged {
                            menuHPx = it.height
                            menuMeasured = true
                        }
                        .graphicsLayer {
                            scaleX = 0.90f + 0.10f * menuP
                            scaleY = 0.90f + 0.10f * menuP
                            val dir = if (effFlip) 1f else -1f
                            translationY = dir * (1f - menuP) * 8.dp.toPx()
                            alpha = menuP
                            transformOrigin = TransformOrigin(originX, if (effFlip) 1f else 0f)
                        },
                ) {
                    val divColor = iosDividerColor()
                    val txtColor = iosTextColor()
                    Column {
                        if (!headerLabel.isNullOrBlank()) {
                            Text(
                                headerLabel,
                                fontSize = 12.sp,
                                color = txtColor.copy(alpha = 0.55f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                            )
                            HorizontalDivider(thickness = 0.5.dp, color = divColor)
                        }
                        actions.forEachIndexed { idx, act ->
                            if (idx > 0) HorizontalDivider(thickness = 0.5.dp, color = divColor)
                            val itemColor = if (act.destructive) IOS_DESTRUCTIVE_RED else txtColor
                            val iconTint = when {
                                act.destructive -> IOS_DESTRUCTIVE_RED
                                act.accentTint != null -> act.accentTint
                                else -> txtColor.copy(alpha = 0.92f)
                            }
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .clickable { act.onClick() }
                                    .padding(horizontal = 16.dp, vertical = 11.5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    act.label,
                                    color = itemColor,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Normal,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                Spacer(Modifier.width(12.dp))
                                // Long-press sab icon M3 expressive badge me
                                // (Raju order) — shape action ke hisaab se.
                                val badgeShape = remember(act.glyph, act.label) {
                                    val shapes = AyxBadgeShape.values()
                                    shapes[(act.glyph.ordinal + act.label.length) % shapes.size]
                                }
                                Box(
                                    Modifier.size(30.dp)
                                        .clip(ayxBadgeShape(badgeShape))
                                        .background(
                                            when {
                                                act.destructive -> IOS_DESTRUCTIVE_RED.copy(alpha = 0.16f)
                                                act.accentTint != null -> act.accentTint.copy(alpha = 0.18f)
                                                else -> txtColor.copy(alpha = 0.10f)
                                            }
                                        ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (act.materialIcon != null) {
                                        AyxIcon(act.materialIcon, null, tint = iconTint, modifier = Modifier.size(17.dp))
                                    } else {
                                        IosMenuGlyph(act.glyph, tint = iconTint, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
            Column(
                Modifier
                    .fillMaxWidth()
                    .graphicsLayer { alpha = if (spacerPlaced) 1f else 0f }
                    .let { m -> if (anchored && anchor != null) m.navigationBarsPadding() else m.statusBarsPadding().navigationBarsPadding() }
                    .padding(horizontal = horizontalPadding)
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = if (alignEnd) Alignment.End else Alignment.Start,
            ) {
                if (anchored && anchor != null) {
                    Spacer(Modifier.height(topSpacerDp))
                }
                when {
                    !effFlip -> {
                        if (showTopPill) {
                            pillContent()
                            Spacer(Modifier.height(10.dp))
                        }
                        previewContent()
                        Spacer(Modifier.height(10.dp))
                        menuContent()
                    }
                    effPillBelow -> {
                        menuContent()
                        Spacer(Modifier.height(10.dp))
                        previewContent()
                        if (showTopPill) {
                            Spacer(Modifier.height(10.dp))
                            pillContent()
                        }
                    }
                    else -> {
                        menuContent()
                        Spacer(Modifier.height(10.dp))
                        if (showTopPill) {
                            pillContent()
                            Spacer(Modifier.height(10.dp))
                        }
                        previewContent()
                    }
                }
                Spacer(Modifier.height(12.dp))
            }
        }
    }
}

/**
 * Image 1 style reaction capsule: ❤️ 😂 😮 😢 😡 👍 + (expandable to 30 emojis grid).
 */
@Composable
fun IosQuickReactionCapsule(
    selectedEmoji: String?,
    onReact: (String) -> Unit,
) {
    val txtColor = iosTextColor()
    val hostExpanded = LocalIosPillExpanded.current
    var expanded by remember { mutableStateOf(false) }
    val cardRadius by animateDpAsState(
        targetValue = if (expanded) 24.dp else 28.dp,
        animationSpec = spring(dampingRatio = 0.84f, stiffness = 420f),
        label = "rxCorner",
    )
    val toggleExpanded: (Boolean) -> Unit = { next ->
        expanded = next
        hostExpanded?.value = next
    }
    val expandEase = remember { CubicBezierEasing(0.20f, 0f, 0f, 1f) }
    val plusRotation by animateFloatAsState(
        targetValue = if (expanded) 45f else 0f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 460f),
        label = "rxPlusRot",
    )

    Surface(
        shape = RoundedCornerShape(cardRadius),
        color = iosFrostedBg(),
        shadowElevation = 0.dp,
        tonalElevation = 0.dp,
        border = BorderStroke(0.75.dp, iosFrostedBorder()),
    ) {
        AnimatedContent(
            targetState = expanded,
            transitionSpec = {
                (fadeIn(tween(190, easing = expandEase)) +
                    scaleIn(spring(dampingRatio = 0.80f, stiffness = 420f), initialScale = 0.88f)) togetherWith
                    (fadeOut(tween(110, easing = expandEase)) +
                        scaleOut(tween(110, easing = expandEase), targetScale = 0.90f)) using
                    SizeTransform(clip = true) { _, _ -> spring(dampingRatio = 0.84f, stiffness = 380f) }
            },
            label = "rxExpand",
        ) { isExpanded ->
            if (!isExpanded) {
                Row(
                    Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    QUICK_EMOJIS.forEachIndexed { idx, e ->
                        val isSel = selectedEmoji == e
                        val pop = remember { Animatable(0f) }
                        LaunchedEffect(Unit) {
                            kotlinx.coroutines.delay(idx * 22L)
                            pop.animateTo(1f, spring(dampingRatio = 0.62f, stiffness = 460f))
                        }
                        val src = remember { MutableInteractionSource() }
                        Box(
                            Modifier
                                .size(40.dp)
                                .graphicsLayer {
                                    val p = pop.value
                                    val sc = 0.35f + 0.65f * p
                                    scaleX = sc
                                    scaleY = sc
                                    translationY = (1f - p) * 10.dp.toPx()
                                    alpha = p.coerceIn(0f, 1f)
                                }
                                .ayxPress(src, pressedScale = 0.78f)
                                .clip(CircleShape)
                                .background(if (isSel) txtColor.copy(alpha = 0.16f) else Color.Transparent)
                                .clickable(interactionSource = src, indication = null) { onReact(e) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(e, fontSize = 23.sp)
                        }
                    }
                    val plusSrc = remember { MutableInteractionSource() }
                    Box(
                        Modifier
                            .size(34.dp)
                            .ayxPress(plusSrc, pressedScale = 0.84f)
                            .clip(CircleShape)
                            .background(txtColor.copy(alpha = 0.10f))
                            .clickable(interactionSource = plusSrc, indication = null) { toggleExpanded(true) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Canvas(
                            Modifier.size(16.dp).graphicsLayer { rotationZ = plusRotation },
                        ) {
                            val c = size.width / 2f
                            val r = size.minDimension * 0.36f
                            drawLine(txtColor, Offset(c - r, c), Offset(c + r, c), strokeWidth = 1.8.dp.toPx(), cap = StrokeCap.Round)
                            drawLine(txtColor, Offset(c, c - r), Offset(c, c + r), strokeWidth = 1.8.dp.toPx(), cap = StrokeCap.Round)
                        }
                    }
                }
            } else {
                Column(
                    Modifier
                        .widthIn(max = 286.dp)
                        .heightIn(max = 270.dp)
                        .padding(10.dp),
                ) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(Lang.t("Reactions"), fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = txtColor.copy(alpha = 0.65f), modifier = Modifier.weight(1f))
                        val closeSrc = remember { MutableInteractionSource() }
                        Box(
                            Modifier
                                .size(26.dp)
                                .ayxPress(closeSrc, pressedScale = 0.84f)
                                .clip(CircleShape)
                                .background(txtColor.copy(alpha = 0.10f))
                                .clickable(interactionSource = closeSrc, indication = null) { toggleExpanded(false) },
                            contentAlignment = Alignment.Center,
                        ) {
                            AyxIcon(Icons.Filled.Close, "collapse", tint = txtColor, modifier = Modifier.size(15.dp))
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Column(
                        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                    ) {
                        EXTRA_EMOJI_ROWS.forEachIndexed { rIdx, row ->
                            val rowPop = remember { Animatable(0f) }
                            LaunchedEffect(Unit) {
                                kotlinx.coroutines.delay(rIdx * 24L)
                                rowPop.animateTo(1f, spring(dampingRatio = 0.72f, stiffness = 440f))
                            }
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .graphicsLayer {
                                        val p = rowPop.value
                                        val sc = 0.86f + 0.14f * p
                                        scaleX = sc
                                        scaleY = sc
                                        translationY = (1f - p) * 8.dp.toPx()
                                        alpha = p.coerceIn(0f, 1f)
                                    },
                                horizontalArrangement = Arrangement.SpaceEvenly,
                            ) {
                                row.forEach { e ->
                                    val isSel = selectedEmoji == e
                                    val eSrc = remember { MutableInteractionSource() }
                                    Box(
                                        Modifier
                                            .size(42.dp)
                                            .ayxPress(eSrc, pressedScale = 0.78f)
                                            .clip(CircleShape)
                                            .background(if (isSel) txtColor.copy(alpha = 0.16f) else Color.Transparent)
                                            .clickable(interactionSource = eSrc, indication = null) { onReact(e) },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(e, fontSize = 22.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// ===== Telegram iOS Pinned Message Bar & List Sheet (Image 2 style) =====

@Composable
fun TelegramPinnedBar(
    pinned: List<PinnedStore.PinnedMsg>,
    activeIndex: Int,
    onJumpActive: () -> Unit,
    onOpenAllPinned: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (pinned.isEmpty()) return
    val idx = activeIndex.coerceIn(0, pinned.lastIndex)
    val cur = pinned[idx]
    val onBar = MaterialTheme.colorScheme.onSurface
    val roundFrame = AyxUiPrefs.roundActiveFor("chat")
    val darkBar = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val fillAlpha = maxOf(ChatStyle.headerAlpha(), 0.72f)
    val bgColor = if (roundFrame) AyxUiPrefs.cardBg(darkBar) else MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = fillAlpha)
    val borderColor = onBar.copy(alpha = if (roundFrame) 0.08f else 0.10f)
    val barShape = RoundedCornerShape(if (roundFrame) 22.dp else 20.dp)

    Box(
        modifier
            .fillMaxWidth()
            .clip(barShape)
            .background(bgColor)
            .border(BorderStroke(0.85.dp, borderColor), barShape)
            .clickable { onJumpActive() }
            .padding(start = 13.dp, end = 6.dp, top = 7.dp, bottom = 7.dp),
    ) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 38.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TelegramVerticalPinTrack(total = pinned.size, activeIndex = idx, activeColor = MaterialTheme.colorScheme.primary, inactiveColor = onBar.copy(alpha = 0.28f))
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        Lang.t("Pinned Message"),
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = onBar,
                        maxLines = 1,
                    )
                    if (pinned.size > 1) {
                        Spacer(Modifier.width(6.dp))
                        Text(
                            Lang.f("#%s · %s", idx + 1, pinned.size),
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = onBar.copy(alpha = 0.58f),
                            maxLines = 1,
                        )
                    }
                }
                Text(
                    PinnedStore.previewLabel(cur),
                    fontSize = 13.sp,
                    color = onBar.copy(alpha = 0.70f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(onClick = onOpenAllPinned, modifier = Modifier.size(38.dp)) {
                TelegramPinListGlyph(tint = onBar.copy(alpha = 0.76f), modifier = Modifier.size(22.dp))
            }
        }
    }
}

@Composable
private fun TelegramVerticalPinTrack(
    total: Int,
    activeIndex: Int,
    activeColor: Color,
    inactiveColor: Color,
) {
    val visibleCount = total.coerceIn(1, 4)
    val startIdx = if (total <= 4) 0 else (activeIndex - 1).coerceIn(0, total - 4)
    val segH = when (visibleCount) {
        1 -> 28.dp
        2 -> 13.dp
        3 -> 8.dp
        else -> 5.5.dp
    }
    Column(
        verticalArrangement = Arrangement.spacedBy(2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        for (i in 0 until visibleCount) {
            val realIdx = startIdx + i
            val isActive = realIdx == activeIndex
            Box(
                Modifier
                    .width(2.5.dp)
                    .height(segH)
                    .clip(RoundedCornerShape(50))
                    .background(if (isActive) activeColor else inactiveColor),
            )
        }
    }
}

@Composable
fun TelegramPinnedMessagesSheet(
    pinned: List<PinnedStore.PinnedMsg>,
    onJump: (PinnedStore.PinnedMsg) -> Unit,
    onUnpinOne: (PinnedStore.PinnedMsg) -> Unit,
    onUnpinAll: () -> Unit,
    onDismiss: () -> Unit,
) {
    val txtColor = iosTextColor()
    val divColor = iosDividerColor()
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        val win = (LocalView.current.parent as? DialogWindowProvider)?.window
        SideEffect {
            win?.let { w ->
                w.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT)
                w.setDimAmount(0f)
                if (Build.VERSION.SDK_INT >= 31) {
                    w.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                    w.attributes = w.attributes.apply { blurBehindRadius = 36 }
                }
            }
        }
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.45f))
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onDismiss() },
            contentAlignment = Alignment.BottomCenter,
        ) {
            Surface(
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                color = iosFrostedBg(),
                border = BorderStroke(0.75.dp, iosFrostedBorder()),
                shadowElevation = 0.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.68f)
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { },
            ) {
                Column(Modifier.fillMaxSize().navigationBarsPadding()) {
                    Row(
                        Modifier.fillMaxWidth().padding(start = 18.dp, end = 8.dp, top = 14.dp, bottom = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            Lang.f("%s Pinned %s", pinned.size, if (pinned.size == 1) Lang.t("Message") else Lang.t("Messages")),
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = txtColor,
                            modifier = Modifier.weight(1f),
                        )
                        if (pinned.size > 1) {
                            TextButton(onClick = { onUnpinAll(); onDismiss() }) {
                                Text(Lang.t("Unpin all"), color = IOS_DESTRUCTIVE_RED, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                            }
                        }
                        IconButton(onClick = onDismiss) {
                            AyxIcon(Icons.Filled.Close, "Close", tint = txtColor.copy(alpha = 0.78f))
                        }
                    }
                    HorizontalDivider(thickness = 0.5.dp, color = divColor)
                    if (pinned.isEmpty()) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text(Lang.t("No pinned messages"), color = txtColor.copy(alpha = 0.55f), fontSize = 14.sp)
                        }
                    } else {
                        LazyColumn(
                            Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(vertical = 6.dp),
                        ) {
                            itemsIndexed(pinned, key = { _, p -> p.msgId }) { idx, p ->
                                if (idx > 0) HorizontalDivider(thickness = 0.5.dp, color = divColor, modifier = Modifier.padding(horizontal = 16.dp))
                                Row(
                                    Modifier
                                        .fillMaxWidth()
                                        .clickable { onJump(p); onDismiss() }
                                        .padding(start = 16.dp, end = 8.dp, top = 11.dp, bottom = 11.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Box(
                                        Modifier
                                            .width(3.dp)
                                            .height(34.dp)
                                            .clip(RoundedCornerShape(50))
                                            .background(IOS_BLUE),
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Column(Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                if (p.fromMe) Lang.t("You") else p.senderName.ifBlank { Lang.t("Message") },
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = IOS_BLUE,
                                                maxLines = 1,
                                                modifier = Modifier.weight(1f, fill = false),
                                            )
                                            val dt = telegramShortDateTime(p.ts)
                                            if (dt.isNotEmpty()) {
                                                Spacer(Modifier.width(6.dp))
                                                Text(dt, fontSize = 11.5.sp, color = txtColor.copy(alpha = 0.50f), maxLines = 1)
                                            }
                                        }
                                        Spacer(Modifier.height(2.dp))
                                        Text(
                                            PinnedStore.previewLabel(p),
                                            fontSize = 14.sp,
                                            color = txtColor.copy(alpha = 0.88f),
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    IconButton(onClick = { onUnpinOne(p) }) {
                                        IosMenuGlyph(IosGlyph.UNPIN, tint = txtColor.copy(alpha = 0.65f), modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// ===== Telegram Scroll Date Pill & Inline Day Header Helpers (Image 2 style) =====

private class TelegramDateThreadCache {
    val cal: Calendar = Calendar.getInstance()
    val monthDayFmt = SimpleDateFormat("MMMM d", Locale.ENGLISH)
    val fullDateFmt = SimpleDateFormat("MMMM d, yyyy", Locale.ENGLISH)
    val shortTimeFmt = SimpleDateFormat("h:mm a", Locale.getDefault())
    var cachedDayStartMs: Long = Long.MIN_VALUE
    var cachedNextDayMs: Long = Long.MIN_VALUE
    var cachedYear: Int = 0
}

private val telegramDateThreadCache = ThreadLocal<TelegramDateThreadCache>()

private fun dateCache(): TelegramDateThreadCache {
    var c = telegramDateThreadCache.get()
    if (c == null) {
        c = TelegramDateThreadCache()
        telegramDateThreadCache.set(c)
    }
    return c
}

internal fun telegramDayBucket(ts: Long): Int {
    if (ts <= 0L) return 0
    val cal = dateCache().cal
    cal.timeInMillis = ts
    return cal.get(Calendar.YEAR) * 1000 + cal.get(Calendar.DAY_OF_YEAR)
}

internal fun telegramDateLabel(ts: Long): String {
    if (ts <= 0L) return ""
    val dc = dateCache()
    val nowMs = System.currentTimeMillis()
    if (nowMs < dc.cachedDayStartMs || nowMs >= dc.cachedNextDayMs) {
        dc.cal.timeInMillis = nowMs
        dc.cal.set(Calendar.HOUR_OF_DAY, 0)
        dc.cal.set(Calendar.MINUTE, 0)
        dc.cal.set(Calendar.SECOND, 0)
        dc.cal.set(Calendar.MILLISECOND, 0)
        dc.cachedDayStartMs = dc.cal.timeInMillis
        dc.cachedYear = dc.cal.get(Calendar.YEAR)
        dc.cal.add(Calendar.DAY_OF_YEAR, 1)
        dc.cachedNextDayMs = dc.cal.timeInMillis
    }
    dc.cal.timeInMillis = ts
    val msgYear = dc.cal.get(Calendar.YEAR)
    dc.cal.set(Calendar.HOUR_OF_DAY, 0)
    dc.cal.set(Calendar.MINUTE, 0)
    dc.cal.set(Calendar.SECOND, 0)
    dc.cal.set(Calendar.MILLISECOND, 0)
    val msgMidnight = dc.cal.timeInMillis
    val dayDiff = ((dc.cachedDayStartMs - msgMidnight) / 86_400_000L).toInt()
    return when {
        dayDiff == 0 -> Lang.t("Today")
        dayDiff == 1 -> Lang.t("Yesterday")
        msgYear == dc.cachedYear -> dc.monthDayFmt.format(Date(ts))
        else -> dc.fullDateFmt.format(Date(ts))
    }
}

private fun telegramShortDateTime(ts: Long): String {
    if (ts <= 0L) return ""
    val day = telegramDateLabel(ts)
    val t = dateCache().shortTimeFmt.format(Date(ts)).lowercase(Locale.getDefault())
    return if (day.isNotEmpty()) "$day, $t" else t
}

@Composable
fun TelegramDatePill(
    label: String,
    floating: Boolean,
    modifier: Modifier = Modifier,
) {
    if (label.isBlank()) return
    val bg = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = if (floating) 0.92f else 0.86f)
    val border = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)
    val txt = MaterialTheme.colorScheme.onSurface
    Box(
        modifier
            .clip(RoundedCornerShape(50))
            .background(bg)
            .border(BorderStroke(0.75.dp, border), RoundedCornerShape(50))
            .padding(horizontal = 13.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(Lang.t(label),
            fontSize = 12.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = txt,
            maxLines = 1,
        )
    }
}

@Composable
fun TelegramFloatingScrollDatePill(
    visible: Boolean,
    dateLabel: String,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visible = visible && dateLabel.isNotBlank(),
        enter = fadeIn(tween(150)) + scaleIn(tween(170), initialScale = 0.90f),
        exit = fadeOut(tween(240)) + scaleOut(tween(220), targetScale = 0.92f),
        modifier = modifier,
    ) {
        TelegramDatePill(label = dateLabel, floating = true)
    }
}

/**
 * Isolated scroll-date tracker for reversed chat LazyColumns.
 * Keeps scroll-induced recompositions strictly local to the pill itself
 * and always reads the latest list/offset lambdas via rememberUpdatedState
 * so async history pagination never leaves a stale snapshotFlow closure.
 */
@Composable
fun TelegramScrollDatePillOverlay(
    listState: LazyListState,
    baseIndex: () -> Int,
    resolveTs: (Int) -> Long,
    modifier: Modifier = Modifier,
) {
    val latestBase by rememberUpdatedState(baseIndex)
    val latestResolveTs by rememberUpdatedState(resolveTs)
    var visible by remember(listState) { mutableStateOf(false) }
    var dateLabel by remember(listState) { mutableStateOf("") }
    var hideToken by remember(listState) { mutableIntStateOf(0) }

    LaunchedEffect(listState) {
        var userInteracted = false
        var prevScrolling = false
        var prevOffsetKey = -1L
        snapshotFlow {
            val base = latestBase()
            val infos = listState.layoutInfo.visibleItemsInfo
            val topIdx = infos.asSequence()
                .filter { it.index >= base }
                .maxOfOrNull { it.index } ?: -1
            val ts = if (topIdx >= base) latestResolveTs(topIdx - base) else latestResolveTs(0)
            val scrolling = listState.isScrollInProgress
            val offsetKey = (listState.firstVisibleItemIndex.toLong() shl 24) xor
                (listState.firstVisibleItemScrollOffset.toLong() and 0xFFFFFFL)
            Triple(scrolling, offsetKey, ts)
        }.collect { (scrolling, offsetKey, ts) ->
            val resolved = if (ts > 0L) telegramDateLabel(ts) else ""
            if (resolved.isNotEmpty()) {
                dateLabel = resolved
            }
            if (scrolling) {
                userInteracted = true
                if (resolved.isNotEmpty()) {
                    visible = true
                }
            } else if (prevScrolling) {
                // Scroll just stopped — arm hide countdown.
                if (visible) hideToken++
            } else if (userInteracted && offsetKey != prevOffsetKey && prevOffsetKey != -1L && resolved.isNotEmpty()) {
                // Handle subtle residual snap / programmatic jump after user has scrolled.
                visible = true
                hideToken++
            }
            prevScrolling = scrolling
            prevOffsetKey = offsetKey
        }
    }

    LaunchedEffect(listState, hideToken, visible) {
        if (visible && !listState.isScrollInProgress) {
            delay(1250L)
            if (!listState.isScrollInProgress) {
                visible = false
            }
        }
    }

    TelegramFloatingScrollDatePill(
        visible = visible,
        dateLabel = dateLabel,
        modifier = modifier,
    )
}
