package ayx.whatsapp

import android.content.Context
import android.widget.Toast
import com.google.mlkit.common.MlKit
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.common.model.RemoteModelManager
import com.google.mlkit.nl.languageid.LanguageIdentification
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.TranslateRemoteModel
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.Translator
import com.google.mlkit.nl.translate.TranslatorOptions
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/**
 * Message translation — ML Kit on-device (Raju order 2027-01-01).
 * NO API key: source language auto-detected (Language ID), target model
 * (~30 MB per language) downloads once, then translation is fully offline.
 * Global: every ML Kit language, double-tap any message in any chat.
 * The old AI-provider/API-key path (GatewayClient.translate) is removed.
 */
object MessageTranslator {

    @Volatile private var mlKitReady = false
    /** Provider hata diya hai (tracker wala) — pehle use par manual init. */
    fun ensureInit(ctx: Context) {
        if (mlKitReady) return
        synchronized(this) {
            if (!mlKitReady) {
                runCatching { MlKit.initialize(ctx.applicationContext) }
                mlKitReady = true
            }
        }
    }

    /** Display name -> ML Kit language code. All ML Kit supported languages. */
    val languages: List<Pair<String, String>> = listOf(
        "Afrikaans" to "af", "Arabic" to "ar", "Belarusian" to "be", "Bulgarian" to "bg",
        "Bengali" to "bn", "Catalan" to "ca", "Czech" to "cs", "Welsh" to "cy",
        "Danish" to "da", "German" to "de", "Greek" to "el", "English" to "en",
        "Esperanto" to "eo", "Spanish" to "es", "Estonian" to "et", "Persian" to "fa",
        "Finnish" to "fi", "French" to "fr", "Irish" to "ga", "Galician" to "gl",
        "Gujarati" to "gu", "Hebrew" to "he", "Hindi" to "hi", "Croatian" to "hr",
        "Haitian Creole" to "ht", "Hungarian" to "hu", "Indonesian" to "id",
        "Icelandic" to "is", "Italian" to "it", "Japanese" to "ja", "Georgian" to "ka",
        "Kannada" to "kn", "Korean" to "ko", "Lithuanian" to "lt", "Latvian" to "lv",
        "Macedonian" to "mk", "Marathi" to "mr", "Malay" to "ms", "Maltese" to "mt",
        "Dutch" to "nl", "Norwegian" to "no", "Polish" to "pl", "Portuguese" to "pt",
        "Romanian" to "ro", "Russian" to "ru", "Slovak" to "sk", "Slovenian" to "sl",
        "Albanian" to "sq", "Swedish" to "sv", "Swahili" to "sw", "Tamil" to "ta",
        "Telugu" to "te", "Thai" to "th", "Tagalog" to "tl", "Turkish" to "tr",
        "Ukrainian" to "uk", "Urdu" to "ur", "Vietnamese" to "vi", "Chinese" to "zh",
    )

    /** Pseudo targets shown first: translate, then show in Roman (English) letters. */
    val romanTargets: List<Pair<String, String>> = listOf(
        "Roman Hindi (Hinglish)" to "hi",
        "Roman Bangla" to "bn",
    )

    val popular: List<String> = listOf(
        "English", "Hindi", "Roman Hindi (Hinglish)", "Bengali", "Roman Bangla",
        "Urdu", "Spanish", "French", "Arabic", "Russian", "Portuguese",
        "Tamil", "Telugu", "Marathi", "Gujarati", "Kannada", "Chinese",
        "Japanese", "Korean", "German", "Indonesian", "Turkish",
    )

    /** Stored target name (old free-text values included) -> (code, romanize). */
    fun resolve(targetName: String): Pair<String, Boolean> {
        val n = targetName.trim().lowercase()
        val roman = n.contains("roman")
        val base = n.removePrefix("roman").trim().substringBefore("(").trim()
        val code = when (base) {
            "bangla" -> "bn"
            "hinglish" -> "hi"
            else -> languages.firstOrNull { it.first.lowercase() == base }?.second
                ?: languages.firstOrNull { it.second == base }?.second
                ?: "en"
        }
        return code to roman
    }

    private val clients = HashMap<String, Translator>()

