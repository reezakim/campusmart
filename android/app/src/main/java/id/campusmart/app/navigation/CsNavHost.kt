package id.campusmart.app.navigation

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Directions
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import id.campusmart.app.R
import id.campusmart.app.feature.auth.LoginRoute
import id.campusmart.app.feature.home.HomeRoute
import id.campusmart.app.feature.onboarding.OnboardingRoute
import id.campusmart.app.feature.route.RouteRoute
import id.campusmart.app.feature.routine.RoutineRoute
import id.campusmart.app.feature.schedule.ScheduleRoute
import id.campusmart.app.feature.settings.AlarmHelpScreen
import id.campusmart.app.feature.settings.SettingsRoute
import id.campusmart.app.feature.trial.CommuteTrialRoute
import id.campusmart.app.feature.trial.MorningTrialRoute

private data class Tab(val route: String, val labelRes: Int, val icon: ImageVector)

private val tabs = listOf(
    Tab("home", R.string.tab_today, Icons.Rounded.WbSunny),
    Tab("schedule", R.string.tab_schedule, Icons.Rounded.CalendarMonth),
    Tab("route", R.string.tab_route, Icons.Rounded.Directions),
    Tab("routine", R.string.tab_routine, Icons.Rounded.Today),
    Tab("settings", R.string.tab_me, Icons.Rounded.Person),
)

@Composable
fun CsNavHost(startDestination: String) {
    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route
    val showBar = currentRoute in tabs.map { it.route }

    Scaffold(
        bottomBar = {
            if (showBar) {
                NavigationBar {
                    tabs.forEach { tab ->
                        NavigationBarItem(
                            selected = currentRoute == tab.route,
                            onClick = { navController.navigateToTab(tab.route) },
                            icon = { Icon(tab.icon, contentDescription = stringResource(tab.labelRes)) },
                            label = { Text(stringResource(tab.labelRes)) },
                        )
                    }
                }
            }
        },
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = startDestination,
            modifier = Modifier.padding(padding),
        ) {
            composable("login") {
                LoginRoute { step ->
                    val target = if (step == "done") "home" else "onboarding/$step"
                    navController.navigate(target) {
                        popUpTo("login") { inclusive = true }
                    }
                }
            }
            composable("onboarding/{step}") { entry ->
                val step = entry.arguments?.getString("step") ?: "profile"
                OnboardingRoute(
                    step = step,
                    onFinished = {
                        navController.navigate("home") { popUpTo(0) }
                    },
                    onStepChanged = { next ->
                        navController.navigate("onboarding/$next") {
                            popUpTo("onboarding/{step}") { inclusive = true }
                        }
                    },
                )
            }
            composable("home") {
                HomeRoute(
                    onOpenMorningTrial = { navController.navigate("trial/morning") },
                    onOpenCommuteTrial = { navController.navigate("trial/commute") },
                    onOpenSchedule = { navController.navigateToTab("schedule") },
                    onOpenRoute = { navController.navigateToTab("route") },
                    onOpenAlarmHelp = { navController.navigate("alarm-help") },
                )
            }
            composable("schedule") {
                ScheduleRoute()
            }
            composable("route") {
                RouteRoute(
                    onOpenSettings = { navController.navigateToTab("settings") },
                )
            }
            composable("routine") {
                RoutineRoute(
                    onOpenMorningTrial = { navController.navigate("trial/morning") },
                )
            }
            composable("settings") {
                SettingsRoute(
                    onLoggedOut = {
                        navController.navigate("login") { popUpTo(0) }
                    },
                    onAlarmHelp = { navController.navigate("alarm-help") },
                )
            }
            composable("trial/morning") {
                MorningTrialRoute(onBack = { navController.popBackStack() })
            }
            composable("trial/commute") {
                CommuteTrialRoute(onBack = { navController.popBackStack() })
            }
            composable("alarm-help") {
                AlarmHelpScreen()
            }
        }
    }
}

private fun NavHostController.navigateToTab(route: String) {
    navigate(route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}
