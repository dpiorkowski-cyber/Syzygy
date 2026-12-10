package pl.syzygy.ui.phases

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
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
import pl.syzygy.domain.model.Phase
import pl.syzygy.domain.search.PhaseSearch
import pl.syzygy.ui.common.minuteTicker
import java.time.Clock
import java.util.UUID
import javax.inject.Inject

/** A phase in the catalog with the number of segments that use it and the number of cycles in it right now. */
data class PhaseItem(val phase: Phase, val usageCount: Int, val cyclesNow: Int = 0)

/** Deleting a phase: plain confirmation, or choosing a replacement when segments use it. */
sealed interface DeleteRequest {
    val phase: Phase

    data class Confirm(override val phase: Phase) : DeleteRequest

    /** [candidates] empty = there is no other phase, so this one cannot be deleted yet. */
    data class NeedsReplacement(override val phase: Phase, val usageCount: Int, val candidates: List<Phase>) :
        DeleteRequest
}

data class PhasesUiState(
    val items: List<PhaseItem> = emptyList(),
    val loaded: Boolean = false,
    val editor: PhaseDraft? = null,
    val showEditorErrors: Boolean = false,
    val deleteRequest: DeleteRequest? = null,
)

@HiltViewModel
class PhasesViewModel @Inject constructor(
    private val phaseRepository: PhaseRepository,
    cycleRepository: CycleRepository,
    clock: Clock,
) : ViewModel() {

    private val local = MutableStateFlow(PhasesUiState())

    private val countsNow = combine(cycleRepository.observeActiveCycles(), clock.minuteTicker()) { cycles, now ->
        PhaseSearch.countsAt(cycles, now)
    }

    val state: StateFlow<PhasesUiState> = combine(
        phaseRepository.observePhases(),
        phaseRepository.observeUsage(),
        countsNow,
        local,
    ) { phases, usage, counts, ui ->
        ui.copy(items = phases.map { PhaseItem(it, usage[it.id] ?: 0, counts[it.id] ?: 0) }, loaded = true)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PhasesUiState())

    private val phases: List<Phase> get() = state.value.items.map { it.phase }

    fun startNew() = local.update { it.copy(editor = PhaseDraft.new(phases), showEditorErrors = false) }

    fun startEdit(phase: Phase) = local.update { it.copy(editor = PhaseDraft.from(phase), showEditorErrors = false) }

    fun updateEditor(draft: PhaseDraft) = local.update { it.copy(editor = draft) }

    fun dismissEditor() = local.update { it.copy(editor = null, showEditorErrors = false) }

    fun saveEditor() {
        val draft = local.value.editor ?: return
        if (draft.errors(phases).isNotEmpty()) {
            local.update { it.copy(showEditorErrors = true) }
            return
        }
        viewModelScope.launch {
            phaseRepository.save(draft.toPhase { UUID.randomUUID().toString() })
            dismissEditor()
        }
    }

    fun requestDelete(phase: Phase) {
        viewModelScope.launch {
            val usage = phaseRepository.usageCount(phase.id)
            val request = if (usage == 0) {
                DeleteRequest.Confirm(phase)
            } else {
                DeleteRequest.NeedsReplacement(phase, usage, phases.filter { it.id != phase.id })
            }
            local.update { it.copy(deleteRequest = request) }
        }
    }

    fun dismissDelete() = local.update { it.copy(deleteRequest = null) }

    /** [replacementId] is required when the phase is used by segments. */
    fun confirmDelete(replacementId: String?) {
        val request = local.value.deleteRequest ?: return
        viewModelScope.launch {
            phaseRepository.delete(request.phase.id, replacementId)
            local.update { it.copy(deleteRequest = null, editor = null, showEditorErrors = false) }
        }
    }
}
