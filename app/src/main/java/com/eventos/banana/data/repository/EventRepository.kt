package com.eventos.banana.data.repository

import com.eventos.banana.core.security.RateLimitManager
import com.eventos.banana.core.utils.safeCall
import com.eventos.banana.core.utils.safeListCall
import com.eventos.banana.data.remote.model.EventDto
import com.eventos.banana.domain.model.*
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.Source
import com.google.firebase.functions.FirebaseFunctions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import com.eventos.banana.core.logging.AppLogger
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class EventRepository @Inject constructor(
    private val firestore: FirebaseFirestore,
    private val notificationRepository: NotificationRepository,
    private val notificationHelper: EventNotificationHelper,
    private val storageDataSource: com.eventos.banana.data.remote.storage.FirebaseStorageDataSource,
    private val rateLimitManager: RateLimitManager,
    private val functions: FirebaseFunctions
) {

    private val eventsCollection = firestore.collection("events")

    private companion object {
        // Campos que solo pueden vivir en events/{id}/private/access.
        val EVENT_PRIVATE_ONLY_FIELDS = setOf(
            "exactLatitude",
            "exactLongitude",
            "exactAddress",
            "fcmToken"
        )
        // Campos que además se replican en private/access (rejected/pending siguen en raíz por reglas).
        val EVENT_PRIVATE_ACCESS_FIELDS = EVENT_PRIVATE_ONLY_FIELDS + setOf(
            "rejectedParticipants",
            "pendingCollaboratorInvites"
        )
    }

    private fun eventRootData(dto: EventDto): Map<String, Any?> = mapOf(
        "id" to dto.id,
        "creatorId" to dto.creatorId,
        "imageUrl" to dto.imageUrl,
        "title" to dto.title,
        "description" to dto.description,
        "category" to dto.category,
        "eventType" to dto.eventType,
        "country" to dto.country,
        "region" to dto.region,
        "commune" to dto.commune,
        "notifyEventsByCommune" to dto.notifyEventsByCommune,
        "address" to dto.address,
        "latitude" to dto.latitude,
        "longitude" to dto.longitude,
        "eventTimestamp" to dto.eventTimestamp,
        "createdAt" to dto.createdAt,
        "startAt" to dto.startAt,
        "endAt" to dto.endAt,
        "expiresAt" to dto.expiresAt,
        "maxParticipants" to dto.maxParticipants,
        "isPublic" to dto.isPublic,
        "approvalRequired" to dto.approvalRequired,
        "joinQuestions" to dto.joinQuestions,
        "status" to dto.status,
        "cancelledAt" to dto.cancelledAt,
        "cancelReason" to dto.cancelReason,
        "approvedParticipants" to dto.approvedParticipants,
        "collaborators" to dto.collaborators,
        "pendingCollaboratorInvites" to dto.pendingCollaboratorInvites,
        "pendingRequests" to dto.pendingRequests,
        "rejectedParticipants" to dto.rejectedParticipants,
        "minimumScore" to dto.minimumScore,
        "ratingDeadline" to dto.ratingDeadline,
        "canBeRated" to dto.canBeRated,
        "isBoosted" to dto.isBoosted,
        "boostExpiry" to dto.boostExpiry,
        "geohash" to dto.geohash,
        "notificationRange" to dto.notificationRange,
        "isAdultContent" to dto.isAdultContent
    )

    private fun privateAccessDocument(eventId: String) =
        eventsCollection.document(eventId).collection("private").document("access")

    /**
     * Sincroniza campos privados del evento sin romper la operación principal:
     * - Visitantes/invitados sin permiso de escritura en private/access (p. ej. aceptar invitación).
     * - Eventos legacy cuyo documento private/access aún no existe.
     */
    private suspend fun syncPrivateAccess(eventId: String, fields: Map<String, Any?>) {
        if (fields.isEmpty()) return
        try {
            privateAccessDocument(eventId).set(fields, SetOptions.merge()).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseFirestoreException) {
            AppLogger.w("EventRepository: no se pudo sincronizar private/access ($eventId, ${e.code}): ${e.message}")
        } catch (e: Exception) {
            AppLogger.w("EventRepository: error inesperado sincronizando private/access ($eventId): ${e.message}")
        }
    }

    /**
     * Lectura dual de private/access. PERMISSION_DENIED (no miembro), UNAUTHENTICATED o
     * documento inexistente se toleran con fallback silencioso a los campos raíz de EventDto.
     */
    private suspend fun fetchPrivateAccessData(eventId: String): Map<String, Any?>? {
        return try {
            val snapshot = privateAccessDocument(eventId).get().await()
            if (snapshot.exists()) snapshot.data else null
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseFirestoreException) {
            when (e.code) {
                FirebaseFirestoreException.Code.PERMISSION_DENIED,
                FirebaseFirestoreException.Code.UNAUTHENTICATED,
                FirebaseFirestoreException.Code.NOT_FOUND -> null
                else -> {
                    AppLogger.w("EventRepository: error leyendo private/access ($eventId, ${e.code}): ${e.message}")
                    null
                }
            }
        } catch (e: Exception) {
            AppLogger.w("EventRepository: error inesperado leyendo private/access ($eventId): ${e.message}")
            null
        }
    }

    suspend fun createEvent(event: Event, imageBytes: ByteArray? = null): Result<Unit> {
        val rateLimitResult = rateLimitManager.checkRateLimit(RateLimitManager.ACTION_EVENT_CREATION)
        if (!rateLimitResult.success) {
            return Result.failure(
                Exception("Demasiados eventos creados. Espera ${rateLimitResult.timeUntilReset} e inténtalo de nuevo.")
            )
        }

        val docRef = eventsCollection.document()
        val imagePath = "events_covers/${docRef.id}.jpg"

        return safeCall("EventRepository", "createEvent") {
            var imageUrl: String? = null
            if (imageBytes != null && imageBytes.isNotEmpty()) {
                val uploadResult = storageDataSource.uploadFile(imagePath, imageBytes)
                imageUrl = uploadResult.getOrThrow()
            }

            val eventWithId = event.copy(
                id = docRef.id,
                imageUrl = imageUrl,
                createdAt = System.currentTimeMillis(),
                approvedParticipants = listOf(event.creatorId),
                pendingRequests = emptyList(),
                rejectedParticipants = emptyList(),
                pendingCollaboratorInvites = emptyList()
            )

            val eventDto = EventDto.fromDomain(eventWithId)
            // Raíz sin PII ni coordenadas exactas; el payload raíz se construye explícitamente
            // porque Firestore serializa también propiedades nulas de los POJO.
            docRef.set(eventRootData(eventDto)).await()

            // Los campos sensibles viven solo en private/access.
            val privateAccessData = mapOf(
                "exactLatitude" to eventWithId.exactLatitude,
                "exactLongitude" to eventWithId.exactLongitude,
                "exactAddress" to eventWithId.exactAddress,
                "fcmToken" to eventWithId.fcmToken,
                "rejectedParticipants" to emptyList<String>(),
                "pendingCollaboratorInvites" to emptyList<String>()
            )
            docRef.collection("private").document("access")
                .set(privateAccessData, SetOptions.merge()).await()
        }
    }


    // =========================================================
    // DETALLES DE EVENTO (REALTIME)
    // =========================================================

    fun listenToEvent(eventId: String): Flow<Event> = callbackFlow {
        val eventRef = eventsCollection.document(eventId)
        val privateRef = eventRef.collection("private").document("access")
        var latestRoot: EventDto? = null
        var latestPrivateData: Map<String, Any?>? = null
        var privateSettled = false

        fun emitMergedIfReady() {
            val root = latestRoot ?: return
            if (!privateSettled) return
            trySend(mergeEventWithPrivateAccess(root, latestPrivateData).toDomain())
        }

        // Se registra primero private/access para combinarlo con el snapshot raíz.
        // Para no miembros el listener falla con PERMISSION_DENIED: fallback silencioso a raíz.
        val privateListener = privateRef.addSnapshotListener { snapshot, error ->
            if (error != null) {
                if (error.code != FirebaseFirestoreException.Code.PERMISSION_DENIED &&
                    error.code != FirebaseFirestoreException.Code.UNAUTHENTICATED &&
                    error.code != FirebaseFirestoreException.Code.NOT_FOUND
                ) {
                    AppLogger.w("EventRepository: error observando private/access ($eventId, ${error.code}): ${error.message}")
                }
                latestPrivateData = null
            } else {
                latestPrivateData = if (snapshot != null && snapshot.exists()) snapshot.data else null
            }
            privateSettled = true
            emitMergedIfReady()
        }

        val listener = eventRef
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    AppLogger.e(error, "listenToEvent error: ${error.message}")
                    close(error)
                    return@addSnapshotListener
                }
                if (snapshot == null || !snapshot.exists()) {
                    close(Exception("Evento no encontrado"))
                    return@addSnapshotListener
                }
                val eventDto = snapshot.toObject(EventDto::class.java)
                if (eventDto != null) {
                    latestRoot = eventDto
                    emitMergedIfReady()
                } else {
                    close(Exception("No se pudo leer el evento"))
                }
            }
        awaitClose {
            listener.remove()
            privateListener.remove()
        }
    }

    // =========================================================
    // OBTENER EVENTO POR ID
    // =========================================================
    suspend fun getEventById(eventId: String): Result<Event> {
        return safeCall("EventRepository", "getEventById") {
            val snapshot = eventsCollection.document(eventId).get().await()
            val eventDto = snapshot.toObject(EventDto::class.java)
                ?: throw Exception("Evento no encontrado")
            val privateData = fetchPrivateAccessData(eventId)
            mergeEventWithPrivateAccess(eventDto, privateData).toDomain()
        }
    }

    // =========================================================
    // CONSULTAS PARA PERFIL DE USUARIO
    // =========================================================
    suspend fun getEventsByCreatorId(creatorId: String, source: Source = Source.DEFAULT): List<Event> {
        return safeListCall("EventRepository", "getEventsByCreatorId") {
            eventsCollection
                .whereEqualTo("creatorId", creatorId)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(100)
                .get(source).await()
                .toObjects(EventDto::class.java)
                .map { it.toDomain() }
        }
    }

    suspend fun getEventsByParticipantId(participantId: String, source: Source = Source.DEFAULT): List<Event> {
        return safeListCall("EventRepository", "getEventsByParticipantId") {
            eventsCollection
                .whereArrayContains("approvedParticipants", participantId)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(100)
                .get(source).await()
                .toObjects(EventDto::class.java)
                .map { it.toDomain() }
        }
    }

    suspend fun getEventsByIds(eventIds: List<String>, source: Source = Source.DEFAULT): List<Event> {
        if (eventIds.isEmpty()) return emptyList()
        return safeListCall("EventRepository", "getEventsByIds") {
            val results = mutableListOf<Event>()
            eventIds.distinct().chunked(10).forEach { chunk ->
                val snapshot = eventsCollection
                    .whereIn(FieldPath.documentId(), chunk)
                    .get(source).await()
                results.addAll(snapshot.toObjects(EventDto::class.java).map { it.toDomain() })
            }
            results
        }
    }

    // =========================================================
    // SOLICITAR ACCESO
    // =========================================================
    suspend fun requestJoinEventWithAnswers(
        eventId: String,
        userId: String,
        answers: Map<String, String>
    ): Result<Unit> {
        return safeCall("EventRepository", "requestJoinEventWithAnswers") {
            var creatorId = ""
            var eventTitle = ""

            val transactionSuccess = firestore.runTransaction { tx ->
                val ref = eventsCollection.document(eventId)
                val event = tx.get(ref).toObject(EventDto::class.java)?.toDomain()
                    ?: return@runTransaction false

                if (event.status != EventStatus.OPEN) {
                    throw Exception("El evento no acepta solicitudes")
                }

                if (event.creatorId == userId) {
                    throw Exception("El creador no puede solicitar acceso")
                }

                if (
                    event.approvedParticipants.contains(userId) ||
                    event.rejectedParticipants.contains(userId) ||
                    (event.pendingRequests as? List<JoinRequest?>)?.filterNotNull()?.any { it.userId == userId } == true
                ) {
                    throw Exception("Solicitud inválida")
                }

                creatorId = event.creatorId
                eventTitle = event.title

                val request = JoinRequest(
                    userId = userId,
                    userNickname = answers["_nickname"] ?: "Usuario",
                    answers = answers.filterKeys { !it.startsWith("_") },
                    createdAt = System.currentTimeMillis()
                )

                tx.update(ref, "pendingRequests", FieldValue.arrayUnion(request))
                true
            }.await()

            if (!transactionSuccess) {
                throw Exception("Evento no encontrado")
            }

            notificationRepository.sendNotification(
                AppNotification(
                    userId = creatorId,
                    title = "Nueva solicitud",
                    message = "Un usuario solicitó unirse a \"$eventTitle\"",
                    eventId = eventId,
                    type = NotificationType.JOIN_REQUEST_SENT
                )
            )
        }
    }

    // =========================================================
    // UNIRSE DIRECTAMENTE (EVENTOS PÚBLICOS)
    // =========================================================
    suspend fun joinEventDirectly(
        eventId: String,
        userId: String
    ): Result<Unit> {
        return safeCall("EventRepository", "joinEventDirectly") {
            var eventTitle = ""
            var participantsToNotify = emptyList<String>()
            var added = false

            val transactionSuccess = firestore.runTransaction { tx ->
                val ref = eventsCollection.document(eventId)
                val event = tx.get(ref).toObject(EventDto::class.java)?.toDomain()
                    ?: return@runTransaction false

                if (event.status != EventStatus.OPEN) {
                    throw Exception("El evento no acepta participantes")
                }

                if (!event.isPublic) {
                    throw Exception("Este evento requiere aprobación manual")
                }

                if (event.approvedParticipants.contains(userId)) {
                    return@runTransaction true
                }

                if (event.approvedParticipants.size >= event.maxParticipants) {
                     throw Exception("Evento sin cupos")
                }

                tx.update(ref, "approvedParticipants", FieldValue.arrayUnion(userId))

                eventTitle = event.title
                participantsToNotify = (event.approvedParticipants + event.creatorId).distinct()
                added = true
                true
            }.await()

            if (!transactionSuccess) {
                throw Exception("Evento no encontrado")
            }

            if (added && participantsToNotify.isNotEmpty()) {
                notificationHelper.notifyBatch(
                    participantIds = participantsToNotify,
                    excludeUserId = userId,
                    title = "Nuevo participante",
                    message = "¡Un nuevo usuario se ha unido al evento \"$eventTitle\"!",
                    eventId = eventId,
                    type = NotificationType.JOIN_APPROVED
                )
            }
        }
    }

    // =========================================================
    // SOLICITAR ACCESO
    // =========================================================
    suspend fun approveParticipant(
        eventId: String,
        userId: String
    ): Result<Unit> {
        return safeCall("EventRepository", "approveParticipant") {
            var eventTitle = ""
            var participantsToNotify = emptyList<String>()

            val transactionSuccess = firestore.runTransaction { tx ->
                val ref = eventsCollection.document(eventId)
                val event = tx.get(ref).toObject(EventDto::class.java)?.toDomain()
                    ?: return@runTransaction false

                if (event.status != EventStatus.OPEN) {
                    throw Exception("Evento cerrado")
                }

                if (event.creatorId == userId) {
                    throw Exception("El creador ya participa en el evento")
                }

                if (event.approvedParticipants.contains(userId)) {
                    throw Exception("El usuario ya es participante")
                }

                @Suppress("UNCHECKED_CAST")
                val safePending = (event.pendingRequests as? List<JoinRequest?>)?.filterNotNull() ?: emptyList()

                if (safePending.none { it.userId == userId }) {
                    throw Exception("Solicitud no encontrada")
                }

                if (event.approvedParticipants.size >= event.maxParticipants) {
                    throw Exception("Evento sin cupos")
                }

                eventTitle = event.title

                tx.update(
                    ref,
                    mapOf(
                        "pendingRequests" to safePending.filterNot { it.userId == userId },
                        "approvedParticipants" to (event.approvedParticipants + userId)
                    )
                )

                participantsToNotify = (event.approvedParticipants + event.creatorId).distinct()
                true
            }.await()

            if (!transactionSuccess) {
                throw Exception("Evento no encontrado")
            }

            notificationRepository.sendNotification(
                AppNotification(
                    userId = userId,
                    title = "Solicitud aprobada",
                    message = "Has sido aceptado en \"$eventTitle\"",
                    eventId = eventId,
                    type = NotificationType.JOIN_APPROVED
                )
            )

            if (participantsToNotify.isNotEmpty()) {
                notificationHelper.notifyBatch(
                    participantIds = participantsToNotify,
                    title = "Nuevo participante",
                    message = "¡Un nuevo usuario se ha unido al evento \"$eventTitle\"!",
                    eventId = eventId,
                    type = NotificationType.EVENT_UPDATE
                )
            }
        }
    }

    // =========================================================
    // RECHAZAR PARTICIPANTE
    // =========================================================
    suspend fun rejectParticipant(
        eventId: String,
        userId: String
    ): Result<Unit> {
        return safeCall("EventRepository", "rejectParticipant") {
            var eventTitle = ""
            var userNickname = ""
            var updatedRejectedParticipants: List<String> = emptyList()

            val transactionSuccess = firestore.runTransaction { tx ->
                val ref = eventsCollection.document(eventId)
                val event = tx.get(ref).toObject(EventDto::class.java)?.toDomain()
                    ?: return@runTransaction false

                eventTitle = event.title

                @Suppress("UNCHECKED_CAST")
                val safePending = (event.pendingRequests as? List<JoinRequest?>)?.filterNotNull() ?: emptyList()

                if (safePending.none { it.userId == userId }) {
                    throw Exception("Solicitud no encontrada")
                }

                userNickname = safePending.firstOrNull { it.userId == userId }?.userNickname ?: "Usuario"

                updatedRejectedParticipants = (event.rejectedParticipants + userId).distinct()
                tx.update(
                    ref,
                    mapOf(
                        "pendingRequests" to safePending.filterNot { it.userId == userId },
                        "rejectedParticipants" to updatedRejectedParticipants
                    )
                )
                true
            }.await()

            if (!transactionSuccess) {
                throw Exception("Evento no encontrado")
            }

            // Dual-write: replicar en private/access (merge seguro si el doc aún no existe).
            syncPrivateAccess(
                eventId,
                mapOf("rejectedParticipants" to updatedRejectedParticipants)
            )

            notificationRepository.sendNotification(
                AppNotification(
                    userId = userId,
                    title = "Solicitud rechazada",
                    message = "Tu solicitud a \"$eventTitle\" fue rechazada",
                    eventId = eventId,
                    type = NotificationType.JOIN_REJECTED
                )
            )
        }
    }

    // =========================================================
    // MODERACIÓN
    // =========================================================
    suspend fun cancelEvent(eventId: String, reason: String): Result<Unit> {
        return safeCall("EventRepository", "cancelEvent") {
            var eventTitle = ""
            var participantsToNotify = emptyList<String>()

            val transactionSuccess = firestore.runTransaction { tx ->
                val ref = eventsCollection.document(eventId)
                val event = tx.get(ref).toObject(EventDto::class.java)?.toDomain()
                    ?: return@runTransaction false

                eventTitle = event.title
                participantsToNotify = event.approvedParticipants

                tx.update(
                    ref,
                    mapOf(
                        "status" to EventStatus.CANCELLED,
                        "cancelReason" to reason,
                        "cancelledAt" to System.currentTimeMillis()
                    )
                )
                true
            }.await()

            if (!transactionSuccess) {
                throw Exception("Evento no encontrado")
            }

            if (participantsToNotify.isNotEmpty()) {
                notificationHelper.notifyBatch(
                    participantIds = participantsToNotify,
                    title = "Evento Cancelado 🚫",
                    message = "El evento \"$eventTitle\" ha sido cancelado: $reason",
                    eventId = eventId,
                    type = NotificationType.EVENT_CANCELLED
                )
            }
        }
    }
    suspend fun closeEvent(eventId: String): Result<Unit> {
        return safeCall("EventRepository", "closeEvent") {
            var eventTitle = ""
            var participantsToNotify = emptyList<String>()

            val transactionSuccess = firestore.runTransaction { tx ->
                val ref = eventsCollection.document(eventId)
                val event = tx.get(ref).toObject(EventDto::class.java)?.toDomain()
                    ?: return@runTransaction false

                eventTitle = event.title
                participantsToNotify = event.approvedParticipants

                tx.update(ref, "status", EventStatus.CLOSED)
                true
            }.await()

            if (!transactionSuccess) {
                throw Exception("Evento no encontrado")
            }

            if (participantsToNotify.isNotEmpty()) {
                notificationHelper.notifyBatch(
                    participantIds = participantsToNotify,
                    title = "Evento Finalizado 🏁",
                    message = "El evento \"$eventTitle\" ha concluido. ¡No olvides calificar!",
                    eventId = eventId,
                    type = NotificationType.EVENT_CLOSED
                )
            }
        }
    }

    suspend fun removeParticipant(eventId: String, userId: String): Result<Unit> {
        return safeCall("EventRepository", "removeParticipant") {
            var eventTitle = ""

            val transactionSuccess = firestore.runTransaction { tx ->
                val ref = eventsCollection.document(eventId)
                val event = tx.get(ref).toObject(EventDto::class.java)?.toDomain()
                    ?: return@runTransaction false

                if (event.creatorId == userId) {
                    throw Exception("No se puede eliminar al creador")
                }

                eventTitle = event.title

                @Suppress("UNCHECKED_CAST")
                val safeApproved = (event.approvedParticipants as? List<String?>)?.filterNotNull() ?: emptyList()

                tx.update(ref, "approvedParticipants", safeApproved.filterNot { it == userId })
                true
            }.await()

            if (!transactionSuccess) {
                throw Exception("Evento no encontrado")
            }

            notificationRepository.sendNotification(
                AppNotification(
                    userId = userId,
                    title = "Has sido eliminado del evento 🚫",
                    message = "El creador te ha eliminado de \"$eventTitle\"",
                    eventId = eventId,
                    type = NotificationType.REMOVED_FROM_EVENT
                )
            )
        }
    }

    suspend fun deleteEvent(eventId: String): Result<Unit> {
        return safeCall("EventRepository", "deleteEvent") {
            eventsCollection.document(eventId).delete().await()
        }
    }


    // =========================================================
    // NOTIFICACIONES DE ETIQUETADO (Paso 2)
    // =========================================================

    /**
     * Envía notificaciones EVENT_MENTION a los usuarios etiquetados con @.
     */
    suspend fun sendMentionNotifications(
        eventId: String,
        mentionedUserIds: List<String>,
        mentionedByNickname: String,
        eventTitle: String
    ) {
        if (mentionedUserIds.isEmpty()) return
        val currentUid = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid ?: return
        mentionedUserIds.forEach { uid ->
            if (uid != currentUid) {
                notificationRepository.sendNotification(
                    AppNotification(
                        userId = uid,
                        fromUserId = currentUid,
                        title = "Te mencionaron en \"$eventTitle\"",
                        message = "$mentionedByNickname te mencionó en el muro",
                        eventId = eventId,
                        type = NotificationType.EVENT_MENTION
                    )
                )
            }
        }
    }

    /**
     * Envía notificación EVENT_SHARED cuando se comparte un evento privado.
     */
    suspend fun sendSharedEventNotification(
        eventId: String,
        eventTitle: String,
        sharedWithUserId: String,
        sharedByNickname: String
    ) {
        notificationRepository.sendNotification(
            AppNotification(
                userId = sharedWithUserId,
                title = "Evento compartido contigo",
                message = "$sharedByNickname compartió \"$eventTitle\" contigo",
                eventId = eventId,
                type = NotificationType.EVENT_SHARED
            )
        )
    }

    /**
     * Envía invitación COLLABORATOR_INVITE a un usuario para co-organizar.
     */
    suspend fun sendCollaboratorInvite(
        eventId: String,
        eventTitle: String,
        invitedUserId: String,
        invitedByNickname: String
    ): Result<Unit> {
        return safeCall("EventRepository", "sendCollaboratorInvite") {
            val currentUid = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid
                ?: throw Exception("Debes iniciar sesión")
            var validTitle = eventTitle
            var updatedPendingInvites: List<String> = emptyList()
            val transactionSuccess = firestore.runTransaction { tx ->
                val ref = eventsCollection.document(eventId)
                val event = tx.get(ref).toObject(EventDto::class.java)?.toDomain()
                    ?: return@runTransaction false
                if (event.creatorId != currentUid) {
                    throw Exception("Solo el creador puede invitar colaboradores")
                }
                if (invitedUserId == currentUid) {
                    throw Exception("No puedes invitarte a ti mismo")
                }
                if (event.collaborators.contains(invitedUserId) || event.pendingCollaboratorInvites.contains(invitedUserId)) {
                    throw Exception("El usuario ya fue invitado o es colaborador")
                }
                validTitle = event.title
                updatedPendingInvites = (event.pendingCollaboratorInvites + invitedUserId).distinct()
                tx.update(ref, "pendingCollaboratorInvites", FieldValue.arrayUnion(invitedUserId))
                true
            }.await()
            if (!transactionSuccess) {
                throw Exception("Evento no encontrado")
            }
            // Dual-write: replicar en private/access (merge seguro si el doc aún no existe).
            syncPrivateAccess(
                eventId,
                mapOf("pendingCollaboratorInvites" to updatedPendingInvites)
            )
            notificationRepository.sendNotification(
                AppNotification(
                    userId = invitedUserId,
                    fromUserId = currentUid,
                    title = "Invitación a co-organizar",
                    message = "$invitedByNickname te invitó a co-organizar \"$validTitle\"",
                    eventId = eventId,
                    type = NotificationType.COLLABORATOR_INVITE
                )
            )
        }
    }

    /**
     * Agrega un usuario a la lista de colaboradores y notifica al creador.
     */
    suspend fun acceptCollaboratorInvite(
        eventId: String,
        userId: String,
        userNickname: String
    ): Result<Unit> {
        return safeCall("EventRepository", "acceptCollaboratorInvite") {
            val currentUid = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid
                ?: throw Exception("Debes iniciar sesión")
            if (currentUid != userId) {
                throw Exception("No puedes aceptar una invitación ajena")
            }
            var creatorId = ""
            var eventTitle = ""
            var updatedPendingInvites: List<String> = emptyList()
            val transactionSuccess = firestore.runTransaction { tx ->
                val ref = eventsCollection.document(eventId)
                val event = tx.get(ref).toObject(EventDto::class.java)?.toDomain()
                    ?: return@runTransaction false
                if (!event.pendingCollaboratorInvites.contains(userId)) {
                    throw Exception("Invitación no encontrada")
                }
                creatorId = event.creatorId
                eventTitle = event.title
                updatedPendingInvites = event.pendingCollaboratorInvites.filterNot { it == userId }
                tx.update(ref, "collaborators", FieldValue.arrayUnion(userId))
                tx.update(ref, "pendingCollaboratorInvites", FieldValue.arrayRemove(userId))
                true
            }.await()
            if (!transactionSuccess) {
                throw Exception("Evento no encontrado")
            }
            // Dual-write best-effort: el invitado puede no tener permiso de update en private/access
            // según las reglas actuales; el fallback raíz mantiene la operación funcionando.
            syncPrivateAccess(
                eventId,
                mapOf("pendingCollaboratorInvites" to updatedPendingInvites)
            )

            notificationRepository.sendNotification(
                AppNotification(
                    userId = creatorId,
                    title = "Colaborador aceptado",
                    message = "$userNickname ahora es co-organizador de \"$eventTitle\"",
                    eventId = eventId,
                    type = NotificationType.COLLABORATOR_ACCEPTED
                )
            )
        }
    }

    /**
     * Actualiza la descripción de un evento (para creador o colaborador).
     */
    suspend fun updateEventDescription(eventId: String, newDescription: String): Result<Unit> {
        return safeCall("EventRepository", "updateEventDescription") {
            eventsCollection.document(eventId).update("description", newDescription).await()
        }
    }

    // Lógica de feeds movida a MainFeedRepository

    /**
     * Destaca el evento durante 24h descontando 1 crédito de forma atómica en el servidor.
     * El cliente ya no escribe isBoosted/boostExpiry directamente.
     */
    suspend fun boostEventWithCredit(eventId: String): Result<Unit> {
        return safeCall("EventRepository", "boostEventWithCredit") {
            functions.getHttpsCallable("boostEventWithCredit")
                .call(mapOf("eventId" to eventId))
                .await()
        }
    }

    /**
     * Actualiza campos específicos de un evento (creador o colaborador).
     */
    suspend fun updateEvent(eventId: String, updates: Map<String, Any>): Result<Unit> {
        return safeCall("EventRepository", "updateEvent") {
            val rootUpdates = updates.filterKeys { it !in EVENT_PRIVATE_ONLY_FIELDS }
            if (rootUpdates.isNotEmpty()) {
                eventsCollection.document(eventId).update(rootUpdates).await()
            }
            val privateUpdates = updates.filterKeys { it in EVENT_PRIVATE_ACCESS_FIELDS }
            if (privateUpdates.isNotEmpty()) {
                syncPrivateAccess(eventId, privateUpdates)
            }
        }
    }

}

/**
 * Merge dual-read: los campos definidos en private/access tienen prioridad sobre la raíz.
 * Campos ausentes o nulos en private/access conservan el valor legacy de [root].
 */
internal fun mergeEventWithPrivateAccess(
    root: EventDto,
    privateData: Map<String, Any?>?
): EventDto {
    if (privateData == null) return root
    val exactLatitude = (privateData["exactLatitude"] as? Number)?.toDouble()
    val exactLongitude = (privateData["exactLongitude"] as? Number)?.toDouble()
    val exactAddress = privateData["exactAddress"] as? String
    val rejectedParticipants = (privateData["rejectedParticipants"] as? List<*>)
        ?.mapNotNull { it as? String }
    val pendingCollaboratorInvites = (privateData["pendingCollaboratorInvites"] as? List<*>)
        ?.mapNotNull { it as? String }

    return root.copy(
        exactLatitude = exactLatitude ?: root.exactLatitude,
        exactLongitude = exactLongitude ?: root.exactLongitude,
        exactAddress = exactAddress ?: root.exactAddress,
        rejectedParticipants = rejectedParticipants ?: root.rejectedParticipants,
        pendingCollaboratorInvites = pendingCollaboratorInvites ?: root.pendingCollaboratorInvites
    )
}
