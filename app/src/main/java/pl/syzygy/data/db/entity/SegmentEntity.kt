package pl.syzygy.data.db.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Segment of a cycle ("Odcinek" in SPEC.md). Phases hang on segments, so one cycle
 * can contain the same phase several times.
 *
 * Deleting a cycle deletes its segments. Deleting a phase used by a segment is blocked
 * (RESTRICT) until the user picks a replacement phase.
 */
@Entity(
    tableName = "segment",
    foreignKeys = [
        ForeignKey(
            entity = CycleEntity::class,
            parentColumns = ["id"],
            childColumns = ["cycle_id"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = PhaseEntity::class,
            parentColumns = ["id"],
            childColumns = ["phase_id"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [Index("cycle_id"), Index("phase_id")],
)
data class SegmentEntity(
    /** UUID, stable across JSON export and import. */
    @PrimaryKey val id: String,
    @ColumnInfo(name = "cycle_id") val cycleId: String,
    @ColumnInfo(name = "phase_id") val phaseId: String,
    @ColumnInfo(name = "sort_order") val sortOrder: Int,
    @ColumnInfo(name = "duration_min") val durationMin: Long,
    /** Boundaries at midnight, length in whole days. */
    @ColumnInfo(name = "all_day") val allDay: Boolean = false,
    /** Fills the rest of the cycle. At most one per cycle, always the last one in a calendar cycle. */
    @ColumnInfo(name = "fills_rest") val fillsRest: Boolean = false,
)
