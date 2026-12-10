package pl.syzygy.backup

import org.junit.Assert.assertEquals
import org.junit.Test
import pl.syzygy.domain.DAY
import pl.syzygy.domain.at
import pl.syzygy.domain.fixed
import pl.syzygy.domain.model.Combination
import pl.syzygy.domain.model.CombinationCondition
import pl.syzygy.domain.phase
import pl.syzygy.domain.rest
import pl.syzygy.domain.seg

class ImportPlannerTest {

    private val day = at(2026, 12, 10)
    private val existingPeak = phase("p1").copy(name = "Szczyt")
    private val existingCycle = fixed("c1", day, DAY, rest("p1", id = "s1"))

    // Imported: the same phase (same UUID), a different phase with a taken name, and a new one.
    private val samePeak = existingPeak
    private val otherPeak = phase("p2").copy(name = "szczyt")
    private val growth = phase("p3").copy(name = "Wzrost")
    private val imported = BackupContent(
        phases = listOf(samePeak, otherPeak, growth),
        cycles = listOf(
            existingCycle,
            fixed("c2", day, DAY, seg("p2", 60, id = "s1"), seg("p3", 60, id = "s9"), rest("p1", id = "s10")),
        ),
    )

    private var counter = 0
    private fun plan(choices: Map<String, ConflictChoice>) = ImportPlanner.planAppend(
        existingPhases = listOf(existingPeak),
        existingCycles = listOf(existingCycle),
        imported = imported,
        choices = choices,
        newId = { "new${++counter}" },
    )

    @Test
    fun `name conflicts ignore case and skip phases with the same UUID`() {
        val conflicts = ImportPlanner.conflicts(listOf(existingPeak), imported.phases)
        assertEquals(listOf(NameConflict(otherPeak, existingPeak)), conflicts)
    }

    @Test
    fun `merge maps the imported phase onto the existing one`() {
        val plan = plan(mapOf("p2" to ConflictChoice.MERGE))
        assertEquals(listOf(growth), plan.phases)
        assertEquals(listOf("p1", "p3", "p1"), plan.cycles.single().segments.map { it.phaseId })
    }

    @Test
    fun `create new keeps the phase under a free name`() {
        val plan = plan(mapOf("p2" to ConflictChoice.CREATE_NEW))
        assertEquals(listOf("szczyt (2)", "Wzrost"), plan.phases.map { it.name })
        assertEquals(listOf("p2", "p3", "p1"), plan.cycles.single().segments.map { it.phaseId })
    }

    @Test
    fun `combinations follow merged phases and are not imported twice`() {
        val combination = Combination("K", "K", listOf(CombinationCondition("c1", "p1"), CombinationCondition("c2", "p2")))
        val withCombination = imported.copy(combinations = listOf(combination))
        val merged = ImportPlanner.planAppend(listOf(existingPeak), listOf(existingCycle), withCombination, emptyMap()) { "n" }
        assertEquals(listOf("p1", "p1"), merged.combinations.single().conditions.map { it.phaseId })
        val again = ImportPlanner.planAppend(listOf(existingPeak), listOf(existingCycle), withCombination, emptyMap(), setOf("K")) { "n" }
        assertEquals(emptyList<Combination>(), again.combinations)
    }

    @Test
    fun `cycles already present are skipped and colliding segment ids get new ones`() {
        val plan = plan(emptyMap())
        assertEquals(1, plan.skippedCycles)
        assertEquals(listOf("c2"), plan.cycles.map { it.id })
        assertEquals(listOf("new1", "s9", "s10"), plan.cycles.single().segments.map { it.id })
    }
}
