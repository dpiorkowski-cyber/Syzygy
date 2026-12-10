package pl.syzygy.data.db

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import pl.syzygy.data.db.dao.CombinationDao
import pl.syzygy.data.db.dao.CycleDao
import pl.syzygy.data.db.entity.CombinationConditionEntity
import pl.syzygy.data.db.entity.CombinationEntity
import pl.syzygy.data.db.dao.PhaseDao
import pl.syzygy.data.db.dao.SegmentDao
import pl.syzygy.data.db.entity.CycleEntity
import pl.syzygy.data.db.entity.PhaseEntity
import pl.syzygy.data.db.entity.SegmentEntity

/**
 * Main database: phases, cycles and segments. Included in Auto Backup.
 *
 * Migrations are always explicit, never fallbackToDestructiveMigration.
 */
@Database(
    entities = [
        PhaseEntity::class,
        CycleEntity::class,
        SegmentEntity::class,
        CombinationEntity::class,
        CombinationConditionEntity::class,
    ],
    version = 2,
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class SyzygyDatabase : RoomDatabase() {
    abstract fun phaseDao(): PhaseDao
    abstract fun cycleDao(): CycleDao
    abstract fun segmentDao(): SegmentDao
    abstract fun combinationDao(): CombinationDao

    companion object {
        const val FILE_NAME = "syzygy.db"
    }
}
