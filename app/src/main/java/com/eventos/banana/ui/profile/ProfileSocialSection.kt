package com.eventos.banana.ui.profile

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.AssistChip
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.eventos.banana.R
import com.eventos.banana.domain.model.EventType
import com.eventos.banana.domain.model.UserProfile
import com.eventos.banana.ui.components.BananaButton
import com.eventos.banana.ui.components.BananaCard
import com.eventos.banana.ui.util.localizedName
import com.eventos.banana.ui.util.localizedSubcategories

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileSocialSection(
    profile: UserProfile,
    onSave: (aboutMe: String, interests: List<String>) -> Unit,
    modifier: Modifier = Modifier
) {
    BananaCard(modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringResource(R.string.profile_social_title), style = MaterialTheme.typography.titleMedium)

            var aboutMe by remember(profile.aboutMe) { mutableStateOf(profile.aboutMe) }
            OutlinedTextField(
                value = aboutMe,
                onValueChange = { aboutMe = it },
                label = { Text(stringResource(R.string.profile_about_me)) },
                modifier = Modifier.fillMaxWidth(),
                minLines = 3
            )

            Text(stringResource(R.string.profile_interests), style = MaterialTheme.typography.bodyMedium)
            var newInterest by remember { mutableStateOf("") }
            var interests by remember(profile.interests) { mutableStateOf(profile.interests) }

            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = newInterest,
                    onValueChange = { newInterest = it },
                    label = { Text(stringResource(R.string.profile_new_interest)) },
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = {
                    val trimmed = newInterest.trim()
                    if (trimmed.isNotBlank() && !interests.contains(trimmed)) {
                        interests = interests + trimmed
                        newInterest = ""
                    }
                }) {
                    Icon(Icons.Default.Add, null)
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                interests.forEach { interest ->
                    AssistChip(
                        modifier = Modifier.defaultMinSize(minWidth = 120.dp).height(48.dp),
                        onClick = {},
                        label = { Text(interest) },
                        trailingIcon = {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Remove",
                                modifier = Modifier.size(16.dp).clickable { interests = interests - interest }
                            )
                        }
                    )
                }
            }

            Text(
                stringResource(R.string.profile_suggestions),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold
            )

            EventType.entries.forEach { type ->
                if (type != EventType.OTRO) {
                    var expanded by remember { mutableStateOf(false) }

                    Column(modifier = Modifier.fillMaxWidth().animateContentSize()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { expanded = !expanded }
                                .padding(vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "${type.emoji} ${type.localizedName()}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Icon(
                                if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }

                        AnimatedVisibility(visible = expanded) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
                            ) {
                                val localizedSubs = type.localizedSubcategories()
                                val originalSubs = type.subcategories
                                localizedSubs.forEachIndexed { index, localizedSub ->
                                    val originalKey = originalSubs[index]
                                    val isSelected = interests.contains(originalKey)
                                    FilterChip(
                                        modifier = Modifier.defaultMinSize(minWidth = 120.dp).height(48.dp),
                                        selected = isSelected,
                                        onClick = {
                                            interests = if (isSelected) {
                                                interests - originalKey
                                            } else {
                                                interests + originalKey
                                            }
                                        },
                                        label = { Text(localizedSub) },
                                        leadingIcon = if (isSelected) {
                                            { Icon(Icons.Default.Check, null, Modifier.size(16.dp)) }
                                        } else null
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            BananaButton(
                onClick = { onSave(aboutMe, interests) },
                text = stringResource(R.string.profile_update_social),
                enabled = aboutMe != profile.aboutMe || interests != profile.interests,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
