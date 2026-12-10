package pl.syzygy.calendar

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CalendarContract
import androidx.core.content.ContextCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import pl.syzygy.domain.calendar.PhoneEvent
import pl.syzygy.domain.calendar.PhoneEvents
import pl.syzygy.domain.time.localNow
import pl.syzygy.domain.time.toInstantIn
import java.time.Clock
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Reads events from the calendars on the phone (SPEC.md "Start z kalendarza"): all calendars except the app's
 * own "Syzygy", [PhoneEvents.RANGE_DAYS] days back and ahead. Recurring events come as separate instances.
 */
@Singleton
class PhoneCalendarReader @Inject constructor(
    @ApplicationContext private val context: Context,
    private val clock: Clock,
) {
    fun hasPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, PERMISSION) == PackageManager.PERMISSION_GRANTED

    suspend fun events(): List<PhoneEvent> = withContext(Dispatchers.IO) {
        if (!hasPermission()) return@withContext emptyList()
        val now = clock.localNow()
        val from = now.minusDays(PhoneEvents.RANGE_DAYS).toInstantIn(clock.zone).toEpochMilli()
        val to = now.plusDays(PhoneEvents.RANGE_DAYS).toInstantIn(clock.zone).toEpochMilli()
        val uri = CalendarContract.Instances.CONTENT_URI.buildUpon().also {
            ContentUris.appendId(it, from)
            ContentUris.appendId(it, to)
        }.build()
        val projection = arrayOf(
            CalendarContract.Instances._ID,
            CalendarContract.Instances.TITLE,
            CalendarContract.Instances.BEGIN,
            CalendarContract.Instances.ALL_DAY,
            CalendarContract.Instances.CALENDAR_DISPLAY_NAME,
        )
        // Our own calendar holds the exported segments: picking one of them as a start makes no sense.
        // Instances joins the calendar columns, so the calendar's account columns can be filtered on.
        val accountName = CalendarContract.Calendars.ACCOUNT_NAME
        val accountType = CalendarContract.Calendars.ACCOUNT_TYPE
        val selection = "($accountName IS NULL OR $accountName != ? OR $accountType != ?)"
        val args = arrayOf(OWN_ACCOUNT, CalendarContract.ACCOUNT_TYPE_LOCAL)
        try {
            context.contentResolver.query(uri, projection, selection, args, "${CalendarContract.Instances.BEGIN} ASC")
                ?.use { cursor ->
                    buildList {
                        while (cursor.moveToNext()) {
                            val allDay = cursor.getInt(3) == 1
                            add(
                                PhoneEvent(
                                    id = cursor.getLong(0),
                                    title = cursor.getString(1).orEmpty(),
                                    start = PhoneEvents.localStart(cursor.getLong(2), allDay, clock.zone),
                                    allDay = allDay,
                                    calendarName = cursor.getString(4).orEmpty(),
                                ),
                            )
                        }
                    }
                }
                .orEmpty()
        } catch (_: SecurityException) {
            emptyList()
        }
    }

    companion object {
        const val PERMISSION = Manifest.permission.READ_CALENDAR
        private const val OWN_ACCOUNT = "Syzygy"
    }
}
