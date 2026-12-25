package com.eventos.banana.ui.event.components

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.eventos.banana.domain.model.Event
import com.eventos.banana.domain.model.EventDetailUiState

@Composable
fun EventDetailParticipantsCard(
    event: Event,
    eventState: EventDetailUiState,
    isOrganizer: Boolean,
    isApproved: Boolean,
    onUserClick: (String) -> Unit,
    onRemoveParticipant: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var showRemoveDialog by remember { mutableStateOf(false) }
    var participantToRemove by remember { mutableStateOf<Pair<String, String>?>(null) }

    if (event.approvedParticipants.isNotEmpty()) {
        var showParticipantsDialog by remember { mutableStateOf(false) }
        
        Card(
            modifier = modifier
                .fillMaxWidth()
                .clickable { 
                    if (isOrganizer || isApproved || event.isPublic) {
                        showParticipantsDialog = true 
                    } else {
                        Toast.makeText(context, "Debes unirte para ver a los participantes", Toast.LENGTH_SHORT).show()
                    }
                },
            shape = RoundedCornerShape(12.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "\uD83D\uDC65 Participantes",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "${event.approvedParticipants.size}",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
        
        if (showParticipantsDialog) {
            AlertDialog(
                onDismissRequest = { showParticipantsDialog = false },
                title = {
                    Text(stringResource(com.eventos.banana.R.string.event_detail_participants, event.approvedParticipants.size))
                },
                text = {
                    Column(
                        modifier = Modifier.verticalScroll(rememberScrollState())
                    ) {
                        event.approvedParticipants.forEach { userId ->
                            val participantProfile = (eventState as? EventDetailUiState.Success)
                                ?.userProfiles?.get(userId)
                            val nickname = participantProfile?.nickname ?: "Usuario"
                            val isGold = participantProfile?.isGold == true
                            val canRemove = isOrganizer && userId != event.creatorId

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { 
                                        showParticipantsDialog = false
                                        onUserClick(userId) 
                                    }
                                    .padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (!participantProfile?.profilePictureUrl.isNullOrEmpty()) {
                                    AsyncImage(
                                        model = participantProfile?.profilePictureUrl,
                                        contentDescription = nickname,
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(CircleShape),
                                        contentScale = ContentScale.Crop
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.surfaceVariant),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            nickname.take(1).uppercase(),
                                            style = MaterialTheme.typography.bodyLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Spacer(Modifier.width(12.dp))
                                Text(
                                    nickname,
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier.weight(1f)
                                )
                                if (isGold) {
                                    Spacer(Modifier.width(4.dp))
                                    Text("\uD83D\uDC51", style = MaterialTheme.typography.bodyLarge)
                                }
                                if (canRemove) {
                                    IconButton(
                                        onClick = {
                                            participantToRemove = Pair(userId, nickname)
                                            showRemoveDialog = true
                                        }
                                    ) {
                                        Icon(
                                            Icons.Default.Close,
                                            contentDescription = "Eliminar",
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                            if (userId != event.approvedParticipants.last()) {
                                HorizontalDivider()
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { showParticipantsDialog = false }) {
                        Text(stringResource(com.eventos.banana.R.string.common_close))
                    }
                }
            )
        }
    }

    val participantPendingRemoval = participantToRemove
    if (showRemoveDialog && participantPendingRemoval != null) {
        AlertDialog(
            onDismissRequest = {
                showRemoveDialog = false
                participantToRemove = null
            },
            title = { Text("Eliminar participante") },
            text = { Text("\u00BFEliminar a @${participantPendingRemoval.second} del evento?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onRemoveParticipant(participantPendingRemoval.first)
                        showRemoveDialog = false
                        participantToRemove = null
                    }
                ) {
                    Text("Eliminar", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showRemoveDialog = false
                        participantToRemove = null
                    }
                ) {
                    Text("Cancelar")
                }
            }
        )
    }
}
