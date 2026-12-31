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
enum class AnimCategory(val label: String) {
    ALL("All"),
    FLUID("Fluid"),
    SLIDE("Slide"),
    SHEET("Sheet"),
    DEPTH("Depth"),
    FADE("Fade"),
    MINIMAL("Minimal"),
}

/**
 * Page-transition animation style (56 curated smooth & soft transitions).
 * Original enum identifiers are preserved so saved user preferences stay valid.
 */
enum class AnimationStyle(
    val label: String,
    val subtitle: String,
    val category: AnimCategory = AnimCategory.FLUID,
    val durationMs: Int = 260,
    val feel: String = "Soft",
) {
    // --- Classic / Preserved Defaults ---
    FADE_SLIDE("Fade+Slide", "Soft fade with gentle vertical glide", AnimCategory.FLUID, 240, "Soft"),
    IOS_PUSH("iOS Push", "Right slide in with 30% parallax depth", AnimCategory.SLIDE, 350, "Fluid"),
    IOS_SHEET("iOS Sheet", "Smooth rise from bottom with soft shrink", AnimCategory.SHEET, 360, "Silky"),
    MATERIAL_SHARED_X("Shared Axis X", "Balanced horizontal slide and fade", AnimCategory.SLIDE, 290, "Balanced"),
    MATERIAL_FADE_THROUGH("Fade Through", "Clean fade with subtle scale settle", AnimCategory.FADE, 260, "Calm"),
    NONE("None", "Instant cut with no transition motion", AnimCategory.MINIMAL, 0, "Instant"),

    // --- Fluid (9 more = 10 total) ---
    SILK_GLIDE("Silk Glide", "Weightless upward drift with soft fade", AnimCategory.FLUID, 270, "Silky"),
    VELVET_FLOW("Velvet Flow", "Cushioned lateral ease with gentle settle", AnimCategory.FLUID, 300, "Velvet"),
    AIR_CUSHION("Air Cushion", "Feather-light deceleration curve", AnimCategory.FLUID, 280, "Soft"),
    CLOUD_DRIFT("Cloud Drift", "Slow airy motion for calm browsing", AnimCategory.FLUID, 340, "Airy"),
    DEW_SETTLE("Dew Settle", "Subtle micro-lift with liquid fade", AnimCategory.FLUID, 250, "Liquid"),
    SATIN_SWEEP("Satin Sweep", "Polished horizontal ribbon transition", AnimCategory.FLUID, 285, "Silky"),
    BREEZE_ARC("Breeze Arc", "Featherweight side glide with ease-out", AnimCategory.FLUID, 265, "Airy"),
    MIST_RESOLVE("Mist Resolve", "Soft rise melting cleanly into focus", AnimCategory.FLUID, 310, "Calm"),
    LUMEN_GLIDE("Lumen Glide", "Refined low-travel slide with crisp exit", AnimCategory.FLUID, 255, "Fluid"),

    // --- Slide (8 more = 10 total) ---
    SOFT_PUSH("Soft Push", "Shorter gentle right-to-left push", AnimCategory.SLIDE, 290, "Soft"),
    WHISPER_PARALLAX("Whisper Parallax", "Subtle 18% background parallax push", AnimCategory.SLIDE, 310, "Fluid"),
    EDITORIAL_SLIDE("Editorial Slide", "Measured magazine-style lateral shift", AnimCategory.SLIDE, 330, "Calm"),
    RIBBON_PASS("Ribbon Pass", "Symmetric dual-screen glide", AnimCategory.SLIDE, 275, "Balanced"),
    CARD_DECK("Card Deck", "Incoming layer glides over resting page", AnimCategory.SLIDE, 305, "Crisp"),
    GLIDE_LEFT("Glide Left", "Minimal 12% horizontal drift", AnimCategory.SLIDE, 240, "Soft"),
    PAN_SMOOTH("Pan Smooth", "Steady continuous horizontal pan", AnimCategory.SLIDE, 320, "Silky"),
    COAST_SLIDE("Coast Slide", "Long tail deceleration sideways slide", AnimCategory.SLIDE, 355, "Velvet"),

    // --- Sheet (8 more = 9 total) ---
    SOFT_SHEET("Soft Sheet", "Gentle partial rise with smooth fade", AnimCategory.SHEET, 280, "Soft"),
    VELVET_DRAPE("Velvet Drape", "Full rise with deep calm deceleration", AnimCategory.SHEET, 340, "Velvet"),
    PEEK_RISE("Peek Rise", "Short 18% upward sheet reveal", AnimCategory.SHEET, 250, "Soft"),
    FLOAT_PANEL("Float Panel", "Panel floats up while backdrop tucks in", AnimCategory.SHEET, 310, "Fluid"),
    DROP_CURTAIN("Drop Curtain", "Subtle downward reveal with quiet fade", AnimCategory.SHEET, 275, "Calm"),
    CASCADE_RISE("Cascade Rise", "Layered soft vertical lift and scale", AnimCategory.SHEET, 295, "Silky"),
    GLASS_DRAWER("Glass Drawer", "Crisp bottom drawer with recessed back", AnimCategory.SHEET, 325, "Liquid"),
    PILLOW_LIFT("Pillow Lift", "Rounded cushioned rise with zero bounce", AnimCategory.SHEET, 290, "Soft"),

    // --- Depth (10 total) ---
    SOFT_ZOOM("Soft Zoom", "Gentle 0.94 to 1.00 focal zoom", AnimCategory.DEPTH, 260, "Soft"),
    MICRO_ZOOM("Micro Zoom", "Ultra-subtle 0.97 scale breath", AnimCategory.DEPTH, 220, "Subtle"),
    VELVET_DEPTH("Velvet Depth", "Receding backdrop with calm focus pull", AnimCategory.DEPTH, 310, "Velvet"),
    APERTURE_PULL("Aperture Pull", "Cinema-soft depth zoom in and out", AnimCategory.DEPTH, 330, "Silky"),
    LENS_SETTLE("Lens Settle", "Subtle pullback from 1.04 to rest", AnimCategory.DEPTH, 280, "Liquid"),
    LAYER_TUCK("Layer Tuck", "Old page tucks gently to 0.95 scale", AnimCategory.DEPTH, 270, "Fluid"),
    ZEN_RECEDE("Zen Recede", "Quiet shrink dissolve for deep navigation", AnimCategory.DEPTH, 300, "Calm"),
    FOCUS_BLOOM("Focus Bloom", "Soft center expansion with clean fade", AnimCategory.DEPTH, 265, "Soft"),
    PARALLAX_DEPTH("Parallax Depth", "Side slide paired with gentle 0.95 depth", AnimCategory.DEPTH, 320, "Fluid"),
    STAGE_ZOOM("Stage Zoom", "Balanced foreground pop and backdrop tuck", AnimCategory.DEPTH, 295, "Balanced"),

    // --- Fade (9 more = 10 total) ---
    PURE_CROSSFADE("Pure Crossfade", "Smooth symmetric dissolve, zero shift", AnimCategory.FADE, 220, "Calm"),
    SILK_DISSOLVE("Silk Dissolve", "Extra-soft prolonged crossfade", AnimCategory.FADE, 320, "Silky"),
    FROST_FADE("Frost Fade", "Overlapping calm fade with gentle depth", AnimCategory.FADE, 280, "Liquid"),
    TWILIGHT_FADE("Twilight Fade", "Gradual overlap designed for OLED dark", AnimCategory.FADE, 300, "Velvet"),
    WHISPER_FADE("Whisper Fade", "Minimal light fade for effortless speed", AnimCategory.FADE, 195, "Soft"),
    HORIZON_FADE("Horizon Fade", "Subtle horizontal breath with fade", AnimCategory.FADE, 250, "Airy"),
    PILLOW_FADE("Pillow Fade", "Tiny upward float folded into a dissolve", AnimCategory.FADE, 245, "Soft"),
    MIRROR_FADE("Mirror Fade", "Exit first then clean calm reveal", AnimCategory.FADE, 275, "Balanced"),
    AURA_FADE("Aura Fade", "Soft lingering glow-free scale dissolve", AnimCategory.FADE, 290, "Calm"),

    // --- Minimal (6 more = 7 total) ---
    SNAP_FADE("Snap Fade", "Fast 140ms clean fade transition", AnimCategory.MINIMAL, 140, "Crisp"),
    QUICK_SLIDE("Quick Slide", "Compact 170ms subtle side nudge", AnimCategory.MINIMAL, 170, "Crisp"),
    MICRO_LIFT("Micro Lift", "Tiny 6% lift in 160ms", AnimCategory.MINIMAL, 160, "Crisp"),
    SWIFT_PUSH("Swift Push", "Tight 200ms responsive push", AnimCategory.MINIMAL, 200, "Fluid"),
    FEATHER_CUT("Feather Cut", "Nearly instant 110ms edge softener", AnimCategory.MINIMAL, 110, "Fast"),
    CALM_STEP("Calm Step", "Low-motion 180ms gentle fade-in", AnimCategory.MINIMAL, 180, "Calm");
}

object UiAnimationSettings {
    val materialBlurEnabled = mutableStateOf(true)
    val blurElements = mutableStateOf(setOf(BlurElement.NAVIGATION, BlurElement.MENUS))
    val animationStyle = mutableStateOf(AnimationStyle.FADE_SLIDE)
    val motionBlurEnabled = mutableStateOf(false) // default OFF (user order 2026-12-31)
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
        motionBlurEnabled.value = p.getBoolean("motion_blur", false)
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
