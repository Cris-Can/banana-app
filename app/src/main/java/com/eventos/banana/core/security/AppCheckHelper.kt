package com.eventos.banana.core.security

import android.content.Context
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory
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
     * @param isDebug Pasa BuildConfig.DEBUG aquí
     */
    fun initialize(isDebug: Boolean) {
        val provider = if (isDebug) {
            AppLogger.d("$TAG: Inicializando Debug App Check Provider")
            DebugAppCheckProviderFactory.getInstance()
        } else {
            AppLogger.d("$TAG: Inicializando Play Integrity App Check Provider")
            PlayIntegrityAppCheckProviderFactory.getInstance()
        }

        FirebaseAppCheck.getInstance().installAppCheckProviderFactory(provider)
        AppLogger.d("$TAG: App Check inicializado correctamente")
    }
}