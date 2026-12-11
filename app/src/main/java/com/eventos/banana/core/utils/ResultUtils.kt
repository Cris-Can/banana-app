package com.eventos.banana.core.utils

import com.eventos.banana.core.error.ErrorLogger
import com.eventos.banana.core.error.ErrorMapper
import com.eventos.banana.core.error.RepositoryError
import kotlinx.coroutines.CancellationException

/**
 * Executes [block] safely, mapping any exception to a [RepositoryError] and
 * returning [Result.failure] with an [Exception] carrying the error message.
 *
 * **Backward compatibility:** All existing ViewModels expect `Result<T>` with
 * a plain [Exception], not a [RepositoryError]. This wrapper preserves that
 * contract while centralising error mapping and logging.
 *
 * @param context   Class/tag where the call originates (e.g. "EventRepository").
 * @param operation Human-readable name of the operation (e.g. "fetchEvent").
 * @param block     The suspend lambda to execute.
 */
suspend fun <T> safeCall(
    context: String,
    operation: String,
    block: suspend () -> T
): Result<T> = try {
    Result.success(block())
} catch (e: CancellationException) {
    throw e
} catch (e: Exception) {
    val error = ErrorMapper.mapToRepositoryError(e, operation)
    ErrorLogger.logError(context, operation, error)
    Result.failure(Exception(error.message, error.cause))
}

/**
 * Executes [block] safely and returns the list on success, or [emptyList] on failure.
 * Logs the error via [ErrorLogger].
 */
suspend fun <T> safeListCall(
    context: String,
    operation: String,
    block: suspend () -> List<T>
): List<T> = try {
    block()
} catch (e: CancellationException) {
    throw e
} catch (e: Exception) {
    val error = ErrorMapper.mapToRepositoryError(e, operation)
    ErrorLogger.logError(context, operation, error)
    emptyList()
}

/**
 * Executes [block] safely and returns the boolean result on success, or `false` on failure.
 * Logs the error via [ErrorLogger].
 */
suspend fun safeBooleanCall(
    context: String,
    operation: String,
    block: suspend () -> Boolean
): Boolean = try {
    block()
} catch (e: CancellationException) {
    throw e
} catch (e: Exception) {
    val error = ErrorMapper.mapToRepositoryError(e, operation)
    ErrorLogger.logError(context, operation, error)
    false
}

/**
 * Executes [block] safely and returns the nullable result on success, or `null` on failure.
 * Logs the error via [ErrorLogger].
 */
suspend fun <T> safeNullableCall(
    context: String,
    operation: String,
    block: suspend () -> T?
): T? = try {
    block()
} catch (e: CancellationException) {
    throw e
} catch (e: Exception) {
    val error = ErrorMapper.mapToRepositoryError(e, operation)
    ErrorLogger.logError(context, operation, error)
    null
}
