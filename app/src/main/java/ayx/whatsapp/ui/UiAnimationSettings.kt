package ayx.whatsapp.ui

import android.content.Context
import androidx.compose.runtime.mutableStateOf

/**
 * Fresh implementation of "User Interface" animation preferences.
 *
 * Inspired by the GENERAL idea seen in the reference dialer screenshot
 * (blur toggles, zoom page transitions, motion-blur-during-zoom, scroll
 * fade-in) — all code below is written from scratch for AyXWhatsapp.
 * No code, assets, or resources were copied from any other app.
 *
 * Persisted in SharedPreferences "ayx_ui_animation" so settings survive
 * restarts. Defaults: blur ON, motion blur ON, scroll animation ON,
 * animation style Fade+Slide (only when no choice was saved — a saved choice always wins).
 */

/** UI surfaces that may receive the background blur effect. */
enum class BlurElement(val label: String) {
    NAVIGATION("Navigation"),
    MENUS("Menus"),
    DIALOGS("Dialogs"),
    BOTTOM_SHEET("Bottom Sheet");
}

/**
 * Page-transition animation style.
 *
 * Owner order 2026-12-17: the selected Fade+Slide stays exactly as
 * it is; every other old style is removed and replaced with new
 * smooth iOS / Material-pattern transitions, implemented from
 * scratch in AyxUiWiring (patterns only, no copied code). A saved
 * value naming a removed style falls back to Fade+Slide on load.
 */
enum class AnimationStyle(val label: String, val subtitle: String) {
    FADE_SLIDE("Fade+Slide", "Fade with slide-up"),
    IOS_PUSH("iOS Push", "Slide in from right, old page parallax out"),
    IOS_SHEET("iOS Sheet", "Sheet rises from bottom, page scales back"),
    MATERIAL_SHARED_X("Material Shared Axis X", "Slide + fade along horizontal axis"),
    MATERIAL_SHARED_Y("Material Shared Axis Y", "Slide + fade along vertical axis"),
    MATERIAL_FADE_THROUGH("Material Fade Through", "Fade out, then fade in with soft scale"),
    MATERIAL_CONTAINER("Material Container", "Grow from center like a container opening"),
    SPRING_POP("Spring Pop", "Springy scale pop with a soft bounce"),
    ELASTIC_SLIDE("Elastic Slide", "Spring slide-up that settles gently"),
    NONE("None", "No animation");
}

object UiAnimationSettings {
    val materialBlurEnabled = mutableStateOf(true)
    val blurElements = mutableStateOf(setOf(BlurElement.NAVIGATION, BlurElement.MENUS))
    val animationStyle = mutableStateOf(AnimationStyle.FADE_SLIDE)
    val motionBlurEnabled = mutableStateOf(true)
    val scrollAnimationEnabled = mutableStateOf(true)

    private var prefs: android.content.SharedPreferences? = null

    fun init(ctx: Context) {
        if (prefs != null) return
        prefs = ctx.getSharedPreferences("ayx_ui_animation", Context.MODE_PRIVATE)
        val p = prefs!!
        materialBlurEnabled.value = p.getBoolean("material_blur", true)
        val saved = p.getStringSet("blur_elements", setOf("NAVIGATION", "MENUS")) ?: emptySet()
        blurElements.value = saved.mapNotNull { name ->
            runCatching { BlurElement.valueOf(name) }.getOrNull()
        }.toSet().ifEmpty { setOf(BlurElement.NAVIGATION, BlurElement.MENUS) }
        animationStyle.value = runCatching {
            AnimationStyle.valueOf(p.getString("animation_style", "FADE_SLIDE") ?: "FADE_SLIDE")
        }.getOrDefault(AnimationStyle.FADE_SLIDE)
        motionBlurEnabled.value = p.getBoolean("motion_blur", true)
        scrollAnimationEnabled.value = p.getBoolean("scroll_animation", true)
    }

    private fun save() {
        prefs?.edit()
            ?.putBoolean("material_blur", materialBlurEnabled.value)
            ?.putStringSet("blur_elements", blurElements.value.map { it.name }.toSet())
            ?.putString("animation_style", animationStyle.value.name)
            ?.putBoolean("motion_blur", motionBlurEnabled.value)
            ?.putBoolean("scroll_animation", scrollAnimationEnabled.value)
            ?.apply()
    }

    fun setMaterialBlur(enabled: Boolean) {
        materialBlurEnabled.value = enabled
        save()
    }

    fun toggleBlurElement(element: BlurElement) {
        val current = blurElements.value.toMutableSet()
        if (!current.add(element)) current.remove(element)
        if (current.isEmpty()) current.add(BlurElement.NAVIGATION)
        blurElements.value = current
        save()
    }

    fun setAnimationStyle(style: AnimationStyle) {
        animationStyle.value = style
        save()
    }

    fun setMotionBlur(enabled: Boolean) {
        motionBlurEnabled.value = enabled
        save()
    }

    fun setScrollAnimation(enabled: Boolean) {
        scrollAnimationEnabled.value = enabled
        save()
    }

    /** True when [element] should be blurred and the master blur toggle is ON. */
    fun blurAppliesTo(element: BlurElement): Boolean =
        materialBlurEnabled.value && blurElements.value.contains(element)
}
