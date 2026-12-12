package com.example.ui.explore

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tag
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.Bookmark
import com.example.data.model.FollowingEdge
import com.example.data.model.PlatformSettings
import com.example.data.model.Post
import com.example.data.model.Reaction
import com.example.data.model.UserProfile
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorBanner
import com.example.ui.components.LoadingSkeletonList
import com.example.ui.components.PostCard
import com.example.ui.components.UserAvatar
import com.example.ui.state.UiState

@Composable
fun ExploreScreen(
    currentUserId: String,
    initialQuery: String,
    usersState: UiState<List<UserProfile>>,
    postsState: UiState<List<Post>>,
    following: List<FollowingEdge>,
    myReactions: Map<String, Reaction>,
    myBookmarks: List<Bookmark>,
    settings: PlatformSettings,
    onToggleFollow: (UserProfile) -> Unit,
    onStartChat: (UserProfile) -> Unit,
    onAuthorClick: (String) -> Unit,
    onReact: (String, String, String, String) -> Unit,
    onOpenComments: (Post) -> Unit,
    onShare: (String) -> Unit,
    onToggleSave: (Post, Boolean) -> Unit,
    onDeletePost: (Post) -> Unit,
    onReportPost: (Post) -> Unit
) {
    var searchQuery by remember(initialQuery) { mutableStateOf(initialQuery) }
    var selectedCategory by remember { mutableStateOf("All") }

    val users = (usersState as? UiState.Success)?.data ?: emptyList()
    val posts = (postsState as? UiState.Success)?.data ?: emptyList()
    val followedIds = remember(following) { following.map { it.targetUserId }.toSet() }

    val filteredUsers = remember(users, searchQuery, currentUserId) {
        val q = searchQuery.trim().lowercase().removePrefix("@")
        users.filter { it.userId != currentUserId }.filter { user ->
            q.isBlank() ||
                user.username.lowercase().contains(q) ||
                user.displayName.lowercase().contains(q) ||
                user.bio.lowercase().contains(q)
        }
    }

    val filteredPosts = remember(posts, searchQuery, selectedCategory) {
        val q = searchQuery.trim().lowercase().removePrefix("#")
        posts.filter { post ->
            val matchesCategory = selectedCategory == "All" || post.category.equals(selectedCategory, ignoreCase = true)
            val matchesQuery = q.isBlank() ||
                post.caption.lowercase().contains(q) ||
                post.authorUsername.lowercase().contains(q) ||
                post.hashtags.any { it.lowercase().contains(q) }
            matchesCategory && matchesQuery
        }
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(top = 12.dp, bottom = 84.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                    Text("Explore & Discover", style = MaterialTheme.typography.headlineMedium)
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Search creators, posts, or #hashtags") },
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                        trailingIcon = {
                            if (searchQuery.isNotBlank()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Filled.Close, contentDescription = "Clear search")
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("explore_search_input")
                    )
                }
            }

            // Trending Hashtags
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Trending Hashtags",
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                    Row(
                        modifier = Modifier
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        settings.trendingHashtags.forEach { tag ->
                            val active = searchQuery.equals("#$tag", ignoreCase = true) || searchQuery.equals(tag, ignoreCase = true)
                            FilterChip(
                                selected = active,
                                onClick = {
                                    searchQuery = if (active) "" else "#$tag"
                                },
                                label = { Text("#$tag") },
                                leadingIcon = { Icon(Icons.Filled.Tag, contentDescription = null, modifier = Modifier.size(16.dp)) }
                            )
                        }
                    }
                }
            }

            // Category Filter
            item {
                Row(
                    modifier = Modifier
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    (listOf("All") + settings.categories).forEach { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                            label = { Text(cat) }
                        )
                    }
                }
            }

            // Suggested Creators
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Suggested Creators",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                    when (usersState) {
                        is UiState.Loading -> LoadingSkeletonList(1)
                        is UiState.Error -> ErrorBanner(usersState.message)
                        is UiState.Success -> {
                            if (filteredUsers.isEmpty()) {
                                Text(
                                    "No other creators match your filter yet.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 16.dp)
                                )
                            } else {
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    items(filteredUsers, key = { it.userId }) { creator ->
                                        val isFollowing = creator.userId in followedIds
                                        Card(
                                            shape = RoundedCornerShape(20.dp),
                                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                            modifier = Modifier
                                                .width(196.dp)
                                                .clickable { onAuthorClick(creator.userId) }
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(14.dp),
                                                horizontalAlignment = Alignment.CenterHorizontally
                                            ) {
                                                UserAvatar(
                                                    avatarUrl = creator.avatarUrl,
                                                    displayName = creator.displayName,
                                                    size = 54.dp,
                                                    onlineDot = creator.onlineStatus == "online"
                                                )
                                                Spacer(Modifier.height(8.dp))
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Text(
                                                        creator.displayName,
                                                        style = MaterialTheme.typography.titleSmall,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    if (creator.verifiedBadge) {
                                                        Spacer(Modifier.width(4.dp))
                                                        Icon(
                                                            Icons.Filled.Verified,
                                                            contentDescription = "Verified",
                                                            tint = MaterialTheme.colorScheme.secondary,
                                                            modifier = Modifier.size(15.dp)
                                                        )
                                                    }
                                                }
                                                Text(
                                                    "@${creator.username}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1
                                                )
                                                Text(
                                                    "${creator.followersCount} followers",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                Spacer(Modifier.height(10.dp))
                                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                    Button(
                                                        onClick = { onToggleFollow(creator) },
                                                        modifier = Modifier.weight(1f),
                                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                                        colors = if (isFollowing) {
                                                            ButtonDefaults.outlinedButtonColors()
                                                        } else ButtonDefaults.buttonColors()
                                                    ) {
                                                        Text(
                                                            if (isFollowing) "Following" else "Follow",
                                                            style = MaterialTheme.typography.labelMedium,
                                                            fontWeight = FontWeight.SemiBold
                                                        )
                                                    }
                                                    OutlinedButton(
                                                        onClick = { onStartChat(creator) },
                                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                                                    ) {
                                                        Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = "Message", modifier = Modifier.size(16.dp))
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

            // Matching Posts
            item {
                Text(
                    "Discover Posts",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }

            if (filteredPosts.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Filled.Explore,
                        title = "No matching posts",
                        subtitle = "Try clearing your search or choosing another category."
                    )
                }
            } else {
                items(filteredPosts, key = { it.id }) { post ->
                    val reaction = myReactions["post_${post.id}"]
                    val isSaved = myBookmarks.any { it.targetType == "post" && it.targetId == post.id }
                    Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                        PostCard(
                            post = post,
                            currentUserId = currentUserId,
                            myReaction = reaction,
                            isSaved = isSaved,
                            onAuthorClick = onAuthorClick,
                            onReact = { kind -> onReact("post", post.id, post.authorId, kind) },
                            onOpenComments = { onOpenComments(post) },
                            onShare = { onShare(post.id) },
                            onToggleSave = { onToggleSave(post, isSaved) },
                            onDelete = { onDeletePost(post) },
                            onReport = { onReportPost(post) },
                            onHashtagClick = { tag -> searchQuery = "#$tag" }
                        )
                    }
                }
            }
        }
    }
}
