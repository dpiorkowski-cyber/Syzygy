package pl.syzygy.ui.cycleform

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import pl.syzygy.data.repository.CycleRepository
import pl.syzygy.data.repository.PhaseRepository
import pl.syzygy.domain.model.Occurrence
import pl.syzygy.domain.model.Phase
import pl.syzygy.domain.model.TimeType
import pl.syzygy.domain.time.TimeEngine
import pl.syzygy.domain.time.localNow
import pl.syzygy.domain.validation.CycleValidationError
import pl.syzygy.ui.navigation.CycleFormRoute
import pl.syzygy.ui.phases.PhaseDraft
import java.time.Clock
import java.time.LocalDateTime
import java.util.UUID
import javax.inject.Inject

/** One period of the cycle, drawn live under the form. */
data class AxisPreview(
    val from: LocalDateTime,
    val to: LocalDateTime,
    val occurrences: List<Occurrence>,
)

/** Inline phase creation from the form: the new phase goes to segment [segmentIndex]. */
data class InlinePhase(val segmentIndex: Int, val draft: PhaseDraft, val showErrors: Boolean = false)

data class CycleFormUiState(
    val draft: CycleDraft? = null,
    val phases: List<Phase> = emptyList(),
    val errors: List<FormError> = emptyList(),
    /** Before the first save attempt, "missing name" and "missing phase" are not shown yet. */
    val saveAttempted: Boolean = false,
    val preview: AxisPreview? = null,
    val phasePickerFor: Int? = null,
    val inlinePhase: InlinePhase? = null,
    val saved: Boolean = false,
) {
    val visibleErrors: List<FormError>
        get() = if (saveAttempted) {
            errors
        } else {
            errors.filterNot { it is FormError.MissingPhase || it == FormError.Domain(CycleValidationError.BlankName) }
        }
}

@HiltViewModel
class CycleFormViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val cycleRepository: CycleRepository,
    private val phaseRepository: PhaseRepository,
    private val clock: Clock,
) : ViewModel() {

    private val cycleId: String? = savedStateHandle.toRoute<CycleFormRoute>().cycleId

    private val local = MutableStateFlow(CycleFormUiState())

    val state: StateFlow<CycleFormUiState> = combine(local, phaseRepository.observePhases()) { ui, phases ->
        val draft = ui.draft ?: return@combine ui.copy(phases = phases)
        ui.copy(phases = phases, errors = draft.errors(), preview = preview(draft))
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CycleFormUiState())

    init {
        viewModelScope.launch {
            val today = clock.localNow().toLocalDate()
            val existing = cycleId?.let { cycleRepository.getCycle(it) }
            val draft = existing?.let { CycleDraft.from(it, today) } ?: CycleDraft.new(today, newId())
            local.update { it.copy(draft = draft) }
        }
    }

    fun update(transform: (CycleDraft) -> CycleDraft) =
        local.update { ui -> ui.copy(draft = ui.draft?.let(transform)) }

    fun addSegment() = update { it.withNewSegment(newId()) }

    // Phase picker

    fun openPhasePicker(segmentIndex: Int) = local.update { it.copy(phasePickerFor = segmentIndex) }

    fun dismissPhasePicker() = local.update { it.copy(phasePickerFor = null) }

    fun pickPhase(phaseId: String) {
        val index = local.value.phasePickerFor ?: return
        update { it.withSegment(index) { s -> s.copy(phaseId = phaseId) } }
        dismissPhasePicker()
    }

    /** "Create a new phase" from the picker, without leaving the form. */
    fun startInlinePhase() {
        val index = local.value.phasePickerFor ?: return
        local.update {
            it.copy(phasePickerFor = null, inlinePhase = InlinePhase(index, PhaseDraft.new(state.value.phases)))
        }
    }

    fun updateInlinePhase(draft: PhaseDraft) =
        local.update { ui -> ui.copy(inlinePhase = ui.inlinePhase?.copy(draft = draft)) }

    fun dismissInlinePhase() = local.update { it.copy(inlinePhase = null) }

    fun saveInlinePhase() {
        val inline = local.value.inlinePhase ?: return
        if (inline.draft.errors(state.value.phases).isNotEmpty()) {
            local.update { it.copy(inlinePhase = inline.copy(showErrors = true)) }
            return
        }
        viewModelScope.launch {
            val phase = inline.draft.toPhase(::newId)
            phaseRepository.save(phase)
            update { it.withSegment(inline.segmentIndex) { s -> s.copy(phaseId = phase.id) } }
            dismissInlinePhase()
        }
    }

    // Saving

    fun save() {
        val draft = local.value.draft ?: return
        local.update { it.copy(saveAttempted = true) }
        if (draft.errors().isNotEmpty()) return
        viewModelScope.launch {
            cycleRepository.save(draft.toCycle(::newId))
            local.update { it.copy(saved = true) }
        }
    }

    /** One period: the first one of a fixed cycle, the current one of a calendar cycle. */
    private fun preview(draft: CycleDraft): AxisPreview? {
        val cycle = draft.toCycle { PREVIEW_ID }
        val (from, to) = when (draft.timeType) {
            TimeType.FIXED -> {
                val start = cycle.start ?: return null
                val length = cycle.lengthMin?.takeIf { it > 0 } ?: return null
                start to start.plusMinutes(length)
            }
            TimeType.CALENDAR -> {
                val unit = cycle.calendarUnit ?: return null
                val periodStart = TimeEngine.periodStart(unit, clock.localNow().toLocalDate())
                periodStart to TimeEngine.nextPeriodStart(unit, periodStart)
            }
        }
        return AxisPreview(from, to, TimeEngine.occurrences(cycle, from, to))
    }

    private fun newId() = UUID.randomUUID().toString()

    private companion object {
        const val PREVIEW_ID = "preview"
    }
}
