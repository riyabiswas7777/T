package ayx.whatsapp

import android.app.Service
import android.content.Context
import android.content.Intent
import android.net.wifi.WifiManager
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel

/**
 * v291: the SECOND WhatsApp account's gateway, in its own Android process
 * (android:process=":gateway2", see the manifest).
 *
 * v292: the foreground notice is gone (user order) — this is a plain
 * background service now, like NodeService; account 2's gateway lives
 * only while the app process lives.
 *
 * v306: FOREGROUND service again, like NodeService (user report
 * 2026-11-19: notifications only arrived after opening the app — a
 * plain background service is killed with its process and cannot
 * restart itself on Android 12+). Quiet IMPORTANCE_LOW notice, see
 * NotificationHelper.gatewayNotification.
 *
 * v307: plain background service AGAIN — the user opened the shade, saw
 * TWO persistent notices (NodeService's + this one's "Account 2
 * connected") and ordered BOTH removed (2026-11-19, "Dono hata de"),
 * accepting the v292 trade-off after it was explained. So NEITHER
 * gateway service is a foreground service anymore and there is no
 * persistent notification anywhere for the gateways. This service stays
 * alive via its allowed start contexts and NodeService's watchdog,
 * which tries to restart it if :8766 stays unreachable >45s.
 *
 * WHY A SECOND PROCESS: embedded node::Start asserts (SIGABRT, whole app
 * dies) if called twice in one OS process (v195). The second gateway
 * therefore CANNOT live in the main process — it runs here, with account
 * 2's auth/data/media dirs and its own port (8766). Both gateways run
 * SIMULTANEOUSLY, so BOTH accounts get live messages/notifications.
 *
 * FIXED MAPPING (Design A): account 1 = main process :8765, account 2 =
 * this process :8766. Neither process ever changes role, so there is no
 * switch race and no shared-dir corruption. Switching the ACTIVE account
 * is a UI concern only (GatewayClient re-points at the other, already
 * live, gateway) — it NEVER restarts or kills any process. The user
 * explicitly never ordered the app to stop (2026-11-17 00:54 IST):
 * adding/switching accounts must never close the app.
 *
 * This service owns NO polling/notification loop — the main process's
 * NodeService polls BOTH gateways (8765 + 8766) and posts notifications
 * for both accounts. This service only keeps account 2's node alive.
 *
 * LIFECYCLE: started by MainActivity at startup and by
 * NodeRestartReceiver after reboot/swipe, whenever account 2 exists.
 * Stopping it ("Run in background" OFF) kills THIS process only — the
 * main app process is never touched.
 */
class Gateway2Service : Service() {
    private val errHandler = kotlinx.coroutines.CoroutineExceptionHandler { _, e ->
        Log.e(TAG, "uncaught gateway2 coroutine error: ${e.message}", e)
    }
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob() + errHandler)
    override fun onBind(intent: Intent?): IBinder? = null

    // Keep CPU + WiFi alive while the Node socket runs (same as NodeService:
    // without these, Doze/screen-off can pause Node's keepalive timers).
    private var wakeLock: PowerManager.WakeLock? = null
    private var wifiLock: WifiManager.WifiLock? = null

    override fun onCreate() {
        super.onCreate()
        NodeBridge.nativeInit(applicationContext)
        AyxHere.init(applicationContext)
        CrashReporter.install(applicationContext)
        acquireLocks()
    }

    private fun acquireLocks() {
        try {
            if (wakeLock == null) {
                val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
                wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "AyXWhatsapp:Node2WakeLock")
                    .apply { setReferenceCounted(false) }
            }
            if (wakeLock?.isHeld == false) wakeLock?.acquire()
        } catch (e: Exception) {
            Log.w(TAG, "wakeLock acquire failed: ${e.message}")
        }
        try {
            if (wifiLock == null) {
                val wm = applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
                wifiLock = wm.createWifiLock(WifiManager.WIFI_MODE_FULL_HIGH_PERF, "AyXWhatsapp:Node2WifiLock")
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
        // v307: NO startForeground here — the user saw TWO persistent
        // notices (one per gateway service) and ordered BOTH removed.
        // Neither gateway service is a foreground service anymore; this
        // is a plain background service again, kept alive by its allowed
        // start contexts (MainActivity, the restart receiver,
        // NodeService's watchdog) and START_STICKY.
        // Integrity gate: on a failed verdict the gateway stays dead —
        // stop immediately without starting Node.
        if (!AyxIntegrity.ok(this)) {
            stopSelf()
            return START_NOT_STICKY
        }
        // v195 gate, per-process: if node already ran and exited in THIS
        // process, a second nativeStart would SIGABRT. Kill THIS process
        // (:gateway2 only — never the main app) so the system restarts the
        // service fresh (START_STICKY) and the gateway starts cleanly.
        if (NodeRuntime.startWasAttempted() && !NodeRuntime.isStarted()) {
            Log.w(TAG, "node already ran and died in this process — killing :gateway2 so it restarts fresh")
            android.os.Process.killProcess(android.os.Process.myPid())
            return START_STICKY
        }
        NodeRuntime.ensureStarted(applicationContext, "2")
        return START_STICKY
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        super.onTaskRemoved(rootIntent)
        if (allowRestart && runBackgroundOn()) NodeRestartReceiver.scheduleRestart(applicationContext)
    }

    override fun onDestroy() {
        scope.cancel()
        releaseLocks()
        if (allowRestart && runBackgroundOn()) NodeRestartReceiver.scheduleRestart(applicationContext)
        // The user turned background OFF: the only way to stop embedded
        // node is to kill this process. This is the :gateway2 process
        // ONLY — the main app process is never touched.
        if (!allowRestart) android.os.Process.killProcess(android.os.Process.myPid())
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

    companion object {
        private const val TAG = "Gateway2Service"

        /**
         * False only when the user explicitly turned "Run in background"
         * OFF (stop()). Guards restarts so the OFF toggle is respected.
         */
        @Volatile
        private var allowRestart = true

        /** Start account 2's gateway. No-op when no second account exists. */
        fun start(ctx: Context) {
            // Integrity gate: never start the gateway on a failed verdict.
            if (!AyxIntegrity.ok(ctx)) return
            try {
                AccountStore.init(ctx)
                if (AccountStore.accounts().size < 2) return
            } catch (_: Exception) { return }
            allowRestart = true
            val i = Intent(ctx, Gateway2Service::class.java)
            // v307: PLAIN service start (no longer a foreground service —
            // see onStartCommand). Callers are allowed contexts:
            // MainActivity (app in foreground), NodeRestartReceiver
            // (alarm/boot allowlist window) and NodeService (best-effort
            // watchdog retries while the main process lives).
            // runCatching keeps any other caller safe.
            runCatching { ctx.startService(i) }
        }

        fun stop(ctx: Context) {
            allowRestart = false
            runCatching { ctx.stopService(Intent(ctx, Gateway2Service::class.java)) }
        }
    }
}
