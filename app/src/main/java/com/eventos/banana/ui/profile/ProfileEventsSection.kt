package com.eventos.banana.ui.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.eventos.banana.R
import com.eventos.banana.domain.model.Event
import com.eventos.banana.ui.components.BananaCard
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun ProfileEventsSection(
    historyEvents: List<Event>,
    savedEvents: List<Event>,
    savedEventIds: List<String>,
    onEventClick: (String) -> Unit,
    onToggleSaveEvent: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    BananaCard(modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Column {
            Text(stringResource(R.string.profile_my_events), style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))

            var selectedEventTab by remember { mutableIntStateOf(0) }
            TabRow(selectedTabIndex = selectedEventTab) {
                Tab(
                    selected = selectedEventTab == 0,
                    onClick = { selectedEventTab = 0 },
                    text = { Text(stringResource(R.string.profile_tab_history)) }
                )
                Tab(
                    selected = selectedEventTab == 1,
                    onClick = { selectedEventTab = 1 },
                    text = { Text(stringResource(R.string.profile_tab_saved)) }
                )
            }

            Spacer(Modifier.height(16.dp))

            val eventsToShow = if (selectedEventTab == 0) historyEvents else savedEvents

            if (eventsToShow.isEmpty()) {
                Text(
                    text = if (selectedEventTab == 0) {
                        stringResource(R.string.profile_no_history)
                    } else {
                        stringResource(R.string.profile_no_saved)
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(8.dp)
                )
            } else {
                val formatter = remember {
                    DateTimeFormatter.ofPattern("dd MMM", Locale.forLanguageTag("es"))
                }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    eventsToShow.forEach { event ->
                        BananaCard(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth(),
                            onClick = { onEventClick(event.id) },
                            contentPadding = 12.dp
                        ) {
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        event.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        formatter.format(
                                            Instant.ofEpochMilli(event.startAt)
                                                .atZone(ZoneId.systemDefault())
                                                .toLocalDate()
                                        ),
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }

                                val isSaved = savedEventIds.contains(event.id)
                                IconButton(onClick = { onToggleSaveEvent(event.id) }) {
                                    Icon(
                                        imageVector = if (isSaved) Icons.Filled.Star else Icons.Filled.Add,
                                        contentDescription = "Guardar",
                                        tint = if (isSaved) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
