package com.eventos.banana.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.functions.FirebaseFunctions
import com.google.firebase.functions.FirebaseFunctionsException
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import com.eventos.banana.core.logging.AppLogger
import javax.inject.Inject

data class RedeemUiState(
    val isRedeeming: Boolean = false,
    val result: String? = null,
    val isError: Boolean = false
)

@HiltViewModel
class SettingsRedeemViewModel @Inject constructor(
    private val firebaseFunctions: FirebaseFunctions
) : ViewModel() {

    private val _uiState = MutableStateFlow(RedeemUiState())
    val uiState: StateFlow<RedeemUiState> = _uiState.asStateFlow()

    fun redeemCode(code: String, successMessage: String, errorMessage: String, connectionErrorMessage: String) {
        if (code.isBlank()) return
        _uiState.value = RedeemUiState(isRedeeming = true)

        viewModelScope.launch {
            try {
                val data = hashMapOf("code" to code)
                val result = firebaseFunctions
                    .getHttpsCallable("redeemFounderCode")
                    .call(data)
                    .await()

                @Suppress("UNCHECKED_CAST")
                val response = result.data as? Map<String, Any>
                val message = response?.get("message")?.toString() ?: successMessage
                _uiState.value = RedeemUiState(result = message)
            } catch (e: FirebaseFunctionsException) {
                _uiState.value = RedeemUiState(
                    result = e.message ?: errorMessage,
                    isError = true
                )
            } catch (e: Exception) {
                _uiState.value = RedeemUiState(
                    result = connectionErrorMessage,
                    isError = true
                )
            }
        }
    }

    fun resetResult() {
        _uiState.value = RedeemUiState()
    }
}
