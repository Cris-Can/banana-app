package com.eventos.banana.data.repository

import com.eventos.banana.domain.model.Encounter
import com.eventos.banana.domain.model.EncounterMethod
import com.eventos.banana.domain.model.EncounterLocation
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await
import com.eventos.banana.core.logging.AppLogger
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Repository para gestionar "encuentros" (confirmación de que dos usuarios se conocieron físicamente)
 * Usado para validar que solo se puedan puntuar personas con quien realmente interactuaste.
 */
@Singleton
class EncounterRepository @Inject constructor(
    private val db: FirebaseFirestore
) {

    private val encountersCollection = db.collection("encounters")
    private val checkinsCollection = db.collection("event_checkins")

    companion object {
        private const val TAG = "EncounterRepository"
    }

    // =========================================================
    // REGISTRAR ENCUENTROS
    // =========================================================

    /**
     * Registrar un encuentro entre dos usuarios (NFC, GPS, etc.)
     */
    suspend fun recordEncounter(
        eventId: String,
        userId1: String,
        userId2: String,
        method: EncounterMethod,
        location: EncounterLocation? = null
    ): Result<String> {
        return try {
            // Crear ID único (ordenado alfabéticamente para evitar duplicados)
            val encounterId = Encounter.createId(eventId, userId1, userId2)
            val encounter = Encounter(
                encounterId = encounterId,
                eventId = eventId,
                userId1 = if (userId1 < userId2) userId1 else userId2,
                userId2 = if (userId1 < userId2) userId2 else userId1,
                method = method,
                timestamp = System.currentTimeMillis(),
                location = location,
                confirmedByCreator = false
            )
            val encounterRef = encountersCollection.document(encounterId)
            // Transacción: la verificación y creación son atómicas.
            val created = db.runTransaction { tx ->
                if (tx.get(encounterRef).exists()) {
                    false
                } else {
                    tx.set(encounterRef, encounter.toMap())
                    true
                }
            }.await()
            AppLogger.d(
                TAG,
                if (created) "Encounter recorded in DB: $encounterId" else "Encounter already exists: $encounterId"
            )
            Result.success(encounterId)
        } catch (e: Exception) {
            AppLogger.e(TAG, "Error recording encounter in Firestore", e)
            Result.failure(e)
        }
    }

    // =========================================================
    // GPS CHECK-INS (Individual)
    // =========================================================

    /**
     * Registrar que un usuario estuvo en el evento (Check-in GPS individual).
     * Devuelve true solo si el check-in fue creado en esta llamada (idempotente).
     */
    suspend fun recordCheckIn(eventId: String, userId: String): Result<Boolean> {
        return try {
            val checkInId = "${eventId}_${userId}"
            val checkInRef = checkinsCollection.document(checkInId)
            val data = mapOf(
                "eventId" to eventId,
                "userId" to userId,
                "timestamp" to System.currentTimeMillis()
            )
            val created = db.runTransaction { tx ->
                if (tx.get(checkInRef).exists()) {
                    false
                } else {
                    tx.set(checkInRef, data)
                    true
                }
            }.await()

            if (!created) {
                AppLogger.d(TAG, "Check-in already exists for $userId at $eventId")
            } else {
                AppLogger.d(TAG, "Check-in recorded for $userId at $eventId")
            }
            Result.success(created)
        } catch (e: Exception) {
            AppLogger.e(TAG, "Error recording check-in", e)
            Result.failure(e)
        }
    }

    /**
     * Verificar si un usuario hizo check-in en el evento
     */
    suspend fun hasCheckIn(eventId: String, userId: String): Boolean {
        return try {
            val checkInId = "${eventId}_${userId}"
            val doc = checkinsCollection.document(checkInId).get().await()
            doc.exists()
        } catch (e: Exception) {
            AppLogger.e(TAG, "Error checking check-in", e)
            false
        }
    }

    // =========================================================
    // CONSULTAR ENCUENTROS
    // =========================================================

    /**
     * Verificar si dos usuarios tuvieron un encuentro en un evento específico
     */
    suspend fun hasEncounter(
        eventId: String,
        userId1: String,
        userId2: String
    ): Result<Boolean> {
        return try {
            // 1. Verificar encuentro directo (NFC)
            val encounterId = Encounter.createId(eventId, userId1, userId2)
            val doc = encountersCollection.document(encounterId).get().await()
            
            if (doc.exists()) return Result.success(true)

            // 2. Verificar si AMBOS hicieron check-in GPS (Fallback)
            val user1CheckedIn = hasCheckIn(eventId, userId1)
            val user2CheckedIn = hasCheckIn(eventId, userId2)

            if (user1CheckedIn && user2CheckedIn) {
                 AppLogger.d(TAG, "Encounter validated via Dual GPS Check-in: $userId1 & $userId2")
                 return Result.success(true)
            }

            Result.success(false)
        } catch (e: Exception) {
            AppLogger.e(TAG, "Error checking encounter", e)
            Result.failure(e)
        }
    }

    /**
     * Obtener todos los usuarios con quien un usuario tuvo encuentros en un evento
     */
    suspend fun getEncountersForUser(
        eventId: String,
        userId: String
    ): Result<List<String>> {
        return try {
            val metUserIds = mutableSetOf<String>()

            // 1. Buscar encuentros directos (NFC)
            // Buscar donde es userId1
            val asUser1 = encountersCollection
                .whereEqualTo("eventId", eventId)
                .whereEqualTo("userId1", userId)
                .limit(500)
                .get()
                .await()

            // Buscar donde es userId2
            val asUser2 = encountersCollection
                .whereEqualTo("eventId", eventId)
                .whereEqualTo("userId2", userId)
                .limit(500)
                .get()
                .await()
            
            asUser1.documents.forEach { doc ->
                val encounter = Encounter.fromMap(doc.data ?: emptyMap())
                metUserIds.add(encounter.userId2)
            }
            
            asUser2.documents.forEach { doc ->
                val encounter = Encounter.fromMap(doc.data ?: emptyMap())
                metUserIds.add(encounter.userId1)
            }

            // 2. Si el usuario hizo Check-in GPS, agregar a todos los demás que también hicieron Check-in
            if (hasCheckIn(eventId, userId)) {
                val allCheckins = checkinsCollection
                    .whereEqualTo("eventId", eventId)
                    .limit(500)
                    .get()
                    .await()
                
                allCheckins.documents.forEach { doc ->
                    val otherUserId = doc.getString("userId")
                    if (otherUserId != null && otherUserId != userId) {
                        metUserIds.add(otherUserId)
                    }
                }
            }

            AppLogger.d(TAG, "User $userId met ${metUserIds.size} people in event $eventId")
            Result.success(metUserIds.toList())
        } catch (e: Exception) {
            AppLogger.e(TAG, "Error getting encounters", e)
            Result.failure(e)
        }
    }

    // =========================================================
    // CREADOR: OVERRIDE MANUAL
    // =========================================================

    /**
     * Permitir al creador del evento confirmar manualmente que dos personas se conocieron
     * (útil si hubo problemas técnicos con NFC/GPS)
     */
    suspend fun manualConfirmEncounter(
        eventId: String,
        userId1: String,
        userId2: String,
        creatorId: String
    ): Result<String> {
        return try {
            val eventDoc = db.collection("events").document(eventId).get().await()
            val actualCreatorId = eventDoc.getString("creatorId")
            if (actualCreatorId != creatorId) {
                return Result.failure(Exception("Solo el creador del evento puede confirmar encuentros manualmente."))
            }
            val result = recordEncounter(
                eventId = eventId,
                userId1 = userId1,
                userId2 = userId2,
                method = EncounterMethod.MANUAL_OVERRIDE
            )

            if (result.isSuccess) {
                // Marcar como confirmado por creador
                val encounterId = result.getOrNull() ?: return result
                encountersCollection.document(encounterId)
                    .update("confirmedByCreator", true)
                    .await()
            }

            result
        } catch (e: Exception) {
            AppLogger.e(TAG, "Error in manual confirm", e)
            Result.failure(e)
        }
    }



    /**
     * Por defecto, si no hay encuentros registrados, permitir puntuar a todos
     * (fallback para eventos antiguos o sin NFC habilitado)
     */
    suspend fun shouldEnforceEncounters(eventId: String): Result<Boolean> {
        return try {
             // Verificar si hay AL MENOS UN check-in GPS o un encuentro NFC
             // Si nadie ha usado el sistema, asumimos evento legacy -> return false
             
             val hasEncounters = !encountersCollection
                .whereEqualTo("eventId", eventId)
                .limit(1)
                .get()
                .await()
                .isEmpty

             if (hasEncounters) return Result.success(true)

             val hasCheckins = !checkinsCollection
                .whereEqualTo("eventId", eventId)
                .limit(1)
                .get()
                .await()
                .isEmpty
            
            Result.success(hasCheckins)
        } catch (e: Exception) {
            AppLogger.e(TAG, "Error checking enforcement", e)
            Result.success(false) // Por defecto, no enforceamos en caso de error
        }
    }
}
