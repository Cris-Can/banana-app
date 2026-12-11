package com.eventos.banana.domain.model

enum class EventType(val displayName: String, val emoji: String, val subcategories: List<String>) {
    DEPORTES("Deportes", "⚽", listOf("Fútbol", "Calistenia", "Gym", "Tenis", "Pádel", "Running", "Ciclismo", "Trekking", "Basket", "Voleibol", "Yoga", "Crossfit")),
    SOCIAL("Social", "🎉", listOf("Fiesta", "Previa", "Bar", "Boliche", "Cita", "Reunión", "Cumpleaños", "Networking")),
    CULTURAL("Cultural", "🎭", listOf("Teatro", "Stand-up", "Cine", "Danza", "Ópera", "Circo", "Literatura", "Poesía")),
    MUSICA("Música", "🎵", listOf("Concierto", "Festival", "Tocata", "DJ", "Karaoke", "Orquesta", "Jazz", "Rock", "Electrónica", "Cumbia", "Folclor")),
    ARTE("Arte", "🎨", listOf("Exposición", "Galería", "Museo", "Pintura", "Escultura", "Fotografía", "Instalación", "Performance", "Artesanía", "Diseño")),
    EDUCATIVO("Educativo", "📚", listOf("Taller", "Curso", "Charla", "Tutoría", "Estudio", "Idiomas", "Clases")),
    TECNOLOGIA("Tecnología", "💻", listOf("Hackathon", "Programación", "Startup", "Inteligencia Artificial", "Ciberseguridad", "Blockchain", "Data Science", "Robótica")),
    JUEGOS("Juegos", "🎮", listOf("Videojuegos", "Juegos de Mesa", "Rol", "Cartas", "Escape Room", "Trivia", "Casino")),
    GASTRONOMIA("Gastronomía", "🍽️", listOf("Cena", "Almuerzo", "Café", "Asado", "Foodtrucks", "Cata", "Cocina")),
    FERIA("Feria", "🎪", listOf("Feria gastronómica", "Feria artesanal", "Feria de emprendedores", "Feria del libro", "Feria de vinilos", "Feria de pulgas", "Expo")),
    BIENESTAR("Bienestar", "🧘", listOf("Meditación", "Spiritual", "Salud mental", "Masajes", "Retiro", "Mindfulness", "Cuidado personal")),
    AIRE_LIBRE("Aire Libre", "🏕️", listOf("Parque", "Playa", "Camping", "Pesca", "Picnic", "Caminata", "Escalada", "Surf", "Buceo")),
    OTRO("Otro", "🔹", emptyList());

    companion object {
        fun fromString(value: String): EventType {
            return values().find { it.name == value } ?: OTRO
        }
    }
}
