package ayx.whatsapp

import android.content.Context
import android.provider.Settings
import android.widget.Toast
import java.io.File
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.runtime.key
import androidx.compose.foundation.Canvas
import androidx.compose.ui.unit.sp
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.Animatable
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import kotlinx.coroutines.flow.first
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.QuestionAnswer
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.RepeatMode
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.ButtonDefaults
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale


// v289: parseBroadcastJson + buildBroadcastItems moved to BroadcastService.kt.
// AutoReplySection removed per Settings reorganization.

@Composable
internal fun AiSettings(settings: GatewayClient.Settings, onToggle: (JSONObject) -> Unit, messages: List<GatewayClient.Msg>, dpCache: MutableMap<String, ImageBitmap?>, onOpenApi: () -> Unit, onOpenImageAi: () -> Unit, onOpenMemory: () -> Unit, onOpenVoiceText: () -> Unit = {}) {
    val ctx = LocalContext.current
    var showExcludePicker by remember { mutableStateOf(false) }
    fun setExcludes(list: List<String>) { onToggle(JSONObject().put("aiExcludeJids", org.json.JSONArray(list.distinct()))) }

    SettingsGroup(Lang.t("Provider")) {
        ActionRow(Icons.Filled.Settings, CAT_AI, Lang.t("API configuration"),
            if (settings.customAi.active) Lang.t("Custom · ") + settings.customAi.models.joinToString() else Lang.t("Default"), onOpenApi)
    }

    // Human-like presence — AI Assistant me sabse upar, taaki dikhe.
    // Sirf AI Assistant me hai, General me nahi. Value wahi ek aiPresenceFlow.
    SettingsGroup(Lang.t("Presence")) {
        SettingRow(Icons.Filled.Bolt, Color(0xFF4DD0C4), Lang.t("Human-like presence"), Lang.t("For each AI reply: read it, come online + type, reply, then go back offline"), settings.aiPresenceFlow) { onToggle(JSONObject().put("aiPresenceFlow", it)) }
    }

    // MAIN box — the three reply types + group
    // v335: turning AI reply ON always shows the WhatsApp-warning dialog
    // first (user order 2026-12-21); Cancel leaves the switch OFF, only
    // the confirm button actually enables it. Turning OFF is instant.
    var showAiReplyWarning by remember { mutableStateOf(false) }
    if (showAiReplyWarning) {
        // v338: premium warning dialog — Lottie-quality draw-on warning
        // sign (stroke path khinchta hai, fir fill + "!" aata hai), soft
        // amber glow pulse, glass card. Cancel hamesha LEFT, confirm right.
        Dialog(onDismissRequest = { showAiReplyWarning = false }) {
            val cardIn = remember { Animatable(0f) }
            LaunchedEffect(Unit) {
                cardIn.animateTo(1f, tween(420, easing = CubicBezierEasing(0.34f, 1.4f, 0.64f, 1f)))
            }
            Surface(
                shape = uiShapeFor(30),
                color = Color.Transparent,
                tonalElevation = 0.dp,
                shadowElevation = 0.dp,
                modifier = Modifier.fillMaxWidth().graphicsLayer {
                    val sc = 0.92f + 0.08f * cardIn.value
                    scaleX = sc; scaleY = sc
                    alpha = cardIn.value.coerceIn(0f, 1f)
                },
            ) {
                Column(
                    Modifier
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.97f),
                                    MaterialTheme.colorScheme.surface.copy(alpha = 0.97f),
                                )
                            )
                        )
                        .border(
                            BorderStroke(
                                1.dp,
                                Brush.verticalGradient(
                                    listOf(
                                        Color.White.copy(alpha = 0.22f),
                                        Color.White.copy(alpha = 0.05f),
                                        Color(0xFFFFB020).copy(alpha = 0.18f),
                                    )
                                ),
                            ),
                            uiShapeFor(30),
                        )
                        .padding(horizontal = 26.dp, vertical = 28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    // Draw-on warning sign: pehle triangle ki outline
                    // smooth khinchti hai, fir amber fill fade-in, fir
                    // "!" stroke draw hota hai. Peeche soft glow pulse.
                    val drawIn = remember { Animatable(0f) }
                    LaunchedEffect(Unit) {
                        drawIn.animateTo(1f, tween(950, easing = CubicBezierEasing(0.65f, 0f, 0.35f, 1f)))
                    }
                    val glowTransition = rememberInfiniteTransition(label = "aiWarnGlow")
                    val glow by glowTransition.animateFloat(
                        initialValue = 0f, targetValue = 1f,
                        animationSpec = infiniteRepeatable(tween(1900, easing = LinearEasing), RepeatMode.Reverse),
                        label = "aiWarnGlowPulse",
                    )
                    Box(Modifier.size(96.dp), contentAlignment = Alignment.Center) {
                        Canvas(Modifier.fillMaxSize()) {
                            val p = drawIn.value
                            // Soft radial glow, halka saans leta hua.
                            drawCircle(
                                brush = Brush.radialGradient(
                                    listOf(
                                        Color(0xFFFFB020).copy(alpha = (0.16f + 0.07f * glow) * p),
                                        Color.Transparent,
                                    )
                                ),
                                radius = size.minDimension / 2f,
                                center = center,
                            )
                            val w = size.width; val h = size.height
                            val tri = Path().apply {
                                moveTo(w / 2f, h * 0.16f)
                                quadraticBezierTo(w / 2f, h * 0.10f, w * 0.565f, h * 0.20f)
                                lineTo(w * 0.845f, h * 0.72f)
                                quadraticBezierTo(w * 0.885f, h * 0.80f, w * 0.795f, h * 0.80f)
                                lineTo(w * 0.205f, h * 0.80f)
                                quadraticBezierTo(w * 0.115f, h * 0.80f, w * 0.155f, h * 0.72f)
                                lineTo(w * 0.435f, h * 0.20f)
                                quadraticBezierTo(w / 2f, h * 0.10f, w / 2f, h * 0.16f)
                                close()
                            }
                            // Fill: outline ke baad fade-in.
                            val fillA = ((p - 0.45f) / 0.4f).coerceIn(0f, 1f)
                            if (fillA > 0f) {
                                drawPath(
                                    tri,
                                    brush = Brush.verticalGradient(
                                        listOf(
                                            Color(0xFFFFC94D).copy(alpha = fillA),
                                            Color(0xFFFF9E00).copy(alpha = fillA),
                                        )
                                    ),
                                )
                            }
                            // Outline draw-on (PathMeasure segment).
                            val measure = PathMeasure()
                            measure.setPath(tri, false)
                            val seg = Path()
                            measure.getSegment(0f, measure.length * (p / 0.62f).coerceIn(0f, 1f), seg, true)
                            drawPath(
                                seg,
                                color = Color(0xFFFFB020),
                                style = Stroke(
                                    width = 3.5.dp.toPx(),
                                    cap = StrokeCap.Round,
                                    join = androidx.compose.ui.graphics.StrokeJoin.Round,
                                ),
                            )
                            // "!" — line fir dot, dono draw-on.
                            val bang = ((p - 0.62f) / 0.3f).coerceIn(0f, 1f)
                            if (bang > 0f) {
                                val cx = w / 2f
                                val top = h * 0.38f
                                val bot = h * 0.60f
                                drawLine(
                                    color = Color(0xFF2A1A00),
                                    start = Offset(cx, top),
                                    end = Offset(cx, top + (bot - top) * bang),
                                    strokeWidth = 5.dp.toPx(),
                                    cap = StrokeCap.Round,
                                )
                                if (bang > 0.75f) {
                                    drawCircle(
                                        color = Color(0xFF2A1A00),
                                        radius = 3.dp.toPx() * ((bang - 0.75f) / 0.25f).coerceIn(0f, 1f),
                                        center = Offset(cx, h * 0.70f),
                                    )
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(18.dp))
                    Text(
                        Lang.t("Warning: AI reply"),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.3).sp,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        Lang.t("I noticed that when users use AI reply, WhatsApp shows them a warning. ") +
                            Lang.t("My recommendation: don't use it."),
                        style = MaterialTheme.typography.bodyMedium,
                        lineHeight = 21.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        Lang.t("If you still choose to use it, don't keep it on for long. ") +
                            Lang.t("You can safely use the other features — nothing will be shown to you about those."),
                        style = MaterialTheme.typography.bodyMedium,
                        lineHeight = 21.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(24.dp))
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        // Cancel LEFT par hi rahega.
                        OutlinedButton(
                            onClick = { showAiReplyWarning = false },
                            shape = uiShapeFor(16),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.22f)),
                            modifier = Modifier.weight(1f).height(52.dp),
                        ) { Text(Lang.t("Cancel"), fontWeight = FontWeight.SemiBold) }
                        Button(
                            onClick = {
                                showAiReplyWarning = false
                                onToggle(JSONObject().put("aiReplyEnabled", true))
                            },
                            shape = uiShapeFor(16),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFFFFB020),
                                contentColor = Color(0xFF2A1A00),
                            ),
                            elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp),
                            modifier = Modifier.weight(1.35f).height(52.dp),
                        ) {
                            Text(
                                Lang.t("I understand, turn it on"),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
            }
        }
    }
    SettingsGroup(Lang.t("Replies")) {
        SettingRow(Icons.Filled.AutoAwesome, CAT_AI, Lang.t("AI reply (master)"), Lang.t("Master switch — OFF stops ALL AI replies (text, image, voice, groups). Keyword rules still work"), settings.aiReplyEnabled) {
            if (it && !settings.aiReplyEnabled) showAiReplyWarning = true
            else onToggle(JSONObject().put("aiReplyEnabled", it))
        }
        SettingRow(Icons.Filled.Image, Color(0xFFFFB26B), Lang.t("Image reply"), Lang.t("AI looks at incoming images (vision) then swipe-replies"), settings.aiReplyImage) { onToggle(JSONObject().put("aiReplyImage", it)) }
        SettingRow(Icons.Filled.QuestionAnswer, Color(0xFFB69DF8), Lang.t("Group AI reply"), Lang.t("Answer greetings/questions in groups (max 10/day); /ai works anytime"), settings.groupAiEnabled) { onToggle(JSONObject().put("groupAiEnabled", it)) }
        Text(Lang.t("Image replies come as a swipe-left quote on the exact message. Voice note reply is now in \"AI Voice\" settings."),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 2.dp, top = 2.dp, bottom = 6.dp))
    }

    // Image AI + AI Memory — each opens its own page
    SettingsGroup(Lang.t("AI tools")) {
        ActionRow(Icons.Filled.Image, Color(0xFFFFB26B), Lang.t("Image AI"), Lang.t("Vision provider, auto-fallback, OCR & API keys")) { onOpenImageAi() }
        ActionRow(Icons.Filled.RecordVoiceOver, Color(0xFF22C55E), Lang.t("Voice to Text"), Lang.t("tinyasr on-device (Recommended, no API key) · Whisper")) { onOpenVoiceText() }
        ActionRow(Icons.Filled.Memory, CAT_AI, Lang.t("AI Memory"), Lang.t("Har contact ki chat history, naam & language")) { onOpenMemory() }
    }

    // Chat Forward — send real conversation context to the AI (cf.kt)
    ChatForwardSettings(settings, onToggle)

    // Custom commands
    SettingsGroup(Lang.t("Commands")) {
        SettingRow(Icons.Filled.Terminal, Color(0xFFB69DF8), Lang.t("Enable /create, /prompt & /voice"), Lang.t("/create <text> → image · /prompt on an image → its prompt · /voice <text> → voice note"), settings.aiCommandsEnabled) { onToggle(JSONObject().put("aiCommandsEnabled", it)) }
    }

    // Reply language — pick ONE language so the AI stops mixing Hindi/Bangla
    SettingsGroup(Lang.t("Reply language")) {
        Text(Lang.t("Pick one language — the AI replies only in it (stops Hindi/Bangla mixing). \"Auto\" mirrors the sender's language."),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 4.dp))
        LanguageSelector(settings.aiLangMode) {
            onToggle(JSONObject().put("aiLangMode", it))
            AyxToast.show(ctx, Lang.t("Reply language: ") + it, Toast.LENGTH_SHORT)
        }
        if (settings.aiLangMode == "custom") {
            var lang by remember(settings.aiReplyLang) { mutableStateOf(settings.aiReplyLang) }
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(lang, { lang = it }, placeholder = { Text(Lang.t("e.g. Reply only in Roman Bangla, English letters")) },
                shape = uiShapeFor(14), modifier = Modifier.fillMaxWidth())
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                FilledTonalButton(onClick = { onToggle(JSONObject().put("aiReplyLang", lang.trim())); AyxToast.show(ctx, Lang.t("Language saved"), Toast.LENGTH_SHORT) }) { Text(Lang.t("Save")) }
            }
        }
        // v215: First-time AI language selector as WhatsApp Business-style message template (user order).
        // NOT a dialog — looks like the business template messages (e.g. Airtel bank).
        // Shows once: English, Bangla, Hindi + "More languages". After selection, never shows again.
        val langCtx = LocalContext.current
        val langPrefs = remember { langCtx.getSharedPreferences("ayx_ai_lang", Context.MODE_PRIVATE) }
        var showLangWelcome by remember { mutableStateOf(!langPrefs.getBoolean("done", false)) }
        var showMoreLangs by remember { mutableStateOf(false) }
        fun pickLang(label: String, value: String) {
            onToggle(JSONObject().put("aiReplyLang", value))
            langPrefs.edit().putBoolean("done", true).apply()
            showLangWelcome = false
            showMoreLangs = false
            AyxToast.show(langCtx, Lang.f("AI will reply in %s", label), Toast.LENGTH_SHORT)
        }
        if (showLangWelcome && !showMoreLangs) {
            // v220: Heyo/WhatsApp Business template style — like official business API messages.
            // Light card, header + body + footer, divider-separated buttons.
            Card(
                shape = uiShapeFor(12),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp, pressedElevation = 0.dp, focusedElevation = 0.dp, hoveredElevation = 0.dp, disabledElevation = 0.dp),
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
            ) {
                Column(Modifier.fillMaxWidth()) {
                    // Body
                    Column(Modifier.padding(12.dp)) {
                        Text(
                            Lang.t("Welcome to AI Reply"),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            Lang.t("Please select your preferred language for AI replies. You can change this anytime in settings."),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            Lang.t("AyX Business"),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    // Buttons — WhatsApp Business style (blue, centered, dividers)
                    listOf("English", "Bangla", "Hindi").forEachIndexed { i, label ->
                        if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f), thickness = 0.5.dp)
                        else HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f), thickness = 0.5.dp)
                        Row(
                            Modifier.fillMaxWidth()
                                .clickable { pickLang(label, label) }
                                .padding(vertical = 10.dp),
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Text(Lang.t(label),
                                color = MaterialTheme.colorScheme.primary,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Normal
                            )
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f), thickness = 0.5.dp)
                    Row(
                        Modifier.fillMaxWidth()
                            .clickable { showMoreLangs = true }
                            .padding(vertical = 10.dp),
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Text(
                            Lang.t("More languages"),
                            color = MaterialTheme.colorScheme.primary,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }
        }
        if (showMoreLangs) {
            // v220: More languages — Heyo business template style.
            Card(
                shape = uiShapeFor(12),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp, pressedElevation = 0.dp, focusedElevation = 0.dp, hoveredElevation = 0.dp, disabledElevation = 0.dp),
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
            ) {
                Column(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp)) {
                        Text(
                            Lang.t("Select Language"),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            Lang.t("AyX Business"),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    listOf("Spanish", "French", "German", "Arabic", "Portuguese", "Russian",
                        "Japanese", "Korean", "Chinese", "Turkish", "Urdu", "Tamil", "Telugu").forEach { lang ->
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f), thickness = 0.5.dp)
                        Row(
                            Modifier.fillMaxWidth()
                                .clickable { pickLang(lang, lang) }
                                .padding(vertical = 10.dp),
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Text(lang, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f), thickness = 0.5.dp)
                    Row(
                        Modifier.fillMaxWidth()
                            .clickable { showMoreLangs = false }
                            .padding(vertical = 10.dp),
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Text(Lang.t("Back"), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
    }

    // v217: Template image setting deferred (compile issue) — TLS + DP fixes only

    // Exclude list — chats where NO auto-reply / AI reply is sent ("reply nothing to this person")
    SettingsGroup(Lang.t("Don't reply to these chats")) {
        if (settings.aiExcludeJids.isEmpty()) {
            Text(Lang.t("Add chats here to stop AI (and keyword auto-reply) from replying to them."), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 8.dp))
        } else {
            settings.aiExcludeJids.forEach { jid ->
                Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Avatar(jid, chatTitleOf(messages, jid), dpCache, 38.dp)
                    Spacer(Modifier.width(12.dp))
                    Text(chatTitleOf(messages, jid), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    IconButton(onClick = { setExcludes(settings.aiExcludeJids - jid) }) { AyxIcon(Icons.Filled.Close, "remove", tint = AYX_RED) }
                }
            }
        }
        ActionRow(Icons.Filled.Add, CAT_AI, Lang.t("Add chat to exclude"), Lang.t("Pick chats AI must not reply to")) { showExcludePicker = true }
    }

    if (showExcludePicker) {
        ForwardPicker(messages, dpCache, onDismiss = { showExcludePicker = false },
            onForward = { sel -> setExcludes(settings.aiExcludeJids + sel); showExcludePicker = false },
            title = Lang.t("Exclude chats"), action = "Exclude")
    }

    // AI Lyrics — multiple API configs with automatic failover (tried IN ORDER).
    if (!settings.customAi.active) SettingsGroup(Lang.t("AI Lyrics")) {
        AiLyricsSettings(settings, onToggle)
    }

    // AI image edit (OpenRouter) — client-side key used by the status editor's AI Edit.
    if (!settings.customAi.active) SettingsGroup(Lang.t("AI image edit")) {
        AiSettingsFields(ctx, dark = false, onSaved = {})
    }
}


