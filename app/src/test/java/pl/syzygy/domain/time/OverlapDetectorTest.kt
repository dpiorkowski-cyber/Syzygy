package pl.syzygy.domain.time

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import pl.syzygy.domain.DAY
import pl.syzygy.domain.HOUR
import pl.syzygy.domain.at
import pl.syzygy.domain.fixed
import pl.syzygy.domain.model.OverlapSlice
import pl.syzygy.domain.phase
import pl.syzygy.domain.rest
import pl.syzygy.domain.seg

/**
 * Three daily cycles in phase "X" on 2026-12-10:
 * A 0:00-10:00, B 2:00-8:00, C 4:00-6:00.
 */
class OverlapDetectorTest {

    private val day = at(2026, 12, 10)
    private val from = day
    private val to = day.plusDays(1)

    private fun h(hour: Int) = day.plusHours(hour.toLong())

    private val a = fixed("A", day, DAY, seg("X", 10 * HOUR), rest("O"))
    private val b = fixed("B", day, DAY, seg("O", 2 * HOUR), seg("X", 6 * HOUR), rest("O"))
    private val c = fixed("C", day, DAY, seg("O", 4 * HOUR), seg("X", 2 * HOUR), rest("O"))

    @Test
    fun `three cycles at threshold 2 - one episode with changing members`() {
        val overlaps = OverlapDetector.detect(listOf(a, b, c), listOf(phase("X", 2)), from, to)
        val overlap = overlaps.single()
        assertEquals("X", overlap.phaseId)
        assertEquals(h(2), overlap.start)
        assertEquals(h(8), overlap.end)
        assertEquals(
            listOf(
                OverlapSlice(h(2), h(4), setOf("A", "B")),
                OverlapSlice(h(4), h(6), setOf("A", "B", "C")),
                OverlapSlice(h(6), h(8), setOf("A", "B")),
            ),
            overlap.slices,
        )
        assertEquals(setOf("A", "B", "C"), overlap.cycleIds)
        assertEquals(3, overlap.maxCycleCount)
    }

    @Test
    fun `three cycles at threshold 3 - only while all three are in the phase`() {
        val overlap = OverlapDetector.detect(listOf(a, b, c), listOf(phase("X", 3)), from, to).single()
        assertEquals(h(4), overlap.start)
        assertEquals(h(6), overlap.end)
        assertEquals(setOf("A", "B", "C"), overlap.cycleIds)
    }

    @Test
    fun `threshold higher than the number of cycles - no overlap`() {
        assertTrue(OverlapDetector.detect(listOf(a, b, c), listOf(phase("X", 4)), from, to).isEmpty())
    }

    @Test
    fun `muted cycle does not count - threshold 3`() {
        val mutedC = c.copy(notificationsEnabled = false)
        assertTrue(OverlapDetector.detect(listOf(a, b, mutedC), listOf(phase("X", 3)), from, to).isEmpty())
    }

    @Test
    fun `muted cycle does not count - threshold 2`() {
        val mutedC = c.copy(notificationsEnabled = false)
        val overlap = OverlapDetector.detect(listOf(a, b, mutedC), listOf(phase("X", 2)), from, to).single()
        assertEquals(h(2), overlap.start)
        assertEquals(h(8), overlap.end)
        assertEquals(listOf(OverlapSlice(h(2), h(8), setOf("A", "B"))), overlap.slices)
    }

    @Test
    fun `archived cycle does not count`() {
        val archivedC = c.copy(archived = true)
        assertTrue(OverlapDetector.detect(listOf(a, b, archivedC), listOf(phase("X", 3)), from, to).isEmpty())
    }

    @Test
    fun `one cycle with the same phase twice in a row counts once`() {
        val d = fixed("D", day, DAY, seg("X", 3 * HOUR), seg("X", 3 * HOUR), rest("O"))
        assertTrue(OverlapDetector.detect(listOf(d), listOf(phase("X", 2)), from, to).isEmpty())

        // With B (2:00-8:00): one unbroken episode 2:00-6:00, not split at 3:00.
        val overlap = OverlapDetector.detect(listOf(d, b), listOf(phase("X", 2)), from, to).single()
        assertEquals(h(2), overlap.start)
        assertEquals(h(6), overlap.end)
        assertEquals(1, overlap.slices.size)
    }

    @Test
    fun `different phases do not overlap each other`() {
        val y = fixed("Y", day, DAY, seg("Y", 10 * HOUR), rest("O"))
        val phases = listOf(phase("X", 2), phase("Y", 2))
        assertTrue(OverlapDetector.detect(listOf(a, y), phases, from, to).isEmpty())
    }

    @Test
    fun `episode is clipped to the range and marked`() {
        val overlap = OverlapDetector.detect(listOf(a, b, c), listOf(phase("X", 2)), h(5), h(7)).single()
        assertEquals(h(5), overlap.start)
        assertEquals(h(7), overlap.end)
        assertTrue(overlap.startsBeforeRange)
        assertTrue(overlap.endsAfterRange)
        assertEquals(h(5), overlap.slices.first().start)

        val full = OverlapDetector.detect(listOf(a, b, c), listOf(phase("X", 2)), from, to).single()
        assertFalse(full.startsBeforeRange)
        assertFalse(full.endsAfterRange)
    }

    @Test
    fun `episode starting exactly at the range start is not marked as clipped`() {
        val overlap = OverlapDetector.detect(listOf(a, b), listOf(phase("X", 2)), h(2), h(3)).single()
        assertFalse(overlap.startsBeforeRange)
        assertTrue(overlap.endsAfterRange)
    }

    @Test
    fun `active overlaps at a moment`() {
        val phases = listOf(phase("X", 3))
        assertEquals(1, OverlapDetector.activeAt(listOf(a, b, c), phases, h(5)).size)
        assertTrue(OverlapDetector.activeAt(listOf(a, b, c), phases, h(7)).isEmpty())
    }
}
