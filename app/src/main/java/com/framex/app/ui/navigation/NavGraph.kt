package com.framex.app.ui.navigation

import com.framex.app.ui.screens.sessiondetail.SessionDetailViewModel
import com.framex.app.ui.screens.sessiondetail.SessionDetailRoute
import androidx.navigation.navArgument
import androidx.navigation.NavType
import com.framex.app.ui.screens.sessionhistory.SessionHistoryRoute
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.framex.app.i18n.AppLanguage
import com.framex.app.ui.screens.about.AboutRoute
import com.framex.app.ui.screens.appearance.AppearanceRoute
import com.framex.app.ui.screens.dashboard.DashboardRoute
import com.framex.app.ui.screens.onboarding.OnboardingRoute
import com.framex.app.ui.screens.overlay.OverlayCustomizationRoute
import com.framex.app.ui.screens.permissions.PermissionsRoute
import com.framex.app.ui.screens.splash.SplashRoute
import com.framex.app.ui.screens.sessionlogs.SessionLogsRoute
import com.framex.app.ui.screens.thermal.ThermalDiagnosticsRoute
import com.framex.app.ui.screens.performance.PerformanceRoute

sealed class Screen(val route: String) {
    object Splash : Screen("splash")
    object Onboarding : Screen("onboarding")
    object Dashboard : Screen("dashboard")
    object Appearance : Screen("appearance")
    object OverlayCustomization : Screen("overlay_customization")
    object Permissions : Screen("permissions")
    object About : Screen("about")
    object AboutInfo : Screen("about_info")
    object Performance : Screen("performance")
    object ThermalDiagnostics : Screen("thermal_diagnostics")
    object SessionLogs : Screen("session_logs")
    object HardwareTuning : Screen("hardware_tuning")
    object SessionHistory : Screen("session_history")
    object SessionDetail : Screen("session_detail/{${SessionDetailViewModel.ARG_SESSION}}") {
        fun route(startedAtMs: Long) = "session_detail/$startedAtMs"
    }
}

@Composable
fun FrameXNavGraph(
    navController: NavHostController = rememberNavController(),
    startDestination: String = Screen.Splash.route
) {
    val resumedFromLocaleSwitch = remember { AppLanguage.consumeSwitchingLocale() }
    val resolvedStart = if (resumedFromLocaleSwitch) Screen.Dashboard.route else startDestination

    LaunchedEffect(resumedFromLocaleSwitch) {
        if (resumedFromLocaleSwitch) {
            navController.navigate(Screen.About.route)
        }
    }

    NavHost(
        navController = navController,
        startDestination = resolvedStart
    ) {
        composable(Screen.Splash.route) {
            SplashRoute(
                onNavigateToOnboarding = { navController.navigate(Screen.Onboarding.route) { popUpTo(0) } },
                onNavigateToDashboard = { navController.navigate(Screen.Dashboard.route) { popUpTo(0) } }
            )
        }
        composable(Screen.Onboarding.route) {
            OnboardingRoute(
                onFinishOnboarding = { navController.navigate(Screen.Dashboard.route) { popUpTo(0) } }
            )
        }
        composable(Screen.Dashboard.route) {
            DashboardRoute(
                onNavigateToAppearance = { navController.navigate(Screen.Appearance.route) },
                onNavigateToOverlayCustomization = { navController.navigate(Screen.OverlayCustomization.route) },
                onNavigateToPermissions = { navController.navigate(Screen.Permissions.route) },
                onNavigateToAbout = { navController.navigate(Screen.About.route) },
                onNavigateToPerformance = { navController.navigate(Screen.Performance.route) },
                onNavigateToThermalDiagnostics = { navController.navigate(Screen.ThermalDiagnostics.route) },
                onNavigateToSessionLogs = { navController.navigate(Screen.SessionLogs.route) },
                onNavigateToHardwareTuning = { navController.navigate(Screen.HardwareTuning.route) },
                onNavigateToSessionHistory = { navController.navigate(Screen.SessionHistory.route) },
                onOpenSession = { navController.navigate(Screen.SessionDetail.route(it)) }
            )
        }
        composable(Screen.Appearance.route) {
            AppearanceRoute(onNavigateBack = { navController.safePopBackStack() })
        }
        composable(Screen.OverlayCustomization.route) {
            OverlayCustomizationRoute(onNavigateBack = { navController.safePopBackStack() })
        }
        composable(Screen.Permissions.route) {
            PermissionsRoute(onNavigateBack = { navController.safePopBackStack() })
        }
        composable(Screen.About.route) {
            AboutRoute(
                onNavigateBack = { navController.safePopBackStack() },
                onOpenAbout = { navController.navigate(Screen.AboutInfo.route) }
            )
        }
        composable(Screen.AboutInfo.route) {
            AboutRoute(onNavigateBack = { navController.safePopBackStack() })
        }
        composable(Screen.Performance.route) {
            PerformanceRoute(
                onNavigateBack = { navController.safePopBackStack() },
                onNavigateToPermissions = { navController.navigate(Screen.Permissions.route) }
            )
        }
        composable(Screen.ThermalDiagnostics.route) {
            ThermalDiagnosticsRoute(onNavigateBack = { navController.safePopBackStack() })
        }
        composable(Screen.SessionLogs.route) {
            SessionLogsRoute(onNavigateBack = { navController.safePopBackStack() })
        }
        composable(Screen.SessionHistory.route) {
            SessionHistoryRoute(
                onNavigateBack = { navController.safePopBackStack() },
                onOpenSession = { navController.navigate(Screen.SessionDetail.route(it)) }
            )
        }
        composable(
            route = Screen.SessionDetail.route,
            arguments = listOf(navArgument(SessionDetailViewModel.ARG_SESSION) { type = NavType.LongType })
        ) {
            SessionDetailRoute(onNavigateBack = { navController.safePopBackStack() })
        }
        composable(Screen.HardwareTuning.route) {
            com.framex.app.ui.screens.hardware.HardwareTuningScreen(onNavigateBack = { navController.safePopBackStack() })
        }
    }
}

private fun NavHostController.safePopBackStack() {
    if (previousBackStackEntry != null) {
        popBackStack()
    }
}
