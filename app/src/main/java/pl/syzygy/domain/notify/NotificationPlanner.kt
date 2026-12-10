package pl.syzygy.domain.notify

import pl.syzygy.domain.combination.CombinationEngine
import pl.syzygy.domain.model.Combination
import pl.syzygy.domain.model.Cycle
import pl.syzygy.domain.model.Phase
import pl.syzygy.domain.time.OverlapDetector
import pl.syzygy.domain.time.TimeEngine
import java.time.LocalDateTime

enum class NotificationKind { ENTRY, OVERLAP, COMBINATION }

/**
 * One planned notification (one alarm).
 *
 * - [key]: stable id of the alarm. Planning again gives the same key for the same event, so the new alarm
 *   replaces the old one instead of duplicating it.
 * - [notificationKey]: events with the same value show as one notification on the phone (the lead-time
 *   warning is replaced by the "now" one, an overlap is updated when another cycle joins).
 */
data class NotificationEvent(
    val key: String,
    val notificationKey: String,
    val kind: NotificationKind,
    /** When the alarm goes off, local time. */
    val fireAt: LocalDateTime,
    /** When the phase entry or the overlap (or a cycle joining it) happens. */
    val eventAt: LocalDateTime,
    /** The phase entered or overlapping. Empty for COMBINATION. */
    val phaseId: String,
    /** ENTRY: the one cycle. OVERLAP: the cycles in the phase at [eventAt], in list order. COMBINATION: its cycles. */
    val cycleIds: List<String>,
    /** True for the lead-time warning before [eventAt]. */
    val isLeadTime: Boolean,
    /** True when another cycle joins an overlap that already notified. */
    val isUpdate: Boolean = false,
    /** Needs an exact alarm. False when every segment involved is "all day". */
    val exact: Boolean,
    /** COMBINATION: the combination and the end of its window. */
    val combinationId: String? = null,
    val eventEnd: LocalDateTime? = null,
)

/**
 * Notification planner (SPEC.md "Powiadomienia"): events for the next [HORIZON_DAYS] days from the time engine
 * and overlap detection. Archived and muted cycles are skipped (muting covers entries and overlaps).
 */
object NotificationPlanner {

    const val HORIZON_DAYS = 7L

    /** Overlaps that began this long ago are still followed (cycles joining them update the notification). */
    private const val OVERLAP_LOOKBACK_DAYS = 31L

    fun plan(
        cycles: List<Cycle>,
        phases: List<Phase>,
        now: LocalDateTime,
        combinations: List<Combination> = emptyList(),
    ): List<NotificationEvent> {
        val active = cycles.filter { !it.archived && it.notificationsEnabled }
        val horizonEnd = now.plusDays(HORIZON_DAYS)
        return (
            entryEvents(active, phases, now, horizonEnd) +
                overlapEvents(active, phases, now, horizonEnd) +
                combinationEvents(cycles, combinations, now, horizonEnd)
            )
            .sortedWith(compareBy<NotificationEvent> { it.fireAt }.thenBy { it.key })
    }

    /**
     * True when some unmuted cycle has an hourly (not "all day") segment in a phase with notifications on
     * (or in a notifying combination): only then the app needs exact alarms.
     */
    fun needsExactAlarms(cycles: List<Cycle>, phases: List<Phase>, combinations: List<Combination> = emptyList()): Boolean {
        val notifying = phases.filter { it.notifyOnEntry || it.notifyOnOverlap }.mapTo(hashSetOf()) { it.id }
        val byId = cycles.associateBy { it.id }
        val inCombinations = combinations.filter { it.notify }.flatMap { it.conditions }.any { condition ->
            val cycle = byId[condition.cycleId] ?: return@any false
            !cycle.archived && cycle.notificationsEnabled &&
                cycle.segments.any { !it.allDay && it.phaseId == condition.phaseId }
        }
        return inCombinations || cycles.any { cycle ->
            !cycle.archived && cycle.notificationsEnabled &&
                cycle.segments.any { !it.allDay && it.phaseId in notifying }
        }
    }

    /**
     * Combination windows: a warning [Combination.leadTimeMin] before and a notification at the start.
     * A combination with a muted cycle stays silent (muting covers everything the cycle is in).
     */
    private fun combinationEvents(
        cycles: List<Cycle>,
        combinations: List<Combination>,
        now: LocalDateTime,
        horizonEnd: LocalDateTime,
    ): List<NotificationEvent> = buildList {
        val byId = cycles.associateBy { it.id }
        for (combination in combinations.filter { it.notify }) {
            if (CombinationEngine.problem(combination, byId) != null) continue
            val cycleIds = combination.conditions.map { it.cycleId }
            if (cycleIds.any { byId[it]?.notificationsEnabled != true }) continue
            val lead = combination.leadTimeMin.toLong().coerceAtLeast(0)
            for (window in CombinationEngine.windows(combination, byId, now, horizonEnd.plusMinutes(lead + 1))) {
                if (window.start <= now) continue
                val notificationKey = "combination|${combination.id}|${window.start}"
                val exact = cycleIds.any { id -> !isAllDayAt(byId.getValue(id), window.start) }
                fun event(suffix: String, fireAt: LocalDateTime, isLead: Boolean) = NotificationEvent(
                    key = "$notificationKey|$suffix",
                    notificationKey = notificationKey,
                    kind = NotificationKind.COMBINATION,
                    fireAt = fireAt,
                    eventAt = window.start,
                    phaseId = "",
                    cycleIds = cycleIds,
                    isLeadTime = isLead,
                    exact = exact,
                    combinationId = combination.id,
                    eventEnd = window.end,
                )
                val warnAt = window.start.minusMinutes(lead)
                if (lead > 0 && warnAt > now && warnAt <= horizonEnd) add(event("lead", warnAt, isLead = true))
                if (window.start <= horizonEnd) add(event("now", window.start, isLead = false))
            }
        }
    }

