package ayx.whatsapp

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.zip.GZIPInputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray

/**
 * Voice to Text settings (Raju order 2027-01-01): tinyasr is the
 * RECOMMENDED engine — on-device, no API key, one ~30 MB model per
 * language group, downloaded once and kept in app-private storage.
 * The Whisper Tiny options stay below it (model file stored on
 * device; transcription still uses the user's Whisper/Gemini API
 * key, exactly as before).
 */
object TinyAsr {
    init { runCatching { System.loadLibrary("tinyasr_bridge") } }

    external fun nativeAvailable(): Boolean
    external fun nativeTranscribe(modelPath: String, vadPath: String, lang: String, pcm: FloatArray): String?

    fun available(): Boolean = runCatching { nativeAvailable() }.getOrDefault(false)

    private const val PREFS = "ayx_voice_text"
    /** "tinyasr" (recommended, default) or "whisper". */
    fun engine(ctx: Context): String =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("engine", "tinyasr") ?: "tinyasr"
    fun setEngine(ctx: Context, v: String) =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString("engine", v).apply()
    fun enabled(ctx: Context): Boolean =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean("enabled", true)
    fun setEnabled(ctx: Context, v: Boolean) =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean("enabled", v).apply()
    fun autoTranscribe(ctx: Context): Boolean =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean("auto", true)
    fun setAutoTranscribe(ctx: Context, v: Boolean) =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean("auto", v).apply()
    /** "auto" or "app" transcript language. */
    fun langMode(ctx: Context): String =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("langMode", "auto") ?: "auto"
    fun setLangMode(ctx: Context, v: String) =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString("langMode", v).apply()
    /** Reactive opt-in Roman output flag (Hindi / Bangla / any script -> Roman letters). Default OFF. */
    val romanState = mutableStateOf(false)
    private var romanLoaded = false
    fun roman(ctx: Context): Boolean {
        if (!romanLoaded) {
            romanLoaded = true
            romanState.value = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean("roman", false)
        }
        return romanState.value
    }
    fun setRoman(ctx: Context, v: Boolean) {
        romanLoaded = true
        romanState.value = v
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean("roman", v).apply()
    }

    /** Language group -> tinyasr model file (models.json, HF TelegramMessenger/TinyASR). */
    data class Model(val id: String, val label: String, val langs: List<String>, val file: String, val sizeMb: Int)
    val MODELS = listOf(
        Model("hi-mr-ur", "Hindi · Marathi · Urdu", listOf("hi", "mr", "ur"), "hi-mr-ur.tzf", 30),
        Model("en-ru-uk", "English · Russian · Ukrainian", listOf("en", "ru", "uk"), "en-ru-uk.tzf", 32),
        Model("bn", "Bengali", listOf("bn"), "bn.tzf", 34),
        Model("gu-pa", "Gujarati · Punjabi · Odia · Assamese", listOf("gu", "pa", "or", "as"), "gu-bn-pa-si-or-as.tzf", 37),
        Model("ta-te-kn-ml", "Tamil · Telugu · Kannada · Malayalam", listOf("ta", "te", "kn", "ml"), "ta-te-kn-ml.tzf", 37),
        Model("es-it-pt", "Spanish · Italian · Portuguese", listOf("es", "it", "pt"), "en-es-it-pt.tzf", 31),
        Model("fr-de", "French · German", listOf("fr", "de"), "fr-de.tzf", 31),
        Model("ar", "Arabic", listOf("ar"), "ar.tzf", 30),
        Model("id-ms", "Indonesian · Malay", listOf("id", "ms"), "id-ms.tzf", 30),
        Model("tr-az", "Turkish · Azerbaijani", listOf("tr", "az"), "tr-az.tzf", 30),
    )
    private const val BASE = "https://huggingface.co/TelegramMessenger/TinyASR/resolve/main/models/"
    const val VAD_FILE = "silero_vad.onnx"

