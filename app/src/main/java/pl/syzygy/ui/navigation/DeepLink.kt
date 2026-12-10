package pl.syzygy.ui.navigation

import android.content.Context
import android.content.Intent
import pl.syzygy.MainActivity
import java.time.LocalDateTime

/** Where a tapped notification opens the app. */
sealed interface DeepLink {

    /** Overlap notification: search with this phase at this moment. */
    data class Search(val phaseId: String, val at: LocalDateTime) : DeepLink

    /** Phase entry notification: the cycle's details. */
    data class Cycle(val cycleId: String) : DeepLink

    companion object {
        private const val EXTRA_PHASE_ID = "pl.syzygy.extra.PHASE_ID"
        private const val EXTRA_AT = "pl.syzygy.extra.AT"
        private const val EXTRA_CYCLE_ID = "pl.syzygy.extra.CYCLE_ID"

        fun intent(context: Context, link: DeepLink): Intent =
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                when (link) {
                    is Search -> {
                        putExtra(EXTRA_PHASE_ID, link.phaseId)
                        putExtra(EXTRA_AT, link.at.toString())
                    }
                    is Cycle -> putExtra(EXTRA_CYCLE_ID, link.cycleId)
                }
            }

        fun from(intent: Intent?): DeepLink? {
            intent ?: return null
            intent.getStringExtra(EXTRA_CYCLE_ID)?.let { return Cycle(it) }
            val phaseId = intent.getStringExtra(EXTRA_PHASE_ID) ?: return null
            val at = intent.getStringExtra(EXTRA_AT)?.let { runCatching { LocalDateTime.parse(it) }.getOrNull() } ?: return null
            return Search(phaseId, at)
        }
    }
}
