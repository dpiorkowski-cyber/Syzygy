package pl.syzygy.domain.model

import java.time.LocalDateTime

/**
 * One overlap episode: from [start] to [end] at least the phase's threshold of cycles
 * is in phase [phaseId] at the same time.
 *
 * [slices] show who takes part and when: a new slice begins whenever a cycle joins or leaves
 * while the episode lasts (used to update the same notification instead of sending a new one).
 */
data class Overlap(
    val phaseId: String,
    val start: LocalDateTime,
    val end: LocalDateTime,
    val slices: List<OverlapSlice>,
    /** The episode had already started before the queried range; [start] is the range start. */
    val startsBeforeRange: Boolean = false,
    /** The episode lasts past the queried range; [end] is the range end. */
    val endsAfterRange: Boolean = false,
) {
    /** All cycles that took part in the episode. */
    val cycleIds: Set<String> get() = slices.flatMapTo(linkedSetOf()) { it.cycleIds }

    /** The highest number of cycles in the phase at the same time. */
    val maxCycleCount: Int get() = slices.maxOf { it.cycleIds.size }
}

/** Part of an [Overlap] with a constant set of cycles. */
data class OverlapSlice(
    val start: LocalDateTime,
    val end: LocalDateTime,
    val cycleIds: Set<String>,
)
