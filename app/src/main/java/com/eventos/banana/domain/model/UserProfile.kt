package com.eventos.banana.domain.model

data class UserProfile(
    val uid: String = "",
    val email: String = "",
    val nickname: String = "",

    // DATOS PERSONALES (Round 13)
    val birthDate: Long? = null,
    val age: Int? = null,

    val region: String? = null,
    val commune: String? = null,
    val country: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val geohash: String? = null,
    val searchRadiusKm: Int = 20,
    val notifyEventsByCommune: Boolean = true,
    val notifyEventWall: Boolean = true,
    val notifyByInterest: Boolean = true,
    val fcmToken: String? = null,
    val appTheme: String = "SUNSET",
    val isVerified: Boolean = false,
    val identityVerified: Boolean = false,

    val score: Int = 0,

    // SISTEMA DE PUNTUACION (Round 11)
    val ratingSum: Double = 0.0,
    val ratingCount: Int = 0,
    val averageScore: Double = 0.0,
    val ratingCredits: Int = 0,
    val ratingCreditsExpiry: Long = 0L,
    val revealedRatingIds: List<String> = emptyList(),

    // PREMIUM FLAG (Round 11)
    val isGoldStored: Boolean = false,
    val isFounder: Boolean = false,

    // SOCIAL (A20)
    val aboutMe: String = "",
    val interests: List<String> = emptyList(),
    val profilePictureUrl: String? = null,
    val coverPhotoUrl: String? = null,
    val photos: List<String> = emptyList(),

    // VISTAS DE PERFIL
    val profileViews: Int = 0,
    val recentViewers: List<String> = emptyList(),

    // AMIGOS (V2)
    val friendCount: Int = 0,
    val pendingRequestsReceivedCount: Int = 0,
    val pendingRequestsSentCount: Int = 0,

    // TRUST & SAFETY (Round 49)
    val blockedUsers: List<String> = emptyList(),

    // ADMIN & MODERATION (Round 69)
    val admin: Boolean = false,
    val isBanned: Boolean = false,

    // SAVED EVENTS (A30)
    val savedEventIds: List<String> = emptyList(),

    // SUSCRIPCION & LIMITES (A28)
    val subscriptionType: String = "FREE",
    val subscriptionExpiry: Long = 0,

    val currentCycleStartDate: Long = System.currentTimeMillis(),
    val eventsCreatedInCycle: Int = 0,
    val joinRequestsInCycle: Int = 0,

    // ADS MONETIZATION (Round 43)
    val adEventsUnlocked: Int = 0,
    val adsWatchedProgress: Int = 0,

    // A29 NOTIFICATIONS (Round 35)
    val subscribedCategories: List<String> = emptyList(),

    // ESTADISTICAS DE ASISTENCIA (Round 14)
    val eventsRequestedCount: Int = 0,
    val eventsAttendedCount: Int = 0,
    val eventsCreatedLifetime: Int = 0,

    val invitationCode: String? = null,

    // MIGRACION LEGACY (Round 70)
    val isLegacyMigrated: Boolean = false,

    val isProfileVisible: Boolean = true,

    val notificationRetentionDays: Int = 3,

    val notificationsReady: Boolean = false,

    val shadowBanned: Boolean = false,

    val ratingStreak: Int = 0,
    val lastRatingWeek: Long = 0L,

    val createdAt: Long = System.currentTimeMillis()
) {
    val averageRating: Double
        get() = if (ratingCount > 0) {
            kotlin.math.round(ratingSum / ratingCount * 10) / 10.0
        } else {
            0.0
        }

    val isGold: Boolean
        get() {
            val baseCheck = isGoldStored || subscriptionType == "GOLD" || subscriptionType == "FOUNDER" || isFounder
            if (!baseCheck) return false
            // Si tiene expiry configurado y ya expiró, y no es founder/FOUNDER → no es gold
            if (subscriptionExpiry > 0 && System.currentTimeMillis() > subscriptionExpiry
                && !isFounder && subscriptionType != "FOUNDER") {
                return false
            }
            return true
        }

    val isPremium: Boolean
        get() = isGold

    val canBoostFree: Boolean
        get() = subscriptionType == "GOLD" && !isFounder

    fun isPerfectAttendee(): Boolean {
        return eventsRequestedCount > 5 && eventsAttendedCount >= eventsRequestedCount
    }

    fun getRatingBadge(): String {
        return when {
            isPerfectAttendee() && ratingStreak >= 8 -> "🍌💫"
            isGold && ratingStreak >= 4 && averageRating >= 4.0 -> "🍌💫"
            isPerfectAttendee() -> "🏆"
            ratingCount == 0 -> "🆕"
            averageRating >= 4.5 -> "🍌"
            averageRating >= 4.0 -> "⭐"
            averageRating >= 3.0 -> "👍"
            averageRating >= 2.0 -> "🌱"
            else -> "⚠️"
        }
    }

    fun isShadowBanned(): Boolean {
        return shadowBanned || (ratingCount > 10 && averageRating < 2.0)
    }
}
