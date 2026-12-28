package com.eventos.banana.data.repository

import com.eventos.banana.core.security.RateLimitManager
import com.google.android.gms.tasks.Task
import com.google.firebase.auth.AuthCredential
import com.google.firebase.auth.AuthResult
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.functions.FirebaseFunctions
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkAll
import io.mockk.verify
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AuthRepositoryTest {

    private lateinit var firebaseAuth: FirebaseAuth
    private lateinit var rateLimitManager: RateLimitManager
    private lateinit var firebaseFunctions: FirebaseFunctions
    private lateinit var repository: AuthRepository

    private val email = "user@test.local"
    private val strongPassword = "SecurePass1!"

    @Before
    fun setUp() {
        firebaseAuth = mockk()
        rateLimitManager = mockk(relaxed = true)
        firebaseFunctions = mockk(relaxed = true)
        repository = AuthRepository(firebaseAuth, rateLimitManager, firebaseFunctions)
    }

    @After
    fun tearDown() {
        unmockkAll()
    }

    // ---------- login ----------

    @Test
    fun `login returns success when sign in completes`() = runTest {
        every {
            firebaseAuth.signInWithEmailAndPassword(email, strongPassword)
        } returns completedAuthTask()

        val result = repository.login(email, strongPassword)

        assertTrue(result.isSuccess)
        verify(exactly = 1) { firebaseAuth.signInWithEmailAndPassword(email, strongPassword) }
    }

    @Test
    fun `login maps FirebaseAuthException to friendly message`() = runTest {
        every {
            firebaseAuth.signInWithEmailAndPassword(email, "wrong-password")
        } returns failedAuthTask(
            firebaseAuthException("ERROR_WRONG_PASSWORD", "wrong password")
        )

        val result = repository.login(email, "wrong-password")

        assertTrue(result.isFailure)
        assertFalse(result.isSuccess)
        assertEquals("Contraseña incorrecta", result.exceptionOrNull()?.message)
    }

    @Test
    fun `login maps unexpected exceptions via ErrorMapper`() = runTest {
        every {
            firebaseAuth.signInWithEmailAndPassword(email, strongPassword)
        } throws IllegalStateException("fallo inesperado")

        val result = repository.login(email, strongPassword)

        assertTrue(result.isFailure)
        assertEquals("fallo inesperado", result.exceptionOrNull()?.message)
    }

    @Test
    fun `login rethrows CancellationException from sign in task`() = runTest {
        every {
            firebaseAuth.signInWithEmailAndPassword(email, strongPassword)
        } returns failedAuthTask(CancellationException("cancelled"))

        expectCancellation { repository.login(email, strongPassword) }
    }

    @Test
    fun `login rethrows CancellationException thrown before task creation`() = runTest {
        every {
            firebaseAuth.signInWithEmailAndPassword(email, strongPassword)
        } throws CancellationException("cancelled")

        expectCancellation { repository.login(email, strongPassword) }
    }

    // ---------- register ----------

    @Test
    fun `register returns success with strong password`() = runTest {
        every {
            firebaseAuth.createUserWithEmailAndPassword(email, strongPassword)
        } returns completedAuthTask()

        val result = repository.register(email, strongPassword)

        assertTrue(result.isSuccess)
        verify(exactly = 1) {
            firebaseAuth.createUserWithEmailAndPassword(email, strongPassword)
        }
    }

    @Test
    fun `register rejects weak password before calling Firebase`() = runTest {
        val result = repository.register(email, "weak")

        assertTrue(result.isFailure)
        assertEquals("Mínimo 8 caracteres", result.exceptionOrNull()?.message)
        verify(exactly = 0) { firebaseAuth.createUserWithEmailAndPassword(any(), any()) }
    }

    @Test
    fun `register maps FirebaseAuthException to friendly message`() = runTest {
        every {
            firebaseAuth.createUserWithEmailAndPassword(email, strongPassword)
        } returns failedAuthTask(
            firebaseAuthException("ERROR_EMAIL_ALREADY_IN_USE", "already in use")
        )

        val result = repository.register(email, strongPassword)

        assertTrue(result.isFailure)
        assertEquals(
            "Este correo ya está registrado. Prueba iniciar sesión.",
            result.exceptionOrNull()?.message
        )
    }

    @Test
    fun `register rethrows CancellationException`() = runTest {
        every {
            firebaseAuth.createUserWithEmailAndPassword(email, strongPassword)
        } returns failedAuthTask(CancellationException("cancelled"))

        expectCancellation { repository.register(email, strongPassword) }
    }

    // ---------- changePassword ----------

    @Test
    fun `changePassword reauthenticates and updates password`() = runTest {
        val (user, credential) = stubPasswordChangeUser()
        every { user.reauthenticate(credential) } returns completedVoidTask()
        every { user.updatePassword("NewSecure2@") } returns completedVoidTask()

        val result = repository.changePassword(strongPassword, "NewSecure2@")

        assertTrue(result.isSuccess)
        verify(exactly = 1) { user.reauthenticate(credential) }
        verify(exactly = 1) { user.updatePassword("NewSecure2@") }
    }

    @Test
    fun `changePassword maps FirebaseAuthException to friendly message`() = runTest {
        val (user, credential) = stubPasswordChangeUser()
        every { user.reauthenticate(credential) } returns failedVoidTask(
            firebaseAuthException("ERROR_REQUIRES_RECENT_LOGIN", "requires recent login")
        )

        val result = repository.changePassword(strongPassword, "NewSecure2@")

        assertTrue(result.isFailure)
        assertEquals(
            "Por seguridad, debes cerrar sesión y volver a entrar",
            result.exceptionOrNull()?.message
        )
    }

    @Test
    fun `changePassword maps update failure via ErrorMapper`() = runTest {
        val (user, credential) = stubPasswordChangeUser()
        every { user.reauthenticate(credential) } returns completedVoidTask()
        every { user.updatePassword("NewSecure2@") } returns failedVoidTask(
            firebaseAuthException("ERROR_WEAK_PASSWORD", "weak password")
        )

        val result = repository.changePassword(strongPassword, "NewSecure2@")

        assertTrue(result.isFailure)
        assertEquals(
            "La contraseña es muy débil (mínimo 6 caracteres)",
            result.exceptionOrNull()?.message
        )
    }

    @Test
    fun `changePassword maps unknown exceptions via ErrorMapper`() = runTest {
        val (user, credential) = stubPasswordChangeUser()
        every { user.reauthenticate(credential) } throws IllegalArgumentException("credencial invalida")

        val result = repository.changePassword(strongPassword, "NewSecure2@")

        assertTrue(result.isFailure)
        assertEquals("credencial invalida", result.exceptionOrNull()?.message)
    }

    @Test
    fun `changePassword returns failure when there is no authenticated user`() = runTest {
        every { firebaseAuth.currentUser } returns null

        val result = repository.changePassword(strongPassword, "NewSecure2@")

        assertTrue(result.isFailure)
        assertEquals("Usuario no autenticado", result.exceptionOrNull()?.message)
    }

    @Test
    fun `changePassword returns failure when current user has no email`() = runTest {
        val user = mockk<FirebaseUser>()
        every { firebaseAuth.currentUser } returns user
        every { user.email } returns null

        val result = repository.changePassword(strongPassword, "NewSecure2@")

        assertTrue(result.isFailure)
        assertEquals("Email no disponible", result.exceptionOrNull()?.message)
    }

    @Test
    fun `changePassword rethrows CancellationException`() = runTest {
        val (user, credential) = stubPasswordChangeUser()
        every { user.reauthenticate(credential) } returns failedVoidTask(
            CancellationException("cancelled")
        )

        expectCancellation { repository.changePassword(strongPassword, "NewSecure2@") }
    }

    // ---------- helpers ----------

    private fun firebaseAuthException(errorCode: String, message: String): FirebaseAuthException {
        val exception = mockk<FirebaseAuthException>()
        every { exception.errorCode } returns errorCode
        every { exception.localizedMessage } returns message
        return exception
    }

    private fun stubPasswordChangeUser(): Pair<FirebaseUser, AuthCredential> {
        val user = mockk<FirebaseUser>()
        val credential = mockk<AuthCredential>()
        every { firebaseAuth.currentUser } returns user
        every { user.email } returns email
        mockkStatic(EmailAuthProvider::class)
        every { EmailAuthProvider.getCredential(email, strongPassword) } returns credential
        return user to credential
    }

    private fun completedAuthTask(): Task<AuthResult> {
        val task = mockk<Task<AuthResult>>()
        every { task.isComplete } returns true
        every { task.exception } returns null
        every { task.isCanceled } returns false
        every { task.result } returns mockk()
        return task
    }

    private fun failedAuthTask(exception: Exception): Task<AuthResult> {
        val task = mockk<Task<AuthResult>>()
        every { task.isComplete } returns true
        every { task.exception } returns exception
        return task
    }

    private fun completedVoidTask(): Task<Void> {
        val task = mockk<Task<Void>>()
        every { task.isComplete } returns true
        every { task.exception } returns null
        every { task.isCanceled } returns false
        every { task.result } returns null
        return task
    }

    private fun failedVoidTask(exception: Exception): Task<Void> {
        val task = mockk<Task<Void>>()
        every { task.isComplete } returns true
        every { task.exception } returns exception
        return task
    }

    private suspend fun expectCancellation(block: suspend () -> Unit) {
        try {
            block()
            fail("Expected CancellationException to be rethrown")
        } catch (e: CancellationException) {
            assertEquals("cancelled", e.message)
        }
    }
}
