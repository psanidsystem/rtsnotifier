package com.psacebu.rtsnotify.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavType
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.psacebu.rtsnotify.ui.AppViewModel
import com.psacebu.rtsnotify.ui.screens.ClientDetailScreen
import com.psacebu.rtsnotify.ui.screens.ClientListScreen
import com.psacebu.rtsnotify.ui.screens.DashboardScreen
import com.psacebu.rtsnotify.ui.screens.DialerScreen
import com.psacebu.rtsnotify.ui.screens.ImportScreen
import com.psacebu.rtsnotify.ui.screens.ReportingScreen

@Composable
fun AppNavGraph(
    navController: NavHostController,
    viewModel: AppViewModel,
    modifier: Modifier = Modifier,
) {
    val navigateBackOrDashboard: () -> Unit = {
        if (!navController.popBackStack()) {
            navController.navigate(AppDestinations.Dashboard.route) {
                popUpTo(navController.graph.startDestinationId) {
                    inclusive = false
                }
                launchSingleTop = true
            }
        }
    }
    val navigateToClientDetail: (Long) -> Unit = { clientId ->
        navController.navigate(AppDestinations.ClientDetail.createRoute(clientId)) {
            launchSingleTop = true
        }
    }
    val navigateToDialer: (Long) -> Unit = { clientId ->
        navController.navigate(AppDestinations.Dialer.createRoute(clientId)) {
            launchSingleTop = true
        }
    }
    val navigateBackFromClientDetail: () -> Unit = {
        when (navController.previousBackStackEntry?.destination?.route) {
            AppDestinations.Clients.route,
            AppDestinations.Dialer.route -> navController.popBackStack()
            else -> {
                if (!navController.popBackStack(AppDestinations.Clients.route, false)) {
                    navController.navigate(AppDestinations.Clients.route) {
                        launchSingleTop = true
                    }
                }
            }
        }
    }

    NavHost(
        navController = navController,
        startDestination = AppDestinations.Dashboard.route,
        modifier = modifier,
    ) {
        composable(AppDestinations.Dashboard.route) {
            val clients = viewModel.clients.collectAsStateWithLifecycle()
            val chromeState = viewModel.chromeState.collectAsStateWithLifecycle()
            DashboardScreen(
                clientsState = clients,
                chromeState = chromeState,
                onStartCalling = { callerProfile ->
                    viewModel.updateActiveCaller(callerProfile)
                    navController.navigate(AppDestinations.Clients.route) {
                        launchSingleTop = true
                    }
                },
            )
        }
        composable(AppDestinations.Import.route) {
            ImportScreen(viewModel = viewModel)
        }
        composable(AppDestinations.Clients.route) {
            ClientListScreen(
                viewModel = viewModel,
                onOpenClient = navigateToClientDetail,
                onOpenDialer = navigateToDialer,
            )
        }
        composable(AppDestinations.Reports.route) {
            ReportingScreen(viewModel = viewModel)
        }
        composable(
            route = AppDestinations.Dialer.route,
            arguments = listOf(navArgument("clientId") { type = NavType.LongType }),
        ) { backStackEntry ->
            val clientId = backStackEntry.arguments?.getLong("clientId") ?: return@composable
            DialerScreen(
                viewModel = viewModel,
                clientId = clientId,
                onBack = navigateBackOrDashboard,
                onOpenClient = { selectedClientId ->
                    val previousEntry = navController.previousBackStackEntry
                    val previousRoute = previousEntry?.destination?.route
                    val previousClientId = previousEntry?.arguments?.getLong("clientId")
                    if (
                        previousRoute == AppDestinations.ClientDetail.route &&
                        previousClientId == selectedClientId
                    ) {
                        navController.popBackStack()
                    } else {
                        navigateToClientDetail(selectedClientId)
                    }
                },
            )
        }
        composable(
            route = AppDestinations.ClientDetail.route,
            arguments = listOf(navArgument("clientId") { type = NavType.LongType }),
        ) { backStackEntry ->
            val clientId = backStackEntry.arguments?.getLong("clientId") ?: return@composable
            ClientDetailScreen(
                viewModel = viewModel,
                clientId = clientId,
                onOpenDialer = navigateToDialer,
                onBack = navigateBackFromClientDetail,
            )
        }
    }
}