    fun dir(ctx: Context): File = File(ctx.filesDir, "tinyasr").apply { mkdirs() }
    fun modelFile(ctx: Context, m: Model): File = File(dir(ctx), m.file)
    fun vadFile(ctx: Context): File = File(dir(ctx), VAD_FILE)
    fun isDownloaded(ctx: Context, m: Model): Boolean =
        modelFile(ctx, m).let { it.exists() && it.length() > 1_000_000 } &&
            vadFile(ctx).let { it.exists() && it.length() > 100_000 }

    /** Model that covers [langCode] and is already on the device, if any. */
    fun downloadedModelFor(ctx: Context, langCode: String): Model? =
        MODELS.firstOrNull { langCode in it.langs && isDownloaded(ctx, it) }
    fun anyDownloaded(ctx: Context): Model? = MODELS.firstOrNull { isDownloaded(ctx, it) }

    /** Download + unpack one model group and the shared VAD. Progress 0..1. */
    suspend fun download(ctx: Context, m: Model, onProgress: (Float) -> Unit): Boolean =
        withContext(Dispatchers.IO) {
            runCatching {
                if (!vadFile(ctx).exists()) downloadGz(BASE + "silero_vad.onnx.gz", vadFile(ctx)) { onProgress(it * 0.1f) }
                downloadGz(BASE + m.file + ".gz", modelFile(ctx, m)) { onProgress(0.1f + it * 0.9f) }
                isDownloaded(ctx, m)
            }.getOrDefault(false)
        }

