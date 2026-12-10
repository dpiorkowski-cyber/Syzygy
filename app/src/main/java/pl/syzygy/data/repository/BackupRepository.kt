package pl.syzygy.data.repository

import androidx.room.withTransaction
import pl.syzygy.backup.AppendPlan
import pl.syzygy.backup.BackupContent
import pl.syzygy.data.db.SyzygyDatabase
import pl.syzygy.data.db.entity.PhaseEntity
import pl.syzygy.data.db.toConditionEntities
import pl.syzygy.data.db.toDomain
import pl.syzygy.data.db.toEntity
import pl.syzygy.data.db.toSegmentEntities
import pl.syzygy.domain.model.Combination
import pl.syzygy.domain.model.Cycle
import javax.inject.Inject
import javax.inject.Singleton

/** Reads and writes whole sets of phases and cycles for JSON export and import, each write in one transaction. */
@Singleton
class BackupRepository @Inject constructor(
    private val db: SyzygyDatabase,
) {
    private val phaseDao = db.phaseDao()
    private val cycleDao = db.cycleDao()
    private val segmentDao = db.segmentDao()
    private val combinationDao = db.combinationDao()

    suspend fun exportAll(): BackupContent = db.withTransaction {
        BackupContent(
            phases = phaseDao.getAll().map { it.toDomain() },
            cycles = cycleDao.getAllWithSegments().map { it.toDomain() },
            combinations = combinationDao.getAll().map { it.toDomain() },
        )
    }

    /** One cycle with only the phases it uses, or null when it does not exist. */
    suspend fun exportCycle(id: String): BackupContent? = db.withTransaction {
        val cycle = cycleDao.getWithSegments(id)?.toDomain() ?: return@withTransaction null
        val used = cycle.segments.mapTo(hashSetOf()) { it.phaseId }
        BackupContent(phaseDao.getAll().map { it.toDomain() }.filter { it.id in used }, listOf(cycle))
    }

    /** "Zastąp wszystko": everything on the phone is removed first (cycles before phases, segments block phases). */
    suspend fun replaceAll(content: BackupContent) = db.withTransaction {
        combinationDao.deleteAll()
        cycleDao.deleteAll()
        phaseDao.deleteAll()
        insert(content.phases.map { it.toEntity() }, content.cycles, content.combinations)
    }

    /** "Dołącz": imported cycles go after the existing ones, keeping their own order. */
    suspend fun append(plan: AppendPlan) = db.withTransaction {
        val offset = cycleDao.maxSortOrder() + 1
        val cycles = plan.cycles.sortedBy { it.sortOrder }
            .mapIndexed { index, cycle -> cycle.copy(sortOrder = offset + index) }
        insert(plan.phases.map { it.toEntity() }, cycles, plan.combinations)
    }

    private suspend fun insert(phases: List<PhaseEntity>, cycles: List<Cycle>, combinations: List<Combination>) {
        phaseDao.upsertAll(phases)
        cycleDao.upsertAll(cycles.map { it.toEntity() })
        segmentDao.upsertAll(cycles.flatMap { it.toSegmentEntities() })
        combinationDao.upsertAll(combinations.map { it.toEntity() })
        combinationDao.upsertConditions(combinations.flatMap { it.toConditionEntities() })
    }
}
