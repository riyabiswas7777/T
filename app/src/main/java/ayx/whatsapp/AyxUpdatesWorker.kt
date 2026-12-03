package ayx.whatsapp

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import java.util.concurrent.TimeUnit

/**
 * Periodic background sync with the AyX backend (15-minute WorkManager interval)
 * so new announcements, admin replies, and admin statuses deliver Android
 * notifications even when the app UI is closed and Keep-Connected is OFF.
 */
class AyxUpdatesWorker(appContext: Context, params: WorkerParameters) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        if (!AyxIntegrity.ok(applicationContext)) return Result.success()
        return try {
            val ok = AyxSync.syncNow(applicationContext)
            if (ok) Result.success() else if (runAttemptCount >= 2) Result.success() else Result.retry()
        } catch (_: Exception) {
            if (runAttemptCount >= 2) Result.failure() else Result.retry()
        }
    }

    companion object {
        private const val WORK_NAME = "ayx_updates_periodic_sync"

        fun enqueue(ctx: Context) {
            runCatching {
                val appCtx = ctx.applicationContext
                val req = PeriodicWorkRequestBuilder<AyxUpdatesWorker>(15, TimeUnit.MINUTES)
                    .setConstraints(
                        Constraints.Builder()
                            .setRequiredNetworkType(NetworkType.CONNECTED)
                            .build()
                    )
                    .build()
                WorkManager.getInstance(appCtx).enqueueUniquePeriodicWork(
                    WORK_NAME,
                    ExistingPeriodicWorkPolicy.KEEP,
                    req,
                )
            }
        }
    }
}
