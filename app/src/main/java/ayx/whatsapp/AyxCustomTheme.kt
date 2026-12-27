package ayx.whatsapp

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

data class MaterialThemePreset(
    val id: String,
    val name: String,
    val header: Long,
    val navBar: Long,
    val settingsUi: Long,
    val background: Long,
    val accent: Long,
    val text: Long,
)

val AYX_MATERIAL_PRESETS: List<MaterialThemePreset> = listOf(
    MaterialThemePreset("monet_lilac", "Monet Lilac", 0xFF1A1625, 0xFF221C30, 0xFF241E33, 0xFF120E1B, 0xFFD0BCFF, 0xFFE6E0E9),
    MaterialThemePreset("pixel_sky", "Pixel Sky", 0xFF0E1824, 0xFF132030, 0xFF152436, 0xFF0A111A, 0xFF7CC8FF, 0xFFE3F2FD),
    MaterialThemePreset("sage_mint", "Sage Mint", 0xFF101C16, 0xFF16261E, 0xFF182A21, 0xFF0B1410, 0xFF7BE3B5, 0xFFE2F7EE),
    MaterialThemePreset("terracotta", "Terracotta", 0xFF241510, 0xFF301B15, 0xFF341E18, 0xFF190E0B, 0xFFFFB59D, 0xFFFCEAE4),
    MaterialThemePreset("oceanic", "Oceanic", 0xFF0B1921, 0xFF10232E, 0xFF132835, 0xFF071117, 0xFF4FD8EB, 0xFFE0F7FA),
    MaterialThemePreset("berry", "Berry Blush", 0xFF24111A, 0xFF2F1722, 0xFF341A26, 0xFF170B11, 0xFFFFB1C8, 0xFFFCE4EC),
    MaterialThemePreset("amber", "Amber Sand", 0xFF211B0F, 0xFF2C2415, 0xFF302817, 0xFF16120A, 0xFFF8BD48, 0xFFFFF3D6),
    MaterialThemePreset("obsidian", "Obsidian", 0xFF0A0A0D, 0xFF121318, 0xFF16181F, 0xFF000000, 0xFF8AB4F8, 0xFFF1F3F4),
    MaterialThemePreset("paper_light", "Paper Light", 0xFFFFFFFF, 0xFFF3F4F8, 0xFFFFFFFF, 0xFFF6F7FA, 0xFF2563EB, 0xFF111827),
)

/**
 * Full Custom Theme & Material 3 Expressive preset store:
 * Allows overriding Header, Navigation bar, Settings UI cards, Background, Accent,
 * and Text colors independently without affecting app icons or chat logic.
 */
object AyxCustomThemeStore {
    private const val PREF = "ayx_custom_theme_v1"

    val enabled = mutableStateOf(false)
    val activePresetId = mutableStateOf("")
    val headerColor = mutableIntStateOf(0)
    val headerTextColor = mutableIntStateOf(0)
    val navBarColor = mutableIntStateOf(0)
    val navTextColor = mutableIntStateOf(0)
    val settingsUiColor = mutableIntStateOf(0)
    val settingsTextColor = mutableIntStateOf(0)
    val backgroundColor = mutableIntStateOf(0)
    val accentColor = mutableIntStateOf(0)
    val textColor = mutableIntStateOf(0)

    private var prefs: SharedPreferences? = null

