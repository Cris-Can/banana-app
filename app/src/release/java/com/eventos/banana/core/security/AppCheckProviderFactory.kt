package com.eventos.banana.core.security

import com.eventos.banana.core.logging.AppLogger
import com.google.firebase.appcheck.AppCheckProviderFactory
import com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory

@Suppress("UNUSED_PARAMETER")
internal fun createAppCheckProviderFactory(isDebug: Boolean): AppCheckProviderFactory {
    AppLogger.d("AppCheckHelper: Inicializando Play Integrity App Check Provider")
    return PlayIntegrityAppCheckProviderFactory.getInstance()
}
