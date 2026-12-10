package pl.syzygy.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.room.Room
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import pl.syzygy.data.db.CalendarDatabase
import pl.syzygy.data.db.Migrations
import pl.syzygy.data.db.SyzygyDatabase
import pl.syzygy.data.db.dao.CalendarEntryDao
import pl.syzygy.data.db.dao.CycleDao
import pl.syzygy.data.db.dao.PhaseDao
import pl.syzygy.data.db.dao.SegmentDao
import pl.syzygy.data.settings.SettingsRepository
import pl.syzygy.domain.time.DeviceClock
import java.time.Clock
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {
    /** The only source of "now" in the app. Follows the phone's current time zone. */
    @Provides
    @Singleton
    fun provideClock(): Clock = DeviceClock()

    @Provides
    @Singleton
    fun provideDataStore(@ApplicationContext context: Context): DataStore<Preferences> =
        PreferenceDataStoreFactory.create {
            context.preferencesDataStoreFile(SettingsRepository.FILE_NAME)
        }

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): SyzygyDatabase =
        Room.databaseBuilder(context, SyzygyDatabase::class.java, SyzygyDatabase.FILE_NAME)
            .addMigrations(*Migrations.ALL)
            .build()

    @Provides
    @Singleton
    fun provideCalendarDatabase(@ApplicationContext context: Context): CalendarDatabase =
        Room.databaseBuilder(context, CalendarDatabase::class.java, CalendarDatabase.FILE_NAME)
            .build()

    @Provides
    fun providePhaseDao(db: SyzygyDatabase): PhaseDao = db.phaseDao()

    @Provides
    fun provideCycleDao(db: SyzygyDatabase): CycleDao = db.cycleDao()

    @Provides
    fun provideSegmentDao(db: SyzygyDatabase): SegmentDao = db.segmentDao()

    @Provides
    fun provideCalendarEntryDao(db: CalendarDatabase): CalendarEntryDao = db.calendarEntryDao()
}
