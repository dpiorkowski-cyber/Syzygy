package pl.syzygy.domain.search

import pl.syzygy.domain.model.Cycle
import pl.syzygy.domain.model.TimeInterval
import pl.syzygy.domain.time.TimeEngine
import java.time.LocalDate
import java.time.LocalDateTime

/** A cycle found in the searched phase. */
data class PhaseSearchResult(
    val cycle: Cycle,
    /** When the cycle is in the phase within the searched range (merged, not clipped). */
    val intervals: List<TimeInterval>,
    /** The next entry into the phase after the start of the searched range, or null. */
    val nextEntry: LocalDateTime?,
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
                val intervals = TimeEngine.phaseIntervals(cycle, phaseId, from, to)
                if (intervals.isEmpty()) {
                    null
                } else {
                    PhaseSearchResult(cycle, intervals, TimeEngine.nextEntry(cycle, phaseId, from))
                }
            }
            .sortedWith(compareBy<PhaseSearchResult> { it.intervals.first().start }.thenBy { it.cycle.sortOrder })

    /** The whole local day [date 0:00, next day 0:00). */
    fun dayRange(date: LocalDate): Pair<LocalDateTime, LocalDateTime> =
        date.atStartOfDay() to date.plusDays(1).atStartOfDay()
}