    @Synchronized
    private fun client(source: String, target: String): Translator =
        clients.getOrPut("$source>$target") {
            Translation.getClient(
                TranslatorOptions.Builder()
                    .setSourceLanguage(source)
                    .setTargetLanguage(target)
                    .build()
            )
        }

    private suspend fun <T> awaitTask(block: (onOk: (T) -> Unit, onFail: () -> Unit) -> Unit): T? =
        suspendCancellableCoroutine { cont ->
            block(
                { v -> if (cont.isActive) cont.resume(v) },
                { if (cont.isActive) cont.resume(null) },
            )
        }

    /** Auto-detect the message language; null when ML Kit cannot tell. */
    suspend fun detect(text: String): String? {
        val id = LanguageIdentification.getClient()
        val tag = awaitTask<String> { ok, fail ->
            id.identifyLanguage(text).addOnSuccessListener(ok).addOnFailureListener { fail() }
        }
        id.close()
        if (tag.isNullOrBlank() || tag == "und") return null
        return TranslateLanguage.fromLanguageTag(tag)
    }

    /** Codes of models already on the phone. */
    suspend fun downloadedCodes(): Set<String> {
        val models = awaitTask<Set<TranslateRemoteModel>> { ok, fail ->
            RemoteModelManager.getInstance()
                .getDownloadedModels(TranslateRemoteModel::class.java)
                .addOnSuccessListener(ok).addOnFailureListener { fail() }
        } ?: return emptySet()
        return models.map { it.language }.toSet()
    }

    /** Download the target model once (~30 MB); true when ready offline. */
    suspend fun ensureModel(targetName: String): Boolean {
        val (code, _) = resolve(targetName)
        // Any source works for fetching the target model; English is the pivot.
        val src = if (code == TranslateLanguage.ENGLISH) TranslateLanguage.HINDI else TranslateLanguage.ENGLISH
        return awaitTask<Unit> { ok, fail ->
            client(src, code)
                .downloadModelIfNeeded(DownloadConditions.Builder().build())
                .addOnSuccessListener { ok(Unit) }.addOnFailureListener { fail() }
        } != null
    }

    suspend fun deleteModel(code: String): Boolean =
        awaitTask<Unit> { ok, fail ->
            RemoteModelManager.getInstance()
                .deleteDownloadedModel(TranslateRemoteModel.Builder(code).build())
                .addOnSuccessListener { ok(Unit) }.addOnFailureListener { fail() }
        } != null

    /**
     * Translate any message into [targetName]. Downloads the ~30 MB model on
     * first use (internet needed only then), offline after. Null on failure.
     */
    suspend fun translate(text: String, targetName: String): String? {
        val clean = text.trim()
        if (clean.isBlank()) return null
        // Bare unsupported code (e.g. app language ML Kit lacks): no fake English.
        if (targetName.trim().length == 2 && languages.none { it.second == targetName.trim().lowercase() }) return null
        val (target, roman) = resolve(targetName)
        val source = detect(clean) ?: return null
        if (source == target) {
            return if (roman) RomanText.toRoman(clean) ?: clean else clean
        }
        val tr = client(source, target)
        val ready = awaitTask<Unit> { ok, fail ->
            tr.downloadModelIfNeeded(DownloadConditions.Builder().build())
                .addOnSuccessListener { ok(Unit) }.addOnFailureListener { fail() }
        } ?: return null
        val out = awaitTask<String> { ok, fail ->
            tr.translate(clean).addOnSuccessListener(ok).addOnFailureListener { fail() }
        }?.ifBlank { null } ?: return null
        return if (roman) RomanText.toRoman(out) ?: out else out
    }
}

