package com.eventos.banana.ui.settings

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.res.stringResource

@Composable
fun SettingsSecuritySection(
    isEmailVerified: Boolean,
    onChangePassword: (String, String, (Boolean, String?) -> Unit) -> Unit,
    onVerifyEmail: () -> Unit,
    onNavigateToBlockedUsers: () -> Unit
) {
    SettingsSection(title = stringResource(com.eventos.banana.R.string.settings_security)) {
        var showChangePasswordDialog by remember { mutableStateOf(false) }

        SettingsItem(
            icon = Icons.Outlined.Lock,
            title = stringResource(com.eventos.banana.R.string.settings_change_password),
            onClick = { showChangePasswordDialog = true }
        )

        if (showChangePasswordDialog) {
            ChangePasswordDialog(
                onDismiss = { showChangePasswordDialog = false },
                onChangePassword = { currentPassword, newPassword, callback ->
                    onChangePassword(currentPassword, newPassword, callback)
                }
            )
        }

        if (!isEmailVerified) {
            SettingsItem(
                icon = Icons.Outlined.Email,
                title = stringResource(com.eventos.banana.R.string.settings_verify_email),
                subtitle = stringResource(com.eventos.banana.R.string.settings_email_not_verified),
                onClick = onVerifyEmail,
                textColor = MaterialTheme.colorScheme.error
            )
        }

        SettingsItem(
            icon = Icons.Outlined.Lock,
            title = stringResource(com.eventos.banana.R.string.blocked_users_title),
            subtitle = stringResource(com.eventos.banana.R.string.settings_manage_blocked),
            onClick = onNavigateToBlockedUsers
        )
    }
}
