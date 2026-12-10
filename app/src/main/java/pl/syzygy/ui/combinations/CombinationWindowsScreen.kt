package pl.syzygy.ui.combinations

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import pl.syzygy.R
import pl.syzygy.ui.components.PlaceholderScreen
import pl.syzygy.ui.format.rangeText
import pl.syzygy.ui.format.untilText
import pl.syzygy.ui.search.SearchTimeSelector
import java.time.temporal.ChronoUnit

private const val MAX_WINDOWS_SHOWN = 20

/** Windows of one combination at the chosen time, the next window and the state now. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CombinationWindowsScreen(
    onBack: () -> Unit,
    onEdit: (String) -> Unit,
    viewModel: CombinationWindowsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val item = state.item

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(item?.combination?.name.orEmpty(), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(painterResource(R.drawable.ic_arrow_back), stringResource(R.string.action_back))
                    }
                },
                actions = {
                    if (item != null) {
                        IconButton(onClick = { onEdit(item.combination.id) }) {
                            Icon(painterResource(R.drawable.ic_edit), stringResource(R.string.action_edit))
                        }
                    }
                },
            )
        },
    ) { padding ->
        val now = state.now
        when {
            !state.loaded || now == null -> Unit
            item == null -> Box(Modifier.padding(padding)) { PlaceholderScreen(R.string.combination_not_found) }
            else -> LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .padding(padding)
                    .fillMaxSize(),
            ) {
                item(key = "conditions") {
                    OutlinedCard(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(stringResource(R.string.combination_conditions), style = MaterialTheme.typography.titleSmall)
                            ConditionLines(item.conditions)
                            StatusText(item.status, now)
                        }
                    }
                }
                item(key = "time") { SearchTimeSelector(state.time, now, viewModel::pickTime) }
                item(key = "count") {
                    Text(
                        if (state.windows.isEmpty()) {
                            stringResource(R.string.combination_windows_empty)
                        } else {
                            pluralStringResource(R.plurals.combination_windows, state.windows.size, state.windows.size)
                        },
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
                items(state.windows.take(MAX_WINDOWS_SHOWN), key = { it.start.toString() }) { window ->
                    Card(Modifier.fillMaxWidth()) {
                        Text(
                            rangeText(window.start, window.end),
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.padding(16.dp),
                        )
                    }
                }
                val hidden = state.windows.size - MAX_WINDOWS_SHOWN
                if (hidden > 0) {
                    item(key = "more") {
                        Text(
                            pluralStringResource(R.plurals.search_more_intervals, hidden, hidden),
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
                item(key = "next") {
                    val next = state.nextWindow
                    Text(
                        if (next != null) {
                            stringResource(
                                R.string.combination_next_window,
                                rangeText(next.start, next.end),
                                untilText(ChronoUnit.MINUTES.between(now, next.start).coerceAtLeast(0)),
                            )
                        } else {
                            stringResource(R.string.combination_no_window)
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
