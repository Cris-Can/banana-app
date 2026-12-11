package com.eventos.banana.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Create
import androidx.compose.material.icons.outlined.Face
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.eventos.banana.domain.model.UserProfile

@Composable
fun SettingsAccountSection(
    userProfile: UserProfile?,
    onNavigateToIcons: () -> Unit,
    onNavigateToGold: () -> Unit,
    onUpdateTheme: (String) -> Unit,
    onThemeChanged: (String) -> Unit
) {
    SettingsSection(title = stringResource(com.eventos.banana.R.string.settings_account_personalization)) {
        SettingsItem(
            icon = Icons.Outlined.Create, // App Icon
            title = stringResource(com.eventos.banana.R.string.settings_app_icon),
            subtitle = stringResource(com.eventos.banana.R.string.settings_app_icon_desc),
            onClick = {
                if (userProfile?.isGold == true) {
                    onNavigateToIcons()
                } else {
                    onNavigateToGold()
                }
            }
        )

        // Theme Selector embedded
        Column(Modifier.padding(vertical = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 8.dp)) {
                Icon(Icons.Outlined.Face, null, modifier = Modifier.size(24.dp), tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(16.dp))
                Text(stringResource(com.eventos.banana.R.string.settings_theme_title), style = MaterialTheme.typography.bodyLarge)
            }

            var localThemeChip by remember { mutableStateOf(userProfile?.appTheme) }
            LaunchedEffect(userProfile?.appTheme) {
                localThemeChip = userProfile?.appTheme
            }

            Row(Modifier.fillMaxWidth().padding(start = 40.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                 val currentTheme = localThemeChip ?: userProfile?.appTheme ?: "SUNSET"
                 val themes = listOf(
                    Triple("SUNSET", "Sunset", Color(0xFFFFE680)),
                    Triple("DARK", "Dark", Color(0xFF000000)),
                    Triple("LIGHT", "Light", Color(0xFFEEEEEE))
                 )

                 themes.forEach { (code, label, color) ->
                     FilterChip(
                         selected = currentTheme == code,
                         onClick = { 
                             localThemeChip = code
                             onUpdateTheme(code)
                             onThemeChanged(code)
                         },
                         label = { Text(label) },
                         leadingIcon = {
                             Box(
                                 modifier = Modifier.size(12.dp).background(color, CircleShape)
                             )
                         }
                     )
                 }
            }
        }
    }
}
