package pl.syzygy.ui.search

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import pl.syzygy.R
import pl.syzygy.domain.model.Phase
import pl.syzygy.domain.search.PhaseSearchResult
import pl.syzygy.domain.search.SearchTime
import pl.syzygy.ui.components.PhaseBadge
import pl.syzygy.ui.components.PlaceholderScreen
import pl.syzygy.ui.format.formatDate
import pl.syzygy.ui.format.formatDateTime
import pl.syzygy.ui.format.rangeText
import pl.syzygy.ui.format.untilText
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

private const val MAX_INTERVALS_SHOWN = 5

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(
    onBack: () -> Unit,
    onOpenCycle: (String) -> Unit,
    viewModel: SearchViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var showPhasePicker by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.title_search)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(painterResource(R.drawable.ic_arrow_back), stringResource(R.string.action_back))
                    }
                },
            )
        },
    ) { padding ->
        val now = state.now
        val phase = state.phase
        when {
            !state.loaded || now == null -> Unit
            phase == null -> Box(Modifier.padding(padding)) { PlaceholderScreen(R.string.search_no_phases) }
            else -> LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .padding(padding)
                    .fillMaxSize(),
            ) {
                item(key = "phase") { PhaseField(phase, onClick = { showPhasePicker = true }) }
                item(key = "time") { SearchTimeSelector(state.time, now, viewModel::pickTime) }
                item(key = "count") {
                    Text(
                        if (state.results.isEmpty()) {
                            stringResource(R.string.search_empty)
                        } else {
                            pluralStringResource(R.plurals.search_result_count, state.results.size, state.results.size)
                        },
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
                items(state.results, key = { it.cycle.id }) { result ->
                    ResultCard(result, now, onClick = { onOpenCycle(result.cycle.id) })
                }
            }
        }
    }

    if (showPhasePicker) {
        PhasePickerDialog(
            phases = state.phases,
            onPick = {
                viewModel.pickPhase(it)
                showPhasePicker = false
            },
            onDismiss = { showPhasePicker = false },
        )
    }
}

@Composable
private fun PhaseField(phase: Phase, onClick: () -> Unit) {
    OutlinedCard(Modifier.fillMaxWidth()) {
        ListItem(
            modifier = Modifier.clickable(onClick = onClick),
            overlineContent = { Text(stringResource(R.string.search_phase)) },
            leadingContent = { PhaseBadge(phase.color, phase.icon) },
            trailingContent = { Icon(painterResource(R.drawable.ic_expand_more), stringResource(R.string.search_pick_phase)) },
        ) { Text(phase.name, style = MaterialTheme.typography.titleMedium) }
    }
}

@Composable
private fun ResultCard(result: PhaseSearchResult, now: LocalDateTime, onClick: () -> Unit) {
    Card(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(result.cycle.name, style = MaterialTheme.typography.titleMedium)
            if (result.alwaysInPhase) {
                AlwaysInPhaseText(result, now)
            } else {
                Stays(result, now)
            }
        }
    }
}

/** Only this phase in the cycle: no stays to list and no entries to wait for. */
@Composable
private fun AlwaysInPhaseText(result: PhaseSearchResult, now: LocalDateTime) {
    val start = result.cycle.start?.takeIf { it > now }
    Text(
        if (start != null) {
            stringResource(R.string.search_always_from, formatDateTime(start))
        } else {
            stringResource(R.string.search_always)
        },
        style = MaterialTheme.typography.bodyMedium,
    )
}

@Composable
private fun Stays(result: PhaseSearchResult, now: LocalDateTime) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        result.intervals.take(MAX_INTERVALS_SHOWN).forEach { interval ->
            Text(rangeText(interval.start, interval.end), style = MaterialTheme.typography.bodyMedium)
        }
        val hidden = result.intervals.size - MAX_INTERVALS_SHOWN
        if (hidden > 0) {
            Text(
                pluralStringResource(R.plurals.search_more_intervals, hidden, hidden),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.size(4.dp))
        val next = result.nextEntry
        Text(
            if (next != null) {
                stringResource(
                    R.string.search_next_entry,
                    formatDateTime(next),
                    untilText(ChronoUnit.MINUTES.between(now, next)),
                )
            } else {
                stringResource(R.string.search_no_next_entry)
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun PhasePickerDialog(phases: List<Phase>, onPick: (String) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.search_pick_phase)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                phases.forEach { phase ->
                    ListItem(
                        leadingContent = { PhaseBadge(phase.color, phase.icon, size = 32.dp) },
                        modifier = Modifier.clickable { onPick(phase.id) },
                    ) { Text(phase.name) }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

