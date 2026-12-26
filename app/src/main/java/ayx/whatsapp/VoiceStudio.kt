package ayx.whatsapp

import android.content.Context
import android.content.SharedPreferences
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import com.k2fsa.sherpa.onnx.OfflineTts
import com.k2fsa.sherpa.onnx.OfflineTtsConfig
import com.k2fsa.sherpa.onnx.OfflineTtsKokoroModelConfig
import com.k2fsa.sherpa.onnx.OfflineTtsModelConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream
import org.apache.commons.compress.compressors.bzip2.BZip2CompressorInputStream
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import java.util.UUID
import kotlin.coroutines.resume

/**
 * On-device Voice Studio powered by k2-fsa/sherpa-onnx v1.13.8 (Kokoro int8 multi-lang v1.0).
 * v1.13.8 retains full espeak-ng dataDir support (removed in v2.0.x).
 * One shared downloadable pack (~126 MB on user's device, +0 MB inside APK assets) unlocks
 * 2 soft real-human voices (Female: Heart/Alpha, Male: Michael/Omega) with global language
 * support + seamless device-TTS fallback for scripts outside Kokoro (e.g. Arabic/Bangla/Urdu).
 */
data class VoiceStudioVoice(
    val id: String,
    val name: String,
    val gender: String,
    val badge: String,
    val description: String,
    val sidEnGlobal: Int,   // af_heart (3) / am_michael (16)
    val sidHindi: Int,      // hf_alpha (31) / hm_omega (33)
    val sampleText: String,
)

object VoiceStudio {
    private const val PREF = "ayx_voice_studio_v2"
    private const val PACK_DIR_NAME = "kokoro_multi_v1"
    const val PACK_SIZE_BYTES = 132_371_493L
    const val PACK_URL =
        "https://github.com/k2-fsa/sherpa-onnx/releases/download/tts-models/kokoro-int8-multi-lang-v1_0.tar.bz2"

    /** Exactly 2 soft, natural, real-human voices (1 Female + 1 Male), global multi-lang. */
    val VOICES: List<VoiceStudioVoice> = listOf(
        VoiceStudioVoice(
            id = "female_soft",
            name = "Heart",
            gender = "Female",
            badge = "F",
            description = "Soft natural human voice · Global (English, Hinglish, Hindi & more)",
            sidEnGlobal = 3,    // af_heart
            sidHindi = 31,      // hf_alpha
            sampleText = "Namaste! I am Heart, your soft natural human voice.",
        ),
        VoiceStudioVoice(
            id = "male_soft",
            name = "Michael",
            gender = "Male",
            badge = "M",
            description = "Soft natural human voice · Global (English, Hinglish, Hindi & more)",
            sidEnGlobal = 16,   // am_michael
            sidHindi = 33,      // hm_omega
            sampleText = "Namaste! I am Michael, your soft natural human voice.",
        ),
    )

    val selectedVoiceId = mutableStateOf("female_soft")
    val speechSpeed = mutableFloatStateOf(1.0f)
    val packInstalled = mutableStateOf(false)
    val downloading = mutableStateOf(false)
    val downloadProgress = mutableFloatStateOf(0f)
    val downloadStatus = mutableStateOf("")

    private var prefs: SharedPreferences? = null
    private val engineLock = Any()
    private var cachedEngine: OfflineTts? = null

