package com.eventos.banana.data.repository

import com.eventos.banana.data.remote.model.EventDto
import com.google.firebase.firestore.FirebaseFirestore
import io.mockk.every
import io.mockk.mockk
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class EventRepositoryDualReadTest {

    private val rootDto = EventDto(
        id = "evt_1",
        creatorId = "creator_1",
        exactLatitude = -33.1,
        exactLongitude = -71.1,
        exactAddress = "Direccion raiz",
        rejectedParticipants = listOf("rejected_root"),
        pendingCollaboratorInvites = listOf("pending_root")
    )

    @Test
    fun `private access values override root values when defined`() {
        val merged = mergeEventWithPrivateAccess(
            rootDto,
            mapOf(
                "exactLatitude" to -33.555,
                "exactLongitude" to -71.555,
                "exactAddress" to "Direccion privada",
                "rejectedParticipants" to listOf("rejected_private"),
                "pendingCollaboratorInvites" to listOf("pending_private")
            )
        )

        assertEquals(-33.555, merged.exactLatitude!!, 0.0)
        assertEquals(-71.555, merged.exactLongitude!!, 0.0)
        assertEquals("Direccion privada", merged.exactAddress)
        assertEquals(listOf("rejected_private"), merged.rejectedParticipants)
        assertEquals(listOf("pending_private"), merged.pendingCollaboratorInvites)
    }

    @Test
    fun `missing private document falls back to root values`() {
        val merged = mergeEventWithPrivateAccess(rootDto, null)

        assertEquals(rootDto, merged)
    }

    @Test
    fun `missing or null private fields fall back to root values`() {
        val merged = mergeEventWithPrivateAccess(
            rootDto,
            mapOf(
                "exactLatitude" to null,
                "exactAddress" to null
            )
        )

        assertEquals(-33.1, merged.exactLatitude!!, 0.0)
        assertEquals(-71.1, merged.exactLongitude!!, 0.0)
        assertEquals("Direccion raiz", merged.exactAddress)
        assertEquals(listOf("rejected_root"), merged.rejectedParticipants)
        assertEquals(listOf("pending_root"), merged.pendingCollaboratorInvites)
    }

    @Test
    fun `defined empty private lists override non-empty root lists`() {
        val merged = mergeEventWithPrivateAccess(
            rootDto,
            mapOf(
                "rejectedParticipants" to emptyList<String>(),
                "pendingCollaboratorInvites" to emptyList<String>()
            )
        )

        assertEquals(emptyList<String>(), merged.rejectedParticipants)
        assertEquals(emptyList<String>(), merged.pendingCollaboratorInvites)
    }

    @Test
    fun `numeric private coordinates stored as integral numbers are converted to double`() {
        val merged = mergeEventWithPrivateAccess(
            rootDto,
            mapOf(
                "exactLatitude" to 10L,
                "exactLongitude" to 20
            )
        )

        assertEquals(10.0, merged.exactLatitude!!, 0.0)
        assertEquals(20.0, merged.exactLongitude!!, 0.0)
    }

    @Test
    fun `root fields remain unchanged when private data is empty`() {
        val merged = mergeEventWithPrivateAccess(rootDto, emptyMap())

        assertEquals(rootDto, merged)
        assertNull(EventDto().exactAddress)
    }

    @Test
    fun `event root data omits exact coordinates, exact address and fcm token`() {
        val data = extractRootData(sensitiveRootDto)

        assertFalse("exactLatitude must not be written to root", data.containsKey("exactLatitude"))
        assertFalse("exactLongitude must not be written to root", data.containsKey("exactLongitude"))
        assertFalse("exactAddress must not be written to root", data.containsKey("exactAddress"))
        assertFalse("fcmToken must not be written to root", data.containsKey("fcmToken"))
    }

    @Test
    fun `event root data preserves public fields`() {
        val data = extractRootData(sensitiveRootDto)

        assertEquals("evt_public", data["id"])
        assertEquals("creator_1", data["creatorId"])
        assertEquals("Evento publico", data["title"])
        assertEquals("Descripcion publica", data["description"])
        assertEquals("DEPORTES", data["category"])
        assertEquals("Chile", data["country"])
        assertEquals("Metropolitana", data["region"])
        assertEquals("Providencia", data["commune"])
        assertEquals("Direccion publica aproximada", data["address"])
        assertEquals(-33.45, data["latitude"] as Double, 0.0)
        assertEquals(-70.66, data["longitude"] as Double, 0.0)
        assertEquals("63h5", data["geohash"])
        assertEquals("COMMUNE", data["notificationRange"])
    }

    private val sensitiveRootDto = EventDto(
        id = "evt_public",
        creatorId = "creator_1",
        title = "Evento publico",
        description = "Descripcion publica",
        category = "DEPORTES",
        country = "Chile",
        region = "Metropolitana",
        commune = "Providencia",
        fcmToken = "secret_fcm_token",
        address = "Direccion publica aproximada",
        latitude = -33.45,
        longitude = -70.66,
        exactLatitude = -33.123456,
        exactLongitude = -70.654321,
        exactAddress = "Direccion exacta secreta",
        geohash = "63h5",
        notificationRange = "COMMUNE"
    )

    private fun extractRootData(dto: EventDto): Map<String, Any?> {
        val firestore = mockk<FirebaseFirestore>()
        every { firestore.collection("events") } returns mockk(relaxed = true)
        val repository = EventRepository(
            firestore = firestore,
            notificationRepository = mockk(relaxed = true),
            notificationHelper = mockk(relaxed = true),
            storageDataSource = mockk(relaxed = true),
            rateLimitManager = mockk(relaxed = true),
            functions = mockk(relaxed = true)
        )
        val method = EventRepository::class.java.getDeclaredMethod("eventRootData", EventDto::class.java)
        method.isAccessible = true
        @Suppress("UNCHECKED_CAST")
        return method.invoke(repository, dto) as Map<String, Any?>
    }
}
