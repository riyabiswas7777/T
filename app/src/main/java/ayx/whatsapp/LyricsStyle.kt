package ayx.whatsapp

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.mutableStateOf

/**
 * Lyrics display style store for the status editor & photo status bake.
 * Holds 54+ kinetic & Alight Motion styles (zero plain/static presets).
 */
object LyricsStyleStore {
    const val REVEAL = 1
    const val POP = 2
    const val SLIDE = 3
    const val TYPEWRITER = 4
    const val FADE = 5
    const val BLUR = 6
    const val ROTATE = 7
    const val TEXT_MOTION = 8
    const val LETTERS = 9
    const val CANDY_POP = 10
    const val CANDY_LETTERS = 11
    const val CANDY_BOUNCE = 12

    // 13..59: Alight Motion & Kinetic Typography presets
    const val AM_S_CURVE_SNAP = 13
    const val AM_VELOCITY_SLAM = 14
    const val AM_MOTION_BLUR_WHIP = 15
    const val AM_ELASTIC_OVERSHOOT = 16
    const val AM_NULL_SPIN_WHIP = 17
    const val AM_CARD_FLIP_3D = 18
    const val AM_SWIVEL_DOOR_3D = 19
    const val AM_DOMINO_TUMBLER = 20
    const val AM_WAVE_RIBBON = 21
    const val AM_PENDULUM_DROP = 22
    const val AM_CHROMATIC_SPLIT = 23
    const val AM_VHS_TRACKING = 24
    const val AM_CYBER_GLITCH = 25
    const val AM_NEON_BLOOM = 26
    const val AM_LASER_WIPE = 27
    const val AM_MIRROR_ECHO = 28
    const val AM_SHUTTER_OPEN = 29
    const val AM_RUBBER_BAND = 30
    const val AM_SPIRAL_VORTEX = 31
    const val AM_STOMP_IMPACT = 32
    const val AM_PRISM_SHIFT = 33
    const val AM_LIQUID_RISE = 34
    const val AM_SMOKE_DISSOLVE = 35
    const val AM_SPARKLE_STROBE = 36
    const val AM_TYPEMATRIX_DECODE = 37
    const val AM_TERMINAL_CURSOR = 38
    const val AM_SPLIT_CURTAINS = 39
    const val AM_STAIRCASE_LIFT = 40
    const val AM_ACCORDION_SPREAD = 41
    const val AM_SHOCKWAVE_RING = 42
    const val AM_FILM_SUBTITLE = 43
    const val AM_FROSTED_PILL_POP = 44
    const val AM_GOLD_FOIL_GLIDE = 45
    const val AM_VAPORWAVE_HORIZON = 46
    const val AM_ITALIC_WHIP = 47
    const val AM_KINETIC_ZOOM_OUT = 48
    const val AM_ORBIT_CAROUSEL = 49
    const val AM_ACOUSTIC_EQ = 50
    const val AM_MAGNETIC_PULL = 51
    const val AM_DROP_RICOCHET = 52
    const val AM_ORIGAMI_FOLD = 53
    const val AM_HALOGEN_FLICKER = 54
    const val AM_HEARTBEAT_PULSE = 55
    const val AM_SPEED_RAMP_ROLL = 56
    const val AM_GHOST_WIPE = 57
    const val AM_INK_BLEED = 58
    const val AM_GRAVITY_FLOAT = 59

    const val LYRIC_BASE_SP = 27f
    const val LYRIC_LINE_SP = 31f

    fun baseFractionOfWidth(ctx: Context): Float {
        val dm = ctx.resources.displayMetrics
        if (dm.widthPixels <= 0) return 0f
        val basePx = android.util.TypedValue.applyDimension(android.util.TypedValue.COMPLEX_UNIT_SP, LYRIC_BASE_SP, dm)
        return basePx / dm.widthPixels.toFloat()
    }

