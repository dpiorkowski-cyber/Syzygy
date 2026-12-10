package pl.syzygy.domain.time

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

class DeviceClockTest {
    private val instant = Instant.parse("2026-12-10T12:00:00Z")

    @Test
    fun `follows zone changes without being recreated`() {
        var zone = ZoneId.of("Europe/Warsaw")
        val clock = DeviceClock(zoneProvider = { zone }, instantProvider = { instant })

        assertEquals(LocalDateTime.of(2026, 12, 10, 13, 0), LocalDateTime.now(clock))

        zone = ZoneId.of("Asia/Tokyo")
        assertEquals(LocalDateTime.of(2026, 12, 10, 21, 0), LocalDateTime.now(clock))
    }

    @Test
    fun `withZone gives a fixed clock in the requested zone`() {
        val clock = DeviceClock(zoneProvider = { ZoneId.of("Europe/Warsaw") }, instantProvider = { instant })
        val utc = clock.withZone(ZoneId.of("UTC"))
        assertEquals(ZoneId.of("UTC"), utc.zone)
        assertEquals(instant, utc.instant())
    }
}
