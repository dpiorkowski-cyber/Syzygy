package pl.syzygy.ui.cycles

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import pl.syzygy.R
import pl.syzygy.domain.model.CalendarUnit
import pl.syzygy.domain.model.Cycle
import pl.syzygy.domain.model.TimeType
import pl.syzygy.ui.components.PlaceholderScreen
import pl.syzygy.ui.format.durationText
import pl.syzygy.ui.format.formatDateTime

/** Simple cycle list with an add button. Replaced by the full main screen in step 4. */
@Composable
fun CyclesScreen(
    onAddCycle: () -> Unit,
    onEditCycle: (String) -> Unit,
    viewModel: CyclesViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    Box(Modifier.fillMaxSize()) {
        if (state.loaded && state.cycles.isEmpty()) {
            PlaceholderScreen(R.string.cycles_empty)
        } else {
            LazyColumn(contentPadding = PaddingValues(bottom = 88.dp)) {
                items(state.cycles, key = { it.id }) { cycle ->
                    ListItem(
                        content = { Text(cycle.name) },
                        supportingContent = { Text(cycleSummary(cycle)) },
                        modifier = Modifier.clickable { onEditCycle(cycle.id) },
                    )
                    HorizontalDivider()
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

@Composable
private fun cycleSummary(cycle: Cycle): String {
    val period = when (cycle.timeType) {
        TimeType.FIXED -> stringResource(
            R.string.cycle_summary_fixed,
            durationText(cycle.lengthMin ?: 0),
            cycle.start?.let(::formatDateTime).orEmpty(),
        )
        TimeType.CALENDAR -> stringResource(
            when (cycle.calendarUnit) {
                CalendarUnit.MONTH -> R.string.cycle_summary_month
                CalendarUnit.YEAR -> R.string.cycle_summary_year
                CalendarUnit.WEEK, null -> R.string.cycle_summary_week
            },
        )
    }
    val segments = pluralStringResource(R.plurals.cycle_segment_count, cycle.segments.size, cycle.segments.size)
    return stringResource(R.string.cycle_summary, period, segments)
}
