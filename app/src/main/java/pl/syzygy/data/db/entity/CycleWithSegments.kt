package pl.syzygy.data.db.entity

import androidx.room.Embedded
import androidx.room.Relation

/** A cycle with its segments. Segments come unsorted from Room, use [sortedSegments]. */
data class CycleWithSegments(
    @Embedded val cycle: CycleEntity,
    @Relation(parentColumn = "id", entityColumn = "cycle_id")
    val segments: List<SegmentEntity>,
) {
    val sortedSegments: List<SegmentEntity> get() = segments.sortedBy { it.sortOrder }
}
