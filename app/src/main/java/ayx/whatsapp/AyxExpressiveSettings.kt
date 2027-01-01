package ayx.whatsapp

import android.content.Context
import android.content.SharedPreferences
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.Gesture
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.SwipeLeft
import androidx.compose.material.icons.filled.SwipeRight
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.roundToInt

// ── Shared preference stores (fast, zero-lag, isolated) ──────────────────────

object AyxGesturesPrefs {
    private const val PREF = "ayx_gestures_v1"
    private var prefs: SharedPreferences? = null

    val swipeReply = mutableStateOf(true)
    val swipeBack = mutableStateOf(true)
    val swipeDir = mutableStateOf("left_reply")       // "left_reply" | "right_reply"
    val doubleTapAction = mutableStateOf("react")     // "react" | "reply" | "translate" | "off"
    val pullDownArchive = mutableStateOf(false)
    val swipeDownDismiss = mutableStateOf(true)
    val pinchZoom = mutableStateOf(true)
    val edgeSensitivityDp = mutableIntStateOf(40)
    val hapticsOn = mutableStateOf(true)
    val swipeUpLockVoice = mutableStateOf(true)
    val longPressPreview = mutableStateOf(true)

    fun ensure(ctx: Context) {
        if (prefs != null) return
        val p = ctx.applicationContext.getSharedPreferences(PREF, Context.MODE_PRIVATE)
        prefs = p
        swipeReply.value = p.getBoolean("swipeReply", true)
        swipeBack.value = p.getBoolean("swipeBack", true)
        swipeDir.value = p.getString("swipeDir", "left_reply") ?: "left_reply"
        doubleTapAction.value = p.getString("doubleTapAction", "react") ?: "react"
        pullDownArchive.value = p.getBoolean("pullDownArchive", false)
        swipeDownDismiss.value = p.getBoolean("swipeDownDismiss", true)
        pinchZoom.value = p.getBoolean("pinchZoom", true)
        edgeSensitivityDp.intValue = p.getInt("edgeSensitivityDp", 40).coerceIn(20, 80)
        hapticsOn.value = p.getBoolean("hapticsOn", true)
        swipeUpLockVoice.value = p.getBoolean("swipeUpLockVoice", true)
        longPressPreview.value = p.getBoolean("longPressPreview", true)
    }

    fun save() {
        prefs?.edit()
            ?.putBoolean("swipeReply", swipeReply.value)
            ?.putBoolean("swipeBack", swipeBack.value)
            ?.putString("swipeDir", swipeDir.value)
            ?.putString("doubleTapAction", doubleTapAction.value)
            ?.putBoolean("pullDownArchive", pullDownArchive.value)
            ?.putBoolean("swipeDownDismiss", swipeDownDismiss.value)
            ?.putBoolean("pinchZoom", pinchZoom.value)
            ?.putInt("edgeSensitivityDp", edgeSensitivityDp.intValue)
            ?.putBoolean("hapticsOn", hapticsOn.value)
            ?.putBoolean("swipeUpLockVoice", swipeUpLockVoice.value)
            ?.putBoolean("longPressPreview", longPressPreview.value)
            ?.apply()
    }
}

object AyxComposerPrefs {
    private const val PREF = "ayx_composer_v1"
    private var prefs: SharedPreferences? = null

    val enterSends = mutableStateOf(false)
    val multiline = mutableStateOf(true)
    val maxLines = mutableIntStateOf(5)
    val showCamera = mutableStateOf(true)
    val showAttach = mutableStateOf(true)
    val showEmojiSticker = mutableStateOf(true)
    val showMic = mutableStateOf(true)
    val roundVideoToggle = mutableStateOf(false)
    val confirmMediaSend = mutableStateOf(true)
    val saveDrafts = mutableStateOf(true)
    val smoothSendAnim = mutableStateOf(true)
    val longPressSendMenu = mutableStateOf(true)

    fun ensure(ctx: Context) {
        if (prefs != null) return
        val p = ctx.applicationContext.getSharedPreferences(PREF, Context.MODE_PRIVATE)
        prefs = p
        enterSends.value = p.getBoolean("enterSends", false)
        multiline.value = p.getBoolean("multiline", true)
        maxLines.intValue = p.getInt("maxLines", 5).coerceIn(2, 8)
        showCamera.value = p.getBoolean("showCamera", true)
        showAttach.value = p.getBoolean("showAttach", true)
        showEmojiSticker.value = p.getBoolean("showEmojiSticker", true)
        showMic.value = p.getBoolean("showMic", true)
        roundVideoToggle.value = p.getBoolean("roundVideoToggle", false)
        confirmMediaSend.value = p.getBoolean("confirmMediaSend", true)
        saveDrafts.value = p.getBoolean("saveDrafts", true)
        smoothSendAnim.value = p.getBoolean("smoothSendAnim", true)
        longPressSendMenu.value = p.getBoolean("longPressSendMenu", true)
    }

    fun save() {
        prefs?.edit()
            ?.putBoolean("enterSends", enterSends.value)
            ?.putBoolean("multiline", multiline.value)
            ?.putInt("maxLines", maxLines.intValue)
            ?.putBoolean("showCamera", showCamera.value)
            ?.putBoolean("showAttach", showAttach.value)
            ?.putBoolean("showEmojiSticker", showEmojiSticker.value)
            ?.putBoolean("showMic", showMic.value)
            ?.putBoolean("roundVideoToggle", roundVideoToggle.value)
            ?.putBoolean("confirmMediaSend", confirmMediaSend.value)
            ?.putBoolean("saveDrafts", saveDrafts.value)
            ?.putBoolean("smoothSendAnim", smoothSendAnim.value)
            ?.putBoolean("longPressSendMenu", longPressSendMenu.value)
            ?.apply()
    }
}

