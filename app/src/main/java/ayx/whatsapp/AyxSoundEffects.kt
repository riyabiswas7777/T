package ayx.whatsapp

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.SoundPool
import java.util.concurrent.atomic.AtomicLong

/**
 * Low-latency in-app chat sound effects loaded from res/raw:
 *  - ayx_msg_send.wav on outgoing chat message/reply/voice/sticker send
 *  - ayx_msg_received.wav on incoming message while chat is open & active
 */
object AyxSoundEffects {
    @Volatile private var pool: SoundPool? = null
    @Volatile private var sendSoundId: Int = 0
    @Volatile private var recvSoundId: Int = 0
    @Volatile private var sendReady: Boolean = false
    @Volatile private var recvReady: Boolean = false
    @Volatile private var pendingSend: Boolean = false
    @Volatile private var pendingRecv: Boolean = false
    private val lastRecvPlayAt = AtomicLong(0L)

    @Synchronized
    fun preload(ctx: Context) {
        if (pool != null) return
        val appCtx = ctx.applicationContext
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        val sp = SoundPool.Builder()
            .setMaxStreams(3)
            .setAudioAttributes(attrs)
            .build()
        sp.setOnLoadCompleteListener { loadedPool, sampleId, status ->
            if (status != 0) return@setOnLoadCompleteListener
            if (sampleId == sendSoundId) {
                sendReady = true
                if (pendingSend) {
                    pendingSend = false
                    runCatching { loadedPool.play(sampleId, 0.9f, 0.9f, 1, 0, 1f) }
                }
            } else if (sampleId == recvSoundId) {
                recvReady = true
                if (pendingRecv) {
                    pendingRecv = false
                    runCatching { loadedPool.play(sampleId, 0.85f, 0.85f, 1, 0, 1f) }
                }
            }
        }
        sendSoundId = runCatching { sp.load(appCtx, R.raw.ayx_msg_send, 1) }.getOrDefault(0)
        recvSoundId = runCatching { sp.load(appCtx, R.raw.ayx_msg_received, 1) }.getOrDefault(0)
        pool = sp
    }

    private fun isRingerNormal(ctx: Context): Boolean = runCatching {
        val am = ctx.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        am == null || am.ringerMode == AudioManager.RINGER_MODE_NORMAL
    }.getOrDefault(true)

    fun playSend(ctx: Context) {
        if (!isRingerNormal(ctx)) return
        preload(ctx)
        val sp = pool ?: return
        val sid = sendSoundId
        if (sid != 0 && sendReady) {
            runCatching { sp.play(sid, 0.9f, 0.9f, 1, 0, 1f) }
        } else if (sid != 0) {
            pendingSend = true
        }
    }

    fun playReceived(ctx: Context) {
        if (!isRingerNormal(ctx)) return
        val now = System.currentTimeMillis()
        val prev = lastRecvPlayAt.get()
        if (now - prev < 220L) return
        if (!lastRecvPlayAt.compareAndSet(prev, now)) return
        preload(ctx)
        val sp = pool ?: return
        val rid = recvSoundId
        if (rid != 0 && recvReady) {
            runCatching { sp.play(rid, 0.85f, 0.85f, 1, 0, 1f) }
        } else if (rid != 0) {
            pendingRecv = true
        }
    }
}
