package com.eventos.banana.core.security

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.functions.FirebaseFunctions
import kotlinx.coroutines.tasks.await
import com.eventos.banana.core.logging.AppLogger
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Rate Limit Manager for Android Client
 * 
 * This class manages rate limiting on the client side by:
 * 1. Checking rate limits before performing sensitive actions
 * 2. Caching rate limit status to reduce network calls
 * 3. Providing user-friendly error messages when limits are exceeded
 */
@Singleton
class RateLimitManager @Inject constructor(
    private val firebaseFunctions: FirebaseFunctions,
    private val firebaseAuth: FirebaseAuth
) {
    
    companion object {
        private const val TAG = "RateLimitManager"
        
        // Rate limit actions
        const val ACTION_LOGIN = "login"
        const val ACTION_REGISTER = "register"
        const val ACTION_PROFILE_VIEW = "profileView"
        const val ACTION_SEND_MESSAGE = "sendMessage"
        const val ACTION_EVENT_CREATION = "eventCreation"
        const val ACTION_RATING = "rating"

        // Actions that must fail closed if the rate limit check itself fails
        private val FAIL_CLOSED_ACTIONS = setOf(
            ACTION_LOGIN,
            ACTION_REGISTER,
            "redeemCode",
            "redeemCodeIP",
            "sendMessage",
            "purchaseValidation"
        )
        
        // Cache duration for rate limit status (5 minutes)
        internal const val CACHE_DURATION_MS = 5 * 60 * 1000L
    }
    
    // Cache for rate limit status (thread-safe)
    private val rateLimitCache = ConcurrentHashMap<String, RateLimitStatus>()
    
    /**
     * Check if an action is rate limited.
     * Returns true if the action can proceed, false if rate limited.
     */
    suspend fun checkRateLimit(action: String): RateLimitResult {
        val cacheKey = "${getCurrentUserId()}_$action"
        
        // Check cache first
        val cachedStatus = rateLimitCache[cacheKey]
        if (cachedStatus != null && !cachedStatus.isExpired()) {
            if (!cachedStatus.canProceed) {
                return RateLimitResult(
                    success = false,
                    errorMessage = "Demasiados intentos. Por favor espera antes de volver a intentarlo.",
                    remaining = 0,
                    resetAt = cachedStatus.resetAt
                )
            }
            return RateLimitResult(
                success = true,
                remaining = cachedStatus.remaining,
                resetAt = cachedStatus.resetAt
            )
        }
        
        // Call server to check rate limit
        return try {
            val result = checkRateLimitOnServer(action)
            
            // Update cache
            if (result.success) {
                rateLimitCache[cacheKey] = RateLimitStatus(
                    canProceed = true,
                    remaining = result.remaining ?: 0,
                    resetAt = result.resetAt ?: (System.currentTimeMillis() + 3600000),
                    cachedAt = System.currentTimeMillis()
                )
            } else {
                rateLimitCache[cacheKey] = RateLimitStatus(
                    canProceed = false,
                    remaining = 0,
                    resetAt = result.resetAt ?: (System.currentTimeMillis() + 3600000),
                    cachedAt = System.currentTimeMillis()
                )
            }
            
            result
        } catch (e: Exception) {
            AppLogger.e(e, "$TAG: Error al verificar rate limit para la acción: $action")
            if (action in FAIL_CLOSED_ACTIONS) {
                // Fail closed - denegar acciones sensibles si la verificación falla
                RateLimitResult(
                    success = false,
                    errorMessage = "Servicio no disponible. Intenta de nuevo.",
                    remaining = null,
                    resetAt = null
                )
            } else {
                // Fail open para acciones no sensibles
                RateLimitResult(success = true, remaining = null, resetAt = null)
            }
        }
    }

    /**
     * Call the server-side rate limit check function.
     */
    private suspend fun checkRateLimitOnServer(action: String): RateLimitResult {
        val data = hashMapOf("action" to action)
        
        val result = firebaseFunctions
            .getHttpsCallable("checkRateLimitGuard")
            .call(data)
            .await()
        
        val responseData = result.data as? Map<*, *>
        
        return if (responseData?.get("success") == true) {
            RateLimitResult(
                success = true,
                remaining = (responseData["remaining"] as? Number)?.toInt(),
                resetAt = (responseData["resetAt"] as? Number)?.toLong()
            )
        } else {
            RateLimitResult(
                success = false,
                errorMessage = "Límite de intentos superado",
                remaining = 0,
                resetAt = (responseData?.get("resetAt") as? Number)?.toLong()
            )
        }
    }
    
    
    /**
     * Get current user ID for rate limit tracking.
     * Returns "anonymous" for unauthenticated users.
     */
    private fun getCurrentUserId(): String {
        return firebaseAuth.currentUser?.uid ?: "anonymous"
    }

}

/**
 * Result of a rate limit check.
 */
data class RateLimitResult(
    val success: Boolean,
    val remaining: Int? = null,
    val resetAt: Long? = null,
    val errorMessage: String? = null
) {
    val timeUntilReset: String
        get() {
            if (resetAt == null) return "unknown time"
            val millis = resetAt - System.currentTimeMillis()
            if (millis <= 0) return "now"
            
            val minutes = millis / 60000
            return when {
                minutes < 1 -> "a few seconds"
                minutes < 60 -> "$minutes minute(s)"
                else -> "${minutes / 60} hour(s)"
            }
        }
}

/**
 * Cached rate limit status.
 */
private data class RateLimitStatus(
    val canProceed: Boolean,
    val remaining: Int,
    val resetAt: Long,
    val cachedAt: Long
) {
    fun isExpired(): Boolean {
        return System.currentTimeMillis() - cachedAt > RateLimitManager.CACHE_DURATION_MS
    }
}
