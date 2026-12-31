package ayx.whatsapp

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

// v289: Broadcast — foreground service so a broadcast keeps sending after
// Back is pressed or the app is closed. The send loop used to live in the
// Broadcast screen's coroutine scope, so leaving the screen cancelled it.
// Progress is shared through BroadcastState so the Broadcast screen shows
// live counts when it is open, and the queue is persisted so a system kill
// resumes where it stopped (START_STICKY + saved queue).

// One entry per recipient. The typed message (Broadcast screen) overrides
// every entry's message, so the same message goes to all numbers.
data class BroadcastItem(val phone: String, val message: String)

// Live progress, observed by the Broadcast screen. Lives in a
// process-level singleton so it survives the screen being closed.
data class BroadcastProgress(val sending: Boolean, val sent: Int, val failed: Int, val total: Int)

object BroadcastState {
    private val _progress = MutableStateFlow(BroadcastProgress(false, 0, 0, 0))
    val progress: StateFlow<BroadcastProgress> = _progress.asStateFlow()
    fun update(p: BroadcastProgress) { _progress.value = p }
}

// Parse a broadcast JSON array. Accepts full objects {"phone","message"},
// phone-only objects {"phone"}, bare phone-number strings, and — as a
// fallback — a plain comma/newline-separated list of numbers. Entries with
// no message keep an empty message; the caller fills it from the typed
// message field (same message to all) before sending.
fun parseBroadcastJson(json: String): List<BroadcastItem> {
    val result = mutableListOf<BroadcastItem>()
    val trimmed = json.trim()
    if (trimmed.isEmpty()) return result
    try {
        val arr = JSONArray(trimmed)
        for (i in 0 until arr.length()) {
            when (val el = arr.get(i)) {
                is JSONObject -> {
                    val phone = el.optString("phone", "").trim().replace(Regex("[^0-9]"), "")
                    val message = el.optString("message", "").trim()
                    if (phone.length >= 10) result.add(BroadcastItem(phone, message))
                }
                is String -> {
                    val phone = el.trim().replace(Regex("[^0-9]"), "")
                    if (phone.length >= 10) result.add(BroadcastItem(phone, ""))
                }
            }
        }
        if (result.isNotEmpty()) return result
    } catch (e: Exception) { /* not a JSON array — try the plain-number fallback below */ }
    // Plain-number fallback: comma / newline / space separated numbers.
    trimmed.split(Regex("[,\\n\\r ]+")).forEach { raw ->
        val phone = raw.trim().replace(Regex("[^0-9]"), "")
        if (phone.length >= 10) result.add(BroadcastItem(phone, ""))
    }
    return result
}

// Build the final send list: parse the JSON, then — when the user typed a
// message — use that one message for every number (same message to all).
// Entries still without a message are dropped.
fun buildBroadcastItems(jsonInput: String, typedMessage: String): List<BroadcastItem> {
    val msg = typedMessage.trim()
    return parseBroadcastJson(jsonInput)
        .map { if (msg.isNotEmpty()) it.copy(message = msg) else it }
        .filter { it.phone.length >= 10 && it.message.isNotEmpty() }
}

fun broadcastItemsToJson(items: List<BroadcastItem>): String {
    val arr = JSONArray()
    for (it in items) arr.put(JSONObject().put("phone", it.phone).put("message", it.message))
    return arr.toString()
}

private fun notifIcon(c: Context): Int = R.drawable.ic_notification

