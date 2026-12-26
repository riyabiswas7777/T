package ayx.whatsapp

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import com.k2fsa.sherpa.onnx.OfflineTts
import com.k2fsa.sherpa.onnx.OfflineTtsConfig
import com.k2fsa.sherpa.onnx.OfflineTtsModelConfig
import com.k2fsa.sherpa.onnx.OfflineTtsVitsModelConfig
import kotlinx.coroutines.Dispatchers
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

/**
 * On-device Voice Studio powered by k2-fsa/sherpa-onnx (Piper VITS v2.0.4).
 * Zero API keys, zero cloud calls: users download either or both soft
 * real-human models directly onto their own device.
 */
data class VoiceStudioModel(
    val id: String,
    val name: String,
    val gender: String,
    val badge: String,
    val description: String,
    val archiveName: String,
    val url: String,
    val sizeBytes: Long,
    val sampleText: String,
)

object VoiceStudio {
    private const val PREF = "ayx_voice_studio_v1"

    /** Exactly 2 soft, natural, real-human voices (1 Female + 1 Male). */
    val MODELS: List<VoiceStudioModel> = listOf(
        VoiceStudioModel(
            id = "female_soft",
            name = "Priyamvada",
            gender = "Female",
            badge = "F",
            description = "Soft natural human voice · Hindi & Hinglish (Piper VITS)",
            archiveName = "vits-piper-hi_IN-priyamvada-medium.tar.bz2",
            url = "https://github.com/k2-fsa/sherpa-onnx/releases/download/tts-models/vits-piper-hi_IN-priyamvada-medium.tar.bz2",
            sizeBytes = 67_240_610L,
            sampleText = "Namaste! Main Priyamvada hoon, aapki soft natural voice.",
        ),
        VoiceStudioModel(
            id = "male_soft",
            name = "Rohan",
            gender = "Male",
            badge = "M",
            description = "Soft natural human voice · Hindi & Hinglish (Piper VITS)",
            archiveName = "vits-piper-hi_IN-rohan-medium.tar.bz2",
            url = "https://github.com/k2-fsa/sherpa-onnx/releases/download/tts-models/vits-piper-hi_IN-rohan-medium.tar.bz2",
            sizeBytes = 67_221_139L,
            sampleText = "Namaste! Main Rohan hoon, yeh meri real human voice hai.",
        ),
    )

    val selectedModelId = mutableStateOf("female_soft")
    val speechSpeed = mutableFloatStateOf(1.0f)
    val installedIds = mutableStateMapOf<String, Boolean>()
    val downloadingId = mutableStateOf<String?>(null)
    val downloadProgress = mutableFloatStateOf(0f)
    val downloadStatus = mutableStateOf("")

    private var prefs: SharedPreferences? = null
    private val engineLock = Any()
    private var cachedEngineId: String? = null
    private var cachedEngine: OfflineTts? = null

