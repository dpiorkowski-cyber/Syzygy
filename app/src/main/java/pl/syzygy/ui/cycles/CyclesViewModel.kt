package pl.syzygy.ui.cycles

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import pl.syzygy.data.repository.CycleRepository
import pl.syzygy.domain.model.Cycle
import javax.inject.Inject

data class CyclesUiState(val cycles: List<Cycle> = emptyList(), val loaded: Boolean = false)

/** Simple cycle list until the full main screen (step 4). */
@HiltViewModel
class CyclesViewModel @Inject constructor(
    cycleRepository: CycleRepository,
) : ViewModel() {
    val state: StateFlow<CyclesUiState> = cycleRepository.observeActiveCycles()
        .map { CyclesUiState(it, loaded = true) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CyclesUiState())
}