    private fun downloadGz(url: String, dest: File, onProgress: (Float) -> Unit) {
        val tmp = File(dest.parentFile, dest.name + ".tmp")
        val c = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000; readTimeout = 120_000; instanceFollowRedirects = true
        }
        val total = c.contentLengthLong
        GZIPInputStream(c.inputStream).use { input ->
            tmp.outputStream().use { out ->
                val buf = ByteArray(64 * 1024); var done = 0L
                while (true) {
                    val r = input.read(buf); if (r < 0) break
                    out.write(buf, 0, r); done += r
                    if (total > 0) onProgress((done.toFloat() / total).coerceIn(0f, 1f))
                }
            }
        }
        if (dest.exists()) dest.delete()
        check(tmp.renameTo(dest)) { "rename failed" }
    }

    fun delete(ctx: Context, m: Model) { modelFile(ctx, m).delete() }

    /**
     * Transcribe voice-note bytes fully on-device. Language = app
     * language when its model is downloaded, else any downloaded
     * model with its first language. Null = cannot (no model / lib).
     */
    suspend fun transcribe(ctx: Context, audio: ByteArray): String? = withContext(Dispatchers.IO) {
        if (!available()) return@withContext null
        val downloaded = MODELS.filter { isDownloaded(ctx, it) }
        if (downloaded.isEmpty()) return@withContext null
        val pcm = decodeTo16kMono(ctx, audio) ?: return@withContext null
        if (pcm.isEmpty()) return@withContext null
        // Kuch voice text hota tha kuch nahi / gibberish: app language
        // English hone par Hindi voice English model se chal jati thi.
        // Ab saare downloaded model India-first try hote hain, script
        // wala result jeet-ta hai (Hindi voice -> Devanagari -> Roman).
        val order = listOf("hi-mr-ur", "bn", "gu-pa", "ta-te-kn-ml", "en-ru-uk")
        val tries = downloaded.sortedBy { order.indexOf(it.id).let { i -> if (i < 0) 99 else i } }.take(3)
        var best: String? = null; var bestScore = -1
        for (model in tries) {
            val lang = model.langs.first()
            val json = runCatching {
                nativeTranscribe(modelFile(ctx, model).absolutePath, vadFile(ctx).absolutePath, lang, pcm)
            }.getOrNull() ?: continue
            if (json.startsWith("ERR:")) continue
            val sb = StringBuilder()
            json.lineSequence().forEach { line ->
                runCatching {
                    val arr = JSONArray(line)
                    for (i in 0 until arr.length()) {
                        val t = arr.optJSONObject(i)?.optString("text")?.trim().orEmpty()
                        if (t.isNotEmpty()) { if (sb.isNotEmpty()) sb.append(' '); sb.append(t) }
                    }
                }
            }
            val text = sb.toString().trim()
            if (text.isBlank()) continue
            val indic = text.count { it.code in 0x0900..0x0D7F || it.code in 0x0600..0x06FF }
            val words = text.split(Regex("\\s+")).count { it.length > 1 }
            val score = indic * 3 + words
            if (score > bestScore) { bestScore = score; best = text }
            if (indic > 0) break // sahi script mil gaya, aage try nahi
        }
        best
    }

    /** OGG/Opus (or any MediaExtractor format) -> 16 kHz mono float PCM. */
    private fun decodeTo16kMono(ctx: Context, audio: ByteArray): FloatArray? {
        val tmp = File(ctx.cacheDir, "vtt_${System.nanoTime()}.ogg")
        return try {
            tmp.writeBytes(audio)
            val extractor = MediaExtractor()
            extractor.setDataSource(tmp.absolutePath)
            var track = -1; var format: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val f = extractor.getTrackFormat(i)
                if (f.getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true) { track = i; format = f; break }
            }
            if (track < 0 || format == null) { extractor.release(); return null }
            extractor.selectTrack(track)
            val mime = format.getString(MediaFormat.KEY_MIME)!!
            val codec = MediaCodec.createDecoderByType(mime)
            codec.configure(format, null, null, 0); codec.start()
            val out = ArrayList<Float>(16000 * 30)
            val info = MediaCodec.BufferInfo()
            var inputDone = false; var outputDone = false
            var sampleRate = 16000; var channels = 1
            var guard = 0
            while (!outputDone && guard++ < 100_000) {
                if (!inputDone) {
                    val idx = codec.dequeueInputBuffer(10_000)
                    if (idx >= 0) {
                        val buf = codec.getInputBuffer(idx)!!
                        val size = extractor.readSampleData(buf, 0)
                        if (size < 0) {
                            codec.queueInputBuffer(idx, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            inputDone = true
                        } else {
                            codec.queueInputBuffer(idx, 0, size, extractor.sampleTime, 0)
                            extractor.advance()
                        }
                    }
                }
                val outIdx = codec.dequeueOutputBuffer(info, 10_000)
                when {
                    outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        val f = codec.outputFormat
                        sampleRate = f.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                        channels = f.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                    }
                    outIdx >= 0 -> {
                        val buf = codec.getOutputBuffer(outIdx)!!
                        buf.position(info.offset); buf.limit(info.offset + info.size)
                        val shorts = ShortArray(info.size / 2)
                        buf.asShortBuffer().get(shorts)
                        var i = 0
                        while (i + channels <= shorts.size) {
                            var sum = 0f
                            for (ch in 0 until channels) sum += shorts[i + ch] / 32768f
                            out.add(sum / channels); i += channels
                        }
                        codec.releaseOutputBuffer(outIdx, false)
                        if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) outputDone = true
                    }
                }
            }
            codec.stop(); codec.release(); extractor.release()
            if (out.isEmpty()) return null
            if (sampleRate == 16000) return out.toFloatArray()
            // Linear resample to 16 kHz.
            val ratio = sampleRate / 16000.0
            val n = (out.size / ratio).toInt()
            FloatArray(n) { i ->
                val pos = i * ratio; val a = pos.toInt().coerceAtMost(out.size - 1)
                val b = (a + 1).coerceAtMost(out.size - 1); val frac = (pos - a).toFloat()
                out[a] * (1 - frac) + out[b] * frac
            }
        } catch (_: Exception) { null } finally { tmp.delete() }
    }
}

private fun ArrayList<Float>.toFloatArray(): FloatArray {
    val a = FloatArray(size); for (i in indices) a[i] = this[i]; return a
}