object AyxChatStylePrefs {
    private const val PREF = "ayx_chat_style_v1"
    private var prefs: SharedPreferences? = null

    val msgSpacingDp = mutableIntStateOf(6)
    val showGroupAvatars = mutableStateOf(true)
    val showDirectAvatars = mutableStateOf(false)
    val timestampPos = mutableStateOf("inside")       // "inside" | "outside"
    val senderNameColors = mutableStateOf(true)
    val datePillFloating = mutableStateOf(true)
    val compactChatList = mutableStateOf(false)
    val linkPreviews = mutableStateOf(true)
    val mediaCornerDp = mutableIntStateOf(16)
    val tickStyle = mutableStateOf("classic")         // "classic" | "minimal" | "dots"

    fun ensure(ctx: Context) {
        if (prefs != null) return
        val p = ctx.applicationContext.getSharedPreferences(PREF, Context.MODE_PRIVATE)
        prefs = p
        msgSpacingDp.intValue = p.getInt("msgSpacingDp", 6).coerceIn(2, 14)
        showGroupAvatars.value = p.getBoolean("showGroupAvatars", true)
        showDirectAvatars.value = p.getBoolean("showDirectAvatars", false)
        timestampPos.value = p.getString("timestampPos", "inside") ?: "inside"
        senderNameColors.value = p.getBoolean("senderNameColors", true)
        datePillFloating.value = p.getBoolean("datePillFloating", true)
        compactChatList.value = p.getBoolean("compactChatList", false)
        linkPreviews.value = p.getBoolean("linkPreviews", true)
        mediaCornerDp.intValue = p.getInt("mediaCornerDp", 16).coerceIn(6, 26)
        tickStyle.value = p.getString("tickStyle", "classic") ?: "classic"
    }

    fun save() {
        prefs?.edit()
            ?.putInt("msgSpacingDp", msgSpacingDp.intValue)
            ?.putBoolean("showGroupAvatars", showGroupAvatars.value)
            ?.putBoolean("showDirectAvatars", showDirectAvatars.value)
            ?.putString("timestampPos", timestampPos.value)
            ?.putBoolean("senderNameColors", senderNameColors.value)
            ?.putBoolean("datePillFloating", datePillFloating.value)
            ?.putBoolean("compactChatList", compactChatList.value)
            ?.putBoolean("linkPreviews", linkPreviews.value)
            ?.putInt("mediaCornerDp", mediaCornerDp.intValue)
            ?.putString("tickStyle", tickStyle.value)
            ?.apply()
    }
}

/**
 * Downloadable quantized Whisper Tiny model manager (~41.5 MB Q8_0 / ~30.7 MB Q5_1).
 * Downloads & verifies the real model file into app-private storage (filesDir/whisper).
 * Note: This APK does not bundle a native libwhisper.so runtime to stay compact (~58 MB),
 * so active voice-note transcription runs via the user's configured Whisper/Gemini API key.
 */
object AyxVoiceToTextStore {
    private const val PREF = "ayx_vtt_v1"
    private const val Q8_NAME = "ggml-tiny-q8_0.bin"
    private const val Q8_URL = "https://huggingface.co/ggerganov/whisper.cpp/resolve/main/ggml-tiny-q8_0.bin"
    const val Q8_SIZE_MB = 42

    private const val Q5_NAME = "ggml-tiny-q5_1.bin"
    private const val Q5_URL = "https://huggingface.co/ggerganov/whisper.cpp/resolve/main/ggml-tiny-q5_1.bin"
    const val Q5_SIZE_MB = 31

    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private var prefs: SharedPreferences? = null

    val enabled = mutableStateOf(false)
    val autoTranscribe = mutableStateOf(false)
    val modelVariant = mutableStateOf("q8")          // "q8" | "q5"
    val modelLang = mutableStateOf("auto")           // "auto" | "app"
    val downloadedVariant = mutableStateOf("")
    val downloadedBytes = mutableStateOf(0L)
    val downloadProgress = mutableFloatStateOf(-1f)
    val downloadError = mutableStateOf("")

    private fun dir(ctx: Context): File = File(ctx.filesDir, "whisper").apply { if (!exists()) mkdirs() }

    fun ensure(ctx: Context) {
        if (prefs == null) {
            val p = ctx.applicationContext.getSharedPreferences(PREF, Context.MODE_PRIVATE)
            prefs = p
            enabled.value = p.getBoolean("enabled", false)
            autoTranscribe.value = p.getBoolean("autoTranscribe", false)
            modelVariant.value = p.getString("modelVariant", "q8") ?: "q8"
            modelLang.value = p.getString("modelLang", "auto") ?: "auto"
        }
        refreshFiles(ctx)
    }

    fun refreshFiles(ctx: Context) {
        val q8 = File(dir(ctx), Q8_NAME)
        val q5 = File(dir(ctx), Q5_NAME)
        when {
            q8.isFile && q8.length() > 35_000_000L -> {
                downloadedVariant.value = "q8"
                downloadedBytes.value = q8.length()
            }
            q5.isFile && q5.length() > 25_000_000L -> {
                downloadedVariant.value = "q5"
                downloadedBytes.value = q5.length()
            }
            else -> {
                downloadedVariant.value = ""
                downloadedBytes.value = 0L
            }
        }
    }

