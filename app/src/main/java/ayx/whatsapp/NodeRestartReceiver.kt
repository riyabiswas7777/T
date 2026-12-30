package ayx.whatsapp

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Restarts the Node gateway after the app is swiped away from recents,
 * after a reboot, after an app update, or on the 30-minute keep-online watchdog.
 *
 * HONEST LIMITS: Force-Stop blocks ALL restarts until the app is reopened
 * (Android OS rule). Battery -> Unrestricted lets the 30-minute watchdog and
 * foreground service keep WhatsAyX connected reliably 24/7.
 */
class NodeRestartReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent?) {
        val appCtx = ctx.applicationContext
        try {
            if (intent?.action == Intent.ACTION_MY_PACKAGE_REPLACED) {
                AppIconManager.setIcon(appCtx, AppIconManager.getCurrentIcon(appCtx).id)
            }
            if (!AyxIntegrity.ok(appCtx)) {
                Log.i(TAG, "restart skipped: integrity verdict failed")
                return
            }
            ChatStyle.init(appCtx)
            AyxUpdatesWorker.enqueue(appCtx)
            if (!ChatStyle.runBackground.value) {
                Log.i(TAG, "restart skipped: Run in background OFF")
                return
            }
            // Keep the 30-minute auto-online watchdog permanently armed.
            scheduleKeepOnline(appCtx)
            Log.i(TAG, "keepalive triggered by ${intent?.action}")
            NodeService.start(appCtx)
            Gateway2Service.start(appCtx)

            // If this is the 30-minute watchdog tick, verify the socket is actually open;
            // if reachable but offline, trigger reconnect; if Node died in-process, schedule a fresh restart.
            if (intent?.action == ACTION_KEEP_ONLINE) {
                val pending = goAsync()
                scope.launch {
                    try {
                        withTimeoutOrNull(4_500L) {
                            val st = runCatching { GatewayClient.statusOn(NodeRuntime.PORT) }.getOrNull()
                            when {
                                st?.reachable == true && st.connection != "open" -> {
                                    Log.i(TAG, "30m watchdog: gateway offline (${st.connection}), reconnecting")
                                    runCatching { GatewayClient.reconnect() }
                                }
                                st?.reachable != true && NodeRuntime.startWasAttempted() && !NodeRuntime.isStarted() -> {
                                    Log.i(TAG, "30m watchdog: node dead in-process, scheduling restart")
                                    scheduleRestart(appCtx)
                                }
                                else -> Unit
                            }
                        }
                    } finally {
                        pending.finish()
                    }
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "restart failed: ${e.message}")
        }
    }

    companion object {
        const val TAG = "NodeRestart"
        const val ACTION_RESTART = "ayx.whatsapp.ACTION_RESTART_NODE"
        const val ACTION_KEEP_ONLINE = "ayx.whatsapp.ACTION_KEEP_ONLINE_30M"
        private const val KEEP_ONLINE_INTERVAL_MS = 30L * 60L * 1000L
        private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())

        /** AlarmManager restart: exact 5s + inexact 30s backup. */
        fun scheduleRestart(ctx: Context) {
            try {
                val appCtx = ctx.applicationContext
                val am = appCtx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
                val intent = Intent(appCtx, NodeRestartReceiver::class.java).setAction(ACTION_RESTART)
                val flags = PendingIntent.FLAG_UPDATE_CURRENT or
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_IMMUTABLE else 0
                val pi = PendingIntent.getBroadcast(appCtx, 1001, intent, flags)
                val triggerAt = System.currentTimeMillis() + 5_000
                try {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        if (am.canScheduleExactAlarms()) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
                        else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
                    } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                        am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
                    } else {
                        am.setExact(AlarmManager.RTC_WAKEUP, triggerAt, pi)
                    }
                } catch (_: Exception) {
                    am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
                }
                val pi2 = PendingIntent.getBroadcast(appCtx, 1002, intent, flags)
                try {
                    am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, System.currentTimeMillis() + 30_000, pi2)
                } catch (_: Exception) { }
                scheduleKeepOnline(appCtx)
                Log.i(TAG, "restart alarms scheduled (5s + 30s + 30m watchdog)")
            } catch (e: Exception) {
                Log.w(TAG, "scheduleRestart failed: ${e.message}")
            }
        }

        /** Recurring 30-minute auto-online watchdog (even across Doze idle). */
        fun scheduleKeepOnline(ctx: Context) {
            try {
                val appCtx = ctx.applicationContext
                if (!AyxIntegrity.ok(appCtx)) return
                val am = appCtx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
                val intent = Intent(appCtx, NodeRestartReceiver::class.java).setAction(ACTION_KEEP_ONLINE)
                val flags = PendingIntent.FLAG_UPDATE_CURRENT or
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_IMMUTABLE else 0
                val pi = PendingIntent.getBroadcast(appCtx, 1003, intent, flags)
                val triggerAt = System.currentTimeMillis() + KEEP_ONLINE_INTERVAL_MS
                try {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        if (am.canScheduleExactAlarms()) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
                        else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
                    } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                        am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
                    } else {
                        am.setExact(AlarmManager.RTC_WAKEUP, triggerAt, pi)
                    }
                } catch (_: Exception) {
                    am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
                }
            } catch (e: Exception) {
                Log.w(TAG, "scheduleKeepOnline failed: ${e.message}")
            }
        }
    }
}
