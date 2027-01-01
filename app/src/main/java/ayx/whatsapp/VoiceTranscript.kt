package ayx.whatsapp

import android.content.Context
import android.util.Base64
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/**
 * Voice note -> text (Raju order 2026-12-23): a text icon under the
 * voice note; tap it and the transcript appears under the bubble.
 *
 * Key rule: the USER'S OWN API key only — the same key chat translate
 * uses (Settings AI API key in [AiKeyStore] + the AI Lyrics API list).
 * Nothing goes to Raju's backend/Gemini pool, so his bill never pays
 * for this. No key configured = a clear "add your API key first"
 * message, no silent failure.
 *
 * Providers, in the user's configured order:
 *  - Groq / OpenAI-style: POST {base}/audio/transcriptions (Whisper),
 *    derived from the configured chat-completions URL.
 *  - Gemini key: native generateContent with the audio inline, asked
 *    to transcribe (and translate into the app language when it is
 *    not English).
 * Whisper returns the spoken language; when the app language differs,
 * the transcript is passed through the existing translate path once.
 */
object VoiceTranscript {

    sealed class Result {
        data class Ok(val text: String) : Result()
        data object NoKey : Result()
        data class Failed(val message: String) : Result()
    }

    private data class Api(val url: String, val key: String)

    /** User-configured APIs in failover order (same sources as translate). */
    private suspend fun apis(ctx: Context): List<Api> {
        val s = runCatching { GatewayClient.getSettings() }.getOrNull()
        val out = mutableListOf<Api>()
        // Primary AI key (chat translate's key), real value from AiKeyStore.
        val primaryKey = AiKeyStore.get(ctx).ifBlank {
            s?.aiApiKey?.trim()?.takeUnless { AiKeyStore.isMask(it) } ?: ""
        }
        if (primaryKey.isNotBlank()) {
            out.add(Api(s?.aiApiUrl?.ifBlank { Env.GROQ_CHAT_URL } ?: Env.GROQ_CHAT_URL, primaryKey))
        }
        s?.aiLyricsApis
            ?.filter { it.url.isNotBlank() && it.key.isNotBlank() && !AiKeyStore.isMask(it.key.trim()) }
            ?.forEach { api ->
                if (out.none { it.key == api.key.trim() }) out.add(Api(api.url, api.key.trim()))
            }
        return out
    }

    suspend fun hasKey(ctx: Context): Boolean = apis(ctx).isNotEmpty()

    /**
     * Transcribe the voice note at [mediaName] (gateway media file).
     * Result text is in the app's selected language when possible.
     */
    suspend fun transcribe(ctx: Context, mediaName: String): Result = withContext(Dispatchers.IO) {
        val audio = loadOrDownloadAudio(ctx, mediaName)
            ?: return@withContext Result.Failed("Voice note download failed. Check connection and try again.")
        // tinyasr (Recommended): fully on-device, zero API key needed.
        if (TinyAsr.engine(ctx) == "tinyasr") {
            if (!TinyAsr.available()) {
                if (apis(ctx).isEmpty()) {
                    return@withContext Result.Failed("Offline voice engine unavailable on this build.")
                }
            } else {
                if (TinyAsr.anyDownloaded(ctx) == null) {
                    val hi = TinyAsr.MODELS.first { it.id == "hi-mr-ur" }
                    TinyAsr.download(ctx, hi) {}
                }
                TinyAsr.transcribe(ctx, audio)?.let { return@withContext Result.Ok(it) }
                if (apis(ctx).isEmpty()) {
                    return@withContext Result.Failed("Offline transcription returned empty. Check downloaded speech model in Settings → UI → Voice.")
                }
            }
        }
        val apis = apis(ctx)
        if (apis.isEmpty()) return@withContext Result.NoKey
        if (audio.size > 24 * 1024 * 1024) {
            return@withContext Result.Failed("This voice note is too long to convert to text.")
        }
        val langName = Lang.languages.firstOrNull { it.first == Lang.code.value }?.second ?: "English"
        var lastError = "Could not convert this voice note to text. Please try again."
        for (api in apis) {
            val text = runCatching {
                if (api.url.contains("generativelanguage.googleapis.com")) {
                    geminiTranscribe(api.key, audio, langName)
                } else {
                    whisperTranscribe(api, audio)
                }
            }.getOrNull()
            if (!text.isNullOrBlank()) {
                // Whisper gives the spoken language; bring it to the app
                // language via ML Kit on-device (no API key).
                val finalText = if (Lang.code.value != "en" &&
                    !api.url.contains("generativelanguage.googleapis.com")
                ) {
                    run { MessageTranslator.ensureInit(ctx); MessageTranslator.translate(text, Lang.code.value) } ?: text
                } else text
                return@withContext Result.Ok(finalText.trim())
            }
            lastError = "Could not convert this voice note to text. Check your API key and try again."
        }
        Result.Failed(lastError)
    }

