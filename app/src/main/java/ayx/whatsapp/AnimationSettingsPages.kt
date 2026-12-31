package ayx.whatsapp

import ayx.whatsapp.core.ayxPress
import ayx.whatsapp.ui.BlurElement
import ayx.whatsapp.ui.AnimCategory
import ayx.whatsapp.ui.AnimationStyle
import ayx.whatsapp.ui.UiAnimationSettings
import ayx.whatsapp.ui.ayxDialogAlpha
import ayx.whatsapp.ui.ayxTransitionFor
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.runtime.key
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.snap
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Animation
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.BlurLinear
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.FormatShapes
import androidx.compose.material.icons.filled.Gesture
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.BlurOn
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.MotionPhotosOn
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.ViewCarousel
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Mic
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.Icon
import kotlinx.coroutines.delay


// Settings → Blur & Animation → Animation Style: alag screen (dialog
// nahi, owner 2026-12-17) — style select karte hi upar live preview
// me wahi animation chalti hai, select bhi wahi se hota hai.
@Composable
internal fun AnimationStyleSettingsPage() {
    val animStyle by UiAnimationSettings.animationStyle
    var previewTick by remember { mutableIntStateOf(0) }
    var autoLoop by remember { mutableStateOf(true) }
    var selectedCategory by remember { mutableStateOf(AnimCategory.ALL) }
    val filteredStyles = remember(selectedCategory) {
        if (selectedCategory == AnimCategory.ALL) AnimationStyle.entries
        else AnimationStyle.entries.filter { it.category == selectedCategory }
    }
    LaunchedEffect(autoLoop, animStyle) {
        if (!autoLoop || animStyle == AnimationStyle.NONE) return@LaunchedEffect
        while (true) {
            delay(1750L)
            previewTick++
        }
    }
    SettingsGroup(Lang.t("Live Preview")) {
        Column(Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
            Box(
                Modifier.fillMaxWidth().height(236.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
            ) {
                AnimatedContent(
                    targetState = previewTick,
                    transitionSpec = {
                        val back = targetState % 2 == 0
                        ayxTransitionFor(animStyle, backwards = back)
                            .using(SizeTransform(clip = true) { _, _ -> androidx.compose.animation.core.snap() })
                    },
                    label = "animStylePreview",
                ) { tick ->
                    val first = tick % 2 == 0
                    val accent = if (first) AYX_GREEN else Color(0xFF7CA4FF)
                    Column(
                        Modifier.fillMaxSize()
                            .background(if (first) MaterialTheme.colorScheme.surfaceContainerHighest else MaterialTheme.colorScheme.surfaceContainerHigh)
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            Modifier.fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f))
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                Modifier.size(34.dp).clip(CircleShape).background(accent),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(if (first) Lang.t("A") else Lang.t("B"), color = Color.White, fontWeight = FontWeight.Bold)
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    if (first) Lang.t("Chats") else Lang.t("Settings"),
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                )
                                Text(
                                    animStyle.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                )
                            }
                            Surface(shape = CircleShape, color = accent.copy(alpha = 0.16f)) {
                                Text(
                                    if (animStyle.durationMs == 0) "0ms" else "${animStyle.durationMs}ms",
                                    color = accent,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                )
                            }
                        }
                        if (first) {
                            Box(Modifier.fillMaxWidth(0.72f).height(26.dp).clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)))
                            Box(Modifier.align(Alignment.End).fillMaxWidth(0.56f).height(26.dp).clip(RoundedCornerShape(14.dp)).background(accent.copy(alpha = 0.30f)))
                            Box(Modifier.fillMaxWidth(0.64f).height(26.dp).clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)))
                        } else {
                            repeat(3) { i ->
                                Row(
                                    Modifier.fillMaxWidth().height(26.dp).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)).padding(horizontal = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Box(Modifier.size(12.dp).clip(CircleShape).background(accent.copy(alpha = 0.55f + i * 0.15f)))
                                    Spacer(Modifier.width(8.dp))
                                    Box(Modifier.fillMaxWidth(0.55f - i * 0.08f).height(8.dp).clip(RoundedCornerShape(4.dp)).background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.20f)))
                                }
                            }
                        }
                        Spacer(Modifier.weight(1f))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Box(
                                Modifier.weight(1f).height(34.dp).clip(RoundedCornerShape(17.dp))
                                    .background(accent),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    if (first) Lang.t("Forward ->") else Lang.t("<- Back"),
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(17.dp),
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f),
                            ) {
                                Text(
                                    animStyle.feel,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    style = MaterialTheme.typography.labelMedium,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                )
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (autoLoop) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f) else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f),
                    modifier = Modifier.clip(RoundedCornerShape(16.dp)).clickable { autoLoop = !autoLoop },
                ) {
                    Text(
                        if (autoLoop) Lang.t("Auto-loop: ON") else Lang.t("Auto-loop: OFF"),
                        color = if (autoLoop) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    )
                }
                TextButton(onClick = { previewTick++ }) { Text(Lang.t("Replay preview")) }
            }
        }
    }
    LazyRow(
        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(AnimCategory.entries) { cat ->
            val sel = selectedCategory == cat
            val count = if (cat == AnimCategory.ALL) AnimationStyle.entries.size
            else AnimationStyle.entries.count { it.category == cat }
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)),
                modifier = Modifier.clip(RoundedCornerShape(18.dp)).clickable { selectedCategory = cat },
            ) {
                Text(
                    "${cat.label} ($count)",
                    color = if (sel) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                )
            }
        }
    }
    SettingsGroup(Lang.t("Animation Style (${filteredStyles.size} presets)")) {
        filteredStyles.forEachIndexed { idx, style ->
            if (idx > 0) UiDivider()
            val selected = animStyle == style
            Row(
                Modifier.fillMaxWidth().clip(uiShapeFor(14))
                    .background(if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.10f) else Color.Transparent)
                    .clickable {
                        UiAnimationSettings.setAnimationStyle(style)
                        previewTick++
                    }
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioButton(
                    selected = selected,
                    onClick = {
                        UiAnimationSettings.setAnimationStyle(style)
                        previewTick++
                    },
                )
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(style.label, style = MaterialTheme.typography.bodyLarge, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f),
                        ) {
                            Text(
                                if (style.durationMs == 0) "0ms" else "${style.durationMs}ms · ${style.feel}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                    Text(style.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (selected) {
                    AyxIcon(Icons.Filled.Check, "selected", tint = AYX_GREEN, modifier = Modifier.size(20.dp))
                }
            }
        }
    }
}


