package com.eventos.banana.data.repository

import com.eventos.banana.domain.model.NotificationType
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import javax.inject.Inject

class EventNotificationHelper @Inject constructor(
    private val firestore: FirebaseFirestore,
    private val notificationRepository: NotificationRepository,
    private val firebaseAuth: FirebaseAuth
) {
    suspend fun notifyBatch(
        participantIds: List<String>,
        excludeUserId: String? = null,
        title: String,
        message: String,
        eventId: String,
        type: NotificationType
    ) {
        val recipients = participantIds
            .filter { it.isNotBlank() && it != excludeUserId }
            .distinct()
        if (recipients.isEmpty()) return

        notificationRepository.sendBatchEventNotifications(
            eventId = eventId,
            recipientIds = recipients,
            title = title,
            message = message,
            type = type
        ).getOrThrow()
    }
}