@Composable
internal fun AiApiSettings(settings: GatewayClient.Settings, onSaved: (GatewayClient.Settings) -> Unit, onToggle: (JSONObject) -> Unit) {
    val ctx = LocalContext.current
    ApiConfiguration(settings.customAi, save = { patch -> onSaved(GatewayClient.patchSettings(patch)) }) {
        var url by remember { mutableStateOf(settings.aiApiUrl) }
        var key by remember { mutableStateOf(settings.aiApiKey) }
        var model by remember { mutableStateOf(settings.aiModel) }
        var sys by remember { mutableStateOf(settings.aiSystemPrompt) }
        var showKey by remember { mutableStateOf(false) }
        fun saveApi() {
            onToggle(JSONObject().put("aiApiUrl", url.trim()).put("aiApiKey", key.trim()).put("aiModel", model.trim())
                .put("aiSystemPrompt", sys))
            // v168: keep the app-side encrypted copy (AiKeyStore) in sync for the
            // features that call the AI directly (Reschedule, lyrics fallback) —
            // the gateway returns only a mask since v167. save() itself ignores
            // blanks and masks, so an untouched (masked) field can't corrupt it.
            AiKeyStore.save(ctx, key)
            AyxToast.show(ctx, Lang.t("AI settings saved"), Toast.LENGTH_SHORT)
        }
        StyledSurface(shape = uiShapeFor(20), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.38f), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                // header row: title + subtitle left, Save button on the right
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(Lang.t("Default provider"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(Lang.t("Text, voice and lyrics translation"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Spacer(Modifier.width(12.dp))
                    Button(onClick = { saveApi() }, shape = uiShapeFor(14), modifier = Modifier.height(42.dp)) {
                        Text(Lang.t("Save"), fontWeight = FontWeight.SemiBold)
                    }
                }
                LinkRow(Icons.Filled.Language, Color(0xFF4DD07A), Lang.t("Get Groq key"), Lang.t("console.groq.com → tap to create key")) { openUrl(ctx, "https://console.groq.com/keys") }
                OutlinedTextField(url, { url = it }, label = { Text(Lang.t("API URL (text/voice)")) }, singleLine = true, shape = uiShapeFor(14), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(key, { key = it }, label = { Text(Lang.t("API key")) }, singleLine = true, shape = uiShapeFor(14),
                    visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = { IconButton(onClick = { showKey = !showKey }) { AyxIcon(if (showKey) Icons.Filled.VisibilityOff else Icons.Filled.Visibility, "toggle key") } },
                    modifier = Modifier.fillMaxWidth())
                // v168: explicit key removal. Since v167 a blank field on save
                // means "keep the stored key", so removal needs its own signal:
                // "aiApiKeyClear": true tells the gateway to wipe the stored key,
                // and the app-side encrypted copy (AiKeyStore) is wiped with it.
                if (key.isNotBlank()) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = {
                            onToggle(JSONObject().put("aiApiKey", "").put("aiApiKeyClear", true))
                            AiKeyStore.clear(ctx)
                            key = ""
                            AyxToast.show(ctx, Lang.t("API key removed"), Toast.LENGTH_SHORT)
                        }) { Text(Lang.t("Remove key"), color = AYX_RED) }
                    }
                }
                OutlinedTextField(model, { model = it }, label = { Text(Lang.t("Model (text)")) }, singleLine = true, shape = uiShapeFor(14), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(sys, { sys = it }, label = { Text(Lang.t("System prompt (optional)")) }, shape = uiShapeFor(14), minLines = 2, maxLines = 4, modifier = Modifier.fillMaxWidth())
            }
        }

    }
}


