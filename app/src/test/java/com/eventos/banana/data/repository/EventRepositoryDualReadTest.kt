package com.eventos.banana.data.repository

import com.eventos.banana.data.remote.model.EventDto
import org.junit.Assert.assertEquals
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
}
