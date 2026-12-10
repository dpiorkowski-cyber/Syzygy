package pl.syzygy.data.db.entity

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

/** A saved combination of phases ("Kombinacja" in SPEC.md). Added in database version 2. */
@Entity(tableName = "combination")
data class CombinationEntity(
    /** UUID, stable across JSON export and import. */
    @PrimaryKey val id: String,
    val name: String,
    val notify: Boolean = false,
    @ColumnInfo(name = "lead_time_min") val leadTimeMin: Int = 0,
)

/**
 * One condition of a combination ("WarunekKombinacji"): the cycle is in the phase.
 *
 * Deleting the combination or the cycle deletes the condition. Deleting a phase moves the condition to the
 * replacement phase (see PhaseRepository.delete); a phase deleted without replacement takes its conditions with it.
 */
@Entity(
    tableName = "combination_condition",
    primaryKeys = ["combination_id", "sort_order"],
    foreignKeys = [
        ForeignKey(
            entity = CombinationEntity::class,
            parentColumns = ["id"],
            childColumns = ["combination_id"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = CycleEntity::class,
            parentColumns = ["id"],
            childColumns = ["cycle_id"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = PhaseEntity::class,
            parentColumns = ["id"],
            childColumns = ["phase_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("cycle_id"), Index("phase_id")],
)
data class CombinationConditionEntity(
    @ColumnInfo(name = "combination_id") val combinationId: String,
    @ColumnInfo(name = "sort_order") val sortOrder: Int,
    @ColumnInfo(name = "cycle_id") val cycleId: String,
    @ColumnInfo(name = "phase_id") val phaseId: String,
)

data class CombinationWithConditions(
    @Embedded val combination: CombinationEntity,
    @Relation(parentColumn = "id", entityColumn = "combination_id")
    val conditions: List<CombinationConditionEntity>,
)
