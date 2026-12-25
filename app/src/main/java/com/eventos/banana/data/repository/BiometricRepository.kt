package com.eventos.banana.data.repository

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.eventos.banana.core.logging.AppLogger
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.functions.FirebaseFunctions
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import java.security.GeneralSecurityException
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class BiometricRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val firebaseFunctions: FirebaseFunctions
) {
    /**
     * Inicialización diferida y segura: si el keystore está corrupto tras un restore
     * (GeneralSecurityException u otro error), no se crashea la inyección Hilt y se
     * degrada a null (biometría deshabilitada).
     */
    private val prefs: SharedPreferences? by lazy {
        try {
            val masterKey = MasterKey.Builder(context)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build()
            EncryptedSharedPreferences.create(
                context,
                "biometric_prefs",
                masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )
        } catch (e: GeneralSecurityException) {
            AppLogger.e(TAG, "No se pudo inicializar EncryptedSharedPreferences (keystore)", e)
            null
        } catch (e: Exception) {
            AppLogger.e(TAG, "Error inesperado inicializando EncryptedSharedPreferences", e)
            null
        }
    }

    companion object {
        private const val TAG = "BiometricRepository"
        private const val KEY_BIOMETRIC_ENABLED = "biometric_enabled"
        private const val KEY_SAVED_EMAIL = "saved_email"
        private const val KEY_REAUTH_TOKEN = "reauth_token"
        private const val KEY_TOKEN_SAVED_AT = "token_saved_at"
        private const val TOKEN_MAX_AGE_MS = 30L * 24 * 60 * 60 * 1000 // 30 days
    }

    fun isBiometricLoginEnabled(): Boolean {
        return try {
            prefs?.getBoolean(KEY_BIOMETRIC_ENABLED, false) ?: false
        } catch (e: Exception) {
            AppLogger.e(TAG, "Failed to read biometric login state", e)
            false
        }
    }

    /**
     * Enables biometric login by requesting a re-auth token from the server
     * and storing it instead of the plaintext password.
     */
    suspend fun setBiometricLoginEnabled(enabled: Boolean, email: String? = null): Boolean {
        return try {
            val encryptedPrefs = prefs ?: return false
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

                encryptedPrefs.edit()
                    .putBoolean(KEY_BIOMETRIC_ENABLED, true)
                    .putString(KEY_SAVED_EMAIL, email)
                    .putString(KEY_REAUTH_TOKEN, token)
                    .putLong(KEY_TOKEN_SAVED_AT, System.currentTimeMillis())
                    .apply()
                true
            } else {
                encryptedPrefs.edit()
                    .putBoolean(KEY_BIOMETRIC_ENABLED, false)
                    .remove(KEY_SAVED_EMAIL)
                    .remove(KEY_REAUTH_TOKEN)
                    .remove(KEY_TOKEN_SAVED_AT)
                    .apply()
                true
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AppLogger.e(TAG, "Failed to update biometric login state", e)
            false
        }
    }

    /**
     * Returns the stored email and re-auth token, or null if not available or expired.
     */
    fun getSavedCredentials(): Pair<String, String>? {
        val encryptedPrefs = prefs ?: return null
        return try {
            val email = encryptedPrefs.getString(KEY_SAVED_EMAIL, null) ?: return null
            val token = encryptedPrefs.getString(KEY_REAUTH_TOKEN, null) ?: return null
            val savedAt = encryptedPrefs.getLong(KEY_TOKEN_SAVED_AT, 0)

            if (System.currentTimeMillis() - savedAt > TOKEN_MAX_AGE_MS) {
                clearCredentials()
                return null
            }

            Pair(email, token)
        } catch (e: Exception) {
            AppLogger.e(TAG, "Failed to read saved biometric credentials", e)
            null
        }
    }

    fun clearCredentials() {
        val encryptedPrefs = prefs ?: return
        try {
            encryptedPrefs.edit()
                .putBoolean(KEY_BIOMETRIC_ENABLED, false)
                .remove(KEY_SAVED_EMAIL)
                .remove(KEY_REAUTH_TOKEN)
                .remove(KEY_TOKEN_SAVED_AT)
                .apply()
        } catch (e: Exception) {
            AppLogger.e(TAG, "Failed to clear biometric credentials", e)
        }
    }
}
