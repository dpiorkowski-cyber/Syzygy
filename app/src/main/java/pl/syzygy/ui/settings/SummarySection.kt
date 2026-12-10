package pl.syzygy.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.LifecycleResumeEffect
import pl.syzygy.R
import pl.syzygy.notify.Permissions
import pl.syzygy.ui.format.formatTime
import java.time.LocalTime

/**
 * Daily summary (SPEC.md "Podsumowanie dnia"): on/off and its hour. Turning it on makes notifications needed,
 * so the app-wide permission gate asks for them the first time.
 */
@Composable
internal fun SummarySection(
    enabled: Boolean,
    time: LocalTime,
    onEnabled: (Boolean) -> Unit,
    onTime: (LocalTime) -> Unit,
) {
    val context = LocalContext.current
    var refresh by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(Unit) {
        refresh++
        onPauseOrDispose { }
    }
    val notificationsOn = remember(refresh, enabled) { Permissions.notificationsGranted(context) }
    var picking by remember { mutableStateOf(false) }

    Column {
        SettingsSectionTitle(stringResource(R.string.settings_section_summary))
        ListItem(
            supportingContent = {
                Text(
                    stringResource(if (enabled) R.string.settings_summary_on else R.string.settings_summary_off),
                )
            },
            trailingContent = { Switch(checked = enabled, onCheckedChange = onEnabled) },
        ) { Text(stringResource(R.string.settings_summary)) }
        if (enabled) {
            ListItem(
                modifier = Modifier.clickable { picking = true },
                supportingContent = if (notificationsOn) {
                    null
                } else {
                    {
                        Text(
                            stringResource(R.string.settings_summary_no_permission),
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                },
                trailingContent = {
                    TextButton(onClick = { picking = true }) { Text(formatTime(time)) }
                },
            ) { Text(stringResource(R.string.settings_summary_time)) }
        }
    }

    if (picking) {
        SummaryTimeDialog(
            initial = time,
            onDismiss = { picking = false },
            onPick = {
                picking = false
                onTime(it)
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SummaryTimeDialog(initial: LocalTime, onDismiss: () -> Unit, onPick: (LocalTime) -> Unit) {
    val state = rememberTimePickerState(initialHour = initial.hour, initialMinute = initial.minute, is24Hour = true)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_summary_pick_time)) },
        text = { TimePicker(state = state) },
        confirmButton = {
            TextButton(onClick = { onPick(LocalTime.of(state.hour, state.minute)) }) {
                Text(stringResource(R.string.action_ok))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        },
    )
}
