package pl.syzygy.data.repository

import androidx.room.withTransaction
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import pl.syzygy.data.db.SyzygyDatabase
import pl.syzygy.data.db.toDomain
import pl.syzygy.data.db.toEntity
import pl.syzygy.domain.model.Phase
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PhaseRepository @Inject constructor(
    private val db: SyzygyDatabase,
) {
    private val phaseDao = db.phaseDao()
    private val segmentDao = db.segmentDao()
    private val combinationDao = db.combinationDao()

    /** The phase catalog, sorted by name. */
    fun observePhases(): Flow<List<Phase>> = phaseDao.observeAll().map { list -> list.map { it.toDomain() } }

    /** phaseId -> number of segments using the phase. Unused phases are missing from the map. */
    fun observeUsage(): Flow<Map<String, Int>> =
        phaseDao.observeUsage().map { rows -> rows.associate { it.phaseId to it.count } }

    suspend fun usageCount(phaseId: String): Int = phaseDao.countSegmentsUsing(phaseId)

    suspend fun save(phase: Phase) = phaseDao.upsert(phase.toEntity())

    /**
     * Deletes a phase. A phase used by segments can only be deleted with a [replacementId]:
     * its segments and combination conditions move to the replacement in the same transaction.
     * Without a replacement, conditions in this phase are deleted with it.
     */
    suspend fun delete(phaseId: String, replacementId: String? = null) {
        db.withTransaction {
            if (replacementId != null && replacementId != phaseId) {
                segmentDao.reassignPhase(oldPhaseId = phaseId, newPhaseId = replacementId)
                combinationDao.reassignPhase(oldPhaseId = phaseId, newPhaseId = replacementId)
            }
            check(phaseDao.countSegmentsUsing(phaseId) == 0) { "Phase $phaseId is still used by segments" }
            phaseDao.deleteById(phaseId)
        }
    }
}