    fun save() {
        prefs?.edit()
            ?.putBoolean("enabled", enabled.value)
            ?.putBoolean("autoTranscribe", autoTranscribe.value)
            ?.putString("modelVariant", modelVariant.value)
            ?.putString("modelLang", modelLang.value)
            ?.apply()
    }

    fun download(ctx: Context, variant: String, onDone: (Boolean, String) -> Unit) {
        if (downloadProgress.floatValue >= 0f) return
        val appCtx = ctx.applicationContext
        val (url, name) = if (variant == "q5") Q5_URL to Q5_NAME else Q8_URL to Q8_NAME
        downloadError.value = ""
        downloadProgress.floatValue = 0.02f
        scope.launch {
            val target = File(dir(appCtx), name)
            val tmp = File(dir(appCtx), "$name.part")
            try {
                var cur = url
                var hops = 0
                while (hops < 6) {
                    val conn = (URL(cur).openConnection() as HttpURLConnection).apply {
                        connectTimeout = 15_000
                        readTimeout = 40_000
                        instanceFollowRedirects = true
                        setRequestProperty("User-Agent", "WhatsAyX/${BuildConfig.VERSION_NAME}")
                    }
                    val code = conn.responseCode
                    if (code in listOf(301, 302, 303, 307, 308)) {
                        cur = conn.getHeaderField("Location") ?: throw IllegalStateException("Redirect missing")
                        conn.disconnect()
                        hops++
                        continue
                    }
                    if (code !in 200..299) {
                        conn.disconnect()
                        throw IllegalStateException("HTTP $code")
                    }
                    val total = conn.contentLengthLong.coerceAtLeast(1L)
                    var read = 0L
                    try {
                        conn.inputStream.use { inp ->
                            FileOutputStream(tmp).use { out ->
                                val buf = ByteArray(128 * 1024)
                                while (true) {
                                    val n = inp.read(buf)
                                    if (n < 0) break
                                    out.write(buf, 0, n)
                                    read += n
                                    downloadProgress.floatValue = (read.toFloat() / total.toFloat()).coerceIn(0.02f, 0.99f)
                                }
                            }
                        }
                    } finally {
                        conn.disconnect()
                    }
                    break
                }
                if (tmp.length() < 20_000_000L) throw IllegalStateException("Downloaded file incomplete")
                // Keep only one active Whisper Tiny variant to save space
                dir(appCtx).listFiles()?.filter { it != tmp }?.forEach { runCatching { it.delete() } }
                if (!tmp.renameTo(target)) throw IllegalStateException("Could not save model")
                withContext(Dispatchers.Main) {
                    modelVariant.value = variant
                    enabled.value = true
                    save()
                    refreshFiles(appCtx)
                    downloadProgress.floatValue = -1f
                    onDone(true, "Whisper Tiny model saved (${target.length() / (1024 * 1024)} MB)")
                }
            } catch (e: Exception) {
                tmp.delete()
                withContext(Dispatchers.Main) {
                    downloadProgress.floatValue = -1f
                    val msg = e.message ?: "Download failed"
                    downloadError.value = msg
                    onDone(false, msg)
                }
            }
        }
    }

    fun delete(ctx: Context) {
        dir(ctx).listFiles()?.forEach { runCatching { it.delete() } }
        refreshFiles(ctx)
        enabled.value = false
        autoTranscribe.value = false
        save()
    }
}

// ── Reusable Expressive Folder Row ───────────────────────────────────────────

