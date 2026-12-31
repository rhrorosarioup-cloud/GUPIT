package com.group5.gupit.data

import android.content.Context
import android.content.SharedPreferences

/**
 * Local persistence for authenticated Supabase session credentials using app-private preferences.
 */
class SupabaseSessionStore(context: Context) {
    private val prefs: SharedPreferences = context.applicationContext.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE
    )

    fun load(): SupabaseSession? {
        val accessToken = prefs.getString(KEY_ACCESS_TOKEN, null)?.trim().orEmpty()
        val refreshToken = prefs.getString(KEY_REFRESH_TOKEN, null)?.trim().orEmpty()
        val userId = prefs.getString(KEY_USER_ID, null)?.trim().orEmpty()
        val email = prefs.getString(KEY_EMAIL, null)?.trim().orEmpty()
        val expiresAtEpochSec = prefs.getLong(KEY_EXPIRES_AT_EPOCH_SEC, 0L)

        if (accessToken.isBlank() || userId.isBlank() || expiresAtEpochSec <= 0L) {
            return null
        }

        return SupabaseSession(
            accessToken = accessToken,
            refreshToken = refreshToken,
            userId = userId,
            email = email,
            expiresAtEpochSec = expiresAtEpochSec
        )
    }

    fun save(session: SupabaseSession) {
        prefs.edit()
            .putString(KEY_ACCESS_TOKEN, session.accessToken)
            .putString(KEY_REFRESH_TOKEN, session.refreshToken)
            .putString(KEY_USER_ID, session.userId)
            .putString(KEY_EMAIL, session.email)
            .putLong(KEY_EXPIRES_AT_EPOCH_SEC, session.expiresAtEpochSec)
            .apply()
    }

    fun isExpired(
        session: SupabaseSession,
        nowEpochSec: Long = System.currentTimeMillis() / 1000L
    ): Boolean = nowEpochSec + EXPIRY_BUFFER_SECONDS >= session.expiresAtEpochSec

    fun clear() {
        prefs.edit().clear().apply()
    }

    companion object {
        private const val PREFS_NAME = "gupit_supabase_session"
        private const val KEY_ACCESS_TOKEN = "access_token"
        private const val KEY_REFRESH_TOKEN = "refresh_token"
        private const val KEY_USER_ID = "user_id"
        private const val KEY_EMAIL = "email"
        private const val KEY_EXPIRES_AT_EPOCH_SEC = "expires_at_epoch_sec"
        const val EXPIRY_BUFFER_SECONDS = 60L
    }
}
