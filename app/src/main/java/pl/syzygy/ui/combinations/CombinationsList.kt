package pl.syzygy.ui.combinations

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import pl.syzygy.R
import pl.syzygy.domain.combination.CombinationProblem
import pl.syzygy.ui.components.PhaseBadge
import pl.syzygy.ui.components.PlaceholderScreen
import pl.syzygy.ui.format.rangeText
import pl.syzygy.ui.format.untilText
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

/** The "Kombinacje" tab: list of saved combinations and a button to add one. */
@Composable
fun CombinationsList(
    onOpen: (String) -> Unit,
    onAdd: () -> Unit,
    viewModel: CombinationsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    Box(Modifier.fillMaxSize()) {
        if (state.loaded && state.items.isEmpty()) {
            PlaceholderScreen(R.string.combinations_empty)
        } else {
            LazyColumn(contentPadding = PaddingValues(bottom = 88.dp)) {
                items(state.items, key = { it.combination.id }) { item ->
                    ListItem(
                        content = { Text(item.combination.name) },
                        supportingContent = {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                ConditionLines(item.conditions)
                                StatusText(item.status)
                            }
                        },
                        modifier = Modifier.clickable { onOpen(item.combination.id) },
                    )
                    HorizontalDivider()
                }
            }
        }
        FloatingActionButton(
            onClick = onAdd,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp),
        ) { Icon(painterResource(R.drawable.ic_add), stringResource(R.string.combinations_add)) }
    }
}

/** "Sen · 🌑 Szczyt", one line per condition. */
@Composable
internal fun ConditionLines(conditions: List<ConditionView>) {
    conditions.forEach { condition ->
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            condition.phase?.let { PhaseBadge(it.color, it.icon, size = 20.dp) }
            Text(
                stringResource(
                    R.string.combination_condition,
                    condition.cycle?.name ?: stringResource(R.string.combination_missing),
                    condition.phase?.name ?: stringResource(R.string.combination_missing),
                ),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

@Composable
internal fun StatusText(status: CombinationStatus, now: LocalDateTime? = null) {
    val text = when (status) {
        is CombinationStatus.Active -> stringResource(R.string.combination_active_until, rangeText(status.window.start, status.window.end))
        is CombinationStatus.Next -> stringResource(R.string.combination_next, rangeText(status.window.start, status.window.end))
        CombinationStatus.NoWindow -> stringResource(R.string.combination_no_window)
        is CombinationStatus.Inactive -> stringResource(problemText(status.problem))
    }
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        fontWeight = if (status is CombinationStatus.Active) FontWeight.Bold else FontWeight.Normal,
        color = if (status is CombinationStatus.Inactive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
    )
    if (now != null && status is CombinationStatus.Next) {
        Text(
            stringResource(R.string.details_change_in, untilText(ChronoUnit.MINUTES.between(now, status.window.start))),
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

internal fun problemText(problem: CombinationProblem): Int = when (problem) {
    CombinationProblem.TOO_FEW_CONDITIONS -> R.string.combination_problem_too_few
    CombinationProblem.SAME_CYCLE_TWICE -> R.string.combination_problem_same_cycle
    CombinationProblem.MISSING_CYCLE -> R.string.combination_problem_missing_cycle
    CombinationProblem.ARCHIVED_CYCLE -> R.string.combination_problem_archived
    CombinationProblem.PHASE_NOT_IN_CYCLE -> R.string.combination_problem_phase
}
