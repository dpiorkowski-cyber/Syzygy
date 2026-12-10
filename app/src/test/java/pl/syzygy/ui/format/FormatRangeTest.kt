package pl.syzygy.ui.format

import org.junit.Assert.assertEquals
import org.junit.Test
import pl.syzygy.domain.at

class FormatRangeTest {

    @Test
    fun `whole days show the last day, not the exclusive end`() {
        assertEquals("10 gru 2026" to "6 sty 2027", formatRange(at(2026, 12, 10), at(2027, 1, 7)))
    }

    @Test
    fun `ranges with hours show date and time`() {
        assertEquals(
            "10 gru 2026, 06:00" to "11 gru 2026",
            formatRange(at(2026, 12, 10, 6), at(2026, 12, 11)),
        )
    }
}
