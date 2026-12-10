package pl.syzygy.data.repository

import androidx.room.withTransaction
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import pl.syzygy.data.db.SyzygyDatabase
import pl.syzygy.data.db.toConditionEntities
import pl.syzygy.data.db.toDomain
import pl.syzygy.data.db.toEntity
import pl.syzygy.domain.model.Combination
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CombinationRepository @Inject constructor(
    private val db: SyzygyDatabase,
) {
    private val dao = db.combinationDao()

    /** All combinations, sorted by name. */
    fun observeCombinations(): Flow<List<Combination>> = dao.observeAll().map { list -> list.map { it.toDomain() } }

    fun observeCombination(id: String): Flow<Combination?> = dao.observe(id).map { it?.toDomain() }

    suspend fun getCombination(id: String): Combination? = dao.get(id)?.toDomain()

    /** Saves the combination with its conditions in their order, replacing the old conditions. */
    suspend fun save(combination: Combination) = db.withTransaction {
        dao.upsertAll(listOf(combination.toEntity()))
        dao.deleteConditions(combination.id)
        dao.upsertConditions(combination.toConditionEntities())
    }

    suspend fun delete(id: String) = dao.delete(id)
}
