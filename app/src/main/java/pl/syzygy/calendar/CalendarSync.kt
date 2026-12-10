package pl.syzygy.calendar

import android.Manifest
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.CalendarContract
import androidx.core.content.ContextCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import pl.syzygy.data.db.dao.CalendarEntryDao
import pl.syzygy.data.db.entity.CalendarEntryEntity
import pl.syzygy.data.repository.CycleRepository
import pl.syzygy.data.repository.PhaseRepository
import pl.syzygy.data.settings.SettingsRepository
import pl.syzygy.domain.calendar.CalendarEntry
import pl.syzygy.domain.calendar.CalendarEventSpec
import pl.syzygy.domain.calendar.CalendarPlanner
import pl.syzygy.domain.model.Cycle
import pl.syzygy.domain.model.Phase
import pl.syzygy.domain.time.localNow
import pl.syzygy.domain.time.toInstantIn
import java.time.Clock
import java.time.ZoneOffset
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The local "Syzygy" calendar (SPEC.md "Eksport do kalendarza"). It is created on the phone only and does not
 * sync with any account. Events are matched to segment occurrences through [CalendarEntryDao].
 */
@Singleton
class CalendarSync @Inject constructor(
    @ApplicationContext private val context: Context,
    private val cycleRepository: CycleRepository,
    private val phaseRepository: PhaseRepository,
    private val settingsRepository: SettingsRepository,
    private val entryDao: CalendarEntryDao,
    private val clock: Clock,
) {
    private val resolver get() = context.contentResolver
    private val mutex = Mutex()

    fun hasPermission(): Boolean = PERMISSIONS.all {
        ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
    }

    /** Turns the export on: creates the calendar (or finds it) and fills it. */
    suspend fun enable() = mutex.withLock {
        withContext(Dispatchers.IO) {
            if (!hasPermission()) return@withContext
            val id = findCalendar() ?: createCalendar()
            entryDao.deleteAll()
            settingsRepository.setCalendarId(id)
            syncLocked(id)
        }
    }

    /** Turns the export off: deletes the whole calendar with its events. */
    suspend fun disable() = mutex.withLock {
        withContext(Dispatchers.IO) {
            if (hasPermission()) {
                findCalendar()?.let { id ->
                    resolver.delete(asSyncAdapter(ContentUris.withAppendedId(CalendarContract.Calendars.CONTENT_URI, id)), null, null)
                }
            }
            entryDao.deleteAll()
            settingsRepository.setCalendarId(null)
        }
    }

    /** Brings the calendar in line with the cycles. Does nothing when the export is off or permission is missing. */
    suspend fun sync() = mutex.withLock {
        withContext(Dispatchers.IO) {
            val stored = settingsRepository.settings.first().calendarId ?: return@withContext
            if (!hasPermission()) return@withContext
            // The user may have deleted the calendar in another app: create it again from scratch.
            val id = if (calendarExists(stored)) {
                stored
            } else {
                entryDao.deleteAll()
                (findCalendar() ?: createCalendar()).also { settingsRepository.setCalendarId(it) }
            }
            syncLocked(id)
        }
    }

    private suspend fun syncLocked(calendarId: Long) {
        val cycles = cycleRepository.observeActiveCycles().first()
        val phases = phaseRepository.observePhases().first().associateBy { it.id }
        val horizon = settingsRepository.settings.first().calendarHorizonWeeks
        val today = clock.localNow().toLocalDate()
        val planned = CalendarPlanner.plan(cycles, today, horizon)
        val existing = entryDao.getAll().map { CalendarEntry(it.segmentId, it.occurrenceStart, it.eventId) }
        val segmentIds = cycles.flatMapTo(hashSetOf()) { cycle -> cycle.segments.map { it.id } }
        val diff = CalendarPlanner.diff(existing, planned, segmentIds, today)
        val cyclesById = cycles.associateBy { it.id }

        diff.delete.forEach { entry ->
            resolver.delete(eventUri(entry.eventId), null, null)
            entryDao.delete(entry.segmentId, entry.occurrenceStart)
        }
        diff.update.forEach { (entry, spec) ->
            val updated = resolver.update(eventUri(entry.eventId), values(calendarId, spec, phases, cyclesById), null, null)
            // The event was removed by hand: write it again.
            if (updated == 0) insert(calendarId, spec, phases, cyclesById)
        }
        diff.insert.forEach { insert(calendarId, it, phases, cyclesById) }
    }

    private suspend fun insert(calendarId: Long, spec: CalendarEventSpec, phases: Map<String, Phase>, cycles: Map<String, Cycle>) {
        val uri = resolver.insert(asSyncAdapter(CalendarContract.Events.CONTENT_URI), values(calendarId, spec, phases, cycles))
            ?: return
        entryDao.upsertAll(listOf(CalendarEntryEntity(spec.segmentId, spec.occurrenceStart, ContentUris.parseId(uri))))
    }

    private fun values(calendarId: Long, spec: CalendarEventSpec, phases: Map<String, Phase>, cycles: Map<String, Cycle>) =
        ContentValues().apply {
            val phase = phases[spec.phaseId]
            put(CalendarContract.Events.CALENDAR_ID, calendarId)
            put(CalendarContract.Events.TITLE, CalendarPlanner.title(phase, cycles[spec.cycleId]))
            phase?.let { put(CalendarContract.Events.EVENT_COLOR, it.color) }
            if (spec.allDay) {
                // All-day events are stored at UTC midnight (CalendarContract rule).
                put(CalendarContract.Events.ALL_DAY, 1)
                put(CalendarContract.Events.EVENT_TIMEZONE, "UTC")
                put(CalendarContract.Events.DTSTART, spec.start.toLocalDate().atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli())
                put(CalendarContract.Events.DTEND, spec.end.toLocalDate().atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli())
            } else {
                put(CalendarContract.Events.ALL_DAY, 0)
                put(CalendarContract.Events.EVENT_TIMEZONE, clock.zone.id)
                put(CalendarContract.Events.DTSTART, spec.start.toInstantIn(clock.zone).toEpochMilli())
                put(CalendarContract.Events.DTEND, spec.end.toInstantIn(clock.zone).toEpochMilli())
            }
        }

    private fun findCalendar(): Long? = resolver.query(
        CalendarContract.Calendars.CONTENT_URI,
        arrayOf(CalendarContract.Calendars._ID),
        "${CalendarContract.Calendars.ACCOUNT_NAME} = ? AND ${CalendarContract.Calendars.ACCOUNT_TYPE} = ?",
        arrayOf(ACCOUNT_NAME, CalendarContract.ACCOUNT_TYPE_LOCAL),
        null,
    )?.use { if (it.moveToFirst()) it.getLong(0) else null }

    /**
     * Checks that [id] is still our own calendar. After Auto Backup restores the settings on another phone,
     * the stored id may belong to a different calendar there (SPEC.md: the export is then built again).
     */
    private fun calendarExists(id: Long): Boolean = resolver.query(
        CalendarContract.Calendars.CONTENT_URI,
        arrayOf(CalendarContract.Calendars._ID),
        "${CalendarContract.Calendars._ID} = ? AND ${CalendarContract.Calendars.ACCOUNT_NAME} = ? AND " +
            "${CalendarContract.Calendars.ACCOUNT_TYPE} = ?",
        arrayOf(id.toString(), ACCOUNT_NAME, CalendarContract.ACCOUNT_TYPE_LOCAL),
        null,
    )?.use { it.count > 0 } ?: false

    private fun createCalendar(): Long {
        val values = ContentValues().apply {
            put(CalendarContract.Calendars.ACCOUNT_NAME, ACCOUNT_NAME)
            put(CalendarContract.Calendars.ACCOUNT_TYPE, CalendarContract.ACCOUNT_TYPE_LOCAL)
            put(CalendarContract.Calendars.NAME, ACCOUNT_NAME)
            put(CalendarContract.Calendars.CALENDAR_DISPLAY_NAME, ACCOUNT_NAME)
            put(CalendarContract.Calendars.CALENDAR_COLOR, CALENDAR_COLOR)
            put(CalendarContract.Calendars.CALENDAR_ACCESS_LEVEL, CalendarContract.Calendars.CAL_ACCESS_OWNER)
            put(CalendarContract.Calendars.OWNER_ACCOUNT, ACCOUNT_NAME)
            put(CalendarContract.Calendars.VISIBLE, 1)
            put(CalendarContract.Calendars.SYNC_EVENTS, 1)
            put(CalendarContract.Calendars.CALENDAR_TIME_ZONE, clock.zone.id)
        }
        val uri = resolver.insert(asSyncAdapter(CalendarContract.Calendars.CONTENT_URI), values)
            ?: error("Calendar provider refused to create the calendar")
        return ContentUris.parseId(uri)
    }

    private fun eventUri(eventId: Long) =
        asSyncAdapter(ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, eventId))

    /** A local calendar is owned by the app, which acts as its "sync adapter". */
    private fun asSyncAdapter(uri: Uri): Uri = uri.buildUpon()
        .appendQueryParameter(CalendarContract.CALLER_IS_SYNCADAPTER, "true")
        .appendQueryParameter(CalendarContract.Calendars.ACCOUNT_NAME, ACCOUNT_NAME)
        .appendQueryParameter(CalendarContract.Calendars.ACCOUNT_TYPE, CalendarContract.ACCOUNT_TYPE_LOCAL)
        .build()

    companion object {
        val PERMISSIONS = arrayOf(Manifest.permission.READ_CALENDAR, Manifest.permission.WRITE_CALENDAR)
        private const val ACCOUNT_NAME = "Syzygy"
        private const val CALENDAR_COLOR = 0xFF5C6BC0.toInt()
    }
}
