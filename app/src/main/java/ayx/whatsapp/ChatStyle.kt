package ayx.whatsapp

import android.content.Context
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.Color

/**
 * Chat appearance preferences — bubble style, custom bubble colors, and chat-header frost.
 * Persisted locally and observable, so changes apply to chats immediately.
 */
object ChatStyle {
    // ios | whatsapp | material | rounded | compact | gb
    val bubbleStyle = mutableStateOf("ios")
    // Three INDEPENDENT Style Blur strengths (Settings -> Appearance ->
    // Style Blur). The stored value IS the effective full-resolution
    // blur radius in dp (0 = off); there is no hidden minimum floor, so
    // every step is a genuinely different softness. Defaults keep the
    // established 32dp hard-frost look.
    // A. Bottom navigation capsule + bottom edge blur (New + Classic).
    val navigationBlurDp = mutableStateOf(0) // navigation blur removed
    // B. Rounded glass boxes: Home WhatsAyX pill, individual chat
    //    username pill, matching floating header pieces, Settings pill.
    val roundedBoxBlurDp = mutableStateOf(32)
    // C. Full-width header background blur (Home + individual chat +
    //    status-bar area + shared pager header), ending at the pill centre.
    val headerBackgroundBlurDp = mutableStateOf(32)
    val headerBackgroundEnabled = mutableStateOf(true)
    // Legacy mirrors, kept only so older call sites / persisted values
    // keep working. blurDp mirrors the rounded-box strength (the old
    // chat-header value), navBlurDp mirrors navigation, and
    // homeChromeBlurDp mirrors the header-background strength.
    val blurDp = mutableStateOf(32)
    val blurEnabled = mutableStateOf(true)
    val headerBlurDp = blurDp
    val scrollBlurDp = blurDp
    val navBlurDp = mutableStateOf(32)
    val navBlurEnabled = mutableStateOf(true)
    val homeChromeBlurDp = mutableStateOf(32)
    // chat input (type) box opacity in percent: 10..100 (default 35% = transparent glass)
    val inputBarAlphaPct = mutableStateOf(35)
    // v184: rounded header pill toggle (default ON)
    val headerPillEnabled = mutableStateOf(true)
    // custom bubble colors as ARGB Int; 0 = use the style's default color
    val sentColor = mutableStateOf(0)   // right side (my messages)
    val recvColor = mutableStateOf(0)   // left side (their messages)
    // show the "Forwarded" tag on forwarded messages (UI-only, default on)
    val showForwardTag = mutableStateOf(true)
    // Single tick mode mirror (gateway settings.oneTickMode owns the receipt
    // suppression; this local copy caps MY outgoing ticks at one instantly,
    // even before the gateway round-trip / while offline)
    val oneTickMode = mutableStateOf(false)
    // keep the gateway alive in background via a foreground service (shows a silent notification)
    val runBackground = mutableStateOf(true)
    private var prefs: android.content.SharedPreferences? = null
    private var headerPrefs: android.content.SharedPreferences? = null
    private var naviPrefs: android.content.SharedPreferences? = null

