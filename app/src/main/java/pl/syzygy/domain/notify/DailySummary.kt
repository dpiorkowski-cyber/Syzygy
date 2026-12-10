package pl.syzygy.domain.notify

import java.time.LocalDateTime
import java.time.LocalTime

/** The daily summary (SPEC.md "Podsumowanie dnia"): when it comes and which events it lists. */
data class DailySummary(
    /** When the summary notification is shown. */
    val at: LocalDateTime,
    /** Events in the 24 hours from [at], in time order. */
    val events: List<NotificationEvent>,
)

object DailySummaryPlanner {

    const val SPAN_HOURS = 24L

    /** The first moment at [time] of day strictly after [now]. */
    fun nextAt(now: LocalDateTime, time: LocalTime): LocalDateTime {
        val today = now.toLocalDate().atTime(time)
        return if (today > now) today else today.plusDays(1)
    }

    /**
     * The next summary after [now]. [events] come from [NotificationPlanner.plan] made at [now], so they already
     * skip muted and archived cycles and phases without notifications. Only the moments are listed: lead-time
     * warnings and updates of an overlap are left out.
     */
    fun next(now: LocalDateTime, time: LocalTime, events: List<NotificationEvent>): DailySummary {
        val at = nextAt(now, time)
        val end = at.plusHours(SPAN_HOURS)
        val listed = events
            .filter { !it.isLeadTime && !it.isUpdate && it.eventAt >= at && it.eventAt < end }
            .sortedWith(compareBy<NotificationEvent> { it.eventAt }.thenBy { it.key })
        return DailySummary(at, listed)
    }
}
