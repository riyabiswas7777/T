package ayx.whatsapp

import ayx.whatsapp.ui.ayxDialogAlpha
import androidx.compose.runtime.key
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

@Composable
internal fun GatewayAppState.GatewayAppDialogs() {
            if (showSetName && openChat != null) {
                val jidForName = openChat!!
                // Groups use GroupNameStore (full-JID key): SetName matches
                // by digit number, which could alias a group to a person.
                val isGroupName = jidForName.endsWith("@g.us")
                val saved = if (isGroupName) GroupNameStore.nameFor(jidForName) ?: "" else SetName.get(jidForName) ?: ""
                var nameInput by remember(jidForName) { mutableStateOf(saved) }
                AlertDialog(tonalElevation = 0.dp, 
                    onDismissRequest = { showSetName = false },
                    containerColor = dialogBg().copy(alpha = ayxDialogAlpha()),
                    shape = uiShapeFor(24),
                    icon = { AyxIcon(Icons.Filled.Edit, null, tint = AYX_GREEN) },
                    title = { Text(Lang.t("Set name")) },
                    text = {
                        Column {
                            Text(Lang.t("Shows only in AyX (chats, status, groups). Real WhatsApp contact name stays unchanged."),
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.height(12.dp))
                            OutlinedTextField(nameInput, { nameInput = it }, singleLine = true,
                                placeholder = { Text(Lang.t("Custom name")) }, shape = uiShapeFor(14),
                                trailingIcon = { if (nameInput.isNotEmpty()) IconButton(onClick = { nameInput = "" }) { AyxIcon(Icons.Filled.Clear, "clear") } },
                                modifier = Modifier.fillMaxWidth())
                        }
                    },
                    confirmButton = { TextButton(onClick = { if (isGroupName) GroupNameStore.setAlias(jidForName, nameInput) else SetName.set(jidForName, nameInput); showSetName = false; notify(Lang.t("name saved")) }, enabled = nameInput.isNotBlank() && nameInput != saved) { Text(Lang.t("Save"), color = AYX_GREEN) } },
                    dismissButton = {
                        Row {
                            if (saved.isNotEmpty()) TextButton(onClick = { if (isGroupName) GroupNameStore.clearAlias(jidForName) else SetName.clear(jidForName); showSetName = false; notify(Lang.t("name removed")) }) { Text(Lang.t("Remove"), color = AYX_RED) }
                            TextButton(onClick = { showSetName = false }) { Text(Lang.t("Cancel")) }
                        }
                    }
                )
            }
            forwardMsg?.let { fm ->
                ForwardPicker(
                    messages = messages,
                    dpCache = dpCache,
                    onDismiss = { forwardMsg = null },
                    onForward = { targets ->
                        val mid = fm.id
                        forwardMsg = null
                        if (mid != null && targets.isNotEmpty()) {
                            notify(Lang.t("forwarding…"))
                            scope.launch {
                                runCatching { GatewayClient.forward(mid, targets) }
                                    .onSuccess { r ->
                                        notify(if (r.optBoolean(Lang.t("ok"), false)) Lang.f("forwarded to %s", r.optInt(Lang.t("sent"), targets.size)) else Lang.t("forward failed: ") + r.optString("error", ""))
                                        messages = GatewayClient.getMessages()
                                    }
                                    .onFailure { notify(Lang.f("forward error: %s", it.message)) }
                            }
                        }
                    }
                )
            }
            // V1: forward a status (from the viewer's 3-dot menu) to any chats.
            forwardStatusId?.let { sid ->
                ForwardPicker(
                    messages = messages,
                    dpCache = dpCache,
                    onDismiss = { forwardStatusId = null },
                    onForward = { targets ->
                        forwardStatusId = null
                        if (targets.isNotEmpty()) {
                            notify(Lang.t("forwarding…"))
                            scope.launch {
                                runCatching { GatewayClient.forward(sid, targets) }
                                    .onSuccess { r ->
                                        notify(if (r.optBoolean(Lang.t("ok"), false)) Lang.f("forwarded to %s", r.optInt(Lang.t("sent"), targets.size)) else Lang.t("forward failed: ") + r.optString("error", ""))
                                        messages = GatewayClient.getMessages()
                                    }
                                    .onFailure { notify(Lang.f("forward error: %s", it.message)) }
                            }
                        }
                    },
                    title = Lang.t("Forward status to"),
                    action = "Forward"
                )
            }
}