/**
 * v171 — "Drive Backup" section (v173: moved out of Settings → AI
 * Assistant into its own top-level Settings → Sync page, directly
 * above About — same composable, same wiring). WhatsApp-style: add a Google account
 * ONCE and backups go straight to an "AyX Backup" folder in that
 * account's Drive — no folder picking, ever (this replaces v170's SAF
 * folder picker; backups left in a manually picked folder are simply
 * superseded). Backs up SETTINGS ONLY — API keys + custom prompts,
 * AES-256-GCM encrypted on-device, key file kept beside the backup in
 * Drive (no password, by the user's choice). Login/session data is
 * never part of it. All heavy work runs on IO via [DriveBackup]; this
 * composable only holds display state. Sign-in failures land as calm
 * status-line notes, never crashes (see [GoogleDriveAuth]).
 */
@Composable
internal fun DriveBackupSection() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var status by remember { mutableStateOf(DriveBackup.status(ctx)) }
    var busy by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf<String?>(null) }
    var sessionNote by remember { mutableStateOf<String?>(null) }
    var restorePeek by remember { mutableStateOf<DriveBackup.Peek?>(null) }
    var accountOpen by remember { mutableStateOf(false) }

    fun refresh() { status = DriveBackup.status(ctx) }

    val signInLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        runCatching { GoogleDriveAuth.accountFromResult(result.data) }
            .onSuccess { email ->
                DriveBackup.setAccount(ctx, email)
                note = if (GoogleDriveAuth.hasDrivePermission(ctx))
                    "Google account added — backups now go straight to your Drive."
                else
                    "Account added, but Drive access wasn't allowed — tap “Google account” and allow Drive."
            }
            .onFailure { note = it.message ?: "Sign-in failed — please try again." }
        refresh()
    }

    fun launchSignIn() {
        val problem = GoogleDriveAuth.playServicesProblem(ctx)
        if (problem != null) {
            note = problem
            return
        }
        runCatching { signInLauncher.launch(GoogleDriveAuth.client(ctx).signInIntent) }
            .onFailure { note = GoogleDriveAuth.MSG_SETUP_PENDING }
    }

    /** Backup/Restore gate: signed out → explain, then start sign-in. */
    fun needsSignIn(): Boolean {
        if (status.accountEmail == null) {
            note = "Add your Google account first — one sign-in, then backups go straight to Drive."
            launchSignIn()
            return true
        }
        // Account recorded but Drive scope missing (or the Play-services
        // sign-in state is gone while the stored email lingers): the old
        // code let Backup taps fall through to a "sign in again" message
        // while tapping "Google account" only opened the account dialog
        // (Sign out / Switch / Cancel — no re-consent) — a stuck loop
        // with no way to re-allow Drive. Re-run sign-in instead, so the
        // consent screen (with the Drive scope) appears again.
        if (!GoogleDriveAuth.hasDrivePermission(ctx)) {
            note = "Drive access wasn't allowed — sign in again and allow Drive access."
            launchSignIn()
            return true
        }
        return false
    }

    SettingsGroup(Lang.t("Drive Backup")) {
        ActionRow(
            Icons.Filled.Person, CAT_AI, Lang.t("Google account"),
            status.accountEmail?.let { Lang.f("%s — backups go to this account's Drive", it) }
                ?: Lang.t("Add your Gmail once — no folders to manage")
        ) {
            if (status.accountEmail == null) launchSignIn() else accountOpen = true
        }

        SettingRow(
            Icons.Filled.Sync, CAT_AI, Lang.t("Auto-sync backup"),
            Lang.t("Quietly re-backup whenever a key or prompt changes"),
            status.autoSync
        ) { DriveBackup.setAutoSync(ctx, it); refresh() }

        ActionRow(
            Icons.Filled.CloudUpload, CAT_AI, Lang.t("Backup now"),
            Lang.t("Encrypted backup of API keys & prompts — never login data")
        ) {
            if (!busy && !needsSignIn()) {
                busy = true
                scope.launch {
                    note = runCatching { withContext(Dispatchers.IO) { DriveBackup.backupNow(ctx) } }
                        .getOrElse { it.message ?: "Backup failed" }
                    busy = false
                    refresh()
                }
            }
        }

        ActionRow(
            Icons.Filled.CloudDownload, CAT_AI, Lang.t("Restore from Drive"),
            Lang.t("Read the backup from Drive and apply it here")
        ) {
            if (!busy && !needsSignIn()) {
                busy = true
                scope.launch {
                    val peek = runCatching { withContext(Dispatchers.IO) { DriveBackup.peekBackup(ctx) } }
                    peek.onSuccess { restorePeek = it }
                        .onFailure { note = it.message ?: "Restore failed" }
                    busy = false
                    refresh()
                }
            }
        }

        // v191c: SESSION backup — tap-gated only, encrypted, own file pair.
        // Never auto-syncs (unlike the settings backup above): a login copy
        // must never leave the phone without an explicit tap.
        ActionRow(
            Icons.Filled.CloudUpload, CAT_AI, Lang.t("Backup session"),
            Lang.t("Encrypted copy of your WhatsApp login — restore it on a new phone without a QR scan")
        ) {
            if (!busy && !needsSignIn()) {
                busy = true
                scope.launch {
                    val result = runCatching { withContext(Dispatchers.IO) { SessionBackup.backupSession(ctx) } }
                    sessionNote = result.getOrElse { it.message ?: Lang.t("Session backup failed") }
                    busy = false
                    refresh()
                }
            }
        }


        val statusLine = when {
            busy -> "Working…"
            note != null -> note
            status.lastError != null -> "Last attempt failed: ${status.lastError}"
            status.lastBackupAt > 0L ->
                "Last backup: " + SimpleDateFormat("d MMM yyyy, h:mm a", Locale.US).format(Date(status.lastBackupAt))
            status.accountEmail == null -> "One sign-in and backups save themselves to Drive — no folders, ever."
            else -> Lang.t("Restore needs no key — just sign in with the same Google account.")
        }
        Text(
            statusLine ?: "",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 2.dp, top = 6.dp, bottom = 8.dp),
        )
        Text(
            sessionNote ?: SessionBackup.statusLine(ctx),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 2.dp, bottom = 8.dp),
        )
    }

    if (accountOpen) {
        val email = status.accountEmail ?: ""
        AlertDialog(tonalElevation = 0.dp, 
            onDismissRequest = { accountOpen = false },
            containerColor = dialogBg(),
            shape = uiShapeFor(24),
            title = { Text(Lang.t("Google account")) },
            text = {
                Text(
                    Lang.f("Backups go to the “AyX Backup” folder in %s's Drive. ", email) +
                        Lang.t("Switch to move future backups to another account. Signing out stops ") +
                        Lang.t("Drive backup on this phone — backups already in Drive stay there.")
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    accountOpen = false
                    GoogleDriveAuth.signOut(ctx) {
                        DriveBackup.clearAccount(ctx)
                        note = "Signed out of Google on this phone."
                        refresh()
                    }
                }) { Text(Lang.t("Sign out"), color = AYX_RED) }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        accountOpen = false
                        GoogleDriveAuth.signOut(ctx) {
                            DriveBackup.clearAccount(ctx)
                            refresh()
                            launchSignIn()
                        }
                    }) { Text(Lang.t("Switch account")) }
                    TextButton(onClick = { accountOpen = false }) { Text(Lang.t("Cancel")) }
                }
            },
        )
    }

    if (restorePeek != null) {
        val peek = restorePeek!!
        val whenText = if (peek.createdAt > 0L)
            SimpleDateFormat("d MMM yyyy, h:mm a", Locale.US).format(Date(peek.createdAt))
        else "an unknown date"
        AlertDialog(tonalElevation = 0.dp, 
            onDismissRequest = { restorePeek = null },
            containerColor = dialogBg(),
            shape = uiShapeFor(24),
            title = { Text(Lang.t("Restore settings?")) },
            text = {
                Text(
                    Lang.f("This will replace the current API keys & prompts with the backup from %s ", whenText) +
                        Lang.f("(AyX v%s, %s settings). Your chats and login are not touched.", peek.appVersion, peek.fieldCount)
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    restorePeek = null
                    if (!busy) {
                        busy = true
                        scope.launch {
                            note = runCatching { withContext(Dispatchers.IO) { DriveBackup.restore(ctx) } }
                                .getOrElse { it.message ?: "Restore failed" }
                            busy = false
                            refresh()
                        }
                    }
                }) { Text(Lang.t("Restore")) }
            },
            dismissButton = { TextButton(onClick = { restorePeek = null }) { Text(Lang.t("Cancel")) } },
        )
    }
}


