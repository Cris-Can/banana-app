package com.eventos.banana.ui.event
import androidx.lifecycle.compose.collectAsStateWithLifecycle

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.ClickableText
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.*
import androidx.compose.ui.res.stringResource
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import kotlinx.coroutines.launch
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import coil.request.ImageRequest
import com.eventos.banana.domain.model.FeedPost
import com.eventos.banana.domain.model.UserProfile
import androidx.hilt.navigation.compose.hiltViewModel
import com.eventos.banana.ui.home.FeedViewModel
import com.eventos.banana.ui.home.FeedUiState
import kotlinx.coroutines.Job

@Composable
fun EventFeedSection(
    eventId: String,
    currentUserId: String,
    onUserClick: (String) -> Unit,
    viewModel: FeedViewModel = hiltViewModel<FeedViewModel, FeedViewModel.Factory>(
        creationCallback = { factory -> factory.create(eventId) }
    )
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var postContent by remember { mutableStateOf(TextFieldValue("")) }
    var selectedImageUri by remember { mutableStateOf<Uri?>(null) }

    var mentionQuery by remember { mutableStateOf("") }
    var mentionResults by remember { mutableStateOf<List<UserProfile>>(emptyList()) }
    var showMentionMenu by remember { mutableStateOf(false) }
    val nicknameToUserId = remember { mutableMapOf<String, String>() }
    var mentionSearchJob by remember { mutableStateOf<Job?>(null) }

    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        selectedImageUri = uri
    }

    fun detectMention(text: String): String? {
        val cursor = text.length
        val before = text.substring(0, cursor.coerceAtMost(text.length))
        val lastAtIndex = before.lastIndexOf('@')
        if (lastAtIndex < 0) return null
        val prefix = before.substring(0, lastAtIndex)
        if (prefix.isNotEmpty() && prefix.last().isLetterOrDigit()) return null
        val afterAt = before.substring(lastAtIndex + 1)
        val match = afterAt.takeWhile { it.isLetterOrDigit() || it == '_' || it == '.' }
        return if (match.isNotEmpty()) match else null
    }

    fun extractMentionedUserIds(content: String): List<String> {
        val ids = mutableListOf<String>()
        val regex = Regex("@(\\S+)")
        regex.findAll(content).forEach { match ->
            val nickname = match.groupValues[1]
            nicknameToUserId[nickname]?.let { uid ->
                if (!ids.contains(uid)) ids.add(uid)
            }
        }
        return ids
    }

    Column(
        modifier = Modifier.fillMaxSize()
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            if (uiState.posts.isEmpty()) {
                Text(
                    stringResource(com.eventos.banana.R.string.feed_no_posts),
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(32.dp),
                    style = MaterialTheme.typography.bodyLarge,
                    color = Color.Gray
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    items(
                        count = uiState.posts.size,
                        key = { index -> uiState.posts[index].id }
                    ) { index ->
                        val post = uiState.posts[index]
                        val onReply = remember(post) { { viewModel.setReplyingTo(post) } }
                        val onBlock = remember(post) { { viewModel.blockUser(currentUserId, post.userId) } }
                        val onReport = remember(post) { { reason: String -> viewModel.reportPost(currentUserId, post, reason) } }
                        PostItem(
                            post = post,
                            currentUserId = currentUserId,
                            onUserClick = { onUserClick(post.userId) },
                            onMentionClick = { nickname ->
                                scope.launch {
                                    val users = viewModel.searchUsers(nickname)
                                    val user = users.firstOrNull { it.nickname == nickname }
                                    if (user != null) {
                                        onUserClick(user.uid)
                                    }
                                }
                            },
                            onReply = onReply,
                            onBlock = onBlock,
                            onReport = onReport
                        )
                    }
                }
            }
        }

        uiState.error?.let {
            Text(
                text = it,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(16.dp),
                style = MaterialTheme.typography.bodySmall
            )
        }

        if (uiState.isLoading || uiState.isUploading) {
            LinearProgressIndicator(Modifier.fillMaxWidth())
        }

        uiState.replyingTo?.let { replyingPost ->
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Respondiendo a @${replyingPost.userNickname}",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = { viewModel.cancelReply() }, modifier = Modifier.size(24.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "Cancelar", modifier = Modifier.size(16.dp))
                    }
                }
            }
        }

        HorizontalDivider()

        Box {
            Row(
                modifier = Modifier
                    .navigationBarsPadding()
                    .padding(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { launcher.launch("image/*") }) {
                    Icon(Icons.Default.Add, contentDescription = stringResource(com.eventos.banana.R.string.feed_add_photo))
                }

                OutlinedTextField(
                    value = postContent,
                    onValueChange = { newValue ->
                        postContent = newValue
                        val query = detectMention(newValue.text)
                        if (query != null) {
                            mentionQuery = query
                            showMentionMenu = true
                            mentionSearchJob?.cancel()
                            mentionSearchJob = scope.launch {
                                val results = viewModel.searchUsers(query)
                                mentionResults = results.filter { it.uid != currentUserId }
                            }
                        } else {
                            showMentionMenu = false
                            mentionResults = emptyList()
                        }
                    },
                    placeholder = { Text(stringResource(com.eventos.banana.R.string.feed_write_something)) },
                    modifier = Modifier.weight(1f),
                    maxLines = 3
                )

                FilledIconButton(
                    onClick = {
                        scope.launch {
                            val bytes = selectedImageUri?.let { uri ->
                                com.eventos.banana.util.ImageCompressor.compressFromUri(
                                    context,
                                    uri,
                                    maxWidth = 1024,
                                    maxHeight = 1024,
                                    quality = 80
                                ) ?: context.contentResolver.openInputStream(uri)?.use { stream ->
                                    stream.readBytes()
                                }
                            }
                            val mentionedIds = extractMentionedUserIds(postContent.text)
                            viewModel.createPost(currentUserId, postContent.text, bytes, mentionedIds)
                            postContent = TextFieldValue("")
                            selectedImageUri = null
                            showMentionMenu = false
                            mentionResults = emptyList()
                            nicknameToUserId.clear()
                        }
                    },
                    modifier = Modifier.padding(start = 4.dp),
                    enabled = (postContent.text.isNotBlank() || selectedImageUri != null) && !uiState.isUploading,
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.primary
                    )
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = stringResource(com.eventos.banana.R.string.common_send)
                    )
                }
            }

            if (showMentionMenu && mentionResults.isNotEmpty()) {
                DropdownMenu(
                    expanded = true,
                    onDismissRequest = { showMentionMenu = false }
                ) {
                    mentionResults.forEach { user ->
                        DropdownMenuItem(
                            text = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (user.profilePictureUrl != null) {
                                        AsyncImage(
                                            model = ImageRequest.Builder(LocalContext.current)
                                                .data(user.profilePictureUrl)
                                                .crossfade(true)
                                                .size(48)
                                                .build(),
                                            contentDescription = null,
                                            modifier = Modifier.size(32.dp).clip(CircleShape),
                                            contentScale = ContentScale.Crop
                                        )
                                    } else {
                                        Icon(Icons.Default.Person, null, modifier = Modifier.size(32.dp), tint = MaterialTheme.colorScheme.primary)
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    Text("@${user.nickname}")
                                }
                            },
                            onClick = {
                                val text = postContent.text
                                val cursor = text.length
                                val lastAtIndex = text.substring(0, cursor).lastIndexOf('@')
                                if (lastAtIndex >= 0) {
                                    val before = text.substring(0, lastAtIndex)
                                    val after = text.substring(cursor)
                                    postContent = TextFieldValue("$before@${user.nickname} $after")
                                }
                                nicknameToUserId[user.nickname] = user.uid
                                showMentionMenu = false
                                mentionResults = emptyList()
                            }
                        )
                    }
                }
            }
        }

        selectedImageUri?.let { uri ->
            Box(
                modifier = Modifier
                    .padding(start = 16.dp, end = 16.dp, bottom = 16.dp)
                    .size(100.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
            ) {
                AsyncImage(
                    model = uri,
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
                Surface(
                    onClick = { selectedImageUri = null },
                    modifier = Modifier.align(Alignment.TopEnd).padding(4.dp),
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.5f)
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Remover",
                        modifier = Modifier.size(20.dp).padding(4.dp),
                        tint = Color.White
                    )
                }
            }
        }
    }
}

