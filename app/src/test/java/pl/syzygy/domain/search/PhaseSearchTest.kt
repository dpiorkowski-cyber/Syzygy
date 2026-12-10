package pl.syzygy.domain.search

import org.junit.Assert.assertEquals
import org.junit.Test
import pl.syzygy.domain.DAY
import pl.syzygy.domain.HOUR
import pl.syzygy.domain.at
import pl.syzygy.domain.fixed
import pl.syzygy.domain.model.TimeInterval
import pl.syzygy.domain.rest
import pl.syzygy.domain.seg

class PhaseSearchTest {

    private val day = at(2026, 12, 10)
    private fun h(hour: Int) = day.plusHours(hour.toLong())

    private val a = fixed("A", day, DAY, seg("X", 10 * HOUR), rest("O"))
    private val b = fixed("B", day, DAY, seg("O", 2 * HOUR), seg("X", 6 * HOUR), rest("O"))
    private val c = fixed("C", day, DAY, seg("O", 4 * HOUR), seg("X", 2 * HOUR), rest("O"), notificationsEnabled = false)
    private val noX = fixed("N", day, DAY, rest("O"))
    private val archived = fixed("Z", day, DAY, seg("X", 10 * HOUR), rest("O"), archived = true)
    private val all = listOf(c, noX, archived, b, a)

    @Test
    fun `selected day returns cycles in the phase with correct intervals`() {
        val (from, to) = PhaseSearch.dayRange(day.toLocalDate())
        val results = PhaseSearch.search(all, "X", from, to)

        assertEquals(listOf("A", "B", "C"), results.map { it.cycle.id })
        assertEquals(listOf(TimeInterval(h(0), h(10))), results[0].intervals)
        assertEquals(listOf(TimeInterval(h(2), h(8))), results[1].intervals)
        assertEquals(listOf(TimeInterval(h(4), h(6))), results[2].intervals)
    }

    @Test
    fun `next entry for each cycle`() {
        val (from, to) = PhaseSearch.dayRange(day.toLocalDate())
        val results = PhaseSearch.search(all, "X", from, to).associateBy { it.cycle.id }
        // A enters "X" exactly at the range start, so the next entry is the following day.
        assertEquals(h(24), results.getValue("A").nextEntry)
        assertEquals(h(2), results.getValue("B").nextEntry)
        assertEquals(h(4), results.getValue("C").nextEntry)
    }

    @Test
    fun `now - only cycles in the phase at this moment`() {
        val atFive = PhaseSearch.search(all, "X", h(5), h(5).plusMinutes(1))
        assertEquals(listOf("A", "B", "C"), atFive.map { it.cycle.id }.sorted())

        val atNine = PhaseSearch.search(all, "X", h(9), h(9).plusMinutes(1))
        assertEquals(listOf("A"), atNine.map { it.cycle.id })
        assertEquals(h(24), atNine.single().nextEntry)
    }

    @Test
    fun `date range spanning several days`() {
        val results = PhaseSearch.search(listOf(b), "X", day, day.plusDays(3))
        assertEquals(3, results.single().intervals.size)
        assertEquals(TimeInterval(h(50), h(56)), results.single().intervals.last())
    }

    @Test
    fun `stay made of several segments is shown whole, also beyond the searched range`() {
        // "X" for 10 h + 5 h back to back, then "O". Searching "now" in the first segment shows 0-15 h.
        val twoSegments = fixed("T", day, DAY, seg("X", 10 * HOUR), seg("X", 5 * HOUR), rest("O"))
        val result = PhaseSearch.search(listOf(twoSegments), "X", h(3), h(3).plusMinutes(1)).single()
        assertEquals(listOf(TimeInterval(h(0), h(15))), result.intervals)
        assertEquals(h(24), result.nextEntry)
        assertEquals(false, result.alwaysInPhase)
    }

    @Test
    fun `stay crossing the period boundary is merged`() {
        // "X" at the end of one period and the start of the next: 20-24 h + 0-2 h of the next day.
        val wrap = fixed("W", day, DAY, seg("X", 2 * HOUR), seg("O", 18 * HOUR), rest("X"))
        val result = PhaseSearch.search(listOf(wrap), "X", h(25), h(25).plusMinutes(1)).single()
        assertEquals(listOf(TimeInterval(h(20), h(26))), result.intervals)
    }

    @Test
    fun `cycle with only this phase is marked as always in phase`() {
        val single = fixed("S", day, DAY, rest("X"))
        val result = PhaseSearch.search(listOf(single), "X", h(30), h(30).plusMinutes(1)).single()
        assertEquals(true, result.alwaysInPhase)
        assertEquals(null, result.nextEntry)
    }
}
