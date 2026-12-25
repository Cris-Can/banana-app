package com.eventos.banana.navigation.graphs
import androidx.lifecycle.compose.collectAsStateWithLifecycle

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.navigation.*
import androidx.navigation.compose.*
import androidx.hilt.navigation.compose.*
import androidx.compose.animation.*
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import com.eventos.banana.ui.auth.SessionViewModel
import com.eventos.banana.ui.home.HomeScreen
import com.eventos.banana.ui.notifications.NotificationViewModel
import com.eventos.banana.ui.notifications.NotificationsScreen
import com.eventos.banana.ui.messages.ConversationsViewModel
import com.eventos.banana.ui.maps.WorldMapScreen
import com.eventos.banana.ui.search.UnifiedSearchScreen
import com.eventos.banana.domain.model.NotificationType
import com.eventos.banana.navigation.Screen

@OptIn(ExperimentalSharedTransitionApi::class)
fun NavGraphBuilder.homeGraph(
    navController: NavController,
    sessionViewModel: SessionViewModel,
    notificationViewModel: NotificationViewModel,
    conversationsViewModel: ConversationsViewModel,
    sharedTransitionScope: SharedTransitionScope
) {
    composable(Screen.Home.route) {
        val currentId = sessionViewModel.currentUserId() ?: ""



        LaunchedEffect(currentId) {
            notificationViewModel.start(currentId)
            conversationsViewModel.startUnreadMessagesObservation(currentId)
        }
        
        val unreadCount by notificationViewModel.unreadCount.collectAsStateWithLifecycle()
        val unreadMessagesCount by conversationsViewModel.unreadMessagesCount.collectAsStateWithLifecycle()

        Box(modifier = Modifier.fillMaxSize()) {
            HomeScreen(
                sessionViewModel = sessionViewModel,
                unreadNotifications = unreadCount,
                unreadMessages = unreadMessagesCount,
                sharedTransitionScope = sharedTransitionScope,
                animatedVisibilityScope = this@composable,
                onCreateEventClick = { navController.navigate(Screen.CreateEvent.route) },
                onEventClick = { eventId -> navController.navigate(Screen.EventDetail(eventId).route) },
                onNotificationsClick = { navController.navigate(Screen.Notifications.route) },
                onProfileClick = { navController.navigate(Screen.Profile.route) },
                onSearchClick = { navController.navigate(Screen.Search.route) },
                onFriendsClick = { navController.navigate(Screen.Friends().route) },
                onMessagesClick = { navController.navigate(Screen.Conversations.route) },
                onMapClick = { navController.navigate(Screen.WorldMap.route) }
            )

        }
    }

    composable(Screen.WorldMap.route) {
        val profileUiState by sessionViewModel.profileUiState.collectAsStateWithLifecycle()
        WorldMapScreen(
            currentUserId = sessionViewModel.currentUserId() ?: "",
            isIdentityVerified = profileUiState.profile?.identityVerified ?: false,
            onBack = { navController.popBackStack() },
            onEventClick = { eventId -> navController.navigate(Screen.EventDetail(eventId).route) }
        )
    }

    composable(Screen.Notifications.route) {
        val userId = sessionViewModel.currentUserId()
        LaunchedEffect(userId) {
            if (!userId.isNullOrBlank()) {
                notificationViewModel.start(userId)
                notificationViewModel.markAllAsRead(userId)
            }
        }
        val notifications by notificationViewModel.notifications.collectAsStateWithLifecycle()
        NotificationsScreen(
            notifications = notifications,
            onBack = { navController.popBackStack() },
            onNotificationDelete = { notification ->
                notificationViewModel.deleteNotification(notification.id)
            },
            onNotificationClick = { notification ->
                notificationViewModel.markAllAsRead(userId)
                when (notification.type) {
                    NotificationType.FRIEND_REQUEST ->
                        navController.navigate(Screen.Friends(tab = 1).route)
                    NotificationType.NEW_MESSAGE ->
                        notification.conversationId?.let { navController.navigate(Screen.Chat(it).route) }
                    NotificationType.FRIEND_ACCEPTED,
                    NotificationType.RATING ->
                        notification.fromUserId?.let { navController.navigate(Screen.PublicProfile(it).route) }
                    NotificationType.PROFILE_VIEW ->
                        notification.fromUserId?.let { navController.navigate(Screen.PublicProfile(it).route) }
                    NotificationType.JOIN_REQUEST_SENT,
                    NotificationType.JOIN_APPROVED,
                    NotificationType.JOIN_REJECTED,
                    NotificationType.EVENT_CREATED,
                    NotificationType.EVENT_CANCELLED,
                    NotificationType.EVENT_CLOSED,
                    NotificationType.REMOVED_FROM_EVENT,
                    NotificationType.RATING_REMINDER ->
                        notification.eventId?.let { navController.navigate(Screen.EventDetail(it).route) }
                    NotificationType.EVENT_UPDATE,
                    NotificationType.EVENT_WALL_POST ->
                        notification.eventId?.let { navController.navigate(Screen.EventDetail(it, tab = 1).route) }
                    NotificationType.EVENT_MENTION,
                    NotificationType.EVENT_SHARED,
                    NotificationType.COLLABORATOR_INVITE,
                    NotificationType.COLLABORATOR_ACCEPTED ->
                        notification.eventId?.let { navController.navigate(Screen.EventDetail(it).route) }
                    NotificationType.GENERIC -> { /* no navigation */ }
                }
            }
        )
    }

    composable(Screen.Search.route) {
        UnifiedSearchScreen(
            navController = navController,
            currentUserId = sessionViewModel.currentUserId() ?: ""
        )
    }
}
