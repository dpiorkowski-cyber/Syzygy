package pl.syzygy.domain

import pl.syzygy.domain.model.CalendarUnit
import pl.syzygy.domain.model.Cycle
import pl.syzygy.domain.model.Phase
import pl.syzygy.domain.model.Segment
import pl.syzygy.domain.model.TimeType
import java.time.Clock
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * Helpers for domain tests. Every test sets the zone and the clock explicitly,
 * so results never depend on the computer's time zone.
 */
const val MIN = 1L
const val HOUR = 60L
const val DAY = 24 * HOUR

val WARSAW: ZoneId = ZoneId.of("Europe/Warsaw")

fun at(year: Int, month: Int, day: Int, hour: Int = 0, minute: Int = 0): LocalDateTime =
    LocalDateTime.of(year, month, day, hour, minute)

fun clockAt(instant: String, zone: ZoneId = WARSAW): Clock = Clock.fixed(Instant.parse(instant), zone)

private var segmentCounter = 0

fun seg(
    phaseId: String,
    durationMin: Long = 0,
    allDay: Boolean = false,
    fillsRest: Boolean = false,
    id: String = "s${++segmentCounter}",
) = Segment(id = id, phaseId = phaseId, durationMin = durationMin, allDay = allDay, fillsRest = fillsRest)

fun rest(phaseId: String, allDay: Boolean = false, id: String = "s${++segmentCounter}") =
    seg(phaseId, allDay = allDay, fillsRest = true, id = id)

fun fixed(
    id: String,
    start: LocalDateTime,
    lengthMin: Long,
    vararg segments: Segment,
    notificationsEnabled: Boolean = true,
    archived: Boolean = false,
) = Cycle(
    id = id,
    name = id,
    timeType = TimeType.FIXED,
    segments = segments.toList(),
    lengthMin = lengthMin,
    start = start,
    notificationsEnabled = notificationsEnabled,
    archived = archived,
)

fun calendar(id: String, unit: CalendarUnit, vararg segments: Segment) = Cycle(
    id = id,
    name = id,
    timeType = TimeType.CALENDAR,
    segments = segments.toList(),
    calendarUnit = unit,
)

fun phase(id: String, threshold: Int = 2) = Phase(id = id, name = id, color = 0, icon = "", overlapThreshold = threshold)
