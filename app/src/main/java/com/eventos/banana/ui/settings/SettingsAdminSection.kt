package com.eventos.banana.ui.settings

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.eventos.banana.domain.model.UserProfile

@Composable
fun SettingsAdminSection(
    userProfile: UserProfile?,
    onNavigateToAdmin: () -> Unit
) {
    SettingsSection(title = stringResource(com.eventos.banana.R.string.settings_admin_panel)) {
        SettingsItem(
            icon = Icons.Filled.Warning,
            title = stringResource(com.eventos.banana.R.string.settings_admin_manage),
            subtitle = stringResource(com.eventos.banana.R.string.settings_admin_restricted),
            onClick = onNavigateToAdmin,
            textColor = MaterialTheme.colorScheme.primary
        )
    }
}
