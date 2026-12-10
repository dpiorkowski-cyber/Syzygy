package pl.syzygy.notify

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import pl.syzygy.calendar.CalendarSync
import pl.syzygy.widget.WidgetUpdater
import java.util.concurrent.TimeUnit

/**
 * Plans notifications and updates the "Syzygy" calendar in the background: after data changes, restarts,
 * time changes and daily.
 */
@HiltWorker
class RescheduleWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val scheduler: NotificationScheduler,
    private val calendarSync: CalendarSync,
    private val widgetUpdater: WidgetUpdater,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        scheduler.reschedule()
        // The calendar must not stop notifications: a calendar error only fails this part.
        runCatching { calendarSync.sync() }
        // The widget shows the same data: refresh it after every change, restart and time change.
        runCatching { widgetUpdater.updateAll() }
        return Result.success()
    }

    companion object {
        private const val NOW = "reschedule"
        private const val DAILY = "reschedule-daily"

        /** Plan again as soon as possible; a newer request replaces a waiting one. */
        fun runNow(context: Context) {
            WorkManager.getInstance(context)
                .enqueueUniqueWork(NOW, ExistingWorkPolicy.REPLACE, OneTimeWorkRequestBuilder<RescheduleWorker>().build())
        }

        /** Daily run keeps the 7-day horizon moving even when the app is not opened. */
        fun scheduleDaily(context: Context) {
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                DAILY,
                ExistingPeriodicWorkPolicy.KEEP,
                PeriodicWorkRequestBuilder<RescheduleWorker>(1, TimeUnit.DAYS).build(),
            )
        }
    }
}
