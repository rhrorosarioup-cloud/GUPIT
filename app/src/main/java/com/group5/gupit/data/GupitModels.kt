package com.group5.gupit.data

/**
 * Facial and hair traits extracted by the backend analysis pipeline.
 */
data class FaceAnalysis(
    val faceShape: String,
    val hairType: String,
    val hairDensity: String,
    val foreheadHeight: String,
    val confidence: Double
)

/**
 * Ranked hairstyle recommendation hydrated from the catalog with personalized fit copy.
 */
data class HairstyleRecommendation(
    val id: String,
    val name: String,
    val length: String,
    val maintenance: String,
    val description: String,
    val stylingTips: String,
    val matchScore: Int,
    val whyItFits: String,
    val barberNotes: String
)

/**
 * Full response payload returned by `POST /functions/v1/gupit-analyze`.
 */
data class AnalyzeResponse(
    val analysis: FaceAnalysis,
    val recommendations: List<HairstyleRecommendation>
)

/**
 * Catalog hairstyle metadata embedded in saved hairstyle queries.
 */
data class HairstyleDetails(
    val id: String,
    val name: String,
    val length: String,
    val maintenance: String,
    val description: String,
    val stylingTips: String
)

/**
 * A user-bookmarked hairstyle row from `public.saved_hairstyles`.
 */
data class SavedHairstyle(
    val id: String,
    val userId: String,
    val hairstyleId: String,
    val barberNotes: String,
    val createdAt: String,
    val hairstyle: HairstyleDetails? = null
)

/**
 * Persisted Supabase anonymous session credentials.
 */
data class SupabaseSession(
    val accessToken: String,
    val refreshToken: String,
    val userId: String,
    val expiresAtEpochSec: Long
) {
    override fun toString(): String =
        "SupabaseSession(userId=$userId, expiresAtEpochSec=$expiresAtEpochSec, accessToken=<redacted>, refreshToken=<redacted>)"
}

/**
 * Typed client/backend error categories mapped to user-facing states.
 */
enum class GupitErrorKind {
    OFFLINE,
    RATE_LIMITED,
    SERVICE_UNAVAILABLE,
    NO_FACE_DETECTED,
    INVALID_IMAGE,
    UNAUTHORIZED,
    MISSING_CONFIG,
    UNEXPECTED
}

/**
 * Structured exception thrown by [SupabaseApiClient] and [ImagePayloadEncoder].
 */
class GupitApiException(
    val kind: GupitErrorKind,
    val userMessage: String,
    val retryable: Boolean = false,
    val httpStatus: Int? = null,
    val errorCode: String? = null,
    cause: Throwable? = null
) : Exception(userMessage, cause)
