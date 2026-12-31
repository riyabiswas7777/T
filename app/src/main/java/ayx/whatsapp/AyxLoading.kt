package ayx.whatsapp

import ayx.whatsapp.core.AyxMotion

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Pure-Compose Material 3 Expressive Loading Shapes: 8 morphing shape sets,
 * spring morph (stiffness 200, damping 0.6) every 650 ms, full rotation every 4666 ms.
 */
object AyxLoadingShapes {
    const val MORPH_INTERVAL_MS = 650L
    const val GLOBAL_ROTATION_MS = 4666L
    private const val SAMPLES = 72
    private const val MORPH_STIFFNESS = 200f
    private const val MORPH_DAMPING = 0.6f
    private const val MORPH_THRESHOLD = 0.1f

    val names = listOf(
        "Material", "Flowers", "Cookies", "Hearts",
        "Stars", "Geometry", "Ghosts", "Surprise",
    )

    private fun sample(fn: (Double) -> Float): FloatArray =
        FloatArray(SAMPLES) { i -> fn(2.0 * PI * i / SAMPLES) }

    private fun superellipse(n: Double, rotDeg: Double = 0.0, scaleX: Double = 1.0, scaleY: Double = 1.0): FloatArray =
        sample { raw ->
            val a = raw - Math.toRadians(rotDeg)
            val cx = cos(a) / scaleX
            val sy = sin(a) / scaleY
            val d = (abs(cx).pow(n) + abs(sy).pow(n)).pow(1.0 / n)
            (1.0 / d.coerceAtLeast(1e-4)).toFloat().coerceIn(0.45f, 1.05f)
        }

    private fun polarWave(lobes: Int, amp: Double, power: Double = 1.0, base: Double = 0.86, rotDeg: Double = -90.0): FloatArray =
        sample { raw ->
            val a = raw - Math.toRadians(rotDeg)
            val w = 0.5 + 0.5 * cos(lobes * a)
            val s = if (power == 1.0) w else w.pow(power)
            (base + amp * (s * 2.0 - 1.0)).toFloat()
        }

    private fun regularPolygon(sides: Int, roundness: Double = 0.14, rotDeg: Double = -90.0): FloatArray {
        val sector = 2.0 * PI / sides
        return sample { raw ->
            val a = ((raw - Math.toRadians(rotDeg)) % (2.0 * PI) + 2.0 * PI) % (2.0 * PI)
            val local = (a % sector) - sector * 0.5
            val polyR = cos(sector * 0.5) / cos(local).coerceAtLeast(0.2)
            val r = polyR * (1.0 - roundness) + 0.90 * roundness
            r.toFloat().coerceIn(0.45f, 1.0f)
        }
    }

    private val circle = FloatArray(SAMPLES) { 0.88f }
    private val oval = superellipse(2.0, rotDeg = -45.0, scaleX = 1.0, scaleY = 0.62)
    private val pill = superellipse(3.6, rotDeg = 20.0, scaleX = 1.02, scaleY = 0.64)
    private val square = superellipse(5.5, rotDeg = 0.0, scaleX = 0.88, scaleY = 0.88)
    private val slanted = superellipse(5.0, rotDeg = 22.0, scaleX = 0.90, scaleY = 0.80)
    private val diamond = regularPolygon(4, roundness = 0.24, rotDeg = -90.0)
    private val pentagon = regularPolygon(5, roundness = 0.28, rotDeg = -90.0)
    private val triangle = regularPolygon(3, roundness = 0.30, rotDeg = -90.0)
    private val gem = regularPolygon(6, roundness = 0.20, rotDeg = -90.0)
    private val clover4 = polarWave(4, amp = 0.18, power = 0.78, base = 0.78, rotDeg = -45.0)
    private val clover8 = polarWave(8, amp = 0.12, power = 0.82, base = 0.82)
    private val flower = polarWave(8, amp = 0.17, power = 0.68, base = 0.80)
    private val cookie4 = polarWave(4, amp = 0.13, power = 0.70, base = 0.82, rotDeg = -45.0)
    private val cookie6 = polarWave(6, amp = 0.10, power = 0.85, base = 0.84)
    private val cookie7 = polarWave(7, amp = 0.10, power = 0.90, base = 0.84)
    private val cookie9 = polarWave(9, amp = 0.10, power = 0.95, base = 0.84)
    private val cookie12 = polarWave(12, amp = 0.085, power = 1.0, base = 0.85)
    private val sunny = polarWave(8, amp = 0.13, power = 1.25, base = 0.83)
    private val verySunny = polarWave(10, amp = 0.14, power = 1.35, base = 0.82)
    private val softBurst = polarWave(10, amp = 0.16, power = 1.45, base = 0.80)
    private val burst = polarWave(12, amp = 0.19, power = 1.75, base = 0.78)
    private val softBoom = polarWave(14, amp = 0.15, power = 1.40, base = 0.81)
    private val puffy = polarWave(6, amp = 0.13, power = 0.55, base = 0.82)
    private val puffyDiamond = polarWave(4, amp = 0.21, power = 0.95, base = 0.76, rotDeg = -90.0)
    private val heart = polarWave(4, amp = 0.22, power = 1.15, base = 0.72, rotDeg = 0.0)
    private val arch = sample { raw ->
        val y = sin(raw)
        if (y > 0.15) (0.76 - 0.10 * sin(3.0 * raw)).toFloat() else 0.88f
    }
    private val ghostish = sample { raw ->
        val y = sin(raw)
        if (y > 0.1) (0.80 + 0.11 * cos(6.0 * raw)).toFloat() else (0.90 - 0.06 * abs(cos(raw))).toFloat()
    }
    private val bun = superellipse(2.6, rotDeg = 0.0, scaleX = 0.94, scaleY = 0.76)

