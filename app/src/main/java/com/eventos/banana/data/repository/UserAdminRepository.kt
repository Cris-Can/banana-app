package com.eventos.banana.data.repository

import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.tasks.await
import com.eventos.banana.core.logging.AppLogger
import com.eventos.banana.data.remote.model.UserProfileDto
import com.eventos.banana.domain.model.UserProfile
import com.google.firebase.functions.FirebaseFunctions
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class UserAdminRepository @Inject constructor(
    private val firestore: FirebaseFirestore,
    private val firebaseFunctions: FirebaseFunctions
) {
    private val users = firestore.collection("users")

    suspend fun reportUser(reporterUid: String, reportedUid: String, reason: String): Result<Unit> {
        return try {
            val report = mapOf(
                "reporterId" to reporterUid,
                "reportedId" to reportedUid,
                "reason" to reason,
                "timestamp" to com.google.firebase.firestore.FieldValue.serverTimestamp(),
                "status" to "PENDING"
            )
            firestore.collection("reports").add(report).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun getPendingReports(): List<Map<String, Any>> {
        return try {
            val snapshot = firestore.collection("reports")
                .whereEqualTo("status", "PENDING")
                .orderBy("timestamp", Query.Direction.DESCENDING)
                .get()
                .await()
            
            snapshot.documents.map { doc ->
                doc.data?.plus("id" to doc.id) ?: emptyMap()
            }
        } catch (e: Exception) {
            AppLogger.e("UserAdminRepository", "Error getting reports", e)
            emptyList()
        }
    }

    suspend fun resolveReport(reportId: String, action: String): Result<Unit> {
        return try {
            firestore.collection("reports").document(reportId)
                .update("status", action) // "RESOLVED" or "IGNORED"
                .await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun banUser(uid: String): Result<Unit> {
        return try {
            users.document(uid).update("banned", true).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
    
    suspend fun unbanUser(uid: String): Result<Unit> {
        return try {
            users.document(uid).update("banned", false).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun generateFounderCode(createdByUid: String, durationDays: Int? = null): Result<String> {
        return try {
            val code = "FOUNDER-" + java.util.UUID.randomUUID().toString().substring(0, 8).uppercase()
            val docData = mutableMapOf(
                "isUsed" to false,
                "type" to "FOUNDER",
                "createdAt" to com.google.firebase.firestore.FieldValue.serverTimestamp(),
                "createdBy" to createdByUid
            )
            
            if (durationDays != null) {
                docData["durationDays"] = durationDays
            }
            
            firestore.collection("invitation_codes").document(code).set(docData).await()
            Result.success(code)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun cleanupUsersDatabase(): Result<String> {
        return try {
            val functions = firebaseFunctions
            val result = functions.getHttpsCallable("cleanupUsersDatabase")
                .call(mapOf("force" to true))
                .await()
            
            @Suppress("UNCHECKED_CAST")
            val data = result.data as? Map<String, Any>
            val message = data?.get("message")?.toString() ?: "Limpieza completada."
            Result.success(message)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun searchUsersForAdmin(query: String): List<UserProfile> {
        if (query.isBlank()) return emptyList()
        return try {
            val snapshot = users.orderBy("nickname")
                .startAt(query)
                .endAt(query + "\uf8ff")
                .limit(20)
                .get()
                .await()
            snapshot.documents.mapNotNull { doc ->
                doc.toObject(UserProfileDto::class.java)?.toDomain()?.copy(uid = doc.id)
            }
        } catch (e: Exception) {
            AppLogger.e("UserAdminRepository", "Error searching users", e)
            emptyList()
        }
    }

    suspend fun setAdminUser(targetUserId: String, isAdmin: Boolean): Result<Unit> {
        return try {
            val result = firebaseFunctions
                .getHttpsCallable("setAdminUser")
                .call(hashMapOf("targetUserId" to targetUserId, "isAdmin" to isAdmin))
                .await()
            @Suppress("UNCHECKED_CAST")
            val data = result.data as? Map<String, Any>
            val message = data?.get("message")?.toString() ?: "Operacion completada."
            Result.success(Unit)
        } catch (e: Exception) {
            AppLogger.e("UserAdminRepository", "Error setting admin", e)
            Result.failure(e)
        }
    }
}
