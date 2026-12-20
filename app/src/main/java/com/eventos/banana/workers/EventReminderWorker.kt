package com.eventos.banana.workers

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.eventos.banana.R
import com.eventos.banana.util.NotificationHelper
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import androidx.hilt.work.HiltWorker
import com.eventos.banana.core.logging.AppLogger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import kotlin.math.abs

@HiltWorker
class EventReminderWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val firestore: FirebaseFirestore,
    private val firebaseAuth: FirebaseAuth
) : CoroutineWorker(appContext, workerParams) {

    companion object {
        const val KEY_EVENT_TITLE = "eventTitle"
        const val KEY_EVENT_ID = "eventId"
    }

    override suspend fun doWork(): Result {
        val fallbackTitle = inputData.getString(KEY_EVENT_TITLE)
            ?: applicationContext.getString(R.string.reminder_fallback_title)
        val eventId = inputData.getString(KEY_EVENT_ID)
            ?: run {
                AppLogger.w("Missing eventId in input data")
                return Result.failure()
            }

        val uid = firebaseAuth.currentUser?.uid ?: run {
            AppLogger.d("EventReminderWorker: no signed-in user, skipping reminder")
            return Result.success()
        }

        val eventDoc = try {
            firestore.collection("events").document(eventId).get().await()
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            AppLogger.e(e, "EventReminderWorker: error loading event $eventId")
            return Result.retry()
        }

        if (!eventDoc.exists()) {
            AppLogger.d("EventReminderWorker: event $eventId no longer exists, skipping")
            return Result.success()
        }

        val status = eventDoc.getString("status")
        if (status != "OPEN") {
            AppLogger.d("EventReminderWorker: event $eventId status=$status, skipping")
            return Result.success()
        }

        val creatorId = eventDoc.getString("creatorId")
        val approved = (eventDoc.get("approvedParticipants") as? List<*>)
            ?.filterIsInstance<String>()
            ?: emptyList()
        if (creatorId != uid && !approved.contains(uid)) {
            AppLogger.d("EventReminderWorker: user is no longer a participant of $eventId, skipping")
            return Result.success()
        }

        val startAt = eventDoc.getLong("startAt") ?: 0L
        if (startAt <= System.currentTimeMillis()) {
            AppLogger.d("EventReminderWorker: event $eventId already started or past, skipping")
            return Result.success()
        }

        val eventTitle = eventDoc.getString("title")?.takeIf { it.isNotBlank() } ?: fallbackTitle

        NotificationHelper.sendLocalNotification(
            context = applicationContext,
            channelId = NotificationHelper.CHANNEL_REMINDERS,
            notificationId = abs(eventId.hashCode()),
            title = applicationContext.getString(R.string.reminder_title),
            body = applicationContext.getString(R.string.reminder_body, eventTitle)
        )

        return Result.success()
    }
}
