package pl.syzygy.data.db

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import pl.syzygy.data.db.dao.CalendarEntryDao
import pl.syzygy.data.db.entity.CalendarEntryEntity

/**
 * Separate database for calendar event mappings. Kept in its own file so Auto Backup
 * can exclude it (event ids are only valid on this phone).
 */
@Database(
    entities = [CalendarEntryEntity::class],
    version = 1,
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class CalendarDatabase : RoomDatabase() {
    abstract fun calendarEntryDao(): CalendarEntryDao

    companion object {
        const val FILE_NAME = "calendar.db"
    }
}