// Settings → Appearance → Blur & Animation (opened from the Appearance
// page). Everything below moved verbatim from the Appearance page — same
// UiAnimationSettings prefs keys, same chooser dialogs, no behavior change.
@Composable
internal fun BlurAnimationSettingsPage(onOpenAnimStyle: () -> Unit = {}) {
    val blurEnabled by UiAnimationSettings.materialBlurEnabled
    val blurElements by UiAnimationSettings.blurElements
    val animStyle by UiAnimationSettings.animationStyle
    val motionBlur by UiAnimationSettings.motionBlurEnabled
    val scrollAnim by UiAnimationSettings.scrollAnimationEnabled
    var showElementsDialog by remember { mutableStateOf(false) }
    SettingsGroup(Lang.t("Blur")) {
        UiToggleRow(
            icon = Icons.Filled.BlurOn,
            tint = Color(0xFF8B7CFF),
            title = Lang.t("Material Blur Effects"),
            desc = Lang.t("Apply a background blur effect to navigation and menus"),
            checked = blurEnabled,
            onChange = { UiAnimationSettings.setMaterialBlur(it) },
        )
        UiDivider()
        UiNavRow(
            icon = Icons.Filled.Layers,
            tint = Color(0xFF6EC3E8),
            title = Lang.t("Elements to have blur effect"),
            desc = Lang.t("Choose which UI elements use the blur effect"),
            value = if (blurElements.isEmpty()) "None"
            else blurElements.sortedBy { it.ordinal }.joinToString(", ") { it.label },
            onClick = { showElementsDialog = true },
        )
    }
    SettingsGroup(Lang.t("Animation")) {
        UiNavRow(
            icon = Icons.Filled.SwapHoriz,
            tint = Color(0xFF4DD0C4),
            title = Lang.t("Animation Style"),
            desc = animStyle.subtitle,
            value = animStyle.label,
            onClick = onOpenAnimStyle,
        )
        UiDivider()
        UiToggleRow(
            icon = Icons.Filled.MotionPhotosOn,
            tint = Color(0xFFE88BD0),
            title = Lang.t("Motion Blur in Animation"),
            desc = Lang.t("Apply dynamic motion blur during zoom page transitions"),
            checked = motionBlur,
            onChange = { UiAnimationSettings.setMotionBlur(it) },
        )
        UiDivider()
        UiToggleRow(
            icon = Icons.Filled.ViewCarousel,
            tint = Color(0xFF6EA8FF),
            title = Lang.t("Scroll Animation"),
            desc = Lang.t("Fade-in animation for list items as you scroll"),
            checked = scrollAnim,
            onChange = { UiAnimationSettings.setScrollAnimation(it) },
        )
    }

    if (showElementsDialog) {
        var draft by remember { mutableStateOf(blurElements) }
        AlertDialog(tonalElevation = 0.dp, 
            onDismissRequest = { showElementsDialog = false },
            containerColor = dialogBg().copy(alpha = ayxDialogAlpha()),
            titleContentColor = MaterialTheme.colorScheme.onSurface,
            textContentColor = MaterialTheme.colorScheme.onSurface,
            title = { Text(Lang.t("Elements to have blur effect")) },
            text = {
                Column {
                    BlurElement.entries.forEach { element ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    draft = if (draft.contains(element)) draft - element
                                    else draft + element
                                }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(
                                checked = draft.contains(element),
                                onCheckedChange = {
                                    draft = if (it) draft + element else draft - element
                                },
                            )
                            Text(element.label, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    BlurElement.entries.forEach { element ->
                        val want = draft.contains(element)
                        val has = UiAnimationSettings.blurElements.value.contains(element)
                        if (want != has) UiAnimationSettings.toggleBlurElement(element)
                    }
                    showElementsDialog = false
                }) { Text(Lang.t("Done")) }
            },
            dismissButton = {
                TextButton(onClick = { showElementsDialog = false }) { Text(Lang.t("Cancel")) }
            },
        )
    }

}


