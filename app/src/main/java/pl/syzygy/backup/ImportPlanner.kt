package pl.syzygy.backup

import pl.syzygy.domain.model.Combination
import pl.syzygy.domain.model.Cycle
import pl.syzygy.domain.model.Phase

enum class ImportMode { REPLACE, APPEND }

/** What to do with an imported phase whose name is already taken by another phase. */
enum class ConflictChoice { MERGE, CREATE_NEW }

/** An imported phase (new UUID) with the same name as an existing one (case ignored). */
data class NameConflict(val imported: Phase, val existing: Phase)

/** What an "append" import adds. */
data class AppendPlan(
    val phases: List<Phase>,
    val cycles: List<Cycle>,
    /** Cycles already on the phone (same UUID), not imported again. */
    val skippedCycles: Int,
    /** New combinations (those already on the phone are skipped), phases mapped like in segments. */
    val combinations: List<Combination> = emptyList(),
)

/**
 * "Dołącz" import (SPEC.md): phases are matched by UUID; a name conflict is resolved by the user
 * (merge into the existing phase or create a new one). Cycles already present (same UUID) are skipped,
 * so importing the same file twice does not duplicate them.
 */
object ImportPlanner {

    fun conflicts(existing: List<Phase>, imported: List<Phase>): List<NameConflict> {
        val existingIds = existing.mapTo(hashSetOf()) { it.id }
        val byName = existing.associateBy { it.name.lowercase() }
        return imported
            .filter { it.id !in existingIds }
            .mapNotNull { phase -> byName[phase.name.lowercase()]?.let { NameConflict(phase, it) } }
    }

    fun planAppend(
        existingPhases: List<Phase>,
        existingCycles: List<Cycle>,
        imported: BackupContent,
        choices: Map<String, ConflictChoice>,
        existingCombinationIds: Set<String> = emptySet(),
        newId: () -> String,
    ): AppendPlan {
        val existingPhaseIds = existingPhases.mapTo(hashSetOf()) { it.id }
        val conflicts = conflicts(existingPhases, imported.phases).associateBy { it.imported.id }
        val takenNames = existingPhases.mapTo(hashSetOf()) { it.name.lowercase() }

        // Imported phase id -> id used on the phone.
        val phaseIdMap = mutableMapOf<String, String>()
        val newPhases = mutableListOf<Phase>()
        for (phase in imported.phases) {
            val conflict = conflicts[phase.id]
            when {
                phase.id in existingPhaseIds -> phaseIdMap[phase.id] = phase.id
                conflict != null && (choices[phase.id] ?: ConflictChoice.MERGE) == ConflictChoice.MERGE ->
                    phaseIdMap[phase.id] = conflict.existing.id
                else -> {
                    val name = uniqueName(phase.name, takenNames)
                    takenNames += name.lowercase()
                    newPhases += phase.copy(name = name)
                    phaseIdMap[phase.id] = phase.id
                }
            }
        }

        val existingCycleIds = existingCycles.mapTo(hashSetOf()) { it.id }
        val usedSegmentIds = existingCycles.flatMapTo(hashSetOf()) { cycle -> cycle.segments.map { it.id } }
        val newCycles = imported.cycles.filter { it.id !in existingCycleIds }.map { cycle ->
            cycle.copy(
                segments = cycle.segments.map { segment ->
                    val id = if (segment.id in usedSegmentIds) newId() else segment.id
                    usedSegmentIds += id
                    segment.copy(id = id, phaseId = phaseIdMap.getValue(segment.phaseId))
                },
            )
        }
        // Combinations: matched by UUID like cycles. Their cycles are on the phone after the import (existing or new).
        val newCombinations = imported.combinations.filter { it.id !in existingCombinationIds }.map { combination ->
            combination.copy(
                conditions = combination.conditions.map { it.copy(phaseId = phaseIdMap.getValue(it.phaseId)) },
            )
        }
        return AppendPlan(newPhases, newCycles, imported.cycles.size - newCycles.size, newCombinations)
    }

    /** "Szczyt" -> "Szczyt (2)", "Szczyt (3)"... while the name is taken. */
    private fun uniqueName(name: String, taken: Set<String>): String {
        if (name.lowercase() !in taken) return name
        var n = 2
        while ("$name ($n)".lowercase() in taken) n++
        return "$name ($n)"
    }
}
