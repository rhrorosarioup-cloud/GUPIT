package com.group5.gupit.ui.navigation

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.group5.gupit.ui.screens.HomeScreen
import com.group5.gupit.ui.screens.SavedScreen
import com.group5.gupit.ui.screens.ScanScreen
import com.group5.gupit.ui.theme.GupitBorder
import com.group5.gupit.ui.theme.GupitMutedText
import com.group5.gupit.ui.theme.GupitSurface
import com.group5.gupit.ui.theme.GupitSurfaceVariant
import com.group5.gupit.ui.theme.GupitWhite
import kotlinx.coroutines.launch

/**
 * Root navigation shell hosting the monochrome bottom bar, Snackbar host, and screen routes.
 */
@Composable
fun GupitApp(
    modifier: Modifier = Modifier,
    navController: NavHostController = rememberNavController()
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = {
            SnackbarHost(hostState = snackbarHostState) { data ->
                Snackbar(
                    snackbarData = data,
                    containerColor = GupitSurfaceVariant,
                    contentColor = GupitWhite,
                    shape = RoundedCornerShape(12.dp)
                )
            }
        },
        bottomBar = {
            GupitBottomBar(
                isSelected = { destination ->
                    currentDestination?.hierarchy?.any { it.route == destination.route } == true
                },
                onSelect = { destination ->
                    navController.navigateToDestination(destination)
                }
            )
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = GupitDestination.Home.route,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            composable(GupitDestination.Home.route) {
                HomeScreen(
                    onStartScan = {
                        navController.navigateToDestination(GupitDestination.Scan)
                    }
                )
            }
            composable(GupitDestination.Scan.route) {
                ScanScreen(
                    onPhotoConfirmed = {
                        coroutineScope.launch {
                            snackbarHostState.currentSnackbarData?.dismiss()
                            snackbarHostState.showSnackbar(
                                message = "Photo captured locally — style analysis coming next.",
                                duration = SnackbarDuration.Short
                            )
                        }
                    }
                )
            }
            composable(GupitDestination.Saved.route) {
                SavedScreen()
            }
        }
    }
}

@Composable
private fun GupitBottomBar(
    isSelected: (GupitDestination) -> Boolean,
    onSelect: (GupitDestination) -> Unit
) {
    Column {
        HorizontalDivider(thickness = 1.dp, color = GupitBorder)
        NavigationBar(
            containerColor = GupitSurface,
            tonalElevation = 0.dp
        ) {
            GupitDestination.entries.forEach { destination ->
                val selected = isSelected(destination)
                NavigationBarItem(
                    selected = selected,
                    onClick = { onSelect(destination) },
                    icon = {
                        Icon(
                            imageVector = destination.icon,
                            contentDescription = destination.label
                        )
                    },
                    label = {
                        Text(
                            text = destination.label,
                            style = MaterialTheme.typography.labelMedium
                        )
                    },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = GupitWhite,
                        selectedTextColor = GupitWhite,
                        indicatorColor = GupitSurfaceVariant,
                        unselectedIconColor = GupitMutedText,
                        unselectedTextColor = GupitMutedText
                    )
                )
            }
        }
    }
}

private fun NavHostController.navigateToDestination(destination: GupitDestination) {
    navigate(destination.route) {
        popUpTo(graph.findStartDestination().id) {
            saveState = true
        }
        launchSingleTop = true
        restoreState = true
    }
}
