package com.eventos.banana.ui.profile

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.storage.StorageMetadata
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import com.eventos.banana.util.ImageCompressor
import com.eventos.banana.core.logging.AppLogger
import javax.inject.Inject

data class IdentityVerificationUiState(
    val isUploading: Boolean = false,
    val statusMessage: String? = null,
    val isError: Boolean = false
)

@HiltViewModel
class IdentityVerificationViewModel @Inject constructor(
    private val firebaseStorage: FirebaseStorage,
    private val firestore: FirebaseFirestore
) : ViewModel() {

    private val _uiState = MutableStateFlow(IdentityVerificationUiState())
    val uiState: StateFlow<IdentityVerificationUiState> = _uiState.asStateFlow()

    fun verifyIdentity(context: Context, imageUri: android.net.Uri, userId: String) {
        _uiState.value = IdentityVerificationUiState(isUploading = true)

        viewModelScope.launch {
            try {
                val storageRef = firebaseStorage.reference
                    .child("identityDocs/$userId/front.jpg")

                val bytes = ImageCompressor.compressFromUri(
                    context, imageUri,
                    maxWidth = 1920, maxHeight = 1920, quality = 70
                ) ?: context.contentResolver.openInputStream(imageUri)?.use { stream ->
                    stream.readBytes()
                }

                if (bytes == null) {
                    _uiState.value = IdentityVerificationUiState(
                        statusMessage = "Error al procesar la imagen",
                        isError = true
                    )
                    return@launch
                }

                val metadata = StorageMetadata.Builder()
                    .setContentType("image/jpeg")
                    .build()

                storageRef.putBytes(bytes, metadata).await()

                firestore.collection("users")
                    .document(userId)
                    .update("identityVerificationStatus", "pending")
                    .await()

                AppLogger.d("identityVerificationStatus=pending written for $userId")
                _uiState.value = IdentityVerificationUiState(
                    statusMessage = "Foto subida correctamente. Un administrador revisará tu documentación."
                )
            } catch (e: Exception) {
                AppLogger.e(e, "Error en verificación de identidad")
                _uiState.value = IdentityVerificationUiState(
                    statusMessage = "Error: ${e.message}",
                    isError = true
                )
            }
        }
    }

    fun resetState() {
        _uiState.value = IdentityVerificationUiState()
    }
}
