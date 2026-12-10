package pl.syzygy

import android.app.Application
import android.content.Context
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import pl.syzygy.notify.NotificationChannels
import pl.syzygy.notify.NotificationSync
import pl.syzygy.notify.RescheduleWorker
import javax.inject.Inject

@HiltAndroidApp
class SyzygyApp : Application(), Configuration.Provider {

    @Inject lateinit var workerFactory: HiltWorkerFactory

    @Inject lateinit var notificationSync: NotificationSync

    /** Lives as long as the app process: watches data changes to plan notifications again. */
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder().setWorkerFactory(workerFactory).build()

    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(AppLocale.wrap(base))
    }

    override fun onCreate() {
        super.onCreate()
        NotificationChannels.create(this)
        RescheduleWorker.scheduleDaily(this)
        notificationSync.start(appScope)
    }
}
