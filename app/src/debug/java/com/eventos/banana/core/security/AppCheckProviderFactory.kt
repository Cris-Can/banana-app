package com.eventos.banana.core.security

import com.eventos.banana.core.logging.AppLogger
import com.google.firebase.appcheck.AppCheckProviderFactory
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory

internal fun createAppCheckProviderFactory(isDebug: Boolean): AppCheckProviderFactory {
    return if (isDebug) {
        AppLogger.d("AppCheckHelper: Inicializando Debug App Check Provider")
        DebugAppCheckProviderFactory.getInstance()
    } else {
        AppLogger.d("AppCheckHelper: Inicializando Play Integrity App Check Provider")
        PlayIntegrityAppCheckProviderFactory.getInstance()
    }
}
