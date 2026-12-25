package com.eventos.banana.data.repository

import app.cash.turbine.test
import com.eventos.banana.data.remote.model.UserProfileDto
import com.eventos.banana.domain.model.UserProfile
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.EventListener
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.Source
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.runs
import io.mockk.slot
import io.mockk.unmockkAll
import io.mockk.verify
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class UserCoreRepositoryTest {

    private lateinit var firestore: FirebaseFirestore
    private lateinit var usersCollection: CollectionReference
    private lateinit var auth: FirebaseAuth
    private lateinit var repository: UserCoreRepository

    @Before
    fun setUp() {
        firestore = mockk()
        usersCollection = mockk()
        auth = mockk()

        every { firestore.collection("users") } returns usersCollection
        mockkStatic(FirebaseAuth::class)
        every { FirebaseAuth.getInstance() } returns auth
        every { auth.currentUser } returns null

        repository = UserCoreRepository(firestore)
    }

    @After
    fun tearDown() {
        unmockkAll()
    }

    private suspend fun expectCancellation(block: suspend () -> Unit) {
        try {
            block()
            fail("Expected CancellationException to be rethrown")
        } catch (e: CancellationException) {
            assertEquals("cancelled", e.message)
        }
    }

    // ---------- Cancellation rethrow ----------

    @Test
    fun `saveUserProfile rethrows CancellationException`() = runTest {
        val uid = "uid_1"
        val profile = UserProfile(uid = uid, email = "user@test.local", nickname = "Nick")
        val doc = mockk<DocumentReference>()
        every { usersCollection.document(uid) } returns doc
        every { doc.set(any<UserProfileDto>()) } throws CancellationException("cancelled")

        expectCancellation { repository.saveUserProfile(profile) }
    }

    @Test
    fun `getUserProfile rethrows CancellationException`() = runTest {
        val uid = "uid_1"
        val doc = mockk<DocumentReference>()
        every { usersCollection.document(uid) } returns doc
        every { doc.get(Source.DEFAULT) } throws CancellationException("cancelled")

        expectCancellation { repository.getUserProfile(uid) }
    }

    @Test
    fun `getUsers rethrows CancellationException`() = runTest {
        every {
            usersCollection.whereIn(any<FieldPath>(), any())
        } throws CancellationException("cancelled")

        expectCancellation { repository.getUsers(listOf("uid_1", "uid_2")) }
    }

    @Test
    fun `searchUsers rethrows CancellationException`() = runTest {
        every { usersCollection.orderBy("nickname") } throws CancellationException("cancelled")

        expectCancellation { repository.searchUsers("banana") }
    }

    @Test
    fun `getUsersByRegion rethrows CancellationException`() = runTest {
        every {
            usersCollection.whereEqualTo("region", "Metropolitana")
        } throws CancellationException("cancelled")

        expectCancellation { repository.getUsersByRegion("Metropolitana", "uid_1") }
    }

    @Test
    fun `getUsersByCommune rethrows CancellationException`() = runTest {
        every {
            usersCollection.whereEqualTo("commune", "Providencia")
        } throws CancellationException("cancelled")

        expectCancellation { repository.getUsersByCommune("Providencia", "uid_1") }
    }

    @Test
    fun `getUsersByProximity rethrows CancellationException`() = runTest {
        every { usersCollection.orderBy("geohash") } throws CancellationException("cancelled")

        expectCancellation { repository.getUsersByProximity("63h5", "uid_1") }
    }

    // ---------- Safe fallback paths ----------

    @Test
    fun `getUserProfile returns null when Firestore fails`() = runTest {
        val uid = "uid_1"
        val doc = mockk<DocumentReference>()
        every { usersCollection.document(uid) } returns doc
        every { doc.get(Source.DEFAULT) } throws RuntimeException("offline")

        assertEquals(null, repository.getUserProfile(uid))
    }

    @Test
    fun `getUsers returns empty list when Firestore fails`() = runTest {
        every { usersCollection.whereIn(any<FieldPath>(), any()) } throws RuntimeException("offline")

        assertTrue(repository.getUsers(listOf("uid_1")).isEmpty())
    }

    @Test
    fun `searchUsers blank query returns empty without querying Firestore`() = runTest {
        assertTrue(repository.searchUsers("   ").isEmpty())

        verify(exactly = 0) { usersCollection.orderBy(any<String>()) }
    }

    @Test
    fun `searchUsers returns empty list when Firestore fails`() = runTest {
        every { usersCollection.orderBy("nickname") } throws RuntimeException("offline")

        assertTrue(repository.searchUsers("banana").isEmpty())
    }

    @Test
    fun `getUsersByRegion returns empty list when Firestore fails`() = runTest {
        every {
            usersCollection.whereEqualTo("region", "Metropolitana")
        } throws RuntimeException("offline")

        assertTrue(repository.getUsersByRegion("Metropolitana", "uid_1").isEmpty())
    }

    @Test
    fun `getUsersByProximity returns empty list when Firestore fails`() = runTest {
        every { usersCollection.orderBy("geohash") } throws RuntimeException("offline")

        assertTrue(repository.getUsersByProximity("63h5", "uid_1").isEmpty())
    }

    // ---------- Listener error closing ----------

    @Test
    fun `observeUserProfile closes flow with error when root listener fails`() = runTest {
        val uid = "uid_1"
        val doc = mockk<DocumentReference>()
        val registration = mockk<ListenerRegistration>()
        val listenerSlot = slot<EventListener<DocumentSnapshot>>()
        every { usersCollection.document(uid) } returns doc
        every {
            doc.addSnapshotListener(capture(listenerSlot))
        } returns registration
        every { registration.remove() } just runs

        val error = mockk<FirebaseFirestoreException>()
        every { error.cause } returns null
        every { error.message } returns "boom"

        repository.observeUserProfile(uid).test {
            listenerSlot.captured.onEvent(null, error)
            val thrown = awaitError()
            assertTrue(thrown is FirebaseFirestoreException)
            assertEquals("boom", thrown.message)
        }

        verify(exactly = 1) { registration.remove() }
    }

    @Test
    fun `observeActualFriendships closes flow with error when listener fails`() = runTest {
        val uid = "uid_1"
        val friendships = mockk<CollectionReference>()
        val query = mockk<Query>()
        val registration = mockk<ListenerRegistration>()
        val listenerSlot = slot<EventListener<com.google.firebase.firestore.QuerySnapshot>>()
        every { firestore.collection("friendships") } returns friendships
        every { friendships.whereEqualTo("ownerId", uid) } returns query
        every { query.addSnapshotListener(capture(listenerSlot)) } returns registration
        every { registration.remove() } just runs

        val error = mockk<FirebaseFirestoreException>()
        every { error.cause } returns null
        every { error.message } returns "boom"

        repository.observeActualFriendships(uid).test {
            listenerSlot.captured.onEvent(null, error)
            val thrown = awaitError()
            assertTrue(thrown is FirebaseFirestoreException)
            assertEquals("boom", thrown.message)
        }

        verify(exactly = 1) { registration.remove() }
    }

    @Test
    fun `observeActualFriendRequestsReceived emits sender ids on root collection`() = runTest {
        val uid = "uid_1"
        val friendRequests = mockk<CollectionReference>()
        val pendingQuery = mockk<Query>()
        val registration = mockk<ListenerRegistration>()
        val listenerSlot = slot<EventListener<com.google.firebase.firestore.QuerySnapshot>>()
        every { firestore.collection("friend_requests") } returns friendRequests
        every { friendRequests.whereEqualTo("receiverId", uid) } returns pendingQuery
        every { pendingQuery.whereEqualTo("status", "pending") } returns pendingQuery
        every { pendingQuery.addSnapshotListener(capture(listenerSlot)) } returns registration
        every { registration.remove() } just runs

        val snapshot = mockk<com.google.firebase.firestore.QuerySnapshot>()
        val doc = mockk<com.google.firebase.firestore.QueryDocumentSnapshot>()
        every { snapshot.documents } returns listOf(doc)
        every { doc.getString("senderId") } returns "sender_1"

        repository.observeActualFriendRequestsReceived(uid).test {
            listenerSlot.captured.onEvent(snapshot, null)
            assertEquals(listOf("sender_1"), awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }
}
