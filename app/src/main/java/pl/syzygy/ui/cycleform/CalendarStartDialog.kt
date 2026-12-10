package pl.syzygy.ui.cycleform

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import pl.syzygy.R
import pl.syzygy.calendar.PhoneCalendarReader
import pl.syzygy.domain.calendar.PhoneEvent
import pl.syzygy.domain.calendar.PhoneEvents
import pl.syzygy.domain.time.localNow
import pl.syzygy.ui.format.formatDate
import pl.syzygy.ui.format.formatDateTime
import java.time.Clock
import javax.inject.Inject

data class CalendarStartState(
    val loading: Boolean = true,
    val query: String = "",
    val events: List<PhoneEvent> = emptyList(),
)

@HiltViewModel
class CalendarStartViewModel @Inject constructor(
    private val reader: PhoneCalendarReader,
    private val clock: Clock,
) : ViewModel() {

    private val query = MutableStateFlow("")
    private val all = MutableStateFlow<List<PhoneEvent>?>(null)

    val state: StateFlow<CalendarStartState> = combine(query, all) { query, all ->
        CalendarStartState(
            loading = all == null,
            query = query,
            events = all?.let { PhoneEvents.search(it, query, clock.localNow()) }.orEmpty(),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CalendarStartState())

    init {
        viewModelScope.launch { all.value = reader.events() }
    }

    fun setQuery(value: String) {
        query.value = value.take(MAX_QUERY)
    }

    private companion object {
        const val MAX_QUERY = 60
    }
}

/** Picks an event from the phone's calendars; its start becomes the cycle start (all-day event = midnight). */
@Composable
internal fun CalendarStartDialog(
    onPick: (PhoneEvent) -> Unit,
    onDismiss: () -> Unit,
    viewModel: CalendarStartViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.calendar_start_title)) },
        text = {
            Column {
                OutlinedTextField(
                    value = state.query,
                    onValueChange = viewModel::setQuery,
                    label = { Text(stringResource(R.string.calendar_start_search)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Box(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 120.dp, max = 400.dp)
                        .padding(top = 8.dp),
                ) {
                    when {
                        state.loading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                        state.events.isEmpty() -> Text(
                            stringResource(
                                if (state.query.isBlank()) R.string.calendar_start_none else R.string.calendar_start_no_match,
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.align(Alignment.Center),
                        )
                        else -> LazyColumn {
                            items(state.events, key = { "${it.id}|${it.start}" }) { event ->
                                ListItem(
                                    modifier = Modifier.clickable { onPick(event) },
                                    headlineContent = {
                                        Text(event.title.ifBlank { stringResource(R.string.calendar_start_untitled) })
                                    },
                                    supportingContent = {
                                        val time = if (event.allDay) {
                                            stringResource(R.string.calendar_start_all_day, formatDate(event.start.toLocalDate()))
                                        } else {
                                            formatDateTime(event.start)
                                        }
                                        Text(listOf(time, event.calendarName).filter { it.isNotBlank() }.joinToString(" · "))
                                    },
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        },
    )
}
