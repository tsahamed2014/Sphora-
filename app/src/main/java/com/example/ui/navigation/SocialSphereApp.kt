package com.example.ui.navigation

import android.content.Intent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.R
import com.example.data.firebase.ThemePreferences
import com.example.data.model.Conversation
import com.example.data.model.Post
import com.example.data.model.UserProfile
import com.example.data.repository.AdminRepository
import com.example.data.repository.AuthRepository
import com.example.data.repository.MessagingRepository
import com.example.data.repository.SocialRepository
import com.example.data.repository.signOutUser
import com.example.ui.admin.AdminScreen
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.ProfileOnboardingScreen
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorBanner
import com.example.ui.components.ReportContentDialog
import com.example.ui.explore.ExploreScreen
import com.example.ui.feed.CommentsBottomSheet
import com.example.ui.feed.HomeFeedScreen
import com.example.ui.guest.GuestModeShell
import com.example.ui.messaging.ChatScreen
import com.example.ui.messaging.ConversationsScreen
import com.example.ui.notifications.NotificationsScreen
import com.example.ui.profile.ProfileScreen
import com.example.ui.reels.ReelsScreen
import com.example.ui.state.AdminViewModel
import com.example.ui.state.SocialViewModel
import com.example.ui.state.UiState
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

object Routes {
    const val HOME = "home"
    const val EXPLORE = "explore"
    const val REELS = "reels"
    const val NOTIFICATIONS = "notifications"
    const val PROFILE = "profile"
    const val USER_PROFILE = "user_profile/{userId}"
    const val MESSAGES = "messages"
    const val CHAT = "chat/{conversationId}"
    const val ADMIN = "admin"
}

private data class BottomTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val bottomTabs = listOf(
    BottomTab(Routes.HOME, "Home", Icons.Filled.Home, Icons.Outlined.Home),
    BottomTab(Routes.EXPLORE, "Explore", Icons.Filled.Explore, Icons.Outlined.Explore),
    BottomTab(Routes.REELS, "Reels", Icons.Filled.Movie, Icons.Outlined.Movie),
    BottomTab(Routes.NOTIFICATIONS, "Activity", Icons.Filled.Notifications, Icons.Outlined.Notifications),
    BottomTab(Routes.PROFILE, "Profile", Icons.Filled.Person, Icons.Outlined.Person)
)

@Composable
fun SocialSphereRoot(
    deepLinkUri: String?,
    themePreferences: ThemePreferences,
    darkMode: Boolean
) {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    val isGuestPersisted by themePreferences.guestModeEnabledFlow.collectAsStateWithLifecycle(initialValue = false)
    var guestEnteredInSession by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    LaunchedEffect(user?.uid) {
        if (user != null) {
            guestEnteredInSession = false
            themePreferences.setGuestModeEnabled(false)
        }
    }

    when {
        user != null -> {
            key(user.uid) {
                AuthenticatedShell(
                    currentUserId = user.uid,
                    deepLinkUri = deepLinkUri,
                    themePreferences = themePreferences,
                    darkMode = darkMode
                )
            }
        }
        isGuestPersisted || guestEnteredInSession -> {
            GuestModeShell(
                themePreferences = themePreferences,
                darkMode = darkMode,
                onExitGuestToAuth = { guestEnteredInSession = false }
            )
        }
        else -> {
            AuthScreen(
                themePreferences = themePreferences,
                onAuthSuccess = {
                    guestEnteredInSession = false
                    currentUser = Firebase.auth.currentUser
                },
                onContinueAsGuest = {
                    guestEnteredInSession = true
                }
            )
        }
    }
}

