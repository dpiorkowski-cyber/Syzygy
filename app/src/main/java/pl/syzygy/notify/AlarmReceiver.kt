package pl.syzygy.notify

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import pl.syzygy.R
import pl.syzygy.ui.navigation.DeepLink

/** Shows the notification of an alarm. The text was prepared when the alarm was planned. */
class AlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.getBooleanExtra(EXTRA_REPLAN_AFTER, false)) RescheduleWorker.runNow(context)
        if (!Permissions.notificationsGranted(context)) return
        val id = intent.getIntExtra(EXTRA_NOTIFICATION_ID, 0)
        val channel = intent.getStringExtra(EXTRA_CHANNEL) ?: return
        val title = intent.getStringExtra(EXTRA_TITLE) ?: return
        val text = intent.getStringExtra(EXTRA_TEXT) ?: return
        val link = DeepLink.from(intent) ?: return

        val tap = PendingIntent.getActivity(
            context,
            id,
            DeepLink.intent(context, link),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_cycles)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(tap)
            .setAutoCancel(true)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(id, notification)
        } catch (_: SecurityException) {
            // The permission was revoked between the check and now: nothing to show.
        }
    }

    companion object {
        private const val EXTRA_NOTIFICATION_ID = "notification_id"
        private const val EXTRA_CHANNEL = "channel"
        private const val EXTRA_TITLE = "title"
        private const val EXTRA_TEXT = "text"
        private const val EXTRA_REPLAN_AFTER = "replan_after"

        fun putPayload(intent: Intent, alarm: PlannedAlarm) {
            intent.putExtra(EXTRA_REPLAN_AFTER, alarm.replanAfter)
            intent.putExtra(EXTRA_NOTIFICATION_ID, alarm.notificationId)
            intent.putExtra(EXTRA_CHANNEL, alarm.channelId)
            intent.putExtra(EXTRA_TITLE, alarm.title)
            intent.putExtra(EXTRA_TEXT, alarm.text)
            DeepLink.putExtras(intent, alarm.link)
        }
    }
}
