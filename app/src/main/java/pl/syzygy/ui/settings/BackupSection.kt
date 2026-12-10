package pl.syzygy.ui.settings

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import pl.syzygy.R
import pl.syzygy.backup.BackupException
import pl.syzygy.backup.BackupService
import pl.syzygy.backup.ConflictChoice
import pl.syzygy.backup.ImportMode
import pl.syzygy.backup.ImportResult
import pl.syzygy.backup.PendingImport
import java.io.IOException
import javax.inject.Inject

/** Steps of the export and import flow shown as dialogs. */
sealed interface BackupState {
    data object Idle : BackupState
    data object Busy : BackupState
    data object Exported : BackupState
    data class ChooseMode(val pending: PendingImport) : BackupState
    data class ResolveConflicts(val pending: PendingImport, val choices: Map<String, ConflictChoice>) : BackupState
    data class Imported(val result: ImportResult) : BackupState
    data class Failed(val reason: BackupException.Reason?) : BackupState
}

@HiltViewModel
class BackupViewModel @Inject constructor(
    private val service: BackupService,
) : ViewModel() {

    private val _state = MutableStateFlow<BackupState>(BackupState.Idle)
    val state: StateFlow<BackupState> = _state

    fun fileName() = service.fileName()

    fun export(uri: Uri) = run {
        service.exportAll(uri)
        BackupState.Exported
    }

    fun read(uri: Uri) = run { BackupState.ChooseMode(service.read(uri)) }

    fun chooseMode(mode: ImportMode) {
        val pending = (state.value as? BackupState.ChooseMode)?.pending ?: return
        if (mode == ImportMode.APPEND && pending.conflicts.isNotEmpty()) {
            _state.value = BackupState.ResolveConflicts(
                pending,
                pending.conflicts.associate { it.imported.id to ConflictChoice.MERGE },
            )
        } else {
            apply(pending, mode, emptyMap())
        }
    }

    fun setChoice(phaseId: String, choice: ConflictChoice) {
        val current = state.value as? BackupState.ResolveConflicts ?: return
        _state.value = current.copy(choices = current.choices + (phaseId to choice))
    }

    fun confirmConflicts() {
        val current = state.value as? BackupState.ResolveConflicts ?: return
        apply(current.pending, ImportMode.APPEND, current.choices)
    }

    fun dismiss() {
        _state.value = BackupState.Idle
    }

    private fun apply(pending: PendingImport, mode: ImportMode, choices: Map<String, ConflictChoice>) =
        run { BackupState.Imported(service.apply(pending, mode, choices)) }

    private fun run(block: suspend () -> BackupState) {
        _state.value = BackupState.Busy
        viewModelScope.launch {
            _state.value = try {
                block()
            } catch (e: BackupException) {
                BackupState.Failed(e.reason)
            } catch (e: IOException) {
                BackupState.Failed(null)
            } catch (e: SecurityException) {
                BackupState.Failed(null)
            }
        }
    }
}

/** "Kopia danych": JSON export and import (SPEC.md "Kopie i przenoszenie danych"). */
@Composable
fun BackupSection(viewModel: BackupViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(MIME_JSON)) { uri ->
        uri?.let(viewModel::export)
    }
    // Some file managers label JSON as plain text or as a generic binary file.
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let(viewModel::read)
    }

    Column {
        SettingsSectionTitle(stringResource(R.string.settings_section_backup))
        ListItem(supportingContent = { Text(stringResource(R.string.backup_hint)) }) {
            Text(stringResource(R.string.backup_title))
        }
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val busy = state == BackupState.Busy
            OutlinedButton(onClick = { exportLauncher.launch(viewModel.fileName()) }, enabled = !busy) {
                Text(stringResource(R.string.backup_export))
            }
            OutlinedButton(
                onClick = { importLauncher.launch(arrayOf(MIME_JSON, "text/plain", "application/octet-stream")) },
                enabled = !busy,
            ) { Text(stringResource(R.string.backup_import)) }
            if (busy) CircularProgressIndicator(Modifier.size(24.dp))
        }
    }

    BackupDialogs(state, viewModel)
}

