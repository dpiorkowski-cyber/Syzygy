package pl.syzygy.domain.time

import org.junit.Assert.assertEquals
import org.junit.Test
import pl.syzygy.domain.DAY
import pl.syzygy.domain.HOUR
import pl.syzygy.domain.WARSAW
import pl.syzygy.domain.at
import pl.syzygy.domain.calendar
import pl.syzygy.domain.clockAt
import pl.syzygy.domain.fixed
import pl.syzygy.domain.model.CalendarUnit
import pl.syzygy.domain.rest
import pl.syzygy.domain.seg
import java.time.Duration
import java.time.Instant

/**
 * DST changes in Poland (Europe/Warsaw): 2026-03-29 (02:00 -> 03:00) and 2026-10-25 (03:00 -> 02:00).
 * Phases stay at the same local time; only the real length of the affected segment changes.
 */
class DstTest {

    /** Daily cycle: "Sleep" 0:00-8:00, "Day" the rest. */
    private val daily = fixed("d", at(2026, 3, 1), DAY, seg("Sleep", 8 * HOUR), rest("Day"))

    private fun realHours(start: java.time.LocalDateTime, end: java.time.LocalDateTime) =
        Duration.between(start.toInstantIn(WARSAW), end.toInstantIn(WARSAW)).toMinutes() / 60.0

    @Test
    fun `March - phase starts at 8 00 local time before, on and after the change`() {
        for (day in 28..30) {
            val occ = TimeEngine.occurrences(daily, at(2026, 3, day), at(2026, 3, day + 1))
            assertEquals(at(2026, 3, day, 8), occ.single { it.phaseId == "Day" }.start)
        }
    }

    @Test
    fun `March - the night with the change lasts 7 real hours`() {
        val sleep = TimeEngine.occurrenceAt(daily, at(2026, 3, 29, 1))!!
        assertEquals(at(2026, 3, 29, 0), sleep.start)
        assertEquals(at(2026, 3, 29, 8), sleep.end)
        assertEquals(7.0, realHours(sleep.start, sleep.end), 0.0)
    }

    @Test
    fun `March - clock after the jump gives the right local time`() {
        // 01:30 UTC = 03:30 CEST, right after the jump.
        val now = clockAt("2026-03-29T01:30:00Z").localNow()
        assertEquals(at(2026, 3, 29, 3, 30), now)
        assertEquals("Sleep", TimeEngine.occurrenceAt(daily, now)!!.phaseId)
        // 06:00 UTC = 08:00 CEST: "Day" begins exactly now.
        val eight = clockAt("2026-03-29T06:00:00Z").localNow()
        assertEquals("Day", TimeEngine.occurrenceAt(daily, eight)!!.phaseId)
    }

    @Test
    fun `March - a missing local time moves forward for alarms`() {
        assertEquals(Instant.parse("2026-03-29T01:30:00Z"), at(2026, 3, 29, 2, 30).toInstantIn(WARSAW))
    }

    @Test
    fun `October - phase starts at 8 00 local time and the night lasts 9 real hours`() {
        for (day in 24..26) {
            val occ = TimeEngine.occurrences(daily, at(2026, 10, day), at(2026, 10, day + 1))
            assertEquals(at(2026, 10, day, 8), occ.single { it.phaseId == "Day" }.start)
        }
        val sleep = TimeEngine.occurrenceAt(daily, at(2026, 10, 25, 1))!!
        assertEquals(9.0, realHours(sleep.start, sleep.end), 0.0)
    }

    @Test
    fun `October - the repeated hour maps to the same segment both times`() {
        // 00:30 UTC = 02:30 CEST (first time), 01:30 UTC = 02:30 CET (second time).
        val first = clockAt("2026-10-25T00:30:00Z").localNow()
        val second = clockAt("2026-10-25T01:30:00Z").localNow()
        assertEquals(at(2026, 10, 25, 2, 30), first)
        assertEquals(first, second)
        assertEquals(TimeEngine.occurrenceAt(daily, first), TimeEngine.occurrenceAt(daily, second))
    }

    @Test
    fun `October - a repeated local time takes the earlier moment for alarms`() {
        assertEquals(Instant.parse("2026-10-25T00:30:00Z"), at(2026, 10, 25, 2, 30).toInstantIn(WARSAW))
    }

    @Test
    fun `week with the change still ends on Monday at midnight`() {
        val weekly = calendar("w", CalendarUnit.WEEK, seg("A", DAY), rest("B"))
        val march = TimeEngine.occurrences(weekly, at(2026, 3, 23), at(2026, 3, 30))
        assertEquals(at(2026, 3, 30), march.last().end)
        assertEquals(6 * 24 - 1.0, realHours(march.last().start, march.last().end), 0.0)

        val october = TimeEngine.occurrences(weekly, at(2026, 10, 19), at(2026, 10, 26))
        assertEquals(at(2026, 10, 26), october.last().end)
        assertEquals(6 * 24 + 1.0, realHours(october.last().start, october.last().end), 0.0)
    }
}
