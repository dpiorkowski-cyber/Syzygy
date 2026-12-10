package pl.syzygy.domain.model

/**
 * Calendar period of a [TimeType.CALENDAR] cycle.
 *
 * [shortestDays] is the length of the shortest possible period. Segments before the last one
 * (which fills the rest) must fit into it.
 */
enum class CalendarUnit(val shortestDays: Int) {
    /** Starts on Monday 0:00. */
    WEEK(7),

    /** Starts on the 1st day of the month at 0:00. */
    MONTH(28),

    /** Starts on January 1st at 0:00. */
    YEAR(365),
}
