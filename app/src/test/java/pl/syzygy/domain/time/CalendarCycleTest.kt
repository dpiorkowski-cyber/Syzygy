package pl.syzygy.domain.time

import org.junit.Assert.assertEquals
import org.junit.Test
import pl.syzygy.domain.DAY
import pl.syzygy.domain.at
import pl.syzygy.domain.calendar
import pl.syzygy.domain.model.CalendarUnit
import pl.syzygy.domain.rest
import pl.syzygy.domain.seg
import java.time.temporal.ChronoUnit

/** Calendar cycles: months of 28-31 days, February 29th, weeks from Monday, years. */
class CalendarCycleTest {

    /** Month: "A" for 10 days, "B" fills the rest. */
    private val monthly = calendar("m", CalendarUnit.MONTH, seg("A", 10 * DAY), rest("B"))

    private fun monthOccurrences(year: Int, month: Int) =
        TimeEngine.occurrences(monthly, at(year, month, 1), at(year, month, 1).plusMonths(1))

    @Test
    fun `28-day month - February 2026 ends on March 1st`() {
        val occ = monthOccurrences(2026, 2)
        assertEquals(listOf("A", "B"), occ.map { it.phaseId })
        assertEquals(at(2026, 2, 1), occ[0].start)
        assertEquals(at(2026, 2, 11), occ[0].end)
        assertEquals(at(2026, 2, 11), occ[1].start)
        assertEquals(at(2026, 3, 1), occ[1].end)
        assertEquals(18, ChronoUnit.DAYS.between(occ[1].start, occ[1].end))
    }

    @Test
    fun `29-day month - February 2028 (leap year) includes the 29th`() {
        val occ = monthOccurrences(2028, 2)
        assertEquals(at(2028, 3, 1), occ[1].end)
        assertEquals(19, ChronoUnit.DAYS.between(occ[1].start, occ[1].end))
        // February 29th itself falls into the "fills the rest" segment.
        assertEquals("B", TimeEngine.occurrenceAt(monthly, at(2028, 2, 29, 12))!!.phaseId)
    }

    @Test
    fun `30-day month - April 2026`() {
        val occ = monthOccurrences(2026, 4)
        assertEquals(at(2026, 4, 11), occ[1].start)
        assertEquals(at(2026, 5, 1), occ[1].end)
        assertEquals(20, ChronoUnit.DAYS.between(occ[1].start, occ[1].end))
    }

    @Test
    fun `31-day month - January 2026`() {
        val occ = monthOccurrences(2026, 1)
        assertEquals(at(2026, 1, 11), occ[1].start)
        assertEquals(at(2026, 2, 1), occ[1].end)
        assertEquals(21, ChronoUnit.DAYS.between(occ[1].start, occ[1].end))
    }

    @Test
    fun `range across a month boundary returns both periods, unclipped`() {
        val occ = TimeEngine.occurrences(monthly, at(2026, 1, 25), at(2026, 2, 5))
        assertEquals(listOf("B", "A"), occ.map { it.phaseId })
        assertEquals(at(2026, 1, 11), occ[0].start)
        assertEquals(at(2026, 2, 1), occ[0].end)
        assertEquals(at(2026, 2, 1), occ[1].start)
        assertEquals(at(2026, 2, 11), occ[1].end)
    }

    @Test
    fun `year cycle - 59 days end on March 1st in a normal year`() {
        val yearly = calendar("y", CalendarUnit.YEAR, seg("A", 59 * DAY), rest("B"))
        val occ = TimeEngine.occurrences(yearly, at(2026, 1, 1), at(2027, 1, 1))
        assertEquals(at(2026, 3, 1), occ[0].end)
        assertEquals(at(2027, 1, 1), occ[1].end)
        assertEquals(306, ChronoUnit.DAYS.between(occ[1].start, occ[1].end))
    }

    @Test
    fun `year cycle - 59 days end on February 29th in a leap year`() {
        val yearly = calendar("y", CalendarUnit.YEAR, seg("A", 59 * DAY), rest("B"))
        val occ = TimeEngine.occurrences(yearly, at(2028, 1, 1), at(2029, 1, 1))
        assertEquals(at(2028, 2, 29), occ[0].end)
        assertEquals(at(2028, 2, 29), occ[1].start)
        assertEquals(at(2029, 1, 1), occ[1].end)
        assertEquals(307, ChronoUnit.DAYS.between(occ[1].start, occ[1].end))
    }

    @Test
    fun `week starts on Monday at midnight`() {
        val weekly = calendar("w", CalendarUnit.WEEK, seg("A", 2 * DAY), rest("B"))
        // Thursday, December 10th 2026; the week began on Monday the 7th.
        val now = TimeEngine.occurrenceAt(weekly, at(2026, 12, 10, 15, 30))!!
        assertEquals("B", now.phaseId)
        assertEquals(at(2026, 12, 9), now.start)
        assertEquals(at(2026, 12, 14), now.end)

        val week = TimeEngine.occurrences(weekly, at(2026, 12, 7), at(2026, 12, 14))
        assertEquals(at(2026, 12, 7), week[0].start)
    }

    @Test
    fun `period starts for each unit`() {
        assertEquals(at(2026, 12, 7), TimeEngine.periodStart(CalendarUnit.WEEK, at(2026, 12, 13).toLocalDate()))
        assertEquals(at(2026, 12, 7), TimeEngine.periodStart(CalendarUnit.WEEK, at(2026, 12, 7).toLocalDate()))
        assertEquals(at(2026, 12, 1), TimeEngine.periodStart(CalendarUnit.MONTH, at(2026, 12, 31).toLocalDate()))
        assertEquals(at(2026, 1, 1), TimeEngine.periodStart(CalendarUnit.YEAR, at(2026, 12, 31).toLocalDate()))
    }
}
