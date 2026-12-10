package pl.syzygy.domain.widget

import pl.syzygy.domain.combination.CombinationEngine
import pl.syzygy.domain.model.Combination
import pl.syzygy.domain.model.Cycle
import pl.syzygy.domain.model.Phase
import pl.syzygy.domain.time.CycleStatus
import pl.syzygy.domain.time.CycleStatusCalculator
import pl.syzygy.domain.time.OverlapDetector
import java.time.LocalDateTime

/** A phase with at least its threshold of cycles in it right now (the same as the "Teraz" bar). */
data class WidgetOverlap(val phaseId: String, val cycleCount: Int)

/** A combination whose window is open right now, until [until]. */
data class WidgetCombination(val combinationId: String, val until: LocalDateTime)

data class WidgetRow(val cycle: Cycle, val status: CycleStatus)

/**
 * What the home screen widget shows at one moment (SPEC.md "Widżet").
 *
 * [nextRefresh]: the nearest moment something shown changes (a phase change or the start of any active
 * cycle). Overlaps and combination windows also begin and end only at such moments.
 */
data class WidgetSnapshot(
    val overlaps: List<WidgetOverlap>,
    val combinations: List<WidgetCombination>,
    val rows: List<WidgetRow>,
    val hiddenCycles: Int,
    val nextRefresh: LocalDateTime?,
)

object WidgetPlanner {

    const val MAX_ROWS = 4

    /** [cycles]: the active (not archived) cycles in list order. */
    fun build(
        cycles: List<Cycle>,
        phases: List<Phase>,
        combinations: List<Combination>,
        now: LocalDateTime,
        maxRows: Int = MAX_ROWS,
    ): WidgetSnapshot {
        val active = cycles.filter { !it.archived }
        val byId = active.associateBy { it.id }
        val statuses = active.associateWith { CycleStatusCalculator.status(it, now) }
        val overlaps = OverlapDetector.activeAt(active, phases, now).map { overlap ->
            WidgetOverlap(overlap.phaseId, overlap.slices.last().cycleIds.size)
        }
        val openCombinations = combinations
            .filter { CombinationEngine.problem(it, byId) == null }
            .mapNotNull { combination ->
                CombinationEngine.windowAt(combination, byId, now)?.let { WidgetCombination(combination.id, it.end) }
            }
        val nextRefresh = statuses.values
            .mapNotNull { status -> status.startsAt ?: status.nextChange?.start }
            .filter { it > now }
            .minOrNull()
        return WidgetSnapshot(
            overlaps = overlaps,
            combinations = openCombinations,
            rows = active.take(maxRows).map { WidgetRow(it, statuses.getValue(it)) },
            hiddenCycles = (active.size - maxRows).coerceAtLeast(0),
            nextRefresh = nextRefresh,
        )
    }
}
