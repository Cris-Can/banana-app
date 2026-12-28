package com.eventos.banana.ui.settings

import android.widget.Toast
import androidx.compose.animation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.eventos.banana.domain.model.UserProfile
import com.eventos.banana.ui.components.GooglePlacesSearchDialog
import com.eventos.banana.util.LocationHelper
import com.google.android.libraries.places.api.model.Place
import com.google.android.libraries.places.api.net.FetchPlaceRequest
import kotlinx.coroutines.launch

@Composable
fun SettingsLocationSection(
    userProfile: UserProfile?,
    snackbarHostState: SnackbarHostState,
    onUpdateLocation: (String, String, String, String, Double?, Double?) -> Unit,
    onUpdateNotifyCommune: (Boolean, String, String) -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    var detectedRegion by remember { mutableStateOf<String?>(null) }
    var detectedCommune by remember { mutableStateOf<String?>(null) }
    var detectedCountry by remember { mutableStateOf<String?>(null) }
    var isDetecting by remember { mutableStateOf(false) }
    var showPlaceSearchDialog by remember { mutableStateOf(false) }
    var isFetchingCoordinates by remember { mutableStateOf(false) }
    val placesClient = remember { LocationHelper(context).getPlacesClient() }

    SettingsSection(title = stringResource(com.eventos.banana.R.string.settings_location_title)) {
        val regionText = detectedRegion ?: userProfile?.region.takeIf { !it.isNullOrBlank() } ?: stringResource(com.eventos.banana.R.string.settings_region_undefined)
        val communeText = detectedCommune ?: userProfile?.commune.takeIf { !it.isNullOrBlank() } ?: stringResource(com.eventos.banana.R.string.settings_commune_undefined)
        val countryText = detectedCountry ?: userProfile?.country.takeIf { !it.isNullOrBlank() } ?: ""

        val locationTitle = if (countryText.isNotBlank()) "$communeText, $regionText, $countryText" else "$communeText, $regionText"

        Column(modifier = Modifier.animateContentSize()) {
            SettingsItem(
                icon = Icons.Outlined.LocationOn,
                title = when {
                    isDetecting -> stringResource(com.eventos.banana.R.string.auth_detecting_location)
                    isFetchingCoordinates -> stringResource(com.eventos.banana.R.string.settings_fetching_coordinates)
                    else -> locationTitle
                },
                subtitle = if (isDetecting || isFetchingCoordinates) stringResource(com.eventos.banana.R.string.settings_please_wait) else stringResource(com.eventos.banana.R.string.settings_tap_change_city),
                onClick = {
                    if (!isDetecting && !isFetchingCoordinates) {
                        showPlaceSearchDialog = true
                    }
                },
                trailingContent = {
                    if (isDetecting || isFetchingCoordinates) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f))
                    }
                }
            )

            // Botón secundario para detección automática rápida
            AnimatedVisibility(
                visible = !isDetecting && !isFetchingCoordinates,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                val locationDetectErrorMsg = stringResource(com.eventos.banana.R.string.settings_location_detect_error)
                TextButton(
                    onClick = {
                        scope.launch {
                            isDetecting = true
                            val result = LocationHelper(context).detectLocationFull()
                            if (result != null) {
                                detectedRegion = result.region
                                detectedCommune = result.commune
                                detectedCountry = result.country
                                if (userProfile != null) {
                                     onUpdateLocation(
                                        userProfile.uid, 
                                        result.region, 
                                        result.commune, 
                                        result.country,
                                        result.latitude, 
                                        result.longitude
                                    )
                                }
                            } else {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                Toast.makeText(context, locationDetectErrorMsg, Toast.LENGTH_LONG).show()
                            }
                            isDetecting = false
                        }
                    },
                    modifier = Modifier.padding(start = 56.dp)
                ) {
                    Text(stringResource(com.eventos.banana.R.string.settings_use_current_location), style = MaterialTheme.typography.labelMedium)
                }
            }
        }

        if (showPlaceSearchDialog) {
            val coordinatesErrorMsg = stringResource(com.eventos.banana.R.string.settings_coordinates_error)
            GooglePlacesSearchDialog(
                onDismiss = { showPlaceSearchDialog = false },
                onPlaceSelected = { placeId, fullText ->
                    showPlaceSearchDialog = false
                    isFetchingCoordinates = true

                    // 1. Update text locally
                    val parts = fullText.split(",")
                    detectedCommune = parts.firstOrNull()?.trim() ?: fullText
                    detectedRegion = if (parts.size > 1) parts[1].trim() else ""
                    detectedCountry = if (parts.size > 2) parts.last().trim() else detectedRegion

                    // 2. Fetch Coordinates
                    val fields = listOf(Place.Field.LAT_LNG)
                    val request = FetchPlaceRequest.builder(placeId, fields).build()

                    placesClient.fetchPlace(request).addOnSuccessListener { response ->
                        val place = response.place
                        if (userProfile != null) {
                            onUpdateLocation(
                                userProfile.uid,
                                detectedRegion ?: "",
                                detectedCommune ?: "",
                                detectedCountry ?: "",
                                place.latLng?.latitude,
                                place.latLng?.longitude
                            )
                        }
                        isFetchingCoordinates = false
                    }.addOnFailureListener {
                        isFetchingCoordinates = false
                        Toast.makeText(context, coordinatesErrorMsg, Toast.LENGTH_SHORT).show()
                    }
                }
            )
        }

        SettingsSwitchItem(
            icon = Icons.Outlined.Place,
            title = stringResource(com.eventos.banana.R.string.settings_events_nearby),
            subtitle = stringResource(com.eventos.banana.R.string.settings_events_nearby_desc),
            checked = userProfile?.notifyEventsByCommune == true,
            onCheckedChange = { enabled ->
                 if (userProfile?.commune != null) {
                     onUpdateNotifyCommune(enabled, userProfile.region ?: "", userProfile.commune)
                 }
            }
        )
    }
}
