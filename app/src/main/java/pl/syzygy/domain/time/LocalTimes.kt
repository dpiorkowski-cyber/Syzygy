package pl.syzygy.domain.time

import java.time.Clock
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

/** Current local time from the injected clock. The only way the app should read "now". */
fun Clock.localNow(): LocalDateTime = LocalDateTime.now(this)

/**
 * Real moment of a local time in [zone], e.g. for alarms.
 *
 * During the spring DST gap a missing time (2:30 on the last Sunday of March in Poland) moves forward
 * by the gap (3:30). During the autumn overlap a repeated time (2:30 on the last Sunday of October)
 * takes the earlier of the two moments.
 */
fun LocalDateTime.toInstantIn(zone: ZoneId): Instant = atZone(zone).toInstant()
