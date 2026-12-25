package com.eventos.banana.core.logging

import com.google.firebase.crashlytics.FirebaseCrashlytics
import timber.log.Timber

object AppLogger {

    object Tags {
        const val AUTH = "Banana_Auth"
        const val BILLING = "Banana_Billing"
        const val NOTIFICATIONS = "Banana_Notifications"
        const val MESSAGING = "Banana_Messaging"
        const val EVENTS = "Banana_Events"
        const val USERS = "Banana_Users"
        const val RATINGS = "Banana_Ratings"
        const val LOCATION = "Banana_Location"
        const val AUDIO = "Banana_Audio"
        const val NETWORK = "Banana_Network"
        const val DATABASE = "Banana_Database"
        const val SECURITY = "Banana_Security"
        const val PERFORMANCE = "Banana_Performance"
    }

    // ── Timber-compatible logging passthroughs ──────────────────────────────

    /**
     * Las llamadas legacy con formato y un único argumento String (p. ej. "User %s ...", userId)
     * se conservan detectando el especificador de formato en el primer parámetro.
     */
    private fun isFormatString(tag: String): Boolean = tag.contains('%')

    fun v(message: String?, vararg args: Any?) = Timber.v(message, *args)
    fun v(throwable: Throwable?, message: String?, vararg args: Any?) = Timber.v(throwable, message, *args)
    fun v(tag: String, message: String) =
        if (isFormatString(tag)) Timber.v(tag, message) else Timber.tag(tag).v(message)

    fun d(message: String?, vararg args: Any?) = Timber.d(message, *args)
    fun d(throwable: Throwable?, message: String?, vararg args: Any?) = Timber.d(throwable, message, *args)
    fun d(tag: String, message: String) =
        if (isFormatString(tag)) Timber.d(tag, message) else Timber.tag(tag).d(message)

    fun i(message: String?, vararg args: Any?) = Timber.i(message, *args)
    fun i(throwable: Throwable?, message: String?, vararg args: Any?) = Timber.i(throwable, message, *args)
    fun i(tag: String, message: String) =
        if (isFormatString(tag)) Timber.i(tag, message) else Timber.tag(tag).i(message)

    fun w(message: String?, vararg args: Any?) = Timber.w(message, *args)
    fun w(throwable: Throwable?, message: String?, vararg args: Any?) = Timber.w(throwable, message, *args)
    fun w(tag: String, message: String) =
        if (isFormatString(tag)) Timber.w(tag, message) else Timber.tag(tag).w(message)

    fun e(message: String?, vararg args: Any?) = Timber.e(message, *args)
    fun e(throwable: Throwable?, message: String?, vararg args: Any?) = Timber.e(throwable, message, *args)

    // ── Tagged variant (for internal use / explicit routing) ───────────────

    fun e(tag: String, message: String, throwable: Throwable? = null) {
        Timber.tag(tag).e(throwable, message)
    }

    /**
     * Reporta la excepción una sola vez vía Timber; en producción [CrashlyticsTree]
     * la envía a Crashlytics (sin llamada directa adicional a recordException).
     */
    fun recordException(exception: Throwable, tag: String = Tags.SECURITY) {
        e(tag, "Exception: ${exception.message}", exception)
    }

    fun setCrashlyticsKey(key: String, value: String) {
        FirebaseCrashlytics.getInstance().setCustomKey(key, value)
    }

    fun setUserId(userId: String) {
        FirebaseCrashlytics.getInstance().setUserId(userId)
    }

    fun logAuthError(event: String, error: Exception, details: Map<String, Any> = emptyMap()) {
        val detailStr = details.entries.joinToString(", ") { "${it.key}=${it.value}" }
        e(Tags.AUTH, "Auth Error: $event - $detailStr", error)
    }

    fun logCriticalError(context: String, error: Exception, additionalInfo: Map<String, Any> = emptyMap()) {
        val infoStr = additionalInfo.entries.joinToString(", ") { "${it.key}=${it.value}" }

        // Log to Timber
        e(Tags.SECURITY, "🚨 CRITICAL ERROR in $context: ${error.message}", error)
        e(Tags.SECURITY, "Additional info: $infoStr")

        // Set context for Crashlytics
        setCrashlyticsKey("critical_error_context", context)
        setCrashlyticsKey("critical_error_time", System.currentTimeMillis().toString())
        additionalInfo.forEach { (key, value) ->
            setCrashlyticsKey("critical_error_$key", value.toString())
        }
    }

    fun logNetworkError(endpoint: String, error: Exception, retryCount: Int = 0) {
        e(Tags.NETWORK, "Network error on $endpoint (retry: $retryCount): ${error.message}", error)
    }

    fun logDatabaseError(operation: String, error: Exception, collection: String = "") {
        e(Tags.DATABASE, "Database error in $operation ($collection): ${error.message}", error)
    }
}