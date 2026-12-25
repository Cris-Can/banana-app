package com.eventos.banana.ui.event

import app.cash.turbine.test
import com.eventos.banana.MainDispatcherRule
import com.eventos.banana.data.repository.EncounterRepository
import com.eventos.banana.data.repository.EventRepository
import com.eventos.banana.data.repository.SubscriptionRepository
import com.eventos.banana.data.repository.UserRepository
import com.eventos.banana.domain.model.UserProfile
import com.eventos.banana.domain.usecase.event.ProcessCheckInUseCase
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import io.mockk.unmockkAll
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class EventDetailViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private lateinit var eventRepository: EventRepository
    private lateinit var userRepository: UserRepository
    private lateinit var subscriptionRepository: SubscriptionRepository
    private lateinit var encounterRepository: EncounterRepository
    private lateinit var processCheckInUseCase: ProcessCheckInUseCase

    private val eventId = "event_1"

    @Before
    fun setUp() {
        eventRepository = mockk()
        userRepository = mockk()
        subscriptionRepository = mockk()
        encounterRepository = mockk()
        processCheckInUseCase = mockk()

        every { eventRepository.listenToEvent(eventId) } returns emptyFlow()
    }

    @After
    fun tearDown() {
        unmockkAll()
    }

    private fun createViewModel(): EventDetailViewModel {
        return EventDetailViewModel(
            eventId = eventId,
            repository = eventRepository,
            userRepository = userRepository,
            subscriptionRepository = subscriptionRepository,
            encounterRepository = encounterRepository,
            processCheckInUseCase = processCheckInUseCase
        )
    }

    // ---------- cancelEvent ----------

    @Test
    fun `cancelEvent success emits NavigateHome`() = runTest {
        coEvery { eventRepository.cancelEvent(eventId, "motivo") } returns Result.success(Unit)
        val viewModel = createViewModel()

        viewModel.navigationEvent.test {
            viewModel.cancelEvent("motivo")
            testScheduler.advanceUntilIdle()
            assertEquals(EventDetailNavEvent.NavigateHome, awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `cancelEvent failure does not emit navigation event`() = runTest {
        coEvery {
            eventRepository.cancelEvent(eventId, "motivo")
        } returns Result.failure(Exception("cancel failed"))
        val viewModel = createViewModel()

        viewModel.navigationEvent.test {
            viewModel.cancelEvent("motivo")
            testScheduler.advanceUntilIdle()
            expectNoEvents()
            cancelAndIgnoreRemainingEvents()
        }
    }

    // ---------- closeEvent ----------

    @Test
    fun `closeEvent success emits NavigateHome`() = runTest {
        coEvery { eventRepository.closeEvent(eventId) } returns Result.success(Unit)
        val viewModel = createViewModel()

        viewModel.navigationEvent.test {
            viewModel.closeEvent()
            testScheduler.advanceUntilIdle()
            assertEquals(EventDetailNavEvent.NavigateHome, awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `closeEvent failure does not emit navigation event`() = runTest {
        coEvery {
            eventRepository.closeEvent(eventId)
        } returns Result.failure(Exception("close failed"))
        val viewModel = createViewModel()

        viewModel.navigationEvent.test {
            viewModel.closeEvent()
            testScheduler.advanceUntilIdle()
            expectNoEvents()
            cancelAndIgnoreRemainingEvents()
        }
    }

    // ---------- deleteEvent ----------

    @Test
    fun `deleteEvent success emits NavigateHomeClearStack`() = runTest {
        coEvery { eventRepository.deleteEvent(eventId) } returns Result.success(Unit)
        val viewModel = createViewModel()

        viewModel.navigationEvent.test {
            viewModel.deleteEvent()
            testScheduler.advanceUntilIdle()
            assertEquals(EventDetailNavEvent.NavigateHomeClearStack, awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `deleteEvent failure does not emit navigation event`() = runTest {
        coEvery {
            eventRepository.deleteEvent(eventId)
        } returns Result.failure(Exception("delete failed"))
        val viewModel = createViewModel()

        viewModel.navigationEvent.test {
            viewModel.deleteEvent()
            testScheduler.advanceUntilIdle()
            expectNoEvents()
            cancelAndIgnoreRemainingEvents()
        }
    }

    // ---------- shareEventInBanana ----------

    @Test
    fun `shareEventInBanana with blank user returns early`() = runTest {
        val viewModel = createViewModel()

        viewModel.shareEventInBanana("target_1", null)
        viewModel.shareEventInBanana("target_1", "   ")
        testScheduler.advanceUntilIdle()

        coVerify(exactly = 0) {
            eventRepository.sendSharedEventNotification(any(), any(), any(), any())
        }
        assertEquals(ActionState.Idle, viewModel.actionState.value)
    }

    @Test
    fun `shareEventInBanana success updates action state`() = runTest {
        coEvery { userRepository.getUserProfile("current_1") } returns UserProfile(
            uid = "current_1",
            nickname = "Banana"
        )
        coEvery {
            eventRepository.sendSharedEventNotification(eventId, any(), "target_1", "Banana")
        } just runs
        val viewModel = createViewModel()

        viewModel.shareEventInBanana("target_1", "current_1")
        testScheduler.advanceUntilIdle()

        assertEquals(ActionState.Success("Evento compartido"), viewModel.actionState.value)
    }

    @Test
    fun `shareEventInBanana failure reports generic error without crashing`() = runTest {
        coEvery { userRepository.getUserProfile("current_1") } returns UserProfile(
            uid = "current_1",
            nickname = "Banana"
        )
        coEvery {
            eventRepository.sendSharedEventNotification(eventId, any(), "target_1", "Banana")
        } throws RuntimeException("raw network detail")
        val viewModel = createViewModel()

        viewModel.shareEventInBanana("target_1", "current_1")
        testScheduler.advanceUntilIdle()

        assertEquals(ActionState.Error("No se pudo compartir el evento"), viewModel.actionState.value)
    }

    // ---------- acceptCollaboratorInvite ----------

    @Test
    fun `suspend acceptCollaboratorInvite success returns success`() = runTest {
        coEvery {
            eventRepository.acceptCollaboratorInvite(eventId, "user_1", "Nick")
        } returns Result.success(Unit)
        val viewModel = createViewModel()

        val result = viewModel.acceptCollaboratorInvite(eventId, "user_1", "Nick")

        assertTrue(result.isSuccess)
    }

    @Test
    fun `suspend acceptCollaboratorInvite failure returns failure without throwing`() = runTest {
        coEvery {
            eventRepository.acceptCollaboratorInvite(eventId, "user_1", "Nick")
        } returns Result.failure(Exception("invite failed"))
        val viewModel = createViewModel()

        val result = viewModel.acceptCollaboratorInvite(eventId, "user_1", "Nick")

        assertTrue(result.isFailure)
    }

    @Test
    fun `acceptCollaboratorInvite ui success updates action state`() = runTest {
        coEvery {
            eventRepository.acceptCollaboratorInvite(eventId, "user_1", "Nick")
        } returns Result.success(Unit)
        val viewModel = createViewModel()

        viewModel.acceptCollaboratorInvite("user_1", "Nick")
        testScheduler.advanceUntilIdle()

        assertEquals(ActionState.Success("Ahora eres colaborador"), viewModel.actionState.value)
    }

    @Test
    fun `acceptCollaboratorInvite ui failure keeps generic error`() = runTest {
        coEvery {
            eventRepository.acceptCollaboratorInvite(eventId, "user_1", "Nick")
        } returns Result.failure(Exception("raw invite error"))
        val viewModel = createViewModel()

        viewModel.acceptCollaboratorInvite("user_1", "Nick")
        testScheduler.advanceUntilIdle()

        assertEquals(ActionState.Error("No se pudo aceptar la invitación"), viewModel.actionState.value)
    }

    @Test
    fun `acceptCollaboratorInvite ui with blank user returns early`() = runTest {
        val viewModel = createViewModel()

        viewModel.acceptCollaboratorInvite("  ", "Nick")
        testScheduler.advanceUntilIdle()

        coVerify(exactly = 0) {
            eventRepository.acceptCollaboratorInvite(any(), any(), any())
        }
        assertEquals(ActionState.Idle, viewModel.actionState.value)
    }
}
