package pl.syzygy.notify

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.first
import pl.syzygy.data.repository.CombinationRepository
import pl.syzygy.data.repository.CycleRepository
import pl.syzygy.data.repository.PhaseRepository
import pl.syzygy.data.settings.SettingsRepository
import pl.syzygy.domain.notify.DailySummary
import pl.syzygy.domain.notify.DailySummaryPlanner
import pl.syzygy.domain.notify.NotificationKind
import pl.syzygy.domain.notify.NotificationPlanner
import pl.syzygy.domain.time.localNow
import pl.syzygy.domain.time.toInstantIn
import pl.syzygy.ui.navigation.DeepLink
import java.time.Clock
import javax.inject.Inject
import javax.inject.Singleton

/** Plans the notifications for the next 7 days and sets their alarms (SPEC.md "Planowanie"). */
@Singleton
class NotificationScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
    private val cycleRepository: CycleRepository,
    private val phaseRepository: PhaseRepository,
    private val combinationRepository: CombinationRepository,
    private val settingsRepository: SettingsRepository,
    private val alarmScheduler: AlarmScheduler,
    private val clock: Clock,
) {
    suspend fun reschedule() {
        val cycles = cycleRepository.observeActiveCycles().first()
        val phases = phaseRepository.observePhases().first()
        val combinations = combinationRepository.observeCombinations().first()
        val settings = settingsRepository.settings.first()
        val now = clock.localNow()
        val events = NotificationPlanner.plan(cycles, phases, now, combinations)
        val texts = NotificationTexts(
            context.resources,
            phases.associateBy { it.id },
            cycles.associateBy { it.id },
            combinations.associateBy { it.id },
        )
        val zone = clock.zone
        // Android allows an app about 500 alarms at once. Very short cycles could plan thousands in 7 days:
        // only the nearest ones get alarms, and the last of them plans again when it goes off.
        val truncated = events.size > MAX_ALARMS
        val nearest = events.take(MAX_ALARMS)
        val alarms = nearest.mapIndexedNotNull { index, event ->
            val text = texts.build(event) ?: return@mapIndexedNotNull null
            PlannedAlarm(
                key = event.key,
                triggerAt = event.fireAt.toInstantIn(zone),
                exact = event.exact,
                notificationId = event.notificationKey.hashCode(),
                channelId = when (event.kind) {
                    NotificationKind.ENTRY -> NotificationChannels.ENTRY
                    NotificationKind.OVERLAP -> NotificationChannels.OVERLAP
                    NotificationKind.COMBINATION -> NotificationChannels.COMBINATION
                },
                title = text.title,
                text = text.text,
                link = when (event.kind) {
                    NotificationKind.ENTRY -> DeepLink.Cycle(event.cycleIds.single())
                    NotificationKind.OVERLAP -> DeepLink.Search(event.phaseId, event.eventAt)
                    NotificationKind.COMBINATION -> DeepLink.Combination(event.combinationId.orEmpty(), event.eventAt)
                },
                replanAfter = truncated && index == nearest.lastIndex,
            )
        }
        val summary = if (settings.summaryEnabled) summaryAlarm(DailySummaryPlanner.next(now, settings.summaryTime, events), texts) else null
        alarmScheduler.replaceAll(alarms + listOfNotNull(summary))
    }

    /**
     * One alarm for the next summary, outside the [MAX_ALARMS] limit. Its text is ready when it is planned,
     * and when it goes off the app plans again: that sets the next day's summary with fresh events.
     * Exact when the permission is there, otherwise inexact (SPEC.md).
     */
    private fun summaryAlarm(summary: DailySummary, texts: NotificationTexts): PlannedAlarm {
        val text = texts.summary(summary)
        return PlannedAlarm(
            key = "summary|${summary.at}",
            triggerAt = summary.at.toInstantIn(clock.zone),
            exact = true,
            notificationId = SUMMARY_NOTIFICATION_KEY.hashCode(),
            channelId = NotificationChannels.SUMMARY,
            title = text.title,
            text = text.text,
            link = DeepLink.Home,
            replanAfter = true,
        )
    }

    private companion object {
        const val MAX_ALARMS = 200
        const val SUMMARY_NOTIFICATION_KEY = "summary"
    }
}
