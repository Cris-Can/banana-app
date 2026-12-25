package com.eventos.banana.data.repository

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.google.firebase.functions.FirebaseFunctions
import io.mockk.coVerify
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.mockkConstructor
import io.mockk.mockkStatic
import io.mockk.runs
import io.mockk.unmockkAll
import io.mockk.verify
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.security.GeneralSecurityException

class BiometricRepositoryTest {

    private lateinit var context: Context
    private lateinit var firebaseFunctions: FirebaseFunctions
    private lateinit var prefs: SharedPreferences
    private lateinit var editor: SharedPreferences.Editor

    @Before
    fun setUp() {
        context = mockk(relaxed = true)
        firebaseFunctions = mockk(relaxed = true)
    }

    @After
    fun tearDown() {
        unmockkAll()
    }

    private fun stubEncryptedPrefs(): BiometricRepository {
        prefs = mockk()
        editor = mockk()
        val masterKey = mockk<MasterKey>()

        mockkConstructor(MasterKey.Builder::class)
        every {
            anyConstructed<MasterKey.Builder>().setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
        } answers { self as MasterKey.Builder }
        every { anyConstructed<MasterKey.Builder>().build() } returns masterKey

        mockkStatic(EncryptedSharedPreferences::class)
        every {
            EncryptedSharedPreferences.create(
                context,
                "biometric_prefs",
                masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )
        } returns prefs

        every { prefs.edit() } returns editor
        every { editor.putBoolean(any(), any()) } returns editor
        every { editor.remove(any()) } returns editor
        every { editor.apply() } just runs

        return BiometricRepository(context, firebaseFunctions)
    }

    // ---------- Safe degradation ----------

    @Test
    fun `degrades safely when encrypted prefs initialization fails`() = runTest {
        every { context.applicationContext } throws GeneralSecurityException("corrupted keystore")
        val repository = BiometricRepository(context, firebaseFunctions)

        assertFalse(repository.isBiometricLoginEnabled())
        assertNull(repository.getSavedCredentials())
        assertFalse(repository.setBiometricLoginEnabled(true, "user@test.local"))
        assertFalse(repository.setBiometricLoginEnabled(false))
        repository.clearCredentials()

        coVerify(exactly = 0) { firebaseFunctions.getHttpsCallable(any()) }
    }

    // ---------- Credentials expiration ----------

    @Test
    fun `getSavedCredentials clears and returns null when token is expired`() {
        val repository = stubEncryptedPrefs()
        every { prefs.getString("saved_email", null) } returns "user@test.local"
        every { prefs.getString("reauth_token", null) } returns "token_123"
        every { prefs.getLong("token_saved_at", 0L) } returns 0L

        assertNull(repository.getSavedCredentials())

        verify { editor.putBoolean("biometric_enabled", false) }
        verify { editor.remove("saved_email") }
        verify { editor.remove("reauth_token") }
        verify { editor.remove("token_saved_at") }
        verify { editor.apply() }
    }

    @Test
    fun `getSavedCredentials returns fresh stored credentials`() {
        val repository = stubEncryptedPrefs()
        every { prefs.getString("saved_email", null) } returns "user@test.local"
        every { prefs.getString("reauth_token", null) } returns "token_123"
        every { prefs.getLong("token_saved_at", 0L) } returns System.currentTimeMillis()

        assertEquals("user@test.local" to "token_123", repository.getSavedCredentials())
    }

    @Test
    fun `getSavedCredentials returns null when email or token is missing`() {
        val repository = stubEncryptedPrefs()
        every { prefs.getString("saved_email", null) } returns null
        every { prefs.getString("reauth_token", null) } returns null

        assertNull(repository.getSavedCredentials())
    }

    @Test
    fun `isBiometricLoginEnabled reflects stored preference`() {
        val repository = stubEncryptedPrefs()
        every { prefs.getBoolean("biometric_enabled", false) } returns true

        assertTrue(repository.isBiometricLoginEnabled())
    }

    @Test
    fun `getSavedCredentials returns null when prefs read throws`() {
        val repository = stubEncryptedPrefs()
        every { prefs.getString("saved_email", null) } throws RuntimeException("corrupted prefs")

        assertNull(repository.getSavedCredentials())
    }
}
