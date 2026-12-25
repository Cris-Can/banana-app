package com.eventos.banana.notifications

import android.Manifest
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.eventos.banana.MainActivity
import com.eventos.banana.R
import com.eventos.banana.data.repository.UserCoreRepository
import com.eventos.banana.data.repository.UserMessagingRepository
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import com.eventos.banana.core.logging.AppLogger
import javax.inject.Inject

@AndroidEntryPoint
class AppFirebaseMessagingService : FirebaseMessagingService() {

    @Inject lateinit var userMessagingRepository: UserMessagingRepository
    @Inject lateinit var userCoreRepository: UserCoreRepository
    @Inject lateinit var auth: FirebaseAuth

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onDestroy() {
        super.onDestroy()
        serviceScope.cancel()
    }

    override fun onMessageReceived(remoteMessage: RemoteMessage) {
        val title = remoteMessage.notification?.title ?: remoteMessage.data["title"]
        val body = remoteMessage.notification?.body ?: remoteMessage.data["message"] ?: remoteMessage.data["body"]

        if (title != null || body != null) {
            val senderId = remoteMessage.data["senderId"]
            val currentUid = auth.currentUser?.uid

            if (senderId != null && senderId == currentUid) {
                return
            }

            sendNotification(title, body, remoteMessage.data)
        }
    }

    override fun onNewToken(token: String) {
        val uid = auth.currentUser?.uid
        if (uid != null) {
            AppLogger.d("FCM", "Token rotated for $uid, syncing...")
            serviceScope.launch {
                userMessagingRepository.verifyAndSyncFcmToken(uid)
                val profile = userCoreRepository.getUserProfile(uid)
                if (profile != null) {
                    userMessagingRepository.syncNotificationTopics(profile)
                }
            }
        } else {
            AppLogger.w("FCM", "Token rotated but no user logged in")
        }
    }

    private fun sendNotification(title: String?, messageBody: String?, data: Map<String, String>) {
        val intent = Intent(this, MainActivity::class.java)
        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP)

        data.forEach { (key, value) ->
            intent.putExtra(key, value)
        }

        val pendingIntent = PendingIntent.getActivity(
            this, System.currentTimeMillis().toInt(), intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val serverChannelId = data["channelId"] ?: "banana_channel_01"
        val defaultSoundUri = android.media.RingtoneManager.getDefaultUri(android.media.RingtoneManager.TYPE_NOTIFICATION)

        val notificationBuilder = NotificationCompat.Builder(this, serverChannelId)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(messageBody)
            .setAutoCancel(true)
            .setSound(defaultSoundUri)
            .setContentIntent(pendingIntent)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            AppLogger.w("FCM", "Notificación omitida: permiso POST_NOTIFICATIONS no concedido")
            return
        }

        NotificationManagerCompat.from(this).notify(System.currentTimeMillis().toInt(), notificationBuilder.build())
    }
}