    val bubbleStyles: List<Pair<String, String>> = listOf(
        "ios" to "iOS",
        "iosround" to "iOS Round",
        "iostail" to "iOS Tail",
        "whatsapp" to "Normal WhatsApp",
        "material" to "Material",
        "rounded" to "Rounded",
        "compact" to "Compact",
        "gb" to "GB style",
        "telegram" to "Telegram",
        "signal" to "Signal",
        "discord" to "Discord",
        "imessage" to "Messages Pill",
        "amoled" to "AMOLED Noir",
        "aurora" to "Aurora",
        "sunset" to "Sunset",
        "ocean" to "Ocean",
        "sakura" to "Sakura",
        "cyber" to "Cyber Cyan",
        "nord" to "Nord Frost",
        "dracula" to "Dracula",
        "espresso" to "Espresso",
        "matcha" to "Matcha",
        "mint" to "Fresh Mint",
        "coral" to "Coral",
        "lavender" to "Lavender",
        "slate" to "Slate Pro",
        "gold" to "Royal Gold",
        "graphite" to "Graphite",
        "velvet" to "Velvet",
        "arctic" to "Arctic",
        "ember" to "Ember",
        "berry" to "Berry",
        "obsidian" to "Obsidian",
        "moss" to "Moss",
        "plum" to "Plum",
        "copper" to "Copper",
        "glacier" to "Glacier",
        "dusk" to "Dusk",
        "iris" to "Iris",
        "sage" to "Sage",
        "crimson" to "Crimson",
        "indigo" to "Indigo",
        "mocha" to "Mocha",
        "pearl" to "Pearl",
        "jade" to "Jade",
        "amber" to "Amber",
        "steel" to "Steel",
        "rose" to "Rose",
        "cobalt" to "Cobalt",
        "lime" to "Lime Pulse",
        "peach" to "Peach",
        "onyx" to "Onyx",
        "teal" to "Deep Teal",
        "sand" to "Warm Sand",
        "orchid" to "Orchid",
        "storm" to "Storm",
        "cloud" to "Cloud Leaf",
        "ruby" to "Ruby",
        "denim" to "Denim",
        "forest" to "Forest",
        "wine" to "Wine",
        "champagne" to "Champagne",
    )
    val blurSteps: List<Int> = listOf(0, 5, 10, 15, 20, 30, 40)
    val homeChromeBlurSteps: List<Int> = listOf(0, 32, 36, 46)
    // Genuine Style Blur strengths: the number is the effective radius.
    val styleBlurSteps: List<Int> =
        listOf(0, 5, 10, 15, 20, 25, 30, 32, 36, 40, 46, 50)

    // Rich curated palette for Sent / Received pickers (0 = style default)
    val bubblePalette: List<Int> = listOf(
        0,                       // Default (follow style)
        0xFF0A84FF.toInt(),      // iOS blue
        0xFF2563EB.toInt(),      // Royal blue
        0xFF128C7E.toInt(),      // WA teal
        0xFF005C4B.toInt(),      // WA dark green
        0xFF10B981.toInt(),      // Emerald
        0xFF22C55E.toInt(),      // Mint green
        0xFF43A047.toInt(),      // Leaf green
        0xFF84CC16.toInt(),      // Lime
        0xFF00ACC1.toInt(),      // Cyan
        0xFF06B6D4.toInt(),      // Aqua
        0xFF38BDF8.toInt(),      // Sky
        0xFF6366F1.toInt(),      // Indigo
        0xFF7C4DFF.toInt(),      // Purple
        0xFFA855F7.toInt(),      // Violet
        0xFFD946EF.toInt(),      // Orchid
        0xFFE91E63.toInt(),      // Pink
        0xFFF43F5E.toInt(),      // Rose
        0xFFEF5350.toInt(),      // Red
        0xFFDC2626.toInt(),      // Crimson
        0xFFF97316.toInt(),      // Tangerine
        0xFFFF9800.toInt(),      // Orange
        0xFFF59E0B.toInt(),      // Amber
        0xFFD4AF37.toInt(),      // Gold
        0xFF795548.toInt(),      // Mocha
        0xFF546E7A.toInt(),      // Slate
        0xFF2C2C2E.toInt(),      // Dark grey
        0xFF000000.toInt(),      // AMOLED black
        0xFFE9E9EB.toInt(),      // Light grey
        0xFFFFFFFF.toInt(),      // Pure white
    )

