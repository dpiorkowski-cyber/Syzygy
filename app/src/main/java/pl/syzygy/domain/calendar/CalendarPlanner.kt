package pl.syzygy.domain.calendar

import pl.syzygy.domain.model.Cycle
import pl.syzygy.domain.model.Phase
import pl.syzygy.domain.time.TimeEngine
import java.time.LocalDate
import java.time.LocalDateTime

/** One event wanted in the "Syzygy" calendar: one occurrence of one segment. */
data class CalendarEventSpec(
    val segmentId: String,
    val occurrenceStart: LocalDateTime,
    val start: LocalDateTime,
    val end: LocalDateTime,
    val allDay: Boolean,
    val phaseId: String,
    val cycleId: String,
)

/** An event already written to the calendar ("WpisKalendarza"). */
data class CalendarEntry(
    val segmentId: String,
    val occurrenceStart: LocalDateTime,
    val eventId: Long,
)

/** What to change in the calendar to match the plan. */
data class CalendarDiff(
    val insert: List<CalendarEventSpec>,
    /** Existing events to rewrite (the cycle may have changed its name, phase or times). */
    val update: List<Pair<CalendarEntry, CalendarEventSpec>>,
    val delete: List<CalendarEntry>,
)

/**
 * Calendar export (SPEC.md "Eksport do kalendarza"): occurrences of segments from today for [horizonWeeks]
 * weeks. Archived cycles are skipped; muted ones are exported (muting only concerns notifications).
 */
object CalendarPlanner {

    /**
     * At most this many events per cycle (the nearest ones). A daily cycle for 8 weeks needs about a hundred;
     * a cycle of a few minutes would otherwise flood the calendar with tens of thousands.
     */
    const val MAX_EVENTS_PER_CYCLE = 1000

    fun plan(cycles: List<Cycle>, today: LocalDate, horizonWeeks: Int): List<CalendarEventSpec> {
        val from = today.atStartOfDay()
        val to = today.plusWeeks(horizonWeeks.toLong()).atStartOfDay()
        return cycles.filter { !it.archived }.flatMap { cycle ->
            TimeEngine.occurrences(cycle, from, to).take(MAX_EVENTS_PER_CYCLE).map { occurrence ->
                CalendarEventSpec(
                    segmentId = occurrence.segment.id,
                    occurrenceStart = occurrence.start,
                    start = occurrence.start,
                    end = occurrence.end,
                    allDay = occurrence.segment.allDay,
                    phaseId = occurrence.phaseId,
                    cycleId = cycle.id,
                )
            }
        }
    }

    /** Event title from SPEC.md: "Regeneracja · Trening". */
    fun title(phase: Phase?, cycle: Cycle?): String =
        listOfNotNull(phase?.name, cycle?.name).joinToString(" · ")

    /**
     * Matches existing events with the plan by (segment, occurrence start). Past events of segments that still
     * exist stay in the calendar as history; events of deleted segments and future events that are no longer
     * planned are removed.
     */
    fun diff(
        existing: List<CalendarEntry>,
        planned: List<CalendarEventSpec>,
        existingSegmentIds: Set<String>,
        today: LocalDate,
    ): CalendarDiff {
        val from = today.atStartOfDay()
        val byKey = existing.associateBy { it.segmentId to it.occurrenceStart }
        val plannedKeys = planned.mapTo(hashSetOf()) { it.segmentId to it.occurrenceStart }
        return CalendarDiff(
            insert = planned.filter { (it.segmentId to it.occurrenceStart) !in byKey },
            update = planned.mapNotNull { spec -> byKey[spec.segmentId to spec.occurrenceStart]?.let { it to spec } },
            delete = existing.filter { entry ->
                (entry.segmentId to entry.occurrenceStart) !in plannedKeys &&
                    (entry.segmentId !in existingSegmentIds || entry.occurrenceStart >= from)
            },
        )
    }
}
