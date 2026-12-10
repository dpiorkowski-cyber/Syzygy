package pl.syzygy.ui.combinations

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import pl.syzygy.R
import pl.syzygy.domain.model.Cycle
import pl.syzygy.domain.model.Phase
import pl.syzygy.ui.components.DurationField
import pl.syzygy.ui.components.PhaseBadge

/** What the picker dialog is choosing: the cycle or the phase of condition [index]. */
private data class Picking(val index: Int, val cycle: Boolean)

/** Add or edit a combination: name, conditions "cycle + phase", notification and lead time. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CombinationFormScreen(
    onDone: () -> Unit,
    onDeleted: () -> Unit,
    viewModel: CombinationFormViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val draft = state.draft
    val errors = if (state.showErrors) draft.errors() else emptyList()
    var picking by remember { mutableStateOf<Picking?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }

    LaunchedEffect(state.done, state.deleted) {
        when {
            state.deleted -> onDeleted()
            state.done -> onDone()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(stringResource(if (draft.isNew) R.string.combination_new else R.string.combination_edit))
                },
                navigationIcon = {
                    IconButton(onClick = onDone) { Icon(painterResource(R.drawable.ic_close), stringResource(R.string.action_cancel)) }
                },
                actions = {
                    if (!draft.isNew) {
                        IconButton(onClick = { confirmDelete = true }) {
                            Icon(painterResource(R.drawable.ic_delete), stringResource(R.string.action_delete))
                        }
                    }
                    IconButton(onClick = viewModel::save, enabled = state.loaded) {
                        Icon(painterResource(R.drawable.ic_check), stringResource(R.string.action_save))
                    }
                },
            )
        },
    ) { padding ->
        if (!state.loaded) return@Scaffold
        Column(
            Modifier
                .padding(padding)
                .fillMaxSize()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            OutlinedTextField(
                value = draft.name,
                onValueChange = { name -> viewModel.update { it.copy(name = name) } },
                label = { Text(stringResource(R.string.combination_name)) },
                singleLine = true,
                isError = CombinationDraftError.BLANK_NAME in errors,
                modifier = Modifier.fillMaxWidth(),
            )

            Text(stringResource(R.string.combination_conditions), style = MaterialTheme.typography.titleSmall)
            Text(stringResource(R.string.combination_conditions_hint), style = MaterialTheme.typography.bodySmall)
            draft.conditions.forEachIndexed { index, condition ->
                ConditionCard(
                    cycle = state.cycles.firstOrNull { it.id == condition.cycleId },
                    phase = condition.phaseId?.let { state.phases[it] },
                    onPickCycle = { picking = Picking(index, cycle = true) },
                    onPickPhase = { picking = Picking(index, cycle = false) },
                    onRemove = { viewModel.update { it.withoutCondition(index) } },
                )
            }
            OutlinedButton(onClick = { viewModel.update { it.withCondition() } }) {
                Text(stringResource(R.string.combination_add_condition))
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.combination_notify), style = MaterialTheme.typography.bodyLarge)
                    Text(stringResource(R.string.combination_notify_hint), style = MaterialTheme.typography.bodySmall)
                }
                Switch(checked = draft.notify, onCheckedChange = { on -> viewModel.update { it.copy(notify = on) } })
            }
            if (draft.notify) {
                DurationField(
                    value = draft.leadTime,
                    onValueChange = { value -> viewModel.update { it.copy(leadTime = value) } },
                    label = stringResource(R.string.phase_lead_time),
                    isError = CombinationDraftError.INVALID_LEAD_TIME in errors,
                )
                Text(stringResource(R.string.phase_lead_time_hint), style = MaterialTheme.typography.bodySmall)
            }

            errors.forEach { error ->
                Text(stringResource(errorText(error)), color = MaterialTheme.colorScheme.error)
            }
        }
    }

    picking?.let { current ->
        val condition = draft.conditions.getOrNull(current.index)
        if (condition == null) {
            picking = null
        } else if (current.cycle) {
            PickerDialog(
                title = stringResource(R.string.combination_pick_cycle),
                items = state.cycles,
                label = { it.name },
                onPick = { cycle ->
                    viewModel.update { it.withCycle(current.index, cycle) }
                    picking = null
                },
                onDismiss = { picking = null },
            )
        } else {
            val cycle = state.cycles.firstOrNull { it.id == condition.cycleId }
            // Only phases the cycle goes through, in the order of its segments.
            val phases = cycle?.segments?.map { it.phaseId }?.distinct()?.mapNotNull { state.phases[it] }.orEmpty()
            PickerDialog(
                title = stringResource(R.string.combination_pick_phase),
                items = phases,
                label = { it.name },
                badge = { PhaseBadge(it.color, it.icon, size = 32.dp) },
                onPick = { phase ->
                    viewModel.update { it.withPhase(current.index, phase.id) }
                    picking = null
                },
                onDismiss = { picking = null },
            )
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(R.string.combination_delete_title)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    viewModel.delete()
                }) { Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
}

@Composable
private fun ConditionCard(
    cycle: Cycle?,
    phase: Phase?,
    onPickCycle: () -> Unit,
    onPickPhase: () -> Unit,
    onRemove: () -> Unit,
) {
    OutlinedCard(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                ListItem(
                    modifier = Modifier.clickable(onClick = onPickCycle),
                    overlineContent = { Text(stringResource(R.string.combination_cycle)) },
                ) { Text(cycle?.name ?: stringResource(R.string.combination_pick_cycle)) }
                ListItem(
                    modifier = Modifier.clickable(enabled = cycle != null, onClick = onPickPhase),
                    overlineContent = { Text(stringResource(R.string.combination_phase)) },
                    leadingContent = phase?.let { { PhaseBadge(it.color, it.icon, size = 28.dp) } },
                ) { Text(phase?.name ?: stringResource(R.string.combination_pick_phase)) }
            }
            IconButton(onClick = onRemove) {
                Icon(painterResource(R.drawable.ic_remove), stringResource(R.string.combination_remove_condition))
            }
        }
    }
}

@Composable
private fun <T> PickerDialog(
    title: String,
    items: List<T>,
    label: (T) -> String,
    onPick: (T) -> Unit,
    onDismiss: () -> Unit,
    badge: (@Composable (T) -> Unit)? = null,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (items.isEmpty()) Text(stringResource(R.string.combination_nothing_to_pick))
                items.forEach { item ->
                    ListItem(
                        leadingContent = badge?.let { { it(item) } },
                        modifier = Modifier.clickable { onPick(item) },
                    ) { Text(label(item)) }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

private fun errorText(error: CombinationDraftError): Int = when (error) {
    CombinationDraftError.BLANK_NAME -> R.string.combination_error_name
    CombinationDraftError.TOO_FEW_CONDITIONS -> R.string.combination_error_too_few
    CombinationDraftError.INCOMPLETE_CONDITION -> R.string.combination_error_incomplete
    CombinationDraftError.SAME_CYCLE_TWICE -> R.string.combination_error_same_cycle
    CombinationDraftError.INVALID_LEAD_TIME -> R.string.phase_error_lead_time
}
