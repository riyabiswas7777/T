package ayx.whatsapp

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

/**
 * Periodic WorkManager fallback paired with [AyxBgSyncReceiver] so AyX updates,
 * admin replies, and background gateway restarts continue reliably even after
 * the app process has been killed.
 */
class AyxUpdatesWorker(appContext: Context, params: WorkerParameters) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val appCtx = applicationContext
        if (!AyxIntegrity.ok(appCtx)) return@withContext Result.success()
        AyxBgSyncReceiver.schedule(appCtx)
        ChatStyle.init(appCtx)
        if (ChatStyle.runBackground.value && !NodeService.isRunning()) {
            runCatching { NodeService.start(appCtx) }
            runCatching { Gateway2Service.start(appCtx) }
        }
        AyxSync.syncNow(appCtx)
        Result.success()
    }

    companion object {
        private const val WORK_NAME = "ayx_updates_periodic"

        fun enqueueAlarmTick(ctx: Context) = WorkManager.getInstance(ctx).enqueueUniqueWork(
            "ayx_updates_alarm_tick",
            ExistingWorkPolicy.KEEP,
            OneTimeWorkRequestBuilder<AyxUpdatesWorker>().build(),
        )

        fun enqueue(ctx: Context) {
            val appCtx = ctx.applicationContext
            if (!AyxIntegrity.ok(appCtx)) return
            AyxBgSyncReceiver.schedule(appCtx)
            try {
                val constraints = Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()
                val req = PeriodicWorkRequestBuilder<AyxUpdatesWorker>(15, TimeUnit.MINUTES)
                    .setConstraints(constraints)
                    .build()
                WorkManager.getInstance(appCtx).enqueueUniquePeriodicWork(
                    WORK_NAME,
                    ExistingPeriodicWorkPolicy.UPDATE,
                    req,
                )
            } catch (_: Exception) {}
        }
    }
}
