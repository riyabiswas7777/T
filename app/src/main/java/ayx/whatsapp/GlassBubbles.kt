package ayx.whatsapp

import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.io.File
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Glass Bubbles preferences, presets, change-tracker, and zero-lag GPU/Canvas
 * renderer ported from glass_bubbles.plugin into native Compose (English UI).
 */
object GlassBubblesStore {
    val GLASS_MODES = listOf("Blur", "Liquid Glass (TG)", "Liquid Glass (iOS)")
    val REFRACTION_LEVELS = listOf("Low", "TG style", "Strong", "Max")
    val IOS_REFRACTION_LEVELS = listOf("Low", "Medium", "Strong", "Max")
    val LIQUID_BLUR_LABELS = listOf("No blur", "TG style", "Light", "Medium")
    val IOS_BLUR_LABELS = listOf("No blur", "Minimal", "Light", "Medium")
    val IOS_BEVEL_LABELS = listOf("Thin", "iOS style", "Wide", "Deep")
    val IOS_DISPERSION_LABELS = listOf("Off", "Soft", "Pronounced", "Bright")
    val IOS_CLARITY_LABELS = listOf("Like center", "Soft", "Crystal", "Max")
    val BLUR_LABELS = listOf("Low", "Normal", "Strong", "Max")
    val VIBRANCY_LABELS = listOf("Normal", "Vivid", "Vibrant", "Max")
    val BORDER_STYLES = listOf("Glare", "Solid")
    val BORDER_MODES = listOf("Chat theme", "White", "Black", "Custom")

    val CUSTOM_BORDER_SWATCHES = listOf(
        "#FFFFFF", "#0A84FF", "#34C759", "#FF9F0A", "#FF375F",
        "#BF5AF2", "#64D2FF", "#FFD60A", "#000000"
    )

    data class Preset(
        val id: String,
        val title: String,
        val subtitle: String,
        val glassMode: Int,
        val opacity: Int,
        val opacityOut: Int?, // null = Auto
        val blur: Int = 1,
        val refraction: Int = 1,
        val liquidBlur: Int = 2,
        val iosBevel: Int = 1,
        val iosDispersion: Int = 1,
        val iosClarity: Int = 2,
        val vibrancy: Int = 0,
        val border: Boolean = true,
        val borderStyle: Int = 0,
        val liveGlare: Boolean = true,
        val borderWidth: Float = 1f,
        val borderOpacity: Int? = null, // null = Auto
        val borderMode: Int = 0,
    )

    val PRESETS = listOf(
        Preset(
            id = "ios_liquid",
            title = Lang.t("Liquid Glass (iOS)"),
            subtitle = Lang.t("Crisp edges & soft prism"),
            glassMode = 2, opacity = 24, opacityOut = null,
            refraction = 2, liquidBlur = 2, iosBevel = 1, iosDispersion = 1, iosClarity = 2,
            vibrancy = 2, border = true, borderStyle = 0, liveGlare = true,
            borderWidth = 1f, borderOpacity = null, borderMode = 0,
        ),
        Preset(
            id = "ios_crystal",
            title = Lang.t("Crystal (iOS)"),
            subtitle = Lang.t("Deep bevel & bright prism"),
            glassMode = 2, opacity = 16, opacityOut = null,
            refraction = 2, liquidBlur = 1, iosBevel = 2, iosDispersion = 2, iosClarity = 3,
            vibrancy = 2, border = true, borderStyle = 0, liveGlare = true,
            borderWidth = 1f, borderOpacity = null, borderMode = 0,
        ),
        Preset(
            id = "tg_liquid",
            title = Lang.t("Liquid Glass (TG)"),
            subtitle = Lang.t("Like Telegram input bar"),
            glassMode = 1, opacity = 28, opacityOut = null,
            refraction = 1, liquidBlur = 1, vibrancy = 2,
            border = true, borderStyle = 0, liveGlare = true,
            borderWidth = 1f, borderOpacity = null, borderMode = 0,
        ),
        Preset(
            id = "clear_lens",
            title = Lang.t("Clear Lens"),
            subtitle = Lang.t("No blur, strong lens"),
            glassMode = 2, opacity = 20, opacityOut = null,
            refraction = 2, liquidBlur = 0, iosBevel = 1, iosDispersion = 1, iosClarity = 3,
            vibrancy = 2, border = true, borderStyle = 0, liveGlare = true,
            borderWidth = 1f, borderOpacity = null, borderMode = 0,
        ),
        Preset(
            id = "frosted",
            title = Lang.t("Frosted Glass"),
            subtitle = Lang.t("Strong blur & tint"),
            glassMode = 0, opacity = 52, opacityOut = null,
            blur = 3, vibrancy = 1, border = true, borderStyle = 0, liveGlare = true,
            borderWidth = 1f, borderOpacity = null, borderMode = 0,
        ),
        Preset(
            id = "light_mist",
            title = Lang.t("Light Mist"),
            subtitle = Lang.t("Subtle blur & mist"),
            glassMode = 0, opacity = 20, opacityOut = null,
            blur = 0, vibrancy = 1, border = true, borderStyle = 0, liveGlare = true,
            borderWidth = 0.75f, borderOpacity = null, borderMode = 0,
        ),
        Preset(
            id = "classic",
            title = Lang.t("Classic"),
            subtitle = Lang.t("Even border, classic colors"),
            glassMode = 0, opacity = 35, opacityOut = null,
            blur = 1, vibrancy = 0, border = true, borderStyle = 1, liveGlare = false,
            borderWidth = 1f, borderOpacity = null, borderMode = 0,
        ),
    )

