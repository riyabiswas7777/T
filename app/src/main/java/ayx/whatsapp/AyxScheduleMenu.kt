package ayx.whatsapp

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.WifiTethering
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID

/**
 * Queued messages waiting for a contact to come online ("Send when online").
 */
object PendingOnlineSendStore {
    private const val PREF = "ayx_send_when_online"
    private const val KEY = "items_v1"
    val version = mutableIntStateOf(0)

    data class Pending(
        val id: String,
        val jid: String,
        val text: String,
        val quotedId: String = "",
        val createdAt: Long = System.currentTimeMillis(),
    )

    private fun prefs(ctx: Context) = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE)

    @Synchronized
    fun list(ctx: Context): List<Pending> {
        val raw = prefs(ctx).getString(KEY, "[]") ?: "[]"
        val arr = runCatching { JSONArray(raw) }.getOrDefault(JSONArray())
        val out = ArrayList<Pending>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val id = o.optString("id")
            val jid = o.optString("jid")
            val text = o.optString("text")
            if (id.isBlank() || jid.isBlank() || text.isBlank()) continue
            out.add(Pending(id, jid, text, o.optString("quotedId", ""), o.optLong("createdAt", 0L)))
        }
        return out
    }

    @Synchronized
    private fun save(ctx: Context, items: List<Pending>) {
        val arr = JSONArray()
        for (t in items) {
            arr.put(
                JSONObject()
                    .put("id", t.id)
                    .put("jid", t.jid)
                    .put("text", t.text)
                    .put("quotedId", t.quotedId)
                    .put("createdAt", t.createdAt),
            )
        }
        prefs(ctx).edit().putString(KEY, arr.toString()).apply()
        version.intValue++
    }

    @Synchronized
    fun add(ctx: Context, jid: String, text: String, quotedId: String = "") {
        val next = list(ctx) + Pending(UUID.randomUUID().toString(), jid, text.trim(), quotedId)
        save(ctx, next)
    }

    @Synchronized
    fun remove(ctx: Context, id: String) {
        save(ctx, list(ctx).filterNot { it.id == id })
    }

    @Synchronized
    fun popMatching(ctx: Context, onlineJids: Set<String>): List<Pending> {
        if (onlineJids.isEmpty()) return emptyList()
        val normOnline = onlineJids.map { j -> j.substringBefore("@").substringBefore(":").filter { it.isDigit() } }
            .filter { it.isNotEmpty() }.toSet()
        val all = list(ctx)
        val matched = ArrayList<Pending>()
        val kept = ArrayList<Pending>()
        for (item in all) {
            val digits = item.jid.substringBefore("@").substringBefore(":").filter { it.isDigit() }
            if (item.jid in onlineJids || (digits.isNotEmpty() && digits in normOnline)) matched.add(item)
            else kept.add(item)
        }
        if (matched.isNotEmpty()) save(ctx, kept)
        return matched
    }
}

/**
 * Rewrites/polishes draft messages using the user's configured AI API key
 * (AiKeyStore / GatewayClient settings). Never uses any hardcoded key.
 */
object AyxAiEditorHelper {
    data class Endpoint(val url: String, val key: String, val model: String)

    suspend fun resolveEndpoint(ctx: Context): Endpoint? = withContext(Dispatchers.IO) {
        val settings = runCatching { GatewayClient.getSettings() }.getOrNull()
        val firstLyric = settings?.aiLyricsApis?.firstOrNull {
            it.url.isNotBlank() && it.key.isNotBlank() && !AiKeyStore.isMask(it.key.trim())
        }
        if (firstLyric != null) {
            return@withContext Endpoint(normalizeChatUrl(firstLyric.url), firstLyric.key.trim(), firstLyric.model.ifBlank { "openai/gpt-oss-20b" })
        }
        val key = AiKeyStore.get(ctx).trim().ifBlank {
            settings?.aiApiKey?.trim()?.takeUnless { AiKeyStore.isMask(it) }.orEmpty()
        }
        if (key.isNotBlank()) {
            val url = normalizeChatUrl(settings?.aiApiUrl?.ifBlank { Env.GROQ_CHAT_URL } ?: Env.GROQ_CHAT_URL)
            val model = settings?.aiModel?.ifBlank { "openai/gpt-oss-20b" } ?: "openai/gpt-oss-20b"
            return@withContext Endpoint(url, key, model)
        }
        null
    }