@Composable
private fun AuthenticatedShell(
    currentUserId: String,
    deepLinkUri: String?,
    themePreferences: ThemePreferences,
    darkMode: Boolean
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val socialViewModel: SocialViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                SocialViewModel(
                    currentUserId = currentUserId,
                    authRepository = AuthRepository(db),
                    socialRepository = SocialRepository(db),
                    messagingRepository = MessagingRepository(db),
                    themePreferences = themePreferences
                )
            }
        }
    )

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, socialViewModel) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> socialViewModel.setOnlineStatus(true)
                Lifecycle.Event.ON_STOP -> socialViewModel.setOnlineStatus(false)
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val performSignOut: () -> Unit = {
        socialViewModel.prepareSignOut {
            signOutUser(credentialManager, scope)
        }
    }

    val profileState by socialViewModel.myProfileState.collectAsStateWithLifecycle()
    val settings by socialViewModel.globalSettings.collectAsStateWithLifecycle()
    val isAdmin by socialViewModel.isAdmin.collectAsStateWithLifecycle()
    val isBusy by socialViewModel.isBusy.collectAsStateWithLifecycle()
    val statusMsg by socialViewModel.statusMessage.collectAsStateWithLifecycle()

    if (settings.maintenanceMode && !isAdmin) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            EmptyStateCard(
                icon = Icons.Filled.Build,
                title = "${settings.appName.ifBlank { "Sphora" }} Maintenance",
                subtitle = "We are performing scheduled platform upgrades. Administrators remain able to sign in. Please check back shortly.",
                actionLabel = "Sign Out",
                onAction = performSignOut
            )
        }
        return
    }

    when (val pState = profileState) {
        is UiState.Loading -> {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        }
        is UiState.Error -> {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                ErrorBanner(pState.message)
            }
        }
        is UiState.Success -> {
            val myProfile = pState.data
            if (myProfile == null) {
                if (!settings.allowRegistrations && !isAdmin) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        EmptyStateCard(
                            icon = Icons.Filled.Lock,
                            title = "Registrations Paused",
                            subtitle = "New creator sign-ups are temporarily paused by administrators. Try again later or switch to an existing account.",
                            actionLabel = "Switch Account",
                            onAction = performSignOut
                        )
                    }
                } else {
                    ProfileOnboardingScreen(
                        isBusy = isBusy,
                        statusMessage = statusMsg,
                        onCreateProfile = { name, handle, bio, loc, vis ->
                            socialViewModel.createInitialProfile(name, handle, bio, loc, vis)
                        },
                        onSignOut = performSignOut
                    )
                }
            } else if (myProfile.accountStatus == "banned" || myProfile.accountStatus == "suspended") {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    EmptyStateCard(
                        icon = Icons.Filled.Person,
                        title = "Account ${myProfile.accountStatus.replaceFirstChar { it.uppercase() }}",
                        subtitle = "Your account access has been restricted by moderation. Contact support if you believe this is an error.",
                        actionLabel = "Sign Out",
                        onAction = performSignOut
                    )
                }
            } else {
                MainNavScaffold(
                    currentUser = myProfile,
                    deepLinkUri = deepLinkUri,
                    darkMode = darkMode,
                    socialViewModel = socialViewModel,
                    onSignOut = performSignOut
                )
            }
        }
    }
}

