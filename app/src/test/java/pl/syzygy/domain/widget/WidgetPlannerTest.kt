package pl.syzygy.domain.widget

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import pl.syzygy.domain.DAY
import pl.syzygy.domain.HOUR
import pl.syzygy.domain.at
import pl.syzygy.domain.fixed
import pl.syzygy.domain.model.Combination
import pl.syzygy.domain.model.CombinationCondition
import pl.syzygy.domain.phase
import pl.syzygy.domain.rest
import pl.syzygy.domain.seg

class WidgetPlannerTest {

    private val start = at(2026, 1, 5)

    // A: X 0-8, Y 8-24 every day. B: X 0-6, Z 6-12, again every 12 h.
    private val a = fixed("A", start, DAY, seg("X", 8 * HOUR), rest("Y"))
    private val b = fixed("B", start, 12 * HOUR, seg("X", 6 * HOUR), rest("Z"))
    private val phases = listOf(phase("X"), phase("Y"), phase("Z"))
    private val bothX = Combination("k", "Oba w X", listOf(CombinationCondition("A", "X"), CombinationCondition("B", "X")))

    @Test
    fun `shows the same overlaps as the Now bar, open combinations and the first cycles`() {
        val now = at(2026, 1, 6, 3)
        val snapshot = WidgetPlanner.build(listOf(a, b), phases, listOf(bothX), now, maxRows = 1)

        assertEquals(listOf(WidgetOverlap("X", 2)), snapshot.overlaps)
        assertEquals(listOf(WidgetCombination("k", at(2026, 1, 6, 6))), snapshot.combinations)
        assertEquals(listOf("A"), snapshot.rows.map { it.cycle.id })
        assertEquals(1, snapshot.hiddenCycles)
        // B leaves X at 6:00: the overlap and the combination end then.
        assertEquals(at(2026, 1, 6, 6), snapshot.nextRefresh)
    }

    @Test
    fun `nothing active outside the common part`() {
        val snapshot = WidgetPlanner.build(listOf(a, b), phases, listOf(bothX), at(2026, 1, 6, 7), maxRows = 4)

        assertTrue(snapshot.overlaps.isEmpty())
        assertTrue(snapshot.combinations.isEmpty())
        assertEquals(2, snapshot.rows.size)
        assertEquals(0, snapshot.hiddenCycles)
        assertEquals(at(2026, 1, 6, 8), snapshot.nextRefresh)
    }

    @Test
    fun `a cycle starting later refreshes the widget at its start`() {
        val later = fixed("C", at(2026, 1, 6, 5), DAY, seg("X", 8 * HOUR), rest("Y"))
        val snapshot = WidgetPlanner.build(listOf(a, later), phases, emptyList(), at(2026, 1, 6, 3))
        assertEquals(at(2026, 1, 6, 5), snapshot.nextRefresh)
    }

    @Test
    fun `muted cycles do not overlap, archived cycles are not shown`() {
        val muted = b.copy(notificationsEnabled = false)
        val archived = a.copy(id = "Z", archived = true)
        val snapshot = WidgetPlanner.build(listOf(a, muted, archived), phases, emptyList(), at(2026, 1, 6, 3))

        assertTrue(snapshot.overlaps.isEmpty())
        assertEquals(listOf("A", "B"), snapshot.rows.map { it.cycle.id })
    }
}