// Representative icons shown as the live preview strip on the Icon Style
// page: (Material vector, AyX slot name) pairs. A pack card renders the
// pack's own glyph for each slot it covers; slots the pack doesn't cover
// show the Material vector even in the preview (no fake coverage).
private val ICON_STYLE_PREVIEW: List<Pair<androidx.compose.ui.graphics.vector.ImageVector, String>> = listOf(
    Icons.AutoMirrored.Filled.ArrowBack to "back",
    Icons.AutoMirrored.Filled.Reply to "reply",
    Icons.AutoMirrored.Filled.ArrowForward to "forward",
    Icons.Filled.DoneAll to "seen",
    Icons.Filled.Mic to "mic",
    Icons.Filled.AttachFile to "attach",
    Icons.Filled.Delete to "delete",
)


// Settings → Appearance → Icon Style (opened from the Appearance page).
// One card per style — Default plus every pack in IconPackRegistry — each
// with a preview strip of its REAL icons; tapping a card writes straight
// into IconStyleSettings, so the whole app (and this page's own chrome)
// re-renders in the picked style immediately.
@Composable
internal fun IconStyleSettingsPage() {
    val cur by IconStyleSettings.style
    SettingsGroup(Lang.t("Icon style")) {
        Column(Modifier.padding(vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            IconStyleCard(
                styleId = IconStyleSettings.DEFAULT,
                name = "Default",
                desc = Lang.t("The app's original Material icons"),
                selected = cur == IconStyleSettings.DEFAULT,
                onClick = { IconStyleSettings.setStyle(IconStyleSettings.DEFAULT) },
            )
            IconPackRegistry.styles.forEach { pack ->
                IconStyleCard(
                    styleId = pack.id,
                    name = pack.displayName,
                    desc = Lang.f("%s · %s icons themed · pack by %s", pack.description, pack.glyphs.size, pack.author),
                    selected = cur == pack.id,
                    onClick = { IconStyleSettings.setStyle(pack.id) },
                )
            }
        }
    }
    Text(
        Lang.t("Every pack covers a different set of icons. Icons a pack doesn't cover keep their original Material look in that style."),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 6.dp, top = 2.dp),
    )
}


