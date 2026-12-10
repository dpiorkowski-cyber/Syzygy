package pl.syzygy.data.repository

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import pl.syzygy.data.db.SyzygyDatabase
import pl.syzygy.domain.DAY
import pl.syzygy.domain.at
import pl.syzygy.domain.fixed
import pl.syzygy.domain.model.Combination
import pl.syzygy.domain.model.CombinationCondition
import pl.syzygy.domain.phase
import pl.syzygy.domain.rest
import pl.syzygy.domain.seg

@RunWith(RobolectricTestRunner::class)
class CombinationRepositoryTest {

    private lateinit var db: SyzygyDatabase
    private lateinit var combinations: CombinationRepository
    private lateinit var phases: PhaseRepository
    private lateinit var cycles: CycleRepository

    private val combination = Combination(
        id = "k",
        name = "Razem",
        conditions = listOf(CombinationCondition("A", "X"), CombinationCondition("B", "X"), CombinationCondition("C", "Y")),
        notify = true,
        leadTimeMin = 30,
    )

    @Before
    fun setUp() = kotlinx.coroutines.runBlocking {
        db = inMemorySyzygyDb()
        combinations = CombinationRepository(db)
        phases = PhaseRepository(db)
        cycles = CycleRepository(db)
        listOf("X", "Y", "Z").forEach { phases.save(phase(it).copy(name = it)) }
        val start = at(2026, 1, 5)
        cycles.save(fixed("A", start, DAY, seg("X", 60), rest("Y")))
        cycles.save(fixed("B", start, DAY, seg("X", 60), rest("Y")))
        cycles.save(fixed("C", start, DAY, seg("X", 60), rest("Y")))
        combinations.save(combination)
    }

    @After
    fun tearDown() = db.close()

    @Test
    fun `saved combination comes back with conditions in order`() = runTest {
        assertEquals(listOf(combination), combinations.observeCombinations().first())
        val edited = combination.copy(conditions = combination.conditions.reversed().drop(1), notify = false)
        combinations.save(edited)
        assertEquals(edited, combinations.getCombination("k"))
    }

    @Test
    fun `deleting a cycle removes its condition`() = runTest {
        db.cycleDao().getById("A")?.let { db.cycleDao().delete(it) }
        assertEquals(listOf("B", "C"), combinations.getCombination("k")!!.conditions.map { it.cycleId })
    }

    @Test
    fun `deleting a phase with a replacement moves the conditions`() = runTest {
        phases.delete("Y", replacementId = "Z")
        assertEquals(listOf("X", "X", "Z"), combinations.getCombination("k")!!.conditions.map { it.phaseId })
    }

    @Test
    fun `deleting the combination`() = runTest {
        combinations.delete("k")
        assertEquals(emptyList<Combination>(), combinations.observeCombinations().first())
    }
}
