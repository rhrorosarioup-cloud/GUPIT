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
 * Editable face and hair profile traits matching the exact enum values in `API_CONTRACT.md`.
 */
enum class ProfileTrait(
    val label: String,
    val sheetTitle: String,
    val options: List<String>
) {
    FACE_SHAPE(
        label = "FACE SHAPE",
        sheetTitle = "Face Shape",
        options = listOf("oval", "round", "square", "oblong", "heart", "diamond", "triangle")
    ),
    HAIR_TYPE(
        label = "HAIR TYPE",
        sheetTitle = "Hair Type",
        options = listOf("straight", "wavy", "curly", "coily")
    ),
    HAIR_DENSITY(
        label = "HAIR DENSITY",
        sheetTitle = "Hair Density",
        options = listOf("thin", "medium", "thick")
    ),
    FOREHEAD(
        label = "FOREHEAD",
        sheetTitle = "Forehead",
        options = listOf("low", "average", "high")
    )
}

/**
 * Manually adjusted profile traits sent via `profileOverride` to re-rank recommendations
 * without re-uploading a photo or re-running vision extraction.
 */
data class ProfileOverride(
    val faceShape: String,
    val hairType: String,
    val hairDensity: String,
    val forehead: String
)

/**
 * Optional pre-scan hair length preference matching `API_CONTRACT.md` (`Any` omits the filter).
 */
enum class HairLengthPreference(
    val label: String,
    val apiValue: String?
) {
    ANY(label = "Any", apiValue = null),
    SHORT(label = "Short", apiValue = "short"),
    MEDIUM(label = "Medium", apiValue = "medium"),
    LONG(label = "Long", apiValue = "long")
}

/**
 * Optional pre-scan maintenance preference matching `API_CONTRACT.md` (`Any` omits the filter).
 */
enum class MaintenancePreference(
    val label: String,
    val apiValue: String?
) {
    ANY(label = "Any", apiValue = null),
    LOW(label = "Low", apiValue = "low"),
    MEDIUM(label = "Medium", apiValue = "medium"),
    HIGH(label = "High", apiValue = "high")
}

/**
 * Pre-scan preference filters forwarded as soft filters to `gupit-analyze`.
 */
data class ScanPreferences(
    val preferredLength: HairLengthPreference = HairLengthPreference.ANY,
    val maintenance: MaintenancePreference = MaintenancePreference.ANY
) {
    val hasActiveFilters: Boolean
        get() = preferredLength != HairLengthPreference.ANY ||
            maintenance != MaintenancePreference.ANY
}

/**
 * Ranked hairstyle recommendation hydrated from the catalog with personalized fit copy.
 */
data class HairstyleRecommendation(
    val id: String,
    val name: String,
    val localAlias: String = "",
    val barberScriptTl: String = "",
    val length: String,
    val maintenance: String,
    val description: String,
    val stylingTips: String,
    val imageUrl: String? = null,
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
    val localAlias: String = "",
    val barberScriptTl: String = "",
    val length: String,
    val maintenance: String,
    val description: String,
    val stylingTips: String,
    val imageUrl: String? = null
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
