package pl.syzygy.ui.phases

import pl.syzygy.domain.model.Phase
import pl.syzygy.ui.format.DurationInput
import pl.syzygy.ui.format.DurationUnit

/** Problems that block saving a phase. */
enum class PhaseDraftError { BLANK_NAME, DUPLICATE_NAME, INVALID_THRESHOLD, INVALID_LEAD_TIME }

/** Editable state of the phase editor. [id] is null for a new phase. */
data class PhaseDraft(
    val id: String?,
    val name: String,
    val color: Int,
    val icon: String,
    val notifyOnEntry: Boolean = false,
    val notifyOnOverlap: Boolean = false,
    val overlapThreshold: Int = Phase.DEFAULT_OVERLAP_THRESHOLD,
    val leadTime: DurationInput = DurationInput("0", DurationUnit.HOURS),
) {
    val isNew: Boolean get() = id == null

    /** [others] = the rest of the catalog, used to keep names unique (case-insensitive). */
    fun errors(others: List<Phase>): List<PhaseDraftError> = buildList {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) add(PhaseDraftError.BLANK_NAME)
        if (trimmed.isNotEmpty() && others.any { it.id != id && it.name.trim().equals(trimmed, ignoreCase = true) }) {
            add(PhaseDraftError.DUPLICATE_NAME)
        }
        if (overlapThreshold < MIN_THRESHOLD) add(PhaseDraftError.INVALID_THRESHOLD)
        val lead = leadTime.minutes
        if (lead == null || lead > Int.MAX_VALUE) add(PhaseDraftError.INVALID_LEAD_TIME)
    }

    /** Call only when [errors] is empty. */
    fun toPhase(newId: () -> String): Phase = Phase(
        id = id ?: newId(),
        name = name.trim(),
        color = color,
        icon = icon,
        notifyOnEntry = notifyOnEntry,
        notifyOnOverlap = notifyOnOverlap,
        overlapThreshold = overlapThreshold,
        leadTimeMin = leadTime.minutes?.toInt() ?: 0,
    )

    companion object {
        const val MIN_THRESHOLD = 2
        const val MAX_THRESHOLD = 20

        fun from(phase: Phase) = PhaseDraft(
            id = phase.id,
            name = phase.name,
            color = phase.color,
            icon = phase.icon,
            notifyOnEntry = phase.notifyOnEntry,
            notifyOnOverlap = phase.notifyOnOverlap,
            overlapThreshold = phase.overlapThreshold,
            leadTime = DurationInput.of(phase.leadTimeMin.toLong()).let {
                if (phase.leadTimeMin == 0) DurationInput("0", DurationUnit.HOURS) else it
            },
        )

        /** A new phase with the first palette color and icon not used yet in the catalog. */
        fun new(existing: List<Phase>, name: String = "") = PhaseDraft(
            id = null,
            name = name,
            color = PhaseStyle.colors.firstOrNull { c -> existing.none { it.color == c } } ?: PhaseStyle.colors.first(),
            icon = PhaseStyle.icons.firstOrNull { i -> existing.none { it.icon == i } } ?: PhaseStyle.icons.first(),
        )
    }
}
