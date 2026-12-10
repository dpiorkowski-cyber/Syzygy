package pl.syzygy.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import pl.syzygy.R
import pl.syzygy.data.repository.CombinationRepository
import pl.syzygy.data.repository.CycleRepository
import pl.syzygy.data.repository.PhaseRepository
import pl.syzygy.domain.model.Phase
import pl.syzygy.domain.time.localNow
import pl.syzygy.domain.time.toInstantIn
import pl.syzygy.domain.widget.WidgetPlanner
import pl.syzygy.domain.widget.WidgetRow
import pl.syzygy.domain.widget.WidgetSnapshot
import pl.syzygy.ui.format.formatDateTime
import pl.syzygy.ui.format.formatTime
import pl.syzygy.ui.navigation.DeepLink
import java.time.Clock
import java.time.LocalDateTime
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Draws the home screen widget (SPEC.md "Widżet") and sets an inexact alarm for the next phase change, when
 * what it shows changes. Times are shown as clock times ("do 14:05"), not countdowns: between refreshes a
 * countdown would go stale.
 */
@Singleton
class WidgetUpdater @Inject constructor(
    @ApplicationContext private val context: Context,
    private val cycleRepository: CycleRepository,
    private val phaseRepository: PhaseRepository,
    private val combinationRepository: CombinationRepository,
    private val clock: Clock,
) {
    private val manager get() = AppWidgetManager.getInstance(context)
    private val component get() = ComponentName(context, SyzygyWidgetProvider::class.java)

    suspend fun updateAll() = withContext(Dispatchers.Default) {
        val ids = manager.getAppWidgetIds(component)
        if (ids.isEmpty()) {
            cancelRefresh()
            return@withContext
        }
        val cycles = cycleRepository.observeActiveCycles().first()
        val phases = phaseRepository.observePhases().first()
        val combinations = combinationRepository.observeCombinations().first()
        val now = clock.localNow()
        // All cycles here; each widget shows as many as fit its height.
        val snapshot = WidgetPlanner.build(cycles, phases, combinations, now, maxRows = Int.MAX_VALUE)
        val phaseMap = phases.associateBy { it.id }
        val names = combinations.associate { it.id to it.name }
        for (id in ids) {
            val heightDp = manager.getAppWidgetOptions(id).getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT)
            manager.updateAppWidget(id, render(snapshot, phaseMap, names, now, heightDp))
        }
        scheduleRefresh(snapshot.nextRefresh)
    }

    /**
     * How many cycle rows fit: RemoteViews cannot measure, so this counts in dp from the layout
     * (padding, the title, the "Teraz" lines, one line per cycle and the "i jeszcze" line).
     */
    private fun rowsThatFit(heightDp: Int, nowLines: Int): Int {
        val height = if (heightDp > 0) heightDp else DEFAULT_HEIGHT_DP
        val used = CHROME_DP + LINE_DP * nowLines.coerceIn(1, MAX_NOW_LINES)
        return ((height - used) / ROW_DP).coerceAtLeast(1)
    }

    fun cancelRefresh() {
        context.getSystemService(AlarmManager::class.java).cancel(refreshIntent())
    }

    private fun render(
        snapshot: WidgetSnapshot,
        phases: Map<String, Phase>,
        combinationNames: Map<String, String>,
        now: LocalDateTime,
        heightDp: Int,
    ): RemoteViews {
        val res = context.resources
        val views = RemoteViews(context.packageName, R.layout.widget_syzygy)

        val nowLines = snapshot.overlaps.mapNotNull { overlap ->
            val phase = phases[overlap.phaseId] ?: return@mapNotNull null
            res.getQuantityString(R.plurals.now_bar_overlap, overlap.cycleCount, label(phase), overlap.cycleCount)
        } + snapshot.combinations.mapNotNull { open ->
            val name = combinationNames[open.combinationId] ?: return@mapNotNull null
            res.getString(R.string.widget_combination, name, timeText(open.until, now))
        }
        views.setTextViewText(
            R.id.widget_now,
            if (nowLines.isEmpty()) res.getString(R.string.widget_now_empty) else nowLines.joinToString("\n"),
        )

        views.removeAllViews(R.id.widget_rows)
        if (snapshot.rows.isEmpty()) {
            val empty = RemoteViews(context.packageName, R.layout.widget_row)
            empty.setViewVisibility(R.id.row_dot, View.GONE)
            empty.setTextViewText(R.id.row_name, res.getString(R.string.widget_no_cycles))
            empty.setViewVisibility(R.id.row_status, View.GONE)
            views.addView(R.id.widget_rows, empty)
        }
        val shown = snapshot.rows.take(rowsThatFit(heightDp, nowLines.size))
        shown.forEach { row -> views.addView(R.id.widget_rows, rowViews(row, phases, now)) }

        val hidden = snapshot.rows.size - shown.size + snapshot.hiddenCycles
        if (hidden > 0) {
            views.setViewVisibility(R.id.widget_more, View.VISIBLE)
            views.setTextViewText(R.id.widget_more, res.getQuantityString(R.plurals.widget_more_cycles, hidden, hidden))
        } else {
            views.setViewVisibility(R.id.widget_more, View.GONE)
        }

        val open = PendingIntent.getActivity(
            context,
            REQUEST_OPEN,
            DeepLink.intent(context, DeepLink.Home),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        views.setOnClickPendingIntent(R.id.widget_root, open)
        return views
    }

    private fun rowViews(row: WidgetRow, phases: Map<String, Phase>, now: LocalDateTime): RemoteViews {
        val res = context.resources
        val views = RemoteViews(context.packageName, R.layout.widget_row)
        val status = row.status
        val phase = status.current?.segment?.phaseId?.let(phases::get)
        val nextPhase = status.nextChange?.segment?.phaseId?.let(phases::get)
        views.setTextViewText(R.id.row_name, row.cycle.name)
        val startsAt = status.startsAt
        val nextChange = status.nextChange
        val text = when {
            startsAt != null -> res.getString(R.string.widget_status_starts, timeText(startsAt, now))
            phase == null -> res.getString(R.string.cycle_status_no_phase)
            nextChange != null && nextPhase != null ->
                res.getString(R.string.widget_status_until, label(phase), timeText(nextChange.start, now), nextPhase.name)
            else -> label(phase)
        }
        views.setTextViewText(R.id.row_status, text)
        if (phase != null && startsAt == null) {
            views.setViewVisibility(R.id.row_dot, View.VISIBLE)
            views.setInt(R.id.row_dot, "setColorFilter", phase.color)
        } else {
            views.setViewVisibility(R.id.row_dot, View.INVISIBLE)
        }
        return views
    }

    private fun label(phase: Phase) = listOf(phase.icon, phase.name).filter { it.isNotBlank() }.joinToString(" ")

    /** "14:05" today, otherwise with the date. */
    private fun timeText(time: LocalDateTime, now: LocalDateTime): String =
        if (time.toLocalDate() == now.toLocalDate()) formatTime(time.toLocalTime()) else formatDateTime(time)

    /** Inexact and without waking the phone: the widget only needs to be right when someone looks at it. */
    private fun scheduleRefresh(at: LocalDateTime?) {
        val alarms = context.getSystemService(AlarmManager::class.java)
        if (at == null) {
            alarms.cancel(refreshIntent())
            return
        }
        val millis = at.toInstantIn(clock.zone).toEpochMilli() + REFRESH_DELAY_MS
        alarms.set(AlarmManager.RTC, millis, refreshIntent())
    }

    private fun refreshIntent(): PendingIntent = PendingIntent.getBroadcast(
        context,
        REQUEST_REFRESH,
        Intent(context, SyzygyWidgetProvider::class.java).setAction(SyzygyWidgetProvider.ACTION_REFRESH),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private companion object {
        const val REQUEST_OPEN = 7001
        const val REQUEST_REFRESH = 7002

        /** A moment after the change, so the new phase is already current. */
        const val REFRESH_DELAY_MS = 1_000L

        // Sizes from widget_syzygy.xml and widget_row.xml, in dp.
        const val DEFAULT_HEIGHT_DP = 110
        const val MAX_NOW_LINES = 4 // android:maxLines of widget_now
        const val LINE_DP = 19 // one 14sp line
        const val ROW_DP = 25 // one cycle row with its padding
        const val CHROME_DP = 28 + 19 + 2 + 8 + 18 // padding, title, margins, the "i jeszcze" line
    }
}
