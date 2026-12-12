package com.example.ui.guest

import android.content.Context
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonOutline
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.firebase.MediaHelper
import com.example.data.firebase.ProcessedMedia
import com.example.data.firebase.ThemePreferences
import com.example.data.model.Bookmark
import com.example.data.model.Comment
import com.example.data.model.FeedSortMode
import com.example.data.model.PlatformSettings
import com.example.data.model.Post
import com.example.data.model.Reaction
import com.example.data.model.Reel
import com.example.data.model.Story
import com.example.data.model.UserProfile
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.PostCard
import com.example.ui.components.UserAvatar
import com.example.ui.explore.ExploreScreen
import com.example.ui.feed.CommentsBottomSheet
import com.example.ui.feed.HomeFeedScreen
import com.example.ui.navigation.Routes
import com.example.ui.reels.ReelsScreen
import com.example.ui.state.UiState
import com.google.firebase.Timestamp
import kotlinx.coroutines.launch
import java.util.UUID

private data class GuestTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val guestTabs = listOf(
    GuestTab(Routes.HOME, "Home", Icons.Filled.Home, Icons.Outlined.Home),
    GuestTab(Routes.EXPLORE, "Explore", Icons.Filled.Explore, Icons.Outlined.Explore),
    GuestTab(Routes.REELS, "Reels", Icons.Filled.Movie, Icons.Outlined.Movie),
    GuestTab(Routes.NOTIFICATIONS, "Activity", Icons.Filled.Notifications, Icons.Outlined.Notifications),
    GuestTab(Routes.PROFILE, "Profile", Icons.Filled.Person, Icons.Outlined.Person)
)

private val HASHTAG_REGEX = Regex("#([a-zA-Z0-9_]{2,30})")

