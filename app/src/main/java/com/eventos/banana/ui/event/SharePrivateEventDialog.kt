package com.eventos.banana.ui.event

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.eventos.banana.domain.model.UserProfile
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

@Composable
fun SharePrivateEventDialog(
    eventTitle: String,
    currentUserId: String,
    searchUsers: suspend (String) -> List<UserProfile>,
    onShare: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<UserProfile>>(emptyList()) }
    var isSearching by remember { mutableStateOf(false) }
    var searchJob by remember { mutableStateOf<Job?>(null) }
    var sharedUserId by remember { mutableStateOf<String?>(null) }
    var isSharing by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    AlertDialog(
        onDismissRequest = { if (!isSharing) onDismiss() },
        title = { Text("Compartir \"$eventTitle\"") },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                if (sharedUserId != null) {
                    Text(
                        "Evento compartido exitosamente",
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                } else {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { q ->
                            query = q
                            if (q.length >= 2) {
                                isSearching = true
                                searchJob?.cancel()
                                searchJob = scope.launch {
                                    results = searchUsers(q).filter { it.uid != currentUserId }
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
                    Spacer(Modifier.height(8.dp))
                    if (isSearching) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                    if (results.isEmpty() && query.length >= 2 && !isSearching) {
                        Text(
                            "No se encontraron usuarios",
                            color = Color.Gray,
                            modifier = Modifier.padding(8.dp)
                        )
                    }
                    LazyColumn(
                        modifier = Modifier.heightIn(max = 300.dp)
                    ) {
                        items(results) { user ->
                            Surface(
                                onClick = {
                                sharedUserId = user.uid
                                isSharing = true
                                onShare(user.uid)
                                isSharing = false
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Default.Person, null, modifier = Modifier.size(24.dp))
                                    Spacer(Modifier.width(12.dp))
                                    Text("@${user.nickname}", fontWeight = FontWeight.Medium)
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (sharedUserId != null) {
                Button(onClick = onDismiss) { Text("Cerrar") }
            }
        },
        dismissButton = {
            if (sharedUserId == null) {
                TextButton(onClick = onDismiss, enabled = !isSharing) { Text("Cancelar") }
            }
        }
    )
}
