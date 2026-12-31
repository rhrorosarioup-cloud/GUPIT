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
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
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
import com.group5.gupit.data.DailyScanQuota
import com.group5.gupit.data.GupitApiException
import com.group5.gupit.data.GupitErrorKind
import com.group5.gupit.data.HairstyleDetails
import com.group5.gupit.data.HairstyleRecommendation
import com.group5.gupit.data.ImagePayloadEncoder
import com.group5.gupit.data.ProfileOverride
import com.group5.gupit.data.ProfileTrait
import com.group5.gupit.data.SavedHairstyle
import com.group5.gupit.data.ScanPreferences
import com.group5.gupit.data.SignUpResult
import com.group5.gupit.data.SignUpRole
import com.group5.gupit.data.SupabaseApiClient
import com.group5.gupit.data.SupabaseSessionStore
import com.group5.gupit.data.UserProfile
import com.group5.gupit.data.UserRole
import com.group5.gupit.ui.components.AccountSessionBar
import com.group5.gupit.ui.screens.AdminMetricsScreen
import com.group5.gupit.ui.screens.AdminReportsScreen
import com.group5.gupit.ui.screens.AdminShopsScreen
import com.group5.gupit.ui.screens.AdminStylesScreen
import com.group5.gupit.ui.screens.BarberCutCardQrScreen
import com.group5.gupit.ui.screens.BarberQueueScreen
import com.group5.gupit.ui.screens.BarberShopScreen
import com.group5.gupit.ui.screens.CustomerShopsScreen
import com.group5.gupit.ui.screens.HomeScreen
import com.group5.gupit.ui.screens.ResultsScreen
import com.group5.gupit.ui.screens.SavedScreen
import com.group5.gupit.ui.screens.ScanScreen
import com.group5.gupit.ui.screens.SessionRestoreScreen
import com.group5.gupit.ui.screens.SignInScreen
import com.group5.gupit.ui.screens.SignUpScreen
import com.group5.gupit.ui.screens.VerifyEmailScreen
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

private sealed interface RootAuthState {
    data class Restoring(val errorMessage: String? = null) : RootAuthState
    data object Unauthenticated : RootAuthState
    data class Authenticated(val profile: UserProfile) : RootAuthState
}

/**
 * Root application router enforcing email-verified Supabase authentication and strict
 * 3-role navigation isolation (`customer`, `barber_owner`, `system_admin`).
 */
