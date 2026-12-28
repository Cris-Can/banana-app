package com.eventos.banana.data.repository

import com.eventos.banana.data.remote.model.UserProfileDto
import com.eventos.banana.domain.model.UserProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UserRepositoryDualReadTest {

    private val rootProfile = UserProfile(
        uid = "uid_1",
        email = "root@test.local",
        nickname = "RootNick",
        birthDate = 1000L,
        age = 20,
        latitude = -33.1,
        longitude = -71.1,
        searchRadiusKm = 20,
        fcmToken = "root_token",
        blockedUsers = listOf("blocked_root"),
        savedEventIds = listOf("event_root"),
        invitationCode = "ROOTCODE",
        appTheme = "SUNSET",
        notifyEventsByCommune = true,
        notifyEventWall = true,
        notifyByInterest = true,
        notificationsReady = false,
        notificationRetentionDays = 3,
        subscribedCategories = listOf("cat_root")
    )

    @Test
    fun `private data values override root when includePrivate is true`() {
        val merged = mergeUserPrivateProfile(
            rootProfile,
            mapOf(
                "email" to "private@test.local",
                "birthDate" to 2000L,
                "age" to 30,
                "latitude" to -34.5,
                "longitude" to -70.5,
                "searchRadiusKm" to 50,
                "fcmToken" to "private_token",
                "blockedUsers" to listOf("blocked_private"),
                "savedEventIds" to listOf("event_private"),
                "invitationCode" to "PRIVCODE",
                "appTheme" to "NIGHT",
                "notifyEventsByCommune" to false,
                "notifyEventWall" to false,
                "notifyByInterest" to false,
                "notificationsReady" to true,
                "notificationRetentionDays" to 7,
                "subscribedCategories" to listOf("cat_private")
            ),
            includePrivate = true
        )

        assertEquals("private@test.local", merged.email)
        assertEquals(2000L, merged.birthDate)
        assertEquals(30, merged.age)
        assertEquals(-34.5, merged.latitude!!, 0.0)
        assertEquals(-70.5, merged.longitude!!, 0.0)
        assertEquals(50, merged.searchRadiusKm)
        assertEquals("private_token", merged.fcmToken)
        assertEquals(listOf("blocked_private"), merged.blockedUsers)
        assertEquals(listOf("event_private"), merged.savedEventIds)
        assertEquals("PRIVCODE", merged.invitationCode)
        assertEquals("NIGHT", merged.appTheme)
        assertFalse(merged.notifyEventsByCommune)
        assertFalse(merged.notifyEventWall)
        assertFalse(merged.notifyByInterest)
        assertTrue(merged.notificationsReady)
        assertEquals(7, merged.notificationRetentionDays)
        assertEquals(listOf("cat_private"), merged.subscribedCategories)
    }

    @Test
    fun `includePrivate false returns root profile unchanged despite private data`() {
        val merged = mergeUserPrivateProfile(
            rootProfile,
            mapOf(
                "email" to "private@test.local",
                "appTheme" to "NIGHT",
                "blockedUsers" to listOf("blocked_private"),
                "fcmToken" to "private_token"
            ),
            includePrivate = false
        )

        assertEquals(rootProfile, merged)
    }

    @Test
    fun `missing private document falls back to root`() {
        val merged = mergeUserPrivateProfile(rootProfile, null, includePrivate = true)

        assertEquals(rootProfile, merged)
    }

    @Test
    fun `missing or null private fields fall back to root values`() {
        val merged = mergeUserPrivateProfile(
            rootProfile,
            mapOf(
                "email" to null,
                "age" to null,
                "latitude" to null,
                "appTheme" to null,
                "blockedUsers" to null
            ),
            includePrivate = true
        )

        assertEquals("root@test.local", merged.email)
        assertEquals(20, merged.age)
        assertEquals(-33.1, merged.latitude!!, 0.0)
        assertEquals("SUNSET", merged.appTheme)
        assertEquals(listOf("blocked_root"), merged.blockedUsers)
    }

    @Test
    fun `defined empty private lists override non-empty root lists`() {
        val merged = mergeUserPrivateProfile(
            rootProfile,
            mapOf(
                "blockedUsers" to emptyList<String>(),
                "savedEventIds" to emptyList<String>(),
                "subscribedCategories" to emptyList<String>()
            ),
            includePrivate = true
        )

        assertEquals(emptyList<String>(), merged.blockedUsers)
        assertEquals(emptyList<String>(), merged.savedEventIds)
        assertEquals(emptyList<String>(), merged.subscribedCategories)
    }

    @Test
    fun `numeric private fields stored as other number types are converted`() {
        val merged = mergeUserPrivateProfile(
            rootProfile,
            mapOf(
                "age" to 42L,
                "birthDate" to 3000,
                "latitude" to 12,
                "longitude" to 45.5f,
                "searchRadiusKm" to 30L,
                "notificationRetentionDays" to 10L
            ),
            includePrivate = true
        )

        assertEquals(42, merged.age)
        assertEquals(3000L, merged.birthDate)
        assertEquals(12.0, merged.latitude!!, 0.0)
        assertEquals(45.5, merged.longitude!!, 0.001)
        assertEquals(30, merged.searchRadiusKm)
        assertEquals(10, merged.notificationRetentionDays)
    }

    @Test
    fun `root optional fields stay null when private has no values`() {
        val root = UserProfile(uid = "uid_2", email = "root@test.local")
        val merged = mergeUserPrivateProfile(root, emptyMap(), includePrivate = true)

        assertEquals(root, merged)
        assertNull(merged.fcmToken)
        assertNull(merged.birthDate)
        assertNull(merged.latitude)
    }

    @Test
    fun `user root data excludes private and sensitive fields`() {
        val data = buildUserRootData(sensitiveProfileDto, includeInvitationCode = false)

        listOf(
            "email",
            "birthDate",
            "age",
            "latitude",
            "longitude",
            "fcmToken",
            "blockedUsers",
            "savedEventIds",
            "invitationCode"
        ).forEach { field ->
            assertFalse("$field must not be written to root", data.containsKey(field))
        }
    }

    @Test
    fun `user root data preserves public profile fields`() {
        val data = buildUserRootData(sensitiveProfileDto, includeInvitationCode = false)

        assertEquals("uid_public", data["uid"])
        assertEquals("PrivacyNick", data["nickname"])
        assertEquals("Metropolitana", data["region"])
        assertEquals("Providencia", data["commune"])
        assertEquals("Chile", data["country"])
        assertEquals("63h5", data["geohash"])
        assertEquals(15, data["searchRadiusKm"])
        assertEquals("NIGHT", data["appTheme"])
        assertEquals(true, data["notifyEventsByCommune"])
    }

    @Test
    fun `user root data includes non blank invitation code when requested`() {
        val data = buildUserRootData(sensitiveProfileDto, includeInvitationCode = true)

        assertEquals("INVITE123", data["invitationCode"])
    }

    @Test
    fun `user root data omits null empty or blank invitation code when requested`() {
        listOf(null, "", "   ").forEach { invitationCode ->
            val data = buildUserRootData(
                sensitiveProfileDto.copy(invitationCode = invitationCode),
                includeInvitationCode = true
            )

            assertFalse(
                "invitationCode must be omitted for ${invitationCode?.let { "'$it'" } ?: "null"}",
                data.containsKey("invitationCode")
            )
        }
    }

    private val sensitiveProfileDto = UserProfileDto(
        uid = "uid_public",
        email = "private@test.local",
        nickname = "PrivacyNick",
        birthDate = 946684800000L,
        age = 30,
        region = "Metropolitana",
        commune = "Providencia",
        country = "Chile",
        latitude = -33.12,
        longitude = -70.65,
        geohash = "63h5",
        searchRadiusKm = 15,
        notifyEventsByCommune = true,
        notifyEventWall = false,
        notifyByInterest = true,
        fcmToken = "secret_fcm_token",
        appTheme = "NIGHT",
        blockedUsers = listOf("blocked_uid"),
        savedEventIds = listOf("evt_saved"),
        invitationCode = "INVITE123"
    )
}
