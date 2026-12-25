package com.eventos.banana

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.eventos.banana.core.logging.AppLogger
import com.eventos.banana.navigation.AppNavigation
import com.eventos.banana.navigation.Screen
import com.eventos.banana.ui.auth.SessionViewModel
import com.eventos.banana.ui.components.PermissionRationaleDialog
import com.eventos.banana.ui.theme.PanoramasTheme
import com.eventos.banana.util.NetworkUtils
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@AndroidEntryPoint
class MainActivity : FragmentActivity() {

    private val requestLocationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    private val requestNotificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) {
            // Encadenar solicitud de ubicación después de responder notificaciones
            requestLocationPermissionIfNeeded()
        }

    private var showNotificationRationale by mutableStateOf(false)
    private var showLocationRationale by mutableStateOf(false)
    private var pendingRoute by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // GMS Security Patch (Background) usando lifecycleScope para evitar memory leaks
        lifecycleScope.launch(Dispatchers.IO) {
            try {
                com.google.android.gms.security.ProviderInstaller.installIfNeeded(this@MainActivity)
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                AppLogger.e(e, "Failed to install GMS Provider")
            }
        }

        // Chequeo silencioso de conectividad (solo debug/info, sin contaminar Crashlytics ni Toast en prod)
        lifecycleScope.launch {
            val isConnected = NetworkUtils.checkRealConnectivity(this@MainActivity)
            AppLogger.d("Real Internet Access: $isConnected")
        }

        pendingRoute = extractRouteFromIntent(intent)
        requestStartupPermissions()

        setContent {
            val sessionViewModel: SessionViewModel = hiltViewModel()
            val profileUiState by sessionViewModel.profileUiState.collectAsStateWithLifecycle()

            var localTheme by remember { mutableStateOf<String?>(null) }
            val currentTheme = localTheme ?: profileUiState.profile?.appTheme ?: "SUNSET"

            PanoramasTheme(themeMode = currentTheme) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    AppNavigation(
                        startDestination = pendingRoute ?: Screen.Splash.route,
                        onThemeChanged = { newTheme -> localTheme = newTheme }
                    )

                    if (showNotificationRationale) {
                        PermissionRationaleDialog(
                            title = "Notificaciones",
                            description = "+panoramas necesita notificarte sobre nuevos mensajes y cambios en tus eventos.",
                            icon = Icons.Default.Notifications,
                            onDismiss = {
                                showNotificationRationale = false
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    requestNotificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    requestLocationPermissionIfNeeded()
                                }
                            }
                        )
                    }

                    if (showLocationRationale) {
                        PermissionRationaleDialog(
                            title = "Ubicación",
                            description = "+panoramas usa tu ubicación para encontrarte eventos cerca de ti y permitirte hacer check-in.",
                            icon = Icons.Default.LocationOn,
                            onDismiss = {
                                showLocationRationale = false
                                requestLocationPermission.launch(Manifest.permission.ACCESS_FINE_LOCATION)
                            }
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        // Solo actualizar ruta pendiente sin recrear el árbol Compose ni relanzar permisos
        extractRouteFromIntent(intent)?.let { route ->
            pendingRoute = route
        }
    }

    private fun requestStartupPermissions() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val notifPerm = Manifest.permission.POST_NOTIFICATIONS
            when {
                ContextCompat.checkSelfPermission(this, notifPerm) == PackageManager.PERMISSION_GRANTED -> {
                    requestLocationPermissionIfNeeded()
                }
                shouldShowRequestPermissionRationale(notifPerm) -> {
                    showNotificationRationale = true
                }
                else -> requestNotificationPermission.launch(notifPerm)
            }
        } else {
            requestLocationPermissionIfNeeded()
        }
    }

    private fun requestLocationPermissionIfNeeded() {
        val locPerm = Manifest.permission.ACCESS_FINE_LOCATION
        when {
            ContextCompat.checkSelfPermission(this, locPerm) == PackageManager.PERMISSION_GRANTED -> Unit
            shouldShowRequestPermissionRationale(locPerm) -> {
                showLocationRationale = true
            }
            else -> requestLocationPermission.launch(locPerm)
        }
    }

    private fun extractRouteFromIntent(intent: Intent?): String? {
        val notifType = intent?.getStringExtra("type") ?: return null
        val fromUserId = intent.getStringExtra("fromUserId")
        val eventId = intent.getStringExtra("eventId")

        return when (notifType) {
            "FRIEND_REQUEST" -> Screen.Friends(tab = 1).route
            "FRIEND_ACCEPTED" -> Screen.Friends(tab = 0).route
            "NEW_MESSAGE" -> {
                val chatId = intent.getStringExtra("conversationId")
                if (!chatId.isNullOrBlank()) Screen.Chat(chatId).route else null
            }
            "PROFILE_VIEW", "RATING" -> {
                if (!fromUserId.isNullOrBlank()) Screen.PublicProfile(fromUserId).route else Screen.Notifications.route
            }
            "EVENT_UPDATE", "EVENT_WALL_POST" -> {
                if (!eventId.isNullOrBlank()) Screen.EventDetail(eventId, tab = 1).route else Screen.Notifications.route
            }
            "JOIN_REQUEST_SENT",
            "JOIN_REJECTED",
            "REMOVED_FROM_EVENT",
            "RATING_REMINDER",
            "JOIN_APPROVED",
            "EVENT_CREATED",
            "EVENT_CANCELLED",
            "EVENT_CLOSED",
            "EVENT_MENTION",
            "EVENT_SHARED",
            "COLLABORATOR_INVITE",
            "COLLABORATOR_ACCEPTED" -> {
                if (!eventId.isNullOrBlank()) Screen.EventDetail(eventId).route else Screen.Notifications.route
            }
            else -> null
        }
    }
}
