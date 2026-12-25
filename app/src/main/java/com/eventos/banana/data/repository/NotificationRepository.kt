package com.eventos.banana.data.repository

import com.eventos.banana.domain.model.AppNotification
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import com.eventos.banana.core.logging.AppLogger

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.functions.FirebaseFunctions
import kotlinx.coroutines.CancellationException
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class NotificationRepository @Inject constructor(
    private val firestore: FirebaseFirestore,
    private val firebaseAuth: FirebaseAuth,
    private val functions: FirebaseFunctions
) {

    private val notificationsCollection = firestore.collection("notifications")
    private val usersCollection = firestore.collection("users")

    fun observeNotifications(userId: String): Flow<List<AppNotification>> =
        callbackFlow {
            AppLogger.d("NotificationRepo", "👁️ Observing notifications for: $userId")

            val listener = notificationsCollection
                .whereEqualTo("userId", userId)
                .addSnapshotListener { snapshot, error ->

                    if (error != null) {
                        AppLogger.e("NotificationRepo", "❌ Listener error: ${error.message}")
                        close(error)
                        return@addSnapshotListener
                    }

                    val notifications = snapshot?.documents?.mapNotNull { doc ->
                        try {
                            doc.toObject(AppNotification::class.java)?.copy(id = doc.id)
                        } catch (e: Exception) {
                            AppLogger.e("NotificationRepo", "💥 Deserialization error for doc ${doc.id}: ${e.message}")
                            // Fallback manual
                            try {
                                val data = doc.data
                                AppNotification(
                                    id = doc.id,
                                    userId = data?.get("userId") as? String ?: "",
                                    title = data?.get("title") as? String ?: "",
                                    message = data?.get("message") as? String ?: "",
                                    eventId = data?.get("eventId") as? String,
                                    fromUserId = data?.get("fromUserId") as? String,
                                    read = data?.get("read") as? Boolean ?: false,
                                    type = com.eventos.banana.domain.model.NotificationType.valueOf(data?.get("type") as? String ?: "GENERIC"),
                                    createdAt = doc.getTimestamp("createdAt")?.toDate()
                                )
                            } catch (e2: Exception) {
                                null
                            }
                        }
                    } ?: emptyList()

                    // Ordenar manualmente para evitar requerir un índice compuesto en Firestore si hay filtros
                    val sorted = notifications.sortedByDescending { it.createdAt?.time ?: 0L }

                    trySend(sorted)
                }

            awaitClose { listener.remove() }
        }

    /**
     * ✅ A9 — Send notification with proper error handling
     * Returns Result to allow callers to handle failures appropriately
     */
    suspend fun sendNotification(notification: AppNotification): Result<Unit> {
        return try {
            val payload = hashMapOf<String, Any?>(
                "userId" to notification.userId,
                "title" to notification.title,
                "message" to notification.message,
                "eventId" to notification.eventId,
                "conversationId" to notification.conversationId,
                "type" to notification.type.name
            )
            functions
                .getHttpsCallable("sendNotificationSecure")
                .call(payload)
                .await()

            AppLogger.d("Notification sent (secure): %s to %s", notification.type.name, notification.userId)
            Result.success(Unit)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            AppLogger.e(e, "Failed to send notification: %s", e.message)
            Result.failure(e)
        }
    }

    suspend fun sendBatchEventNotifications(
        eventId: String,
        recipientIds: List<String>,
        title: String,
        message: String,
        type: com.eventos.banana.domain.model.NotificationType
    ): Result<Unit> {
        return try {
            recipientIds.distinct().chunked(200).forEach { chunk ->
                if (chunk.isNotEmpty()) {
                    val payload = hashMapOf<String, Any>(
                        "eventId" to eventId,
                        "recipientIds" to chunk,
                        "title" to title,
                        "message" to message,
                        "type" to type.name
                    )
                    functions
                        .getHttpsCallable("sendBatchNotificationsSecure")
                        .call(payload)
                        .await()
                }
            }
            Result.success(Unit)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            AppLogger.e(e, "Failed to send batch notifications for event %s", eventId)
            Result.failure(e)
        }
    }
    
    /**
     * 📧 Send notification only if user has enabled the corresponding preference
     * Respects notifyEventsByCommune and notifyByInterest settings
     */
    suspend fun sendNotificationWithPreferences(
        notification: AppNotification,
        requireEventsByCommune: Boolean = false,
        requireByInterest: Boolean = false
    ): Result<Unit> {
        return try {
            // Check user preferences
            val userDoc = usersCollection.document(notification.userId).get().await()
            if (!userDoc.exists()) {
                AppLogger.w("User %s not found for notification", notification.userId)
                return Result.failure(Exception("User not found"))
            }
            
            val userData = userDoc.data ?: emptyMap<String, Any>()
            
            // Check notifyEventsByCommune preference
            if (requireEventsByCommune) {
                val notifyByCommune = userData["notifyEventsByCommune"] as? Boolean ?: false
                if (!notifyByCommune) {
                    AppLogger.d("User %s has notifyEventsByCommune disabled, skipping", notification.userId)
                    return Result.success(Unit) // Success but not sent
                }
            }
            
            // Check notifyByInterest preference
            if (requireByInterest) {
                val notifyByInterest = userData["notifyByInterest"] as? Boolean ?: true // Default true
                if (!notifyByInterest) {
                    AppLogger.d("User %s has notifyByInterest disabled, skipping", notification.userId)
                    return Result.success(Unit) // Success but not sent
                }
            }
            
            // Send the notification
            sendNotification(notification)
        } catch (e: Exception) {
            AppLogger.e(e, "Error checking preferences for notification: %s", e.message)
            Result.failure(e)
        }
    }
    
    /**
     * 📧 Batch send notifications with preference checking
     * Useful for event notifications that should respect user preferences
     */
    suspend fun sendBatchNotificationWithPreferences(
        notifications: List<AppNotification>,
        requireEventsByCommune: Boolean = false,
        requireByInterest: Boolean = false
    ): Result<Int> {
        return try {
            // Get all user IDs
            val userIds = notifications.map { it.userId }.distinct()
            
            // Fetch all user preferences in batch
            val userDocs = mutableMapOf<String, Map<String, Any>>()
            val chunks = userIds.chunked(10) // Firestore 'in' query limit
            
            for (chunk in chunks) {
                val snapshot = usersCollection
                    .whereIn(com.google.firebase.firestore.FieldPath.documentId(), chunk)
                    .get()
                    .await()
                
                snapshot.documents.forEach { doc ->
                    userDocs[doc.id] = doc.data ?: emptyMap()
                }
            }
            
            // Filter notifications based on preferences
            val notificationsToSend = notifications.filter { notification ->
                val userData = userDocs[notification.userId] ?: return@filter true
                
                if (requireEventsByCommune) {
                    val notifyByCommune = userData["notifyEventsByCommune"] as? Boolean ?: false
                    if (!notifyByCommune) return@filter false
                }
                
                if (requireByInterest) {
                    val notifyByInterest = userData["notifyByInterest"] as? Boolean ?: true
                    if (!notifyByInterest) return@filter false
                }
                
                true
            }
            
            // Send filtered notifications
            var sentCount = 0
            for (notification in notificationsToSend) {
                sendNotification(notification).onSuccess { sentCount++ }
            }
            
            AppLogger.d("Batch notification: %d/%d sent", sentCount, notificationsToSend.size)
            Result.success(sentCount)
        } catch (e: Exception) {
            AppLogger.e(e, "Error in batch notification: %s", e.message)
            Result.failure(e)
        }
    }

    // ✅ A9.5 — marcar como leídas
    suspend fun markAllAsRead(userId: String) {
        val snapshot = notificationsCollection
            .whereEqualTo("userId", userId)
            .whereEqualTo("read", false)
            .limit(400)
            .get()
            .await()

        val batch = firestore.batch()

        snapshot.documents.forEach { doc ->
            batch.update(doc.reference, "read", true)
        }

        batch.commit().await()
    }

    suspend fun deleteNotification(notificationId: String) {
        notificationsCollection.document(notificationId).delete().await()
    }
}