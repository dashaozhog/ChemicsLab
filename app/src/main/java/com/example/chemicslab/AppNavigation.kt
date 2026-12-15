package com.example.chemicslab.navigation

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.chemicslab.App
import com.example.chemicslab.presentation.add.AddExperimentRoute
import com.example.chemicslab.presentation.auth.AuthRoute
import com.example.chemicslab.presentation.details.ExperimentDetailRoute
import com.example.chemicslab.presentation.journal.AttemptDetailRoute
import com.example.chemicslab.presentation.journal.JournalRoute
import com.example.chemicslab.presentation.list.CatalogRoute
import com.example.chemicslab.presentation.simulation.SimulationRoute
import com.example.chemicslab.ui.*
import kotlinx.coroutines.launch

private data class TopLevelTab(val route: String, val label: String, val icon: ImageVector)

private val mainTabs = listOf(
    TopLevelTab(Routes.CATALOG, "Experiments", Icons.Default.Home),
    TopLevelTab(Routes.JOURNAL, "Journal", Icons.AutoMirrored.Filled.List),
    TopLevelTab(Routes.SETTINGS, "Settings", Icons.Default.Settings),
)

@Composable
fun AppNavigation() {
    val navController = rememberNavController()
    val container = (LocalContext.current.applicationContext as App).container
    val scope = rememberCoroutineScope()
    val currentUser by container.observeCurrentUser().collectAsStateWithLifecycle(initialValue = null)

    val currentRoute = navController.currentBackStackEntryAsState().value?.destination?.route
    val showBottomBar = currentRoute in Routes.topLevel

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        bottomBar = {
            if (showBottomBar) {
                NavigationBar {
                    mainTabs.forEach { tab ->
                        NavigationBarItem(
                            selected = currentRoute == tab.route,
                            onClick = { navController.navigateToTab(tab.route) },
                            icon = { Icon(tab.icon, contentDescription = tab.label) },
                            label = { Text(tab.label) }
                        )
                    }
                }
            }
        }
    ) { outerPadding ->
        NavHost(
            navController = navController,
            startDestination = Routes.ONBOARDING,
            modifier = Modifier.padding(bottom = outerPadding.calculateBottomPadding())
        ) {
            composable(Routes.ONBOARDING) {
                OnboardingScreen(
                    onStart = {
                        navController.navigate(Routes.CATALOG) {
                            popUpTo(Routes.ONBOARDING) { inclusive = true }
                        }
                    },
                    onSignIn = { navController.navigate(Routes.AUTH) },
                )
            }

            composable(Routes.AUTH) {
                AuthRoute(
                    onAuthenticated = {
                        if (!navController.popBackStack()) {
                            navController.navigate(Routes.CATALOG) {
                                popUpTo(Routes.ONBOARDING) { inclusive = true }
                            }
                        }
                    },
                    onNavigateBack = { navController.popBackStack() },
                )
            }

            // ----- Experiments tab (unified permissions: every account can create/delete/run) -----
            composable(Routes.CATALOG) {
                CatalogRoute(
                    isTeacherMode = true,
                    onItemClick = { id -> navController.navigate(Routes.detail(id)) },
                    onAddClick = { navController.navigate(Routes.ADD) }
                )
            }
            composable(Routes.ADD) {
                AddExperimentRoute(
                    onSaved = { navController.popBackStack() },
                    onNavigateBack = { navController.popBackStack() }
                )
            }
            composable(
                route = Routes.DETAIL,
                arguments = listOf(navArgument("id") { type = NavType.IntType })
            ) {
                ExperimentDetailRoute(
                    isTeacherMode = true,
                    onNavigateBack = { navController.popBackStack() },
                    onStartSetup = { experimentId -> navController.navigate(Routes.setup(experimentId)) }
                )
            }
            composable(
                route = Routes.SETUP,
                arguments = listOf(navArgument("id") { type = NavType.IntType })
            ) { backStackEntry ->
                val id = backStackEntry.arguments?.getInt("id") ?: 0
                SetupScreen(
                    experimentId = id,
                    onRun = { navController.navigate(Routes.simulation(id)) },
                    onBack = { navController.popBackStack() }
                )
            }
            composable(
                route = Routes.SIMULATION,
                arguments = listOf(
                    navArgument("id") { type = NavType.IntType },
                    navArgument("taskId") {
                        type = NavType.StringType
                        nullable = true
                        defaultValue = null
                    },
                )
            ) {
                SimulationRoute(
                    onNavigateToAttempt = { attemptId ->
                        navController.navigate(Routes.attempt(attemptId)) {
                            popUpTo(Routes.CATALOG)
                        }
                    },
                    onNavigateBack = { navController.popBackStack() }
                )
            }

            // ----- Journal tab (Dynamic Class tabs + Completed tab) -----
            composable(Routes.JOURNAL) {
                JournalRoute(
                    onAttemptClick = { id -> navController.navigate(Routes.attempt(id)) },
                    onLaunchTask = { expId, taskId ->
                        navController.navigate(Routes.simulation(expId, taskId))
                    },
                    onOpenAuth = { navController.navigate(Routes.AUTH) },
                )
            }

            // ----- Shared Attempt Detail -----
            composable(
                route = Routes.ATTEMPT,
                arguments = listOf(navArgument("id") { type = NavType.IntType })
            ) { backStackEntry ->
                val id = backStackEntry.arguments?.getInt("id") ?: 0
                AttemptDetailRoute(
                    attemptId = id,
                    onRepeat = { experimentId -> navController.navigate(Routes.setup(experimentId)) },
                    onBack = { navController.popBackStack() }
                )
            }

            // ----- Settings tab (Account + About) -----
            composable(Routes.SETTINGS) {
                SettingsScreen(
                    currentUsername = currentUser?.username,
                    onOpenAuth = { navController.navigate(Routes.AUTH) },
                    onLogout = { scope.launch { container.logoutUser() } },
                    onOpenAbout = { navController.navigate(Routes.ABOUT) }
                )
            }
            composable(Routes.ABOUT) { AboutScreen(onBack = { navController.popBackStack() }) }
        }
    }
}

/** Standard bottom-bar navigation: one copy of each tab, state of each tab is preserved. */
private fun NavController.navigateToTab(route: String) {
    navigate(route) {
        popUpTo(Routes.CATALOG) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}
