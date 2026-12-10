package pl.syzygy.domain.search

import pl.syzygy.domain.model.Cycle
import pl.syzygy.domain.model.TimeInterval
import pl.syzygy.domain.time.TimeEngine
import java.time.LocalDate
import java.time.LocalDateTime

/** A cycle found in the searched phase. */
data class PhaseSearchResult(
    val cycle: Cycle,
    /**
     * When the cycle is in the phase within the searched range: whole stays in the phase (back-to-back segments
     * merged, also those outside the range), not clipped to the range.
     */
    val intervals: List<TimeInterval>,
    /** The next entry into the phase after the start of the searched range, or null. */
    val nextEntry: LocalDateTime?,
    /** Every segment of the cycle is in this phase, so (once started) the cycle never leaves it. */
    val alwaysInPhase: Boolean = false,
)

/**
 * Search: which cycles are in a phase now, on a given day or in a date range.
 * "Now" is the range [now, now + 1 min). Archived cycles are skipped; muted cycles are included,
 * because muting only affects notifications.
 */
object PhaseSearch {

    fun search(cycles: List<Cycle>, phaseId: String, from: LocalDateTime, to: LocalDateTime): List<PhaseSearchResult> =
        cycles
            .filter { !it.archived }
            .mapNotNull { cycle ->
                // Look one period further on both sides, so a stay that crosses the range edge is shown whole.
                // A stay in one phase is shorter than a period unless the whole cycle is in this phase.
                val margin = TimeEngine.maxPeriodMinutes(cycle) ?: 0
                val intervals = TimeEngine
                    .phaseIntervals(cycle, phaseId, from.minusMinutes(margin), to.plusMinutes(margin))
                    .filter { it.start < to && it.end > from }
                if (intervals.isEmpty()) {
                    null
                } else {
                    PhaseSearchResult(
                        cycle = cycle,
                        intervals = intervals,
                        nextEntry = TimeEngine.nextEntry(cycle, phaseId, from),
                        alwaysInPhase = cycle.segments.all { it.phaseId == phaseId },
                    )
                }
            }
            .sortedWith(compareBy<PhaseSearchResult> { it.intervals.first().start }.thenBy { it.cycle.sortOrder })

    /**
     * How many cycles are in each phase at [now] (for the Phases tab). Same rules as the search:
     * archived cycles are skipped, muted ones count.
     */
    fun countsAt(cycles: List<Cycle>, now: LocalDateTime): Map<String, Int> =
        cycles
            .filter { !it.archived }
            .mapNotNull { TimeEngine.occurrenceAt(it, now)?.phaseId }
            .groupingBy { it }
            .eachCount()

    /** The whole local day [date 0:00, next day 0:00). */
    fun dayRange(date: LocalDate): Pair<LocalDateTime, LocalDateTime> =
        date.atStartOfDay() to date.plusDays(1).atStartOfDay()
}
