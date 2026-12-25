package com.eventos.banana.core.security

import android.content.Context
import com.google.firebase.appcheck.FirebaseAppCheck
import dagger.hilt.android.qualifiers.ApplicationContext
import com.eventos.banana.core.logging.AppLogger
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Firebase App Check Integration Helper
 *
 * App Check protege los backends de Firebase contra accesos no autorizados,
 * atestando que las peticiones vienen únicamente de la app legítima.
 */
@Singleton
class AppCheckHelper @Inject constructor(
    @ApplicationContext private val context: Context
) {

    companion object {
        private const val TAG = "AppCheckHelper"
    }

    /**
     * Inicializa App Check. Debe llamarse desde Application.onCreate()
     * antes de usar cualquier otro servicio de Firebase.
     *
     * El proveedor concreto se resuelve por source set:
     * - debug: proveedor Debug de App Check (fallback Play Integrity si !isDebug)
     * - release: PlayIntegrityAppCheckProviderFactory
     *
     * @param isDebug Pasa BuildConfig.DEBUG aquí
     */
    fun initialize(isDebug: Boolean) {
        val provider = createAppCheckProviderFactory(isDebug)
        FirebaseAppCheck.getInstance().installAppCheckProviderFactory(provider)
        AppLogger.d("$TAG: App Check inicializado correctamente")
    }
}
