package pl.syzygy.domain.notify

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import pl.syzygy.domain.DAY
import pl.syzygy.domain.HOUR
import pl.syzygy.domain.at
import pl.syzygy.domain.fixed
import pl.syzygy.domain.phase
import pl.syzygy.domain.rest
import pl.syzygy.domain.seg

class NotificationPlannerTest {

    private val day = at(2026, 12, 10)
    private fun h(hours: Int, minutes: Int = 0) = day.plusHours(hours.toLong()).plusMinutes(minutes.toLong())

    private val entryX = phase("X").copy(notifyOnEntry = true, leadTimeMin = 60)

    // "X" from 8:00 to 12:00 every day.
    private val a = fixed("A", day, DAY, seg("O", 8 * HOUR), seg("X", 4 * HOUR), rest("O"))

    @Test
    fun `entry - lead time warning and the moment, every day for 7 days`() {
        val events = NotificationPlanner.plan(listOf(a), listOf(entryX), day)

        assertEquals(14, events.size)
        val (warning, moment) = events.take(2)
        assertEquals(h(7), warning.fireAt)
        assertTrue(warning.isLeadTime)
        assertEquals(h(8), moment.fireAt)
        assertFalse(moment.isLeadTime)
        assertEquals(warning.notificationKey, moment.notificationKey)
        assertEquals(listOf("A"), moment.cycleIds)
        assertTrue(moment.exact)
        // Nothing after the 7-day horizon.
        assertTrue(events.all { it.fireAt <= day.plusDays(7) })
    }

    @Test
    fun `entry - no lead time means only the moment`() {
        val events = NotificationPlanner.plan(listOf(a), listOf(entryX.copy(leadTimeMin = 0)), day)
        assertEquals(7, events.size)
        assertTrue(events.none { it.isLeadTime })
    }

    @Test
    fun `entry - a stay that already began is not a new entry`() {
        val events = NotificationPlanner.plan(listOf(a), listOf(entryX), h(9))
        assertEquals(h(31), events.first().fireAt)
        assertEquals(h(32), events.first().eventAt)
    }

    @Test
    fun `entry - back-to-back segments in the phase give one entry`() {
        val twoSegments = fixed("T", day, DAY, seg("O", 8 * HOUR), seg("X", 2 * HOUR), seg("X", 2 * HOUR), rest("O"))
        val events = NotificationPlanner.plan(listOf(twoSegments), listOf(entryX.copy(leadTimeMin = 0)), day)
        assertEquals(List(7) { h(8 + 24 * it) }, events.map { it.eventAt })
    }

    @Test
    fun `muted and archived cycles and phases without the flag give nothing`() {
        val muted = a.copy(id = "M", notificationsEnabled = false)
        val archived = a.copy(id = "Z", archived = true)
        assertTrue(NotificationPlanner.plan(listOf(muted, archived), listOf(entryX), day).isEmpty())
        assertTrue(NotificationPlanner.plan(listOf(a), listOf(phase("X")), day).isEmpty())
    }

    // Overlaps in "X" on the first day: A 8-12, B 9-13, C 10-11.
    private val b = fixed("B", day, DAY, seg("O", 9 * HOUR), seg("X", 4 * HOUR), rest("O"))
    private val c = fixed("C", day, DAY, seg("O", 10 * HOUR), seg("X", 1 * HOUR), rest("O"))
    private val overlapX = phase("X", threshold = 2).copy(notifyOnOverlap = true, leadTimeMin = 30)

    @Test
    fun `overlap of 3 cycles at threshold 2 - warning, moment, update when the third joins`() {
        val events = NotificationPlanner.plan(listOf(a, b, c), listOf(overlapX), day)
        val firstDay = events.filter { it.fireAt < h(24) }

        assertEquals(listOf(h(8, 30), h(9), h(10)), firstDay.map { it.fireAt })
        assertEquals(listOf(true, false, false), firstDay.map { it.isLeadTime })
        assertEquals(listOf(false, false, true), firstDay.map { it.isUpdate })
        assertEquals(listOf("A", "B"), firstDay[1].cycleIds)
        assertEquals(listOf("A", "B", "C"), firstDay[2].cycleIds)
        // One notification per episode.
        assertEquals(1, firstDay.map { it.notificationKey }.distinct().size)
        assertTrue(firstDay.all { it.kind == NotificationKind.OVERLAP })
        assertEquals(21, events.size)
    }

    @Test
    fun `overlap of 3 cycles at threshold 3 - only while all three are in the phase`() {
        val events = NotificationPlanner.plan(listOf(a, b, c), listOf(overlapX.copy(overlapThreshold = 3)), day)
        val firstDay = events.filter { it.fireAt < h(24) }
        assertEquals(listOf(h(9, 30), h(10)), firstDay.map { it.fireAt })
        assertEquals(listOf("A", "B", "C"), firstDay.last().cycleIds)
    }

    @Test
    fun `muted cycle does not count for overlaps`() {
        val mutedC = c.copy(notificationsEnabled = false)
        val events = NotificationPlanner.plan(listOf(a, b, mutedC), listOf(overlapX.copy(overlapThreshold = 3)), day)
        assertTrue(events.isEmpty())
    }

    @Test
    fun `all-day segments use inexact alarms`() {
        val allDay = fixed("D", day, 2 * DAY, seg("X", DAY, allDay = true), rest("O", allDay = true))
        val events = NotificationPlanner.plan(listOf(allDay), listOf(entryX), day)
        assertTrue(events.isNotEmpty())
        assertTrue(events.none { it.exact })
    }

    @Test
    fun `exact alarms are needed only for hourly segments in a notifying phase`() {
        val allDay = fixed("D", day, 2 * DAY, seg("X", DAY, allDay = true), rest("O", allDay = true))
        assertFalse(NotificationPlanner.needsExactAlarms(listOf(allDay), listOf(entryX)))
        assertTrue(NotificationPlanner.needsExactAlarms(listOf(a), listOf(entryX)))
        assertFalse(NotificationPlanner.needsExactAlarms(listOf(a), listOf(phase("X"))))
        assertFalse(NotificationPlanner.needsExactAlarms(listOf(a.copy(notificationsEnabled = false)), listOf(entryX)))
    }

    @Test
    fun `planning again later keeps the same keys for the same events`() {
        val phases = listOf(entryX, overlapX)
        val first = NotificationPlanner.plan(listOf(a, b, c), phases, day).associateBy { it.key }
        val later = NotificationPlanner.plan(listOf(a, b, c), phases, h(5)).associateBy { it.key }
        val common = later.keys.filter { later.getValue(it).fireAt <= day.plusDays(7) }
        assertTrue(common.isNotEmpty())
        common.forEach { key -> assertEquals(first[key], later[key]) }
    }
}