class BroadcastService : Service() {
    private val errHandler = kotlinx.coroutines.CoroutineExceptionHandler { _, e ->
        Log.e(TAG, "uncaught broadcast coroutine error: ${e.message}", e)
    }
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob() + errHandler)
    override fun onBind(intent: Intent?): IBinder? = null

    // Guard: a second Start tap while a broadcast is running is ignored
    // (the screen disables the button while sending).
    @Volatile private var running = false

    private data class SavedQueue(val itemsJson: String, val delaySecs: Int, val index: Int, val sent: Int, val failed: Int)

    private fun prefs() = getSharedPreferences("broadcast", Context.MODE_PRIVATE)

    private fun saveQueue(itemsJson: String, delaySecs: Int, index: Int, sent: Int, failed: Int) {
        prefs().edit()
            .putString("items", itemsJson)
            .putInt("delay", delaySecs)
            .putInt("index", index)
            .putInt("sent", sent)
            .putInt("failed", failed)
            .apply()
    }

    private fun loadQueue(): SavedQueue? {
        val p = prefs()
        val itemsJson = p.getString("items", null) ?: return null
        return SavedQueue(itemsJson, p.getInt("delay", 30), p.getInt("index", 0), p.getInt("sent", 0), p.getInt("failed", 0))
    }

    private fun clearQueue() { prefs().edit().clear().apply() }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (running) return START_NOT_STICKY
        val itemsJson: String
        val delaySecs: Int
        var startIndex = 0
        var sent = 0
        var failed = 0
        if (intent != null && intent.hasExtra(EXTRA_ITEMS)) {
            itemsJson = intent.getStringExtra(EXTRA_ITEMS) ?: run { stopSelf(); return START_NOT_STICKY }
            delaySecs = intent.getIntExtra(EXTRA_DELAY_SECS, 30).coerceAtLeast(0)
            // Fresh start — persist the queue so a system kill can resume it.
            saveQueue(itemsJson, delaySecs, 0, 0, 0)
        } else {
            // System restart after a kill — resume the saved queue.
            val q = loadQueue() ?: run { stopSelf(); return START_NOT_STICKY }
            itemsJson = q.itemsJson; delaySecs = q.delaySecs; startIndex = q.index; sent = q.sent; failed = q.failed
        }
        val items = parseBroadcastJson(itemsJson)
        if (items.isEmpty() || startIndex >= items.size) { clearQueue(); stopSelf(); return START_NOT_STICKY }
        running = true
        startForeground(NOTIF_ID, buildNotification(sent, items.size, failed))
        BroadcastState.update(BroadcastProgress(true, sent, failed, items.size))
        ChatFlags.ensure(applicationContext)
        scope.launch {
            var s = sent; var f = failed
            var done = false
            try {
                for (index in startIndex until items.size) {
                    if (!isActive) break
                    val item = items[index]
                    try {
                        val jid = if (item.phone.contains("@")) item.phone else "${item.phone}@s.whatsapp.net"
                        val ok = GatewayClient.sendToJid(jid, item.message)
                        if (ok) {
                            s++
                            // Hide from chat list on main thread so Compose snapshot state stays consistent.
                            AyxSync.runOnMain {
                                ChatFlags.hidden[jid] = true
                                ChatFlags.prefs?.edit()?.putStringSet("hidden", ChatFlags.hidden.keys.toSet())?.apply()
                            }
                        } else f++
                    } catch (e: Exception) {
                        Log.w(TAG, "broadcast send failed: ${e.message}")
                        f++
                    }
                    BroadcastState.update(BroadcastProgress(true, s, f, items.size))
                    updateNotification(s, items.size, f)
                    saveQueue(itemsJson, delaySecs, index + 1, s, f)
                    // Delay before next (except after last).
                    if (index < items.size - 1) delay(delaySecs * 1000L)
                }
                done = (s + f) >= items.size
            } catch (e: CancellationException) {
                // Service killed mid-send — the saved queue keeps the position
                // so a restart resumes from the next unsent number.
                Log.i(TAG, "broadcast interrupted at $s/${items.size}; saved queue resumes on restart")
            } finally {
                BroadcastState.update(BroadcastProgress(false, s, f, items.size))
                if (done) {
                    clearQueue()
                    showDoneNotification(s, f, items.size)
                }
                running = false
                stopSelf()
            }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    // v290: the broadcast channel must be IMPORTANCE_HIGH so the progress
    // notice sorts at the top of the shade (same as the main AyX notice).
    // Channel importance is fixed at creation, so an existing LOW channel
    // is deleted and recreated HIGH. The notification stays DISMISSIBLE
    // (no setOngoing — user correction 2026-11-17 00:13 IST); progress
    // re-posts on every send, so a swiped-away notice reappears with the
    // latest "Sent: X / Y" count.
    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val mgr = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val existing = mgr.getNotificationChannel(CHANNEL)
        if (existing == null || existing.importance != NotificationManager.IMPORTANCE_HIGH) {
            if (existing != null) mgr.deleteNotificationChannel(CHANNEL)
            val ch = NotificationChannel(CHANNEL, "Broadcast", NotificationManager.IMPORTANCE_HIGH)
            ch.setShowBadge(false)
            mgr.createNotificationChannel(ch)
        }
    }

    private fun buildNotification(sent: Int, total: Int, failed: Int): Notification {
        ensureChannel()
        val text = if (total > 0) "Sent: $sent / $total" + if (failed > 0) "  •  Failed: $failed" else "" else "Starting broadcast…"
        val b = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) Notification.Builder(this, CHANNEL)
            else @Suppress("DEPRECATION") Notification.Builder(this)
        return b.setContentTitle(Lang.t("Broadcast sending"))
            .setContentText(text)
            .setSmallIcon(notifIcon(this))
            .apply { appIconBitmap(this@BroadcastService)?.let { setLargeIcon(it) } }
            .setOnlyAlertOnce(true)
            .build()
    }

    private fun updateNotification(sent: Int, total: Int, failed: Int) {
        val mgr = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        mgr.notify(NOTIF_ID, buildNotification(sent, total, failed))
    }

    private fun showDoneNotification(sent: Int, failed: Int, total: Int) {
        val mgr = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        ensureChannel()
        val text = "Sent: $sent / $total" + if (failed > 0) "  •  Failed: $failed" else ""
        val b = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) Notification.Builder(this, CHANNEL)
            else @Suppress("DEPRECATION") Notification.Builder(this)
        mgr.notify(DONE_NOTIF_ID, b.setContentTitle(Lang.t("Broadcast complete"))
            .setContentText(text)
            .setSmallIcon(notifIcon(this))
            .apply { appIconBitmap(this@BroadcastService)?.let { setLargeIcon(it) } }
            .setAutoCancel(true)
            .build())
    }

    companion object {
        private const val TAG = "BroadcastService"
        private const val CHANNEL = "wagw_broadcast"
        // NodeService uses 1 — keep broadcast IDs distinct.
        private const val NOTIF_ID = 2
        private const val DONE_NOTIF_ID = 3
        const val EXTRA_ITEMS = "items_json"
        const val EXTRA_DELAY_SECS = "delay_secs"

        fun start(ctx: Context, items: List<BroadcastItem>, delaySecs: Int) {
            // v291: make sure the ACTIVE account's gateway is up before
            // sending — account 2 lives in the :gateway2 process.
            if (AccountStore.activeId() == "2") Gateway2Service.start(ctx.applicationContext) else NodeRuntime.ensureStarted(ctx.applicationContext)
            val i = Intent(ctx, BroadcastService::class.java)
                .putExtra(EXTRA_ITEMS, broadcastItemsToJson(items))
                .putExtra(EXTRA_DELAY_SECS, delaySecs)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) ctx.startForegroundService(i)
            else ctx.startService(i)
        }
    }
}
