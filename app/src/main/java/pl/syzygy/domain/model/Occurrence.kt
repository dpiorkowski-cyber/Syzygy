package pl.syzygy.domain.model

import java.time.LocalDateTime

/** One occurrence of a segment in time: from [start] (inclusive) to [end] (exclusive), local time. */
data class Occurrence(
    val cycleId: String,
    val segment: Segment,
    val start: LocalDateTime,
    val end: LocalDateTime,
) {
    val phaseId: String get() = segment.phaseId
}

/** Time range from [start] (inclusive) to [end] (exclusive), local time. */
data class TimeInterval(
    val start: LocalDateTime,
    val end: LocalDateTime,
) {
    operator fun contains(time: LocalDateTime): Boolean = time >= start && time < end
}
