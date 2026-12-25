package com.eventos.banana.navigation

import androidx.navigation.NavController
import com.eventos.banana.domain.model.SessionState

class Navigator(private val navController: NavController) {

    private fun currentRoute(): String? =
        navController.currentBackStackEntry?.destination?.route

    private fun isSameDestination(currentPattern: String?, targetRoute: String): Boolean {
        if (currentPattern == null) return false
        if (currentPattern == targetRoute) return true
        // Compara el segmento base (p. ej. "event_detail") cuando el destino actual usa patrón con "{...}"
        val currentBase = currentPattern.substringBefore("?").substringBefore("/")
        val targetBase = targetRoute.substringBefore("?").substringBefore("/")
        return currentPattern.contains("{") && currentBase == targetBase
    }

    private fun navigateIfChanged(targetRoute: String) {
        if (!isSameDestination(currentRoute(), targetRoute)) {
            navController.navigate(targetRoute) {
                popUpTo(0) { inclusive = true }
            }
        }
    }

    fun handleSessionRedirection(
        sessionState: SessionState,
        isVerificationChecked: Boolean,
        isEmailVerified: Boolean,
        hasSeenOnboarding: Boolean,
        startDestination: String
    ) {
        when (sessionState) {
            SessionState.LOADING -> return

            SessionState.NOT_AUTHENTICATED -> {
                if (currentRoute() != Screen.Login.route) {
                    navController.navigate(Screen.Login.route) {
                        popUpTo(0) { inclusive = true }
                    }
                }
            }

            SessionState.AUTHENTICATED -> {
                if (!isVerificationChecked) return

                if (!isEmailVerified) {
                    navigateIfChanged(Screen.Verification.route)
                } else if (!hasSeenOnboarding) {
                    navigateIfChanged(Screen.Onboarding.route)
                } else {
                    val isDeepLink = startDestination != Screen.Splash.route &&
                        startDestination != Screen.Home.route

                    if (isDeepLink) {
                        // Preservar Home en el backstack al abrir un deep link/notificación
                        if (currentRoute() == Screen.Splash.route) {
                            navController.navigate(Screen.Home.route) {
                                popUpTo(0) { inclusive = true }
                            }
                            navController.navigate(startDestination) {
                                launchSingleTop = true
                            }
                        } else if (!isSameDestination(currentRoute(), startDestination)) {
                            navController.navigate(startDestination) {
                                launchSingleTop = true
                            }
                        }
                    } else if (currentRoute() == Screen.Splash.route ||
                        currentRoute() == Screen.Login.route ||
                        currentRoute() == Screen.Verification.route ||
                        currentRoute() == Screen.Onboarding.route
                    ) {
                        navigateIfChanged(Screen.Home.route)
                    }
                }
            }
        }
    }
}
