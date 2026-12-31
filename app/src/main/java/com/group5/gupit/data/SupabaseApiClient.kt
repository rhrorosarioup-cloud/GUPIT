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

    /**
     * Ensures a non-expired anonymous Supabase session exists, refreshing or signing up as needed.
     */
    suspend fun ensureValidSession(forceRefresh: Boolean = false): SupabaseSession =
        withContext(Dispatchers.IO) {
            sessionMutex.withLock {
                requireConfig()

                val existing = sessionStore.load()
                if (!forceRefresh && existing != null && !sessionStore.isExpired(existing)) {
                    return@withLock existing
                }

                if (existing != null && existing.refreshToken.isNotBlank()) {
                    try {
                        val refreshed = refreshSession(existing.refreshToken)
                        sessionStore.save(refreshed)
                        return@withLock refreshed
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: GupitApiException) {
                        if (e.kind == GupitErrorKind.OFFLINE) {
                            throw e
                        }
                        sessionStore.clear()
                    }
                } else if (existing != null) {
                    sessionStore.clear()
                }

                val created = signInAnonymously()
                sessionStore.save(created)
                created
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
     * Fetches the authenticated user's saved hairstyles ordered newest first.
     */
    suspend fun fetchSavedHairstyles(): List<SavedHairstyle> = withContext(Dispatchers.IO) {
        requireConfig()
        val endpoint = "$baseUrl/rest/v1/saved_hairstyles" +
            "?select=id,user_id,hairstyle_id,barber_notes,created_at," +
            "hairstyles(id,name,local_alias,barber_script_tl,length,maintenance,description,styling_tips,image_url)" +
            "&order=created_at.desc"

        executeAuthenticatedWithRetry { session ->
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
     * Bookmarks a recommended hairstyle for the current anonymous user.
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
     * Deletes a saved hairstyle row owned by the current user.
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
        return parseAuthSession(response.body)
    }

    private fun signInAnonymously(): SupabaseSession {
        val response = executeHttp(
            method = "POST",
            urlString = "$baseUrl/auth/v1/signup",
            headers = authEndpointHeaders(),
            body = "{}",
            connectTimeoutMs = DEFAULT_CONNECT_TIMEOUT_MS,
            readTimeoutMs = DEFAULT_READ_TIMEOUT_MS
        )
        if (response.statusCode !in 200..299) {
            throw mapAuthError(response.statusCode, response.body)
        }
        return parseAuthSession(response.body)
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

    private fun parseAuthSession(body: String): SupabaseSession {
        return try {
            val root = JSONObject(body)
            val sessionObj = root.optJSONObject("session") ?: root
            val accessToken = sessionObj.optNonNullString("access_token").trim()
            val refreshToken = sessionObj.optNonNullString("refresh_token").trim()
            val userObj = root.optJSONObject("user") ?: sessionObj.optJSONObject("user")
            val userId = userObj?.optNonNullString("id")?.trim().orEmpty()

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

            SupabaseSession(
                accessToken = accessToken,
                refreshToken = refreshToken,
                userId = userId,
                expiresAtEpochSec = expiresAt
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

            AnalyzeResponse(
                analysis = analysis,
                recommendations = recommendations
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
        val errorObj = runCatching { JSONObject(body).optJSONObject("error") }.getOrNull()
        val code = errorObj?.optNonNullString("code")?.ifBlank { null }
        val serverMessage = errorObj?.optNonNullString("message")?.ifBlank { null }

        return when {
            statusCode == 401 || code == "UNAUTHORIZED" -> GupitApiException(
                kind = GupitErrorKind.UNAUTHORIZED,
                userMessage = "Your session expired. Please try again.",
                retryable = true,
                httpStatus = statusCode,
                errorCode = code ?: "UNAUTHORIZED"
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

    private fun mapAuthError(statusCode: Int, body: String): GupitApiException {
        val errorJson = runCatching { JSONObject(body) }.getOrNull()
        val code = errorJson?.optNonNullString("error_code")?.ifBlank { null }
            ?: errorJson?.optNonNullString("code")?.ifBlank { null }

        return when {
            statusCode == 429 -> GupitApiException(
                kind = GupitErrorKind.RATE_LIMITED,
                userMessage = "Too many requests right now. Please wait a moment and try again.",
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
                userMessage = "Could not authorize app session. Check your Supabase publishable key configuration.",
                retryable = false,
                httpStatus = statusCode,
                errorCode = code
            )

            else -> GupitApiException(
                kind = GupitErrorKind.UNEXPECTED,
                userMessage = "Could not start an anonymous session. Please try again.",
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
                userMessage = "Your session expired. Please try again.",
                retryable = true,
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
                userMessage = "Saved styles service is temporarily unavailable. Please try again.",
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
        private const val MAX_BARBER_NOTES_LENGTH = 2000
        private const val MAX_RESPONSE_BYTES = 512 * 1024
    }
}
