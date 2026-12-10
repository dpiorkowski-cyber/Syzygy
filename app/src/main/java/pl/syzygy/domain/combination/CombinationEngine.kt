package pl.syzygy.domain.combination

import pl.syzygy.domain.model.Combination
import pl.syzygy.domain.model.Cycle
import pl.syzygy.domain.model.TimeInterval
import pl.syzygy.domain.time.TimeEngine
import java.time.LocalDateTime

/** Why a combination has no windows. */
enum class CombinationProblem {
    /** Fewer than 2 conditions (e.g. a cycle was deleted). */
    TOO_FEW_CONDITIONS,

    /** Two conditions about the same cycle: a cycle is in one phase at a time. */
    SAME_CYCLE_TWICE,

    /** A condition points to a cycle that no longer exists. */
    MISSING_CYCLE,

    /** A cycle of the combination is archived. */
    ARCHIVED_CYCLE,

    /** A cycle has no segment in the condition's phase. */
    PHASE_NOT_IN_CYCLE,
}

/**
 * Combination windows (SPEC.md "Kombinacje"): the common part of the phase intervals of all conditions.
 * Muted cycles count (muting only affects notifications), like in the phase search.
 */
object CombinationEngine {

    /** How far [nextWindow] looks ahead. */
    const val NEXT_WINDOW_SEARCH_DAYS = 400L

    private const val NEXT_WINDOW_CHUNK_DAYS = 31L

    /** Null when the combination can have windows, otherwise the first problem found. */
    fun problem(combination: Combination, cycles: Map<String, Cycle>): CombinationProblem? {
        val conditions = combination.conditions
        if (conditions.size < Combination.MIN_CONDITIONS) return CombinationProblem.TOO_FEW_CONDITIONS
        if (conditions.map { it.cycleId }.toSet().size != conditions.size) return CombinationProblem.SAME_CYCLE_TWICE
        for (condition in conditions) {
            val cycle = cycles[condition.cycleId] ?: return CombinationProblem.MISSING_CYCLE
            if (cycle.archived) return CombinationProblem.ARCHIVED_CYCLE
            if (cycle.segments.none { it.phaseId == condition.phaseId }) return CombinationProblem.PHASE_NOT_IN_CYCLE
        }
        return null
    }

    /**
     * Windows that intersect [from, to), sorted. Each window is shown whole (not clipped to the range):
     * every condition is looked up one period further on both sides.
     */
    fun windows(combination: Combination, cycles: Map<String, Cycle>, from: LocalDateTime, to: LocalDateTime): List<TimeInterval> {
        if (to <= from || problem(combination, cycles) != null) return emptyList()
        val involved = combination.conditions.map { cycles.getValue(it.cycleId) }
        val margin = involved.maxOf { TimeEngine.maxPeriodMinutes(it) ?: 0 }
        val lookFrom = from.minusMinutes(margin)
        val lookTo = to.plusMinutes(margin)
        val perCondition = combination.conditions.map { condition ->
            TimeEngine.phaseIntervals(cycles.getValue(condition.cycleId), condition.phaseId, lookFrom, lookTo)
                .map { TimeInterval(maxOf(it.start, lookFrom), minOf(it.end, lookTo)) }
        }
        return perCondition
            .reduce(::intersect)
            .filter { it.start < to && it.end > from }
    }

    /** The window in progress at [time], or null. */
    fun windowAt(combination: Combination, cycles: Map<String, Cycle>, time: LocalDateTime): TimeInterval? =
        windows(combination, cycles, time, time.plusMinutes(1)).firstOrNull { time in it }

    /** The first window starting strictly after [after], looking at most [NEXT_WINDOW_SEARCH_DAYS] ahead. */
    fun nextWindow(combination: Combination, cycles: Map<String, Cycle>, after: LocalDateTime): TimeInterval? {
        if (problem(combination, cycles) != null) return null
        val limit = after.plusDays(NEXT_WINDOW_SEARCH_DAYS)
        var chunkStart = after
        while (chunkStart < limit) {
            val chunkEnd = minOf(chunkStart.plusDays(NEXT_WINDOW_CHUNK_DAYS), limit)
            windows(combination, cycles, chunkStart, chunkEnd).firstOrNull { it.start > after }?.let { return it }
            chunkStart = chunkEnd
        }
        return null
    }

    /** Common part of two sorted lists of non-overlapping intervals. */
    internal fun intersect(a: List<TimeInterval>, b: List<TimeInterval>): List<TimeInterval> {
        val result = mutableListOf<TimeInterval>()
        var i = 0
        var j = 0
        while (i < a.size && j < b.size) {
            val start = maxOf(a[i].start, b[j].start)
            val end = minOf(a[i].end, b[j].end)
            if (start < end) result += TimeInterval(start, end)
            if (a[i].end <= b[j].end) i++ else j++
        }
        return result
    }
}
