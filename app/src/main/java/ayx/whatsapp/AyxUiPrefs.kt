package ayx.whatsapp

import android.app.ActivityManager
import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.Color

data class AyxFramePalette(
    val id: String,
    val name: String,
    val frame: Color,     // Status bar, solid header frame, pure-black backdrop
    val sheet: Color,     // Content sheet surface (Home / Settings / New Contact)
    val card: Color,      // Elevated row / pinned bar surface
    val chip: Color,      // Pill / indicator / subtle track surface
)

val AYX_FRAME_PALETTES: List<AyxFramePalette> = listOf(
    AyxFramePalette("default", "Default", Color(0xFF000000), Color(0xFF0A0B0E), Color(0xFF14161B), Color(0xFF1E222A)),
    AyxFramePalette("pure_black", "Pure Black", Color(0xFF000000), Color(0xFF000000), Color(0xFF12141A), Color(0xFF1C1F28)),
    AyxFramePalette("night_blue", "Night Blue", Color(0xFF0B1220), Color(0xFF0E1729), Color(0xFF162235), Color(0xFF1E2E47)),
    AyxFramePalette("ocean", "Ocean", Color(0xFF051216), Color(0xFF081A20), Color(0xFF0E2429), Color(0xFF16363E)),
    AyxFramePalette("violet", "Violet", Color(0xFF0E0A17), Color(0xFF130E20), Color(0xFF1B162C), Color(0xFF26203D)),
    AyxFramePalette("emerald", "Emerald", Color(0xFF06120D), Color(0xFF091A13), Color(0xFF10241B), Color(0xFF183528)),
)

/**
 * Appearance -> UI customization store (Image 1/2 rounded-sheet frame + AyX M3E style).
 * Automatically locks older/low-RAM devices (< Android 10 or < 4 GB RAM) to Default UI
 * for guaranteed smooth performance; mid/high devices get full freedom.
 */
object AyxUiPrefs {
    private const val PREF = "ayx_ui_prefs_v1"

    /** True when the device is old / low-RAM and locked to Default UI. */
    val deviceLockedToDefault = mutableStateOf(false)
    val deviceLockReason = mutableStateOf("")

    val roundUiEnabled = mutableStateOf(false)
    val cornerDp = mutableIntStateOf(26)             // 0..50dp top curve of content sheet (full round)
    val bubbleCornerDp = mutableIntStateOf(18)       // 8..28dp bubble corner radius
    val headerStyle = mutableStateOf("default")      // "default" | "glass" | "round"
    val navStyle = mutableStateOf("default")         // "default" | "glass" | "round"
    val ayxTheme = mutableStateOf("pure_black")    // AYX_PALETTES id
    val ayxNavScroll = mutableStateOf("shrink")    // "shrink" | "collapse" | "hide"
    val ayxQuickSwitches = mutableStateOf(true)
    val showNavBar = mutableStateOf(true)
    val roundBarAction = mutableStateOf(false)
    val applyHome = mutableStateOf(true)
    val applyChat = mutableStateOf(true)
    val applySettings = mutableStateOf(true)
    val applyNewChat = mutableStateOf(true)
    val showHeaderSubtitle = mutableStateOf(true)
    val showHeaderSearch = mutableStateOf(true)
    val settingsHomeLayout = mutableStateOf("cards") // "list" | "cards" (default Cards style)
    val loadingShapesEnabled = mutableStateOf(true)
    val loadingShapes = mutableIntStateOf(0)         // 0..7 AyX Loading shapes (Image 5)

    private var prefs: SharedPreferences? = null

