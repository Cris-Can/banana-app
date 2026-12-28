package com.eventos.banana.data.repository

import com.eventos.banana.core.logging.AppLogger
import com.eventos.banana.domain.model.UserProfile
import com.eventos.banana.data.remote.model.UserProfileDto
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.Source
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.CancellationException
import javax.inject.Inject

class UserCoreRepository @Inject constructor(
    private val firestore: FirebaseFirestore
) {
    private val users = firestore.collection("users")

    private fun privateDataDocument(uid: String) =
        users.document(uid).collection("private").document("data")

    private fun isCurrentUser(uid: String): Boolean {
        return try {
            FirebaseAuth.getInstance().currentUser?.uid == uid
        } catch (e: Exception) {
            false
        }
    }

    private fun userPrivateData(profile: UserProfile): Map<String, Any?> = mapOf(
        "email" to profile.email,
        "birthDate" to profile.birthDate,
        "age" to profile.age,
        "latitude" to profile.latitude,
        "longitude" to profile.longitude,
        "searchRadiusKm" to profile.searchRadiusKm,
        "fcmToken" to profile.fcmToken,
        "blockedUsers" to profile.blockedUsers,
        "savedEventIds" to profile.savedEventIds,
        "invitationCode" to profile.invitationCode,
        "appTheme" to profile.appTheme,
        "notifyEventsByCommune" to profile.notifyEventsByCommune,
        "notifyEventWall" to profile.notifyEventWall,
        "notifyByInterest" to profile.notifyByInterest,
        "notificationsReady" to profile.notificationsReady,
        "notificationRetentionDays" to profile.notificationRetentionDays,
        "subscribedCategories" to profile.subscribedCategories
    )

    private suspend fun syncUserPrivateData(uid: String, fields: Map<String, Any?>) {
        if (fields.isEmpty()) return
        try {
            privateDataDocument(uid).set(fields, SetOptions.merge()).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AppLogger.w("UserCoreRepository", "No se pudo sincronizar users/$uid/private/data: ${e.message}")
        }
    }

    private suspend fun readUserPrivateData(
        uid: String,
        source: Source = Source.DEFAULT
    ): Map<String, Any?>? {
        return try {
            val snapshot = privateDataDocument(uid).get(source).await()
            if (snapshot.exists()) snapshot.data else null
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseFirestoreException) {
            when (e.code) {
                FirebaseFirestoreException.Code.PERMISSION_DENIED,
                FirebaseFirestoreException.Code.UNAUTHENTICATED,
                FirebaseFirestoreException.Code.NOT_FOUND -> null
                else -> {
                    AppLogger.w("UserCoreRepository", "Error leyendo users/$uid/private/data: ${e.message}")
                    null
                }
            }
        } catch (e: Exception) {
            AppLogger.w("UserCoreRepository", "Error inesperado leyendo users/$uid/private/data: ${e.message}")
            null
        }
    }

    suspend fun saveUserProfile(profile: UserProfile): Result<Unit> {
        return try {
            val dto = UserProfileDto.fromDomain(profile)
            users.document(profile.uid).set(buildUserRootData(dto)).await()
            syncUserPrivateData(profile.uid, userPrivateData(profile))
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AppLogger.e("UserCoreRepository", "Error saving profile", e)
            Result.failure(e)
        }
    }

    suspend fun getUserProfile(uid: String, forceRefresh: Boolean = false): UserProfile? {
        return try {
            val source = if (forceRefresh) Source.SERVER else Source.DEFAULT
            val snapshot = users.document(uid).get(source).await()
            val profile = snapshot.toObject(UserProfileDto::class.java)?.toDomain()?.copy(uid = uid)
                ?: return null
            val includePrivate = isCurrentUser(uid)
            val privateData = if (includePrivate) readUserPrivateData(uid, source) else null
            mergeUserPrivateProfile(profile, privateData, includePrivate)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AppLogger.e("UserCoreRepository", "Error getting profile for $uid", e)
            null
        }
    }

    suspend fun getUsers(uids: List<String>): List<UserProfile> {
        if (uids.isEmpty()) return emptyList()
        val chunks = uids.distinct().chunked(10)
        val allUsers = mutableListOf<UserProfile>()
        try {
            for (chunk in chunks) {
                val snapshot = users
                    .whereIn(com.google.firebase.firestore.FieldPath.documentId(), chunk)
                    .get()
                    .await()
                val chunkUsers = snapshot.documents.mapNotNull { doc ->
                    doc.toObject(UserProfileDto::class.java)?.toDomain()?.copy(uid = doc.id)
                }
                allUsers.addAll(chunkUsers)
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            AppLogger.e("UserCoreRepository", "Error batch fetching users", e)
        }
        return allUsers
    }

    suspend fun updateNickname(uid: String, nickname: String) {
        users.document(uid).update("nickname", nickname).await()
    }

    fun observeUserProfile(uid: String): Flow<UserProfile> = callbackFlow {
        val includePrivate = isCurrentUser(uid)
        var latestRoot: UserProfile? = null
        var latestPrivateData: Map<String, Any?>? = null
        var privateSettled = !includePrivate

        fun emitMergedIfReady() {
            val root = latestRoot ?: return
            if (!privateSettled) return
            trySend(mergeUserPrivateProfile(root, latestPrivateData, includePrivate))
        }

        // Se registra primero private/data para combinarlo con el snapshot raíz.
        // Para perfiles de otros usuarios ni siquiera se intenta leer.
        val privateRegistration = if (includePrivate) {
            privateDataDocument(uid).addSnapshotListener { snapshot, error ->
                if (error != null) {
                    when (error.code) {
                        FirebaseFirestoreException.Code.PERMISSION_DENIED,
                        FirebaseFirestoreException.Code.UNAUTHENTICATED,
                        FirebaseFirestoreException.Code.NOT_FOUND -> Unit
                        else -> AppLogger.w(
                            "UserCoreRepository",
                            "Error observando users/$uid/private/data: ${error.message}"
                        )
                    }
                    latestPrivateData = null
                } else {
                    latestPrivateData = if (snapshot != null && snapshot.exists()) snapshot.data else null
                }
                privateSettled = true
                emitMergedIfReady()
            }
        } else {
            null
        }

        val registration = users.document(uid).addSnapshotListener { snapshot, error ->
            if (error != null) {
                close(error)
                return@addSnapshotListener
            }
            if (snapshot == null || !snapshot.exists()) {
                AppLogger.w("UserCoreRepository", "Profile document not found for uid=$uid, waiting for creation...")
                return@addSnapshotListener
            }
            val profile = snapshot.toObject(UserProfileDto::class.java)?.toDomain()?.copy(uid = uid)
            if (profile != null) {
                latestRoot = profile
                emitMergedIfReady()
            } else {
                AppLogger.e("UserCoreRepository", "Failed to deserialize profile for uid=$uid, raw data: ${snapshot.data?.keys}")
            }
        }
        awaitClose {
            registration.remove()
            privateRegistration?.remove()
        }
    }

    suspend fun updateLocation(uid: String, region: String, commune: String, country: String? = null, lat: Double? = null, lng: Double? = null, geohash: String? = null) {
        // En raíz solo ubicación aproximada; lat/lng exactas se guardan en private/data.
        val updates = mutableMapOf<String, Any>("region" to region, "commune" to commune)
        if (country != null) updates["country"] = country
        if (geohash != null) updates["geohash"] = geohash
        users.document(uid).update(updates).await()
        val privateUpdates = mutableMapOf<String, Any?>()
        if (lat != null) privateUpdates["latitude"] = lat
        if (lng != null) privateUpdates["longitude"] = lng
        syncUserPrivateData(uid, privateUpdates)
    }

    suspend fun updateSearchRadius(uid: String, radiusKm: Int) {
        users.document(uid).update("searchRadiusKm", radiusKm).await()
        syncUserPrivateData(uid, mapOf("searchRadiusKm" to radiusKm))
    }

    suspend fun updateVerificationStatus(uid: String, verified: Boolean) {
        users.document(uid).set(mapOf("isVerified" to verified), SetOptions.merge()).await()
    }

    suspend fun updateSocialProfile(uid: String, aboutMe: String, interests: List<String>) {
        users.document(uid).update(mapOf("aboutMe" to aboutMe, "interests" to interests)).await()
    }

    suspend fun updateNotificationsReady(uid: String, ready: Boolean) {
        users.document(uid).update("notificationsReady", ready).await()
        syncUserPrivateData(uid, mapOf("notificationsReady" to ready))
    }

    suspend fun updateAppTheme(uid: String, theme: String) {
        users.document(uid).update("appTheme", theme).await()
        syncUserPrivateData(uid, mapOf("appTheme" to theme))
    }

    suspend fun updateProfileVisibility(uid: String, visible: Boolean) {
        users.document(uid).update("isProfileVisible", visible).await()
    }

    suspend fun updateNotificationRetentionDays(uid: String, days: Int) {
        users.document(uid).update("notificationRetentionDays", days).await()
        syncUserPrivateData(uid, mapOf("notificationRetentionDays" to days))
    }

    suspend fun searchUsers(query: String): List<UserProfile> {
        if (query.isBlank()) return emptyList()
        return try {
            val snapshot = users.orderBy("nickname").startAt(query).endAt(query + "\uf8ff").limit(20).get().await()
            snapshot.documents.mapNotNull { doc -> doc.toObject(UserProfileDto::class.java)?.toDomain()?.copy(uid = doc.id) }.filter { !it.isShadowBanned() && it.isProfileVisible }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            emptyList()
        }
    }

    suspend fun getUsersByRegion(region: String, excludeUid: String): List<UserProfile> {
        return try {
            val snapshot = users.whereEqualTo("region", region)
                .whereEqualTo("isProfileVisible", true)
                .limit(50).get().await()
            snapshot.documents.mapNotNull { doc -> doc.toObject(UserProfileDto::class.java)?.toDomain()?.copy(uid = doc.id) }.filter { it.uid != excludeUid }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            emptyList()
        }
    }

    suspend fun getUsersByCommune(commune: String, excludeUid: String): List<UserProfile> {
        return try {
            val snapshot = users.whereEqualTo("commune", commune)
                .whereEqualTo("isProfileVisible", true)
                .limit(50).get().await()
            snapshot.documents.mapNotNull { doc -> doc.toObject(UserProfileDto::class.java)?.toDomain()?.copy(uid = doc.id) }.filter { it.uid != excludeUid }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            emptyList()
        }
    }

    /**
     * Búsqueda por proximidad usando Geohash (Escalable y Económico)
     */
    suspend fun getUsersByProximity(geohash: String, excludeUid: String, limit: Int = 30, precision: Int = 4): List<UserProfile> {
        if (geohash.isBlank()) return emptyList()
        return try {
            val prefix = geohash.take(precision)
            val snapshot = users
                .orderBy("geohash")
                .startAt(prefix)
                .endAt(prefix + "\uf8ff")
                .limit(limit.toLong() * 2)
                .get()
                .await()
            
            snapshot.documents.mapNotNull { doc -> 
                doc.toObject(UserProfileDto::class.java)?.toDomain()?.copy(uid = doc.id) 
            }.filter { it.uid != excludeUid && it.isProfileVisible }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AppLogger.e("UserCoreRepository", "Error en búsqueda por proximidad", e)
            emptyList()
        }
    }

    /**
     * Observa la colección friendships (V2) para obtener la lista real de IDs de amigos.
     */
    fun observeActualFriendships(uid: String): Flow<List<String>> = callbackFlow {
        val registration = firestore.collection("friendships")
            .whereEqualTo("ownerId", uid)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    AppLogger.e("UserCoreRepository", "Error observando friendships V2", error)
                    close(error)
                    return@addSnapshotListener
                }
                val friendIds = snapshot?.documents?.mapNotNull { it.getString("friendId") } ?: emptyList()
                trySend(friendIds)
            }
        awaitClose { registration.remove() }
    }

    /**
     * Observa la colección friend_requests (V2) para obtener solicitudes recibidas pendientes.
     */
    fun observeActualFriendRequestsReceived(uid: String): Flow<List<String>> = callbackFlow {
        val registration = firestore.collection("friend_requests")
            .whereEqualTo("receiverId", uid)
            .whereEqualTo("status", "pending")
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    AppLogger.e("UserCoreRepository", "Error observando requests V2", error)
                    close(error)
                    return@addSnapshotListener
                }
                val requesterIds = snapshot?.documents?.mapNotNull { it.getString("senderId") } ?: emptyList()
                trySend(requesterIds)
            }
        awaitClose { registration.remove() }
    }

    /**
     * Observa la colección friend_requests (V2) para obtener solicitudes enviadas pendientes.
     */
    fun observeActualFriendRequestsSent(uid: String): Flow<List<String>> = callbackFlow {
        val registration = firestore.collection("friend_requests")
            .whereEqualTo("senderId", uid)
            .whereEqualTo("status", "pending")
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    AppLogger.e("UserCoreRepository", "Error observando sent requests V2", error)
                    close(error)
                    return@addSnapshotListener
                }
                val targetIds = snapshot?.documents?.mapNotNull { it.getString("receiverId") } ?: emptyList()
                trySend(targetIds)
            }
        awaitClose { registration.remove() }
    }
}

