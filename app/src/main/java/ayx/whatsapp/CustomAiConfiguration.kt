package ayx.whatsapp

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

data class CustomAiProfile(
    val active: Boolean = false,
    val base: String = "",
    val models: List<String> = emptyList(),
    val configured: Boolean = false,
)

@Composable
internal fun ApiConfiguration(profile: CustomAiProfile, save: suspend (JSONObject) -> Unit, defaultFields: @Composable () -> Unit) {
    var custom by remember(profile) { mutableStateOf(profile.active) }
    val scope = rememberCoroutineScope()
    var saving by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf<String?>(null) }
    var revision by remember { mutableIntStateOf(0) }
    fun apply(change: JSONObject) {
        if (saving) return
        saving = true
        notice = null
        scope.launch {
            try {
                save(JSONObject().put("customAi", change))
                revision++
                notice = Lang.t("API configuration saved.")
            } catch (cancel: CancellationException) { throw cancel }
            catch (e: Exception) { notice = e.message ?: "Could not save the provider." }
            finally { saving = false }
        }
    }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // Full-width segmented control — the old pair of small chips sat
        // lost at the left of the dialog.
        Row(
            Modifier.fillMaxWidth()
                .clip(uiShapeFor(16))
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            listOf(false to "Default", true to "Custom").forEach { (isCustom, label) ->
                val selected = custom == isCustom
                val bg by animateColorAsState(
                    targetValue = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                    animationSpec = tween(240),
                    label = "apiSegment",
                )
                Box(
                    Modifier.weight(1f).height(42.dp)
                        .clip(uiShapeFor(12))
                        .background(bg)
                        .clickable(enabled = !saving && !selected) {
                            if (isCustom) {
                                if (!profile.active && profile.configured) apply(JSONObject().put("mode", "custom")) else custom = true
                            } else {
                                if (profile.active) apply(JSONObject().put("mode", "default")) else custom = false
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(Lang.t(label),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = if (selected) MaterialTheme.colorScheme.onPrimary
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        if (saving) LinearProgressIndicator(Modifier.fillMaxWidth().clip(uiShapeFor(4)))
        if (custom) {
            key(profile, revision) { CustomProviderFields(profile, saving, ::apply) }
        } else {
            defaultFields()
        }
        notice?.let {
            Text(Lang.t(it),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun CustomProviderFields(profile: CustomAiProfile, saving: Boolean, save: (JSONObject) -> Unit) {
    val scope = rememberCoroutineScope()
    var base by remember { mutableStateOf(profile.base) }
    var keyText by remember { mutableStateOf("") }
    var token by remember { mutableStateOf("") }
    var models by remember { mutableStateOf(emptyList<String>()) }
    var selected by remember { mutableStateOf(emptyList<String>()) }
    var testing by remember { mutableStateOf(false) }
    var picker by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    fun invalidate() { token = ""; models = emptyList(); error = null }
    StyledSurface(shape = uiShapeFor(20), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.38f), modifier = Modifier.fillMaxWidth()) {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
    Text(Lang.t("Custom provider"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
    Text(Lang.t("Use an OpenAI-compatible provider for replies, images, lyrics and voice. Select models that support the features you use."),
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    if (profile.active) Text(Lang.t("Active models · ") + profile.models.joinToString(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
    OutlinedTextField(base, { base = it; invalidate() }, label = { Text(Lang.t("Base URL")) },
        placeholder = { Text("https://provider.example/v1") }, enabled = !saving && !testing,
        singleLine = true, shape = uiShapeFor(14), modifier = Modifier.fillMaxWidth())
    OutlinedTextField(keyText, { keyText = it; invalidate() }, label = { Text(Lang.t("API key")) },
        placeholder = { if (profile.configured && base.trim() == profile.base) Text(Lang.t("Use saved key")) },
        visualTransformation = PasswordVisualTransformation(), singleLine = true, shape = uiShapeFor(14), enabled = !saving && !testing, modifier = Modifier.fillMaxWidth())
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        Button(modifier = Modifier.weight(1f).height(48.dp), shape = uiShapeFor(14), enabled = !saving && !testing && base.isNotBlank() &&
            (keyText.isNotBlank() || (profile.configured && base.trim() == profile.base)), onClick = {
            testing = true
            invalidate()
            scope.launch {
                try {
                    val result = GatewayClient.discoverModels(base.trim(), keyText.trim())
                    token = result.first
                    models = result.second
                    selected = profile.models.filter { it in models }.ifEmpty { listOf(models.first()) }
                    picker = true
                } catch (cancel: CancellationException) { throw cancel }
                catch (e: Exception) { error = e.message ?: Lang.t("Could not list models.") }
                finally { testing = false }
            }
        }) { Text(if (testing) Lang.t("Testing…") else Lang.t("Test connection"), fontWeight = FontWeight.SemiBold) }
        if (token.isNotBlank()) OutlinedButton(modifier = Modifier.height(48.dp), shape = uiShapeFor(14), enabled = !saving, onClick = { picker = true }) { Text(Lang.t("Select models")) }
    }
    error?.let { Text(Lang.t(it), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
    if (profile.configured) TextButton(enabled = !saving, onClick = { save(JSONObject().put("remove", true)) }) { Text(Lang.t("Remove saved provider"), color = MaterialTheme.colorScheme.error) }
    }
    }
    if (picker) {
        var filter by remember { mutableStateOf("") }
        val visible = remember(models, filter) { models.filter { it.contains(filter, ignoreCase = true) } }
        AlertDialog(tonalElevation = 0.dp, onDismissRequest = { picker = false }, containerColor = dialogBg(), shape = uiShapeFor(24), title = { Text(Lang.t("Available models")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(Lang.t("Selected models are tried in order until one supports the request."))
                    OutlinedTextField(filter, { filter = it }, label = { Text(Lang.t("Search models")) }, singleLine = true)
                    LazyColumn(Modifier.fillMaxWidth().heightIn(max = 340.dp)) {
                        items(visible, key = { it }) { id ->
                            val checked = id in selected
                            Row(Modifier.fillMaxWidth().toggleable(checked, role = Role.Checkbox) { add ->
                                selected = if (add) selected + id else selected - id
                            }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(checked, onCheckedChange = null)
                                Spacer(Modifier.width(10.dp))
                                Text(id, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(enabled = selected.isNotEmpty(), onClick = {
                    save(JSONObject().put("mode", "custom").put("token", token).put("models", JSONArray(selected)))
                    picker = false
                }) { Text(Lang.t("Add selected (") + selected.size + ")") }
            },
            dismissButton = { TextButton(onClick = { picker = false }) { Text(Lang.t("Cancel")) } })
    }
}
