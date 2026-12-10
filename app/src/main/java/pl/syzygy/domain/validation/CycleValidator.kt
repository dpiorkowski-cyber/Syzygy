package pl.syzygy.domain.validation

import pl.syzygy.domain.model.CalendarUnit
import pl.syzygy.domain.model.Cycle
import pl.syzygy.domain.model.TimeType
import pl.syzygy.domain.time.TimeEngine
import pl.syzygy.domain.time.TimeEngine.MINUTES_PER_DAY
import java.time.LocalTime

/** Reasons why a cycle cannot be saved. The UI maps each one to a Polish message. */
sealed interface CycleValidationError {
    data object BlankName : CycleValidationError
    data object NoSegments : CycleValidationError
    data object MissingStart : CycleValidationError
    data object InvalidLength : CycleValidationError
    data object MissingCalendarUnit : CycleValidationError

    /** A segment (not filling the rest) has a duration of 0 or less. */
    data class InvalidDuration(val segmentIndex: Int) : CycleValidationError

    /** More than one segment fills the rest. */
    data object MultipleFillsRest : CycleValidationError

    /** In a calendar cycle the last segment must fill the rest, and only the last one. */
    data object LastSegmentMustFillRest : CycleValidationError

    /** Fixed cycle without a "fills the rest" segment: segments must add up to the cycle length. */
    data class SumMismatch(val segmentsMin: Long, val lengthMin: Long) : CycleValidationError

    /** Fixed cycle with a "fills the rest" segment: the other segments leave no room for it. */
    data class SegmentsTooLong(val segmentsMin: Long, val lengthMin: Long) : CycleValidationError

    /**
     * Calendar cycle: segments before the last one do not fit into the shortest period
     * (7, 28 or 365 days), so the last one would get nothing in that period.
     */
    data class SegmentsTooLongForPeriod(val unit: CalendarUnit, val segmentsMin: Long, val limitMin: Long) :
        CycleValidationError

    /** An all-day segment must last whole days. */
    data class AllDayNotWholeDays(val segmentIndex: Int) : CycleValidationError

    /** An all-day segment must start at midnight (the segments before it must add up to whole days). */
    data class AllDayNotAtMidnight(val segmentIndex: Int) : CycleValidationError

    /** A fixed cycle with all-day segments must start at midnight and last whole days. */
    data object AllDayNeedsMidnightCycle : CycleValidationError
}

object CycleValidator {

    fun validate(cycle: Cycle): List<CycleValidationError> {
        val errors = mutableListOf<CycleValidationError>()
        if (cycle.name.isBlank()) errors += CycleValidationError.BlankName
        val segments = cycle.segments
        if (segments.isEmpty()) {
            errors += CycleValidationError.NoSegments
            return errors
        }

        segments.forEachIndexed { i, segment ->
            if (!segment.fillsRest && segment.durationMin <= 0) errors += CycleValidationError.InvalidDuration(i)
        }
        val restCount = segments.count { it.fillsRest }
        if (restCount > 1) errors += CycleValidationError.MultipleFillsRest

        when (cycle.timeType) {
            TimeType.FIXED -> validateFixed(cycle, restCount, errors)
            TimeType.CALENDAR -> validateCalendar(cycle, errors)
        }
        validateAllDay(cycle, errors)
        return errors
    }

    private fun validateFixed(cycle: Cycle, restCount: Int, errors: MutableList<CycleValidationError>) {
        if (cycle.start == null) errors += CycleValidationError.MissingStart
        val length = cycle.lengthMin
        if (length == null || length <= 0) {
            errors += CycleValidationError.InvalidLength
            return
        }
        val othersSum = cycle.segments.filterNot { it.fillsRest }.sumOf { it.durationMin }
        when {
            restCount == 0 && othersSum != length ->
                errors += CycleValidationError.SumMismatch(othersSum, length)
            restCount > 0 && othersSum >= length ->
                errors += CycleValidationError.SegmentsTooLong(othersSum, length)
        }
    }

    private fun validateCalendar(cycle: Cycle, errors: MutableList<CycleValidationError>) {
        val unit = cycle.calendarUnit
        if (unit == null) {
            errors += CycleValidationError.MissingCalendarUnit
            return
        }
        val segments = cycle.segments
        if (!segments.last().fillsRest || segments.dropLast(1).any { it.fillsRest }) {
            errors += CycleValidationError.LastSegmentMustFillRest
        }
        val othersSum = segments.dropLast(1).sumOf { it.durationMin }
        val limit = unit.shortestDays * MINUTES_PER_DAY
        // Strictly less: the last segment must get some time even in the shortest period.
        if (othersSum >= limit) errors += CycleValidationError.SegmentsTooLongForPeriod(unit, othersSum, limit)
    }

    private fun validateAllDay(cycle: Cycle, errors: MutableList<CycleValidationError>) {
        val segments = cycle.segments
        if (segments.none { it.allDay }) return

        if (cycle.timeType == TimeType.FIXED) {
            val start = cycle.start
            val length = cycle.lengthMin
            val startsAtMidnight = start == null || start.toLocalTime() == LocalTime.MIDNIGHT
            val wholeDays = length == null || length % MINUTES_PER_DAY == 0L
            if (!startsAtMidnight || !wholeDays) errors += CycleValidationError.AllDayNeedsMidnightCycle
        }

        // Offsets from the period start, with "fills the rest" resolved (calendar periods start at midnight).
        val durations = when (cycle.timeType) {
            TimeType.FIXED -> cycle.lengthMin?.takeIf { it > 0 }
                ?.let { TimeEngine.resolveFixedDurations(segments, it) }
            TimeType.CALENDAR -> segments.map { it.durationMin }
        } ?: return

        var offset = 0L
        segments.forEachIndexed { i, segment ->
            if (segment.allDay) {
                if (offset % MINUTES_PER_DAY != 0L) errors += CycleValidationError.AllDayNotAtMidnight(i)
                val isRestInCalendar = cycle.timeType == TimeType.CALENDAR && i == segments.lastIndex
                if (!segment.fillsRest && !isRestInCalendar && segment.durationMin % MINUTES_PER_DAY != 0L) {
                    errors += CycleValidationError.AllDayNotWholeDays(i)
                }
            }
            offset += durations[i]
        }
    }
}
