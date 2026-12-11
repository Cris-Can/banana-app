package com.eventos.banana.ui.admin

import android.content.Context
import com.eventos.banana.core.logging.AppLogger
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@Composable
fun ApprovalDialog(
    extState: ExternalEventsUiState,
    externalVm: ExternalEventsViewModel,
    onNavigateToMap: (Double?, Double?) -> Unit,
    categorias: List<String>,
    uriHandler: UriHandler,
    context: Context
) {
    if (!extState.showApprovalDialog) return

    var expandedCategory by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = { externalVm.dismissApprovalDialog() },
        title = {
            Text("Aprobar evento externo", fontWeight = FontWeight.Bold)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                // Título editable
                OutlinedTextField(
                    value = extState.approvalTitle,
                    onValueChange = { externalVm.updateApprovalTitle(it) },
                    label = { Text("Título *") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                // URL del evento (clickable + editable)
                if (extState.approvalEventUrl.isNotBlank()) {
                    Text("URL del evento:", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.labelSmall)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = if (extState.approvalEventUrl.length > 50) extState.approvalEventUrl.take(50) + "…" else extState.approvalEventUrl,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f).clickable {
                                try { uriHandler.openUri(extState.approvalEventUrl) } catch (e: Exception) { AppLogger.w(e, "Failed to open event URL from text") }
                            }
                        )
                        Spacer(Modifier.width(4.dp))
                        TextButton(onClick = {
                            try { uriHandler.openUri(extState.approvalEventUrl) } catch (e: Exception) { AppLogger.w(e, "Failed to open event URL from button") }
                        }) {
                            Text("🔗 Abrir", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }

                // Descripción editable (multiline)
                OutlinedTextField(
                    value = extState.approvalDescription,
                    onValueChange = { externalVm.updateApprovalDescription(it) },
                    label = { Text("Descripción") },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 80.dp)
                )

                // Categoría (dropdown)
                Text("Categoría:", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.labelSmall)
                Box {
                    OutlinedButton(
                        onClick = { expandedCategory = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(extState.approvalCategory, modifier = Modifier.weight(1f))
                        Text("▼", style = MaterialTheme.typography.labelSmall)
                    }
                    DropdownMenu(
                        expanded = expandedCategory,
                        onDismissRequest = { expandedCategory = false }
                    ) {
                        categorias.forEach { cat ->
                            DropdownMenuItem(
                                text = { Text(cat) },
                                onClick = { externalVm.updateApprovalCategory(cat); expandedCategory = false }
                            )
                        }
                    }
                }

                // Ubicación scrapeada (solo informativa)
                if (extState.approvalScrapedLocation.isNotBlank()) {
                    Text("Ubicación scrapeada:", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.labelSmall)
                    Text(extState.approvalScrapedLocation, style = MaterialTheme.typography.bodySmall)
                }

                // Selector de ubicación en mapa
                val currentMapResult = extState.mapResult
                if (currentMapResult != null) {
                    Card(
                        modifier = Modifier.fillMaxWidth().clickable {
                            onNavigateToMap(currentMapResult.latitude, currentMapResult.longitude)
                        },
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp).fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("📍 Ubicación definida", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                Text(currentMapResult.address, style = MaterialTheme.typography.bodySmall)
                            }
                            Text("✏️", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                } else {
                    OutlinedCard(
                        modifier = Modifier.fillMaxWidth().clickable { onNavigateToMap(null, null) },
                        colors = CardDefaults.outlinedCardColors()
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp).fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Text("🗺️ Seleccionar ubicación en mapa", fontWeight = FontWeight.Medium)
                        }
                    }
                }

                HorizontalDivider()

                // Selector de fecha de inicio
                DateTimePickerField(
                    label = "Fecha de inicio *",
                    timestampMs = extState.approvalStartAt,
                    onTimestampChange = { externalVm.updateApprovalStartAt(it) },
                    context = context
                )

                // Selector de fecha de término
                DateTimePickerField(
                    label = "Fecha de término",
                    timestampMs = extState.approvalEndAt,
                    onTimestampChange = { externalVm.updateApprovalEndAt(it) },
                    context = context
                )

                // Selector de fecha de expiración
                DateTimePickerField(
                    label = "Fecha de expiración",
                    placeholder = "No definida (usará término)",
                    timestampMs = extState.approvalExpiresAt,
                    onTimestampChange = { externalVm.updateApprovalExpiresAt(it) },
                    context = context
                )


                // +18 toggle
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        "Contenido para mayores de 18 años",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium
                    )
                    Switch(
                        checked = extState.approvalIsAdultContent,
                        onCheckedChange = { externalVm.updateApprovalIsAdultContent(it) }
                    )
                }

                // (eliminado - los date pickers ahora están en DateTimePickerField)

                OutlinedTextField(
                    value = extState.approvalRegion,
                    onValueChange = { externalVm.updateApprovalRegion(it) },
                    label = { Text("Región *") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                OutlinedTextField(
                    value = extState.approvalCommune,
                    onValueChange = { externalVm.updateApprovalCommune(it) },
                    label = { Text("Comuna *") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = extState.approvalLat,
                        onValueChange = { externalVm.updateApprovalLat(it) },
                        label = { Text("Latitud *") },
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = extState.approvalLng,
                        onValueChange = { externalVm.updateApprovalLng(it) },
                        label = { Text("Longitud *") },
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                }
                OutlinedTextField(
                    value = extState.approvalAddress,
                    onValueChange = { externalVm.updateApprovalAddress(it) },
                    label = { Text("Dirección") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val endAt = extState.approvalEndAt.toLongOrNull()
                        ?: (extState.approvalStartAt.toLongOrNull()?.plus(7200000)
                            ?: System.currentTimeMillis() + 7200000)
                    val expiresAt = extState.approvalExpiresAt.toLongOrNull() ?: endAt
                    externalVm.approveEvent(
                        extState.approvalPendingId,
                        mapOf(
                            "description" to extState.approvalDescription,
                            "category" to extState.approvalCategory,
                            "region" to extState.approvalRegion,
                            "commune" to extState.approvalCommune,
                            "latitude" to (extState.approvalLat.toDoubleOrNull() ?: 0.0),
                            "longitude" to (extState.approvalLng.toDoubleOrNull() ?: 0.0),
                            "address" to extState.approvalAddress,
                            "startAt" to (extState.approvalStartAt.toLongOrNull() ?: System.currentTimeMillis()),
                            "endAt" to endAt,
                            "expiresAt" to expiresAt,
                            "isAdultContent" to extState.approvalIsAdultContent
                        )
                    )
                    externalVm.dismissApprovalDialog()
                }
            ) {
                Text("✓ Aprobar")
            }
        },
        dismissButton = {
            TextButton(onClick = { externalVm.dismissApprovalDialog() }) {
                Text("Cancelar")
            }
        }
    )
}
