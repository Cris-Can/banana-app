package com.eventos.banana.ui.messages

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.eventos.banana.data.repository.MessageRepository
import com.eventos.banana.data.repository.UserRepository
import com.eventos.banana.util.AudioPlayerHelper
import com.eventos.banana.util.AudioRecorderHelper
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import com.eventos.banana.core.logging.AppLogger


@HiltViewModel(assistedFactory = ChatViewModel.Factory::class)
class ChatViewModel @AssistedInject constructor(
    val repository: MessageRepository,
    @Assisted("chat_conversationId") private val conversationId: String,
    @Assisted("chat_currentUserId") private val currentUserId: String,
    private val audioRecorderHelper: AudioRecorderHelper,
    private val audioPlayerHelper: AudioPlayerHelper,
    private val userRepository: UserRepository
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(
            @Assisted("chat_conversationId") conversationId: String,
            @Assisted("chat_currentUserId") currentUserId: String
        ): ChatViewModel
    }

    private val _activeConversationId = MutableStateFlow<String?>(null)
    val activeConversationId = _activeConversationId.asStateFlow()

    private val _snackbarEvent = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val snackbarEvent: SharedFlow<String> = _snackbarEvent.asSharedFlow()

    private var resolvedConversationId: String? = null

    init {
        if (conversationId.startsWith("usr_")) {
            AppLogger.d("init: usr_ prefix detected, conversationId=$conversationId, launching resolve")
            viewModelScope.launch {
                val resolved = resolveConversation()
                AppLogger.d("init: resolveConversation returned=$resolved")
                if (resolved != null) {
                    _activeConversationId.value = resolved
                } else {
                    AppLogger.w("init: resolvedConversationId is NULL, _activeConversationId NOT set")
                }
            }
        } else {
            // ID de conversación existente (incluye IDs legacy conv_* y chat_*):
            // se usa directamente sin recrear la conversación.
            resolvedConversationId = conversationId
            _activeConversationId.value = conversationId
        }
    }

    private suspend fun resolveConversation(): String? {
        if (!conversationId.startsWith("usr_")) {
            resolvedConversationId = conversationId
            return conversationId
        }
        resolvedConversationId?.let { return it }

        val targetUserId = conversationId.removePrefix("usr_")
        if (targetUserId.isBlank() || targetUserId == currentUserId) {
            AppLogger.e("resolveConversation: targetUserId inválido ($targetUserId)")
            _snackbarEvent.tryEmit("Conversación inválida")
            return null
        }
        AppLogger.d("resolveConversation: targetUserId=$targetUserId")

        return try {
            val currentNickname = userRepository.getUserProfile(currentUserId)?.nickname ?: "Usuario"
            val otherNickname = userRepository.getUserProfile(targetUserId)?.nickname ?: "Usuario"
            val result = repository.getOrCreateConversation(
                currentUserId = currentUserId,
                otherUserId = targetUserId,
                currentUserNickname = currentNickname,
                otherUserNickname = otherNickname
            )
            val newId = result.getOrNull()
            if (newId == null) {
                AppLogger.e("resolveConversation: getOrCreateConversation FAILED: ${result.exceptionOrNull()?.message}")
                _snackbarEvent.tryEmit("Error al cargar conversación: ${result.exceptionOrNull()?.message ?: "Error"}")
                null
            } else {
                resolvedConversationId = newId
                newId
            }
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            AppLogger.e(e, "resolveConversation: EXCEPTION: ${e.message}")
            _snackbarEvent.tryEmit("Error al cargar conversación")
            null
        }
    }

    private val _isRecording = MutableStateFlow(false)
    val isRecording = _isRecording.asStateFlow()

    private val _playingMessageId = MutableStateFlow<String?>(null)
    val playingMessageId = _playingMessageId.asStateFlow()

    private val _amplitude = MutableStateFlow(0f)
    val amplitude = _amplitude.asStateFlow()

    // 🆕 Lista de amplitudes para waveform en tiempo real
    private val _amplitudes = MutableStateFlow<List<Float>>(emptyList())
    val amplitudes = _amplitudes.asStateFlow()

    // 🆕 Estado de envío de audio
    private val _isSendingAudio = MutableStateFlow(false)
    val isSendingAudio = _isSendingAudio.asStateFlow()

    // 🆕 Preview de audio antes de enviar
    private val _pendingAudioBytes = MutableStateFlow<ByteArray?>(null)
    val pendingAudioBytes = _pendingAudioBytes.asStateFlow()

    private val _pendingAudioDuration = MutableStateFlow(0)
    val pendingAudioDuration = _pendingAudioDuration.asStateFlow()

    private var amplitudeJob: kotlinx.coroutines.Job? = null

    fun startRecording() {
        _isRecording.value = true
        _amplitudes.value = emptyList()
        audioRecorderHelper.startRecording()
        startAmplitudePolling()
    }

    private fun startAmplitudePolling() {
        amplitudeJob?.cancel()
        amplitudeJob = viewModelScope.launch {
            while (_isRecording.value) {
                val rawAmplitude = audioRecorderHelper.getAmplitude()
                val normalized = (rawAmplitude / 32767f).coerceIn(0f, 1f)
                _amplitude.value = normalized
                // Acumular amplitudes para waveform (máx 60 barras)
                val current = _amplitudes.value.toMutableList()
                current.add(normalized.coerceAtLeast(0.05f))
                if (current.size > 60) current.removeAt(0)
                _amplitudes.value = current
                kotlinx.coroutines.delay(100)
            }
        }
    }

    // 🆕 Detener grabación y guardar en preview (NO enviar aún)
    fun stopRecordingForPreview(durationMs: Int) {
        amplitudeJob?.cancel()
        val audioFile = audioRecorderHelper.stopRecording()
        if (audioFile != null && audioFile.exists()) {
            _pendingAudioBytes.value = audioFile.readBytes()
            _pendingAudioDuration.value = durationMs
        }
        _isRecording.value = false
        _amplitude.value = 0f
    }

    // 🆕 Confirmar envío del audio en preview
    fun confirmSendAudio(replyToId: String? = null) {
        val bytes = _pendingAudioBytes.value ?: return
        val duration = _pendingAudioDuration.value
        if (_isSendingAudio.value) return
        _isSendingAudio.value = true
        _pendingAudioBytes.value = null
        _pendingAudioDuration.value = 0
        viewModelScope.launch {
            try {
                val actualId = resolveConversation()
                if (actualId == null) {
                    _pendingAudioBytes.value = bytes
                    _pendingAudioDuration.value = duration
                    _snackbarEvent.tryEmit("No se pudo cargar la conversación")
                    return@launch
                }
                val uploadResult = repository.uploadAudio(actualId, currentUserId, bytes)
                val url = uploadResult.getOrNull()
                if (url == null) {
                    _pendingAudioBytes.value = bytes
                    _pendingAudioDuration.value = duration
                    _snackbarEvent.tryEmit("No se pudo subir el audio: ${uploadResult.exceptionOrNull()?.message ?: "Error"}")
                    return@launch
                }
                val sendResult = repository.sendMessage(
                    conversationId = actualId,
                    senderId = currentUserId,
                    content = "",
                    replyToId = replyToId,
                    audioUrl = url,
                    audioDurationMs = duration
                )
                if (sendResult.isFailure) {
                    _pendingAudioBytes.value = bytes
                    _pendingAudioDuration.value = duration
                    _snackbarEvent.tryEmit("No se pudo enviar el audio: ${sendResult.exceptionOrNull()?.message ?: "Error"}")
                    return@launch
                }
                _activeConversationId.value = actualId
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                _pendingAudioBytes.value = bytes
                _pendingAudioDuration.value = duration
                AppLogger.e(e, "confirmSendAudio error")
                _snackbarEvent.tryEmit("No se pudo enviar el audio: ${e.message ?: "Error"}")
            } finally {
                _isSendingAudio.value = false
                _amplitudes.value = emptyList()
            }
        }
    }

    // 🆕 Descartar audio del preview
    fun discardPendingAudio() {
        _pendingAudioBytes.value = null
        _pendingAudioDuration.value = 0
        _amplitudes.value = emptyList()
    }



    fun cancelRecording() {
        viewModelScope.launch {
            audioRecorderHelper.cancelRecording()
            _isRecording.value = false
            _amplitudes.value = emptyList()
        }
    }

    fun playAudio(messageId: String, url: String) {
        if (_playingMessageId.value == messageId) {
            audioPlayerHelper.stopAudio()
            _playingMessageId.value = null
        } else {
            audioPlayerHelper.stopAudio()
            _playingMessageId.value = messageId
            audioPlayerHelper.playAudio(url) {
                _playingMessageId.value = null
            }
        }
    }

    fun sendMessage(content: String, replyToId: String? = null) {
        if (content.isBlank()) return
        viewModelScope.launch {
            val actualId = resolveConversation()
            AppLogger.d("sendMessage: resolveConversation returned=$actualId, content.length=${content.length}")
            if (actualId == null) {
                AppLogger.e("sendMessage: resolveConversation returned NULL, ABORTING send")
                _snackbarEvent.tryEmit("No se pudo cargar la conversación")
                return@launch
            }
            val result = repository.sendMessage(
                conversationId = actualId,
                senderId = currentUserId,
                content = content,
                replyToId = replyToId
            )
            if (result.isSuccess) {
                _activeConversationId.value = actualId
                AppLogger.d("sendMessage: message sent to conversationId=$actualId")
            } else {
                AppLogger.e("sendMessage: failed: ${result.exceptionOrNull()?.message}")
                _snackbarEvent.tryEmit("No se pudo enviar el mensaje: ${result.exceptionOrNull()?.message ?: "Error"}")
            }
        }
    }

    fun sendAudio(audioBytes: ByteArray, durationMs: Int, replyToId: String? = null) {
        if (_isSendingAudio.value) return
        _isSendingAudio.value = true
        viewModelScope.launch {
            try {
                val actualId = resolveConversation()
                if (actualId == null) {
                    _snackbarEvent.tryEmit("No se pudo cargar la conversación")
                    return@launch
                }
                val uploadResult = repository.uploadAudio(actualId, currentUserId, audioBytes)
                val url = uploadResult.getOrNull()
                if (url == null) {
                    _snackbarEvent.tryEmit("No se pudo subir el audio: ${uploadResult.exceptionOrNull()?.message ?: "Error"}")
                    return@launch
                }
                val sendResult = repository.sendMessage(
                    conversationId = actualId,
                    senderId = currentUserId,
                    content = "",
                    replyToId = replyToId,
                    audioUrl = url,
                    audioDurationMs = durationMs
                )
                if (sendResult.isFailure) {
                    _snackbarEvent.tryEmit("No se pudo enviar el audio: ${sendResult.exceptionOrNull()?.message ?: "Error"}")
                    return@launch
                }
                _activeConversationId.value = actualId
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                AppLogger.e(e, "sendAudio error")
                _snackbarEvent.tryEmit("No se pudo enviar el audio: ${e.message ?: "Error"}")
            } finally {
                _isSendingAudio.value = false
            }
        }
    }

    fun toggleReaction(messageId: String, emoji: String) {
        if (conversationId.startsWith("usr_") && resolvedConversationId == null) return

        val actualId = resolvedConversationId ?: conversationId
        viewModelScope.launch {
            repository.toggleReaction(actualId, messageId, currentUserId, emoji)
        }
    }

    fun setTypingStatus(isTyping: Boolean) {
        if (conversationId.startsWith("usr_") && resolvedConversationId == null) return
        val actualId = resolvedConversationId ?: conversationId
        viewModelScope.launch {
            repository.setTypingStatus(actualId, currentUserId, isTyping)
        }
    }

    private val _navigateBackEvent = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val navigateBackEvent: SharedFlow<Unit> = _navigateBackEvent.asSharedFlow()

    fun observeMessages(resolvedId: String, limit: Int): kotlinx.coroutines.flow.Flow<List<com.eventos.banana.domain.model.Message>> {
        return if (resolvedId.startsWith("usr_")) {
            kotlinx.coroutines.flow.flowOf(emptyList())
        } else {
            repository.observeMessages(resolvedId, limit)
        }
    }

    fun observeConversation(resolvedId: String): kotlinx.coroutines.flow.Flow<com.eventos.banana.domain.model.Conversation?> {
        return if (resolvedId.startsWith("usr_")) {
            kotlinx.coroutines.flow.flowOf(null)
        } else {
            repository.observeConversation(resolvedId)
        }
    }

    fun markConversationAsRead(resolvedId: String) {
        if (resolvedId.startsWith("usr_")) return
        viewModelScope.launch {
            try {
                repository.markConversationAsRead(resolvedId, currentUserId)
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                AppLogger.e(e, "markConversationAsRead error")
            }
        }
    }

    suspend fun loadUserNickname(userId: String): String {
        return try {
            userRepository.getUserProfile(userId)?.nickname ?: "Usuario"
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            "Usuario"
        }
    }

    fun reportOtherUser(otherUserId: String, reason: String) {
        viewModelScope.launch {
            try {
                val result = userRepository.reportUser(currentUserId, otherUserId, reason)
                if (result.isSuccess) {
                    _snackbarEvent.tryEmit("✅ Usuario reportado")
                } else {
                    result.exceptionOrNull()?.let { AppLogger.e(it, "reportOtherUser failed") }
                    _snackbarEvent.tryEmit("❌ No se pudo reportar al usuario")
                }
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                AppLogger.e(e, "reportOtherUser error")
                _snackbarEvent.tryEmit("❌ No se pudo reportar al usuario")
            }
        }
    }

    fun blockOtherUser(otherUserId: String) {
        viewModelScope.launch {
            try {
                val result = userRepository.blockUser(currentUserId, otherUserId)
                if (result.isSuccess) {
                    _snackbarEvent.tryEmit("🚫 Usuario bloqueado")
                    _navigateBackEvent.tryEmit(Unit)
                } else {
                    result.exceptionOrNull()?.let { AppLogger.e(it, "blockOtherUser failed") }
                    _snackbarEvent.tryEmit("❌ No se pudo bloquear al usuario")
                }
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                AppLogger.e(e, "blockOtherUser error")
                _snackbarEvent.tryEmit("❌ No se pudo bloquear al usuario")
            }
        }
    }

    fun deleteMessage(resolvedId: String, messageId: String) {
        viewModelScope.launch {
            val result = repository.deleteMessage(resolvedId, messageId)
            result.onFailure { e ->
                AppLogger.e(e, "Failed to delete message $messageId from conversation $resolvedId")
                _snackbarEvent.tryEmit("❌ No se pudo borrar el mensaje")
            }.onSuccess {
                _snackbarEvent.tryEmit("✅ Mensaje borrado")
            }
        }
    }

    fun editMessage(resolvedId: String, messageId: String, oldContent: String, newContent: String) {
        viewModelScope.launch {
            try {
                repository.editMessage(resolvedId, messageId, oldContent, newContent)
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                AppLogger.e(e, "editMessage error")
                _snackbarEvent.tryEmit("❌ No se pudo editar el mensaje")
            }
        }
    }

    fun updateConversationTheme(resolvedId: String, theme: com.eventos.banana.domain.model.ConversationTheme) {
        if (resolvedId.startsWith("usr_")) return
        viewModelScope.launch {
            try {
                repository.updateConversationTheme(resolvedId, theme)
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                AppLogger.e(e, "updateConversationTheme error")
                _snackbarEvent.tryEmit("❌ No se pudo actualizar el tema")
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        audioPlayerHelper.stopAudio()
    }
}
