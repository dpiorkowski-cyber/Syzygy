package pl.syzygy.data.db.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import pl.syzygy.domain.model.CalendarUnit
import pl.syzygy.domain.model.TimeType
import java.time.LocalDateTime

/**
 * Cycle ("Cykl" in SPEC.md).
 *
 * For [TimeType.FIXED] only [lengthMin] and [start] matter, for [TimeType.CALENDAR] only [calendarUnit].
 */
@Entity(tableName = "cycle")
data class CycleEntity(
    /** UUID, stable across JSON export and import. */
    @PrimaryKey val id: String,
    val name: String,
    @ColumnInfo(name = "time_type") val timeType: TimeType,
    @ColumnInfo(name = "calendar_unit") val calendarUnit: CalendarUnit? = null,
    @ColumnInfo(name = "length_min") val lengthMin: Long? = null,
    val start: LocalDateTime? = null,
    /** Off = the cycle is muted for both phase entries and overlaps. */
    @ColumnInfo(name = "notifications_enabled") val notificationsEnabled: Boolean = true,
    @ColumnInfo(name = "sort_order") val sortOrder: Int = 0,
    val archived: Boolean = false,
)