    fun detectLowEnd(ctx: Context): Pair<Boolean, String> {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            return true to "Android ${Build.VERSION.RELEASE} detected — locked to Default UI for smooth speed."
        }
        val am = runCatching { ctx.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager }.getOrNull()
        if (am != null) {
            if (am.isLowRamDevice) {
                return true to "Low-RAM device detected — locked to Default UI for smooth speed."
            }
            val mi = ActivityManager.MemoryInfo()
            runCatching { am.getMemoryInfo(mi) }
            val fourGb = 3_600L * 1024L * 1024L // tolerate kernel-reserved RAM on 4 GB phones
            if (mi.totalMem in 1L until fourGb) {
                val gb = "%.1f".format(mi.totalMem / (1024.0 * 1024.0 * 1024.0))
                return true to "${gb} GB RAM detected — locked to Default UI for smooth speed."
            }
        }
        return false to ""
    }

    fun init(ctx: Context) {
        if (prefs != null) return
        val p = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE)
        prefs = p
        val (locked, reason) = detectLowEnd(ctx)
        deviceLockedToDefault.value = locked
        deviceLockReason.value = reason
        roundUiEnabled.value = if (locked) false else p.getBoolean("roundUiEnabled", false)
        cornerDp.intValue = p.getInt("cornerDp", 26).coerceIn(0, 50)
        bubbleCornerDp.intValue = p.getInt("bubbleCornerDp", 18).coerceIn(8, 28)
        headerStyle.value = if (locked) "default" else (p.getString("headerStyle", "default") ?: "default")
        navStyle.value = if (locked) "default" else (p.getString("navStyle", "default") ?: "default")
        ayxTheme.value = p.getString("ayxFrameTheme", "pure_black") ?: "pure_black"
        ayxNavScroll.value = p.getString("ayxNavScroll", "shrink") ?: "shrink"
        ayxQuickSwitches.value = p.getBoolean("ayxQuickSwitches", true)
        showNavBar.value = p.getBoolean("showNavBar", true)
        roundBarAction.value = false
        applyHome.value = p.getBoolean("applyHome", true)
        applyChat.value = p.getBoolean("applyChat", true)
        applySettings.value = p.getBoolean("applySettings", true)
        applyNewChat.value = p.getBoolean("applyNewChat", true)
        showHeaderSubtitle.value = p.getBoolean("showHeaderSubtitle", true)
        showHeaderSearch.value = p.getBoolean("showHeaderSearch", true)
        settingsHomeLayout.value = p.getString("settingsHomeLayout", "cards") ?: "cards"
        loadingShapesEnabled.value = p.getBoolean("loadingShapesEnabled", true)
        loadingShapes.intValue = p.getInt("loadingShapes", 0).coerceIn(0, 7)
    }

    private fun save() {
        prefs?.edit()
            ?.putBoolean("roundUiEnabled", roundUiEnabled.value)
            ?.putInt("cornerDp", cornerDp.intValue)
            ?.putInt("bubbleCornerDp", bubbleCornerDp.intValue)
            ?.putString("headerStyle", headerStyle.value)
            ?.putString("navStyle", navStyle.value)
            ?.putString("ayxFrameTheme", ayxTheme.value)
            ?.putString("ayxNavScroll", ayxNavScroll.value)
            ?.putBoolean("ayxQuickSwitches", ayxQuickSwitches.value)
            ?.putBoolean("showNavBar", showNavBar.value)
            ?.putBoolean("roundBarActionV2", roundBarAction.value)
            ?.putBoolean("applyHome", applyHome.value)
            ?.putBoolean("applyChat", applyChat.value)
            ?.putBoolean("applySettings", applySettings.value)
            ?.putBoolean("applyNewChat", applyNewChat.value)
            ?.putBoolean("showHeaderSubtitle", showHeaderSubtitle.value)
            ?.putBoolean("showHeaderSearch", showHeaderSearch.value)
            ?.putString("settingsHomeLayout", settingsHomeLayout.value)
            ?.putBoolean("loadingShapesEnabled", loadingShapesEnabled.value)
            ?.putInt("loadingShapes", loadingShapes.intValue)
            ?.apply()
    }

    fun setRoundUiEnabled(v: Boolean) {
        if (deviceLockedToDefault.value) return
        roundUiEnabled.value = v; save()
    }
    fun setCornerDp(v: Int) { cornerDp.intValue = v.coerceIn(0, 50); save() }
    fun setBubbleCornerDp(v: Int) { bubbleCornerDp.intValue = v.coerceIn(8, 28); save() }
    fun setHeaderStyle(v: String) {
        if (deviceLockedToDefault.value && v != "default") return
        headerStyle.value = v; save()
    }
    fun setNavStyle(v: String) {
        if (deviceLockedToDefault.value && v != "default") return
        navStyle.value = v; save()
    }
    fun setAyxTheme(v: String) { ayxTheme.value = v; save() }
    fun setAyxNavScroll(v: String) { ayxNavScroll.value = v; save() }
    fun setAyxQuickSwitches(v: Boolean) { ayxQuickSwitches.value = v; save() }
    fun setShowNavBar(v: Boolean) { showNavBar.value = v; save() }
    fun setRoundBarAction(v: Boolean) { roundBarAction.value = v; save() }
    fun setApplyHome(v: Boolean) { applyHome.value = v; save() }
    fun setApplyChat(v: Boolean) { applyChat.value = v; save() }
    fun setApplySettings(v: Boolean) { applySettings.value = v; save() }
    fun setApplyNewChat(v: Boolean) { applyNewChat.value = v; save() }
    fun setShowHeaderSubtitle(v: Boolean) { showHeaderSubtitle.value = v; save() }
    fun setShowHeaderSearch(v: Boolean) { showHeaderSearch.value = v; save() }
    fun setSettingsHomeLayout(v: String) { settingsHomeLayout.value = if (v == "cards") "cards" else "list"; save() }
    fun setLoadingShapesEnabled(v: Boolean) { loadingShapesEnabled.value = v; save() }
    fun setLoadingShapes(v: Int) { loadingShapes.intValue = v.coerceIn(0, 7); save() }

    fun activePalette(): AyxFramePalette =
        AYX_FRAME_PALETTES.firstOrNull { it.id == ayxTheme.value } ?: AYX_FRAME_PALETTES[1]

    /** Solid edge-to-edge frame behind status bar, header, and pinned bar. */
    fun frameBg(dark: Boolean): Color {
        val customHdr = AyxCustomThemeStore.headerColorOrNull()
        if (customHdr != null) return customHdr
        return if (dark) activePalette().frame else Color(0xFFF3F4F8)
    }

    /** Elevated card/pinned-bar fill matching custom theme or M3E surface hierarchy. */
    fun cardBg(dark: Boolean): Color {
        val customSet = AyxCustomThemeStore.settingsUiColorOrNull()
        if (customSet != null) return customSet
        return if (dark) activePalette().card else Color(0xFFFFFFFF)
    }

    /** Chip / active pill / track surface matching AyX M3E surface hierarchy. */
    fun chipBg(dark: Boolean): Color = if (dark) activePalette().chip else Color(0xFFE6EAF2)

    /** True when the Image 1/2 solid-header + rounded-top-sheet UI applies to [screenKind]. */
    fun roundActiveFor(screenKind: String): Boolean {
        if (deviceLockedToDefault.value) return false
        val enabledHere = when (screenKind) {
            "home" -> applyHome.value
            "chat" -> applyChat.value
            "settings" -> applySettings.value
            "newchat" -> applyNewChat.value
            else -> false
        }
        if (!enabledHere) return false
        return roundUiEnabled.value || headerStyle.value == "round"
    }

    /** Effective header style for a screen: "round" | "glass" | "default". */
    fun effectiveHeaderStyle(screenKind: String): String {
        if (deviceLockedToDefault.value) return "default"
        if (roundActiveFor(screenKind)) return "round"
        return when (headerStyle.value) {
            "glass" -> if (AyxNaviSettings.glassSupported()) "glass" else "default"
            "default" -> if (AyxNaviSettings.liquidGlass.value) "glass" else "default"
            else -> "default"
        }
    }

    /** True when the bottom navigation bar renders in AyX Round style (unless explicit Glass nav is selected). */
    fun useRoundNavBar(): Boolean {
        if (deviceLockedToDefault.value) return false
        if (navStyle.value == "glass") return false
        return (roundUiEnabled.value && applyHome.value) || navStyle.value == "round"
    }

    /** True when the bottom navigation bar should render glass (supported in Default, Glass, and Round modes). */
    fun useGlassNavBar(): Boolean {
        if (deviceLockedToDefault.value) return false
        if (!AyxNaviSettings.glassSupported()) return false
        return when (navStyle.value) {
            "glass" -> true
            "round" -> AyxNaviSettings.liquidGlass.value
            "default" -> AyxNaviSettings.liquidGlass.value
            else -> false
        }
    }

    /** Always keep camera / new-contact FAB floating outside the nav bar with its default scroll animation. */
    fun embedActionInNavBar(): Boolean = false
}

