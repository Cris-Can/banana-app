package com.eventos.banana.ui.admin

import android.content.Context
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.eventos.banana.core.logging.AppLogger
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Calendar
import java.util.Locale

@Composable
fun DateTimePickerField(
    label: String,
    placeholder: String = "No definida",
    timestampMs: String,
    onTimestampChange: (String) -> Unit,
    context: Context,
    modifier: Modifier = Modifier
) {
    val displayDate = timestampMs.toLongOrNull()?.let { ts ->
        try {
            DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm", Locale("es", "CL"))
                .format(Instant.ofEpochMilli(ts).atZone(ZoneId.systemDefault()).toLocalDateTime())
        } catch (e: Exception) {
            AppLogger.w(e, "Failed to format date for field: $label")
            null
        }
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
    ) {
        OutlinedTextField(
            value = displayDate ?: placeholder,
            onValueChange = {},
            label = { Text(label) },
            modifier = Modifier.weight(1f),
            readOnly = true,
            singleLine = true,
            enabled = false
        )
        FilledIconButton(onClick = {
            val now = Calendar.getInstance()
            timestampMs.toLongOrNull()?.let { now.timeInMillis = it }
            DatePickerDialog(
                context,
                { _, year, month, dayOfMonth ->
                    val cal = Calendar.getInstance().apply {
                        set(Calendar.YEAR, year)
                        set(Calendar.MONTH, month)
                        set(Calendar.DAY_OF_MONTH, dayOfMonth)
                        set(Calendar.HOUR_OF_DAY, 0)
                        set(Calendar.MINUTE, 0)
                        set(Calendar.SECOND, 0)
                        set(Calendar.MILLISECOND, 0)
                    }
                    TimePickerDialog(
                        context,
                        { _, hourOfDay, minute ->
                            cal.set(Calendar.HOUR_OF_DAY, hourOfDay)
                            cal.set(Calendar.MINUTE, minute)
                            onTimestampChange(cal.timeInMillis.toString())
                        },
                        now.get(Calendar.HOUR_OF_DAY),
                        now.get(Calendar.MINUTE),
                        true
                    ).show()
                },
                now.get(Calendar.YEAR),
                now.get(Calendar.MONTH),
                now.get(Calendar.DAY_OF_MONTH)
            ).show()
        }) {
            Text("📅", style = MaterialTheme.typography.titleMedium)
        }
    }
}
