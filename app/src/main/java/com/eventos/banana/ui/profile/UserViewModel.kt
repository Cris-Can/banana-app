package com.eventos.banana.ui.profile

import androidx.lifecycle.ViewModel
import com.eventos.banana.domain.model.UserProfile
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await
import com.eventos.banana.core.logging.AppLogger

import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

import com.eventos.banana.data.repository.UserRepository
import com.google.firebase.firestore.FieldValue
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

data class UserUiState(
    val error: String? = null
)

@HiltViewModel
class UserViewModel @Inject constructor(
    private val db: FirebaseFirestore,
    val userRepository: UserRepository
) : ViewModel() {
    private val _uiState = MutableStateFlow(UserUiState())
    val uiState: StateFlow<UserUiState> = _uiState

    private val usersCollection = db.collection("users")

    suspend fun getBlockedUsersProfiles(uid: String): List<UserProfile> = 
        userRepository.getBlockedUsersProfiles(uid)

    suspend fun unblockUser(currentUid: String, targetUid: String) = 
        userRepository.unblockUser(currentUid, targetUid)

    suspend fun getPendingReports(): List<Map<String, Any>> = 
        userRepository.getPendingReports()

    suspend fun resolveReport(reportId: String, action: String) = 
        userRepository.resolveReport(reportId, action)

    suspend fun banUser(uid: String) = 
        userRepository.banUser(uid)

    suspend fun generateFounderCode(uid: String, durationDays: Int? = null): Result<String> =
        userRepository.generateFounderCode(uid, durationDays)

    suspend fun searchUsers(query: String, currentUserId: String): List<UserProfile> {
        return try {
            val results = mutableSetOf<UserProfile>()
            val snapshot1 = usersCollection
                .whereGreaterThanOrEqualTo("nickname", query)
                .whereLessThanOrEqualTo("nickname", query + "\uf8ff")
                .limit(10)
                .get()
                .await()
            results.addAll(snapshot1.toObjects(UserProfile::class.java))
            if (query.isNotEmpty() && query[0].isLowerCase()) {
                val capitalized = query.replaceFirstChar { it.uppercase() }
                val snapshot2 = usersCollection
                    .whereGreaterThanOrEqualTo("nickname", capitalized)
                    .whereLessThanOrEqualTo("nickname", capitalized + "\uf8ff")
                    .limit(10)
                    .get()
                    .await()
                results.addAll(snapshot2.toObjects(UserProfile::class.java))
            }
            if (query.isNotEmpty() && query[0].isUpperCase()) {
                val lowercase = query.lowercase()
                val snapshot3 = usersCollection
                    .whereGreaterThanOrEqualTo("nickname", lowercase)
                    .whereLessThanOrEqualTo("nickname", lowercase + "\uf8ff")
                    .limit(10)
                    .get()
                    .await()
                results.addAll(snapshot3.toObjects(UserProfile::class.java))
            }
            results.filter { it.uid != currentUserId }.toList()
        } catch (e: Exception) {
            AppLogger.e(e, "Search error")
            _uiState.value = _uiState.value.copy(error = "Error al buscar usuarios")
            emptyList()
        }
    }

    suspend fun cleanupUsersDatabase(): Result<String> = 
        userRepository.cleanupUsersDatabase()
}
