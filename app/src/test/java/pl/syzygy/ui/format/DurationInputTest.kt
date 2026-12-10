package pl.syzygy.ui.format

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DurationInputTest {

    @Test
    fun `amount times unit gives minutes`() {
        assertEquals(90L, DurationInput("90", DurationUnit.MINUTES).minutes)
        assertEquals(180L, DurationInput("3", DurationUnit.HOURS).minutes)
        assertEquals(2880L, DurationInput(" 2 ", DurationUnit.DAYS).minutes)
        assertEquals(0L, DurationInput("0", DurationUnit.DAYS).minutes)
    }

    @Test
    fun `invalid amounts give null`() {
        assertNull(DurationInput("", DurationUnit.DAYS).minutes)
        assertNull(DurationInput("abc", DurationUnit.DAYS).minutes)
        assertNull(DurationInput("-1", DurationUnit.DAYS).minutes)
        assertNull(DurationInput("9223372036854775807", DurationUnit.DAYS).minutes) // overflow
    }

    @Test
    fun `minutes are shown in the largest whole unit`() {
        assertEquals(DurationInput("3", DurationUnit.DAYS), DurationInput.of(3 * 1440))
        assertEquals(DurationInput("36", DurationUnit.HOURS), DurationInput.of(36 * 60))
        assertEquals(DurationInput("90", DurationUnit.MINUTES), DurationInput.of(90))
    }
}
