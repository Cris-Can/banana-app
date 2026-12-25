package com.eventos.banana.ui.messages

import app.cash.turbine.test
import com.eventos.banana.MainDispatcherRule
import com.eventos.banana.data.repository.MessageRepository
import com.eventos.banana.data.repository.UserRepository
import com.eventos.banana.domain.model.Message
import com.eventos.banana.util.AudioPlayerHelper
import com.eventos.banana.util.AudioRecorderHelper
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.unmockkAll
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ChatViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private lateinit var messageRepository: MessageRepository
    private lateinit var userRepository: UserRepository
    private lateinit var audioRecorderHelper: AudioRecorderHelper
    private lateinit var audioPlayerHelper: AudioPlayerHelper

    private val conversationId = "conv_1"
    private val currentUserId = "current_user"

    @Before
    fun setUp() {
        messageRepository = mockk()
        userRepository = mockk()
        audioRecorderHelper = mockk()
        audioPlayerHelper = mockk()
    }

    @After
    fun tearDown() {
        unmockkAll()
    }

    private fun createViewModel(): ChatViewModel {
        return ChatViewModel(
            repository = messageRepository,
            conversationId = conversationId,
            currentUserId = currentUserId,
            audioRecorderHelper = audioRecorderHelper,
            audioPlayerHelper = audioPlayerHelper,
            userRepository = userRepository
        )
    }

    // ---------- blockOtherUser ----------

    @Test
    fun `blockOtherUser success emits navigateBackEvent`() = runTest {
        coEvery { userRepository.blockUser(currentUserId, "other_user") } returns Result.success(Unit)
        val viewModel = createViewModel()

        viewModel.navigateBackEvent.test {
            viewModel.blockOtherUser("other_user")
            testScheduler.advanceUntilIdle()
            assertEquals(Unit, awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `blockOtherUser failure does not emit navigateBackEvent`() = runTest {
        coEvery {
            userRepository.blockUser(currentUserId, "other_user")
        } returns Result.failure(Exception("raw block failure"))
        val viewModel = createViewModel()

        viewModel.navigateBackEvent.test {
            viewModel.blockOtherUser("other_user")
            testScheduler.advanceUntilIdle()
            expectNoEvents()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `blockOtherUser failure shows generic snackbar without raw error`() = runTest {
        coEvery {
            userRepository.blockUser(currentUserId, "other_user")
        } returns Result.failure(Exception("RAW_BLOCK_DETAIL"))
        val viewModel = createViewModel()

        viewModel.snackbarEvent.test {
            viewModel.blockOtherUser("other_user")
            testScheduler.advanceUntilIdle()
            val message = awaitItem()
            assertEquals("❌ No se pudo bloquear al usuario", message)
            assertFalse(message.contains("RAW_BLOCK_DETAIL"))
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `blockOtherUser exception does not emit navigateBackEvent and shows generic snackbar`() = runTest {
        coEvery {
            userRepository.blockUser(currentUserId, "other_user")
        } throws RuntimeException("RAW_BLOCK_EXCEPTION")
        val viewModel = createViewModel()

        viewModel.navigateBackEvent.test {
            viewModel.blockOtherUser("other_user")
            testScheduler.advanceUntilIdle()
            expectNoEvents()
            cancelAndIgnoreRemainingEvents()
        }

        viewModel.snackbarEvent.test {
            viewModel.blockOtherUser("other_user")
            testScheduler.advanceUntilIdle()
            val message = awaitItem()
            assertEquals("❌ No se pudo bloquear al usuario", message)
            assertFalse(message.contains("RAW_BLOCK_EXCEPTION"))
            cancelAndIgnoreRemainingEvents()
        }
    }

    // ---------- reportOtherUser ----------

    @Test
    fun `reportOtherUser failure shows generic snackbar without raw error`() = runTest {
        coEvery {
            userRepository.reportUser(currentUserId, "other_user", "spam")
        } returns Result.failure(Exception("RAW_REPORT_DETAIL"))
        val viewModel = createViewModel()

        viewModel.snackbarEvent.test {
            viewModel.reportOtherUser("other_user", "spam")
            testScheduler.advanceUntilIdle()
            val message = awaitItem()
            assertEquals("❌ No se pudo reportar al usuario", message)
            assertFalse(message.contains("RAW_REPORT_DETAIL"))
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `reportOtherUser exception shows generic snackbar without raw error`() = runTest {
        coEvery {
            userRepository.reportUser(currentUserId, "other_user", "spam")
        } throws RuntimeException("RAW_REPORT_EXCEPTION")
        val viewModel = createViewModel()

        viewModel.snackbarEvent.test {
            viewModel.reportOtherUser("other_user", "spam")
            testScheduler.advanceUntilIdle()
            val message = awaitItem()
            assertEquals("❌ No se pudo reportar al usuario", message)
            assertFalse(message.contains("RAW_REPORT_EXCEPTION"))
            cancelAndIgnoreRemainingEvents()
        }
    }

    // ---------- deleteMessage ----------

    @Test
    fun `deleteMessage failure shows generic snackbar without raw error`() = runTest {
        coEvery {
            messageRepository.deleteMessage(conversationId, "msg_1")
        } returns Result.failure(Exception("RAW_DELETE_DETAIL"))
        val viewModel = createViewModel()

        viewModel.snackbarEvent.test {
            viewModel.deleteMessage(conversationId, "msg_1")
            testScheduler.advanceUntilIdle()
            val message = awaitItem()
            assertEquals("❌ No se pudo borrar el mensaje", message)
            assertFalse(message.contains("RAW_DELETE_DETAIL"))
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `deleteMessage success shows success snackbar`() = runTest {
        coEvery {
            messageRepository.deleteMessage(conversationId, "msg_1")
        } returns Result.success(Unit)
        val viewModel = createViewModel()

        viewModel.snackbarEvent.test {
            viewModel.deleteMessage(conversationId, "msg_1")
            testScheduler.advanceUntilIdle()
            assertEquals("✅ Mensaje borrado", awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }

    // ---------- observeMessages ----------

    @Test
    fun `observeMessages returns empty flow for usr_ prefix without querying repository`() = runTest {
        val viewModel = createViewModel()

        val messages = viewModel.observeMessages("usr_target", 30).first()

        assertTrue(messages.isEmpty())
        coVerify(exactly = 0) { messageRepository.observeMessages(any(), any()) }
    }

    @Test
    fun `observeMessages delegates to repository for real conversation id`() = runTest {
        val expected = flowOf(listOf(Message(id = "m1", conversationId = conversationId)))
        every { messageRepository.observeMessages(conversationId, 30) } returns expected
        val viewModel = createViewModel()

        assertSame(expected, viewModel.observeMessages(conversationId, 30))
    }

    @Test
    fun `observeConversation returns null flow for usr_ prefix without querying repository`() = runTest {
        val viewModel = createViewModel()

        val conversation = viewModel.observeConversation("usr_target").first()

        assertEquals(null, conversation)
        coVerify(exactly = 0) { messageRepository.observeConversation(any()) }
    }
}