    // Observable settings state
    val incoming = mutableStateOf(false)
    val outgoing = mutableStateOf(false)
    val glassMode = mutableIntStateOf(2)
    val opacity = mutableIntStateOf(55)
    val opacityOutAuto = mutableStateOf(true)
    val opacityOut = mutableIntStateOf(55)
    val blur = mutableIntStateOf(1)
    val refraction = mutableIntStateOf(1)
    val liquidBlur = mutableIntStateOf(2)
    val iosBevel = mutableIntStateOf(1)
    val iosDispersion = mutableIntStateOf(1)
    val iosClarity = mutableIntStateOf(2)
    val vibrancy = mutableIntStateOf(0)
    val border = mutableStateOf(true)
    val borderStyle = mutableIntStateOf(0)
    val liveGlare = mutableStateOf(true)
    val liveSync = mutableStateOf(false)
    val borderWidth = mutableStateOf(1f)
    val borderOpacityAuto = mutableStateOf(true)
    val borderOpacity = mutableIntStateOf(40)
    val borderMode = mutableIntStateOf(0)
    val borderColorHex = mutableStateOf("#FFFFFF")
    val activePresetName = mutableStateOf("Default")

    private var prefs: android.content.SharedPreferences? = null

    fun init(ctx: Context) {
        if (prefs != null) return
        val p = ctx.getSharedPreferences("glass_bubbles", Context.MODE_PRIVATE)
        prefs = p
        incoming.value = p.getBoolean("incoming", false)
        outgoing.value = p.getBoolean("outgoing", false)
        glassMode.intValue = p.getInt("glassMode", 2).coerceIn(0, 2)
        opacity.intValue = p.getInt("opacity", 55).coerceIn(1, 100)
        opacityOutAuto.value = p.getBoolean("opacityOutAuto", true)
        opacityOut.intValue = p.getInt("opacityOut", 55).coerceIn(1, 100)
        blur.intValue = p.getInt("blur", 1).coerceIn(0, 3)
        refraction.intValue = p.getInt("refraction", 1).coerceIn(0, 3)
        liquidBlur.intValue = p.getInt("liquidBlur", 2).coerceIn(0, 3)
        iosBevel.intValue = p.getInt("iosBevel", 1).coerceIn(0, 3)
        iosDispersion.intValue = p.getInt("iosDispersion", 1).coerceIn(0, 3)
        iosClarity.intValue = p.getInt("iosClarity", 2).coerceIn(0, 3)
        vibrancy.intValue = p.getInt("vibrancy", 0).coerceIn(0, 3)
        border.value = p.getBoolean("border", true)
        borderStyle.intValue = p.getInt("borderStyle", 0).coerceIn(0, 1)
        liveGlare.value = p.getBoolean("liveGlare", true)
        liveSync.value = p.getBoolean("liveSync", false)
        borderWidth.value = p.getFloat("borderWidth", 1f).coerceIn(0.25f, 6f)
        borderOpacityAuto.value = p.getBoolean("borderOpacityAuto", true)
        borderOpacity.intValue = p.getInt("borderOpacity", 40).coerceIn(0, 100)
        borderMode.intValue = p.getInt("borderMode", 0).coerceIn(0, 3)
        borderColorHex.value = p.getString("borderColorHex", "#FFFFFF") ?: "#FFFFFF"
        activePresetName.value = p.getString("activePresetName", "Default") ?: "Default"
    }

    private fun save(block: android.content.SharedPreferences.Editor.() -> Unit) {
        prefs?.edit()?.apply(block)?.apply()
    }