@Composable
internal fun AyxSettingsFolderRow(
    icon: ImageVector,
    tint: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(40.dp).clip(RoundedCornerShape(13.dp)).background(tint.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center,
        ) {
            AyxIcon(icon, null, tint = tint, modifier = Modifier.size(21.dp))
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(Lang.t(title), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Text(Lang.t(subtitle), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
        AyxIcon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

// ── 1. Gestures (PINNED live preview + scrollable settings) ──────────────────

@Composable
internal fun AyxGesturesSettingsPage(topInset: Dp = 0.dp) {
    val ctx = LocalContext.current
    LaunchedEffect(Unit) { AyxGesturesPrefs.ensure(ctx) }
    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f

    Column(Modifier.fillMaxSize().padding(top = topInset)) {
        // PINNED Preview — stays visible while scrolling!
        Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
            Column(
                Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(if (dark) Color(0xFF13151B) else Color(0xFFEDF1F7))
                    .border(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f), RoundedCornerShape(22.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(Lang.t("Live Preview"), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    Text(
                        "${if (AyxGesturesPrefs.swipeDir.value == "left_reply") "← Reply · → Back" else "→ Reply · ← Back"} · ${AyxGesturesPrefs.edgeSensitivityDp.intValue}dp",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (AyxGesturesPrefs.swipeBack.value) {
                        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)) {
                            AyxIcon(Icons.Filled.SwipeRight, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(7.dp).size(16.dp))
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (dark) Color(0xFF232630) else Color.White,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(
                            if (AyxGesturesPrefs.doubleTapAction.value == "off") "Swipe or tap to test gesture"
                            else "Double-tap: ${AyxGesturesPrefs.doubleTapAction.value}",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        )
                    }
                    if (AyxGesturesPrefs.swipeReply.value) {
                        Surface(shape = CircleShape, color = Color(0xFF25D366).copy(alpha = 0.18f)) {
                            AyxIcon(Icons.Filled.SwipeLeft, null, tint = Color(0xFF25D366), modifier = Modifier.padding(7.dp).size(16.dp))
                        }
                    }
                }
            }
        }
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item(key = "g_core") {
                SettingsGroup(Lang.t("Chat Swipes")) {
                    UiToggleRow(Icons.Filled.SwipeLeft, Color(0xFF25D366), Lang.t("Swipe to reply"), Lang.t("Swipe any message bubble to quote-reply"), AyxGesturesPrefs.swipeReply.value) { AyxGesturesPrefs.swipeReply.value = it; AyxGesturesPrefs.save() }
                    UiDivider()
                    UiToggleRow(Icons.Filled.SwipeRight, Color(0xFF82AAFF), Lang.t("Swipe to go back"), Lang.t("Return smoothly to Home with interactive slide"), AyxGesturesPrefs.swipeBack.value) { AyxGesturesPrefs.swipeBack.value = it; AyxGesturesPrefs.save() }
                    UiDivider()
                    Column(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp)) {
                        Text(Lang.t("Swipe direction"), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(selected = AyxGesturesPrefs.swipeDir.value == "left_reply", onClick = { AyxGesturesPrefs.swipeDir.value = "left_reply"; AyxGesturesPrefs.save() }, label = { Text("Left = Reply") })
                            FilterChip(selected = AyxGesturesPrefs.swipeDir.value == "right_reply", onClick = { AyxGesturesPrefs.swipeDir.value = "right_reply"; AyxGesturesPrefs.save() }, label = { Text("Right = Reply") })
                        }
                    }
                    UiDivider()
                    Column(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(Lang.t("Edge sensitivity"), style = MaterialTheme.typography.bodyMedium)
                            Text("${AyxGesturesPrefs.edgeSensitivityDp.intValue}dp", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                        }
                        Slider(
                            value = AyxGesturesPrefs.edgeSensitivityDp.intValue.toFloat(),
                            onValueChange = { AyxGesturesPrefs.edgeSensitivityDp.intValue = it.roundToInt() },
                            onValueChangeFinished = { AyxGesturesPrefs.save() },
                            valueRange = 20f..80f,
                        )
                    }
                }
            }
            item(key = "g_tap") {
                SettingsGroup(Lang.t("Tap & Hold")) {
                    Column(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp)) {
                        Text(Lang.t("Double-tap message"), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("react" to "React", "reply" to "Reply", "translate" to "Translate", "off" to "Off").forEach { (id, lbl) ->
                                FilterChip(selected = AyxGesturesPrefs.doubleTapAction.value == id, onClick = { AyxGesturesPrefs.doubleTapAction.value = id; AyxGesturesPrefs.save() }, label = { Text(lbl) })
                            }
                        }
                    }
                    UiDivider()
                    UiToggleRow(Icons.Filled.TouchApp, Color(0xFFFFB26B), Lang.t("Long-press quick preview"), Lang.t("Blurred floating menu on home, status & chat"), AyxGesturesPrefs.longPressPreview.value) { AyxGesturesPrefs.longPressPreview.value = it; AyxGesturesPrefs.save() }
                    UiDivider()
                    UiToggleRow(Icons.Filled.Vibration, Color(0xFFFF7EB6), Lang.t("Haptic feedback"), Lang.t("Light vibration when gestures trigger"), AyxGesturesPrefs.hapticsOn.value) { AyxGesturesPrefs.hapticsOn.value = it; AyxGesturesPrefs.save() }
                }
            }
            item(key = "g_media") {
                SettingsGroup(Lang.t("Media & Voice")) {
                    UiToggleRow(Icons.Filled.Gesture, Color(0xFF4DD0C4), Lang.t("Swipe down to close media"), Lang.t("Dismiss photo, video & status sheets with drag"), AyxGesturesPrefs.swipeDownDismiss.value) { AyxGesturesPrefs.swipeDownDismiss.value = it; AyxGesturesPrefs.save() }
                    UiDivider()
                    UiToggleRow(Icons.Filled.Tune, Color(0xFFB69DF8), Lang.t("Pinch to zoom"), Lang.t("Smooth two-finger zoom inside media viewer"), AyxGesturesPrefs.pinchZoom.value) { AyxGesturesPrefs.pinchZoom.value = it; AyxGesturesPrefs.save() }
                    UiDivider()
                    UiToggleRow(Icons.Filled.Mic, Color(0xFF25D366), Lang.t("Swipe up to lock voice"), Lang.t("Hands-free voice recording lock"), AyxGesturesPrefs.swipeUpLockVoice.value) { AyxGesturesPrefs.swipeUpLockVoice.value = it; AyxGesturesPrefs.save() }
                    UiDivider()
                    UiToggleRow(Icons.Filled.Chat, Color(0xFF82AAFF), Lang.t("Pull down on Home"), Lang.t("Reveal quick search or archived chats"), AyxGesturesPrefs.pullDownArchive.value) { AyxGesturesPrefs.pullDownArchive.value = it; AyxGesturesPrefs.save() }
                }
            }
        }
    }
}

// ── 2. Message Box & Sending (PINNED live preview + scrollable settings) ────

@Composable
internal fun AyxComposerSettingsPage(topInset: Dp = 0.dp) {
    val ctx = LocalContext.current
    LaunchedEffect(Unit) { AyxComposerPrefs.ensure(ctx) }
    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f

    Column(Modifier.fillMaxSize().padding(top = topInset)) {
        // PINNED Live Composer Preview — stays visible while scrolling!
        Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
            Row(
                Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(28.dp))
                    .background(if (dark) Color(0xFF161920) else Color.White)
                    .border(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f), RoundedCornerShape(28.dp))
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (AyxComposerPrefs.showEmojiSticker.value) AyxIcon(Icons.Filled.EmojiEmotions, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(21.dp))
                Text(
                    "Message · max ${AyxComposerPrefs.maxLines.intValue} lines",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f),
                )
                if (AyxComposerPrefs.showAttach.value) AyxIcon(Icons.Filled.AttachFile, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
                if (AyxComposerPrefs.showCamera.value) AyxIcon(Icons.Filled.PhotoCamera, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
                Box(Modifier.size(34.dp).clip(CircleShape).background(Color(0xFF25D366)), contentAlignment = Alignment.Center) {
                    AyxIcon(
                        if (AyxComposerPrefs.showMic.value && !AyxComposerPrefs.enterSends.value) Icons.Filled.Mic else Icons.AutoMirrored.Filled.Send,
                        null, tint = Color(0xFF0A120D), modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item(key = "c_btns") {
                SettingsGroup(Lang.t("Composer Buttons")) {
                    UiToggleRow(Icons.Filled.EmojiEmotions, Color(0xFFFFB26B), Lang.t("Emoji & stickers"), Lang.t("Show emoji/sticker picker icon in box"), AyxComposerPrefs.showEmojiSticker.value) { AyxComposerPrefs.showEmojiSticker.value = it; AyxComposerPrefs.save() }
                    UiDivider()
                    UiToggleRow(Icons.Filled.AttachFile, Color(0xFF82AAFF), Lang.t("Attach button"), Lang.t("Show gallery & files attachment icon"), AyxComposerPrefs.showAttach.value) { AyxComposerPrefs.showAttach.value = it; AyxComposerPrefs.save() }
                    UiDivider()
                    UiToggleRow(Icons.Filled.PhotoCamera, Color(0xFF4DD0C4), Lang.t("Camera button"), Lang.t("Quick camera shortcut inside composer"), AyxComposerPrefs.showCamera.value) { AyxComposerPrefs.showCamera.value = it; AyxComposerPrefs.save() }
                    UiDivider()
                    UiToggleRow(Icons.Filled.Mic, Color(0xFF25D366), Lang.t("Voice note button"), Lang.t("Show microphone button when text is empty"), AyxComposerPrefs.showMic.value) { AyxComposerPrefs.showMic.value = it; AyxComposerPrefs.save() }
                    UiDivider()
                    UiToggleRow(Icons.Filled.GraphicEq, Color(0xFFFF7EB6), Lang.t("Round video toggle"), Lang.t("Tap mic to switch between voice & video note"), AyxComposerPrefs.roundVideoToggle.value) { AyxComposerPrefs.roundVideoToggle.value = it; AyxComposerPrefs.save() }
                }
            }
            item(key = "c_send") {
                SettingsGroup(Lang.t("Sending Behavior")) {
                    UiToggleRow(Icons.Filled.Keyboard, Color(0xFFB69DF8), Lang.t("Enter key sends"), Lang.t("Press keyboard Enter to send immediately"), AyxComposerPrefs.enterSends.value) { AyxComposerPrefs.enterSends.value = it; AyxComposerPrefs.save() }
                    UiDivider()
                    UiToggleRow(Icons.Filled.TextFields, Color(0xFF82AAFF), Lang.t("Multiline box"), Lang.t("Expand composer smoothly as you type"), AyxComposerPrefs.multiline.value) { AyxComposerPrefs.multiline.value = it; AyxComposerPrefs.save() }
                    UiDivider()
                    Column(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(Lang.t("Max visible lines"), style = MaterialTheme.typography.bodyMedium)
                            Text("${AyxComposerPrefs.maxLines.intValue}", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                        }
                        Slider(
                            value = AyxComposerPrefs.maxLines.intValue.toFloat(),
                            onValueChange = { AyxComposerPrefs.maxLines.intValue = it.roundToInt() },
                            onValueChangeFinished = { AyxComposerPrefs.save() },
                            valueRange = 2f..8f,
                        )
                    }
                    UiDivider()
                    UiToggleRow(Icons.AutoMirrored.Filled.Send, Color(0xFF25D366), Lang.t("Smooth send animation"), Lang.t("Fluid bubble launch from composer"), AyxComposerPrefs.smoothSendAnim.value) { AyxComposerPrefs.smoothSendAnim.value = it; AyxComposerPrefs.save() }
                    UiDivider()
                    UiToggleRow(Icons.Filled.Tune, Color(0xFFFFB26B), Lang.t("Long-press send menu"), Lang.t("Schedule, Send When Online & Silent send"), AyxComposerPrefs.longPressSendMenu.value) { AyxComposerPrefs.longPressSendMenu.value = it; AyxComposerPrefs.save() }
                    UiDivider()
                    UiToggleRow(Icons.Filled.Chat, Color(0xFF4DD0C4), Lang.t("Confirm before sending media"), Lang.t("Always open preview before sending photos/videos"), AyxComposerPrefs.confirmMediaSend.value) { AyxComposerPrefs.confirmMediaSend.value = it; AyxComposerPrefs.save() }
                    UiDivider()
                    UiToggleRow(Icons.Filled.DoneAll, Color(0xFF6BA8FF), Lang.t("Auto-save drafts"), Lang.t("Keep unsent messages per chat"), AyxComposerPrefs.saveDrafts.value) { AyxComposerPrefs.saveDrafts.value = it; AyxComposerPrefs.save() }
                }
            }
        }
    }
}

// ── 3. Chat Style (PINNED live preview + scrollable settings) ────────────────

@Composable
internal fun AyxChatStyleSettingsPage(topInset: Dp = 0.dp) {
    val ctx = LocalContext.current
    LaunchedEffect(Unit) { AyxChatStylePrefs.ensure(ctx) }
    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val bCorner = AyxUiPrefs.bubbleCornerDp.intValue.dp
    val spacing = AyxChatStylePrefs.msgSpacingDp.intValue.dp

    Column(Modifier.fillMaxSize().padding(top = topInset)) {
        // PINNED Live Chat Preview — stays visible while scrolling!
        Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
            Column(
                Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(Brush.verticalGradient(listOf(if (dark) Color(0xFF141822) else Color(0xFFE7EEF6), if (dark) Color(0xFF0C0E14) else Color(0xFFF3F6FA))))
                    .border(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f), RoundedCornerShape(22.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(spacing),
            ) {
                if (AyxChatStylePrefs.datePillFloating.value) {
                    Surface(shape = CircleShape, color = Color.Black.copy(alpha = 0.45f), modifier = Modifier.align(Alignment.CenterHorizontally)) {
                        Text("Today", color = Color.White, fontSize = 10.sp, modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp))
                    }
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (AyxChatStylePrefs.showGroupAvatars.value) {
                        Box(Modifier.size(24.dp).clip(CircleShape).background(Color(0xFF6B8AFF)), contentAlignment = Alignment.Center) {
                            Text("A", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    Surface(
                        color = if (dark) Color(0xFF232732) else Color.White,
                        shape = RoundedCornerShape(bCorner, bCorner, bCorner, (bCorner * 0.35f).coerceAtLeast(4.dp)),
                    ) {
                        Column(Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                            if (AyxChatStylePrefs.senderNameColors.value) Text("Aarav", color = Color(0xFF4DD0C4), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            Text("Smooth chat style preview!", fontSize = 12.sp)
                        }
                    }
                    if (AyxChatStylePrefs.timestampPos.value == "outside") {
                        Text("10:34", fontSize = 9.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.Bottom) {
                    if (AyxChatStylePrefs.timestampPos.value == "outside") {
                        Text("10:35 ", fontSize = 9.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Surface(
                        color = Color(0xFF25D366).copy(alpha = if (dark) 0.28f else 0.85f),
                        shape = RoundedCornerShape(bCorner, bCorner, (bCorner * 0.35f).coerceAtLeast(4.dp), bCorner),
                    ) {
                        Row(Modifier.padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Looks ultra clean", fontSize = 12.sp, color = if (dark) Color.White else Color(0xFF0A120D))
                            val tickMark = when (AyxChatStylePrefs.tickStyle.value) {
                                "minimal" -> "✓"
                                "dots" -> "••"
                                else -> "✓✓"
                            }
                            Text(tickMark, fontSize = 10.sp, color = if (dark) Color(0xFF7BE8A6) else Color(0xFF0D4D28))
                        }
                    }
                }
            }
        }
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item(key = "cs_dim") {
                SettingsGroup(Lang.t("Layout & Spacing")) {
                    Column(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(Lang.t("Bubble roundness"), style = MaterialTheme.typography.bodyMedium)
                            Text("${AyxUiPrefs.bubbleCornerDp.intValue}dp", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                        }
                        Slider(value = AyxUiPrefs.bubbleCornerDp.intValue.toFloat(), onValueChange = { AyxUiPrefs.setBubbleCornerDp(it.roundToInt()) }, valueRange = 8f..28f)
                    }
                    UiDivider()
                    Column(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(Lang.t("Message spacing"), style = MaterialTheme.typography.bodyMedium)
                            Text("${AyxChatStylePrefs.msgSpacingDp.intValue}dp", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                        }
                        Slider(value = AyxChatStylePrefs.msgSpacingDp.intValue.toFloat(), onValueChange = { AyxChatStylePrefs.msgSpacingDp.intValue = it.roundToInt() }, onValueChangeFinished = { AyxChatStylePrefs.save() }, valueRange = 2f..14f)
                    }
                    UiDivider()
                    Column(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(Lang.t("Media corner radius"), style = MaterialTheme.typography.bodyMedium)
                            Text("${AyxChatStylePrefs.mediaCornerDp.intValue}dp", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                        }
                        Slider(value = AyxChatStylePrefs.mediaCornerDp.intValue.toFloat(), onValueChange = { AyxChatStylePrefs.mediaCornerDp.intValue = it.roundToInt() }, onValueChangeFinished = { AyxChatStylePrefs.save() }, valueRange = 6f..26f)
                    }
                }
            }
            item(key = "cs_toggles") {
                SettingsGroup(Lang.t("Display Details")) {
                    UiToggleRow(Icons.Filled.Chat, Color(0xFF4DD0C4), Lang.t("Group sender avatars"), Lang.t("Show profile photo next to incoming group messages"), AyxChatStylePrefs.showGroupAvatars.value) { AyxChatStylePrefs.showGroupAvatars.value = it; AyxChatStylePrefs.save() }
                    UiDivider()
                    UiToggleRow(Icons.Filled.Chat, Color(0xFF82AAFF), Lang.t("Direct chat avatars"), Lang.t("Show photo beside bubbles in 1-to-1 chats"), AyxChatStylePrefs.showDirectAvatars.value) { AyxChatStylePrefs.showDirectAvatars.value = it; AyxChatStylePrefs.save() }
                    UiDivider()
                    UiToggleRow(Icons.Filled.TextFields, Color(0xFFFFB26B), Lang.t("Colored sender names"), Lang.t("Give every member a distinct name tint"), AyxChatStylePrefs.senderNameColors.value) { AyxChatStylePrefs.senderNameColors.value = it; AyxChatStylePrefs.save() }
                    UiDivider()
                    UiToggleRow(Icons.Filled.Tune, Color(0xFFB69DF8), Lang.t("Floating date pill"), Lang.t("Show clean date divider while scrolling"), AyxChatStylePrefs.datePillFloating.value) { AyxChatStylePrefs.datePillFloating.value = it; AyxChatStylePrefs.save() }
                    UiDivider()
                    UiToggleRow(Icons.Filled.Tune, Color(0xFFFF7EB6), Lang.t("Compact chat list"), Lang.t("Tighter rows so more chats fit on screen"), AyxChatStylePrefs.compactChatList.value) { AyxChatStylePrefs.compactChatList.value = it; AyxChatStylePrefs.save() }
                    UiDivider()
                    UiToggleRow(Icons.Filled.AttachFile, Color(0xFF6BA8FF), Lang.t("Link previews"), Lang.t("Show rich preview card for shared URLs"), AyxChatStylePrefs.linkPreviews.value) { AyxChatStylePrefs.linkPreviews.value = it; AyxChatStylePrefs.save() }
                }
            }
            item(key = "cs_ticks") {
                SettingsGroup(Lang.t("Timestamps & Ticks")) {
                    Column(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp)) {
                        Text(Lang.t("Timestamp position"), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(selected = AyxChatStylePrefs.timestampPos.value == "inside", onClick = { AyxChatStylePrefs.timestampPos.value = "inside"; AyxChatStylePrefs.save() }, label = { Text("Inside bubble") })
                            FilterChip(selected = AyxChatStylePrefs.timestampPos.value == "outside", onClick = { AyxChatStylePrefs.timestampPos.value = "outside"; AyxChatStylePrefs.save() }, label = { Text("Outside") })
                        }
                    }
                    UiDivider()
                    Column(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp)) {
                        Text(Lang.t("Read receipt style"), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("classic" to "Classic ✓✓", "minimal" to "Minimal ✓", "dots" to "Dots ••").forEach { (id, lbl) ->
                                FilterChip(selected = AyxChatStylePrefs.tickStyle.value == id, onClick = { AyxChatStylePrefs.tickStyle.value = id; AyxChatStylePrefs.save() }, label = { Text(lbl) })
                            }
                        }
                    }
                }
            }
        }
    }
}

// ── 4. Voice Hub -> Voice to Text (~42 MB Whisper Tiny) ─────────────────────

@Composable
internal fun AyxVoiceHubPage(onOpenVoiceToText: () -> Unit, onOpenVoiceTextApi: () -> Unit = {}) {
    val ctx = LocalContext.current
    LaunchedEffect(Unit) { AyxVoiceToTextStore.ensure(ctx) }
    // Two SEPARATE options (Raju order): bina API key wala aur API key
    // wala ek sath nahi — alag row, alag page. M3 expressive badge
    // icon, same as the other Settings UI rows.
    val tinySub = TinyAsr.anyDownloaded(ctx)?.let { "tinyasr · ${it.label} · No API key" }
        ?: "tinyasr · On-device · No API key (Recommended)"
    val whisperSub = if (AyxVoiceToTextStore.downloadedVariant.value.isNotBlank()) {
        "Whisper · Downloaded · ${AyxVoiceToTextStore.downloadedBytes.value / (1024 * 1024)} MB · API key needed"
    } else "Whisper Tiny · API key needed"
    SettingsGroup(Lang.t("Voice Features")) {
        AyxVoiceHubRow(Icons.Filled.RecordVoiceOver, "Voice to Text · No API Key", tinySub, onOpenVoiceToText)
        AyxVoiceHubRow(Icons.Filled.VpnKey, "Voice to Text · API Key", whisperSub, onOpenVoiceTextApi)
    }
}

/** Voice hub row with the M3 expressive settings icon badge. */
@Composable
private fun AyxVoiceHubRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 11.dp),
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
            Text(Lang.t(title), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Text(Lang.t(subtitle), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
        AyxIcon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
internal fun AyxVoiceToTextSettingsPage() {
    val ctx = LocalContext.current
    LaunchedEffect(Unit) { AyxVoiceToTextStore.ensure(ctx) }
    val dlProg = AyxVoiceToTextStore.downloadProgress.floatValue
    val dlVar = AyxVoiceToTextStore.downloadedVariant.value
    val dlMb = (AyxVoiceToTextStore.downloadedBytes.value / (1024 * 1024)).toInt()

    SettingsGroup(Lang.t("Speech Model")) {
        Text(
            "Download the public Whisper Tiny multilingual model (~42 MB Q8 or ~31 MB Q5) for voice-note transcription storage.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        )
        listOf(
            Triple("q8", "Whisper Tiny · Q8_0 (Recommended)", "${AyxVoiceToTextStore.Q8_SIZE_MB} MB · High accuracy · Multilingual"),
            Triple("q5", "Whisper Tiny · Q5_1 (Lite)", "${AyxVoiceToTextStore.Q5_SIZE_MB} MB · Smaller download · Multilingual"),
        ).forEach { (id, title, sub) ->
            val ready = dlVar == id
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = if (ready) Color(0xFF25D366).copy(alpha = 0.12f) else MaterialTheme.colorScheme.surfaceContainerHigh,
                border = BorderStroke(if (ready) 1.4.dp else 0.8.dp, if (ready) Color(0xFF25D366) else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp),
            ) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Column(Modifier.weight(1f)) {
                            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                            Text(if (ready) "Saved on device · $dlMb MB" else sub, style = MaterialTheme.typography.labelSmall, color = if (ready) Color(0xFF25D366) else MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (dlProg >= 0f && AyxVoiceToTextStore.modelVariant.value == id) {
                            Text("${(dlProg * 100f).toInt()}%", color = Color(0xFF25D366), fontWeight = FontWeight.Bold)
                        } else if (ready) {
                            Icon(
                                Icons.Filled.DeleteOutline, "delete", tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(22.dp).clickable {
                                    AyxVoiceToTextStore.delete(ctx)
                                    Toast.makeText(ctx, "Voice-to-Text model deleted", Toast.LENGTH_SHORT).show()
                                },
                            )
                        } else {
                            Button(
                                onClick = {
                                    AyxVoiceToTextStore.modelVariant.value = id
                                    AyxVoiceToTextStore.download(ctx, id) { _, msg -> Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show() }
                                },
                                shape = CircleShape,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier.height(34.dp),
                            ) {
                                AyxIcon(Icons.Filled.Download, null, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (id == "q8") "${AyxVoiceToTextStore.Q8_SIZE_MB} MB" else "${AyxVoiceToTextStore.Q5_SIZE_MB} MB")
                            }
                        }
                    }
                    if (dlProg >= 0f && AyxVoiceToTextStore.modelVariant.value == id) {
                        LinearProgressIndicator(
                            progress = { dlProg.coerceIn(0.02f, 1f) },
                            color = Color(0xFF25D366),
                            modifier = Modifier.fillMaxWidth().height(5.dp).clip(CircleShape),
                        )
                    }
                }
            }
        }
        if (AyxVoiceToTextStore.downloadError.value.isNotBlank()) {
            Text(AyxVoiceToTextStore.downloadError.value, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 8.dp))
        }
    }

    SettingsGroup(Lang.t("Transcription")) {
        UiToggleRow(Icons.Filled.RecordVoiceOver, Color(0xFF25D366), Lang.t("Enable Voice to Text"), Lang.t("Show transcript icon under voice notes"), AyxVoiceToTextStore.enabled.value) { AyxVoiceToTextStore.enabled.value = it; AyxVoiceToTextStore.save() }
        UiDivider()
        UiToggleRow(Icons.Filled.Mic, Color(0xFF82AAFF), Lang.t("Auto-transcribe incoming"), Lang.t("Automatically transcribe received voice notes"), AyxVoiceToTextStore.autoTranscribe.value) { AyxVoiceToTextStore.autoTranscribe.value = it; AyxVoiceToTextStore.save() }
        UiDivider()
        var roman by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(TinyAsr.roman(ctx)) }
        UiToggleRow(Icons.Filled.Translate, Color(0xFF25D366), Lang.t("Roman text"), Lang.t("Show Roman (English letters) together with the transcript"), roman) { roman = it; TinyAsr.setRoman(ctx, it) }
        UiDivider()
        Column(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp)) {
            Text(Lang.t("Transcript language"), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = AyxVoiceToTextStore.modelLang.value == "auto", onClick = { AyxVoiceToTextStore.modelLang.value = "auto"; AyxVoiceToTextStore.save() }, label = { Text("Auto-detect") })
                FilterChip(selected = AyxVoiceToTextStore.modelLang.value == "app", onClick = { AyxVoiceToTextStore.modelLang.value = "app"; AyxVoiceToTextStore.save() }, label = { Text("App language") })
            }
        }
        Text(
            "Note: To keep APK size compact (~58 MB), active speech-to-text uses your configured Whisper/Gemini API key while the downloaded Whisper Tiny model file is stored privately inside app storage.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
        )
    }
}

// ── 5. Appearance separated folders: Text Style & App Icons ─────────────────

@Composable
internal fun AyxTextStyleFolderPage(
    onOpenTextAnim: () -> Unit,
    onOpenMsgMotion: () -> Unit,
    onOpenFont: () -> Unit,
    onOpenEmoji: () -> Unit,
) {
    SettingsGroup(Lang.t("Text Animations")) {
        UiNavRow(
            icon = Icons.Filled.TextFields,
            tint = Color(0xFF82AAFF),
            title = Lang.t("Text Animation"),
            desc = Lang.t("Typing, delete and cursor effects"),
            value = if (TextAnimSettings.enabled.value) "On" else "Off",
            onClick = onOpenTextAnim,
        )
        UiDivider()
        UiNavRow(
            icon = Icons.Filled.Gesture,
            tint = Color(0xFFE88BD0),
            title = Lang.t("Message Motion"),
            desc = Lang.t("Entrance animation for chat messages"),
            value = if (MessageMotionSettings.enabled.value) "On" else "Off",
            onClick = onOpenMsgMotion,
        )
    }
    SettingsGroup(Lang.t("Font & Emoji")) {
        ActionRow(Icons.Filled.TextFields, CAT_GENERAL, Lang.t("App font"), Lang.f("Current: %s  ·  preview, pick or upload .ttf/.otf", FontStore.appFont)) { onOpenFont() }
        ActionRow(Icons.Filled.EmojiEmotions, CAT_GENERAL, Lang.t("Emoji"), Lang.f("Current: %s  ·  download & apply emoji style", EmojiStore.selected)) { onOpenEmoji() }
    }
}

@Composable
internal fun AyxAppIconsFolderPage(onOpenIconStyle: () -> Unit) {
    SettingsGroup(Lang.t("In-App Icons")) {
        UiNavRow(
            icon = Icons.Filled.Tune,
            tint = Color(0xFF82AAFF),
            title = Lang.t("Icon Style"),
            desc = Lang.t("Icons across chats, composer and menus"),
            value = IconPackRegistry.nameOf(IconStyleSettings.style.value),
            onClick = onOpenIconStyle,
        )
    }
    SettingsGroup(Lang.t("Launcher App Icon")) {
        AppIconPicker()
    }
}