@Composable
private fun IconStyleCard(styleId: Int, name: String, desc: String, selected: Boolean, onClick: () -> Unit) {
    val tint = MaterialTheme.colorScheme.onSurface
    StyledSurface(
        onClick = onClick,
        shape = uiShapeFor(16),
        color = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.38f),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                if (selected) {
                    Box(
                        Modifier.size(26.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary),
                        contentAlignment = Alignment.Center,
                    ) {
                        AyxIcon(Icons.Filled.Check, "Selected", tint = Color.White, modifier = Modifier.size(16.dp))
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
            Text(Lang.t(desc), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(12.dp))
            // Preview strip — this card always shows ITS OWN style: a pack
            // card renders the pack's actual glyphs for the slots it
            // covers (slots it doesn't cover show the Material vector,
            // exactly like in the app), and the Default card renders raw
            // Material icons (bypassing AyxIcon on purpose, so an active
            // pack style can't leak into it).
            val pack = IconPackRegistry.pack(styleId)
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                ICON_STYLE_PREVIEW.forEach { (vector, slot) ->
                    if (pack != null && PackGlyphStore.bitmap(pack, slot) != null) {
                        PackGlyph(pack, slot, null, modifier = Modifier.size(24.dp), tint = tint)
                    } else {
                        Icon(vector, null, tint = tint, modifier = Modifier.size(24.dp))
                    }
                }
            }
        }
    }
}


private class TextAnimSelSpec(

    val title: String,

    val options: List<String>,

    val current: Int,

    val apply: (Int) -> Unit,
)


