package pl.syzygy.ui.settings

import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
) : ViewModel() {

    val settings: StateFlow<Settings?> =
        settingsRepository.settings.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun setTimelineWindow(window: TimelineWindow) {
        viewModelScope.launch { settingsRepository.setTimelineWindow(window) }
    }
}

/** Settings: default timeline window, permission status. Calendar and JSON come in steps 7-8. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(onBack: () -> Unit, viewModel: SettingsViewModel = hiltViewModel()) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()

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
            settings?.let { TimelineSection(it.timelineWindow, viewModel::setTimelineWindow) }
            HorizontalDivider(Modifier.padding(vertical = 8.dp))
            PermissionsSection()
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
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
        SectionTitle(stringResource(R.string.settings_section_timeline))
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
        SectionTitle(stringResource(R.string.settings_section_permissions))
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
