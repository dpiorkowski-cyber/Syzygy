package pl.syzygy.notify

import androidx.test.core.app.ApplicationProvider
import android.content.Context
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import pl.syzygy.domain.DAY
import pl.syzygy.domain.HOUR
import pl.syzygy.domain.at
import pl.syzygy.domain.fixed
import pl.syzygy.domain.notify.DailySummary
import pl.syzygy.domain.notify.DailySummaryPlanner
import pl.syzygy.domain.notify.NotificationPlanner
import pl.syzygy.domain.phase
import pl.syzygy.domain.rest
import pl.syzygy.domain.seg
import java.time.LocalTime

/** Texts of the daily summary notification, with the Polish plurals. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "pl")
class SummaryTextTest {

    private val resources = ApplicationProvider.getApplicationContext<Context>().resources
    private val day = at(2026, 12, 10)
    private val x = phase("X").copy(name = "Regeneracja", notifyOnEntry = true)

    private fun texts(vararg cycles: pl.syzygy.domain.model.Cycle) =
        NotificationTexts(resources, mapOf(x.id to x), cycles.associateBy { it.id })

    @Test
    fun `empty day`() {
        val text = texts().summary(DailySummary(day.plusHours(8), emptyList()))
        assertEquals("Dziś bez zdarzeń", text.title)
    }

    @Test
    fun `lines with the time, next day marked tomorrow`() {
        // "X" at 6:00 and at 20:00 every day.
        val a = fixed("A", day, DAY, seg("O", 6 * HOUR), seg("X", HOUR), seg("O", 13 * HOUR), seg("X", HOUR), rest("O"))
            .copy(name = "Trening")
        val now = day.plusHours(7)
        val summary = DailySummaryPlanner.next(now, LocalTime.of(8, 0), NotificationPlanner.plan(listOf(a), listOf(x), now))

        val text = texts(a).summary(summary)

        assertEquals("Dziś: 2 zdarzenia", text.title)
        assertEquals("20:00 · Regeneracja: Trening\njutro 06:00 · Regeneracja: Trening", text.text)
    }

    @Test
    fun `more than seven events are counted`() {
        // Entry into "X" every hour: 24 in the 24 hours.
        val a = fixed("A", day, HOUR, seg("O", 30), rest("X")).copy(name = "Trening")
        val now = day.plusHours(7)
        val summary = DailySummaryPlanner.next(now, LocalTime.of(8, 0), NotificationPlanner.plan(listOf(a), listOf(x), now))

        val text = texts(a).summary(summary)

        assertEquals("Dziś: 24 zdarzenia", text.title)
        val lines = text.text.lines()
        assertEquals(8, lines.size)
        assertTrue(lines.first().startsWith("08:30 "))
        assertEquals("i jeszcze 17", lines.last())
    }
}