    private fun normalizeChatUrl(raw: String): String {
        val u = raw.trim().trimEnd('/')
        return if (u.endsWith("/chat/completions")) u else "$u/chat/completions"
    }

    suspend fun rewrite(ctx: Context, draft: String, instruction: String): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        val ep = resolveEndpoint(ctx)
            ?: return@withContext false to "NO_KEY"
        val payload = JSONObject().apply {
            put("model", ep.model)
            put("temperature", 0.5)
            put(
                "messages",
                JSONArray()
                    .put(
                        JSONObject()
                            .put("role", "system")
                            .put("content", "Rewrite the user's chat message following the instruction. Return ONLY the rewritten message text, no quotes or commentary."),
                    )
                    .put(
                        JSONObject()
                            .put("role", "user")
                            .put("content", "Instruction: $instruction\n\nMessage:\n$draft"),
                    ),
            )
        }.toString()

        val conn = (URL(ep.url).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            doOutput = true
            connectTimeout = 12_000
            readTimeout = 25_000
            setRequestProperty("Authorization", "Bearer ${ep.key}")
            setRequestProperty("Content-Type", "application/json")
        }
        try {
            conn.outputStream.use { it.write(payload.toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code !in 200..299) {
                val msg = runCatching { JSONObject(body).optJSONObject("error")?.optString("message") }.getOrNull()
                return@withContext false to (msg?.ifBlank { null } ?: "AI API returned HTTP $code")
            }
            val text = JSONObject(body)
                .optJSONArray("choices")
                ?.optJSONObject(0)
                ?.optJSONObject("message")
                ?.optString("content")
                ?.trim()
                .orEmpty()
            if (text.isBlank()) false to "AI returned an empty response."
            else true to text
        } catch (e: Exception) {
            false to (e.message ?: "Request failed")
        } finally {
            conn.disconnect()
        }
    }
}

/**
 * Translucent dark-frosted popup anchored directly above the Send button (NO centered modal dialog).
 * Matches the compact floating popup menu with crisp vector leading icons and single-line labels.
 */
@Composable
fun SendActionLongPressDialog(
    freezeLastSeenOn: Boolean,
    onSchedule: () -> Unit,
    onSendWhenOnline: () -> Unit,
    onSendImOnline: () -> Unit,
    onAiEditor: () -> Unit,
    onDismiss: () -> Unit,
) {
    Popup(
        alignment = Alignment.BottomEnd,
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = true, dismissOnClickOutside = true, dismissOnBackPress = true),
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss)
                .navigationBarsPadding()
                .imePadding()
                .padding(end = 12.dp, bottom = 74.dp),
            contentAlignment = Alignment.BottomEnd,
        ) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Color(0xDC242329),
                border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.14f)),
                tonalElevation = 0.dp,
                shadowElevation = 10.dp,
                modifier = Modifier
                    .width(236.dp)
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {},
            ) {
                Column(Modifier.padding(vertical = 6.dp)) {
                    if (freezeLastSeenOn) {
                        SendOptionRow(Icons.Filled.Visibility, "Send when online") {
                            onDismiss(); onSendWhenOnline()
                        }
                        SendOptionRow(Icons.Filled.WifiTethering, "Send I'm online") {
                            onDismiss(); onSendImOnline()
                        }
                    }
                    SendOptionRow(Icons.Filled.CalendarMonth, "Schedule message") {
                        onDismiss(); onSchedule()
                    }
                    SendOptionRow(Icons.Filled.AutoAwesome, "AI editor") {
                        onDismiss(); onAiEditor()
                    }
                }
            }
        }
    }
}

