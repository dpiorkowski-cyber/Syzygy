package pl.syzygy.domain.calendar

import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit

/** An event from a calendar on the phone, offered as the start of a fixed cycle (SPEC.md "Start z kalendarza"). */
data class PhoneEvent(
    val id: Long,
    val title: String,
    /** Local start. An all-day event starts at midnight of its day. */
    val start: LocalDateTime,
    val allDay: Boolean,
    val calendarName: String,
)

object PhoneEvents {

    /** How far back and ahead events are offered. */
    const val RANGE_DAYS = 90L

    /**
     * Local start of an event from its CalendarContract fields. All-day events are stored at UTC midnight,
     * so their date is read in UTC; the others are converted to the phone's [zone].
     */
    fun localStart(beginMillis: Long, allDay: Boolean, zone: ZoneId): LocalDateTime {
        val instant = Instant.ofEpochMilli(beginMillis)
        return if (allDay) {
            instant.atOffset(ZoneOffset.UTC).toLocalDate().atStartOfDay()
        } else {
            LocalDateTime.ofInstant(instant, zone)
        }
    }

    /**
     * Events whose title contains [query] (case ignored, blank = all), the ones nearest to [now] first.
     * Equal titles at the same start (a copy in two calendars) are shown once.
     */
    fun search(events: List<PhoneEvent>, query: String, now: LocalDateTime): List<PhoneEvent> {
        val needle = query.trim()
        return events
            .filter { needle.isEmpty() || it.title.contains(needle, ignoreCase = true) }
            .distinctBy { it.title.trim().lowercase() to it.start }
            .sortedWith(compareBy<PhoneEvent> { kotlin.math.abs(ChronoUnit.MINUTES.between(now, it.start)) }.thenBy { it.start })
    }
}
