package ayx.whatsapp

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.PowerManager
import android.util.Log
import androidx.work.await
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** Hands the alarm off to persistent work. Network calls never own the broadcast. */
class AyxBgSyncReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != ACTION_BG_SYNC) return
        val appCtx = context.applicationContext
        val pending = goAsync()
        val submission = scope.async<Unit> {
            if (AyxIntegrity.ok(appCtx)) {
                schedule(appCtx)
                AyxUpdatesWorker.enqueueAlarmTick(appCtx).await()
            }
        }
        // A cold WorkManager database or a saturated IO pool must not extend the
        // broadcast. The independently scoped submission can still complete later.
        scope.launch(Dispatchers.Main.immediate) {
            try {
                withTimeoutOrNull(3_000L) { submission.await() }
            } catch (e: Exception) {
                Log.w(TAG, "Could not enqueue background sync", e)
            } finally {
                pending.finish()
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