    private val sets: List<List<FloatArray>> = listOf(
        listOf(softBurst, cookie9, pentagon, pill, sunny, cookie4, oval),             // Material
        listOf(flower, clover4, sunny, clover8, puffy),                               // Flowers
        listOf(cookie4, cookie6, cookie7, cookie9, cookie12),                         // Cookies
        listOf(heart, puffyDiamond, clover4, puffyDiamond),                           // Hearts
        listOf(softBurst, burst, verySunny, softBoom),                                // Stars
        listOf(circle, square, pentagon, diamond, triangle, gem),                     // Geometry
        listOf(ghostish, circle, bun, arch),                                          // Ghosts
        listOf(oval, burst, slanted, flower, gem, cookie12, ghostish, heart, pill),   // Surprise
    )

    private val settleSec: Float by lazy {
        val w = sqrt(MORPH_STIFFNESS.toDouble())
        val r = -MORPH_DAMPING * w
        val wd = w * sqrt(1.0 - MORPH_DAMPING * MORPH_DAMPING)
        val c2 = -r / wd
        val amp = sqrt(1.0 + c2 * c2)
        (ln(MORPH_THRESHOLD / amp) / r).toFloat()
    }

    private fun springProgress(tSec: Float): Float {
        if (tSec <= 0f) return 0f
        if (tSec >= settleSec) return 1f
        val w = sqrt(MORPH_STIFFNESS.toDouble())
        val r = -MORPH_DAMPING * w
        val wd = w * sqrt(1.0 - MORPH_DAMPING * MORPH_DAMPING)
        val c2 = -r / wd
        val v = 1.0 - exp(r * tSec) * (cos(wd * tSec) + c2 * sin(wd * tSec))
        return v.toFloat().coerceIn(0f, 1.25f)
    }

    fun writePath(out: Path, cx: Float, cy: Float, radius: Float, elapsedMs: Long, setIndex: Int) {
        val set = sets[setIndex.coerceIn(0, sets.lastIndex)]
        val t = elapsedMs.coerceAtLeast(0L)
        val cycle = (t / MORPH_INTERVAL_MS).toInt()
        val localSec = (t % MORPH_INTERVAL_MS) / 1000f
        val progress = springProgress(localSec)
        val from = set[cycle % set.size]
        val to = set[(cycle + 1) % set.size]
        val rotDeg = 90f * progress + ((90L * cycle) % 360L) + 360f * ((t % GLOBAL_ROTATION_MS).toFloat() / GLOBAL_ROTATION_MS)
        val rotRad = Math.toRadians(rotDeg.toDouble())
        out.reset()
        for (i in 0 until SAMPLES) {
            val r = (from[i] + (to[i] - from[i]) * progress) * radius
            val a = (2.0 * PI * i / SAMPLES) + rotRad
            val x = cx + (cos(a) * r).toFloat()
            val y = cy + (sin(a) * r).toFloat()
            if (i == 0) out.moveTo(x, y) else out.lineTo(x, y)
        }
        out.close()
    }
}

/** Animated loading indicator driven by Appearance → Loading shapes (or classic spinner when OFF). */
@Composable
fun AyxLoadingIndicator(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    size: Dp = 32.dp,
    setOverride: Int? = null,
) {
    if (setOverride == null && !AyxUiPrefs.loadingShapesEnabled.value) {
        CircularProgressIndicator(
            modifier = modifier.size(size),
            color = color,
            strokeWidth = (size.value * 0.09f).coerceIn(1.8f, 3.5f).dp,
        )
        return
    }
    val activeSet = setOverride ?: AyxUiPrefs.loadingShapes.intValue
    val ctx = LocalContext.current
    val reduce = AyxMotion.isReducedMotion(ctx)
    var elapsedMs by remember { mutableLongStateOf(0L) }
    if (!reduce) {
        LaunchedEffect(activeSet) {
            val start = withFrameMillis { it }
            while (true) {
                withFrameMillis { elapsedMs = it - start }
            }
        }
    }
    val path = remember { Path() }
    Canvas(modifier = modifier.size(size)) {
        val r = this.size.minDimension * 0.44f
        AyxLoadingShapes.writePath(path, this.size.width * 0.5f, this.size.height * 0.5f, r, elapsedMs, activeSet)
        drawPath(path, color = color)
    }
}