// Settings → Appearance → Text Animation (opened from the Appearance page).
// Every row writes straight into TextAnimSettings, so changes apply live to
// the chat composer and to the preview above.
@Composable
internal fun TextAnimationSettings() {
    val cfg = TextAnimSettings
    val enabled by cfg.enabled
    val speed by cfg.speed
    val curve by cfg.curve
    val blur by cfg.blur
    val slide by cfg.slide
    val scaleA by cfg.scale
    val rotateA by cfg.rotate
    val delFade by cfg.deleteFade
    // v213: delScatter removed — scatter effect deleted.
    val style by cfg.burstStyle
    val amount by cfg.burstAmount
    val sendBurst by cfg.sendBurst
    val cursor by cfg.cursor
    val pace by cfg.cursorPace
    val blink by cfg.blink
    val liquidCursor by cfg.liquidCursor
    val liquidSelection by cfg.liquidSelection
    val shape by cfg.cursorShape
    val ccolor by cfg.cursorColor
    val trail by cfg.cursorTrail
    val haptic by cfg.haptic
    var openSel by remember { mutableStateOf<String?>(null) }

    SettingsGroup(Lang.t("Preview")) {
        Column(Modifier.padding(vertical = 8.dp)) {
            TextAnimPreview()
        }
    }
    SettingsGroup(Lang.t("Text animation")) {
        UiToggleRow(
            icon = Icons.Filled.Animation, tint = Color(0xFF82AAFF),
            title = Lang.t("Text animation"),
            desc = Lang.t("Animate typing, deleting and the cursor in the message box"),
            checked = enabled, onChange = { cfg.setEnabled(it) },
        )
    }
    SettingsGroup(Lang.t("Appearance")) {
        UiNavRow(
            icon = Icons.Filled.Speed, tint = Color(0xFF4DD0C4),
            title = Lang.t("Speed"), desc = Lang.t("How fast new letters animate in"),
            value = cfg.SPEED_LABELS[speed], onClick = { openSel = "speed" },
        )
        UiDivider()
        UiNavRow(
            icon = Icons.Filled.Timeline, tint = Color(0xFF82AAFF),
            title = Lang.t("Curve"), desc = Lang.t("Easing curve for letter animations"),
            value = cfg.CURVE_LABELS[curve], onClick = { openSel = "curve" },
        )
        UiDivider()
        UiToggleRow(
            icon = Icons.Filled.BlurOn, tint = Color(0xFF8B7CFF),
            title = Lang.t("From blur"), desc = Lang.t("Letters sharpen in from a blur"),
            checked = blur, onChange = { cfg.setBlur(it) },
        )
        UiDivider()
        UiToggleRow(
            icon = Icons.Filled.ArrowDownward, tint = Color(0xFF6EC3E8),
            title = Lang.t("Slide from above"), desc = Lang.t("Letters drop in from above"),
            checked = slide, onChange = { cfg.setSlide(it) },
        )
        UiDivider()
        UiToggleRow(
            icon = Icons.Filled.ZoomIn, tint = Color(0xFF4DD07A),
            title = Lang.t("Grow from a point"), desc = Lang.t("Letters scale up as they appear"),
            checked = scaleA, onChange = { cfg.setScale(it) },
        )
        UiDivider()
        UiToggleRow(
            icon = Icons.Filled.RotateRight, tint = Color(0xFFFFB26B),
            title = Lang.t("Rotate in"), desc = Lang.t("Letters rotate into place"),
            checked = rotateA, onChange = { cfg.setRotate(it) },
        )
    }
    SettingsGroup(Lang.t("Deletion")) {
        UiToggleRow(
            icon = Icons.Filled.VisibilityOff, tint = Color(0xFFB69DF8),
            title = Lang.t("Fade out"), desc = Lang.t("Deleted letters fade away as ghosts"),
            checked = delFade, onChange = { cfg.setDeleteFade(it) },
        )
        UiDivider()
        // v213: Scatter effect REMOVED per user order — too big/obtrusive, plain text only.
        UiToggleRow(
            icon = Icons.AutoMirrored.Filled.Send, tint = Color(0xFF4DD0C4),
            title = Lang.t("Burst into send button"), desc = Lang.t("On send, the text flies into the send button"),
            checked = sendBurst, onChange = { cfg.setSendBurst(it) },
        )
    }
    SettingsGroup(Lang.t("Cursor")) {
        UiToggleRow(
            icon = Icons.Filled.Gesture, tint = Color(0xFF82AAFF),
            title = Lang.t("Smooth cursor"), desc = Lang.t("The cursor glides instead of jumping"),
            checked = cursor, onChange = { cfg.setCursor(it) },
        )
        UiDivider()
        UiNavRow(
            icon = Icons.Filled.Speed, tint = Color(0xFF4DD0C4),
            title = Lang.t("Cursor speed"), desc = Lang.t("How fast the cursor glides"),
            value = cfg.PACE_LABELS[pace], onClick = { openSel = "pace" },
        )
        UiDivider()
        UiNavRow(
            icon = Icons.Filled.FormatShapes, tint = Color(0xFFFFB26B),
            title = Lang.t("Cursor shape"), desc = Lang.t("Shape of the typing cursor"),
            value = cfg.SHAPE_LABELS[shape], onClick = { openSel = "shape" },
        )
        UiDivider()
        UiNavRow(
            icon = Icons.Filled.Palette, tint = Color(0xFFFF7EB6),
            title = Lang.t("Cursor color"), desc = Lang.t("Color of the typing cursor"),
            value = cfg.COLOR_LABELS[ccolor], onClick = { openSel = "ccolor" },
        )
        UiDivider()
        UiToggleRow(
            icon = Icons.Filled.FlashOn, tint = Color(0xFFFFD54F),
            title = Lang.t("Soft blinking"), desc = Lang.t("Cursor gently fades in and out when idle"),
            checked = blink, onChange = { cfg.setBlink(it) },
        )
        UiDivider()
        UiToggleRow(
            icon = Icons.Filled.WaterDrop, tint = Color(0xFF4DD0E1),
            title = Lang.t("Liquid cursor"), desc = Lang.t("Cursor stretches while it moves"),
            checked = liquidCursor, onChange = { cfg.setLiquidCursor(it) },
        )
        UiDivider()
        UiToggleRow(
            icon = Icons.Filled.SelectAll, tint = Color(0xFF8B7CFF),
            title = Lang.t("Liquid selection"), desc = Lang.t("Animated highlight when selecting text"),
            checked = liquidSelection, onChange = { cfg.setLiquidSelection(it) },
        )
        UiDivider()
        UiToggleRow(
            icon = Icons.Filled.BlurLinear, tint = Color(0xFF6EC3E8),
            title = Lang.t("Cursor trail"), desc = Lang.t("Fading trail when the cursor jumps"),
            checked = trail, onChange = { cfg.setCursorTrail(it) },
        )
    }
    SettingsGroup(Lang.t("Feedback")) {
        UiToggleRow(
            icon = Icons.Filled.Vibration, tint = Color(0xFF4DD07A),
            title = Lang.t("Haptic feedback"), desc = Lang.t("Tiny vibration while typing"),
            checked = haptic, onChange = { cfg.setHaptic(it) },
        )
    }

    val spec: TextAnimSelSpec? = when (openSel) {
        "speed" -> TextAnimSelSpec("Speed", cfg.SPEED_LABELS, speed) { cfg.setSpeed(it) }
        "curve" -> TextAnimSelSpec("Curve", cfg.CURVE_LABELS, curve) { cfg.setCurve(it) }
        "style" -> TextAnimSelSpec("Scatter into", cfg.STYLE_LABELS, style) { cfg.setBurstStyle(it) }
        "amount" -> TextAnimSelSpec("Particle amount", cfg.AMOUNT_LABELS, amount) { cfg.setBurstAmount(it) }
        "pace" -> TextAnimSelSpec("Cursor speed", cfg.PACE_LABELS, pace) { cfg.setCursorPace(it) }
        "shape" -> TextAnimSelSpec("Cursor shape", cfg.SHAPE_LABELS, shape) { cfg.setCursorShape(it) }
        "ccolor" -> TextAnimSelSpec("Cursor color", cfg.COLOR_LABELS, ccolor) { cfg.setCursorColor(it) }
        else -> null
    }
    if (spec != null) {
        var draft by remember(openSel) { mutableStateOf(spec.current) }
        var search by remember(openSel) { mutableStateOf("") }
        val filtered = remember(spec.options, search) {
            val q = search.trim().lowercase()
            spec.options.mapIndexed { idx, lbl -> idx to lbl }
                .filter { q.isEmpty() || it.second.lowercase().contains(q) }
        }
        AlertDialog(tonalElevation = 0.dp,
            onDismissRequest = { openSel = null },
            containerColor = dialogBg().copy(alpha = ayxDialogAlpha()),
            titleContentColor = MaterialTheme.colorScheme.onSurface,
            textContentColor = MaterialTheme.colorScheme.onSurface,
            title = { Text(spec.title) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (spec.options.size > 10) {
                        OutlinedTextField(
                            value = search,
                            onValueChange = { search = it },
                            placeholder = { Text(Lang.t("Search styles…")) },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    androidx.compose.foundation.lazy.LazyColumn(
                        modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp),
                    ) {
                        items(filtered, key = { it.first }) { (i, lbl) ->
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        draft = i
                                        spec.apply(i) // live-updates preview immediately
                                    }
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                RadioButton(
                                    selected = draft == i,
                                    onClick = {
                                        draft = i
                                        spec.apply(i)
                                    },
                                )
                                Text(Lang.t(lbl), style = MaterialTheme.typography.bodyLarge)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    spec.apply(draft)
                    openSel = null
                }) { Text(Lang.t("Done")) }
            },
            dismissButton = {
                TextButton(onClick = { openSel = null }) { Text(Lang.t("Cancel")) }
            },
        )
    }
}


