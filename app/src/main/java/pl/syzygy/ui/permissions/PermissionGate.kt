package pl.syzygy.ui.permissions

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import pl.syzygy.R
import pl.syzygy.data.repository.CombinationRepository
import pl.syzygy.data.repository.CycleRepository
import pl.syzygy.data.repository.PhaseRepository
import pl.syzygy.data.settings.SettingsRepository
import pl.syzygy.domain.notify.NotificationPlanner
import pl.syzygy.notify.Permissions
import pl.syzygy.notify.RescheduleWorker
import javax.inject.Inject

data class PermissionNeeds(
    val loaded: Boolean = false,
    /** Some phase or combination has a notification flag on, or the daily summary is on. */
    val notifications: Boolean = false,
    /** Some unmuted cycle has an hourly segment in such a phase. */
    val exactAlarms: Boolean = false,
    val notificationsAsked: Boolean = false,
    val exactAlarmsAsked: Boolean = false,
)

@HiltViewModel
class PermissionsViewModel @Inject constructor(
    cycleRepository: CycleRepository,
    phaseRepository: PhaseRepository,
    combinationRepository: CombinationRepository,
    private val settingsRepository: SettingsRepository,
) : ViewModel() {

    val needs: StateFlow<PermissionNeeds> = combine(
        cycleRepository.observeActiveCycles(),
        phaseRepository.observePhases(),
        combinationRepository.observeCombinations(),
        settingsRepository.settings,
    ) { cycles, phases, combinations, settings ->
        PermissionNeeds(
            loaded = true,
            notifications = phases.any { it.notifyOnEntry || it.notifyOnOverlap } || combinations.any { it.notify } ||
                settings.summaryEnabled,
            exactAlarms = NotificationPlanner.needsExactAlarms(cycles, phases, combinations),
            notificationsAsked = settings.notificationPermissionAsked,
            exactAlarmsAsked = settings.exactAlarmPermissionAsked,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PermissionNeeds())

    fun markNotificationsAsked() {
        viewModelScope.launch { settingsRepository.markNotificationPermissionAsked() }
    }

    fun markExactAlarmsAsked() {
        viewModelScope.launch { settingsRepository.markExactAlarmPermissionAsked() }
    }
}

/**
 * Asks for permissions at the moment they are first needed, never on app start (CLAUDE.md):
 * POST_NOTIFICATIONS when the first notification flag is turned on, the exact alarm consent when the first
 * hourly segment with notifications appears. Each is asked once; later the Settings screen offers them.
 */
@Composable
fun PermissionGate(viewModel: PermissionsViewModel = hiltViewModel()) {
    val needs by viewModel.needs.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val notificationLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        RescheduleWorker.runNow(context)
    }

    val askNotifications = needs.loaded && needs.notifications && !needs.notificationsAsked &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !Permissions.notificationsGranted(context)
    LaunchedEffect(askNotifications) {
        if (askNotifications) {
            viewModel.markNotificationsAsked()
            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    // One question at a time: the exact alarm dialog waits until notifications were handled.
    val showExactDialog = needs.loaded && needs.exactAlarms && !needs.exactAlarmsAsked && !askNotifications &&
        !Permissions.canScheduleExactAlarms(context)
    if (showExactDialog) {
        AlertDialog(
            onDismissRequest = viewModel::markExactAlarmsAsked,
            title = { Text(stringResource(R.string.perm_exact_title)) },
            text = { Text(stringResource(R.string.perm_exact_text)) },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.markExactAlarmsAsked()
                    Permissions.exactAlarmSettingsIntent(context)?.let(context::startActivity)
                }) { Text(stringResource(R.string.perm_open_settings)) }
            },
            dismissButton = {
                TextButton(onClick = viewModel::markExactAlarmsAsked) { Text(stringResource(R.string.perm_not_now)) }
            },
        )
    }
}