    fun setIncoming(v: Boolean) { incoming.value = v; activePresetName.value = "Custom"; save { putBoolean("incoming", v); putString("activePresetName", "Custom") } }
    fun setOutgoing(v: Boolean) { outgoing.value = v; activePresetName.value = "Custom"; save { putBoolean("outgoing", v); putString("activePresetName", "Custom") } }
    fun setGlassMode(v: Int) { glassMode.intValue = v.coerceIn(0, 2); activePresetName.value = "Custom"; save { putInt("glassMode", glassMode.intValue); putString("activePresetName", "Custom") } }
    fun setOpacity(v: Int) { opacity.intValue = v.coerceIn(1, 100); activePresetName.value = "Custom"; save { putInt("opacity", opacity.intValue); putString("activePresetName", "Custom") } }
    fun setOpacityOutAuto(v: Boolean) { opacityOutAuto.value = v; activePresetName.value = "Custom"; save { putBoolean("opacityOutAuto", v); putString("activePresetName", "Custom") } }
    fun setOpacityOut(v: Int) { opacityOut.intValue = v.coerceIn(1, 100); opacityOutAuto.value = false; activePresetName.value = "Custom"; save { putInt("opacityOut", opacityOut.intValue); putBoolean("opacityOutAuto", false); putString("activePresetName", "Custom") } }
    fun setBlur(v: Int) { blur.intValue = v.coerceIn(0, 3); activePresetName.value = "Custom"; save { putInt("blur", blur.intValue); putString("activePresetName", "Custom") } }
    fun setRefraction(v: Int) { refraction.intValue = v.coerceIn(0, 3); activePresetName.value = "Custom"; save { putInt("refraction", refraction.intValue); putString("activePresetName", "Custom") } }
    fun setLiquidBlur(v: Int) { liquidBlur.intValue = v.coerceIn(0, 3); activePresetName.value = "Custom"; save { putInt("liquidBlur", liquidBlur.intValue); putString("activePresetName", "Custom") } }
    fun setIosBevel(v: Int) { iosBevel.intValue = v.coerceIn(0, 3); activePresetName.value = "Custom"; save { putInt("iosBevel", iosBevel.intValue); putString("activePresetName", "Custom") } }
    fun setIosDispersion(v: Int) { iosDispersion.intValue = v.coerceIn(0, 3); activePresetName.value = "Custom"; save { putInt("iosDispersion", iosDispersion.intValue); putString("activePresetName", "Custom") } }
    fun setIosClarity(v: Int) { iosClarity.intValue = v.coerceIn(0, 3); activePresetName.value = "Custom"; save { putInt("iosClarity", iosClarity.intValue); putString("activePresetName", "Custom") } }
    fun setVibrancy(v: Int) { vibrancy.intValue = v.coerceIn(0, 3); activePresetName.value = "Custom"; save { putInt("vibrancy", vibrancy.intValue); putString("activePresetName", "Custom") } }
    fun setBorder(v: Boolean) { border.value = v; activePresetName.value = "Custom"; save { putBoolean("border", v); putString("activePresetName", "Custom") } }
    fun setBorderStyle(v: Int) { borderStyle.intValue = v.coerceIn(0, 1); activePresetName.value = "Custom"; save { putInt("borderStyle", borderStyle.intValue); putString("activePresetName", "Custom") } }
    fun setLiveGlare(v: Boolean) { liveGlare.value = v; activePresetName.value = "Custom"; save { putBoolean("liveGlare", v); putString("activePresetName", "Custom") } }
    fun setLiveSync(v: Boolean) { liveSync.value = v; save { putBoolean("liveSync", v) } }
    fun setBorderWidth(v: Float) { borderWidth.value = v.coerceIn(0.25f, 6f); activePresetName.value = "Custom"; save { putFloat("borderWidth", borderWidth.value); putString("activePresetName", "Custom") } }
    fun setBorderOpacityAuto(v: Boolean) { borderOpacityAuto.value = v; activePresetName.value = "Custom"; save { putBoolean("borderOpacityAuto", v); putString("activePresetName", "Custom") } }
    fun setBorderOpacity(v: Int) { borderOpacity.intValue = v.coerceIn(0, 100); borderOpacityAuto.value = false; activePresetName.value = "Custom"; save { putInt("borderOpacity", borderOpacity.intValue); putBoolean("borderOpacityAuto", false); putString("activePresetName", "Custom") } }
    fun setBorderMode(v: Int) { borderMode.intValue = v.coerceIn(0, 3); activePresetName.value = "Custom"; save { putInt("borderMode", borderMode.intValue); putString("activePresetName", "Custom") } }
    fun setBorderColorHex(hex: String) { borderColorHex.value = hex; activePresetName.value = "Custom"; save { putString("borderColorHex", hex); putString("activePresetName", "Custom") } }

    fun applyPreset(p: Preset) {
        glassMode.intValue = p.glassMode
        opacity.intValue = p.opacity
        opacityOutAuto.value = p.opacityOut == null
        opacityOut.intValue = p.opacityOut ?: p.opacity
        blur.intValue = p.blur
        refraction.intValue = p.refraction
        liquidBlur.intValue = p.liquidBlur
        iosBevel.intValue = p.iosBevel
        iosDispersion.intValue = p.iosDispersion
        iosClarity.intValue = p.iosClarity
        vibrancy.intValue = p.vibrancy
        border.value = p.border
        borderStyle.intValue = p.borderStyle
        liveGlare.value = p.liveGlare
        borderWidth.value = p.borderWidth
        borderOpacityAuto.value = p.borderOpacity == null
        borderOpacity.intValue = p.borderOpacity ?: 40
        borderMode.intValue = p.borderMode
        activePresetName.value = p.title
        save {
            putInt("glassMode", glassMode.intValue)
            putInt("opacity", opacity.intValue)
            putBoolean("opacityOutAuto", opacityOutAuto.value)
            putInt("opacityOut", opacityOut.intValue)
            putInt("blur", blur.intValue)
            putInt("refraction", refraction.intValue)
            putInt("liquidBlur", liquidBlur.intValue)
            putInt("iosBevel", iosBevel.intValue)
            putInt("iosDispersion", iosDispersion.intValue)
            putInt("iosClarity", iosClarity.intValue)
            putInt("vibrancy", vibrancy.intValue)
            putBoolean("border", border.value)
            putInt("borderStyle", borderStyle.intValue)
            putBoolean("liveGlare", liveGlare.value)
            putFloat("borderWidth", borderWidth.value)
            putBoolean("borderOpacityAuto", borderOpacityAuto.value)
            putInt("borderOpacity", borderOpacity.intValue)
            putInt("borderMode", borderMode.intValue)
            putString("activePresetName", p.title)
        }
    }

