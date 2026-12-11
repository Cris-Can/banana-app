package com.eventos.banana.ui.settings

import android.content.SharedPreferences
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.eventos.banana.domain.model.UserProfile

@Composable
fun SettingsNotificationsSection(
    userProfile: UserProfile?,
    prefs: SharedPreferences,
    onUpdateNotifyWall: (Boolean) -> Unit,
    onUpdateNotificationRetention: (Int) -> Unit
) {
    var notifyWall by remember { mutableStateOf(prefs.getBoolean("pref_notify_wall", true)) }

    fun savePref(key: String, value: Boolean) {
        prefs.edit().putBoolean(key, value).apply()
    }

    SettingsSection(title = stringResource(com.eventos.banana.R.string.settings_notifications_title)) {
        SettingsSwitchItem(
            icon = Icons.Outlined.Notifications,
            title = stringResource(com.eventos.banana.R.string.settings_wall_posts),
            subtitle = stringResource(com.eventos.banana.R.string.settings_wall_posts_desc),
            checked = notifyWall,
            onCheckedChange = {
                notifyWall = it
                savePref("pref_notify_wall", it)
                onUpdateNotifyWall(it)
            }
        )

        //  Push Connectivity Indicator
        val hasFcmToken = !userProfile?.fcmToken.isNullOrBlank()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .background(
                        color = if (hasFcmToken) Color(0xFF4CAF50) 
                                else Color(0xFFF44336),
                        shape = CircleShape
                    )
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = if (hasFcmToken) stringResource(com.eventos.banana.R.string.settings_push_active) else stringResource(com.eventos.banana.R.string.settings_push_disconnected),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Ñ RETENCIÓN (auto-delete)
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f), modifier = Modifier.padding(horizontal = 16.dp))
        Spacer(Modifier.height(8.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(start = 16.dp, bottom = 4.dp)
        ) {
            Icon(Icons.Outlined.Delete, null, modifier = Modifier.size(24.dp), tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(16.dp))
            Text(stringResource(com.eventos.banana.R.string.settings_retention_title), style = MaterialTheme.typography.bodyLarge)
        }
        Text(
            stringResource(com.eventos.banana.R.string.settings_retention_desc),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 56.dp, bottom = 8.dp)
        )
        val currentDays = userProfile?.notificationRetentionDays ?: 3
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            listOf(1, 3, 7).forEach { days ->
                FilterChip(
                    selected = currentDays == days,
                    onClick = { onUpdateNotificationRetention(days) },
                    label = { Text(stringResource(com.eventos.banana.R.string.settings_retention_days, days)) }
                )
            }
        }
    }
}