@Composable
fun PostItem(
    post: FeedPost,
    currentUserId: String,
    onUserClick: () -> Unit,
    onMentionClick: (String) -> Unit,
    onReply: () -> Unit,
    onBlock: () -> Unit,
    onReport: (String) -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    post.userNickname,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.clickable { onUserClick() }
                )
                if (post.isUserVerified) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = stringResource(com.eventos.banana.R.string.feed_verified),
                        tint = Color(0xFF2196F3),
                        modifier = Modifier
                            .size(16.dp)
                            .padding(start = 4.dp)
                    )
                }
                if (post.isUserIdentityVerified) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = "Identidad verificada",
                        tint = Color(0xFF2E7D32),
                        modifier = Modifier
                            .size(16.dp)
                            .padding(start = 4.dp)
                    )
                }

                Spacer(Modifier.weight(1f))

                if (post.userId != currentUserId) {
                    var showMenu by remember { mutableStateOf(false) }
                    var showReportDialog by remember { mutableStateOf(false) }

                    Box {
                        IconButton(onClick = { showMenu = true }, modifier = Modifier.size(24.dp)) {
                            Icon(Icons.Filled.MoreVert, stringResource(com.eventos.banana.R.string.public_profile_options), tint = Color.Gray)
                        }

                        DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                            DropdownMenuItem(
                                text = { Text(stringResource(com.eventos.banana.R.string.feed_report)) },
                                onClick = { showMenu = false; showReportDialog = true }
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(com.eventos.banana.R.string.feed_block_user)) },
                                onClick = { showMenu = false; onBlock() }
                            )
                        }
                    }

                    if (showReportDialog) {
                        AlertDialog(
                            onDismissRequest = { showReportDialog = false },
                            title = { Text(stringResource(com.eventos.banana.R.string.feed_report_post)) },
                            text = { Text(stringResource(com.eventos.banana.R.string.feed_report_why)) },
                            confirmButton = {
                                TextButton(onClick = {
                                    onReport("Contenido Inapropiado")
                                    showReportDialog = false
                                }) { Text(stringResource(com.eventos.banana.R.string.feed_inappropriate), color = MaterialTheme.colorScheme.error) }
                            },
                            dismissButton = {
                                TextButton(onClick = { showReportDialog = false }) { Text(stringResource(com.eventos.banana.R.string.common_cancel)) }
                            }
                        )
                    }
                }
            }

            if (post.replyToNickname != null) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.5f),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(Modifier.padding(8.dp)) {
                        Text(
                            "@${post.replyToNickname}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            post.replyToContent ?: "Imagen",
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                        )
                    }
                }
            }

            if (post.content.isNotBlank()) {
                val annotated = buildAnnotatedString {
                    val regex = Regex("@(\\S+)")
                    var lastIndex = 0
                    regex.findAll(post.content).forEach { match ->
                        append(post.content.substring(lastIndex, match.range.first))
                        val mention = match.value
                        pushStringAnnotation("mention", mention.removePrefix("@"))
                        withStyle(SpanStyle(color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)) {
                            append(mention)
                        }
                        pop()
                        lastIndex = match.range.last + 1
                    }
                    if (lastIndex < post.content.length) {
                        append(post.content.substring(lastIndex))
                    }
                }
                ClickableText(
                    text = annotated,
                    style = MaterialTheme.typography.bodyMedium,
                    onClick = { offset ->
                        annotated.getStringAnnotations("mention", offset, offset).firstOrNull()?.let {
                            onMentionClick(it.item)
                        }
                    }
                )
                Spacer(Modifier.height(8.dp))
            }

            post.imageUrl?.let { url ->
                var showFullscreenImage by remember { mutableStateOf(false) }

                AsyncImage(
                    model = ImageRequest.Builder(LocalContext.current)
                        .data(url)
                        .crossfade(true)
                        .build(),
                    contentDescription = "Post image",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(200.dp)
                        .clip(MaterialTheme.shapes.medium)
                        .clickable { showFullscreenImage = true }
                )

                if (showFullscreenImage) {
                    Dialog(onDismissRequest = { showFullscreenImage = false }) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            AsyncImage(
                                model = ImageRequest.Builder(LocalContext.current)
                                    .data(url)
                                    .crossfade(true)
                                    .build(),
                                contentDescription = stringResource(com.eventos.banana.R.string.feed_full_image),
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clickable { showFullscreenImage = false }
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = { onReply() },
                    contentPadding = PaddingValues(0.dp),
                    modifier = Modifier.height(32.dp)
                ) {
                    Text("Responder", style = MaterialTheme.typography.labelLarge)
                }

                Text(
                    text = post.timestampAsDate?.let { DateTimeFormatter.ofPattern("dd/MM HH:mm", Locale.getDefault()).format(Instant.ofEpochMilli(it.time).atZone(ZoneId.systemDefault()).toLocalDateTime()) } ?: "",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.Gray
                )
            }
        }
    }
}
