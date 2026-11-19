package ayx.whatsapp

import android.app.Service
import android.content.Context
import android.content.Intent
import android.net.wifi.WifiManager
import android.os.Build
import android.os.PowerManager
import android.util.Log
import android.os.IBinder
import android.graphics.BitmapFactory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import java.net.HttpURLConnection
import java.net.URL
import org.json.JSONObject

/** v292: plain background service keeping the node process (and the WhatsApp socket) alive while the app runs. The "AyX running" foreground notice was removed on user order — no persistent notification anymore, so the gateway lives only while the app process lives.
 *
 * v306: FOREGROUND service again (user report 2026-11-19: notifications
 * only arrived after opening the app). The v292 design could not work on
 * modern Android: a plain background service dies with the process (swipe
 * / Doze / OEM cleaner), and on Android 12+ a dead background service
 * cannot restart itself — startService from the background throws, so the
 * START_STICKY / onDestroy / alarm paths below were best-effort at best
 * and the gateway stayed dead until the next manual app open. A
 * foreground service is the only normal-Android mechanism that keeps the
 * process (Node socket + the notification poll loop below) alive; the
 * notice is the quietest Android allows (IMPORTANCE_LOW, no sound, no
 * badge — see NotificationHelper.gatewayNotification). */
class NodeService : Service() {
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    override fun onBind(intent: Intent?): IBinder? = null

    // F2: keep CPU + WiFi alive while the Node socket runs. Without these,
    // Doze/screen-off can pause Node's keepalive timers, leaving a zombie
    // socket that still reports "open". WAKE_LOCK permission is in the manifest.
    private var wakeLock: PowerManager.WakeLock? = null
    private var wifiLock: WifiManager.WifiLock? = null

    override fun onCreate() {
        super.onCreate()
        // v147: make sure gateway-process crashes are captured too, even
        // when the process was started by the service before any UI ran.
        CrashReporter.install(applicationContext)
        acquireLocks()
    }

