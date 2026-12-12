package com.example.ui.reels

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.firebase.ProcessedMedia
import com.example.data.model.Bookmark
import com.example.data.model.Comment
import com.example.data.model.FollowingEdge
import com.example.data.model.Reaction
import com.example.data.model.Reel
import com.example.data.model.UserProfile
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorBanner
import com.example.ui.components.LoadingSkeletonList
import com.example.ui.components.ReportContentDialog
import com.example.ui.components.SafeVideoPlayer
import com.example.ui.components.UserAvatar
import com.example.ui.feed.CommentsBottomSheet
import com.example.ui.state.UiState

@Composable
fun ReelsScreen(
    currentUser: UserProfile,
    reelsState: UiState<List<Reel>>,
    commentsState: UiState<List<Comment>>,
    myReactions: Map<String, Reaction>,
    myBookmarks: List<Bookmark>,
    following: List<FollowingEdge>,
    uploadProgress: Float?,
    isBusy: Boolean,
    onViewReel: (String) -> Unit,
    onReact: (Reel) -> Unit,
    onOpenComments: (String) -> Unit,
    onCloseComments: () -> Unit,
    onSubmitComment: (String, String, String, String, () -> Unit) -> Unit,
    onDeleteComment: (Comment) -> Unit = {},
    onShare: (Reel) -> Unit,
    onToggleSave: (Reel, Boolean) -> Unit,
    onFollowAuthor: (Reel) -> Unit,
    onReport: (Reel, String, String) -> Unit,
    onProcessMedia: (Uri, (ProcessedMedia) -> Unit) -> Unit,
    onPublishReel: (videoUrl: String, thumbnailUrl: String, caption: String, audioTitle: String, durationSec: Long, onSuccess: () -> Unit) -> Unit
) {
    val context = LocalContext.current
    var showUploadDialog by remember { mutableStateOf(false) }
    var commentReel by remember { mutableStateOf<Reel?>(null) }
    var reportReel by remember { mutableStateOf<Reel?>(null) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        when (reelsState) {
            is UiState.Loading -> LoadingSkeletonList(2)
            is UiState.Error -> ErrorBanner(reelsState.message)
            is UiState.Success -> {
                val reels = reelsState.data
                if (reels.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        EmptyStateCard(
                            icon = Icons.Filled.Movie,
                            title = "No Reels yet",
                            subtitle = "Upload a short vertical video with captions, audio title, and auto-generated thumbnail.",
                            actionLabel = "Upload Reel",
                            onAction = { showUploadDialog = true }
                        )
                    }
                } else {
                    val pagerState = rememberPagerState(pageCount = { reels.size })
                    LaunchedEffect(pagerState.currentPage, reels.size) {
                        reels.getOrNull(pagerState.currentPage)?.let { reel ->
                            onViewReel(reel.id)
                        }
                    }

                    VerticalPager(
                        state = pagerState,
                        modifier = Modifier.fillMaxSize()
                    ) { page ->
                        val reel = reels[page]
                        val isActive = pagerState.currentPage == page
                        val isLiked = myReactions.containsKey("reel_${reel.id}")
                        val isSaved = myBookmarks.any { it.targetType == "reel" && it.targetId == reel.id }
                        val isFollowing = following.any { it.targetUserId == reel.authorId }

                        ReelPageItem(
                            reel = reel,
                            isCurrentUser = reel.authorId == currentUser.userId,
                            isActive = isActive,
                            isLiked = isLiked,
                            isSaved = isSaved,
                            isFollowing = isFollowing,
                            onLike = { onReact(reel) },
                            onComment = {
                                onOpenComments(reel.id)
                                commentReel = reel
                            },
                            onShare = {
                                onShare(reel)
                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, "Watch @${reel.authorUsername}'s Reel on Sphora: socialsphere://reel/${reel.id}")
                                }
                                context.startActivity(Intent.createChooser(sendIntent, "Share Reel"))
                            },
                            onSave = { onToggleSave(reel, isSaved) },
                            onFollow = { onFollowAuthor(reel) },
                            onReport = { reportReel = reel }
                        )
                    }
                }
            }
        }

        // Top Overlay Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp)
                .align(Alignment.TopCenter),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Reels",
                style = MaterialTheme.typography.headlineSmall,
                color = Color.White
            )
            Surface(
                color = MaterialTheme.colorScheme.primary,
                shape = CircleShape,
                modifier = Modifier
                    .clickable { showUploadDialog = true }
                    .testTag("upload_reel_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.Add, contentDescription = "Upload Reel", tint = Color.White, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Create Reel", color = Color.White, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }

    if (showUploadDialog) {
        UploadReelDialog(
            uploadProgress = uploadProgress,
            isBusy = isBusy,
            onDismiss = { showUploadDialog = false },
            onProcessMedia = onProcessMedia,
            onPublish = { videoUrl, thumbUrl, caption, audio, duration ->
                onPublishReel(videoUrl, thumbUrl, caption, audio, duration) {
                    showUploadDialog = false
                }
            }
        )
    }

    commentReel?.let { reel ->
        CommentsBottomSheet(
            targetTitle = "Comments on @${reel.authorUsername}'s Reel",
            commentsState = commentsState,
            currentUserId = currentUser.userId,
            onDismiss = {
                onCloseComments()
                commentReel = null
            },
            onSendComment = { parentId, text, done ->
                onSubmitComment(reel.id, reel.authorId, parentId, text, done)
            },
            onDeleteComment = onDeleteComment
        )
    }

    reportReel?.let { reel ->
        ReportContentDialog(
            targetLabel = "Reel",
            onDismiss = { reportReel = null },
            onSubmit = { reason, details ->
                onReport(reel, reason, details)
                reportReel = null
            }
        )
    }
}

