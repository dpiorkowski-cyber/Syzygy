package pl.syzygy.data.settings

import pl.syzygy.domain.model.TimelineWindow
import java.time.LocalTime

/** App settings ("Ustawienia" in SPEC.md), stored in DataStore. */
data class Settings(
    val timelineWindow: TimelineWindow = TimelineWindow.WEEK,
    val calendarHorizonWeeks: Int = DEFAULT_CALENDAR_HORIZON_WEEKS,
    /** Id of the local "Syzygy" calendar, null when calendar export is off. */
    val calendarId: Long? = null,
    /** The app already asked for the notification permission once (asked when first needed, not on start). */
    val notificationPermissionAsked: Boolean = false,
    /** The app already explained and offered the exact alarm permission once. */
    val exactAlarmPermissionAsked: Boolean = false,
    /** Daily summary notification (SPEC.md "Podsumowanie dnia"), off by default. */
    val summaryEnabled: Boolean = false,
    /** Time of the daily summary, minutes after midnight. */
    val summaryTimeMinutes: Int = DEFAULT_SUMMARY_TIME_MINUTES,
) {
    val summaryTime: LocalTime get() = LocalTime.of(summaryTimeMinutes / 60, summaryTimeMinutes % 60)

    companion object {
        const val DEFAULT_CALENDAR_HORIZON_WEEKS = 8
        const val DEFAULT_SUMMARY_TIME_MINUTES = 8 * 60
    }
}