/** AI Lyrics — multiple OpenAI-compatible API configs with automatic failover (tried IN ORDER). */
@Composable
private fun AiLyricsSettings(settings: GatewayClient.Settings, onToggle: (JSONObject) -> Unit) {
    val ctx = LocalContext.current
    var apis by remember(settings.aiLyricsApis) { mutableStateOf(settings.aiLyricsApis) }
    var dlgPrefill by remember { mutableStateOf<GatewayClient.LyricApi?>(null) }
    var migrated by remember { mutableStateOf(false) }

    // One-time migration: the old single key (saved via GroqKeyDialog / API configuration) becomes
    // the first "Groq" entry, so the visible list always matches the actual try order.
    LaunchedEffect(settings.aiLyricsApis, settings.aiApiKey) {
        if (!migrated && settings.aiLyricsApis.isEmpty() && settings.aiApiKey.isNotBlank()) {
            migrated = true
            val entry = GatewayClient.LyricApi("Groq",
                settings.aiApiUrl.ifBlank { Env.GROQ_CHAT_URL },
                settings.aiApiKey, settings.aiModel.ifBlank { "openai/gpt-oss-20b" })
            val arr = org.json.JSONArray().put(lyricApiJson(entry))
            onToggle(JSONObject().put("aiLyricsApis", arr))
        }
    }

    fun save(list: List<GatewayClient.LyricApi>) {
        apis = list
        val arr = org.json.JSONArray()
        list.forEach { arr.put(lyricApiJson(it)) }
        onToggle(JSONObject().put("aiLyricsApis", arr))
        AyxToast.show(ctx, Lang.t("AI Lyrics APIs saved"), Toast.LENGTH_SHORT)
    }

    Text(Lang.t("Lyrics translate tries these IN ORDER — if the first fails, the next is tried automatically. Add Groq, OpenRouter and/or Agent Router keys."),
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(vertical = 4.dp))
    if (apis.isEmpty()) {
        Text(Lang.t("No API added yet — translation will ask you to add one."),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(vertical = 8.dp))
    } else {
        apis.forEachIndexed { i, api ->
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(Lang.f("%s. %s", i + 1, api.name.ifBlank { Lang.t("API") }), style = MaterialTheme.typography.bodyLarge,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(api.url.ifBlank { Lang.t("no URL set") }, style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(Lang.f("model: %s · key: %s", api.model.ifBlank { "—" }, if (api.key.isNotBlank()) "•••••• set" else Lang.t("MISSING")),
                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = { save(apis.filterIndexed { j, _ -> j != i }) }) { AyxIcon(Icons.Filled.Delete, "remove", tint = AYX_RED) }
            }
            if (i < apis.size - 1) HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))
        }
    }
    Spacer(Modifier.height(4.dp))
    // Quick-add with sensible defaults. Agent Router keeps an EMPTY url — the user fills in its endpoint.
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        AssistChip(onClick = { dlgPrefill = GatewayClient.LyricApi("Groq", Env.GROQ_CHAT_URL, "", "openai/gpt-oss-20b") },
            label = { Text(Lang.t("+ Groq")) })
        AssistChip(onClick = { dlgPrefill = GatewayClient.LyricApi("OpenRouter", Env.OPENROUTER_CHAT_URL, "", "openai/gpt-oss-20b") },
            label = { Text(Lang.t("+ OpenRouter")) })
        AssistChip(onClick = { dlgPrefill = GatewayClient.LyricApi("Agent Router", "", "", "") },
            label = { Text(Lang.t("+ Agent Router")) })
    }
    TextButton(onClick = { dlgPrefill = GatewayClient.LyricApi("", "", "", "") }) { Text(Lang.t("+ Add custom API"), color = Color.White) }

    dlgPrefill?.let { pre ->
        AiLyricApiDialog(pre, onDismiss = { dlgPrefill = null }, onSave = { entry -> save(apis + entry); dlgPrefill = null })
    }
}


