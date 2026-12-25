package com.eventos.banana.data.repository

import com.eventos.banana.data.remote.model.UserProfileDto
import com.eventos.banana.domain.model.UserProfile
import com.eventos.banana.util.AppConstants
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.functions.FirebaseFunctions
import kotlinx.coroutines.tasks.await
import com.eventos.banana.core.logging.AppLogger
import kotlinx.coroutines.CancellationException
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SubscriptionRepository @Inject constructor(
    private val firestore: FirebaseFirestore,
    private val functions: FirebaseFunctions
) {
    private val usersCollection = firestore.collection("users")

    data class UserLimitStats(
        val subscriptionType: String,
        val eventsCreated: Int,
        val adsUnlocked: Int,
        val limit: Int,
        val isFounder: Boolean = false,
        val isGold: Boolean = false
    )

    /**
     * Checks if the user can create an event.
     * Los límites y el reset del ciclo los gestiona el servidor
     * (trigger onEventCreatedValidation / recordAdWatchSecure).
     * @return Result<Boolean> true if allowed, false if limit reached.
     */
    suspend fun canCreateEvent(userId: String): Result<Boolean> {
        return try {
            val user = getUser(userId) ?: return Result.failure(Exception("User not found"))

            if (user.isGold) {
                Result.success(true)
            } else {
                val effectiveLimit = AppConstants.FREE_USER_EVENT_LIMIT + minOf(user.adEventsUnlocked, AppConstants.ADS_MAX_UNLOCKS)
                Result.success(user.eventsCreatedInCycle < effectiveLimit)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Checks if the user can join an event.
     */
    suspend fun canJoinEvent(userId: String): Result<Boolean> {
        return try {
            val user = getUser(userId) ?: return Result.failure(Exception("User not found"))

            if (user.isGold) {
                Result.success(true)
            } else {
                val effectiveLimit = AppConstants.FREE_USER_JOIN_REQUEST_LIMIT + minOf(user.adEventsUnlocked, AppConstants.ADS_MAX_UNLOCKS)
                Result.success(user.joinRequestsInCycle < effectiveLimit)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun getUser(userId: String): UserProfile? {
        return try {
            val snapshot = usersCollection.document(userId).get(com.google.firebase.firestore.Source.SERVER).await()
            snapshot.toObject(UserProfileDto::class.java)?.toDomain()?.copy(uid = userId)
        } catch (e: Exception) {
            null
        }
    }

    suspend fun getUserLimitStats(userId: String): UserLimitStats? {
        return try {
            val user = getUser(userId) ?: return null
            UserLimitStats(
                subscriptionType = user.subscriptionType,
                eventsCreated = user.eventsCreatedInCycle,
                adsUnlocked = minOf(user.adEventsUnlocked, AppConstants.ADS_MAX_UNLOCKS),
                limit = AppConstants.FREE_USER_EVENT_LIMIT, // The base limit, UI calculates effective
                isFounder = user.isFounder,
                isGold = user.isGold
            )
        } catch (e: Exception) {
            null
        }
    }

    suspend fun getDebugStats(userId: String): String {
        return try {
            val user = getUser(userId) ?: return "User Not Found"
            "Tipo: ${user.subscriptionType}\n" +
            "Creados: ${user.eventsCreatedInCycle} / ${AppConstants.FREE_USER_EVENT_LIMIT + minOf(user.adEventsUnlocked, AppConstants.ADS_MAX_UNLOCKS)}\n" +
            "Extra Ads: ${minOf(user.adEventsUnlocked, AppConstants.ADS_MAX_UNLOCKS)}\n" +
            "Inicio Ciclo: ${java.util.Date(user.currentCycleStartDate)}"
        } catch (e: Exception) {
            "Error stats: ${e.message}"
        }
    }

    suspend fun updateSubscriptionType(userId: String, type: String) {
        try {
            val gold = type == "GOLD"

            // Protección Founder (doble check, server-side también valida)
            if (!gold) {
                val snapshot = usersCollection.document(userId).get().await()
                val isFounder = snapshot.getBoolean("isFounder") == true
                if (isFounder) {
                    AppLogger.w("Blocked attempt to downgrade Founder $userId")
                    return
                }
            }

            // Llamar a Cloud Function (requiere permisos de admin)
            functions.getHttpsCallable("setDebugSubscription")
                .call(hashMapOf(
                    "targetUserId" to userId,
                    "gold" to gold
                ))
                .await()
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            AppLogger.e(e, "setDebugSubscription failed: ${e.message}")
        }
    }

    /**
     * Registra un watch de anuncio (rewarded ad) vía Cloud Function server-side.
     *
     * Lógica server-side (recordAdWatchSecure):
     * - Cap de ADS_MAX_UNLOCKS desbloqueos por ciclo; cada ADS_PER_UNLOCK
     *   anuncios consecutivos entregan 1 desbloqueo extra.
     * @return Pair<Boolean, Int> (unlocked, progress) para el mapeo de UI.
     */
    suspend fun recordAdWatchSecure(userId: String): Result<Pair<Boolean, Int>> {
        return try {
            val response = functions.getHttpsCallable("recordAdWatchSecure")
                .call(hashMapOf<String, Any>())
                .await()
            val data = response.data as? Map<*, *>
            if (data == null || data["success"] != true) {
                return Result.failure(Exception("recordAdWatchSecure falló"))
            }
            val unlocked = (data["unlocked"] as? Boolean) ?: false
            val progress = ((data["progress"] as? Number)?.toInt()) ?: 0
            Result.success(Pair(unlocked, progress))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
