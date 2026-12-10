package pl.syzygy.data.repository

import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import pl.syzygy.backup.BackupCodec
import pl.syzygy.backup.BackupContent
import pl.syzygy.backup.ImportPlanner
import pl.syzygy.data.db.SyzygyDatabase
import pl.syzygy.domain.DAY
import pl.syzygy.domain.at
import pl.syzygy.domain.fixed
import pl.syzygy.domain.phase
import pl.syzygy.domain.rest
import pl.syzygy.domain.seg

@RunWith(RobolectricTestRunner::class)
class BackupRepositoryTest {

    private lateinit var db: SyzygyDatabase
    private lateinit var backup: BackupRepository
    private val start = at(2026, 12, 1, 6)

    private val local = BackupContent(
        phases = listOf(phase("A").copy(name = "A"), phase("B").copy(name = "B")),
        cycles = listOf(
            fixed("c1", start, DAY, seg("A", 60, id = "s1"), rest("B", id = "s2")).copy(sortOrder = 0),
            fixed("c2", start, DAY, rest("A", id = "s3")).copy(sortOrder = 1),
        ),
    )

    @Before
    fun setUp() = kotlinx.coroutines.runBlocking {
        db = inMemorySyzygyDb()
        backup = BackupRepository(db)
        backup.replaceAll(local)
    }

    @After
    fun tearDown() = db.close()

    @Test
    fun `export then replace restores the same data`() = runTest {
        val text = BackupCodec.encode(backup.exportAll())
        backup.replaceAll(BackupContent(emptyList(), emptyList()))
        assertEquals(BackupContent(emptyList(), emptyList()), backup.exportAll())

        backup.replaceAll(BackupCodec.decode(text))
        assertEquals(local, backup.exportAll())
    }

    @Test
    fun `replace removes what was on the phone`() = runTest {
        val other = BackupContent(
            phases = listOf(phase("Z").copy(name = "Z")),
            cycles = listOf(fixed("c9", start, DAY, rest("Z", id = "s9"))),
        )
        backup.replaceAll(other)
        assertEquals(other, backup.exportAll())
    }

    @Test
    fun `append puts imported cycles after the existing ones`() = runTest {
        val imported = BackupContent(
            phases = listOf(phase("A").copy(name = "A"), phase("N").copy(name = "N")),
            cycles = listOf(
                fixed("c1", start, DAY, rest("A", id = "s1")),
                fixed("c3", start, DAY, seg("N", 60, id = "s1"), rest("A", id = "s4")).copy(sortOrder = 7),
            ),
        )
        val existing = backup.exportAll()
        var n = 0
        backup.append(ImportPlanner.planAppend(existing.phases, existing.cycles, imported, emptyMap()) { "x${++n}" })

        val after = backup.exportAll()
        assertEquals(listOf("A", "B", "N"), after.phases.map { it.id }.sorted())
        assertEquals(listOf("c1", "c2", "c3"), after.cycles.map { it.id })
        val added = after.cycles.last()
        assertEquals(2, added.sortOrder)
        assertEquals(listOf("x1", "s4"), added.segments.map { it.id })
    }

    @Test
    fun `single cycle export carries only its phases`() = runTest {
        val single = backup.exportCycle("c2")!!
        assertEquals(listOf("A"), single.phases.map { it.id })
        assertEquals(listOf("c2"), single.cycles.map { it.id })
    }
}
