package com.eventos.banana.ui.messages

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import coil.compose.AsyncImage
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.eventos.banana.domain.model.Conversation
import com.eventos.banana.ui.components.RatingBadgeChip

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConversationsScreen(
    conversations: List<Conversation>,
    currentUserId: String,
    userProfiles: Map<String, Pair<String, String?>>,
    userRatings: Map<String, ConversationsViewModel.UserRatingInfo> = emptyMap(),
    onConversationClick: (String) -> Unit,
    onDeleteConversation: (String) -> Unit,
    onBack: () -> Unit
) {
    val sharedPrefs = androidx.compose.ui.platform.LocalContext.current
        .getSharedPreferences("banana_prefs", android.content.Context.MODE_PRIVATE)
    val hasSeenChatGuide = remember { mutableStateOf(
        sharedPrefs.getBoolean("chat_guide_seen", false)
    ) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(com.eventos.banana.R.string.messages_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(com.eventos.banana.R.string.common_back))
                    }
                }
            )
        }
    ) { padding ->
        if (conversations.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center
            ) {
                Text(stringResource(com.eventos.banana.R.string.messages_no_conversations), style = MaterialTheme.typography.bodyLarge)
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
            ) {
                items(conversations, key = { it.id }) { conversation ->
                    val otherUserId = conversation.participants.firstOrNull { it != currentUserId } ?: ""
                    val profile = userProfiles[otherUserId]
                    val displayNickname = profile?.first ?: conversation.participantNicknames[otherUserId] ?: stringResource(com.eventos.banana.R.string.common_user)
                    val displayPhotoUrl = profile?.second
                    ConversationItem(
                        conversation = conversation,
                        currentUserId = currentUserId,
                        displayNickname = displayNickname,
                        displayPhotoUrl = displayPhotoUrl,
                        userRating = userRatings[otherUserId],
                        onClick = { onConversationClick(conversation.id) },
                        onDelete = { onDeleteConversation(conversation.id) }
                    )
                    HorizontalDivider()
                }
            }
        }
    }

    // Show guide overlay on first visit (DESPUÉS del Scaffold)
    if (!hasSeenChatGuide.value) {
        ChatGuideOverlay(
            onDismiss = {
                hasSeenChatGuide.value = true
                sharedPrefs.edit().putBoolean("chat_guide_seen", true).apply()
            }
        )
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun ConversationItem(
    conversation: Conversation,
    currentUserId: String,
    displayNickname: String,
    displayPhotoUrl: String?,
    userRating: ConversationsViewModel.UserRatingInfo?,
    onClick: () -> Unit,
    onDelete: () -> Unit
) {
    val unreadCount = conversation.unreadCount[currentUserId] ?: 0
    val isUnread = unreadCount > 0
    
    var showDeleteDialog by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = onClick,
                onLongClick = { showDeleteDialog = true }
            )
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // AVATAR
        AsyncImage(
            model = displayPhotoUrl,
            contentDescription = null,
            modifier = Modifier
                .size(56.dp)
                .clip(androidx.compose.foundation.shape.CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentScale = androidx.compose.ui.layout.ContentScale.Crop
        )
        
        Spacer(Modifier.width(16.dp))
        
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    displayNickname,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = if (isUnread) FontWeight.Bold else FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )

                if (userRating != null && userRating.ratingCount > 0) {
                    RatingBadgeChip(
                        badge = userRating.badge,
                        averageRating = userRating.averageRating,
                        ratingCount = userRating.ratingCount,
                        compact = true
                    )
                }
                
                // TIMESTAMP
                if (conversation.lastMessageTimestamp > 0) {
                     Text(
                        formatTimestampShort(conversation.lastMessageTimestamp),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isUnread) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            
            Spacer(Modifier.height(4.dp))
            
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    conversation.lastMessage,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (isUnread) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                    fontWeight = if (isUnread) FontWeight.Medium else FontWeight.Normal
                )
                
                if (unreadCount > 0) {
                    Spacer(Modifier.width(8.dp))
                    Surface(
                        color = MaterialTheme.colorScheme.primary,
                        shape = androidx.compose.foundation.shape.CircleShape,
                        modifier = Modifier.size(24.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                unreadCount.toString(),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("Eliminar conversación") },
            text = { Text("¿Estás seguro de que deseas eliminar esta conversación con $displayNickname? Esta acción no se puede deshacer.") },
            confirmButton = {
                TextButton(onClick = {
                    onDelete()
                    showDeleteDialog = false
                }) {
                    Text("Eliminar", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text("Cancelar")
                }
            }
        )
    }
}

// Simple Helper for timestamp
fun formatTimestampShort(timestamp: Long): String {
    val now = System.currentTimeMillis()
    val diff = now - timestamp
    val seconds = diff / 1000
    val minutes = seconds / 60
    val hours = minutes / 60
    val days = hours / 24
    
    return when {
        days > 0 -> "${days}d"
        hours > 0 -> "${hours}h"
        minutes > 0 -> "${minutes}m"
        else -> "Ahora"
    }
}
