package com.eventos.banana.ui.settings

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.eventos.banana.domain.model.EventType
import com.eventos.banana.domain.model.UserProfile
import com.eventos.banana.ui.util.localizedName

@Composable
fun SettingsInterestSection(
    userProfile: UserProfile?,
    onToggleCategorySubscription: (String, Boolean) -> Unit
) {
    SettingsSection(title = stringResource(com.eventos.banana.R.string.settings_interest_categories)) {
        EventType.values().forEach { type ->
            val topicName = "events_${type.name}"
            val isSubscribed = userProfile?.subscribedCategories?.contains(topicName) == true
            SettingsSwitchItem(
                icon = Icons.Outlined.FavoriteBorder,
                title = "${type.emoji} ${type.localizedName()}",
                subtitle = null,
                checked = isSubscribed,
                onCheckedChange = { isEnabled ->
                    onToggleCategorySubscription(topicName, isEnabled)
                }
            )
        }
    }
}
