package com.eventos.banana.ui.settings

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp

@Composable
fun ChangePasswordDialog(
    onDismiss: () -> Unit,
    onChangePassword: (String, String, (Boolean, String?) -> Unit) -> Unit
) {
    var currentPassword by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var isSaving by remember { mutableStateOf(false) }
    var resultMessage by remember { mutableStateOf<String?>(null) }
    var isSuccess by remember { mutableStateOf(false) }
    var passwordError by remember { mutableStateOf<String?>(null) }
    val passwordShortMsg = stringResource(com.eventos.banana.R.string.auth_password_error_short)
    val passwordUpperMsg = stringResource(com.eventos.banana.R.string.auth_password_error_upper)
    val passwordDigitMsg = stringResource(com.eventos.banana.R.string.auth_password_error_digit)
    val completeFieldsMsg = stringResource(com.eventos.banana.R.string.settings_complete_fields)
    val passwordsMismatchMsg = stringResource(com.eventos.banana.R.string.settings_passwords_mismatch)
    val unknownErrorMsg = stringResource(com.eventos.banana.R.string.settings_unknown_error)

    fun validatePassword(pass: String): String? {
        if (pass.length < 8) return passwordShortMsg
        if (!pass.any { it.isUpperCase() }) return passwordUpperMsg
        if (!pass.any { it.isDigit() }) return passwordDigitMsg
        return null
    }

    AlertDialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        title = { Text(stringResource(com.eventos.banana.R.string.settings_change_password)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (isSuccess) {
                    Text(
                        resultMessage ?: stringResource(com.eventos.banana.R.string.settings_password_updated),
                        color = MaterialTheme.colorScheme.primary
                    )
                } else {
                    OutlinedTextField(
                        value = currentPassword,
                        onValueChange = { currentPassword = it; resultMessage = null },
                        label = { Text(stringResource(com.eventos.banana.R.string.settings_current_password)) },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        enabled = !isSaving,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = newPassword,
                        onValueChange = {
                            newPassword = it
                            passwordError = validatePassword(it)
                            resultMessage = null
                        },
                        label = { Text(stringResource(com.eventos.banana.R.string.settings_new_password)) },
                        singleLine = true,
                        isError = passwordError != null,
                        supportingText = {
                            passwordError?.let { Text(it) }
                                ?: Text(stringResource(com.eventos.banana.R.string.auth_password_requirements))
                        },
                        visualTransformation = PasswordVisualTransformation(),
                        enabled = !isSaving,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = confirmPassword,
                        onValueChange = { confirmPassword = it; resultMessage = null },
                        label = { Text(stringResource(com.eventos.banana.R.string.settings_confirm_password)) },
                        singleLine = true,
                        isError = confirmPassword.isNotEmpty() && confirmPassword != newPassword,
                        supportingText = {
                            if (confirmPassword.isNotEmpty() && confirmPassword != newPassword) {
                                Text(stringResource(com.eventos.banana.R.string.settings_passwords_mismatch))
                            }
                        },
                        visualTransformation = PasswordVisualTransformation(),
                        enabled = !isSaving,
                        modifier = Modifier.fillMaxWidth()
                    )
                    resultMessage?.let {
                        Text(
                            text = it,
                            color = if (it.startsWith("✅")) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        },
        confirmButton = {
            if (isSuccess) {
                TextButton(onClick = onDismiss) {
                    Text(stringResource(com.eventos.banana.R.string.common_close))
                }
            } else {
                Button(
                    onClick = {
                        if (currentPassword.isBlank() || newPassword.isBlank() || confirmPassword.isBlank()) {
                            resultMessage = completeFieldsMsg
                            return@Button
                        }
                        val validationError = validatePassword(newPassword)
                        if (validationError != null) {
                            passwordError = validationError
                            return@Button
                        }
                        if (newPassword != confirmPassword) {
                            resultMessage = passwordsMismatchMsg
                            return@Button
                        }
                        isSaving = true
                        resultMessage = null
                        onChangePassword(currentPassword, newPassword) { success, msg ->
                            isSaving = false
                            if (success) {
                                isSuccess = true
                                resultMessage = msg
                            } else {
                                resultMessage = msg ?: unknownErrorMsg
                            }
                        }
                    },
                    enabled = !isSaving
                ) {
                    if (isSaving) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Spacer(Modifier.width(8.dp))
                    }
                    Text(if (isSaving) stringResource(com.eventos.banana.R.string.settings_saving) else stringResource(com.eventos.banana.R.string.common_save))
                }
            }
        },
        dismissButton = {
            if (!isSuccess && !isSaving) {
                TextButton(onClick = onDismiss) {
                    Text(stringResource(com.eventos.banana.R.string.common_cancel))
                }
            }
        }
    )
}