@Composable
fun GuestModeShell(
    themePreferences: ThemePreferences,
    darkMode: Boolean,
    onExitGuestToAuth: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: Routes.HOME
    val snackbarHostState = remember { SnackbarHostState() }

    val guestUser = remember {
        UserProfile(
            userId = ThemePreferences.GUEST_USER_ID,
            username = ThemePreferences.GUEST_USERNAME,
            displayName = ThemePreferences.GUEST_DISPLAY_NAME,
            bio = "Local guest session on this device. Sign in anytime to sync.",
            accountVisibility = "public"
        )
    }
    val platformSettings = remember { PlatformSettings(appName = "Sphora") }

    val guestPosts by themePreferences.guestPostsFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    val guestReels by themePreferences.guestReelsFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    val guestStories by themePreferences.guestStoriesFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    val guestBookmarkIds by themePreferences.guestBookmarkIdsFlow.collectAsStateWithLifecycle(initialValue = emptySet())

    val reactionsMap = remember { mutableStateMapOf<String, Reaction>() }
    val commentsByTarget = remember { mutableStateMapOf<String, List<Comment>>() }
    var sortMode by remember { mutableStateOf(FeedSortMode.LATEST) }
    var exploreQuery by remember { mutableStateOf("") }
    var activeCommentTargetKey by remember { mutableStateOf<String?>(null) }
    var sharedCommentsPost by remember { mutableStateOf<Post?>(null) }
    var uploadProgress by remember { mutableStateOf<Float?>(null) }
    var isBusy by remember { mutableStateOf(false) }
    var signInPromptFeature by remember { mutableStateOf<String?>(null) }

    val exitToAuth: () -> Unit = {
        scope.launch {
            themePreferences.setGuestModeEnabled(false)
            onExitGuestToAuth()
        }
    }

    BackHandler {
        if (currentRoute != Routes.HOME) {
            navController.navigate(Routes.HOME) {
                popUpTo(Routes.HOME) { inclusive = true }
                launchSingleTop = true
            }
        } else {
            exitToAuth()
        }
    }

    val sortedPosts = remember(guestPosts, sortMode) {
        when (sortMode) {
            FeedSortMode.MOST_POPULAR -> guestPosts.sortedByDescending {
                it.likesCount * 2L + it.commentsCount * 3L + it.sharesCount * 4L
            }
            FeedSortMode.LATEST, FeedSortMode.FOLLOWING, FeedSortMode.RECOMMENDED ->
                guestPosts.sortedByDescending { it.createdAt?.seconds ?: 0L }
        }
    }

    val bookmarksList = remember(guestBookmarkIds, guestPosts, guestReels) {
        guestBookmarkIds.mapNotNull { key ->
            when {
                key.startsWith("post_") -> {
                    val id = key.removePrefix("post_")
                    guestPosts.firstOrNull { it.id == id }?.let { post ->
                        Bookmark(
                            id = key,
                            userId = guestUser.userId,
                            targetType = "post",
                            targetId = post.id,
                            titleSnippet = post.caption.take(120),
                            mediaPreviewUrl = post.mediaUrls.firstOrNull().orEmpty(),
                            authorUsername = post.authorUsername
                        )
                    }
                }
                key.startsWith("reel_") -> {
                    val id = key.removePrefix("reel_")
                    guestReels.firstOrNull { it.id == id }?.let { reel ->
                        Bookmark(
                            id = key,
                            userId = guestUser.userId,
                            targetType = "reel",
                            targetId = reel.id,
                            titleSnippet = reel.caption.take(120),
                            mediaPreviewUrl = reel.thumbnailUrl,
                            authorUsername = reel.authorUsername
                        )
                    }
                }
                else -> null
            }
        }
    }

    val activeCommentsState: UiState<List<Comment>> = remember(activeCommentTargetKey, commentsByTarget.size) {
        val key = activeCommentTargetKey
        UiState.Success(if (key == null) emptyList() else commentsByTarget[key].orEmpty())
    }

    val processLocalMedia: (Context, Uri, (ProcessedMedia) -> Unit) -> Unit = { ctx, uri, onOk ->
        scope.launch {
            uploadProgress = 0.05f
            val res = MediaHelper.processPickedMedia(ctx, uri) { progress ->
                uploadProgress = progress
            }
            uploadProgress = null
            res.onSuccess(onOk).onFailure { err ->
                snackbarHostState.showSnackbar(err.localizedMessage ?: "Failed to process media")
            }
        }
    }

    val toggleReaction: (String, String, String, String) -> Unit = { targetType, targetId, _, kind ->
        val key = "${targetType}_$targetId"
        val existing = reactionsMap[key]
        val delta = when {
            existing == null -> {
                reactionsMap[key] = Reaction(id = key, userId = guestUser.userId, targetType = targetType, targetId = targetId, reactionType = kind)
                1L
            }
            existing.reactionType == kind -> {
                reactionsMap.remove(key)
                -1L
            }
            else -> {
                reactionsMap[key] = existing.copy(reactionType = kind)
                0L
            }
        }
        if (delta != 0L) {
            scope.launch {
                if (targetType == "post") {
                    themePreferences.saveGuestPosts(
                        guestPosts.map { p -> if (p.id == targetId) p.copy(likesCount = (p.likesCount + delta).coerceAtLeast(0L)) else p }
                    )
                } else if (targetType == "reel") {
                    themePreferences.saveGuestReels(
                        guestReels.map { r -> if (r.id == targetId) r.copy(likesCount = (r.likesCount + delta).coerceAtLeast(0L)) else r }
                    )
                }
            }
        }
    }

    val toggleBookmark: (String, String) -> Unit = { targetType, targetId ->
        val key = "${targetType}_$targetId"
        val next = if (key in guestBookmarkIds) guestBookmarkIds - key else guestBookmarkIds + key
        scope.launch { themePreferences.saveGuestBookmarkIds(next) }
    }

    val addLocalComment: (String, String, String, String, () -> Unit) -> Unit = { targetType, targetId, parentId, text, done ->
        val clean = text.trim()
        if (clean.isNotEmpty()) {
            val key = "${targetType}_$targetId"
            val comment = Comment(
                id = UUID.randomUUID().toString().take(12),
                targetType = targetType,
                targetId = targetId,
                parentCommentId = parentId,
                authorId = guestUser.userId,
                authorName = guestUser.displayName,
                authorUsername = guestUser.username,
                text = clean,
                createdAt = Timestamp.now()
            )
            commentsByTarget[key] = commentsByTarget[key].orEmpty() + comment
            scope.launch {
                if (targetType == "post") {
                    themePreferences.saveGuestPosts(
                        guestPosts.map { p -> if (p.id == targetId) p.copy(commentsCount = p.commentsCount + 1L) else p }
                    )
                } else if (targetType == "reel") {
                    themePreferences.saveGuestReels(
                        guestReels.map { r -> if (r.id == targetId) r.copy(commentsCount = r.commentsCount + 1L) else r }
                    )
                }
            }
            done()
        }
    }

    val deleteLocalComment: (Comment) -> Unit = { comment ->
        val key = "${comment.targetType}_${comment.targetId}"
        val updated = commentsByTarget[key].orEmpty().filterNot { it.id == comment.id }
        commentsByTarget[key] = updated
        scope.launch {
            if (comment.targetType == "post") {
                themePreferences.saveGuestPosts(
                    guestPosts.map { p -> if (p.id == comment.targetId) p.copy(commentsCount = (p.commentsCount - 1L).coerceAtLeast(0L)) else p }
                )
            }
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            contentWindowInsets = WindowInsets.navigationBars,
            bottomBar = {
                if (!useRail) {
                    NavigationBar {
                        guestTabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    if (!selected) {
                                        navController.navigate(tab.route) {
                                            popUpTo(Routes.HOME) { saveState = true }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    }
                                },
                                icon = {
                                    Icon(
                                        if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) }
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail {
                        guestTabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = {
                                    if (!selected) {
                                        navController.navigate(tab.route) {
                                            popUpTo(Routes.HOME) { saveState = true }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    }
                                },
                                icon = {
                                    Icon(
                                        if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) }
                            )
                        }
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    if (currentRoute != Routes.REELS) {
                        GuestModeBanner(onSignInClick = exitToAuth)
                    }

                    NavHost(
                        navController = navController,
                        startDestination = Routes.HOME,
                        modifier = Modifier.weight(1f)
                    ) {
                        composable(Routes.HOME) {
                            HomeFeedScreen(
                                currentUser = guestUser,
                                isAdmin = false,
                                postsState = UiState.Success(sortedPosts),
                                storiesState = UiState.Success(guestStories),
                                commentsState = activeCommentsState,
                                storyViews = emptyList(),
                                myReactions = reactionsMap,
                                myBookmarks = bookmarksList,
                                sortMode = sortMode,
                                settings = platformSettings,
                                uploadProgress = uploadProgress,
                                isBusy = isBusy,
                                onSelectSortMode = { sortMode = it },
                                onLoadMore = {
                                    scope.launch {
                                        snackbarHostState.showSnackbar("Showing all local Guest posts. Sign in for the live feed.")
                                    }
                                },
                                onOpenMessages = { signInPromptFeature = "Direct Messaging" },
                                onOpenAdmin = { signInPromptFeature = "Admin Dashboard" },
                                onAuthorClick = { navController.navigate(Routes.PROFILE) },
                                onHashtagClick = { tag ->
                                    exploreQuery = "#$tag"
                                    navController.navigate(Routes.EXPLORE)
                                },
                                onReact = toggleReaction,
                                onOpenComments = { type, id -> activeCommentTargetKey = "${type}_$id" },
                                onCloseComments = { activeCommentTargetKey = null },
                                onSubmitComment = { type, id, _, parentId, text, done ->
                                    addLocalComment(type, id, parentId, text, done)
                                },
                                onDeleteComment = deleteLocalComment,
                                onShare = { _, id ->
                                    scope.launch {
                                        themePreferences.saveGuestPosts(
                                            guestPosts.map { p -> if (p.id == id) p.copy(sharesCount = p.sharesCount + 1L) else p }
                                        )
                                    }
                                },
                                onToggleSave = { post, _ -> toggleBookmark("post", post.id) },
                                onDeletePost = { post ->
                                    post.mediaUrls.forEach { MediaHelper.deleteLocalMediaIfOwned(context, it) }
                                    scope.launch {
                                        themePreferences.saveGuestPosts(guestPosts.filterNot { it.id == post.id })
                                    }
                                },
                                onReport = { _, _, _, _, _ -> signInPromptFeature = "Content Reporting" },
                                onProcessMedia = { uri, cb -> processLocalMedia(context, uri, cb) },
                                onProcessMediaList = { uris, onOk, onErr ->
                                    scope.launch {
                                        uploadProgress = 0.05f
                                        uris.forEach { uri ->
                                            val res = MediaHelper.processPickedMedia(context, uri) { uploadProgress = it }
                                            res.onSuccess(onOk).onFailure { onErr(uri) }
                                        }
                                        uploadProgress = null
                                    }
                                },
                                onPublishPost = { caption, mediaUrls, mediaType, category, _, onDone ->
                                    val cleanCaption = caption.trim()
                                    val tags = HASHTAG_REGEX.findAll(cleanCaption)
                                        .map { it.groupValues[1].lowercase() }.distinct().take(15).toList()
                                    val newPost = Post(
                                        id = UUID.randomUUID().toString().take(12),
                                        authorId = guestUser.userId,
                                        authorName = guestUser.displayName,
                                        authorUsername = guestUser.username,
                                        caption = cleanCaption,
                                        mediaUrls = mediaUrls,
                                        mediaType = mediaType,
                                        hashtags = tags,
                                        category = category.ifBlank { "General" },
                                        createdAt = Timestamp.now()
                                    )
                                    scope.launch {
                                        themePreferences.saveGuestPosts(listOf(newPost) + guestPosts)
                                        onDone()
                                        snackbarHostState.showSnackbar("Saved locally in Guest Mode")
                                    }
                                },
                                onOpenStory = { story ->
                                    scope.launch {
                                        themePreferences.saveGuestStories(
                                            guestStories.map {
                                                if (it.id == story.id) it.copy(viewsCount = it.viewsCount + 1L) else it
                                            }
                                        )
                                    }
                                },
                                onPublishStory = { mediaUrl, mediaType, caption, onDone ->
                                    val nowSec = Timestamp.now().seconds
                                    val newStory = Story(
                                        id = UUID.randomUUID().toString().take(12),
                                        authorId = guestUser.userId,
                                        authorName = guestUser.displayName,
                                        authorUsername = guestUser.username,
                                        mediaUrl = mediaUrl,
                                        mediaType = mediaType,
                                        caption = caption.trim(),
                                        createdAt = Timestamp(nowSec, 0),
                                        expiresAt = Timestamp(nowSec + 24L * 60L * 60L, 0)
                                    )
                                    scope.launch {
                                        themePreferences.saveGuestStories(listOf(newStory) + guestStories)
                                        onDone()
                                        snackbarHostState.showSnackbar("Story added to Guest session")
                                    }
                                },
                                onReplyStory = { _, _, _ -> signInPromptFeature = "Story Replies" }
                            )
                        }

                        composable(Routes.EXPLORE) {
                            ExploreScreen(
                                currentUserId = guestUser.userId,
                                initialQuery = exploreQuery,
                                usersState = UiState.Success(emptyList()),
                                postsState = UiState.Success(sortedPosts),
                                following = emptyList(),
                                myReactions = reactionsMap,
                                myBookmarks = bookmarksList,
                                settings = platformSettings,
                                onToggleFollow = { signInPromptFeature = "Following Creators" },
                                onStartChat = { signInPromptFeature = "Direct Messaging" },
                                onAuthorClick = { navController.navigate(Routes.PROFILE) },
                                onReact = toggleReaction,
                                onOpenComments = { post ->
                                    activeCommentTargetKey = "post_${post.id}"
                                    sharedCommentsPost = post
                                },
                                onShare = { postId ->
                                    scope.launch {
                                        themePreferences.saveGuestPosts(
                                            guestPosts.map { p -> if (p.id == postId) p.copy(sharesCount = p.sharesCount + 1L) else p }
                                        )
                                    }
                                },
                                onToggleSave = { post, _ -> toggleBookmark("post", post.id) },
                                onDeletePost = { post ->
                                    post.mediaUrls.forEach { MediaHelper.deleteLocalMediaIfOwned(context, it) }
                                    scope.launch {
                                        themePreferences.saveGuestPosts(guestPosts.filterNot { it.id == post.id })
                                    }
                                },
                                onReportPost = { signInPromptFeature = "Content Reporting" }
                            )
                        }

                        composable(Routes.REELS) {
                            ReelsScreen(
                                currentUser = guestUser,
                                reelsState = UiState.Success(guestReels),
                                commentsState = activeCommentsState,
                                myReactions = reactionsMap,
                                myBookmarks = bookmarksList,
                                following = emptyList(),
                                uploadProgress = uploadProgress,
                                isBusy = isBusy,
                                onViewReel = { reelId ->
                                    scope.launch {
                                        themePreferences.saveGuestReels(
                                            guestReels.map { r -> if (r.id == reelId) r.copy(viewsCount = r.viewsCount + 1L) else r }
                                        )
                                    }
                                },
                                onReact = { reel -> toggleReaction("reel", reel.id, reel.authorId, "like") },
                                onOpenComments = { reelId -> activeCommentTargetKey = "reel_$reelId" },
                                onCloseComments = { activeCommentTargetKey = null },
                                onSubmitComment = { reelId, _, parentId, text, done ->
                                    addLocalComment("reel", reelId, parentId, text, done)
                                },
                                onDeleteComment = deleteLocalComment,
                                onShare = { reel ->
                                    scope.launch {
                                        themePreferences.saveGuestReels(
                                            guestReels.map { r -> if (r.id == reel.id) r.copy(sharesCount = r.sharesCount + 1L) else r }
                                        )
                                    }
                                },
                                onToggleSave = { reel, _ -> toggleBookmark("reel", reel.id) },
                                onFollowAuthor = { signInPromptFeature = "Following Creators" },
                                onReport = { _, _, _ -> signInPromptFeature = "Content Reporting" },
                                onProcessMedia = { uri, cb -> processLocalMedia(context, uri, cb) },
                                onPublishReel = { videoUrl, thumbUrl, caption, audioTitle, durationSec, onDone ->
                                    val cleanCaption = caption.trim()
                                    val tags = HASHTAG_REGEX.findAll(cleanCaption)
                                        .map { it.groupValues[1].lowercase() }.distinct().take(15).toList()
                                    val newReel = Reel(
                                        id = UUID.randomUUID().toString().take(12),
                                        authorId = guestUser.userId,
                                        authorName = guestUser.displayName,
                                        authorUsername = guestUser.username,
                                        videoUrl = videoUrl,
                                        thumbnailUrl = thumbUrl,
                                        caption = cleanCaption,
                                        hashtags = tags,
                                        audioTitle = audioTitle.ifBlank { "Original Audio" },
                                        durationSec = durationSec,
                                        createdAt = Timestamp.now()
                                    )
                                    scope.launch {
                                        themePreferences.saveGuestReels(listOf(newReel) + guestReels)
                                        onDone()
                                        snackbarHostState.showSnackbar("Reel saved locally in Guest Mode")
                                    }
                                }
                            )
                        }

                        composable(Routes.NOTIFICATIONS) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(16.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                EmptyStateCard(
                                    icon = Icons.Filled.Notifications,
                                    title = "Activity requires an account",
                                    subtitle = "Sign in or create an account to receive real-time likes, comments, follows, and message alerts.",
                                    actionLabel = "Sign In / Create Account",
                                    onAction = exitToAuth
                                )
                            }
                        }

                        composable(Routes.PROFILE) {
                            GuestProfileScreen(
                                guestUser = guestUser,
                                darkMode = darkMode,
                                posts = sortedPosts,
                                reels = guestReels,
                                bookmarks = bookmarksList,
                                myReactions = reactionsMap,
                                onToggleTheme = { enabled -> scope.launch { themePreferences.setDarkMode(enabled) } },
                                onSignInRequested = exitToAuth,
                                onReportProfile = { signInPromptFeature = "Reporting Profiles" },
                                onClearGuestData = {
                                    scope.launch {
                                        guestPosts.flatMap { it.mediaUrls }.forEach { MediaHelper.deleteLocalMediaIfOwned(context, it) }
                                        guestReels.forEach {
                                            MediaHelper.deleteLocalMediaIfOwned(context, it.videoUrl)
                                            MediaHelper.deleteLocalMediaIfOwned(context, it.thumbnailUrl)
                                        }
                                        guestStories.forEach {
                                            MediaHelper.deleteLocalMediaIfOwned(context, it.mediaUrl)
                                        }
                                        themePreferences.clearGuestData()
                                        onExitGuestToAuth()
                                    }
                                },
                                onReact = toggleReaction,
                                onOpenComments = { post ->
                                    activeCommentTargetKey = "post_${post.id}"
                                    sharedCommentsPost = post
                                },
                                onShare = { postId ->
                                    scope.launch {
                                        themePreferences.saveGuestPosts(
                                            guestPosts.map { p -> if (p.id == postId) p.copy(sharesCount = p.sharesCount + 1L) else p }
                                        )
                                    }
                                },
                                onToggleSave = { post -> toggleBookmark("post", post.id) },
                                onDeletePost = { post ->
                                    post.mediaUrls.forEach { MediaHelper.deleteLocalMediaIfOwned(context, it) }
                                    scope.launch {
                                        themePreferences.saveGuestPosts(guestPosts.filterNot { it.id == post.id })
                                    }
                                },
                                onHashtagClick = { tag ->
                                    exploreQuery = "#$tag"
                                    navController.navigate(Routes.EXPLORE)
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    sharedCommentsPost?.let { post ->
        CommentsBottomSheet(
            targetTitle = "Guest comments",
            commentsState = activeCommentsState,
            currentUserId = guestUser.userId,
            onDismiss = {
                activeCommentTargetKey = null
                sharedCommentsPost = null
            },
            onSendComment = { parentId, text, done ->
                addLocalComment("post", post.id, parentId, text, done)
            },
            onDeleteComment = deleteLocalComment
        )
    }

    signInPromptFeature?.let { feature ->
        AlertDialog(
            onDismissRequest = { signInPromptFeature = null },
            title = { Text("Sign in for $feature") },
            text = {
                Text("You are browsing Sphora in Guest Mode. Sign in with Google or your Mobile Number to unlock $feature and cloud sync.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        signInPromptFeature = null
                        exitToAuth()
                    },
                    modifier = Modifier.testTag("guest_prompt_sign_in_button")
                ) {
                    Text("Sign In / Create Account")
                }
            },
            dismissButton = {
                TextButton(onClick = { signInPromptFeature = null }) {
                    Text("Stay as Guest")
                }
            }
        )
    }
}

@Composable
private fun GuestModeBanner(onSignInClick: () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("guest_mode_banner")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Filled.PersonOutline,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Guest Mode • Local on-device",
                    style = MaterialTheme.typography.labelLarge
                )
            }
            TextButton(
                onClick = onSignInClick,
                modifier = Modifier.testTag("guest_banner_sign_in_button")
            ) {
                Text("Sign In", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GuestProfileScreen(
    guestUser: UserProfile,
    darkMode: Boolean,
    posts: List<Post>,
    reels: List<Reel>,
    bookmarks: List<Bookmark>,
    myReactions: Map<String, Reaction>,
    onToggleTheme: (Boolean) -> Unit,
    onSignInRequested: () -> Unit,
    onReportProfile: () -> Unit,
    onClearGuestData: () -> Unit,
    onReact: (String, String, String, String) -> Unit,
    onOpenComments: (Post) -> Unit,
    onShare: (String) -> Unit,
    onToggleSave: (Post) -> Unit,
    onDeletePost: (Post) -> Unit,
    onHashtagClick: (String) -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("@${guestUser.username}") },
                actions = {
                    IconButton(
                        onClick = onReportProfile,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("guest_report_profile_topbar_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Flag,
                            contentDescription = "Report Profile",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                    IconButton(
                        onClick = { onToggleTheme(!darkMode) },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("guest_theme_toggle_button")
                    ) {
                        Icon(
                            imageVector = if (darkMode) Icons.Filled.LightMode else Icons.Filled.DarkMode,
                            contentDescription = "Toggle Dark/Light Theme"
                        )
                    }
                    IconButton(
                        onClick = onSignInRequested,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("guest_exit_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Login, contentDescription = "Sign In or Create Account")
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
                    .testTag("guest_profile_list"),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    Card(
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(64.dp)
                                        .clip(RoundedCornerShape(20.dp))
                                        .background(
                                            Brush.linearGradient(
                                                listOf(
                                                    MaterialTheme.colorScheme.primary,
                                                    MaterialTheme.colorScheme.secondary
                                                )
                                            )
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    UserAvatar(
                                        avatarUrl = "",
                                        displayName = guestUser.displayName,
                                        size = 64.dp
                                    )
                                }
                                Spacer(Modifier.width(14.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = guestUser.displayName,
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Guest Mode • Saved locally on device",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            Text(
                                text = guestUser.bio,
                                style = MaterialTheme.typography.bodyMedium
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("${posts.size}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text("Local Posts", style = MaterialTheme.typography.labelSmall)
                                }
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("${reels.size}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text("Local Reels", style = MaterialTheme.typography.labelSmall)
                                }
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("${bookmarks.size}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text("Saved", style = MaterialTheme.typography.labelSmall)
                                }
                            }

                            Button(
                                onClick = onSignInRequested,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("guest_profile_sign_in_button"),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Login, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("Sign In or Create Account", fontWeight = FontWeight.Bold)
                            }

                            OutlinedButton(
                                onClick = onReportProfile,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("guest_report_profile_button"),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Icon(
                                    Icons.Filled.Flag,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                    tint = MaterialTheme.colorScheme.error
                                )
                                Spacer(Modifier.width(6.dp))
                                Text("Report", color = MaterialTheme.colorScheme.error)
                            }

                            if (posts.isNotEmpty() || reels.isNotEmpty() || bookmarks.isNotEmpty()) {
                                OutlinedButton(
                                    onClick = onClearGuestData,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("clear_guest_data_button"),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Icon(Icons.Filled.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Clear Guest Data & Exit")
                                }
                            }
                        }
                    }
                }

                item {
                    TabRow(selectedTabIndex = selectedTab) {
                        Tab(
                            selected = selectedTab == 0,
                            onClick = { selectedTab = 0 },
                            text = { Text("Posts") },
                            icon = { Icon(Icons.Filled.GridOn, contentDescription = null) }
                        )
                        Tab(
                            selected = selectedTab == 1,
                            onClick = { selectedTab = 1 },
                            text = { Text("Saved") },
                            icon = { Icon(Icons.Filled.Bookmark, contentDescription = null) }
                        )
                    }
                }

                when (selectedTab) {
                    0 -> {
                        if (posts.isEmpty()) {
                            item {
                                EmptyStateCard(
                                    icon = Icons.Filled.GridOn,
                                    title = "No local guest posts yet",
                                    subtitle = "Create posts from Home to preview photos, videos, and captions locally without signing in."
                                )
                            }
                        } else {
                            items(posts, key = { it.id }) { post ->
                                PostCard(
                                    post = post,
                                    currentUserId = guestUser.userId,
                                    myReaction = myReactions["post_${post.id}"],
                                    isSaved = bookmarks.any { it.targetType == "post" && it.targetId == post.id },
                                    onAuthorClick = {},
                                    onReact = { kind -> onReact("post", post.id, post.authorId, kind) },
                                    onOpenComments = { onOpenComments(post) },
                                    onShare = { onShare(post.id) },
                                    onToggleSave = { onToggleSave(post) },
                                    onDelete = { onDeletePost(post) },
                                    onReport = {},
                                    onHashtagClick = onHashtagClick
                                )
                            }
                        }
                    }
                    else -> {
                        if (bookmarks.isEmpty()) {
                            item {
                                EmptyStateCard(
                                    icon = Icons.Filled.Bookmark,
                                    title = "No saved items",
                                    subtitle = "Bookmark posts or reels during your Guest session to revisit them here."
                                )
                            }
                        } else {
                            items(bookmarks, key = { it.id }) { bm ->
                                Card(
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Bookmark,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.secondary
                                        )
                                        Spacer(Modifier.width(10.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "@${bm.authorUsername} • ${bm.targetType}",
                                                style = MaterialTheme.typography.labelLarge
                                            )
                                            if (bm.titleSnippet.isNotBlank()) {
                                                Text(
                                                    text = bm.titleSnippet,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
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
}
