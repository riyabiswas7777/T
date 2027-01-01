package ayx.whatsapp

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DonutLarge
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.RoundedCorner
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SmartButton
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

/**
 * Settings -> UI Hub: clean organized folders for Interface & Layout,
 * Gestures, Message Box & Sending, Chat Style, and Voice (Voice to Text).
 */
@Composable
fun AyxUiFoldersHome(onOpen: (String) -> Unit) {
    SettingsGroup(Lang.t("Customize UI")) {
        AyxSettingsFolderRow(
            icon = Icons.Filled.RoundedCorner,
            tint = Color(0xFF4DD0C4),
            title = "Interface & Layout",
            subtitle = "Round frame, theme palette, header & nav bar",
            onClick = { onOpen("uilayout") },
        )
        UiDivider()
        AyxSettingsFolderRow(
            icon = Icons.Filled.Tune,
            tint = Color(0xFFFFB26B),
            title = "Gestures",
            subtitle = "Swipes, double-tap, haptics & live preview",
            onClick = { onOpen("gestures") },
        )
        UiDivider()
        AyxSettingsFolderRow(
            icon = Icons.Filled.Chat,
            tint = Color(0xFF82AAFF),
            title = "Message Box & Sending",
            subtitle = "Enter key, composer buttons & drafts",
            onClick = { onOpen("composer") },
        )
        UiDivider()
        AyxSettingsFolderRow(
            icon = Icons.Filled.SmartButton,
            tint = Color(0xFFFF7EB6),
            title = "Chat Style",
            subtitle = "Bubble spacing, avatars, timestamps & ticks",
            onClick = { onOpen("chatstyle") },
        )
        UiDivider()
        AyxSettingsFolderRow(
            icon = Icons.Filled.Settings,
            tint = Color(0xFF25D366),
            title = "Voice",
            subtitle = "Voice to Text (~42 MB Whisper Tiny model)",
            onClick = { onOpen("voice") },
        )
        UiDivider()
        AyxSettingsFolderRow(
            icon = Icons.Filled.Translate,
            tint = Color(0xFF4DD0C4),
            title = "Translate Message",
            subtitle = "Double-tap any message · on-device, no API key",
            onClick = { onOpen("translatemsg") },
        )
    }
}

/**
 * Settings -> UI -> Interface & Layout
 * Implements AyX M3E theme tokens + exact Image 1/2 solid-top header frame with
 * rounded-top-corner content sheet, pinned bar pill, AyX 64x32 nav indicator,
 * scroll behavior modes, bubble corner slider, and low-end device auto-lock.
 */
