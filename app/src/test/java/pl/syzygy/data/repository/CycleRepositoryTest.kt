package pl.syzygy.data.repository

import android.database.sqlite.SQLiteConstraintException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import pl.syzygy.data.db.SyzygyDatabase
import pl.syzygy.data.db.entity.CalendarEntryEntity
import pl.syzygy.domain.DAY
import pl.syzygy.domain.HOUR
import pl.syzygy.domain.at
import pl.syzygy.domain.calendar
import pl.syzygy.domain.fixed
import pl.syzygy.domain.model.CalendarUnit
import pl.syzygy.domain.phase
import pl.syzygy.domain.rest
import pl.syzygy.domain.seg

@RunWith(RobolectricTestRunner::class)
class CycleRepositoryTest {

    private lateinit var db: SyzygyDatabase
    private lateinit var cycles: CycleRepository

    @Before
    fun setUp() = kotlinx.coroutines.runBlocking {
        db = inMemorySyzygyDb()
        cycles = CycleRepository(db)
        val phases = PhaseRepository(db)
        listOf("A", "B", "C").forEach { phases.save(phase(it).copy(name = it)) }
    }

    @After
    fun tearDown() = db.close()

    @Test
    fun `cycle with segments round trips in order`() = runTest {
        val original = fixed("c", at(2026, 3, 1, 6), DAY, seg("A", 90), rest("B"), seg("A", 2 * HOUR))
        cycles.save(original)
        assertEquals(original, cycles.getCycle("c"))

        val monthly = calendar("m", CalendarUnit.MONTH, seg("C", 10 * DAY, allDay = true), rest("A", allDay = true))
        cycles.save(monthly)
        assertEquals(monthly.copy(sortOrder = 1), cycles.getCycle("m"))
    }

    @Test
    fun `new cycles go to the end of the list, edits keep their place`() = runTest {
        cycles.save(fixed("first", at(2026, 12, 1), DAY, rest("A")))
        cycles.save(fixed("second", at(2026, 12, 1), DAY, rest("B")))
        cycles.save(cycles.getCycle("first")!!.copy(name = "renamed"))

        val list = cycles.observeActiveCycles().first()
        assertEquals(listOf("renamed", "second"), list.map { it.name })
        assertEquals(listOf(0, 1), list.map { it.sortOrder })
    }

    @Test
    fun `saving again replaces the segments`() = runTest {
        cycles.save(fixed("c", at(2026, 12, 1), DAY, seg("A", HOUR, id = "s1"), seg("B", HOUR, id = "s2"), rest("C", id = "s3")))
        cycles.save(fixed("c", at(2026, 12, 1), DAY, seg("C", HOUR, id = "s3"), rest("A", id = "s1")))

        val segments = cycles.getCycle("c")!!.segments
        assertEquals(listOf("s3", "s1"), segments.map { it.id })
        assertEquals(listOf("C", "A"), segments.map { it.phaseId })
    }

    @Test
    fun `archived cycles are not listed as active`() = runTest {
        cycles.save(fixed("active", at(2026, 12, 1), DAY, rest("A")))
        cycles.save(fixed("old", at(2026, 12, 1), DAY, rest("A"), archived = true))
        assertEquals(listOf("active"), cycles.observeActiveCycles().first().map { it.id })
        assertEquals("old", cycles.getCycle("old")!!.id)
    }

    @Test
    fun `reorder, mute, archive and restore`() = runTest {
        listOf("x", "y", "z").forEach { cycles.save(fixed(it, at(2026, 12, 1), DAY, rest("A"))) }

        cycles.reorder(listOf("z", "x", "y"))
        assertEquals(listOf("z", "x", "y"), cycles.observeActiveCycles().first().map { it.id })

        cycles.setNotificationsEnabled("x", false)
        assertEquals(false, cycles.observeCycle("x").first()!!.notificationsEnabled)

        cycles.setArchived("z", true)
        assertEquals(listOf("x", "y"), cycles.observeActiveCycles().first().map { it.id })
        assertEquals(listOf("z"), cycles.observeArchivedCycles().first().map { it.id })

        cycles.setArchived("z", false) // restored at the end
        assertEquals(listOf("x", "y", "z"), cycles.observeActiveCycles().first().map { it.id })
    }

    @Test
    fun `deleting a cycle deletes its segments`() = runTest {
        cycles.save(fixed("c", at(2026, 12, 1), DAY, seg("A", HOUR), rest("B")))
        db.cycleDao().delete(db.cycleDao().getById("c")!!)
        assertNull(cycles.getCycle("c"))
        assertEquals(0, db.segmentDao().getForCycle("c").size)
    }

    @Test(expected = SQLiteConstraintException::class)
    fun `database itself blocks deleting a phase used by a segment`() = runTest {
        cycles.save(fixed("c", at(2026, 12, 1), DAY, rest("A")))
        db.phaseDao().deleteById("A")
    }

    @Test
    fun `calendar entries live in their own database`() = runTest {
        val calendarDb = inMemoryCalendarDb()
        val dao = calendarDb.calendarEntryDao()
        dao.upsertAll(
            listOf(
                CalendarEntryEntity("s1", at(2026, 12, 7), 101),
                CalendarEntryEntity("s1", at(2026, 12, 14), 102),
                CalendarEntryEntity("s2", at(2026, 12, 7), 103),
            ),
        )
        dao.upsertAll(listOf(CalendarEntryEntity("s1", at(2026, 12, 7), 201))) // same key = update
        dao.deleteForSegment("s2")
        assertEquals(listOf(201L, 102L), dao.getAll().sortedBy { it.occurrenceStart }.map { it.eventId })
        calendarDb.close()
    }
}