@Composable
private fun ReelPageItem(
    reel: Reel,
    isCurrentUser: Boolean,
    isActive: Boolean,
    isLiked: Boolean,
    isSaved: Boolean,
    isFollowing: Boolean,
    onLike: () -> Unit,
    onComment: () -> Unit,
    onShare: () -> Unit,
    onSave: () -> Unit,
    onFollow: () -> Unit,
    onReport: () -> Unit
) {
    var isPaused by remember { mutableStateOf(false) }
    var isMuted by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clickable { isPaused = !isPaused }
    ) {
        if (reel.videoUrl.isNotBlank()) {
            SafeVideoPlayer(
                videoUrl = reel.videoUrl,
                thumbnailUrl = reel.thumbnailUrl,
                autoPlay = true,
                looping = true,
                isPausedExternal = !isActive || isPaused,
                isMuted = isMuted,
                modifier = Modifier.fillMaxSize()
            )
        } else if (reel.thumbnailUrl.isNotBlank()) {
            AsyncImage(
                model = reel.thumbnailUrl,
                contentDescription = reel.caption,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        }

        if (isPaused) {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.55f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Filled.PlayArrow, contentDescription = "Resume", tint = Color.White, modifier = Modifier.size(42.dp))
            }
        }

        // Gradient bottom scrim
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(260.dp)
                .align(Alignment.BottomCenter)
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f))))
        )

        // Bottom-left metadata
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 16.dp, end = 84.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                UserAvatar(avatarUrl = reel.authorAvatarUrl, displayName = reel.authorName, size = 40.dp)
                Spacer(Modifier.width(10.dp))
                Text("@${reel.authorUsername}", color = Color.White, style = MaterialTheme.typography.titleMedium)
                if (!isCurrentUser) {
                    Spacer(Modifier.width(10.dp))
                    Surface(
                        color = if (isFollowing) Color.White.copy(alpha = 0.2f) else MaterialTheme.colorScheme.primary,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.clickable(onClick = onFollow)
                    ) {
                        Text(
                            text = if (isFollowing) "Following" else "Follow",
                            color = Color.White,
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }
            if (reel.caption.isNotBlank()) {
                Text(reel.caption, color = Color.White, style = MaterialTheme.typography.bodyMedium, maxLines = 3)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.MusicNote, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(reel.audioTitle, color = Color.LightGray, style = MaterialTheme.typography.labelMedium)
                Spacer(Modifier.width(14.dp))
                Icon(Icons.Filled.Visibility, contentDescription = null, tint = Color.LightGray, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(4.dp))
                Text("${reel.viewsCount}", color = Color.LightGray, style = MaterialTheme.typography.labelMedium)
            }
        }

        // Right vertical action stack
        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 12.dp, bottom = 26.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            ReelActionIcon(
                icon = if (isLiked) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                label = "${reel.likesCount}",
                tint = if (isLiked) MaterialTheme.colorScheme.primary else Color.White,
                onClick = onLike
            )
            ReelActionIcon(
                icon = Icons.Filled.ChatBubbleOutline,
                label = "${reel.commentsCount}",
                onClick = onComment
            )
            ReelActionIcon(
                icon = Icons.AutoMirrored.Filled.Send,
                label = "${reel.sharesCount}",
                onClick = onShare
            )
            ReelActionIcon(
                icon = if (isSaved) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                label = if (isSaved) "Saved" else "Save",
                tint = if (isSaved) MaterialTheme.colorScheme.tertiary else Color.White,
                onClick = onSave
            )
            IconButton(
                onClick = { isMuted = !isMuted },
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Icon(
                    imageVector = if (isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                    contentDescription = if (isMuted) "Unmute" else "Mute",
                    tint = Color.White
                )
            }
            IconButton(
                onClick = onReport,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Icon(Icons.Filled.Flag, contentDescription = "Report Reel", tint = Color.White)
            }
        }
    }
}