@Composable
private fun MainNavScaffold(
    currentUser: UserProfile,
    deepLinkUri: String?,
    darkMode: Boolean,
    socialViewModel: SocialViewModel,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val snackbarHostState = remember { SnackbarHostState() }

    val isAdmin by socialViewModel.isAdmin.collectAsStateWithLifecycle()
    val postsState by socialViewModel.feedPostsState.collectAsStateWithLifecycle()
    val reelsState by socialViewModel.reelsState.collectAsStateWithLifecycle()
    val storiesState by socialViewModel.storiesState.collectAsStateWithLifecycle()
    val commentsState by socialViewModel.commentsState.collectAsStateWithLifecycle()
    val storyViews by socialViewModel.storyViewsState.collectAsStateWithLifecycle()
    val myReactions by socialViewModel.myReactions.collectAsStateWithLifecycle()
    val myBookmarks by socialViewModel.myBookmarks.collectAsStateWithLifecycle()
    val activeUsersState by socialViewModel.activeUsersState.collectAsStateWithLifecycle()
    val following by socialViewModel.followingState.collectAsStateWithLifecycle()
    val followers by socialViewModel.followersState.collectAsStateWithLifecycle()
    val conversationsState by socialViewModel.conversationsState.collectAsStateWithLifecycle()
    val activeMessagesState by socialViewModel.activeMessagesState.collectAsStateWithLifecycle()
    val notificationsState by socialViewModel.notificationsState.collectAsStateWithLifecycle()
    val unreadNotifications by socialViewModel.unreadNotificationCount.collectAsStateWithLifecycle()
    val privateInfoState by socialViewModel.privateInfoState.collectAsStateWithLifecycle()
    val inspectedUserState by socialViewModel.inspectedUserProfileState.collectAsStateWithLifecycle()
    val inspectedPosts by socialViewModel.inspectedUserPosts.collectAsStateWithLifecycle()
    val inspectedReels by socialViewModel.inspectedUserReels.collectAsStateWithLifecycle()
    val sortMode by socialViewModel.feedSortMode.collectAsStateWithLifecycle()
    val settings by socialViewModel.globalSettings.collectAsStateWithLifecycle()
    val uploadProgress by socialViewModel.uploadProgress.collectAsStateWithLifecycle()
    val isBusy by socialViewModel.isBusy.collectAsStateWithLifecycle()
    val statusMsg by socialViewModel.statusMessage.collectAsStateWithLifecycle()

    var exploreQuery by remember { mutableStateOf("") }
    var sharedCommentsPost by remember { mutableStateOf<Post?>(null) }
    var sharedReportPost by remember { mutableStateOf<Post?>(null) }

    LaunchedEffect(statusMsg) {
        if (!statusMsg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(statusMsg!!)
            socialViewModel.clearStatusMessage()
        }
    }

    LaunchedEffect(deepLinkUri) {
        if (!deepLinkUri.isNullOrBlank()) {
            when {
                deepLinkUri.contains("/admin") -> navController.navigate(Routes.ADMIN)
                deepLinkUri.contains("/reel/") -> navController.navigate(Routes.REELS)
                deepLinkUri.contains("/profile/") -> {
                    val uid = deepLinkUri.substringAfter("/profile/").substringBefore("?")
                    if (uid.isNotBlank()) navController.navigate("user_profile/$uid")
                }
            }
        }
    }

    val showPrimaryNav = currentRoute in bottomTabs.map { it.route }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp && showPrimaryNav

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            contentWindowInsets = WindowInsets.navigationBars,
            bottomBar = {
                if (showPrimaryNav && !useRail) {
                    NavigationBar {
                        bottomTabs.forEach { tab ->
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
                                    if (tab.route == Routes.NOTIFICATIONS && unreadNotifications > 0) {
                                        BadgedBox(badge = { Badge { Text("$unreadNotifications") } }) {
                                            Icon(if (selected) tab.selectedIcon else tab.unselectedIcon, contentDescription = tab.label)
                                        }
                                    } else {
                                        Icon(if (selected) tab.selectedIcon else tab.unselectedIcon, contentDescription = tab.label)
                                    }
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
                        bottomTabs.forEach { tab ->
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
                                    Icon(if (selected) tab.selectedIcon else tab.unselectedIcon, contentDescription = tab.label)
                                },
                                label = { Text(tab.label) }
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = Routes.HOME,
                    modifier = Modifier.weight(1f)
                ) {
                    composable(Routes.HOME) {
                        HomeFeedScreen(
                            currentUser = currentUser,
                            isAdmin = isAdmin,
                            postsState = postsState,
                            storiesState = storiesState,
                            commentsState = commentsState,
                            storyViews = storyViews,
                            myReactions = myReactions,
                            myBookmarks = myBookmarks,
                            sortMode = sortMode,
                            settings = settings,
                            uploadProgress = uploadProgress,
                            isBusy = isBusy,
                            onSelectSortMode = socialViewModel::setFeedSortMode,
                            onLoadMore = socialViewModel::loadMoreFeedPosts,
                            onOpenMessages = { navController.navigate(Routes.MESSAGES) },
                            onOpenAdmin = { navController.navigate(Routes.ADMIN) },
                            onAuthorClick = { uid ->
                                if (uid == currentUser.userId) navController.navigate(Routes.PROFILE)
                                else navController.navigate("user_profile/$uid")
                            },
                            onHashtagClick = { tag ->
                                exploreQuery = "#$tag"
                                navController.navigate(Routes.EXPLORE)
                            },
                            onReact = socialViewModel::toggleReaction,
                            onOpenComments = socialViewModel::openComments,
                            onCloseComments = socialViewModel::closeComments,
                            onSubmitComment = socialViewModel::addComment,
                            onDeleteComment = socialViewModel::deleteComment,
                            onShare = socialViewModel::shareItem,
                            onToggleSave = { post, _ ->
                                socialViewModel.toggleBookmark(
                                    "post",
                                    post.id,
                                    post.caption.take(120),
                                    post.mediaUrls.firstOrNull() ?: "",
                                    post.authorUsername
                                )
                            },
                            onDeletePost = { post -> socialViewModel.deletePost(context, post) },
                            onReport = socialViewModel::submitReport,
                            onProcessMedia = { uri, cb -> socialViewModel.processMediaUri(context, uri, cb) },
                            onProcessMediaList = { uris, onOk, onErr ->
                                socialViewModel.processMediaUris(context, uris, onOk) { failedUri, _ -> onErr(failedUri) }
                            },
                            onPublishPost = socialViewModel::publishPost,
                            onOpenStory = socialViewModel::openStory,
                            onPublishStory = socialViewModel::publishStory,
                            onReplyStory = socialViewModel::replyToStory
                        )
                    }

                    composable(Routes.EXPLORE) {
                        ExploreScreen(
                            currentUserId = currentUser.userId,
                            initialQuery = exploreQuery,
                            usersState = activeUsersState,
                            postsState = postsState,
                            following = following,
                            myReactions = myReactions,
                            myBookmarks = myBookmarks,
                            settings = settings,
                            onToggleFollow = socialViewModel::toggleFollow,
                            onStartChat = { target ->
                                socialViewModel.startConversation(target) { convId ->
                                    navController.navigate("chat/$convId")
                                }
                            },
                            onAuthorClick = { uid ->
                                if (uid == currentUser.userId) navController.navigate(Routes.PROFILE)
                                else navController.navigate("user_profile/$uid")
                            },
                            onReact = socialViewModel::toggleReaction,
                            onOpenComments = { post ->
                                socialViewModel.openComments("post", post.id)
                                sharedCommentsPost = post
                            },
                            onShare = { postId -> socialViewModel.shareItem("post", postId) },
                            onToggleSave = { post, _ ->
                                socialViewModel.toggleBookmark(
                                    "post",
                                    post.id,
                                    post.caption.take(120),
                                    post.mediaUrls.firstOrNull() ?: "",
                                    post.authorUsername
                                )
                            },
                            onDeletePost = { post -> socialViewModel.deletePost(context, post) },
                            onReportPost = { post -> sharedReportPost = post }
                        )
                    }

                    composable(Routes.REELS) {
                        val users = (activeUsersState as? UiState.Success)?.data ?: emptyList()
                        ReelsScreen(
                            currentUser = currentUser,
                            reelsState = reelsState,
                            commentsState = commentsState,
                            myReactions = myReactions,
                            myBookmarks = myBookmarks,
                            following = following,
                            uploadProgress = uploadProgress,
                            isBusy = isBusy,
                            onViewReel = socialViewModel::incrementReelView,
                            onReact = { reel -> socialViewModel.toggleReaction("reel", reel.id, reel.authorId, "like") },
                            onOpenComments = { reelId -> socialViewModel.openComments("reel", reelId) },
                            onCloseComments = socialViewModel::closeComments,
                            onSubmitComment = { reelId, ownerId, parentId, text, done ->
                                socialViewModel.addComment("reel", reelId, ownerId, parentId, text, done)
                            },
                            onDeleteComment = socialViewModel::deleteComment,
                            onShare = { reel -> socialViewModel.shareItem("reel", reel.id) },
                            onToggleSave = { reel, _ ->
                                socialViewModel.toggleBookmark("reel", reel.id, reel.caption.take(120), reel.thumbnailUrl, reel.authorUsername)
                            },
                            onFollowAuthor = { reel ->
                                val target = users.firstOrNull { it.userId == reel.authorId }
                                    ?: UserProfile(userId = reel.authorId, displayName = reel.authorName, username = reel.authorUsername)
                                socialViewModel.toggleFollow(target)
                            },
                            onReport = { reel, reason, details ->
                                socialViewModel.submitReport("reel", reel.id, reel.authorId, reason, details)
                            },
                            onProcessMedia = { uri, cb -> socialViewModel.processMediaUri(context, uri, cb) },
                            onPublishReel = socialViewModel::publishReel
                        )
                    }

                    composable(Routes.NOTIFICATIONS) {
                        NotificationsScreen(
                            notificationsState = notificationsState,
                            privateInfo = (privateInfoState as? UiState.Success)?.data,
                            onMarkRead = socialViewModel::markNotificationRead,
                            onMarkAllRead = socialViewModel::markAllNotificationsRead,
                            onSavePrefs = socialViewModel::updateNotificationPrefs
                        )
                    }

                    composable(Routes.PROFILE) {
                        LaunchedEffect(currentUser.userId) {
                            socialViewModel.inspectProfile(currentUser.userId)
                        }
                        ProfileScreen(
                            profile = currentUser,
                            isOwnProfile = true,
                            isAdmin = isAdmin,
                            isFollowing = false,
                            darkMode = darkMode,
                            posts = inspectedPosts,
                            reels = inspectedReels,
                            bookmarks = myBookmarks,
                            myReactions = myReactions,
                            followers = followers,
                            following = following,
                            uploadProgress = uploadProgress,
                            isBusy = isBusy,
                            onBack = null,
                            onToggleTheme = socialViewModel::setDarkMode,
                            onToggleFollow = {},
                            onStartChat = {},
                            onOpenUserProfile = { uid ->
                                if (uid != currentUser.userId) navController.navigate("user_profile/$uid")
                            },
                            onOpenAdmin = { navController.navigate(Routes.ADMIN) },
                            onSignOut = onSignOut,
                            onDeleteAccount = {
                                socialViewModel.deleteAccount(currentUser.username) {
                                    onSignOut()
                                }
                            },
                            onProcessMedia = { uri, cb -> socialViewModel.processMediaUri(context, uri, cb) },
                            onSaveProfile = socialViewModel::updateProfile,
                            onReact = socialViewModel::toggleReaction,
                            onOpenComments = { post ->
                                socialViewModel.openComments("post", post.id)
                                sharedCommentsPost = post
                            },
                            onShare = { postId -> socialViewModel.shareItem("post", postId) },
                            onToggleSave = { post, _ ->
                                socialViewModel.toggleBookmark("post", post.id, post.caption.take(120), post.mediaUrls.firstOrNull() ?: "", post.authorUsername)
                            },
                            onDeletePost = { post -> socialViewModel.deletePost(context, post) },
                            onReportPost = { post -> sharedReportPost = post },
                            onReportUser = { targetUser, reason, details ->
                                socialViewModel.submitReport("user", targetUser.userId, targetUser.userId, reason, details)
                            }
                        )
                    }

                    composable(Routes.USER_PROFILE) { entry ->
                        val targetUid = entry.arguments?.getString("userId") ?: currentUser.userId
                        LaunchedEffect(targetUid) {
                            socialViewModel.inspectProfile(targetUid)
                        }
                        val users = (activeUsersState as? UiState.Success)?.data ?: emptyList()
                        val remoteProfile = (inspectedUserState as? UiState.Success)?.data
                        val targetProfile = remoteProfile?.takeIf { it.userId == targetUid }
                            ?: users.firstOrNull { it.userId == targetUid }
                            ?: UserProfile(userId = targetUid, displayName = "Creator", username = "user")
                        val isFollowingTarget = following.any { it.targetUserId == targetUid }

                        ProfileScreen(
                            profile = targetProfile,
                            isOwnProfile = targetUid == currentUser.userId,
                            isAdmin = isAdmin,
                            isFollowing = isFollowingTarget,
                            darkMode = darkMode,
                            posts = inspectedPosts,
                            reels = inspectedReels,
                            bookmarks = emptyList(),
                            myReactions = myReactions,
                            uploadProgress = uploadProgress,
                            isBusy = isBusy,
                            onBack = { navController.popBackStack() },
                            onToggleTheme = socialViewModel::setDarkMode,
                            onToggleFollow = socialViewModel::toggleFollow,
                            onStartChat = { user ->
                                socialViewModel.startConversation(user) { convId ->
                                    navController.navigate("chat/$convId")
                                }
                            },
                            onOpenUserProfile = { uid ->
                                if (uid == currentUser.userId) navController.navigate(Routes.PROFILE)
                                else navController.navigate("user_profile/$uid")
                            },
                            onOpenAdmin = { navController.navigate(Routes.ADMIN) },
                            onSignOut = onSignOut,
                            onDeleteAccount = {},
                            onProcessMedia = { uri, cb -> socialViewModel.processMediaUri(context, uri, cb) },
                            onSaveProfile = socialViewModel::updateProfile,
                            onReact = socialViewModel::toggleReaction,
                            onOpenComments = { post ->
                                socialViewModel.openComments("post", post.id)
                                sharedCommentsPost = post
                            },
                            onShare = { postId -> socialViewModel.shareItem("post", postId) },
                            onToggleSave = { post, _ ->
                                socialViewModel.toggleBookmark("post", post.id, post.caption.take(120), post.mediaUrls.firstOrNull() ?: "", post.authorUsername)
                            },
                            onDeletePost = { post -> socialViewModel.deletePost(context, post) },
                            onReportPost = { post -> sharedReportPost = post },
                            onReportUser = { targetUser, reason, details ->
                                socialViewModel.submitReport("user", targetUser.userId, targetUser.userId, reason, details)
                            }
                        )
                    }

                    composable(Routes.MESSAGES) {
                        val users = (activeUsersState as? UiState.Success)?.data ?: emptyList()
                        ConversationsScreen(
                            currentUserId = currentUser.userId,
                            conversationsState = conversationsState,
                            allUsers = users,
                            onBack = { navController.popBackStack() },
                            onOpenConversation = { conv, _ ->
                                socialViewModel.openConversation(conv.id)
                                navController.navigate("chat/${conv.id}")
                            },
                            onStartChatWithUser = { user ->
                                socialViewModel.startConversation(user) { convId ->
                                    navController.navigate("chat/$convId")
                                }
                            }
                        )
                    }

                    composable(Routes.CHAT) { entry ->
                        val convId = entry.arguments?.getString("conversationId") ?: ""
                        LaunchedEffect(convId) {
                            if (convId.isNotBlank()) socialViewModel.openConversation(convId)
                        }
                        val convs = (conversationsState as? UiState.Success)?.data ?: emptyList()
                        val conv: Conversation? = convs.firstOrNull { it.id == convId }
                        val otherUid = conv?.participantIds?.firstOrNull { it != currentUser.userId }
                            ?: convId.split("_").firstOrNull { it != currentUser.userId } ?: ""
                        LaunchedEffect(otherUid) {
                            if (otherUid.isNotBlank()) socialViewModel.inspectProfile(otherUid)
                        }
                        val users = (activeUsersState as? UiState.Success)?.data ?: emptyList()
                        val remoteOther = (inspectedUserState as? UiState.Success)?.data?.takeIf { it.userId == otherUid }
                        val otherUser = remoteOther ?: users.firstOrNull { it.userId == otherUid }

                        ChatScreen(
                            currentUserId = currentUser.userId,
                            conversation = conv,
                            otherUser = otherUser,
                            messagesState = activeMessagesState,
                            uploadProgress = uploadProgress,
                            onBack = { navController.popBackStack() },
                            onMarkRead = socialViewModel::markMessagesRead,
                            onProcessMedia = { uri, cb -> socialViewModel.processMediaUri(context, uri, cb) },
                            onSendMessage = { text, mediaUrl, mediaType, done ->
                                socialViewModel.sendMessage(convId, otherUid, text, mediaUrl, mediaType, done)
                            },
                            onToggleBlock = socialViewModel::toggleBlockConversation,
                            onReportUser = { uid, reason, details ->
                                socialViewModel.submitReport("user", uid, uid, reason, details)
                            }
                        )
                    }

                    composable(Routes.ADMIN) {
                        val adminViewModel: AdminViewModel = viewModel(
                            key = "admin_${currentUser.userId}",
                            factory = viewModelFactory {
                                initializer {
                                    val app = checkNotNull(this[APPLICATION_KEY])
                                    val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                                    AdminViewModel(
                                        currentUserId = currentUser.userId,
                                        adminRepository = AdminRepository(db),
                                        socialRepository = SocialRepository(db)
                                    )
                                }
                            }
                        )
                        AdminScreen(
                            isAuthorizedAdmin = isAdmin,
                            adminViewModel = adminViewModel,
                            onBack = { navController.popBackStack() },
                            onSignOut = onSignOut
                        )
                    }
                }
            }
        }
    }

    sharedCommentsPost?.let { post ->
        CommentsBottomSheet(
            targetTitle = "Comments on @${post.authorUsername}'s post",
            commentsState = commentsState,
            currentUserId = currentUser.userId,
            onDismiss = {
                socialViewModel.closeComments()
                sharedCommentsPost = null
            },
            onSendComment = { parentId, text, done ->
                socialViewModel.addComment("post", post.id, post.authorId, parentId, text, done)
            },
            onDeleteComment = socialViewModel::deleteComment
        )
    }

    sharedReportPost?.let { post ->
        ReportContentDialog(
            targetLabel = "post",
            onDismiss = { sharedReportPost = null },
            onSubmit = { reason, details ->
                socialViewModel.submitReport("post", post.id, post.authorId, reason, details)
                sharedReportPost = null
            }
        )
    }
}
