package pl.syzygy.ui.cycles

import pl.syzygy.domain.model.TimeInterval
import pl.syzygy.domain.model.TimelineWindow
import java.time.LocalDateTime

/**
 * The shared window of the main screen's timelines. It starts a little before today, so the "now" line
 * sits near the left edge and most of the window shows what is coming:
 * week = yesterday + 6 days, month = 3 days back + 27 ahead, year = 30 days back + 335 ahead.
 */
fun TimelineWindow.rangeAround(now: LocalDateTime): TimeInterval {
    val today = now.toLocalDate().atStartOfDay()
    val (back, total) = when (this) {
        TimelineWindow.WEEK -> 1L to 7L
        TimelineWindow.MONTH -> 3L to 30L
        TimelineWindow.YEAR -> 30L to 365L
    }
    val from = today.minusDays(back)
    return TimeInterval(from, from.plusDays(total))
}