@Composable
fun AyxUiSettingsScreen() {
    val locked by AyxUiPrefs.deviceLockedToDefault
    val lockReason by AyxUiPrefs.deviceLockReason
    val roundOn by AyxUiPrefs.roundUiEnabled
    val cornerDp by AyxUiPrefs.cornerDp
    val bubbleCornerDp by AyxUiPrefs.bubbleCornerDp
    val headerStyle by AyxUiPrefs.headerStyle
    val navStyle by AyxUiPrefs.navStyle
    val ayxTheme by AyxUiPrefs.ayxTheme
    val navScroll by AyxUiPrefs.ayxNavScroll
    val showNavBar by AyxUiPrefs.showNavBar
    val roundBarAction by AyxUiPrefs.roundBarAction
    val applyHome by AyxUiPrefs.applyHome
    val applyChat by AyxUiPrefs.applyChat
    val applySettings by AyxUiPrefs.applySettings
    val applyNewChat by AyxUiPrefs.applyNewChat
    val showSubtitle by AyxUiPrefs.showHeaderSubtitle
    val showSearch by AyxUiPrefs.showHeaderSearch
    val glassSupported = AyxNaviSettings.glassSupported() && !locked
    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f

    val pal = AyxUiPrefs.activePalette()
    val frameBg = AyxUiPrefs.frameBg(dark)
    val cardBg = AyxUiPrefs.cardBg(dark)
    val previewRoundHdr = !locked && (roundOn || headerStyle == "round")
    val previewRoundNav = !locked && AyxUiPrefs.useRoundNavBar()
    val previewCorner = cornerDp.dp
    val bCorner = bubbleCornerDp.dp

    if (locked) {
        SettingsGroup(Lang.t("Device Performance Lock")) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    Modifier.size(40.dp).clip(CircleShape).background(Color(0xFFFFB26B).copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center,
                ) {
                    AyxIcon(Icons.Filled.Lock, null, tint = Color(0xFFFFB26B), modifier = Modifier.size(20.dp))
                }
                Column(Modifier.weight(1f)) {
                    Text(Lang.t("Locked to Default UI"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(lockReason.ifBlank { Lang.t("Older / low-RAM device locked to Default UI for smooth speed.") }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }

    // Live interactive preview matching Image 1 & Image 2 + AyX M3E nav bar
    SettingsGroup(Lang.t("Live Preview")) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(if (previewRoundHdr) frameBg else Color(0xFF0A0C10))
                .border(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f), RoundedCornerShape(24.dp)),
        ) {
            // Solid top header bar (Image 1 & 2)
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(if (previewRoundHdr) frameBg else Color.Transparent)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AyxIcon(Icons.AutoMirrored.Filled.ArrowBack, null, tint = Color.White, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Box(Modifier.size(30.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.32f)), contentAlignment = Alignment.Center) {
                    Text("A", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text("WhatsAyX", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    if (showSubtitle) Text("online", color = Color(0xFF25D366), fontSize = 10.sp)
                }
                if (showSearch) {
                    AyxIcon(Icons.Filled.Search, null, tint = Color.White.copy(alpha = 0.85f), modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(6.dp))
                }
                AyxIcon(Icons.Filled.MoreVert, null, tint = Color.White.copy(alpha = 0.85f), modifier = Modifier.size(17.dp))
            }
            // Pinned message bar inside solid black frame (Image 2)
            if (previewRoundHdr) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(start = 10.dp, end = 10.dp, bottom = 8.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(cardBg)
                        .border(0.8.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(18.dp))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(Modifier.width(2.5.dp).height(20.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary))
                    Column(Modifier.weight(1f)) {
                        Text("Pinned Message", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                        Text("Rounded top sheet preview", color = Color.White.copy(alpha = 0.65f), fontSize = 9.sp)
                    }
                }
            }
            // Rounded-top-corner wallpaper/chat content sheet (Image 1 & 2!)
            val sheetShape = RoundedCornerShape(
                topStart = if (previewRoundHdr) previewCorner else 0.dp,
                topEnd = if (previewRoundHdr) previewCorner else 0.dp,
            )
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(sheetShape)
                    .background(Brush.verticalGradient(listOf(Color(0xFF3E1C6B), Color(0xFF1A102B))))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.60f),
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                ) {
                    Text("26 December", color = Color.White, fontSize = 9.sp, modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp))
                }
                Box(
                    Modifier
                        .fillMaxWidth(0.60f)
                        .clip(RoundedCornerShape(bCorner, bCorner, bCorner, (bCorner * 0.35f).coerceAtLeast(4.dp)))
                        .background(cardBg.copy(alpha = 0.94f))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                ) {
                    Text("Rounded top sheet preview!", color = Color.White, fontSize = 10.sp)
                }
                Box(
                    Modifier
                        .align(Alignment.End)
                        .fillMaxWidth(0.56f)
                        .clip(RoundedCornerShape(bCorner, bCorner, (bCorner * 0.35f).coerceAtLeast(4.dp), bCorner))
                        .background(Color(0xFFE6E6EA))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                ) {
                    Text("Clean edge-to-edge frame", color = Color(0xFF14161A), fontSize = 10.sp)
                }
                if (showNavBar) {
                    Spacer(Modifier.height(2.dp))
                    Row(
                        Modifier
                            .align(Alignment.CenterHorizontally)
                            .clip(RoundedCornerShape(if (previewRoundNav) previewCorner else 28.dp))
                            .background(if (previewRoundNav) frameBg.copy(alpha = 0.96f) else cardBg.copy(alpha = if (navStyle == "glass") 0.36f else 0.92f))
                            .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(if (previewRoundNav) previewCorner else 28.dp))
                            .padding(horizontal = 8.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(
                            Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.22f))
                                .padding(horizontal = 12.dp, vertical = 4.dp),
                        ) {
                            AyxIcon(Icons.Filled.Home, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                        }
                        AyxIcon(Icons.Filled.DonutLarge, null, tint = Color.White.copy(alpha = 0.72f), modifier = Modifier.size(16.dp))
                        AyxIcon(Icons.Filled.Settings, null, tint = Color.White.copy(alpha = 0.72f), modifier = Modifier.size(16.dp))
                        if (previewRoundNav && roundBarAction) {
                            Box(
                                Modifier.size(24.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary),
                                contentAlignment = Alignment.Center,
                            ) {
                                AyxIcon(Icons.Filled.Add, null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(14.dp))
                            }
                        }
                    }
                }
            }
        }
    }

    SettingsGroup(Lang.t("Theme Palette")) {
        LazyRow(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(AYX_FRAME_PALETTES, key = { it.id }) { p ->
                val sel = ayxTheme == p.id
                Column(
                    Modifier
                        .width(78.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(if (sel) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f) else Color.Transparent)
                        .border(1.dp, if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f), RoundedCornerShape(18.dp))
                        .clickable { AyxUiPrefs.setAyxTheme(p.id) }
                        .padding(vertical = 8.dp, horizontal = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(
                        Modifier.size(34.dp).clip(CircleShape).background(p.frame)
                            .border(2.dp, p.chip, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (sel) AyxIcon(Icons.Filled.Check, null, tint = Color.White, modifier = Modifier.size(16.dp))
                        else Box(Modifier.size(12.dp).clip(CircleShape).background(p.card))
                    }
                    Text(p.name, style = MaterialTheme.typography.labelSmall, fontWeight = if (sel) FontWeight.Bold else FontWeight.Normal, maxLines = 1)
                }
            }
        }
    }

    SettingsGroup(Lang.t("Round Sheet & Chat Look")) {
        UiToggleRow(
            icon = Icons.Filled.RoundedCorner,
            tint = Color(0xFF4DD0C4),
            title = Lang.t("Round Frame UI"),
            desc = Lang.t("Solid top frame with a rounded content sheet below (replaces glass nav)"),
            checked = roundOn && !locked,
            onChange = { if (!locked) AyxUiPrefs.setRoundUiEnabled(it) },
        )
        UiDivider()
        Column(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(Lang.t("Sheet top roundness"), style = MaterialTheme.typography.bodyLarge)
                Text("${cornerDp}dp", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
            }
            Slider(value = cornerDp.toFloat(), onValueChange = { AyxUiPrefs.setCornerDp(it.roundToInt()) }, valueRange = 0f..50f, enabled = !locked)
            Spacer(Modifier.height(4.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(0, 16, 26, 38, 50).forEach { r ->
                    FilterChip(
                        selected = cornerDp == r,
                        onClick = { if (!locked) AyxUiPrefs.setCornerDp(r) },
                        enabled = !locked,
                        label = { Text("${r}") },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
        UiDivider()
        Column(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(Lang.t("Chat bubble roundness"), style = MaterialTheme.typography.bodyLarge)
                Text("${bubbleCornerDp}dp", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
            }
            Slider(value = bubbleCornerDp.toFloat(), onValueChange = { AyxUiPrefs.setBubbleCornerDp(it.roundToInt()) }, valueRange = 8f..28f)
        }
    }

    SettingsGroup(Lang.t("Header & Navigation Bar")) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp)) {
            Text(Lang.t("Header style"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = headerStyle == "default" || locked, onClick = { AyxUiPrefs.setHeaderStyle("default") }, label = { Text(Lang.t("Default")) })
                FilterChip(selected = !locked && headerStyle == "glass", onClick = { AyxUiPrefs.setHeaderStyle("glass") }, enabled = glassSupported, label = { Text(Lang.t("Glass")) })
                FilterChip(selected = !locked && headerStyle == "round", onClick = { AyxUiPrefs.setHeaderStyle("round") }, enabled = !locked, label = { Text(Lang.t("Round")) })
            }
        }
        UiDivider()
        Column(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp)) {
            Text(Lang.t("Navigation bar style"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = navStyle == "default" || locked, onClick = { AyxUiPrefs.setNavStyle("default") }, label = { Text(Lang.t("Default")) })
                FilterChip(selected = !locked && navStyle == "glass", onClick = { AyxUiPrefs.setNavStyle("glass") }, enabled = glassSupported, label = { Text(Lang.t("Glass")) })
                FilterChip(selected = !locked && navStyle == "round", onClick = { AyxUiPrefs.setNavStyle("round") }, enabled = !locked, label = { Text(Lang.t("Round")) })
            }
        }
        UiDivider()
        Column(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp)) {
            Text(Lang.t("Navigation bar on scroll"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = navScroll == "hide", onClick = { AyxUiPrefs.setAyxNavScroll("hide") }, label = { Text(Lang.t("Hide")) })
                FilterChip(selected = navScroll == "shrink", onClick = { AyxUiPrefs.setAyxNavScroll("shrink") }, label = { Text(Lang.t("Shrink")) })
                FilterChip(selected = navScroll == "collapse", onClick = { AyxUiPrefs.setAyxNavScroll("collapse") }, label = { Text(Lang.t("Compact")) })
            }
        }
    }

    SettingsGroup(Lang.t("Show / Hide")) {
        UiToggleRow(icon = Icons.Filled.ViewAgenda, tint = Color(0xFF82AAFF), title = Lang.t("Show navigation bar"), desc = Lang.t("Hide or show the bottom navigation bar"), checked = showNavBar, onChange = { AyxUiPrefs.setShowNavBar(it) })
        UiDivider()
        UiToggleRow(icon = Icons.Filled.Subtitles, tint = Color(0xFFFFB26B), title = Lang.t("Header status / subtitle"), desc = Lang.t("Show online / last seen / member line in header"), checked = showSubtitle, onChange = { AyxUiPrefs.setShowHeaderSubtitle(it) })
        UiDivider()
        UiToggleRow(icon = Icons.Filled.Search, tint = Color(0xFFFF7EB6), title = Lang.t("Header search icon"), desc = Lang.t("Show search icon on Home, Settings and New Contact"), checked = showSearch, onChange = { AyxUiPrefs.setShowHeaderSearch(it) })
    }

    SettingsGroup(Lang.t("Apply Round Frame On")) {
        UiToggleRow(icon = Icons.Filled.Home, tint = Color(0xFF4DD0C4), title = Lang.t("Home"), desc = Lang.t("Solid top frame + rounded sheet on Home and Status"), checked = applyHome && !locked, onChange = { if (!locked) AyxUiPrefs.setApplyHome(it) })
        UiDivider()
        UiToggleRow(icon = Icons.Filled.Chat, tint = Color(0xFF82AAFF), title = Lang.t("Chat screen"), desc = Lang.t("Solid black header & pinned bar over rounded chat sheet"), checked = applyChat && !locked, onChange = { if (!locked) AyxUiPrefs.setApplyChat(it) })
        UiDivider()
        UiToggleRow(icon = Icons.Filled.Settings, tint = Color(0xFFFFB26B), title = Lang.t("Settings"), desc = Lang.t("Solid top frame + rounded sheet on Settings"), checked = applySettings && !locked, onChange = { if (!locked) AyxUiPrefs.setApplySettings(it) })
        UiDivider()
        UiToggleRow(icon = Icons.Filled.PersonAdd, tint = Color(0xFF25D366), title = Lang.t("New Contact"), desc = Lang.t("Solid top frame + rounded sheet on New Contact"), checked = applyNewChat && !locked, onChange = { if (!locked) AyxUiPrefs.setApplyNewChat(it) })
    }
}
