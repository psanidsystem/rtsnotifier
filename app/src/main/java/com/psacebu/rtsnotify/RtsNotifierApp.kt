package com.psacebu.rtsnotify

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.psacebu.rtsnotify.telecom.CallSessionManager
import com.psacebu.rtsnotify.ui.AppViewModel
import com.psacebu.rtsnotify.ui.components.ActiveCallOverlay
import com.psacebu.rtsnotify.ui.navigation.AppDestinations
import com.psacebu.rtsnotify.ui.navigation.AppNavGraph
import com.psacebu.rtsnotify.ui.theme.PsaBlue
import com.psacebu.rtsnotify.ui.theme.PsaBlueContainer
import com.psacebu.rtsnotify.ui.theme.RtsNotifyTheme
import com.psacebu.rtsnotify.ui.theme.SurfaceTint
import com.psacebu.rtsnotify.util.SmsSendManager

@Composable
fun RtsNotifierApp(viewModel: AppViewModel) {
    val context = LocalContext.current
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val chromeState by viewModel.chromeState.collectAsStateWithLifecycle()
    val callUiState = CallSessionManager.uiState
    val latestSmsEvent by SmsSendManager.latestEvent.collectAsStateWithLifecycle(initialValue = null)
    var callOverlayExpanded by rememberSaveable { mutableStateOf(true) }
    val canOpenClients = chromeState.activeCaller?.isConfigured == true

    val bottomNavItems = listOf(
        AppDestinations.Dashboard,
        AppDestinations.Import,
        AppDestinations.Clients,
        AppDestinations.Reports,
    )
    val shouldShowBottomBar = bottomNavItems.any { destination ->
        currentDestination?.hierarchy?.any { it.route == destination.route } == true
    }

    LaunchedEffect(callUiState.hasActiveCall) {
        if (!callUiState.hasActiveCall) {
            callOverlayExpanded = true
        }
    }

    LaunchedEffect(canOpenClients, currentDestination?.route) {
        val isOnClients = currentDestination?.hierarchy?.any { it.route == AppDestinations.Clients.route } == true
        if (isOnClients && !canOpenClients) {
            navController.navigate(AppDestinations.Dashboard.route) {
                popUpTo(navController.graph.startDestinationId) {
                    inclusive = false
                }
                launchSingleTop = true
            }
        }
    }

    LaunchedEffect(latestSmsEvent?.id) {
        val latestEvent = latestSmsEvent ?: return@LaunchedEffect
        Toast.makeText(context, latestEvent.message, Toast.LENGTH_SHORT).show()
        SmsSendManager.consumeEvent(latestEvent.id)
    }

    RtsNotifyTheme {
        Surface(color = SurfaceTint) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        brush = Brush.verticalGradient(
                            colors = listOf(PsaBlueContainer.copy(alpha = 0.28f), SurfaceTint),
                        ),
                    ),
            ) {
                Scaffold(
                    containerColor = androidx.compose.ui.graphics.Color.Transparent,
                    bottomBar = {
                        if (shouldShowBottomBar) {
                            NavigationBar(
                                containerColor = androidx.compose.material3.MaterialTheme.colorScheme.surface.copy(alpha = 0.97f),
                            ) {
                                bottomNavItems.forEach { destination ->
                                    val selected = currentDestination?.hierarchy?.any { it.route == destination.route } == true
                                    val locked = destination == AppDestinations.Clients && !canOpenClients
                                    val contentAlpha = if (locked) 0.42f else 1f
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = {
                                            if (locked) {
                                                Toast.makeText(
                                                    context,
                                                    "Start Calling first, then enter the caller name and select the ID type.",
                                                    Toast.LENGTH_SHORT,
                                                ).show()
                                            } else if (currentDestination?.route != destination.route) {
                                                navController.navigate(destination.route) {
                                                    popUpTo(navController.graph.startDestinationId) {
                                                        inclusive = false
                                                    }
                                                    launchSingleTop = true
                                                }
                                            }
                                        },
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = PsaBlue,
                                            selectedTextColor = PsaBlue,
                                            indicatorColor = PsaBlueContainer.copy(alpha = 0.55f),
                                        ),
                                        icon = {
                                            Icon(
                                                imageVector = when (destination) {
                                                    AppDestinations.Dashboard -> Icons.Outlined.Dashboard
                                                    AppDestinations.Import -> Icons.Outlined.CloudUpload
                                                    AppDestinations.Clients -> Icons.Outlined.Groups
                                                    AppDestinations.Reports -> Icons.Outlined.Assessment
                                                    else -> Icons.Outlined.Dashboard
                                                },
                                                contentDescription = destination.label,
                                                modifier = Modifier.alpha(contentAlpha),
                                            )
                                        },
                                        label = { Text(destination.label, modifier = Modifier.alpha(contentAlpha)) },
                                    )
                                }
                            }
                        }
                    },
                ) { paddingValues ->
                    AppNavGraph(
                        navController = navController,
                        viewModel = viewModel,
                        modifier = Modifier.padding(paddingValues),
                    )
                }

                if (callUiState.hasActiveCall) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp),
                        contentAlignment = Alignment.BottomCenter,
                    ) {
                        ActiveCallOverlay(
                            uiState = callUiState,
                            expanded = callOverlayExpanded,
                            onToggleExpanded = { callOverlayExpanded = !callOverlayExpanded },
                            modifier = Modifier.padding(bottom = if (shouldShowBottomBar) 92.dp else 16.dp),
                        )
                    }
                }
            }
        }
    }
}