@Composable
private fun ReelActionIcon(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color = Color.White,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick)
    ) {
        Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(28.dp))
        Spacer(Modifier.height(2.dp))
        Text(label, color = Color.White, style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
fun UploadReelDialog(
    uploadProgress: Float?,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onProcessMedia: (Uri, (ProcessedMedia) -> Unit) -> Unit,
    onPublish: (videoUrl: String, thumbnailUrl: String, caption: String, audioTitle: String, durationSec: Long) -> Unit
) {
    var videoUrl by remember { mutableStateOf("") }
    var thumbUrl by remember { mutableStateOf("") }
    var durationSec by remember { mutableStateOf(15L) }
    var caption by remember { mutableStateOf("") }
    var audioTitle by remember { mutableStateOf("Original Audio") }

    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onProcessMedia(uri) { processed ->
                videoUrl = processed.mediaUrl
                thumbUrl = processed.thumbnailUrl
                durationSec = processed.durationSec.coerceAtLeast(1L)
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Publish Short Reel") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = {
                        videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.VideoLibrary, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(if (videoUrl.isBlank()) "Pick Short Video (MP4/MOV)" else "Video Ready (${durationSec}s)")
                }

                if (uploadProgress != null) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Processing video & generating thumbnail...", style = MaterialTheme.typography.labelSmall)
                        LinearProgressIndicator(progress = { uploadProgress }, modifier = Modifier.fillMaxWidth())
                    }
                }

                if (thumbUrl.isNotBlank()) {
                    AsyncImage(
                        model = thumbUrl,
                        contentDescription = "Generated video thumbnail",
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(120.dp)
                            .clip(RoundedCornerShape(12.dp)),
                        contentScale = ContentScale.Crop
                    )
                }

                OutlinedTextField(
                    value = caption,
                    onValueChange = { caption = it.take(1000) },
                    label = { Text("Caption & #hashtags") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = audioTitle,
                    onValueChange = { audioTitle = it.take(80) },
                    label = { Text("Audio Track") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onPublish(videoUrl, thumbUrl, caption, audioTitle, durationSec) },
                enabled = !isBusy && uploadProgress == null && videoUrl.isNotBlank()
            ) {
                Text("Publish Reel")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
