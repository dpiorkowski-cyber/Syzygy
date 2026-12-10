package pl.syzygy.data.db.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import pl.syzygy.data.db.entity.CalendarEntryEntity

@Dao
interface CalendarEntryDao {
    @Query("SELECT * FROM calendar_entry")
    suspend fun getAll(): List<CalendarEntryEntity>

    @Upsert
    suspend fun upsertAll(entries: List<CalendarEntryEntity>)

    @Query("DELETE FROM calendar_entry WHERE segment_id = :segmentId AND occurrence_start = :occurrenceStart")
    suspend fun delete(segmentId: String, occurrenceStart: java.time.LocalDateTime)

    @Query("DELETE FROM calendar_entry WHERE segment_id = :segmentId")
    suspend fun deleteForSegment(segmentId: String)

    @Query("DELETE FROM calendar_entry")
    suspend fun deleteAll()
}