@Composable
fun GupitApp(
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val isInspectionMode = LocalInspectionMode.current
    val coroutineScope = rememberCoroutineScope()

    val apiClient = remember(context, isInspectionMode) {
        if (isInspectionMode) {
            null
        } else {
            val sessionStore = SupabaseSessionStore(context.applicationContext)
            SupabaseApiClient(sessionStore = sessionStore)
        }
    }

    var authState by remember {
        mutableStateOf<RootAuthState>(
            when {
                isInspectionMode -> RootAuthState.Unauthenticated
                apiClient?.hasPersistedSession() == true -> RootAuthState.Restoring()
                else -> RootAuthState.Unauthenticated
            }
        )
    }
    var isSigningOut by remember { mutableStateOf(false) }
    var signInNoticeMessage by remember { mutableStateOf<String?>(null) }
    var restoreAttempt by remember { mutableIntStateOf(0) }

    LaunchedEffect(apiClient, isInspectionMode, restoreAttempt) {
        if (isInspectionMode || apiClient == null) return@LaunchedEffect
        if (authState !is RootAuthState.Restoring) return@LaunchedEffect
        try {
            val restoredProfile = apiClient.restoreAuthenticatedProfile()
            authState = if (restoredProfile != null) {
                signInNoticeMessage = null
                RootAuthState.Authenticated(restoredProfile)
            } else {
                RootAuthState.Unauthenticated
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: GupitApiException) {
            authState = if (e.kind == GupitErrorKind.UNAUTHORIZED || e.kind == GupitErrorKind.EMAIL_NOT_VERIFIED) {
                RootAuthState.Unauthenticated
            } else {
                RootAuthState.Restoring(errorMessage = e.userMessage)
            }
        } catch (_: Exception) {
            authState = RootAuthState.Restoring(
                errorMessage = "Could not verify your saved session. Check your connection and try again."
            )
        }
    }

    fun performSignOut(notice: String? = null) {
        if (isSigningOut) return
        val client = apiClient
        isSigningOut = true
        coroutineScope.launch {
            try {
                client?.signOut()
            } finally {
                isSigningOut = false
                signInNoticeMessage = notice
                authState = RootAuthState.Unauthenticated
            }
        }
    }

    when (val state = authState) {
        is RootAuthState.Restoring -> {
            SessionRestoreScreen(
                errorMessage = state.errorMessage,
                onRetry = {
                    authState = RootAuthState.Restoring(errorMessage = null)
                    restoreAttempt += 1
                },
                onSignOut = {
                    performSignOut()
                },
                modifier = modifier
            )
        }

        RootAuthState.Unauthenticated -> {
            AuthFlowHost(
                apiClient = apiClient,
                initialNoticeMessage = signInNoticeMessage,
                onDismissNotice = { signInNoticeMessage = null },
                onAuthenticated = { profile ->
                    signInNoticeMessage = null
                    authState = RootAuthState.Authenticated(profile)
                },
                modifier = modifier
            )
        }

        is RootAuthState.Authenticated -> {
            val profile = state.profile
            key(profile.id, profile.role) {
                when (profile.role) {
                    UserRole.CUSTOMER -> CustomerShell(
                        profile = profile,
                        apiClient = apiClient,
                        isSigningOut = isSigningOut,
                        onSignOut = { performSignOut() },
                        onSessionExpired = { message -> performSignOut(notice = message) },
                        modifier = modifier
                    )

                    UserRole.BARBER_OWNER -> BarberConsoleShell(
                        profile = profile,
                        isSigningOut = isSigningOut,
                        onSignOut = { performSignOut() },
                        modifier = modifier
                    )

                    UserRole.SYSTEM_ADMIN -> AdminDashboardShell(
                        profile = profile,
                        isSigningOut = isSigningOut,
                        onSignOut = { performSignOut() },
                        modifier = modifier
                    )
                }
            }
        }
    }
}

@Composable
private fun AuthFlowHost(
    apiClient: SupabaseApiClient?,
    initialNoticeMessage: String?,
    onDismissNotice: () -> Unit,
    onAuthenticated: (UserProfile) -> Unit,
    modifier: Modifier = Modifier
) {
    val authNavController = rememberNavController()
    val coroutineScope = rememberCoroutineScope()

    var isSubmitting by remember { mutableStateOf(false) }
    var signInError by remember { mutableStateOf<String?>(null) }
    var isUnverifiedSignInError by remember { mutableStateOf(false) }
    var signUpError by remember { mutableStateOf<String?>(null) }
    var prefillEmail by remember { mutableStateOf("") }
    var pendingVerificationEmail by remember { mutableStateOf("") }
    var isResendingVerification by remember { mutableStateOf(false) }
    var resendFeedback by remember { mutableStateOf<String?>(null) }
    var resendError by remember { mutableStateOf<String?>(null) }

    fun navigateToSignIn() {
        signUpError = null
        resendFeedback = null
        resendError = null
        val popped = authNavController.popBackStack(
            route = AuthRoutes.SIGN_IN,
            inclusive = false
        )
        if (!popped) {
            authNavController.navigate(AuthRoutes.SIGN_IN) {
                popUpTo(authNavController.graph.findStartDestination().id) {
                    inclusive = true
                }
                launchSingleTop = true
            }
        }
    }

    fun openVerifyEmail(email: String) {
        pendingVerificationEmail = email.trim()
        prefillEmail = email.trim()
        resendFeedback = null
        resendError = null
        signInError = null
        isUnverifiedSignInError = false
        signUpError = null
        authNavController.navigate(AuthRoutes.VERIFY_EMAIL) {
            launchSingleTop = true
        }
    }

    NavHost(
        navController = authNavController,
        startDestination = AuthRoutes.SIGN_IN,
        modifier = modifier.fillMaxSize()
    ) {
        composable(AuthRoutes.SIGN_IN) {
            SignInScreen(
                initialEmail = prefillEmail,
                isLoading = isSubmitting,
                errorMessage = signInError,
                isUnverifiedEmailError = isUnverifiedSignInError,
                infoMessage = initialNoticeMessage,
                onSignIn = { email, password ->
                    val client = apiClient ?: return@SignInScreen
                    if (isSubmitting) return@SignInScreen
                    isSubmitting = true
                    signInError = null
                    isUnverifiedSignInError = false
                    onDismissNotice()
                    prefillEmail = email
                    coroutineScope.launch {
                        try {
                            val profile = client.signIn(email = email, password = password)
                            isSubmitting = false
                            onAuthenticated(profile)
                        } catch (e: CancellationException) {
                            isSubmitting = false
                            throw e
                        } catch (e: GupitApiException) {
                            isSubmitting = false
                            signInError = e.userMessage
                            isUnverifiedSignInError = e.kind == GupitErrorKind.EMAIL_NOT_VERIFIED
                        } catch (_: Exception) {
                            isSubmitting = false
                            signInError = "Unable to sign in right now. Please try again."
                            isUnverifiedSignInError = false
                        }
                    }
                },
                onOpenVerifyEmail = { email ->
                    openVerifyEmail(email)
                },
                onNavigateToSignUp = {
                    signInError = null
                    isUnverifiedSignInError = false
                    signUpError = null
                    onDismissNotice()
                    authNavController.navigate(AuthRoutes.SIGN_UP) {
                        launchSingleTop = true
                    }
                },
                onClearError = {
                    signInError = null
                    isUnverifiedSignInError = false
                }
            )
        }

        composable(AuthRoutes.SIGN_UP) {
            SignUpScreen(
                isLoading = isSubmitting,
                errorMessage = signUpError,
                onSignUp = { fullName: String, email: String, password: String, role: SignUpRole ->
                    val client = apiClient ?: return@SignUpScreen
                    if (isSubmitting) return@SignUpScreen
                    isSubmitting = true
                    signUpError = null
                    onDismissNotice()
                    coroutineScope.launch {
                        try {
                            when (val result = client.signUp(fullName, email, password, role)) {
                                is SignUpResult.NeedsEmailVerification -> {
                                    isSubmitting = false
                                    openVerifyEmail(result.email)
                                }

                                is SignUpResult.VerifiedSession -> {
                                    val profile = client.fetchProfile()
                                    isSubmitting = false
                                    onAuthenticated(profile)
                                }
                            }
                        } catch (e: CancellationException) {
                            isSubmitting = false
                            throw e
                        } catch (e: GupitApiException) {
                            isSubmitting = false
                            signUpError = e.userMessage
                        } catch (_: Exception) {
                            isSubmitting = false
                            signUpError = "Unable to create your account right now. Please try again."
                        }
                    }
                },
                onNavigateToSignIn = {
                    navigateToSignIn()
                },
                onClearError = {
                    signUpError = null
                }
            )
        }

        composable(AuthRoutes.VERIFY_EMAIL) {
            VerifyEmailScreen(
                email = pendingVerificationEmail,
                isResending = isResendingVerification,
                resendFeedback = resendFeedback,
                resendError = resendError,
                onResendVerification = {
                    val client = apiClient ?: return@VerifyEmailScreen
                    if (isResendingVerification || pendingVerificationEmail.isBlank()) {
                        return@VerifyEmailScreen
                    }
                    isResendingVerification = true
                    resendFeedback = null
                    resendError = null
                    coroutineScope.launch {
                        try {
                            client.resendVerificationEmail(pendingVerificationEmail)
                            resendFeedback = "Verification email resent. Check your inbox and spam folder."
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: GupitApiException) {
                            resendError = e.userMessage
                        } catch (_: Exception) {
                            resendError = "Could not resend verification email. Please try again."
                        } finally {
                            isResendingVerification = false
                        }
                    }
                },
                onBackToSignIn = {
                    navigateToSignIn()
                }
            )
        }
    }
}

/**
 * Isolated Customer shell (`role == customer`):
 * Home / Scan (+ Results) / Saved (scoped to `auth.uid()`) / Shops placeholder.
 */
@Composable
private fun CustomerShell(
    profile: UserProfile,
    apiClient: SupabaseApiClient?,
    isSigningOut: Boolean,
    onSignOut: () -> Unit,
    onSessionExpired: (String) -> Unit,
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

    var dailyQuota by remember { mutableStateOf<DailyScanQuota?>(null) }
    var isQuotaLoading by remember { mutableStateOf(false) }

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

    fun handlePossibleSessionExpiry(error: GupitApiException): Boolean {
        if (error.kind == GupitErrorKind.UNAUTHORIZED) {
            onSessionExpired("Your session expired. Please sign in again.")
            return true
        }
        return false
    }

    fun refreshDailyQuota() {
        val client = apiClient ?: return
        if (isQuotaLoading) return
        isQuotaLoading = true
        coroutineScope.launch {
            try {
                dailyQuota = client.fetchTodayScanQuota()
            } catch (e: CancellationException) {
                throw e
            } catch (e: GupitApiException) {
                handlePossibleSessionExpiry(e)
            } catch (_: Exception) {
                // Keep previously loaded quota state if transient fetch fails.
            } finally {
                isQuotaLoading = false
            }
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
                if (!handlePossibleSessionExpiry(e)) {
                    savedErrorMessage = e.userMessage
                }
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
            route = CustomerDestination.Scan.route,
            inclusive = false
        )
        if (!poppedToScan) {
            navController.navigate(CustomerDestination.Scan.route) {
                popUpTo(navController.graph.findStartDestination().id) {
                    saveState = false
                }
                launchSingleTop = true
                restoreState = false
            }
        }
    }

    fun navigateToTab(destination: CustomerDestination) {
        val activeRoute = navController.currentDestination?.route
        if (activeRoute == destination.route) return

        if (destination == CustomerDestination.Scan) {
            if (activeRoute == CustomerDestination.RESULTS_ROUTE) {
                navigateToFreshScan()
            } else {
                resetScanSession()
                navController.navigate(CustomerDestination.Scan.route) {
                    popUpTo(navController.graph.findStartDestination().id) {
                        saveState = activeRoute != CustomerDestination.RESULTS_ROUTE &&
                            activeRoute != CustomerDestination.Scan.route
                    }
                    launchSingleTop = true
                    restoreState = false
                }
            }
            return
        }

        val leavingResults = activeRoute == CustomerDestination.RESULTS_ROUTE
        if (leavingResults) {
            resetScanSession()
        }
        val shouldSaveCurrentState = !leavingResults &&
            activeRoute != CustomerDestination.Scan.route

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
        if (isAnalyzing || dailyQuota?.isExhausted == true) return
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
                response.quota?.let { updatedQuota ->
                    dailyQuota = updatedQuota
                }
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

                navController.navigate(CustomerDestination.RESULTS_ROUTE) {
                    launchSingleTop = true
                }
            } catch (e: CancellationException) {
                isAnalyzing = false
                throw e
            } catch (e: GupitApiException) {
                isAnalyzing = false
                if (handlePossibleSessionExpiry(e)) return@launch
                if (e.kind == GupitErrorKind.DAILY_LIMIT_REACHED) {
                    dailyQuota = e.quota ?: dailyQuota?.copy(
                        usedToday = dailyQuota?.dailyLimit ?: DailyScanQuota.DEFAULT_DAILY_LIMIT,
                        remaining = 0
                    ) ?: DailyScanQuota(
                        dailyLimit = DailyScanQuota.DEFAULT_DAILY_LIMIT,
                        usedToday = DailyScanQuota.DEFAULT_DAILY_LIMIT,
                        remaining = 0
                    )
                    analysisError = e.userMessage
                    isAnalysisErrorRetryable = false
                } else {
                    analysisError = e.userMessage
                    isAnalysisErrorRetryable = e.retryable
                }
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
                updatedResponse.quota?.let { updatedQuota ->
                    dailyQuota = updatedQuota
                }
                isProfileAdjusted = true
                isReanalyzing = false
            } catch (e: CancellationException) {
                isReanalyzing = false
                throw e
            } catch (e: GupitApiException) {
                latestAnalyzeResponse = previousResponse
                isProfileAdjusted = previousAdjusted
                isReanalyzing = false
                if (!handlePossibleSessionExpiry(e)) {
                    showTransientMessage(e.userMessage)
                }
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
                if (!handlePossibleSessionExpiry(e)) {
                    showTransientMessage(e.userMessage)
                }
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
                if (!handlePossibleSessionExpiry(e)) {
                    showTransientMessage(e.userMessage)
                }
            } catch (_: Exception) {
                showTransientMessage("Could not remove saved hairstyle. Please try again.")
            } finally {
                deletingSavedIds = deletingSavedIds - savedRowId
            }
        }
    }

    LaunchedEffect(profile.id, isInspectionMode) {
        if (!isInspectionMode) {
            refreshDailyQuota()
        }
    }

    LaunchedEffect(currentRoute, isInspectionMode) {
        if (isInspectionMode) return@LaunchedEffect
        when (currentRoute) {
            CustomerDestination.Scan.route -> refreshDailyQuota()
            CustomerDestination.Saved.route -> {
                if (!hasLoadedSavedOnce && !isSavedLoading) {
                    refreshSavedHairstyles()
                }
            }
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            AccountSessionBar(
                profile = profile,
                isSigningOut = isSigningOut,
                onSignOut = onSignOut
            )
        },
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
            MonochromeBottomBar(
                items = CustomerDestination.entries,
                labelOf = { it.label },
                iconOf = { it.icon },
                isSelected = { destination ->
                    currentDestination?.hierarchy?.any { it.route == destination.route } == true ||
                        (destination == CustomerDestination.Scan &&
                            currentRoute == CustomerDestination.RESULTS_ROUTE)
                },
                onSelect = { destination ->
                    navigateToTab(destination)
                }
            )
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = CustomerDestination.Home.route,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            composable(CustomerDestination.Home.route) {
                HomeScreen(
                    onStartScan = {
                        navigateToTab(CustomerDestination.Scan)
                    }
                )
            }
            composable(CustomerDestination.Scan.route) {
                ScanScreen(
                    isAnalyzing = isAnalyzing,
                    analysisError = analysisError,
                    isAnalysisErrorRetryable = isAnalysisErrorRetryable,
                    dailyQuota = dailyQuota,
                    isQuotaLoading = isQuotaLoading,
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
            composable(CustomerDestination.RESULTS_ROUTE) {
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
            composable(CustomerDestination.Saved.route) {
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
                        navigateToTab(CustomerDestination.Scan)
                    }
                )
            }
            composable(CustomerDestination.Shops.route) {
                CustomerShopsScreen()
            }
        }
    }
}

