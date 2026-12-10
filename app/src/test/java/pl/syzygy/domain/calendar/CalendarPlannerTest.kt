package pl.syzygy.domain.calendar

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import pl.syzygy.domain.DAY
import pl.syzygy.domain.HOUR
import pl.syzygy.domain.at
import pl.syzygy.domain.fixed
import pl.syzygy.domain.model.Cycle
import pl.syzygy.domain.phase
import pl.syzygy.domain.rest
import pl.syzygy.domain.seg

class CalendarPlannerTest {

    private val today = at(2026, 12, 10).toLocalDate()
    private val day = today.atStartOfDay()

    private val hourly = fixed("H", day.minusDays(3), DAY, seg("X", 8 * HOUR, id = "hx"), rest("O", id = "ho"))
    private val allDay = fixed("D", day, 2 * DAY, seg("X", DAY, allDay = true, id = "dx"), rest("O", allDay = true, id = "do"))

    @Test
    fun `occurrences from today for the horizon`() {
        val events = CalendarPlanner.plan(listOf(hourly), today, horizonWeeks = 1)
        assertEquals(14, events.size)
        assertEquals(day, events.first().start)
        assertTrue(events.all { it.start < day.plusWeeks(1) })
        assertTrue(events.none { it.allDay })
    }

    @Test
    fun `all-day segments become all-day events`() {
        val events = CalendarPlanner.plan(listOf(allDay), today, horizonWeeks = 1)
        assertTrue(events.isNotEmpty())
        assertTrue(events.all { it.allDay })
    }

    @Test
    fun `archived cycles are not exported, muted ones are`() {
        val archived = hourly.copy(id = "A", archived = true)
        val muted = hourly.copy(id = "M", notificationsEnabled = false)
        val events = CalendarPlanner.plan(listOf(archived, muted), today, horizonWeeks = 1)
        assertEquals(setOf("M"), events.mapTo(hashSetOf()) { it.cycleId })
    }

    @Test
    fun `very short cycles are capped to the nearest events`() {
        val fourMinutes = fixed("F", day, 4, seg("X", 2, id = "fx"), rest("O", id = "fo"))
        val events = CalendarPlanner.plan(listOf(fourMinutes), today, horizonWeeks = 8)
        assertEquals(CalendarPlanner.MAX_EVENTS_PER_CYCLE, events.size)
        assertEquals(day, events.first().start)
    }

    @Test
    fun `title is phase and cycle`() {
        val cycle = Cycle(id = "c", name = "Trening", timeType = hourly.timeType, segments = emptyList())
        assertEquals("Regeneracja · Trening", CalendarPlanner.title(phase("X").copy(name = "Regeneracja"), cycle))
    }

    @Test
    fun `diff inserts new, updates matched, deletes stale future and deleted segments, keeps past history`() {
        val planned = CalendarPlanner.plan(listOf(hourly), today, horizonWeeks = 1)
        val kept = CalendarEntry("hx", day, 1)
        val staleFuture = CalendarEntry("hx", day.plusHours(3), 2)
        val pastHistory = CalendarEntry("hx", day.minusDays(1), 3)
        val deletedSegment = CalendarEntry("gone", day.minusDays(1), 4)

        val diff = CalendarPlanner.diff(
            existing = listOf(kept, staleFuture, pastHistory, deletedSegment),
            planned = planned,
            existingSegmentIds = setOf("hx", "ho"),
            today = today,
        )

        assertEquals(planned.size - 1, diff.insert.size)
        assertEquals(listOf(kept), diff.update.map { it.first })
        assertEquals(setOf(staleFuture, deletedSegment), diff.delete.toSet())
    }
}
