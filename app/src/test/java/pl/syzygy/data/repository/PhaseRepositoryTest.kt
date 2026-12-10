package pl.syzygy.data.repository

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import pl.syzygy.data.db.SyzygyDatabase
import pl.syzygy.domain.DAY
import pl.syzygy.domain.at
import pl.syzygy.domain.fixed
import pl.syzygy.domain.phase
import pl.syzygy.domain.rest
import pl.syzygy.domain.seg

@RunWith(RobolectricTestRunner::class)
class PhaseRepositoryTest {

    private lateinit var db: SyzygyDatabase
    private lateinit var phases: PhaseRepository
    private lateinit var cycles: CycleRepository

    private val peak = phase("peak").copy(name = "Szczyt")
    private val drop = phase("drop").copy(name = "Spadek")
    private val rise = phase("rise").copy(name = "Wzrost")

    @Before
    fun setUp() {
        db = inMemorySyzygyDb()
        phases = PhaseRepository(db)
        cycles = CycleRepository(db)
    }

    @After
    fun tearDown() = db.close()

    @Test
    fun `catalog is sorted by name and editing keeps one row`() = runTest {
        listOf(peak, drop, rise).forEach { phases.save(it) }
        phases.save(peak.copy(overlapThreshold = 3))

        val catalog = phases.observePhases().first()
        assertEquals(listOf("Spadek", "Szczyt", "Wzrost"), catalog.map { it.name })
        assertEquals(3, catalog.single { it.id == "peak" }.overlapThreshold)
    }

    @Test
    fun `usage counts segments per phase`() = runTest {
        listOf(peak, drop).forEach { phases.save(it) }
        cycles.save(fixed("c", at(2026, 12, 1), DAY, seg("peak", 60), seg("drop", 60), rest("peak")))

        assertEquals(mapOf("peak" to 2, "drop" to 1), phases.observeUsage().first())
        assertEquals(2, phases.usageCount("peak"))
    }

    @Test
    fun `unused phase is deleted`() = runTest {
        phases.save(peak)
        phases.delete("peak")
        assertTrue(phases.observePhases().first().isEmpty())
    }

    @Test
    fun `used phase is not deleted without a replacement`() = runTest {
        listOf(peak, drop).forEach { phases.save(it) }
        cycles.save(fixed("c", at(2026, 12, 1), DAY, seg("peak", 60), rest("drop")))

        try {
            phases.delete("peak")
            fail("Deleting a used phase must fail")
        } catch (expected: IllegalStateException) {
            // The transaction is rolled back: nothing changed.
        }
        assertEquals(2, phases.observePhases().first().size)
        assertEquals(listOf("peak", "drop"), cycles.getCycle("c")!!.segments.map { it.phaseId })
    }

    @Test
    fun `used phase is deleted with a replacement and its segments move`() = runTest {
        listOf(peak, drop, rise).forEach { phases.save(it) }
        cycles.save(fixed("c", at(2026, 12, 1), DAY, seg("peak", 60), seg("drop", 60), rest("peak")))

        phases.delete("peak", replacementId = "rise")

        assertEquals(listOf("drop", "rise"), phases.observePhases().first().map { it.id }.sorted())
        assertEquals(listOf("rise", "drop", "rise"), cycles.getCycle("c")!!.segments.map { it.phaseId })
    }
}