/**
 * Isolated Barber Console shell (`role == barber_owner`):
 * Dedicated tabs (`Queue`, `Shop`, `Cut Card QR`) with zero overlap with `system_admin`.
 */
@Composable
private fun BarberConsoleShell(
    profile: UserProfile,
    isSigningOut: Boolean,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier,
    navController: NavHostController = rememberNavController()
) {
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            AccountSessionBar(
                profile = profile,
                isSigningOut = isSigningOut,
                onSignOut = onSignOut
            )
        },
        bottomBar = {
            MonochromeBottomBar(
                items = BarberDestination.entries,
                labelOf = { it.label },
                iconOf = { it.icon },
                isSelected = { destination ->
                    currentDestination?.hierarchy?.any { it.route == destination.route } == true
                },
                onSelect = { destination ->
                    if (navController.currentDestination?.route == destination.route) return@MonochromeBottomBar
                    navController.navigate(destination.route) {
                        popUpTo(navController.graph.findStartDestination().id) {
                            saveState = true
                        }
                        launchSingleTop = true
                        restoreState = true
                    }
                }
            )
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = BarberDestination.Queue.route,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            composable(BarberDestination.Queue.route) {
                BarberQueueScreen(ownerName = profile.fullName)
            }
            composable(BarberDestination.Shop.route) {
                BarberShopScreen()
            }
            composable(BarberDestination.CutCardQr.route) {
                BarberCutCardQrScreen()
            }
        }
    }
}

