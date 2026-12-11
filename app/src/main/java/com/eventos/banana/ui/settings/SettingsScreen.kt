package com.eventos.banana.ui.settings

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.eventos.banana.domain.model.UserProfile
import com.eventos.banana.ui.profile.ProfileUiState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onNavigateToGold: () -> Unit,
    onNavigateToAdmin: () -> Unit, // 👮
    onLogout: () -> Unit,
    onDeleteAccount: () -> Unit,
    deleteAccountStatus: String?, 
    onResetDeleteStatus: () -> Unit,
    onGuideReset: () -> Unit,
    userProfile: UserProfile?,
    onUpdateTheme: (String) -> Unit,
    onThemeChanged: (String) -> Unit,
    onSendPasswordReset: (String) -> Unit,
    onChangePassword: (String, String, (Boolean, String?) -> Unit) -> Unit,
    onVerifyEmail: () -> Unit,
    isEmailVerified: Boolean,
    onUpdateLocation: (String, String, String, String, Double?, Double?) -> Unit,
    onUpdateNotifyCommune: (Boolean, String, String) -> Unit,
    onToggleCategorySubscription: (String, Boolean) -> Unit,
    onUpdateNotifyWall: (Boolean) -> Unit,
    onNavigateToIcons: () -> Unit,
    onNavigateToBlockedUsers: () -> Unit, // 🛡️ Blocked Users
    onUpdateProfileVisibility: (Boolean) -> Unit,
    onUpdateNotificationRetention: (Int) -> Unit,
    profileUiState: ProfileUiState,
    locationMessage: String?,
    onClearLocationMessage: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var isRefreshing by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }
    val prefs = remember { context.getSharedPreferences("banana_prefs", Context.MODE_PRIVATE) }

    LaunchedEffect(locationMessage) {
        if (!locationMessage.isNullOrEmpty()) {
            snackbarHostState.showSnackbar(locationMessage)
            onClearLocationMessage()
        }
    }

    LaunchedEffect(profileUiState) {
        if (profileUiState is ProfileUiState.Error) {
            snackbarHostState.showSnackbar(profileUiState.message)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(com.eventos.banana.R.string.settings_notifications_title), fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(com.eventos.banana.R.string.common_back))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = {
                isRefreshing = true
                scope.launch {
                    delay(1000)
                    isRefreshing = false
                }
            },
            modifier = Modifier.padding(padding)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(24.dp)
            ) {
                SettingsGoldBanner(onNavigateToGold = onNavigateToGold)

                SettingsAccountSection(
                    userProfile = userProfile,
                    onNavigateToIcons = onNavigateToIcons,
                    onNavigateToGold = onNavigateToGold,
                    onUpdateTheme = onUpdateTheme,
                    onThemeChanged = onThemeChanged
                )

                SettingsLocationSection(
                    userProfile = userProfile,
                    snackbarHostState = snackbarHostState,
                    onUpdateLocation = onUpdateLocation,
                    onUpdateNotifyCommune = onUpdateNotifyCommune
                )

                SettingsNotificationsSection(
                    userProfile = userProfile,
                    prefs = prefs,
                    onUpdateNotifyWall = onUpdateNotifyWall,
                    onUpdateNotificationRetention = onUpdateNotificationRetention
                )

                SettingsInterestSection(
                    userProfile = userProfile,
                    onToggleCategorySubscription = onToggleCategorySubscription
                )

                SettingsSecuritySection(
                    isEmailVerified = isEmailVerified,
                    onChangePassword = onChangePassword,
                    onVerifyEmail = onVerifyEmail,
                    onNavigateToBlockedUsers = onNavigateToBlockedUsers
                )

                SettingsPrivacySection(
                    userProfile = userProfile,
                    onUpdateProfileVisibility = onUpdateProfileVisibility
                )

                if (userProfile?.isFounder != true) {
                    SettingsRedeemSection()
                }

                if (userProfile?.admin == true) {
                    SettingsAdminSection(
                        userProfile = userProfile,
                        onNavigateToAdmin = onNavigateToAdmin
                    )
                }

                SettingsOtherSection(
                    onGuideReset = onGuideReset,
                    onLogout = onLogout,
                    onDeleteAccount = onDeleteAccount,
                    deleteAccountStatus = deleteAccountStatus,
                    onResetDeleteStatus = onResetDeleteStatus
                )

                Spacer(Modifier.height(32.dp))
            }
        }
    }
}
