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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.dp
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.group5.gupit.data.AnalyzeResponse
import com.group5.gupit.data.GupitApiException
import com.group5.gupit.data.HairstyleDetails
import com.group5.gupit.data.HairstyleRecommendation
import com.group5.gupit.data.ImagePayloadEncoder
import com.group5.gupit.data.SavedHairstyle
import com.group5.gupit.data.SupabaseApiClient
import com.group5.gupit.data.SupabaseSessionStore
import com.group5.gupit.ui.screens.HomeScreen
import com.group5.gupit.ui.screens.ResultsScreen
import com.group5.gupit.ui.screens.SavedScreen
import com.group5.gupit.ui.screens.ScanScreen
import com.group5.gupit.ui.theme.GupitBorder
import com.group5.gupit.ui.theme.GupitMutedText
import com.group5.gupit.ui.theme.GupitSurface
import com.group5.gupit.ui.theme.GupitSurfaceVariant
import com.group5.gupit.ui.theme.GupitWhite
import java.io.File
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.launch

/**
 * Root navigation shell hosting the monochrome bottom bar, Snackbar host, and screen routes.
 */
@Composable
fun GupitApp(
    modifier: Modifier = Modifier,
    navController: NavHostController = rememberNavController()
) {
    val context = LocalContext.current
    val isInspectionMode = LocalInspectionMode.current
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val currentRoute = currentDestination?.route

    val apiClient = remember(context, isInspectionMode) {
        if (isInspectionMode) {
            null
        } else {
            val sessionStore = SupabaseSessionStore(context.applicationContext)
            SupabaseApiClient(sessionStore = sessionStore)
        }
    }

    var latestAnalyzeResponse by remember { mutableStateOf<AnalyzeResponse?>(null) }
    var isAnalyzing by remember { mutableStateOf(false) }
    var analysisError by remember { mutableStateOf<String?>(null) }
    var isAnalysisErrorRetryable by remember { mutableStateOf(false) }
    var scanResetToken by remember { mutableIntStateOf(0) }

    var savedHairstyles by remember { mutableStateOf<List<SavedHairstyle>>(emptyList()) }
    var isSavedLoading by remember { mutableStateOf(false) }
    var savedErrorMessage by remember { mutableStateOf<String?>(null) }
    var hasLoadedSavedOnce by remember { mutableStateOf(false) }
    var savingHairstyleIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var deletingSavedIds by remember { mutableStateOf<Set<String>>(emptySet()) }

    fun showTransientMessage(message: String) {
        coroutineScope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(
                message = message,
                duration = SnackbarDuration.Short
            )
        }
    }

    fun refreshSavedHairstyles() {
        val client = apiClient ?: return
        if (isSavedLoading) return
        isSavedLoading = true
        savedErrorMessage = null
        coroutineScope.launch {
            try {
                savedHairstyles = client.fetchSavedHairstyles()
                hasLoadedSavedOnce = true
            } catch (e: CancellationException) {
                throw e
            } catch (e: GupitApiException) {
                savedErrorMessage = e.userMessage
            } catch (_: Exception) {
                savedErrorMessage = "Could not load saved hairstyles. Please try again."
            } finally {
                isSavedLoading = false
            }
        }
    }

    fun analyzePhoto(photoFile: File) {
        val client = apiClient ?: return
        if (isAnalyzing) return
        isAnalyzing = true
        analysisError = null
        isAnalysisErrorRetryable = false

        coroutineScope.launch {
            try {
                val base64 = ImagePayloadEncoder.encode(photoFile)
                val response = client.analyzeFace(base64)
                latestAnalyzeResponse = response
                photoFile.delete()
                scanResetToken += 1
                isAnalyzing = false

                if (!hasLoadedSavedOnce && !isSavedLoading) {
                    launch {
                        runCatching { client.fetchSavedHairstyles() }
                            .onSuccess { fetched ->
                                savedHairstyles = fetched
                                hasLoadedSavedOnce = true
                                savedErrorMessage = null
                            }
                    }
                }

                navController.navigate(GupitDestination.RESULTS_ROUTE) {
                    launchSingleTop = true
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: GupitApiException) {
                isAnalyzing = false
                analysisError = e.userMessage
                isAnalysisErrorRetryable = e.retryable
            } catch (_: Exception) {
                isAnalyzing = false
                analysisError = "Something went wrong while analyzing your photo. Please try again."
                isAnalysisErrorRetryable = true
            }
        }
    }

    fun saveRecommendedHairstyle(recommendation: HairstyleRecommendation) {
        val client = apiClient ?: return
        if (savingHairstyleIds.contains(recommendation.id)) return
        if (savedHairstyles.any { it.hairstyleId == recommendation.id }) return

        savingHairstyleIds = savingHairstyleIds + recommendation.id
        coroutineScope.launch {
            try {
                val saved = client.saveHairstyle(
                    hairstyleId = recommendation.id,
                    barberNotes = recommendation.barberNotes
                )
                val hydrated = if (saved.hairstyle != null) {
                    saved
                } else {
                    saved.copy(
                        hairstyle = HairstyleDetails(
                            id = recommendation.id,
                            name = recommendation.name,
                            length = recommendation.length,
                            maintenance = recommendation.maintenance,
                            description = recommendation.description,
                            stylingTips = recommendation.stylingTips
                        )
                    )
                }
                savedHairstyles = listOf(hydrated) + savedHairstyles.filterNot { it.id == hydrated.id }
                hasLoadedSavedOnce = true
                savedErrorMessage = null
                showTransientMessage("Saved ${recommendation.name}.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: GupitApiException) {
                showTransientMessage(e.userMessage)
            } catch (_: Exception) {
                showTransientMessage("Could not save hairstyle. Please try again.")
            } finally {
                savingHairstyleIds = savingHairstyleIds - recommendation.id
            }
        }
    }

    fun deleteSavedHairstyle(savedRowId: String) {
        val client = apiClient ?: return
        if (deletingSavedIds.contains(savedRowId)) return

        deletingSavedIds = deletingSavedIds + savedRowId
        coroutineScope.launch {
            try {
                client.deleteSavedHairstyle(savedRowId)
                savedHairstyles = savedHairstyles.filterNot { it.id == savedRowId }
                showTransientMessage("Removed from saved styles.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: GupitApiException) {
                showTransientMessage(e.userMessage)
            } catch (_: Exception) {
                showTransientMessage("Could not remove saved hairstyle. Please try again.")
            } finally {
                deletingSavedIds = deletingSavedIds - savedRowId
            }
        }
    }

    LaunchedEffect(currentRoute, isInspectionMode) {
        if (!isInspectionMode &&
            currentRoute == GupitDestination.Saved.route &&
            !hasLoadedSavedOnce &&
            !isSavedLoading
        ) {
            refreshSavedHairstyles()
        }
    }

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
                    isAnalyzing = isAnalyzing,
                    analysisError = analysisError,
                    isAnalysisErrorRetryable = isAnalysisErrorRetryable,
                    onDismissAnalysisError = {
                        analysisError = null
                        isAnalysisErrorRetryable = false
                    },
                    onPhotoConfirmed = { photoFile ->
                        analyzePhoto(photoFile)
                    },
                    scanResetToken = scanResetToken
                )
            }
            composable(GupitDestination.RESULTS_ROUTE) {
                ResultsScreen(
                    analyzeResponse = latestAnalyzeResponse,
                    savedHairstyleIds = savedHairstyles.mapTo(mutableSetOf()) { it.hairstyleId },
                    savingHairstyleIds = savingHairstyleIds,
                    onBack = {
                        navController.popBackStack()
                    },
                    onNewScan = {
                        analysisError = null
                        isAnalysisErrorRetryable = false
                        scanResetToken += 1
                        navController.navigateToDestination(GupitDestination.Scan)
                    },
                    onSaveHairstyle = { recommendation ->
                        saveRecommendedHairstyle(recommendation)
                    }
                )
            }
            composable(GupitDestination.Saved.route) {
                SavedScreen(
                    savedHairstyles = savedHairstyles,
                    isLoading = isSavedLoading,
                    errorMessage = savedErrorMessage,
                    deletingIds = deletingSavedIds,
                    onRefresh = {
                        refreshSavedHairstyles()
                    },
                    onDelete = { savedRowId ->
                        deleteSavedHairstyle(savedRowId)
                    },
                    onStartScan = {
                        navController.navigateToDestination(GupitDestination.Scan)
                    }
                )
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
