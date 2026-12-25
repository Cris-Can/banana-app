package com.eventos.banana.ui.auth
import androidx.lifecycle.compose.collectAsStateWithLifecycle

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.eventos.banana.ui.components.Visibility
import com.eventos.banana.ui.components.VisibilityOff
import kotlinx.coroutines.launch

/**
 * ResetPasswordScreen
 *
 * Invocada vía deep link: https://bananaapp-aa46e.web.app/reset-password?oobCode=XYZ
 * El oobCode es extraído por la ruta de navegación y pasado como parámetro.
 *
 * Flujo:
 *   1. Usuario ingresa nueva contraseña + confirmación
 *   2. Validación inline (8+ chars, 1 mayúscula, 1 número)
 *   3. SessionViewModel.confirmPasswordReset(oobCode, newPassword)
 *   4. Snackbar éxito → navega a Login
 *   5. Snackbar error si oobCode expirado/inválido
 */
@Composable
fun ResetPasswordScreen(
    oobCode: String,
    sessionViewModel: SessionViewModel,
    onNavigateToLogin: () -> Unit
) {
    val confirmResetState by sessionViewModel.confirmResetState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    var newPassword by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var showNewPassword by remember { mutableStateOf(false) }
    var showConfirmPassword by remember { mutableStateOf(false) }

    // Inline validation errors
    var newPasswordError by remember { mutableStateOf<String?>(null) }
    var confirmPasswordError by remember { mutableStateOf<String?>(null) }

    val isLoading = confirmResetState == "LOADING"

    // React to state changes from ViewModel
    LaunchedEffect(confirmResetState) {
        when {
            confirmResetState == "SUCCESS" -> {
                snackbarHostState.showSnackbar("✅ Contraseña actualizada. Ya puedes iniciar sesión.")
                sessionViewModel.clearConfirmResetState()
                onNavigateToLogin()
            }
            confirmResetState != null && confirmResetState != "LOADING" -> {
                snackbarHostState.showSnackbar("❌ $confirmResetState")
                sessionViewModel.clearConfirmResetState()
            }
        }
    }

    // Clean up state on leave
    DisposableEffect(Unit) {
        onDispose { sessionViewModel.clearConfirmResetState() }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = Icons.Default.Lock,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .size(56.dp)
                    .padding(bottom = 8.dp)
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "Nueva contraseña",
                style = MaterialTheme.typography.titleLarge
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "Elige una contraseña segura para tu cuenta.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(32.dp))

            // ---- Nueva contraseña ----
            OutlinedTextField(
                value = newPassword,
                onValueChange = {
                    newPassword = it
                    newPasswordError = validatePassword(it)
                },
                label = { Text("Nueva contraseña") },
                singleLine = true,
                isError = newPasswordError != null,
                supportingText = {
                    AnimatedVisibility(
                        visible = newPasswordError != null,
                        enter = fadeIn(),
                        exit = fadeOut()
                    ) {
                        Text(
                            text = newPasswordError ?: "",
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                },
                visualTransformation = if (showNewPassword) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    IconButton(onClick = { showNewPassword = !showNewPassword }) {
                        Icon(
                            imageVector = if (showNewPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                            contentDescription = if (showNewPassword) "Ocultar contraseña" else "Mostrar contraseña"
                        )
                    }
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(12.dp))

            // ---- Confirmar contraseña ----
            OutlinedTextField(
                value = confirmPassword,
                onValueChange = {
                    confirmPassword = it
                    confirmPasswordError = if (it != newPassword) "Las contraseñas no coinciden" else null
                },
                label = { Text("Confirmar contraseña") },
                singleLine = true,
                isError = confirmPasswordError != null,
                supportingText = {
                    AnimatedVisibility(
                        visible = confirmPasswordError != null,
                        enter = fadeIn(),
                        exit = fadeOut()
                    ) {
                        Text(
                            text = confirmPasswordError ?: "",
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                },
                visualTransformation = if (showConfirmPassword) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    IconButton(onClick = { showConfirmPassword = !showConfirmPassword }) {
                        Icon(
                            imageVector = if (showConfirmPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                            contentDescription = if (showConfirmPassword) "Ocultar contraseña" else "Mostrar contraseña"
                        )
                    }
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(32.dp))

            // ---- Botón principal ----
            Button(
                onClick = {
                    val pwdError = validatePassword(newPassword)
                    val cfmError = if (confirmPassword != newPassword) "Las contraseñas no coinciden" else null

                    newPasswordError = pwdError
                    confirmPasswordError = cfmError

                    if (pwdError == null && cfmError == null) {
                        if (oobCode.isBlank()) {
                            coroutineScope.launch {
                                snackbarHostState.showSnackbar("❌ Enlace inválido. Solicita uno nuevo.")
                            }
                        } else {
                            sessionViewModel.confirmPasswordReset(oobCode, newPassword)
                        }
                    }
                },
                enabled = !isLoading,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(24.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                } else {
                    Text("Actualizar contraseña", style = MaterialTheme.typography.labelLarge)
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            TextButton(onClick = onNavigateToLogin) {
                Text("Volver al inicio de sesión")
            }
        }
    }
}

private fun validatePassword(password: String): String? =
    com.eventos.banana.util.AppConstants.validatePassword(password)
