package pl.syzygy.ui.format

import android.content.res.Resources
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import pl.syzygy.R
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private val POLISH = Locale.forLanguageTag("pl-PL")
private val DATE = DateTimeFormatter.ofPattern("d MMM yyyy", POLISH)
private val DATE_TIME = DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm", POLISH)
private val TIME = DateTimeFormatter.ofPattern("HH:mm", POLISH)

fun formatDate(date: LocalDate): String = DATE.format(date)

fun formatTime(time: LocalTime): String = TIME.format(time)

/** Date with time, or only the date when the time is midnight. */
fun formatDateTime(dateTime: LocalDateTime): String =
    if (dateTime.toLocalTime() == LocalTime.MIDNIGHT) DATE.format(dateTime) else DATE_TIME.format(dateTime)

/**
 * Start and end of a range for people. Ranges end exclusively, so a range of whole days ending at midnight
 * shows its last day ("10 gru 2026" - "6 sty 2027" for a range ending on 7 Jan at 0:00).
 */
fun formatRange(start: LocalDateTime, end: LocalDateTime): Pair<String, String> {
    val wholeDays = start.toLocalTime() == LocalTime.MIDNIGHT && end.toLocalTime() == LocalTime.MIDNIGHT
    return if (wholeDays && end.toLocalDate() > start.toLocalDate()) {
        formatDate(start.toLocalDate()) to formatDate(end.toLocalDate().minusDays(1))
    } else {
        formatDateTime(start) to formatDateTime(end)
    }
}

/** [formatRange] as one text: "10 gru 2026 - 16 gru 2026", or a single date for a one-day range. */
@Composable
fun rangeText(start: LocalDateTime, end: LocalDateTime): String {
    val (from, to) = formatRange(start, end)
    return if (from == to) from else stringResource(R.string.range_from_to, from, to)
}

/** Duration as "6 d 3 godz. 20 min" (zero parts are skipped). */
@Composable
fun durationText(minutes: Long): String = formatDuration(LocalResources.current, minutes)

/** [durationText] outside Compose (notifications). */
fun formatDuration(resources: Resources, minutes: Long): String {
    if (minutes <= 0) return resources.getString(R.string.duration_zero)
    val days = minutes / DurationUnit.DAYS.minutes
    val hours = minutes % DurationUnit.DAYS.minutes / DurationUnit.HOURS.minutes
    val mins = minutes % DurationUnit.HOURS.minutes
    return listOfNotNull(
        days.takeIf { it > 0 }?.let { resources.getString(R.string.duration_days, it) },
        hours.takeIf { it > 0 }?.let { resources.getString(R.string.duration_hours, it) },
        mins.takeIf { it > 0 }?.let { resources.getString(R.string.duration_minutes, it) },
    ).joinToString(" ")
}

/** Time until something, rounded for a glance: "3 d 4 godz.", "5 godz. 20 min", "12 min", "< 1 min". */
@Composable
fun untilText(minutes: Long): String = when {
    minutes < 1 -> stringResource(R.string.duration_less_than_minute)
    minutes >= DurationUnit.DAYS.minutes -> durationText(minutes - minutes % DurationUnit.HOURS.minutes)
    else -> durationText(minutes)
}

@Composable
fun unitLabel(unit: DurationUnit): String = stringResource(
    when (unit) {
        DurationUnit.MINUTES -> R.string.unit_minutes
        DurationUnit.HOURS -> R.string.unit_hours
        DurationUnit.DAYS -> R.string.unit_days
    },
)