    fun resetDefaults() {
        incoming.value = false
        outgoing.value = false
        glassMode.intValue = 2
        opacity.intValue = 55
        opacityOutAuto.value = true
        opacityOut.intValue = 55
        blur.intValue = 1
        refraction.intValue = 1
        liquidBlur.intValue = 2
        iosBevel.intValue = 1
        iosDispersion.intValue = 1
        iosClarity.intValue = 2
        vibrancy.intValue = 0
        border.value = true
        borderStyle.intValue = 0
        liveGlare.value = true
        liveSync.value = false
        borderWidth.value = 1f
        borderOpacityAuto.value = true
        borderOpacity.intValue = 40
        borderMode.intValue = 0
        borderColorHex.value = "#FFFFFF"
        activePresetName.value = "Default"
        save {
            clear()
            putBoolean("incoming", false)
            putBoolean("outgoing", false)
            putInt("glassMode", 2)
            putInt("opacity", 55)
            putBoolean("opacityOutAuto", true)
            putInt("opacityOut", 55)
            putInt("blur", 1)
            putInt("refraction", 1)
            putInt("liquidBlur", 2)
            putInt("iosBevel", 1)
            putInt("iosDispersion", 1)
            putInt("iosClarity", 2)
            putInt("vibrancy", 0)
            putBoolean("border", true)
            putInt("borderStyle", 0)
            putBoolean("liveGlare", true)
            putBoolean("liveSync", false)
            putFloat("borderWidth", 1f)
            putBoolean("borderOpacityAuto", true)
            putInt("borderOpacity", 40)
            putInt("borderMode", 0)
            putString("borderColorHex", "#FFFFFF")
            putString("activePresetName", "Default")
        }
    }

    fun isActiveFor(fromMe: Boolean): Boolean = if (fromMe) outgoing.value else incoming.value

    fun effectiveTintAlpha(fromMe: Boolean): Float {
        val pct = if (fromMe && !opacityOutAuto.value) opacityOut.intValue else opacity.intValue
        return (pct / 100f).coerceIn(0.06f, 0.96f)
    }

    fun parsedBorderColor(accent: Color, dark: Boolean): Color = when (borderMode.intValue) {
        1 -> Color.White
        2 -> Color.Black
        3 -> runCatching { Color(android.graphics.Color.parseColor(borderColorHex.value)) }.getOrElse { Color.White }
        else -> if (dark) accent.copy(alpha = 1f) else Color.White
    }

    fun shortSummary(): String {
        val targets = when {
            incoming.value && outgoing.value -> "Incoming & Outgoing"
            incoming.value -> "Incoming"
            outgoing.value -> "Outgoing"
            else -> "Off"
        }
        return "$targets · ${GLASS_MODES[glassMode.intValue]} · ${opacity.intValue}%"
    }

    /** Returns human-readable list of settings that differ from defaults. */
    fun changedItems(): List<String> {
        val list = mutableListOf<String>()
        if (!incoming.value) list.add("Incoming: Off")
        if (outgoing.value) list.add("Outgoing: On")
        if (glassMode.intValue != 2) list.add("Mode: ${GLASS_MODES[glassMode.intValue]}")
        if (opacity.intValue != 55) list.add("Tint opacity: ${opacity.intValue}%")
        if (!opacityOutAuto.value) list.add("Outgoing opacity: ${opacityOut.intValue}%")
        when (glassMode.intValue) {
            2 -> {
                if (refraction.intValue != 1) list.add("Lens: ${IOS_REFRACTION_LEVELS[refraction.intValue]}")
                if (liquidBlur.intValue != 2) list.add("Frost: ${IOS_BLUR_LABELS[liquidBlur.intValue]}")
                if (iosBevel.intValue != 1) list.add("Bevel: ${IOS_BEVEL_LABELS[iosBevel.intValue]}")
                if (iosDispersion.intValue != 1) list.add("Prism: ${IOS_DISPERSION_LABELS[iosDispersion.intValue]}")
                if (iosClarity.intValue != 2) list.add("Clarity: ${IOS_CLARITY_LABELS[iosClarity.intValue]}")
            }
            1 -> {
                if (refraction.intValue != 1) list.add("Refraction: ${REFRACTION_LEVELS[refraction.intValue]}")
                if (liquidBlur.intValue != 2) list.add("Softness: ${LIQUID_BLUR_LABELS[liquidBlur.intValue]}")
            }
            else -> {
                if (blur.intValue != 1) list.add("Blur: ${BLUR_LABELS[blur.intValue]}")
            }
        }
        if (vibrancy.intValue != 0) list.add("Vibrancy: ${VIBRANCY_LABELS[vibrancy.intValue]}")
        if (!border.value) {
            list.add("Border: Off")
        } else {
            if (borderStyle.intValue != 0) list.add("Border: ${BORDER_STYLES[borderStyle.intValue]}")
            if (!liveGlare.value && borderStyle.intValue == 0) list.add("Live glare: Off")
            if (kotlin.math.abs(borderWidth.value - 1f) > 0.05f) list.add("Width: ${String.format("%.2f", borderWidth.value).trimEnd('0').trimEnd('.')}dp")
            if (!borderOpacityAuto.value) list.add("Border opacity: ${borderOpacity.intValue}%")
            if (borderMode.intValue != 0) list.add("Border color: ${if (borderMode.intValue == 3) borderColorHex.value else BORDER_MODES[borderMode.intValue]}")
        }
        return list
    }
}