/**
 * Merge dual-read de perfil: campos definidos en `users/{uid}/private/data` tienen prioridad
 * sobre la raíz solo cuando [includePrivate] es true (el perfil consultado es el usuario actual).
 * Campos ausentes o nulos en private conservan el valor legacy de [root].
 */
internal fun mergeUserPrivateProfile(
    root: UserProfile,
    privateData: Map<String, Any?>?,
    includePrivate: Boolean
): UserProfile {
    if (!includePrivate || privateData == null) return root

    fun stringValue(key: String): String? = privateData[key] as? String
    fun booleanValue(key: String): Boolean? = privateData[key] as? Boolean
    fun longValue(key: String): Long? = (privateData[key] as? Number)?.toLong()
    fun intValue(key: String): Int? = (privateData[key] as? Number)?.toInt()
    fun doubleValue(key: String): Double? = (privateData[key] as? Number)?.toDouble()
    fun stringListValue(key: String): List<String>? =
        (privateData[key] as? List<*>)?.mapNotNull { it as? String }

    return root.copy(
        email = stringValue("email") ?: root.email,
        birthDate = longValue("birthDate") ?: root.birthDate,
        age = intValue("age") ?: root.age,
        latitude = doubleValue("latitude") ?: root.latitude,
        longitude = doubleValue("longitude") ?: root.longitude,
        searchRadiusKm = intValue("searchRadiusKm") ?: root.searchRadiusKm,
        fcmToken = stringValue("fcmToken") ?: root.fcmToken,
        blockedUsers = stringListValue("blockedUsers") ?: root.blockedUsers,
        savedEventIds = stringListValue("savedEventIds") ?: root.savedEventIds,
        invitationCode = stringValue("invitationCode") ?: root.invitationCode,
        appTheme = stringValue("appTheme") ?: root.appTheme,
        notifyEventsByCommune = booleanValue("notifyEventsByCommune") ?: root.notifyEventsByCommune,
        notifyEventWall = booleanValue("notifyEventWall") ?: root.notifyEventWall,
        notifyByInterest = booleanValue("notifyByInterest") ?: root.notifyByInterest,
        notificationsReady = booleanValue("notificationsReady") ?: root.notificationsReady,
        notificationRetentionDays = intValue("notificationRetentionDays") ?: root.notificationRetentionDays,
        subscribedCategories = stringListValue("subscribedCategories") ?: root.subscribedCategories
    )
}

