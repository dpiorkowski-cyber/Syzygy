package pl.syzygy.domain.time

import pl.syzygy.domain.model.CalendarUnit
import pl.syzygy.domain.model.Cycle
import pl.syzygy.domain.model.Occurrence
import pl.syzygy.domain.model.Segment
import pl.syzygy.domain.model.TimeInterval
import pl.syzygy.domain.model.TimeType
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

/**
 * The time engine. Everything time-related in the app (timeline, "Now" bar, search, notifications,
 * calendar export) is built on [occurrences] and on [OverlapDetector].
 *
 * All calculations use local time ([LocalDateTime]) in the phone's zone, so a phase starting at 8:00
 * stays at 8:00 after a DST change or travel. Durations are in minutes. "Now" comes only from an
 * injected [java.time.Clock] (see [localNow]), never from the engine.
 *
 * The engine never throws on an invalid cycle (see [CycleValidator]); it returns what it can.
 */
object TimeEngine {

    /**
     * Occurrences of the cycle's segments that intersect [from, to), sorted by start.
     * Occurrences are not clipped: one that began before [from] keeps its real start.
     */
    fun occurrences(cycle: Cycle, from: LocalDateTime, to: LocalDateTime): List<Occurrence> {
        if (to <= from || cycle.segments.isEmpty()) return emptyList()
        return when (cycle.timeType) {
            TimeType.FIXED -> fixedOccurrences(cycle, from, to)
            TimeType.CALENDAR -> calendarOccurrences(cycle, from, to)
        }
    }

    /** Is the cycle running at [time]? A fixed cycle is inactive before its start date. */
    fun isActive(cycle: Cycle, time: LocalDateTime): Boolean = when (cycle.timeType) {
        TimeType.FIXED -> cycle.start != null && time >= cycle.start
        TimeType.CALENDAR -> true
    }

    /** The occurrence in progress at [time], or null (e.g. before the start date). */
    fun occurrenceAt(cycle: Cycle, time: LocalDateTime): Occurrence? =
        occurrences(cycle, time, time.plusMinutes(1)).firstOrNull { time >= it.start && time < it.end }

    /**
     * Time ranges in [from, to) when the cycle is in phase [phaseId]. Back-to-back segments in the
     * same phase (also across a period boundary) are merged into one range. Ranges are not clipped.
     */
    fun phaseIntervals(cycle: Cycle, phaseId: String, from: LocalDateTime, to: LocalDateTime): List<TimeInterval> =
        mergeIntervals(occurrences(cycle, from, to).filter { it.phaseId == phaseId })

    /**
     * The first moment strictly after [after] when the cycle enters phase [phaseId], or null if it never does
     * (the phase is not in the cycle, or the cycle is in this phase all the time).
     */
    fun nextEntry(cycle: Cycle, phaseId: String, after: LocalDateTime): LocalDateTime? {
        if (cycle.segments.none { it.phaseId == phaseId }) return null
        val period = maxPeriodMinutes(cycle) ?: return null
        val fixedStart = cycle.start?.takeIf { cycle.timeType == TimeType.FIXED }
        val searchFrom = if (fixedStart != null) maxOf(after, fixedStart) else after
        // Two full periods always contain an entry, if the cycle has one at all.
        val searchTo = searchFrom.plusMinutes(2 * period + 1)
        return phaseIntervals(cycle, phaseId, after, searchTo).firstOrNull { it.start > after }?.start
    }

    /** Start of the calendar period containing [date]. */
    fun periodStart(unit: CalendarUnit, date: LocalDate): LocalDateTime = when (unit) {
        CalendarUnit.WEEK -> date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        CalendarUnit.MONTH -> date.withDayOfMonth(1)
        CalendarUnit.YEAR -> date.withDayOfYear(1)
    }.atStartOfDay()

    /** Start of the calendar period after the one starting at [periodStart]. */
    fun nextPeriodStart(unit: CalendarUnit, periodStart: LocalDateTime): LocalDateTime = when (unit) {
        CalendarUnit.WEEK -> periodStart.plusWeeks(1)
        CalendarUnit.MONTH -> periodStart.plusMonths(1)
        CalendarUnit.YEAR -> periodStart.plusYears(1)
    }

