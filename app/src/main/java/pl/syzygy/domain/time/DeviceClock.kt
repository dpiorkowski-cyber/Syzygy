package pl.syzygy.domain.time

import java.time.Clock
import java.time.Instant
import java.time.ZoneId

/**
 * Clock that always uses the phone's current time zone.
 *
 * `Clock.systemDefaultZone()` captures the zone once, so after travel or a zone change it would
 * keep the old one. This clock reads the zone from [zoneProvider] on every call.
 */
class DeviceClock(
    private val zoneProvider: () -> ZoneId = { ZoneId.systemDefault() },
    private val instantProvider: () -> Instant = { Instant.now() },
) : Clock() {
    override fun getZone(): ZoneId = zoneProvider()

    override fun withZone(zone: ZoneId): Clock = fixed(instant(), zone)

    override fun instant(): Instant = instantProvider()
}
