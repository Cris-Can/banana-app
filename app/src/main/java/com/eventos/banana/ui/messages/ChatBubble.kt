package com.eventos.banana.ui.messages

import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import com.eventos.banana.domain.model.ConversationTheme
import com.eventos.banana.domain.model.Message
import com.eventos.banana.ui.components.WaveformVisualizer

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun MessageBubble(
    message: Message,
    isCurrentUser: Boolean,
    activeColor: androidx.compose.ui.graphics.Color? = null,
    secondaryColor: androidx.compose.ui.graphics.Color? = null,
    chatTheme: ConversationTheme,
    isGold: Boolean,
    onDelete: () -> Unit,
    onEdit: () -> Unit,
    onReply: () -> Unit,
    onPlayAudio: (String) -> Unit,
    isPlaying: Boolean,
    quotedMessage: Message? = null,
    currentUserId: String,
    onToggleReaction: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var showMenu by remember { mutableStateOf(false) }
    var showEmojiPicker by remember { mutableStateOf(false) }

    val displayContent = if (message.isDeleted) {
        if (isGold) "👻 Eliminado: ${message.content}" else "🚫 Mensaje eliminado"
    } else {
        message.content
    }

    val bubbleColor = if (message.isDeleted) {
        if (isGold) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surfaceVariant
    } else {
        if (isCurrentUser) activeColor ?: MaterialTheme.colorScheme.primary else secondaryColor ?: MaterialTheme.colorScheme.surfaceVariant
    }

    val textColor = if (message.isDeleted) {
        if (isGold) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurfaceVariant
    } else {
        if (isCurrentUser) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
    }

    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = if (isCurrentUser) Alignment.CenterEnd else Alignment.CenterStart
    ) {
        Column(horizontalAlignment = if (isCurrentUser) Alignment.End else Alignment.Start) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = bubbleColor,
                shadowElevation = if (chatTheme.bubbleShadow == "strong") 4.dp else 0.dp,
                modifier = Modifier
                    .widthIn(max = 280.dp)
                    .combinedClickable(
                        onClick = { },
                        onLongClick = {
                            if (!message.isDeleted) showMenu = true
                        }
                    )
                    .offset {
                        val x = if (!message.isDeleted) {
                            0.dp
                        } else 0.dp
                        androidx.compose.ui.unit.IntOffset(0, 0)
                    }
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    // ↩️ Quoted Message Display
                    if (quotedMessage != null && !message.isDeleted) {
                        Surface(
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.2f),
                            shape = RoundedCornerShape(4.dp),
                            modifier = Modifier.padding(bottom = 4.dp).fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(8.dp)) {
                                Text(
                                    text = if (quotedMessage.audioUrl != null) "🎤 Audio" else quotedMessage.content,
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    color = textColor.copy(alpha = 0.8f)
                                )
                            }
                        }
                    }

                    if (message.audioUrl != null && !message.isDeleted) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { onPlayAudio(message.audioUrl) }) {
                                Icon(
                                    imageVector = if (isPlaying) Icons.Filled.Close else Icons.Filled.PlayArrow,
                                    contentDescription = "Audio",
                                    tint = textColor
                                )
                            }
                            // 🆕 WAVEFORM VISUALIZER
                            WaveformVisualizer(
                                modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
                                color = textColor,
                                seed = message.id
                            )
                            Text(
                                "${(message.audioDurationMs ?: 0) / 1000}s",
                                color = textColor,
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    } else {
                        Text(
                            text = displayContent,
                            color = textColor,
                            style = if (message.isDeleted) TextStyle(fontStyle = FontStyle.Italic) else LocalTextStyle.current
                        )
                    }

                    // 🏷️ Edited Label
                    if (message.isEdited && !message.isDeleted) {
                        Text(
                            "Editado",
                            style = MaterialTheme.typography.labelSmall,
                            color = textColor.copy(alpha = 0.7f),
                            modifier = Modifier.align(Alignment.End)
                        )
                    }
                }
            }

            // ❤️ REACTIONS DISPLAY
            if (message.reactions.isNotEmpty()) {
                Row(
                    modifier = Modifier.padding(top = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    message.reactions.forEach { (emoji, users) ->
                        val hasMyReaction = users.contains(currentUserId)
                        Surface(
                            shape = CircleShape,
                            color = if (hasMyReaction) (activeColor?.copy(alpha = 0.2f) ?: MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)) else MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.clickable { onToggleReaction(emoji) }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(emoji, style = MaterialTheme.typography.labelSmall)
                                if (users.size > 1) {
                                    Spacer(Modifier.width(2.dp))
                                    Text(users.size.toString(), style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            }

            // 👁️ READ RECEIPTS
            if (isCurrentUser && !message.isDeleted) {
                val isRead = message.readers.isNotEmpty()
                val checkColor = if (isGold && isRead) androidx.compose.ui.graphics.Color(0xFF2196F3) else androidx.compose.ui.graphics.Color.Gray

                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 2.dp, end = 4.dp)) {
                    Text(
                        formatTimestampShort(message.timestamp),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                    )
                    Spacer(Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = "Read Status",
                        tint = checkColor,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }

        var showDeleteDialog by remember { mutableStateOf(false) }

        DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
            // 🆕 Direct Emoji Row in Menu
            DropdownMenuItem(
                text = {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        listOf("❤️", "😂", "😮", "🔥", "👍", "🍌").forEach { emoji ->
                            Text(
                                emoji,
                                modifier = Modifier.clickable {
                                    onToggleReaction(emoji)
                                    showMenu = false
                                },
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                    }
                },
                onClick = { }
            )
            Divider()
            DropdownMenuItem(
                text = { Text("↩️ Responder") },
                onClick = { showMenu = false; onReply() }
            )
            if (isCurrentUser) {
                DropdownMenuItem(
                    text = { Text("✏️ Editar") },
                    onClick = { showMenu = false; onEdit() }
                )
                DropdownMenuItem(
                    text = { Text("🗑️ Eliminar", color = MaterialTheme.colorScheme.error) },
                    onClick = { showMenu = false; showDeleteDialog = true }
                )
            }
        }

        // 🆕 EMOJI PICKER POPUP
        if (showEmojiPicker) {
            EmojiPickerPopup(
                onDismiss = { showEmojiPicker = false },
                onEmojiSelected = { emoji: String ->
                    onToggleReaction(emoji)
                    showEmojiPicker = false
                }
            )
        }

        if (showDeleteDialog) {
            AlertDialog(
                onDismissRequest = { showDeleteDialog = false },
                title = { Text("Eliminar mensaje") },
                text = { Text("¿Estás seguro de que deseas eliminar este mensaje para todos?") },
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
}
