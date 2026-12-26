package ayx.whatsapp

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.DonutLarge
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.RoundedCorner
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SmartButton
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/**
 * Settings -> Appearance -> UI
 * Full customization for Round UI bar style (Image 1), corner roundness slider,
 * independent header & nav bar styles (Default / Glass / Round), screen placement
 * (Home / Chat / Settings / New Contact), and visibility toggles.
 */
@Composable
fun AyxUiSettingsScreen() {
    val roundOn by AyxUiPrefs.roundUiEnabled
    val cornerDp by AyxUiPrefs.cornerDp
    val headerStyle by AyxUiPrefs.headerStyle
    val navStyle by AyxUiPrefs.navStyle
    val showNavBar by AyxUiPrefs.showNavBar
    val roundBarAction by AyxUiPrefs.roundBarAction
    val applyHome by AyxUiPrefs.applyHome
    val applyChat by AyxUiPrefs.applyChat
    val applySettings by AyxUiPrefs.applySettings
    val applyNewChat by AyxUiPrefs.applyNewChat
    val showSubtitle by AyxUiPrefs.showHeaderSubtitle
    val showSearch by AyxUiPrefs.showHeaderSearch
    val glassSupported = AyxNaviSettings.glassSupported()
    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f

    val previewRoundHdr = roundOn || headerStyle == "round"
    val previewRoundNav = AyxUiPrefs.useRoundNavBar()
    val previewCorner = cornerDp.dp
    val previewBg = if (dark) Color(0xFF0E1014) else MaterialTheme.colorScheme.surfaceContainerHigh

    SettingsGroup(Lang.t("Live Preview")) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(if (dark) Color(0xFF040507) else MaterialTheme.colorScheme.surfaceContainerLowest)
                .border(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f), RoundedCornerShape(22.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Preview header
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(if (previewRoundHdr) previewCorner else 22.dp))
                    .background(if (previewRoundHdr) previewBg else MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = if (headerStyle == "glass") 0.25f else 0.85f))
                    .border(BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = if (headerStyle == "glass" && !previewRoundHdr) 0.22f else 0.08f)), RoundedCornerShape(if (previewRoundHdr) previewCorner else 22.dp))
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(28.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.26f)))
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text("WhatsAyX", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    if (showSubtitle) {
                        Text("online", style = MaterialTheme.typography.labelSmall, color = Color(0xFF25D366))
                    }
                }
                if (showSearch) {
                    AyxIcon(Icons.Filled.Search, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                }
            }
            // Mini chat bubbles
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(Modifier.fillMaxWidth(0.62f).height(20.dp).clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)))
                Box(Modifier.align(Alignment.End).fillMaxWidth(0.50f).height(20.dp).clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.30f)))
            }
            // Preview nav bar
            if (showNavBar) {
                Row(
                    Modifier
                        .align(Alignment.CenterHorizontally)
                        .clip(RoundedCornerShape(if (previewRoundNav) previewCorner else 24.dp))
                        .background(if (previewRoundNav) previewBg else MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = if (navStyle == "glass") 0.24f else 0.90f))
                        .border(BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = if (navStyle == "glass" && !previewRoundNav) 0.22f else 0.08f)), RoundedCornerShape(if (previewRoundNav) previewCorner else 24.dp))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    AyxIcon(Icons.Filled.Home, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                    AyxIcon(Icons.Filled.DonutLarge, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                    AyxIcon(Icons.Filled.Settings, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                    if (previewRoundNav && roundBarAction) {
                        Box(
                            Modifier
                                .size(28.dp)
                                .clip(RoundedCornerShape((previewCorner - 6.dp).coerceAtLeast(8.dp)))
                                .background(MaterialTheme.colorScheme.primary),
                            contentAlignment = Alignment.Center,
                        ) {
                            AyxIcon(Icons.Filled.Add, null, tint = Color.White, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }
    }

    SettingsGroup(Lang.t("Round UI Style")) {
        UiToggleRow(
            icon = Icons.Filled.RoundedCorner,
            tint = Color(0xFF4DD0C4),
            title = Lang.t("Round bar style"),
            desc = Lang.t("Clean rounded header and nav bar with embedded action button (replaces glass nav)"),
            checked = roundOn,
            onChange = { AyxUiPrefs.setRoundUiEnabled(it) },
        )
        UiDivider()
        Column(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(Lang.t("Corner roundness"), style = MaterialTheme.typography.bodyLarge)
                Text("${cornerDp}dp", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
            }
            Slider(
                value = cornerDp.toFloat(),
                onValueChange = { AyxUiPrefs.setCornerDp(it.roundToInt()) },
                valueRange = 0f..36f,
                steps = 35,
            )
        }
    }

    SettingsGroup(Lang.t("Header & Navigation Bar")) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp)) {
            Text(Lang.t("Header style"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(Lang.t("Independent of navigation bar style"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = headerStyle == "default", onClick = { AyxUiPrefs.setHeaderStyle("default") }, label = { Text(Lang.t("Default")) })
                FilterChip(selected = headerStyle == "glass", onClick = { AyxUiPrefs.setHeaderStyle("glass") }, enabled = glassSupported, label = { Text(Lang.t("Glass")) })
                FilterChip(selected = headerStyle == "round", onClick = { AyxUiPrefs.setHeaderStyle("round") }, label = { Text(Lang.t("Round")) })
            }
        }
        UiDivider()
        Column(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp)) {
            Text(Lang.t("Navigation bar style"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(Lang.t("Choose Default, Glass, or Round independently"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = navStyle == "default", onClick = { AyxUiPrefs.setNavStyle("default") }, label = { Text(Lang.t("Default")) })
                FilterChip(selected = navStyle == "glass", onClick = { AyxUiPrefs.setNavStyle("glass") }, enabled = glassSupported && !roundOn, label = { Text(Lang.t("Glass")) })
                FilterChip(selected = navStyle == "round", onClick = { AyxUiPrefs.setNavStyle("round") }, label = { Text(Lang.t("Round")) })
            }
            if (roundOn) {
                Text(
                    Lang.t("Glass nav bar is replaced automatically while Round bar style is ON."),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }
    }

    SettingsGroup(Lang.t("Show / Hide")) {
        UiToggleRow(
            icon = Icons.Filled.ViewAgenda,
            tint = Color(0xFF82AAFF),
            title = Lang.t("Show navigation bar"),
            desc = Lang.t("Hide or show the bottom navigation bar"),
            checked = showNavBar,
            onChange = { AyxUiPrefs.setShowNavBar(it) },
        )
        UiDivider()
        UiToggleRow(
            icon = Icons.Filled.SmartButton,
            tint = Color(0xFF25D366),
            title = Lang.t("Button inside round bar"),
            desc = Lang.t("Put New Contact and Status actions inside the rounded bar"),
            checked = roundBarAction,
            onChange = { AyxUiPrefs.setRoundBarAction(it) },
        )
        UiDivider()
        UiToggleRow(
            icon = Icons.Filled.Subtitles,
            tint = Color(0xFFFFB26B),
            title = Lang.t("Header status / subtitle"),
            desc = Lang.t("Show online / last seen line inside rounded chat header"),
            checked = showSubtitle,
            onChange = { AyxUiPrefs.setShowHeaderSubtitle(it) },
        )
        UiDivider()
        UiToggleRow(
            icon = Icons.Filled.Search,
            tint = Color(0xFFFF7EB6),
            title = Lang.t("Header search icon"),
            desc = Lang.t("Show search button on Home, Settings and New Contact headers"),
            checked = showSearch,
            onChange = { AyxUiPrefs.setShowHeaderSearch(it) },
        )
    }

    SettingsGroup(Lang.t("Apply Round UI On")) {
        UiToggleRow(icon = Icons.Filled.Home, tint = Color(0xFF4DD0C4), title = Lang.t("Home"), desc = Lang.t("Apply rounded header & bar on Home and Status"), checked = applyHome, onChange = { AyxUiPrefs.setApplyHome(it) })
        UiDivider()
        UiToggleRow(icon = Icons.Filled.Chat, tint = Color(0xFF82AAFF), title = Lang.t("Chat screen"), desc = Lang.t("Use clean rounded header bar inside chats"), checked = applyChat, onChange = { AyxUiPrefs.setApplyChat(it) })
        UiDivider()
        UiToggleRow(icon = Icons.Filled.Settings, tint = Color(0xFFFFB26B), title = Lang.t("Settings"), desc = Lang.t("Use clean rounded header bar on Settings pages"), checked = applySettings, onChange = { AyxUiPrefs.setApplySettings(it) })
        UiDivider()
        UiToggleRow(icon = Icons.Filled.PersonAdd, tint = Color(0xFF25D366), title = Lang.t("New Contact"), desc = Lang.t("Use clean rounded header bar on New Contact"), checked = applyNewChat, onChange = { AyxUiPrefs.setApplyNewChat(it) })
    }
}
