package ayx.whatsapp

import android.content.Context
import android.content.SharedPreferences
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Appearance -> Deleted message indicator settings:
 * Shows custom emoji/icon + custom text + custom color inline right next to the message time
 * on ANY deleted or anti-deleted text, image, or video message.
 */
object AyxDeletedIndicatorPrefs {
    private const val PREF = "ayx_deleted_indicator_v1"

    val enabled = mutableStateOf(true)
    val iconStyle = mutableStateOf("trash") // trash | eye_off | block | warning | history
    val customEmoji = mutableStateOf("")    // non-blank overrides vector icon with emoji
    val customText = mutableStateOf("Deleted")
    val customColor = mutableIntStateOf(0xFFFF5A5F.toInt())

    private var prefs: SharedPreferences? = null

    fun init(ctx: Context) {
        if (prefs != null) return
        val p = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE)
        prefs = p
        enabled.value = p.getBoolean("enabled", true)
        iconStyle.value = p.getString("iconStyle", "trash") ?: "trash"
        customEmoji.value = p.getString("customEmoji", "") ?: ""
        customText.value = p.getString("customText", "Deleted") ?: "Deleted"
        customColor.intValue = p.getInt("customColor", 0xFFFF5A5F.toInt())
    }

    private fun save() {
        prefs?.edit()
            ?.putBoolean("enabled", enabled.value)
            ?.putString("iconStyle", iconStyle.value)
            ?.putString("customEmoji", customEmoji.value)
            ?.putString("customText", customText.value)
            ?.putInt("customColor", customColor.intValue)
            ?.apply()
    }

    fun setEnabled(v: Boolean) { enabled.value = v; save() }
    fun setIconStyle(v: String) { iconStyle.value = v; customEmoji.value = ""; save() }
    fun setCustomEmoji(v: String) { customEmoji.value = v.take(6); save() }
    fun setCustomText(v: String) { customText.value = v.take(36); save() }
    fun setCustomColor(v: Int) { customColor.intValue = v; save() }

    fun iconFor(style: String): ImageVector = when (style) {
        "eye_off" -> Icons.Filled.VisibilityOff
        "block" -> Icons.Filled.Block
        "warning" -> Icons.Filled.WarningAmber
        "history" -> Icons.Filled.History
        else -> Icons.Filled.DeleteOutline
    }
}

/** Inline badge placed right beside the message timestamp inside BubbleTimeTicks. */
@Composable
fun AyxInlineDeletedTag(modifier: Modifier = Modifier) {
    if (!AyxDeletedIndicatorPrefs.enabled.value) return
    val emoji = AyxDeletedIndicatorPrefs.customEmoji.value.trim()
    val label = AyxDeletedIndicatorPrefs.customText.value.trim()
    val tint = Color(AyxDeletedIndicatorPrefs.customColor.intValue)
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        if (emoji.isNotEmpty()) {
            Text(emoji, fontSize = 10.sp)
        } else {
            Icon(
                AyxDeletedIndicatorPrefs.iconFor(AyxDeletedIndicatorPrefs.iconStyle.value),
                contentDescription = "deleted",
                tint = tint,
                modifier = Modifier.size(11.dp),
            )
        }
        if (label.isNotEmpty()) {
            Text(
                label,
                color = tint,
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium,
                fontStyle = FontStyle.Italic,
                maxLines = 1,
            )
        }
    }
}

/** Kept as thin alias for legacy callers. */
@Composable
fun AyxDeletedBadge(alignEnd: Boolean, modifier: Modifier = Modifier) {
    AyxInlineDeletedTag(modifier)
}

private val DEL_COLOR_SWATCHES = listOf(
    0xFFFF5A5F.toInt(),
    0xFFFF9500.toInt(),
    0xFFFFD60A.toInt(),
    0xFF34C759.toInt(),
    0xFF0A84FF.toInt(),
    0xFFBF5AF2.toInt(),
    0xFFFF375F.toInt(),
    0xFFE5E5EA.toInt(),
)

