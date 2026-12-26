package ayx.whatsapp

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaCodec
import android.media.MediaFormat
import android.media.MediaRecorder
import android.os.Build
import android.os.Process
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Recorded WhatsApp voice note payload ready to upload via /sendmedia (type="ptt").
 *
 * Captures 48 kHz mono 16-bit PCM via AudioRecord and encodes directly to RFC 7845
 * OGG/Opus using Android's MediaCodec Opus encoder + OggOpusMuxer (so official
 * WhatsApp always receives a valid OGG/Opus ptt note, never AAC/M4A mislabeled as ptt).
 * Falls back cleanly to a 48 kHz mono PCM WAV file if hardware/codec Opus fails so
 * the embedded Node gateway can transcode it via opusscript.
 */
data class RecordedVoiceNote(
    val file: File,
    val isOggOpus: Boolean,
    val durationSec: Int,
    val waveformB64: String,
    val mimeExt: String,
)

class ChatVoiceRecorder(private val ctx: Context) {
    private var audioRecord: AudioRecord? = null
    private var recThread: Thread? = null
    private var pcmFile: File? = null
    private var baseStamp: Long = 0L
    private var startedAtMs: Long = 0L
    private var accumulatedMs: Long = 0L
    private var hasSegmented: Boolean = false
    private var sampleRate: Int = 48_000
    private var totalSamples: Long = 0L

    @Volatile
    private var running: Boolean = false

    @Volatile
    private var liveLevel: Float = 0.08f

    private val samplesLock = Any()
    private val samples = ArrayList<Int>(512)
    private val opusPackets = ArrayList<ByteArray>(512)
    private var mediaCodec: MediaCodec? = null

    val active: Boolean get() = running && audioRecord != null
    val hasDraft: Boolean
        get() = !active && pcmFile?.let { it.isFile && it.length() > 64L } == true && (accumulatedMs > 0L || totalSamples > 0L)

    @SuppressLint("MissingPermission")
    fun start(append: Boolean = false): Boolean {
        if (active) return true
        val dir = File(ctx.cacheDir, "voice_notes").apply { mkdirs() }
        val appending = append && pcmFile?.isFile == true && accumulatedMs > 0L
        val rawPcm: File
        val stamp: Long
        var rate: Int
        if (appending) {
            rawPcm = pcmFile!!
            stamp = baseStamp
            rate = sampleRate
            hasSegmented = true
        } else {
            cleanupPartial()
            stamp = System.currentTimeMillis()
            rawPcm = File(dir, "vn_$stamp.pcm")
            rate = 48_000
            if (AudioRecord.getMinBufferSize(rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT) <= 0) {
                rate = 16_000
            }
            accumulatedMs = 0L
            hasSegmented = false
            totalSamples = 0L
            synchronized(samplesLock) {
                samples.clear()
                opusPackets.clear()
            }
        }

        val minBuf = AudioRecord.getMinBufferSize(
            rate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        )
        if (minBuf <= 0) return false

        val chunkBytes = (rate / 50) * 2 // 20 ms mono 16-bit PCM (1920 bytes @ 48 kHz)
        val recBufBytes = maxOf(minBuf * 2, chunkBytes * 8)

        val ar = runCatching {
            AudioRecord(
                MediaRecorder.AudioSource.MIC,
                rate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                recBufBytes,
            )
        }.getOrNull() ?: return false

        if (ar.state != AudioRecord.STATE_INITIALIZED) {
            runCatching { ar.release() }
            return false
        }

        // For single-segment recording we can stream into MediaCodec in real time;
        // once paused/appended we close live codec and batch-encode the full combined PCM on send.
        val codec = if (!appending && rate == 48_000 && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching {
                MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_OPUS).apply {
                    val fmt = MediaFormat.createAudioFormat(
                        MediaFormat.MIMETYPE_AUDIO_OPUS,
                        48_000,
                        1,
                    ).apply {
                        setInteger(MediaFormat.KEY_BIT_RATE, 32_000)
                        setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, maxOf(chunkBytes * 2, 8192))
                    }
                    configure(fmt, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
                    start()
                }
            }.getOrNull()
        } else {
            null
        }

