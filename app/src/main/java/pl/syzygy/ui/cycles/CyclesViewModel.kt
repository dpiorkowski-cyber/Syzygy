package pl.syzygy.ui.cycles

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import pl.syzygy.data.repository.CycleRepository
import pl.syzygy.data.repository.PhaseRepository
import pl.syzygy.data.settings.SettingsRepository
import pl.syzygy.domain.model.Cycle
import pl.syzygy.domain.model.Occurrence
import pl.syzygy.domain.model.Phase
import pl.syzygy.domain.model.TimeInterval
import pl.syzygy.domain.model.TimelineWindow
import pl.syzygy.domain.time.CycleStatus
import pl.syzygy.domain.time.CycleStatusCalculator
import pl.syzygy.domain.time.OverlapDetector
import pl.syzygy.domain.time.TimeEngine
import pl.syzygy.ui.common.minuteTicker
import java.time.Clock
import java.time.LocalDateTime
import javax.inject.Inject

/** One row of the main list. [occurrences] fill the shared timeline window. */
data class CycleRow(
    val cycle: Cycle,
    val status: CycleStatus,
    val occurrences: List<Occurrence>,
)

/** One chip of the "Now" bar: a phase with at least its threshold of cycles in it right now. */
data class NowOverlap(val phase: Phase, val cycleCount: Int)

data class CyclesUiState(
    val loaded: Boolean = false,
    val now: LocalDateTime? = null,
    val window: TimelineWindow = TimelineWindow.WEEK,
    val windowRange: TimeInterval? = null,
    val rows: List<CycleRow> = emptyList(),
    val archived: List<Cycle> = emptyList(),
    val phases: Map<String, Phase> = emptyMap(),
    val overlaps: List<NowOverlap> = emptyList(),
)

/** Main screen: "Now" bar, cycle list with a shared timeline window, archived cycles. */
@HiltViewModel
class CyclesViewModel @Inject constructor(
    private val cycleRepository: CycleRepository,
    phaseRepository: PhaseRepository,
    settingsRepository: SettingsRepository,
    clock: Clock,
) : ViewModel() {

    /** Window picked on this screen; null = the default from settings. */
    private val pickedWindow = MutableStateFlow<TimelineWindow?>(null)

    private val window = combine(settingsRepository.settings, pickedWindow) { settings, picked ->
        picked ?: settings.timelineWindow
    }

    private val data = combine(
        cycleRepository.observeActiveCycles(),
        cycleRepository.observeArchivedCycles(),
        phaseRepository.observePhases().map { list -> list.associateBy { it.id } },
    ) { active, archived, phases -> Triple(active, archived, phases) }

    val state: StateFlow<CyclesUiState> = combine(data, window, clock.minuteTicker()) { (active, archived, phases), window, now ->
        val range = window.rangeAround(now)
        CyclesUiState(
            loaded = true,
            now = now,
            window = window,
            windowRange = range,
            rows = active.map { cycle ->
                CycleRow(
                    cycle = cycle,
                    status = CycleStatusCalculator.status(cycle, now),
                    occurrences = TimeEngine.occurrences(cycle, range.start, range.end),
                )
            },
            archived = archived,
            phases = phases,
            overlaps = OverlapDetector.activeAt(active, phases.values.toList(), now).mapNotNull { overlap ->
                phases[overlap.phaseId]?.let { NowOverlap(it, overlap.slices.last().cycleIds.size) }
            },
        )
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CyclesUiState())

    fun pickWindow(window: TimelineWindow) {
        pickedWindow.value = window
    }

    /** Saves the order after a drag: [orderedIds] from top to bottom. */
    fun reorder(orderedIds: List<String>) {
        viewModelScope.launch { cycleRepository.reorder(orderedIds) }
    }
}
