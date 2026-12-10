package pl.syzygy.ui.navigation

import kotlinx.serialization.Serializable

/** Type-safe navigation routes. */
@Serializable
data object CyclesRoute

@Serializable
data object PhasesRoute

@Serializable
data object SettingsRoute

/** Cycle form. [cycleId] null = new cycle. */
@Serializable
data class CycleFormRoute(val cycleId: String? = null)

@Serializable
data class CycleDetailsRoute(val cycleId: String)

/** Search. [phaseId] null = start with the first phase. */
@Serializable
data class SearchRoute(val phaseId: String? = null)
