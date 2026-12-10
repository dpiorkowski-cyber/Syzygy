package pl.syzygy.domain.time

import pl.syzygy.domain.model.Cycle
import pl.syzygy.domain.model.Occurrence
import pl.syzygy.domain.model.TimeInterval
import pl.syzygy.domain.model.TimeType
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

/**
 * Where a cycle is at a moment: for the main list and the details screen.
 *
 * - [current]: the occurrence in progress (null before the start of a fixed cycle).
 * - [nextChange]: the next occurrence in a different phase than the current one (a "phase change").
 * - [startsAt]: the start of a fixed cycle that has not started yet (countdown), otherwise null.
 */
data class CycleStatus(
    val current: Occurrence?,
    val nextChange: Occurrence?,
    val startsAt: LocalDateTime?,
)

object CycleStatusCalculator {

    fun status(cycle: Cycle, now: LocalDateTime): CycleStatus {
        val notStarted = !TimeEngine.isActive(cycle, now)
        val changes = upcomingChanges(cycle, now, 1)
        return CycleStatus(
            current = TimeEngine.occurrenceAt(cycle, now),
            nextChange = changes.firstOrNull(),
            startsAt = cycle.start?.takeIf { notStarted },
        )
    }

    /**
     * The next [count] phase changes after [now]: occurrences whose phase differs from the one before them.
     * Before the start of a fixed cycle, the first occurrence counts as a change.
     */
    fun upcomingChanges(cycle: Cycle, now: LocalDateTime, count: Int): List<Occurrence> {
        val period = TimeEngine.maxPeriodMinutes(cycle) ?: return emptyList()
        val result = mutableListOf<Occurrence>()
        var windowStart = now
        var previousPhase: String? = TimeEngine.occurrenceAt(cycle, now)?.phaseId
        // Look ahead period by period; stop after a few periods (a single-phase cycle never changes).
        repeat(MAX_PERIODS_AHEAD) {
            val fixedStart = cycle.start?.takeIf { cycle.timeType == TimeType.FIXED }
            val from = if (fixedStart != null) maxOf(windowStart, fixedStart) else windowStart
            val to = from.plusMinutes(period)
            for (occurrence in TimeEngine.occurrences(cycle, from, to)) {
                if (occurrence.start <= now || occurrence.start < windowStart) continue
                if (occurrence.phaseId != previousPhase) {
                    result += occurrence
                    if (result.size == count) return result
                }
                previousPhase = occurrence.phaseId
            }
            windowStart = to
        }
        return result
    }

    /**
     * The period containing [now]: the current calendar period, or the current period of a fixed cycle.
     * Before the start of a fixed cycle: its first period.
     */
    fun periodAt(cycle: Cycle, now: LocalDateTime): TimeInterval? = when (cycle.timeType) {
        TimeType.CALENDAR -> cycle.calendarUnit?.let { unit ->
            val start = TimeEngine.periodStart(unit, now.toLocalDate())
            TimeInterval(start, TimeEngine.nextPeriodStart(unit, start))
        }
        TimeType.FIXED -> {
            val start = cycle.start
            val length = cycle.lengthMin?.takeIf { it > 0 }
            if (start == null || length == null) {
                null
            } else {
                val index = if (now <= start) 0L else ChronoUnit.MINUTES.between(start, now) / length
                val periodStart = start.plusMinutes(index * length)
                TimeInterval(periodStart, periodStart.plusMinutes(length))
            }
        }
    }

    private const val MAX_PERIODS_AHEAD = 3
}
