package com.eventos.banana.ui.event

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.eventos.banana.domain.model.UserProfile
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

@Composable
fun InviteCollaboratorDialog(
    eventTitle: String,
    currentUserId: String,
    searchUsers: suspend (String) -> List<UserProfile>,
    onInvite: suspend (String) -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<UserProfile>>(emptyList()) }
    var isSearching by remember { mutableStateOf(false) }
    var searchJob by remember { mutableStateOf<Job?>(null) }
    var selectedUser by remember { mutableStateOf<UserProfile?>(null) }
    var isSending by remember { mutableStateOf(false) }
    var inviteResult by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val context = androidx.compose.ui.platform.LocalContext.current

    AlertDialog(
        onDismissRequest = { if (!isSending && inviteResult == null) onDismiss() },
        title = { Text("Invitar co-organizador") },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                when {
                    inviteResult != null -> {
                        Text(
                            inviteResult ?: "",
                            color = if (inviteResult?.startsWith("Error") == true) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    else -> {
                        OutlinedTextField(
                            value = query,
                            onValueChange = { q ->
                                query = q
                                selectedUser = null
                                val clean = q.removePrefix("@")
                                if (clean.length >= 2) {
                                    isSearching = true
                                    searchJob?.cancel()
                                    searchJob = scope.launch {
                                        results = searchUsers(clean).filter { it.uid != currentUserId }
                                        isSearching = false
                                    }
                                } else {
                                    results = emptyList()
                                }
                            },
                            placeholder = { Text("Buscar usuario por nickname...") },
                            leadingIcon = { Icon(Icons.Default.Search, null) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        // Selected user preview + confirm button
                        if (selectedUser != null) {
                            Spacer(Modifier.height(12.dp))
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    val user = selectedUser!!
                                    if (user.profilePictureUrl != null) {
                                        AsyncImage(
                                            model = ImageRequest.Builder(context)
                                                .data(user.profilePictureUrl)
                                                .crossfade(true)
                                                .size(48)
                                                .build(),
                                            contentDescription = null,
                                            modifier = Modifier.size(40.dp).clip(CircleShape),
                                            contentScale = ContentScale.Crop
                                        )
                                    } else {
                                        Icon(Icons.Default.Person, null, modifier = Modifier.size(40.dp), tint = MaterialTheme.colorScheme.primary)
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text("@${user.nickname}", fontWeight = FontWeight.Bold)
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    Button(
                                        onClick = {
                                            scope.launch {
                                                isSending = true
                                                onInvite(user.uid)
                                                isSending = false
                                                inviteResult = "\u00a1Invitaci\u00f3n enviada a @${user.nickname}!"
                                            }
                                        },
                                        enabled = !isSending
                                    ) {
                                        if (isSending) {
                                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                                        } else {
                                            Icon(Icons.Default.Check, null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Invitar")
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(8.dp))

                        if (isSearching) {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        }

                        if (results.isEmpty() && query.removePrefix("@").length >= 2 && !isSearching && selectedUser == null) {
                            Text("No se encontraron usuarios", color = Color.Gray, modifier = Modifier.padding(8.dp))
                        }

                        if (results.isNotEmpty() && selectedUser == null) {
                            LazyColumn(modifier = Modifier.heightIn(max = 250.dp)) {
                                items(results) { user ->
                                    Surface(
                                        onClick = { selectedUser = user },
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(12.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            if (user.profilePictureUrl != null) {
                                                AsyncImage(
                                                    model = ImageRequest.Builder(context)
                                                        .data(user.profilePictureUrl)
                                                        .crossfade(true)
                                                        .size(48)
                                                        .build(),
                                                    contentDescription = null,
                                                    modifier = Modifier.size(40.dp).clip(CircleShape),
                                                    contentScale = ContentScale.Crop
                                                )
                                            } else {
                                                Icon(Icons.Default.Person, null, modifier = Modifier.size(40.dp), tint = MaterialTheme.colorScheme.primary)
                                            }
                                            Spacer(Modifier.width(12.dp))
                                            Column {
                                                Text("@${user.nickname}", fontWeight = FontWeight.Medium)
                                                if (user.aboutMe.isNotBlank()) {
                                                    Text(user.aboutMe, style = MaterialTheme.typography.bodySmall, color = Color.Gray, maxLines = 1)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (inviteResult != null) {
                Button(onClick = onDismiss) { Text("Cerrar") }
            }
        },
        dismissButton = {
            if (inviteResult == null && !isSending) {
                TextButton(onClick = onDismiss) { Text("Cancelar") }
            }
        }
    )
}
