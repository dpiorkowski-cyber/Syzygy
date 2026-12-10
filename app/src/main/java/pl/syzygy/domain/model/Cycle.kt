package pl.syzygy.domain.model

import java.time.LocalDateTime

/**
 * A repeating cycle split into [segments].
 *
 * - [TimeType.FIXED]: periods of [lengthMin] minutes counted from [start]. Inactive before [start].
 * - [TimeType.CALENDAR]: periods aligned to [calendarUnit] (week from Monday, month from the 1st,
 *   year from January 1st). The last segment fills the rest of the period.
 */
data class Cycle(
    val id: String,
    val name: String,
    val timeType: TimeType,
    val segments: List<Segment>,
    val calendarUnit: CalendarUnit? = null,
    val lengthMin: Long? = null,
    val start: LocalDateTime? = null,
    /** Off = muted for both phase entries and overlaps. */
    val notificationsEnabled: Boolean = true,
    val sortOrder: Int = 0,
    val archived: Boolean = false,
)

/**
 * Part of a cycle in one phase. Segment order is the order in [Cycle.segments].
 *
 * [durationMin] is ignored when the segment fills the rest of the period.
 */
data class Segment(
    val id: String,
    val phaseId: String,
    val durationMin: Long,
    /** Boundaries at midnight, length in whole days. */
    val allDay: Boolean = false,
    val fillsRest: Boolean = false,
)
