package pl.syzygy.ui.cycles

import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import pl.syzygy.R
import pl.syzygy.domain.model.Phase
import pl.syzygy.domain.model.TimelineWindow
import pl.syzygy.ui.components.PhaseBadge
import pl.syzygy.ui.components.PlaceholderScreen
import pl.syzygy.ui.components.TimelineBar
import pl.syzygy.ui.format.formatRange
import pl.syzygy.ui.format.untilText
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

private val ROW_PADDING = 16.dp

/** Main screen: "Now" bar, shared timeline window, cycle list with drag to reorder, archived cycles. */
@Composable
fun CyclesScreen(
    onAddCycle: () -> Unit,
    onOpenCycle: (String) -> Unit,
    onOpenOverlap: (phaseId: String) -> Unit,
    viewModel: CyclesViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val now = state.now
    val range = state.windowRange

    Box(Modifier.fillMaxSize()) {
        if (state.loaded && now != null && range != null) {
            Column(Modifier.fillMaxSize()) {
                NowBar(state.overlaps, onOpenOverlap)
                WindowSwitch(state.window, viewModel::pickWindow)
                val (from, to) = formatRange(range.start, range.end)
                Text(
                    stringResource(R.string.range_from_to, from, to),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = ROW_PADDING, vertical = 4.dp),
                )
                if (state.rows.isEmpty() && state.archived.isEmpty()) {
                    PlaceholderScreen(R.string.cycles_empty)
                } else {
                    CycleList(state, now, onOpenCycle, viewModel::reorder)
                }
            }
        }

        FloatingActionButton(
            onClick = onAddCycle,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp),
        ) {
            Icon(painterResource(R.drawable.ic_add), stringResource(R.string.cycles_add))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NowBar(overlaps: List<NowOverlap>, onOpenOverlap: (String) -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = ROW_PADDING, vertical = 8.dp),
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(stringResource(R.string.now_bar_title), style = MaterialTheme.typography.titleSmall)
            if (overlaps.isEmpty()) {
                Text(stringResource(R.string.now_bar_empty), style = MaterialTheme.typography.bodySmall)
            } else {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    overlaps.forEach { overlap ->
                        AssistChip(
                            onClick = { onOpenOverlap(overlap.phase.id) },
                            label = {
                                Text(
                                    pluralStringResource(
                                        R.plurals.now_bar_overlap,
                                        overlap.cycleCount,
                                        overlap.phase.name,
                                        overlap.cycleCount,
                                    ),
                                )
                            },
                            leadingIcon = { PhaseBadge(overlap.phase.color, overlap.phase.icon, size = 20.dp) },
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WindowSwitch(window: TimelineWindow, onPick: (TimelineWindow) -> Unit) {
    val options = listOf(
        TimelineWindow.WEEK to R.string.window_week,
        TimelineWindow.MONTH to R.string.window_month,
        TimelineWindow.YEAR to R.string.window_year,
    )
    SingleChoiceSegmentedButtonRow(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = ROW_PADDING),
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

@Composable
private fun CycleList(
    state: CyclesUiState,
    now: LocalDateTime,
    onOpenCycle: (String) -> Unit,
    onReorder: (List<String>) -> Unit,
) {
    val range = state.windowRange ?: return
    val listState = rememberLazyListState()
    val unknownColor = MaterialTheme.colorScheme.outlineVariant
    val nowLineColor = MaterialTheme.colorScheme.onSurface
    val colorOf: (String) -> Color = { id -> state.phases[id]?.let { Color(it.color) } ?: unknownColor }

    // Local order while dragging; saved when the drag ends.
    var rows by remember(state.rows) { mutableStateOf(state.rows) }
    var draggedId by remember { mutableStateOf<String?>(null) }
    var dragOffset by remember { mutableFloatStateOf(0f) }
    var showArchived by remember { mutableStateOf(false) }
    val currentRows by rememberUpdatedState(rows)

    val nowFraction = ChronoUnit.MINUTES.between(range.start, now).toFloat() /
        ChronoUnit.MINUTES.between(range.start, range.end).toFloat()

    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(bottom = 88.dp),
        modifier = Modifier
            .fillMaxSize()
            .drawWithContent {
                // One "now" line, drawn under the rows so names stay readable; bars draw their own marker on top. through all cycle rows, aligned with every row's timeline.
                val ids = currentRows.map { it.cycle.id }.toSet()
                val cycleItems = listState.layoutInfo.visibleItemsInfo.filter { it.key in ids }
                if (cycleItems.isNotEmpty() && nowFraction in 0f..1f) {
                    val padding = ROW_PADDING.toPx()
                    val x = padding + nowFraction * (size.width - 2 * padding)
                    val top = cycleItems.minOf { it.offset }.toFloat().coerceAtLeast(0f)
                    val bottom = cycleItems.maxOf { it.offset + it.size }.toFloat()
                    drawLine(nowLineColor, Offset(x, top), Offset(x, bottom), strokeWidth = 2.dp.toPx())
                }
                drawContent()
            },
    ) {
        items(rows, key = { it.cycle.id }) { row ->
            val dragging = draggedId == row.cycle.id
            Column(
                Modifier
                    .zIndex(if (dragging) 1f else 0f)
                    .graphicsLayer { translationY = if (dragging) dragOffset else 0f }
                    .then(if (dragging) Modifier else Modifier.animateItem()),
            ) {
                CycleRowItem(
                    row = row,
                    now = now,
                    phase = row.status.current?.phaseId?.let(state.phases::get),
                    nextPhase = row.status.nextChange?.phaseId?.let(state.phases::get),
                    range = range.start to range.end,
                    colorOf = colorOf,
                    onClick = { onOpenCycle(row.cycle.id) },
                    dragHandleModifier = Modifier.pointerInput(row.cycle.id) {
                        detectDragGestures(
                            onDragStart = {
                                draggedId = row.cycle.id
                                dragOffset = 0f
                            },
                            onDragEnd = {
                                draggedId = null
                                dragOffset = 0f
                                onReorder(currentRows.map { it.cycle.id })
                            },
                            onDragCancel = {
                                draggedId = null
                                dragOffset = 0f
                            },
                            onDrag = { change, amount ->
                                change.consume()
                                dragOffset += amount.y
                                moveIfCrossed(listState, currentRows, row.cycle.id, dragOffset)?.let { (moved, shift) ->
                                    rows = moved
                                    dragOffset -= shift
                                }
                            },
                        )
                    },
                )
                HorizontalDivider()
            }
        }

        if (state.archived.isNotEmpty()) {
            item(key = "archived-header") {
                ListItem(
                    modifier = Modifier.clickable { showArchived = !showArchived },
                    trailingContent = {
                        Icon(
                            painterResource(if (showArchived) R.drawable.ic_expand_less else R.drawable.ic_expand_more),
                            null,
                        )
                    },
                ) {
                    Text(pluralStringResource(R.plurals.archived_section, state.archived.size, state.archived.size))
                }
            }
            if (showArchived) {
                items(state.archived, key = { "archived-${it.id}" }) { cycle ->
                    ListItem(modifier = Modifier.clickable { onOpenCycle(cycle.id) }) {
                        Text(cycle.name, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

/**
 * Swaps the dragged row with its neighbour once the dragged row's center passes the neighbour's center.
 * Returns the new order and how far the dragged row moved in pixels, or null when nothing changed.
 */
private fun moveIfCrossed(
    listState: LazyListState,
    rows: List<CycleRow>,
    draggedId: String,
    offset: Float,
): Pair<List<CycleRow>, Float>? {
    val items = listState.layoutInfo.visibleItemsInfo
    val dragged = items.firstOrNull { it.key == draggedId } ?: return null
    val index = rows.indexOfFirst { it.cycle.id == draggedId }
    val targetIndex = when {
        offset > 0 && index < rows.lastIndex -> index + 1
        offset < 0 && index > 0 -> index - 1
        else -> return null
    }
    val target = items.firstOrNull { it.key == rows[targetIndex].cycle.id } ?: return null
    val center = dragged.offset + offset + dragged.size / 2f
    val targetCenter = target.offset + target.size / 2f
    val crossed = if (offset > 0) center > targetCenter else center < targetCenter
    if (!crossed) return null
    val reordered = rows.toMutableList().apply { add(targetIndex, removeAt(index)) }
    return reordered to (target.offset - dragged.offset).toFloat()
}

@Composable
private fun CycleRowItem(
    row: CycleRow,
    now: LocalDateTime,
    phase: Phase?,
    nextPhase: Phase?,
    range: Pair<LocalDateTime, LocalDateTime>,
    colorOf: (String) -> Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    dragHandleModifier: Modifier = Modifier,
) {
    Column(
        modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = ROW_PADDING, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (phase != null) {
                PhaseBadge(phase.color, phase.icon, size = 32.dp)
            } else {
                Spacer(Modifier.size(32.dp))
            }
            Spacer(Modifier.size(12.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        row.cycle.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (!row.cycle.notificationsEnabled) {
                        Spacer(Modifier.size(6.dp))
                        Icon(
                            painterResource(R.drawable.ic_notifications_off),
                            stringResource(R.string.cycle_muted),
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Text(
                    statusText(row, now, phase, nextPhase),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(
                painterResource(R.drawable.ic_drag_handle),
                stringResource(R.string.action_reorder),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = dragHandleModifier.padding(8.dp),
            )
        }
        TimelineBar(
            occurrences = row.occurrences,
            from = range.first,
            to = range.second,
            colorOf = colorOf,
            now = now,
            height = 14.dp,
        )
    }
}

@Composable
private fun statusText(row: CycleRow, now: LocalDateTime, phase: Phase?, nextPhase: Phase?): String {
    val status = row.status
    val startsAt = status.startsAt
    val nextChange = status.nextChange
    return when {
        startsAt != null ->
            stringResource(R.string.cycle_status_not_started, untilText(ChronoUnit.MINUTES.between(now, startsAt)))
        phase == null -> stringResource(R.string.cycle_status_no_phase)
        nextChange != null && nextPhase != null -> stringResource(
            R.string.cycle_status_phase_until,
            phase.name,
            untilText(ChronoUnit.MINUTES.between(now, nextChange.start)),
            nextPhase.name,
        )
        else -> stringResource(R.string.cycle_status_phase, phase.name)
    }
}
