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
import pl.syzygy.domain.validation.CycleValidator

/** Segment kinds: "fills the rest", "all day", the same phase several times in one cycle. */
class SegmentTest {

    @Test
    fun `fills the rest - segment in the middle of a fixed cycle`() {
        // Day: "A" 5 h, "B" the rest (18 h), "C" 1 h.
        val cycle = fixed("c", at(2026, 12, 10), DAY, seg("A", 5 * HOUR), rest("B"), seg("C", HOUR))
        val occ = TimeEngine.occurrences(cycle, at(2026, 12, 10), at(2026, 12, 11))
        assertEquals(listOf("A", "B", "C"), occ.map { it.phaseId })
        assertEquals(at(2026, 12, 10, 5), occ[1].start)
        assertEquals(at(2026, 12, 10, 23), occ[1].end)
        assertEquals(at(2026, 12, 11), occ[2].end)
    }

    @Test
    fun `fills the rest - last segment of a calendar cycle ignores its stored duration`() {
        val cycle = calendar("m", CalendarUnit.MONTH, seg("A", 3 * DAY), seg("B", 999 * DAY, fillsRest = true))
        val occ = TimeEngine.occurrences(cycle, at(2026, 2, 1), at(2026, 3, 1))
        assertEquals(at(2026, 3, 1), occ.last().end)
    }

    @Test
    fun `all day - boundaries fall at midnight`() {
        val cycle = calendar(
            "w", CalendarUnit.WEEK,
            seg("A", 2 * DAY, allDay = true),
            seg("B", 3 * DAY, allDay = true),
            rest("C", allDay = true),
        )
        assertTrue(CycleValidator.validate(cycle).isEmpty())
        val occ = TimeEngine.occurrences(cycle, at(2026, 12, 7), at(2026, 12, 14))
        assertEquals(
            listOf(at(2026, 12, 7), at(2026, 12, 9), at(2026, 12, 12)),
            occ.map { it.start },
        )
        occ.forEach {
            assertEquals(0, it.start.hour)
            assertEquals(0, it.start.minute)
            assertEquals(0, it.end.hour)
            assertTrue(it.segment.allDay)
        }
    }

    @Test
    fun `all day - fixed cycle of whole days`() {
        val cycle = fixed("c", at(2026, 12, 1), 10 * DAY, seg("A", 3 * DAY, allDay = true), rest("B", allDay = true))
        assertTrue(CycleValidator.validate(cycle).isEmpty())
        val now = TimeEngine.occurrenceAt(cycle, at(2026, 12, 13, 15))!!
        assertEquals("A", now.phaseId)
        assertEquals(at(2026, 12, 11), now.start)
        assertEquals(at(2026, 12, 14), now.end)
    }

    @Test
    fun `same phase several times in one cycle`() {
        // Week: "Peak" 1 day, "Drop" 2 days, "Peak" the rest.
        val cycle = calendar("w", CalendarUnit.WEEK, seg("Peak", DAY), seg("Drop", 2 * DAY), rest("Peak"))
        val occ = TimeEngine.occurrences(cycle, at(2026, 12, 7), at(2026, 12, 14))
        assertEquals(listOf("Peak", "Drop", "Peak"), occ.map { it.phaseId })

        // Back-to-back "Peak" segments (end of one week + start of the next) merge into one range.
        val peaks = TimeEngine.phaseIntervals(cycle, "Peak", at(2026, 12, 7), at(2026, 12, 21))
        assertEquals(
            listOf(
                TimeInterval(at(2026, 12, 7), at(2026, 12, 8)),
                TimeInterval(at(2026, 12, 10), at(2026, 12, 15)),
                TimeInterval(at(2026, 12, 17), at(2026, 12, 21)),
            ),
            peaks,
        )
        // Entering "Peak" again after the merged range: Thursday the 17th, not Monday the 14th.
        assertEquals(at(2026, 12, 17), TimeEngine.nextEntry(cycle, "Peak", at(2026, 12, 11)))
    }

    @Test
    fun `next entry is null for a phase the cycle never enters`() {
        val cycle = calendar("w", CalendarUnit.WEEK, seg("A", DAY), rest("B"))
        assertNull(TimeEngine.nextEntry(cycle, "X", at(2026, 12, 10)))
        val onlyA = calendar("w", CalendarUnit.WEEK, rest("A"))
        assertNull(TimeEngine.nextEntry(onlyA, "A", at(2026, 12, 10)))
    }
}
