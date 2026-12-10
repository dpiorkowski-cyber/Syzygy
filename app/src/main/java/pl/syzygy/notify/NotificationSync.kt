package pl.syzygy.notify

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import pl.syzygy.data.repository.CombinationRepository
import pl.syzygy.data.repository.CycleRepository
import pl.syzygy.data.repository.PhaseRepository
import javax.inject.Inject
import javax.inject.Singleton

/** Plans notifications again after every change of cycles, phases or combinations (and once when the app starts). */
@Singleton
class NotificationSync @Inject constructor(
    @ApplicationContext private val context: Context,
    private val cycleRepository: CycleRepository,
    private val phaseRepository: PhaseRepository,
    private val combinationRepository: CombinationRepository,
) {
    @OptIn(FlowPreview::class)
    fun start(scope: CoroutineScope) {
        combine(
            cycleRepository.observeActiveCycles(),
            phaseRepository.observePhases(),
            combinationRepository.observeCombinations(),
        ) { cycles, phases, combinations -> Triple(cycles, phases, combinations) }
            // Several quick edits (e.g. saving a cycle with its segments) give one planning run.
            .debounce(DEBOUNCE_MS)
            .onEach { RescheduleWorker.runNow(context) }
            .launchIn(scope)
    }

    private companion object {
        const val DEBOUNCE_MS = 500L
    }
}
