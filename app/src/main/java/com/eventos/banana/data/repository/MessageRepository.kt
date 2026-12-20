package com.eventos.banana.data.repository

import com.eventos.banana.domain.model.Conversation
import com.eventos.banana.domain.model.ConversationTheme
import com.eventos.banana.domain.model.Message
import com.google.firebase.functions.FirebaseFunctions
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.CancellationException

import com.eventos.banana.core.logging.AppLogger
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MessageRepository @Inject constructor(
    private val firestore: FirebaseFirestore,
    private val notificationRepository: com.eventos.banana.data.repository.NotificationRepository,
    private val storageDataSource: com.eventos.banana.data.remote.storage.FirebaseStorageDataSource,
    private val firebaseFunctions: FirebaseFunctions
) {
    private val conversationsCollection = firestore.collection("conversations")
    
    // Obtener o crear conversación entre dos usuarios
    suspend fun getOrCreateConversation(
        currentUserId: String,
        otherUserId: String,
        currentUserNickname: String,
        otherUserNickname: String
    ): Result<String> {
        return try {
            if (otherUserId.isBlank() || otherUserId == currentUserId) {
                return Result.failure(Exception("Usuario inválido para iniciar conversación"))
            }
            val participants = listOf(currentUserId, otherUserId).sorted()

            // No se excluyen IDs legacy (conv_*): si existe una conversación para el par,
            // se reutiliza la más reciente para no crear duplicados ni perder mensajes.
            val existingConvs = try {
                conversationsCollection
                    .whereArrayContains("participants", currentUserId)
                    .limit(100)
                    .get()
                    .await()
                    .documents
                    .filter { doc ->
                        val convParticipants = (doc.get("participants") as? List<*>)
                            ?.filterIsInstance<String>()
                            ?.toSet()
                            ?: emptySet()
                        convParticipants == participants.toSet()
                    }
            } catch (e: Exception) {
                AppLogger.e("MessageRepository", "getOrCreate: query FAILED: ${e.message}")
                return Result.failure(e)
            }

            if (existingConvs.isNotEmpty()) {
                val target = existingConvs.maxByOrNull { doc ->
                    when (val ts = doc.get("lastMessageTimestamp")) {
                        is Number -> ts.toLong()
                        is com.google.firebase.Timestamp -> ts.toDate().time
                        else -> 0L
                    }
                } ?: existingConvs.first()
                val targetId = target.id
                AppLogger.d("MessageRepository", "getOrCreate: using existing: $targetId")
                updateNicknames(targetId, currentUserId, otherUserId, currentUserNickname, otherUserNickname)
                return Result.success(targetId)
            }

            // ID determinístico para evitar duplicados por carreras entre dispositivos.
            val deterministicId = "chat_${participants[0]}_${participants[1]}"
            val docRef = conversationsCollection.document(deterministicId)
            val conversation = Conversation(
                id = deterministicId,
                participants = participants,
                participantNicknames = mapOf(
                    currentUserId to currentUserNickname,
                    otherUserId to otherUserNickname
                ),
                unreadCount = mapOf(currentUserId to 0, otherUserId to 0),
                createdAt = System.currentTimeMillis()
            )
            try {
                firestore.runTransaction { tx ->
                    val existing = tx.get(docRef)
                    if (!existing.exists()) {
                        tx.set(docRef, conversation)
                    }
                }.await()
            } catch (e: Exception) {
                AppLogger.e("MessageRepository", "getOrCreate: create FAILED: ${e.message}")
                return Result.failure(e)
            }
            updateNicknames(deterministicId, currentUserId, otherUserId, currentUserNickname, otherUserNickname)
            AppLogger.d("MessageRepository", "getOrCreate: conversation ready: $deterministicId")
            Result.success(deterministicId)
        } catch (e: Exception) {
            AppLogger.e("MessageRepository", "getOrCreate: outer catch: ${e.message}")
            Result.failure(e)
        }
    }

    private suspend fun updateNicknames(
        convId: String,
        currentUserId: String,
        otherUserId: String,
        currentUserNickname: String,
        otherUserNickname: String
    ) {
        try {
            val doc = conversationsCollection.document(convId).get().await()
            if (!doc.exists()) return
            val raw = doc.get("participantNicknames") as? Map<*, *> ?: emptyMap<Any, Any>()
            val existingNicknames = raw.entries.mapNotNull { (k, v) ->
                (k as? String)?.let { it to (v as? String ?: "") }
            }.toMap()
            val updated = existingNicknames.toMutableMap()
            fun applyNickname(uid: String, nickname: String) {
                val existing = updated[uid]
                val isPlaceholder = existing.isNullOrBlank() || existing == "Usuario" || existing == "Alguien"
                if (isPlaceholder && nickname.isNotBlank() && nickname != "Usuario" && nickname != "Alguien") {
                    updated[uid] = nickname
                } else if (existing == null && nickname.isNotBlank()) {
                    updated[uid] = nickname
                }
            }
            applyNickname(currentUserId, currentUserNickname)
            applyNickname(otherUserId, otherUserNickname)
            if (updated != existingNicknames) {
                conversationsCollection.document(convId).update("participantNicknames", updated).await()
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            AppLogger.e("MessageRepository", "Error updating nicknames for $convId: ${e.message}")
        }
    }
    
    // Observar conversaciones del usuario
    fun observeConversations(userId: String): Flow<List<Conversation>> = callbackFlow {
        val listener = conversationsCollection
            .whereArrayContains("participants", userId)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    AppLogger.e("MessageRepository", "Error observing conversations: ${error.message}", error)
                    if (error is com.google.firebase.firestore.FirebaseFirestoreException) {
                        AppLogger.e("MessageRepository", "Firestore code: ${error.code}, details: ${error.localizedMessage}")
                    }
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                
                val rawConversations = snapshot?.toObjects(Conversation::class.java) ?: emptyList()
                val conversations = rawConversations
                    .filter { it.participants.isNotEmpty() }
                    .groupBy { conv -> conv.participants.sorted() }
                    .mapValues { (_, list) ->
                        list.maxByOrNull { it.lastMessageTimestamp } ?: list.first()
                    }
                    .values
                    .sortedByDescending { it.lastMessageTimestamp }
                trySend(conversations)
            }
        
        awaitClose { listener.remove() }
    }
    
    // Enviar mensaje
    suspend fun sendMessage(
        conversationId: String,
        senderId: String,
        content: String = "",
        audioUrl: String? = null,
        audioDurationMs: Int? = null,
        replyToId: String? = null
    ): Result<Unit> {
        return try {
            val message = Message(
                conversationId = conversationId,
                senderId = senderId,
                content = content,
                audioUrl = audioUrl,
                audioDurationMs = audioDurationMs,
                replyToId = replyToId
            )
            
            val docRef = conversationsCollection.document(conversationId)
                .collection("messages")
                .document()
            
            docRef.set(message.copy(id = docRef.id)).await()
            
            // 📩 Update last message and increment unread count
            var updateFailed = false
            try {
                // Fetch to identify recipient for both unread count and notification
                val conversationSnapshot = conversationsCollection.document(conversationId).get().await()
                val participants = conversationSnapshot.get("participants") as? List<String>
                val recipientId = participants?.firstOrNull { it != senderId }
                
                val displayContent = if (audioUrl != null) "🎤 Mensaje de audio" else content

                val updates = mutableMapOf<String, Any>(
                    "lastMessage" to displayContent,
                    "lastMessageSenderId" to senderId,
                    "lastMessageTimestamp" to System.currentTimeMillis()
                )
                
                if (recipientId != null) {
                    updates["unreadCount.$recipientId"] = com.google.firebase.firestore.FieldValue.increment(1)
                }

                conversationsCollection.document(conversationId).update(updates).await()

                // 🔔 Send Notification to Recipient
                if (recipientId != null) {
                    val notifRepo = notificationRepository
                    val senderNickname = (conversationSnapshot.get("participantNicknames") as? Map<String, String>)?.get(senderId) ?: "Alguien"
                    
                    notifRepo.sendNotification(
                        com.eventos.banana.domain.model.AppNotification(
                            userId = recipientId,
                            title = "Nuevo mensaje de $senderNickname",
                            message = displayContent,
                            eventId = conversationId,
                            conversationId = conversationId,
                            type = com.eventos.banana.domain.model.NotificationType.NEW_MESSAGE
                        )
                    )
                }

            } catch (e: Exception) {
                 AppLogger.e("MessageRepository", "Failed to update conv or notify: ${e.message}")
                 updateFailed = true
            }
            
            if (updateFailed) {
                Result.failure(Exception("Message saved but conversation update failed"))
            } else {
                Result.success(Unit)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // 🎤 SUBIR AUDIO
    suspend fun uploadAudio(conversationId: String, senderId: String, audioBytes: ByteArray): Result<String> {
        return try {
            val ext = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) "ogg" else "m4a"
            val audioPath = "conversations/$conversationId/audio/${java.util.UUID.randomUUID()}.$ext"
            
            storageDataSource.uploadFile(audioPath, audioBytes)
        } catch (e: Exception) {
            AppLogger.e("MessageRepository", "Error uploading audio", e)
            Result.failure(e)
        }
    }


    // ⌨️ TYPING STATUS (Round 67)
    suspend fun setTypingStatus(conversationId: String, userId: String, isTyping: Boolean): Result<Unit> {
        return try {
            val docRef = conversationsCollection.document(conversationId)
            if (isTyping) {
                docRef.update("typingUsers", com.google.firebase.firestore.FieldValue.arrayUnion(userId)).await()
            } else {
                docRef.update("typingUsers", com.google.firebase.firestore.FieldValue.arrayRemove(userId)).await()
            }
            Result.success(Unit)
        } catch (e: Exception) {
            // Fail silently is mostly fine for typing status to avoid blocking UI
            Result.failure(e)
        }
    }

    // 👁️ MARK AS READ v3 (Round 67 - Phase 7)
    // Marks ALL unread messages in conversation as read by current user using pagination
    suspend fun markConversationAsRead(conversationId: String, userId: String): Result<Unit> {
        return try {
            markConversationAsReadOptimized(conversationId, userId)
            
            // También reseteamos el contador visual de no leídos
            conversationsCollection.document(conversationId).update(
                "unreadCount.$userId", 0
            ).await()
            
            Result.success(Unit)
        } catch (e: Exception) {
            AppLogger.e("MessageRepository", "Error in mark as read optimized: ${e.message}", e)
            Result.failure(e)
        }
    }
    


    // 🎭 TOGGLE REACTION (Round v1.1.4)
    suspend fun toggleReaction(
        conversationId: String,
        messageId: String,
        userId: String,
        emoji: String
    ): Result<Unit> {
        return try {
            val messageRef = conversationsCollection.document(conversationId)
                .collection("messages")
                .document(messageId)

            firestore.runTransaction { transaction ->
                val snapshot = transaction.get(messageRef)
                @Suppress("UNCHECKED_CAST")
                val currentReactions = snapshot.get("reactions") as? Map<String, List<String>> ?: emptyMap()
                val updatedReactions = currentReactions.toMutableMap()
                
                val userList = (updatedReactions[emoji] as? List<String>)?.toMutableList() ?: mutableListOf()
                
                if (userList.contains(userId)) {
                    // Remove reaction
                    userList.remove(userId)
                    if (userList.isEmpty()) {
                        updatedReactions.remove(emoji)
                    } else {
                        updatedReactions[emoji] = userList
                    }
                } else {
                    // Add reaction
                    userList.add(userId)
                    updatedReactions[emoji] = userList
                }
                
                transaction.update(messageRef, "reactions", updatedReactions)
            }.await()
            Result.success(Unit)
        } catch (e: Exception) {
            AppLogger.e("MessageRepository", "Error toggling reaction: ${e.message}")
            Result.failure(e)
        }
    }

    // 🗑️ DELETE MESSAGE (Soft Delete)
    suspend fun deleteMessage(conversationId: String, messageId: String): Result<Unit> {
        return try {
            val messageDoc = conversationsCollection.document(conversationId)
                .collection("messages")
                .document(messageId)
            
            AppLogger.d("MessageRepository", "deleteMessage: deleting $messageId from conversation $conversationId")
            messageDoc.update("isDeleted", true).await()
            AppLogger.d("MessageRepository", "deleteMessage: isDeleted set successfully")

            try {
                val convDoc = conversationsCollection.document(conversationId)
                val latestMessages = convDoc.collection("messages")
                    .orderBy("timestamp", com.google.firebase.firestore.Query.Direction.DESCENDING)
                    .limit(1)
                    .get()
                    .await()
                
                val last = latestMessages.documents.firstOrNull()
                if (last == null || last.getBoolean("isDeleted") == true) {
                    convDoc.update(mapOf(
                        "lastMessage" to "Conversación vacía",
                        "lastMessageSenderId" to "",
                        "lastMessageTimestamp" to System.currentTimeMillis()
                    )).await()
                } else {
                    val lastMsg = last.toObject(com.eventos.banana.domain.model.Message::class.java)
                    if (lastMsg != null) {
                        val displayContent = if (lastMsg.audioUrl != null) "🎤 Mensaje de audio" else lastMsg.content
                        convDoc.update(mapOf(
                            "lastMessage" to displayContent,
                            "lastMessageSenderId" to lastMsg.senderId,
                            "lastMessageTimestamp" to lastMsg.timestamp
                        )).await()
                    }
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                AppLogger.e("MessageRepository", "Failed to sync lastMessage after delete: ${e.message}")
            }

            Result.success(Unit)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            AppLogger.e("MessageRepository", "deleteMessage FAILED: ${e.message}", e)
            Result.failure(e)
        }
    }

    // ✏️ EDIT MESSAGE
    suspend fun editMessage(conversationId: String, messageId: String, oldContent: String, newContent: String): Result<Unit> {
        return try {
            conversationsCollection.document(conversationId)
                .collection("messages")
                .document(messageId)
                .update(
                    mapOf(
                        "content" to newContent,
                        "isEdited" to true,
                        "editHistory" to com.google.firebase.firestore.FieldValue.arrayUnion(oldContent)
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // 🗑️ DELETE CONVERSATION (Hard Delete)
    suspend fun deleteConversation(conversationId: String): Result<Unit> {
        return try {
            val convDoc = conversationsCollection.document(conversationId)
            var lastDoc: com.google.firebase.firestore.DocumentSnapshot? = null

            do {
                var query = convDoc.collection("messages").limit(450)
                if (lastDoc != null) {
                    query = query.startAfter(lastDoc)
                }
                val snapshot = query.get().await()
                if (snapshot.isEmpty) break

                val batch = firestore.batch()
                snapshot.documents.forEach { batch.delete(it.reference) }
                batch.commit().await()

                lastDoc = snapshot.documents.lastOrNull()
            } while (lastDoc != null && snapshot.documents.size >= 450)

            convDoc.delete().await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun markConversationAsReadOptimized(conversationId: String, userId: String, timestamp: Long = System.currentTimeMillis()) {
        conversationsCollection.document(conversationId)
            .update("lastReadTimestamps.$userId", timestamp)
            .await()
    }

    // Observar mensajes de una conversación
    // Observar mensajes de una conversación con paginación
    fun observeMessages(conversationId: String, limit: Int = 30): Flow<List<Message>> = callbackFlow {
        // Query last 'limit' messages ordered by timestamp DESC
        val listener = conversationsCollection.document(conversationId)
            .collection("messages")
            .orderBy("timestamp", Query.Direction.DESCENDING)
            .limit(limit.toLong())
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    AppLogger.e("MessageRepository", "Error observing messages: ${error.message}", error)
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                
                // Get messages, filter out deleted ones, deduplicate by ID (guards against
                // Firestore emitting the same message twice: once as a pending write and once
                // after server confirmation), then reverse to show oldest → newest.
                val messages = snapshot?.toObjects(Message::class.java)
                    ?.filter { !it.isDeleted }
                    ?.distinctBy { it.id }
                    ?.reversed() ?: emptyList()
                trySend(messages)
            }
        
        awaitClose { listener.remove() }
    }
    // 🎨 CHAT THEMES (Round 48)
    suspend fun updateConversationTheme(conversationId: String, theme: ConversationTheme): Result<Unit> {
        return try {
            val themeMap = mapOf(
                "primaryColor" to theme.primaryColor,
                "secondaryColor" to theme.secondaryColor,
                "backgroundColor" to theme.backgroundColor,
                "headerStyle" to theme.headerStyle,
                "inputBarStyle" to theme.inputBarStyle,
                "separatorStyle" to theme.separatorStyle,
                "bubbleAnimation" to theme.bubbleAnimation,
                "bubbleShadow" to theme.bubbleShadow,
                "typingStyle" to theme.typingStyle
            )
            conversationsCollection.document(conversationId).update("theme", themeMap).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updateConversationTheme(conversationId: String, themeColor: String): Result<Unit> {
        return updateConversationTheme(conversationId, ConversationTheme(primaryColor = themeColor))
    }

    // Observar detalles de una conversación (Theme, Nicknames, etc.)
    fun observeConversation(conversationId: String): Flow<Conversation?> = callbackFlow {
        val listener = conversationsCollection.document(conversationId)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    AppLogger.e("MessageRepository", "Error observing conversation: ${error.message}", error)
                    trySend(null)
                    return@addSnapshotListener
                }
                val conversation = try {
                    snapshot?.toObject(Conversation::class.java)
                } catch (e: Exception) {
                    AppLogger.e("MessageRepository", "Error deserializing conversation", e)
                    null
                }
                trySend(conversation)
            }
        awaitClose { listener.remove() }
    }

    // Reparar conversaciones corruptas (IDs "conv_" que causan PERMISSION_DENIED) vía Cloud Function
    suspend fun repairCorruptedConversations(targetUid: String? = null): Result<Map<String, Any>> {
        return try {
            val functions = firebaseFunctions
            val data = mutableMapOf<String, Any?>()
            if (targetUid != null) data["uid"] = targetUid
            val result = functions.getHttpsCallable("repairCorruptedConversations").call(data).await()
            @Suppress("UNCHECKED_CAST")
            val response = result.data as? Map<String, Any> ?: emptyMap()
            AppLogger.d("MessageRepository", "repairCorruptedConversations: $response")
            Result.success(response)
        } catch (e: Exception) {
            AppLogger.e("MessageRepository", "repairCorruptedConversations FAILED: ${e.message}")
            Result.failure(e)
        }
    }
}