    private fun entryEvents(
        cycles: List<Cycle>,
        phases: List<Phase>,
        now: LocalDateTime,
        horizonEnd: LocalDateTime,
    ): List<NotificationEvent> = buildList {
        for (phase in phases.filter { it.notifyOnEntry }) {
            val lead = phase.leadTimeMin.toLong().coerceAtLeast(0)
            for (cycle in cycles.filter { c -> c.segments.any { it.phaseId == phase.id } }) {
                // Start one period earlier, so a stay that began before "now" is not taken for a new entry.
                val margin = TimeEngine.maxPeriodMinutes(cycle) ?: continue
                val stays = TimeEngine.phaseIntervals(cycle, phase.id, now.minusMinutes(margin), horizonEnd.plusMinutes(lead + 1))
                for (stay in stays) {
                    val entry = stay.start
                    if (entry <= now) continue
                    val notificationKey = "entry|${cycle.id}|${phase.id}|$entry"
                    val exact = !isAllDayAt(cycle, entry)
                    val warnAt = entry.minusMinutes(lead)
                    if (lead > 0 && warnAt > now && warnAt <= horizonEnd) {
                        add(
                            NotificationEvent(
                                key = "$notificationKey|lead",
                                notificationKey = notificationKey,
                                kind = NotificationKind.ENTRY,
                                fireAt = warnAt,
                                eventAt = entry,
                                phaseId = phase.id,
                                cycleIds = listOf(cycle.id),
                                isLeadTime = true,
                                exact = exact,
                            ),
                        )
                    }
                    if (entry <= horizonEnd) {
                        add(
                            NotificationEvent(
                                key = "$notificationKey|now",
                                notificationKey = notificationKey,
                                kind = NotificationKind.ENTRY,
                                fireAt = entry,
                                eventAt = entry,
                                phaseId = phase.id,
                                cycleIds = listOf(cycle.id),
                                isLeadTime = false,
                                exact = exact,
                            ),
                        )
                    }
                }
            }
        }
    }

    private fun overlapEvents(
        cycles: List<Cycle>,
        phases: List<Phase>,
        now: LocalDateTime,
        horizonEnd: LocalDateTime,
    ): List<NotificationEvent> {
        val notifying = phases.filter { it.notifyOnOverlap }
        if (notifying.isEmpty()) return emptyList()
        val maxLead = notifying.maxOf { it.leadTimeMin.toLong().coerceAtLeast(0) }
        val byId = cycles.associateBy { it.id }
        val phaseById = notifying.associateBy { it.id }
        val order = cycles.withIndex().associate { (index, cycle) -> cycle.id to index }
        fun ordered(ids: Set<String>) = ids.sortedBy { order[it] ?: Int.MAX_VALUE }
        fun exactAt(ids: Set<String>, time: LocalDateTime) = ids.any { id -> byId[id]?.let { !isAllDayAt(it, time) } ?: false }

        val episodes = OverlapDetector.detect(
            cycles,
            notifying,
            now.minusDays(OVERLAP_LOOKBACK_DAYS),
            horizonEnd.plusMinutes(maxLead + 1),
        )
        return buildList {
            for (episode in episodes) {
                // Began before the lookback: its real start (and so its stable key) is unknown.
                if (episode.startsBeforeRange) continue
                val phase = phaseById[episode.phaseId] ?: continue
                val lead = phase.leadTimeMin.toLong().coerceAtLeast(0)
                val notificationKey = "overlap|${phase.id}|${episode.start}"
                val first = episode.slices.first()

                fun event(suffix: String, fireAt: LocalDateTime, eventAt: LocalDateTime, ids: Set<String>, isLead: Boolean, isUpdate: Boolean) =
                    NotificationEvent(
                        key = "$notificationKey|$suffix",
                        notificationKey = notificationKey,
                        kind = NotificationKind.OVERLAP,
                        fireAt = fireAt,
                        eventAt = eventAt,
                        phaseId = phase.id,
                        cycleIds = ordered(ids),
                        isLeadTime = isLead,
                        isUpdate = isUpdate,
                        exact = exactAt(ids, eventAt),
                    )

                val warnAt = episode.start.minusMinutes(lead)
                if (lead > 0 && warnAt > now && warnAt <= horizonEnd) {
                    add(event("lead", warnAt, episode.start, first.cycleIds, isLead = true, isUpdate = false))
                }
                if (episode.start > now && episode.start <= horizonEnd) {
                    add(event("now", episode.start, episode.start, first.cycleIds, isLead = false, isUpdate = false))
                }
                // Another cycle joins: the same notification is updated.
                episode.slices.zipWithNext().forEach { (previous, slice) ->
                    val joined = slice.cycleIds - previous.cycleIds
                    if (joined.isNotEmpty() && slice.start > now && slice.start <= horizonEnd) {
                        add(event("join|${slice.start}", slice.start, slice.start, slice.cycleIds, isLead = false, isUpdate = true))
                    }
                }
            }
        }
    }

    private fun isAllDayAt(cycle: Cycle, time: LocalDateTime): Boolean =
        TimeEngine.occurrenceAt(cycle, time)?.segment?.allDay ?: false
}
