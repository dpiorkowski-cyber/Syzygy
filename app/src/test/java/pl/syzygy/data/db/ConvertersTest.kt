package pl.syzygy.data.db

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDateTime

class ConvertersTest {
    private val converters = Converters()

    @Test
    fun `local date time round trips through text`() {
        val value = LocalDateTime.of(2028, 2, 29, 8, 30)
        val text = converters.localDateTimeToString(value)
        assertEquals("2028-02-29T08:30", text)
        assertEquals(value, converters.stringToLocalDateTime(text))
    }

    @Test
    fun `null stays null`() {
        assertNull(converters.localDateTimeToString(null))
        assertNull(converters.stringToLocalDateTime(null))
    }
}