/**
 * Isolated Admin Dashboard shell (`role == system_admin`):
 * Dedicated tabs (`Shops`, `Styles`, `Reports`, `Metrics`) with zero overlap with `barber_owner`.
 */
@Composable
private fun AdminDashboardShell(
    profile: UserProfile,
    isSigningOut: Boolean,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier,
    navController: NavHostController = rememberNavController()
) {
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            AccountSessionBar(
                profile = profile,
                isSigningOut = isSigningOut,
                onSignOut = onSignOut
            )
        },
        bottomBar = {
            MonochromeBottomBar(
                items = AdminDestination.entries,
                labelOf = { it.label },
                iconOf = { it.icon },
                isSelected = { destination ->
                    currentDestination?.hierarchy?.any { it.route == destination.route } == true
                },
                onSelect = { destination ->
                    if (navController.currentDestination?.route == destination.route) return@MonochromeBottomBar
                    navController.navigate(destination.route) {
                        popUpTo(navController.graph.findStartDestination().id) {
                            saveState = true
                        }
                        launchSingleTop = true
                        restoreState = true
                    }
                }
            )
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = AdminDestination.Shops.route,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            composable(AdminDestination.Shops.route) {
                AdminShopsScreen()
            }
            composable(AdminDestination.Styles.route) {
                AdminStylesScreen()
            }
            composable(AdminDestination.Reports.route) {
                AdminReportsScreen()
            }
            composable(AdminDestination.Metrics.route) {
                AdminMetricsScreen()
            }
        }
    }
}

@Composable
private fun <T> MonochromeBottomBar(
    items: List<T>,
    labelOf: (T) -> String,
    iconOf: (T) -> ImageVector,
    isSelected: (T) -> Boolean,
    onSelect: (T) -> Unit
) {
    Column {
        HorizontalDivider(thickness = 1.dp, color = GupitBorder)
        NavigationBar(
            containerColor = GupitSurface,
            tonalElevation = 0.dp
        ) {
            items.forEach { item ->
                val selected = isSelected(item)
                val label = labelOf(item)
                NavigationBarItem(
                    selected = selected,
                    onClick = { onSelect(item) },
                    icon = {
                        Icon(
                            imageVector = iconOf(item),
                            contentDescription = label
                        )
                    },
                    label = {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1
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
