package com.group5.gupit.ui.navigation

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.BackHandler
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
import com.group5.gupit.data.ProfileOverride
import com.group5.gupit.data.ProfileTrait
import com.group5.gupit.data.SavedHairstyle
import com.group5.gupit.data.ScanPreferences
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
import java.util.Locale
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Job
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
    var scanPreferences by remember { mutableStateOf(ScanPreferences()) }
    var isAnalyzing by remember { mutableStateOf(false) }
    var isReanalyzing by remember { mutableStateOf(false) }
    var isProfileAdjusted by remember { mutableStateOf(false) }
    var analysisError by remember { mutableStateOf<String?>(null) }
    var isAnalysisErrorRetryable by remember { mutableStateOf(false) }
    var scanResetToken by remember { mutableIntStateOf(0) }
    var activeAnalysisJob by remember { mutableStateOf<Job?>(null) }
    var activeReanalyzeJob by remember { mutableStateOf<Job?>(null) }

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

    fun copyBarberNotes(styleName: String, localAlias: String, barberNotes: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        if (clipboard != null) {
            val trimmedName = styleName.trim()
            val trimmedAlias = localAlias.trim()
            val trimmedNotes = barberNotes.trim()
            val formattedText = buildList {
                if (trimmedName.isNotEmpty()) add(trimmedName)
                if (trimmedAlias.isNotEmpty()) add("Also known as: $trimmedAlias")
                if (trimmedNotes.isNotEmpty()) add(trimmedNotes)
            }.joinToString(separator = "\n")
            clipboard.setPrimaryClip(ClipData.newPlainText("Barber Notes", formattedText))
        }
        showTransientMessage("Barber notes copied")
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

    fun resetScanSession() {
        activeAnalysisJob?.cancel()
        activeAnalysisJob = null
        activeReanalyzeJob?.cancel()
        activeReanalyzeJob = null
        latestAnalyzeResponse = null
        scanPreferences = ScanPreferences()
        isAnalyzing = false
        isReanalyzing = false
        isProfileAdjusted = false
        analysisError = null
        isAnalysisErrorRetryable = false
        scanResetToken += 1
    }

    fun navigateToFreshScan() {
        resetScanSession()
        val poppedToScan = navController.popBackStack(
            route = GupitDestination.Scan.route,
            inclusive = false
        )
        if (!poppedToScan) {
            navController.navigate(GupitDestination.Scan.route) {
                popUpTo(navController.graph.findStartDestination().id) {
                    saveState = false
                }
                launchSingleTop = true
                restoreState = false
            }
        }
    }

    fun navigateToTab(destination: GupitDestination) {
        val activeRoute = navController.currentDestination?.route
        if (activeRoute == destination.route) return

        if (destination == GupitDestination.Scan) {
            if (activeRoute == GupitDestination.RESULTS_ROUTE) {
                navigateToFreshScan()
            } else {
                resetScanSession()
                navController.navigate(GupitDestination.Scan.route) {
                    popUpTo(navController.graph.findStartDestination().id) {
                        saveState = activeRoute != GupitDestination.RESULTS_ROUTE &&
                            activeRoute != GupitDestination.Scan.route
                    }
                    launchSingleTop = true
                    restoreState = false
                }
            }
            return
        }

        val leavingResults = activeRoute == GupitDestination.RESULTS_ROUTE
        if (leavingResults) {
            resetScanSession()
        }
        val shouldSaveCurrentState = !leavingResults &&
            activeRoute != GupitDestination.Scan.route

        navController.navigate(destination.route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = shouldSaveCurrentState
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    fun analyzePhoto(photoFile: File) {
        val client = apiClient ?: return
        if (isAnalyzing) return
        isAnalyzing = true
        analysisError = null
        isAnalysisErrorRetryable = false

        val preferencesSnapshot = scanPreferences
        val job = coroutineScope.launch {
            try {
                val base64 = ImagePayloadEncoder.encode(photoFile)
                val response = client.analyzeFace(
                    imageBase64 = base64,
                    preferences = preferencesSnapshot
                )
                activeReanalyzeJob?.cancel()
                activeReanalyzeJob = null
                latestAnalyzeResponse = response
                isProfileAdjusted = false
                isReanalyzing = false
                photoFile.delete()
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
                isAnalyzing = false
                throw e
            } catch (e: GupitApiException) {
                isAnalyzing = false
                analysisError = e.userMessage
                isAnalysisErrorRetryable = e.retryable
            } catch (_: Exception) {
                isAnalyzing = false
                analysisError = "Something went wrong while analyzing your photo. Please try again."
                isAnalysisErrorRetryable = true
            } finally {
                if (activeAnalysisJob === coroutineContext[Job]) {
                    activeAnalysisJob = null
                }
            }
        }
        activeAnalysisJob = job
    }

    fun updateProfileTrait(trait: ProfileTrait, newValue: String) {
        val client = apiClient ?: return
        val previousResponse = latestAnalyzeResponse ?: return
        if (isReanalyzing) return

        val normalizedValue = newValue.trim().lowercase(Locale.US)
        val currentValue = when (trait) {
            ProfileTrait.FACE_SHAPE -> previousResponse.analysis.faceShape
            ProfileTrait.HAIR_TYPE -> previousResponse.analysis.hairType
            ProfileTrait.HAIR_DENSITY -> previousResponse.analysis.hairDensity
            ProfileTrait.FOREHEAD -> previousResponse.analysis.foreheadHeight
        }
        if (currentValue.trim().equals(normalizedValue, ignoreCase = true)) return

        val previousAdjusted = isProfileAdjusted
        val updatedAnalysis = when (trait) {
            ProfileTrait.FACE_SHAPE -> previousResponse.analysis.copy(faceShape = normalizedValue)
            ProfileTrait.HAIR_TYPE -> previousResponse.analysis.copy(hairType = normalizedValue)
            ProfileTrait.HAIR_DENSITY -> previousResponse.analysis.copy(hairDensity = normalizedValue)
            ProfileTrait.FOREHEAD -> previousResponse.analysis.copy(foreheadHeight = normalizedValue)
        }
        val override = ProfileOverride(
            faceShape = updatedAnalysis.faceShape,
            hairType = updatedAnalysis.hairType,
            hairDensity = updatedAnalysis.hairDensity,
            forehead = updatedAnalysis.foreheadHeight
        )

        latestAnalyzeResponse = previousResponse.copy(analysis = updatedAnalysis)
        isProfileAdjusted = true
        isReanalyzing = true

        val preferencesSnapshot = scanPreferences
        val job = coroutineScope.launch {
            try {
                val updatedResponse = client.analyzeWithProfileOverride(
                    profileOverride = override,
                    preferences = preferencesSnapshot
                )
                latestAnalyzeResponse = updatedResponse
                isProfileAdjusted = true
                isReanalyzing = false
            } catch (e: CancellationException) {
                isReanalyzing = false
                throw e
            } catch (e: GupitApiException) {
                latestAnalyzeResponse = previousResponse
                isProfileAdjusted = previousAdjusted
                isReanalyzing = false
                showTransientMessage(e.userMessage)
            } catch (_: Exception) {
                latestAnalyzeResponse = previousResponse
                isProfileAdjusted = previousAdjusted
                isReanalyzing = false
                showTransientMessage("Could not update recommendations. Please try again.")
            } finally {
                if (activeReanalyzeJob === coroutineContext[Job]) {
                    activeReanalyzeJob = null
                }
            }
        }
        activeReanalyzeJob = job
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
                            localAlias = recommendation.localAlias,
                            barberScriptTl = recommendation.barberScriptTl,
                            length = recommendation.length,
                            maintenance = recommendation.maintenance,
                            description = recommendation.description,
                            stylingTips = recommendation.stylingTips,
                            imageUrl = recommendation.imageUrl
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
                    navigateToTab(destination)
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
                        navigateToTab(GupitDestination.Scan)
                    }
                )
            }
            composable(GupitDestination.Scan.route) {
                ScanScreen(
                    isAnalyzing = isAnalyzing,
                    analysisError = analysisError,
                    isAnalysisErrorRetryable = isAnalysisErrorRetryable,
                    preferences = scanPreferences,
                    onPreferencesChange = { updated ->
                        scanPreferences = updated
                    },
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
                BackHandler {
                    navigateToFreshScan()
                }
                ResultsScreen(
                    analyzeResponse = latestAnalyzeResponse,
                    isProfileAdjusted = isProfileAdjusted,
                    isUpdatingRecommendations = isReanalyzing,
                    savedHairstyleIds = savedHairstyles.mapTo(mutableSetOf()) { it.hairstyleId },
                    savingHairstyleIds = savingHairstyleIds,
                    onBack = {
                        navigateToFreshScan()
                    },
                    onNewScan = {
                        navigateToFreshScan()
                    },
                    onProfileTraitSelected = { trait, selectedOption ->
                        updateProfileTrait(trait, selectedOption)
                    },
                    onSaveHairstyle = { recommendation ->
                        saveRecommendedHairstyle(recommendation)
                    },
                    onCopyBarberNotes = { styleName, localAlias, barberNotes ->
                        copyBarberNotes(styleName, localAlias, barberNotes)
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
                    onCopyBarberNotes = { styleName, localAlias, barberNotes ->
                        copyBarberNotes(styleName, localAlias, barberNotes)
                    },
                    onStartScan = {
                        navigateToTab(GupitDestination.Scan)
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
