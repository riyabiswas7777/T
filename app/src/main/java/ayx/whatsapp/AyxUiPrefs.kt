package ayx.whatsapp

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf

/**
 * Appearance -> UI customization store.
 * Controls Round UI style independently across Home, Chat, Settings, and New Contact,
 * corner roundness slider, independent header & nav bar styles (default/glass/round),
 * nav bar visibility, and embedded round-bar action button.
 */
object AyxUiPrefs {
    private const val PREF = "ayx_ui_prefs_v1"

    val roundUiEnabled = mutableStateOf(false)
    val cornerDp = mutableIntStateOf(24)          // 0..36dp
    val headerStyle = mutableStateOf("default")   // "default" | "glass" | "round"
    val navStyle = mutableStateOf("default")      // "default" | "glass" | "round"
    val showNavBar = mutableStateOf(true)
    val roundBarAction = mutableStateOf(true)
    val applyHome = mutableStateOf(true)
    val applyChat = mutableStateOf(true)
    val applySettings = mutableStateOf(true)
    val applyNewChat = mutableStateOf(true)
    val showHeaderSubtitle = mutableStateOf(true)
    val showHeaderSearch = mutableStateOf(true)

    private var prefs: SharedPreferences? = null

    fun init(ctx: Context) {
        if (prefs != null) return
        val p = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE)
        prefs = p
        roundUiEnabled.value = p.getBoolean("roundUiEnabled", false)
        cornerDp.intValue = p.getInt("cornerDp", 24).coerceIn(0, 36)
        headerStyle.value = p.getString("headerStyle", "default") ?: "default"
        navStyle.value = p.getString("navStyle", "default") ?: "default"
        showNavBar.value = p.getBoolean("showNavBar", true)
        roundBarAction.value = p.getBoolean("roundBarAction", true)
        applyHome.value = p.getBoolean("applyHome", true)
        applyChat.value = p.getBoolean("applyChat", true)
        applySettings.value = p.getBoolean("applySettings", true)
        applyNewChat.value = p.getBoolean("applyNewChat", true)
        showHeaderSubtitle.value = p.getBoolean("showHeaderSubtitle", true)
        showHeaderSearch.value = p.getBoolean("showHeaderSearch", true)
    }

    private fun save() {
        prefs?.edit()
            ?.putBoolean("roundUiEnabled", roundUiEnabled.value)
            ?.putInt("cornerDp", cornerDp.intValue)
            ?.putString("headerStyle", headerStyle.value)
            ?.putString("navStyle", navStyle.value)
            ?.putBoolean("showNavBar", showNavBar.value)
            ?.putBoolean("roundBarAction", roundBarAction.value)
            ?.putBoolean("applyHome", applyHome.value)
            ?.putBoolean("applyChat", applyChat.value)
            ?.putBoolean("applySettings", applySettings.value)
            ?.putBoolean("applyNewChat", applyNewChat.value)
            ?.putBoolean("showHeaderSubtitle", showHeaderSubtitle.value)
            ?.putBoolean("showHeaderSearch", showHeaderSearch.value)
            ?.apply()
    }

    fun setRoundUiEnabled(v: Boolean) { roundUiEnabled.value = v; save() }
    fun setCornerDp(v: Int) { cornerDp.intValue = v.coerceIn(0, 36); save() }
    fun setHeaderStyle(v: String) { headerStyle.value = v; save() }
    fun setNavStyle(v: String) { navStyle.value = v; save() }
    fun setShowNavBar(v: Boolean) { showNavBar.value = v; save() }
    fun setRoundBarAction(v: Boolean) { roundBarAction.value = v; save() }
    fun setApplyHome(v: Boolean) { applyHome.value = v; save() }
    fun setApplyChat(v: Boolean) { applyChat.value = v; save() }
    fun setApplySettings(v: Boolean) { applySettings.value = v; save() }
    fun setApplyNewChat(v: Boolean) { applyNewChat.value = v; save() }
    fun setShowHeaderSubtitle(v: Boolean) { showHeaderSubtitle.value = v; save() }
    fun setShowHeaderSearch(v: Boolean) { showHeaderSearch.value = v; save() }

    /** True when the Round UI bar applies on the given screen ("home"|"chat"|"settings"|"newchat"). */
    fun roundActiveFor(screenKind: String): Boolean {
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
        if (roundActiveFor(screenKind)) return "round"
        return when (headerStyle.value) {
            "glass" -> if (AyxNaviSettings.glassSupported()) "glass" else "default"
            "default" -> if (AyxNaviSettings.liquidGlass.value) "glass" else "default"
            else -> "default"
        }
    }

    /** True when the bottom navigation bar renders in Round style (disabling glass nav). */
    fun useRoundNavBar(): Boolean =
        (roundUiEnabled.value && applyHome.value) || navStyle.value == "round"

    /** True when the bottom navigation bar should render glass (never when Round is active). */
    fun useGlassNavBar(): Boolean {
        if (useRoundNavBar()) return false
        if (!AyxNaviSettings.glassSupported()) return false
        return when (navStyle.value) {
            "glass" -> true
            "default" -> AyxNaviSettings.liquidGlass.value
            else -> false
        }
    }

    /** True when the action button should live inside the Round nav bar. */
    fun embedActionInNavBar(): Boolean =
        showNavBar.value && useRoundNavBar() && roundBarAction.value
}

/**
 * General -> Event Toasts store (Typing, Status upload, Online, Deleted message),
 * each with independent Everyone vs Selected-contacts filtering.
 * Persistence is local; backend ad-watch unlock gates audience edits via AudienceAdGateHost.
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
