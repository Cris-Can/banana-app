package com.eventos.banana.data.repository

import com.eventos.banana.domain.model.UserProfile
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.Source
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.CancellationException
import com.eventos.banana.core.logging.AppLogger
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class UserMessagingRepository @Inject constructor(
    private val firestore: FirebaseFirestore
) {
    private val users = firestore.collection("users")

    private fun privateDataDocument(userId: String) =
        users.document(userId).collection("private").document("data")

    private suspend fun syncUserPrivateData(userId: String, fields: Map<String, Any?>) {
        if (fields.isEmpty()) return
        try {
            privateDataDocument(userId).set(fields, SetOptions.merge()).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AppLogger.w("UserMessagingRepository", "No se pudo sincronizar users/$userId/private/data: ${e.message}")
        }
    }

    private suspend fun readPrivateFcmToken(userId: String, source: Source): String? {
        return try {
            val snapshot = privateDataDocument(userId).get(source).await()
            if (snapshot.exists()) snapshot.getString("fcmToken") else null
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseFirestoreException) {
            when (e.code) {
                FirebaseFirestoreException.Code.PERMISSION_DENIED,
                FirebaseFirestoreException.Code.UNAUTHENTICATED,
                FirebaseFirestoreException.Code.NOT_FOUND -> null
                else -> {
                    AppLogger.w("UserMessagingRepository", "Error leyendo fcmToken privado: ${e.message}")
                    null
                }
            }
        } catch (e: Exception) {
            AppLogger.w("UserMessagingRepository", "Error inesperado leyendo fcmToken privado: ${e.message}")
            null
        }
    }

    suspend fun saveFcmToken(userId: String, token: String) {
        users.document(userId)
            .set(
                mapOf(
                    "fcmToken" to token
                ),
                SetOptions.merge()
            )
            .await()
        syncUserPrivateData(userId, mapOf("fcmToken" to token))
    }

    suspend fun verifyAndSyncFcmToken(userId: String) {
        try {
            // 1. Get current device token
            val deviceToken = FirebaseMessaging.getInstance()
                .token.await()

            // 2. Get stored token (private/data primero, fallback a raíz; cache first)
            val storedToken = readPrivateFcmToken(userId, Source.CACHE)
                ?: users.document(userId)
                    .get(Source.CACHE)
                    .await()
                    .getString("fcmToken")

            // 3. Compare and sync if different
            if (deviceToken != storedToken) {
                saveFcmToken(userId, deviceToken)
                AppLogger.d("UserMessagingRepository", "🔔 FCM Token SYNCED (was stale). User: $userId")
            } else {
                AppLogger.d("UserMessagingRepository", "🔔 FCM Token OK (matches). User: $userId")
            }
        } catch (e: Exception) {
            // If cache miss, fallback to force save
            try {
                val deviceToken = FirebaseMessaging.getInstance()
                    .token.await()
                saveFcmToken(userId, deviceToken)
                AppLogger.d("UserMessagingRepository", "🔔 FCM Token force-saved (cache miss). User: $userId")
            } catch (e2: Exception) {
                if (e2 is CancellationException) throw e2
                AppLogger.e("UserMessagingRepository", "🔔 FCM Token sync FAILED: ${e2.message}")
            }
        }
    }

    // =====================================================
    // ⚙️ PREFERENCIAS Y NOTIFICACIONES LOCALES FCM
    // =====================================================
    suspend fun saveNotificationPreferences(
        userId: String,
        region: String,
        commune: String,
        eventsInMyCommune: Boolean
    ) {
        users.document(userId)
            .set(
                mapOf(
                    "notificationPreferences" to mapOf(
                        "eventsInMyCommune" to eventsInMyCommune,
                        "region" to region,
                        "commune" to commune
                    )
                ),
                SetOptions.merge()
            )
            .await()
    }

    suspend fun updateNotifyEventsByCommune(uid: String, enabled: Boolean) {
        users.document(uid).update("notifyEventsByCommune", enabled).await()
        syncUserPrivateData(uid, mapOf("notifyEventsByCommune" to enabled))
    }

    suspend fun updateNotifyEventWall(uid: String, enabled: Boolean) {
        users.document(uid).update("notifyEventWall", enabled).await()
        syncUserPrivateData(uid, mapOf("notifyEventWall" to enabled))
    }

    suspend fun syncNotificationTopics(profile: UserProfile) {
        try {
            val messaging = FirebaseMessaging.getInstance()
            
            // 1. Zone Topic (Commune)
            val commune = profile.commune
            if (!commune.isNullOrBlank()) {
                val topicName = "events_${commune.replace(" ", "_")}"
                if (profile.notifyEventsByCommune) {
                    messaging.subscribeToTopic(topicName).await()
                    AppLogger.d("UserMessagingRepository", "Subscribed to Topic: $topicName")
                } else {
                    messaging.unsubscribeFromTopic(topicName).await()
                    AppLogger.d("UserMessagingRepository", "Unsubscribed from Topic: $topicName")
                }
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            AppLogger.e("UserMessagingRepository", "Error syncing topics: ${e.message}")
        }
    }

    suspend fun updateSubscribedCategories(uid: String, categories: List<String>, oldCategories: List<String>) {
        users.document(uid).update("subscribedCategories", categories).await()
        syncUserPrivateData(uid, mapOf("subscribedCategories" to categories))

        categories.filter { !oldCategories.contains(it) }.forEach { topic ->
            FirebaseMessaging.getInstance().subscribeToTopic(topic).await()
        }
        
        oldCategories.filter { !categories.contains(it) }.forEach { topic ->
            FirebaseMessaging.getInstance().unsubscribeFromTopic(topic).await()
        }
    }
}
