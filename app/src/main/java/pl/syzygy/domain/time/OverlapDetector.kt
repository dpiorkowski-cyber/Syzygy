package pl.syzygy.domain.time

import pl.syzygy.domain.model.Cycle
import pl.syzygy.domain.model.Overlap
import pl.syzygy.domain.model.OverlapSlice
import pl.syzygy.domain.model.Phase
import java.time.LocalDateTime

/**
 * Finds overlaps with a sweep line over the occurrences of all cycles: for every phase it counts how many
 * different cycles are in that phase at the same time. An overlap lasts while the count is at least the
 * phase's threshold.
 *
 * Muted cycles (notifications off) and archived cycles do not count. A cycle with the same phase in two
 * back-to-back segments counts once.
 */
object OverlapDetector {

    /** Overlap episodes intersecting [from, to), clipped to that range, sorted by start. */
    fun detect(cycles: List<Cycle>, phases: List<Phase>, from: LocalDateTime, to: LocalDateTime): List<Overlap> {
        if (to <= from) return emptyList()
        val thresholds = phases.associate { it.id to it.overlapThreshold.coerceAtLeast(1) }

        // Sweep a slightly wider range, so we can tell whether an episode started before `from`
        // or lasts after `to`, then clip.
        val sweepFrom = from.minusMinutes(1)
        val sweepTo = to.plusMinutes(1)

        val events = sortedMapOf<LocalDateTime, MutableList<Event>>()
        for (cycle in cycles) {
            if (!cycle.notificationsEnabled || cycle.archived) continue
            for (occurrence in TimeEngine.occurrences(cycle, sweepFrom, sweepTo)) {
                if (occurrence.phaseId !in thresholds) continue
                val start = maxOf(occurrence.start, sweepFrom)
                val end = minOf(occurrence.end, sweepTo)
                if (start >= end) continue
                events.getOrPut(start) { mutableListOf() } += Event(occurrence.phaseId, cycle.id, +1)
                events.getOrPut(end) { mutableListOf() } += Event(occurrence.phaseId, cycle.id, -1)
            }
        }

        // phaseId -> (cycleId -> number of active occurrences)
        val active = mutableMapOf<String, MutableMap<String, Int>>()
        val open = mutableMapOf<String, EpisodeBuilder>()
        val episodes = mutableListOf<Overlap>()

        // All events at the same moment are applied together, so a cycle moving between two segments
        // of the same phase does not break the episode.
        for ((time, timeEvents) in events) {
            val affected = linkedSetOf<String>()
            for (event in timeEvents) {
                val counts = active.getOrPut(event.phaseId) { mutableMapOf() }
                val count = (counts[event.cycleId] ?: 0) + event.delta
                if (count > 0) counts[event.cycleId] = count else counts.remove(event.cycleId)
                affected += event.phaseId
            }
            for (phaseId in affected) {
                val members = active[phaseId].orEmpty().keys.toSet()
                val builder = open[phaseId]
                if (members.size >= thresholds.getValue(phaseId)) {
                    if (builder == null) {
                        open[phaseId] = EpisodeBuilder(phaseId, time, members)
                    } else if (members != builder.members) {
                        builder.closeSlice(time)
                        builder.sliceStart = time
                        builder.members = members
                    }
                } else if (builder != null) {
                    builder.closeSlice(time)
                    episodes += builder.build(time)
                    open.remove(phaseId)
                }
            }
        }
        open.values.forEach { builder ->
            builder.closeSlice(sweepTo)
            episodes += builder.build(sweepTo)
        }

        return episodes
            .mapNotNull { clip(it, from, to) }
            .sortedWith(compareBy<Overlap> { it.start }.thenBy { it.phaseId })
    }

    /** Overlaps in progress at [time]. */
    fun activeAt(cycles: List<Cycle>, phases: List<Phase>, time: LocalDateTime): List<Overlap> =
        detect(cycles, phases, time, time.plusMinutes(1)).filter { time >= it.start && time < it.end }

    private fun clip(overlap: Overlap, from: LocalDateTime, to: LocalDateTime): Overlap? {
        if (overlap.end <= from || overlap.start >= to) return null
        val slices = overlap.slices
            .filter { it.end > from && it.start < to }
            .map { it.copy(start = maxOf(it.start, from), end = minOf(it.end, to)) }
        return overlap.copy(
            start = maxOf(overlap.start, from),
            end = minOf(overlap.end, to),
            slices = slices,
            startsBeforeRange = overlap.start < from,
            endsAfterRange = overlap.end > to,
        )
    }

    private data class Event(val phaseId: String, val cycleId: String, val delta: Int)

    private class EpisodeBuilder(val phaseId: String, val start: LocalDateTime, var members: Set<String>) {
        var sliceStart: LocalDateTime = start
        private val slices = mutableListOf<OverlapSlice>()

        fun closeSlice(time: LocalDateTime) {
            if (time > sliceStart) slices += OverlapSlice(sliceStart, time, members)
        }

        fun build(end: LocalDateTime) = Overlap(phaseId, start, end, slices.toList())
    }
}
