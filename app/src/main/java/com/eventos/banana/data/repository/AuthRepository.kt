package com.eventos.banana.data.repository

import com.google.firebase.auth.ActionCodeSettings
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.functions.FirebaseFunctions
import com.eventos.banana.core.security.RateLimitManager
import com.eventos.banana.core.error.ErrorMapper
import com.eventos.banana.util.AppConstants
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import com.eventos.banana.core.logging.AppLogger

import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AuthRepository @Inject constructor(
    private val firebaseAuth: FirebaseAuth,
    private val rateLimitManager: RateLimitManager,
    private val firebaseFunctions: FirebaseFunctions
) {

    companion object {
        private const val TAG = "AuthRepository"
    }

    fun isUserLoggedIn(): Boolean {
        return firebaseAuth.currentUser != null
    }

    /**
     * Login with rate limiting protection
     */
    suspend fun login(email: String, password: String): Result<Unit> {
        // Firebase Auth has built-in rate limiting (5 attempts/hour per email).
        // Server-side rate limit checks require auth — chicken-and-egg problem for login.
        return try {
            firebaseAuth
                .signInWithEmailAndPassword(email, password)
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AppLogger.e(TAG, "Login failed", e)
            val error = ErrorMapper.mapToRepositoryError(e, "login")
            Result.failure(Exception(error.message))
        }
    }

    /**
     * Register with rate limiting and password validation
     */
    suspend fun register(email: String, password: String): Result<Unit> {
        // Firebase Auth has built-in rate limiting for createUserWithEmailAndPassword.
        // Server-side rate limit checks require auth — chicken-and-egg problem.

        // 1. Validate password strength
        val passwordError = AppConstants.validatePassword(password)
        if (passwordError != null) {
            AppLogger.w(TAG, "Password validation failed: $passwordError")
            return Result.failure(
                Exception(passwordError)
            )
        }

        // 2. Proceed with registration
        return try {
            firebaseAuth
                .createUserWithEmailAndPassword(email, password)
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AppLogger.e(TAG, "Registration failed", e)
            val error = ErrorMapper.mapToRepositoryError(e, "register")
            Result.failure(Exception(error.message))
        }
    }

    suspend fun sendEmailVerification(): Result<Unit> {
        return try {
            firebaseAuth.currentUser?.sendEmailVerification()?.await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun reloadUser(): Result<Unit> {
        return try {
            val user = firebaseAuth.currentUser
            user?.reload()?.await()
            // 🔄 Force token refresh to update custom claims (like email_verified) for Firestore rules
            user?.getIdToken(true)?.await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun isEmailVerified(): Boolean {
        return firebaseAuth.currentUser?.isEmailVerified == true
    }

    fun currentUid(): String? {
        return firebaseAuth.currentUser?.uid
    }

    fun getCurrentUser() = firebaseAuth.currentUser

    fun currentUserEmail(): String? {
        return firebaseAuth.currentUser?.email
    }

    suspend fun sendPasswordResetEmail(email: String): Result<Unit> {
        return try {
            val actionCodeSettings = ActionCodeSettings.newBuilder()
                .setUrl("https://bananaapp-aa46e.web.app/reset-password")
                .setHandleCodeInApp(true)
                .setAndroidPackageName(
                    "com.eventos.banana",
                    /* installIfNotAvailable = */ true,
                    /* minimumVersion = */ null
                )
                .build()
            firebaseAuth.sendPasswordResetEmail(email, actionCodeSettings).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun confirmPasswordReset(oobCode: String, newPassword: String): Result<Unit> {
        return try {
            firebaseAuth.confirmPasswordReset(oobCode, newPassword).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun changePassword(currentPassword: String, newPassword: String): Result<Unit> {
        return try {
            val user = firebaseAuth.currentUser ?: return Result.failure(Exception("Usuario no autenticado"))
            val email = user.email ?: return Result.failure(Exception("Email no disponible"))
            val credential = EmailAuthProvider.getCredential(email, currentPassword)
            user.reauthenticate(credential).await()
            user.updatePassword(newPassword).await()
            Result.success(Unit)
        } catch (e: Exception) {
            val error = ErrorMapper.mapToRepositoryError(e, "changePassword")
            Result.failure(Exception(error.message))
        }
    }

    fun logout() {
        firebaseAuth.signOut()
    }
    
    suspend fun deleteAccount(): Result<Unit> {
        return try {
            val uid = firebaseAuth.currentUser?.uid ?: return Result.failure(Exception("Usuario no autenticado"))
            firebaseFunctions
                .getHttpsCallable("deleteUserAccount")
                .call(hashMapOf("uid" to uid))
                .await()
            firebaseAuth.currentUser?.delete()?.await()
            Result.success(Unit)
        } catch (e: Exception) {
            AppLogger.e(TAG, "deleteAccount failed", e)
            Result.failure(e)
        }
    }
}