@Composable
private fun BackupDialogs(state: BackupState, viewModel: BackupViewModel) {
    when (state) {
        BackupState.Idle, BackupState.Busy -> Unit
        BackupState.Exported -> InfoDialog(stringResource(R.string.backup_exported), viewModel::dismiss)
        is BackupState.ChooseMode -> ModeDialog(state.pending, viewModel::chooseMode, viewModel::dismiss)
        is BackupState.ResolveConflicts -> ConflictsDialog(state, viewModel)
        is BackupState.Imported -> InfoDialog(importSummary(state.result), viewModel::dismiss)
        is BackupState.Failed -> InfoDialog(
            stringResource(
                when (state.reason) {
                    BackupException.Reason.NEWER_VERSION -> R.string.backup_error_newer
                    BackupException.Reason.INVALID -> R.string.backup_error_invalid
                    null -> R.string.backup_error_io
                },
            ),
            viewModel::dismiss,
        )
    }
}

@Composable
private fun importSummary(result: ImportResult): String {
    val parts = buildList {
        add(pluralStringResource(R.plurals.backup_cycles, result.cycles, result.cycles))
        add(pluralStringResource(R.plurals.backup_imported_phases, result.phases, result.phases))
        if (result.combinations > 0) {
            add(pluralStringResource(R.plurals.backup_combinations, result.combinations, result.combinations))
        }
        if (result.skippedCycles > 0) {
            add(pluralStringResource(R.plurals.backup_skipped_cycles, result.skippedCycles, result.skippedCycles))
        }
    }
    return stringResource(R.string.backup_imported, parts.joinToString(", "))
}

@Composable
private fun InfoDialog(text: String, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        text = { Text(text) },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_ok)) } },
    )
}

@Composable
private fun ModeDialog(pending: PendingImport, onMode: (ImportMode) -> Unit, onDismiss: () -> Unit) {
    var mode by remember { mutableStateOf(ImportMode.APPEND) }
    val cycles = pending.content.cycles.size
    val phases = pending.content.phases.size
    val combinations = pending.content.combinations.size
    val contents = buildList {
        add(pluralStringResource(R.plurals.backup_cycles, cycles, cycles))
        add(pluralStringResource(R.plurals.backup_phases, phases, phases))
        if (combinations > 0) add(pluralStringResource(R.plurals.backup_combinations, combinations, combinations))
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.backup_mode_title)) },
        text = {
            Column {
                Text(stringResource(R.string.backup_file_contains, contents.joinToString(", ")))
                RadioRow(
                    selected = mode == ImportMode.APPEND,
                    title = stringResource(R.string.backup_mode_append),
                    hint = stringResource(R.string.backup_mode_append_hint),
                ) { mode = ImportMode.APPEND }
                RadioRow(
                    selected = mode == ImportMode.REPLACE,
                    title = stringResource(R.string.backup_mode_replace),
                    hint = stringResource(R.string.backup_mode_replace_hint),
                ) { mode = ImportMode.REPLACE }
            }
        },
        confirmButton = {
            TextButton(onClick = { onMode(mode) }) {
                if (mode == ImportMode.REPLACE) {
                    Text(stringResource(R.string.backup_mode_replace_confirm), color = MaterialTheme.colorScheme.error)
                } else {
                    Text(stringResource(R.string.backup_import))
                }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

@Composable
private fun ConflictsDialog(state: BackupState.ResolveConflicts, viewModel: BackupViewModel) {
    AlertDialog(
        onDismissRequest = viewModel::dismiss,
        title = { Text(stringResource(R.string.backup_conflicts_title)) },
        text = {
            Column(
                Modifier
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                Text(stringResource(R.string.backup_conflicts_text))
                state.pending.conflicts.forEach { conflict ->
                    val id = conflict.imported.id
                    val choice = state.choices[id] ?: ConflictChoice.MERGE
                    Text(
                        conflict.imported.name,
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.padding(top = 12.dp),
                    )
                    RadioRow(choice == ConflictChoice.MERGE, stringResource(R.string.backup_conflict_merge), null) {
                        viewModel.setChoice(id, ConflictChoice.MERGE)
                    }
                    RadioRow(choice == ConflictChoice.CREATE_NEW, stringResource(R.string.backup_conflict_new), null) {
                        viewModel.setChoice(id, ConflictChoice.CREATE_NEW)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = viewModel::confirmConflicts) { Text(stringResource(R.string.backup_import)) }
        },
        dismissButton = { TextButton(onClick = viewModel::dismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

@Composable
private fun RadioRow(selected: Boolean, title: String, hint: String?, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null)
        Column(Modifier.padding(start = 8.dp)) {
            Text(title)
            hint?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
        }
    }
}

private const val MIME_JSON = "application/json"
