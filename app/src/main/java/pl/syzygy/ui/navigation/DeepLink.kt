package pl.syzygy.ui.navigation

import android.content.Context
import android.content.Intent
import pl.syzygy.MainActivity
import java.time.LocalDateTime

/** Where a tapped notification (or the widget) opens the app. */
sealed interface DeepLink {

    /** Overlap notification: search with this phase at this moment. */
    data class Search(val phaseId: String, val at: LocalDateTime) : DeepLink

    /** Phase entry notification: the cycle's details. */
    data class Cycle(val cycleId: String) : DeepLink

    /** Combination notification: its windows at this moment. */
    data class Combination(val combinationId: String, val at: LocalDateTime) : DeepLink

    /** Daily summary and widget: the main screen. */
    data object Home : DeepLink

    companion object {
        private const val EXTRA_PHASE_ID = "pl.syzygy.extra.PHASE_ID"
        private const val EXTRA_AT = "pl.syzygy.extra.AT"
        private const val EXTRA_CYCLE_ID = "pl.syzygy.extra.CYCLE_ID"
        private const val EXTRA_COMBINATION_ID = "pl.syzygy.extra.COMBINATION_ID"
        private const val EXTRA_HOME = "pl.syzygy.extra.HOME"

        /** Intent that opens the app at [link]. */
        fun intent(context: Context, link: DeepLink): Intent =
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtras(this, link)
            }

        /** Writes [link] into [intent] (also used to carry it in an alarm). */
        fun putExtras(intent: Intent, link: DeepLink) {
            when (link) {
                is Search -> {
                    intent.putExtra(EXTRA_PHASE_ID, link.phaseId)
                    intent.putExtra(EXTRA_AT, link.at.toString())
                }
                is Cycle -> intent.putExtra(EXTRA_CYCLE_ID, link.cycleId)
                is Combination -> {
                    intent.putExtra(EXTRA_COMBINATION_ID, link.combinationId)
                    intent.putExtra(EXTRA_AT, link.at.toString())
                }
                Home -> intent.putExtra(EXTRA_HOME, true)
            }
        }

        fun from(intent: Intent?): DeepLink? {
            intent ?: return null
            intent.getStringExtra(EXTRA_CYCLE_ID)?.let { return Cycle(it) }
            if (intent.getBooleanExtra(EXTRA_HOME, false)) return Home
            val at = intent.getStringExtra(EXTRA_AT)?.let { runCatching { LocalDateTime.parse(it) }.getOrNull() } ?: return null
            intent.getStringExtra(EXTRA_COMBINATION_ID)?.let { return Combination(it, at) }
            val phaseId = intent.getStringExtra(EXTRA_PHASE_ID) ?: return null
            return Search(phaseId, at)
        }
    }
}