    fun init(ctx: Context) {
        if (prefs == null) {
            val p = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE)
            prefs = p
            selectedModelId.value = p.getString("selectedModelId", "female_soft")
                ?.takeIf { id -> MODELS.any { it.id == id } } ?: "female_soft"
            speechSpeed.floatValue = p.getFloat("speechSpeed", 1.0f).coerceIn(0.75f, 1.35f)
        }
        refreshInstalled(ctx)
    }

    fun selectModel(id: String) {
        if (MODELS.none { it.id == id }) return
        selectedModelId.value = id
        prefs?.edit()?.putString("selectedModelId", id)?.apply()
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

    fun modelById(id: String): VoiceStudioModel =
        MODELS.firstOrNull { it.id == id } ?: MODELS.first()

    fun selectedModel(): VoiceStudioModel = modelById(selectedModelId.value)

    private fun rootDir(ctx: Context): File = File(ctx.filesDir, "voice_studio")
    private fun modelDir(ctx: Context, modelId: String): File = File(rootDir(ctx), modelId)

    private data class ResolvedModelFiles(val onnx: File, val tokens: File, val dataDir: File?)

    private fun resolveFiles(dir: File): ResolvedModelFiles? {
        if (!dir.exists() || !dir.isDirectory) return null
        var onnx: File? = null
        var tokens: File? = null
        var dataDir: File? = null
        dir.walkTopDown().maxDepth(4).forEach { f ->
            if (f.isFile && !f.name.startsWith(".")) {
                if (onnx == null && f.name.endsWith(".onnx")) onnx = f
                if (tokens == null && f.name == "tokens.txt") tokens = f
            } else if (f.isDirectory && f.name == "espeak-ng-data" && dataDir == null) {
                dataDir = f
            }
        }
        val o = onnx ?: return null
        val t = tokens ?: return null
        return if (o.length() > 1_000_000L && t.length() > 0L) ResolvedModelFiles(o, t, dataDir) else null
    }

    fun isInstalled(ctx: Context, modelId: String): Boolean =
        resolveFiles(modelDir(ctx, modelId)) != null

    fun installedSizeMb(ctx: Context, modelId: String): String {
        val d = modelDir(ctx, modelId)
        if (!d.exists()) return ""
        var total = 0L
        d.walkTopDown().forEach { if (it.isFile) total += it.length() }
        return "%.1f MB".format(total / (1024.0 * 1024.0))
    }

    fun refreshInstalled(ctx: Context) {
        MODELS.forEach { m -> installedIds[m.id] = isInstalled(ctx, m.id) }
    }

    fun releaseEngine() {
        synchronized(engineLock) {
            runCatching { cachedEngine?.release() }
            cachedEngine = null
            cachedEngineId = null
        }
    }

    fun deleteModel(ctx: Context, model: VoiceStudioModel) {
        synchronized(engineLock) {
            if (cachedEngineId == model.id) {
                runCatching { cachedEngine?.release() }
                cachedEngine = null
                cachedEngineId = null
            }
        }
        runCatching { modelDir(ctx, model.id).deleteRecursively() }
        installedIds[model.id] = false
    }

    suspend fun downloadModel(ctx: Context, model: VoiceStudioModel): Result<Unit> = withContext(Dispatchers.IO) {
        if (downloadingId.value != null) {
            return@withContext Result.failure(IllegalStateException("Another voice model is downloading"))
        }
        downloadingId.value = model.id
        downloadProgress.floatValue = 0f
        downloadStatus.value = "Connecting…"

        val base = rootDir(ctx).apply { mkdirs() }
        val tmpArchive = File(base, "${model.id}.tar.bz2.tmp")
        val staging = File(base, "${model.id}.staging")
        val target = modelDir(ctx, model.id)
        try {
            tmpArchive.delete()
            if (staging.exists()) staging.deleteRecursively()
            staging.mkdirs()

            var currentUrl = model.url
            var conn: HttpURLConnection? = null
            var redirects = 0
            while (redirects < 6) {
                val c = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                    instanceFollowRedirects = true
                    connectTimeout = 20_000
                    readTimeout = 45_000
                    setRequestProperty("User-Agent", "WhatsAyX-VoiceStudio/1.0")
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

            val total = activeConn.contentLengthLong.takeIf { it > 0 } ?: model.sizeBytes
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
                            val frac = (downloaded.toFloat() / total.toFloat()).coerceIn(0f, 0.85f)
                            downloadProgress.floatValue = frac
                            val dlMb = "%.1f".format(downloaded / (1024.0 * 1024.0))
                            val totMb = "%.1f".format(total / (1024.0 * 1024.0))
                            downloadStatus.value = "Downloading $dlMb / $totMb MB"
                        }
                    }
                }
            }
            activeConn.disconnect()

            downloadProgress.floatValue = 0.88f
            downloadStatus.value = "Extracting voice model…"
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

            val verified = resolveFiles(staging) ?: error("Downloaded model archive is incomplete")
            // Keep target clean before moving staging into place.
            synchronized(engineLock) {
                if (cachedEngineId == model.id) {
                    runCatching { cachedEngine?.release() }
                    cachedEngine = null
                    cachedEngineId = null
                }
            }
            if (target.exists()) target.deleteRecursively()
            if (!staging.renameTo(target)) {
                staging.copyRecursively(target, overwrite = true)
                staging.deleteRecursively()
            }
            require(resolveFiles(target) != null && verified.onnx.name.isNotBlank()) { "Install check failed" }
            installedIds[model.id] = true
            selectModel(model.id)
            downloadProgress.floatValue = 1f
            downloadStatus.value = "Ready on device"
            Result.success(Unit)
        } catch (e: Exception) {
            tmpArchive.delete()
            runCatching { staging.deleteRecursively() }
            Result.failure(e)
        } finally {
            downloadingId.value = null
        }
    }

    private fun ensureEngine(ctx: Context, modelId: String): OfflineTts {
        val dir = modelDir(ctx, modelId)
        val files = resolveFiles(dir)
            ?: error("Download ${modelById(modelId).name} in Settings → Voice Studio first")
        synchronized(engineLock) {
            if (cachedEngine != null && cachedEngineId == modelId) {
                return cachedEngine!!
            }
            runCatching { cachedEngine?.release() }
            cachedEngine = null
            cachedEngineId = null
            val vits = OfflineTtsVitsModelConfig(
                model = files.onnx.absolutePath,
                lexicon = "",
                tokens = files.tokens.absolutePath,
                dataDir = files.dataDir?.absolutePath ?: "",
                dictDir = "",
                noiseScale = 0.667f,
                noiseScaleW = 0.8f,
                lengthScale = 1.0f,
            )
            val modelCfg = OfflineTtsModelConfig().apply {
                this.vits = vits
                this.numThreads = 2
                this.debug = false
                this.provider = "cpu"
            }
            val cfg = OfflineTtsConfig(
                model = modelCfg,
                ruleFsts = "",
                ruleFars = "",
                maxNumSentences = 2,
                silenceScale = 0.25f,
            )
            val tts = OfflineTts(null, cfg)
            cachedEngine = tts
            cachedEngineId = modelId
            return tts
        }
    }

    suspend fun synthesizeToWav(
        ctx: Context,
        text: String,
        modelId: String = selectedModelId.value,
        speed: Float = speechSpeed.floatValue,
        outFile: File = File(ctx.cacheDir, "vs_${System.currentTimeMillis()}.wav"),
    ): Result<File> = withContext(Dispatchers.IO) {
        val clean = text.trim()
        if (clean.isEmpty()) return@withContext Result.failure(IllegalArgumentException("Enter text to speak"))
        try {
            val tts = ensureEngine(ctx, modelId)
            val audio = synchronized(engineLock) {
                tts.generate(clean, 0, speed.coerceIn(0.75f, 1.35f))
            }
            if (audio.samples.isEmpty()) error("No audio samples generated")
            outFile.parentFile?.mkdirs()
            val ok = audio.save(outFile.absolutePath)
            if (!ok || !outFile.exists() || outFile.length() <= 44L) {
                error("Failed to write WAV file")
            }
            Result.success(outFile)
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