    fun init(ctx: Context) {
        if (prefs != null) return
        val p = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE)
        prefs = p
        enabled.value = p.getBoolean("enabled", false)
        activePresetId.value = p.getString("presetId", "") ?: ""
        headerColor.intValue = p.getInt("headerColor", 0)
        headerTextColor.intValue = p.getInt("headerTextColor", 0)
        navBarColor.intValue = p.getInt("navBarColor", 0)
        navTextColor.intValue = p.getInt("navTextColor", 0)
        settingsUiColor.intValue = p.getInt("settingsUiColor", 0)
        settingsTextColor.intValue = p.getInt("settingsTextColor", 0)
        backgroundColor.intValue = p.getInt("backgroundColor", 0)
        accentColor.intValue = p.getInt("accentColor", 0)
        textColor.intValue = p.getInt("textColor", 0)
    }

    private fun save() {
        prefs?.edit()
            ?.putBoolean("enabled", enabled.value)
            ?.putString("presetId", activePresetId.value)
            ?.putInt("headerColor", headerColor.intValue)
            ?.putInt("headerTextColor", headerTextColor.intValue)
            ?.putInt("navBarColor", navBarColor.intValue)
            ?.putInt("navTextColor", navTextColor.intValue)
            ?.putInt("settingsUiColor", settingsUiColor.intValue)
            ?.putInt("settingsTextColor", settingsTextColor.intValue)
            ?.putInt("backgroundColor", backgroundColor.intValue)
            ?.putInt("accentColor", accentColor.intValue)
            ?.putInt("textColor", textColor.intValue)
            ?.apply()
    }

    fun setEnabled(v: Boolean) { enabled.value = v; save() }
    fun setHeader(c: Int) { headerColor.intValue = c; activePresetId.value = ""; enabled.value = true; save() }
    fun setHeaderText(c: Int) { headerTextColor.intValue = c; activePresetId.value = ""; enabled.value = true; save() }
    fun setNavBar(c: Int) { navBarColor.intValue = c; activePresetId.value = ""; enabled.value = true; save() }
    fun setNavText(c: Int) { navTextColor.intValue = c; activePresetId.value = ""; enabled.value = true; save() }
    fun setSettingsUi(c: Int) { settingsUiColor.intValue = c; activePresetId.value = ""; enabled.value = true; save() }
    fun setSettingsText(c: Int) { settingsTextColor.intValue = c; activePresetId.value = ""; enabled.value = true; save() }
    fun setBackground(c: Int) { backgroundColor.intValue = c; activePresetId.value = ""; enabled.value = true; save() }
    fun setAccent(c: Int) { accentColor.intValue = c; activePresetId.value = ""; enabled.value = true; save() }
    fun setText(c: Int) { textColor.intValue = c; activePresetId.value = ""; enabled.value = true; save() }

    fun applyPreset(p: MaterialThemePreset) {
        enabled.value = true
        activePresetId.value = p.id
        headerColor.intValue = p.header.toInt()
        navBarColor.intValue = p.navBar.toInt()
        settingsUiColor.intValue = p.settingsUi.toInt()
        backgroundColor.intValue = p.background.toInt()
        accentColor.intValue = p.accent.toInt()
        textColor.intValue = p.text.toInt()
        save()
    }

    fun resetAll() {
        enabled.value = false
        activePresetId.value = ""
        headerColor.intValue = 0
        headerTextColor.intValue = 0
        navBarColor.intValue = 0
        navTextColor.intValue = 0
        settingsUiColor.intValue = 0
        settingsTextColor.intValue = 0
        backgroundColor.intValue = 0
        accentColor.intValue = 0
        textColor.intValue = 0
        save()
    }

    fun headerColorOrNull(): Color? = if (enabled.value && headerColor.intValue != 0) Color(headerColor.intValue) else null
    fun headerTextColorOrNull(): Color? = if (enabled.value && headerTextColor.intValue != 0) Color(headerTextColor.intValue) else null
    fun navBarColorOrNull(): Color? = if (enabled.value && navBarColor.intValue != 0) Color(navBarColor.intValue) else null
    fun navTextColorOrNull(): Color? = if (enabled.value && navTextColor.intValue != 0) Color(navTextColor.intValue) else null
    fun settingsUiColorOrNull(): Color? = if (enabled.value && settingsUiColor.intValue != 0) Color(settingsUiColor.intValue) else null
    fun settingsTextColorOrNull(): Color? = if (enabled.value && settingsTextColor.intValue != 0) Color(settingsTextColor.intValue) else null
    fun backgroundColorOrNull(): Color? = if (enabled.value && backgroundColor.intValue != 0) Color(backgroundColor.intValue) else null
    fun accentColorOrNull(): Color? = if (enabled.value && accentColor.intValue != 0) Color(accentColor.intValue) else null
    fun textColorOrNull(): Color? = if (enabled.value && textColor.intValue != 0) Color(textColor.intValue) else null

    /** Applies any active Custom Theme overrides on top of the resolved Material3 ColorScheme. */
    fun applyToScheme(base: ColorScheme): ColorScheme {
        if (!enabled.value) return base
        val bg = backgroundColorOrNull() ?: base.background
        val card = settingsUiColorOrNull() ?: base.surfaceContainer
        val pri = accentColorOrNull() ?: base.primary
        val onBg = textColorOrNull() ?: if (bg.luminance() > 0.5f) Color(0xFF111827) else Color(0xFFF3F4F6)
        val onPri = if (pri.luminance() > 0.55f) Color(0xFF111214) else Color.White
        val onCard = if (textColorOrNull() != null) onBg else if (card.luminance() > 0.5f) Color(0xFF111827) else Color(0xFFF3F4F6)
        return base.copy(
            background = bg,
            surface = bg,
            onBackground = onBg,
            onSurface = onCard,
            surfaceContainer = card,
            surfaceContainerLow = bg,
            surfaceContainerHigh = if (settingsUiColorOrNull() != null) card else base.surfaceContainerHigh,
            primary = pri,
            onPrimary = onPri,
            primaryContainer = pri.copy(alpha = 0.22f),
            onPrimaryContainer = pri,
        )
    }
}

