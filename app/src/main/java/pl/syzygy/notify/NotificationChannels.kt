package pl.syzygy.notify

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import pl.syzygy.R

/** Notification channels from SPEC.md: "Wejście w fazę", "Nakładanie faz", "Kombinacje", "Podsumowanie dnia". */
object NotificationChannels {
    const val ENTRY = "phase_entry"
    const val OVERLAP = "phase_overlap"
    const val COMBINATION = "combination"
    const val SUMMARY = "daily_summary"

    /** Safe to call many times: creating an existing channel only updates its name and description. */
    fun create(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannels(
            listOf(
                NotificationChannel(ENTRY, context.getString(R.string.channel_entry_name), NotificationManager.IMPORTANCE_DEFAULT)
                    .apply { description = context.getString(R.string.channel_entry_description) },
                NotificationChannel(OVERLAP, context.getString(R.string.channel_overlap_name), NotificationManager.IMPORTANCE_DEFAULT)
                    .apply { description = context.getString(R.string.channel_overlap_description) },
                NotificationChannel(COMBINATION, context.getString(R.string.channel_combination_name), NotificationManager.IMPORTANCE_DEFAULT)
                    .apply { description = context.getString(R.string.channel_combination_description) },
                NotificationChannel(SUMMARY, context.getString(R.string.channel_summary_name), NotificationManager.IMPORTANCE_DEFAULT)
                    .apply { description = context.getString(R.string.channel_summary_description) },
            ),
        )
    }
}
