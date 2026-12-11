package com.eventos.banana.ui.home

import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import androidx.lifecycle.viewModelScope
import com.eventos.banana.data.repository.FeedRepository
import com.eventos.banana.data.repository.UserRepository
import com.eventos.banana.domain.model.FeedPost
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch
import com.eventos.banana.core.logging.AppLogger
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import com.eventos.banana.data.repository.EventRepository
import com.eventos.banana.data.repository.AuthRepository
import com.eventos.banana.domain.model.UserProfile

data class FeedUiState(
    val posts: List<FeedPost> = emptyList(),
    val isLoading: Boolean = false,
    val error: String? = null,
    val isUploading: Boolean = false,
    val creatorNickname: String = "Organizador",
    val creatorId: String = "",
    val replyingTo: FeedPost? = null
)



@HiltViewModel(assistedFactory = FeedViewModel.Factory::class)
class FeedViewModel @AssistedInject constructor(
    @Assisted private val eventId: String,
    private val repository: FeedRepository,
    private val userRepository: UserRepository,
    private val eventRepository: EventRepository,
    private val authRepository: AuthRepository,
    private val notificationRepository: com.eventos.banana.data.repository.NotificationRepository
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(eventId: String): FeedViewModel
    }


    private val _uiState = MutableStateFlow(FeedUiState())
    val uiState: StateFlow<FeedUiState> = _uiState

    private val _snackbarEvent = MutableSharedFlow<String>()
    val snackbarEvent: SharedFlow<String> = _snackbarEvent.asSharedFlow()

    init {
        loadPosts()
        loadCreatorInfo()
    }

    private fun loadCreatorInfo() {
        viewModelScope.launch {
            val result = eventRepository.getEventById(eventId)
            result.onSuccess { event ->
                val profile = userRepository.getUserProfile(event.creatorId)
                _uiState.value = _uiState.value.copy(
                    creatorNickname = profile?.nickname ?: "Organizador",
                    creatorId = event.creatorId
                )
            }
        }
    }

    private fun loadPosts() {
        viewModelScope.launch {
            AppLogger.d("🔵 Starting to collect posts...")
            _uiState.value = _uiState.value.copy(isLoading = true)
            try {
                // 🛡️ BLOCKING LOGIC — se carga UNA sola vez antes del collect
                val currentUid = authRepository.currentUid()
                val blockedUsers: Set<String> = if (currentUid != null) {
                    userRepository.getUserProfile(currentUid)?.blockedUsers?.toSet() ?: emptySet()
                } else {
                    emptySet()
                }

                repository.getPosts(eventId).collect { posts ->
                    AppLogger.d("🟢 Collected ${posts.size} posts from repository")

                    val filteredPosts = if (blockedUsers.isEmpty()) {
                        posts
                    } else {
                        posts.filter { post -> post.userId !in blockedUsers }
                    }

                    AppLogger.d("🛡️ Filtered ${posts.size - filteredPosts.size} blocked posts")

                    _uiState.value = _uiState.value.copy(
                        posts = filteredPosts,
                        isLoading = false,
                        error = null
                    )
                    AppLogger.d("✅ UI State updated with ${_uiState.value.posts.size} posts")
                }
            } catch (e: Exception) {
                AppLogger.e(e, "❌ Error collecting posts")
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    error = "No se pudieron cargar los mensajes: ${e.message}"
                )
            }
        }
    }

    fun setReplyingTo(post: FeedPost?) {
        _uiState.value = _uiState.value.copy(replyingTo = post)
    }

    fun cancelReply() {
        _uiState.value = _uiState.value.copy(replyingTo = null)
    }

    fun createPost(userId: String, content: String, imageBytes: ByteArray?, mentionedUserIds: List<String> = emptyList()) {
        if (content.isBlank() && imageBytes == null) return

        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isUploading = true)

            val userProfile = userRepository.getUserProfile(userId)
            val nickname = userProfile?.nickname ?: "Usuario"

            val replyingTo = _uiState.value.replyingTo

            val post = FeedPost(
                eventId = eventId,
                userId = userId,
                userNickname = nickname,
                content = content,
                isUserVerified = userProfile?.isVerified ?: false,
                isUserIdentityVerified = userProfile?.identityVerified ?: false,
                replyToId = replyingTo?.id,
                replyToNickname = replyingTo?.userNickname,
                replyToContent = replyingTo?.content?.let { if (it.length > 50) it.take(47) + "..." else it },
                replyToUserId = replyingTo?.userId,
                mentionedUserIds = mentionedUserIds
            )

            val result = repository.createPost(post, imageBytes)

            if (result.isFailure) {
                _uiState.value = _uiState.value.copy(
                    isUploading = false,
                    error = result.exceptionOrNull()?.message
                )
            } else {
                _uiState.value = _uiState.value.copy(isUploading = false, error = null, replyingTo = null)

                if (replyingTo != null && replyingTo.userId != userId) {
                    notificationRepository.sendNotification(
                        com.eventos.banana.domain.model.AppNotification(
                            userId = replyingTo.userId,
                            fromUserId = userId,
                            title = "¡Te respondieron en el muro! 💬",
                            message = "$nickname respondió a tu mensaje",
                            eventId = eventId,
                            conversationId = eventId,
                            type = com.eventos.banana.domain.model.NotificationType.EVENT_WALL_POST
                        )
                    )
                }

                if (mentionedUserIds.isNotEmpty()) {
                    val event = eventRepository.getEventById(eventId).getOrNull()
                    eventRepository.sendMentionNotifications(
                        eventId = eventId,
                        mentionedUserIds = mentionedUserIds,
                        mentionedByNickname = nickname,
                        eventTitle = event?.title ?: ""
                    )
                }
            }
        }
    }

    suspend fun searchUsers(query: String): List<UserProfile> {
        return userRepository.searchUsers(query)
    }

    
    // Better approach: Since we already call createPost with userId, we can do the same here.
    fun blockUser(currentUid: String, targetUid: String) {
         viewModelScope.launch {
             try {
                 userRepository.blockUser(currentUid, targetUid)
                 // Optimistically filter posts from blocked user
                 _uiState.value = _uiState.value.copy(
                     posts = _uiState.value.posts.filter { it.userId != targetUid }
                 )
             } catch (e: Exception) {
                 AppLogger.e(e, "Error blocking user")
                 _snackbarEvent.tryEmit("Error al bloquear usuario")
             }
         }
    }

    fun reportPost(currentUid: String, post: FeedPost, reason: String) {
        viewModelScope.launch {
            try {
                userRepository.reportUser(currentUid, post.userId, "POST_REPORT: ${post.id} - $reason")
            } catch (e: Exception) {
                AppLogger.e(e, "Error reporting post")
                _snackbarEvent.tryEmit("Error al reportar publicación")
            }
        }
    }
}
