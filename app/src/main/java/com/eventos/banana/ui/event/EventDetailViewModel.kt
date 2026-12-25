package com.eventos.banana.ui.event

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.eventos.banana.data.repository.EventRepository
import com.eventos.banana.domain.model.EventDetailUiState
import com.eventos.banana.domain.model.JoinRequest
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.CancellationException
import com.eventos.banana.data.repository.UserRepository
import com.eventos.banana.core.logging.AppLogger

import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import com.eventos.banana.data.repository.SubscriptionRepository
import com.eventos.banana.data.repository.EncounterRepository

@HiltViewModel(assistedFactory = EventDetailViewModel.Factory::class)
class EventDetailViewModel @AssistedInject constructor(
    @Assisted private val eventId: String,
    private val repository: EventRepository,
    private val userRepository: UserRepository,
    private val subscriptionRepository: SubscriptionRepository,
    private val encounterRepository: EncounterRepository,
    private val processCheckInUseCase: com.eventos.banana.domain.usecase.event.ProcessCheckInUseCase
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(eventId: String): EventDetailViewModel
    }

    private val _uiState =
        MutableStateFlow<EventDetailUiState>(EventDetailUiState.Loading)
    val uiState: StateFlow<EventDetailUiState> = _uiState

    private val _snackbarEvent = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val snackbarEvent: SharedFlow<String> = _snackbarEvent.asSharedFlow()

    private val _navigationEvent = MutableSharedFlow<EventDetailNavEvent>(extraBufferCapacity = 1)
    val navigationEvent: SharedFlow<EventDetailNavEvent> = _navigationEvent.asSharedFlow()

    // 🆕 Track join submission state for UI feedback
    private val _joinSubmissionState = MutableStateFlow<JoinSubmissionState>(JoinSubmissionState.Idle)
    val joinSubmissionState: StateFlow<JoinSubmissionState> = _joinSubmissionState

    // 🆕 Track approval/rejection results
    private val _actionState = MutableStateFlow<ActionState>(ActionState.Idle)
    val actionState: StateFlow<ActionState> = _actionState


    private val _adUnlockState = MutableStateFlow<UnlockState>(UnlockState.Idle)
    val adUnlockState: StateFlow<UnlockState> = _adUnlockState

    // 🔔 New-request alert: emitted once per batch of new pending requests
    private val _newRequestAlert = MutableStateFlow<String?>(null)
    val newRequestAlert: StateFlow<String?> = _newRequestAlert

    // Tracks last known pending count to detect growth
    private var lastKnownPendingCount = -1 // -1 = not yet initialized

    init {
        loadEvent()
    }


    private fun loadEvent() {
        viewModelScope.launch {
            repository.listenToEvent(eventId)
                .catch { e ->
                    _uiState.value = EventDetailUiState.Error(
                        e.message ?: "Error al observar el evento"
                    )
                }
                .collect { event ->
                            // 🛡️ SANITIZE DATA: Filter out potential nulls from Firestore lists (Ghost data)
                            @Suppress("UNCHECKED_CAST")
                            val safePending = (event.pendingRequests as? List<JoinRequest?>)?.filterNotNull() ?: emptyList()
                            @Suppress("UNCHECKED_CAST")
                            val safeApproved = (event.approvedParticipants as? List<String?>)?.filterNotNull() ?: emptyList()
                            @Suppress("UNCHECKED_CAST")
                            val safeRejected = (event.rejectedParticipants as? List<String?>)?.filterNotNull() ?: emptyList()
                            
                            val sanitizedEvent = event.copy(
                                pendingRequests = safePending,
                                approvedParticipants = safeApproved,
                                rejectedParticipants = safeRejected
                            )

                            // 1. Emit event immediately (Sanitized)
                            val currentState = _uiState.value
                            val currentProfiles = (currentState as? EventDetailUiState.Success)?.userProfiles ?: emptyMap()
                            _uiState.value = EventDetailUiState.Success(sanitizedEvent, userProfiles = currentProfiles)

                            // 🔔 Detect new pending requests (only after first load)
                            val newPendingCount = safePending.size
                            if (lastKnownPendingCount >= 0 && newPendingCount > lastKnownPendingCount) {
                                val delta = newPendingCount - lastKnownPendingCount
                                val alertMsg = if (delta == 1) "Nueva solicitud de unirse" else "$delta nuevas solicitudes de unirse"
                                _newRequestAlert.value = alertMsg
                            }
                            lastKnownPendingCount = newPendingCount
        
                            // 2. Batch fetch profiles for creator + participants + APPLICANTS
                            val applicants = sanitizedEvent.pendingRequests.map { it.userId }
                            val userIdsToFetch = (sanitizedEvent.approvedParticipants + listOf(sanitizedEvent.creatorId) + applicants).distinct()

                    // Filter IDs that are missing or are just placeholders "Usuario"
                    val missingIds = userIdsToFetch.filter { uid ->
                        !currentProfiles.containsKey(uid) || currentProfiles[uid]?.nickname == "Usuario"
                    }
                    
                    if (missingIds.isNotEmpty()) {
                        AppLogger.d("Batch fetching ${missingIds.size} users")
                        try {
                            // ⚡ BATCH FETCH
                            val fetchedList = userRepository.getUsers(missingIds)
                            
                            // Merge into map
                            val newProfiles = currentProfiles.toMutableMap()
                            newProfiles.putAll(fetchedList.associateBy { it.uid })
                            
                            // Better logic for fallback:
                            missingIds.forEach { reqUid ->
                                // If still missing or dummy (and not updated by fetch), set dummy
                                val profile = newProfiles[reqUid]
                                if (profile == null || (profile.nickname == "Usuario" && fetchedList.none { it.uid == reqUid })) {
                                    newProfiles[reqUid] = com.eventos.banana.domain.model.UserProfile(uid = reqUid, nickname = "Usuario")
                                }
                            }

                            _uiState.value = EventDetailUiState.Success(sanitizedEvent, userProfiles = newProfiles)
                            
                        } catch (e: Exception) {
                            if (e is CancellationException) throw e
                            AppLogger.e(e, "Failed batch fetch")
                        }
                    }
                }
        }
    }

    // ---------- SOLICITUDES ----------
    fun approveParticipant(participantId: String) {
        viewModelScope.launch {
            _actionState.value = ActionState.Loading
            val result = repository.approveParticipant(eventId, participantId)
            if (result.isSuccess) {
                 // 📊 Stats: Cloud Function "onParticipantApproved" se encarga automáticamente
                 _actionState.value = ActionState.Success("Participante aprobado")
            } else {
                 _actionState.value = ActionState.Error(result.exceptionOrNull()?.message ?: "Error al aprobar")
            }
        }
    }

    fun rejectParticipant(participantId: String) {
        viewModelScope.launch {
            _actionState.value = ActionState.Loading
            val result = repository.rejectParticipant(eventId, participantId)
            if (result.isSuccess) {
                _actionState.value = ActionState.Success("Participante rechazado")
            } else {
                _actionState.value = ActionState.Error(result.exceptionOrNull()?.message ?: "Error al rechazar")
            }
        }
    }
    
    fun resetActionState() {
        _actionState.value = ActionState.Idle
    }

    fun resetNewRequestAlert() {
        _newRequestAlert.value = null
    }



    fun requestJoinEventWithAnswers(
        userId: String,
        answers: Map<String, String>
    ) {
        viewModelScope.launch {
            _joinSubmissionState.value = JoinSubmissionState.Loading
            
            // 🚨 Check if event is PUBLIC first to skip Limits?
            // User requested that Public events be "unrestricted".
            // However, premium/free limits on "Joins" might still apply?
            // "Sin restricción de usuarios" usually means approval restrictions.
            // Let's keep the join count limit (3/month) for now unless strictly told otherwise.
            
            // Check Limits
            val canJoin = subscriptionRepository.canJoinEvent(userId)
            if (canJoin.isFailure) {
                _joinSubmissionState.value = JoinSubmissionState.Error("NETWORK_ERROR")
                return@launch
            }
            if (!canJoin.getOrDefault(false)) {
                _joinSubmissionState.value = JoinSubmissionState.Error("LIMIT_REACHED")
                return@launch
            }

            try {
                // Fetch event to check if public
                // Ideally this info is passed in, but we can trust the repo or current state
                val currentEvent = (_uiState.value as? EventDetailUiState.Success)?.event
                
                if (currentEvent?.isPublic == true) {
                     // 🌍 DIRECT JOIN
                     val result = repository.joinEventDirectly(eventId, userId)
                     if (result.isSuccess) {
                         // 📊 Cuota de uniones y stats: onParticipantApproved en Cloud Functions
                         // contabiliza la unión una sola vez del lado servidor.
                         _joinSubmissionState.value = JoinSubmissionState.Success
                     } else {
                         _joinSubmissionState.value = JoinSubmissionState.Error(result.exceptionOrNull()?.message ?: "Error")
                     }
                } else {
                    // 🔒 RESTRICTED JOIN (Normal)
                    val userNickname = userRepository.getUserProfile(userId)?.nickname ?: "Usuario"
                    val answersWithNickname = answers + ("_nickname" to userNickname)
    
                    val result = repository.requestJoinEventWithAnswers(
                        eventId = eventId,
                        userId = userId,
                        answers = answersWithNickname
                    )
    
                    if (result.isSuccess) {
                        // 📊 Cuota de uniones: onParticipantApproved la contabiliza
                        // una sola vez al entrar la solicitud en pendingRequests.
                        // 📊 eventsRequestedCount se incrementa al aprobar la solicitud.
                        _joinSubmissionState.value = JoinSubmissionState.Success
                    } else {
                        _joinSubmissionState.value = JoinSubmissionState.Error(
                            result.exceptionOrNull()?.message ?: "Error desconocido"
                        )
                    }
                }
            } catch (e: Exception) {
                _joinSubmissionState.value = JoinSubmissionState.Error(e.message ?: "Excepción inesperada")
            }
        }
    }

    fun resetJoinSubmissionState() {
        _joinSubmissionState.value = JoinSubmissionState.Idle
        _adUnlockState.value = UnlockState.Idle
    }

    fun resetAdUnlockState() {
        _adUnlockState.value = UnlockState.Idle
    }

    // ---------- ADS LOGIC ----------
    fun watchAd(activity: android.app.Activity, userId: String) {
        viewModelScope.launch {
            val profile = userRepository.getUserProfile(userId)
            if (profile != null && profile.adEventsUnlocked >= com.eventos.banana.util.AppConstants.ADS_MAX_UNLOCKS) {
                _adUnlockState.value = UnlockState.AlreadyMaxed
                return@launch
            }

            _adUnlockState.value = UnlockState.LoadingAd

            com.eventos.banana.util.AdMobHelper.loadRewardedAd(activity)

            com.eventos.banana.util.AdMobHelper.showRewardedAd(
                activity = activity,
                onUserEarnedReward = {
                    viewModelScope.launch {
                        val result = subscriptionRepository.recordAdWatchSecure(userId)
                        if (result.isSuccess) {
                            val (unlocked, progress) = result.getOrThrow()
                            if (progress == 0) { // Reset means we looped -> Unlocked!
                                _adUnlockState.value = UnlockState.Unlocked
                            } else {
                                _adUnlockState.value = UnlockState.Progress(progress, com.eventos.banana.util.AppConstants.ADS_PER_UNLOCK)
                            }
                        } else {
                            _adUnlockState.value = UnlockState.Error("Error guardando progreso: ${result.exceptionOrNull()?.message}")
                        }
                    }
                },
                onAdDismissed = {
                     if (_adUnlockState.value == UnlockState.LoadingAd) {
                         _adUnlockState.value = UnlockState.Idle // User closed without watching
                     }
                }
            )
        }
    }

    // ---------- A15.1 MODERACIÓN ----------
    private fun emitActionResult(result: Result<Unit>, successMessage: String, errorPrefix: String) {
        if (result.isSuccess) {
            _snackbarEvent.tryEmit(successMessage)
        } else {
            _snackbarEvent.tryEmit("$errorPrefix: ${result.exceptionOrNull()?.message ?: "Error desconocido"}")
        }
    }

    fun cancelEvent(reason: String) {
        viewModelScope.launch {
            val result = repository.cancelEvent(eventId, reason)
            emitActionResult(result, "Evento cancelado", "Error al cancelar")
            if (result.isSuccess) {
                _navigationEvent.tryEmit(EventDetailNavEvent.NavigateHome)
            }
        }
    }

    fun closeEvent() {
        viewModelScope.launch {
            val result = repository.closeEvent(eventId)
            emitActionResult(result, "Evento cerrado", "Error al cerrar")
            if (result.isSuccess) {
                _navigationEvent.tryEmit(EventDetailNavEvent.NavigateHome)
            }
        }
    }

    fun removeParticipant(userId: String) {
        viewModelScope.launch {
            val result = repository.removeParticipant(eventId, userId)
            emitActionResult(result, "Participante eliminado", "Error al eliminar participante")
        }
    }

    fun deleteEvent() {
        viewModelScope.launch {
            val result = repository.deleteEvent(eventId)
            emitActionResult(result, "Evento eliminado", "Error al eliminar")
            if (result.isSuccess) {
                _navigationEvent.tryEmit(EventDetailNavEvent.NavigateHomeClearStack)
            }
        }
    }

    // 💾 SAVE & ATTENDANCE (A30)
    private val _isSaved = MutableStateFlow(false)
    val isSaved: StateFlow<Boolean> = _isSaved

    private val _hasAttended = MutableStateFlow(false)
    val hasAttended: StateFlow<Boolean> = _hasAttended

    // 🆕 Check-in State for UI loading/error
    private val _checkInState = MutableStateFlow<CheckInState>(CheckInState.Idle)
    val checkInState: StateFlow<CheckInState> = _checkInState

    fun loadUserInteractionState(userId: String) {
        viewModelScope.launch {
            // Saved State
            val profile = userRepository.getUserProfile(userId)
            _isSaved.value = profile?.savedEventIds?.contains(eventId) == true

            // Attendance State
            // We only check technical participation (GPS) here. 
            // Creator status is checked in UI or combined later.
            _hasAttended.value = encounterRepository.hasCheckIn(eventId, userId)
        }
    }

    private val saveToggleMutex = kotlinx.coroutines.sync.Mutex()

    fun toggleSaveEvent(userId: String) {
        viewModelScope.launch {
            saveToggleMutex.withLock {
                val desiredSaved = !_isSaved.value
                val result = userRepository.toggleEventSaved(userId, eventId, desiredSaved)
                if (result.isSuccess) {
                    _isSaved.value = desiredSaved
                } else {
                    _snackbarEvent.tryEmit(
                        "No se pudo actualizar guardados: ${result.exceptionOrNull()?.message ?: "Error"}"
                    )
                }
            }
        }
    }

    fun performCheckIn(userId: String) {
        viewModelScope.launch {
            _checkInState.value = CheckInState.Loading
            try {
                val result = processCheckInUseCase(eventId, userId)
                
                if (result.isSuccess) {
                    _hasAttended.value = true
                    _checkInState.value = CheckInState.Success
                } else {
                    _checkInState.value = CheckInState.Error(result.exceptionOrNull()?.message ?: "Error desconocido")
                }
            } catch (e: Exception) {
                _checkInState.value = CheckInState.Error(e.message ?: "Error inesperado")
            }
        }
    }
    
    fun resetCheckInState() {
        _checkInState.value = CheckInState.Idle
    }

    fun boostWithCredit(currentUserId: String) {
        viewModelScope.launch {
            _actionState.value = ActionState.Loading
            val result = repository.boostEventWithCredit(eventId)
            if (result.isSuccess) {
                // El listener de listenToEvent actualiza el estado del evento (no se re-suscribe).
                _actionState.value = ActionState.Success("✅ Evento destacado con 1 crédito")
            } else {
                val message = result.exceptionOrNull()?.message
                _actionState.value = ActionState.Error(
                    message?.takeIf { it.isNotBlank() } ?: "❌ No se pudo destacar el evento"
                )
            }
        }
    }
    suspend fun searchUsers(query: String): List<com.eventos.banana.domain.model.UserProfile> {
        return userRepository.searchUsers(query)
    }

    suspend fun sendSharedEventNotification(eventId: String, eventTitle: String, targetUserId: String, currentUserId: String) {
        val profile = userRepository.getUserProfile(currentUserId)
        val nickname = profile?.nickname ?: "Usuario"
        repository.sendSharedEventNotification(eventId, eventTitle, targetUserId, nickname)
    }

    suspend fun sendCollaboratorInvite(eventId: String, eventTitle: String, invitedUserId: String, currentUserId: String): Result<Unit> {
        val profile = userRepository.getUserProfile(currentUserId)
        val nickname = profile?.nickname ?: "Usuario"
        return repository.sendCollaboratorInvite(eventId, eventTitle, invitedUserId, nickname)
    }

    suspend fun acceptCollaboratorInvite(eventId: String, userId: String, userNickname: String): Result<Unit> {
        return repository.acceptCollaboratorInvite(eventId, userId, userNickname)
    }

    suspend fun updateEventDescription(eventId: String, newDescription: String): Result<Unit> {
        return repository.updateEventDescription(eventId, newDescription)
    }

    fun shareEventInBanana(targetUserId: String, currentUserId: String?) {
        if (currentUserId.isNullOrBlank()) return
        viewModelScope.launch {
            try {
                val eventTitle = (_uiState.value as? EventDetailUiState.Success)?.event?.title ?: ""
                sendSharedEventNotification(eventId, eventTitle, targetUserId, currentUserId)
                _actionState.value = ActionState.Success("Evento compartido")
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                AppLogger.e(e, "shareEventInBanana error")
                _actionState.value = ActionState.Error("No se pudo compartir el evento")
            }
        }
    }

    fun inviteCollaborator(targetUserId: String, currentUserId: String?) {
        if (currentUserId.isNullOrBlank()) return
        viewModelScope.launch {
            val eventTitle = (_uiState.value as? EventDetailUiState.Success)?.event?.title ?: ""
            val result = sendCollaboratorInvite(eventId, eventTitle, targetUserId, currentUserId)
            if (result.isSuccess) {
                _actionState.value = ActionState.Success("Invitación enviada")
            } else {
                _actionState.value = ActionState.Error("No se pudo enviar la invitación")
            }
        }
    }

    fun acceptCollaboratorInvite(currentUserId: String?, nickname: String?) {
        if (currentUserId.isNullOrBlank()) return
        viewModelScope.launch {
            val safeNickname = nickname?.takeIf { it.isNotBlank() } ?: "Usuario"
            val result = acceptCollaboratorInvite(eventId, currentUserId, safeNickname)
            if (result.isSuccess) {
                _actionState.value = ActionState.Success("Ahora eres colaborador")
            } else {
                _actionState.value = ActionState.Error("No se pudo aceptar la invitación")
            }
        }
    }

    fun submitEventDescription(newDescription: String) {
        viewModelScope.launch {
            val result = updateEventDescription(eventId, newDescription)
            if (result.isSuccess) {
                _actionState.value = ActionState.Success("Descripción actualizada")
            } else {
                _actionState.value = ActionState.Error("No se pudo actualizar la descripción")
            }
        }
    }

    fun isCollaborator(event: com.eventos.banana.domain.model.Event, userId: String): Boolean {
        return event.collaborators.contains(userId)
    }

    fun isPendingCollaborator(event: com.eventos.banana.domain.model.Event, userId: String): Boolean {
        return event.pendingCollaboratorInvites.contains(userId)
    }
}

sealed interface EventDetailNavEvent {
    object NavigateHome : EventDetailNavEvent
    object NavigateHomeClearStack : EventDetailNavEvent
}

sealed interface JoinSubmissionState {
    object Idle : JoinSubmissionState
    object Loading : JoinSubmissionState
    object Success : JoinSubmissionState
    data class Error(val message: String) : JoinSubmissionState
}

sealed interface CheckInState {
    object Idle : CheckInState
    object Loading : CheckInState
    object Success : CheckInState
    data class Error(val message: String) : CheckInState
}
sealed interface ActionState {
    object Idle : ActionState
    object Loading : ActionState
    data class Success(val message: String) : ActionState
    data class Error(val message: String) : ActionState
}
