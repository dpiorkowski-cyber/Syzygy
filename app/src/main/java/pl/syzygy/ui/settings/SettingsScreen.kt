package pl.syzygy.ui.settings

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Switch
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.pluralStringResource
import androidx.core.content.ContextCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import pl.syzygy.calendar.CalendarSync
import pl.syzygy.notify.RescheduleWorker
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import pl.syzygy.R
import pl.syzygy.data.settings.Settings
import pl.syzygy.data.settings.SettingsRepository
import pl.syzygy.domain.model.TimelineWindow
import pl.syzygy.notify.Permissions
import java.time.LocalTime
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val settingsRepository: SettingsRepository,
    private val calendarSync: CalendarSync,
) : ViewModel() {

    val settings: StateFlow<Settings?> =
        settingsRepository.settings.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** The calendar is being created or deleted. */
    val calendarBusy = MutableStateFlow(false)

    fun setTimelineWindow(window: TimelineWindow) {
        viewModelScope.launch { settingsRepository.setTimelineWindow(window) }
    }

    fun setCalendarExport(on: Boolean) {
        viewModelScope.launch {
            calendarBusy.value = true
            try {
                if (on) calendarSync.enable() else calendarSync.disable()
            } finally {
                calendarBusy.value = false
            }
        }
    }

    fun setHorizonWeeks(weeks: Int) {
        viewModelScope.launch {
            settingsRepository.setCalendarHorizonWeeks(weeks.coerceIn(MIN_HORIZON_WEEKS, MAX_HORIZON_WEEKS))
            RescheduleWorker.runNow(context)
        }
    }

    fun setSummaryEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setSummaryEnabled(enabled)
            RescheduleWorker.runNow(context)
        }
    }

    fun setSummaryTime(time: LocalTime) {
        viewModelScope.launch {
            settingsRepository.setSummaryTimeMinutes(time.hour * 60 + time.minute)
            RescheduleWorker.runNow(context)
        }
    }

    companion object {
        const val MIN_HORIZON_WEEKS = 1
        const val MAX_HORIZON_WEEKS = 52
    }
}

