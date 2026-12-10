package pl.syzygy.ui.combinations

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import pl.syzygy.domain.DAY
import pl.syzygy.domain.at
import pl.syzygy.domain.fixed
import pl.syzygy.domain.model.Combination
import pl.syzygy.domain.model.CombinationCondition
import pl.syzygy.domain.rest
import pl.syzygy.domain.seg
import pl.syzygy.ui.format.DurationInput
import pl.syzygy.ui.format.DurationUnit

class CombinationDraftTest {

    private val a = fixed("A", at(2026, 1, 5), DAY, seg("X", 60), rest("Y"))
    private val b = fixed("B", at(2026, 1, 5), DAY, seg("X", 60), rest("Z"))

    @Test
    fun `new draft lists what is missing`() {
        assertEquals(
            listOf(CombinationDraftError.BLANK_NAME, CombinationDraftError.INCOMPLETE_CONDITION),
            CombinationDraft().errors(),
        )
    }

    @Test
    fun `complete draft becomes a combination`() {
        val draft = CombinationDraft(name = " Razem ", notify = true, leadTime = DurationInput("2", DurationUnit.HOURS))
            .withCycle(0, a).withPhase(0, "X")
            .withCycle(1, b).withPhase(1, "X")
        assertTrue(draft.errors().isEmpty())
        assertEquals(
            Combination("new", "Razem", listOf(CombinationCondition("A", "X"), CombinationCondition("B", "X")), true, 120),
            draft.toCombination { "new" },
        )
    }

    @Test
    fun `changing the cycle keeps the phase only if the new cycle has it`() {
        val draft = CombinationDraft().withCycle(0, a).withPhase(0, "Y")
        assertEquals(ConditionDraft("B", null), draft.withCycle(0, b).conditions[0])
        val withX = draft.withPhase(0, "X")
        assertEquals(ConditionDraft("B", "X"), withX.withCycle(0, b).conditions[0])
    }

    @Test
    fun `same cycle twice and too few conditions are errors`() {
        val twice = CombinationDraft(name = "k").withCycle(0, a).withPhase(0, "X").withCycle(1, a).withPhase(1, "Y")
        assertEquals(listOf(CombinationDraftError.SAME_CYCLE_TWICE), twice.errors())
        assertEquals(
            listOf(CombinationDraftError.TOO_FEW_CONDITIONS),
            twice.withoutCondition(1).errors(),
        )
        assertEquals(3, twice.withCondition().conditions.size)
    }

    @Test
    fun `editing keeps the combination unchanged`() {
        val combination = Combination("k", "K", listOf(CombinationCondition("A", "X"), CombinationCondition("B", "X")), false, 0)
        assertEquals(combination, CombinationDraft.from(combination).toCombination { error("id kept") })
    }
}
