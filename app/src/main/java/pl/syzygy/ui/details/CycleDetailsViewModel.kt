package pl.syzygy.ui.details

import android.net.Uri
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
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import pl.syzygy.backup.BackupService
import pl.syzygy.data.repository.CycleRepository
import pl.syzygy.data.repository.PhaseRepository
import pl.syzygy.domain.model.Cycle
import pl.syzygy.domain.model.Occurrence
import pl.syzygy.domain.model.Phase
import pl.syzygy.domain.model.TimeInterval
import pl.syzygy.domain.time.CycleStatus
import pl.syzygy.domain.time.CycleStatusCalculator
import pl.syzygy.domain.time.TimeEngine
import pl.syzygy.ui.common.minuteTicker
import pl.syzygy.ui.navigation.CycleDetailsRoute
import java.io.IOException
import java.time.Clock
import java.time.LocalDateTime
import javax.inject.Inject

data class CycleDetailsUiState(
    val loaded: Boolean = false,
    val cycle: Cycle? = null,
    val now: LocalDateTime? = null,
    val status: CycleStatus? = null,
    val period: TimeInterval? = null,
    val periodOccurrences: List<Occurrence> = emptyList(),
    val upcoming: List<Occurrence> = emptyList(),
    val phases: Map<String, Phase> = emptyMap(),
)

/** Details of one cycle: full axis of the current period, segments, upcoming phase changes. */
@HiltViewModel
class CycleDetailsViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val cycleRepository: CycleRepository,
    phaseRepository: PhaseRepository,
    private val backupService: BackupService,
    clock: Clock,
) : ViewModel() {

    private val cycleId = savedStateHandle.toRoute<CycleDetailsRoute>().cycleId

    val state: StateFlow<CycleDetailsUiState> = combine(
        cycleRepository.observeCycle(cycleId),
        phaseRepository.observePhases().map { list -> list.associateBy { it.id } },
        clock.minuteTicker(),
    ) { cycle, phases, now ->
        if (cycle == null) {
            CycleDetailsUiState(loaded = true, now = now, phases = phases)
        } else {
            val period = CycleStatusCalculator.periodAt(cycle, now)
            CycleDetailsUiState(
                loaded = true,
                cycle = cycle,
                now = now,
                status = CycleStatusCalculator.status(cycle, now),
                period = period,
                periodOccurrences = period?.let { TimeEngine.occurrences(cycle, it.start, it.end) }.orEmpty(),
                upcoming = CycleStatusCalculator.upcomingChanges(cycle, now, UPCOMING_COUNT),
                phases = phases,
            )
        }
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CycleDetailsUiState())

    fun toggleNotifications() {
        val cycle = state.value.cycle ?: return
        viewModelScope.launch { cycleRepository.setNotificationsEnabled(cycle.id, !cycle.notificationsEnabled) }
    }

    fun toggleArchived() {
        val cycle = state.value.cycle ?: return
        viewModelScope.launch { cycleRepository.setArchived(cycle.id, !cycle.archived) }
    }

    /** Result of the last JSON export to show once: true saved, false failed, null nothing to show. */
    private val _exported = MutableStateFlow<Boolean?>(null)
    val exported: StateFlow<Boolean?> = _exported

    fun exportFileName(): String = backupService.cycleFileName(state.value.cycle?.name.orEmpty())

    fun export(uri: Uri) {
        viewModelScope.launch {
            _exported.value = try {
                backupService.exportCycle(cycleId, uri)
            } catch (e: IOException) {
                false
            } catch (e: SecurityException) {
                false
            }
        }
    }

    fun exportShown() {
        _exported.value = null
    }

    private companion object {
        const val UPCOMING_COUNT = 5
    }
}