/**
 * General -> Event Toasts store (Typing, Status upload, Online, Deleted message),
 * each with independent Everyone vs Selected-contacts filtering.
 * Backend ad-watch unlock gates audience edits via AudienceAdGateHost.
 */
object AyxEventToastPrefs {
    private const val PREF = "ayx_event_toasts_v1"

    val typingEnabled = mutableStateOf(false)
    val typingAll = mutableStateOf(true)
    val typingJids = mutableStateOf<List<String>>(emptyList())

    val statusEnabled = mutableStateOf(false)
    val statusAll = mutableStateOf(true)
    val statusJids = mutableStateOf<List<String>>(emptyList())

    val onlineEnabled = mutableStateOf(false)
    val onlineAll = mutableStateOf(true)
    val onlineJids = mutableStateOf<List<String>>(emptyList())

    val deleteEnabled = mutableStateOf(false)
    val deleteAll = mutableStateOf(true)
    val deleteJids = mutableStateOf<List<String>>(emptyList())

    private var prefs: SharedPreferences? = null

    fun init(ctx: Context) {
        if (prefs != null) return
        val p = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE)
        prefs = p
        typingEnabled.value = p.getBoolean("typingEnabled", false)
        typingAll.value = p.getBoolean("typingAll", true)
        typingJids.value = p.getStringSet("typingJids", emptySet()).orEmpty().toList()

