package pl.syzygy.data.db.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow
import pl.syzygy.data.db.entity.CombinationConditionEntity
import pl.syzygy.data.db.entity.CombinationEntity
import pl.syzygy.data.db.entity.CombinationWithConditions

@Dao
interface CombinationDao {

    @Transaction
    @Query("SELECT * FROM combination ORDER BY name COLLATE NOCASE")
    fun observeAll(): Flow<List<CombinationWithConditions>>

    @Transaction
    @Query("SELECT * FROM combination ORDER BY name COLLATE NOCASE")
    suspend fun getAll(): List<CombinationWithConditions>

    @Transaction
    @Query("SELECT * FROM combination WHERE id = :id")
    fun observe(id: String): Flow<CombinationWithConditions?>

    @Transaction
    @Query("SELECT * FROM combination WHERE id = :id")
    suspend fun get(id: String): CombinationWithConditions?

    @Upsert
    suspend fun upsertAll(combinations: List<CombinationEntity>)

    @Upsert
    suspend fun upsertConditions(conditions: List<CombinationConditionEntity>)

    @Query("DELETE FROM combination_condition WHERE combination_id = :combinationId")
    suspend fun deleteConditions(combinationId: String)

    @Query("DELETE FROM combination WHERE id = :id")
    suspend fun delete(id: String)

    @Query("DELETE FROM combination")
    suspend fun deleteAll()

    @Query("UPDATE combination_condition SET phase_id = :newPhaseId WHERE phase_id = :oldPhaseId")
    suspend fun reassignPhase(oldPhaseId: String, newPhaseId: String)
}