/**
 * Roman (English-letter) form of a transcript, shown together with the
 * original when the Roman button is ON (Raju order 2027-01-01: India
 * voice text in Roman letters, and the same for every other voice
 * language). On-device transliteration, no API key: Indic scripts
 * (Devanagari/Bengali/Gurmukhi/Gujarati/Odia/Tamil/Telugu/Kannada/
 * Malayalam share one Unicode layout, so they normalise to
 * Devanagari first), plus Arabic/Urdu, Cyrillic and Greek basics.
 * Returns null when the text is already Roman/Latin.
 */
object RomanText {
    private val indicBases = intArrayOf(0x0900, 0x0980, 0x0A00, 0x0A80, 0x0B00, 0x0B80, 0x0C00, 0x0C80, 0x0D00)
    private val vowels = mapOf(
        'अ' to "a", 'आ' to "aa", 'इ' to "i", 'ई' to "ee", 'उ' to "u", 'ऊ' to "oo",
        'ऋ' to "ri", 'ए' to "e", 'ऐ' to "ai", 'ओ' to "o", 'औ' to "au", 'ऑ' to "o", 'ऎ' to "e", 'ऒ' to "o",
    )
    private val matras = mapOf(
        'ा' to "aa", 'ि' to "i", 'ी' to "ee", 'ु' to "u", 'ू' to "oo", 'ृ' to "ri",
        'े' to "e", 'ै' to "ai", 'ो' to "o", 'ौ' to "au", 'ॉ' to "o", 'ॆ' to "e", 'ॊ' to "o",
    )
    private val consonants = mapOf(
        'क' to "k", 'ख' to "kh", 'ग' to "g", 'घ' to "gh", 'ङ' to "ng",
        'च' to "ch", 'छ' to "chh", 'ज' to "j", 'झ' to "jh", 'ञ' to "ny",
        'ट' to "t", 'ठ' to "th", 'ड' to "d", 'ढ' to "dh", 'ण' to "n",
        'त' to "t", 'थ' to "th", 'द' to "d", 'ध' to "dh", 'न' to "n",
        'प' to "p", 'फ' to "ph", 'ब' to "b", 'भ' to "bh", 'म' to "m",
        'य' to "y", 'र' to "r", 'ल' to "l", 'व' to "v", 'श' to "sh",
        'ष' to "sh", 'स' to "s", 'ह' to "h", 'ळ' to "l", 'क़' to "q",
        'ख़' to "kh", 'ग़' to "g", 'ज़' to "z", 'ड़' to "d", 'ढ़' to "dh", 'फ़' to "f",
    )
    private val other = mapOf(
        // Arabic / Urdu basics
        'ا' to "a", 'ب' to "b", 'پ' to "p", 'ت' to "t", 'ٹ' to "t", 'ث' to "s",
        'ج' to "j", 'چ' to "ch", 'ح' to "h", 'خ' to "kh", 'د' to "d", 'ڈ' to "d",
        'ذ' to "z", 'ر' to "r", 'ڑ' to "r", 'ز' to "z", 'ژ' to "zh", 'س' to "s",
        'ش' to "sh", 'ص' to "s", 'ض' to "z", 'ط' to "t", 'ظ' to "z", 'ع' to "a",
        'غ' to "gh", 'ف' to "f", 'ق' to "q", 'ک' to "k", 'ك' to "k", 'گ' to "g",
        'ل' to "l", 'م' to "m", 'ن' to "n", 'ں' to "n", 'و' to "o", 'ہ' to "h",
        'ھ' to "h", 'ة' to "a", 'ی' to "i", 'ي' to "i", 'ے' to "e", 'ؤ' to "o",
        'ئ' to "i", 'ء' to "", 'َ' to "a", 'ِ' to "i", 'ُ' to "u", 'ٰ' to "a",
        // Cyrillic
        'а' to "a", 'б' to "b", 'в' to "v", 'г' to "g", 'д' to "d", 'е' to "e",
        'ё' to "yo", 'ж' to "zh", 'з' to "z", 'и' to "i", 'й' to "y", 'к' to "k",
        'л' to "l", 'м' to "m", 'н' to "n", 'о' to "o", 'п' to "p", 'р' to "r",
        'с' to "s", 'т' to "t", 'у' to "u", 'ф' to "f", 'х' to "kh", 'ц' to "ts",
        'ч' to "ch", 'ш' to "sh", 'щ' to "shch", 'ъ' to "", 'ы' to "y", 'ь' to "",
        'э' to "e", 'ю' to "yu", 'я' to "ya", 'є' to "ye", 'і' to "i", 'ї' to "yi", 'ґ' to "g",
        // Greek
        'α' to "a", 'β' to "v", 'γ' to "g", 'δ' to "d", 'ε' to "e", 'ζ' to "z",
        'η' to "i", 'θ' to "th", 'ι' to "i", 'κ' to "k", 'λ' to "l", 'μ' to "m",
        'ν' to "n", 'ξ' to "x", 'ο' to "o", 'π' to "p", 'ρ' to "r", 'σ' to "s",
        'ς' to "s", 'τ' to "t", 'υ' to "y", 'φ' to "f", 'χ' to "kh", 'ψ' to "ps", 'ω' to "o",
    )

