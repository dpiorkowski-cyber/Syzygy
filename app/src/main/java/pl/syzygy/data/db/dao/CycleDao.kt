package pl.syzygy.data.db.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow
import pl.syzygy.data.db.entity.CycleEntity
import pl.syzygy.data.db.entity.CycleWithSegments

@Dao
interface CycleDao {
    @Transaction
    @Query("SELECT * FROM cycle WHERE archived = 0 ORDER BY sort_order, name COLLATE NOCASE")
    fun observeActiveWithSegments(): Flow<List<CycleWithSegments>>

    @Transaction
    @Query("SELECT * FROM cycle ORDER BY sort_order, name COLLATE NOCASE")
    suspend fun getAllWithSegments(): List<CycleWithSegments>

    @Transaction
    @Query("SELECT * FROM cycle WHERE id = :id")
    fun observeWithSegments(id: String): Flow<CycleWithSegments?>

    @Query("SELECT * FROM cycle WHERE id = :id")
    suspend fun getById(id: String): CycleEntity?

    @Transaction
    @Query("SELECT * FROM cycle WHERE id = :id")
    suspend fun getWithSegments(id: String): CycleWithSegments?

    @Query("SELECT COALESCE(MAX(sort_order), -1) FROM cycle")
    suspend fun maxSortOrder(): Int

    @Transaction
    @Query("SELECT * FROM cycle WHERE archived = 1 ORDER BY sort_order, name COLLATE NOCASE")
    fun observeArchivedWithSegments(): Flow<List<CycleWithSegments>>

    @Query("UPDATE cycle SET sort_order = :sortOrder WHERE id = :id")
    suspend fun updateSortOrder(id: String, sortOrder: Int)

    @Query("UPDATE cycle SET archived = :archived WHERE id = :id")
    suspend fun updateArchived(id: String, archived: Boolean)

    @Query("UPDATE cycle SET notifications_enabled = :enabled WHERE id = :id")
    suspend fun updateNotificationsEnabled(id: String, enabled: Boolean)

    @Upsert
    suspend fun upsert(cycle: CycleEntity)

    @Upsert
    suspend fun upsertAll(cycles: List<CycleEntity>)

    /** Also deletes the cycle's segments (CASCADE). */
    @Delete
    suspend fun delete(cycle: CycleEntity)

    @Query("DELETE FROM cycle")
    suspend fun deleteAll()
}