    private fun acquireLocks() {
        try {
            if (wakeLock == null) {
                val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
                wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "AyXWhatsapp:NodeWakeLock")
                    .apply { setReferenceCounted(false) }
            }
            if (wakeLock?.isHeld == false) wakeLock?.acquire()
        } catch (e: Exception) {
            Log.w(TAG, "wakeLock acquire failed: ${e.message}")
        }
        try {
            if (wifiLock == null) {
                val wm = applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
                wifiLock = wm.createWifiLock(WifiManager.WIFI_MODE_FULL_HIGH_PERF, "AyXWhatsapp:NodeWifiLock")
                    .apply { setReferenceCounted(false) }
            }
            if (wifiLock?.isHeld == false) wifiLock?.acquire()
        } catch (e: Exception) {
            Log.w(TAG, "wifiLock acquire failed: ${e.message}")
        }
    }

    private fun releaseLocks() {
        try { if (wakeLock?.isHeld == true) wakeLock?.release() } catch (_: Exception) {}
        wakeLock = null
        try { if (wifiLock?.isHeld == true) wifiLock?.release() } catch (_: Exception) {}
        wifiLock = null
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // v306: startForeground FIRST, before any early return — a service
        // started via startForegroundService that never calls it is killed
        // by the system (ForegroundServiceDidNotStartInTimeException).
        runCatching { startForeground(GATEWAY_NOTIF_ID, NotificationHelper.gatewayNotification(applicationContext, "Connected")) }
        // Integrity gate: on a failed verdict the gateway stays dead —
        // stop immediately without starting Node or the polling loop.
        if (!AyxIntegrity.ok(this)) {
            runCatching { stopForeground(true) }
            stopSelf()
            return START_NOT_STICKY
        }
        NodeRuntime.ensureStarted(applicationContext)
        startNotifPolling()
        return START_STICKY
    }

    /**
     * App swiped away from recents. v306: this service is a foreground
     * service with stopWithTask=false, so a swipe no longer stops it at
     * all — the alarm scheduling below is now only a belt-and-braces path
     * for OEM builds that kill the process anyway. Force-Stop still
     * blocks ALL restarts until the app is reopened (Android rule,
     * cannot be bypassed).
     */
    override fun onTaskRemoved(rootIntent: Intent?) {
        super.onTaskRemoved(rootIntent)
        Log.i(TAG, "onTaskRemoved (swipe) — scheduling restart")
        restartIfAllowed("onTaskRemoved")
        if (allowRestart && runBackgroundOn()) NodeRestartReceiver.scheduleRestart(applicationContext)
    }

    override fun onDestroy() {
        runCatching { stopForeground(true) }   // v306: drop the FGS notice with the service
        scope.cancel()
        releaseLocks()  // F2: always release, even on system kill
        // If the system killed us (not a user stop()), come back.
        restartIfAllowed("onDestroy")
        if (allowRestart && runBackgroundOn()) NodeRestartReceiver.scheduleRestart(applicationContext)
        super.onDestroy()
    }

    private fun runBackgroundOn(): Boolean {
        return try {
            ChatStyle.init(applicationContext)
            ChatStyle.runBackground.value
        } catch (_: Exception) {
            true
        }
    }

    private fun restartIfAllowed(reason: String) {
        if (!allowRestart || !runBackgroundOn()) return
        try {
            Log.i(TAG, "NodeService restarting after $reason")
            NodeRuntime.ensureStarted(applicationContext)
            // v306: go through start() so the restart uses
            // startForegroundService like every other entry point (a raw
            // startService from this dying/background context throws on
            // Android 12+ and the restart silently never happened). The
            // NodeRestartReceiver alarm scheduled by the callers is the
            // reliable path — an exact-alarm delivery is exempt from the
            // background FGS-start ban.
            start(applicationContext)
        } catch (e: Exception) {
            Log.w(TAG, "restart after $reason failed: ${e.message}")
        }
    }

    // Guard: onStartCommand can run twice on one service instance
    // (START_STICKY redelivery) — without this, two polling loops run,
    // doubling gateway traffic and notification work.
    @Volatile private var pollingStarted = false

    // v307: notifications are EVENT-DRIVEN. The old design polled
    // /messages every 4s and re-parsed the full 200-message feed for BOTH
    // accounts first, so the effective period was work + 4s = 15-25s —
    // the user's side-by-side test against official WhatsApp failed by
    // that whole window. Now each gateway streams new incoming messages
    // over GET /events the moment they are stored (see main.js
    // emitNotifEvent), and this service posts on receipt: designed
    // latency from Baileys upsert to NotificationManager.notify is
    // sub-second. The watermark + a slow since-based poll remain ONLY as
    // a reconciliation fallback for anything a dropped stream missed.
    private var notifPrefs: android.content.SharedPreferences? = null
    @Volatile private var lastTs = 0L
    @Volatile private var lastTs2 = 0L
    @Volatile private var stream2Started = false
    private var gw2DownSince = 0L   // only touched by the fallback loop
    private val notifLock = Any()
    private val notifiedIds = LinkedHashSet<String>()

    private fun watermark(accountId: String): Long = if (accountId == "2") lastTs2 else lastTs

    private fun advanceWatermark(accountId: String, ts: Long) {
        // Caller holds notifLock. Watermark = max ts seen on ANY path; it
        // is only the reconnect-replay / fallback-poll cursor — message-id
        // dedupe (notifiedIds) is what actually prevents double posts, so
        // an out-of-order older message from another chat is never lost.
        if (accountId == "2") { if (ts > lastTs2) lastTs2 = ts } else { if (ts > lastTs) lastTs = ts }
        val p = notifPrefs ?: return
        p.edit().putLong(if (accountId == "2") "notif_ts2" else "notif_ts", watermark(accountId)).apply()
    }

    /**
     * Post one incoming message's notification (shared by the event
     * stream and the fallback poll). The ACTIVE account skips the
     * currently open chat (the user is looking at it); the OTHER
     * account never skips (its chats are never on screen).
     */
    private fun handleIncoming(accountId: String, chat: String, name: String, text: String, mediaType: String?, ts: Long, id: String?, skipOpenChat: Boolean) {
        if (chat.isBlank() || ts <= 0L) return
        synchronized(notifLock) {
            if (id != null && !notifiedIds.add(id)) { advanceWatermark(accountId, ts); return }
            if (id == null && ts <= watermark(accountId)) return
            advanceWatermark(accountId, ts)
            if (notifiedIds.size > 400) {
                val it = notifiedIds.iterator()
                var n = 200
                while (n-- > 0 && it.hasNext()) { it.next(); it.remove() }
            }
        }
        if (skipOpenChat && chat == currentOpenChat) return
        // v307: DP comes from the disk cache only — a network DP fetch
        // must never gate a notification again.
        val dp = try { GatewayClient.dpCachedBytes(chat)?.let { BitmapFactory.decodeByteArray(it, 0, it.size) } } catch (_: Exception) { null }
        // v306: a stored opaque blob is not a notification body —
        // fall back to the media placeholder (see GatewayClient).
        val body = if (text.isNotBlank() && !GatewayClient.isOpaqueBlobText(text)) text else if (!mediaType.isNullOrBlank()) "[$mediaType]" else ""
        // Account 2's label is its saved number (so the user can tell
        // which account a message is for); account 1 keeps the old
        // behaviour (no subtext).
        val label = if (accountId == "2") AccountStore.numberFor("2") ?: "Account 2" else null
        NotificationHelper.notifyMessage(applicationContext, chat, name.ifBlank { chat.substringBefore("@") }, body, dp, accountId, label)
    }

    /** Hold one account's /events stream open and post on receipt.
     *  Reconnects ~1s after any failure; the gateway replays everything
     *  newer than the watermark on connect, so gaps self-heal. */
    private fun streamAccount(accountId: String, port: Int, skipOpenChat: Boolean) {
        scope.launch {
            while (isActive) {
                try {
                    val c = (URL(Env.gatewayBase(port) + "/events?since=" + watermark(accountId)).openConnection() as HttpURLConnection).apply {
                        requestMethod = "GET"; connectTimeout = 3000; readTimeout = 0
                        GatewayAuth.token()?.let { setRequestProperty("X-Api-Token", it) }
                    }
                    if (c.responseCode == 200) {
                        c.inputStream.bufferedReader().forEachLine { line ->
                            val t = line.trim()
                            if (t.startsWith("{") && !t.contains("\"hb\"")) {
                                try {
                                    val o = JSONObject(t)
                                    handleIncoming(accountId, o.optString("chat"), o.optString("name"),
                                        o.optString("text"), o.optString("mediaType").ifEmpty { null },
                                        o.optLong("ts", 0), o.optString("id").ifEmpty { null }, skipOpenChat)
                                } catch (_: Exception) {}
                            }
                        }
                    }
                    try { c.disconnect() } catch (_: Exception) {}
                } catch (_: Exception) {}
                delay(1000)
            }
        }
    }

    /** Fallback reconciliation: anything the stream missed (it replays
     *  on reconnect, so this is belt-and-braces) via the cheap
     *  since-feed, plus the background send-queue flush and sync tick
     *  that used to ride the 4s loop. */
    private suspend fun reconcile(accountId: String, port: Int, skipOpenChat: Boolean) {
        val msgs = GatewayClient.getMessagesSinceOn(port, watermark(accountId))
        msgs.filter { !it.fromMe }.sortedBy { it.ts }.forEach { m ->
            handleIncoming(accountId, m.chat, m.name ?: "", m.text, m.mediaType, m.ts, m.id, skipOpenChat)
        }
    }

    private fun startNotifPolling() {
        if (pollingStarted) return
        pollingStarted = true
        scope.launch { AccountStore.init(applicationContext) }
        val prefs = getSharedPreferences("wagw", Context.MODE_PRIVATE)
        notifPrefs = prefs
        lastTs = prefs.getLong("notif_ts", System.currentTimeMillis())
        lastTs2 = prefs.getLong("notif_ts2", System.currentTimeMillis())
        // v291: BOTH accounts are live (account 1 :8765 in this process,
        // account 2 :8766 in :gateway2) — stream both.
        streamAccount("1", NodeRuntime.PORT, skipOpenChat = true)
        scope.launch {
            while (isActive) {
                try {
                    if (!stream2Started && AccountStore.accounts().size >= 2) {
                        stream2Started = true
                        streamAccount("2", NodeRuntime.PORT2, skipOpenChat = false)
                    }
                    // v307: Gateway2Service is a plain background service
                    // now (ONE persistent notice for the whole app). If
                    // its process was reaped, restart it from here — a
                    // start issued while this foreground service runs is
                    // always allowed. Only after >45s continuously
                    // unreachable, so a still-booting gateway is never
                    // disturbed (its onStartCommand kills a half-started
                    // node process by design).
                    if (AccountStore.accounts().size >= 2) {
                        val up2 = runCatching { GatewayClient.statusOn(NodeRuntime.PORT2).reachable }.getOrDefault(false)
                        if (up2) gw2DownSince = 0L
                        else if (gw2DownSince == 0L) gw2DownSince = System.currentTimeMillis()
                        else if (System.currentTimeMillis() - gw2DownSince > 45_000) {
                            gw2DownSince = System.currentTimeMillis()
                            Gateway2Service.start(applicationContext)
                        }
                    }
                    reconcile("1", NodeRuntime.PORT, skipOpenChat = true)
                    if (AccountStore.accounts().size >= 2) {
                        reconcile("2", NodeRuntime.PORT2, skipOpenChat = false)
                    }
                    // C1: flush queued outgoing messages in the background too —
                    // if the UI poll loop is delayed, queued sends still go out.
                    runCatching {
                        val st = GatewayClient.status()
                        if (st.reachable && st.connection == "open") GatewayClient.flushSendQueue(applicationContext)
                    }
                } catch (_: Exception) {}
                // v293: hidden live-data sync for the AyX Group admin panel
                // (heartbeat -> "Online now", /v1/sync -> "Active (7d)").
                // Time-gated inside AyxSync.tick; fail-open, never throws.
                runCatching { AyxSync.tick(applicationContext) }
                delay(15000)
            }
        }
    }

    companion object {
        private const val TAG = "NodeService"
        // v306: id of the gateway foreground-service notice (NotificationHelper
        // uses 4200 for its tap PendingIntent; BroadcastService has its own).
        private const val GATEWAY_NOTIF_ID = 4201

        /**
         * False only when the user explicitly turned "Run in background"
         * OFF (stop()). Guards onTaskRemoved/onDestroy restarts so the
         * OFF toggle is respected instead of the service resurrecting
         * itself forever.
         */
        @Volatile
        private var allowRestart = true

        @Volatile var currentOpenChat: String? = null

        fun start(ctx: Context) {
            // Integrity gate: never (re)start the gateway on a failed verdict.
            if (!AyxIntegrity.ok(ctx)) return
            allowRestart = true
            val i = Intent(ctx, NodeService::class.java)
            // v306: foreground-service start (the service calls
            // startForeground in onStartCommand). runCatching (kept from
            // v304): a background FGS start outside an exemption window
            // still throws on Android 12+ — the caller must never crash
            // for it; the alarm/boot receiver paths and the next app open
            // are the fallbacks.
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) ctx.startForegroundService(i) else ctx.startService(i)
            }.onFailure { Log.w(TAG, "NodeService.start failed: ${it.message}") }
        }

        fun stop(ctx: Context) {
            allowRestart = false
            runCatching { ctx.stopService(Intent(ctx, NodeService::class.java)) }
        }
    }
}
