package com.eventos.banana.ui.settings

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp

@Composable
fun SettingsOtherSection(
    onGuideReset: () -> Unit,
    onLogout: () -> Unit,
    onDeleteAccount: () -> Unit,
    deleteAccountStatus: String?,
    onResetDeleteStatus: () -> Unit
) {
    SettingsSection(title = stringResource(com.eventos.banana.R.string.settings_others)) {
        SettingsItem(
            icon = Icons.Outlined.Info,
            title = stringResource(com.eventos.banana.R.string.settings_guide_reset),
            onClick = onGuideReset
        )

        SettingsItem(
            icon = Icons.AutoMirrored.Filled.ExitToApp,
            title = stringResource(com.eventos.banana.R.string.settings_logout),
            onClick = onLogout,
            textColor = MaterialTheme.colorScheme.error
        )

        var showDeleteConfirm by remember { mutableStateOf(false) }

        SettingsItem(
            icon = Icons.Outlined.Delete,
            title = stringResource(com.eventos.banana.R.string.settings_delete_account),
            onClick = { showDeleteConfirm = true },
            textColor = MaterialTheme.colorScheme.error.copy(alpha = 0.6f)
        )

        if (showDeleteConfirm) {
            AlertDialog(
                onDismissRequest = { if (deleteAccountStatus != "LOADING") showDeleteConfirm = false },
                title = { Text(if (deleteAccountStatus == "LOADING") stringResource(com.eventos.banana.R.string.settings_delete_loading) else stringResource(com.eventos.banana.R.string.settings_delete_confirm_title)) },
                text = {
                    if (deleteAccountStatus == "LOADING") {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                            CircularProgressIndicator()
                            Spacer(Modifier.height(8.dp))
                            Text(stringResource(com.eventos.banana.R.string.settings_delete_loading_msg))
                        }
                    } else {
                        Text(stringResource(com.eventos.banana.R.string.settings_delete_confirm_body))
                    }
                },
                confirmButton = {
                    if (deleteAccountStatus != "LOADING") {
                        TextButton(
                            onClick = onDeleteAccount,
                            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                        ) {
                            Text(stringResource(com.eventos.banana.R.string.settings_delete_permanently))
                        }
                    }
                },
                dismissButton = {
                    if (deleteAccountStatus != "LOADING") {
                        TextButton(onClick = { showDeleteConfirm = false }) {
                            Text(stringResource(com.eventos.banana.R.string.common_cancel))
                        }
                    }
                }
            )
        }

        LaunchedEffect(deleteAccountStatus) {
            if (deleteAccountStatus != null && deleteAccountStatus != "LOADING") {
               if (deleteAccountStatus == "SUCCESS") onLogout()
               onResetDeleteStatus()
               showDeleteConfirm = false
            }
        }
    }
}
