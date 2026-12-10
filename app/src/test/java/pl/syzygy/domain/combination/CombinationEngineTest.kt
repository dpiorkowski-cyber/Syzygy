package pl.syzygy.domain.combination

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import pl.syzygy.domain.DAY
import pl.syzygy.domain.HOUR
import pl.syzygy.domain.at
import pl.syzygy.domain.calendar
import pl.syzygy.domain.fixed
import pl.syzygy.domain.model.CalendarUnit
import pl.syzygy.domain.model.Combination
import pl.syzygy.domain.model.CombinationCondition
import pl.syzygy.domain.model.Cycle
import pl.syzygy.domain.model.TimeInterval
import pl.syzygy.domain.rest
import pl.syzygy.domain.seg

class CombinationEngineTest {

    private val start = at(2026, 1, 5) // Monday

    // A: X 0-8, Y 8-24 every day. B: X 0-6, Z 6-12, again every 12 h.
    private val a = fixed("A", start, DAY, seg("X", 8 * HOUR), rest("Y"))
    private val b = fixed("B", start, 12 * HOUR, seg("X", 6 * HOUR), rest("Z"))
    private val cycles = listOf(a, b).associateBy { it.id }

    private fun combo(vararg conditions: Pair<String, String>) =
        Combination("k", "k", conditions.map { (cycle, phase) -> CombinationCondition(cycle, phase) })

    private fun window(day: Int, fromHour: Int, toHour: Int) =
        TimeInterval(at(2026, 1, day, fromHour), at(2026, 1, day, toHour))

    @Test
    fun `windows are the common part of both phases`() {
        val bothX = combo("A" to "X", "B" to "X")
        assertEquals(
            listOf(window(6, 0, 6)),
            CombinationEngine.windows(bothX, cycles, at(2026, 1, 6), at(2026, 1, 7)),
        )
        // A in Y (8-24) and B in X (0-6, 12-18): only the afternoon.
        assertEquals(
            listOf(window(6, 12, 18)),
            CombinationEngine.windows(combo("A" to "Y", "B" to "X"), cycles, at(2026, 1, 6), at(2026, 1, 7)),
        )
    }

    @Test
    fun `a window crossing the range edge is shown whole`() {
        val bothX = combo("A" to "X", "B" to "X")
        assertEquals(
            listOf(window(6, 0, 6)),
            CombinationEngine.windows(bothX, cycles, at(2026, 1, 6, 3), at(2026, 1, 6, 4)),
        )
    }

    @Test
    fun `window at a moment and next window`() {
        val bothX = combo("A" to "X", "B" to "X")
        assertEquals(window(6, 0, 6), CombinationEngine.windowAt(bothX, cycles, at(2026, 1, 6, 5, 59)))
        assertNull(CombinationEngine.windowAt(bothX, cycles, at(2026, 1, 6, 6)))
        assertEquals(window(7, 0, 6), CombinationEngine.nextWindow(bothX, cycles, at(2026, 1, 6, 1)))
    }

    @Test
    fun `nothing before a fixed cycle starts`() {
        val bothX = combo("A" to "X", "B" to "X")
        assertEquals(window(5, 0, 6), CombinationEngine.nextWindow(bothX, cycles, at(2025, 12, 1)))
        assertEquals(emptyList<TimeInterval>(), CombinationEngine.windows(bothX, cycles, at(2026, 1, 1), at(2026, 1, 5)))
    }

    @Test
    fun `three conditions with a calendar cycle`() {
        // Weekly: W first 2 days (Mon-Tue), then V.
        val week = calendar("W", CalendarUnit.WEEK, seg("W", 2 * DAY, allDay = true), rest("V", allDay = true))
        val all = (cycles.values + week).associateBy { it.id }
        val combination = combo("A" to "X", "B" to "X", "W" to "W")
        assertEquals(
            listOf(window(5, 0, 6), window(6, 0, 6)),
            CombinationEngine.windows(combination, all, at(2026, 1, 5), at(2026, 1, 12)),
        )
        assertEquals(window(12, 0, 6), CombinationEngine.nextWindow(combination, all, at(2026, 1, 6, 1)))
    }

    @Test
    fun `muted cycles still count`() {
        val muted = cycles + ("A" to a.copy(notificationsEnabled = false))
        assertEquals(window(6, 0, 6), CombinationEngine.windowAt(combo("A" to "X", "B" to "X"), muted, at(2026, 1, 6, 1)))
    }

    @Test
    fun `problems make the combination inactive`() {
        fun problem(combination: Combination, all: Map<String, Cycle> = cycles) = CombinationEngine.problem(combination, all)
        assertEquals(CombinationProblem.TOO_FEW_CONDITIONS, problem(combo("A" to "X")))
        assertEquals(CombinationProblem.SAME_CYCLE_TWICE, problem(combo("A" to "X", "A" to "Y")))
        assertEquals(CombinationProblem.MISSING_CYCLE, problem(combo("A" to "X", "Q" to "X")))
        assertEquals(CombinationProblem.PHASE_NOT_IN_CYCLE, problem(combo("A" to "X", "B" to "Y")))
        assertEquals(
            CombinationProblem.ARCHIVED_CYCLE,
            problem(combo("A" to "X", "B" to "X"), cycles + ("B" to b.copy(archived = true))),
        )
        assertNull(problem(combo("A" to "X", "B" to "X")))
        val broken = combo("A" to "X")
        assertEquals(emptyList<TimeInterval>(), CombinationEngine.windows(broken, cycles, start, start.plusDays(3)))
        assertNull(CombinationEngine.nextWindow(broken, cycles, start))
    }

    @Test
    fun `never meeting phases give no next window`() {
        // C: X 0-6 then Y, every day. D: Y 0-6 then X: X is never at the same time in both.
        val c = fixed("C", start, DAY, seg("X", 6 * HOUR), rest("Y"))
        val d = fixed("D", start, DAY, seg("Y", 6 * HOUR), rest("X"))
        val all = listOf(c, d).associateBy { it.id }
        assertNull(CombinationEngine.nextWindow(combo("C" to "X", "D" to "X"), all, start))
    }

    @Test
    fun `intersect splits and joins intervals`() {
        val a = listOf(window(6, 0, 10), window(6, 12, 20))
        val b = listOf(window(6, 5, 14), window(6, 18, 22))
        assertEquals(
            listOf(window(6, 5, 10), window(6, 12, 14), window(6, 18, 20)),
            CombinationEngine.intersect(a, b),
        )
    }
}
