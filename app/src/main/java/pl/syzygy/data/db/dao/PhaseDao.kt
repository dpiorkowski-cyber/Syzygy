package pl.syzygy.data.db.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow
import pl.syzygy.data.db.entity.PhaseEntity

@Dao
interface PhaseDao {
    @Query("SELECT * FROM phase ORDER BY name COLLATE NOCASE")
    fun observeAll(): Flow<List<PhaseEntity>>

    @Query("SELECT * FROM phase ORDER BY name COLLATE NOCASE")
    suspend fun getAll(): List<PhaseEntity>

    @Query("SELECT * FROM phase WHERE id = :id")
    suspend fun getById(id: String): PhaseEntity?

    @Upsert
    suspend fun upsert(phase: PhaseEntity)

    @Upsert
    suspend fun upsertAll(phases: List<PhaseEntity>)

    /** Fails with a foreign key error when a segment still uses the phase. */
    @Delete
    suspend fun delete(phase: PhaseEntity)

    @Query("DELETE FROM phase WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("SELECT COUNT(*) FROM segment WHERE phase_id = :phaseId")
    suspend fun countSegmentsUsing(phaseId: String): Int

    /** Number of segments using each phase (phases without segments are missing). */
    @Query("SELECT phase_id AS phaseId, COUNT(*) AS count FROM segment GROUP BY phase_id")
    fun observeUsage(): Flow<List<PhaseUsage>>

    @Query("DELETE FROM phase")
    suspend fun deleteAll()
}
