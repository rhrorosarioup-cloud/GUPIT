package com.group5.gupit.data

import com.group5.gupit.BuildConfig
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import org.json.JSONTokener

/**
 * Lightweight HTTP client for Supabase Auth, Edge Functions, and PostgREST endpoints.
 */
class SupabaseApiClient(
    private val sessionStore: SupabaseSessionStore,
    supabaseUrl: String = BuildConfig.SUPABASE_URL,
    publishableKey: String = BuildConfig.SUPABASE_PUBLISHABLE_KEY
) {
    private val baseUrl: String = supabaseUrl.trim().trimEnd('/')
    private val apiKey: String = publishableKey.trim()
    private val sessionMutex = Mutex()

    fun hasPersistedSession(): Boolean = sessionStore.load() != null

    /**
     * Registers a new email/password user with `full_name` and `role` (`customer` or `barber_owner`).
     * Never permits `system_admin` sign-up.
     */
    suspend fun signUp(
        fullName: String,
        email: String,
        password: String,
        role: SignUpRole
    ): SignUpResult = withContext(Dispatchers.IO) {
        requireConfig()
        val trimmedName = fullName.trim().take(MAX_FULL_NAME_LENGTH)
        val normalizedEmail = email.trim().lowercase(Locale.US)

        val payload = JSONObject().apply {
            put("email", normalizedEmail)
            put("password", password)
            put(
                "data",
                JSONObject().apply {
                    put("full_name", trimmedName)
                    put("role", role.apiValue)
                }
            )
        }.toString()

        val response = executeHttp(
            method = "POST",
            urlString = "$baseUrl/auth/v1/signup",
            headers = authEndpointHeaders(),
            body = payload,
            connectTimeoutMs = DEFAULT_CONNECT_TIMEOUT_MS,
            readTimeoutMs = DEFAULT_READ_TIMEOUT_MS
        )
        if (response.statusCode !in 200..299) {
            throw mapAuthError(response.statusCode, response.body, isSignUp = true)
        }

        parseSignUpResult(response.body, normalizedEmail)
    }

    /**
     * Resends the signup verification email via Supabase Auth.
     */
    suspend fun resendVerificationEmail(email: String): Unit = withContext(Dispatchers.IO) {
        requireConfig()
        val normalizedEmail = email.trim().lowercase(Locale.US)
        val payload = JSONObject().apply {
            put("type", "signup")
            put("email", normalizedEmail)
        }.toString()

        val response = executeHttp(
            method = "POST",
            urlString = "$baseUrl/auth/v1/resend",
            headers = authEndpointHeaders(),
            body = payload,
            connectTimeoutMs = DEFAULT_CONNECT_TIMEOUT_MS,
            readTimeoutMs = DEFAULT_READ_TIMEOUT_MS
        )
        if (response.statusCode !in 200..299) {
            throw mapAuthError(response.statusCode, response.body, isResend = true)
        }
    }

    /**
     * Signs in with email and password, requires a verified email, persists the session,
     * and fetches the user's `public.profiles` record.
     */
    suspend fun signIn(
        email: String,
        password: String
    ): UserProfile = withContext(Dispatchers.IO) {
        requireConfig()
        val normalizedEmail = email.trim().lowercase(Locale.US)
        val payload = JSONObject().apply {
            put("email", normalizedEmail)
            put("password", password)
        }.toString()

        val response = executeHttp(
            method = "POST",
            urlString = "$baseUrl/auth/v1/token?grant_type=password",
            headers = authEndpointHeaders(),
            body = payload,
            connectTimeoutMs = DEFAULT_CONNECT_TIMEOUT_MS,
            readTimeoutMs = DEFAULT_READ_TIMEOUT_MS
        )
        if (response.statusCode !in 200..299) {
            throw mapAuthError(response.statusCode, response.body, isSignIn = true)
        }

        val parsed = parseVerifiedAuthSession(response.body)
        if (!parsed.isEmailConfirmed) {
            sessionStore.clear()
            throw GupitApiException(
                kind = GupitErrorKind.EMAIL_NOT_VERIFIED,
                userMessage = "Your email is not verified yet. Open the confirmation link in your inbox before signing in.",
                retryable = false,
                httpStatus = 403,
                errorCode = "email_not_confirmed"
            )
        }

        sessionMutex.withLock {
            sessionStore.save(parsed.session)
        }

        try {
            fetchProfileForSession(parsed.session)
        } catch (e: CancellationException) {
            throw e
        } catch (e: GupitApiException) {
            if (e.kind != GupitErrorKind.OFFLINE) {
                sessionMutex.withLock { sessionStore.clear() }
            }
            throw e
        } catch (e: Exception) {
            sessionMutex.withLock { sessionStore.clear() }
            throw e
        }
    }

    /**
     * Restores a persisted verified session on app launch and fetches `public.profiles`.
     * Returns `null` if no valid verified session exists (clearing any stale/anonymous session).
     */
    suspend fun restoreAuthenticatedProfile(): UserProfile? = withContext(Dispatchers.IO) {
        if (sessionStore.load() == null) return@withContext null
        requireConfig()

        val session = try {
            ensureValidSession(forceRefresh = false)
        } catch (e: GupitApiException) {
            if (e.kind == GupitErrorKind.UNAUTHORIZED) {
                sessionMutex.withLock { sessionStore.clear() }
                return@withContext null
            }
            throw e
        }

        val verifiedUser = try {
            executeAuthenticatedWithRetry { activeSession ->
                fetchAuthUser(activeSession)
            }
        } catch (e: GupitApiException) {
            if (e.kind == GupitErrorKind.UNAUTHORIZED || e.kind == GupitErrorKind.EMAIL_NOT_VERIFIED) {
                sessionMutex.withLock { sessionStore.clear() }
                return@withContext null
            }
            throw e
        }

        if (!verifiedUser.isEmailConfirmed || verifiedUser.email.isBlank()) {
            sessionMutex.withLock { sessionStore.clear() }
            return@withContext null
        }

        if (session.email != verifiedUser.email) {
            sessionMutex.withLock {
                sessionStore.load()?.let { current ->
                    sessionStore.save(current.copy(email = verifiedUser.email))
                }
            }
        }

        try {
            executeAuthenticatedWithRetry { activeSession ->
                fetchProfileForSession(activeSession)
            }
        } catch (e: GupitApiException) {
            if (e.kind == GupitErrorKind.UNAUTHORIZED) {
                sessionMutex.withLock { sessionStore.clear() }
                return@withContext null
            }
            throw e
        }
    }

    /**
     * Fetches the currently authenticated user's profile from `public.profiles`.
     */
    suspend fun fetchProfile(): UserProfile = withContext(Dispatchers.IO) {
        requireConfig()
        executeAuthenticatedWithRetry { session ->
            fetchProfileForSession(session)
        }
    }

    /**
     * Revokes the current session remotely (best-effort) and always clears local credentials.
     */
    suspend fun signOut(): Unit = withContext(Dispatchers.IO) {
        val current = sessionMutex.withLock { sessionStore.load() }
        try {
            if (current != null && baseUrl.startsWith("https://", ignoreCase = true) && apiKey.isNotBlank()) {
                runCatching {
                    executeHttp(
                        method = "POST",
                        urlString = "$baseUrl/auth/v1/logout",
                        headers = authenticatedHeaders(current, includeJsonContentType = false),
                        body = null,
                        connectTimeoutMs = DEFAULT_CONNECT_TIMEOUT_MS,
                        readTimeoutMs = DEFAULT_READ_TIMEOUT_MS
                    )
                }
            }
        } finally {
            sessionMutex.withLock {
                sessionStore.clear()
            }
        }
    }

    /**
     * Ensures a non-expired authenticated Supabase session exists, refreshing if needed.
     * Never falls back to anonymous sign-in.
     */
    suspend fun ensureValidSession(forceRefresh: Boolean = false): SupabaseSession =
        withContext(Dispatchers.IO) {
            sessionMutex.withLock {
                requireConfig()

                val existing = sessionStore.load()
                    ?: throw GupitApiException(
                        kind = GupitErrorKind.UNAUTHORIZED,
                        userMessage = "Your session has ended. Please sign in again.",
                        retryable = false,
                        httpStatus = 401,
                        errorCode = "UNAUTHORIZED"
                    )

                if (!forceRefresh && !sessionStore.isExpired(existing)) {
                    return@withLock existing
                }

                if (existing.refreshToken.isBlank()) {
                    sessionStore.clear()
                    throw GupitApiException(
                        kind = GupitErrorKind.UNAUTHORIZED,
                        userMessage = "Your session expired. Please sign in again.",
                        retryable = false,
                        httpStatus = 401,
                        errorCode = "UNAUTHORIZED"
                    )
                }

                try {
                    val refreshed = refreshSession(existing.refreshToken)
                    val withEmail = if (refreshed.email.isBlank() && existing.email.isNotBlank()) {
                        refreshed.copy(email = existing.email)
                    } else {
                        refreshed
                    }
                    sessionStore.save(withEmail)
                    return@withLock withEmail
                } catch (e: CancellationException) {
                    throw e
                } catch (e: GupitApiException) {
                    if (e.kind == GupitErrorKind.OFFLINE || e.kind == GupitErrorKind.SERVICE_UNAVAILABLE) {
                        throw e
                    }
                    sessionStore.clear()
                    throw GupitApiException(
                        kind = GupitErrorKind.UNAUTHORIZED,
                        userMessage = "Your session expired. Please sign in again.",
                        retryable = false,
                        httpStatus = e.httpStatus ?: 401,
                        errorCode = e.errorCode ?: "UNAUTHORIZED",
                        cause = e
                    )
                }
            }
        }

    /**
     * Queries today's Asia/Manila `full_scan` count from `public.ai_usage_logs` for the signed-in user.
     */
    suspend fun fetchTodayScanQuota(): DailyScanQuota = withContext(Dispatchers.IO) {
        requireConfig()
        val manilaWindow = currentManilaDayWindow()
        val encodedStart = URLEncoder.encode(manilaWindow.dayStartIso, StandardCharsets.UTF_8.name())
        val encodedReset = URLEncoder.encode(manilaWindow.resetsAtIso, StandardCharsets.UTF_8.name())

        executeAuthenticatedWithRetry { session ->
            val encodedUserId = URLEncoder.encode(session.userId, StandardCharsets.UTF_8.name())
            val endpoint = "$baseUrl/rest/v1/ai_usage_logs" +
                "?select=id" +
                "&user_id=eq.$encodedUserId" +
                "&request_type=eq.full_scan" +
                "&created_at=gte.$encodedStart" +
                "&created_at=lt.$encodedReset"

            val response = executeHttp(
                method = "GET",
                urlString = endpoint,
                headers = authenticatedHeaders(session, includeJsonContentType = false),
                body = null,
                connectTimeoutMs = DEFAULT_CONNECT_TIMEOUT_MS,
                readTimeoutMs = DEFAULT_READ_TIMEOUT_MS
            )
            if (response.statusCode !in 200..299) {
                throw mapPostgrestError(response.statusCode, response.body)
            }

            val usedToday = parseUsageLogCount(response.body)
            val limit = DailyScanQuota.DEFAULT_DAILY_LIMIT
            DailyScanQuota(
                dailyLimit = limit,
                usedToday = usedToday,
                remaining = (limit - usedToday).coerceAtLeast(0),
                resetsAt = manilaWindow.resetsAtIso
            )
        }
    }

    /**
     * Sends a Base64-encoded portrait image and optional preference filters to
     * `POST /functions/v1/gupit-analyze`.
     */
    suspend fun analyzeFace(
        imageBase64: String,
        mimeType: String = "image/jpeg",
        preferences: ScanPreferences = ScanPreferences()
    ): AnalyzeResponse = withContext(Dispatchers.IO) {
        requireConfig()
        val payload = JSONObject().apply {
            put("imageBase64", imageBase64)
            put("mimeType", mimeType)
            buildPreferencesJson(preferences)?.let { put("preferences", it) }
        }.toString()

        executeAuthenticatedWithRetry { session ->
            val response = executeHttp(
                method = "POST",
                urlString = "$baseUrl/functions/v1/gupit-analyze",
                headers = authenticatedHeaders(session, includeJsonContentType = true),
                body = payload,
                connectTimeoutMs = ANALYZE_CONNECT_TIMEOUT_MS,
                readTimeoutMs = ANALYZE_READ_TIMEOUT_MS
            )
            if (response.statusCode !in 200..299) {
                throw mapAnalyzeError(response.statusCode, response.body, isProfileOverride = false)
            }
            parseAnalyzeResponse(response.body)
        }
    }

    /**
     * Re-ranks hairstyle recommendations via `POST /functions/v1/gupit-analyze` using a manual
     * [ProfileOverride] payload (no image upload, skips Stage 1 vision extraction).
     */
    suspend fun analyzeWithProfileOverride(
        profileOverride: ProfileOverride,
        preferences: ScanPreferences = ScanPreferences()
    ): AnalyzeResponse = withContext(Dispatchers.IO) {
        requireConfig()
        val payload = JSONObject().apply {
            put(
                "profileOverride",
                JSONObject().apply {
                    put("face_shape", profileOverride.faceShape.trim().lowercase(Locale.US))
                    put("hair_type", profileOverride.hairType.trim().lowercase(Locale.US))
                    put("hair_density", profileOverride.hairDensity.trim().lowercase(Locale.US))
                    put("forehead", profileOverride.forehead.trim().lowercase(Locale.US))
                }
            )
            buildPreferencesJson(preferences)?.let { put("preferences", it) }
        }.toString()

        executeAuthenticatedWithRetry { session ->
            val response = executeHttp(
                method = "POST",
                urlString = "$baseUrl/functions/v1/gupit-analyze",
                headers = authenticatedHeaders(session, includeJsonContentType = true),
                body = payload,
                connectTimeoutMs = ANALYZE_CONNECT_TIMEOUT_MS,
                readTimeoutMs = ANALYZE_READ_TIMEOUT_MS
            )
            if (response.statusCode !in 200..299) {
                throw mapAnalyzeError(response.statusCode, response.body, isProfileOverride = true)
            }
            parseAnalyzeResponse(response.body)
        }
    }

    /**
     * Fetches the authenticated user's saved hairstyles scoped to `auth.uid()`, ordered newest first.
     */
    suspend fun fetchSavedHairstyles(): List<SavedHairstyle> = withContext(Dispatchers.IO) {
        requireConfig()

        executeAuthenticatedWithRetry { session ->
            val encodedUserId = URLEncoder.encode(session.userId, StandardCharsets.UTF_8.name())
            val endpoint = "$baseUrl/rest/v1/saved_hairstyles" +
                "?select=id,user_id,hairstyle_id,barber_notes,created_at," +
                "hairstyles(id,name,local_alias,barber_script_tl,length,maintenance,description,styling_tips,image_url)" +
                "&user_id=eq.$encodedUserId" +
                "&order=created_at.desc"

            val response = executeHttp(
                method = "GET",
                urlString = endpoint,
                headers = authenticatedHeaders(session, includeJsonContentType = false),
                body = null,
                connectTimeoutMs = DEFAULT_CONNECT_TIMEOUT_MS,
                readTimeoutMs = DEFAULT_READ_TIMEOUT_MS
            )
            if (response.statusCode !in 200..299) {
                throw mapPostgrestError(response.statusCode, response.body)
            }
            parseSavedHairstylesList(response.body)
        }
    }

    /**
     * Bookmarks a recommended hairstyle for the signed-in user (`auth.uid()`).
     */
    suspend fun saveHairstyle(
        hairstyleId: String,
        barberNotes: String
    ): SavedHairstyle = withContext(Dispatchers.IO) {
        requireConfig()
        val boundedNotes = barberNotes.trim().take(MAX_BARBER_NOTES_LENGTH)

        executeAuthenticatedWithRetry { session ->
            val payload = JSONObject().apply {
                put("user_id", session.userId)
                put("hairstyle_id", hairstyleId)
                put("barber_notes", boundedNotes)
            }.toString()

            val headers = authenticatedHeaders(session, includeJsonContentType = true) +
                ("Prefer" to "return=representation")

            val response = executeHttp(
                method = "POST",
                urlString = "$baseUrl/rest/v1/saved_hairstyles",
                headers = headers,
                body = payload,
                connectTimeoutMs = DEFAULT_CONNECT_TIMEOUT_MS,
                readTimeoutMs = DEFAULT_READ_TIMEOUT_MS
            )
            if (response.statusCode !in 200..299) {
                throw mapPostgrestError(response.statusCode, response.body)
            }
            parseSingleSavedHairstyle(response.body)
        }
    }

    /**
     * Deletes a saved hairstyle row owned by the signed-in user.
     */
    suspend fun deleteSavedHairstyle(savedRowId: String): Unit = withContext(Dispatchers.IO) {
        requireConfig()
        val encodedId = URLEncoder.encode(savedRowId, StandardCharsets.UTF_8.name())
        val endpoint = "$baseUrl/rest/v1/saved_hairstyles?id=eq.$encodedId"

        executeAuthenticatedWithRetry { session ->
            val response = executeHttp(
                method = "DELETE",
                urlString = endpoint,
                headers = authenticatedHeaders(session, includeJsonContentType = false),
                body = null,
                connectTimeoutMs = DEFAULT_CONNECT_TIMEOUT_MS,
                readTimeoutMs = DEFAULT_READ_TIMEOUT_MS
            )
            if (response.statusCode !in 200..299) {
                throw mapPostgrestError(response.statusCode, response.body)
            }
        }
    }

    private suspend fun <T> executeAuthenticatedWithRetry(
        block: (SupabaseSession) -> T
    ): T {
        val session = ensureValidSession(forceRefresh = false)
        return try {
            block(session)
        } catch (e: GupitApiException) {
            if (e.kind == GupitErrorKind.UNAUTHORIZED) {
                val refreshed = ensureValidSession(forceRefresh = true)
                block(refreshed)
            } else {
                throw e
            }
        }
    }

    private data class AuthUserInfo(
        val id: String,
        val email: String,
        val isEmailConfirmed: Boolean
    )

    private data class ParsedAuthSession(
        val session: SupabaseSession,
        val isEmailConfirmed: Boolean
    )

    private data class ManilaDayWindow(
        val dayStartIso: String,
        val resetsAtIso: String
    )

    private fun currentManilaDayWindow(): ManilaDayWindow {
        val manilaZone = ZoneId.of("Asia/Manila")
        val nowManila = ZonedDateTime.now(manilaZone)
        val dayStart = nowManila.toLocalDate().atStartOfDay(manilaZone)
        val nextMidnight = dayStart.plusDays(1)
        return ManilaDayWindow(
            dayStartIso = dayStart.format(DateTimeFormatter.ISO_OFFSET_DATE_TIME),
            resetsAtIso = nextMidnight.format(DateTimeFormatter.ISO_OFFSET_DATE_TIME)
        )
    }

    private fun fetchAuthUser(session: SupabaseSession): AuthUserInfo {
        val response = executeHttp(
            method = "GET",
            urlString = "$baseUrl/auth/v1/user",
            headers = authenticatedHeaders(session, includeJsonContentType = false),
            body = null,
            connectTimeoutMs = DEFAULT_CONNECT_TIMEOUT_MS,
            readTimeoutMs = DEFAULT_READ_TIMEOUT_MS
        )
        if (response.statusCode !in 200..299) {
            throw mapAuthError(response.statusCode, response.body)
        }
        return try {
            val userObj = JSONObject(response.body)
            val id = userObj.optNonNullString("id").trim()
            val email = userObj.optNonNullString("email").trim()
            val confirmedAt = userObj.optNullableString("email_confirmed_at")
                ?: userObj.optNullableString("confirmed_at")
            if (id.isBlank()) {
                throw GupitApiException(
                    kind = GupitErrorKind.UNAUTHORIZED,
                    userMessage = "Your session is no longer valid. Please sign in again.",
                    retryable = false,
                    httpStatus = 401
                )
            }
            AuthUserInfo(
                id = id,
                email = email,
                isEmailConfirmed = !confirmedAt.isNullOrBlank()
            )
        } catch (e: GupitApiException) {
            throw e
        } catch (e: JSONException) {
            throw GupitApiException(
                kind = GupitErrorKind.SERVICE_UNAVAILABLE,
                userMessage = "Authentication service returned an unexpected response.",
                retryable = true,
                cause = e
            )
        }
    }

    private fun fetchProfileForSession(session: SupabaseSession): UserProfile {
        val encodedUserId = URLEncoder.encode(session.userId, StandardCharsets.UTF_8.name())
        val endpoint = "$baseUrl/rest/v1/profiles" +
            "?id=eq.$encodedUserId" +
            "&select=id,email,full_name,role,created_at,updated_at"

        val response = executeHttp(
            method = "GET",
            urlString = endpoint,
            headers = authenticatedHeaders(session, includeJsonContentType = false),
            body = null,
            connectTimeoutMs = DEFAULT_CONNECT_TIMEOUT_MS,
            readTimeoutMs = DEFAULT_READ_TIMEOUT_MS
        )
        if (response.statusCode !in 200..299) {
            throw mapPostgrestError(response.statusCode, response.body)
        }

        return parseUserProfile(response.body, fallbackEmail = session.email)
    }

    private fun refreshSession(refreshToken: String): SupabaseSession {
        val payload = JSONObject().apply {
            put("refresh_token", refreshToken)
        }.toString()

        val response = executeHttp(
            method = "POST",
            urlString = "$baseUrl/auth/v1/token?grant_type=refresh_token",
            headers = authEndpointHeaders(),
            body = payload,
            connectTimeoutMs = DEFAULT_CONNECT_TIMEOUT_MS,
            readTimeoutMs = DEFAULT_READ_TIMEOUT_MS
        )
        if (response.statusCode !in 200..299) {
            throw mapAuthError(response.statusCode, response.body)
        }
        return parseVerifiedAuthSession(response.body).session
    }

    private fun authEndpointHeaders(): Map<String, String> = mapOf(
        "apikey" to apiKey,
        "Content-Type" to "application/json",
        "Accept" to "application/json"
    )

    private fun authenticatedHeaders(
        session: SupabaseSession,
        includeJsonContentType: Boolean
    ): Map<String, String> = buildMap {
        put("Authorization", "Bearer ${session.accessToken}")
        put("apikey", apiKey)
        put("Accept", "application/json")
        if (includeJsonContentType) {
            put("Content-Type", "application/json")
        }
    }

    private fun requireConfig() {
        val parsedUri = runCatching { URI(baseUrl) }.getOrNull()
        val hasValidUrl = parsedUri != null &&
            parsedUri.scheme.equals("https", ignoreCase = true) &&
            !parsedUri.host.isNullOrBlank() &&
            parsedUri.userInfo == null &&
            parsedUri.query == null &&
            parsedUri.fragment == null
        if (!hasValidUrl || apiKey.isBlank()) {
            throw GupitApiException(
                kind = GupitErrorKind.MISSING_CONFIG,
                userMessage = "App backend configuration is missing or invalid. Add an HTTPS SUPABASE_URL and SUPABASE_PUBLISHABLE_KEY to local.properties and rebuild.",
                retryable = false
            )
        }
    }

    private data class HttpResponse(
        val statusCode: Int,
        val body: String
    )

    private fun executeHttp(
        method: String,
        urlString: String,
        headers: Map<String, String>,
        body: String?,
        connectTimeoutMs: Int,
        readTimeoutMs: Int
    ): HttpResponse {
        var connection: HttpURLConnection? = null
        return try {
            val url = URL(urlString)
            connection = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = method
                connectTimeout = connectTimeoutMs
                readTimeout = readTimeoutMs
                instanceFollowRedirects = false
                useCaches = false
                doInput = true
                headers.forEach { (key, value) -> setRequestProperty(key, value) }

                if (body != null) {
                    val bodyBytes = body.toByteArray(StandardCharsets.UTF_8)
                    doOutput = true
                    setFixedLengthStreamingMode(bodyBytes.size)
                    outputStream.use { out ->
                        out.write(bodyBytes)
                        out.flush()
                    }
                }
            }

            val status = connection.responseCode
            val stream = if (status in 200..299) {
                connection.inputStream
            } else {
                connection.errorStream
            }
            val responseBody = stream?.use { readBoundedUtf8(it, MAX_RESPONSE_BYTES) }.orEmpty()

            HttpResponse(statusCode = status, body = responseBody)
        } catch (e: CancellationException) {
            throw e
        } catch (e: IOException) {
            throw GupitApiException(
                kind = GupitErrorKind.OFFLINE,
                userMessage = "You appear to be offline or the request timed out. Check your connection and try again.",
                retryable = true,
                cause = e
            )
        } catch (e: Exception) {
            throw GupitApiException(
                kind = GupitErrorKind.UNEXPECTED,
                userMessage = "Unable to complete the network request. Please try again.",
                retryable = true,
                cause = e
            )
        } finally {
            connection?.disconnect()
        }
    }

    private fun parseSignUpResult(body: String, fallbackEmail: String): SignUpResult {
        return try {
            val root = JSONObject(body)
            val sessionObj = root.optJSONObject("session") ?: root
            val userObj = root.optJSONObject("user") ?: sessionObj.optJSONObject("user") ?: root

            // When email confirmations are enabled, Supabase returns a 200 response with empty
            // identities for an email that is already registered.
            val identities = userObj.optJSONArray("identities")
            if (identities != null && identities.length() == 0) {
                throw GupitApiException(
                    kind = GupitErrorKind.USER_ALREADY_EXISTS,
                    userMessage = "An account with this email already exists. Try signing in instead.",
                    retryable = false,
                    errorCode = "user_already_exists"
                )
            }

            val resolvedEmail = userObj.optNonNullString("email").trim().ifBlank { fallbackEmail }
            val accessToken = sessionObj.optNonNullString("access_token").trim()
            val confirmedAt = userObj.optNullableString("email_confirmed_at")
                ?: userObj.optNullableString("confirmed_at")

            if (accessToken.isNotBlank() && !confirmedAt.isNullOrBlank()) {
                val parsed = parseVerifiedAuthSession(body)
                SignUpResult.VerifiedSession(parsed.session)
            } else {
                SignUpResult.NeedsEmailVerification(email = resolvedEmail)
            }
        } catch (e: GupitApiException) {
            throw e
        } catch (_: JSONException) {
            SignUpResult.NeedsEmailVerification(email = fallbackEmail)
        }
    }

    private fun parseVerifiedAuthSession(body: String): ParsedAuthSession {
        return try {
            val root = JSONObject(body)
            val sessionObj = root.optJSONObject("session") ?: root
            val accessToken = sessionObj.optNonNullString("access_token").trim()
            val refreshToken = sessionObj.optNonNullString("refresh_token").trim()
            val userObj = root.optJSONObject("user") ?: sessionObj.optJSONObject("user")
            val userId = userObj?.optNonNullString("id")?.trim().orEmpty()
            val email = userObj?.optNonNullString("email")?.trim().orEmpty()
            val confirmedAt = userObj?.optNullableString("email_confirmed_at")
                ?: userObj?.optNullableString("confirmed_at")

            val expiresAt = sessionObj.optLong("expires_at", 0L).let { raw ->
                if (raw > 0L) {
                    raw
                } else {
                    val expiresIn = sessionObj.optLong("expires_in", 3600L).coerceAtLeast(60L)
                    (System.currentTimeMillis() / 1000L) + expiresIn
                }
            }

            if (accessToken.isBlank() || userId.isBlank()) {
                throw GupitApiException(
                    kind = GupitErrorKind.UNAUTHORIZED,
                    userMessage = "Could not establish a session. Please try again.",
                    retryable = true
                )
            }

            ParsedAuthSession(
                session = SupabaseSession(
                    accessToken = accessToken,
                    refreshToken = refreshToken,
                    userId = userId,
                    email = email,
                    expiresAtEpochSec = expiresAt
                ),
                isEmailConfirmed = !confirmedAt.isNullOrBlank()
            )
        } catch (e: GupitApiException) {
            throw e
        } catch (_: JSONException) {
            throw GupitApiException(
                kind = GupitErrorKind.SERVICE_UNAVAILABLE,
                userMessage = "Authentication service returned an unexpected response.",
                retryable = true
            )
        }
    }

    private fun parseUserProfile(body: String, fallbackEmail: String): UserProfile {
        return try {
            val parsed = JSONTokener(body).nextValue()
            val obj = when (parsed) {
                is JSONArray -> parsed.optJSONObject(0)
                is JSONObject -> parsed
                else -> null
            } ?: throw GupitApiException(
                kind = GupitErrorKind.PROFILE_NOT_FOUND,
                userMessage = "Your account profile could not be loaded. Please sign in again.",
                retryable = true
            )

            val id = obj.optNonNullString("id").trim()
            val email = obj.optNonNullString("email").trim().ifBlank { fallbackEmail }
            val fullName = obj.optNonNullString("full_name").trim()
            val role = UserRole.fromApiValue(obj.optNonNullString("role"))
                ?: throw GupitApiException(
                    kind = GupitErrorKind.PROFILE_NOT_FOUND,
                    userMessage = "Your account role is unrecognized. Contact support.",
                    retryable = false
                )

            if (id.isBlank()) {
                throw GupitApiException(
                    kind = GupitErrorKind.PROFILE_NOT_FOUND,
                    userMessage = "Your account profile is incomplete. Please try again.",
                    retryable = true
                )
            }

            UserProfile(
                id = id,
                email = email,
                fullName = fullName,
                role = role,
                createdAt = obj.optNonNullString("created_at"),
                updatedAt = obj.optNonNullString("updated_at")
            )
        } catch (e: GupitApiException) {
            throw e
        } catch (e: JSONException) {
            throw GupitApiException(
                kind = GupitErrorKind.SERVICE_UNAVAILABLE,
                userMessage = "Could not load account profile. Please try again.",
                retryable = true,
                cause = e
            )
        }
    }

    private fun parseUsageLogCount(body: String): Int {
        return try {
            JSONArray(body).length().coerceAtLeast(0)
        } catch (e: JSONException) {
            throw GupitApiException(
                kind = GupitErrorKind.SERVICE_UNAVAILABLE,
                userMessage = "Could not load daily scan quota.",
                retryable = true,
                cause = e
            )
        }
    }

    private fun parseQuotaObject(quotaObj: JSONObject?): DailyScanQuota? {
        if (quotaObj == null) return null
        val dailyLimit = quotaObj.optInt("daily_limit", DailyScanQuota.DEFAULT_DAILY_LIMIT)
            .coerceAtLeast(1)
        val usedToday = quotaObj.optInt("used_today", 0).coerceAtLeast(0)
        val remaining = if (quotaObj.has("remaining") && !quotaObj.isNull("remaining")) {
            quotaObj.optInt("remaining", (dailyLimit - usedToday).coerceAtLeast(0)).coerceAtLeast(0)
        } else {
            (dailyLimit - usedToday).coerceAtLeast(0)
        }
        val resetsAt = quotaObj.optNonNullString("resets_at").trim()
        return DailyScanQuota(
            dailyLimit = dailyLimit,
            usedToday = usedToday,
            remaining = remaining,
            resetsAt = resetsAt
        )
    }

    private fun parseAnalyzeResponse(body: String): AnalyzeResponse {
        return try {
            val root = JSONObject(body)
            val analysisObj = root.optJSONObject("analysis")
                ?: throw GupitApiException(
                    kind = GupitErrorKind.SERVICE_UNAVAILABLE,
                    userMessage = "Received an incomplete analysis response. Please try again.",
                    retryable = true
                )

            val analysis = FaceAnalysis(
                faceShape = analysisObj.optNonNullString("faceShape"),
                hairType = analysisObj.optNonNullString("hairType"),
                hairDensity = analysisObj.optNonNullString("hairDensity"),
                foreheadHeight = analysisObj.optNonNullString("foreheadHeight"),
                confidence = analysisObj.optDouble("confidence", 0.0).coerceIn(0.0, 1.0)
            )

            val recsArray = root.optJSONArray("recommendations") ?: JSONArray()
            val recommendations = buildList {
                for (i in 0 until recsArray.length()) {
                    val item = recsArray.optJSONObject(i) ?: continue
                    add(
                        HairstyleRecommendation(
                            id = item.optNonNullString("id"),
                            name = item.optNonNullString("name"),
                            localAlias = item.optNonNullString("local_alias")
                                .ifBlank { item.optNonNullString("localAlias") }
                                .trim(),
                            barberScriptTl = item.optNonNullString("barber_script_tl")
                                .ifBlank { item.optNonNullString("barberScriptTl") }
                                .trim(),
                            length = item.optNonNullString("length"),
                            maintenance = item.optNonNullString("maintenance"),
                            description = item.optNonNullString("description"),
                            stylingTips = item.optNonNullString("stylingTips"),
                            imageUrl = item.optNullableString("image_url")
                                ?: item.optNullableString("imageUrl"),
                            matchScore = item.optInt("matchScore", 0).coerceIn(0, 100),
                            whyItFits = item.optNonNullString("whyItFits"),
                            barberNotes = item.optNonNullString("barberNotes")
                        )
                    )
                }
            }

            if (recommendations.isEmpty()) {
                throw GupitApiException(
                    kind = GupitErrorKind.SERVICE_UNAVAILABLE,
                    userMessage = "No hairstyle matches were returned. Please try again.",
                    retryable = true
                )
            }

            val quota = parseQuotaObject(root.optJSONObject("quota"))

            AnalyzeResponse(
                analysis = analysis,
                recommendations = recommendations,
                quota = quota
            )
        } catch (e: GupitApiException) {
            throw e
        } catch (e: JSONException) {
            throw GupitApiException(
                kind = GupitErrorKind.SERVICE_UNAVAILABLE,
                userMessage = "Received a malformed analysis response. Please try again.",
                retryable = true,
                cause = e
            )
        }
    }

    private fun parseSavedHairstylesList(body: String): List<SavedHairstyle> {
        return try {
            val array = JSONArray(body)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    add(parseSavedHairstyleObject(obj))
                }
            }
        } catch (e: JSONException) {
            throw GupitApiException(
                kind = GupitErrorKind.SERVICE_UNAVAILABLE,
                userMessage = "Could not load saved hairstyles. Please try again.",
                retryable = true,
                cause = e
            )
        }
    }

    private fun parseSingleSavedHairstyle(body: String): SavedHairstyle {
        return try {
            val parsed = JSONTokener(body).nextValue()
            val obj = when (parsed) {
                is JSONArray -> parsed.optJSONObject(0)
                is JSONObject -> parsed
                else -> null
            } ?: throw GupitApiException(
                kind = GupitErrorKind.SERVICE_UNAVAILABLE,
                userMessage = "Could not confirm saved hairstyle. Please try again.",
                retryable = true
            )
            parseSavedHairstyleObject(obj)
        } catch (e: GupitApiException) {
            throw e
        } catch (e: JSONException) {
            throw GupitApiException(
                kind = GupitErrorKind.SERVICE_UNAVAILABLE,
                userMessage = "Could not parse saved hairstyle response. Please try again.",
                retryable = true,
                cause = e
            )
        }
    }

    private fun parseSavedHairstyleObject(obj: JSONObject): SavedHairstyle {
        val hairstyleObj = if (obj.has("hairstyles") && !obj.isNull("hairstyles")) {
            obj.optJSONObject("hairstyles")
        } else {
            null
        }
        val details = hairstyleObj?.let { hs ->
            HairstyleDetails(
                id = hs.optNonNullString("id"),
                name = hs.optNonNullString("name"),
                localAlias = hs.optNonNullString("local_alias")
                    .ifBlank { hs.optNonNullString("localAlias") }
                    .trim(),
                barberScriptTl = hs.optNonNullString("barber_script_tl")
                    .ifBlank { hs.optNonNullString("barberScriptTl") }
                    .trim(),
                length = hs.optNonNullString("length"),
                maintenance = hs.optNonNullString("maintenance"),
                description = hs.optNonNullString("description"),
                stylingTips = hs.optNonNullString("styling_tips"),
                imageUrl = hs.optNullableString("image_url")
            )
        }

        return SavedHairstyle(
            id = obj.optNonNullString("id"),
            userId = obj.optNonNullString("user_id"),
            hairstyleId = obj.optNonNullString("hairstyle_id"),
            barberNotes = obj.optNonNullString("barber_notes"),
            createdAt = obj.optNonNullString("created_at"),
            hairstyle = details
        )
    }

    private fun mapAnalyzeError(
        statusCode: Int,
        body: String,
        isProfileOverride: Boolean = false
    ): GupitApiException {
        val root = runCatching { JSONObject(body) }.getOrNull()
        val errorObj = root?.optJSONObject("error")
        val topLevelErrorCode = if (errorObj == null) {
            root?.optNonNullString("error")?.ifBlank { null }
        } else {
            null
        }
        val code = errorObj?.optNonNullString("code")?.ifBlank { null } ?: topLevelErrorCode
        val serverMessage = errorObj?.optNonNullString("message")?.ifBlank { null }
            ?: root?.optNonNullString("message")?.ifBlank { null }
        val parsedQuota = parseQuotaObject(root?.optJSONObject("quota"))

        return when {
            statusCode == 429 && code == "DAILY_LIMIT_REACHED" -> GupitApiException(
                kind = GupitErrorKind.DAILY_LIMIT_REACHED,
                userMessage = serverMessage
                    ?: "You have reached your daily limit of ${DailyScanQuota.DEFAULT_DAILY_LIMIT} AI style scans.",
                retryable = false,
                httpStatus = statusCode,
                errorCode = "DAILY_LIMIT_REACHED",
                quota = parsedQuota ?: DailyScanQuota(
                    dailyLimit = DailyScanQuota.DEFAULT_DAILY_LIMIT,
                    usedToday = DailyScanQuota.DEFAULT_DAILY_LIMIT,
                    remaining = 0,
                    resetsAt = currentManilaDayWindow().resetsAtIso
                )
            )

            statusCode == 401 || code == "UNAUTHORIZED" -> GupitApiException(
                kind = GupitErrorKind.UNAUTHORIZED,
                userMessage = "Your session expired. Please sign in again.",
                retryable = false,
                httpStatus = statusCode,
                errorCode = code ?: "UNAUTHORIZED"
            )

            statusCode == 403 || code == "EMAIL_NOT_VERIFIED" -> GupitApiException(
                kind = GupitErrorKind.EMAIL_NOT_VERIFIED,
                userMessage = serverMessage
                    ?: "Please verify your email address before running an AI style scan.",
                retryable = false,
                httpStatus = statusCode,
                errorCode = code ?: "EMAIL_NOT_VERIFIED"
            )

            statusCode == 422 || code == "NO_FACE_DETECTED" -> GupitApiException(
                kind = GupitErrorKind.NO_FACE_DETECTED,
                userMessage = serverMessage
                    ?: "No clear face was detected in the photo. Please retake in good lighting facing the camera.",
                retryable = false,
                httpStatus = statusCode,
                errorCode = code ?: "NO_FACE_DETECTED"
            )

            statusCode == 429 || code == "UPSTREAM_RATE_LIMITED" -> GupitApiException(
                kind = GupitErrorKind.RATE_LIMITED,
                userMessage = "Our styling service is busy right now. Wait a few seconds and tap Retry.",
                retryable = true,
                httpStatus = statusCode,
                errorCode = code ?: "UPSTREAM_RATE_LIMITED"
            )

            statusCode == 503 || code == "UPSTREAM_UNAVAILABLE" -> GupitApiException(
                kind = GupitErrorKind.SERVICE_UNAVAILABLE,
                userMessage = "Style analysis is temporarily unavailable. Please tap Retry in a moment.",
                retryable = true,
                httpStatus = statusCode,
                errorCode = code ?: "UPSTREAM_UNAVAILABLE"
            )

            statusCode == 400 || statusCode == 413 ||
                code == "INVALID_IMAGE" || code == "INVALID_PAYLOAD" || code == "PAYLOAD_TOO_LARGE" ->
                GupitApiException(
                    kind = GupitErrorKind.INVALID_IMAGE,
                    userMessage = serverMessage ?: if (isProfileOverride) {
                        "Profile selection could not be processed. Please try again."
                    } else {
                        "Photo could not be processed. Please retake a clear front-facing photo."
                    },
                    retryable = false,
                    httpStatus = statusCode,
                    errorCode = code
                )

            statusCode >= 500 -> GupitApiException(
                kind = GupitErrorKind.SERVICE_UNAVAILABLE,
                userMessage = "The analysis server hit a temporary error. Please try again.",
                retryable = true,
                httpStatus = statusCode,
                errorCode = code
            )

            else -> GupitApiException(
                kind = GupitErrorKind.UNEXPECTED,
                userMessage = serverMessage ?: if (isProfileOverride) {
                    "Unable to update recommendations right now. Please try again."
                } else {
                    "Unable to analyze photo right now. Please try again."
                },
                retryable = false,
                httpStatus = statusCode,
                errorCode = code
            )
        }
    }

    private fun mapAuthError(
        statusCode: Int,
        body: String,
        isSignIn: Boolean = false,
        isSignUp: Boolean = false,
        isResend: Boolean = false
    ): GupitApiException {
        val errorJson = runCatching { JSONObject(body) }.getOrNull()
        val code = errorJson?.optNonNullString("error_code")?.ifBlank { null }
            ?: errorJson?.optNonNullString("code")?.ifBlank { null }
            ?: errorJson?.optNonNullString("error")?.ifBlank { null }
        val serverMsg = errorJson?.optNonNullString("msg")?.ifBlank { null }
            ?: errorJson?.optNonNullString("error_description")?.ifBlank { null }
            ?: errorJson?.optNonNullString("message")?.ifBlank { null }
        val normalizedCode = code?.lowercase(Locale.US).orEmpty()
        val normalizedMsg = serverMsg?.lowercase(Locale.US).orEmpty()

        return when {
            normalizedCode == "email_not_confirmed" ||
                normalizedMsg.contains("email not confirmed") ||
                normalizedMsg.contains("confirm your email") -> GupitApiException(
                kind = GupitErrorKind.EMAIL_NOT_VERIFIED,
                userMessage = "Your email is not verified yet. Open the confirmation link sent to your inbox, or resend the verification email.",
                retryable = false,
                httpStatus = statusCode,
                errorCode = code ?: "email_not_confirmed"
            )

            normalizedCode == "invalid_credentials" ||
                normalizedCode == "invalid_grant" ||
                normalizedMsg.contains("invalid login credentials") -> GupitApiException(
                kind = GupitErrorKind.INVALID_CREDENTIALS,
                userMessage = "Incorrect email or password. Please try again.",
                retryable = false,
                httpStatus = statusCode,
                errorCode = code ?: "invalid_credentials"
            )

            normalizedCode == "user_already_exists" ||
                normalizedCode == "email_exists" ||
                normalizedMsg.contains("already registered") ||
                normalizedMsg.contains("already exists") -> GupitApiException(
                kind = GupitErrorKind.USER_ALREADY_EXISTS,
                userMessage = "An account with this email already exists. Try signing in instead.",
                retryable = false,
                httpStatus = statusCode,
                errorCode = code ?: "user_already_exists"
            )

            statusCode == 429 || normalizedCode == "over_email_send_rate_limit" -> GupitApiException(
                kind = GupitErrorKind.RATE_LIMITED,
                userMessage = if (isResend) {
                    "Please wait a moment before requesting another verification email."
                } else {
                    "Too many attempts right now. Please wait a moment and try again."
                },
                retryable = true,
                httpStatus = statusCode,
                errorCode = code
            )

            statusCode >= 500 -> GupitApiException(
                kind = GupitErrorKind.SERVICE_UNAVAILABLE,
                userMessage = "Authentication service is temporarily unavailable. Please try again.",
                retryable = true,
                httpStatus = statusCode,
                errorCode = code
            )

            statusCode == 401 || statusCode == 403 -> GupitApiException(
                kind = GupitErrorKind.UNAUTHORIZED,
                userMessage = serverMsg ?: "Your session is no longer valid. Please sign in again.",
                retryable = false,
                httpStatus = statusCode,
                errorCode = code
            )

            else -> GupitApiException(
                kind = GupitErrorKind.UNEXPECTED,
                userMessage = serverMsg ?: when {
                    isSignIn -> "Unable to sign in right now. Please try again."
                    isSignUp -> "Unable to create your account right now. Please try again."
                    isResend -> "Could not resend the verification email. Please try again."
                    else -> "Authentication request could not be completed. Please try again."
                },
                retryable = true,
                httpStatus = statusCode,
                errorCode = code
            )
        }
    }

    private fun mapPostgrestError(statusCode: Int, body: String): GupitApiException {
        val errorJson = runCatching { JSONObject(body) }.getOrNull()
        val code = errorJson?.optNonNullString("code")?.ifBlank { null }

        return when {
            statusCode == 401 -> GupitApiException(
                kind = GupitErrorKind.UNAUTHORIZED,
                userMessage = "Your session expired. Please sign in again.",
                retryable = false,
                httpStatus = statusCode,
                errorCode = code ?: "UNAUTHORIZED"
            )

            statusCode == 429 -> GupitApiException(
                kind = GupitErrorKind.RATE_LIMITED,
                userMessage = "Service is busy right now. Please wait a moment and try again.",
                retryable = true,
                httpStatus = statusCode,
                errorCode = code
            )

            statusCode >= 500 -> GupitApiException(
                kind = GupitErrorKind.SERVICE_UNAVAILABLE,
                userMessage = "Service is temporarily unavailable. Please try again.",
                retryable = true,
                httpStatus = statusCode,
                errorCode = code
            )

            else -> GupitApiException(
                kind = GupitErrorKind.UNEXPECTED,
                userMessage = "Request could not be completed. Please try again.",
                retryable = false,
                httpStatus = statusCode,
                errorCode = code
            )
        }
    }

    private fun readBoundedUtf8(inputStream: InputStream, maxBytes: Int): String {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(8 * 1024)
        var totalRead = 0
        while (true) {
            val count = inputStream.read(buffer)
            if (count <= 0) break
            totalRead += count
            if (totalRead > maxBytes) {
                throw IOException("Response body exceeded maximum allowed size.")
            }
            output.write(buffer, 0, count)
        }
        return output.toString(StandardCharsets.UTF_8.name())
    }

    private fun buildPreferencesJson(preferences: ScanPreferences): JSONObject? {
        if (!preferences.hasActiveFilters) return null
        return JSONObject().apply {
            preferences.preferredLength.apiValue?.let { put("preferredLength", it) }
            preferences.maintenance.apiValue?.let { put("maintenance", it) }
        }
    }

    private fun JSONObject.optNonNullString(key: String): String =
        if (has(key) && !isNull(key)) optString(key, "") else ""

    private fun JSONObject.optNullableString(key: String): String? =
        if (has(key) && !isNull(key)) {
            optString(key, "").trim().takeIf { it.isNotEmpty() }
        } else {
            null
        }

    companion object {
        private const val ANALYZE_CONNECT_TIMEOUT_MS = 15_000
        private const val ANALYZE_READ_TIMEOUT_MS = 45_000
        private const val DEFAULT_CONNECT_TIMEOUT_MS = 15_000
        private const val DEFAULT_READ_TIMEOUT_MS = 20_000
        private const val MAX_FULL_NAME_LENGTH = 120
        private const val MAX_BARBER_NOTES_LENGTH = 2000
        private const val MAX_RESPONSE_BYTES = 512 * 1024
    }
}