// Settings → Appearance → Message Motion (opened from the Appearance page).
// Groups mirror the feature's own layout: Incoming / My messages / Chat
// opening / Scrolling. Every row writes straight into MessageMotionSettings,
// so changes apply live to the chat and to the preview above.
@Composable
internal fun MessageMotionSettingsPage() {
    val cfg = MessageMotionSettings
    val enabled by cfg.enabled
    val inStyle by cfg.inStyle
    val inSpeed by cfg.inSpeed
    val outStyle by cfg.outStyle
    val outSpeed by cfg.outSpeed
    val cascade by cfg.cascade
    val scrollStyle by cfg.scrollStyle
    val scrollSpeed by cfg.scrollSpeed
    var openSel by remember { mutableStateOf<String?>(null) }

    SettingsGroup(Lang.t("Preview")) {
        Column(Modifier.padding(vertical = 8.dp)) {
            MessageMotionPreview()
        }
    }
    SettingsGroup(Lang.t("Message motion")) {
        UiToggleRow(
            icon = Icons.Filled.MotionPhotosOn, tint = Color(0xFFE88BD0),
            title = Lang.t("Message motion"),
            desc = Lang.t("Animate chat messages as they appear"),
            checked = enabled, onChange = { cfg.setEnabled(it) },
        )
    }
    SettingsGroup(Lang.t("Incoming")) {
        UiNavRow(
            icon = Icons.Filled.Animation, tint = Color(0xFF82AAFF),
            title = Lang.t("Effect"), desc = Lang.t("How messages from others appear"),
            value = cfg.STYLE_LABELS[inStyle], onClick = { openSel = "in_style" },
        )
        UiDivider()
        UiNavRow(
            icon = Icons.Filled.Speed, tint = Color(0xFF4DD0C4),
            title = Lang.t("Speed"), desc = Lang.t("Animation speed for incoming messages"),
            value = cfg.SPEED_LABELS[inSpeed], onClick = { openSel = "in_speed" },
        )
    }
    SettingsGroup(Lang.t("My messages")) {
        UiNavRow(
            icon = Icons.AutoMirrored.Filled.Send, tint = Color(0xFF4DD0C4),
            title = Lang.t("Effect"), desc = Lang.t("How your sent messages appear"),
            value = cfg.STYLE_LABELS[outStyle], onClick = { openSel = "out_style" },
        )
        UiDivider()
        UiNavRow(
            icon = Icons.Filled.Speed, tint = Color(0xFF6EA8FF),
            title = Lang.t("Speed"), desc = Lang.t("Animation speed for your messages"),
            value = cfg.SPEED_LABELS[outSpeed], onClick = { openSel = "out_speed" },
        )
    }
    SettingsGroup(Lang.t("Chat opening")) {
        UiToggleRow(
            icon = Icons.Filled.Layers, tint = Color(0xFF6EC3E8),
            title = Lang.t("Wave on open"),
            desc = Lang.t("Messages appear one by one from bottom to top"),
            checked = cascade, onChange = { cfg.setCascade(it) },
        )
    }
    SettingsGroup(Lang.t("Scrolling")) {
        UiNavRow(
            icon = Icons.Filled.SwapHoriz, tint = Color(0xFF4DD0C4),
            title = Lang.t("Effect"), desc = Lang.t("How messages appear while scrolling"),
            value = cfg.STYLE_LABELS[scrollStyle], onClick = { openSel = "scroll_style" },
        )
        UiDivider()
        UiNavRow(
            icon = Icons.Filled.Speed, tint = Color(0xFFFFB26B),
            title = Lang.t("Speed"), desc = Lang.t("Animation speed while scrolling"),
            value = cfg.SPEED_LABELS[scrollSpeed], onClick = { openSel = "scroll_speed" },
        )
    }
    Text(Lang.t("Voice messages keep their usual behavior."), style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 6.dp, top = 2.dp))

    val spec: TextAnimSelSpec? = when (openSel) {
        "in_style" -> TextAnimSelSpec("Incoming effect", cfg.STYLE_LABELS, inStyle) { cfg.setInStyle(it) }
        "in_speed" -> TextAnimSelSpec("Incoming speed", cfg.SPEED_LABELS, inSpeed) { cfg.setInSpeed(it) }
        "out_style" -> TextAnimSelSpec("My messages effect", cfg.STYLE_LABELS, outStyle) { cfg.setOutStyle(it) }
        "out_speed" -> TextAnimSelSpec("My messages speed", cfg.SPEED_LABELS, outSpeed) { cfg.setOutSpeed(it) }
        "scroll_style" -> TextAnimSelSpec("Scrolling effect", cfg.STYLE_LABELS, scrollStyle) { cfg.setScrollStyle(it) }
        "scroll_speed" -> TextAnimSelSpec("Scrolling speed", cfg.SPEED_LABELS, scrollSpeed) { cfg.setScrollSpeed(it) }
        else -> null
    }
    if (spec != null) {
        var draft by remember(openSel) { mutableStateOf(spec.current) }
        var search by remember(openSel) { mutableStateOf("") }
        val filtered = remember(spec.options, search) {
            val q = search.trim().lowercase()
            spec.options.mapIndexed { idx, lbl -> idx to lbl }
                .filter { q.isEmpty() || it.second.lowercase().contains(q) }
        }
        AlertDialog(tonalElevation = 0.dp,
            onDismissRequest = { openSel = null },
            containerColor = dialogBg().copy(alpha = ayxDialogAlpha()),
            titleContentColor = MaterialTheme.colorScheme.onSurface,
            textContentColor = MaterialTheme.colorScheme.onSurface,
            title = { Text(spec.title) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (spec.options.size > 10) {
                        OutlinedTextField(
                            value = search,
                            onValueChange = { search = it },
                            placeholder = { Text(Lang.t("Search styles…")) },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    androidx.compose.foundation.lazy.LazyColumn(
                        modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp),
                    ) {
                        items(filtered, key = { it.first }) { (i, lbl) ->
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        draft = i
                                        spec.apply(i) // live-updates preview immediately
                                    }
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                RadioButton(
                                    selected = draft == i,
                                    onClick = {
                                        draft = i
                                        spec.apply(i)
                                    },
                                )
                                Text(Lang.t(lbl), style = MaterialTheme.typography.bodyLarge)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    spec.apply(draft)
                    openSel = null
                }) { Text(Lang.t("Done")) }
            },
            dismissButton = {
                TextButton(onClick = { openSel = null }) { Text(Lang.t("Cancel")) }
            },
        )
    }
}


