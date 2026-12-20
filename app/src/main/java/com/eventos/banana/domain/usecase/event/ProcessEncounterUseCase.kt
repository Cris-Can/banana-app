package com.eventos.banana.domain.usecase.event

import com.eventos.banana.core.logging.AppLogger
import com.eventos.banana.data.repository.EncounterRepository
import com.eventos.banana.data.repository.UserRepository
import com.eventos.banana.domain.model.Encounter
import com.eventos.banana.domain.model.EncounterMethod
import com.eventos.banana.domain.model.EncounterLocation
import kotlinx.coroutines.CancellationException
import javax.inject.Inject

/**
 * UseCase para registrar un encuentro físico entre dos usuarios.
 * Orquesta el guardado del encuentro y la actualización de estadísticas de asistencia.
 */
class ProcessEncounterUseCase @Inject constructor(
    private val encounterRepository: EncounterRepository,
    private val userRepository: UserRepository
) {
    suspend operator fun invoke(
        eventId: String,
        userId1: String,
        userId2: String,
        method: EncounterMethod,
        location: EncounterLocation? = null
    ): Result<String> {
        return try {
            if (userId1 == userId2) {
                return Result.failure(Exception("No puedes registrar encuentro contigo mismo"))
            }

            // 1. Registrar Encuentro Físico
            val result = encounterRepository.recordEncounter(eventId, userId1, userId2, method, location)
            
            if (result.isSuccess) {
                val encounterId = result.getOrThrow()
                
                // 2. Registrar Asistencia (Check-in) para ambos usuarios si no existe.
                // recordCheckIn es atómico y devuelve true solo si creó el check-in.
                recordAttendanceIfNew(eventId, userId1)
                recordAttendanceIfNew(eventId, userId2)
                
                Result.success(encounterId)
            } else {
                result
            }
        } catch (e: Exception) {
            AppLogger.e(e, "ProcessEncounterUC: Error processing encounter")
            Result.failure(e)
        }
    }

    private suspend fun recordAttendanceIfNew(eventId: String, userId: String) {
        try {
            val result = encounterRepository.recordCheckIn(eventId, userId)
            if (result.isSuccess && result.getOrDefault(false)) {
                try {
                    userRepository.incrementEventsAttended(userId)
                } catch (e: Exception) {
                    if (e is CancellationException) throw e
                    AppLogger.e(e, "ProcessEncounterUC: Error incrementing attendance for $userId")
                }
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            AppLogger.e(e, "ProcessEncounterUC: Error updating attendance for $userId")
        }
    }
}