@Composable
private fun SendOptionRow(icon: ImageVector, title: String, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .height(46.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = Color.White.copy(alpha = 0.90f), modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(14.dp))
        Text(Lang.t(title), color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Medium, maxLines = 1)
    }
}

/**
 * In-composer AI message editor dialog. Uses the user's own configured API key.
 */
@Composable
fun AiEditorDialog(
    initialText: String,
    onApply: (String) -> Unit,
    onOpenAiSettings: () -> Unit,
    onDismiss: () -> Unit,
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val presets = remember {
        listOf(
            "Fix grammar" to "Fix spelling and grammar clearly while keeping the same tone and language.",
            "Polish" to "Make this message clear, natural, and well-written.",
            "Shorten" to "Make this message concise and direct.",
            "Casual" to "Rewrite casually and warmly like a friend.",
            "Formal" to "Rewrite politely and professionally.",
            "English" to "Translate into natural, clear English.",
        )
    }
    var customInstruction by remember { mutableStateOf(presets.first().second) }
    var activePreset by remember { mutableStateOf(presets.first().first) }
    var preview by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf("") }
    var needsKey by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        containerColor = Color(0xFF1A1B1E),
        shape = RoundedCornerShape(24.dp),
        tonalElevation = 0.dp,
        title = { Text(Lang.t("AI Editor"), color = Color.White, fontWeight = FontWeight.SemiBold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    presets.forEach { (label, prompt) ->
                        val sel = activePreset == label
                        Box(
                            Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (sel) Color.White else Color.White.copy(alpha = 0.10f))
                                .clickable { activePreset = label; customInstruction = prompt }
                                .padding(horizontal = 11.dp, vertical = 6.dp),
                        ) {
                            Text(
                                Lang.t(label),
                                color = if (sel) Color(0xFF111214) else Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = customInstruction,
                    onValueChange = { customInstruction = it; activePreset = "" },
                    label = { Text(Lang.t("Instruction")) },
                    maxLines = 2,
                    enabled = !busy,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (busy) {
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        AyxLoadingIndicator(size = 24.dp, color = Color.White)
                        Text(Lang.t("Rewriting…"), color = Color.White.copy(alpha = 0.8f), fontSize = 13.sp)
                    }
                }
                if (preview.isNotBlank()) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color.White.copy(alpha = 0.08f))
                            .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(14.dp))
                            .padding(12.dp),
                    ) {
                        Text(preview, color = Color.White, fontSize = 14.sp)
                    }
                }
                if (needsKey) {
                    Text(
                        Lang.t("Add your AI API key in Settings → AI Assistant → API configuration to use AI Editor."),
                        color = MaterialTheme.colorScheme.error,
                        fontSize = 12.sp,
                    )
                    FilledTonalButton(onClick = { onDismiss(); onOpenAiSettings() }) {
                        Text(Lang.t("Open AI Settings"))
                    }
                } else if (errorMsg.isNotBlank()) {
                    Text(errorMsg, color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(
                    enabled = !busy && initialText.isNotBlank(),
                    onClick = {
                        busy = true; errorMsg = ""; needsKey = false
                        scope.launch {
                            val (ok, res) = AyxAiEditorHelper.rewrite(ctx, initialText, customInstruction)
                            busy = false
                            if (ok) preview = res
                            else if (res == "NO_KEY") needsKey = true
                            else errorMsg = res
                        }
                    },
                ) { Text(Lang.t(if (preview.isBlank()) "Rewrite" else "Retry")) }
                if (preview.isNotBlank()) {
                    Button(
                        colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color(0xFF111214)),
                        onClick = { onApply(preview); onDismiss() },
                    ) { Text(Lang.t("Use text"), fontWeight = FontWeight.SemiBold) }
                }
            }
        },
        dismissButton = {
            TextButton(enabled = !busy, onClick = onDismiss) { Text(Lang.t("Cancel"), color = Color.White.copy(alpha = 0.78f)) }
        },
    )
}
