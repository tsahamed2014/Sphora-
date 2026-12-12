package com.example.ui.messaging

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.firebase.ProcessedMedia
import com.example.data.model.Conversation
import com.example.data.model.DirectMessage
import com.example.data.model.UserProfile
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorBanner
import com.example.ui.components.LoadingSkeletonList
import com.example.ui.components.ReportContentDialog
import com.example.ui.components.SafeVideoPlayer
import com.example.ui.components.UserAvatar
import com.example.ui.components.formatRelativeTime
import com.example.ui.state.UiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConversationsScreen(
    currentUserId: String,
    conversationsState: UiState<List<Conversation>>,
    allUsers: List<UserProfile>,
    onBack: () -> Unit,
    onOpenConversation: (Conversation, UserProfile?) -> Unit,
    onStartChatWithUser: (UserProfile) -> Unit
) {
    BackHandler(onBack = onBack)

    val userMap = remember(allUsers) { allUsers.associateBy { it.userId } }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Direct Messages") },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.minimumInteractiveComponentSize()) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when (conversationsState) {
                    is UiState.Loading -> item { LoadingSkeletonList(3) }
                    is UiState.Error -> item { ErrorBanner(conversationsState.message) }
                    is UiState.Success -> {
                        val convs = conversationsState.data
                        if (convs.isEmpty()) {
                            item {
                                EmptyStateCard(
                                    icon = Icons.AutoMirrored.Filled.Chat,
                                    title = "No conversations yet",
                                    subtitle = "Select any creator below to start a real-time 1:1 chat."
                                )
                            }
                        } else {
                            items(convs, key = { it.id }) { conv ->
                                val otherUid = conv.participantIds.firstOrNull { it != currentUserId } ?: ""
                                val other = userMap[otherUid]
                                Card(
                                    shape = RoundedCornerShape(18.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onOpenConversation(conv, other) }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        UserAvatar(
                                            avatarUrl = other?.avatarUrl ?: "",
                                            displayName = other?.displayName ?: conv.otherDisplayInfo,
                                            size = 48.dp,
                                            onlineDot = other?.onlineStatus == "online"
                                        )
                                        Spacer(Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = other?.displayName ?: conv.otherDisplayInfo.ifBlank { "Conversation" },
                                                style = MaterialTheme.typography.titleSmall
                                            )
                                            Text(
                                                text = conv.lastMessage.ifBlank { "Tap to start chatting" },
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Text(
                                            text = formatRelativeTime(conv.updatedAt),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                val otherUsers = allUsers.filter { it.userId != currentUserId }
                if (otherUsers.isNotEmpty()) {
                    item {
                        Spacer(Modifier.height(8.dp))
                        Text("Start a New Chat", style = MaterialTheme.typography.titleMedium)
                    }
                    items(otherUsers.take(12), key = { "new_${it.userId}" }) { user ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onStartChatWithUser(user) }
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                UserAvatar(
                                    avatarUrl = user.avatarUrl,
                                    displayName = user.displayName,
                                    size = 38.dp,
                                    onlineDot = user.onlineStatus == "online"
                                )
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(user.displayName, style = MaterialTheme.typography.titleSmall)
                                    Text("@${user.username}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text(
                                    text = if (user.onlineStatus == "online") "Online" else "Offline",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (user.onlineStatus == "online") Color(0xFF10B981) else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(
    currentUserId: String,
    conversation: Conversation?,
    otherUser: UserProfile?,
    messagesState: UiState<List<DirectMessage>>,
    uploadProgress: Float?,
    onBack: () -> Unit,
    onMarkRead: (List<DirectMessage>) -> Unit,
    onProcessMedia: (Uri, (ProcessedMedia) -> Unit) -> Unit,
    onSendMessage: (text: String, mediaUrl: String, mediaType: String, done: () -> Unit) -> Unit,
    onToggleBlock: (Conversation) -> Unit,
    onReportUser: (String, String, String) -> Unit
) {
    BackHandler(onBack = onBack)

    var messageText by remember { mutableStateOf("") }
    var pendingMediaUrl by remember { mutableStateOf("") }
    var pendingThumbUrl by remember { mutableStateOf("") }
    var pendingMediaType by remember { mutableStateOf("text") }
    var showMenu by remember { mutableStateOf(false) }
    var showReport by remember { mutableStateOf(false) }

    val mediaPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onProcessMedia(uri) { processed ->
                pendingMediaUrl = processed.mediaUrl
                pendingThumbUrl = processed.thumbnailUrl.ifBlank { processed.mediaUrl }
                pendingMediaType = processed.mediaType
            }
        }
    }

    val isBlocked = conversation?.blockedByUids?.isNotEmpty() == true
    val recipientId = otherUser?.userId
        ?: conversation?.participantIds?.firstOrNull { it != currentUserId }
        ?: ""

    LaunchedEffect(messagesState) {
        if (messagesState is UiState.Success) {
            onMarkRead(messagesState.data)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        UserAvatar(
                            avatarUrl = otherUser?.avatarUrl ?: "",
                            displayName = otherUser?.displayName ?: "Chat",
                            size = 36.dp,
                            onlineDot = otherUser?.onlineStatus == "online"
                        )
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                text = otherUser?.displayName ?: "Direct Chat",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = if (otherUser?.onlineStatus == "online") "Active now" else "Offline",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.minimumInteractiveComponentSize()) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    Box {
                        IconButton(onClick = { showMenu = true }) {
                            Icon(Icons.Filled.MoreVert, contentDescription = "Chat options")
                        }
                        DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                            if (conversation != null) {
                                DropdownMenuItem(
                                    text = { Text(if (currentUserId in conversation.blockedByUids) "Unblock user" else "Block user") },
                                    leadingIcon = { Icon(Icons.Filled.Block, contentDescription = null) },
                                    onClick = {
                                        showMenu = false
                                        onToggleBlock(conversation)
                                    }
                                )
                            }
                            if (recipientId.isNotBlank()) {
                                DropdownMenuItem(
                                    text = { Text("Report user") },
                                    leadingIcon = { Icon(Icons.Filled.Flag, contentDescription = null) },
                                    onClick = {
                                        showMenu = false
                                        showReport = true
                                    }
                                )
                            }
                        }
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .widthIn(max = 720.dp)
        ) {
            Box(modifier = Modifier.weight(1f)) {
                when (messagesState) {
                    is UiState.Loading -> LoadingSkeletonList(2)
                    is UiState.Error -> ErrorBanner(messagesState.message)
                    is UiState.Success -> {
                        val msgs = messagesState.data
                        if (msgs.isEmpty()) {
                            EmptyStateCard(
                                icon = Icons.AutoMirrored.Filled.Chat,
                                title = "Say hello!",
                                subtitle = "Send a message, photo, or video clip."
                            )
                        } else {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(msgs, key = { it.id }) { msg ->
                                    val isMine = msg.senderId == currentUserId
                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalAlignment = if (isMine) Alignment.End else Alignment.Start
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(18.dp),
                                            color = if (isMine) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                                            modifier = Modifier.widthIn(max = 300.dp)
                                        ) {
                                            Column(modifier = Modifier.padding(12.dp)) {
                                                if (msg.mediaUrl.isNotBlank()) {
                                                    if (msg.mediaType == "video") {
                                                        SafeVideoPlayer(
                                                            videoUrl = msg.mediaUrl,
                                                            autoPlay = false,
                                                            looping = false,
                                                            modifier = Modifier
                                                                .fillMaxWidth()
                                                                .height(150.dp)
                                                                .clip(RoundedCornerShape(12.dp))
                                                        )
                                                    } else {
                                                        AsyncImage(
                                                            model = msg.mediaUrl,
                                                            contentDescription = "Chat media",
                                                            modifier = Modifier
                                                                .fillMaxWidth()
                                                                .height(160.dp)
                                                                .clip(RoundedCornerShape(12.dp)),
                                                            contentScale = ContentScale.Crop
                                                        )
                                                    }
                                                    Spacer(Modifier.height(6.dp))
                                                }
                                                if (msg.text.isNotBlank()) {
                                                    Text(
                                                        text = msg.text,
                                                        color = if (isMine) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                                        style = MaterialTheme.typography.bodyMedium
                                                    )
                                                }
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.End,
                                                    modifier = Modifier.padding(top = 4.dp)
                                                ) {
                                                    Text(
                                                        text = formatRelativeTime(msg.createdAt),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = if (isMine) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.8f) else MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                    if (isMine) {
                                                        Spacer(Modifier.width(4.dp))
                                                        Icon(
                                                            imageVector = Icons.Filled.DoneAll,
                                                            contentDescription = msg.readStatus,
                                                            tint = if (msg.readStatus == "read") Color(0xFF22D3EE) else MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.7f),
                                                            modifier = Modifier.size(14.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (uploadProgress != null) {
                LinearProgressIndicator(progress = { uploadProgress }, modifier = Modifier.fillMaxWidth())
            }

            if (pendingMediaUrl.isNotBlank()) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AsyncImage(
                        model = pendingThumbUrl.ifBlank { pendingMediaUrl },
                        contentDescription = "Attachment preview",
                        modifier = Modifier
                            .size(56.dp)
                            .clip(RoundedCornerShape(10.dp)),
                        contentScale = ContentScale.Crop
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (pendingMediaType == "video") "Video attachment ready" else "Photo attachment ready",
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }

            if (isBlocked) {
                Surface(
                    color = MaterialTheme.colorScheme.error.copy(alpha = 0.14f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        "Messaging is paused because this conversation is blocked.",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(
                        onClick = {
                            mediaPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
                        },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(Icons.Filled.AddPhotoAlternate, contentDescription = "Attach media")
                    }
                    OutlinedTextField(
                        value = messageText,
                        onValueChange = { messageText = it.take(2000) },
                        placeholder = { Text("Message...") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("chat_message_input")
                    )
                    IconButton(
                        onClick = {
                            val text = messageText
                            val mUrl = pendingMediaUrl
                            val mType = pendingMediaType
                            if (text.isNotBlank() || mUrl.isNotBlank()) {
                                onSendMessage(text, mUrl, mType) {
                                    messageText = ""
                                    pendingMediaUrl = ""
                                    pendingThumbUrl = ""
                                    pendingMediaType = "text"
                                }
                            }
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("chat_send_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send", tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
    }

    if (showReport && recipientId.isNotBlank()) {
        ReportContentDialog(
            targetLabel = "user",
            onDismiss = { showReport = false },
            onSubmit = { reason, details ->
                onReportUser(recipientId, reason, details)
                showReport = false
            }
        )
    }
}
