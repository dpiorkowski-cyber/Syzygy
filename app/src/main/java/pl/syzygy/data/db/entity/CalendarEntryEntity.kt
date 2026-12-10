package pl.syzygy.data.db.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import java.time.LocalDateTime

/**
 * Mapping of one segment occurrence to an event in the phone's calendar ("WpisKalendarza" in SPEC.md).
 *
 * Lives in a separate database file ([pl.syzygy.data.db.CalendarDatabase]) so Auto Backup can exclude it:
 * event ids do not carry over between phones. Because of that there is no foreign key to [SegmentEntity];
 * the calendar sync removes entries of deleted segments itself.
 */
@Entity(tableName = "calendar_entry", primaryKeys = ["segment_id", "occurrence_start"])
data class CalendarEntryEntity(
    @ColumnInfo(name = "segment_id") val segmentId: String,
    @ColumnInfo(name = "occurrence_start") val occurrenceStart: LocalDateTime,
    @ColumnInfo(name = "event_id") val eventId: Long,
)
