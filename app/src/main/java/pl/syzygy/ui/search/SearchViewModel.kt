package pl.syzygy.ui.search

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import pl.syzygy.data.repository.CycleRepository
import pl.syzygy.data.repository.PhaseRepository
import pl.syzygy.domain.model.Phase
import pl.syzygy.domain.model.TimeInterval
import pl.syzygy.domain.search.PhaseSearch
import pl.syzygy.domain.search.PhaseSearchResult
import pl.syzygy.domain.search.SearchTime
import pl.syzygy.ui.common.minuteTicker
import pl.syzygy.ui.navigation.SearchRoute
import java.time.Clock
import java.time.LocalDateTime
import javax.inject.Inject

data class SearchUiState(
    val loaded: Boolean = false,
    val phases: List<Phase> = emptyList(),
    val phase: Phase? = null,
    val time: SearchTime = SearchTime.Now,
    val now: LocalDateTime? = null,
    val range: TimeInterval? = null,
    val results: List<PhaseSearchResult> = emptyList(),
)

/** Search: cycles in a phase now, on a day or in a range of days, with the next entry for each cycle. */
@HiltViewModel
class SearchViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    cycleRepository: CycleRepository,
    phaseRepository: PhaseRepository,
    clock: Clock,
) : ViewModel() {

    private data class Query(val phaseId: String?, val time: SearchTime)

    private val query = MutableStateFlow(
        savedStateHandle.toRoute<SearchRoute>().let { route ->
            val moment = route.at?.let { runCatching { LocalDateTime.parse(it) }.getOrNull() }
            Query(route.phaseId, moment?.let(SearchTime::Moment) ?: SearchTime.Now)
        },
    )

    val state: StateFlow<SearchUiState> = combine(
        cycleRepository.observeActiveCycles(),
        phaseRepository.observePhases(),
        query,
        clock.minuteTicker(),
    ) { cycles, phases, query, now ->
        // No phase picked yet (opened from the top bar): start with the first one.
        val phase = phases.firstOrNull { it.id == query.phaseId } ?: phases.firstOrNull()
        val range = query.time.range(now)
        SearchUiState(
            loaded = true,
            phases = phases,
            phase = phase,
            time = query.time,
            now = now,
            range = range,
            results = phase?.let { PhaseSearch.search(cycles, it.id, range.start, range.end) }.orEmpty(),
        )
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SearchUiState())

    fun pickPhase(phaseId: String) = query.update { it.copy(phaseId = phaseId) }

    fun pickTime(time: SearchTime) = query.update { it.copy(time = time) }
}
