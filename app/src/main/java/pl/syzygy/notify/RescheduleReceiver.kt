package pl.syzygy.notify

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Alarms are lost on restart and become wrong after a time or time zone change: plan them again.
 * Also after an app update and when the exact alarm permission changes.
 */
class RescheduleReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action in ACTIONS) RescheduleWorker.runNow(context)
    }

    private companion object {
        val ACTIONS = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            // AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED (Android 12+); on older systems it never comes.
            "android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED",
        )
    }
}
