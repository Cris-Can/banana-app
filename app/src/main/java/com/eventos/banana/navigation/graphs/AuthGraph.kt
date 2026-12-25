package com.eventos.banana.navigation.graphs
import androidx.lifecycle.compose.collectAsStateWithLifecycle

import android.content.SharedPreferences
import androidx.compose.runtime.*
import androidx.navigation.*
import androidx.navigation.compose.*
import androidx.compose.animation.*
import com.eventos.banana.ui.auth.SessionViewModel
import com.eventos.banana.ui.auth.ResetPasswordScreen
import com.eventos.banana.ui.splash.SplashScreen
import com.eventos.banana.ui.login.LoginScreen
import com.eventos.banana.ui.login.EmailVerificationScreen
import com.eventos.banana.navigation.Screen
import com.eventos.banana.ui.onboarding.InterestSelectionScreen
import androidx.fragment.app.FragmentActivity
import kotlinx.coroutines.launch

fun NavGraphBuilder.authGraph(
    navController: NavController,
    sessionViewModel: SessionViewModel,
    sharedPreferences: SharedPreferences,
    hasSeenOnboarding: MutableState<Boolean>
) {
    composable(Screen.Splash.route) {
        SplashScreen()
    }

    composable(Screen.Onboarding.route) {
        com.eventos.banana.ui.onboarding.OnboardingScreen(
            onFinish = {
                sharedPreferences.edit().putBoolean("onboarding_seen_v2", true).apply()
                hasSeenOnboarding.value = true
                navController.navigate(Screen.InterestSelection.route) {
                    popUpTo("onboarding") { inclusive = true }
                }
            }
        )
    }

    composable(Screen.InterestSelection.route) {
        com.eventos.banana.ui.onboarding.InterestSelectionScreen(
            sessionViewModel = sessionViewModel,
            onFinished = {
                navController.navigate(Screen.Home.route) {
                    popUpTo("interest_selection") { inclusive = true }
                }
            }
        )
    }

    composable(
        route = Screen.Login.route,
        enterTransition = { slideInHorizontally(initialOffsetX = { it }) },
        exitTransition = { slideOutHorizontally(targetOffsetX = { -it }) },
        popEnterTransition = { slideInHorizontally(initialOffsetX = { -it }) },
        popExitTransition = { slideOutHorizontally(targetOffsetX = { it }) }
    ) {
        val loginUiState by sessionViewModel.loginUiState.collectAsStateWithLifecycle()
        val registerUiState by sessionViewModel.registerUiState.collectAsStateWithLifecycle()
        val hasBiometric by sessionViewModel.hasBiometricCredentials.collectAsStateWithLifecycle()
        val context = androidx.compose.ui.platform.LocalContext.current
        var pendingEnableBiometric by remember { mutableStateOf(false) }
        
        LoginScreen(
            loginUiState = loginUiState,
            registerUiState = registerUiState,
            onLogin = { email, password ->
                sessionViewModel.login(email, password)
                if (pendingEnableBiometric) {
                    sessionViewModel.enableBiometricLogin(email)
                    pendingEnableBiometric = false
                }
            },
            onRegister = { email, pass, nick, birth, com, reg, country, lat, lng, invitationCode, photoUri ->
                sessionViewModel.register(email, pass, nick, birth, com, reg, country, lat, lng, invitationCode, photoUri)
            },
            onForgotPassword = sessionViewModel::resetPassword,
            hasBiometricCredentials = hasBiometric,
            onBiometricLogin = {
                // Launch biometric prompt then auto-login
                val activity = context as? androidx.fragment.app.FragmentActivity
                if (activity != null) {
                    val helper = com.eventos.banana.util.BiometricHelper(
                        activity = activity,
                        onAuthSuccess = {
                            sessionViewModel.loginWithBiometrics()
                        },
                        onAuthError = { error ->
                            // Error handled by ViewModel state
                        }
                    )
                    if (helper.canAuthenticate()) {
                        helper.authenticate()
                    }
                }
            },
            onEnableBiometric = {
                pendingEnableBiometric = true
            }
        )
    }

    composable(Screen.Verification.route) {
        EmailVerificationScreen(
            sessionViewModel = sessionViewModel,
            onVerified = {
                navController.navigate(Screen.Home.route) {
                    popUpTo("verification") { inclusive = true }
                }
            },
            onLogout = {
                sessionViewModel.logout()
                navController.navigate(Screen.Login.route) {
                    popUpTo(0) { inclusive = true }
                }
            }
        )
    }

    // ---- Password Reset (deep link) ----
    composable(
        route = Screen.ResetPassword.routePattern,
        arguments = listOf(
            navArgument("oobCode") {
                type = NavType.StringType
                nullable = true
                defaultValue = null
            }
        ),
        deepLinks = listOf(
            navDeepLink {
                uriPattern = "https://bananaapp-aa46e.web.app/reset-password?oobCode={oobCode}"
            }
        )
    ) { backStackEntry ->
        val oobCode = backStackEntry.arguments?.getString("oobCode") ?: ""
        ResetPasswordScreen(
            oobCode = oobCode,
            sessionViewModel = sessionViewModel,
            onNavigateToLogin = {
                navController.navigate(Screen.Login.route) {
                    popUpTo(0) { inclusive = true }
                }
            }
        )
    }
}
