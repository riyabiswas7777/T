package ayx.whatsapp

import ayx.whatsapp.ui.UiAnimationSettings
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.key
import androidx.compose.foundation.Canvas
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.MotionPhotosOff
import androidx.compose.material.icons.filled.Compress
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Animation
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Gesture
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material.icons.filled.BlurOn
import androidx.compose.material.icons.filled.MotionPhotosOn
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.luminance
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.Icon


@Composable
internal fun ChatSettings(onOpenWallpaper: () -> Unit, onOpenGlassBubbles: () -> Unit, onOpenAppearance: () -> Unit = {}) {
    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f

    SettingsGroup(Lang.t("Wallpaper")) {
        Row(Modifier.fillMaxWidth().clip(uiShapeFor(14)).clickable { onOpenWallpaper() }.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            IconChip(Icons.Filled.Wallpaper, CAT_WALLPAPER)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(Lang.t("Chat Wallpaper"), style = MaterialTheme.typography.bodyLarge)
                Text(Lang.t("Set or remove chat background"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            AyxIcon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }

    SettingsGroup(Lang.t("Glass Bubbles")) {
        Row(Modifier.fillMaxWidth().clip(uiShapeFor(14)).clickable { onOpenGlassBubbles() }.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            IconChip(Icons.Filled.AutoAwesome, Color(0xFF38BDF8))
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(Lang.t("Glass Bubbles"), style = MaterialTheme.typography.bodyLarge)
                Text(GlassBubblesStore.shortSummary(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            AyxIcon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }

    SettingsGroup(Lang.t("Bubble style")) {
        var bubbleQuery by remember { mutableStateOf("") }
        var showAllBubbles by remember { mutableStateOf(false) }
        val recvGrey = if (dark) Color(0xFF2C2C2E) else Color(0xFFE9E9EB)
        val recvText = if (dark) Color.White else Color.Black
        val currentStyleLabel = ChatStyle.bubbleLabel(ChatStyle.bubbleStyle.value)
        // Live chat-stage dual preview
        Box(
            Modifier.fillMaxWidth().padding(vertical = 8.dp).clip(RoundedCornerShape(20.dp))
                .background(Brush.linearGradient(listOf(if (dark) Color(0xFF0E131B) else Color(0xFFE7EEF6), if (dark) Color(0xFF131822) else Color(0xFFF3F6FA))))
                .border(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f), RoundedCornerShape(20.dp))
                .padding(14.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val inSpec = bubbleSpec(false, dark)
                val outSpec = bubbleSpec(true, dark)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
                    Surface(color = inSpec.first, shape = inSpec.third) { Text(Lang.t("Hey! How's this style?"), color = inSpec.second, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)) }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    Surface(color = outSpec.first, shape = outSpec.third) { Text(Lang.t("Looks clean & smooth"), color = outSpec.second, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)) }
                }
                Text(
                    "${ChatStyle.bubbleStyles.size} styles · Active: $currentStyleLabel",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
        }
        OutlinedTextField(
            value = bubbleQuery,
            onValueChange = { bubbleQuery = it },
            placeholder = { Text(Lang.t("Search bubble styles…")) },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            leadingIcon = { AyxIcon(Icons.Filled.Search, null, modifier = Modifier.size(18.dp)) },
            trailingIcon = {
                if (bubbleQuery.isNotBlank()) {
                    IconButton(onClick = { bubbleQuery = "" }) { AyxIcon(Icons.Filled.Close, null, modifier = Modifier.size(16.dp)) }
                }
            },
            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
        )
        val filteredStyles = remember(bubbleQuery) {
            val q = bubbleQuery.trim().lowercase()
            if (q.isEmpty()) ChatStyle.bubbleStyles
            else ChatStyle.bubbleStyles.filter { it.second.lowercase().contains(q) || it.first.lowercase().contains(q) }
        }
        val visibleStyles = if (showAllBubbles || bubbleQuery.isNotBlank()) filteredStyles else filteredStyles.take(10)
        Column(Modifier.padding(bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            visibleStyles.chunked(2).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { (k, lbl) ->
                        val isSel = ChatStyle.bubbleStyle.value == k
                        val sent = styleSpec(true, dark, recvGrey, recvText, k)
                        val recv = styleSpec(false, dark, recvGrey, recvText, k)
                        Surface(
                            modifier = Modifier.weight(1f).clickable { ChatStyle.setBubble(k) },
                            shape = RoundedCornerShape(18.dp),
                            color = if (isSel) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f) else MaterialTheme.colorScheme.surface,
                            border = androidx.compose.foundation.BorderStroke(if (isSel) 2.dp else 1.dp, if (isSel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
                        ) {
                            Box {
                                Column(Modifier.padding(horizontal = 10.dp, vertical = 10.dp)) {
                                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                        Surface(color = recv.first, shape = recv.third) { Text(Lang.t("Hey"), color = recv.second, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) }
                                        Spacer(Modifier.weight(1f))
                                        Surface(color = sent.first, shape = sent.third) { Text(Lang.t("Hi"), color = sent.second, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) }
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    Text(Lang.t(lbl), style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = if (isSel) FontWeight.SemiBold else FontWeight.Normal, color = if (isSel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
                                }
                                if (isSel) Box(Modifier.align(Alignment.TopEnd).padding(6.dp).size(18.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary), contentAlignment = Alignment.Center) {
                                    AyxIcon(Icons.Filled.Done, "selected", tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(11.dp))
                                }
                            }
                        }
                    }
                    if (row.size == 1) Spacer(Modifier.weight(1f))
                }
            }
            if (bubbleQuery.isBlank() && filteredStyles.size > 10) {
                OutlinedButton(
                    onClick = { showAllBubbles = !showAllBubbles },
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(if (showAllBubbles) Lang.t("Show fewer styles") else Lang.f("Show all %s bubble styles", filteredStyles.size))
                }
            }
        }
    }

    SettingsGroup(Lang.t("Bubble color")) {
        var editingSent by remember { mutableStateOf(true) }
        val activeColor = if (editingSent) ChatStyle.sentColor.value else ChatStyle.recvColor.value
        val activeHex = if (activeColor == 0) "Auto" else "#%06X".format(activeColor and 0xFFFFFF)

        // Complete unified left-aligned card containing preview, Sent/Received toggle & all swatches.
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.55f),
            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)),
            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
        ) {
            Column(
                Modifier.fillMaxWidth().padding(12.dp),
                horizontalAlignment = Alignment.Start,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                        .background(if (dark) Color(0xFF0E1219) else Color(0xFFEDF1F7))
                        .border(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f), RoundedCornerShape(16.dp))
                        .padding(12.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
                            val spec = bubbleSpec(false, dark)
                            Surface(color = spec.first, shape = spec.third) { Text(Lang.t("Received preview"), color = spec.second, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) }
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            val spec = bubbleSpec(true, dark)
                            Surface(color = spec.first, shape = spec.third) { Text(Lang.t("Sent preview"), color = spec.second, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) }
                        }
                    }
                }
                Row(
                    Modifier.fillMaxWidth().height(40.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .padding(3.dp),
                ) {
                    listOf(true to "Sent (right)", false to "Received (left)").forEach { (isSent, lbl) ->
                        val sel = editingSent == isSent
                        Box(
                            Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(17.dp))
                                .background(if (sel) MaterialTheme.colorScheme.primary else Color.Transparent)
                                .clickable { editingSent = isSent },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(Lang.t(lbl), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, color = if (sel) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("${Lang.t("Current")}: $activeHex", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                    if (activeColor != 0) {
                        TextButton(onClick = { if (editingSent) ChatStyle.setSentColor(0) else ChatStyle.setRecvColor(0) }) {
                            Text(Lang.t("Reset to default"))
                        }
                    }
                }
                BubbleColorRow(activeColor) { picked ->
                    if (editingSent) ChatStyle.setSentColor(picked) else ChatStyle.setRecvColor(picked)
                }
            }
        }
    }

    SettingsGroup(Lang.t("Navigation & header")) {
        UiNavRow(
            icon = Icons.Filled.BlurOn,
            tint = Color(0xFF82AAFF),
            title = Lang.t("Navi button & header style"),
            desc = Lang.t("Navigation pill style, separate Navi blur, scroll motion & floating header live in Appearance."),
            value = if (AyxNaviSettings.naviStyle.value == "new") "New" else "Classic",
            onClick = onOpenAppearance,
        )
    }

}


// v275: 5 per row — 3 even rows, no ragged last row with empty slots.
// The live bubble preview sits above each grid (at the call site).
@Composable
private fun BubbleColorRow(selected: Int, onPick: (Int) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        ChatStyle.bubblePalette.chunked(5).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { argb ->
                    val isSel = selected == argb
                    val ring = if (isSel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                    val pop by animateFloatAsState(if (isSel) 1.12f else 1f,
                        animationSpec = spring(dampingRatio = 0.55f, stiffness = 320f), label = "bubbleSwatchPop")
                    Box(
                        Modifier.size(44.dp).graphicsLayer { scaleX = pop; scaleY = pop }.clip(CircleShape)
                            .background(if (argb == 0) MaterialTheme.colorScheme.surfaceVariant else Color(argb))
                            .border(if (isSel) 3.dp else 1.dp, ring, CircleShape)
                            .clickable { onPick(argb) },
                        contentAlignment = Alignment.Center
                    ) {
                        if (argb == 0) Text(Lang.t("A"), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        else if (isSel) AyxIcon(Icons.Filled.Done, "selected", tint = ChatStyle.textOn(argb), modifier = Modifier.size(18.dp))
                    }
                }
                repeat(5 - row.size) { Spacer(Modifier.size(44.dp)) }
            }
        }
    }
}


private fun themeModeLabel(mode: String): String = when (mode) {
    "system" -> "System"
    "light" -> "Light"
    "dusk" -> "Dusk"
    "dark" -> "Dark"
    "amoled" -> "OLED"
    else -> mode.replaceFirstChar { it.uppercase() }
}


// v270 Look & feel — Orion-style settings page (original Compose code;
// design values reimplemented from Orion's public design, no Orion code).
// Theme cards with live mini previews, palette swatches, Material You,
// font, performance modes, motion & feel toggles.
@Composable
internal fun LookFeelScreen(onOpenFont: () -> Unit) {
    val ctx = LocalContext.current
    val view = LocalView.current
    val sysDark = isSystemInDarkTheme()
    val mode = ThemeStore.mode.value
    val palette = LookFeelStore.currentPalette()
    val calm = LookFeelStore.isCalm(ctx)
    val namedAccent = ThemeStore.accent.value != "palette"
    // Effective theme (system resolves to the OS theme for highlighting).
    val effectiveTheme = if (mode == "system") (if (sysDark) "dark" else "light") else mode

    fun schemeFor(themeKey: String): ColorScheme {
        val dark = themeKey != "light"
        val acc = if (namedAccent) ThemeStore.accentColor()
        else (if (dark) palette.dark else palette.light).primary
        return lookFeelScheme(themeKey, palette, false, acc, ctx, dark)
    }

    // Hero: slow-spinning decorative ring + title (disabled when animations are off).
    val animsOff = LookFeelStore.disableAnimations.value
    val spin = if (animsOff) 0f else {
        val inf = rememberInfiniteTransition(label = "lookfeelHero")
        inf.animateFloat(0f, 360f, infiniteRepeatable(tween(40000, easing = LinearEasing), RepeatMode.Restart), label = "lookfeelSpin").value
    }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(64.dp)) {
                Box(Modifier.size(56.dp).graphicsLayer { rotationZ = spin }
                    .border(2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f), CircleShape))
                AyxIcon(Icons.Filled.Palette, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(30.dp))
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(Lang.t("Look & feel"), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text(Lang.t("Theme, palette, font, motion and performance"), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        SettingsGroup(Lang.t("Theme")) {
            // 4 live-preview cards (Orion's Light / Dusk / Dark / OLED).
            Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("light" to "Light", "dusk" to "Dusk", "dark" to "Dark", "oled" to "OLED").forEach { (key, label) ->
                    val sel = effectiveTheme == key
                    val scheme = schemeFor(key)
                    // v273 fix: old background read in @Composable scope —
                    // MaterialTheme.colorScheme inside the clickable lambda
                    // is a @Composable call outside @Composable context.
                    val oldBg = MaterialTheme.colorScheme.background
                    val (tapMod, tapCenter) = rememberAyxTapCenter()
                    val radius by animateDpAsState(if (sel) 24.dp else 14.dp, label = "themeCardRadius")
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            Modifier.fillMaxWidth().aspectRatio(0.62f)
                                .clip(RoundedCornerShape(radius))
                                .background(scheme.surfaceContainer)
                                .border(if (sel) 3.dp else 1.dp, if (sel) scheme.primary else scheme.outline.copy(alpha = 0.4f), RoundedCornerShape(radius))
                                .then(tapMod)
                                .clickable { lookFeelHaptic(view); AyxThemeReveal.show(tapCenter(), oldBg) { ThemeStore.setMode(key) } }
                                .padding(8.dp),
                        ) {
                            // Live miniature drawn from the real scheme.
                            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Box(Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(4.dp)).background(scheme.surfaceContainerHigh))
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Box(Modifier.size(16.dp).clip(RoundedCornerShape(4.dp)).background(scheme.primaryContainer))
                                    Box(Modifier.size(16.dp).clip(RoundedCornerShape(4.dp)).background(scheme.tertiaryContainer))
                                }
                                Box(Modifier.fillMaxWidth(0.7f).height(6.dp).clip(RoundedCornerShape(3.dp)).background(scheme.onSurface.copy(alpha = 0.5f)))
                                Box(Modifier.fillMaxWidth(0.5f).height(6.dp).clip(RoundedCornerShape(3.dp)).background(scheme.onSurface.copy(alpha = 0.3f)))
                                Spacer(Modifier.weight(1f))
                                Box(Modifier.fillMaxWidth().height(14.dp).clip(RoundedCornerShape(7.dp)).background(scheme.primary))
                            }
                            if (sel) {
                                Box(Modifier.size(18.dp).align(Alignment.TopEnd).clip(CircleShape).background(scheme.primary), contentAlignment = Alignment.Center) {
                                    AyxIcon(Icons.Filled.Check, "selected", tint = scheme.onPrimary, modifier = Modifier.size(12.dp))
                                }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(Lang.t(label), style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            SettingRow(Icons.Filled.AutoAwesome, Color(0xFFA855F7), Lang.t("Follow system"), Lang.t("Match the phone's light / dark setting"), mode == "system") {
                if (it) ThemeStore.setMode("system") else ThemeStore.setMode(if (sysDark) "dark" else "light")
            }
        }

        SettingsGroup(Lang.t("Palette")) {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                AYX_PALETTES.forEach { p ->
                    val sel = palette.id == p.id
                    val roles = p.dark
                    val (tapMod, tapCenter) = rememberAyxTapCenter()
                    // v271 Orion: the selected swatch morphs toward the
                    // 9-sided cookie (scale pop + cookie outline) instead
                    // of just gaining a border; the check badge pops in.
                    val selPop by animateFloatAsState(if (sel) 1.08f else 1f,
                        animationSpec = spring(dampingRatio = 0.55f, stiffness = 320f), label = "paletteSelPop")
                    val badgePop by animateFloatAsState(if (sel) 1f else 0f,
                        animationSpec = spring(dampingRatio = 0.55f, stiffness = 320f), label = "paletteBadgePop")
                    val newBg = when (effectiveTheme) {
                        "light" -> p.light.background
                        "dusk" -> p.duskBackground
                        "oled" -> Color.Black
                        else -> p.dark.background
                    }
                    // v273 fix: same as the theme cards — old background
                    // captured here, not inside the clickable lambda.
                    val oldBg = MaterialTheme.colorScheme.background
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(Modifier.size(60.dp).clip(CircleShape).background(roles.primary)
                            .graphicsLayer { scaleX = selPop; scaleY = selPop }
                            .then(tapMod)
                            .clickable { lookFeelHaptic(view); AyxThemeReveal.show(tapCenter(), oldBg) { LookFeelStore.setPalette(p.id) } }
                        ) {
                            // 3-field swatch: primary top, container bottom-left, tertiary bottom-right.
                            Column(Modifier.fillMaxSize()) {
                                Spacer(Modifier.weight(1f))
                                Row(Modifier.fillMaxWidth().weight(1f)) {
                                    Box(Modifier.weight(1f).fillMaxHeight().background(roles.primaryContainer))
                                    Box(Modifier.weight(1f).fillMaxHeight().background(roles.tertiary))
                                }
                            }
                            if (sel) {
                                // v271 fix #626: extension funs CANNOT be
                                // called fully-qualified (the receiver must be
                                // explicit there) — import translate instead,
                                // same as Stroke above.
                                val primary = MaterialTheme.colorScheme.primary
                                Canvas(Modifier.matchParentSize()) {
                                    val s = size.minDimension - 6.dp.toPx()
                                    translate(3.dp.toPx(), 3.dp.toPx()) {
                                        drawPath(ayxCookiePath(s), color = primary,
                                            style = androidx.compose.ui.graphics.drawscope.Stroke(width = 3.dp.toPx()))
                                    }
                                }
                                Box(Modifier.size(24.dp).align(Alignment.BottomEnd).clip(CircleShape).background(MaterialTheme.colorScheme.surface)
                                    .graphicsLayer { scaleX = badgePop; scaleY = badgePop }, contentAlignment = Alignment.Center) {
                                    AyxIcon(Icons.Filled.Check, "selected", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(p.name, style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            Text(Lang.t("Picking a palette turns Material You off."), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 6.dp))
        }

        SettingsGroup(Lang.t("Color & type")) {
            SettingRow(Icons.Filled.AutoAwesome, Color(0xFFA855F7), Lang.t("Material You"), Lang.t("Dynamic wallpaper colors (Android 12+)"), LookFeelStore.materialYou.value) {
                if (it && Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
                    AyxToast.show(ctx, Lang.t("Material You needs Android 12+"), Toast.LENGTH_SHORT)
                } else LookFeelStore.setMaterialYou(it)
            }
        }

        SettingsGroup(Lang.t("Performance")) {
            val perf = LookFeelStore.perfMode.value
            val resolved = LookFeelStore.resolvedPerf(ctx)
            Text(
                if (perf == "auto") Lang.f("Auto picks %s for this phone. Lite stops decorative motion, Boost keeps more images ready.", resolved.replaceFirstChar { it.uppercase() })
                else Lang.t("Lite stops decorative motion, Boost keeps more images ready. Image changes apply after a restart."),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 4.dp),
            )
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                listOf("auto" to "Auto", "lite" to "Lite", "balanced" to "Balanced", "boost" to "Boost").forEachIndexed { i, (id, label) ->
                    SegmentedButton(
                        selected = perf == id,
                        onClick = { lookFeelHaptic(view); LookFeelStore.setPerfMode(id) },
                        shape = SegmentedButtonDefaults.itemShape(index = i, count = 4),
                        label = { Text(Lang.t(label), maxLines = 1) },
                    )
                }
            }
        }

        SettingsGroup(Lang.t("Motion & feel")) {
            SettingRow(Icons.Filled.TouchApp, Color(0xFF4DD0C4), Lang.t("Haptic feedback"), Lang.t("Tactile taps on buttons and toggles"), LookFeelStore.haptic.value) { LookFeelStore.setHaptic(it) }
            UiDivider()
            SettingRow(Icons.Filled.Speed, Color(0xFF82AAFF), Lang.t("Smooth motion"), Lang.t("Prefer high refresh rate scrolling"), LookFeelStore.smoothMotion.value) { LookFeelStore.setSmoothMotion(it) }
            UiDivider()
            SettingRow(Icons.Filled.MotionPhotosOff, Color(0xFFFF7EB6), Lang.t("Disable animations"), Lang.t("Every transition snaps instantly"), LookFeelStore.disableAnimations.value) { LookFeelStore.setDisableAnimations(it) }
            UiDivider()
            SettingRow(Icons.Filled.Compress, Color(0xFFFFB26B), Lang.t("Compact mode"), Lang.t("Smaller rows with denser spacing"), LookFeelStore.compactMode.value) { LookFeelStore.setCompactMode(it) }
        }
        Spacer(Modifier.height(16.dp))
    }
}


// Settings → Appearance → Status style: unified full-width progress line (straight Default,
// gentle Wavy, or tight Squiggly — all rendered as ONE continuous shadow line without broken gaps).
private val STATUS_STYLES = listOf(
    "default" to "Default", "wavy" to "Wavy", "squiggly" to "Squiggly"
)


@Composable
private fun StatusStyleGrid() {
    val current = ThemeStore.statusProgressStyle.value
    Column(Modifier.padding(vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        for (row in STATUS_STYLES.chunked(2)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                for ((k, lbl) in row) {
                    val sel = current == k || (k == "default" && current !in listOf("default", "wavy", "squiggly"))
                    StyledSurface(
                        onClick = { ThemeStore.setStatusProgressStyle(k) },
                        shape = uiShapeFor(16),
                        color = if (sel) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.38f),
                        modifier = Modifier.weight(1f),
                    ) {
                        Row(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(10.dp).clip(CircleShape)
                                .background(if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)))
                            Spacer(Modifier.width(10.dp))
                            Text(Lang.t(lbl), style = MaterialTheme.typography.bodyLarge,
                                fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}


// Settings → Appearance → Voice note style: renderer for the progress
// line in voice message bubbles. Stored in ThemeStore (persisted) next
// to Status style; "default" is the shipped straight line.
private val VOICE_NOTE_STYLES = listOf(
    "default" to "Default", "wavy" to "Wavy"
)


@Composable
private fun VoiceNoteStyleGrid() {
    val current = ThemeStore.voiceNoteStyle.value
    Column(Modifier.padding(vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        for (row in VOICE_NOTE_STYLES.chunked(2)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                for ((k, lbl) in row) {
                    val sel = current == k
                    StyledSurface(
                        onClick = { ThemeStore.setVoiceNoteStyle(k) },
                        shape = uiShapeFor(16),
                        color = if (sel) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.38f),
                        modifier = Modifier.weight(1f),
                    ) {
                        Row(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(10.dp).clip(CircleShape)
                                .background(if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)))
                            Spacer(Modifier.width(10.dp))
                            Text(Lang.t(lbl), style = MaterialTheme.typography.bodyLarge,
                                fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }
                // Keep the grid aligned when the row has one item.
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}


@Composable
internal fun AppearanceSettings(onOpenTextAnim: () -> Unit, onOpenMsgMotion: () -> Unit, onOpenIconStyle: () -> Unit, onOpenBlurAnim: () -> Unit, onOpenStyleBlur: () -> Unit, onOpenFont: () -> Unit, onOpenEmoji: () -> Unit, onOpenLookFeel: () -> Unit) {
    val ctx = LocalContext.current
    // v271 (user): the old Accent Color page is gone — palettes on the
    // Look & feel page are the only accent now. Theme + palette live on
    // the Look & feel page (Orion-style cards); this row opens it.
    SettingsGroup(Lang.t("Look & feel")) {
        UiNavRow(
            icon = Icons.Filled.Palette,
            tint = Color(0xFFA855F7),
            title = Lang.t("Look & feel"),
            desc = Lang.t("Theme, palette, font, motion and performance"),
            value = "${LookFeelStore.currentPalette().name} · ${themeModeLabel(ThemeStore.mode.value)}",
            onClick = onOpenLookFeel,
        )
    }
    // Material Theme Expressive presets + full Custom Theme editor (header, nav bar, settings UI, bg, accent, text)
    AyxCustomThemeSection()
    // Deleted / anti-deleted message icon + custom label under bubble
    AyxDeletedIndicatorSettings()
    // Image 5: Settings page layout toggle (List | Cards) & AyX Loading shapes (8 morphing sets).
    SettingsGroup(Lang.t("Settings & Loading")) {
        AyxSettingsLayoutPicker()
        UiDivider()
        AyxLoadingShapesPicker()
    }
    SettingsGroup(Lang.t(Lang.t("effects"))) {
        UiNavRow(
            icon = Icons.Filled.BlurOn,
            tint = Color(0xFF8B7CFF),
            title = Lang.t("Style Blur"),
            desc = Lang.t("Customize header, rounded box and navigation blur"),
            value = "Nav ${ChatStyle.navigationBlurDp.value} · " +
                "Box ${ChatStyle.roundedBoxBlurDp.value} · " +
                "Header ${ChatStyle.headerBackgroundBlurDp.value}dp",
            onClick = onOpenStyleBlur,
        )
        UiDivider()
        UiNavRow(
            icon = Icons.Filled.BlurOn,
            tint = Color(0xFF8B7CFF),
            title = Lang.t("Blur & Animation"),
            desc = Lang.t("Material blur, animation style and motion"),
            value = if (UiAnimationSettings.materialBlurEnabled.value) "Blur on" else "Blur off",
            onClick = onOpenBlurAnim,
        )
    }

    // Long press: ek hi setting home, status aur chat teeno ke iOS-style
    // long-press menu ko control karti hai (blur background, floating
    // preview, pop-in menu). OFF pe plain centered menu, bina blur.
    SettingsGroup(Lang.t("Long press")) {
        UiToggleRow(
            icon = Icons.Filled.Gesture,
            tint = Color(0xFF82AAFF),
            title = Lang.t("iOS-style long press"),
            desc = Lang.t("Home, status and chat: blurred background, item floats in place, pop-in menu"),
            checked = IosSelectionSettings.enabled.value,
            onChange = { IosSelectionSettings.setEnabled(it) },
        )
        UiDivider()
        // Appearance style (user order 2026-12-22): do option —
        // Normal (default) aur Glass. Glass sirf user ke choose
        // karne par dikhega, pehle se on nahi. Glass = navigation
        // bar, header aur saare buttons real liquid glass, same
        // size. Normal = purana normal look.
        Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
            Text(
                Lang.t("Style"),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                Lang.t("Normal is the default look. Glass makes the navigation bar, header and buttons real liquid glass."),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 2.dp, bottom = 8.dp),
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = !AyxNaviSettings.liquidGlass.value,
                    onClick = { AyxNaviSettings.setLiquidGlass(false) },
                    label = { Text(Lang.t("Normal")) },
                )
                // Android 12 se niche Glass allow hi nahi.
                FilterChip(
                    selected = AyxNaviSettings.liquidGlass.value,
                    onClick = { AyxNaviSettings.setLiquidGlass(true) },
                    enabled = AyxNaviSettings.glassSupported(),
                    label = { Text(Lang.t("Glass")) },
                )
            }
            if (!AyxNaviSettings.glassSupported()) {
                Text(
                    Lang.t("Glass needs Android 12 or newer on this phone."),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
        }
    }

    // Motion blur: scroll pe directional blur, home/status/chat/settings
    // sab lists me. Default ON (user order), OFF pe bilkul band.
    SettingsGroup(Lang.t("Motion blur")) {
        UiToggleRow(
            icon = Icons.Filled.BlurOn,
            tint = Color(0xFF82AAFF),
            title = Lang.t("Motion blur"),
            desc = Lang.t("Directional blur while scrolling — home, status, chat and settings lists"),
            checked = MotionBlurSettings.enabled.value,
            onChange = { MotionBlurSettings.setEnabled(it) },
        )
    }

    SettingsGroup(Lang.t("Text")) {
        UiNavRow(
            icon = Icons.Filled.Animation,
            tint = Color(0xFF82AAFF),
            title = Lang.t("Text Animation"),
            desc = Lang.t("Typing, delete and cursor effects"),
            value = if (TextAnimSettings.enabled.value) "On" else "Off",
            onClick = onOpenTextAnim,
        )
        UiDivider()
        UiNavRow(
            icon = Icons.Filled.MotionPhotosOn,
            tint = Color(0xFFE88BD0),
            title = Lang.t("Message Motion"),
            desc = Lang.t("Entrance animation for chat messages"),
            value = if (MessageMotionSettings.enabled.value) "On" else "Off",
            onClick = onOpenMsgMotion,
        )
    }

    // v190 (H): App font + Emoji + Message translation moved here from
    // General — same rows, same stores/keys, only the location changed.
    SettingsGroup(Lang.t("Font & Emoji")) {
        ActionRow(Icons.Filled.TextFields, CAT_GENERAL, Lang.t("App font"), Lang.f("Current: %s  ·  preview, pick or upload .ttf/.otf", FontStore.appFont)) { onOpenFont() }
        ActionRow(Icons.Filled.EmojiEmotions, CAT_GENERAL, Lang.t("Emoji"), Lang.f("Current: %s  ·  download & apply emoji style", EmojiStore.selected)) { onOpenEmoji() }
    }

    SettingsGroup(Lang.t("Message translation")) {
        Text(Lang.t("Double-tap any message in a chat to translate it. Pick how it works:"),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 4.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("off" to "Off", "manual" to "Double-tap", "auto" to "Auto (all)").forEach { (k, lbl) ->
                FilterChip(selected = TranslateStore.mode == k, onClick = { TranslateStore.chooseMode(k) }, label = { Text(Lang.t(lbl)) })
            }
        }
        var tlang by remember { mutableStateOf(TranslateStore.lang) }
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(tlang, { tlang = it }, label = { Text(Lang.t("Translate to")) }, singleLine = true,
            placeholder = { Text(Lang.t("e.g. English, Hindi, Roman Hindi, Bangla")) }, shape = uiShapeFor(14), modifier = Modifier.fillMaxWidth())
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            FilledTonalButton(onClick = { TranslateStore.chooseLang(tlang.trim().ifBlank { "English" }); AyxToast.show(ctx, Lang.t("Translate language saved"), Toast.LENGTH_SHORT) }) { Text(Lang.t("Save")) }
        }
    }

    SettingsGroup(Lang.t("Icons")) {
        UiNavRow(
            icon = Icons.Filled.Category,
            tint = Color(0xFF82AAFF),
            title = Lang.t("Icon Style"),
            desc = Lang.t("Icons across chats, composer and menus"),
            value = IconPackRegistry.nameOf(IconStyleSettings.style.value),
            onClick = onOpenIconStyle,
        )
    }

    // v299: App Icon picker — the v298 picker lived in the orphaned
    // AyxAppearanceScreen (never called), so it never appeared in the app.
    // Now reachable here, right after the in-app icon style.
    SettingsGroup(Lang.t("App Icon")) {
        AppIconPicker()
    }

    SettingsGroup(Lang.t("Status")) {
        Text(
            Lang.t("Status style"),
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.padding(top = 4.dp),
        )
        Text(
            Lang.t("Progress bar shown on top of the status viewer"),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        StatusStyleGrid()
        Text(
            Lang.t("Voice note style"),
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.padding(top = 14.dp),
        )
        Text(
            Lang.t("Progress line shown in voice message bubbles"),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        VoiceNoteStyleGrid()
    }

    // Settings → Appearance → Navi button (style selector + fluid elastic pill animation + Glass support)
    SettingsGroup(Lang.t("Navi button")) {
        Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
            Text(
                Lang.t("Nav bar style"),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                Lang.t("Choose Fluid capsule, Liquid Glass, or Round bar — Glass works in every mode."),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 2.dp, bottom = 8.dp),
            )
            val uiNavStyle by AyxUiPrefs.navStyle
            val navLocked = AyxUiPrefs.deviceLockedToDefault.value
            val glassOk = AyxNaviSettings.glassSupported()
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = uiNavStyle == "default" || navLocked,
                    onClick = {
                        AyxUiPrefs.setNavStyle("default")
                        AyxNaviSettings.setNavAnimStyle("fluid")
                    },
                    label = { Text(Lang.t("New (Fluid)")) },
                )
                FilterChip(
                    selected = !navLocked && uiNavStyle == "glass",
                    enabled = !navLocked && glassOk,
                    onClick = {
                        AyxUiPrefs.setNavStyle("glass")
                        if (glassOk) AyxNaviSettings.setLiquidGlass(true)
                    },
                    label = { Text(Lang.t("Glass")) },
                )
                FilterChip(
                    selected = !navLocked && uiNavStyle == "round",
                    enabled = !navLocked,
                    onClick = { AyxUiPrefs.setNavStyle("round") },
                    label = { Text(Lang.t("Round")) },
                )
            }
        }
        UiDivider()
        Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
            Text(
                Lang.t("Pill animation"),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                Lang.t("Fluid stretches smoothly between tabs and works with both Normal and Glass modes."),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 2.dp, bottom = 8.dp),
            )
            val animMode by AyxNaviSettings.navAnimStyle
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = animMode == "fluid",
                    onClick = { AyxNaviSettings.setNavAnimStyle("fluid") },
                    label = { Text(Lang.t("Fluid (New)")) },
                )
                FilterChip(
                    selected = animMode == "default",
                    onClick = { AyxNaviSettings.setNavAnimStyle("default") },
                    label = { Text(Lang.t("Default")) },
                )
            }
        }
        UiDivider()
        UiToggleRow(
            icon = Icons.Filled.Group,
            tint = Color(0xFF4DD0C4),
            title = Lang.t("Group tab"),
            desc = Lang.t("Navigation bar me alag Group tab — sirf group chats. OFF = show nahi hoga"),
            checked = AyxNaviSettings.showGroupTab.value,
            onChange = { AyxNaviSettings.setShowGroupTab(it) },
        )
        UiDivider()
        UiToggleRow(
            icon = Icons.Filled.Groups,
            tint = Color(0xFF82AAFF),
            title = Lang.t("Community tab"),
            desc = Lang.t("Navigation bar me alag Community tab — sirf communities. OFF = show nahi hoga"),
            checked = AyxNaviSettings.showCommunityTab.value,
            onChange = { AyxNaviSettings.setShowCommunityTab(it) },
        )
        UiDivider()
        val navMotion by AyxNaviSettings.scrollMotion
        UiToggleRow(
            icon = Icons.Filled.MotionPhotosOn,
            tint = Color(0xFFE88BD0),
            title = Lang.t("Scroll compact & motion blur"),
            desc = Lang.t("Navi bar and header subtly shrink with motion blur while scrolling."),
            checked = navMotion,
            onChange = { AyxNaviSettings.setScrollMotion(it) },
        )
    }

    // Header settings positioned directly below Navi button as ordered
    SettingsGroup(Lang.t("Header")) {
        UiToggleRow(
            icon = Icons.Filled.BlurOn,
            tint = Color(0xFF82AAFF),
            title = Lang.t("Floating glass header"),
            desc = Lang.t("Profile picture, search pill and settings buttons float cleanly on top."),
            checked = AyxHeaderSettings.floating.value,
            onChange = { AyxHeaderSettings.setFloating(it) },
        )
        UiDivider()
        UiToggleRow(
            icon = Icons.Filled.BlurOn,
            tint = Color(0xFF82AAFF),
            title = Lang.t("Rounded header pill"),
            desc = Lang.t("Dark glass pill behind the avatar, title and menu in chats."),
            checked = ChatStyle.headerPillEnabled.value,
            onChange = { ChatStyle.setHeaderPillEnabled(it) },
        )

    }

}


// Settings → Appearance → Style Blur. Three INDEPENDENT blur strengths,
// each with a real live preview rendered by the production glass/edge
// blur functions over sample content (separate backdrop state per
// preview, never the live app backdrop, no network/real data).
@Composable
internal fun StyleBlurSettingsPage() {
    val navState = rememberAyxChromeBackdropState()
    val roundedState = rememberAyxChromeBackdropState()
    val homeHeaderState = rememberAyxChromeBackdropState()
    val chatHeaderState = rememberAyxChromeBackdropState()
    DisposableEffect(navState, roundedState, homeHeaderState, chatHeaderState) {
        onDispose {
            navState.clear()
            roundedState.clear()
            homeHeaderState.clear()
            chatHeaderState.clear()
        }
    }

    SettingsGroup(Lang.t("Rounded Box Blur")) {
        StyleBlurRoundedPreview(roundedState)
        StyleBlurStrengthSlider(
            value = if (AyxNaviSettings.liquidGlass.value)
                minOf(ChatStyle.roundedBoxBlurDp.value, 10)
            else ChatStyle.roundedBoxBlurDp.value,
            onSelect = { ChatStyle.setRoundedBoxBlurDp(it) },
            maxDp = if (AyxNaviSettings.liquidGlass.value) 10 else 50,
        )
    }

    SettingsGroup(Lang.t("Header Background Blur")) {
        StyleBlurHeaderPreview(homeHeaderState, chat = false)
        Spacer(Modifier.height(10.dp))
        StyleBlurHeaderPreview(chatHeaderState, chat = true)
        // Glass mode me header blur sirf 10dp tak — slider bhi
        // wahi rukega, upar nahi jayega (user order).
        StyleBlurStrengthSlider(
            value = if (AyxNaviSettings.liquidGlass.value)
                minOf(ChatStyle.headerBackgroundBlurDp.value, 10)
            else ChatStyle.headerBackgroundBlurDp.value,
            onSelect = { ChatStyle.setHeaderBackgroundBlurDp(it) },
            maxDp = if (AyxNaviSettings.liquidGlass.value) 10 else 50,
        )
    }

    SettingsGroup(Lang.t("Defaults")) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            FilledTonalButton(onClick = { ChatStyle.resetStyleBlur() }) {
                Text(Lang.t("Reset blur settings to defaults"))
            }
        }
    }
}


/** Value label + strength slider (Off, 5..50dp) for one setting. */
@Composable
private fun StyleBlurStrengthSlider(value: Int, onSelect: (Int) -> Unit, maxDp: Int = 50) {
    val steps = ChatStyle.styleBlurSteps.filter { it <= maxDp }
    Text(
        if (value <= 0) Lang.t("Off") else Lang.f("%sdp", value),
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
        textAlign = TextAlign.Center,
    )
    // Slider over the strength steps — dragging it updates the
    // value (and preview) live.
    val stepIndex = steps.indexOf(value).coerceAtLeast(0)
    Slider(
        value = stepIndex.toFloat(),
        onValueChange = { idx ->
            steps.getOrNull(kotlin.math.round(idx).toInt().coerceIn(0, steps.lastIndex))
                ?.let { onSelect(it) }
        },
        valueRange = 0f..steps.lastIndex.toFloat(),
        steps = (steps.size - 2).coerceAtLeast(0),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
    )
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
        Text(Lang.t("Off"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        Text(Lang.f("%sdp", maxDp), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}


/** Patterned sample content so blur strength differences are visible. */
@Composable
private fun StyleBlurSampleRows(count: Int = 6, topPadding: androidx.compose.ui.unit.Dp = 8.dp) {
    val accents = listOf(
        Color(0xFF4DD0C4), Color(0xFF82AAFF), Color(0xFFFF7EB6),
        Color(0xFFFFB26B), Color(0xFF4DD07A), Color(0xFFB69DF8),
    )
    Column(
        Modifier.fillMaxSize().padding(start = 14.dp, end = 14.dp, top = topPadding, bottom = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        accents.take(count).forEachIndexed { i, accent ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(34.dp).clip(CircleShape).background(accent))
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        Lang.f("Sample chat %s · blur preview text", i + 1),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        Lang.f("Message preview line %s — sharp outside, frosted inside", i + 1),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    Lang.f("9:0%s", i),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}



/** Small zone label inside a Style Blur preview so it is clear where
 * the blur is and where content stays sharp. Drawn sharp, on top. */
@Composable
private fun StyleBlurZoneLabel(text: String, modifier: Modifier = Modifier) {
    Box(
        modifier.clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.88f))
            .padding(horizontal = 8.dp, vertical = 3.dp),
    ) {
        Text(text, style = MaterialTheme.typography.labelSmall, color = Color.White, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}


/** Live navigation preview: real capsule + original mirrored edge blur
 * anchored on the label text centre. */
@Composable
private fun StyleBlurNavPreview(state: AyxChromeBackdropState) {
    val bg = MaterialTheme.colorScheme.background
    Box(
        Modifier.fillMaxWidth().padding(top = 10.dp).height(176.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(bg),
    ) {
        Box(
            Modifier.fillMaxSize().ayxEdgeBlurs(
                topStripHeight = 0.dp,
                topEnabled = false,
                topMaxRadius = 0.dp,
                bottomStripHeight = 98.dp,
                // Capsule bottom padding 12dp; label text center is
                // 31.5dp above the preview bottom (see AyxHeader).
                bottomCenterFromBottom = 31.5.dp,
                bottomEnabled = ChatStyle.navigationBlurDp.value > 0,
                bottomMaxRadius = ayxNavigationBlurRadiusDp(),
                backdropState = state,
                backdropCaptureEnabled = ChatStyle.navigationBlurDp.value > 0,
                backdropBackground = bg,
            ),
        ) {
            StyleBlurSampleRows(count = 2, topPadding = 12.dp)
        }
        StyleBlurZoneLabel(Lang.t("Sharp here"), Modifier.align(Alignment.TopStart).padding(start = 10.dp, top = 8.dp))
        StyleBlurZoneLabel(Lang.t("Blur here"), Modifier.align(Alignment.BottomStart).padding(start = 10.dp, bottom = 8.dp))
        Box(Modifier.align(Alignment.BottomCenter).padding(bottom = 12.dp)) {
            CompositionLocalProvider(LocalAyxChromeBackdrop provides state) {
                AyxFloatingNaviBar(
                    chatsPage = 0,
                    selectedTab = 0,
                    onSelectPage = {},
                    onOpenSettings = {},
                    onStatusLongPress = {},
                    compactProgress = { 0f },
                )
            }
        }
    }
}


/** Live rounded-box preview: Home pill + chat username pill, clear surround. */
@Composable
private fun StyleBlurRoundedPreview(state: AyxChromeBackdropState) {
    val bg = MaterialTheme.colorScheme.background
    Box(
        Modifier.fillMaxWidth().padding(top = 10.dp).height(176.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(bg),
    ) {
        Box(
            Modifier.fillMaxSize().ayxEdgeBlurs(
                topStripHeight = 0.dp,
                topEnabled = false,
                topMaxRadius = 0.dp,
                bottomStripHeight = 0.dp,
                bottomEnabled = false,
                bottomMaxRadius = 0.dp,
                backdropState = state,
                // Capture only: no full-width edge blur in this preview,
                // so the surround stays clear and only the boxes frost.
                backdropCaptureEnabled = ChatStyle.roundedBoxBlurDp.value > 0 ||
                    AyxNaviSettings.liquidGlass.value,
                backdropBackground = bg,
            ),
        ) {
            // Text header pills ke PEECHE/upar se shuru: pehle rows
            // 128dp niche thi, pills khali bg par the — slider badalne
            // par preview me kuch dikhta hi nahi tha.
            StyleBlurSampleRows(count = 4, topPadding = 10.dp)
        }
        StyleBlurZoneLabel(Lang.t("Blur here"), Modifier.align(Alignment.TopEnd).padding(end = 10.dp, top = 56.dp))
        StyleBlurZoneLabel(Lang.t("Sharp here"), Modifier.align(Alignment.BottomEnd).padding(end = 10.dp, bottom = 8.dp))
        CompositionLocalProvider(LocalAyxChromeBackdrop provides state) {
            Column(
                Modifier.fillMaxSize().padding(horizontal = 10.dp, vertical = 8.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(44.dp).clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(Lang.t("A"), color = Color.White, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.width(8.dp))
                    AyxGlassPill(Modifier.weight(1f), headerGate = false, blurOverrideDp = ChatStyle.roundedBoxBlurDp.value) {
                        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                            Text(APP_NAME, fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                    AyxGlassCircle(onClick = {}, headerGate = false, blurOverrideDp = ChatStyle.roundedBoxBlurDp.value) { AyxIcon(Icons.Filled.Search, "search") }
                }
                Spacer(Modifier.height(16.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AyxGlassCircle(onClick = {}, headerGate = false, blurOverrideDp = ChatStyle.roundedBoxBlurDp.value) {
                        AyxIcon(Icons.AutoMirrored.Filled.ArrowBack, "back")
                    }
                    Spacer(Modifier.width(8.dp))
                    Row(
                        Modifier.weight(1f).height(44.dp)
                            .ayxGlass(RoundedCornerShape(24.dp), headerGate = false, blurOverrideDp = ChatStyle.roundedBoxBlurDp.value)
                            .padding(horizontal = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            Modifier.size(38.dp).clip(CircleShape)
                                .background(Color(0xFF4DD0C4)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(Lang.t("R"), color = Color.White, fontWeight = FontWeight.Bold)
                        }
                        Spacer(Modifier.width(8.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                Lang.t("Raju"),
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                            )
                            Text(
                                Lang.t("online"),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                            )
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                    AyxGlassCircle(onClick = {}, headerGate = false, blurOverrideDp = ChatStyle.roundedBoxBlurDp.value) { AyxIcon(Icons.Filled.MoreVert, "menu") }
                }
            }
        }
    }
}


/** Live header-background preview: reuses the REAL header geometry
 * and the original edge-blur strip, anchored on the pill text centre
 * (home top+30, chat top+35, strip 78dp like the real screen).
 * Sample rows start below the pill and run behind the chrome,
 * exactly like the real list. */
@Composable
private fun StyleBlurHeaderPreview(state: AyxChromeBackdropState, chat: Boolean) {
    val bg = MaterialTheme.colorScheme.background
    Box(
        Modifier.fillMaxWidth().padding(top = 10.dp).height(176.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(bg),
    ) {
        Box(
            Modifier.fillMaxSize().ayxEdgeBlurs(
                topStripHeight = 78.dp,
                topCenterFromTop = if (chat) 35.dp else 30.dp,
                topEnabled = ChatStyle.headerBackgroundBlurDp.value > 0,
                topMaxRadius = ayxHeaderBackgroundBlurRadiusDp(),
                bottomStripHeight = 0.dp,
                bottomEnabled = false,
                bottomMaxRadius = 0.dp,
                backdropState = state,
                // Header preview isolate: capture/blur only from header setting.
                backdropCaptureEnabled = ChatStyle.headerBackgroundBlurDp.value > 0 ||
                    AyxNaviSettings.liquidGlass.value,
                backdropBackground = bg,
            ),
        ) {
            // Text strip/header ke peeche upar se: pehle 72dp niche
            // shuru hota tha, blur strip khali bg par tha.
            StyleBlurSampleRows(count = 4, topPadding = 10.dp)
        }
        StyleBlurZoneLabel(Lang.t("Blur here"), Modifier.align(Alignment.TopStart).padding(start = 10.dp, top = 56.dp))
        StyleBlurZoneLabel(Lang.t("Sharp here"), Modifier.align(Alignment.BottomStart).padding(start = 10.dp, bottom = 8.dp))
        CompositionLocalProvider(LocalAyxChromeBackdrop provides state) {
            if (chat) {
                // ChatDetail header geometry verbatim (minus status inset).
                Box(Modifier.fillMaxWidth().padding(start = 4.dp, end = 8.dp, top = 8.dp, bottom = 6.dp)) {
                    Row(Modifier.padding(start = 2.dp, end = 2.dp, top = 5.dp, bottom = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                        AyxGlassCircle(onClick = {}, blurOverrideDp = ChatStyle.headerBackgroundBlurDp.value) {
                            AyxIcon(Icons.AutoMirrored.Filled.ArrowBack, "back")
                        }
                        Spacer(Modifier.width(8.dp))
                        Row(
                            Modifier.weight(1f).height(44.dp)
                                .ayxGlass(RoundedCornerShape(24.dp), blurOverrideDp = ChatStyle.headerBackgroundBlurDp.value)
                                .padding(horizontal = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                Modifier.size(38.dp).clip(CircleShape)
                                    .background(Color(0xFF4DD0C4)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(Lang.t("R"), color = Color.White, fontWeight = FontWeight.Bold)
                            }
                            Spacer(Modifier.width(8.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    Lang.t("Raju"),
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                )
                                Text(
                                    Lang.t("online"),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                )
                            }
                        }
                        Spacer(Modifier.width(8.dp))
                        AyxGlassCircle(onClick = {}, blurOverrideDp = ChatStyle.headerBackgroundBlurDp.value) { AyxIcon(Icons.Filled.MoreVert, "menu") }
                    }
                }
            } else {
                // The real Home header composable, same geometry/spacing.
                AyxFloatingHeader(
                    applyInsets = false,
                    blurOverrideDp = ChatStyle.headerBackgroundBlurDp.value,
                    leading = {
                        Box(
                            Modifier.size(44.dp).clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(Lang.t("A"), color = Color.White, fontWeight = FontWeight.Bold)
                        }
                    },
                    center = {
                        Text(APP_NAME, fontWeight = FontWeight.Bold, maxLines = 1)
                    },
                    trailing = {
                        AyxGlassCircle(onClick = {}, blurOverrideDp = ChatStyle.headerBackgroundBlurDp.value) { AyxIcon(Icons.Filled.Search, "search") }
                    },
                )
            }
        }
    }
}
