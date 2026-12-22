package ayx.whatsapp

import android.content.Context
import android.media.MediaRecorder
import android.os.Build
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Voice-note recorder for ChatDetail.
 *
 * Uses OGG / Opus natively on Android 10+ (API 29+) so WhatsApp & Baileys
 * accept the stream directly as a true `ptt: true` voice note (`OggS`
 * header) without transcoding. Pre-Q or OEM fallback uses MPEG-4 / AAC
 * (`.m4a`), which Baileys also accepts cleanly.
 */
data class RecordedVoiceNote(
    val file: File,
    val isOggOpus: Boolean,
    val durationSec: Int,
    val waveformB64: String,
    val mimeExt: String,
)

class ChatVoiceRecorder(private val ctx: Context) {
    private var recorder: MediaRecorder? = null
    private var outFile: File? = null
    private var isOgg: Boolean = false
    private var startedAtMs: Long = 0L
    private val samples = ArrayList<Int>(256)

    val active: Boolean get() = recorder != null

    fun start(): Boolean {
        cancel()
        val dir = File(ctx.cacheDir, "voice_notes").apply { mkdirs() }
        // Try OGG/Opus first on API 29+ (WhatsApp native voice-note codec).
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val oggFile = File(dir, "vn_${System.currentTimeMillis()}.ogg")
            if (tryStartRecorder(oggFile, useOggOpus = true)) {
                outFile = oggFile
                isOgg = true
                startedAtMs = System.currentTimeMillis()
                samples.clear()
                return true
            }
            runCatching { oggFile.delete() }
        }
        // Fallback: MPEG-4 AAC (.m4a)
        val m4aFile = File(dir, "vn_${System.currentTimeMillis()}.m4a")
        if (tryStartRecorder(m4aFile, useOggOpus = false)) {
            outFile = m4aFile
            isOgg = false
            startedAtMs = System.currentTimeMillis()
            samples.clear()
            return true
        }
        runCatching { m4aFile.delete() }
        return false
    }

    private fun tryStartRecorder(target: File, useOggOpus: Boolean): Boolean {
        val mr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) MediaRecorder(ctx) else @Suppress("DEPRECATION") MediaRecorder()
        return try {
            mr.setAudioSource(MediaRecorder.AudioSource.MIC)
            if (useOggOpus && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                mr.setOutputFormat(MediaRecorder.OutputFormat.OGG)
                mr.setAudioEncoder(MediaRecorder.AudioEncoder.OPUS)
                mr.setAudioSamplingRate(48000)
                mr.setAudioChannels(1)
                mr.setAudioEncodingBitRate(32000)
            } else {
                mr.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                mr.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                mr.setAudioSamplingRate(44100)
                mr.setAudioChannels(1)
                mr.setAudioEncodingBitRate(64000)
            }
            mr.setOutputFile(target.absolutePath)
            mr.prepare()
            mr.start()
            recorder = mr
            true
        } catch (_: Throwable) {
            runCatching { mr.reset() }
            runCatching { mr.release() }
            false
        }
    }

    /** Samples current mic amplitude mapped to 0f..1f and records for the 64-bar WhatsApp waveform. */
    fun sampleLevel(): Float {
        val mr = recorder ?: return 0.08f
        val raw = runCatching { mr.maxAmplitude }.getOrDefault(0).coerceIn(0, 32767)
        val norm = sqrt(raw / 32767f).coerceIn(0.05f, 1f)
        val byteVal = (norm * 100f).toInt().coerceIn(2, 100)
        samples.add(byteVal)
        return norm
    }

    fun elapsedMs(): Long = if (startedAtMs > 0L) (System.currentTimeMillis() - startedAtMs).coerceAtLeast(0L) else 0L

    /** Stops recording cleanly; returns null (and deletes file) if <350ms or empty. */
    suspend fun stop(): RecordedVoiceNote? = withContext(Dispatchers.IO) {
        val mr = recorder ?: return@withContext null
        val f = outFile
        val ogg = isOgg
        val durMs = elapsedMs()
        recorder = null
        outFile = null
        startedAtMs = 0L
        runCatching { mr.stop() }
        runCatching { mr.reset() }
        runCatching { mr.release() }
        if (f == null || !f.exists() || f.length() < 256L || durMs < 350L) {
            runCatching { f?.delete() }
            return@withContext null
        }
        val wave = buildWaveform64(samples)
        val waveB64 = Base64.encodeToString(wave, Base64.NO_WRAP)
        val sec = ((durMs + 500L) / 1000L).toInt().coerceAtLeast(1)
        RecordedVoiceNote(
            file = f,
            isOggOpus = ogg,
            durationSec = sec,
            waveformB64 = waveB64,
            mimeExt = if (ogg) "ogg" else "m4a",
        )
    }

    fun cancel() {
        val mr = recorder
        val f = outFile
        recorder = null
        outFile = null
        startedAtMs = 0L
        samples.clear()
        if (mr != null) {
            runCatching { mr.stop() }
            runCatching { mr.reset() }
            runCatching { mr.release() }
        }
        runCatching { f?.delete() }
    }

    private fun buildWaveform64(src: List<Int>): ByteArray {
        val out = ByteArray(64)
        if (src.isEmpty()) {
            for (i in 0 until 64) out[i] = (18 + ((i * 7) % 28)).toByte()
            return out
        }
        for (i in 0 until 64) {
            val start = (i * src.size) / 64
            val end = (((i + 1) * src.size) / 64).coerceAtLeast(start + 1).coerceAtMost(src.size)
            var peak = 0
            for (j in start until end) {
                val v = src[j]
                if (v > peak) peak = v
            }
            out[i] = min(100, peak.coerceAtLeast(4)).toByte()
        }
        return out
    }
}
