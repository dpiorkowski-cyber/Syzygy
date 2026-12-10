package pl.syzygy.ui.navigation

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import pl.syzygy.R
import pl.syzygy.ui.combinations.CombinationFormScreen
import pl.syzygy.ui.combinations.CombinationWindowsScreen
import pl.syzygy.ui.cycleform.CycleFormScreen
import pl.syzygy.ui.cycles.CyclesScreen
import pl.syzygy.ui.details.CycleDetailsScreen
import pl.syzygy.ui.permissions.PermissionGate
import pl.syzygy.ui.phases.PhasesScreen
import pl.syzygy.ui.search.SearchScreen
import pl.syzygy.ui.settings.SettingsScreen

private enum class TopLevelTab(
    val route: Any,
    @StringRes val label: Int,
    @DrawableRes val icon: Int,
) {
    CYCLES(CyclesRoute, R.string.tab_cycles, R.drawable.ic_cycles),
    PHASES(PhasesRoute, R.string.tab_phases, R.drawable.ic_phases),
}

private fun NavDestination?.isTopLevel(): Boolean =
    this != null && TopLevelTab.entries.any { hasRoute(it.route::class) }

/**
 * App shell. The Cycles and Phases tabs share a top bar (with Settings) and the bottom bar.
 * Other screens (form, settings) are full screens with their own top bar.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SyzygyNavHost(deepLink: DeepLink? = null, onDeepLinkOpened: () -> Unit = {}) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val destination = backStackEntry?.destination
    val topLevel = destination.isTopLevel()

    LaunchedEffect(deepLink) {
        when (deepLink) {
            null -> return@LaunchedEffect
            is DeepLink.Search -> navController.navigate(SearchRoute(deepLink.phaseId, deepLink.at.toString()))
            is DeepLink.Cycle -> navController.navigate(CycleDetailsRoute(deepLink.cycleId))
            is DeepLink.Combination -> navController.navigate(CombinationRoute(deepLink.combinationId, deepLink.at.toString()))
            DeepLink.Home -> navController.popBackStack(CyclesRoute, inclusive = false)
        }
        onDeepLinkOpened()
    }

    PermissionGate()

    Scaffold(
        // Full screens handle their own insets.
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            if (topLevel) {
                TopAppBar(
                    title = { Text(stringResource(R.string.app_name)) },
                    actions = {
                        IconButton(onClick = { navController.navigate(SearchRoute()) { launchSingleTop = true } }) {
                            Icon(painterResource(R.drawable.ic_search), stringResource(R.string.action_search))
                        }
                        IconButton(onClick = { navController.navigate(SettingsRoute) { launchSingleTop = true } }) {
                            Icon(painterResource(R.drawable.ic_settings), stringResource(R.string.title_settings))
                        }
                    },
                )
            }
        },
        bottomBar = {
            if (topLevel) {
                NavigationBar {
                    TopLevelTab.entries.forEach { tab ->
                        NavigationBarItem(
                            selected = destination?.hasRoute(tab.route::class) == true,
                            onClick = {
                                navController.navigate(tab.route) {
                                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(painterResource(tab.icon), contentDescription = null) },
                            label = { Text(stringResource(tab.label)) },
                        )
                    }
                }
            }
        },
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = CyclesRoute,
            modifier = Modifier.padding(padding),
        ) {
            composable<CyclesRoute> {
                CyclesScreen(
                    onAddCycle = { navController.navigate(CycleFormRoute()) },
                    onOpenCycle = { id -> navController.navigate(CycleDetailsRoute(id)) },
                    onOpenOverlap = { phaseId -> navController.navigate(SearchRoute(phaseId)) },
                )
            }
            composable<SearchRoute> {
                SearchScreen(
                    onBack = { navController.popBackStack() },
                    onOpenCycle = { id -> navController.navigate(CycleDetailsRoute(id)) },
                )
            }
            composable<CycleDetailsRoute> {
                CycleDetailsScreen(
                    onBack = { navController.popBackStack() },
                    onEdit = { id -> navController.navigate(CycleFormRoute(id)) },
                )
            }
            composable<PhasesRoute> {
                PhasesScreen(
                    onSearchPhase = { phaseId -> navController.navigate(SearchRoute(phaseId)) },
                    onOpenCombination = { id -> navController.navigate(CombinationRoute(id)) },
                    onAddCombination = { navController.navigate(CombinationFormRoute()) },
                )
            }
            composable<CombinationRoute> {
                CombinationWindowsScreen(
                    onBack = { navController.popBackStack() },
                    onEdit = { id -> navController.navigate(CombinationFormRoute(id)) },
                )
            }
            composable<CombinationFormRoute> {
                CombinationFormScreen(
                    onDone = { navController.popBackStack() },
                    // The windows screen of a deleted combination would be empty: go back past it too.
                    onDeleted = { navController.popBackStack(PhasesRoute, inclusive = false) },
                )
            }
            composable<SettingsRoute> { SettingsScreen(onBack = { navController.popBackStack() }) }
            composable<CycleFormRoute> { CycleFormScreen(onDone = { navController.popBackStack() }) }
        }
    }
}
