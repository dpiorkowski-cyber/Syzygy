package pl.syzygy.notify

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import pl.syzygy.R
import pl.syzygy.ui.navigation.DeepLink
import java.time.LocalDateTime

/** Shows the notification of an alarm. The text was prepared when the alarm was planned. */
class AlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.getBooleanExtra(EXTRA_REPLAN_AFTER, false)) RescheduleWorker.runNow(context)
        if (!Permissions.notificationsGranted(context)) return
        val id = intent.getIntExtra(EXTRA_NOTIFICATION_ID, 0)
        val channel = intent.getStringExtra(EXTRA_CHANNEL) ?: return
        val title = intent.getStringExtra(EXTRA_TITLE) ?: return
        val text = intent.getStringExtra(EXTRA_TEXT) ?: return
        val link = readLink(intent) ?: return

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
        private const val EXTRA_LINK_CYCLE = "link_cycle"
        private const val EXTRA_LINK_PHASE = "link_phase"
        private const val EXTRA_LINK_AT = "link_at"
        private const val EXTRA_REPLAN_AFTER = "replan_after"

        fun putPayload(intent: Intent, alarm: PlannedAlarm) {
            intent.putExtra(EXTRA_REPLAN_AFTER, alarm.replanAfter)
            intent.putExtra(EXTRA_NOTIFICATION_ID, alarm.notificationId)
            intent.putExtra(EXTRA_CHANNEL, alarm.channelId)
            intent.putExtra(EXTRA_TITLE, alarm.title)
            intent.putExtra(EXTRA_TEXT, alarm.text)
            when (val link = alarm.link) {
                is DeepLink.Cycle -> intent.putExtra(EXTRA_LINK_CYCLE, link.cycleId)
                is DeepLink.Search -> {
                    intent.putExtra(EXTRA_LINK_PHASE, link.phaseId)
                    intent.putExtra(EXTRA_LINK_AT, link.at.toString())
                }
            }
        }

        private fun readLink(intent: Intent): DeepLink? {
            intent.getStringExtra(EXTRA_LINK_CYCLE)?.let { return DeepLink.Cycle(it) }
            val phase = intent.getStringExtra(EXTRA_LINK_PHASE) ?: return null
            val at = intent.getStringExtra(EXTRA_LINK_AT)?.let { runCatching { LocalDateTime.parse(it) }.getOrNull() }
                ?: return null
            return DeepLink.Search(phase, at)
        }
    }
}
