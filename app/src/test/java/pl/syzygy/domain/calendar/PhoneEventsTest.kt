package pl.syzygy.domain.calendar

import org.junit.Assert.assertEquals
import org.junit.Test
import pl.syzygy.domain.WARSAW
import pl.syzygy.domain.at
import java.time.ZoneOffset

class PhoneEventsTest {

    private val now = at(2026, 12, 10, 12)

    private fun event(id: Long, title: String, start: java.time.LocalDateTime, calendar: String = "Domowy") =
        PhoneEvent(id, title, start, allDay = false, calendarName = calendar)

    @Test
    fun `timed event is read in the phone zone`() {
        // 2026-03-29 07:00 UTC is 09:00 in Warsaw (summer time from 02:00 that day).
        val millis = at(2026, 3, 29, 7).toInstant(ZoneOffset.UTC).toEpochMilli()
        assertEquals(at(2026, 3, 29, 9), PhoneEvents.localStart(millis, allDay = false, zone = WARSAW))
    }

    @Test
    fun `all-day event starts at midnight of its own day, whatever the zone`() {
        val millis = at(2026, 12, 24).toInstant(ZoneOffset.UTC).toEpochMilli()
        assertEquals(at(2026, 12, 24), PhoneEvents.localStart(millis, allDay = true, zone = WARSAW))
        assertEquals(at(2026, 12, 24), PhoneEvents.localStart(millis, allDay = true, zone = java.time.ZoneId.of("America/New_York")))
    }

    @Test
    fun `search ignores case, nearest first`() {
        val events = listOf(
            event(1, "Trening siłowy", now.plusDays(10)),
            event(2, "Dentysta", now.plusDays(1)),
            event(3, "trening biegowy", now.minusDays(2)),
            event(4, "Trening", now.plusHours(3)),
        )
        assertEquals(listOf(4L, 3L, 1L), PhoneEvents.search(events, " TRENING ", now).map { it.id })
        assertEquals(listOf(4L, 2L, 3L, 1L), PhoneEvents.search(events, "", now).map { it.id })
    }

    @Test
    fun `the same event in two calendars is shown once`() {
        val events = listOf(
            event(1, "Start", now.plusDays(1), "Domowy"),
            event(2, "start", now.plusDays(1), "Praca"),
            event(3, "Start", now.plusDays(2), "Praca"),
        )
        assertEquals(listOf(1L, 3L), PhoneEvents.search(events, "", now).map { it.id })
    }
}
