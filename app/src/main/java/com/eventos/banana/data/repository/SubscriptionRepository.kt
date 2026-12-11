package com.eventos.banana.data.repository

import com.eventos.banana.data.remote.model.UserProfileDto
import com.eventos.banana.domain.model.UserProfile
import com.eventos.banana.util.AppConstants
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.CancellationException
import java.util.concurrent.TimeUnit
import com.eventos.banana.core.logging.AppLogger
import com.google.firebase.functions.FirebaseFunctions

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
     * Handles Lazy Reset if cycle has passed.
     * @return Result<Boolean> true if allowed, false if limit reached.
     */
    suspend fun canCreateEvent(userId: String): Result<Boolean> {
        return try {
            val user = getUser(userId) ?: return Result.failure(Exception("User not found"))
            val updatedUser = checkAndResetCycle(user)

            if (updatedUser.isGold) {
                Result.success(true)
            } else {
                val effectiveLimit = AppConstants.FREE_USER_EVENT_LIMIT + minOf(updatedUser.adEventsUnlocked, AppConstants.ADS_MAX_UNLOCKS)
                Result.success(updatedUser.eventsCreatedInCycle < effectiveLimit)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
    
    // ... same for canJoinEvent ...

    // --- Private Helpers NO MORE ---
    
    suspend fun getUser(userId: String): UserProfile? {
        return try {
            val snapshot = usersCollection.document(userId).get(com.google.firebase.firestore.Source.SERVER).await()
            snapshot.toObject(UserProfileDto::class.java)?.toDomain()?.copy(uid = userId)
        } catch (e: Exception) {
            null
        }
    }

    /**
     * Checks if the user can join an event.
     * Handles Lazy Reset if cycle has passed.
     */
    suspend fun canJoinEvent(userId: String): Result<Boolean> {
        return try {
            val user = getUser(userId) ?: return Result.failure(Exception("User not found"))
            val updatedUser = checkAndResetCycle(user)

            if (updatedUser.isGold) {
                Result.success(true)
            } else {
                val effectiveLimit = AppConstants.FREE_USER_JOIN_REQUEST_LIMIT + minOf(updatedUser.adEventsUnlocked, AppConstants.ADS_MAX_UNLOCKS)
                Result.success(updatedUser.joinRequestsInCycle < effectiveLimit)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun incrementCreateCount(userId: String) {
        try {
            usersCollection.document(userId).update(
                "eventsCreatedInCycle", com.google.firebase.firestore.FieldValue.increment(1)
            ).await()
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            AppLogger.e(e, "Subscription error")
        }
    }

    suspend fun incrementJoinCount(userId: String) {
        try {
            usersCollection.document(userId).update(
                "joinRequestsInCycle", com.google.firebase.firestore.FieldValue.increment(1)
            ).await()
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            AppLogger.e(e, "Subscription error")
        }
    }



    /**
     * Checks if 30 days have passed since start of cycle.
     * If yes, resets counters in Firestore and returns updated object.
     * If no, returns original object.
     */
    private suspend fun checkAndResetCycle(user: UserProfile): UserProfile {
        val now = System.currentTimeMillis()
        val daysDiff = TimeUnit.MILLISECONDS.toDays(now - user.currentCycleStartDate)

        if (daysDiff >= 30) {
            // Lazy Reset
            val updates = mapOf(
                "currentCycleStartDate" to now,
                "eventsCreatedInCycle" to 0,
                "joinRequestsInCycle" to 0,
                "adEventsUnlocked" to 0,
                "adsWatchedProgress" to 0
            )
            usersCollection.document(user.uid).update(updates).await()
            
            return user.copy(
                currentCycleStartDate = now,
                eventsCreatedInCycle = 0,
                joinRequestsInCycle = 0
            )
        }
        return user
    }

    suspend fun getUserLimitStats(userId: String): UserLimitStats? {
        return try {
            val user = getUser(userId) ?: return null
            val refreshed = checkAndResetCycle(user)
            UserLimitStats(
                subscriptionType = refreshed.subscriptionType,
                eventsCreated = refreshed.eventsCreatedInCycle,
                adsUnlocked = minOf(refreshed.adEventsUnlocked, AppConstants.ADS_MAX_UNLOCKS),
                limit = AppConstants.FREE_USER_EVENT_LIMIT, // The base limit, UI calculates effective
                isFounder = refreshed.isFounder,
                isGold = refreshed.isGold
            )
        } catch (e: Exception) {
            null
        }
    }

    suspend fun getDebugStats(userId: String): String {
        return try {
            val user = getUser(userId) ?: return "User Not Found"
            // Reset just in case to show real "effective" stats
            val refreshed = checkAndResetCycle(user) 
            "Tipo: ${refreshed.subscriptionType}\n" +
            "Creados: ${refreshed.eventsCreatedInCycle} / ${AppConstants.FREE_USER_EVENT_LIMIT + minOf(refreshed.adEventsUnlocked, AppConstants.ADS_MAX_UNLOCKS)}\n" +
            "Extra Ads: ${minOf(refreshed.adEventsUnlocked, AppConstants.ADS_MAX_UNLOCKS)}\n" +
            "Inicio Ciclo: ${java.util.Date(refreshed.currentCycleStartDate)}"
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
     * Records an ad watch.
     * Logic: 2 Ads = 1 Unlock.
     * @return Pair<EventsUnlocked, ProgressToNext>
     */
    suspend fun recordAdWatch(userId: String): Result<Pair<Int, Int>> {
        return try {
            val userRef = usersCollection.document(userId)
            val result = firestore.runTransaction { tx ->
                val snapshot = tx.get(userRef)
                if (!snapshot.exists()) {
                    throw Exception("User not found: $userId")
                }
                val currentProgress = snapshot.getLong("adsWatchedProgress")?.toInt() ?: 0
                val currentUnlocked = snapshot.getLong("adEventsUnlocked")?.toInt() ?: 0
                
                // 🛑 MAX CAP: Removed or increased to 5 for flexibility
                if (currentUnlocked >= AppConstants.ADS_MAX_UNLOCKS) {
                    return@runTransaction Pair(currentUnlocked, currentProgress) // Max 2 extra events/joins
                }

                var newProgress = currentProgress + 1
                var newUnlocked = currentUnlocked
                
                if (newProgress >= AppConstants.ADS_PER_UNLOCK) {
                    newProgress = 0
                    newUnlocked += 1
                }
                
                tx.update(userRef, mapOf(
                    "adsWatchedProgress" to newProgress,
                    "adEventsUnlocked" to newUnlocked
                ))
                
                Pair(newUnlocked, newProgress)
            }.await()
            Result.success(result)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
