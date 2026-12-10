package pl.syzygy.data.repository

import androidx.room.withTransaction
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import pl.syzygy.data.db.SyzygyDatabase
import pl.syzygy.data.db.toDomain
import pl.syzygy.data.db.toEntity
import pl.syzygy.data.db.toSegmentEntities
import pl.syzygy.domain.model.Cycle
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CycleRepository @Inject constructor(
    private val db: SyzygyDatabase,
) {
    private val cycleDao = db.cycleDao()
    private val segmentDao = db.segmentDao()

    /** Cycles that are not archived, in the user's order. */
    fun observeActiveCycles(): Flow<List<Cycle>> =
        cycleDao.observeActiveWithSegments().map { list -> list.map { it.toDomain() } }

    suspend fun getCycle(id: String): Cycle? = cycleDao.getWithSegments(id)?.toDomain()

    /**
     * Saves a cycle with its segments in one transaction. A new cycle goes to the end of the list.
     * Returns the saved cycle (with the final sort order).
     */
    suspend fun save(cycle: Cycle): Cycle = db.withTransaction {
        val isNew = cycleDao.getById(cycle.id) == null
        val toSave = if (isNew) cycle.copy(sortOrder = cycleDao.maxSortOrder() + 1) else cycle
        cycleDao.upsert(toSave.toEntity())
        segmentDao.replaceForCycle(toSave.id, toSave.toSegmentEntities())
        toSave
    }
}
