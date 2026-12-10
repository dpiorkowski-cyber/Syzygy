package pl.syzygy.data.repository

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import pl.syzygy.data.db.CalendarDatabase
import pl.syzygy.data.db.SyzygyDatabase

/** Fresh in-memory databases for Robolectric tests (same schema and foreign keys as on the phone). */
fun inMemorySyzygyDb(): SyzygyDatabase =
    Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), SyzygyDatabase::class.java)
        .allowMainThreadQueries()
        .build()

fun inMemoryCalendarDb(): CalendarDatabase =
    Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), CalendarDatabase::class.java)
        .allowMainThreadQueries()
        .build()
