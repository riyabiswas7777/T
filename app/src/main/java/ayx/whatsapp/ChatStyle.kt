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
    // ONE blur setting for every glass surface (user order 2026-12-13):
    // Home header, Status header, chat user-name header and the navigation
    // bar all read this same value. 0 = off; any positive value is floored
    // to the hard frost radius in AyxHeader.kt. The old header/scroll names
    // are aliases of the same state object, never separate settings.
    val blurDp = mutableStateOf(10)
    val blurEnabled = mutableStateOf(true)
    val headerBlurDp = blurDp
    val scrollBlurDp = blurDp
    // chat input (type) box opacity in percent: 10..100 (default 35% = transparent glass)
    val inputBarAlphaPct = mutableStateOf(35)
    // v184: rounded header pill toggle (default ON)
    val headerPillEnabled = mutableStateOf(true)
    // custom bubble colors as ARGB Int; 0 = use the style's default color
    val sentColor = mutableStateOf(0)   // right side (my messages)
    val recvColor = mutableStateOf(0)   // left side (their messages)
    // show the "Forwarded" tag on forwarded messages (UI-only, default on)
    val showForwardTag = mutableStateOf(true)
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
    )
    val blurSteps: List<Int> = listOf(0, 5, 10, 15, 20, 30, 40)

    // swatch palette for the sent/received color pickers (0 = default/auto)
    val bubblePalette: List<Int> = listOf(
        0,                       // Default (follow style)
        0xFF0A84FF.toInt(),      // iOS blue
        0xFF128C7E.toInt(),      // WA teal
        0xFF005C4B.toInt(),      // WA dark green
        0xFF7C4DFF.toInt(),      // purple
        0xFFE91E63.toInt(),      // pink
        0xFFEF5350.toInt(),      // red
        0xFFFF9800.toInt(),      // orange
        0xFF43A047.toInt(),      // green
        0xFF00ACC1.toInt(),      // cyan
        0xFF546E7A.toInt(),      // slate
        0xFF2C2C2E.toInt(),      // dark grey
        0xFF000000.toInt(),      // v190: black
        0xFFE9E9EB.toInt(),      // light grey
        0xFFFFFFFF.toInt(),      // white
    )

    fun init(ctx: Context) {
        if (prefs != null) return
        prefs = ctx.getSharedPreferences("chatstyle", Context.MODE_PRIVATE)
        headerPrefs = ctx.getSharedPreferences("ayxheader", Context.MODE_PRIVATE)
        naviPrefs = ctx.getSharedPreferences("ayxnavi", Context.MODE_PRIVATE)
        bubbleStyle.value = prefs!!.getString("bubble", "ios") ?: "ios"
        // Migrate the three old independent blur values (chat pill, header
        // scroll strip, Navi) into the single setting. The strongest enabled
        // old value wins so the chat-header hard frost the user pointed at
        // is preserved and finally applies to Home/Status/Navi too; a stale
        // separate toggle can no longer leave one surface sharp.
        val migratedBlur = if (prefs!!.contains("blurDp")) {
            prefs!!.getInt("blurDp", 10)
        } else {
            val candidates = mutableListOf<Int>()
            val oldHeaderBlur = prefs!!.getInt("headerBlur", 10)
            if (oldHeaderBlur > 0) candidates += oldHeaderBlur
            val oldScrollBlur = prefs!!.getInt("scrollBlurDp", oldHeaderBlur)
            if (headerPrefs!!.getBoolean("scrollBlur", true) && oldScrollBlur > 0) candidates += oldScrollBlur
            val oldNaviBlur = naviPrefs!!.getInt("blurDp", 16)
            if (naviPrefs!!.getBoolean("blurEnabled", true) && oldNaviBlur > 0) candidates += oldNaviBlur
            candidates.maxOrNull() ?: 0
        }
        blurDp.value = normalizeBlurDp(migratedBlur)
        blurEnabled.value = blurDp.value > 0
        persistBlur()
        inputBarAlphaPct.value = prefs!!.getInt("inputBarAlphaPct", 35).coerceIn(10, 100)
        headerPillEnabled.value = prefs!!.getBoolean("headerPill", true)
        sentColor.value = prefs!!.getInt("sentColor", 0)
        recvColor.value = prefs!!.getInt("recvColor", 0)
        showForwardTag.value = prefs!!.getBoolean("showForwardTag", true)
        runBackground.value = prefs!!.getBoolean("runBackground", true)
    }

    fun setBubble(s: String) { bubbleStyle.value = s; prefs?.edit()?.putString("bubble", s)?.apply() }

    private fun normalizeBlurDp(dp: Int): Int {
        if (dp <= 0) return 0
        return blurSteps.filter { it > 0 }.minByOrNull { kotlin.math.abs(it - dp) } ?: 10
    }

    private fun persistBlur() {
        val v = blurDp.value
        prefs?.edit()
            ?.putInt("blurDp", v)
            ?.putInt("headerBlur", v)
            ?.putInt("scrollBlurDp", v)
            ?.apply()
        headerPrefs?.edit()?.putBoolean("scrollBlur", v > 0)?.apply()
        naviPrefs?.edit()
            ?.putBoolean("blurEnabled", v > 0)
            ?.putInt("blurDp", v)
            ?.apply()
    }

    /** The single blur adjustment: every glass surface follows this value. */
    fun setBlurDp(dp: Int) {
        blurDp.value = normalizeBlurDp(dp)
        blurEnabled.value = blurDp.value > 0
        persistBlur()
    }

    fun setBlurEnabled(on: Boolean) {
        if (on) {
            if (blurDp.value <= 0) setBlurDp(10) else {
                blurEnabled.value = true
                persistBlur()
            }
        } else {
            setBlurDp(0)
        }
    }

    // Legacy entry points kept as delegates to the one setting.
    fun setHeaderBlur(dp: Int) = setBlurDp(dp)
    fun setScrollBlurDp(dp: Int) = setBlurDp(dp)
    fun setInputBarAlphaPct(pct: Int) { val v = pct.coerceIn(10, 100); inputBarAlphaPct.value = v; prefs?.edit()?.putInt("inputBarAlphaPct", v)?.apply() }
    fun inputBarAlphaFloat(): Float = (inputBarAlphaPct.value / 100f).coerceIn(0.10f, 1.0f)
    fun setHeaderPillEnabled(on: Boolean) { headerPillEnabled.value = on; prefs?.edit()?.putBoolean("headerPill", on)?.apply() }
    fun setSentColor(c: Int) { sentColor.value = c; prefs?.edit()?.putInt("sentColor", c)?.apply() }
    fun setRecvColor(c: Int) { recvColor.value = c; prefs?.edit()?.putInt("recvColor", c)?.apply() }
    fun setShowForwardTag(b: Boolean) { showForwardTag.value = b; prefs?.edit()?.putBoolean("showForwardTag", b)?.apply() }
    fun setRunBackground(b: Boolean) { runBackground.value = b; prefs?.edit()?.putBoolean("runBackground", b)?.apply() }

    fun bubbleLabel(key: String): String = bubbleStyles.firstOrNull { it.first == key }?.second ?: "iOS"

    /** Header container opacity from the one blur setting: Off = solid (1f), higher dp = more transparent glass. */
    fun headerAlpha(): Float = when (blurDp.value) {
        0 -> 1f; 5 -> 0.88f; 10 -> 0.72f; 15 -> 0.56f; 20 -> 0.42f; 30 -> 0.28f; 40 -> 0.14f; else -> 0.72f
    }

    /** Readable text color (black/white) for a given bubble fill. */
    fun textOn(argb: Int): Color {
        val c = Color(argb)
        val lum = 0.299f * c.red + 0.587f * c.green + 0.114f * c.blue
        return if (lum > 0.6f) Color.Black else Color.White
    }
}
