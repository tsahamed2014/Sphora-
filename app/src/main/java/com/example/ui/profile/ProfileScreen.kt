package com.example.ui.profile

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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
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
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.firebase.ProcessedMedia
import com.example.data.model.Bookmark
import com.example.data.model.FollowerEdge
import com.example.data.model.FollowingEdge
import com.example.data.model.Post
import com.example.data.model.Reaction
import com.example.data.model.Reel
import com.example.data.model.UserProfile
import com.example.data.repository.AuthRepository
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.PostCard
import com.example.ui.components.ReportContentDialog
import com.example.ui.components.UserAvatar

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ProfileScreen(
    profile: UserProfile,
    isOwnProfile: Boolean,
    isAdmin: Boolean,
    isFollowing: Boolean,
    darkMode: Boolean,
    posts: List<Post>,
    reels: List<Reel>,
    bookmarks: List<Bookmark>,
    myReactions: Map<String, Reaction>,
    followers: List<FollowerEdge> = emptyList(),
    following: List<FollowingEdge> = emptyList(),
    uploadProgress: Float?,
    isBusy: Boolean,
    onBack: (() -> Unit)?,
    onToggleTheme: (Boolean) -> Unit,
    onToggleFollow: (UserProfile) -> Unit,
    onStartChat: (UserProfile) -> Unit,
    onOpenUserProfile: (String) -> Unit = {},
    onOpenAdmin: () -> Unit,
    onSignOut: () -> Unit,
    onDeleteAccount: () -> Unit,
    onProcessMedia: (Uri, (ProcessedMedia) -> Unit) -> Unit,
    onSaveProfile: (oldUsername: String, newUsername: String, displayName: String, bio: String, location: String, avatarUrl: String, coverUrl: String, visibility: String, done: () -> Unit) -> Unit,
    onReact: (String, String, String, String) -> Unit,
    onOpenComments: (Post) -> Unit,
    onShare: (String) -> Unit,
    onToggleSave: (Post, Boolean) -> Unit,
    onDeletePost: (Post) -> Unit,
    onReportPost: (Post) -> Unit,
    onReportUser: (UserProfile, String, String) -> Unit = { _, _, _ -> }
) {
    if (onBack != null) {
        BackHandler(onBack = onBack)
    }

    var selectedTab by remember { mutableIntStateOf(0) }
    var showEditSheet by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showReportProfile by remember { mutableStateOf(false) }
    var connectionsSheetKind by remember { mutableStateOf<String?>(null) }
    val isPrivateLocked = !isOwnProfile && profile.accountVisibility == "private" && !isFollowing && !isAdmin

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("@${profile.username}") },
                navigationIcon = {
                    if (onBack != null) {
                        IconButton(onClick = onBack, modifier = Modifier.minimumInteractiveComponentSize()) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                    }
                },
                actions = {
                    if (isOwnProfile) {
                        IconButton(
                            onClick = { onToggleTheme(!darkMode) },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("theme_toggle_button")
                        ) {
                            Icon(
                                imageVector = if (darkMode) Icons.Filled.LightMode else Icons.Filled.DarkMode,
                                contentDescription = "Toggle Dark/Light Theme"
                            )
                        }
                        if (isAdmin) {
                            IconButton(onClick = onOpenAdmin, modifier = Modifier.minimumInteractiveComponentSize()) {
                                Icon(
                                    Icons.Filled.AdminPanelSettings,
                                    contentDescription = "Open Admin Console",
                                    tint = MaterialTheme.colorScheme.secondary
                                )
                            }
                        }
                        IconButton(
                            onClick = onSignOut,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("sign_out_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "Sign out")
                        }
                    } else {
                        IconButton(
                            onClick = { showReportProfile = true },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("report_profile_topbar_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Flag,
                                contentDescription = "Report Profile",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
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
                    .widthIn(max = 680.dp)
                    .testTag("profile_list"),
                contentPadding = PaddingValues(bottom = 84.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Column {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp)
                        ) {
                            if (profile.coverUrl.isNotBlank()) {
                                AsyncImage(
                                    model = profile.coverUrl,
                                    contentDescription = "Cover photo",
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(
                                            Brush.linearGradient(
                                                listOf(
                                                    MaterialTheme.colorScheme.primary,
                                                    MaterialTheme.colorScheme.secondary
                                                )
                                            )
                                        )
                                )
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Bottom
                        ) {
                            Box(modifier = Modifier.offset(y = (-36).dp)) {
                                UserAvatar(
                                    avatarUrl = profile.avatarUrl,
                                    displayName = profile.displayName,
                                    size = 84.dp,
                                    showStoryRing = true
                                )
                            }
                            if (isOwnProfile) {
                                Row(
                                    modifier = Modifier.padding(top = 10.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = { showEditSheet = true },
                                        modifier = Modifier.testTag("edit_profile_button")
                                    ) {
                                        Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Edit Profile")
                                    }
                                }
                            } else {
                                FlowRow(
                                    modifier = Modifier.padding(top = 10.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Button(onClick = { onToggleFollow(profile) }) {
                                        Text(if (isFollowing) "Following" else "Follow")
                                    }
                                    OutlinedButton(onClick = { onStartChat(profile) }) {
                                        Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Message")
                                    }
                                    OutlinedButton(
                                        onClick = { showReportProfile = true },
                                        modifier = Modifier.testTag("report_profile_button")
                                    ) {
                                        Icon(
                                            Icons.Filled.Flag,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text("Report", color = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }

                        Column(
                            modifier = Modifier
                                .padding(horizontal = 16.dp)
                                .offset(y = (-16).dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(profile.displayName, style = MaterialTheme.typography.headlineSmall)
                                if (profile.verifiedBadge) {
                                    Spacer(Modifier.width(6.dp))
                                    Icon(
                                        Icons.Filled.Verified,
                                        contentDescription = "Verified account",
                                        tint = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Spacer(Modifier.width(8.dp))
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = if (profile.accountVisibility == "private") Icons.Filled.Lock else Icons.Filled.Public,
                                            contentDescription = null,
                                            modifier = Modifier.size(12.dp)
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text(profile.accountVisibility.replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }

                            if (profile.bio.isNotBlank()) {
                                Text(profile.bio, style = MaterialTheme.typography.bodyMedium)
                            }
                            if (profile.location.isNotBlank()) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Filled.LocationOn, contentDescription = null, modifier = Modifier.size(15.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Spacer(Modifier.width(4.dp))
                                    Text(profile.location, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }

                            Spacer(Modifier.height(6.dp))
                            Card(
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 12.dp),
                                    horizontalArrangement = Arrangement.SpaceEvenly
                                ) {
                                    StatBlock("Posts", profile.postsCount)
                                    StatBlock(
                                        label = "Followers",
                                        value = profile.followersCount,
                                        onClick = if (isOwnProfile) {
                                            { connectionsSheetKind = "Followers" }
                                        } else null
                                    )
                                    StatBlock(
                                        label = "Following",
                                        value = profile.followingCount,
                                        onClick = if (isOwnProfile) {
                                            { connectionsSheetKind = "Following" }
                                        } else null
                                    )
                                }
                            }
                        }
                    }
                }

                if (isPrivateLocked) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Filled.Lock,
                            title = "This Account Is Private",
                            subtitle = "Follow @${profile.username} to view their posts and reels.",
                            actionLabel = "Follow @${profile.username}",
                            onAction = { onToggleFollow(profile) }
                        )
                    }
                } else {
                    item {
                        val tabs = if (isOwnProfile) listOf("Posts", "Reels", "Saved") else listOf("Posts", "Reels")
                        TabRow(selectedTabIndex = selectedTab) {
                            tabs.forEachIndexed { idx, title ->
                                Tab(
                                    selected = selectedTab == idx,
                                    onClick = { selectedTab = idx },
                                    text = { Text(title) },
                                    icon = {
                                        Icon(
                                            imageVector = when (idx) {
                                                0 -> Icons.Filled.GridOn
                                                1 -> Icons.Filled.Movie
                                                else -> Icons.Filled.Bookmark
                                            },
                                            contentDescription = null
                                        )
                                    }
                                )
                            }
                        }
                    }

                    when (selectedTab) {
                    0 -> {
                        if (posts.isEmpty()) {
                            item {
                                EmptyStateCard(
                                    icon = Icons.Filled.GridOn,
                                    title = "No posts yet",
                                    subtitle = "Published posts will appear here."
                                )
                            }
                        } else {
                            items(posts, key = { it.id }) { post ->
                                val reaction = myReactions["post_${post.id}"]
                                val isSaved = bookmarks.any { it.targetType == "post" && it.targetId == post.id }
                                Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                                    PostCard(
                                        post = post,
                                        currentUserId = profile.userId,
                                        myReaction = reaction,
                                        isSaved = isSaved,
                                        onAuthorClick = {},
                                        onReact = { kind -> onReact("post", post.id, post.authorId, kind) },
                                        onOpenComments = { onOpenComments(post) },
                                        onShare = { onShare(post.id) },
                                        onToggleSave = { onToggleSave(post, isSaved) },
                                        onDelete = { onDeletePost(post) },
                                        onReport = { onReportPost(post) },
                                        onHashtagClick = {}
                                    )
                                }
                            }
                        }
                    }
                    1 -> {
                        if (reels.isEmpty()) {
                            item {
                                EmptyStateCard(
                                    icon = Icons.Filled.Movie,
                                    title = "No reels yet",
                                    subtitle = "Short videos uploaded to Reels will appear here."
                                )
                            }
                        } else {
                            items(reels, key = { it.id }) { reel ->
                                Card(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp),
                                    shape = RoundedCornerShape(18.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        if (reel.thumbnailUrl.isNotBlank()) {
                                            AsyncImage(
                                                model = reel.thumbnailUrl,
                                                contentDescription = "Reel thumbnail",
                                                modifier = Modifier
                                                    .size(72.dp)
                                                    .clip(RoundedCornerShape(12.dp)),
                                                contentScale = ContentScale.Crop
                                            )
                                            Spacer(Modifier.width(12.dp))
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(reel.caption.ifBlank { "Untitled Reel" }, style = MaterialTheme.typography.titleSmall)
                                            Text("${reel.viewsCount} views • ${reel.likesCount} likes", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                }
                            }
                        }
                    }
                    else -> {
                        if (bookmarks.isEmpty()) {
                            item {
                                EmptyStateCard(
                                    icon = Icons.Filled.Bookmark,
                                    title = "No saved items",
                                    subtitle = "Tap the bookmark icon on any post or reel to save it here."
                                )
                            }
                        } else {
                            items(bookmarks, key = { it.id }) { bm ->
                                Card(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp),
                                    shape = RoundedCornerShape(16.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        if (bm.mediaPreviewUrl.isNotBlank()) {
                                            AsyncImage(
                                                model = bm.mediaPreviewUrl,
                                                contentDescription = "Bookmark media",
                                                modifier = Modifier
                                                    .size(58.dp)
                                                    .clip(RoundedCornerShape(10.dp)),
                                                contentScale = ContentScale.Crop
                                            )
                                            Spacer(Modifier.width(12.dp))
                                        }
                                        Column {
                                            Text(bm.titleSnippet.ifBlank { "Saved ${bm.targetType}" }, style = MaterialTheme.typography.titleSmall)
                                            Text("@${bm.authorUsername} • ${bm.targetType}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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

    if (showEditSheet) {
        EditProfileSheet(
            profile = profile,
            uploadProgress = uploadProgress,
            isBusy = isBusy,
            onDismiss = { showEditSheet = false },
            onProcessMedia = onProcessMedia,
            onSave = { newUsername, displayName, bio, location, avatarUrl, coverUrl, visibility ->
                onSaveProfile(profile.username, newUsername, displayName, bio, location, avatarUrl, coverUrl, visibility) {
                    showEditSheet = false
                }
            },
            onRequestDeleteAccount = {
                showEditSheet = false
                showDeleteConfirm = true
            }
        )
    }

    if (showReportProfile) {
        ReportContentDialog(
            targetLabel = "profile @${profile.username}",
            onDismiss = { showReportProfile = false },
            onSubmit = { reason, details ->
                onReportUser(profile, reason, details)
                showReportProfile = false
            }
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete Account Permanently?") },
            text = {
                Text("This permanently deletes your profile, username reservation, authored posts/reels, and Firebase Authentication account. This action cannot be undone.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        onDeleteAccount()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Delete Forever")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") }
            }
        )
    }

    if (connectionsSheetKind != null) {
        val sheetTitle = connectionsSheetKind ?: "Connections"
        ModalBottomSheet(onDismissRequest = { connectionsSheetKind = null }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(sheetTitle, style = MaterialTheme.typography.headlineSmall)
                if (sheetTitle == "Followers") {
                    if (followers.isEmpty()) {
                        Text("No followers yet.", color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 12.dp))
                    } else {
                        LazyColumn(modifier = Modifier.height(280.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(followers, key = { it.followerId }) { edge ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            connectionsSheetKind = null
                                            onOpenUserProfile(edge.followerId)
                                        }
                                        .padding(vertical = 6.dp)
                                ) {
                                    UserAvatar(avatarUrl = edge.followerAvatarUrl, displayName = edge.followerName, size = 40.dp)
                                    Spacer(Modifier.width(10.dp))
                                    Column {
                                        Text(edge.followerName, style = MaterialTheme.typography.titleSmall)
                                        Text("@${edge.followerUsername}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                } else {
                    if (following.isEmpty()) {
                        Text("Not following anyone yet.", color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 12.dp))
                    } else {
                        LazyColumn(modifier = Modifier.height(280.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(following, key = { it.targetUserId }) { edge ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            connectionsSheetKind = null
                                            onOpenUserProfile(edge.targetUserId)
                                        }
                                        .padding(vertical = 6.dp)
                                ) {
                                    UserAvatar(avatarUrl = edge.targetAvatarUrl, displayName = edge.targetName, size = 40.dp)
                                    Spacer(Modifier.width(10.dp))
                                    Column {
                                        Text(edge.targetName, style = MaterialTheme.typography.titleSmall)
                                        Text("@${edge.targetUsername}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun StatBlock(label: String, value: Long, onClick: (() -> Unit)? = null) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = if (onClick != null) Modifier.clickable(onClick = onClick).padding(horizontal = 10.dp, vertical = 2.dp) else Modifier
    ) {
        Text("$value", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditProfileSheet(
    profile: UserProfile,
    uploadProgress: Float?,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onProcessMedia: (Uri, (ProcessedMedia) -> Unit) -> Unit,
    onSave: (newUsername: String, displayName: String, bio: String, location: String, avatarUrl: String, coverUrl: String, visibility: String) -> Unit,
    onRequestDeleteAccount: () -> Unit = {}
) {
    var displayName by remember { mutableStateOf(profile.displayName) }
    var username by remember { mutableStateOf(profile.username) }
    var bio by remember { mutableStateOf(profile.bio) }
    var location by remember { mutableStateOf(profile.location) }
    var avatarUrl by remember { mutableStateOf(profile.avatarUrl) }
    var coverUrl by remember { mutableStateOf(profile.coverUrl) }
    var visibility by remember { mutableStateOf(profile.accountVisibility) }

    val avatarPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) onProcessMedia(uri) { avatarUrl = it.mediaUrl }
    }
    val coverPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) onProcessMedia(uri) { coverUrl = it.mediaUrl }
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Edit Profile", style = MaterialTheme.typography.headlineSmall)

            if (uploadProgress != null) {
                LinearProgressIndicator(progress = { uploadProgress }, modifier = Modifier.fillMaxWidth())
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = { avatarPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    modifier = Modifier.weight(1f)
                ) { Text("Change Avatar") }
                OutlinedButton(
                    onClick = { coverPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    modifier = Modifier.weight(1f)
                ) { Text("Change Cover") }
            }

            OutlinedTextField(
                value = displayName,
                onValueChange = { displayName = it.take(60) },
                label = { Text("Display Name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = username,
                onValueChange = { username = AuthRepository.sanitizeUsername(it).take(30) },
                label = { Text("Username") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = bio,
                onValueChange = { bio = it.take(240) },
                label = { Text("Bio") },
                minLines = 2,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = location,
                onValueChange = { location = it.take(80) },
                label = { Text("Location") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = visibility == "public",
                    onClick = { visibility = "public" },
                    label = { Text("Public") }
                )
                FilterChip(
                    selected = visibility == "private",
                    onClick = { visibility = "private" },
                    label = { Text("Private") }
                )
            }

            Button(
                onClick = { onSave(username, displayName, bio, location, avatarUrl, coverUrl, visibility) },
                enabled = !isBusy && uploadProgress == null && displayName.isNotBlank() && username.length >= 3,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                Text(if (isBusy) "Saving..." else "Save Profile")
            }
            TextButton(
                onClick = onRequestDeleteAccount,
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .testTag("edit_sheet_delete_account_button")
            ) {
                Text("Delete Account", color = MaterialTheme.colorScheme.error)
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}