    /** Length of the longest possible period in minutes. */
    fun maxPeriodMinutes(cycle: Cycle): Long? = when (cycle.timeType) {
        TimeType.FIXED -> cycle.lengthMin?.takeIf { it > 0 }
        TimeType.CALENDAR -> when (cycle.calendarUnit) {
            CalendarUnit.WEEK -> 7L
            CalendarUnit.MONTH -> 31L
            CalendarUnit.YEAR -> 366L
            null -> null
        }?.times(MINUTES_PER_DAY)
    }

    /**
     * Durations of segments in one fixed period. The segment that fills the rest gets the length minus
     * the other segments (never below 0).
     */
    fun resolveFixedDurations(segments: List<Segment>, lengthMin: Long): List<Long> {
        val restIndex = segments.indexOfFirst { it.fillsRest }
        val othersSum = segments.filterIndexed { i, _ -> i != restIndex }.sumOf { it.durationMin }
        return segments.mapIndexed { i, segment ->
            if (i == restIndex) (lengthMin - othersSum).coerceAtLeast(0) else segment.durationMin
        }
    }

    private fun fixedOccurrences(cycle: Cycle, from: LocalDateTime, to: LocalDateTime): List<Occurrence> {
        val start = cycle.start ?: return emptyList()
        val length = cycle.lengthMin?.takeIf { it > 0 } ?: return emptyList()
        val durations = resolveFixedDurations(cycle.segments, length)

        var index = if (from <= start) 0L else Math.floorDiv(ChronoUnit.MINUTES.between(start, from), length)
        var periodStart = start.plusMinutes(index * length)
        val result = mutableListOf<Occurrence>()
        while (periodStart < to) {
            val periodEnd = start.plusMinutes((index + 1) * length)
            emitPeriod(cycle, periodStart, periodEnd, durations, from, to, result)
            index++
            periodStart = periodEnd
        }
        return result
    }

    private fun calendarOccurrences(cycle: Cycle, from: LocalDateTime, to: LocalDateTime): List<Occurrence> {
        val unit = cycle.calendarUnit ?: return emptyList()
        var periodStart = periodStart(unit, from.toLocalDate())
        val result = mutableListOf<Occurrence>()
        while (periodStart < to) {
            val periodEnd = nextPeriodStart(unit, periodStart)
            val periodMinutes = ChronoUnit.MINUTES.between(periodStart, periodEnd)
            // The last segment always fills the rest of the period (28-31 days in a month, leap years).
            val othersSum = cycle.segments.dropLast(1).sumOf { it.durationMin }
            val durations = cycle.segments.dropLast(1).map { it.durationMin } +
                (periodMinutes - othersSum).coerceAtLeast(0)
            emitPeriod(cycle, periodStart, periodEnd, durations, from, to, result)
            periodStart = periodEnd
        }
        return result
    }

    private fun emitPeriod(
        cycle: Cycle,
        periodStart: LocalDateTime,
        periodEnd: LocalDateTime,
        durations: List<Long>,
        from: LocalDateTime,
        to: LocalDateTime,
        out: MutableList<Occurrence>,
    ) {
        var cursor = periodStart
        cycle.segments.forEachIndexed { i, segment ->
            if (cursor >= periodEnd || cursor >= to) return
            val duration = durations[i]
            if (duration <= 0) return@forEachIndexed
            val end = minOf(cursor.plusMinutes(duration), periodEnd)
            if (end > from) out += Occurrence(cycle.id, segment, cursor, end)
            cursor = end
        }
    }

    private fun mergeIntervals(occurrences: List<Occurrence>): List<TimeInterval> {
        val result = mutableListOf<TimeInterval>()
        for (occurrence in occurrences.sortedBy { it.start }) {
            val last = result.lastOrNull()
            if (last != null && occurrence.start <= last.end) {
                result[result.lastIndex] = last.copy(end = maxOf(last.end, occurrence.end))
            } else {
                result += TimeInterval(occurrence.start, occurrence.end)
            }
        }
        return result
    }

    const val MINUTES_PER_DAY = 24L * 60
}
