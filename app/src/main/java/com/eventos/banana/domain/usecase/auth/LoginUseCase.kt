package com.eventos.banana.domain.usecase.auth

import com.eventos.banana.data.repository.AuthRepository
import com.eventos.banana.data.repository.UserRepository
import com.eventos.banana.core.logging.AppLogger
import com.eventos.banana.core.error.ErrorMapper
import kotlinx.coroutines.CancellationException
import javax.inject.Inject

class LoginUseCase @Inject constructor(
    private val authRepository: AuthRepository,
    private val userRepository: UserRepository
) {
    suspend operator fun invoke(email: String, password: String): Result<Boolean> {
        val result = authRepository.login(email, password)

        return if (result.isSuccess) {
            val isEmailVerified = authRepository.isEmailVerified()

            if (isEmailVerified) {
                val uid = authRepository.currentUid()
                if (uid != null) {
                    try {
                        userRepository.updateVerificationStatus(uid, true)
                    } catch (e: Exception) {
                        if (e is CancellationException) throw e
                        AppLogger.w(e, "LoginUseCase: Failed to sync verification status")
                    }
                }
            }
            Result.success(isEmailVerified)
        } else {
            val exception = result.exceptionOrNull() ?: Exception("Error desconocido")
            if (exception is CancellationException) throw exception
            val error = ErrorMapper.mapToRepositoryError(exception, "login")
            Result.failure(Exception(error.message))
        }
    }
}
