package com.eventos.banana.domain.model

enum class NotificationType {

    GENERIC,

    // Solicitudes
    JOIN_REQUEST_SENT,
    JOIN_APPROVED,
    JOIN_REJECTED,

    // Amigos
    FRIEND_REQUEST,
    FRIEND_ACCEPTED,

    // Eventos
    EVENT_CREATED,
    EVENT_CANCELLED,     // 👈 A15.1
    EVENT_CLOSED,        // 👈 A15.1
    EVENT_UPDATE,        // 🔔 New updates (Wall posts, edits)
    EVENT_WALL_POST,     // 💬 Respuestas en el muro
    EVENT_MENTION,       // @mention en el muro
    EVENT_SHARED,        // Evento privado compartido
    COLLABORATOR_INVITE, // Invitación a co-organizar
    COLLABORATOR_ACCEPTED, // Aceptación de colaboración

    // Moderación
    // Moderación
    REMOVED_FROM_EVENT,   // 👈 A15.1
    
    // Chat
    NEW_MESSAGE,
    
    // Calificaciones
    RATING,           // ⭐ Alguien te calificó
    RATING_REMINDER,  // ⭐ Recordatorio para calificar
    
    // Perfil
    PROFILE_VIEW // 👁️ Round 48
}
