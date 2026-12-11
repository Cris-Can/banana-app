package com.eventos.banana.core.error

/**
 * Sealed hierarchy representing all possible errors that can originate
 * from the repository layer. ViewModels and UseCases should handle these
 * types instead of raw exceptions.
 */
sealed class RepositoryError(
    open val message: String,
    open val cause: Throwable? = null
) {
    /** Network connectivity or timeout failure. */
    data class Network(
        override val message: String = "Error de red",
        override val cause: Throwable? = null
    ) : RepositoryError(message, cause)

    /** Firestore read-write failure. */
    data class Database(
        override val message: String = "Error de base de datos",
        override val cause: Throwable? = null
    ) : RepositoryError(message, cause)

    /** Firebase Storage upload/download failure. */
    data class Storage(
        override val message: String = "Error de almacenamiento",
        override val cause: Throwable? = null
    ) : RepositoryError(message, cause)

    /** Firebase Auth or session error. */
    data class Auth(
        override val message: String = "Error de autenticación",
        override val cause: Throwable? = null
    ) : RepositoryError(message, cause)

    /** The caller lacks permission for the requested operation. */
    data class Permission(
        override val message: String = "Sin permisos para esta operación",
        override val cause: Throwable? = null
    ) : RepositoryError(message, cause)

    /** The requested resource does not exist. */
    data class NotFound(
        override val message: String = "Recurso no encontrado",
        override val cause: Throwable? = null
    ) : RepositoryError(message, cause)

    /** Write conflict — document already exists or transaction aborted. */
    data class Conflict(
        override val message: String = "Conflicto de datos",
        override val cause: Throwable? = null
    ) : RepositoryError(message, cause)

    /** Request was throttled; caller may retry after [retryAfterMs] ms. */
    data class RateLimit(
        override val message: String = "Demasiadas solicitudes. Intenta más tarde",
        val retryAfterMs: Long = 0,
        override val cause: Throwable? = null
    ) : RepositoryError(message, cause)

    /** Any unclassified error. */
    data class Unknown(
        override val message: String = "Error desconocido",
        override val cause: Throwable? = null
    ) : RepositoryError(message, cause)
}
