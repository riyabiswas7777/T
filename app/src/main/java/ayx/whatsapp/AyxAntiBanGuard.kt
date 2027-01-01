package ayx.whatsapp

import kotlinx.coroutines.delay
import java.util.ArrayDeque
import java.util.Random
import kotlin.math.abs

/**
 * Lightweight client-side outbound pacing & safety guard inspired by open-source
 * Baileys anti-ban best practices (token-bucket per-chat + global rate limits,
 * Gaussian jitter on rapid bursts only, duplicate-spam cooldown, and 403/463
 * circuit-breaker awareness).
 *
 * Normal human chatting (<= 4 msgs / 10s per chat) incurs ZERO delay (0 ms).
 * Pacing activates only on rapid burst sends to avoid automated-spam heuristics.
 * Does not modify nodejs-project/ or bypass any platform restriction.
 */
object AyxAntiBanGuard {
    private const val PER_CHAT_WINDOW_MS = 10_000L
    private const val PER_CHAT_BURST_FREE = 4
    private const val GLOBAL_WINDOW_MS = 30_000L
    private const val GLOBAL_BURST_FREE = 14
    private const val DUPLICATE_COOLDOWN_MS = 2_500L
    private const val MAX_WAIT_MS = 6_000L

    private val lock = Any()
    private val rng = Random()
    private val globalSends = ArrayDeque<Long>()
    private val chatSends = HashMap<String, ArrayDeque<Long>>()
    private val lastChatText = HashMap<String, Pair<String, Long>>()

    @Volatile
    private var pausedUntilMs: Long = 0L

    /** Call when the gateway reports HTTP 403 / restriction friction to pause rapid bursts briefly. */
    fun tripCircuitBreaker(cooldownMs: Long = 20_000L) {
        val target = System.currentTimeMillis() + cooldownMs.coerceIn(5_000L, 120_000L)
        if (target > pausedUntilMs) pausedUntilMs = target
    }

    /** Reset circuit breaker after a confirmed healthy open session. */
    fun markHealthy() {
        pausedUntilMs = 0L
    }

    /**
     * Computes a natural Gaussian-jittered delay (0 ms for normal chatting) and waits
     * safely off the main thread before sending.
     */
    suspend fun paceBeforeSend(jid: String, text: String) {
        val delayMs = synchronized(lock) {
            val now = System.currentTimeMillis()

            // Prune global window
            while (globalSends.isNotEmpty() && now - globalSends.first() > GLOBAL_WINDOW_MS) {
                globalSends.removeFirst()
            }
            // Prune per-chat window
            val perChat = chatSends.getOrPut(jid) { ArrayDeque() }
            while (perChat.isNotEmpty() && now - perChat.first() > PER_CHAT_WINDOW_MS) {
                perChat.removeFirst()
            }

            var wait = 0L

            // Gentle backoff if gateway recently signaled 403 friction
            if (pausedUntilMs > now) {
                wait = maxOf(wait, (pausedUntilMs - now).coerceAtMost(MAX_WAIT_MS))
            }

            // Rapid duplicate text guard (exact same non-blank text to same chat within 2.5s)
            val normText = text.trim()
            if (normText.isNotEmpty()) {
                val prev = lastChatText[jid]
                if (prev != null && prev.first == normText && now - prev.second < DUPLICATE_COOLDOWN_MS) {
                    wait = maxOf(wait, DUPLICATE_COOLDOWN_MS - (now - prev.second))
                }
                lastChatText[jid] = normText to now
            }

            // Token-bucket burst pacing with Gaussian jitter (zero delay during normal chat)
            val overChat = (perChat.size - PER_CHAT_BURST_FREE + 1).coerceAtLeast(0)
            val overGlobal = (globalSends.size - GLOBAL_BURST_FREE + 1).coerceAtLeast(0)
            if (overChat > 0 || overGlobal > 0) {
                val baseMs = (overChat * 650L + overGlobal * 450L).coerceIn(450L, MAX_WAIT_MS)
                val jitter = (abs(rng.nextGaussian()) * 320.0).toLong().coerceAtMost(1_200L)
                wait = maxOf(wait, (baseMs + jitter).coerceAtMost(MAX_WAIT_MS))
            }

            val scheduledAt = now + wait
            perChat.addLast(scheduledAt)
            globalSends.addLast(scheduledAt)
            wait
        }
        if (delayMs > 0L) delay(delayMs)
    }
}
