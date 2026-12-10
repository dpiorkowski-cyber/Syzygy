package pl.syzygy.data.db.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/** Phase from the shared catalog ("Faza" in SPEC.md). */
@Entity(tableName = "phase")
data class PhaseEntity(
    /** UUID, stable across JSON export and import. */
    @PrimaryKey val id: String,
    val name: String,
    /** ARGB color. */
    val color: Int,
    /** Icon key from the app's built-in icon set. */
    val icon: String,
    @ColumnInfo(name = "notify_on_entry") val notifyOnEntry: Boolean = false,
    @ColumnInfo(name = "notify_on_overlap") val notifyOnOverlap: Boolean = false,
    /** Minimum number of cycles in this phase at once to count as an overlap. */
    @ColumnInfo(name = "overlap_threshold") val overlapThreshold: Int = 2,
    /** Notification lead time in minutes. 0 = only at the moment. */
    @ColumnInfo(name = "lead_time_min") val leadTimeMin: Int = 0,
)
