package com.eventos.banana.ui.event
import androidx.lifecycle.compose.collectAsStateWithLifecycle

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.eventos.banana.domain.model.EventType
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditEventScreen(
    viewModel: EditEventViewModel,
    onBack: () -> Unit,
    onSaved: () -> Unit
) {
    val formState by viewModel.formState.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.action.collect { action ->
            when (action) {
                is EditEventAction.Saved -> onSaved()
                is EditEventAction.Error -> snackbarHostState.showSnackbar(action.message)
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Editar evento") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
                    }
                },
                actions = {
                    if (!formState.isLoading) {
                        Button(
                            onClick = { viewModel.save() },
                            enabled = formState.isValid && !formState.isSaving
                        ) {
                            if (formState.isSaving) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            } else {
                                Text("Guardar")
                            }
                        }
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        if (formState.isLoading) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(16.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                OutlinedTextField(
                    value = formState.title,
                    onValueChange = viewModel::updateTitle,
                    label = { Text("T\u00edtulo") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = formState.description,
                    onValueChange = viewModel::updateDescription,
                    label = { Text("Descripci\u00f3n") },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 120.dp),
                    maxLines = 10
                )

                EventTypeSelector(
                    selected = formState.eventType,
                    onSelected = viewModel::updateEventType
                )

                OutlinedTextField(
                    value = formState.maxParticipants,
                    onValueChange = viewModel::updateMaxParticipants,
                    label = { Text("M\u00e1ximo participantes") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DateButton(
                        label = "Inicio",
                        date = formState.startAt,
                        onDateSelected = { viewModel.updateStartAt(it) },
                        modifier = Modifier.weight(1f)
                    )
                    DateButton(
                        label = "Fin",
                        date = formState.endAt,
                        onDateSelected = { viewModel.updateEndAt(it) },
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Evento p\u00fablico", modifier = Modifier.weight(1f))
                    Switch(
                        checked = formState.isPublic,
                        onCheckedChange = viewModel::updateIsPublic
                    )
                }

                val error = formState.error
                if (error != null) {
                    Text(
                        text = error,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EventTypeSelector(
    selected: EventType,
    onSelected: (EventType) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = it }
    ) {
        OutlinedTextField(
            value = selected.name,
            onValueChange = {},
            readOnly = true,
            label = { Text("Tipo de evento") },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier.menuAnchor().fillMaxWidth()
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            EventType.entries.forEach { type ->
                DropdownMenuItem(
                    text = { Text(type.name) },
                    onClick = {
                        onSelected(type)
                        expanded = false
                    }
                )
            }
        }
    }
}

@Composable
private fun DateButton(
    label: String,
    date: Long?,
    onDateSelected: (Long?) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val formatter = remember { DateTimeFormatter.ofPattern("d MMM yyyy HH:mm", Locale.forLanguageTag("es-ES")) }

    OutlinedCard(modifier = modifier) {
        TextButton(
            onClick = {
                val cal = Calendar.getInstance()
                if (date != null) cal.timeInMillis = date
                DatePickerDialog(
                    context,
                    { _, year, month, day ->
                        TimePickerDialog(
                            context,
                            { _, hour, minute ->
                                val result = Calendar.getInstance().apply {
                                    set(Calendar.YEAR, year)
                                    set(Calendar.MONTH, month)
                                    set(Calendar.DAY_OF_MONTH, day)
                                    set(Calendar.HOUR_OF_DAY, hour)
                                    set(Calendar.MINUTE, minute)
                                    set(Calendar.SECOND, 0)
                                    set(Calendar.MILLISECOND, 0)
                                }.timeInMillis
                                onDateSelected(result)
                            },
                            cal.get(Calendar.HOUR_OF_DAY),
                            cal.get(Calendar.MINUTE),
                            true
                        ).show()
                    },
                    cal.get(Calendar.YEAR),
                    cal.get(Calendar.MONTH),
                    cal.get(Calendar.DAY_OF_MONTH)
                ).show()
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Column {
                Text(label, style = MaterialTheme.typography.labelSmall)
                Text(
                    text = if (date != null) formatter.format(
                        Instant.ofEpochMilli(date).atZone(ZoneId.systemDefault()).toLocalDateTime()
                    ) else "Seleccionar",
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
    }
}
