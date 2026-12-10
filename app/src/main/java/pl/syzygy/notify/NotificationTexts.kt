package pl.syzygy.notify

import android.content.res.Resources
import pl.syzygy.R
import pl.syzygy.domain.model.Combination
import pl.syzygy.domain.model.Cycle
import pl.syzygy.domain.model.Phase
import pl.syzygy.domain.notify.DailySummary
import pl.syzygy.domain.notify.NotificationEvent
import pl.syzygy.domain.notify.NotificationKind
import pl.syzygy.ui.format.formatDateTime
import pl.syzygy.ui.format.formatDuration
import pl.syzygy.ui.format.formatTime
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.temporal.ChronoUnit

/** Title and text of a notification, built when it is planned. */
data class NotificationText(val title: String, val text: String)

/**
 * Notification texts from SPEC.md, e.g. "Cykl Trening wchodzi w fazę Regeneracja za 1 d" and
 * "Szczyt: 3 cykle naraz od jutra 08:00 (Trening, Projekt, Sen)".
 */
class NotificationTexts(
    private val resources: Resources,
    private val phases: Map<String, Phase>,
    private val cycles: Map<String, Cycle>,
    private val combinations: Map<String, Combination> = emptyMap(),
) {
    fun build(event: NotificationEvent): NotificationText? {
        if (event.kind == NotificationKind.COMBINATION) return combinationText(event)
        val phase = phases[event.phaseId] ?: return null
        val title = listOf(phase.icon, phase.name).filter { it.isNotBlank() }.joinToString(" ")
        val text = when (event.kind) {
            NotificationKind.ENTRY -> entryText(event, phase) ?: return null
            NotificationKind.OVERLAP -> overlapText(event, phase)
            NotificationKind.COMBINATION -> return null
        }
        return NotificationText(title, text)
    }

    /**
     * "Dziś: 3 zdarzenia" with one line per event ("10:00 · Regeneracja: Trening"), or "Dziś bez zdarzeń".
     * Events of the next day get "jutro"; past [MAX_SUMMARY_LINES] the rest is counted ("i jeszcze 4").
     * The title counts every event.
     */
    fun summary(summary: DailySummary): NotificationText {
        if (summary.events.isEmpty()) {
            return NotificationText(
                resources.getString(R.string.summary_title_empty),
                resources.getString(R.string.summary_text_empty),
            )
        }
        val lines = summary.events.mapNotNull { summaryLine(it, summary.at) }
        val shown = lines.take(MAX_SUMMARY_LINES).toMutableList()
        val more = lines.size - shown.size
        if (more > 0) shown += resources.getQuantityString(R.plurals.summary_more, more, more)
        return NotificationText(
            resources.getQuantityString(R.plurals.summary_title, lines.size, lines.size),
            shown.joinToString("\n"),
        )
    }

    private fun summaryLine(event: NotificationEvent, summaryAt: LocalDateTime): String? {
        val time = formatTime(event.eventAt.toLocalTime())
        val at = if (event.eventAt.toLocalDate() == summaryAt.toLocalDate()) {
            time
        } else {
            resources.getString(R.string.summary_tomorrow_time, time)
        }
        return when (event.kind) {
            NotificationKind.ENTRY -> {
                val phase = phases[event.phaseId] ?: return null
                val cycle = cycles[event.cycleIds.single()] ?: return null
                resources.getString(R.string.summary_line_entry, at, phase.name, cycle.name)
            }
            NotificationKind.OVERLAP -> {
                val phase = phases[event.phaseId] ?: return null
                val count = event.cycleIds.size
                resources.getQuantityString(R.plurals.summary_line_overlap, count, at, phase.name, count)
            }
            NotificationKind.COMBINATION -> {
                val combination = combinations[event.combinationId] ?: return null
                val end = event.eventEnd ?: return null
                val endText = if (end.toLocalDate() == event.eventAt.toLocalDate()) formatTime(end.toLocalTime()) else formatDateTime(end)
                resources.getString(R.string.summary_line_combination, at, combination.name, endText)
            }
        }
    }

    /** "Sen i Trening: kombinacja od jutra 08:00 do 12:00". */
    private fun combinationText(event: NotificationEvent): NotificationText? {
        val combination = combinations[event.combinationId] ?: return null
        val end = event.eventEnd ?: return null
        val names = event.cycleIds.mapNotNull { cycles[it]?.name }.joinToString(resources.getString(R.string.notify_and))
        val endText = if (end.toLocalDate() == event.eventAt.toLocalDate()) formatTime(end.toLocalTime()) else formatDateTime(end)
        val text = if (event.isLeadTime) {
            resources.getString(R.string.notify_combination_lead, names, whenText(event.fireAt, event.eventAt), endText)
        } else {
            resources.getString(R.string.notify_combination_now, names, endText)
        }
        return NotificationText(combination.name, text)
    }

    private fun entryText(event: NotificationEvent, phase: Phase): String? {
        val cycle = cycles[event.cycleIds.single()] ?: return null
        return if (event.isLeadTime) {
            val lead = ChronoUnit.MINUTES.between(event.fireAt, event.eventAt)
            resources.getString(R.string.notify_entry_lead, cycle.name, phase.name, formatDuration(resources, lead))
        } else {
            resources.getString(R.string.notify_entry_now, cycle.name, phase.name)
        }
    }

    private fun overlapText(event: NotificationEvent, phase: Phase): String {
        val count = event.cycleIds.size
        val names = event.cycleIds.mapNotNull { cycles[it]?.name }.joinToString(", ")
        return when {
            event.isLeadTime -> resources.getQuantityString(
                R.plurals.notify_overlap_lead,
                count,
                phase.name,
                count,
                whenText(event.fireAt, event.eventAt),
                names,
            )
            event.isUpdate -> resources.getQuantityString(R.plurals.notify_overlap_join, count, phase.name, count, names)
            else -> resources.getQuantityString(R.plurals.notify_overlap_now, count, phase.name, count, names)
        }
    }

    /** "dziś 08:00", "jutra 08:00", "jutra" (midnight) or a date, as seen at [from]. */
    private fun whenText(from: LocalDateTime, time: LocalDateTime): String {
        val midnight = time.toLocalTime() == LocalTime.MIDNIGHT
        val clock = formatTime(time.toLocalTime())
        return when (time.toLocalDate()) {
            from.toLocalDate() ->
                if (midnight) resources.getString(R.string.notify_when_today) else resources.getString(R.string.notify_when_today_time, clock)
            from.toLocalDate().plusDays(1) ->
                if (midnight) resources.getString(R.string.notify_when_tomorrow) else resources.getString(R.string.notify_when_tomorrow_time, clock)
            else -> formatDateTime(time)
        }
    }

    private companion object {
        /** An expanded notification shows about 10 lines: 7 events and "i jeszcze N" fit on every phone. */
        const val MAX_SUMMARY_LINES = 7
    }
}
