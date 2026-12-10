package pl.syzygy.domain.notify

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import pl.syzygy.domain.DAY
import pl.syzygy.domain.HOUR
import pl.syzygy.domain.at
import pl.syzygy.domain.fixed
import pl.syzygy.domain.phase
import pl.syzygy.domain.rest
import pl.syzygy.domain.seg
import java.time.LocalTime

class DailySummaryTest {

    private val day = at(2026, 12, 10)
    private fun h(hours: Int, minutes: Int = 0) = day.plusHours(hours.toLong()).plusMinutes(minutes.toLong())
    private val eight = LocalTime.of(8, 0)

    // "X" from 10:00 to 12:00 and "Y" from 20:00 to 22:00 every day.
    private val a = fixed("A", day, DAY, seg("O", 10 * HOUR), seg("X", 2 * HOUR), seg("O", 8 * HOUR), seg("Y", 2 * HOUR), rest("O"))
    private val x = phase("X").copy(notifyOnEntry = true, leadTimeMin = 30)
    private val y = phase("Y").copy(notifyOnEntry = true)

    private fun summary(now: java.time.LocalDateTime, vararg phases: pl.syzygy.domain.model.Phase) =
        DailySummaryPlanner.next(now, eight, NotificationPlanner.plan(listOf(a), phases.toList(), now))

    @Test
    fun `next summary is today when the hour is still ahead, otherwise tomorrow`() {
        assertEquals(h(8), DailySummaryPlanner.nextAt(h(7, 59), eight))
        assertEquals(h(32), DailySummaryPlanner.nextAt(h(8), eight))
        assertEquals(h(32), DailySummaryPlanner.nextAt(h(23), eight))
    }

    @Test
    fun `lists the moments of 24 hours from the summary, without lead-time warnings`() {
        val result = summary(h(7), x, y)

        assertEquals(h(8), result.at)
        // 10:00 X and 20:00 Y today; tomorrow's 10:00 is past the 24 hours (8:00 to 8:00).
        assertEquals(listOf(h(10), h(20)), result.events.map { it.eventAt })
        assertTrue(result.events.none { it.isLeadTime })
    }

    @Test
    fun `events of the next morning before the hour are included`() {
        val early = fixed("A", day, DAY, seg("O", 6 * HOUR), seg("X", 2 * HOUR), rest("O"))
        val result = DailySummaryPlanner.next(h(7), eight, NotificationPlanner.plan(listOf(early), listOf(x), h(7)))
        // 6:00 today is before the summary, 6:00 tomorrow is inside its 24 hours.
        assertEquals(listOf(h(30)), result.events.map { it.eventAt })
    }

    @Test
    fun `an empty day gives a summary without events`() {
        val result = summary(h(7))
        assertEquals(h(8), result.at)
        assertTrue(result.events.isEmpty())
    }

    @Test
    fun `muted cycles are not listed`() {
        val muted = a.copy(notificationsEnabled = false)
        val result = DailySummaryPlanner.next(h(7), eight, NotificationPlanner.plan(listOf(muted), listOf(x, y), h(7)))
        assertTrue(result.events.isEmpty())
    }

    @Test
    fun `overlap updates are left out, the overlap itself is listed`() {
        val overlapX = phase("X").copy(notifyOnOverlap = true, overlapThreshold = 2)
        val b = fixed("B", day, DAY, seg("O", 11 * HOUR), seg("X", 2 * HOUR), rest("O"))
        val c = fixed("C", day, DAY, seg("O", 11 * HOUR + 30), seg("X", HOUR), rest("O"))
        val events = NotificationPlanner.plan(listOf(a, b, c), listOf(overlapX), h(7))
        assertTrue(events.any { it.isUpdate })

        val result = DailySummaryPlanner.next(h(7), eight, events)
        assertEquals(listOf(h(11)), result.events.map { it.eventAt })
        assertEquals(NotificationKind.OVERLAP, result.events.single().kind)
    }
}
