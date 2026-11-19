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

    private fun startNotifPolling() {
        if (pollingStarted) return
        pollingStarted = true
        scope.launch {
            AccountStore.init(applicationContext)
            val prefs = getSharedPreferences("wagw", Context.MODE_PRIVATE)
            var lastTs = prefs.getLong("notif_ts", System.currentTimeMillis())
            var lastTs2 = prefs.getLong("notif_ts2", System.currentTimeMillis())
            while (isActive) {
                try {
                    // v291: BOTH accounts are live now (account 1 :8765 in
                    // this process, account 2 :8766 in :gateway2) — poll
                    // both, each with its own watermark, so neither
                    // account's messages are ever missed or double-posted.
                    lastTs = pollAccount("1", NodeRuntime.PORT, lastTs, "notif_ts", prefs, skipOpenChat = true)
                    if (AccountStore.accounts().size >= 2) {
                        lastTs2 = pollAccount("2", NodeRuntime.PORT2, lastTs2, "notif_ts2", prefs, skipOpenChat = false)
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
                delay(4000)
            }
        }
    }

    /**
     * One poll pass for one account's gateway: new incoming messages since
     * [lastTs] become one notification per chat. Returns the updated
     * watermark (persisted under [tsKey]). The ACTIVE account's poll skips
     * the currently open chat (the user is looking at it); the OTHER
     * account's poll never skips (its chats are never on screen).
     */
    private suspend fun pollAccount(accountId: String, port: Int, lastTs: Long, tsKey: String, prefs: android.content.SharedPreferences, skipOpenChat: Boolean): Long {
        val msgs = GatewayClient.getMessagesOn(port)
        val maxTs = msgs.maxOfOrNull { it.ts } ?: return lastTs
        if (maxTs <= lastTs) return lastTs
        val openChat = if (skipOpenChat) currentOpenChat else null
        msgs.filter { !it.fromMe && !it.deleted && it.ts > lastTs && it.chat != openChat }
            .groupBy { it.chat }.forEach { (chat, group) ->
                val m = group.maxByOrNull { it.ts }!!
                val dp = try { GatewayClient.dpBytesOn(port, chat)?.let { BitmapFactory.decodeByteArray(it, 0, it.size) } } catch (_: Exception) { null }
                // v306: a stored opaque blob is not a notification body —
                // fall back to the media placeholder (see GatewayClient).
                val body = if (m.text.isNotBlank() && !GatewayClient.isOpaqueBlobText(m.text)) m.text else if (m.mediaType != null) "[" + m.mediaType + "]" else ""
                val name = group.firstOrNull { !it.name.isNullOrBlank() }?.name ?: chat.substringBefore("@")
                // Account 2's label is its saved number (so the user can
                // tell which account a message is for); account 1 keeps
                // the old behaviour (no subtext).
                val label = if (accountId == "2") AccountStore.numberFor("2") ?: "Account 2" else null
                NotificationHelper.notifyMessage(applicationContext, chat, name, body, dp, accountId, label)
            }
        prefs.edit().putLong(tsKey, maxTs).apply()
        return maxTs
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
