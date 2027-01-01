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
 *
 * Node dead recovery: embedded node ek process me sirf ek baar start
 * hota hai (v195 gate) — node mar jaye to isi process me gateway kabhi
 * wapas nahi aata, sirf NodeService.start() bulana bekaar tha. Ab
 * receiver same process me node dead (ya token mismatch 401) mile to
 * relaunch alarm schedule karke process fresh karta hai; alarm fresh
 * process me receiver ko jagata hai aur gateway saaf start hota hai.
 * LEKIN login/claim poll chalte time app restart BILKUL nahi
 * (WebLoginGuard) — restart one-time claim kho deta tha.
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
            GatewayAuth.init(appCtx)
            AyxUpdatesWorker.enqueue(appCtx)
            if (!ChatStyle.runBackground.value) {
                Log.i(TAG, "restart skipped: Run in background OFF")
                return
            }
            // Keep the 30-minute auto-online watchdog permanently armed.
            // Dedupe andar hai: baar-baar schedule karne par alarm
            // replace hoke aage khisakta nahi rehta.
            scheduleKeepOnline(appCtx)
            val action = intent?.action
            if (action == ACTION_RESTART) clearRestartMark(appCtx)
            if (WebLoginGuard.active()) {
                // Claim poll chal raha hai: service start / process
                // fresh kuch nahi — poll khatam hone par login flow
                // khud gateway start karega.
                Log.i(TAG, "restart deferred: website login claim poll active")
                return
            }
            Log.i(TAG, "keepalive triggered by $action")
            NodeService.start(appCtx)
            Gateway2Service.start(appCtx)

            // Watchdog / restart alarm par asal haal check karo:
            // - node dead in-process ya token mismatch (401): is
            //   process me theek nahi hoga, relaunch + fresh process.
            // - unlink (needRelogin): reconnect spam band, ek baar
            //   "Please login again" system notification.
            // - reachable par socket band: ek reconnect.
            if (action == ACTION_KEEP_ONLINE || action == ACTION_RESTART) {
                val pending = goAsync()
                scope.launch {
                    try {
                        withTimeoutOrNull(4_500L) {
                            val st = runCatching { GatewayClient.statusOn(NodeRuntime.PORT) }.getOrNull()
                            when {
                                WebLoginGuard.active() -> Unit
                                NodeRuntime.isNodeDead() -> {
                                    Log.i(TAG, "node dead in-process, relaunching fresh process")
                                    relaunchFreshProcess(appCtx)
                                }
                                st?.authError == true -> {
                                    Log.i(TAG, "gateway token mismatch (401), relaunching fresh process")
                                    relaunchFreshProcess(appCtx)
                                }
                                st?.needRelogin == true -> {
                                    Log.i(TAG, "unlinked (needRelogin): notify once, no reconnect spam")
                                    NotificationHelper.notifyPleaseLoginAgainOnce(appCtx)
                                }
                                st?.reachable == true && st.connection == "open" -> {
                                    NotificationHelper.clearPleaseLoginAgain(appCtx)
                                }
                                st?.accountRestricted == true -> {
                                    Log.i(TAG, "account restricted (403): no watchdog reconnect")
                                }
                                st?.reachable == true && st.connection != "open" -> {
                                    Log.i(TAG, "watchdog: gateway offline (${st.connection}), reconnecting")
                                    runCatching { GatewayClient.reconnect() }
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
        private const val PREFS = "ayx_node_restart"
        private const val KEY_RESTART_AT = "restart_at"
        private const val KEY_KEEP_ONLINE_AT = "keep_online_at"
        private const val KEY_LAST_RELAUNCH_AT = "last_relaunch_at"
        // Process fresh karna visible restart hai; node baar-baar mare
        // to kill loop na bane — 10 min me dusra relaunch nahi.
        private const val RELAUNCH_MIN_INTERVAL_MS = 600_000L
        private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())

        private fun prefs(ctx: Context) =
            ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

        private fun clearRestartMark(ctx: Context) {
            runCatching { prefs(ctx).edit().remove(KEY_RESTART_AT).apply() }
        }

        /**
         * Relaunch alarm pehle schedule, fir process fresh. Alarm
         * fresh process me receiver jagayega, waha startWasAttempted
         * false hoga aur gateway saaf start hoga. Claim poll active
         * ho to bilkul nahi.
         */
        fun relaunchFreshProcess(ctx: Context) {
            try {
                if (WebLoginGuard.active()) {
                    Log.i(TAG, "relaunch skipped: website login claim poll active")
                    return
                }
                val appCtx = ctx.applicationContext
                val now = System.currentTimeMillis()
                val last = prefs(appCtx).getLong(KEY_LAST_RELAUNCH_AT, 0L)
                if (now - last < RELAUNCH_MIN_INTERVAL_MS) {
                    Log.i(TAG, "relaunch skipped: last relaunch ${now - last}ms ago (kill-loop guard)")
                    return
                }
                // commit: killProcess se pehle disk par pakka ho.
                prefs(appCtx).edit().putLong(KEY_LAST_RELAUNCH_AT, now).commit()
                scheduleRestart(appCtx, force = true)
                Log.i(TAG, "relaunch alarm scheduled, refreshing process")
                android.os.Process.killProcess(android.os.Process.myPid())
            } catch (e: Exception) {
                Log.w(TAG, "relaunchFreshProcess failed: ${e.message}")
            }
        }

        /**
         * AlarmManager restart: exact 5s + inexact 30s backup.
         * Dedupe: alarm pehle se armed ho (future time disk par) to
         * replace MAT karo — purana code har bg tick (4.5s) par
         * scheduleRestart bulata tha, 5s alarm har baar replace hoke
         * aage khisak jata tha aur kabhi fire hi nahi hota tha.
         */
        fun scheduleRestart(ctx: Context, force: Boolean = false) {
            try {
                val appCtx = ctx.applicationContext
                val now = System.currentTimeMillis()
                if (!force) {
                    val armedAt = prefs(appCtx).getLong(KEY_RESTART_AT, 0L)
                    if (armedAt > now + 1_000L) return
                }
                val am = appCtx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
                val intent = Intent(appCtx, NodeRestartReceiver::class.java).setAction(ACTION_RESTART)
                val flags = PendingIntent.FLAG_UPDATE_CURRENT or
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_IMMUTABLE else 0
                val pi = PendingIntent.getBroadcast(appCtx, 1001, intent, flags)
                val triggerAt = now + 5_000
                prefs(appCtx).edit().putLong(KEY_RESTART_AT, triggerAt).commit()
                setAlarm(am, triggerAt, pi)
                val pi2 = PendingIntent.getBroadcast(appCtx, 1002, intent, flags)
                try {
                    am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, now + 30_000, pi2)
                } catch (_: Exception) { }
                scheduleKeepOnline(appCtx)
                Log.i(TAG, "restart alarms scheduled (5s + 30s + 30m watchdog)")
            } catch (e: Exception) {
                Log.w(TAG, "scheduleRestart failed: ${e.message}")
            }
        }

        /**
         * Recurring 30-minute auto-online watchdog (even across Doze idle).
         * Dedupe: pehle se armed watchdog ko replace mat karo — har
         * service start / receiver call par 30 min aage khisakne se
         * watchdog kabhi fire hi nahi hota tha.
         */
        fun scheduleKeepOnline(ctx: Context) {
            try {
                val appCtx = ctx.applicationContext
                if (!AyxIntegrity.ok(appCtx)) return
                val now = System.currentTimeMillis()
                val armedAt = prefs(appCtx).getLong(KEY_KEEP_ONLINE_AT, 0L)
                if (armedAt > now + 60_000L) return
                val am = appCtx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
                val intent = Intent(appCtx, NodeRestartReceiver::class.java).setAction(ACTION_KEEP_ONLINE)
                val flags = PendingIntent.FLAG_UPDATE_CURRENT or
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_IMMUTABLE else 0
                val pi = PendingIntent.getBroadcast(appCtx, 1003, intent, flags)
                val triggerAt = now + KEEP_ONLINE_INTERVAL_MS
                prefs(appCtx).edit().putLong(KEY_KEEP_ONLINE_AT, triggerAt).apply()
                setAlarm(am, triggerAt, pi)
            } catch (e: Exception) {
                Log.w(TAG, "scheduleKeepOnline failed: ${e.message}")
            }
        }

        private fun setAlarm(am: AlarmManager, triggerAt: Long, pi: PendingIntent) {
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
        }
    }
}
