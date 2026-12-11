package com.eventos.banana.navigation

import androidx.navigation.NavController
import com.eventos.banana.domain.model.SessionState

class Navigator(private val navController: NavController) {

    private fun currentRoute(): String? =
        navController.currentBackStackEntry?.destination?.route

    private fun navigateIfChanged(targetRoute: String) {
        if (currentRoute() != targetRoute) {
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
                } else {
                    if (!hasSeenOnboarding) {
                        navigateIfChanged(Screen.Onboarding.route)
                    } else {
                        val route = if (startDestination != Screen.Splash.route && startDestination != Screen.Home.route) {
                            startDestination
                        } else {
                            Screen.Home.route
                        }
                        navigateIfChanged(route)
                    }
                }
            }
        }
    }
}
