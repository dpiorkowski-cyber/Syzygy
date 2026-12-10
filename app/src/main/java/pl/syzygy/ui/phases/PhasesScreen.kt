package pl.syzygy.ui.phases

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import pl.syzygy.R
import pl.syzygy.domain.model.Phase
import pl.syzygy.ui.combinations.CombinationsList
import pl.syzygy.ui.components.PhaseBadge
import pl.syzygy.ui.components.PlaceholderScreen

/** The Phases tab: two cards, the phase catalog and the combinations (SPEC.md "Ekrany"). */
@Composable
fun PhasesScreen(
    onSearchPhase: (phaseId: String) -> Unit,
    onOpenCombination: (combinationId: String) -> Unit,
    onAddCombination: () -> Unit,
) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    Column(Modifier.fillMaxSize()) {
        PrimaryTabRow(selectedTabIndex = tab) {
            Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text(stringResource(R.string.tab_phases)) })
            Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text(stringResource(R.string.tab_combinations)) })
        }
        if (tab == 0) {
            PhaseCatalog(onSearchPhase)
        } else {
            CombinationsList(onOpen = onOpenCombination, onAdd = onAddCombination)
        }
    }
}

/** Phase catalog: list with "cycles in this phase now", add, edit, delete with a replacement phase. */
@Composable
private fun PhaseCatalog(
    onSearchPhase: (phaseId: String) -> Unit,
    viewModel: PhasesViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    Box(Modifier.fillMaxSize()) {
        if (state.loaded && state.items.isEmpty()) {
            PlaceholderScreen(R.string.phases_empty)
        } else {
            LazyColumn(contentPadding = PaddingValues(bottom = 88.dp)) {
                items(state.items, key = { it.phase.id }) { item ->
                    PhaseRow(
                        item,
                        onClick = { viewModel.startEdit(item.phase) },
                        onSearch = { onSearchPhase(item.phase.id) },
                    )
                    HorizontalDivider()
                }
            }
        }
        FloatingActionButton(
            onClick = viewModel::startNew,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp),
        ) {
            Icon(painterResource(R.drawable.ic_add), stringResource(R.string.phases_add))
        }
    }

    state.editor?.let { draft ->
        PhaseEditorDialog(
            draft = draft,
            others = state.items.map { it.phase },
            showErrors = state.showEditorErrors,
            onChange = viewModel::updateEditor,
            onSave = viewModel::saveEditor,
            onDismiss = viewModel::dismissEditor,
            onDelete = draft.id?.let { id ->
                { state.items.firstOrNull { it.phase.id == id }?.let { viewModel.requestDelete(it.phase) } }
            },
        )
    }

    state.deleteRequest?.let { request ->
        DeletePhaseDialog(request, onConfirm = viewModel::confirmDelete, onDismiss = viewModel::dismissDelete)
    }
}

@Composable
private fun PhaseRow(item: PhaseItem, onClick: () -> Unit, onSearch: () -> Unit) {
    val phase = item.phase
    val notify = listOfNotNull(
        stringResource(R.string.phase_notify_summary_entry).takeIf { phase.notifyOnEntry },
        stringResource(R.string.phase_notify_summary_overlap, phase.overlapThreshold).takeIf { phase.notifyOnOverlap },
    )
    ListItem(
        content = { Text(phase.name) },
        supportingContent = {
            Column {
                Text(
                    if (item.usageCount == 0) {
                        stringResource(R.string.phase_unused)
                    } else {
                        pluralStringResource(R.plurals.phase_usage, item.usageCount, item.usageCount)
                    },
                )
                if (notify.isNotEmpty()) {
                    Text(stringResource(R.string.phase_notify_summary, notify.joinToString(", ")))
                }
            }
        },
        leadingContent = { PhaseBadge(phase.color, phase.icon) },
        trailingContent = {
            // Number of cycles in this phase now; opens the search for this phase.
            TextButton(onClick = onSearch) {
                Text(
                    pluralStringResource(R.plurals.phase_cycles_now, item.cyclesNow, item.cyclesNow),
                    fontWeight = if (item.cyclesNow > 0) FontWeight.Bold else FontWeight.Normal,
                )
            }
        },
        modifier = Modifier.clickable(onClick = onClick),
    )
}

@Composable
private fun DeletePhaseDialog(
    request: DeleteRequest,
    onConfirm: (replacementId: String?) -> Unit,
    onDismiss: () -> Unit,
) {
    var replacement by remember(request) { mutableStateOf<Phase?>(null) }
    val needsReplacement = request is DeleteRequest.NeedsReplacement
    val canDelete = when (request) {
        is DeleteRequest.Confirm -> true
        is DeleteRequest.NeedsReplacement -> request.candidates.isNotEmpty()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.phase_delete_title, request.phase.name)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                when (request) {
                    is DeleteRequest.Confirm -> Text(stringResource(R.string.phase_delete_confirm))
                    is DeleteRequest.NeedsReplacement -> if (request.candidates.isEmpty()) {
                        Text(stringResource(R.string.phase_delete_no_candidates))
                    } else {
                        Text(pluralStringResource(R.plurals.phase_delete_replace, request.usageCount, request.usageCount))
                        Column(Modifier.padding(top = 8.dp)) {
                            request.candidates.forEach { candidate ->
                                ListItem(
                                    content = { Text(candidate.name) },
                                    leadingContent = {
                                        RadioButton(selected = replacement == candidate, onClick = null)
                                    },
                                    trailingContent = { PhaseBadge(candidate.color, candidate.icon, size = 28.dp) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .selectable(selected = replacement == candidate) { replacement = candidate },
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (canDelete) {
                TextButton(
                    onClick = { onConfirm(replacement?.id) },
                    enabled = !needsReplacement || replacement != null,
                ) {
                    Text(
                        stringResource(
                            if (needsReplacement) R.string.phase_delete_replace_and_delete else R.string.action_delete,
                        ),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            } else {
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_ok)) }
            }
        },
        dismissButton = if (canDelete) {
            { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } }
        } else {
            null
        },
    )
}
