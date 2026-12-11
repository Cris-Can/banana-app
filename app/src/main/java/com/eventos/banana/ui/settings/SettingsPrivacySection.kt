package com.eventos.banana.ui.settings

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.runtime.*
import androidx.compose.ui.res.stringResource
import com.eventos.banana.domain.model.UserProfile

@Composable
fun SettingsPrivacySection(
    userProfile: UserProfile?,
    onUpdateProfileVisibility: (Boolean) -> Unit
) {
    SettingsSection(title = stringResource(com.eventos.banana.R.string.settings_privacy)) {
        val firestoreValue = userProfile?.isProfileVisible ?: true
        var isSavingVisibility by remember { mutableStateOf(false) }
        var pendingToggle by remember { mutableStateOf(false) }

        val isProfileVisible = if (pendingToggle) {
            !firestoreValue
        } else {
            firestoreValue
        }

        LaunchedEffect(firestoreValue) {
            if (pendingToggle) {
                isSavingVisibility = false
                pendingToggle = false
            }
        }

        SettingsSwitchItem(
            icon = Icons.Outlined.Lock,
            title = stringResource(com.eventos.banana.R.string.settings_show_profile_suggestions),
            subtitle = stringResource(com.eventos.banana.R.string.settings_show_profile_suggestions_desc),
            checked = isProfileVisible,
            enabled = !isSavingVisibility,
            onCheckedChange = { visible ->
                isSavingVisibility = true
                pendingToggle = true
                onUpdateProfileVisibility(visible)
            }
        )
    }
}
