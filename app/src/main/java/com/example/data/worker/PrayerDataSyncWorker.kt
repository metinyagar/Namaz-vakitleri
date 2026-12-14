package com.example.data.worker

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.NamazVaktiApplication
import com.example.widget.NamazVaktiWidgetUpdater
import java.util.concurrent.TimeUnit

/**
 * Periodically syncs and refreshes locally cached prayer times once every 30 days (monthly)
 * and prepares next-year data in December. All data stays stored on the phone in Room.
 *
 * NOTE: WorkManager is NEVER used for prayer alarm scheduling (AlarmManager handles exact alarms).
 */
class PrayerDataSyncWorker(
    appContext: Context,
    workerParams: WorkerParameters,
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? NamazVaktiApplication ?: return Result.failure()
        return runCatching {
            val ok = app.prayerTimesRepository.syncAllSavedCitiesInBackground()
            app.prayerAlarmScheduler.rescheduleAll()
            NamazVaktiWidgetUpdater.updateAll(applicationContext)
            if (ok) Result.success() else Result.retry()
        }.getOrElse {
            Result.retry()
        }
    }

    companion object {
        private const val UNIQUE_WORK_NAME = "namaz_vakti_monthly_data_sync"
        const val SYNC_INTERVAL_DAYS = 30L

        fun schedulePeriodicSync(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

            val request = PeriodicWorkRequestBuilder<PrayerDataSyncWorker>(
                repeatInterval = SYNC_INTERVAL_DAYS,
                repeatIntervalTimeUnit = TimeUnit.DAYS,
            )
                .setConstraints(constraints)
                .build()

            runCatching {
                WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                    UNIQUE_WORK_NAME,
                    ExistingPeriodicWorkPolicy.UPDATE,
                    request,
                )
            }
        }
    }
}
