package pl.syzygy.ui.details

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import pl.syzygy.R
import pl.syzygy.domain.model.CalendarUnit
import pl.syzygy.domain.model.Cycle
import pl.syzygy.domain.model.Phase
import pl.syzygy.domain.model.Segment
import pl.syzygy.domain.model.TimeType
import pl.syzygy.ui.components.PhaseBadge
import pl.syzygy.ui.components.PlaceholderScreen
import pl.syzygy.ui.components.TimelineBar
import pl.syzygy.ui.format.durationText
import pl.syzygy.ui.format.formatDateTime
import pl.syzygy.ui.format.rangeText
import pl.syzygy.ui.format.untilText
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CycleDetailsScreen(
    onBack: () -> Unit,
    onEdit: (String) -> Unit,
    viewModel: CycleDetailsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val cycle = state.cycle
    var menuOpen by remember { mutableStateOf(false) }
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        uri?.let(viewModel::export)
    }
    val exported by viewModel.exported.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val savedText = stringResource(R.string.backup_cycle_exported)
    val failedText = stringResource(R.string.backup_error_io)
    LaunchedEffect(exported) {
        val ok = exported ?: return@LaunchedEffect
        // Clearing the flag first would restart this effect and cancel the snackbar.
        snackbar.showSnackbar(if (ok) savedText else failedText)
        viewModel.exportShown()
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = { Text(cycle?.name.orEmpty(), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(painterResource(R.drawable.ic_arrow_back), stringResource(R.string.action_back))
                    }
                },
                actions = {
                    if (cycle != null) {
                        IconButton(onClick = { onEdit(cycle.id) }) {
                            Icon(painterResource(R.drawable.ic_edit), stringResource(R.string.action_edit))
                        }
                        Box {
                            IconButton(onClick = { menuOpen = true }) {
                                Icon(painterResource(R.drawable.ic_more_vert), stringResource(R.string.action_more))
                            }
                            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            stringResource(
                                                if (cycle.notificationsEnabled) R.string.action_mute else R.string.action_unmute,
                                            ),
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            painterResource(
                                                if (cycle.notificationsEnabled) R.drawable.ic_notifications_off
                                                else R.drawable.ic_notifications,
                                            ),
                                            null,
                                        )
                                    },
                                    onClick = {
                                        menuOpen = false
                                        viewModel.toggleNotifications()
                                    },
                                )
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            stringResource(
                                                if (cycle.archived) R.string.action_restore else R.string.action_archive,
                                            ),
                                        )
                                    },
                                    leadingIcon = { Icon(painterResource(R.drawable.ic_archive), null) },
                                    onClick = {
                                        menuOpen = false
                                        viewModel.toggleArchived()
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.action_export_cycle)) },
                                    leadingIcon = { Icon(painterResource(R.drawable.ic_download), null) },
                                    onClick = {
                                        menuOpen = false
                                        exportLauncher.launch(viewModel.exportFileName())
                                    },
                                )
                            }
                        }
                    }
                },
            )
        },
    ) { padding ->
        val now = state.now
        when {
            !state.loaded || now == null -> Unit
            cycle == null -> Box(Modifier.padding(padding)) { PlaceholderScreen(R.string.details_not_found) }
            else -> Column(
                Modifier
                    .padding(padding)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(
                    cycleSummary(cycle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (cycle.archived) Banner(stringResource(R.string.details_archived_banner))
                if (!cycle.notificationsEnabled) Banner(stringResource(R.string.details_muted_banner))
                StatusCard(state, now)
                PeriodSection(state, now)
                SegmentsSection(cycle.segments, state.phases)
                UpcomingSection(state, now)
            }
        }
    }
}

/** "Co tydzień, od poniedziałku · 3 odcinki". */
@Composable
private fun cycleSummary(cycle: Cycle): String {
    val timing = when (cycle.timeType) {
        TimeType.FIXED -> stringResource(
            R.string.cycle_summary_fixed,
            durationText(cycle.lengthMin ?: 0),
            cycle.start?.let(::formatDateTime).orEmpty(),
        )
        TimeType.CALENDAR -> stringResource(
            when (cycle.calendarUnit) {
                CalendarUnit.WEEK, null -> R.string.cycle_summary_week
                CalendarUnit.MONTH -> R.string.cycle_summary_month
                CalendarUnit.YEAR -> R.string.cycle_summary_year
            },
        )
    }
    val count = cycle.segments.size
    return stringResource(R.string.cycle_summary, timing, pluralStringResource(R.plurals.cycle_segment_count, count, count))
}

@Composable
private fun Banner(text: String) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(12.dp))
    }
}