    /**
     * Reads cached voice note bytes first (instant 0ms); if missing (e.g. auto-download off),
     * automatically downloads from the gateway with retries and caches locally so Play is instant too.
     */
    private suspend fun loadOrDownloadAudio(ctx: Context, mediaName: String): ByteArray? {
        val cached = StatusMediaCache.fileFor(ctx, mediaName)
        if (cached.isFile && cached.length() > 256L) {
            runCatching { cached.readBytes() }.getOrNull()?.takeIf { it.isNotEmpty() }?.let { return it }
        }
        val url = GatewayClient.mediaUrl(mediaName)
        repeat(3) { attempt ->
            val bytes = runCatching {
                val c = (URL(url).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 15_000
                    readTimeout = 45_000
                    GatewayAuth.token()?.let { setRequestProperty("X-Api-Token", it) }
                }
                try {
                    if (c.responseCode in 200..299) c.inputStream.use { it.readBytes() } else null
                } finally {
                    c.disconnect()
                }
            }.getOrNull()
            if (bytes != null && bytes.size > 256) {
                runCatching {
                    val tmp = java.io.File(cached.parentFile, cached.name + ".tmp")
                    tmp.writeBytes(bytes)
                    if (cached.exists()) cached.delete()
                    tmp.renameTo(cached)
                }
                return bytes
            }
            if (attempt < 2) kotlinx.coroutines.delay(1_200L)
        }
        return null
    }

    /** OpenAI-compatible Whisper transcription (Groq/OpenAI). */
    private fun whisperTranscribe(api: Api, audio: ByteArray): String? {
        val base = api.url.substringBefore("/chat/completions").trimEnd('/')
        val endpoint = "$base/audio/transcriptions"
        val model = if (endpoint.contains("groq.com")) "whisper-large-v3-turbo" else "whisper-1"
        val boundary = "----ayx" + UUID.randomUUID().toString().replace("-", "")
        val body = ByteArrayOutputStream()
        fun field(name: String, value: String) {
            body.write("--$boundary\r\n".toByteArray())
            body.write("Content-Disposition: form-data; name=\"$name\"\r\n\r\n".toByteArray())
            body.write("$value\r\n".toByteArray())
        }
        field("model", model)
        field("response_format", "json")
        body.write("--$boundary\r\n".toByteArray())
        body.write(
            ("Content-Disposition: form-data; name=\"file\"; filename=\"voice.ogg\"\r\n" +
                "Content-Type: audio/ogg\r\n\r\n").toByteArray()
        )
        body.write(audio)
        body.write("\r\n--$boundary--\r\n".toByteArray())
        val c = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            doOutput = true
            connectTimeout = 15_000
            readTimeout = 120_000
            setRequestProperty("Authorization", "Bearer ${api.key}")
            setRequestProperty("Content-Type", "multipart/form-data; boundary=$boundary")
        }
        c.outputStream.use { it.write(body.toByteArray()) }
        val txt = (if (c.responseCode in 200..299) c.inputStream else c.errorStream)
            ?.bufferedReader()?.use { it.readText() } ?: return null
        if (c.responseCode !in 200..299) return null
        return JSONObject(txt).optString("text").ifBlank { null }
    }

    /** Gemini native: audio inline, transcribe into the app language. */
    private fun geminiTranscribe(key: String, audio: ByteArray, langName: String): String? {
        val prompt = if (langName == "English") {
            "Transcribe this voice note exactly. Reply with only the transcript text, nothing else."
        } else {
            "Transcribe this voice note and translate it into $langName. Reply with only the translated text, nothing else."
        }
        val body = JSONObject().put(
            "contents", JSONArray().put(
                JSONObject().put(
                    "parts", JSONArray()
                        .put(JSONObject().put("text", prompt))
                        .put(
                            JSONObject().put(
                                "inline_data", JSONObject()
                                    .put("mime_type", "audio/ogg")
                                    .put("data", Base64.encodeToString(audio, Base64.NO_WRAP))
                            )
                        )
                )
            )
        )
        val url = "https://generativelanguage.googleapis.com/v1beta/models/" +
            "gemini-2.0-flash:generateContent?key=$key"
        val c = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            doOutput = true
            connectTimeout = 15_000
            readTimeout = 120_000
            setRequestProperty("Content-Type", "application/json")
        }
        c.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
        val txt = (if (c.responseCode in 200..299) c.inputStream else c.errorStream)
            ?.bufferedReader()?.use { it.readText() } ?: return null
        if (c.responseCode !in 200..299) return null
        val parts = JSONObject(txt).optJSONArray("candidates")
            ?.optJSONObject(0)?.optJSONObject("content")?.optJSONArray("parts")
            ?: return null
        val sb = StringBuilder()
        for (i in 0 until parts.length()) sb.append(parts.optJSONObject(i)?.optString("text") ?: "")
        return sb.toString().ifBlank { null }
    }
}
