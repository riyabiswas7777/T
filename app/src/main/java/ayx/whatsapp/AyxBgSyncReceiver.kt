package ayx.whatsapp

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.PowerManager
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Lightweight background alarm wakeup for two critical paths when the process
 * is killed by battery managers / lmkd with "Keep connected" OFF:
 *  1) Runs AyxSync.syncNow() via goAsync() so Admin replies, announcements,
 *     and AyX statuses still notify in the status bar without opening the app.
 *  2) If "Run in background" is ON and NodeService died, restarts NodeService
 *     and Gateway2Service so WhatsApp /events catchup delivers missed messages.
 */
class AyxBgSyncReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val appCtx = context.applicationContext
        schedule(appCtx)
        if (!AyxIntegrity.ok(appCtx)) return
        val pending = goAsync()
        scope.launch {
            try {
                withTimeoutOrNull(8_500L) {
                    runCatching { AyxSync.syncNow(appCtx) }
                    ChatStyle.init(appCtx)
                    if (ChatStyle.runBackground.value && !NodeService.isRunning()) {
                        runCatching { NodeService.start(appCtx) }
                        runCatching { Gateway2Service.start(appCtx) }
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "bg sync tick failed: ${e.message}")
            } finally {
                runCatching { pending.finish() }
            }
        }
    }

    companion object {
        private const val TAG = "AyxBgSync"
        private const val ACTION_BG_SYNC = "ayx.whatsapp.ACTION_BG_SYNC"
        private const val REQ_CODE = 4421
        private const val FAST_INTERVAL_MS = 2 * 60 * 1000L
        private const val DOZE_INTERVAL_MS = 5 * 60 * 1000L
        private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())

        fun schedule(ctx: Context) {
            val appCtx = ctx.applicationContext
            if (!AyxIntegrity.ok(appCtx)) return
            val pm = appCtx.getSystemService(Context.POWER_SERVICE) as? PowerManager
            val exempt = Build.VERSION.SDK_INT < Build.VERSION_CODES.M ||
                runCatching { pm?.isIgnoringBatteryOptimizations(appCtx.packageName) == true }.getOrDefault(false)
            val delayMs = if (exempt) FAST_INTERVAL_MS else DOZE_INTERVAL_MS
            val triggerAt = System.currentTimeMillis() + delayMs
            val intent = Intent(appCtx, AyxBgSyncReceiver::class.java).setAction(ACTION_BG_SYNC)
            val pi = PendingIntent.getBroadcast(
                appCtx,
                REQ_CODE,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            val am = appCtx.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        runCatching { am.canScheduleExactAlarms() }.getOrDefault(false)
                    } else {
                        true
                    }
                    if (canExact && exempt) {
                        runCatching { am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi) }
                            .onFailure { am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi) }
                    } else {
                        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
                    }
                } else {
                    am.set(AlarmManager.RTC_WAKEUP, triggerAt, pi)
                }
            } catch (e: Exception) {
                Log.w(TAG, "schedule failed: ${e.message}")
            }
        }
    }
}