        statusEnabled.value = p.getBoolean("statusEnabled", false)
        statusAll.value = p.getBoolean("statusAll", true)
        statusJids.value = p.getStringSet("statusJids", emptySet()).orEmpty().toList()

        onlineEnabled.value = p.getBoolean("onlineEnabled", false)
        onlineAll.value = p.getBoolean("onlineAll", true)
        onlineJids.value = p.getStringSet("onlineJids", emptySet()).orEmpty().toList()

        deleteEnabled.value = p.getBoolean("deleteEnabled", false)
        deleteAll.value = p.getBoolean("deleteAll", true)
        deleteJids.value = p.getStringSet("deleteJids", emptySet()).orEmpty().toList()
    }

    private fun save() {
        prefs?.edit()
            ?.putBoolean("typingEnabled", typingEnabled.value)
            ?.putBoolean("typingAll", typingAll.value)
            ?.putStringSet("typingJids", typingJids.value.toSet())
            ?.putBoolean("statusEnabled", statusEnabled.value)
            ?.putBoolean("statusAll", statusAll.value)
            ?.putStringSet("statusJids", statusJids.value.toSet())
            ?.putBoolean("onlineEnabled", onlineEnabled.value)
            ?.putBoolean("onlineAll", onlineAll.value)
            ?.putStringSet("onlineJids", onlineJids.value.toSet())
            ?.putBoolean("deleteEnabled", deleteEnabled.value)
            ?.putBoolean("deleteAll", deleteAll.value)
            ?.putStringSet("deleteJids", deleteJids.value.toSet())
            ?.apply()
    }

    fun setTyping(enabled: Boolean, all: Boolean = typingAll.value, jids: List<String> = typingJids.value) {
        typingEnabled.value = enabled; typingAll.value = all; typingJids.value = jids; save()
    }
    fun setStatus(enabled: Boolean, all: Boolean = statusAll.value, jids: List<String> = statusJids.value) {
        statusEnabled.value = enabled; statusAll.value = all; statusJids.value = jids; save()
    }
    fun setOnline(enabled: Boolean, all: Boolean = onlineAll.value, jids: List<String> = onlineJids.value) {
        onlineEnabled.value = enabled; onlineAll.value = all; onlineJids.value = jids; save()
    }
    fun setDelete(enabled: Boolean, all: Boolean = deleteAll.value, jids: List<String> = deleteJids.value) {
        deleteEnabled.value = enabled; deleteAll.value = all; deleteJids.value = jids; save()
    }

    private fun normDigits(j: String): String =
        j.substringBefore("@").substringBefore(":").filter { it.isDigit() }

    fun matches(all: Boolean, jids: List<String>, targetJid: String): Boolean {
        if (all || jids.isEmpty()) return true
        val td = normDigits(targetJid)
        return jids.any { it == targetJid || (td.isNotEmpty() && normDigits(it) == td) }
    }
}