    fun init(ctx: Context) {
        if (prefs != null) return
        prefs = ctx.getSharedPreferences("chatstyle", Context.MODE_PRIVATE)
        headerPrefs = ctx.getSharedPreferences("ayxheader", Context.MODE_PRIVATE)
        naviPrefs = ctx.getSharedPreferences("ayxnavi", Context.MODE_PRIVATE)
        bubbleStyle.value = prefs!!.getString("bubble", "ios") ?: "ios"
        // Style Blur migration (one-time, safe): prefer the new
        // independent keys whenever present. Otherwise derive each
        // strength from the most relevant previous EFFECTIVE value —
        // the old formula floored any enabled value at 32dp
        // (maxOf(value + 6, 32)), so migrating the raw stored number
        // would silently weaken the established frost. Explicit Off
        // (stored 0) is preserved.
        fun legacyEffective(stored: Int): Int =
            if (stored <= 0) 0 else normalizeStyleBlurDp(maxOf(stored + 6, 32))
        val legacyChatStored = when {
            prefs!!.contains("blurDp") -> prefs!!.getInt("blurDp", 10)
            else -> {
                val candidates = mutableListOf<Int>()
                val oldHeaderBlur = prefs!!.getInt("headerBlur", 10)
                if (oldHeaderBlur > 0) candidates += oldHeaderBlur
                val oldScrollBlur = prefs!!.getInt("scrollBlurDp", oldHeaderBlur)
                if (headerPrefs!!.getBoolean("scrollBlur", true) && oldScrollBlur > 0) {
                    candidates += oldScrollBlur
                }
                candidates.maxOrNull() ?: 0
            }
        }
        val legacyHomeChrome = if (prefs!!.contains("homeChromeBlurDp")) {
            prefs!!.getInt("homeChromeBlurDp", 32)
        } else null
        val legacyNavStored = if (naviPrefs!!.getBoolean("blurEnabled", true)) {
            naviPrefs!!.getInt("blurDp", 16)
        } else 0
        roundedBoxBlurDp.value = if (prefs!!.contains("roundedBoxBlurDp")) {
            normalizeStyleBlurDp(prefs!!.getInt("roundedBoxBlurDp", 32))
        } else {
            legacyEffective(legacyChatStored)
        }
        headerBackgroundBlurDp.value = if (prefs!!.contains("headerBackgroundBlurDp")) {
            normalizeStyleBlurDp(prefs!!.getInt("headerBackgroundBlurDp", 32))
        } else if (legacyHomeChrome != null) {
            normalizeStyleBlurDp(legacyHomeChrome)
        } else {
            legacyEffective(legacyChatStored)
        }
        navigationBlurDp.value = 0 // navigation blur removed, purani value ignore
        syncLegacyBlurMirrors()
        persistStyleBlur()
        inputBarAlphaPct.value = prefs!!.getInt("inputBarAlphaPct", 35).coerceIn(10, 100)
        headerPillEnabled.value = prefs!!.getBoolean("headerPill", true)
        sentColor.value = prefs!!.getInt("sentColor", 0)
        recvColor.value = prefs!!.getInt("recvColor", 0)
        showForwardTag.value = prefs!!.getBoolean("showForwardTag", true)
        oneTickMode.value = prefs!!.getBoolean("oneTickMode", false)
        runBackground.value = prefs!!.getBoolean("runBackground", true)
    }

    fun setBubble(s: String) { bubbleStyle.value = s; prefs?.edit()?.putString("bubble", s)?.apply() }

    fun normalizeStyleBlurDp(dp: Int): Int {
        if (dp <= 0) return 0
        return styleBlurSteps.filter { it > 0 }
            .minByOrNull { kotlin.math.abs(it - dp) } ?: 32
    }

    private fun normalizeHomeChromeBlurDp(dp: Int): Int = normalizeStyleBlurDp(dp)

    private fun normalizeBlurDp(dp: Int): Int = normalizeStyleBlurDp(dp)

    /** Keep legacy mirrors in step without letting them drive anything. */
    private fun syncLegacyBlurMirrors() {
        blurDp.value = roundedBoxBlurDp.value
        blurEnabled.value = roundedBoxBlurDp.value > 0
        navBlurDp.value = navigationBlurDp.value
        navBlurEnabled.value = navigationBlurDp.value > 0
        homeChromeBlurDp.value = headerBackgroundBlurDp.value
        headerBackgroundEnabled.value = headerBackgroundBlurDp.value > 0
    }

    private fun persistStyleBlur() {
        // New independent keys are the source of truth; legacy keys are
        // mirrored so any older reader still sees a sane value. Unrelated
        // bubble/theme/animation/navigation preferences are untouched.
        prefs?.edit()
            ?.putInt("navigationBlurDp", navigationBlurDp.value)
            ?.putInt("roundedBoxBlurDp", roundedBoxBlurDp.value)
            ?.putInt("headerBackgroundBlurDp", headerBackgroundBlurDp.value)
            ?.putInt("blurDp", roundedBoxBlurDp.value)
            ?.putInt("headerBlur", roundedBoxBlurDp.value)
            ?.putInt("scrollBlurDp", roundedBoxBlurDp.value)
            ?.putInt("homeChromeBlurDp", headerBackgroundBlurDp.value)
            ?.apply()
        headerPrefs?.edit()
            ?.putBoolean("scrollBlur", headerBackgroundBlurDp.value > 0)
            ?.apply()
        naviPrefs?.edit()
            ?.putBoolean("blurEnabled", navigationBlurDp.value > 0)
            ?.putInt("blurDp", navigationBlurDp.value)
            ?.apply()
    }

