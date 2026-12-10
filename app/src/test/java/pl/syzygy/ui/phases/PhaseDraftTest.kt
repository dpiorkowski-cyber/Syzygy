package pl.syzygy.ui.phases

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import pl.syzygy.domain.phase
import pl.syzygy.ui.format.DurationInput
import pl.syzygy.ui.format.DurationUnit

class PhaseDraftTest {

    private val catalog = listOf(phase("p1").copy(name = "Szczyt"), phase("p2").copy(name = "Spadek"))

    @Test
    fun `valid draft becomes a phase with lead time in minutes`() {
        val draft = PhaseDraft.new(catalog, name = "  Regeneracja ").copy(
            notifyOnEntry = true,
            overlapThreshold = 3,
            leadTime = DurationInput("1", DurationUnit.DAYS),
        )
        assertTrue(draft.errors(catalog).isEmpty())
        val phase = draft.toPhase { "new-id" }
        assertEquals("new-id", phase.id)
        assertEquals("Regeneracja", phase.name)
        assertEquals(1440, phase.leadTimeMin)
        assertEquals(3, phase.overlapThreshold)
    }

    @Test
    fun `blank and duplicate names are rejected, case-insensitively`() {
        assertEquals(listOf(PhaseDraftError.BLANK_NAME), PhaseDraft.new(catalog, name = " ").errors(catalog))
        assertEquals(listOf(PhaseDraftError.DUPLICATE_NAME), PhaseDraft.new(catalog, name = "szczyt").errors(catalog))
        // Editing a phase may keep its own name.
        assertTrue(PhaseDraft.from(catalog[0]).errors(catalog).isEmpty())
    }

    @Test
    fun `threshold below 2 and bad lead time are rejected`() {
        val draft = PhaseDraft.new(catalog, name = "X").copy(
            overlapThreshold = 1,
            leadTime = DurationInput("", DurationUnit.HOURS),
        )
        assertEquals(listOf(PhaseDraftError.INVALID_THRESHOLD, PhaseDraftError.INVALID_LEAD_TIME), draft.errors(catalog))
    }

    @Test
    fun `new phase gets a color and icon not used yet`() {
        val used = catalog.mapIndexed { i, p -> p.copy(color = PhaseStyle.colors[i], icon = PhaseStyle.icons[i]) }
        val draft = PhaseDraft.new(used)
        assertEquals(PhaseStyle.colors[2], draft.color)
        assertEquals(PhaseStyle.icons[2], draft.icon)
    }

    @Test
    fun `existing phase round trips through the draft`() {
        val original = catalog[0].copy(leadTimeMin = 90, notifyOnOverlap = true, overlapThreshold = 4)
        assertEquals(original, PhaseDraft.from(original).toPhase { error("id must be kept") })
    }
}