    fun toRoman(text: String): String? {
        var changed = false
        val out = StringBuilder()
        var i = 0
        while (i < text.length) {
            var c = text[i]
            // Normalise any Indic script to Devanagari layout.
            val base = indicBases.firstOrNull { c.code in it until it + 0x80 }
            if (base != null && base != 0x0900) c = (0x0900 + (c.code - base)).toChar()
            when {
                consonants.containsKey(c) -> {
                    changed = true
                    out.append(consonants[c])
                    val next = text.getOrNull(i + 1)?.let { n ->
                        val nb = indicBases.firstOrNull { n.code in it until it + 0x80 }
                        if (nb != null && nb != 0x0900) (0x0900 + (n.code - nb)).toChar() else n
                    }
                    when {
                        next == '्' -> i++ // virama: no vowel
                        next != null && matras.containsKey(next) -> { out.append(matras[next]); i++ }
                        next == '़' -> out.append('a') // nukta, keep inherent a
                        // Word-final schwa drops (Ram, kitab) unless the
                        // word is a single consonant.
                        (next == null || next.isWhitespace() || !next.isLetter()) &&
                            out.length > 1 && !out[out.length - 2].isWhitespace() -> Unit
                        else -> out.append('a')
                    }
                }
                vowels.containsKey(c) -> { changed = true; out.append(vowels[c]) }
                matras.containsKey(c) -> { changed = true; out.append(matras[c]) }
                c == 'ं' || c == 'ँ' -> { changed = true; out.append('n') }
                c == 'ः' -> { changed = true; out.append('h') }
                c == '्' || c == '़' || c == '‍' || c == '‌' -> changed = true
                c in '०'..'९' -> { changed = true; out.append('0' + (c - '०')) }
                c == '।' -> out.append('.')
                other.containsKey(c.lowercaseChar()) -> {
                    changed = true
                    val r = other[c.lowercaseChar()]!!
                    out.append(if (c.isUpperCase() && r.isNotEmpty()) r.replaceFirstChar { it.uppercaseChar() } else r)
                }
                else -> out.append(c)
            }
            i++
        }
        if (!changed) return null
        return out.toString().replace(Regex(" +"), " ").trim().ifBlank { null }
    }
}