/**
 * Image 5: Appearance → Settings page segmented toggle (List | Cards).
 */
@Composable
fun AyxSettingsLayoutPicker() {
    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val current = AyxUiPrefs.settingsHomeLayout.value
    val trackBg = if (dark) Color(0xFF0A0B0D) else MaterialTheme.colorScheme.surfaceContainerHighest
    val activeBg = if (dark) Color.White else MaterialTheme.colorScheme.primary
    val activeFg = if (dark) Color(0xFF0F1012) else MaterialTheme.colorScheme.onPrimary
    val idleFg = if (dark) Color.White.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurfaceVariant

    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            Lang.t("Settings page"),
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Row(
            Modifier
                .fillMaxWidth()
                .height(48.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(trackBg)
                .padding(3.dp),
        ) {
            listOf("list" to "List", "cards" to "Cards").forEach { (id, label) ->
                val selected = current == id
                val bg by animateColorAsState(if (selected) activeBg else Color.Transparent, label = "segBg")
                val fg by animateColorAsState(if (selected) activeFg else idleFg, label = "segFg")
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(21.dp))
                        .background(bg)
                        .clickable { AyxUiPrefs.setSettingsHomeLayout(id) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(Lang.t(label), color = fg, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                }
            }
        }
        Text(
            Lang.t("How the first page of Settings looks. Cards shows a bento grid; List keeps compact rows."),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/**
 * Appearance → Loading shapes toggle + 4×2 live animated tile grid.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AyxLoadingShapesPicker() {
    val enabled = AyxUiPrefs.loadingShapesEnabled.value
    val picked = AyxUiPrefs.loadingShapes.intValue
    val ctx = LocalContext.current
    val reduce = AyxMotion.isReducedMotion(ctx)
    var elapsedMs by remember { mutableLongStateOf(0L) }
    if (enabled && !reduce) {
        LaunchedEffect(Unit) {
            val start = withFrameMillis { it }
            while (true) {
                withFrameMillis { elapsedMs = it - start }
            }
        }
    }
    Column(
        Modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(Modifier.weight(1f).padding(end = 12.dp)) {
                Text(
                    Lang.t("Loading shapes"),
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    Lang.t(if (enabled) "Morphing shapes shown across Appearance, General, Language & media" else "Off — using standard circular spinner"),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(
                checked = enabled,
                onCheckedChange = { AyxUiPrefs.setLoadingShapesEnabled(it) },
            )
        }
        if (enabled) {
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                FlowRow(
                    Modifier.fillMaxWidth().selectableGroup(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    maxItemsInEachRow = if (maxWidth >= 600.dp) 8 else 4,
                ) {
                    for (set in AyxLoadingShapes.names.indices) {
                        LoadingShapeTile(
                            label = AyxLoadingShapes.names[set],
                            setIndex = set,
                            isPicked = picked == set,
                            elapsedMs = { elapsedMs },
                            modifier = Modifier.weight(1f),
                        ) {
                            AyxUiPrefs.setLoadingShapes(set)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LoadingShapeTile(
    label: String,
    setIndex: Int,
    isPicked: Boolean,
    elapsedMs: () -> Long,
    modifier: Modifier,
    onPick: () -> Unit,
) {
    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val corner by animateDpAsState(
        targetValue = if (pressed) 12.dp else if (isPicked) 26.dp else 18.dp,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 460f),
        label = "lsCorner",
    )
    val bgTarget = when {
        isPicked && dark -> Color(0xFFCDCFD3)
        isPicked -> MaterialTheme.colorScheme.primaryContainer
        dark -> Color(0xFF1F2024)
        else -> MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val fgTarget = when {
        isPicked && dark -> Color(0xFF111214)
        isPicked -> MaterialTheme.colorScheme.onPrimaryContainer
        dark -> Color.White
        else -> MaterialTheme.colorScheme.primary
    }
    val labelTarget = when {
        isPicked && dark -> Color(0xFF111214)
        isPicked -> MaterialTheme.colorScheme.onPrimaryContainer
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val bg by animateColorAsState(bgTarget, label = "lsBg")
    val fg by animateColorAsState(fgTarget, label = "lsFg")
    val labelFg by animateColorAsState(labelTarget, label = "lsTxt")
    val path = remember { Path() }

    Column(
        modifier
            .clip(RoundedCornerShape(corner.coerceAtLeast(0.dp)))
            .background(bg)
            .selectable(selected = isPicked, interactionSource = source, indication = ripple(), role = Role.RadioButton, onClick = onPick)
            .padding(vertical = 12.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Canvas(Modifier.size(34.dp)) {
            val r = size.minDimension * 0.43f
            AyxLoadingShapes.writePath(path, size.width * 0.5f, size.height * 0.5f, r, elapsedMs(), setIndex)
            drawPath(path, color = fg)
        }
        Text(
            Lang.t(label),
            style = MaterialTheme.typography.labelMedium,
            color = labelFg,
            fontWeight = if (isPicked) FontWeight.SemiBold else FontWeight.Normal,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 6.dp),
        )
    }
}