@Composable
internal fun UiToggleRow(
    icon: ImageVector,
    tint: Color,
    title: String,
    desc: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
) {
    val rowSrc = remember { MutableInteractionSource() }
    Row(
        Modifier.fillMaxWidth()
            .clip(uiShapeFor(14))
            .ayxPress(rowSrc, 0.985f)
            .clickable(interactionSource = rowSrc, indication = androidx.compose.foundation.LocalIndication.current) { onChange(!checked) }
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AyxSettingsIconBadge(
            icon = icon,
            badgeShape = ayxShapeForKey(icon.name),
            tone = ayxToneForKey(icon.name),
            size = 44.dp,
        )
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(Lang.t(title), style = MaterialTheme.typography.bodyLarge)
            Text(Lang.t(desc), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}


@Composable
internal fun UiNavRow(
    icon: ImageVector,
    tint: Color,
    title: String,
    desc: String,
    value: String,
    onClick: () -> Unit,
) {
    val rowSrc = remember { MutableInteractionSource() }
    Row(
        Modifier.fillMaxWidth()
            .clip(uiShapeFor(14))
            .ayxPress(rowSrc, 0.985f)
            .clickable(interactionSource = rowSrc, indication = androidx.compose.foundation.LocalIndication.current, onClick = onClick)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AyxSettingsIconBadge(
            icon = icon,
            badgeShape = ayxShapeForKey(icon.name),
            tone = ayxToneForKey(icon.name),
            size = 44.dp,
        )
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(Lang.t(title), style = MaterialTheme.typography.bodyLarge)
            Text(
                Lang.f("%s · %s", desc, value),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        AyxIcon(
            Icons.AutoMirrored.Filled.KeyboardArrowRight, null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}


@Composable
internal fun UiDivider() {
    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    HorizontalDivider(
        color = if (dark) Color.Black.copy(alpha = 0.72f) else MaterialTheme.colorScheme.background,
        thickness = 1.5.dp,
    )
}


internal fun normalizeWebUrl(raw: String): String {
    val trimmed = raw.trim().trimEnd('.', ',', '!', '?', ')', ']', '"', '\'', ';')
    return when {
        trimmed.startsWith("http://", ignoreCase = true) || trimmed.startsWith("https://", ignoreCase = true) -> trimmed
        trimmed.contains("://") || trimmed.startsWith("mailto:", ignoreCase = true) || trimmed.startsWith("upi:", ignoreCase = true) -> trimmed
        else -> "https://$trimmed"
    }
}
