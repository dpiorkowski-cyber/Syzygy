package pl.syzygy.data.db

import androidx.room.TypeConverter
import java.time.LocalDateTime

/**
 * Room converters. Local date-times are stored as ISO-8601 text without a zone
 * (e.g. "2026-03-29T08:00"), because the time engine works on local time.
 */
class Converters {
    @TypeConverter
    fun localDateTimeToString(value: LocalDateTime?): String? = value?.toString()

    @TypeConverter
    fun stringToLocalDateTime(value: String?): LocalDateTime? = value?.let(LocalDateTime::parse)
}
