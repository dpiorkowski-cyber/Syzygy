package pl.syzygy.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.os.Bundle
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * The home screen widget. The system asks for an update every 30 minutes; the app also refreshes it after data
 * changes ([pl.syzygy.notify.RescheduleWorker]) and at the next phase change ([ACTION_REFRESH]).
 */
class SyzygyWidgetProvider : AppWidgetProvider() {

    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface WidgetEntryPoint {
        fun widgetUpdater(): WidgetUpdater
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_REFRESH) refresh(context)
    }

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        refresh(context)
    }

    /** Resized: the number of cycles that fit changes. */
    override fun onAppWidgetOptionsChanged(context: Context, appWidgetManager: AppWidgetManager, appWidgetId: Int, newOptions: Bundle) {
        refresh(context)
    }

    override fun onDisabled(context: Context) {
        updater(context).cancelRefresh()
    }

    private fun refresh(context: Context) {
        val pending = goAsync()
        scope.launch {
            try {
                updater(context).updateAll()
            } finally {
                pending.finish()
            }
        }
    }

    private fun updater(context: Context) =
        EntryPointAccessors.fromApplication(context.applicationContext, WidgetEntryPoint::class.java).widgetUpdater()

    companion object {
        const val ACTION_REFRESH = "pl.syzygy.widget.REFRESH"
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    }
}
