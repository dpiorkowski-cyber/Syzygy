package pl.syzygy.notify

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import dagger.hilt.android.qualifiers.ApplicationContext
import pl.syzygy.ui.navigation.DeepLink
import java.io.File
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton

/** One alarm to set: when, how, and the notification it shows. */
data class PlannedAlarm(
    val key: String,
    val triggerAt: Instant,
    val exact: Boolean,
    val notificationId: Int,
    val channelId: String,
    val title: String,
    val text: String,
    val link: DeepLink,
    /** The last alarm of a cut-down plan: when it goes off, plan again. */
    val replanAfter: Boolean = false,
)

/**
 * Sets alarms in AlarmManager. Every alarm is identified by its stable key (in the intent's data), so setting
 * it again replaces the old one. Alarms planned earlier but no longer planned are cancelled.
 */
@Singleton
class AlarmScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val alarmManager = context.getSystemService(AlarmManager::class.java)

    /** Keys of the alarms set last time. In noBackupFilesDir: alarms are not restored from a backup. */
    private val stateFile = File(context.noBackupFilesDir, STATE_FILE)

    @Synchronized
    fun replaceAll(alarms: List<PlannedAlarm>) {
        val keys = alarms.mapTo(linkedSetOf()) { it.key }
        val previous = readKeys()
        (previous - keys).forEach(::cancel)
        // Written before setting, so alarms set by a run that fails halfway are still cancelled next time.
        writeKeys(previous + keys)
        val exactAllowed = Permissions.canScheduleExactAlarms(context)
        alarms.forEach { set(it, exactAllowed) }
        writeKeys(keys)
    }

    private fun writeKeys(keys: Set<String>) = stateFile.writeText(keys.joinToString("\n"))

    private fun set(alarm: PlannedAlarm, exactAllowed: Boolean) {
        val intent = baseIntent(alarm.key).apply { AlarmReceiver.putPayload(this, alarm) }
        val pending = PendingIntent.getBroadcast(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val millis = alarm.triggerAt.toEpochMilli()
        // Without the exact alarm permission hourly alarms fall back to inexact ones (SPEC.md, risks).
        if (alarm.exact && exactAllowed) {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, pending)
        } else {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, pending)
        }
    }

    private fun cancel(key: String) {
        val pending = PendingIntent.getBroadcast(
            context,
            0,
            baseIntent(key),
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        ) ?: return
        alarmManager.cancel(pending)
        pending.cancel()
    }

    private fun baseIntent(key: String) = Intent(context, AlarmReceiver::class.java)
        .setData(Uri.Builder().scheme("syzygy").authority("alarm").appendPath(key).build())

    private fun readKeys(): Set<String> =
        if (stateFile.exists()) stateFile.readLines().filterTo(linkedSetOf()) { it.isNotBlank() } else emptySet()

    private companion object {
        const val STATE_FILE = "scheduled_alarms.txt"
    }
}