private val CUSTOM_THEME_SWATCHES: List<Int> = listOf(
    0,
    0xFF000000.toInt(),
    0xFF0A0B0E.toInt(),
    0xFF14161B.toInt(),
    0xFF1E222A.toInt(),
    0xFF0E1824.toInt(),
    0xFF1A1625.toInt(),
    0xFF101C16.toInt(),
    0xFF241510.toInt(),
    0xFF24111A.toInt(),
    0xFF211B0F.toInt(),
    0xFF2563EB.toInt(),
    0xFF0A84FF.toInt(),
    0xFF25D366.toInt(),
    0xFF10B981.toInt(),
    0xFF06B6D4.toInt(),
    0xFF7C4DFF.toInt(),
    0xFFD0BCFF.toInt(),
    0xFFEC4899.toInt(),
    0xFFEF4444.toInt(),
    0xFFF97316.toInt(),
    0xFFF59E0B.toInt(),
    0xFFE5E7EB.toInt(),
    0xFFFFFFFF.toInt(),
)

/**
 * Settings -> Appearance: Material Theme presets + per-surface Custom Theme Editor.
 */
@Composable
fun AyxCustomThemeSection() {
    val on by AyxCustomThemeStore.enabled
    val presetId by AyxCustomThemeStore.activePresetId
    val hdrC = AyxCustomThemeStore.headerColor.intValue
    val hdrTxtC = AyxCustomThemeStore.headerTextColor.intValue
    val navC = AyxCustomThemeStore.navBarColor.intValue
    val navTxtC = AyxCustomThemeStore.navTextColor.intValue
    val setC = AyxCustomThemeStore.settingsUiColor.intValue
    val setTxtC = AyxCustomThemeStore.settingsTextColor.intValue
    val bgC = AyxCustomThemeStore.backgroundColor.intValue
    val accC = AyxCustomThemeStore.accentColor.intValue
    val txtC = AyxCustomThemeStore.textColor.intValue

    val tabs = remember { listOf("Header", "Header Text", "Nav Bar", "Nav Text", "Settings", "Settings Text", "Background", "Accent", "Text") }
    var selectedTab by remember { mutableStateOf("Header") }
    var hexInput by remember { mutableStateOf("") }

    val activeVal = when (selectedTab) {
        "Header" -> hdrC
        "Header Text" -> hdrTxtC
        "Nav Bar" -> navC
        "Nav Text" -> navTxtC
        "Settings" -> setC
        "Settings Text" -> setTxtC
        "Background" -> bgC
        "Accent" -> accC
        else -> txtC
    }
    fun setTarget(c: Int) {
        when (selectedTab) {
            "Header" -> AyxCustomThemeStore.setHeader(c)
            "Header Text" -> AyxCustomThemeStore.setHeaderText(c)
            "Nav Bar" -> AyxCustomThemeStore.setNavBar(c)
            "Nav Text" -> AyxCustomThemeStore.setNavText(c)
            "Settings" -> AyxCustomThemeStore.setSettingsUi(c)
            "Settings Text" -> AyxCustomThemeStore.setSettingsText(c)
            "Background" -> AyxCustomThemeStore.setBackground(c)
            "Accent" -> AyxCustomThemeStore.setAccent(c)
            else -> AyxCustomThemeStore.setText(c)
        }
    }

    val pHdr = if (on && hdrC != 0) Color(hdrC) else MaterialTheme.colorScheme.surfaceContainerHigh
    val pHdrTxt = if (on && hdrTxtC != 0) Color(hdrTxtC) else if (pHdr.luminance() > 0.5f) Color(0xFF111827) else Color.White
    val pNav = if (on && navC != 0) Color(navC) else MaterialTheme.colorScheme.surfaceContainerHigh
    val pNavTxt = if (on && navTxtC != 0) Color(navTxtC) else (if (pNav.luminance() > 0.5f) Color(0xFF111827) else Color.White).copy(alpha = 0.72f)
    val pSet = if (on && setC != 0) Color(setC) else MaterialTheme.colorScheme.surfaceContainer
    val pBg = if (on && bgC != 0) Color(bgC) else MaterialTheme.colorScheme.background
    val pAcc = if (on && accC != 0) Color(accC) else MaterialTheme.colorScheme.primary
    val pTxt = if (on && txtC != 0) Color(txtC) else if (pBg.luminance() > 0.5f) Color(0xFF111827) else Color.White
    val pSetTxt = if (on && setTxtC != 0) Color(setTxtC) else pTxt

    SettingsGroup(Lang.t("Material & Custom Theme")) {
        // Master toggle + Reset
        Row(
            Modifier.fillMaxWidth().padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
                Box(
                    Modifier.size(36.dp).clip(CircleShape).background(pAcc.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center,
                ) {
                    AyxIcon(Icons.Filled.Palette, null, tint = pAcc, modifier = Modifier.size(18.dp))
                }
                Column {
                    Text(Lang.t("Custom Theme"), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                    Text(Lang.t("Header, nav bar, settings UI & accent colors"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Switch(checked = on, onCheckedChange = { AyxCustomThemeStore.setEnabled(it) })
        }

        // Live mini preview showing Header + Settings Card + Bottom Nav Bar
        Column(
            Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(pBg)
                .border(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f), RoundedCornerShape(22.dp))
                .padding(bottom = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                Modifier.fillMaxWidth().background(pHdr).padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("WhatsAyX", color = pHdrTxt, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Box(Modifier.size(18.dp).clip(CircleShape).background(pAcc))
            }
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(pSet)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(Modifier.size(28.dp).clip(CircleShape).background(pAcc.copy(alpha = 0.22f)), contentAlignment = Alignment.Center) {
                    AyxIcon(Icons.Filled.Settings, null, tint = pAcc, modifier = Modifier.size(16.dp))
                }
                Column(Modifier.weight(1f)) {
                    Text("Settings card", color = pSetTxt, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Text("Header, nav & UI preview", color = pSetTxt.copy(alpha = 0.65f), fontSize = 10.sp)
                }
            }
            Row(
                Modifier
                    .align(Alignment.CenterHorizontally)
                    .clip(RoundedCornerShape(20.dp))
                    .background(pNav)
                    .border(0.75.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(20.dp))
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(18.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AyxIcon(Icons.Filled.Home, null, tint = pAcc, modifier = Modifier.size(16.dp))
                AyxIcon(Icons.Filled.Settings, null, tint = pNavTxt, modifier = Modifier.size(16.dp))
            }
        }

        // Material Theme Expressive presets
        Text(
            Lang.t("Material Theme Presets"),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(top = 4.dp, bottom = 6.dp),
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(AYX_MATERIAL_PRESETS, key = { it.id }) { p ->
                val sel = on && presetId == p.id
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color(p.settingsUi),
                    border = BorderStroke(if (sel) 2.dp else 1.dp, if (sel) Color(p.accent) else Color.White.copy(alpha = 0.14f)),
                    modifier = Modifier.width(104.dp).clickable { AyxCustomThemeStore.applyPreset(p) },
                ) {
                    Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(16.dp).clip(CircleShape).background(Color(p.accent)))
                            Box(Modifier.size(14.dp).clip(CircleShape).background(Color(p.header)).border(0.6.dp, Color.White.copy(alpha = 0.25f), CircleShape))
                            Box(Modifier.size(14.dp).clip(CircleShape).background(Color(p.navBar)).border(0.6.dp, Color.White.copy(alpha = 0.25f), CircleShape))
                            if (sel) {
                                Spacer(Modifier.weight(1f))
                                AyxIcon(Icons.Filled.Check, null, tint = Color(p.accent), modifier = Modifier.size(14.dp))
                            }
                        }
                        Text(
                            p.name,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(p.text),
                            maxLines = 1,
                        )
                    }
                }
            }
        }

        // Complete unified left-aligned color box holding tabs, swatches, hex & reset together.
        Spacer(Modifier.height(10.dp))
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.55f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                Modifier.fillMaxWidth().padding(12.dp),
                horizontalAlignment = Alignment.Start,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    tabs.forEach { tab ->
                        val sel = selectedTab == tab
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                            modifier = Modifier.clickable {
                                selectedTab = tab
                                val cur = when (tab) {
                                    "Header" -> hdrC; "Header Text" -> hdrTxtC
                                    "Nav Bar" -> navC; "Nav Text" -> navTxtC
                                    "Settings" -> setC; "Settings Text" -> setTxtC
                                    "Background" -> bgC; "Accent" -> accC; else -> txtC
                                }
                                hexInput = if (cur == 0) "" else "%06X".format(cur and 0xFFFFFF)
                            },
                        ) {
                            Text(
                                Lang.t(tab),
                                color = if (sel) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            )
                        }
                    }
                }
                CUSTOM_THEME_SWATCHES.chunked(6).forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        row.forEach { argb ->
                            val sel = activeVal == argb
                            Box(
                                Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(if (argb == 0) MaterialTheme.colorScheme.surface else Color(argb))
                                    .border(if (sel) 2.5.dp else 1.dp, if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f), CircleShape)
                                    .clickable {
                                        setTarget(argb)
                                        hexInput = if (argb == 0) "" else "%06X".format(argb and 0xFFFFFF)
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                if (argb == 0) Text("A", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                else if (sel) AyxIcon(Icons.Filled.Done, null, tint = if (Color(argb).luminance() > 0.55f) Color.Black else Color.White, modifier = Modifier.size(16.dp))
                            }
                        }
                        repeat(6 - row.size) { Spacer(Modifier.size(38.dp)) }
                    }
                }
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = hexInput,
                        onValueChange = { raw ->
                            val clean = raw.removePrefix("#").filter { it.isDigit() || it.lowercaseChar() in 'a'..'f' }.take(6).uppercase()
                            hexInput = clean
                            if (clean.length == 6) {
                                val parsed = runCatching { (0xFF000000L or clean.toLong(16)).toInt() }.getOrNull()
                                if (parsed != null) setTarget(parsed)
                            }
                        },
                        label = { Text(Lang.t("Hex (#RRGGBB)")) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = { AyxCustomThemeStore.resetAll(); hexInput = "" }) {
                        AyxIcon(Icons.Filled.Refresh, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(Lang.t("Reset"))
                    }
                }
            }
        }
    }
}