/** Settings -> UI -> Translate Message (ML Kit, no API key). */
@Composable
internal fun TranslateMessageSettingsPage() {
    val ctx = LocalContext.current
    LaunchedEffect(Unit) { MessageTranslator.ensureInit(ctx) }
    val scope = rememberCoroutineScope()
    var downloaded by remember { mutableStateOf<Set<String>>(emptySet()) }
    var busyCode by remember { mutableStateOf<String?>(null) }
    var query by remember { mutableStateOf("") }
    var testText by remember { mutableStateOf("") }
    var testOut by remember { mutableStateOf<String?>(null) }
    var testing by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { downloaded = MessageTranslator.downloadedCodes() }

    fun pick(name: String) {
        TranslateStore.chooseLang(name)
        val (code, _) = MessageTranslator.resolve(name)
        if (code !in downloaded && busyCode == null) {
            busyCode = code
            AyxToast.show(ctx, Lang.t("Downloading language model (~30 MB)…"), Toast.LENGTH_SHORT)
            scope.launch {
                val ok = MessageTranslator.ensureModel(name)
                downloaded = MessageTranslator.downloadedCodes()
                busyCode = null
                AyxToast.show(
                    ctx,
                    if (ok) Lang.t("Model downloaded — translation works offline now")
                    else Lang.t("Model download failed. Check internet and try again."),
                    Toast.LENGTH_SHORT,
                )
            }
        }
    }

    SettingsGroup(Lang.t("Translate Message")) {
        Text(
            Lang.t("Double-tap any message in any chat to translate it. On-device ML Kit — no API key. Each language model (~30 MB) downloads once, then translation works offline."),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(vertical = 4.dp),
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("off" to "Off", "manual" to "Double-tap", "auto" to "Auto (all)").forEach { (k, lbl) ->
                FilterChip(
                    selected = TranslateStore.mode == k,
                    onClick = { TranslateStore.chooseMode(k) },
                    label = { Text(Lang.t(lbl)) },
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            Lang.f("Translate to: %s", TranslateStore.lang),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
        )
    }

    SettingsGroup(Lang.t("Try it")) {
        OutlinedTextField(
            testText, { testText = it },
            label = { Text(Lang.t("Type any message")) },
            shape = uiShapeFor(14),
            modifier = Modifier.fillMaxWidth(),
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            FilledTonalButton(
                enabled = testText.isNotBlank() && !testing,
                onClick = {
                    testing = true; testOut = null
                    scope.launch {
                        testOut = MessageTranslator.translate(testText, TranslateStore.lang)
                            ?: Lang.t("Translation failed. Check internet for the first model download.")
                        testing = false
                    }
                },
            ) { Text(if (testing) Lang.t("Translating…") else Lang.t("Translate")) }
        }
        testOut?.let {
            Text(it, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(vertical = 4.dp))
        }
    }

    SettingsGroup(Lang.t("Language")) {
        OutlinedTextField(
            query, { query = it },
            label = { Text(Lang.t("Search language")) },
            singleLine = true,
            shape = uiShapeFor(14),
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(4.dp))
        val all = MessageTranslator.romanTargets + MessageTranslator.languages
        val shown = if (query.isBlank()) all
            else all.filter { it.first.contains(query.trim(), ignoreCase = true) }
        shown.forEachIndexed { i, (name, code) ->
            if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))
            val selected = TranslateStore.lang == name
            val isDown = code in downloaded
            Row(
                Modifier.fillMaxWidth().clickable { pick(name) }.padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AyxSettingsIconBadge(
                    icon = Icons.Filled.Translate,
                    badgeShape = ayxShapeForKey("Translate"),
                    tone = ayxToneForKey("Translate"),
                    size = 40.dp,
                )
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        name,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                    )
                    Text(
                        when {
                            busyCode == code -> Lang.t("Downloading model…")
                            isDown -> Lang.t("Downloaded · works offline")
                            else -> Lang.t("Model ~30 MB · downloads once")
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isDown) Color(0xFF25D366) else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (selected) {
                    AyxIcon(Icons.Filled.Check, null, tint = Color(0xFF25D366), modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(8.dp))
                }
                if (isDown) {
                    AyxIcon(
                        Icons.Filled.Delete, Lang.t("Delete model"),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(22.dp).clickable {
                            scope.launch {
                                MessageTranslator.deleteModel(code)
                                downloaded = MessageTranslator.downloadedCodes()
                            }
                        },
                    )
                } else {
                    AyxIcon(
                        Icons.Filled.Download, Lang.t("Download model"),
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp).clickable { pick(name) },
                    )
                }
            }
        }
    }
}