@Composable
private fun StatusCard(state: CycleDetailsUiState, now: LocalDateTime) {
    val status = state.status ?: return
    val current = status.current
    val phase = current?.phaseId?.let(state.phases::get)
    Card(modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            if (phase != null) {
                PhaseBadge(phase.color, phase.icon, size = 48.dp)
                Spacer(Modifier.size(16.dp))
            }
            Column {
                Text(stringResource(R.string.details_now), style = MaterialTheme.typography.labelMedium)
                val startsAt = status.startsAt
                when {
                    startsAt != null -> Text(
                        stringResource(
                            R.string.details_starts,
                            formatDateTime(startsAt),
                            untilText(ChronoUnit.MINUTES.between(now, startsAt)),
                        ),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    current != null && phase != null -> {
                        Text(phase.name, style = MaterialTheme.typography.titleLarge)
                        // The phase lasts until the next change, which can be after several segments in a row.
                        val phaseEnd = status.nextChange?.start
                        if (phaseEnd != null) {
                            Text(
                                stringResource(
                                    R.string.details_current_until,
                                    formatDateTime(phaseEnd),
                                    untilText(ChronoUnit.MINUTES.between(now, phaseEnd)),
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                    else -> Text(stringResource(R.string.cycle_status_no_phase), style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    }
}

@Composable
private fun PeriodSection(state: CycleDetailsUiState, now: LocalDateTime) {
    val period = state.period ?: return
    val unknownColor = MaterialTheme.colorScheme.outlineVariant
    val notStarted = state.status?.startsAt != null
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        SectionTitle(stringResource(if (notStarted) R.string.details_period_first else R.string.details_period_current))
        TimelineBar(
            occurrences = state.periodOccurrences,
            from = period.start,
            to = period.end,
            colorOf = { id -> state.phases[id]?.let { Color(it.color) } ?: unknownColor },
            now = now.takeIf { it in period },
        )
        Text(
            rangeText(period.start, period.end),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun SegmentsSection(segments: List<Segment>, phases: Map<String, Phase>) {
    Column {
        SectionTitle(stringResource(R.string.details_segments))
        segments.forEach { segment ->
            val phase = phases[segment.phaseId]
            Row(Modifier.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (phase != null) PhaseBadge(phase.color, phase.icon, size = 28.dp) else Spacer(Modifier.size(28.dp))
                Spacer(Modifier.size(12.dp))
                Text(phase?.name.orEmpty(), modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                Text(
                    segmentLength(segment),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            HorizontalDivider()
        }
    }
}

@Composable
private fun segmentLength(segment: Segment): String = when {
    segment.fillsRest -> stringResource(R.string.details_segment_rest)
    segment.allDay -> stringResource(R.string.details_segment_all_day, durationText(segment.durationMin))
    else -> durationText(segment.durationMin)
}

@Composable
private fun UpcomingSection(state: CycleDetailsUiState, now: LocalDateTime) {
    Column {
        SectionTitle(stringResource(R.string.details_upcoming))
        if (state.upcoming.isEmpty()) {
            Text(
                stringResource(R.string.details_upcoming_none),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        state.upcoming.forEach { occurrence ->
            val phase = state.phases[occurrence.phaseId]
            Row(Modifier.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (phase != null) PhaseBadge(phase.color, phase.icon, size = 28.dp) else Spacer(Modifier.size(28.dp))
                Spacer(Modifier.size(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(phase?.name.orEmpty(), style = MaterialTheme.typography.bodyLarge)
                    Text(
                        formatDateTime(occurrence.start),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    stringResource(R.string.details_change_in, untilText(ChronoUnit.MINUTES.between(now, occurrence.start))),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
}
