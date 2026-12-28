package com.eventos.banana.domain.usecase.profile

import com.eventos.banana.core.logging.AppLogger
import com.eventos.banana.data.remote.model.UserProfileDto
import com.eventos.banana.data.repository.buildUserRootData
import com.eventos.banana.data.repository.UserRepository
import com.eventos.banana.domain.model.UserProfile
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.tasks.await
import javax.inject.Inject

/**
 * UseCase para gestionar el registro inicial del usuario.
 * Aplica lógica de negocio como la asignación de estado "Founder".
 */
class CreateUserProfileUseCase @Inject constructor(
    private val userRepository: UserRepository,
    private val firestore: FirebaseFirestore
) {
    suspend operator fun invoke(profile: UserProfile): Result<Unit> {
        return try {
            // Ahora solo guardamos el perfil. 
            // Las Cloud Functions manejarán:
            // 1. El incremento de config/stats/userCount
            // 2. La asignación de estatus FOUNDER si el invitationCode es válido.
            
            // La raíz no incluye PII ni campos privados; invitationCode solo se escribe aquí
            // en la creación inicial (onUserCreated lo procesa y luego lo elimina).
            val rootData = buildUserRootData(
                dto = UserProfileDto.fromDomain(profile),
                includeInvitationCode = true
            )
            firestore.collection("users")
                .document(profile.uid)
                .set(rootData)
                .await()

            // Dual-write: campos privados iniciales permitidos por regla (sin campos protegidos).
            try {
                firestore.collection("users")
                    .document(profile.uid)
                    .collection("private")
                    .document("data")
                    .set(
                        mapOf(
                            "email" to profile.email,
                            "birthDate" to profile.birthDate,
                            "age" to profile.age,
                            "latitude" to profile.latitude,
                            "longitude" to profile.longitude,
                            "searchRadiusKm" to profile.searchRadiusKm,
                            "fcmToken" to profile.fcmToken,
                            "blockedUsers" to profile.blockedUsers,
                            "savedEventIds" to profile.savedEventIds,
                            "invitationCode" to profile.invitationCode,
                            "appTheme" to profile.appTheme,
                            "notifyEventsByCommune" to profile.notifyEventsByCommune,
                            "notifyEventWall" to profile.notifyEventWall,
                            "notifyByInterest" to profile.notifyByInterest,
                            "notificationsReady" to profile.notificationsReady,
                            "notificationRetentionDays" to profile.notificationRetentionDays,
                            "subscribedCategories" to profile.subscribedCategories
                        ),
                        SetOptions.merge()
                    )
                    .await()
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                AppLogger.w("CreateUserProfileUC: No se pudo sincronizar users/${profile.uid}/private/data: ${e.message}")
            }

            Result.success(Unit)
        } catch (e: Exception) {
            AppLogger.e(e, "CreateUserProfileUC: Error creando perfil")
            Result.failure(e)
        }
    }
}
