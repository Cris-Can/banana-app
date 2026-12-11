package com.eventos.banana.ui.admin

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.eventos.banana.data.repository.MessageRepository
import com.eventos.banana.data.repository.UserAdminRepository
import com.eventos.banana.data.repository.UserRepository
import com.eventos.banana.domain.model.UserProfile
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import com.eventos.banana.core.logging.AppLogger
import javax.inject.Inject

data class AdminToolsUiState(
    val snackbarMessage: String? = null,
    val isGenerating: Boolean = false,
    val generatedCode: String? = null,
    val selectedDurationDays: Int? = 30,
    val isCleaning: Boolean = false,
    val showCleanupConfirm: Boolean = false,
    val isRepairing: Boolean = false,
    val repairResult: String? = null,
    val isRepairingConversations: Boolean = false,
    val conversationRepairResult: String? = null,
    val adminSearchQuery: String = "",
    val adminSearchResults: List<UserProfile> = emptyList(),
    val isSearchingAdmin: Boolean = false,
    val isSettingAdmin: Boolean = false
)

@HiltViewModel
class AdminToolsViewModel @Inject constructor(
    private val userRepository: UserRepository,
    private val messageRepository: MessageRepository,
    private val userAdminRepository: UserAdminRepository
) : ViewModel() {

    private val _state = MutableStateFlow(AdminToolsUiState())
    val state: StateFlow<AdminToolsUiState> = _state.asStateFlow()

    private var searchJob: Job? = null

    fun generateFounderCode(currentUserId: String) {
        viewModelScope.launch {
            _state.update { it.copy(isGenerating = true, snackbarMessage = null) }
            val duration = _state.value.selectedDurationDays
            val result = userRepository.generateFounderCode(currentUserId, duration)
            if (result.isSuccess) {
                val code = result.getOrNull().also {
                    if (it == null) {
                        AppLogger.w("generateFounderCode returned success with null code")
                    }
                }
                _state.update { it.copy(generatedCode = code, isGenerating = false) }
            } else {
                _state.update {
                    it.copy(
                        snackbarMessage = "❌ Error: ${result.exceptionOrNull()?.message ?: "No se pudo crear el código"}",
                        isGenerating = false
                    )
                }
            }
        }
    }

    fun setSelectedDurationDays(days: Int?) {
        _state.update { it.copy(selectedDurationDays = days) }
    }

    fun clearGeneratedCode() {
        _state.update { it.copy(generatedCode = null) }
    }

    fun showCleanupConfirm(show: Boolean) {
        _state.update { it.copy(showCleanupConfirm = show) }
    }

    fun cleanupDatabase() {
        viewModelScope.launch {
            _state.update { it.copy(isCleaning = true, showCleanupConfirm = false) }
            val result = userRepository.cleanupUsersDatabase()
            if (result.isSuccess) {
                val message = result.getOrNull().also {
                    if (it == null) {
                        AppLogger.w("cleanupUsersDatabase returned success with null message")
                    }
                }
                _state.update { it.copy(snackbarMessage = "✅ $message", isCleaning = false) }
            } else {
                _state.update { it.copy(snackbarMessage = "❌ Error: ${result.exceptionOrNull()?.message}", isCleaning = false) }
            }
        }
    }

    fun repairGhostCounters() {
        viewModelScope.launch {
            _state.update { it.copy(isRepairing = true, repairResult = null) }
            val result = userRepository.repairGhostCounters()
            if (result.isSuccess) {
                val r = result.getOrNull()
                _state.update { it.copy(
                    isRepairing = false,
                    repairResult = "✅ ${r?.usuariosProcesados ?: 0} usuarios corregidos, ${r?.totalFriendships ?: 0} friendships reales, ${r?.totalPendingRequests ?: 0} requests reales"
                )}
            } else {
                _state.update { it.copy(
                    isRepairing = false,
                    repairResult = "❌ Error: ${result.exceptionOrNull()?.message ?: "desconocido"}"
                )}
            }
        }
    }

    fun repairConversations() {
        viewModelScope.launch {
            _state.update { it.copy(isRepairingConversations = true, conversationRepairResult = null) }
            val result = messageRepository.repairCorruptedConversations()
            if (result.isSuccess) {
                val r = result.getOrNull()
                val removed = r?.get("removedCount") ?: r?.get("removed") ?: 0
                val migrated = r?.get("migratedCount") ?: r?.get("migrated") ?: 0
                val errors = r?.get("errorCount") ?: r?.get("errors") ?: 0
                _state.update { it.copy(
                    isRepairingConversations = false,
                    conversationRepairResult = "✅ Eliminadas: $removed, Migradas: $migrated, Errores: $errors"
                )}
            } else {
                _state.update { it.copy(
                    isRepairingConversations = false,
                    conversationRepairResult = "❌ Error: ${result.exceptionOrNull()?.message ?: "desconocido"}"
                )}
            }
        }
    }

    fun searchUsersForAdmin(query: String) {
        _state.update { it.copy(adminSearchQuery = query) }
        searchJob?.cancel()
        if (query.length < 2) {
            _state.update { it.copy(adminSearchResults = emptyList(), isSearchingAdmin = false) }
            return
        }
        searchJob = viewModelScope.launch {
            _state.update { it.copy(isSearchingAdmin = true) }
            delay(300)
            val results = userAdminRepository.searchUsersForAdmin(query)
            _state.update { it.copy(adminSearchResults = results, isSearchingAdmin = false) }
        }
    }

    fun setAdminUser(targetUserId: String, isAdmin: Boolean) {
        viewModelScope.launch {
            _state.update { it.copy(isSettingAdmin = true) }
            val result = userAdminRepository.setAdminUser(targetUserId, isAdmin)
            if (result.isSuccess) {
                val action = if (isAdmin) "otorgado" else "revocado"
                _state.update {
                    it.copy(
                        snackbarMessage = "Admin $action correctamente",
                        isSettingAdmin = false,
                        adminSearchResults = it.adminSearchResults.map { u ->
                            if (u.uid == targetUserId) u.copy(admin = isAdmin) else u
                        }
                    )
                }
            } else {
                _state.update {
                    it.copy(
                        snackbarMessage = "Error: ${result.exceptionOrNull()?.message ?: "No se pudo completar"}",
                        isSettingAdmin = false
                    )
                }
            }
        }
    }

    fun dismissSnackbar() {
        _state.update { it.copy(snackbarMessage = null) }
    }
}
