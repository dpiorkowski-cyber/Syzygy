package pl.syzygy.domain.time

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import pl.syzygy.domain.DAY
import pl.syzygy.domain.HOUR
import pl.syzygy.domain.at
import pl.syzygy.domain.clockAt
import pl.syzygy.domain.fixed
import pl.syzygy.domain.rest
import pl.syzygy.domain.seg

/** Fixed-length cycles: position = (now - start) mod length. */
class FixedCycleTest {

    @Test
    fun `position is time since start modulo length`() {
        // 90-minute cycle: 30 min "A", 60 min "B". 10:45 is 645 min after start, 645 mod 90 = 15 -> "A".
        val cycle = fixed("c", at(2026, 12, 10), 90, seg("A", 30), seg("B", 60))
        val now = TimeEngine.occurrenceAt(cycle, at(2026, 12, 10, 10, 45))!!
        assertEquals("A", now.phaseId)
        assertEquals(at(2026, 12, 10, 10, 30), now.start)
        assertEquals(at(2026, 12, 10, 11, 0), now.end)
    }

    @Test
    fun `now comes from the injected clock`() {
        val cycle = fixed("c", at(2026, 12, 10), 90, seg("A", 30), seg("B", 60))
        // 09:45 UTC = 10:45 in Warsaw (winter time, UTC+1).
        val now = clockAt("2026-12-10T09:45:00Z").localNow()
        assertEquals(at(2026, 12, 10, 10, 45), now)
        assertEquals("A", TimeEngine.occurrenceAt(cycle, now)!!.phaseId)
    }

    @Test
    fun `cycle is inactive before its start date`() {
        val cycle = fixed("c", at(2027, 1, 1), DAY, seg("A", 8 * HOUR), rest("B"))
        val today = at(2026, 12, 10, 12)

        assertFalse(TimeEngine.isActive(cycle, today))
        assertNull(TimeEngine.occurrenceAt(cycle, today))
        assertTrue(TimeEngine.occurrences(cycle, at(2026, 12, 1), at(2026, 12, 31)).isEmpty())
        // Countdown target: the first entry is the start itself.
        assertEquals(at(2027, 1, 1), TimeEngine.nextEntry(cycle, "A", today))
    }

    @Test
    fun `range across the start date begins exactly at the start`() {
        val cycle = fixed("c", at(2027, 1, 1), DAY, seg("A", 8 * HOUR), rest("B"))
        val occ = TimeEngine.occurrences(cycle, at(2026, 12, 31, 12), at(2027, 1, 1, 12))
        assertEquals(at(2027, 1, 1), occ.first().start)
        assertTrue(TimeEngine.isActive(cycle, at(2027, 1, 1)))
    }

    @Test
    fun `cycle longer than a year`() {
        // 500 days from 2025-01-01: "A" 200 days, "B" the rest. The 2nd period began on 2026-05-16.
        val cycle = fixed("c", at(2025, 1, 1), 500 * DAY, seg("A", 200 * DAY), rest("B"))
        val now = TimeEngine.occurrenceAt(cycle, at(2026, 12, 10))!!
        assertEquals("B", now.phaseId)
        assertEquals(at(2026, 12, 2), now.start)
        assertEquals(at(2025, 1, 1).plusDays(1000), now.end)
        assertEquals(at(2027, 9, 28), now.end)

        val period2 = TimeEngine.occurrences(cycle, at(2026, 5, 16), at(2026, 5, 17))
        assertEquals("A", period2.single().phaseId)
        assertEquals(at(2026, 5, 16), period2.single().start)
    }

    @Test
    fun `many short periods in a range`() {
        val cycle = fixed("c", at(2026, 12, 10), 90, seg("A", 30), seg("B", 60))
        val occ = TimeEngine.occurrences(cycle, at(2026, 12, 10), at(2026, 12, 11))
        assertEquals(32, occ.size) // 16 periods x 2 segments
        occ.zipWithNext().forEach { (a, b) -> assertEquals(a.end, b.start) }
    }
}
