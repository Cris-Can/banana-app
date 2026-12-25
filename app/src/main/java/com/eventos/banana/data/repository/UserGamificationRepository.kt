package com.eventos.banana.data.repository

import com.eventos.banana.domain.model.UserProfile
import com.eventos.banana.data.remote.model.UserProfileDto
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.Query
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import com.eventos.banana.core.logging.AppLogger
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class UserGamificationRepository @Inject constructor(
    private val firestore: FirebaseFirestore
) {
    private val users = firestore.collection("users")

    // 📊 ESTADÍSTICAS DE ASISTENCIA
    suspend fun incrementEventsRequested(uid: String) {
        users.document(uid).update("eventsRequestedCount", FieldValue.increment(1)).await()
    }

    suspend fun incrementEventsAttended(uid: String) {
        users.document(uid).update("eventsAttendedCount", FieldValue.increment(1)).await()
    }

    suspend fun incrementEventsCreatedLifetime(uid: String) {
        users.document(uid).update("eventsCreatedLifetime", FieldValue.increment(1)).await()
    }


    // 🏆 GAMIFICATION: Get Top Users (Most Active by Score)
    suspend fun getTopUsers(limit: Int = 20, startAfter: com.google.firebase.firestore.DocumentSnapshot? = null): Result<Pair<List<UserProfile>, com.google.firebase.firestore.DocumentSnapshot?>> {
        return try {
            var query = users
                .orderBy("score", Query.Direction.DESCENDING)
                .limit(limit.toLong())
                
            if (startAfter != null) {
                query = query.startAfter(startAfter)
            }
                
            val snapshot = query.get().await()
            val usersList = snapshot.toObjects(UserProfileDto::class.java).map { it.toDomain() }
            val lastVisible = if (snapshot.size() > 0) snapshot.documents[snapshot.size() - 1] else null
            Result.success(Pair(usersList, lastVisible))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AppLogger.e("UserGamificationRepo", "Error getting top users by score", e)
            if (e.message?.contains("The query requires an index") == true) {
                Result.failure(Exception("El ranking se está configurando. Intenta en unos minutos."))
            } else {
                Result.failure(e)
            }
        }
    }

    // 🏆 REALTIME: Top users by score (snapshot listener)
    fun observeTopUsers(limit: Int = 20): Flow<List<UserProfile>> = callbackFlow {
        val listener = users
            .orderBy("score", Query.Direction.DESCENDING)
            .limit(limit.toLong())
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    AppLogger.e("UserGamificationRepo", "observeTopUsers error", error)
                    if (error.message?.contains("The query requires an index") == true) {
                        close(Exception("El ranking se está configurando. Intenta en unos minutos."))
                    } else {
                        close(error)
                    }
                    return@addSnapshotListener
                }
                val list = snapshot?.toObjects(UserProfileDto::class.java)?.map { it.toDomain() }?.filter { !it.isShadowBanned() } ?: emptyList()
                trySend(list)
            }
        awaitClose { listener.remove() }
    }

    suspend fun getTopUsersByRating(limit: Int = 20, startAfter: com.google.firebase.firestore.DocumentSnapshot? = null): Result<Pair<List<UserProfile>, com.google.firebase.firestore.DocumentSnapshot?>> {
        return try {
            var query = users
                .orderBy("ratingSum", Query.Direction.DESCENDING)
                .limit(limit.toLong())
                
            if (startAfter != null) {
                query = query.startAfter(startAfter)
            }

            val snapshot = query.get().await()
            val usersList = snapshot.toObjects(UserProfileDto::class.java).map { it.toDomain() }.filter { !it.isShadowBanned() }
            val lastVisible = if (snapshot.size() > 0) snapshot.documents[snapshot.size() - 1] else null
            
            Result.success(Pair(usersList, lastVisible))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AppLogger.e("UserGamificationRepo", "Error getting top users by rating", e)
            if (e.message?.contains("The query requires an index") == true) {
                Result.failure(Exception("El ranking se está configurando. Intenta en unos minutos."))
            } else {
                Result.failure(e)
            }
        }
    }

    // ⭐ REALTIME: Top users by rating sum (snapshot listener)
    fun observeTopUsersByRating(limit: Int = 20): Flow<List<UserProfile>> = callbackFlow {
        val listener = users
            .orderBy("ratingSum", Query.Direction.DESCENDING)
            .limit(limit.toLong())
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    AppLogger.e("UserGamificationRepo", "observeTopUsersByRating error", error)
                    if (error.message?.contains("The query requires an index") == true) {
                        close(Exception("El ranking se está configurando. Intenta en unos minutos."))
                    } else {
                        close(error)
                    }
                    return@addSnapshotListener
                }
                val list = snapshot?.toObjects(UserProfileDto::class.java)?.map { it.toDomain() }?.filter { !it.isShadowBanned() } ?: emptyList()
                trySend(list)
            }
        awaitClose { listener.remove() }
    }

}
