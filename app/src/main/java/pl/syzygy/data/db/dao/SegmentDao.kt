package pl.syzygy.data.db.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import pl.syzygy.data.db.entity.SegmentEntity

@Dao
interface SegmentDao {
    @Query("SELECT * FROM segment WHERE cycle_id = :cycleId ORDER BY sort_order")
    suspend fun getForCycle(cycleId: String): List<SegmentEntity>

    @Upsert
    suspend fun upsertAll(segments: List<SegmentEntity>)

    @Query("DELETE FROM segment WHERE cycle_id = :cycleId")
    suspend fun deleteForCycle(cycleId: String)

    /** Replaces all segments of a cycle in one transaction (used when saving the cycle form). */
    @Transaction
    suspend fun replaceForCycle(cycleId: String, segments: List<SegmentEntity>) {
        deleteForCycle(cycleId)
        upsertAll(segments)
    }

    /** Moves all segments from one phase to another, before deleting the old phase. */
    @Query("UPDATE segment SET phase_id = :newPhaseId WHERE phase_id = :oldPhaseId")
    suspend fun reassignPhase(oldPhaseId: String, newPhaseId: String)
}