private fun lyricApiJson(a: GatewayClient.LyricApi): JSONObject =
    JSONObject().put("name", a.name).put("url", a.url).put("key", a.key).put("model", a.model)


/** Add dialog for one AI Lyrics API config. Agent Router is treated as a generic
 * OpenAI-compatible chat-completions endpoint — the user pastes its URL. */
@Composable
private fun AiLyricApiDialog(prefill: GatewayClient.LyricApi, onDismiss: () -> Unit, onSave: (GatewayClient.LyricApi) -> Unit) {
    var name by remember { mutableStateOf(prefill.name) }
    var url by remember { mutableStateOf(prefill.url) }
    var key by remember { mutableStateOf(prefill.key) }
    var model by remember { mutableStateOf(prefill.model) }
    var showKey by remember { mutableStateOf(false) }
    var err by remember { mutableStateOf<String?>(null) }
    @Composable
    fun DarkField(label: String, value: String, onV: (String) -> Unit, pwd: Boolean = false) {
        OutlinedTextField(value, onV, label = { Text(Lang.t(label), color = Color.White.copy(alpha = 0.6f)) }, singleLine = true,
            visualTransformation = if (pwd && !showKey) PasswordVisualTransformation() else VisualTransformation.None,
            trailingIcon = if (pwd) { { IconButton(onClick = { showKey = !showKey }) { Text(if (showKey) Lang.t("Hide") else Lang.t("Show"), color = Color.White.copy(alpha = 0.7f)) } } } else null,
            colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White, cursorColor = Color.White,
                focusedBorderColor = Color.White.copy(alpha = 0.4f), unfocusedBorderColor = Color.White.copy(alpha = 0.2f),
                focusedLabelColor = Color.White.copy(alpha = 0.7f), unfocusedLabelColor = Color.White.copy(alpha = 0.5f)),
            modifier = Modifier.fillMaxWidth())
    }
    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = uiShapeFor(18), color = Color(0xFF161616)) {
            Column(Modifier.padding(18.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(Lang.t("Add AI Lyrics API"), color = Color.White, style = MaterialTheme.typography.titleMedium)
                if (prefill.name == "Agent Router") Text(Lang.t("Agent Router ka OpenAI-compatible chat-completions URL yahan paste karo (uske endpoint ka pata nahi — koi bhi .../chat/completions jaisa URL chalega)."),
                    color = Color.White.copy(alpha = 0.6f), style = MaterialTheme.typography.bodySmall)
                DarkField(Lang.t("Display name"), name, { name = it })
                DarkField(Lang.t("Base URL (chat completions)"), url, { url = it })
                DarkField(Lang.t("API key"), key, { key = it }, pwd = true)
                DarkField(Lang.t("Model"), model, { model = it })
                if (err != null) Text(err!!, color = Color(0xFFFF8A80), style = MaterialTheme.typography.bodySmall)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = onDismiss) { Text(Lang.t("Cancel"), color = Color.White.copy(alpha = 0.7f)) }
                    Spacer(Modifier.size(8.dp))
                    Button(onClick = {
                        if (url.isBlank() || key.isBlank()) { err = Lang.t("URL and API key are required."); return@Button }
                        onSave(GatewayClient.LyricApi(name.trim().ifBlank { "API" }, url.trim(), key.trim(), model.trim()))
                    }) { Text(Lang.t("Save")) }
                }
            }
        }
    }
}


