package pl.syzygy.domain.time

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import pl.syzygy.domain.DAY
import pl.syzygy.domain.HOUR
import pl.syzygy.domain.at
import pl.syzygy.domain.calendar
import pl.syzygy.domain.fixed
import pl.syzygy.domain.model.CalendarUnit
import pl.syzygy.domain.model.TimeInterval
import pl.syzygy.domain.rest
import pl.syzygy.domain.seg

class CycleStatusTest {

    private val now = at(2026, 12, 10, 15, 30) // Thursday

    @Test
    fun `current phase and next change`() {
        val weekly = calendar("w", CalendarUnit.WEEK, seg("A", 2 * DAY), seg("B", 2 * DAY), rest("C"))
        val status = CycleStatusCalculator.status(weekly, now)
        assertEquals("B", status.current!!.phaseId)
        assertEquals("C", status.nextChange!!.phaseId)
        assertEquals(at(2026, 12, 11), status.nextChange!!.start)
        assertNull(status.startsAt)
    }

    @Test
    fun `back-to-back segments in the same phase are not a change`() {
        // Week: "Peak" 1 day, "Drop" 2 days, "Peak" the rest. On Thursday the next change is next Tuesday,
        // because Monday continues "Peak".
        val weekly = calendar("w", CalendarUnit.WEEK, seg("Peak", DAY), seg("Drop", 2 * DAY), rest("Peak"))
        val next = CycleStatusCalculator.status(weekly, now).nextChange!!
        assertEquals("Drop", next.phaseId)
        assertEquals(at(2026, 12, 15), next.start)
    }

    @Test
    fun `upcoming changes in order across periods`() {
        val daily = fixed("d", at(2026, 12, 1), DAY, seg("Sleep", 8 * HOUR), rest("Day"))
        val changes = CycleStatusCalculator.upcomingChanges(daily, now, 3)
        assertEquals(listOf("Sleep", "Day", "Sleep"), changes.map { it.phaseId })
        assertEquals(listOf(at(2026, 12, 11), at(2026, 12, 11, 8), at(2026, 12, 12)), changes.map { it.start })
    }

    @Test
    fun `single phase cycle never changes`() {
        val single = calendar("s", CalendarUnit.MONTH, rest("A"))
        assertTrue(CycleStatusCalculator.upcomingChanges(single, now, 3).isEmpty())
        assertNull(CycleStatusCalculator.status(single, now).nextChange)
    }

    @Test
    fun `before the start - countdown and first phase as the next change`() {
        val future = fixed("f", at(2027, 1, 1), DAY, seg("A", 8 * HOUR), rest("B"))
        val status = CycleStatusCalculator.status(future, now)
        assertNull(status.current)
        assertEquals(at(2027, 1, 1), status.startsAt)
        assertEquals("A", status.nextChange!!.phaseId)
        assertEquals(at(2027, 1, 1), status.nextChange!!.start)
        assertEquals(TimeInterval(at(2027, 1, 1), at(2027, 1, 2)), CycleStatusCalculator.periodAt(future, now))
    }

    @Test
    fun `current period of fixed and calendar cycles`() {
        val tenDays = fixed("f", at(2026, 12, 1), 10 * DAY, rest("A"))
        assertEquals(TimeInterval(at(2026, 12, 1), at(2026, 12, 11)), CycleStatusCalculator.periodAt(tenDays, now))
        val monthly = calendar("m", CalendarUnit.MONTH, rest("A"))
        assertEquals(TimeInterval(at(2026, 12, 1), at(2027, 1, 1)), CycleStatusCalculator.periodAt(monthly, now))
    }
}