        val pcmOut = runCatching { FileOutputStream(rawPcm, appending) }.getOrNull()
        if (pcmOut == null) {
            runCatching { codec?.stop(); codec?.release() }
            runCatching { ar.release() }
            return false
        }

        runCatching { ar.startRecording() }.onFailure {
            runCatching { pcmOut.close() }
            runCatching { codec?.stop(); codec?.release() }
            runCatching { ar.release() }
            if (!appending) rawPcm.delete()
            return false
        }

        audioRecord = ar
        mediaCodec = codec
        pcmFile = rawPcm
        baseStamp = stamp
        sampleRate = rate
        startedAtMs = System.currentTimeMillis()
        liveLevel = 0.08f
        running = true

        val thread = Thread({
            runCatching { Process.setThreadPriority(Process.THREAD_PRIORITY_AUDIO) }
            val buf = ByteArray(chunkBytes)
            val info = MediaCodec.BufferInfo()
            try {
                while (running) {
                    val n = ar.read(buf, 0, buf.size)
                    if (n <= 0) continue
                    val evenBytes = n and 0x7FFFFFFE
                    if (evenBytes <= 0) continue

                    runCatching { pcmOut.write(buf, 0, evenBytes) }

                    // Peak amplitude for live waveform UI + 64-byte WhatsApp waveform
                    var peak = 0
                    var idx = 0
                    while (idx + 1 < evenBytes) {
                        val s = ((buf[idx + 1].toInt() shl 8) or (buf[idx].toInt() and 0xFF)).toShort().toInt()
                        val a = abs(s)
                        if (a > peak) peak = a
                        idx += 2
                    }
                    val norm = sqrt(peak.coerceIn(0, 32767) / 32767f).coerceIn(0.05f, 1f)
                    liveLevel = norm
                    val waveVal = (norm * 100f).toInt().coerceIn(2, 100)

                    val sampleCount = evenBytes / 2L
                    val ptsUs = (totalSamples * 1_000_000L) / sampleRate
                    totalSamples += sampleCount

                    synchronized(samplesLock) {
                        if (samples.size < 4096) samples.add(waveVal)
                    }

                    val mc = mediaCodec
                    if (mc != null) {
                        val fed = runCatching {
                            feedPcmToCodec(mc, buf, evenBytes, ptsUs)
                            drainCodecPackets(mc, info, endOfStream = false)
                            true
                        }.getOrDefault(false)
                        if (!fed) {
                            runCatching { mc.stop(); mc.release() }
                            mediaCodec = null
                        }
                    }
                }
            } finally {
                runCatching { pcmOut.flush() }
                runCatching { pcmOut.close() }
            }
        }, "AyXVoiceRec")
        recThread = thread
        thread.start()
        return true
    }

    fun sampleLevel(): Float = if (running) liveLevel else 0.08f

    fun elapsedMs(): Long {
        val seg = if (startedAtMs > 0L) (System.currentTimeMillis() - startedAtMs).coerceAtLeast(0L) else 0L
        return (accumulatedMs + seg).coerceAtLeast(0L)
    }

    /** Stops active mic capture while preserving PCM segments + waveform so a subsequent hold appends onto this draft. */
    suspend fun pauseSegment(): Boolean = withContext(Dispatchers.IO) {
        val ar = audioRecord
        val thread = recThread
        if (ar != null) {
            val segMs = if (startedAtMs > 0L) (System.currentTimeMillis() - startedAtMs).coerceAtLeast(0L) else 0L
            running = false
            recThread = null
            audioRecord = null
            runCatching { thread?.join(1200) }
            runCatching { ar.stop() }
            runCatching { ar.release() }
            accumulatedMs += segMs
        }
        startedAtMs = 0L
        hasSegmented = true
        // Discard partial streaming codec state; combined rawPcm will be encoded seamlessly on stop().
        val mc = mediaCodec
        mediaCodec = null
        if (mc != null) {
            runCatching { mc.stop() }
            runCatching { mc.release() }
        }
        synchronized(samplesLock) { opusPackets.clear() }
        hasDraft
    }

    private fun batchEncodePcmToOpus(rawPcm: File, rate: Int): List<ByteArray> {
        if (rate != 48_000 || Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return emptyList()
        val pkts = ArrayList<ByteArray>(512)
        val chunkBytes = 1920
        val mc = runCatching {
            MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_OPUS).apply {
                val fmt = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_OPUS, 48_000, 1).apply {
                    setInteger(MediaFormat.KEY_BIT_RATE, 32_000)
                    setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, maxOf(chunkBytes * 4, 8192))
                }
                configure(fmt, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
                start()
            }
        }.getOrNull() ?: return emptyList()
        try {
            val buf = ByteArray(chunkBytes * 2)
            val info = MediaCodec.BufferInfo()
            var ptsSamples = 0L
            synchronized(samplesLock) { opusPackets.clear() }
            FileInputStream(rawPcm).use { inp ->
                while (true) {
                    val r = inp.read(buf)
                    if (r <= 0) break
                    val even = r and 0x7FFFFFFE
                    if (even <= 0) continue
                    val ptsUs = (ptsSamples * 1_000_000L) / rate
                    feedPcmToCodec(mc, buf, even, ptsUs)
                    drainCodecPackets(mc, info, endOfStream = false)
                    ptsSamples += (even / 2L)
                }
            }
            val endPtsUs = (ptsSamples * 1_000_000L) / rate
            val inIdx = mc.dequeueInputBuffer(30_000L)
            if (inIdx >= 0) {
                mc.queueInputBuffer(inIdx, 0, 0, endPtsUs, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
            }
            drainCodecPackets(mc, info, endOfStream = true)
            synchronized(samplesLock) {
                pkts.addAll(opusPackets)
                opusPackets.clear()
            }
        } catch (_: Throwable) {
            pkts.clear()
        } finally {
            runCatching { mc.stop() }
            runCatching { mc.release() }
        }
        return pkts
    }

    suspend fun stop(): RecordedVoiceNote? = withContext(Dispatchers.IO) {
        val ar = audioRecord
        val thread = recThread
        val rawPcm = pcmFile ?: return@withContext null
        val stamp = baseStamp
        val rate = sampleRate
        val wallDurMs = elapsedMs()
        val capturedSamples = totalSamples

        if (ar != null) {
            running = false
            recThread = null
            audioRecord = null
            runCatching { thread?.join(1500) }
            runCatching { ar.stop() }
            runCatching { ar.release() }
        }

        val mc = mediaCodec
        mediaCodec = null
        if (mc != null && !hasSegmented) {
            runCatching {
                val endPtsUs = (capturedSamples * 1_000_000L) / rate.coerceAtLeast(1)
                val inIdx = mc.dequeueInputBuffer(30_000L)
                if (inIdx >= 0) {
                    mc.queueInputBuffer(inIdx, 0, 0, endPtsUs, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                }
                drainCodecPackets(mc, MediaCodec.BufferInfo(), endOfStream = true)
            }
            runCatching { mc.stop() }
            runCatching { mc.release() }
        } else if (mc != null) {
            runCatching { mc.stop() }
            runCatching { mc.release() }
        }

        val waveList: List<Int>
        var pkts: List<ByteArray>
        synchronized(samplesLock) {
            waveList = samples.toList()
            pkts = if (hasSegmented) emptyList() else opusPackets.toList()
            samples.clear()
            opusPackets.clear()
        }

        pcmFile = null
        startedAtMs = 0L
        accumulatedMs = 0L
        val useSegmented = hasSegmented
        hasSegmented = false

        val pcmDurMs = if (rate > 0) (capturedSamples * 1000L) / rate else 0L
        val durMs = maxOf(wallDurMs, pcmDurMs)
        if (!rawPcm.isFile || rawPcm.length() <= 64L || durMs < 350L) {
            runCatching { rawPcm.delete() }
            return@withContext null
        }

        if (pkts.size < 2 || useSegmented) {
            val encoded = batchEncodePcmToOpus(rawPcm, rate)
            if (encoded.size >= 2) pkts = encoded
        }

        val dir = rawPcm.parentFile ?: File(ctx.cacheDir, "voice_notes").apply { mkdirs() }
        val wave = buildWaveform64(waveList)
        val waveB64 = Base64.encodeToString(wave, Base64.NO_WRAP)
        val sec = ((durMs + 500L) / 1000L).toInt().coerceAtLeast(1)

        // Primary path: emit genuine RFC 7845 OGG/Opus file from encoded packets
        if (pkts.size >= 2) {
            val oggFile = File(dir, "vn_$stamp.ogg")
            val ok = runCatching {
                OggOpusMuxer.writeOggOpus(oggFile, pkts, inputSampleRate = rate, vendor = "WhatsAyX")
                oggFile.isFile && oggFile.length() > 64L && hasMagic(oggFile, "OggS")
            }.getOrDefault(false)
            if (ok) {
                runCatching { rawPcm.delete() }
                return@withContext RecordedVoiceNote(
                    file = oggFile,
                    isOggOpus = true,
                    durationSec = sec,
                    waveformB64 = waveB64,
                    mimeExt = "ogg",
                )
            }
            runCatching { oggFile.delete() }
        }

        // Fallback path: write standard 16-bit mono RIFF WAV for gateway opusscript encoding
        val wavFile = File(dir, "vn_$stamp.wav")
        val wavOk = runCatching {
            writeWavFromPcm(rawPcm, wavFile, sampleRate = rate, channels = 1, bitsPerSample = 16)
            wavFile.isFile && wavFile.length() > 64L
        }.getOrDefault(false)
        runCatching { rawPcm.delete() }
        if (!wavOk) {
            runCatching { wavFile.delete() }
            return@withContext null
        }
        RecordedVoiceNote(
            file = wavFile,
            isOggOpus = false,
            durationSec = sec,
            waveformB64 = waveB64,
            mimeExt = "wav",
        )
    }

    fun cancel() {
        running = false
        val ar = audioRecord
        val thread = recThread
        val mc = mediaCodec
        val raw = pcmFile
        audioRecord = null
        recThread = null
        mediaCodec = null
        pcmFile = null
        startedAtMs = 0L
        accumulatedMs = 0L
        hasSegmented = false
        totalSamples = 0L
        runCatching { thread?.join(600) }
        runCatching { ar?.stop() }
        runCatching { ar?.release() }
        runCatching { mc?.stop() }
        runCatching { mc?.release() }
        runCatching { raw?.delete() }
        synchronized(samplesLock) {
            samples.clear()
            opusPackets.clear()
        }
    }

    private fun cleanupPartial() {
        if (audioRecord != null || mediaCodec != null || pcmFile != null) cancel()
    }

    private fun feedPcmToCodec(mc: MediaCodec, buf: ByteArray, len: Int, startPtsUs: Long) {
        var offset = 0
        var writtenSamples = 0L
        while (offset < len) {
            val inIdx = mc.dequeueInputBuffer(15_000L)
            if (inIdx < 0) break
            val inBuf = mc.getInputBuffer(inIdx) ?: break
            inBuf.clear()
            val take = minOf(inBuf.remaining(), len - offset) and 0x7FFFFFFE
            if (take <= 0) {
                mc.queueInputBuffer(inIdx, 0, 0, startPtsUs, 0)
                break
            }
            inBuf.put(buf, offset, take)
            val pts = startPtsUs + (writtenSamples * 1_000_000L) / sampleRate
            mc.queueInputBuffer(inIdx, 0, take, pts, 0)
            offset += take
            writtenSamples += (take / 2L)
        }
    }

    private fun drainCodecPackets(mc: MediaCodec, info: MediaCodec.BufferInfo, endOfStream: Boolean) {
        val timeoutUs = if (endOfStream) 8_000L else 0L
        var emptyTries = 0
        while (true) {
            val outIdx = mc.dequeueOutputBuffer(info, timeoutUs)
            when {
                outIdx >= 0 -> {
                    emptyTries = 0
                    val isConfig = (info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0
                    if (!isConfig && info.size > 0) {
                        val outBuf = mc.getOutputBuffer(outIdx)
                        if (outBuf != null) {
                            outBuf.position(info.offset)
                            outBuf.limit(info.offset + info.size)
                            val pkt = ByteArray(info.size)
                            outBuf.get(pkt)
                            if (!isOpusHeaderPacket(pkt)) {
                                synchronized(samplesLock) { opusPackets.add(pkt) }
                            }
                        }
                    }
                    val eos = (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0
                    mc.releaseOutputBuffer(outIdx, false)
                    if (eos) break
                }
                outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> continue
                outIdx == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                    if (!endOfStream) break
                    emptyTries++
                    if (emptyTries >= 30) break
                }
                else -> break
            }
        }
    }

    private fun isOpusHeaderPacket(pkt: ByteArray): Boolean {
        if (pkt.size < 8) return false
        val tag = String(pkt, 0, 8, Charsets.US_ASCII)
        return tag == "OpusHead" || tag == "OpusTags" || tag == "AOPUSHDR"
    }

    private fun hasMagic(f: File, magic: String): Boolean = runCatching {
        FileInputStream(f).use { inp ->
            val hdr = ByteArray(4)
            inp.read(hdr) == 4 && String(hdr, Charsets.US_ASCII) == magic
        }
    }.getOrDefault(false)

    private fun writeWavFromPcm(
        pcm: File,
        wav: File,
        sampleRate: Int,
        channels: Int,
        bitsPerSample: Int,
    ) {
        val dataBytes = pcm.length().coerceAtMost(Int.MAX_VALUE.toLong() - 44L).toInt()
        val byteRate = sampleRate * channels * (bitsPerSample / 8)
        val blockAlign = channels * (bitsPerSample / 8)
        val totalSize = 36 + dataBytes
        FileOutputStream(wav).use { out ->
            val hdr = ByteArray(44)
            hdr[0] = 'R'.code.toByte(); hdr[1] = 'I'.code.toByte(); hdr[2] = 'F'.code.toByte(); hdr[3] = 'F'.code.toByte()
            putLe32(hdr, 4, totalSize)
            hdr[8] = 'W'.code.toByte(); hdr[9] = 'A'.code.toByte(); hdr[10] = 'V'.code.toByte(); hdr[11] = 'E'.code.toByte()
            hdr[12] = 'f'.code.toByte(); hdr[13] = 'm'.code.toByte(); hdr[14] = 't'.code.toByte(); hdr[15] = ' '.code.toByte()
            putLe32(hdr, 16, 16) // PCM fmt chunk size
            putLe16(hdr, 20, 1)  // PCM format = 1
            putLe16(hdr, 22, channels)
            putLe32(hdr, 24, sampleRate)
            putLe32(hdr, 28, byteRate)
            putLe16(hdr, 32, blockAlign)
            putLe16(hdr, 34, bitsPerSample)
            hdr[36] = 'd'.code.toByte(); hdr[37] = 'a'.code.toByte(); hdr[38] = 't'.code.toByte(); hdr[39] = 'a'.code.toByte()
            putLe32(hdr, 40, dataBytes)
            out.write(hdr)
            FileInputStream(pcm).use { inp ->
                val copyBuf = ByteArray(8192)
                var rem = dataBytes
                while (rem > 0) {
                    val r = inp.read(copyBuf, 0, minOf(copyBuf.size, rem))
                    if (r <= 0) break
                    out.write(copyBuf, 0, r)
                    rem -= r
                }
            }
        }
    }

    private fun buildWaveform64(src: List<Int>): ByteArray {
        val out = ByteArray(64)
        if (src.isEmpty()) {
            for (i in 0 until 64) out[i] = 18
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
            out[i] = peak.coerceIn(2, 100).toByte()
        }
        return out
    }
}

/**
 * Pure Kotlin RFC 7845 OGG/Opus muxer matching WhatsApp mobile / nodejs-project/opus.js framing.
 */
private object OggOpusMuxer {
    private val CRC_TABLE: IntArray = IntArray(256) { i ->
        var r = i shl 24
        for (j in 0 until 8) {
            r = if ((r and 0x80000000.toInt()) != 0) (r shl 1) xor 0x04c11db7 else r shl 1
        }
        r
    }

    private fun oggCrc(page: ByteArray): Int {
        var crc = 0
        for (b in page) {
            val idx = ((crc ushr 24) xor (b.toInt() and 0xFF)) and 0xFF
            crc = (crc shl 8) xor CRC_TABLE[idx]
        }
        return crc
    }

    fun writeOggOpus(
        dest: File,
        packets: List<ByteArray>,
        inputSampleRate: Int = 48_000,
        vendor: String = "WhatsAyX",
    ) {
        val serial = ((System.currentTimeMillis() xor System.nanoTime()) and 0xFFFFFFFFL).toInt()
            .let { if (it == 0) 0x41795831 else it }
        var seq = 0
        var granule = 0L

        FileOutputStream(dest).use { out ->
            out.write(oggPage(serial, seq++, 0x02, 0L, opusHead(channels = 1, preSkip = 312, inputRate = inputSampleRate)))
            out.write(oggPage(serial, seq++, 0x00, 0L, opusTags(vendor)))
            for (i in packets.indices) {
                val pkt = packets[i]
                granule += opusPacketSamples48k(pkt)
                val hdrType = if (i == packets.lastIndex) 0x04 else 0x00
                out.write(oggPage(serial, seq++, hdrType, granule, pkt))
            }
        }
    }

    /** Exact 48 kHz sample count decoded from an RFC 6716 Opus packet TOC byte. */
    private fun opusPacketSamples48k(pkt: ByteArray): Long {
        if (pkt.isEmpty()) return 960L
        val toc = pkt[0].toInt() and 0xFF
        val cfg = (toc ushr 3) and 0x1F
        val frameSamples = when {
            cfg >= 16 -> when (cfg and 3) {
                0 -> 120
                1 -> 240
                2 -> 480
                else -> 960
            }
            cfg >= 12 -> if ((cfg and 1) == 0) 480 else 960
            else -> when (cfg and 3) {
                0 -> 480
                1 -> 960
                2 -> 1920
                else -> 2880
            }
        }
        val frameCount = when (toc and 3) {
            0 -> 1
            1, 2 -> 2
            else -> if (pkt.size >= 2) (pkt[1].toInt() and 0x3F).coerceIn(1, 48) else 1
        }
        return (frameCount * frameSamples).toLong()
    }

    private fun opusHead(channels: Int, preSkip: Int, inputRate: Int): ByteArray {
        val b = ByteArray(19)
        "OpusHead".toByteArray(Charsets.US_ASCII).copyInto(b, 0)
        b[8] = 1
        b[9] = channels.toByte()
        putLe16(b, 10, preSkip)
        putLe32(b, 12, inputRate)
        putLe16(b, 16, 0)
        b[18] = 0
        return b
    }

    private fun opusTags(vendor: String): ByteArray {
        val vb = vendor.toByteArray(Charsets.UTF_8)
        val b = ByteArray(8 + 4 + vb.size + 4)
        "OpusTags".toByteArray(Charsets.US_ASCII).copyInto(b, 0)
        putLe32(b, 8, vb.size)
        vb.copyInto(b, 12)
        putLe32(b, 12 + vb.size, 0)
        return b
    }

    private fun oggPage(serial: Int, seq: Int, headerType: Int, granule: Long, packet: ByteArray): ByteArray {
        val laces = ByteArrayOutputStream()
        var rem = packet.size
        while (rem >= 255) {
            laces.write(255)
            rem -= 255
        }
        laces.write(rem)
        val laceArr = laces.toByteArray()
        val hdrLen = 27 + laceArr.size
        val page = ByteArray(hdrLen + packet.size)
        page[0] = 'O'.code.toByte(); page[1] = 'g'.code.toByte(); page[2] = 'g'.code.toByte(); page[3] = 'S'.code.toByte()
        page[4] = 0
        page[5] = headerType.toByte()
        putLe64(page, 6, granule)
        putLe32(page, 14, serial)
        putLe32(page, 18, seq)
        putLe32(page, 22, 0) // CRC placeholder
        page[26] = laceArr.size.toByte()
        laceArr.copyInto(page, 27)
        packet.copyInto(page, hdrLen)
        putLe32(page, 22, oggCrc(page))
        return page
    }
}

private fun putLe16(b: ByteArray, off: Int, v: Int) {
    b[off] = (v and 0xFF).toByte()
    b[off + 1] = ((v ushr 8) and 0xFF).toByte()
}

private fun putLe32(b: ByteArray, off: Int, v: Int) {
    b[off] = (v and 0xFF).toByte()
    b[off + 1] = ((v ushr 8) and 0xFF).toByte()
    b[off + 2] = ((v ushr 16) and 0xFF).toByte()
    b[off + 3] = ((v ushr 24) and 0xFF).toByte()
}

private fun putLe64(b: ByteArray, off: Int, v: Long) {
    putLe32(b, off, (v and 0xFFFFFFFFL).toInt())
    putLe32(b, off + 4, ((v ushr 32) and 0xFFFFFFFFL).toInt())
}
