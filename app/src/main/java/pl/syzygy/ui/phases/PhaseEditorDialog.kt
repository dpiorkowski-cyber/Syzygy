package pl.syzygy.ui.phases

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import pl.syzygy.R
import pl.syzygy.domain.model.Phase
import pl.syzygy.ui.components.DurationField

/**
 * Phase editor: name, color, icon, notification flags, overlap threshold and lead time.
 * [others] = the rest of the catalog (for unique names). [onDelete] is shown only for an existing phase.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PhaseEditorDialog(
    draft: PhaseDraft,
    others: List<Phase>,
    showErrors: Boolean,
    onChange: (PhaseDraft) -> Unit,
    onSave: () -> Unit,
    onDismiss: () -> Unit,
    onDelete: (() -> Unit)? = null,
) {
    val errors = if (showErrors) draft.errors(others) else emptyList()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (draft.isNew) R.string.phase_editor_new else R.string.phase_editor_edit)) },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                val nameError = errors.firstOrNull {
                    it == PhaseDraftError.BLANK_NAME || it == PhaseDraftError.DUPLICATE_NAME
                }
                OutlinedTextField(
                    value = draft.name,
                    onValueChange = { onChange(draft.copy(name = it.take(40))) },
                    label = { Text(stringResource(R.string.phase_name)) },
                    singleLine = true,
                    isError = nameError != null,
                    supportingText = nameError?.let { { Text(stringResource(it.message())) } },
                    modifier = Modifier.fillMaxWidth(),
                )

                Section(stringResource(R.string.phase_color)) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        PhaseStyle.colors.forEach { color ->
                            val selected = color == draft.color
                            Box(
                                Modifier
                                    .size(36.dp)
                                    .background(Color(color), CircleShape)
                                    .border(
                                        BorderStroke(if (selected) 3.dp else 0.dp, MaterialTheme.colorScheme.onSurface),
                                        CircleShape,
                                    )
                                    .clickable { onChange(draft.copy(color = color)) },
                                contentAlignment = Alignment.Center,
                            ) {
                                if (selected) Icon(painterResource(R.drawable.ic_check), null, tint = Color.Black)
                            }
                        }
                    }
                }

                Section(stringResource(R.string.phase_icon)) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        PhaseStyle.icons.forEach { icon ->
                            val selected = icon == draft.icon
                            Box(
                                Modifier
                                    .size(40.dp)
                                    .background(
                                        if (selected) Color(draft.color) else Color.Transparent,
                                        RoundedCornerShape(8.dp),
                                    )
                                    .clickable { onChange(draft.copy(icon = icon)) },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(icon, fontSize = 20.sp, textAlign = TextAlign.Center)
                            }
                        }
                    }
                }

                CheckRow(stringResource(R.string.phase_notify_entry), draft.notifyOnEntry) {
                    onChange(draft.copy(notifyOnEntry = it))
                }
                CheckRow(stringResource(R.string.phase_notify_overlap), draft.notifyOnOverlap) {
                    onChange(draft.copy(notifyOnOverlap = it))
                }

                Section(stringResource(R.string.phase_threshold)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        OutlinedIconButton(
                            onClick = { onChange(draft.copy(overlapThreshold = draft.overlapThreshold - 1)) },
                            enabled = draft.overlapThreshold > PhaseDraft.MIN_THRESHOLD,
                        ) {
                            Icon(painterResource(R.drawable.ic_remove), stringResource(R.string.phase_threshold_decrease))
                        }
                        Text(
                            pluralStringResource(R.plurals.phase_threshold_value, draft.overlapThreshold, draft.overlapThreshold),
                            style = MaterialTheme.typography.bodyLarge,
                        )
                        OutlinedIconButton(
                            onClick = { onChange(draft.copy(overlapThreshold = draft.overlapThreshold + 1)) },
                            enabled = draft.overlapThreshold < PhaseDraft.MAX_THRESHOLD,
                        ) {
                            Icon(painterResource(R.drawable.ic_add), stringResource(R.string.phase_threshold_increase))
                        }
                    }
                    Text(
                        stringResource(R.string.phase_threshold_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Section(stringResource(R.string.phase_lead_time)) {
                    DurationField(
                        value = draft.leadTime,
                        onValueChange = { onChange(draft.copy(leadTime = it)) },
                        label = stringResource(R.string.phase_lead_time),
                        isError = PhaseDraftError.INVALID_LEAD_TIME in errors,
                    )
                    Text(
                        stringResource(R.string.phase_lead_time_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                errors.filter { it == PhaseDraftError.INVALID_LEAD_TIME || it == PhaseDraftError.INVALID_THRESHOLD }
                    .forEach { Text(stringResource(it.message()), color = MaterialTheme.colorScheme.error) }

                if (onDelete != null) {
                    TextButton(onClick = onDelete) {
                        Icon(painterResource(R.drawable.ic_delete), null, tint = MaterialTheme.colorScheme.error)
                        Spacer(Modifier.size(8.dp))
                        Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onSave) { Text(stringResource(R.string.action_save)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = MaterialTheme.typography.labelLarge)
        content()
    }
}

@Composable
private fun CheckRow(text: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable { onChange(!checked) }
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = checked, onCheckedChange = onChange)
        Text(text, style = MaterialTheme.typography.bodyMedium)
    }
}

private fun PhaseDraftError.message(): Int = when (this) {
    PhaseDraftError.BLANK_NAME -> R.string.phase_error_blank_name
    PhaseDraftError.DUPLICATE_NAME -> R.string.phase_error_duplicate_name
    PhaseDraftError.INVALID_THRESHOLD -> R.string.phase_error_threshold
    PhaseDraftError.INVALID_LEAD_TIME -> R.string.phase_error_lead_time
}
