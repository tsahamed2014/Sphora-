package com.example.ui.feed

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DynamicFeed
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.PlayCircleFilled
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.data.firebase.ProcessedMedia
import com.example.data.model.Bookmark
import com.example.data.model.Comment
import com.example.data.model.FeedSortMode
import com.example.data.model.PlatformSettings
import com.example.data.model.Post
import com.example.data.model.Reaction
import com.example.data.model.Story
import com.example.data.model.StoryView
import com.example.data.model.UserProfile
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorBanner
import com.example.ui.components.LoadingSkeletonList
import com.example.ui.components.PostCard
import com.example.ui.components.ReportContentDialog
import com.example.ui.components.SafeVideoPlayer
import com.example.ui.components.UserAvatar
import com.example.ui.components.formatRelativeTime
import com.example.ui.state.UiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeFeedScreen(
    currentUser: UserProfile,
    isAdmin: Boolean,
    postsState: UiState<List<Post>>,
    storiesState: UiState<List<Story>>,
    commentsState: UiState<List<Comment>>,
    storyViews: List<StoryView>,
    myReactions: Map<String, Reaction>,
    myBookmarks: List<Bookmark>,
    sortMode: FeedSortMode,
    settings: PlatformSettings,
    uploadProgress: Float?,
    isBusy: Boolean,
    onSelectSortMode: (FeedSortMode) -> Unit,
    onLoadMore: () -> Unit,
    onOpenMessages: () -> Unit,
    onOpenAdmin: () -> Unit,
    onAuthorClick: (String) -> Unit,
    onHashtagClick: (String) -> Unit,
    onReact: (String, String, String, String) -> Unit,
    onOpenComments: (String, String) -> Unit,
    onCloseComments: () -> Unit,
    onSubmitComment: (String, String, String, String, String, () -> Unit) -> Unit,
    onDeleteComment: (Comment) -> Unit = {},
    onShare: (String, String) -> Unit,
    onToggleSave: (Post, Boolean) -> Unit,
    onDeletePost: (Post) -> Unit,
    onReport: (String, String, String, String, String) -> Unit,
    onProcessMedia: (Uri, (ProcessedMedia) -> Unit) -> Unit,
    onProcessMediaList: (List<Uri>, (ProcessedMedia) -> Unit, (Uri) -> Unit) -> Unit = { uris, onOk, _ ->
        uris.firstOrNull()?.let { onProcessMedia(it, onOk) }
    },
    onPublishPost: (String, List<String>, String, String, String, () -> Unit) -> Unit,
    onOpenStory: (Story) -> Unit,
    onPublishStory: (String, String, String, () -> Unit) -> Unit,
    onReplyStory: (Story, String, () -> Unit) -> Unit = { _, _, _ -> }
) {
    var showCreatePost by remember { mutableStateOf(false) }
    var showCreateStory by remember { mutableStateOf(false) }
    var activeStory by remember { mutableStateOf<Story?>(null) }
    var commentTargetPost by remember { mutableStateOf<Post?>(null) }
    var reportPost by remember { mutableStateOf<Post?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = settings.appName.ifBlank { "Sphora" },
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                ),
                actions = {
                    if (isAdmin) {
                        IconButton(
                            onClick = onOpenAdmin,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("admin_entry_button")
                        ) {
                            Icon(
                                Icons.Filled.AdminPanelSettings,
                                contentDescription = "Admin Dashboard",
                                tint = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                    IconButton(
                        onClick = onOpenMessages,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("messages_entry_button")
                    ) {
                        Icon(
                            Icons.Filled.Forum,
                            contentDescription = "Direct Messages"
                        )
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showCreatePost = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("create_post_fab")
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Create post")
            }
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
                contentPadding = PaddingValues(bottom = 88.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Everyone's Stories Strip
                item {
                    val stories = (storiesState as? UiState.Success)?.data ?: emptyList()
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Stories",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Public,
                                        contentDescription = null,
                                        modifier = Modifier.size(12.dp),
                                        tint = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                    Text(
                                        text = if (stories.isNotEmpty()) {
                                            "Everyone • ${stories.size} active"
                                        } else {
                                            "Everyone • 24h"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                }
                            }
                        }

                        if (storiesState is UiState.Error) {
                            Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                                ErrorBanner(storiesState.message)
                            }
                        }

                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            modifier = Modifier.testTag("stories_row")
                        ) {
                            item {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .clickable { showCreateStory = true }
                                        .testTag("add_story_button")
                                ) {
                                    Box(contentAlignment = Alignment.BottomEnd) {
                                        UserAvatar(
                                            avatarUrl = currentUser.avatarUrl,
                                            displayName = currentUser.displayName,
                                            size = 62.dp
                                        )
                                        Box(
                                            modifier = Modifier
                                                .size(22.dp)
                                                .clip(CircleShape)
                                                .background(MaterialTheme.colorScheme.primary),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                Icons.Filled.Add,
                                                contentDescription = "Add Story",
                                                tint = Color.White,
                                                modifier = Modifier.size(15.dp)
                                            )
                                        }
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    Text("Your Story", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                            items(stories, key = { it.id }) { story ->
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .clickable {
                                            onOpenStory(story)
                                            activeStory = story
                                        }
                                        .testTag("story_bubble_${story.id}")
                                ) {
                                    UserAvatar(
                                        avatarUrl = story.authorAvatarUrl,
                                        displayName = story.authorName,
                                        size = 62.dp,
                                        showStoryRing = true
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = if (story.authorId == currentUser.userId) "You" else story.authorUsername,
                                        style = MaterialTheme.typography.labelMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.width(68.dp),
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    }
                }

                // Sort Chips
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FeedSortMode.entries.forEach { mode ->
                            FilterChip(
                                selected = sortMode == mode,
                                onClick = { onSelectSortMode(mode) },
                                label = { Text(mode.label) }
                            )
                        }
                    }
                }

                when (postsState) {
                    is UiState.Loading -> {
                        item { LoadingSkeletonList(3) }
                    }
                    is UiState.Error -> {
                        item { ErrorBanner(postsState.message) }
                    }
                    is UiState.Success -> {
                        val posts = postsState.data
                        if (posts.isEmpty()) {
                            item {
                                EmptyStateCard(
                                    icon = Icons.Filled.DynamicFeed,
                                    title = "Your feed is ready",
                                    subtitle = "Publish a post, photo carousel, or video—or follow creators in Explore.",
                                    actionLabel = "Create First Post",
                                    onAction = { showCreatePost = true }
                                )
                            }
                        } else {
                            items(posts, key = { it.id }) { post ->
                                val reaction = myReactions["post_${post.id}"]
                                val isSaved = myBookmarks.any { it.targetType == "post" && it.targetId == post.id }
                                Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                                    PostCard(
                                        post = post,
                                        currentUserId = currentUser.userId,
                                        myReaction = reaction,
                                        isSaved = isSaved,
                                        onAuthorClick = onAuthorClick,
                                        onReact = { kind -> onReact("post", post.id, post.authorId, kind) },
                                        onOpenComments = {
                                            onOpenComments("post", post.id)
                                            commentTargetPost = post
                                        },
                                        onShare = { onShare("post", post.id) },
                                        onToggleSave = { onToggleSave(post, isSaved) },
                                        onDelete = { onDeletePost(post) },
                                        onReport = { reportPost = post },
                                        onHashtagClick = onHashtagClick
                                    )
                                }
                            }
                            item {
                                OutlinedButton(
                                    onClick = onLoadMore,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp)
                                ) {
                                    Text("Load more posts")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreatePost) {
        CreatePostSheet(
            categories = settings.categories,
            uploadProgress = uploadProgress,
            isBusy = isBusy,
            onDismiss = { showCreatePost = false },
            onProcessMediaList = onProcessMediaList,
            onPublish = { caption, urls, type, cat, vis ->
                onPublishPost(caption, urls, type, cat, vis) {
                    showCreatePost = false
                }
            }
        )
    }

    if (showCreateStory) {
        CreateStoryDialog(
            uploadProgress = uploadProgress,
            isBusy = isBusy,
            onDismiss = { showCreateStory = false },
            onProcessMedia = onProcessMedia,
            onPublish = { url, type, caption ->
                onPublishStory(url, type, caption) {
                    showCreateStory = false
                }
            }
        )
    }

    activeStory?.let { story ->
        val allStories = (storiesState as? UiState.Success)?.data.orEmpty()
        val currentIdx = allStories.indexOfFirst { it.id == story.id }.let { if (it >= 0) it else 0 }
        val resolvedStory = allStories.getOrNull(currentIdx) ?: story
        StoryViewerDialog(
            story = resolvedStory,
            isOwner = resolvedStory.authorId == currentUser.userId,
            viewers = storyViews,
            storyIndex = currentIdx,
            totalStories = allStories.size.coerceAtLeast(1),
            hasPrevious = currentIdx > 0,
            hasNext = currentIdx < allStories.lastIndex,
            onPreviousStory = {
                if (currentIdx > 0) {
                    val prev = allStories[currentIdx - 1]
                    onOpenStory(prev)
                    activeStory = prev
                }
            },
            onNextStory = {
                if (currentIdx < allStories.lastIndex) {
                    val next = allStories[currentIdx + 1]
                    onOpenStory(next)
                    activeStory = next
                }
            },
            onAuthorClick = { authorId ->
                activeStory = null
                onAuthorClick(authorId)
            },
            onReact = { kind -> onReact("story", resolvedStory.id, resolvedStory.authorId, kind) },
            onReply = { text, done -> onReplyStory(resolvedStory, text, done) },
            onDismiss = { activeStory = null }
        )
    }

    commentTargetPost?.let { post ->
        CommentsBottomSheet(
            targetTitle = "Comments on @${post.authorUsername}'s post",
            commentsState = commentsState,
            currentUserId = currentUser.userId,
            onDismiss = {
                onCloseComments()
                commentTargetPost = null
            },
            onSendComment = { parentId, text, done ->
                onSubmitComment("post", post.id, post.authorId, parentId, text, done)
            },
            onDeleteComment = onDeleteComment
        )
    }

    reportPost?.let { post ->
        ReportContentDialog(
            targetLabel = "post",
            onDismiss = { reportPost = null },
            onSubmit = { reason, details ->
                onReport("post", post.id, post.authorId, reason, details)
                reportPost = null
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreatePostSheet(
    categories: List<String>,
    uploadProgress: Float?,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onProcessMediaList: (List<Uri>, (ProcessedMedia) -> Unit, (Uri) -> Unit) -> Unit,
    onPublish: (caption: String, mediaUrls: List<String>, mediaType: String, category: String, visibility: String) -> Unit
) {
    var caption by remember { mutableStateOf("") }
    val selectedMedia = remember { mutableStateListOf<ProcessedMedia>() }
    var mediaType by remember { mutableStateOf("text") }
    var selectedCategory by remember { mutableStateOf(categories.firstOrNull() ?: "General") }
    var visibility by remember { mutableStateOf("public") }
    var lastFailedUri by remember { mutableStateOf<Uri?>(null) }

    val multiMediaPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 5)
    ) { uris ->
        if (uris.isNotEmpty()) {
            lastFailedUri = null
            onProcessMediaList(
                uris,
                { processed ->
                    selectedMedia.add(processed)
                    mediaType = if (selectedMedia.any { it.mediaType == "video" }) "video" else "image"
                },
                { failedUri ->
                    lastFailedUri = failedUri
                }
            )
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Create Post", style = MaterialTheme.typography.headlineSmall)

            OutlinedTextField(
                value = caption,
                onValueChange = { caption = it.take(2000) },
                label = { Text("What's on your mind? Add #hashtags") },
                minLines = 3,
                maxLines = 6,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("post_caption_input")
            )

            if (uploadProgress != null) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Validating & compressing media...", style = MaterialTheme.typography.labelMedium)
                    LinearProgressIndicator(progress = { uploadProgress }, modifier = Modifier.fillMaxWidth())
                }
            }

            if (selectedMedia.isNotEmpty()) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(selectedMedia, key = { it.mediaUrl }) { media ->
                        val previewModel = media.thumbnailUrl.ifBlank { media.mediaUrl }
                        Box(
                            modifier = Modifier
                                .size(92.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                        ) {
                            AsyncImage(
                                model = previewModel,
                                contentDescription = "Selected media preview",
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop
                            )
                            if (media.mediaType == "video") {
                                Icon(
                                    imageVector = Icons.Filled.PlayCircleFilled,
                                    contentDescription = "Video attachment",
                                    tint = Color.White,
                                    modifier = Modifier
                                        .align(Alignment.Center)
                                        .size(30.dp)
                                )
                            }
                            IconButton(
                                onClick = {
                                    selectedMedia.remove(media)
                                    mediaType = when {
                                        selectedMedia.isEmpty() -> "text"
                                        selectedMedia.any { it.mediaType == "video" } -> "video"
                                        else -> "image"
                                    }
                                },
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .size(26.dp)
                                    .background(Color.Black.copy(alpha = 0.6f), CircleShape)
                            ) {
                                Icon(Icons.Filled.Close, contentDescription = "Remove", tint = Color.White, modifier = Modifier.size(14.dp))
                            }
                        }
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = {
                        multiMediaPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                        )
                    },
                    modifier = Modifier.testTag("pick_post_media_button")
                ) {
                    Icon(Icons.Filled.AddPhotoAlternate, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Photos / Video")
                }

                if (lastFailedUri != null && uploadProgress == null) {
                    OutlinedButton(onClick = {
                        lastFailedUri?.let { uri ->
                            onProcessMediaList(
                                listOf(uri),
                                { processed ->
                                    lastFailedUri = null
                                    selectedMedia.add(processed)
                                    mediaType = if (selectedMedia.any { it.mediaType == "video" }) "video" else "image"
                                },
                                { failed -> lastFailedUri = failed }
                            )
                        }
                    }) {
                        Icon(Icons.Filled.Refresh, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text("Retry")
                    }
                }
            }

            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                categories.take(8).forEach { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = cat },
                        label = { Text(cat) }
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("public" to "Public", "followers" to "Followers", "private" to "Only Me").forEach { (key, label) ->
                    FilterChip(
                        selected = visibility == key,
                        onClick = { visibility = key },
                        label = { Text(label) }
                    )
                }
            }

            Button(
                onClick = {
                    onPublish(caption, selectedMedia.map { it.mediaUrl }, mediaType, selectedCategory, visibility)
                },
                enabled = !isBusy && uploadProgress == null && (caption.isNotBlank() || selectedMedia.isNotEmpty()),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("publish_post_button"),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text(if (isBusy) "Publishing..." else "Publish Post")
            }
            Spacer(Modifier.height(18.dp))
        }
    }
}

private val STORY_BG_PREFIX = "sphora://story-bg/"

private fun storyGradientColors(bgUrl: String): List<Color> = when (bgUrl.removePrefix(STORY_BG_PREFIX)) {
    "sunset" -> listOf(Color(0xFFFF5F6D), Color(0xFFFFC371))
    "ocean" -> listOf(Color(0xFF2193B0), Color(0xFF6DD5ED))
    "emerald" -> listOf(Color(0xFF11998E), Color(0xFF38EF7D))
    else -> listOf(Color(0xFF6366F1), Color(0xFFEC4899))
}

@Composable
fun CreateStoryDialog(
    uploadProgress: Float?,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onProcessMedia: (Uri, (ProcessedMedia) -> Unit) -> Unit,
    onPublish: (mediaUrl: String, mediaType: String, caption: String) -> Unit
) {
    var mediaUrl by remember { mutableStateOf("") }
    var previewUrl by remember { mutableStateOf("") }
    var mediaType by remember { mutableStateOf("image") }
    var caption by remember { mutableStateOf("") }

    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onProcessMedia(uri) { processed ->
                mediaUrl = processed.mediaUrl
                previewUrl = processed.thumbnailUrl.ifBlank { processed.mediaUrl }
                mediaType = processed.mediaType
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Share 24-Hour Public Story") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Visible to everyone on Sphora for 24 hours.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedButton(
                    onClick = {
                        picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.AddPhotoAlternate, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        if (mediaUrl.isBlank() || mediaUrl.startsWith(STORY_BG_PREFIX)) "Pick Story Photo or Video"
                        else "Change Story Media"
                    )
                }

                Text(
                    text = "Or pick a quick card style:",
                    style = MaterialTheme.typography.labelMedium
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        "sunset" to "Sunset",
                        "ocean" to "Ocean",
                        "emerald" to "Emerald",
                        "midnight" to "Sphora"
                    ).forEach { (key, label) ->
                        val cardUrl = "$STORY_BG_PREFIX$key"
                        FilterChip(
                            selected = mediaUrl == cardUrl,
                            onClick = {
                                mediaUrl = cardUrl
                                previewUrl = cardUrl
                                mediaType = "image"
                            },
                            label = { Text(label) }
                        )
                    }
                }

                if (uploadProgress != null) {
                    LinearProgressIndicator(progress = { uploadProgress }, modifier = Modifier.fillMaxWidth())
                }

                if (previewUrl.isNotBlank()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp)
                            .clip(RoundedCornerShape(14.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (previewUrl.startsWith(STORY_BG_PREFIX)) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Brush.linearGradient(storyGradientColors(previewUrl))),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = caption.ifBlank { "Your story text appears here" },
                                    color = Color.White,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(16.dp)
                                )
                            }
                        } else {
                            AsyncImage(
                                model = previewUrl,
                                contentDescription = "Story preview",
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop
                            )
                            if (mediaType == "video") {
                                Icon(
                                    imageVector = Icons.Filled.PlayCircleFilled,
                                    contentDescription = "Video story",
                                    tint = Color.White,
                                    modifier = Modifier
                                        .align(Alignment.Center)
                                        .size(36.dp)
                                )
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = caption,
                    onValueChange = { caption = it.take(300) },
                    label = { Text("Caption / Story text") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            val canShare = !isBusy && uploadProgress == null &&
                (mediaUrl.isNotBlank() && (!mediaUrl.startsWith(STORY_BG_PREFIX) || caption.isNotBlank()))
            Button(
                onClick = { onPublish(mediaUrl, mediaType, caption) },
                enabled = canShare
            ) {
                Text("Share Story")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun StoryViewerDialog(
    story: Story,
    isOwner: Boolean,
    viewers: List<StoryView>,
    storyIndex: Int = 0,
    totalStories: Int = 1,
    hasPrevious: Boolean = false,
    hasNext: Boolean = false,
    onPreviousStory: () -> Unit = {},
    onNextStory: () -> Unit = {},
    onAuthorClick: (String) -> Unit = {},
    onReact: (String) -> Unit,
    onReply: (String, () -> Unit) -> Unit = { _, _ -> },
    onDismiss: () -> Unit
) {
    var replyText by remember(story.id) { mutableStateOf("") }
    var imageLoadFailed by remember(story.id) { mutableStateOf(false) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
        ) {
            if (story.mediaUrl.startsWith(STORY_BG_PREFIX) || imageLoadFailed) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Brush.linearGradient(storyGradientColors(story.mediaUrl))),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = story.caption.ifBlank { "@${story.authorUsername}'s Story" },
                            color = Color.White,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                        if (imageLoadFailed) {
                            Text(
                                text = "Media unavailable on this device",
                                color = Color.White.copy(alpha = 0.78f),
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                }
            } else if (story.mediaType == "video") {
                SafeVideoPlayer(
                    videoUrl = story.mediaUrl,
                    autoPlay = true,
                    looping = true,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                AsyncImage(
                    model = story.mediaUrl,
                    contentDescription = "Story from ${story.authorName}",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Fit,
                    onError = { imageLoadFailed = true }
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 28.dp)
                    .align(Alignment.TopCenter),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (totalStories > 1) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        repeat(totalStories) { idx ->
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(3.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(
                                        if (idx <= storyIndex) Color.White
                                        else Color.White.copy(alpha = 0.3f)
                                    )
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .weight(1f)
                            .clickable { onAuthorClick(story.authorId) }
                    ) {
                        UserAvatar(avatarUrl = story.authorAvatarUrl, displayName = story.authorName, size = 38.dp)
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                "${story.authorName} (@${story.authorUsername})",
                                color = Color.White,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                "${formatRelativeTime(story.createdAt)} • ${storyIndex + 1}/$totalStories",
                                color = Color.LightGray,
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }
                    if (hasPrevious) {
                        IconButton(onClick = onPreviousStory, modifier = Modifier.testTag("story_prev_button")) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Previous story", tint = Color.White)
                        }
                    }
                    if (hasNext) {
                        IconButton(onClick = onNextStory, modifier = Modifier.testTag("story_next_button")) {
                            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Next story", tint = Color.White)
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = "Close story", tint = Color.White)
                    }
                }
            }

            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.72f))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (story.caption.isNotBlank() && !story.mediaUrl.startsWith(STORY_BG_PREFIX)) {
                    Text(story.caption, color = Color.White, style = MaterialTheme.typography.bodyLarge)
                }
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        listOf("love" to "\u2764\uFE0F", "fire" to "\uD83D\uDD25", "haha" to "\uD83D\uDE02").forEach { (key, emoji) ->
                            Surface(
                                color = Color.White.copy(alpha = 0.16f),
                                shape = CircleShape,
                                modifier = Modifier.clickable { onReact(key) }
                            ) {
                                Text(emoji, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
                            }
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Visibility, contentDescription = "Views", tint = Color.White, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("${story.viewsCount} views", color = Color.White, style = MaterialTheme.typography.labelMedium)
                    }
                }
                if (!isOwner) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = replyText,
                            onValueChange = { replyText = it.take(300) },
                            placeholder = { Text("Reply to @${story.authorUsername}...", color = Color.LightGray) },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("story_reply_input")
                        )
                        IconButton(
                            onClick = {
                                val clean = replyText.trim()
                                if (clean.isNotEmpty()) {
                                    onReply(clean) { replyText = "" }
                                }
                            },
                            enabled = replyText.isNotBlank(),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("story_reply_send_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send story reply", tint = Color.White)
                        }
                    }
                }
                if (isOwner && viewers.isNotEmpty()) {
                    HorizontalDivider(color = Color.White.copy(alpha = 0.2f))
                    Text(
                        text = "Viewers: ${viewers.joinToString { "@${it.viewerUsername}" }}",
                        color = Color.LightGray,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CommentsBottomSheet(
    targetTitle: String,
    commentsState: UiState<List<Comment>>,
    currentUserId: String = "",
    onDismiss: () -> Unit,
    onSendComment: (parentCommentId: String, text: String, onDone: () -> Unit) -> Unit,
    onDeleteComment: ((Comment) -> Unit)? = null
) {
    var commentText by remember { mutableStateOf("") }
    var replyingTo by remember { mutableStateOf<Comment?>(null) }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(targetTitle, style = MaterialTheme.typography.titleLarge)

            when (commentsState) {
                is UiState.Loading -> LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                is UiState.Error -> ErrorBanner(commentsState.message)
                is UiState.Success -> {
                    val all = commentsState.data
                    val topLevel = all.filter { it.parentCommentId.isBlank() }
                    val repliesByParent = all.filter { it.parentCommentId.isNotBlank() }.groupBy { it.parentCommentId }

                    if (all.isEmpty()) {
                        Text(
                            "No comments yet. Start the conversation!",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 12.dp)
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(260.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(topLevel, key = { it.id }) { comment ->
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    CommentItemRow(
                                        comment = comment,
                                        canDelete = currentUserId.isNotBlank() && comment.authorId == currentUserId && onDeleteComment != null,
                                        onReply = { replyingTo = comment },
                                        onDelete = { onDeleteComment?.invoke(comment) }
                                    )
                                    repliesByParent[comment.id].orEmpty().forEach { reply ->
                                        Box(modifier = Modifier.padding(start = 34.dp)) {
                                            CommentItemRow(
                                                comment = reply,
                                                canDelete = currentUserId.isNotBlank() && reply.authorId == currentUserId && onDeleteComment != null,
                                                onReply = { replyingTo = comment },
                                                onDelete = { onDeleteComment?.invoke(reply) }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (replyingTo != null) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Replying to @${replyingTo?.authorUsername}",
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { replyingTo = null }, modifier = Modifier.size(24.dp)) {
                            Icon(Icons.Filled.Close, contentDescription = "Cancel reply", modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = commentText,
                    onValueChange = { commentText = it.take(1000) },
                    label = { Text(if (replyingTo != null) "Write a reply..." else "Add a comment...") },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("comment_input")
                )
                IconButton(
                    onClick = {
                        val text = commentText
                        val parentId = replyingTo?.id ?: ""
                        if (text.isNotBlank()) {
                            onSendComment(parentId, text) {
                                commentText = ""
                                replyingTo = null
                            }
                        }
                    },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("comment_send_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send comment", tint = MaterialTheme.colorScheme.primary)
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun CommentItemRow(
    comment: Comment,
    canDelete: Boolean,
    onReply: () -> Unit,
    onDelete: () -> Unit
) {
    Row(verticalAlignment = Alignment.Top) {
        UserAvatar(avatarUrl = comment.authorAvatarUrl, displayName = comment.authorName, size = 32.dp)
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("@${comment.authorUsername}", style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.width(6.dp))
                Text(formatRelativeTime(comment.createdAt), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(comment.text, style = MaterialTheme.typography.bodyMedium)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(top = 2.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.clickable(onClick = onReply)
                ) {
                    Icon(Icons.AutoMirrored.Filled.Reply, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(4.dp))
                    Text("Reply", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                }
                if (canDelete) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clickable(onClick = onDelete)
                            .testTag("delete_comment_${comment.id}")
                    ) {
                        Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete comment", modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.error)
                        Spacer(Modifier.width(3.dp))
                        Text("Delete", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}