// format the /visiontest result into a readable message for the dialog
private fun fmtVisionTest(r: JSONObject): String {
    val sb = StringBuilder()
    if (r.optBoolean("ok", false)) {
        sb.append("✅ Working!\nVia: ").append(r.optString("via")).append("\n\nAI ne image me dekha:\n\"").append(r.optString("text")).append("\"")
    } else {
        sb.append("❌ ").append(r.optString("error", "Image AI test failed"))
    }
    val rep = r.optJSONArray("report")
    if (rep != null && rep.length() > 0) {
        sb.append("\n\nDetails:")
        for (i in 0 until rep.length()) {
            val o = rep.optJSONObject(i) ?: continue
            sb.append("\n• ").append(o.optString("host")).append(" · ").append(o.optString("model")).append(" → ")
            if (o.optBoolean("ok")) sb.append("OK")
            else sb.append("HTTP ").append(o.optInt("status")).append(" ").append(o.optString("err", "").take(90))
        }
    }
    return sb.toString()
}


// IMAGE AI — its own page: dedicated vision provider + automatic fallback + on-device OCR + key links
@Composable
internal fun ImageAiSettings(settings: GatewayClient.Settings, onToggle: (JSONObject) -> Unit, ctx: Context) {
    val scope = rememberCoroutineScope()
    var vision by remember { mutableStateOf(settings.aiVisionModel) }
    var visionUrl by remember { mutableStateOf(settings.aiVisionApiUrl) }
    var visionKey by remember { mutableStateOf(settings.aiVisionApiKey) }
    var vision2 by remember { mutableStateOf(settings.aiVisionModel2) }
    var vision2Url by remember { mutableStateOf(settings.aiVisionApiUrl2) }
    var vision2Key by remember { mutableStateOf(settings.aiVisionApiKey2) }
    var showKey by remember { mutableStateOf(false) }
    var testing by remember { mutableStateOf(false) }
    var testResult by remember { mutableStateOf<String?>(null) }
    if (settings.customAi.active) {
        Text(Lang.t("Image reading uses your custom provider and selected models."))
        Button(enabled = !testing, onClick = {
            testing = true
            scope.launch { testResult = fmtVisionTest(GatewayClient.visionTest()); testing = false }
        }) { Text(if (testing) Lang.t("Testing…") else Lang.t("Test Image AI")) }
        testResult?.let { Text(Lang.t(it)) }
        return
    }
    fun saveVision() {
        onToggle(JSONObject()
            .put("aiVisionModel", vision.trim()).put("aiVisionApiUrl", visionUrl.trim()).put("aiVisionApiKey", visionKey.trim())
            .put("aiVisionModel2", vision2.trim()).put("aiVisionApiUrl2", vision2Url.trim()).put("aiVisionApiKey2", vision2Key.trim()))
        AyxToast.show(ctx, Lang.t("Image AI saved"), Toast.LENGTH_SHORT)
    }
    StyledSurface(shape = uiShapeFor(20), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.38f), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(Lang.t("Image AI"), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                FilledTonalButton(onClick = { saveVision() }) { Text(Lang.t("Save")) }
            }
            Text(Lang.t("Images now work without any API key (free). Add your Gemini/OpenRouter key below to use it first; otherwise the free one is used automatically."),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

            SettingRow(Icons.Filled.Image, Color(0xFF4DD07A), Lang.t("Free image AI (no key)"), Lang.t("Understands images without an API key — default ON"), settings.aiImageFree) { onToggle(JSONObject().put("aiImageFree", it)) }

            // Self-test: tap to see if the AI can actually SEE an image (and the exact error if not)
            Button(onClick = {
                testing = true
                scope.launch { val r = GatewayClient.visionTest(); testResult = fmtVisionTest(r); testing = false }
            }, enabled = !testing, modifier = Modifier.fillMaxWidth()) {
                Text(if (testing) Lang.t("Testing… (thoda ruk)") else Lang.t("Test Image AI"))
            }
            Text(Lang.t("Tap Save first, then Test. This shows whether the AI can see the image (and what the error is)."),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

            Text(Lang.t("PROVIDER 1"), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            LinkRow(Icons.Filled.Language, Color(0xFF4DD07A), Lang.t("Get Gemini key"), Lang.t("aistudio.google.com → tap to create key")) { openUrl(ctx, "https://aistudio.google.com/apikey") }
            FilledTonalButton(onClick = {
                visionUrl = Env.GEMINI_CHAT_URL
                vision = "gemini-flash-latest, gemini-3-flash, gemini-2.5-flash, gemini-2.0-flash"
                AyxToast.show(ctx, Lang.t("Gemini filled — paste your key and Save"), Toast.LENGTH_LONG)
            }) { Text(Lang.t("Use Gemini (free)")) }
            OutlinedTextField(vision, { vision = it }, label = { Text(Lang.t("Vision model(s) — comma se multiple")) }, singleLine = true, shape = uiShapeFor(14), modifier = Modifier.fillMaxWidth())
            OutlinedTextField(visionUrl, { visionUrl = it }, label = { Text(Lang.t("Vision API URL")) }, singleLine = true, shape = uiShapeFor(14), modifier = Modifier.fillMaxWidth())
            OutlinedTextField(visionKey, { visionKey = it }, label = { Text(Lang.t("Vision API key")) }, singleLine = true, shape = uiShapeFor(14),
                visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = { IconButton(onClick = { showKey = !showKey }) { AyxIcon(if (showKey) Icons.Filled.VisibilityOff else Icons.Filled.Visibility, "toggle key") } },
                modifier = Modifier.fillMaxWidth())

            HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))
            Text(Lang.t("PROVIDER 2 — fallback (jab pehla down ho)"), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            LinkRow(Icons.Filled.Language, Color(0xFFFFB26B), Lang.t("Get OpenRouter key"), Lang.t("openrouter.ai → tap to create key")) { openUrl(ctx, "https://openrouter.ai/keys") }
            FilledTonalButton(onClick = {
                vision2Url = Env.OPENROUTER_CHAT_URL
                vision2 = "google/gemini-2.0-flash-exp:free, qwen/qwen2.5-vl-72b-instruct:free, meta-llama/llama-3.2-11b-vision-instruct:free"
                AyxToast.show(ctx, Lang.t("OpenRouter filled — paste your key and Save"), Toast.LENGTH_LONG)
            }) { Text(Lang.t("Use OpenRouter (free)")) }
            OutlinedTextField(vision2, { vision2 = it }, label = { Text(Lang.t("Fallback model(s) — comma se multiple")) }, singleLine = true, shape = uiShapeFor(14), modifier = Modifier.fillMaxWidth())
            OutlinedTextField(vision2Url, { vision2Url = it }, label = { Text(Lang.t("Fallback API URL")) }, singleLine = true, shape = uiShapeFor(14), modifier = Modifier.fillMaxWidth())
            OutlinedTextField(vision2Key, { vision2Key = it }, label = { Text(Lang.t("Fallback API key")) }, singleLine = true, shape = uiShapeFor(14),
                visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth())

            HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))
            SettingRow(Icons.Filled.TextFields, Color(0xFF80DEEA), Lang.t("Read image text on phone"), Lang.t("Offline & unlimited. Screenshot/text image ka reply tab bhi jab vision API down ho."), settings.aiImageOcr) { onToggle(JSONObject().put("aiImageOcr", it)) }

            FilledTonalButton(onClick = { saveVision() }, modifier = Modifier.align(Alignment.End)) { Text(Lang.t("Save")) }
        }
    }

    if (testResult != null) {
        AlertDialog(tonalElevation = 0.dp, 
            onDismissRequest = { testResult = null },
            containerColor = dialogBg(),
            title = { Text(Lang.t("Image AI test")) },
            text = { Text(testResult ?: "", style = MaterialTheme.typography.bodySmall) },
            confirmButton = { TextButton(onClick = { testResult = null }) { Text(Lang.t("OK")) } }
        )
    }
}


