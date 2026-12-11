package com.eventos.banana.util

import android.content.Context
import android.location.Location
import com.eventos.banana.domain.model.Event
import kotlin.math.roundToInt
import com.eventos.banana.core.logging.AppLogger

/**
 * Manager para verificar si el usuario está físicamente en el evento
 * Usa LocationHelper para obtener coordenadas actuales
 */
class EventGeofenceManager(private val context: Context) {

    private val locationHelper = LocationHelper(context)
    
    companion object {
        private const val MAX_DISTANCE_METERS = 100
    }

    /**
     * Verifica si el usuario está dentro del radio del evento
     */
    suspend fun isUserAtEvent(event: Event): Boolean {
        val distance = getDistanceToEvent(event) ?: return false
        return distance <= MAX_DISTANCE_METERS
    }

    /**
     * Calcula la distancia en metros entre el usuario y el evento
     * Retorna null si no se puede obtener la ubicación o el evento no tiene coordenadas
     */
    suspend fun getDistanceToEvent(event: Event): Int? {
        // Validación preliminar: coordenadas del evento
        val eventLat = event.exactLatitude
        val eventLng = event.exactLongitude
        
        if (eventLat == null || eventLng == null) {
            AppLogger.w("Event does not have exact location")
            return null
        }

        val userLocation = locationHelper.getCurrentLocation()
        if (userLocation == null) {
            AppLogger.w("Could not get user location")
            return null
        }

        val results = FloatArray(1)
        Location.distanceBetween(
            userLocation.latitude,
            userLocation.longitude,
            eventLat,
            eventLng,
            results
        )

        val distance = results[0].roundToInt()
        AppLogger.d("Distance calculated: %d meters", distance)
        return distance
    }
}
