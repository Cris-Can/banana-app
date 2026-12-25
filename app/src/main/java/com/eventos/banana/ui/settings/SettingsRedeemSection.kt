package com.eventos.banana.ui.settings
import androidx.lifecycle.compose.collectAsStateWithLifecycle

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.compose.animation.*

@Composable
fun SettingsRedeemSection(
    viewModel: SettingsRedeemViewModel = hiltViewModel()
) {
    var redeemCode by remember { mutableStateOf("") }
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    SettingsSection(title = stringResource(com.eventos.banana.R.string.settings_invite_code)) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                stringResource(com.eventos.banana.R.string.settings_invite_code_question),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            OutlinedTextField(
                value = redeemCode,
                onValueChange = {
                    redeemCode = it.uppercase().trim()
                    viewModel.resetResult()
                },
                label = { Text(stringResource(com.eventos.banana.R.string.settings_invite_code)) },
                placeholder = { Text(stringResource(com.eventos.banana.R.string.settings_invite_code_placeholder)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                enabled = !uiState.isRedeeming,
                shape = RoundedCornerShape(12.dp)
            )

            AnimatedVisibility(
                visible = uiState.result != null,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                Text(
                    text = uiState.result ?: "",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (uiState.isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                )
            }

            Button(
                onClick = {
                    viewModel.redeemCode(
                        code = redeemCode,
                        successMessage = "Código canjeado exitosamente",
                        errorMessage = "Código inválido",
                        connectionErrorMessage = "Error de conexión"
                    )
                    redeemCode = ""
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = redeemCode.isNotBlank() && !uiState.isRedeeming,
                shape = RoundedCornerShape(12.dp)
            ) {
                if (uiState.isRedeeming) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(com.eventos.banana.R.string.settings_verifying))
                } else {
                    Text(stringResource(com.eventos.banana.R.string.settings_redeem_code))
                }
            }
        }
    }
}