    /** Navigation Bar Blur: capsule + bottom edge only. */
    fun setNavigationBlurDp(dp: Int) {
        navigationBlurDp.value = 0 // removed
        syncLegacyBlurMirrors()
        persistStyleBlur()
    }

    /** Rounded Box Blur: Home/chat/Settings glass pills only. */
    fun setRoundedBoxBlurDp(dp: Int) {
        roundedBoxBlurDp.value = normalizeStyleBlurDp(dp)
        syncLegacyBlurMirrors()
        persistStyleBlur()
    }

    /** Header Background Blur: full-width top background only. */
    fun setHeaderBackgroundBlurDp(dp: Int) {
        headerBackgroundBlurDp.value = normalizeStyleBlurDp(dp)
        syncLegacyBlurMirrors()
        persistStyleBlur()
    }

    /** Reset all three Style Blur strengths to the 32dp frost default. */
    fun resetStyleBlur() {
        navigationBlurDp.value = 0
        roundedBoxBlurDp.value = 32
        headerBackgroundBlurDp.value = 32
        syncLegacyBlurMirrors()
        persistStyleBlur()
    }

    // Legacy entry points delegate to the matching independent setting.
    fun setHomeChromeBlurDp(dp: Int) = setHeaderBackgroundBlurDp(dp)
    fun setBlurDp(dp: Int) = setRoundedBoxBlurDp(dp)
    fun setBlurEnabled(on: Boolean) {
        if (on) {
            if (roundedBoxBlurDp.value <= 0) setRoundedBoxBlurDp(32)
        } else {
            setRoundedBoxBlurDp(0)
        }
    }
    fun setNavBlurDp(dp: Int) = setNavigationBlurDp(dp)
    fun setNavBlurEnabled(on: Boolean) {
        if (on) {
            if (navigationBlurDp.value <= 0) setNavigationBlurDp(32)
        } else {
            setNavigationBlurDp(0)
        }
    }
    fun setHeaderBlur(dp: Int) = setRoundedBoxBlurDp(dp)
    fun setScrollBlurDp(dp: Int) = setHeaderBackgroundBlurDp(dp)

    fun setInputBarAlphaPct(pct: Int) { val v = pct.coerceIn(10, 100); inputBarAlphaPct.value = v; prefs?.edit()?.putInt("inputBarAlphaPct", v)?.apply() }
    fun inputBarAlphaFloat(): Float = (inputBarAlphaPct.value / 100f).coerceIn(0.10f, 1.0f)
    fun setHeaderPillEnabled(on: Boolean) { headerPillEnabled.value = on; prefs?.edit()?.putBoolean("headerPill", on)?.apply() }
    fun setSentColor(c: Int) { sentColor.value = c; prefs?.edit()?.putInt("sentColor", c)?.apply() }
    fun setRecvColor(c: Int) { recvColor.value = c; prefs?.edit()?.putInt("recvColor", c)?.apply() }
    fun setShowForwardTag(b: Boolean) { showForwardTag.value = b; prefs?.edit()?.putBoolean("showForwardTag", b)?.apply() }
    fun setOneTickMode(b: Boolean) { oneTickMode.value = b; prefs?.edit()?.putBoolean("oneTickMode", b)?.apply() }
    fun setRunBackground(b: Boolean) { runBackground.value = b; prefs?.edit()?.putBoolean("runBackground", b)?.apply() }

    fun bubbleLabel(key: String): String = bubbleStyles.firstOrNull { it.first == key }?.second ?: "iOS"

    /**
     * Header container opacity from the rounded-box blur setting:
     * Off = solid (1f); enabled glass stays readable at every strength
     * (blur softness itself comes from the RenderEffect radius, never
     * from making the tint see-through enough to read sharp text).
     */
    fun headerAlpha(): Float = when {
        roundedBoxBlurDp.value <= 0 -> 1f
        roundedBoxBlurDp.value <= 10 -> 0.62f
        roundedBoxBlurDp.value <= 20 -> 0.52f
        else -> 0.42f
    }

    /** Readable text color (black/white) for a given bubble fill. */
    fun textOn(argb: Int): Color {
        val c = Color(argb)
        val lum = 0.299f * c.red + 0.587f * c.green + 0.114f * c.blue
        return if (lum > 0.6f) Color.Black else Color.White
    }
}
