package pl.syzygy.ui.cycleform

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import pl.syzygy.domain.DAY
import pl.syzygy.domain.HOUR
import pl.syzygy.domain.at
import pl.syzygy.domain.calendar
import pl.syzygy.domain.fixed
import pl.syzygy.domain.model.CalendarUnit
import pl.syzygy.domain.model.TimeType
import pl.syzygy.domain.rest
import pl.syzygy.domain.seg
import pl.syzygy.domain.validation.CycleValidationError
import pl.syzygy.ui.format.DurationInput
import pl.syzygy.ui.format.DurationUnit
import java.time.LocalDate
import java.time.LocalTime

class CycleDraftTest {

    private val today = LocalDate.of(2026, 12, 10)
    private var keys = 0
    private fun key() = "k${++keys}"

    private fun newDraft() = CycleDraft.new(today, key()).copy(name = "Trening")

    @Test
    fun `new draft is a 28-day fixed cycle from today with one segment filling it`() {
        val cycle = newDraft().withSegment(0) { it.copy(phaseId = "A") }.toCycle { "id" }
        assertEquals(TimeType.FIXED, cycle.timeType)
        assertEquals(28 * DAY, cycle.lengthMin)
        assertEquals(at(2026, 12, 10), cycle.start)
        assertTrue(cycle.segments.single().fillsRest)
        assertTrue(newDraft().withSegment(0) { it.copy(phaseId = "A") }.errors().isEmpty())
    }

    @Test
    fun `missing phase and blank name are reported`() {
        val errors = CycleDraft.new(today, key()).errors()
        assertTrue(FormError.MissingPhase(0) in errors)
        assertTrue(FormError.Domain(CycleValidationError.BlankName) in errors)
    }

    @Test
    fun `calendar cycle - last segment always fills the rest, also after adding, moving and removing`() {
        var draft = newDraft().withTimeType(TimeType.CALENDAR)
        assertTrue(draft.segments.single().fillsRest)

        draft = draft.withNewSegment(key(), "B") // goes before the last one
        assertEquals(listOf(false, true), draft.segments.map { it.fillsRest })
        assertEquals("B", draft.segments[0].phaseId)

        draft = draft.withSegmentMoved(0, +1)
        assertEquals(listOf(false, true), draft.segments.map { it.fillsRest })
        assertEquals("B", draft.segments[1].phaseId)

        draft = draft.withoutSegment(0)
        assertTrue(draft.segments.single().fillsRest)
        // "Fills the rest" cannot be changed by hand in a calendar cycle.
        assertEquals(draft, draft.withFillsRest(0, false))
    }

    @Test
    fun `fixed cycle - only one segment fills the rest`() {
        var draft = newDraft().withNewSegment(key(), "B").withNewSegment(key(), "C")
        draft = draft.withFillsRest(2, true)
        assertEquals(listOf(false, false, true), draft.segments.map { it.fillsRest })
        draft = draft.withFillsRest(2, false)
        assertEquals(listOf(false, false, false), draft.segments.map { it.fillsRest })
    }

    @Test
    fun `switching to calendar and back keeps the typed length and start`() {
        val draft = newDraft().copy(length = DurationInput("10", DurationUnit.DAYS), startTime = LocalTime.of(6, 0))
        val back = draft.withTimeType(TimeType.CALENDAR).withTimeType(TimeType.FIXED)
        assertEquals(draft.length, back.length)
        assertEquals(draft.startTime, back.startTime)
        // Calendar fields are not saved for a fixed cycle and the other way round.
        val calendar = draft.withTimeType(TimeType.CALENDAR).toCycle { "id" }
        assertEquals(null, calendar.lengthMin)
        assertEquals(null, calendar.start)
        assertEquals(CalendarUnit.WEEK, calendar.calendarUnit)
    }

    @Test
    fun `all day switches the duration to whole days`() {
        val draft = newDraft()
            .withNewSegment(key(), "B")
            .withSegment(1) { it.copy(duration = DurationInput("36", DurationUnit.HOURS)) }
            .withAllDay(1, true)
        assertEquals(DurationInput("1", DurationUnit.DAYS), draft.segments[1].duration)
        assertTrue(draft.segments[1].allDay)
    }

    @Test
    fun `segments of a month cycle too long for February block saving`() {
        val draft = newDraft()
            .withTimeType(TimeType.CALENDAR)
            .copy(calendarUnit = CalendarUnit.MONTH)
            .withNewSegment(key(), "A")
            .withSegment(0) { it.copy(duration = DurationInput("28", DurationUnit.DAYS)) }
            .withSegment(1) { it.copy(phaseId = "B") }
        assertEquals(
            listOf(FormError.Domain(CycleValidationError.SegmentsTooLongForPeriod(CalendarUnit.MONTH, 28 * DAY, 28 * DAY))),
            draft.errors(),
        )
    }

    @Test
    fun `existing cycles round trip through the draft`() {
        val fixedCycle = fixed("c1", at(2026, 3, 1, 6), DAY, seg("A", 90), rest("B"), seg("C", 2 * HOUR)).copy(sortOrder = 3)
        assertEquals(fixedCycle, CycleDraft.from(fixedCycle, today).toCycle { error("id must be kept") })

        val calendarCycle = calendar("c2", CalendarUnit.YEAR, seg("A", 59 * DAY, allDay = true), rest("B", allDay = true))
        assertEquals(calendarCycle, CycleDraft.from(calendarCycle, today).toCycle { error("id must be kept") })
    }
}
