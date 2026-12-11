package com.eventos.banana.ui.admin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.PersonRemove
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.eventos.banana.domain.model.UserProfile

@Composable
fun AdminManagementPanel(
    toolsState: AdminToolsUiState,
    toolsVm: AdminToolsViewModel
) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.1f)),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                "Gestionar Administradores",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.height(8.dp))
            Text(
                "Busca un usuario por nickname para otorgar o revocar privilegios de administrador.",
                style = MaterialTheme.typography.bodySmall
            )
            Spacer(Modifier.height(12.dp))

            OutlinedTextField(
                value = toolsState.adminSearchQuery,
                onValueChange = { toolsVm.searchUsersForAdmin(it) },
                label = { Text("Buscar por nickname") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                enabled = !toolsState.isSettingAdmin
            )

            if (toolsState.isSearchingAdmin) {
                Spacer(Modifier.height(12.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                    CircularProgressIndicator(modifier = Modifier.size(24.dp))
                }
            }

            if (toolsState.adminSearchResults.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                toolsState.adminSearchResults.forEach { user ->
                    AdminUserRow(user, toolsState.isSettingAdmin) { targetUid, makeAdmin ->
                        toolsVm.setAdminUser(targetUid, makeAdmin)
                    }
                    Spacer(Modifier.height(8.dp))
                }
            } else if (toolsState.adminSearchQuery.length >= 2 && !toolsState.isSearchingAdmin) {
                Spacer(Modifier.height(12.dp))
                Text(
                    "No se encontraron usuarios",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun AdminUserRow(
    user: UserProfile,
    isProcessing: Boolean,
    onToggleAdmin: (String, Boolean) -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.small,
        tonalElevation = 1.dp
    ) {
        Row(
            modifier = Modifier.padding(12.dp).fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = user.nickname,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = if (user.admin) "Admin" else (user.commune ?: "Sin comuna").ifEmpty { "Sin comuna" },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (user.admin) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (user.admin) {
                OutlinedButton(
                    onClick = { onToggleAdmin(user.uid, false) },
                    enabled = !isProcessing,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                ) {
                    Icon(Icons.Default.PersonRemove, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Revocar", style = MaterialTheme.typography.labelSmall)
                }
            } else {
                Button(
                    onClick = { onToggleAdmin(user.uid, true) },
                    enabled = !isProcessing,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                ) {
                    Icon(Icons.Default.AdminPanelSettings, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Hacer Admin", style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}