    data class Option(
        val id: Int,
        val label: String,
        val desc: String,
        val category: String = "Alight Motion",
        val badge: String = "AM",
    )

    val CATEGORIES = listOf("All", "Alight Motion", "3D & Physics", "Glitch & RGB", "Kinetic Type", "Candy & Glow")

    // Zero plain/static styles: every option carries genuine kinetic, 3D, physics, glow, or AM graph motion.
    val OPTIONS = listOf(
        Option(AM_S_CURVE_SNAP, "AM S-Curve Snap", "Tight Alight Motion speed-graph whip snap with blur settle", "Alight Motion", "S-Curve"),
        Option(REVEAL, "AM Word Reveal", "Words ignite sequentially with accent highlight pulse", "Kinetic Type", "Karaoke"),
        Option(BLUR, "AM Motion Melt", "Smooth motion-blur trail melting into crisp focus", "Alight Motion", "Blur"),
        Option(TEXT_MOTION, "AM Text Motion", "Per-character spring glide + velocity stagger", "Kinetic Type", "Chars"),
        Option(LETTERS, "AM Letter Trace", "Characters stamp live onto the beat one by one", "Kinetic Type", "Sync"),
        Option(CANDY_POP, "Candy Elastic Pop", "Pastel words bounce in on 1.7 overshoot spring", "Candy & Glow", "Candy"),
        Option(CANDY_LETTERS, "Candy Char Spring", "Pastel letters pop vertically char-by-char", "Candy & Glow", "Candy"),
        Option(CANDY_BOUNCE, "Candy Tracking Wave", "Pastel bounce with expanding tracking settle", "Candy & Glow", "Candy"),
        Option(AM_VELOCITY_SLAM, "AM Velocity Slam", "Heavy Z-punch drop zooming fast from 1.9x to lock", "Alight Motion", "Slam"),
        Option(AM_MOTION_BLUR_WHIP, "AM Whip Pan Blur", "Horizontal speed whip across screen with directional blur", "Alight Motion", "Whip"),
        Option(AM_ELASTIC_OVERSHOOT, "AM Squash & Stretch", "Stretches along X/Y then springs cleanly into shape", "3D & Physics", "Elastic"),
        Option(AM_NULL_SPIN_WHIP, "AM Null Pivot Spin", "Anchored -40° rotational whip + overshoot scale", "Alight Motion", "Spin"),
        Option(AM_CARD_FLIP_3D, "3D Pitch Card Flip", "Perspective X-axis 3D card tumble word by word", "3D & Physics", "3D X"),
        Option(AM_SWIVEL_DOOR_3D, "3D Swivel Gate", "Y-axis 3D door swing opening cleanly into view", "3D & Physics", "3D Y"),
        Option(AM_DOMINO_TUMBLER, "3D Domino Cascade", "Sequential per-character 3D domino pitch rotation", "3D & Physics", "Domino"),
        Option(AM_WAVE_RIBBON, "Ribbon Sine Wave", "Continuous liquid sine undulation across characters", "Kinetic Type", "Wave"),
        Option(AM_PENDULUM_DROP, "AM Pendulum Swing", "Top-pivoted damped harmonic pendulum oscillation", "3D & Physics", "Swing"),
        Option(AM_CHROMATIC_SPLIT, "Chromatic RGB Split", "Cyan & magenta channel separation snapping together", "Glitch & RGB", "RGB"),
        Option(AM_VHS_TRACKING, "VHS Tape Jitter", "Analog horizontal scan-line tear & tracking settle", "Glitch & RGB", "VHS"),
        Option(AM_CYBER_GLITCH, "Cyber Slice Glitch", "High-energy jitter slices + electric cyan micro-flash", "Glitch & RGB", "Glitch"),
        Option(AM_NEON_BLOOM, "Neon Halo Bloom", "Radiant glow swell pulsing around sharp strokes", "Candy & Glow", "Neon"),
        Option(AM_LASER_WIPE, "Laser Beam Sweep", "Knife-edge gradient sweep flashing bright across line", "Candy & Glow", "Laser"),
        Option(AM_MIRROR_ECHO, "Mirror Ghost Echo", "Dual translucent shadow trails converging onto center", "Alight Motion", "Echo"),
        Option(AM_SHUTTER_OPEN, "Aperture Shutter Zip", "Vertical scaleY camera shutter snap per character", "Alight Motion", "Shutter"),
        Option(AM_RUBBER_BAND, "Rubber Band Pull", "Wide horizontal stretch snapping tightly onto baseline", "3D & Physics", "Stretch"),
        Option(AM_SPIRAL_VORTEX, "Spiral Vortex Lock", "Orbiting spiral sweep converging with rotation settle", "3D & Physics", "Vortex"),
        Option(AM_STOMP_IMPACT, "Beat Stomp Impact", "Heavy vertical drop followed by micro beat tremor", "3D & Physics", "Stomp"),
        Option(AM_PRISM_SHIFT, "Prism Dispersion", "Spectral RGB dispersion halo tightening into clean text", "Glitch & RGB", "Prism"),
        Option(AM_LIQUID_RISE, "Liquid Mercury Rise", "Viscous upward wave rise with glassy blur trail", "Candy & Glow", "Liquid"),
        Option(AM_SMOKE_DISSOLVE, "Smoke Blur Burn", "Expanded misty cloud condensing sharply per word", "Alight Motion", "Smoke"),
        Option(AM_SPARKLE_STROBE, "Strobe Beat Flash", "Double-beat luminance flash + crisp scale lock", "Candy & Glow", "Strobe"),
        Option(AM_TYPEMATRIX_DECODE, "Matrix Cipher Decode", "Scrambling glyphs resolving letter-by-letter to lyrics", "Kinetic Type", "Decode"),
        Option(AM_TERMINAL_CURSOR, "Kinetic Terminal", "Snap cadence + glowing vertical cursor pulse", "Kinetic Type", "Code"),
        Option(AM_SPLIT_CURTAINS, "Split Stage Curtains", "Odd & even words fly inward from opposing edges", "Alight Motion", "Split"),
        Option(AM_STAIRCASE_LIFT, "Staircase Iso Lift", "Diagonal ascending step animation across words", "Kinetic Type", "Steps"),
        Option(AM_ACCORDION_SPREAD, "Accordion Tracking", "Wide letter/word expansion snapping tight cleanly", "Alight Motion", "Track"),
        Option(AM_SHOCKWAVE_RING, "Sonic Shockwave", "Blast pop with expanding ghost shockwave wave", "3D & Physics", "Wave"),
        Option(AM_FILM_SUBTITLE, "Cinema Glass Pill", "Sleek dark cinema frosted capsule + smooth rise", "Candy & Glow", "Cinema"),
        Option(AM_FROSTED_PILL_POP, "Glass Word Capsules", "Individual translucent pill badges popping per word", "Candy & Glow", "Glass"),
        Option(AM_GOLD_FOIL_GLIDE, "Gold Foil Shimmer", "Warm metallic specular sheen sweeping every frame", "Candy & Glow", "Gold"),
        Option(AM_VAPORWAVE_HORIZON, "Vaporwave Retro", "Neon slant horizon drift with pastel cyan bloom", "Glitch & RGB", "Retro"),
        Option(AM_ITALIC_WHIP, "Kinetic Skew Whip", "Fast slanted speed-ramp skew straightening upright", "Alight Motion", "Skew"),
        Option(AM_KINETIC_ZOOM_OUT, "Hyper Zoom Crash", "Dramatic wide zoom crash shrinking onto target beat", "Alight Motion", "Zoom"),
        Option(AM_ORBIT_CAROUSEL, "3D Orbit Carousel", "Curved arc swing sweeping inward around depth axis", "3D & Physics", "Orbit"),
        Option(AM_ACOUSTIC_EQ, "Acoustic EQ Bounce", "Music equalizer vertical bounce pulsing per glyph", "Kinetic Type", "EQ"),
        Option(AM_MAGNETIC_PULL, "Magnetic Assembly", "Scattered words pulled explosively to center lock", "3D & Physics", "Magnet"),
        Option(AM_DROP_RICOCHET, "Gravity Ricochet", "Fast fall hitting floor + lively physics rebound", "3D & Physics", "Bounce"),
        Option(AM_ORIGAMI_FOLD, "Origami 3D Unfold", "Dual-axis angular paper fold opening per word", "3D & Physics", "3D Fold"),
        Option(AM_HALOGEN_FLICKER, "Halogen Ignition", "Fluorescent flicker startup igniting bright neon", "Glitch & RGB", "Flicker"),
        Option(AM_HEARTBEAT_PULSE, "Heartbeat Thump", "Double lub-dub rhythmic thump pulse on every word", "3D & Physics", "Pulse"),
        Option(AM_SPEED_RAMP_ROLL, "Speed Ramp Roll", "Alight Motion rapid baseline roll-up with tight brake", "Alight Motion", "Ramp"),
        Option(AM_GHOST_WIPE, "Twin Ghost Merge", "Opposing translucent silhouettes locking at center", "Alight Motion", "Ghost"),
        Option(AM_INK_BLEED, "Cinema Ink Bloom", "Soft ink-drop scale expansion + crisp edge lock", "Candy & Glow", "Ink"),
        Option(AM_GRAVITY_FLOAT, "Zero-G Drift", "Weightless anti-gravity levitation with gentle tilt", "3D & Physics", "Float"),
    )

