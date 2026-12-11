package com.eventos.banana.workers

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.eventos.banana.R
import com.eventos.banana.util.NotificationHelper
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import androidx.hilt.work.HiltWorker
import com.eventos.banana.core.logging.AppLogger
import kotlin.math.abs

@HiltWorker
class EventReminderWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    companion object {
        const val KEY_EVENT_TITLE = "eventTitle"
        const val KEY_EVENT_ID = "eventId"
    }

    override suspend fun doWork(): Result {
        val eventTitle = inputData.getString(KEY_EVENT_TITLE)
            ?: applicationContext.getString(R.string.reminder_fallback_title)
        val eventId = inputData.getString(KEY_EVENT_ID)
            ?: run {
                AppLogger.w("Missing eventId in input data")
                return Result.failure()
            }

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
