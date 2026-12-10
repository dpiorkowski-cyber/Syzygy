package pl.syzygy.ui.cycleform

import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import pl.syzygy.calendar.PhoneCalendarReader
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import pl.syzygy.R
import pl.syzygy.domain.model.CalendarUnit
import pl.syzygy.domain.model.Phase
import pl.syzygy.domain.model.TimeType
import pl.syzygy.domain.validation.CycleValidationError
import pl.syzygy.ui.components.DurationField
import pl.syzygy.ui.components.PhaseBadge
import pl.syzygy.ui.components.TimelineBar
import pl.syzygy.ui.format.DurationUnit
import pl.syzygy.ui.format.durationText
import pl.syzygy.ui.format.formatDate
import pl.syzygy.ui.format.formatRange
import pl.syzygy.ui.format.formatTime
import pl.syzygy.ui.phases.PhaseEditorDialog
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneOffset

/** Cycle form: name, time type, length and start or calendar unit, segments, live axis preview. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CycleFormScreen(onDone: () -> Unit, viewModel: CycleFormViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(state.saved) { if (state.saved) onDone() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(stringResource(if (state.draft?.isNew != false) R.string.cycle_form_new else R.string.cycle_form_edit))
                },
                navigationIcon = {
                    IconButton(onClick = onDone) {
                        Icon(painterResource(R.drawable.ic_close), stringResource(R.string.action_cancel))
                    }
                },
                actions = {
                    TextButton(onClick = viewModel::save, enabled = state.draft != null) {
                        Text(stringResource(R.string.action_save))
                    }
                },
            )
        },
    ) { padding ->
        val draft = state.draft ?: return@Scaffold
        Column(
            Modifier
                .padding(padding)
                .fillMaxSize()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            NameField(draft, state.visibleErrors, viewModel)
            TimeFields(draft, viewModel)
            PreviewCard(state)
            SegmentsSection(draft, state.phases, viewModel)
            ErrorList(state.visibleErrors)
            Spacer(Modifier.size(24.dp))
        }
    }

    state.phasePickerFor?.let {
        PhasePickerDialog(
            phases = state.phases,
            onPick = viewModel::pickPhase,
            onNewPhase = viewModel::startInlinePhase,
            onDismiss = viewModel::dismissPhasePicker,
        )
    }
    state.inlinePhase?.let { inline ->
        PhaseEditorDialog(
            draft = inline.draft,
            others = state.phases,
            showErrors = inline.showErrors,
            onChange = viewModel::updateInlinePhase,
            onSave = viewModel::saveInlinePhase,
            onDismiss = viewModel::dismissInlinePhase,
        )
    }
}

@Composable
private fun NameField(draft: CycleDraft, errors: List<FormError>, viewModel: CycleFormViewModel) {
    val blank = FormError.Domain(CycleValidationError.BlankName) in errors
    OutlinedTextField(
        value = draft.name,
        onValueChange = { name -> viewModel.update { it.copy(name = name.take(60)) } },
        label = { Text(stringResource(R.string.cycle_name)) },
        singleLine = true,
        isError = blank,
        supportingText = if (blank) {
            { Text(stringResource(R.string.error_blank_name)) }
        } else {
            null
        },
        modifier = Modifier.fillMaxWidth(),
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimeFields(draft: CycleDraft, viewModel: CycleFormViewModel) {
    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }
    var showCalendarPicker by remember { mutableStateOf(false) }
    var calendarDenied by remember { mutableStateOf(false) }
    val context = LocalContext.current
    // READ_CALENDAR is asked the first time the user wants a start from the calendar (CLAUDE.md).
    val calendarPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) showCalendarPicker = true else calendarDenied = true
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Label(stringResource(R.string.cycle_time_type))
        val types = listOf(TimeType.FIXED to R.string.time_type_fixed, TimeType.CALENDAR to R.string.time_type_calendar)
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            types.forEachIndexed { index, (type, label) ->
                SegmentedButton(
                    selected = draft.timeType == type,
                    onClick = { viewModel.update { it.withTimeType(type) } },
                    shape = SegmentedButtonDefaults.itemShape(index, types.size),
                ) { Text(stringResource(label)) }
            }
        }

        when (draft.timeType) {
            TimeType.FIXED -> {
                DurationField(
                    value = draft.length,
                    onValueChange = { length -> viewModel.update { it.copy(length = length) } },
                    label = stringResource(R.string.cycle_length),
                )
                Label(stringResource(R.string.cycle_start))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { showDatePicker = true }) { Text(formatDate(draft.startDate)) }
                    OutlinedButton(onClick = { showTimePicker = true }) { Text(formatTime(draft.startTime)) }
                }
                TextButton(onClick = {
                    calendarDenied = false
                    if (ContextCompat.checkSelfPermission(context, PhoneCalendarReader.PERMISSION) == PackageManager.PERMISSION_GRANTED) {
                        showCalendarPicker = true
                    } else {
                        calendarPermission.launch(PhoneCalendarReader.PERMISSION)
                    }
                }) {
                    Icon(painterResource(R.drawable.ic_calendar), null, Modifier.size(18.dp))
                    Spacer(Modifier.size(8.dp))
                    Text(stringResource(R.string.calendar_start_action))
                }
                if (calendarDenied) Hint(stringResource(R.string.calendar_start_denied))
            }
            TimeType.CALENDAR -> {
                Label(stringResource(R.string.calendar_unit))
                val units = listOf(
                    CalendarUnit.WEEK to R.string.calendar_unit_week,
                    CalendarUnit.MONTH to R.string.calendar_unit_month,
                    CalendarUnit.YEAR to R.string.calendar_unit_year,
                )
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    units.forEachIndexed { index, (unit, label) ->
                        SegmentedButton(
                            selected = draft.calendarUnit == unit,
                            onClick = { viewModel.update { it.copy(calendarUnit = unit) } },
                            shape = SegmentedButtonDefaults.itemShape(index, units.size),
                        ) { Text(stringResource(label)) }
                    }
                }
                Hint(
                    stringResource(
                        when (draft.calendarUnit) {
                            CalendarUnit.WEEK -> R.string.calendar_unit_hint_week
                            CalendarUnit.MONTH -> R.string.calendar_unit_hint_month
                            CalendarUnit.YEAR -> R.string.calendar_unit_hint_year
                        },
                    ),
                )
            }
        }
    }

    if (showDatePicker) {
        // The date picker works in UTC milliseconds; only the date part matters here.
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = draft.startDate.atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli(),
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let { millis ->
                        val date = Instant.ofEpochMilli(millis).atOffset(ZoneOffset.UTC).toLocalDate()
                        viewModel.update { it.copy(startDate = date) }
                    }
                    showDatePicker = false
                }) { Text(stringResource(R.string.action_ok)) }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text(stringResource(R.string.action_cancel)) }
            },
        ) { DatePicker(state = pickerState) }
    }

    if (showCalendarPicker) {
        CalendarStartDialog(
            onPick = { event ->
                viewModel.update { it.copy(startDate = event.start.toLocalDate(), startTime = event.start.toLocalTime()) }
                showCalendarPicker = false
            },
            onDismiss = { showCalendarPicker = false },
        )
    }

    if (showTimePicker) {
        val pickerState = rememberTimePickerState(
            initialHour = draft.startTime.hour,
            initialMinute = draft.startTime.minute,
            is24Hour = true,
        )
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            title = { Text(stringResource(R.string.cycle_start_time)) },
            text = { TimePicker(state = pickerState) },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.update { it.copy(startTime = LocalTime.of(pickerState.hour, pickerState.minute)) }
                    showTimePicker = false
                }) { Text(stringResource(R.string.action_ok)) }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }
}

@Composable
private fun PreviewCard(state: CycleFormUiState) {
    val draft = state.draft ?: return
    val unknownColor = MaterialTheme.colorScheme.outlineVariant
    val colors = state.phases.associate { it.id to Color(it.color) }

    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Label(stringResource(R.string.preview))
            val preview = state.preview
            if (preview == null) {
                Hint(stringResource(R.string.preview_unavailable))
            } else {
                Hint(
                    stringResource(
                        if (draft.timeType == TimeType.FIXED) R.string.preview_fixed else R.string.preview_calendar,
                    ),
                )
                TimelineBar(
                    occurrences = preview.occurrences,
                    from = preview.from,
                    to = preview.to,
                    colorOf = { colors[it] ?: unknownColor },
                )
                val (from, to) = formatRange(preview.from, preview.to)
                Hint(if (from == to) from else stringResource(R.string.range_from_to, from, to))
            }
        }
    }
}

@Composable
private fun SegmentsSection(draft: CycleDraft, phases: List<Phase>, viewModel: CycleFormViewModel) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Label(stringResource(R.string.segments))
        draft.segments.forEachIndexed { index, segment ->
            SegmentCard(
                index = index,
                segment = segment,
                draft = draft,
                phase = phases.firstOrNull { it.id == segment.phaseId },
                viewModel = viewModel,
            )
        }
        OutlinedButton(onClick = viewModel::addSegment) {
            Icon(painterResource(R.drawable.ic_add), null)
            Spacer(Modifier.size(8.dp))
            Text(stringResource(R.string.segment_add))
        }
    }
}

@Composable
private fun SegmentCard(
    index: Int,
    segment: SegmentDraft,
    draft: CycleDraft,
    phase: Phase?,
    viewModel: CycleFormViewModel,
) {
    val isCalendar = draft.timeType == TimeType.CALENDAR
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.segment_number, index + 1),
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = { viewModel.update { it.withSegmentMoved(index, -1) } }, enabled = index > 0) {
                    Icon(painterResource(R.drawable.ic_arrow_upward), stringResource(R.string.action_move_up))
                }
                IconButton(
                    onClick = { viewModel.update { it.withSegmentMoved(index, +1) } },
                    enabled = index < draft.segments.lastIndex,
                ) {
                    Icon(painterResource(R.drawable.ic_arrow_downward), stringResource(R.string.action_move_down))
                }
                IconButton(
                    onClick = { viewModel.update { it.withoutSegment(index) } },
                    enabled = draft.segments.size > 1,
                ) {
                    Icon(painterResource(R.drawable.ic_delete), stringResource(R.string.action_remove_segment))
                }
            }

            OutlinedButton(onClick = { viewModel.openPhasePicker(index) }, modifier = Modifier.fillMaxWidth()) {
                if (phase != null) {
                    PhaseBadge(phase.color, phase.icon, size = 24.dp)
                    Spacer(Modifier.size(8.dp))
                    Text(phase.name, modifier = Modifier.weight(1f))
                } else {
                    Text(stringResource(R.string.segment_pick_phase), modifier = Modifier.weight(1f))
                }
            }

            if (segment.fillsRest) {
                if (!isCalendar) {
                    val length = draft.length.minutes ?: 0
                    val others = draft.segments.filterNot { it.fillsRest }.sumOf { it.duration.minutes ?: 0 }
                    Hint(stringResource(R.string.segment_rest_length, durationText((length - others).coerceAtLeast(0))))
                }
            } else {
                DurationField(
                    value = segment.duration,
                    onValueChange = { duration -> viewModel.update { it.withSegment(index) { s -> s.copy(duration = duration) } } },
                    label = stringResource(R.string.segment_duration),
                    units = if (segment.allDay) listOf(DurationUnit.DAYS) else DurationUnit.entries,
                )
            }

            CheckRow(stringResource(R.string.segment_all_day), segment.allDay) { value ->
                viewModel.update { it.withAllDay(index, value) }
            }
            if (isCalendar) {
                if (segment.fillsRest) Hint(stringResource(R.string.segment_fills_rest_calendar))
            } else {
                CheckRow(stringResource(R.string.segment_fills_rest), segment.fillsRest) { value ->
                    viewModel.update { it.withFillsRest(index, value) }
                }
            }
        }
    }
}

@Composable
private fun PhasePickerDialog(
    phases: List<Phase>,
    onPick: (String) -> Unit,
    onNewPhase: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.segment_pick_phase)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                phases.forEach { phase ->
                    ListItem(
                        content = { Text(phase.name) },
                        leadingContent = { PhaseBadge(phase.color, phase.icon, size = 32.dp) },
                        modifier = Modifier.clickable { onPick(phase.id) },
                    )
                }
                if (phases.isNotEmpty()) HorizontalDivider()
                ListItem(
                    content = { Text(stringResource(R.string.phase_new_inline)) },
                    leadingContent = { Icon(painterResource(R.drawable.ic_add), null) },
                    modifier = Modifier.clickable(onClick = onNewPhase),
                )
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

@Composable
private fun ErrorList(errors: List<FormError>) {
    if (errors.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        errors.forEach { Text(formErrorText(it), color = MaterialTheme.colorScheme.error) }
    }
}

@Composable
private fun formErrorText(error: FormError): String = when (error) {
    is FormError.MissingPhase -> stringResource(R.string.error_missing_phase, error.segmentIndex + 1)
    is FormError.Domain -> when (val e = error.error) {
        CycleValidationError.BlankName -> stringResource(R.string.error_blank_name)
        CycleValidationError.NoSegments -> stringResource(R.string.error_no_segments)
        CycleValidationError.MissingStart -> stringResource(R.string.error_missing_start)
        CycleValidationError.InvalidLength -> stringResource(R.string.error_invalid_length)
        CycleValidationError.MissingCalendarUnit -> stringResource(R.string.error_missing_unit)
        CycleValidationError.MultipleFillsRest -> stringResource(R.string.error_multiple_fills_rest)
        CycleValidationError.LastSegmentMustFillRest -> stringResource(R.string.error_last_must_fill_rest)
        CycleValidationError.AllDayNeedsMidnightCycle -> stringResource(R.string.error_all_day_needs_midnight_cycle)
        is CycleValidationError.InvalidDuration -> stringResource(R.string.error_invalid_duration, e.segmentIndex + 1)
        is CycleValidationError.SumMismatch ->
            stringResource(R.string.error_sum_mismatch, durationText(e.segmentsMin), durationText(e.lengthMin))
        is CycleValidationError.SegmentsTooLong ->
            stringResource(R.string.error_segments_too_long, durationText(e.segmentsMin), durationText(e.lengthMin))
        is CycleValidationError.SegmentsTooLongForPeriod -> stringResource(
            when (e.unit) {
                CalendarUnit.WEEK -> R.string.error_too_long_week
                CalendarUnit.MONTH -> R.string.error_too_long_month
                CalendarUnit.YEAR -> R.string.error_too_long_year
            },
            durationText(e.segmentsMin),
        )
        is CycleValidationError.AllDayNotWholeDays ->
            stringResource(R.string.error_all_day_not_whole_days, e.segmentIndex + 1)
        is CycleValidationError.AllDayNotAtMidnight ->
            stringResource(R.string.error_all_day_not_at_midnight, e.segmentIndex + 1)
    }
}

@Composable
private fun Label(text: String) {
    Text(text, style = MaterialTheme.typography.labelLarge)
}

@Composable
private fun Hint(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun CheckRow(text: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable { onChange(!checked) },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = checked, onCheckedChange = onChange)
        Text(text, style = MaterialTheme.typography.bodyMedium)
    }
}
