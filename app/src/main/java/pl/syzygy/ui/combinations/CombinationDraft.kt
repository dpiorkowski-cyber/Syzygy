package pl.syzygy.ui.combinations

import pl.syzygy.domain.model.Combination
import pl.syzygy.domain.model.CombinationCondition
import pl.syzygy.domain.model.Cycle
import pl.syzygy.ui.format.DurationInput
import pl.syzygy.ui.format.DurationUnit

/** Problems that block saving a combination. */
enum class CombinationDraftError { BLANK_NAME, TOO_FEW_CONDITIONS, INCOMPLETE_CONDITION, SAME_CYCLE_TWICE, INVALID_LEAD_TIME }

/** One row of the form: a cycle and one of its phases, both possibly not picked yet. */
data class ConditionDraft(val cycleId: String? = null, val phaseId: String? = null)

/** Editable state of the combination form. [id] is null for a new combination. */
data class CombinationDraft(
    val id: String? = null,
    val name: String = "",
    val conditions: List<ConditionDraft> = listOf(ConditionDraft(), ConditionDraft()),
    val notify: Boolean = false,
    val leadTime: DurationInput = DurationInput("0", DurationUnit.HOURS),
) {
    val isNew: Boolean get() = id == null

    fun errors(): List<CombinationDraftError> = buildList {
        if (name.isBlank()) add(CombinationDraftError.BLANK_NAME)
        if (conditions.size < Combination.MIN_CONDITIONS) add(CombinationDraftError.TOO_FEW_CONDITIONS)
        if (conditions.any { it.cycleId == null || it.phaseId == null }) add(CombinationDraftError.INCOMPLETE_CONDITION)
        val cycles = conditions.mapNotNull { it.cycleId }
        if (cycles.size != cycles.toSet().size) add(CombinationDraftError.SAME_CYCLE_TWICE)
        val lead = leadTime.minutes
        if (lead == null || lead > Int.MAX_VALUE) add(CombinationDraftError.INVALID_LEAD_TIME)
    }

    /** Picking another cycle clears the phase unless the new cycle has it too. */
    fun withCycle(index: Int, cycle: Cycle): CombinationDraft = update(index) { condition ->
        val keepPhase = condition.phaseId?.takeIf { phase -> cycle.segments.any { it.phaseId == phase } }
        ConditionDraft(cycle.id, keepPhase)
    }

    fun withPhase(index: Int, phaseId: String): CombinationDraft = update(index) { it.copy(phaseId = phaseId) }

    fun withCondition(): CombinationDraft = copy(conditions = conditions + ConditionDraft())

    fun withoutCondition(index: Int): CombinationDraft = copy(conditions = conditions.filterIndexed { i, _ -> i != index })

    private fun update(index: Int, change: (ConditionDraft) -> ConditionDraft) =
        copy(conditions = conditions.mapIndexed { i, condition -> if (i == index) change(condition) else condition })

    /** Call only when [errors] is empty. */
    fun toCombination(newId: () -> String) = Combination(
        id = id ?: newId(),
        name = name.trim(),
        conditions = conditions.map { CombinationCondition(it.cycleId!!, it.phaseId!!) },
        notify = notify,
        leadTimeMin = leadTime.minutes?.toInt() ?: 0,
    )

    companion object {
        fun from(combination: Combination) = CombinationDraft(
            id = combination.id,
            name = combination.name,
            conditions = combination.conditions.map { ConditionDraft(it.cycleId, it.phaseId) },
            notify = combination.notify,
            leadTime = if (combination.leadTimeMin == 0) {
                DurationInput("0", DurationUnit.HOURS)
            } else {
                DurationInput.of(combination.leadTimeMin.toLong())
            },
        )
    }
}
