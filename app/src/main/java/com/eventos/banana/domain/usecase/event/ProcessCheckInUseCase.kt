package com.eventos.banana.domain.usecase.event

import com.eventos.banana.core.logging.AppLogger
import com.eventos.banana.data.repository.EncounterRepository
import com.eventos.banana.data.repository.UserRepository
import javax.inject.Inject

/**
 * UseCase para registrar la asistencia (Check-in) de un usuario a un evento.
 * Orquesta el guardado del check-in y el incremento de estadísticas de asistencia.
 */
class ProcessCheckInUseCase @Inject constructor(
    private val encounterRepository: EncounterRepository,
    private val userRepository: UserRepository
) {
    suspend operator fun invoke(eventId: String, userId: String): Result<Unit> {
        return try {
            // 1. Registrar check-in de forma atómica (true solo si es nuevo).
            val result = encounterRepository.recordCheckIn(eventId, userId)
            if (result.isFailure) {
                return Result.failure(result.exceptionOrNull() ?: Exception("Error al registrar check-in"))
            }

            // 2. Incrementar asistencia solo si el check-in se creó en esta llamada.
            if (result.getOrDefault(false)) {
                try {
                    userRepository.incrementEventsAttended(userId)
                } catch (e: Exception) {
                    if (e is kotlinx.coroutines.CancellationException) throw e
                    AppLogger.e(e, "ProcessCheckInUseCase: No se pudo incrementar asistencia")
                }
            }
            Result.success(Unit)
        } catch (e: Exception) {
            AppLogger.e(e, "ProcessCheckInUseCase: Error processing check-in")
            Result.failure(e)
        }
    }
}
