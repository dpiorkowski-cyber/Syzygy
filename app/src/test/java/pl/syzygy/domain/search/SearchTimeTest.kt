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
import java.time.LocalDate

class SearchTimeTest {

    private val now = at(2026, 12, 10, 14, 30)

    @Test
    fun `now is the current minute`() {
        assertEquals(TimeInterval(now, now.plusMinutes(1)), SearchTime.Now.range(now))
    }

    @Test
    fun `moment is the given minute, whatever now is`() {
        val moment = at(2026, 12, 12, 8, 0)
        assertEquals(TimeInterval(moment, moment.plusMinutes(1)), SearchTime.Moment(moment).range(now))
    }

    @Test
    fun `day is the whole local day`() {
        val range = SearchTime.Day(LocalDate.of(2027, 2, 28)).range(now)
        assertEquals(TimeInterval(at(2027, 2, 28), at(2027, 3, 1)), range)
    }

    @Test
    fun `range includes both days and accepts reverse order`() {
        val expected = TimeInterval(at(2026, 12, 30), at(2027, 1, 3))
        assertEquals(expected, SearchTime.Range(LocalDate.of(2026, 12, 30), LocalDate.of(2027, 1, 2)).range(now))
        assertEquals(expected, SearchTime.Range(LocalDate.of(2027, 1, 2), LocalDate.of(2026, 12, 30)).range(now))
    }

    @Test
    fun `counts per phase now skip archived and include muted`() {
        val day = at(2026, 12, 10)
        val cycles = listOf(
            fixed("A", day, DAY, seg("X", 10 * HOUR), rest("O")),
            fixed("B", day, DAY, seg("X", 10 * HOUR), rest("O"), notificationsEnabled = false),
            fixed("C", day, DAY, seg("O", 10 * HOUR), rest("X")),
            fixed("Z", day, DAY, seg("X", 10 * HOUR), rest("O"), archived = true),
            fixed("Later", day.plusDays(5), DAY, rest("X")),
        )
        assertEquals(mapOf("X" to 2, "O" to 1), PhaseSearch.countsAt(cycles, day.plusHours(5)))
        assertEquals(mapOf("O" to 2, "X" to 1), PhaseSearch.countsAt(cycles, day.plusHours(12)))
    }
}
