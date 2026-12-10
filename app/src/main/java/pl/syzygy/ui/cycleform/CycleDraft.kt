package pl.syzygy.ui.cycleform

import pl.syzygy.domain.model.CalendarUnit
import pl.syzygy.domain.model.Cycle
import pl.syzygy.domain.model.Segment
import pl.syzygy.domain.model.TimeType
import pl.syzygy.domain.validation.CycleValidationError
import pl.syzygy.domain.validation.CycleValidator
import pl.syzygy.ui.format.DurationInput
import pl.syzygy.ui.format.DurationUnit
import java.time.LocalDate
import java.time.LocalTime

/** One segment row in the cycle form. [key] is the segment id (kept when editing). */
data class SegmentDraft(
    val key: String,
    val phaseId: String?,
    val duration: DurationInput,
    val allDay: Boolean = false,
    val fillsRest: Boolean = false,
)

/** Problems shown under the cycle form. */
sealed interface FormError {
    data class Domain(val error: CycleValidationError) : FormError
    data class MissingPhase(val segmentIndex: Int) : FormError
}

/**
 * Editable state of the cycle form. Both fixed and calendar fields are kept, so switching the time type
 * back and forth does not lose what the user typed. [id] is null for a new cycle.
 *
 * Every change goes through the functions below, which keep two rules:
 * - in a calendar cycle the last segment always fills the rest, and no other does;
 * - in a fixed cycle at most one segment fills the rest.
 */
data class CycleDraft(
    val id: String?,
    val name: String,
    val timeType: TimeType,
    val calendarUnit: CalendarUnit,
    val length: DurationInput,
    val startDate: LocalDate,
    val startTime: LocalTime,
    val segments: List<SegmentDraft>,
    val notificationsEnabled: Boolean = true,
    val sortOrder: Int = 0,
    val archived: Boolean = false,
) {
    val isNew: Boolean get() = id == null

    /** The cycle as it would be saved. Unparsable durations become 0, so validation reports them. */
    fun toCycle(newId: () -> String): Cycle = Cycle(
        id = id ?: newId(),
        name = name.trim(),
        timeType = timeType,
        segments = segments.map { draft ->
            Segment(
                id = draft.key,
                phaseId = draft.phaseId.orEmpty(),
                durationMin = if (draft.fillsRest) 0 else draft.duration.minutes ?: 0,
                allDay = draft.allDay,
                fillsRest = draft.fillsRest,
            )
        },
        calendarUnit = calendarUnit.takeIf { timeType == TimeType.CALENDAR },
        lengthMin = (length.minutes ?: 0).takeIf { timeType == TimeType.FIXED },
        start = startDate.atTime(startTime).takeIf { timeType == TimeType.FIXED },
        notificationsEnabled = notificationsEnabled,
        sortOrder = sortOrder,
        archived = archived,
    )

    fun errors(): List<FormError> {
        val missingPhases = segments.mapIndexedNotNull { i, s -> if (s.phaseId == null) FormError.MissingPhase(i) else null }
        val domain = CycleValidator.validate(toCycle { PREVIEW_ID }).map { FormError.Domain(it) }
        return missingPhases + domain
    }

    // Changes

    fun withTimeType(type: TimeType): CycleDraft = copy(timeType = type).normalized()

    fun withSegment(index: Int, transform: (SegmentDraft) -> SegmentDraft): CycleDraft =
        copy(segments = segments.mapIndexed { i, s -> if (i == index) transform(s) else s }).normalized()

    /** Turning "fills the rest" on for one segment of a fixed cycle turns it off for the others. */
    fun withFillsRest(index: Int, value: Boolean): CycleDraft {
        if (timeType == TimeType.CALENDAR) return this
        return copy(
            segments = segments.mapIndexed { i, s ->
                when {
                    i == index -> s.copy(fillsRest = value)
                    value -> s.copy(fillsRest = false)
                    else -> s
                }
            },
        )
    }

    /** "All day" switches the duration to whole days. */
    fun withAllDay(index: Int, value: Boolean): CycleDraft = withSegment(index) { s ->
        if (!value) {
            s.copy(allDay = false)
        } else {
            val days = ((s.duration.minutes ?: 0) / DurationUnit.DAYS.minutes).coerceAtLeast(1)
            s.copy(allDay = true, duration = DurationInput(days.toString(), DurationUnit.DAYS))
        }
    }

    /** New segment: in a calendar cycle before the last one (which fills the rest), otherwise at the end. */
    fun withNewSegment(key: String, phaseId: String? = null): CycleDraft {
        val segment = SegmentDraft(key, phaseId, DurationInput("1", DurationUnit.DAYS))
        val position = if (timeType == TimeType.CALENDAR && segments.isNotEmpty()) segments.lastIndex else segments.size
        return copy(segments = segments.toMutableList().apply { add(position, segment) }).normalized()
    }

    fun withoutSegment(index: Int): CycleDraft {
        if (segments.size <= 1) return this
        return copy(segments = segments.filterIndexed { i, _ -> i != index }).normalized()
    }

    fun withSegmentMoved(index: Int, delta: Int): CycleDraft {
        val target = index + delta
        if (index !in segments.indices || target !in segments.indices) return this
        val list = segments.toMutableList()
        list.add(target, list.removeAt(index))
        return copy(segments = list).normalized()
    }

    private fun normalized(): CycleDraft = when (timeType) {
        TimeType.CALENDAR -> copy(segments = segments.mapIndexed { i, s -> s.copy(fillsRest = i == segments.lastIndex) })
        TimeType.FIXED -> {
            val firstRest = segments.indexOfFirst { it.fillsRest }
            copy(segments = segments.mapIndexed { i, s -> s.copy(fillsRest = s.fillsRest && i == firstRest) })
        }
    }

    companion object {
        private const val PREVIEW_ID = "preview"

        /** A new fixed cycle: 28 days from today at midnight, one segment filling the whole cycle. */
        fun new(today: LocalDate, firstSegmentKey: String) = CycleDraft(
            id = null,
            name = "",
            timeType = TimeType.FIXED,
            calendarUnit = CalendarUnit.WEEK,
            length = DurationInput("28", DurationUnit.DAYS),
            startDate = today,
            startTime = LocalTime.MIDNIGHT,
            segments = listOf(SegmentDraft(firstSegmentKey, null, DurationInput("1", DurationUnit.DAYS), fillsRest = true)),
        )

        fun from(cycle: Cycle, today: LocalDate) = CycleDraft(
            id = cycle.id,
            name = cycle.name,
            timeType = cycle.timeType,
            calendarUnit = cycle.calendarUnit ?: CalendarUnit.WEEK,
            length = cycle.lengthMin?.let(DurationInput::of) ?: DurationInput("28", DurationUnit.DAYS),
            startDate = cycle.start?.toLocalDate() ?: today,
            startTime = cycle.start?.toLocalTime() ?: LocalTime.MIDNIGHT,
            segments = cycle.segments.map { s ->
                SegmentDraft(
                    key = s.id,
                    phaseId = s.phaseId,
                    duration = if (s.fillsRest) DurationInput("1", DurationUnit.DAYS) else DurationInput.of(s.durationMin),
                    allDay = s.allDay,
                    fillsRest = s.fillsRest,
                )
            },
            notificationsEnabled = cycle.notificationsEnabled,
            sortOrder = cycle.sortOrder,
            archived = cycle.archived,
        )
    }
}
