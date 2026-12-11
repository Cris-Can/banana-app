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
                AppLogger.d("init: resolveConversation returned=$resolved, resolvedConversationId=$resolvedConversationId")
                resolvedConversationId?.let {
                    _activeConversationId.value = it
                    AppLogger.d("init: _activeConversationId set to $it")
                } ?: AppLogger.w("init: resolvedConversationId is NULL, _activeConversationId NOT set")
            }
        } else {
            AppLogger.d("init: direct conversationId=$conversationId, also resolving via repository")
            // Siempre resolver via getOrCreateConversation para evitar IDs de docs
            // previamente migrados (zgvTkb..., conv_...) que ya no existen en Firestore
            // pero pueden persistir en cache y causar PERMISSION_DENIED.
            viewModelScope.launch {
                val resolved = resolveConversation()
                AppLogger.d("init: resolveConversation returned=$resolved, resolvedConversationId=$resolvedConversationId")
                resolvedConversationId?.let {
                    _activeConversationId.value = it
                    AppLogger.d("init: _activeConversationId set to $it")
                } ?: AppLogger.w("init: resolvedConversationId is NULL, keeping original ID=$conversationId")
            }
        }
    }

    private suspend fun resolveConversation(): String? {
        if (!conversationId.startsWith("usr_") && !conversationId.startsWith("conv_")) {
            AppLogger.d("resolveConversation: already has valid ID, returning $conversationId")
            resolvedConversationId = conversationId
            return conversationId
        }
        resolvedConversationId?.let {
            AppLogger.d("resolveConversation: already resolved, returning $it")
            return it
        }

        val rawTargetId = if (conversationId.startsWith("usr_")) {
            conversationId.substringAfter("usr_")
        } else {
            // conv_XXXX_YYYY → need to extract the other user
            // We have currentUserId, the other user is in the ID after conv_ and not currentUserId
            val parts = conversationId.removePrefix("conv_").split("_")
            parts.firstOrNull { it != currentUserId } ?: return conversationId
        }
        val targetUserId = rawTargetId
        AppLogger.d("resolveConversation: targetUserId=$targetUserId")

        return try {
            val currentUserProfile = userRepository.getUserProfile(currentUserId)
            AppLogger.d("resolveConversation: currentUserProfile=${currentUserProfile?.nickname}")
            val currentNickname = currentUserProfile?.nickname ?: "Usuario"

            AppLogger.d("resolveConversation: fetching otherUserProfile (uid=$targetUserId)")
            val otherUserProfile = userRepository.getUserProfile(targetUserId)
            AppLogger.d("resolveConversation: otherUserProfile=${otherUserProfile?.nickname}")
            val otherNickname = otherUserProfile?.nickname ?: "Usuario"

            AppLogger.d("resolveConversation: calling getOrCreateConversation(current=$currentUserId, other=$targetUserId)")
            val result = repository.getOrCreateConversation(
                currentUserId = currentUserId,
                otherUserId = targetUserId,
                currentUserNickname = currentNickname,
                otherUserNickname = otherNickname
            )
            AppLogger.d("resolveConversation: getOrCreateConversation result=${result.isSuccess}, value=${result.getOrNull()}")

            result.getOrNull()?.also { newId ->
                resolvedConversationId = newId
                AppLogger.d("resolveConversation: resolvedConversationId set to $newId")
            }
            if (result.isFailure) {
                AppLogger.e("resolveConversation: getOrCreateConversation FAILED: ${result.exceptionOrNull()?.message}")
            }
            result.getOrNull()
        } catch (e: Exception) {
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
        _isSendingAudio.value = true
        _pendingAudioBytes.value = null
        viewModelScope.launch {
            val actualId = resolveConversation() ?: return@launch
            repository.uploadAudio(actualId, currentUserId, bytes).onSuccess { url ->
                repository.sendMessage(
                    conversationId = actualId,
                    senderId = currentUserId,
                    content = "",
                    replyToId = replyToId,
                    audioUrl = url,
                    audioDurationMs = duration
                )
            }
            _isSendingAudio.value = false
            _amplitudes.value = emptyList()
            if (conversationId.startsWith("usr_")) {
                _activeConversationId.value = actualId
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
        viewModelScope.launch {
            val actualId = resolveConversation()
            AppLogger.d("sendMessage: resolveConversation returned=$actualId, content.length=${content.length}")
            val resolved = actualId ?: run {
                AppLogger.e("sendMessage: resolveConversation returned NULL, ABORTING send")
                return@launch
            }
            repository.sendMessage(
                conversationId = resolved,
                senderId = currentUserId,
                content = content,
                replyToId = replyToId
            )
            AppLogger.d("sendMessage: message sent to conversationId=$resolved")
            if (conversationId.startsWith("usr_")) {
                _activeConversationId.value = resolved
                AppLogger.d("sendMessage: _activeConversationId set to $resolved")
            }
        }
    }

    fun sendAudio(audioBytes: ByteArray, durationMs: Int, replyToId: String? = null) {
        _isSendingAudio.value = true
        viewModelScope.launch {
            val actualId = resolveConversation() ?: return@launch
            repository.uploadAudio(actualId, currentUserId, audioBytes).onSuccess { url ->
                repository.sendMessage(
                    conversationId = actualId,
                    senderId = currentUserId,
                    content = "",
                    replyToId = replyToId,
                    audioUrl = url,
                    audioDurationMs = durationMs
                )
            }
            _isSendingAudio.value = false
            if (conversationId.startsWith("usr_")) {
                _activeConversationId.value = actualId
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

    override fun onCleared() {
        super.onCleared()
        audioPlayerHelper.stopAudio()
    }
}