    val style = mutableStateOf(AM_S_CURVE_SNAP)

    private var prefs: SharedPreferences? = null

    fun init(ctx: Context) {
        if (prefs != null) return
        val p = ctx.getSharedPreferences("ayx_lyrics_style", Context.MODE_PRIVATE)
        prefs = p
        val saved = p.getInt("style", AM_S_CURVE_SNAP)
        style.value = if (OPTIONS.any { it.id == saved }) saved else AM_S_CURVE_SNAP
        colorArgb.value = p.getInt("color", 0)
    }

    fun setStyle(v: Int) {
        val next = if (OPTIONS.any { it.id == v }) v else AM_S_CURVE_SNAP
        style.value = next
        prefs?.edit()?.putInt("style", next)?.apply()
    }

    val colorArgb = mutableStateOf(0)

    data class ColorOption(val label: String, val argb: Int)

    val COLOR_OPTIONS = listOf(
        ColorOption("Default", 0),
        ColorOption("White", 0xFFFFFFFF.toInt()),
        ColorOption("Green", 0xFF4ADE80.toInt()),
        ColorOption("Amber", 0xFFFFB84D.toInt()),
        ColorOption("Sky", 0xFF4DC3FF.toInt()),
        ColorOption("Violet", 0xFFB388FF.toInt()),
        ColorOption("Pink", 0xFFFF7AC8.toInt()),
        ColorOption("Cyan", 0xFF3EE6D8.toInt()),
        ColorOption("Black", 0xFF000000.toInt()),
        ColorOption("Blue", 0xFF0A84FF.toInt()),
    )

    fun activeColorArgb(): Int = if (colorArgb.value != 0) colorArgb.value else 0xFFFF4848.toInt()

    fun setColor(v: Int) {
        colorArgb.value = v
        prefs?.edit()?.putInt("color", v)?.apply()
    }

    fun colorLabel(argb: Int): String = COLOR_OPTIONS.firstOrNull { it.argb == argb }?.label ?: "Custom"

    fun label(id: Int): String = OPTIONS.firstOrNull { it.id == id }?.label ?: "AM S-Curve Snap"
}
