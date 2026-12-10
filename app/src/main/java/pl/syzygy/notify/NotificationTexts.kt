package pl.syzygy.notify

import android.content.res.Resources
import pl.syzygy.R
import pl.syzygy.domain.model.Cycle
import pl.syzygy.domain.model.Phase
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
) {
    fun build(event: NotificationEvent): NotificationText? {
        val phase = phases[event.phaseId] ?: return null
        val title = listOf(phase.icon, phase.name).filter { it.isNotBlank() }.joinToString(" ")
        val text = when (event.kind) {
            NotificationKind.ENTRY -> entryText(event, phase) ?: return null
            NotificationKind.OVERLAP -> overlapText(event, phase)
        }
        return NotificationText(title, text)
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
}