/**
 * Payload raíz de `users/{uid}` sin campos privados/sensibles (que viven en `private/data`).
 * Se construye como mapa explícito para que las claves omitidas no se escriban como `null`.
 * `invitationCode` solo se incluye en la creación inicial si está presente (`onUserCreated` lo consume).
 */
internal fun buildUserRootData(
    dto: UserProfileDto,
    includeInvitationCode: Boolean = false
): Map<String, Any?> {
    val data = mutableMapOf<String, Any?>(
        "uid" to dto.uid,
        "nickname" to dto.nickname,
        "region" to dto.region,
        "commune" to dto.commune,
        "country" to dto.country,
        "geohash" to dto.geohash,
        "searchRadiusKm" to dto.searchRadiusKm,
        "notifyEventsByCommune" to dto.notifyEventsByCommune,
        "notifyEventWall" to dto.notifyEventWall,
        "notifyByInterest" to dto.notifyByInterest,
        "appTheme" to dto.appTheme,
        "isVerified" to dto.isVerified,
        "identityVerified" to dto.identityVerified,
        "score" to dto.score,
        "ratingSum" to dto.ratingSum,
        "ratingCount" to dto.ratingCount,
        "averageScore" to dto.averageScore,
        "ratingCredits" to dto.ratingCredits,
        "ratingCreditsExpiry" to dto.ratingCreditsExpiry,
        "revealedRatingIds" to dto.revealedRatingIds,
        "isGold" to dto.isGoldStored,
        "isFounder" to dto.isFounder,
        "aboutMe" to dto.aboutMe,
        "interests" to dto.interests,
        "profilePictureUrl" to dto.profilePictureUrl,
        "coverPhotoUrl" to dto.coverPhotoUrl,
        "photos" to dto.photos,
        "profileViews" to dto.profileViews,
        "recentViewers" to dto.recentViewers,
        "friendCount" to dto.friendCount,
        "pendingRequestsReceivedCount" to dto.pendingRequestsReceivedCount,
        "pendingRequestsSentCount" to dto.pendingRequestsSentCount,
        "admin" to dto.admin,
        "banned" to dto.isBanned,
        "subscriptionType" to dto.subscriptionType,
        "subscriptionExpiry" to dto.subscriptionExpiry,
        "currentCycleStartDate" to dto.currentCycleStartDate,
        "eventsCreatedInCycle" to dto.eventsCreatedInCycle,
        "joinRequestsInCycle" to dto.joinRequestsInCycle,
        "adEventsUnlocked" to dto.adEventsUnlocked,
        "adsWatchedProgress" to dto.adsWatchedProgress,
        "subscribedCategories" to dto.subscribedCategories,
        "eventsRequestedCount" to dto.eventsRequestedCount,
        "eventsAttendedCount" to dto.eventsAttendedCount,
        "eventsCreatedLifetime" to dto.eventsCreatedLifetime,
        "isLegacyMigrated" to dto.isLegacyMigrated,
        "isProfileVisible" to dto.isProfileVisible,
        "notificationRetentionDays" to dto.notificationRetentionDays,
        "notificationsReady" to dto.notificationsReady,
        "shadowBanned" to dto.shadowBanned,
        "ratingStreak" to dto.ratingStreak,
        "lastRatingWeek" to dto.lastRatingWeek,
        "createdAt" to dto.createdAt
    )
    if (includeInvitationCode && !dto.invitationCode.isNullOrBlank()) {
        data["invitationCode"] = dto.invitationCode
    }
    return data
}
