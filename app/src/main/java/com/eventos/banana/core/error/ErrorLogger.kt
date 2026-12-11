package com.eventos.banana.core.error

import com.eventos.banana.core.logging.AppLogger

/**
 * Routes [RepositoryError] instances to the appropriate [AppLogger] method.
 *
 * Signature note: AppLogger specialized methods accept an [Exception], so we
 * wrap [Throwable] causes when necessary. For [RepositoryError] types that
 * carry no Throwable cause we synthesise a lightweight exception to preserve
 * the message for Crashlytics.
 */
object ErrorLogger {

    /**
     * Logs [error] using the correct [AppLogger] channel for its type.
     *
     * @param context  Class/tag where the error originated (e.g. "EventRepository").
     * @param operation Human-readable operation name (e.g. "fetchNearbyEvents").
     * @param error    The typed error to log.
     */
    fun logError(context: String, operation: String, error: RepositoryError) {
        when (error) {
            is RepositoryError.Network ->
                AppLogger.logNetworkError(
                    endpoint = "$context/$operation",
                    error = error.cause.toException(error.message)
                )

            is RepositoryError.Database ->
                AppLogger.logDatabaseError(
                    operation = operation,
                    error = error.cause.toException(error.message),
                    collection = context
                )

            is RepositoryError.Storage ->
                AppLogger.logDatabaseError(
                    operation = "Storage/$operation",
                    error = error.cause.toException(error.message),
                    collection = context
                )

            is RepositoryError.Auth ->
                AppLogger.logAuthError(
                    event = "$context/$operation",
                    error = error.cause.toException(error.message)
                )

            is RepositoryError.Permission ->
                AppLogger.logAuthError(
                    event = "$context/$operation",
                    error = error.cause.toException(error.message)
                )

            is RepositoryError.NotFound ->
                AppLogger.w(context, "$operation: ${error.message}")

            is RepositoryError.Conflict ->
                AppLogger.w(context, "$operation: ${error.message}")

            is RepositoryError.RateLimit ->
                AppLogger.logNetworkError(
                    endpoint = "$context/$operation",
                    error = error.cause.toException(error.message)
                )

            is RepositoryError.Unknown -> {
                val exception = error.cause.toException(error.message)
                AppLogger.logCriticalError(
                    context = "$context/$operation",
                    error = exception
                )
                AppLogger.recordException(exception)
            }
        }
    }

    // â”€â”€ Helper â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€

    /**
     * Converts a nullable [Throwable] to an [Exception] compatible with AppLogger.
     * If the cause is already an [Exception] it is returned as-is.
     * Otherwise a wrapper [RuntimeException] carrying [fallbackMessage] is created.
     */
    private fun Throwable?.toException(fallbackMessage: String): Exception =
        when (this) {
            is Exception -> this
            null -> RuntimeException(fallbackMessage)
            else -> RuntimeException(fallbackMessage, this)
        }
}
