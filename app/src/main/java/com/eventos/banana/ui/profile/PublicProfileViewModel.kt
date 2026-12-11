package com.eventos.banana.ui.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.eventos.banana.data.repository.UserRepository
import com.eventos.banana.data.repository.AuthRepository
import com.eventos.banana.domain.model.UserProfile
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import com.google.firebase.crashlytics.FirebaseCrashlytics
import com.eventos.banana.core.logging.AppLogger

enum class FriendStatus {
    NONE,
    FRIEND,
    REQUEST_SENT,
    REQUEST_RECEIVED,
    SELF // Viewing own profile via public link
}

data class PublicProfileUiState(
    val isLoading: Boolean = false,
    val profile: UserProfile? = null,
    val friendStatus: FriendStatus = FriendStatus.NONE,
    val error: String? = null
)

@HiltViewModel(assistedFactory = PublicProfileViewModel.Factory::class)
class PublicProfileViewModel @AssistedInject constructor(
    @Assisted private val targetUid: String,
    val userRepository: UserRepository,
    val authRepository: AuthRepository
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(targetUid: String): PublicProfileViewModel
    }

    private val _uiState = MutableStateFlow(PublicProfileUiState())
    val uiState: StateFlow<PublicProfileUiState> = _uiState

    private val _isBlocked = MutableStateFlow(false)
    val isBlocked: StateFlow<Boolean> = _isBlocked.asStateFlow()

    private val _snackbarEvent = MutableSharedFlow<String>()
    val snackbarEvent: SharedFlow<String> = _snackbarEvent.asSharedFlow()

    init {
        loadProfile(targetUid)
    }


    fun loadProfile(targetUid: String) {
        val currentUid = authRepository.currentUid()
        
        if (targetUid == currentUid) {
             // Viewing self, though usually redirected to ProfileScreen
        }

        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true)
            try {
                AppLogger.d("Loading profile for $targetUid")
                
                // 🛡️ BLOCK CHECK
                if (currentUid != null) {
                    val blockedList = userRepository.getBlockedUsers(currentUid)
                    _isBlocked.value = blockedList.contains(targetUid)
                }

                val profile = userRepository.getUserProfile(targetUid)
                
                if (profile != null) {
                    AppLogger.d("Profile found: ${profile.nickname}")
                    
                    // 👁️ TRACK VIEW
                    if (currentUid != null && currentUid != targetUid) {
                        launch { // Fire and forget inside scope, don't block UI
                            try {
                                userRepository.recordProfileView(currentUid, targetUid)
                            } catch (e: Exception) {
                                AppLogger.e(e, "Error recording view")
                            }
                        }
                    }

                    val status = calculateFriendStatusV2(currentUid, targetUid)
                    _uiState.value = PublicProfileUiState(
                        isLoading = false,
                        profile = profile,
                        friendStatus = status
                    )
                } else {
                    // 👻 GHOST PROFILE FALLBACK
                    // If profile doesn't exist in DB, show a generated one to prevent UI error
                    AppLogger.w("Profile not found for $targetUid. Using Ghost Profile.")
                    FirebaseCrashlytics.getInstance().recordException(Exception("Ghost Profile created for missing user uid: $targetUid"))
                    val ghostProfile = UserProfile(
                        uid = targetUid,
                        nickname = "Usuario",
                        email = "",
                        aboutMe = "Perfil no disponible"
                    )
                    val status = calculateFriendStatusV2(currentUid, targetUid)
                    _uiState.value = PublicProfileUiState(
                        isLoading = false,
                        profile = ghostProfile,
                        friendStatus = status
                    )
                }
            } catch (e: Exception) {
                AppLogger.e(e, "Error loading profile")
                _uiState.value = PublicProfileUiState(isLoading = false, error = "Error de conexión")
            }
        }
    }

    /**
     * Calcula el estado de amistad consultando las colecciones V2 (fuente canónica).
     */
    private suspend fun calculateFriendStatusV2(currentUid: String?, targetUid: String): FriendStatus {
        if (currentUid == null) return FriendStatus.NONE
        if (currentUid == targetUid) return FriendStatus.SELF

        return try {
            // Hacer las 3 consultas V2 en paralelo para minimizar latencia
            val friendJob = viewModelScope.async {
                userRepository.observeActualFriendships(currentUid).first().contains(targetUid)
            }
            val sentJob = viewModelScope.async {
                userRepository.observeActualFriendRequestsSent(currentUid).first().contains(targetUid)
            }
            val receivedJob = viewModelScope.async {
                userRepository.observeActualFriendRequestsReceived(currentUid).first().contains(targetUid)
            }

            val isFriend = friendJob.await()
            val sentRequest = sentJob.await()
            val receivedRequest = receivedJob.await()

            when {
                isFriend -> FriendStatus.FRIEND
                sentRequest -> FriendStatus.REQUEST_SENT
                receivedRequest -> FriendStatus.REQUEST_RECEIVED
                else -> FriendStatus.NONE
            }
        } catch (e: Exception) {
            AppLogger.e(e, "Error calculando friendStatus V2")
            FriendStatus.NONE
        }
    }

    fun sendFriendRequest(targetUid: String) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true)
            userRepository.sendFriendRequest(targetUid)
            loadProfile(targetUid) // Recargar para actualizar UI
        }
    }

    fun acceptFriendRequest(requesterUid: String) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true)
            userRepository.acceptFriendRequest(requesterUid)
            loadProfile(requesterUid)
        }
    }
    fun blockUser(targetUid: String) {
        val currentUid = authRepository.currentUid() ?: return
        viewModelScope.launch {
            try {
                userRepository.blockUser(currentUid, targetUid)
                _isBlocked.value = true
            } catch (e: Exception) {
                AppLogger.e(e, "Error blocking user")
                _snackbarEvent.tryEmit("Error al bloquear usuario")
            }
        }
    }

    fun unblockUser(targetUid: String) {
        val currentUid = authRepository.currentUid() ?: return
        viewModelScope.launch {
            try {
                userRepository.unblockUser(currentUid, targetUid)
                _isBlocked.value = false
            } catch (e: Exception) {
                AppLogger.e(e, "Error unblocking user")
                _snackbarEvent.tryEmit("Error al desbloquear usuario")
            }
        }
    }

    fun reportUser(reportedUid: String, reason: String) {
        val currentUid = authRepository.currentUid() ?: return
        viewModelScope.launch {
            try {
                userRepository.reportUser(currentUid, reportedUid, reason)
            } catch (e: Exception) {
                AppLogger.e(e, "Error reporting user")
                _snackbarEvent.tryEmit("Error al reportar usuario")
            }
        }
    }
}