/** Voice to Text (No API Key) page — tinyasr only. Whisper/API-key is its own separate page. */
@Composable
internal fun VoiceToTextSettings() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var engine by remember { mutableStateOf(TinyAsr.engine(ctx)) }
    var enabled by remember { mutableStateOf(TinyAsr.enabled(ctx)) }
    var auto by remember { mutableStateOf(TinyAsr.autoTranscribe(ctx)) }
    var langMode by remember { mutableStateOf(TinyAsr.langMode(ctx)) }
    var roman by remember { mutableStateOf(TinyAsr.roman(ctx)) }
    var refresh by remember { mutableIntStateOf(0) }
    var downloading by remember { mutableStateOf<String?>(null) }
    var progress by remember { mutableFloatStateOf(0f) }
    val green = Color(0xFF22C55E)

    SettingsGroup(Lang.t("Speech Model")) {
        Text(
            Lang.t("tinyasr works fully on your phone — no API key, no internet after download. One ~30 MB model per language group."),
            color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp)
        )
        key(refresh) {
            TinyAsr.MODELS.forEach { m ->
                val downloaded = TinyAsr.isDownloaded(ctx, m)
                val selected = engine == "tinyasr" && downloaded
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 4.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (selected) green.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                        .border(1.5.dp, if (selected) green else Color.Transparent, RoundedCornerShape(16.dp))
                        .clickable {
                            if (downloaded) { engine = "tinyasr"; TinyAsr.setEngine(ctx, "tinyasr") }
                        }
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            "tinyasr · ${m.label}" + if (m.id == "hi-mr-ur") "  (${Lang.t("Recommended")})" else "",
                            fontWeight = FontWeight.SemiBold, fontSize = 15.sp
                        )
                        Text(
                            when {
                                downloading == m.id -> Lang.t("Downloading…") + " ${(progress * 100).toInt()}%"
                                downloaded -> Lang.t("Saved on device") + " · ${m.sizeMb} MB · " + Lang.t("No API key")
                                else -> "${m.sizeMb} MB · " + Lang.t("On-device · No API key")
                            },
                            color = if (downloaded) green else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 12.5.sp
                        )
                        if (downloading == m.id) {
                            Spacer(Modifier.height(6.dp))
                            LinearProgressIndicator(progress = { progress }, color = green, modifier = Modifier.fillMaxWidth())
                        }
                    }
                    when {
                        downloaded -> IconButton(onClick = { TinyAsr.delete(ctx, m); refresh++ }) {
                            Icon(Icons.Filled.Delete, contentDescription = Lang.t("Delete"))
                        }
                        downloading == m.id -> CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.5.dp)
                        else -> FilledTonalButton(onClick = {
                            downloading = m.id; progress = 0f
                            scope.launch {
                                val ok = TinyAsr.download(ctx, m) { progress = it }
                                downloading = null; refresh++
                                if (ok) { engine = "tinyasr"; TinyAsr.setEngine(ctx, "tinyasr") }
                            }
                        }) {
                            Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp)); Text("${m.sizeMb} MB")
                        }
                    }
                }
            }
        }

    }

    SettingsGroup(Lang.t("Transcription")) {
        UiToggleRow(Icons.Filled.RecordVoiceOver, green, Lang.t("Enable Voice to Text"),
            Lang.t("Show transcript icon under voice notes"), enabled) {
            enabled = it; TinyAsr.setEnabled(ctx, it)
        }
        UiToggleRow(Icons.Filled.Mic, green, Lang.t("Auto-transcribe incoming"),
            Lang.t("Automatically transcribe received voice notes"), auto) {
            auto = it; TinyAsr.setAutoTranscribe(ctx, it)
        }
        // Opt-in offline Roman button: Hindi, Bangla, Arabic, Cyrillic, Greek -> English letters.
        UiToggleRow(Icons.Filled.Translate, green, Lang.t("Roman text (Hindi / Bangla / Any)"),
            Lang.t("Offline transliteration — show Roman letters with transcript"), roman) {
            roman = it; TinyAsr.setRoman(ctx, it)
        }
        Spacer(Modifier.height(6.dp))
        Text(Lang.t("Transcript language"), fontWeight = FontWeight.SemiBold, fontSize = 14.sp,
            modifier = Modifier.padding(horizontal = 4.dp))
        Row(Modifier.padding(horizontal = 4.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            FilterChip(selected = langMode == "auto", onClick = { langMode = "auto"; TinyAsr.setLangMode(ctx, "auto") },
                label = { Text(Lang.t("Auto-detect")) })
            FilterChip(selected = langMode == "app", onClick = { langMode = "app"; TinyAsr.setLangMode(ctx, "app") },
                label = { Text(Lang.t("App language")) })
        }
    }
}