/** Settings -> Appearance -> Deleted message indicator configuration card (emoji + text + color). */
@Composable
fun AyxDeletedIndicatorSettings() {
    val on by AyxDeletedIndicatorPrefs.enabled
    val iconKey by AyxDeletedIndicatorPrefs.iconStyle
    val emojiVal by AyxDeletedIndicatorPrefs.customEmoji
    val textVal by AyxDeletedIndicatorPrefs.customText
    val colorVal = AyxDeletedIndicatorPrefs.customColor.intValue

    val iconChoices = remember {
        listOf(
            "trash" to "Trash",
            "eye_off" to "Eye Off",
            "block" to "Block",
            "warning" to "Alert",
            "history" to "Undo",
        )
    }
    val emojiPresets = remember { listOf("🗑️", "🚫", "⚠️", "👻", "♻️", "💔") }
    val textPresets = remember { listOf("Deleted", "Removed", "Unsent", "Anti-del") }

    SettingsGroup(Lang.t("Deleted Message Indicator")) {
        Row(
            Modifier.fillMaxWidth().padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(Modifier.weight(1f).padding(end = 12.dp)) {
                Text(Lang.t("Show deleted tag next to time"), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                Text(
                    Lang.t("Applies to deleted text, images & videos inline beside the timestamp"),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(checked = on, onCheckedChange = { AyxDeletedIndicatorPrefs.setEnabled(it) })
        }

        if (on) {
            // Live inline bubble preview
            Box(
                Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.65f))
                    .padding(12.dp),
                contentAlignment = Alignment.CenterEnd,
            ) {
                Surface(shape = RoundedCornerShape(16.dp, 16.dp, 4.dp, 16.dp), color = Color(0xFF1F2227)) {
                    Row(
                        Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text("Hello", color = Color.White, style = MaterialTheme.typography.bodyMedium)
                        AyxInlineDeletedTag()
                        Text("3:33 pm", color = Color.White.copy(alpha = 0.62f), fontSize = 10.sp)
                    }
                }
            }

            Text(Lang.t("Icon or custom emoji"), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(iconChoices, key = { it.first }) { (key, label) ->
                    val sel = emojiVal.isBlank() && iconKey == key
                    FilterChip(
                        selected = sel,
                        onClick = { AyxDeletedIndicatorPrefs.setIconStyle(key) },
                        leadingIcon = { Icon(AyxDeletedIndicatorPrefs.iconFor(key), null, modifier = Modifier.size(16.dp)) },
                        label = { Text(Lang.t(label)) },
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = emojiVal,
                    onValueChange = { AyxDeletedIndicatorPrefs.setCustomEmoji(it) },
                    label = { Text(Lang.t("Emoji")) },
                    placeholder = { Text("🗑️") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(0.36f),
                )
                OutlinedTextField(
                    value = textVal,
                    onValueChange = { AyxDeletedIndicatorPrefs.setCustomText(it) },
                    label = { Text(Lang.t("Custom text")) },
                    placeholder = { Text("Deleted") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(0.64f),
                )
            }
            Spacer(Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(emojiPresets) { em ->
                    Box(
                        Modifier
                            .clip(CircleShape)
                            .background(if (emojiVal == em) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh)
                            .clickable { AyxDeletedIndicatorPrefs.setCustomEmoji(em) }
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                    ) { Text(em, fontSize = 15.sp) }
                }
                items(textPresets) { preset ->
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (textVal == preset) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh)
                            .clickable { AyxDeletedIndicatorPrefs.setCustomText(preset) }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                    ) {
                        Text(preset, style = MaterialTheme.typography.labelSmall, color = if (textVal == preset) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(Lang.t("Tag color"), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.55f),
                modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
            ) {
                LazyRow(
                    Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    items(DEL_COLOR_SWATCHES) { argb ->
                        val sel = colorVal == argb
                        Box(
                            Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(Color(argb))
                                .border(if (sel) 2.5.dp else 1.dp, if (sel) Color.White else Color.White.copy(alpha = 0.28f), CircleShape)
                                .clickable { AyxDeletedIndicatorPrefs.setCustomColor(argb) },
                            contentAlignment = Alignment.Center,
                        ) {
                            if (sel) Icon(Icons.Filled.Done, null, tint = if (Color(argb).luminance() > 0.55f) Color.Black else Color.White, modifier = Modifier.size(17.dp))
                        }
                    }
                }
            }
        }
    }
}