    fun init(ctx: Context) {
        if (prefs == null) {
            val p = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE)
            prefs = p
            selectedVoiceId.value = p.getString("selectedVoiceId", "female_soft")
                ?.takeIf { id -> VOICES.any { it.id == id } } ?: "female_soft"
            speechSpeed.floatValue = p.getFloat("speechSpeed", 1.0f).coerceIn(0.75f, 1.35f)
            // Clean up legacy Piper hi_IN folders from previous build to free user storage.
            runCatching {
                File(ctx.filesDir, "voice_studio/female_soft").deleteRecursively()
                File(ctx.filesDir, "voice_studio/male_soft").deleteRecursively()
            }
        }
        packInstalled.value = isPackInstalled(ctx)
    }

    fun selectVoice(id: String) {
        if (VOICES.none { it.id == id }) return
        selectedVoiceId.value = id
        prefs?.edit()?.putString("selectedVoiceId", id)?.apply()
    }

    fun setSpeed(v: Float) {
        val c = v.coerceIn(0.75f, 1.35f)
        speechSpeed.floatValue = c
        prefs?.edit()?.putFloat("speechSpeed", c)?.apply()
    }

    fun isVvCommand(text: String): Boolean {
        val t = text.trim()
        return t.startsWith(".vv", ignoreCase = true) && t.length > 3 && (t[3].isWhitespace() || t.length > 4)
    }

    fun extractText(command: String): String = command.trim().drop(3).trim()

    fun voiceById(id: String): VoiceStudioVoice =
        VOICES.firstOrNull { it.id == id } ?: VOICES.first()

    fun selectedVoice(): VoiceStudioVoice = voiceById(selectedVoiceId.value)

    private fun rootDir(ctx: Context): File = File(ctx.filesDir, "voice_studio")
    private fun packDir(ctx: Context): File = File(rootDir(ctx), PACK_DIR_NAME)

    private data class ResolvedKokoro(
        val model: File,
        val voices: File,
        val tokens: File,
        val dataDir: File,
        val lexicon: String,
        val dictDir: String,
    )

    private fun resolveKokoroFiles(dir: File): ResolvedKokoro? {
        if (!dir.exists() || !dir.isDirectory) return null
        var model: File? = null
        var voices: File? = null
        var tokens: File? = null
        var dataDir: File? = null
        var dictDir: File? = null
        val lexicons = mutableListOf<File>()
        dir.walkTopDown().maxDepth(4).forEach { f ->
            if (f.isFile && !f.name.startsWith(".")) {
                when {
                    f.name == "model.int8.onnx" -> model = f
                    model == null && f.name.endsWith(".onnx") -> model = f
                    f.name == "voices.bin" -> voices = f
                    f.name == "tokens.txt" -> tokens = f
                    f.name.startsWith("lexicon-") && f.name.endsWith(".txt") -> lexicons.add(f)
                }
            } else if (f.isDirectory) {
                if (f.name == "espeak-ng-data" && dataDir == null) dataDir = f
                if (f.name == "dict" && dictDir == null) dictDir = f
            }
        }
        val m = model ?: return null
        val v = voices ?: return null
        val t = tokens ?: return null
        val d = dataDir ?: return null
        if (m.length() < 10_000_000L || v.length() < 1000L || t.length() == 0L) return null
        val lex = lexicons.sortedBy { it.name }.joinToString(",") { it.absolutePath }
        return ResolvedKokoro(m, v, t, d, lex, dictDir?.absolutePath ?: "")
    }

    fun isPackInstalled(ctx: Context): Boolean = resolveKokoroFiles(packDir(ctx)) != null

    fun installedSizeMb(ctx: Context): String {
        val d = packDir(ctx)
        if (!d.exists()) return ""
        var total = 0L
        d.walkTopDown().forEach { if (it.isFile) total += it.length() }
        return "%.1f MB".format(total / (1024.0 * 1024.0))
    }

    fun deletePack(ctx: Context) {
        synchronized(engineLock) {
            runCatching { cachedEngine?.release() }
            cachedEngine = null
        }
        runCatching { packDir(ctx).deleteRecursively() }
        packInstalled.value = false
    }

    suspend fun downloadPack(ctx: Context): Result<Unit> = withContext(Dispatchers.IO) {
        if (downloading.value) return@withContext Result.failure(IllegalStateException("Download already running"))
        downloading.value = true
        downloadProgress.floatValue = 0f
        downloadStatus.value = "Connecting…"

        val base = rootDir(ctx).apply { mkdirs() }
        val tmpArchive = File(base, "$PACK_DIR_NAME.tar.bz2.tmp")
        val staging = File(base, "$PACK_DIR_NAME.staging")
        val target = packDir(ctx)
        try {
            tmpArchive.delete()
            if (staging.exists()) staging.deleteRecursively()
            staging.mkdirs()

            var currentUrl = PACK_URL
            var conn: HttpURLConnection? = null
            var redirects = 0
            while (redirects < 6) {
                val c = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                    instanceFollowRedirects = true
                    connectTimeout = 20_000
                    readTimeout = 45_000
                    setRequestProperty("User-Agent", "WhatsAyX-VoiceStudio/2.0")
                }
                val code = c.responseCode
                if (code in 300..399) {
                    val loc = c.getHeaderField("Location") ?: error("Redirect missing Location")
                    c.disconnect()
                    currentUrl = loc
                    redirects++
                } else {
                    conn = c
                    break
                }
            }
            val activeConn = conn ?: error("Too many redirects")
            if (activeConn.responseCode !in 200..299) {
                val code = activeConn.responseCode
                activeConn.disconnect()
                error("Download failed (HTTP $code)")
            }

            val total = activeConn.contentLengthLong.takeIf { it > 0 } ?: PACK_SIZE_BYTES
            var downloaded = 0L
            var lastUiMs = 0L
            activeConn.inputStream.use { input ->
                FileOutputStream(tmpArchive).use { output ->
                    val buf = ByteArray(32 * 1024)
                    while (true) {
                        val n = input.read(buf)
                        if (n <= 0) break
                        output.write(buf, 0, n)
                        downloaded += n
                        val now = System.currentTimeMillis()
                        if (now - lastUiMs >= 120L) {
                            lastUiMs = now
                            downloadProgress.floatValue = (downloaded.toFloat() / total.toFloat()).coerceIn(0f, 0.85f)
                            val dlMb = "%.1f".format(downloaded / (1024.0 * 1024.0))
                            val totMb = "%.1f".format(total / (1024.0 * 1024.0))
                            downloadStatus.value = "Downloading $dlMb / $totMb MB"
                        }
                    }
                }
            }
            activeConn.disconnect()

            downloadProgress.floatValue = 0.88f
            downloadStatus.value = "Extracting global voice pack…"
            val stagingCanon = staging.canonicalPath + File.separator
            BufferedInputStream(FileInputStream(tmpArchive)).use { bIn ->
                BZip2CompressorInputStream(bIn, true).use { bzIn ->
                    TarArchiveInputStream(bzIn).use { tarIn ->
                        while (true) {
                            val entry = tarIn.nextEntry ?: break
                            val outFile = File(staging, entry.name)
                            if (!outFile.canonicalPath.startsWith(stagingCanon)) continue
                            if (entry.isDirectory) {
                                outFile.mkdirs()
                            } else {
                                outFile.parentFile?.mkdirs()
                                FileOutputStream(outFile).use { fos ->
                                    tarIn.copyTo(fos, 32 * 1024)
                                }
                            }
                        }
                    }
                }
            }
            tmpArchive.delete()

            resolveKokoroFiles(staging) ?: error("Downloaded voice pack is incomplete")
            synchronized(engineLock) {
                runCatching { cachedEngine?.release() }
                cachedEngine = null
            }
            if (target.exists()) target.deleteRecursively()
            if (!staging.renameTo(target)) {
                staging.copyRecursively(target, overwrite = true)
                staging.deleteRecursively()
            }
            packInstalled.value = isPackInstalled(ctx)
            downloadProgress.floatValue = 1f
            downloadStatus.value = "Ready on device"
            Result.success(Unit)
        } catch (e: Exception) {
            tmpArchive.delete()
            runCatching { staging.deleteRecursively() }
            Result.failure(e)
        } finally {
            downloading.value = false
        }
    }

    private fun ensureEngine(ctx: Context): OfflineTts {
        val files = resolveKokoroFiles(packDir(ctx))
            ?: error("Download the Global Voice Pack in Settings → Voice Studio first")
        synchronized(engineLock) {
            cachedEngine?.let { return it }
            val kokoro = OfflineTtsKokoroModelConfig(
                model = files.model.absolutePath,
                voices = files.voices.absolutePath,
                tokens = files.tokens.absolutePath,
                dataDir = files.dataDir.absolutePath,
                lexicon = files.lexicon,
                lang = "",
                dictDir = files.dictDir,
                lengthScale = 1.0f,
            )
            val modelCfg = OfflineTtsModelConfig().apply {
                this.kokoro = kokoro
                this.numThreads = 3
                this.debug = false
                this.provider = "cpu"
            }
            val cfg = OfflineTtsConfig(
                model = modelCfg,
                ruleFsts = "",
                ruleFars = "",
                maxNumSentences = 1,
                silenceScale = 0.2f,
            )
            val tts = OfflineTts(null, cfg)
            cachedEngine = tts
            return tts
        }
    }

    private fun containsDevanagari(text: String): Boolean =
        text.any { it in '\u0900'..'\u097F' }

    private fun containsUnsupportedKokoroScript(text: String): Boolean =
        text.any { ch ->
            ch in '\u0980'..'\u09FF' || // Bengali
                ch in '\u0600'..'\u06FF' || // Arabic / Urdu
                ch in '\u0B80'..'\u0BFF' || // Tamil
                ch in '\u0C00'..'\u0C7F' || // Telugu
                ch in '\u0A80'..'\u0AFF' || // Gujarati
                ch in '\u0A00'..'\u0A7F' || // Gurmukhi
                ch in '\u0D00'..'\u0D7F' || // Malayalam
                ch in '\u0400'..'\u04FF' || // Cyrillic
                ch in '\uAC00'..'\uD7AF'    // Korean
        }

    /** Fallback using Android's built-in TTS only when a script isn't covered by Kokoro. */
    private suspend fun synthesizeWithAndroidTts(
        ctx: Context,
        text: String,
        voice: VoiceStudioVoice,
        speed: Float,
        outFile: File,
    ): Boolean = suspendCancellableCoroutine { cont ->
        val appCtx = ctx.applicationContext
        var engineRef: TextToSpeech? = null
        val done = java.util.concurrent.atomic.AtomicBoolean(false)
        fun finish(ok: Boolean) {
            if (done.compareAndSet(false, true)) {
                runCatching { engineRef?.stop(); engineRef?.shutdown() }
                if (cont.isActive) cont.resume(ok)
            }
        }
        cont.invokeOnCancellation { finish(false) }
        runCatching {
            var tts: TextToSpeech? = null
            tts = TextToSpeech(appCtx) { status ->
                if (status != TextToSpeech.SUCCESS) { finish(false); return@TextToSpeech }
                val e = tts ?: run { finish(false); return@TextToSpeech }
                val locale = when {
                    text.any { it in '\u0980'..'\u09FF' } -> Locale("bn", "IN")
                    text.any { it in '\u0900'..'\u097F' } -> Locale("hi", "IN")
                    text.any { it in '\u0600'..'\u06FF' } -> Locale("ar")
                    text.any { it in '\u0400'..'\u04FF' } -> Locale("ru", "RU")
                    else -> Locale.US
                }
                runCatching { e.setLanguage(locale) }
                e.setSpeechRate(speed.coerceIn(0.75f, 1.35f))
                e.setPitch(if (voice.gender == "Female") 1.08f else 0.90f)
                val uid = UUID.randomUUID().toString()
                e.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {}
                    override fun onDone(utteranceId: String?) {
                        finish(outFile.exists() && outFile.length() > 44L)
                    }
                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) { finish(false) }
                    override fun onError(utteranceId: String?, errorCode: Int) { finish(false) }
                })
                outFile.parentFile?.mkdirs()
                val res = e.synthesizeToFile(text, Bundle(), outFile, uid)
                if (res != TextToSpeech.SUCCESS) finish(false)
            }
            engineRef = tts
        }.onFailure { finish(false) }
    }

    suspend fun synthesizeToWav(
        ctx: Context,
        text: String,
        voiceId: String = selectedVoiceId.value,
        speed: Float = speechSpeed.floatValue,
        outFile: File = File(ctx.cacheDir, "vs_${System.currentTimeMillis()}.wav"),
    ): Result<File> = withContext(Dispatchers.IO) {
        val clean = text.trim()
        if (clean.isEmpty()) return@withContext Result.failure(IllegalArgumentException("Enter text to speak"))
        val voice = voiceById(voiceId)
        try {
            // 1) Try Kokoro neural voice when pack is installed and script is supported.
            if (isPackInstalled(ctx) && !containsUnsupportedKokoroScript(clean)) {
                val sid = if (containsDevanagari(clean)) voice.sidHindi else voice.sidEnGlobal
                val kokoroOk = runCatching {
                    val tts = ensureEngine(ctx)
                    val audio = synchronized(engineLock) {
                        tts.generate(clean, sid, speed.coerceIn(0.75f, 1.35f))
                    }
                    if (audio.samples.isNotEmpty()) {
                        outFile.parentFile?.mkdirs()
                        audio.save(outFile.absolutePath) && outFile.exists() && outFile.length() > 44L
                    } else false
                }.getOrDefault(false)
                if (kokoroOk) return@withContext Result.success(outFile)
            }
            // 2) Global fallback so Arabic/Bangla/Urdu/mixed scripts ALWAYS produce playable audio.
            val fallbackOk = synthesizeWithAndroidTts(ctx, clean, voice, speed, outFile)
            if (fallbackOk) return@withContext Result.success(outFile)
            if (!isPackInstalled(ctx)) {
                error("Download the Global Voice Pack in Settings → Voice Studio first")
            }
            error("Could not synthesize audio for this text")
        } catch (e: Throwable) {
            Result.failure(if (e is Exception) e else RuntimeException(e.message ?: "Synthesis error", e))
        }
    }
}

/** Local-only store for typed ".vv ..." echo lines (never sent as text to WhatsApp). */
object VvLocal {
    private const val PREFS = "ayx_vv_local"
    private const val KEY = "items"
    private const val MAX = 300

    fun load(ctx: Context): List<GatewayClient.Msg> {
        val raw = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, "[]") ?: "[]"
        return runCatching {
            val a = JSONArray(raw)
            (0 until a.length()).map { i ->
                val o = a.getJSONObject(i)
                GatewayClient.Msg(o.getString("chat"), "", true, o.getString("text"), o.getLong("ts"))
            }
        }.getOrDefault(emptyList())
    }

    fun add(ctx: Context, chat: String, text: String, ts: Long) {
        val sp = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val a = runCatching { JSONArray(sp.getString(KEY, "[]")) }.getOrDefault(JSONArray())
        a.put(JSONObject().put("chat", chat).put("text", text).put("ts", ts))
        val out = JSONArray()
        for (i in maxOf(0, a.length() - MAX) until a.length()) out.put(a.get(i))
        sp.edit().putString(KEY, out.toString()).apply()
    }
}
