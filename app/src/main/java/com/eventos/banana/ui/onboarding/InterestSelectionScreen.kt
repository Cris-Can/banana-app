package com.eventos.banana.ui.onboarding

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.eventos.banana.R
import com.eventos.banana.domain.model.EventType
import com.eventos.banana.ui.auth.SessionViewModel
import com.eventos.banana.ui.components.BananaButton

@Composable
fun InterestSelectionScreen(
    sessionViewModel: SessionViewModel,
    onFinished: () -> Unit
) {
    var selectedTypes by remember { mutableStateOf(setOf<EventType>()) }
    var isSaving by remember { mutableStateOf(false) }

    val allTypes = remember { EventType.entries.filter { it != EventType.OTRO } }
    val minSelection = 5

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(32.dp))

            Text(
                text = stringResource(R.string.interest_title),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onBackground
            )

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = stringResource(R.string.interest_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp)
            )

            Spacer(modifier = Modifier.height(24.dp))

            Text(
                text = "${selectedTypes.size}/$minSelection",
                style = MaterialTheme.typography.titleSmall,
                color = if (selectedTypes.size >= minSelection) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (selectedTypes.size < minSelection) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.interest_min_error, minSelection),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    textAlign = TextAlign.Center
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(allTypes) { type ->
                    val isSelected = type in selectedTypes
                    ElevatedCard(
                        onClick = {
                            selectedTypes = if (isSelected) {
                                selectedTypes - type
                            } else {
                                selectedTypes + type
                            }
                        },
                        colors = CardDefaults.elevatedCardColors(
                            containerColor = if (isSelected) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                            }
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = type.emoji,
                                style = MaterialTheme.typography.headlineSmall
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = type.displayName,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                textAlign = TextAlign.Center,
                                color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            BananaButton(
                onClick = {
                    isSaving = true
                    sessionViewModel.saveInterests(
                        selectedEventTypes = selectedTypes.map { it.name },
                        onSuccess = onFinished,
                        onError = { isSaving = false }
                    )
                },
                enabled = selectedTypes.size >= minSelection && !isSaving,
                isLoading = isSaving,
                text = stringResource(R.string.interest_continue)
            )

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}
