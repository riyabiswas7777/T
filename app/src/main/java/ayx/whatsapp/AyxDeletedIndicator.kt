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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Appearance -> Deleted message indicator settings:
 * Controls the icon + custom text shown right underneath any deleted / anti-deleted message.
 */
object AyxDeletedIndicatorPrefs {
    private const val PREF = "ayx_deleted_indicator_v1"

    val enabled = mutableStateOf(true)
    val iconStyle = mutableStateOf("trash") // trash | eye_off | block | warning | history
    val customText = mutableStateOf("Deleted")

    private var prefs: SharedPreferences? = null

    fun init(ctx: Context) {
        if (prefs != null) return
        val p = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE)
        prefs = p
        enabled.value = p.getBoolean("enabled", true)
        iconStyle.value = p.getString("iconStyle", "trash") ?: "trash"
        customText.value = p.getString("customText", "Deleted") ?: "Deleted"
    }

    private fun save() {
        prefs?.edit()
            ?.putBoolean("enabled", enabled.value)
            ?.putString("iconStyle", iconStyle.value)
            ?.putString("customText", customText.value)
            ?.apply()
    }

    fun setEnabled(v: Boolean) { enabled.value = v; save() }
    fun setIconStyle(v: String) { iconStyle.value = v; save() }
    fun setCustomText(v: String) { customText.value = v.take(36); save() }

    fun iconFor(style: String): ImageVector = when (style) {
        "eye_off" -> Icons.Filled.VisibilityOff
        "block" -> Icons.Filled.Block
        "warning" -> Icons.Filled.WarningAmber
        "history" -> Icons.Filled.History
        else -> Icons.Filled.DeleteOutline
    }
}

/** Small badge rendered underneath any deleted or anti-deleted message bubble. */
@Composable
fun AyxDeletedBadge(
    alignEnd: Boolean,
    modifier: Modifier = Modifier,
) {
    if (!AyxDeletedIndicatorPrefs.enabled.value) return
    val icon = AyxDeletedIndicatorPrefs.iconFor(AyxDeletedIndicatorPrefs.iconStyle.value)
    val label = AyxDeletedIndicatorPrefs.customText.value.ifBlank { Lang.t("Deleted") }
    Row(
        modifier = modifier
            .padding(top = 2.dp, start = if (alignEnd) 0.dp else 4.dp, end = if (alignEnd) 4.dp else 0.dp)
            .clip(CircleShape)
            .background(Color(0xFFFF453A).copy(alpha = 0.14f))
            .border(0.6.dp, Color(0xFFFF453A).copy(alpha = 0.35f), CircleShape)
            .padding(horizontal = 8.dp, vertical = 2.5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        AyxIcon(icon, null, tint = Color(0xFFFF453A), modifier = Modifier.size(12.dp))
        Text(
            label,
            color = Color(0xFFFF6961),
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Medium,
            fontStyle = FontStyle.Italic,
            maxLines = 1,
        )
    }
}

/** Settings -> Appearance -> Deleted message indicator configuration card. */
@Composable
fun AyxDeletedIndicatorSettings() {
    val on by AyxDeletedIndicatorPrefs.enabled
    val iconKey by AyxDeletedIndicatorPrefs.iconStyle
    val textVal by AyxDeletedIndicatorPrefs.customText
    val iconChoices = remember {
        listOf(
            "trash" to "Trash",
            "eye_off" to "Eye Off",
            "block" to "Block",
            "warning" to "Alert",
            "history" to "Undo",
        )
    }
    val textPresets = remember { listOf("Deleted", "Removed", "This was deleted", "Anti-deleted") }

    SettingsGroup(Lang.t("Deleted Message Indicator")) {
        Row(
            Modifier.fillMaxWidth().padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(Modifier.weight(1f).padding(end = 12.dp)) {
                Text(Lang.t("Show delete icon & text"), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                Text(
                    Lang.t("Shows a small badge underneath messages that were deleted"),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(checked = on, onCheckedChange = { AyxDeletedIndicatorPrefs.setEnabled(it) })
        }

        if (on) {
            // Live preview bubble + badge underneath
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.65f))
                    .padding(12.dp),
                horizontalAlignment = Alignment.End,
            ) {
                Surface(shape = RoundedCornerShape(16.dp, 16.dp, 4.dp, 16.dp), color = Color(0xFF0A84FF)) {
                    Text("See you soon!", color = Color.White, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp))
                }
                AyxDeletedBadge(alignEnd = true)
            }

            Text(Lang.t("Icon style"), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(iconChoices, key = { it.first }) { (key, label) ->
                    val sel = iconKey == key
                    FilterChip(
                        selected = sel,
                        onClick = { AyxDeletedIndicatorPrefs.setIconStyle(key) },
                        leadingIcon = { AyxIcon(AyxDeletedIndicatorPrefs.iconFor(key), null, modifier = Modifier.size(16.dp)) },
                        label = { Text(Lang.t(label)) },
                    )
                }
            }

            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = textVal,
                onValueChange = { AyxDeletedIndicatorPrefs.setCustomText(it) },
                label = { Text(Lang.t("Custom deleted label")) },
                placeholder = { Text("Deleted") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(textPresets) { preset ->
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (textVal == preset) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh)
                            .clickable { AyxDeletedIndicatorPrefs.setCustomText(preset) }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                    ) {
                        Text(
                            preset,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (textVal == preset) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}
