package pl.syzygy.ui.combinations

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import pl.syzygy.data.repository.CombinationRepository
import pl.syzygy.data.repository.CycleRepository
import pl.syzygy.data.repository.PhaseRepository
import pl.syzygy.domain.combination.CombinationEngine
import pl.syzygy.domain.combination.CombinationProblem
import pl.syzygy.domain.model.Combination
import pl.syzygy.domain.model.Cycle
import pl.syzygy.domain.model.Phase
import pl.syzygy.domain.model.TimeInterval
import pl.syzygy.domain.search.SearchTime
import pl.syzygy.ui.common.minuteTicker
import pl.syzygy.ui.navigation.CombinationFormRoute
import pl.syzygy.ui.navigation.CombinationRoute
import java.time.Clock
import java.time.LocalDateTime
import java.util.UUID
import javax.inject.Inject

/** Where a combination stands right now. */
sealed interface CombinationStatus {
    data class Active(val window: TimeInterval) : CombinationStatus
    data class Next(val window: TimeInterval) : CombinationStatus

    /** No window within [CombinationEngine.NEXT_WINDOW_SEARCH_DAYS] days. */
    data object NoWindow : CombinationStatus
    data class Inactive(val problem: CombinationProblem) : CombinationStatus
}

/** A condition ready to show: names instead of ids (null when the cycle or phase is gone). */
data class ConditionView(val cycle: Cycle?, val phase: Phase?)

data class CombinationItem(
    val combination: Combination,
    val conditions: List<ConditionView>,
    val status: CombinationStatus,
)

private fun Combination.views(cycles: Map<String, Cycle>, phases: Map<String, Phase>) =
    conditions.map { ConditionView(cycles[it.cycleId], phases[it.phaseId]) }

private fun status(combination: Combination, cycles: Map<String, Cycle>, now: LocalDateTime): CombinationStatus {
    CombinationEngine.problem(combination, cycles)?.let { return CombinationStatus.Inactive(it) }
    CombinationEngine.windowAt(combination, cycles, now)?.let { return CombinationStatus.Active(it) }
    return CombinationEngine.nextWindow(combination, cycles, now)?.let { CombinationStatus.Next(it) }
        ?: CombinationStatus.NoWindow
}

/** All cycles, archived too: a combination with an archived cycle must say so instead of losing its name. */
private fun CycleRepository.observeAllCycles(): Flow<Map<String, Cycle>> =
    combine(observeActiveCycles(), observeArchivedCycles()) { active, archived -> (active + archived).associateBy { it.id } }

data class CombinationsUiState(val loaded: Boolean = false, val items: List<CombinationItem> = emptyList())

/** The "Kombinacje" tab: saved combinations with their state now. */
@HiltViewModel
class CombinationsViewModel @Inject constructor(
    combinationRepository: CombinationRepository,
    cycleRepository: CycleRepository,
    phaseRepository: PhaseRepository,
    clock: Clock,
) : ViewModel() {

    val state: StateFlow<CombinationsUiState> = combine(
        combinationRepository.observeCombinations(),
        cycleRepository.observeAllCycles(),
        phaseRepository.observePhases(),
        clock.minuteTicker(),
    ) { combinations, cycles, phases, now ->
        val phaseMap = phases.associateBy { it.id }
        CombinationsUiState(
            loaded = true,
            items = combinations.map { CombinationItem(it, it.views(cycles, phaseMap), status(it, cycles, now)) },
        )
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CombinationsUiState())
}

data class CombinationWindowsUiState(
    val loaded: Boolean = false,
    val item: CombinationItem? = null,
    val time: SearchTime = SearchTime.Now,
    val now: LocalDateTime? = null,
    val windows: List<TimeInterval> = emptyList(),
    /** The first window starting after the start of the chosen time. */
    val nextWindow: TimeInterval? = null,
)

/** Windows of one combination now, on a day or in a range (like the phase search). */
@HiltViewModel
class CombinationWindowsViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    combinationRepository: CombinationRepository,
    cycleRepository: CycleRepository,
    phaseRepository: PhaseRepository,
    clock: Clock,
) : ViewModel() {

    private val route = savedStateHandle.toRoute<CombinationRoute>()
    private val time = MutableStateFlow(
        route.at?.let { runCatching { LocalDateTime.parse(it) }.getOrNull() }?.let(SearchTime::Moment) ?: SearchTime.Now,
    )

    val state: StateFlow<CombinationWindowsUiState> = combine(
        combine(combinationRepository.observeCombination(route.combinationId), cycleRepository.observeAllCycles(), ::Pair),
        phaseRepository.observePhases(),
        time,
        clock.minuteTicker(),
    ) { (combination, cycles), phases, time, now ->
        if (combination == null) return@combine CombinationWindowsUiState(loaded = true, now = now, time = time)
        val range = time.range(now)
        CombinationWindowsUiState(
            loaded = true,
            item = CombinationItem(combination, combination.views(cycles, phases.associateBy { it.id }), status(combination, cycles, now)),
            time = time,
            now = now,
            windows = CombinationEngine.windows(combination, cycles, range.start, range.end),
            nextWindow = CombinationEngine.nextWindow(combination, cycles, range.start),
        )
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CombinationWindowsUiState())

    fun pickTime(value: SearchTime) = time.update { value }
}

data class CombinationFormUiState(
    val loaded: Boolean = false,
    val draft: CombinationDraft = CombinationDraft(),
    /** Cycles that can be picked: not archived, plus any archived one the combination already uses. */
    val cycles: List<Cycle> = emptyList(),
    val phases: Map<String, Phase> = emptyMap(),
    val showErrors: Boolean = false,
    val done: Boolean = false,
    val deleted: Boolean = false,
)

/** Add or edit a combination. */
@HiltViewModel
class CombinationFormViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val combinationRepository: CombinationRepository,
    private val cycleRepository: CycleRepository,
    private val phaseRepository: PhaseRepository,
) : ViewModel() {

    private val combinationId = savedStateHandle.toRoute<CombinationFormRoute>().combinationId
    private val _state = MutableStateFlow(CombinationFormUiState())
    val state: StateFlow<CombinationFormUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            val draft = combinationId?.let { combinationRepository.getCombination(it) }?.let(CombinationDraft::from)
                ?: CombinationDraft()
            val active = cycleRepository.observeActiveCycles().first()
            val used = draft.conditions.mapNotNull { it.cycleId }.toSet()
            val archivedInUse = cycleRepository.observeArchivedCycles().first().filter { it.id in used }
            _state.value = CombinationFormUiState(
                loaded = true,
                draft = draft,
                cycles = active + archivedInUse,
                phases = phaseRepository.observePhases().first().associateBy { it.id },
            )
        }
    }

    fun update(change: (CombinationDraft) -> CombinationDraft) = _state.update { it.copy(draft = change(it.draft)) }

    fun save() {
        val current = _state.value
        if (current.draft.errors().isNotEmpty()) {
            _state.update { it.copy(showErrors = true) }
            return
        }
        viewModelScope.launch {
            combinationRepository.save(current.draft.toCombination { UUID.randomUUID().toString() })
            _state.update { it.copy(done = true) }
        }
    }

    fun delete() {
        val id = combinationId ?: return
        viewModelScope.launch {
            combinationRepository.delete(id)
            _state.update { it.copy(deleted = true) }
        }
    }
}