/** Settings: default timeline window, calendar export, JSON backup, permission status. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(onBack: () -> Unit, viewModel: SettingsViewModel = hiltViewModel()) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val calendarBusy by viewModel.calendarBusy.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.title_settings)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(painterResource(R.drawable.ic_arrow_back), stringResource(R.string.action_back))
                    }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier
                .padding(padding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
        ) {
            settings?.let { current ->
                TimelineSection(current.timelineWindow, viewModel::setTimelineWindow)
                HorizontalDivider(Modifier.padding(vertical = 8.dp))
                SummarySection(
                    enabled = current.summaryEnabled,
                    time = current.summaryTime,
                    onEnabled = viewModel::setSummaryEnabled,
                    onTime = viewModel::setSummaryTime,
                )
                HorizontalDivider(Modifier.padding(vertical = 8.dp))
                CalendarSection(
                    enabled = current.calendarId != null,
                    horizonWeeks = current.calendarHorizonWeeks,
                    busy = calendarBusy,
                    onExport = viewModel::setCalendarExport,
                    onHorizon = viewModel::setHorizonWeeks,
                )
            }
            HorizontalDivider(Modifier.padding(vertical = 8.dp))
            BackupSection()
            HorizontalDivider(Modifier.padding(vertical = 8.dp))
            PermissionsSection()
        }
    }
}

@Composable
internal fun SettingsSectionTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 8.dp),
    )
}

@Composable
private fun TimelineSection(window: TimelineWindow, onPick: (TimelineWindow) -> Unit) {
    val options = listOf(
        TimelineWindow.WEEK to R.string.window_week,
        TimelineWindow.MONTH to R.string.window_month,
        TimelineWindow.YEAR to R.string.window_year,
    )
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SettingsSectionTitle(stringResource(R.string.settings_section_timeline))
        Text(
            stringResource(R.string.settings_default_window),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(horizontal = 16.dp),
        )
        SingleChoiceSegmentedButtonRow(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
        ) {
            options.forEachIndexed { index, (option, label) ->
                SegmentedButton(
                    selected = window == option,
                    onClick = { onPick(option) },
                    shape = SegmentedButtonDefaults.itemShape(index, options.size),
                ) { Text(stringResource(label)) }
            }
        }
    }
}

@Composable
private fun CalendarSection(
    enabled: Boolean,
    horizonWeeks: Int,
    busy: Boolean,
    onExport: (Boolean) -> Unit,
    onHorizon: (Int) -> Unit,
) {
    val context = LocalContext.current
    var denied by remember { mutableStateOf(false) }
    var confirmOff by remember { mutableStateOf(false) }
    // Calendar permissions are asked when the export is turned on (SPEC.md).
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        denied = !result.values.all { it }
        if (!denied) onExport(true)
    }

    Column {
        SettingsSectionTitle(stringResource(R.string.settings_section_calendar))
        ListItem(
            supportingContent = {
                Text(
                    when {
                        denied -> stringResource(R.string.settings_calendar_denied)
                        enabled -> stringResource(R.string.settings_calendar_on)
                        else -> stringResource(R.string.settings_calendar_off)
                    },
                )
            },
            trailingContent = {
                if (busy) {
                    CircularProgressIndicator(Modifier.size(24.dp))
                } else {
                    Switch(
                        checked = enabled,
                        onCheckedChange = { on ->
                            when {
                                !on -> confirmOff = true
                                CalendarSync.PERMISSIONS.all {
                                    ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
                                } -> onExport(true)
                                else -> launcher.launch(CalendarSync.PERMISSIONS)
                            }
                        },
                    )
                }
            },
        ) { Text(stringResource(R.string.settings_calendar_export)) }

        ListItem(
            supportingContent = { Text(stringResource(R.string.settings_calendar_horizon_hint)) },
            trailingContent = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { onHorizon(horizonWeeks - 1) },
                        enabled = horizonWeeks > SettingsViewModel.MIN_HORIZON_WEEKS,
                    ) { Icon(painterResource(R.drawable.ic_remove), stringResource(R.string.settings_horizon_less)) }
                    Text(pluralStringResource(R.plurals.settings_horizon_weeks, horizonWeeks, horizonWeeks))
                    IconButton(
                        onClick = { onHorizon(horizonWeeks + 1) },
                        enabled = horizonWeeks < SettingsViewModel.MAX_HORIZON_WEEKS,
                    ) { Icon(painterResource(R.drawable.ic_add), stringResource(R.string.settings_horizon_more)) }
                }
            },
        ) { Text(stringResource(R.string.settings_calendar_horizon)) }
    }

    if (confirmOff) {
        AlertDialog(
            onDismissRequest = { confirmOff = false },
            title = { Text(stringResource(R.string.settings_calendar_off_title)) },
            text = { Text(stringResource(R.string.settings_calendar_off_text)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmOff = false
                    onExport(false)
                }) { Text(stringResource(R.string.settings_calendar_off_confirm), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { confirmOff = false }) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }
}

@Composable
private fun PermissionsSection() {
    val context = LocalContext.current
    // Permissions change in system settings: read them again whenever the screen comes back.
    var refresh by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(Unit) {
        refresh++
        onPauseOrDispose { }
    }
    val notificationsOn = remember(refresh) { Permissions.notificationsGranted(context) }
    val exactOn = remember(refresh) { Permissions.canScheduleExactAlarms(context) }

    Column {
        SettingsSectionTitle(stringResource(R.string.settings_section_permissions))
        PermissionItem(
            title = stringResource(R.string.settings_notifications),
            granted = notificationsOn,
            offText = stringResource(R.string.settings_notifications_off),
            onAllow = { context.startActivity(Permissions.notificationSettingsIntent(context)) },
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            PermissionItem(
                title = stringResource(R.string.settings_exact),
                granted = exactOn,
                offText = stringResource(R.string.settings_exact_off),
                onAllow = { Permissions.exactAlarmSettingsIntent(context)?.let(context::startActivity) },
            )
        }
        ListItem(
            supportingContent = { Text(stringResource(R.string.settings_battery_text)) },
        ) { Text(stringResource(R.string.settings_battery)) }
        TextButton(
            onClick = { context.startActivity(Permissions.batterySettingsIntent()) },
            modifier = Modifier.padding(horizontal = 8.dp),
        ) { Text(stringResource(R.string.settings_battery_open)) }
    }
}

@Composable
private fun PermissionItem(title: String, granted: Boolean, offText: String, onAllow: () -> Unit) {
    ListItem(
        supportingContent = { Text(if (granted) stringResource(R.string.settings_granted) else offText) },
        trailingContent = if (granted) {
            null
        } else {
            { TextButton(onClick = onAllow) { Text(stringResource(R.string.settings_allow)) } }
        },
    ) { Text(title) }
}
