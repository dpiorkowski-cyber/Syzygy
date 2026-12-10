package pl.syzygy.domain.model

/** "Cycle [cycleId] is in phase [phaseId]". */
data class CombinationCondition(val cycleId: String, val phaseId: String)

/**
 * A saved combination of phases (SPEC.md decision 9): its window lasts while every condition holds at once.
 * Each condition is about a different cycle; at least [MIN_CONDITIONS] are needed.
 */
data class Combination(
    val id: String,
    val name: String,
    val conditions: List<CombinationCondition>,
    val notify: Boolean = false,
    /** How long before a window the warning comes. 0 = only at the start of the window. */
    val leadTimeMin: Int = 0,
) {
    companion object {
        const val MIN_CONDITIONS = 2
    }
}
