package com.eventos.banana.data.repository

import android.content.Context
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.functions.FirebaseFunctions
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class BiometricRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val firebaseFunctions: FirebaseFunctions
) {
    private val masterKey = MasterKey.Builder(context)
        .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
        .build()

    private val prefs = EncryptedSharedPreferences.create(
        context,
        "biometric_prefs",
        masterKey,
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
    )

    companion object {
        private const val KEY_BIOMETRIC_ENABLED = "biometric_enabled"
        private const val KEY_SAVED_EMAIL = "saved_email"
        private const val KEY_REAUTH_TOKEN = "reauth_token"
        private const val KEY_TOKEN_SAVED_AT = "token_saved_at"
        private const val TOKEN_MAX_AGE_MS = 30L * 24 * 60 * 60 * 1000 // 30 days
    }

    fun isBiometricLoginEnabled(): Boolean {
        return prefs.getBoolean(KEY_BIOMETRIC_ENABLED, false)
    }

    /**
     * Enables biometric login by requesting a re-auth token from the server
     * and storing it instead of the plaintext password.
     */
    suspend fun setBiometricLoginEnabled(enabled: Boolean, email: String? = null): Boolean {
        return try {
            if (enabled) {
                val result = firebaseFunctions
                    .getHttpsCallable("issueReauthToken")
                    .call(hashMapOf<String, Any>())
                    .await()

                @Suppress("UNCHECKED_CAST")
                val data = result.data as? Map<String, Any>
                val token = data?.get("token") as? String

                if (token.isNullOrBlank()) {
                    return false
                }

                prefs.edit()
                    .putBoolean(KEY_BIOMETRIC_ENABLED, true)
                    .putString(KEY_SAVED_EMAIL, email)
                    .putString(KEY_REAUTH_TOKEN, token)
                    .putLong(KEY_TOKEN_SAVED_AT, System.currentTimeMillis())
                    .apply()
                true
            } else {
                prefs.edit()
                    .putBoolean(KEY_BIOMETRIC_ENABLED, false)
                    .remove(KEY_SAVED_EMAIL)
                    .remove(KEY_REAUTH_TOKEN)
                    .remove(KEY_TOKEN_SAVED_AT)
                    .apply()
                true
            }
        } catch (e: Exception) {
            false
        }
    }

    /**
     * Returns the stored email and re-auth token, or null if not available or expired.
     */
    fun getSavedCredentials(): Pair<String, String>? {
        val email = prefs.getString(KEY_SAVED_EMAIL, null) ?: return null
        val token = prefs.getString(KEY_REAUTH_TOKEN, null) ?: return null
        val savedAt = prefs.getLong(KEY_TOKEN_SAVED_AT, 0)

        if (System.currentTimeMillis() - savedAt > TOKEN_MAX_AGE_MS) {
            clearCredentials()
            return null
        }

        return Pair(email, token)
    }

    fun clearCredentials() {
        prefs.edit()
            .putBoolean(KEY_BIOMETRIC_ENABLED, false)
            .remove(KEY_SAVED_EMAIL)
            .remove(KEY_REAUTH_TOKEN)
            .remove(KEY_TOKEN_SAVED_AT)
            .apply()
    }
}
