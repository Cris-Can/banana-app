package com.eventos.banana.ui.event

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import com.eventos.banana.core.logging.AppLogger
import com.eventos.banana.domain.model.EventDetailUiState

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun EventDetailRoute(
    uiState: EventDetailUiState,
    currentUserId: String,
    isEmailVerified: Boolean,
    initialTab: Int = 0,
    onJoinClick: () -> Unit,
    onApproveClick: (String) -> Unit,
    onRejectClick: (String) -> Unit,
    onCancelEvent: (String) -> Unit,
    onCloseEvent: () -> Unit,
    onRemoveParticipant: (String) -> Unit,
    onDeleteEvent: () -> Unit,
    onRateUser: (String) -> Unit,
    onUserClick: (String) -> Unit,
    onRateParticipants: (com.eventos.banana.domain.model.Event) -> Unit,
    onBoostClick: () -> Unit,
    onBoostWithCredit: () -> Unit = {},
    credits: Int = 0,
    isSaved: Boolean,
    onToggleSave: () -> Unit,
    hasAttended: Boolean,
    checkInState: com.eventos.banana.ui.event.CheckInState,
    onCheckInClick: () -> Unit,
    onResetCheckInState: () -> Unit,
    actionState: com.eventos.banana.ui.event.ActionState = com.eventos.banana.ui.event.ActionState.Idle,
    onResetActionState: () -> Unit = {},
    joinSubmissionState: com.eventos.banana.ui.event.JoinSubmissionState = com.eventos.banana.ui.event.JoinSubmissionState.Idle,
    onResetJoinSubmissionState: () -> Unit = {},
    adUnlockState: UnlockState = UnlockState.Idle,
    onWatchAd: () -> Unit = {},
    onResetAdUnlockState: () -> Unit = {},
    onEditEvent: () -> Unit = {},
    onShareInBanana: (String) -> Unit = {},
    searchUsers: suspend (String) -> kotlin.collections.List<com.eventos.banana.domain.model.UserProfile> = { emptyList() },
    onInviteCollaborator: suspend (String) -> Unit = {},
    onAcceptCollaborator: () -> Unit = {},
    onUpdateDescription: suspend (String) -> Unit = {},
    sharedTransitionScope: SharedTransitionScope,
    animatedVisibilityScope: AnimatedVisibilityScope
) {
    when (uiState) {

        is EventDetailUiState.Loading -> {
            Box(Modifier.fillMaxSize(), Alignment.Center) {
                CircularProgressIndicator()
            }
        }

        is EventDetailUiState.Error -> {
            Box(Modifier.fillMaxSize(), Alignment.Center) {
                Text(uiState.message)
            }
        }

        is EventDetailUiState.Success -> {
            
            // ⏰ SCHEDULE / CANCEL REMINDER (A39)
            val event = uiState.event
            val isApproved = event.approvedParticipants.contains(currentUserId) || event.creatorId == currentUserId
            val context = androidx.compose.ui.platform.LocalContext.current
            val workName = "reminder_${event.id}"
            androidx.compose.runtime.LaunchedEffect(
                event.id,
                event.startAt,
                event.status,
                event.title,
                isApproved
            ) {
                val workManager = androidx.work.WorkManager.getInstance(context)
                val shouldRemind = isApproved &&
                    event.status == com.eventos.banana.domain.model.EventStatus.OPEN &&
                    event.startAt > System.currentTimeMillis()

                if (!shouldRemind) {
                    workManager.cancelUniqueWork(workName)
                    return@LaunchedEffect
                }

                val timeDiff = event.startAt - System.currentTimeMillis()
                val oneHour = 60 * 60 * 1000L
                // Notify 1 hour before, or immediately if less than 1 hour left (but still future)
                val delay = if (timeDiff > oneHour) timeDiff - oneHour else 0L

                val data = androidx.work.workDataOf(
                    "eventId" to event.id,
                    "eventTitle" to event.title
                )

                val request = androidx.work.OneTimeWorkRequestBuilder<com.eventos.banana.workers.EventReminderWorker>()
                    .setInitialDelay(delay, java.util.concurrent.TimeUnit.MILLISECONDS)
                    .setInputData(data)
                    .addTag(workName)
                    .build()

                // REPLACE: si cambia el horario o el título se reprograma el recordatorio.
                workManager.enqueueUniqueWork(
                    workName,
                    androidx.work.ExistingWorkPolicy.REPLACE,
                    request
                )

                AppLogger.d("EventDetailRoute: Scheduled reminder for ${event.title} in ${delay/1000}s")
            }

            EventDetailScreen(
                event = uiState.event,
                currentUserId = currentUserId,
                isEmailVerified = isEmailVerified,
                isJoining = uiState.isJoining,
                onJoinClick = onJoinClick,
                onApproveClick = onApproveClick,
                onRejectClick = onRejectClick,
                onCancelEvent = onCancelEvent,
                onCloseEvent = onCloseEvent,
                onRemoveParticipant = onRemoveParticipant,
                onDeleteEvent = onDeleteEvent,
                onRateUser = onRateUser,
                onUserClick = onUserClick,
                onRateParticipants = onRateParticipants,
                onBoostClick = onBoostClick,
                onBoostWithCredit = onBoostWithCredit,
                credits = credits,
                initialTab = initialTab,
                eventState = uiState, // Pass full state
                isSaved = isSaved,
                onToggleSave = onToggleSave,
                hasAttended = hasAttended,
                checkInState = checkInState,
                onCheckInClick = onCheckInClick,
                onResetCheckInState = onResetCheckInState,
                actionState = actionState,
                onResetActionState = onResetActionState,
                joinSubmissionState = joinSubmissionState,
                onResetJoinSubmissionState = onResetJoinSubmissionState,
                adUnlockState = adUnlockState,
                onWatchAd = onWatchAd,
                onResetAdUnlockState = onResetAdUnlockState,
                onEditEvent = onEditEvent,
                onShareInBanana = onShareInBanana,
                searchUsers = searchUsers,
                onInviteCollaborator = onInviteCollaborator,
                onAcceptCollaborator = onAcceptCollaborator,
                onUpdateDescription = onUpdateDescription,
                sharedTransitionScope = sharedTransitionScope,
                animatedVisibilityScope = animatedVisibilityScope
            )
        }
    }
}
