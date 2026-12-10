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

/** Search. [phaseId] null = start with the first phase. [at] = ISO local date-time to search at, null = now. */
@Serializable
data class SearchRoute(val phaseId: String? = null, val at: String? = null)

/** Combination form. [combinationId] null = new combination. */
@Serializable
data class CombinationFormRoute(val combinationId: String? = null)

/** Windows of a combination. [at] = ISO local date-time (from a notification), null = now. */
@Serializable
data class CombinationRoute(val combinationId: String, val at: String? = null)
