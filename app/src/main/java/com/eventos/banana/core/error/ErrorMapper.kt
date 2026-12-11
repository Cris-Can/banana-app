package com.eventos.banana.core.error

import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.storage.StorageException
import com.google.firebase.auth.FirebaseAuthException

/**
 * Maps raw exceptions from Firebase (and other sources) to typed [RepositoryError] values.
 * CancellationException is always rethrown so coroutine cancellation is never swallowed.
 */
object ErrorMapper {

    /**
     * Converts [exception] to the most specific [RepositoryError] subtype.
     *
     * @param exception The raw throwable caught in the repository.
     * @param operation Human-readable name of the operation that failed (for logging context).
     */
    fun mapToRepositoryError(exception: Throwable, operation: String): RepositoryError {
        // Never swallow coroutine cancellation
        if (exception is kotlinx.coroutines.CancellationException) throw exception

        return when {
            // ── Firebase network errors ──────────────────────────────────────────
            exception is com.google.firebase.FirebaseNetworkException ->
                RepositoryError.Network(
                    message = exception.localizedMessage ?: "Error de red",
                    cause = exception
                )

            // ── Firebase Auth errors ─────────────────────────────────────────────
            exception is FirebaseAuthException -> mapAuthException(exception)

            // ── Firestore typed errors ───────────────────────────────────────────
            exception is FirebaseFirestoreException -> mapFirestoreException(exception)

            // ── Storage errors ───────────────────────────────────────────────────
            exception is StorageException ->
                RepositoryError.Storage(
                    message = "Error de almacenamiento",
                    cause = exception
                )

            // ── Rate-limit / quota heuristics ────────────────────────────────────
            isRateLimitException(exception) ->
                RepositoryError.RateLimit(
                    message = exception.message ?: "Demasiadas solicitudes. Intenta más tarde",
                    cause = exception
                )

            // ── Fallback ─────────────────────────────────────────────────────────
            else ->
                RepositoryError.Unknown(
                    message = exception.localizedMessage ?: "Error desconocido en $operation",
                    cause = exception
                )
        }
    }

    fun mapAuthException(exception: FirebaseAuthException): RepositoryError.Auth {
        val message = authErrorMessage(exception.errorCode, exception.localizedMessage)
        return RepositoryError.Auth(message, exception)
    }

    fun mapPasswordResetError(exception: Throwable): RepositoryError {
        if (exception is kotlinx.coroutines.CancellationException) throw exception
        return when (exception) {
            is FirebaseAuthException -> {
                val message = when (exception.errorCode) {
                    "ERROR_EXPIRED_ACTION_CODE" -> "El enlace expiró. Solicita uno nuevo desde la pantalla de login."
                    "ERROR_INVALID_ACTION_CODE" -> "Enlace inválido. Solicita uno nuevo desde la pantalla de login."
                    else -> authErrorMessage(exception.errorCode, exception.localizedMessage)
                }
                RepositoryError.Auth(message, exception)
            }
            else -> RepositoryError.Unknown(
                message = exception.localizedMessage ?: "Error al restablecer contraseña",
                cause = exception
            )
        }
    }

    // ── Private helpers ──────────────────────────────────────────────────────────

    private fun mapFirestoreException(e: FirebaseFirestoreException): RepositoryError =
        when (e.code) {
            FirebaseFirestoreException.Code.UNAVAILABLE,
            FirebaseFirestoreException.Code.DEADLINE_EXCEEDED ->
                RepositoryError.Network(
                    message = e.localizedMessage ?: "Servicio no disponible",
                    cause = e
                )

            FirebaseFirestoreException.Code.PERMISSION_DENIED ->
                RepositoryError.Permission(
                    message = e.localizedMessage ?: "Sin permisos para esta operación",
                    cause = e
                )

            FirebaseFirestoreException.Code.NOT_FOUND ->
                RepositoryError.NotFound(
                    message = e.localizedMessage ?: "Recurso no encontrado",
                    cause = e
                )

            FirebaseFirestoreException.Code.ALREADY_EXISTS,
            FirebaseFirestoreException.Code.ABORTED ->
                RepositoryError.Conflict(
                    message = e.localizedMessage ?: "Conflicto de datos",
                    cause = e
                )

            FirebaseFirestoreException.Code.UNAUTHENTICATED ->
                RepositoryError.Auth(
                    message = e.localizedMessage ?: "Error de autenticación",
                    cause = e
                )

            else ->
                RepositoryError.Unknown(
                    message = e.localizedMessage ?: "Error de base de datos",
                    cause = e
                )
        }

    private fun isRateLimitException(e: Throwable): Boolean {
        val msg = e.message?.lowercase() ?: return false
        return msg.startsWith("demasiados") || msg.contains("rate") || msg.contains("límite")
    }

    private fun authErrorMessage(errorCode: String, localizedMessage: String?): String = when (errorCode) {
        "ERROR_INVALID_EMAIL" -> "El formato del correo es inválido"
        "ERROR_WRONG_PASSWORD" -> "Contraseña incorrecta"
        "ERROR_USER_NOT_FOUND" -> "No existe una cuenta con este correo"
        "ERROR_USER_DISABLED" -> "Esta cuenta ha sido deshabilitada"
        "ERROR_EMAIL_ALREADY_IN_USE" -> "Este correo ya está registrado. Prueba iniciar sesión."
        "ERROR_WEAK_PASSWORD" -> "La contraseña es muy débil (mínimo 6 caracteres)"
        "ERROR_OPERATION_NOT_ALLOWED" -> "El registro con correo electrónico no está habilitado"
        "ERROR_TOO_MANY_REQUESTS" -> "Demasiados intentos. Intenta más tarde."
        "ERROR_NETWORK_REQUEST_FAILED" -> "Error de conexión. Verifica tu internet."
        "ERROR_REQUIRES_RECENT_LOGIN" -> "Por seguridad, debes cerrar sesión y volver a entrar"
        "ERROR_EXPIRED_ACTION_CODE" -> "El enlace expiró. Solicita uno nuevo desde la pantalla de login."
        "ERROR_INVALID_ACTION_CODE" -> "Enlace inválido. Solicita uno nuevo desde la pantalla de login."
        "ERROR_INVALID_CREDENTIAL" -> "Credencial inválida. Verifica tus datos."
        "ERROR_USER_TOKEN_EXPIRED" -> "Tu sesión expiró. Inicia sesión nuevamente."
        "ERROR_ACCOUNT_EXISTS_WITH_DIFFERENT_CREDENTIAL" -> "Ya existe una cuenta con este correo usando otro método de inicio de sesión."
        else -> "Error de autenticación: ${localizedMessage ?: "Error desconocido"}"
    }
}