@Composable
internal fun WallpaperSettings(ctx: Context, version: Int, onPickWallpaper: () -> Unit, onRemoveWallpaper: () -> Unit) {
    // decode keyed on `version` so the preview refreshes instantly after set/remove (no leave & reopen)
    val wp = remember(version) { val f = File(ctx.filesDir, "wallpaper.jpg"); if (f.exists()) MediaTools.decodeDisplayBitmap(f, 1440)?.asImageBitmap() else null }
    Text(Lang.t("PREVIEW"), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(start = 6.dp))
    Box(Modifier.fillMaxWidth().height(200.dp).clip(uiShapeFor(20)).background(if (wp == null) Color(0xFF0E1621) else Color.Black)) {
        if (wp != null) Image(wp, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        Column(Modifier.fillMaxSize().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Surface(shape = uiShapeFor(14), color = Color(0xFF2C2C2E)) {
                Text(Lang.t("Hey! 👋"), color = Color.White, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                Surface(shape = uiShapeFor(14), color = IOS_BLUE) {
                    Text(Lang.t("This is your wallpaper"), color = Color.White, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp))
                }
            }
        }
    }
    Button(onClick = onPickWallpaper, modifier = Modifier.fillMaxWidth()) { Text(Lang.t("Set wallpaper from gallery")) }
    OutlinedButton(onClick = onRemoveWallpaper, modifier = Modifier.fillMaxWidth()) { Text(Lang.t("Remove wallpaper")) }
    Text(Lang.t("Wallpaper shows behind all chats and applies immediately."), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}
