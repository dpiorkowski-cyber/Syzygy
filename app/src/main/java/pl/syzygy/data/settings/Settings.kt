package pl.syzygy.data.settings

import pl.syzygy.domain.model.TimelineWindow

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
) {
    companion object {
        const val DEFAULT_CALENDAR_HORIZON_WEEKS = 8
    }
}