/**
 * Zero-lag Glass Bubble surface modifier.
 * Draws translucent tint, inner refraction/frost sheen, iOS bevel & prism dispersion,
 * and glare/solid border directly on GPU Canvas inside drawWithContent — zero extra
 * GraphicsLayer captures and zero recompositions during LazyColumn scroll.
 */
fun Modifier.ayxGlassBubble(
    shape: Shape,
    baseColor: Color,
    fromMe: Boolean,
    dark: Boolean,
    accent: Color,
    glarePhase: () -> Float = { 0f },
): Modifier = this
    .clip(shape)
    .drawWithCache {
        val mode = GlassBubblesStore.glassMode.intValue
        val alpha = GlassBubblesStore.effectiveTintAlpha(fromMe)
        val vib = GlassBubblesStore.vibrancy.intValue
        val vibBoost = 1f + vib * 0.14f

        val boostedBase = Color(
            red = (baseColor.red * vibBoost).coerceIn(0f, 1f),
            green = (baseColor.green * vibBoost).coerceIn(0f, 1f),
            blue = (baseColor.blue * vibBoost).coerceIn(0f, 1f),
            alpha = alpha,
        )
        val outline = shape.createOutline(size, layoutDirection, this)
        val clipPathObj = Path().apply {
            when (outline) {
                is Outline.Rounded -> addRoundRect(outline.roundRect)
                is Outline.Rectangle -> addRect(outline.rect)
                is Outline.Generic -> addPath(outline.path)
            }
        }
        val w = size.width
        val h = size.height

        var iosVertBrush: Brush? = null
        var iosPrismBrush: Brush? = null
        var iosBevelBrush: Brush? = null
        var iosBevelStroke: Stroke? = null
        var tgBrush: Brush? = null
        var blurBrush: Brush? = null

        when (mode) {
            2 -> {
                val refLevel = GlassBubblesStore.refraction.intValue
                val clarity = GlassBubblesStore.iosClarity.intValue
                val bevel = GlassBubblesStore.iosBevel.intValue
                val disp = GlassBubblesStore.iosDispersion.intValue
                val topHighlightAlpha = (0.14f + clarity * 0.05f + refLevel * 0.03f).coerceAtMost(0.38f)
                val bottomDepthAlpha = (0.06f + bevel * 0.03f).coerceAtMost(0.22f)
                iosVertBrush = Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = topHighlightAlpha),
                        Color.Transparent,
                        Color.Black.copy(alpha = bottomDepthAlpha),
                    )
                )
                if (disp > 0) {
                    val prismAlpha = (0.06f * disp).coerceAtMost(0.24f)
                    iosPrismBrush = Brush.linearGradient(
                        colors = listOf(
                            Color(0xFF64D2FF).copy(alpha = prismAlpha),
                            Color.Transparent,
                            Color(0xFFFF66C4).copy(alpha = prismAlpha * 0.85f),
                        ),
                        start = Offset.Zero,
                        end = Offset(w, h),
                    )
                }
                if (bevel > 0) {
                    iosBevelStroke = Stroke(width = (0.8f + bevel * 0.7f).dp.toPx())
                    iosBevelBrush = Brush.linearGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.22f + clarity * 0.04f),
                            Color.Transparent,
                            Color.White.copy(alpha = 0.08f),
                        ),
                        start = Offset.Zero,
                        end = Offset(w, h),
                    )
                }
            }
            1 -> {
                val refLevel = GlassBubblesStore.refraction.intValue
                val soft = GlassBubblesStore.liquidBlur.intValue
                val sheen = (0.10f + refLevel * 0.04f).coerceAtMost(0.28f)
                tgBrush = Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = sheen),
                        Color.White.copy(alpha = 0.02f * soft),
                        Color.Black.copy(alpha = 0.08f),
                    ),
                    start = Offset.Zero,
                    end = Offset(w * 0.8f, h),
                )
            }
            else -> {
                val blurLv = GlassBubblesStore.blur.intValue
                blurBrush = Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.08f + blurLv * 0.025f),
                        Color.Transparent,
                    )
                )
            }
        }

        val hasBorder = GlassBubblesStore.border.value
        val borderStyleVal = GlassBubblesStore.borderStyle.intValue
        val liveGlareVal = GlassBubblesStore.liveGlare.value
        val borderStroke = if (hasBorder) Stroke(width = GlassBubblesStore.borderWidth.value.dp.toPx()) else null
        val bColor = if (hasBorder) GlassBubblesStore.parsedBorderColor(accent, dark) else Color.Transparent
        val bAlpha = if (!hasBorder) 0f else if (GlassBubblesStore.borderOpacityAuto.value) {
            if (dark) 0.34f else 0.45f
        } else {
            (GlassBubblesStore.borderOpacity.intValue / 100f).coerceIn(0f, 1f)
        }
        val glareColors = if (hasBorder && borderStyleVal == 0) {
            listOf(
                bColor.copy(alpha = (bAlpha * 1.35f).coerceAtMost(0.95f)),
                bColor.copy(alpha = (bAlpha * 0.25f)),
                bColor.copy(alpha = (bAlpha * 0.9f).coerceAtMost(0.85f)),
            )
        } else emptyList()
        val staticGlareBrush = if (hasBorder && borderStyleVal == 0 && !liveGlareVal) {
            val cx = w * 0.5f; val cy = h * 0.5f
            val dx = cos(0.65f) * w * 0.6f; val dy = sin(0.65f) * h * 0.6f
            Brush.linearGradient(colors = glareColors, start = Offset(cx - dx, cy - dy), end = Offset(cx + dx, cy + dy))
        } else null
        val solidBorderCol = if (hasBorder && borderStyleVal != 0) bColor.copy(alpha = bAlpha) else Color.Transparent

        onDrawWithContent {
            clipPath(clipPathObj) {
                drawRect(boostedBase)
                if (iosVertBrush != null) {
                    drawRect(brush = iosVertBrush)
                    if (iosPrismBrush != null) drawRect(brush = iosPrismBrush)
                    if (iosBevelBrush != null && iosBevelStroke != null) {
                        drawOutline(outline = outline, brush = iosBevelBrush, style = iosBevelStroke)
                    }
                } else if (tgBrush != null) {
                    drawRect(brush = tgBrush)
                } else if (blurBrush != null) {
                    drawRect(brush = blurBrush)
                }
            }
            drawContent()
            if (hasBorder && borderStroke != null) {
                if (borderStyleVal == 0) {
                    val brush = staticGlareBrush ?: run {
                        val angle = glarePhase()
                        val cx = w * 0.5f
                        val cy = h * 0.5f
                        val dx = cos(angle) * w * 0.6f
                        val dy = sin(angle) * h * 0.6f
                        Brush.linearGradient(colors = glareColors, start = Offset(cx - dx, cy - dy), end = Offset(cx + dx, cy + dy))
                    }
                    drawOutline(outline = outline, brush = brush, style = borderStroke)
                } else {
                    drawOutline(outline = outline, color = solidBorderCol, style = borderStroke)
                }
            }
        }
    }

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GlassBubblesSettingsPage() {
    val ctx = LocalContext.current
    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val accent = MaterialTheme.colorScheme.primary
    val wallpaper = remember {
        runCatching {
            val f = File(ctx.filesDir, "wallpaper.jpg")
            if (f.exists()) BitmapFactory.decodeFile(f.absolutePath)?.asImageBitmap() else null
        }.getOrNull()
    }

    // Smooth idle glare animation inside preview when Live Glare is enabled
    val infinite = rememberInfiniteTransition(label = "glass_preview_glare")
    val previewGlare by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (Math.PI * 2.0).toFloat(),
        animationSpec = infiniteRepeatable(tween(5200, easing = LinearEasing), RepeatMode.Restart),
        label = "glare_angle",
    )

    val mode = GlassBubblesStore.glassMode.intValue
    val changed = GlassBubblesStore.changedItems()

    // Live Preview Card
    Text(
        Lang.t("LIVE PREVIEW"),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 6.dp),
    )
    Box(
        Modifier
            .fillMaxWidth()
            .height(176.dp)
            .clip(uiShapeFor(20))
            .background(
                Brush.linearGradient(
                    if (dark) listOf(Color(0xFF0E1B2A), Color(0xFF1E1338), Color(0xFF0E2A2B))
                    else listOf(Color(0xFF74B9FF), Color(0xFFA29BFE), Color(0xFF55EFC4))
                )
            )
    ) {
        if (wallpaper != null) {
            Image(wallpaper, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        }
        Column(
            Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Incoming preview bubble (matches configured bubble style/color)
            val inSpec = bubbleSpec(fromMe = false, dark = dark)
            val recvBase = inSpec.first
            val recvText = inSpec.second
            val inShape = inSpec.third
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
                val mod = if (GlassBubblesStore.incoming.value) {
                    Modifier.ayxGlassBubble(inShape, recvBase, fromMe = false, dark = dark, accent = accent) { previewGlare }
                } else {
                    Modifier.clip(inShape).background(recvBase)
                }
                Box(mod.padding(horizontal = 14.dp, vertical = 9.dp)) {
                    Text(Lang.t("Hey! Glass bubbles look smooth ✨"), color = recvText, style = MaterialTheme.typography.bodyMedium)
                }
            }

            // Outgoing preview bubble (matches configured bubble style/color)
            val outSpec = bubbleSpec(fromMe = true, dark = dark)
            val outBase = outSpec.first
            val outText = outSpec.second
            val outShape = outSpec.third
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                val mod = if (GlassBubblesStore.outgoing.value) {
                    Modifier.ayxGlassBubble(outShape, outBase, fromMe = true, dark = dark, accent = accent) { previewGlare }
                } else {
                    Modifier.clip(outShape).background(outBase)
                }
                Box(mod.padding(horizontal = 14.dp, vertical = 9.dp)) {
                    Text(Lang.t("Zero scroll lag & crisp edges 🚀"), color = outText, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }

    // What Changed summary card
    Surface(
        shape = uiShapeFor(16),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                AyxIcon(Icons.Filled.AutoAwesome, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                Text(
                    Lang.f("Active changes (%s)", GlassBubblesStore.activePresetName.value),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            if (changed.isEmpty()) {
                Text(
                    Lang.t("Default configuration active — Incoming: On, Outgoing: Off, Liquid Glass (iOS), Tint: 55%, Glare border."),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    changed.forEach { tag ->
                        Surface(
                            shape = RoundedCornerShape(99.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                        ) {
                            Text(
                                tag,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                            )
                        }
                    }
                }
            }
        }
    }

    // Apply To
    SettingsGroup(Lang.t("Apply glass effect to")) {
        GlassSwitchRow(Lang.t("Incoming bubbles"), Lang.t("Apply glass style to received messages"), GlassBubblesStore.incoming.value) {
            GlassBubblesStore.setIncoming(it)
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
        GlassSwitchRow(Lang.t("Outgoing bubbles"), Lang.t("Apply glass style to your sent messages"), GlassBubblesStore.outgoing.value) {
            GlassBubblesStore.setOutgoing(it)
        }
    }

    // Glass Style & Opacity
    SettingsGroup(Lang.t("Glass style")) {
        GlassSelectorRow(
            title = Lang.t("Glass mode"),
            options = GlassBubblesStore.GLASS_MODES,
            selected = mode,
            onSelect = { GlassBubblesStore.setGlassMode(it) },
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
        GlassSliderRow(
            title = Lang.t("Tint opacity"),
            valueText = "${GlassBubblesStore.opacity.intValue}%",
            value = GlassBubblesStore.opacity.intValue.toFloat(),
            range = 1f..100f,
            onValueChange = { GlassBubblesStore.setOpacity(it.roundToInt()) },
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
        GlassSwitchRow(
            title = Lang.t("Outgoing opacity: Auto"),
            subtitle = Lang.t("Match incoming opacity automatically"),
            checked = GlassBubblesStore.opacityOutAuto.value,
        ) { GlassBubblesStore.setOpacityOutAuto(it) }
        AnimatedVisibility(visible = !GlassBubblesStore.opacityOutAuto.value) {
            GlassSliderRow(
                title = Lang.t("Outgoing opacity"),
                valueText = "${GlassBubblesStore.opacityOut.intValue}%",
                value = GlassBubblesStore.opacityOut.intValue.toFloat(),
                range = 1f..100f,
                onValueChange = { GlassBubblesStore.setOpacityOut(it.roundToInt()) },
            )
        }
    }

    // Mode-specific tuning
    SettingsGroup(
        when (mode) {
            2 -> Lang.t("Liquid Glass (iOS) tuning")
            1 -> Lang.t("Liquid Glass (TG) tuning")
            else -> Lang.t("Blur tuning")
        }
    ) {
        when (mode) {
            2 -> {
                GlassSelectorRow(Lang.t("Lens strength"), GlassBubblesStore.IOS_REFRACTION_LEVELS, GlassBubblesStore.refraction.intValue) {
                    GlassBubblesStore.setRefraction(it)
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                GlassSelectorRow(Lang.t("Center frost"), GlassBubblesStore.IOS_BLUR_LABELS, GlassBubblesStore.liquidBlur.intValue) {
                    GlassBubblesStore.setLiquidBlur(it)
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                GlassSelectorRow(Lang.t("Bevel width"), GlassBubblesStore.IOS_BEVEL_LABELS, GlassBubblesStore.iosBevel.intValue) {
                    GlassBubblesStore.setIosBevel(it)
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                GlassSelectorRow(Lang.t("Prism dispersion"), GlassBubblesStore.IOS_DISPERSION_LABELS, GlassBubblesStore.iosDispersion.intValue) {
                    GlassBubblesStore.setIosDispersion(it)
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                GlassSelectorRow(Lang.t("Edge clarity"), GlassBubblesStore.IOS_CLARITY_LABELS, GlassBubblesStore.iosClarity.intValue) {
                    GlassBubblesStore.setIosClarity(it)
                }
            }
            1 -> {
                GlassSelectorRow(Lang.t("Glass refraction"), GlassBubblesStore.REFRACTION_LEVELS, GlassBubblesStore.refraction.intValue) {
                    GlassBubblesStore.setRefraction(it)
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                GlassSelectorRow(Lang.t("Glass softness"), GlassBubblesStore.LIQUID_BLUR_LABELS, GlassBubblesStore.liquidBlur.intValue) {
                    GlassBubblesStore.setLiquidBlur(it)
                }
            }
            else -> {
                GlassSelectorRow(Lang.t("Wallpaper blur"), GlassBubblesStore.BLUR_LABELS, GlassBubblesStore.blur.intValue) {
                    GlassBubblesStore.setBlur(it)
                }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
        GlassSelectorRow(Lang.t("Glass vibrancy"), GlassBubblesStore.VIBRANCY_LABELS, GlassBubblesStore.vibrancy.intValue) {
            GlassBubblesStore.setVibrancy(it)
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
        GlassSwitchRow(
            title = Lang.t("Unlimited live wallpaper sync"),
            subtitle = Lang.t("Removes video delay, slightly higher GPU load"),
            checked = GlassBubblesStore.liveSync.value,
        ) { GlassBubblesStore.setLiveSync(it) }
    }

    // Border & Glare
    SettingsGroup(Lang.t("Border & glare")) {
        GlassSwitchRow(Lang.t("Thin border"), Lang.t("Highlight edge around glass bubbles"), GlassBubblesStore.border.value) {
            GlassBubblesStore.setBorder(it)
        }
        AnimatedVisibility(visible = GlassBubblesStore.border.value) {
            Column {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                GlassSelectorRow(Lang.t("Border style"), GlassBubblesStore.BORDER_STYLES, GlassBubblesStore.borderStyle.intValue) {
                    GlassBubblesStore.setBorderStyle(it)
                }
                if (GlassBubblesStore.borderStyle.intValue == 0) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                    GlassSwitchRow(Lang.t("Live glare"), Lang.t("Reacts smoothly to scroll without lag"), GlassBubblesStore.liveGlare.value) {
                        GlassBubblesStore.setLiveGlare(it)
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                GlassSliderRow(
                    title = Lang.t("Border width"),
                    valueText = "${String.format("%.2f", GlassBubblesStore.borderWidth.value).trimEnd('0').trimEnd('.')} dp",
                    value = GlassBubblesStore.borderWidth.value,
                    range = 0.25f..6f,
                    onValueChange = { GlassBubblesStore.setBorderWidth((it * 4f).roundToInt() / 4f) },
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                GlassSwitchRow(
                    title = Lang.t("Border opacity: Auto"),
                    subtitle = Lang.t("Automatically adapts to light/dark theme"),
                    checked = GlassBubblesStore.borderOpacityAuto.value,
                ) { GlassBubblesStore.setBorderOpacityAuto(it) }
                AnimatedVisibility(visible = !GlassBubblesStore.borderOpacityAuto.value) {
                    GlassSliderRow(
                        title = Lang.t("Border opacity"),
                        valueText = "${GlassBubblesStore.borderOpacity.intValue}%",
                        value = GlassBubblesStore.borderOpacity.intValue.toFloat(),
                        range = 0f..100f,
                        onValueChange = { GlassBubblesStore.setBorderOpacity(it.roundToInt()) },
                    )
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                GlassSelectorRow(Lang.t("Border color"), GlassBubblesStore.BORDER_MODES, GlassBubblesStore.borderMode.intValue) {
                    GlassBubblesStore.setBorderMode(it)
                }
                if (GlassBubblesStore.borderMode.intValue == 3) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        GlassBubblesStore.CUSTOM_BORDER_SWATCHES.forEach { hex ->
                            val c = Color(android.graphics.Color.parseColor(hex))
                            val sel = GlassBubblesStore.borderColorHex.value.equals(hex, ignoreCase = true)
                            Box(
                                Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(c)
                                    .border(
                                        BorderStroke(if (sel) 2.5.dp else 1.dp, if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline),
                                        CircleShape,
                                    )
                                    .clickable { GlassBubblesStore.setBorderColorHex(hex) },
                                contentAlignment = Alignment.Center,
                            ) {
                                if (sel) AyxIcon(Icons.Filled.Check, null, tint = if (hex == "#FFFFFF" || hex == "#FFD60A") Color.Black else Color.White, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }
        }
    }

    // Presets
    SettingsGroup(Lang.t("Presets")) {
        GlassBubblesStore.PRESETS.forEachIndexed { idx, preset ->
            val selected = GlassBubblesStore.activePresetName.value == preset.title
            if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(uiShapeFor(12))
                    .clickable { GlassBubblesStore.applyPreset(preset) }
                    .padding(vertical = 10.dp, horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(preset.title, style = MaterialTheme.typography.bodyLarge, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal)
                    Text(preset.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (selected) {
                    AyxIcon(Icons.Filled.Check, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                }
            }
        }
    }

    // Reset button
    OutlinedButton(
        onClick = { GlassBubblesStore.resetDefaults() },
        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        AyxIcon(Icons.Filled.Refresh, null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(Lang.t("Reset Glass Bubbles to defaults"))
    }
}

@Composable
private fun GlassSwitchRow(title: String, subtitle: String? = null, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(Lang.t(title), style = MaterialTheme.typography.bodyLarge)
            if (subtitle != null) {
                Text(Lang.t(subtitle), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Spacer(Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun GlassSelectorRow(title: String, options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(Lang.t(title), style = MaterialTheme.typography.bodyLarge)
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            options.forEachIndexed { idx, label ->
                val isSel = idx == selected
                Surface(
                    shape = RoundedCornerShape(99.dp),
                    color = if (isSel) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, if (isSel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                    modifier = Modifier.clickable { onSelect(idx) },
                ) {
                    Text(Lang.t(label),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isSel) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun GlassSliderRow(title: String, valueText: String, value: Float, range: ClosedFloatingPointRange<Float>, onValueChange: (Float) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(Lang.t(title), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            Text(valueText, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        }
        Slider(value = value, onValueChange = onValueChange, valueRange = range)
    }
}
