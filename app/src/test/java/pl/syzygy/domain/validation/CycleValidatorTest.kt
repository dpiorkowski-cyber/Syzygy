package pl.syzygy.domain.validation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import pl.syzygy.domain.DAY
import pl.syzygy.domain.HOUR
import pl.syzygy.domain.at
import pl.syzygy.domain.calendar
import pl.syzygy.domain.fixed
import pl.syzygy.domain.model.CalendarUnit
import pl.syzygy.domain.rest
import pl.syzygy.domain.seg
import pl.syzygy.domain.validation.CycleValidationError as E

class CycleValidatorTest {

    private fun errors(cycle: pl.syzygy.domain.model.Cycle) = CycleValidator.validate(cycle)

    // Calendar cycles: segments before the last one must fit into the shortest period.

    @Test
    fun `week - segments of 7 days are too long, 6 days fit`() {
        assertEquals(
            listOf(E.SegmentsTooLongForPeriod(CalendarUnit.WEEK, 7 * DAY, 7 * DAY)),
            errors(calendar("w", CalendarUnit.WEEK, seg("A", 4 * DAY), seg("B", 3 * DAY), rest("C"))),
        )
        assertTrue(errors(calendar("w", CalendarUnit.WEEK, seg("A", 6 * DAY), rest("B"))).isEmpty())
    }

    @Test
    fun `month - segments of 28 days are too long for February, 27 days fit`() {
        assertEquals(
            listOf(E.SegmentsTooLongForPeriod(CalendarUnit.MONTH, 28 * DAY, 28 * DAY)),
            errors(calendar("m", CalendarUnit.MONTH, seg("A", 28 * DAY), rest("B"))),
        )
        assertTrue(errors(calendar("m", CalendarUnit.MONTH, seg("A", 27 * DAY), rest("B"))).isEmpty())
    }

    @Test
    fun `year - segments of 365 days are too long, 364 days fit`() {
        assertEquals(
            listOf(E.SegmentsTooLongForPeriod(CalendarUnit.YEAR, 365 * DAY, 365 * DAY)),
            errors(calendar("y", CalendarUnit.YEAR, seg("A", 365 * DAY), rest("B"))),
        )
        assertTrue(errors(calendar("y", CalendarUnit.YEAR, seg("A", 364 * DAY), rest("B"))).isEmpty())
    }

    @Test
    fun `calendar - last segment must fill the rest`() {
        assertEquals(
            listOf(E.LastSegmentMustFillRest),
            errors(calendar("w", CalendarUnit.WEEK, seg("A", DAY), seg("B", DAY))),
        )
        assertEquals(
            listOf(E.LastSegmentMustFillRest),
            errors(calendar("w", CalendarUnit.WEEK, rest("A"), seg("B", DAY))),
        )
    }

    @Test
    fun `calendar - missing unit`() {
        val cycle = calendar("w", CalendarUnit.WEEK, rest("A")).copy(calendarUnit = null)
        assertEquals(listOf(E.MissingCalendarUnit), errors(cycle))
    }

    // Fixed cycles

    @Test
    fun `fixed - segments must add up to the length`() {
        val start = at(2026, 12, 1)
        assertTrue(errors(fixed("c", start, DAY, seg("A", 8 * HOUR), seg("B", 16 * HOUR))).isEmpty())
        assertEquals(
            listOf(E.SumMismatch(20 * HOUR, DAY)),
            errors(fixed("c", start, DAY, seg("A", 8 * HOUR), seg("B", 12 * HOUR))),
        )
    }

    @Test
    fun `fixed - fills the rest needs room left`() {
        val start = at(2026, 12, 1)
        assertTrue(errors(fixed("c", start, DAY, seg("A", 23 * HOUR), rest("B"))).isEmpty())
        assertEquals(
            listOf(E.SegmentsTooLong(DAY, DAY)),
            errors(fixed("c", start, DAY, seg("A", DAY), rest("B"))),
        )
    }

    @Test
    fun `fixed - missing start and invalid length`() {
        val cycle = fixed("c", at(2026, 12, 1), 0, seg("A", HOUR)).copy(start = null)
        assertEquals(listOf(E.MissingStart, E.InvalidLength), errors(cycle))
    }

    // Common rules

    @Test
    fun `only one segment may fill the rest`() {
        val cycle = fixed("c", at(2026, 12, 1), DAY, rest("A"), seg("B", HOUR), rest("C"))
        assertTrue(E.MultipleFillsRest in errors(cycle))
    }

    @Test
    fun `blank name, no segments and non-positive durations`() {
        assertEquals(
            listOf(E.BlankName, E.NoSegments),
            errors(calendar("w", CalendarUnit.WEEK).copy(name = " ")),
        )
        assertEquals(
            listOf(E.InvalidDuration(0)),
            errors(calendar("w", CalendarUnit.WEEK, seg("A", 0), rest("B"))),
        )
    }

    // All-day segments

    @Test
    fun `all day - must start at midnight`() {
        val cycle = calendar("w", CalendarUnit.WEEK, seg("A", 6 * HOUR), seg("B", DAY, allDay = true), rest("C"))
        assertEquals(listOf(E.AllDayNotAtMidnight(1)), errors(cycle))
    }

    @Test
    fun `all day - must last whole days`() {
        val cycle = calendar("w", CalendarUnit.WEEK, seg("A", 36 * HOUR, allDay = true), rest("B"))
        assertEquals(listOf(E.AllDayNotWholeDays(0)), errors(cycle))
    }

    @Test
    fun `all day - fixed cycle must start at midnight and last whole days`() {
        val notMidnight = fixed("c", at(2026, 12, 1, 6), 2 * DAY, seg("A", DAY, allDay = true), rest("B"))
        assertEquals(listOf(E.AllDayNeedsMidnightCycle), errors(notMidnight))

        val partialDays = fixed("c", at(2026, 12, 1), 36 * HOUR, seg("A", DAY, allDay = true), rest("B"))
        assertEquals(listOf(E.AllDayNeedsMidnightCycle), errors(partialDays))
    }
}
