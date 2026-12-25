package com.eventos.banana

import android.app.Application
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import com.eventos.banana.di.ApplicationScope
import dagger.hilt.android.HiltAndroidApp
import timber.log.Timber
import com.eventos.banana.core.logging.AppLogger
import com.google.firebase.crashlytics.FirebaseCrashlytics
import androidx.work.Configuration
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.hilt.work.HiltWorkerFactory
import com.eventos.banana.core.security.AppCheckHelper
import com.eventos.banana.workers.CleanupWorker
import javax.inject.Inject
import coil.ImageLoader
import coil.ImageLoaderFactory
import java.util.concurrent.TimeUnit

@HiltAndroidApp
class BananaApp : Application(), Configuration.Provider, ImageLoaderFactory {
    
    @Inject lateinit var workerFactory: HiltWorkerFactory

    @Inject
    lateinit var imageLoader: ImageLoader

    /** Coil usará el ImageLoader con disk/memory cache configurado en AppModule. */
    override fun newImageLoader(): ImageLoader = imageLoader

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(workerFactory)
            .build()

    @Inject
    lateinit var appCheckHelper: AppCheckHelper

    @Inject
    @ApplicationScope
    lateinit var applicationScope: CoroutineScope

    override fun onCreate() {
        super.onCreate()

        // 0. 🔒 CRITICAL: Initialize App Check BEFORE any Firebase usage
        appCheckHelper.initialize(BuildConfig.DEBUG)

        // 1. Timber Logging Init 🪵
        if (BuildConfig.DEBUG) {
            Timber.plant(Timber.DebugTree())
        } else {
            Timber.plant(CrashlyticsTree())
        }




        // 🔔 CRITICAL: Notification Channels MUST be created synchronously
        // If created in IO, a push could arrive before channels exist → silently dropped
        com.eventos.banana.util.NotificationHelper.createChannels(this)

        // 🧹 Schedule periodic cleanup of old notifications & profile views
        val cleanupConstraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
        val cleanupRequest = PeriodicWorkRequestBuilder<CleanupWorker>(
            24, TimeUnit.HOURS
        )
            .setConstraints(cleanupConstraints)
            .build()
        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            "cleanup_notifications",
            ExistingPeriodicWorkPolicy.KEEP,
            cleanupRequest
        )

        // 3. HEAVY INITS -> Background Thread 🚀
        applicationScope.launch {
            // 🌍 Places API (Network/Disk IO)
            try {
                if (!com.google.android.libraries.places.api.Places.isInitialized()) {
                    com.google.android.libraries.places.api.Places.initialize(applicationContext, BuildConfig.PLACES_API_KEY)
                }
            } catch (e: Exception) {
                AppLogger.e(e, "Places API init failed")
            }
        }

        // 📺 AdMob (Inicializa SDK + Pre-carga primer anuncio recompensado)

        // AdMob requiere Main thread (no ejecutar dentro de applicationScope/Dispatchers.IO)
        try {
            com.eventos.banana.util.AdMobHelper.initialize(this@BananaApp)
            AppLogger.d("AdMobHelper.initialize() completed")
        } catch (e: Exception) {
            AppLogger.e(e, "AdMob init failed")
        }
    }
}

/**
 * 🌲 Custom Timber Tree to report non-fatal errors to Crashlytics in Production
 */
class CrashlyticsTree : Timber.Tree() {
    override fun log(priority: Int, tag: String?, message: String, t: Throwable?) {
        if (priority == android.util.Log.VERBOSE || priority == android.util.Log.DEBUG) {
            return
        }

        val crashlytics = FirebaseCrashlytics.getInstance()
        crashlytics.setCustomKey("priority", priority)
        tag?.let { crashlytics.setCustomKey("tag", it) }
        crashlytics.log(message)

        if (t != null) {
            crashlytics.recordException(t)
        }
    }
}
