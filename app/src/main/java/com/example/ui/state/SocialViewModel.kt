package com.example.ui.state

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firebase.MediaHelper
import com.example.data.firebase.ProcessedMedia
import com.example.data.firebase.ThemePreferences
import com.example.data.firebase.unwrapFirestoreErrorMessage
import com.example.data.model.AppNotification
import com.example.data.model.Bookmark
import com.example.data.model.Comment
import com.example.data.model.Conversation
import com.example.data.model.DirectMessage
import com.example.data.model.FeedSortMode
import com.example.data.model.FollowerEdge
import com.example.data.model.FollowingEdge
import com.example.data.model.PlatformSettings
import com.example.data.model.Post
import com.example.data.model.Reaction
import com.example.data.model.Reel
import com.example.data.model.SavedAccount
import com.example.data.model.Story
import com.example.data.model.StoryView
import com.example.data.model.UserPrivateInfo
import com.example.data.model.UserProfile
import com.example.data.repository.AuthRepository
import com.example.data.repository.MessagingRepository
import com.example.data.repository.SocialRepository
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.auth
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException

class SocialViewModel(
    private val currentUserId: String,
    private val authRepository: AuthRepository,
    private val socialRepository: SocialRepository,
    private val messagingRepository: MessagingRepository,
    private val themePreferences: ThemePreferences
) : ViewModel() {

    private fun <T> Flow<T>.toUiState(fallbackError: String): StateFlow<UiState<T>> =
        map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val msg = unwrapFirestoreErrorMessage(error, fallbackError)
                if (error is CancellationException && msg == error.message) {
                    val hasFirestore = generateSequence<Throwable>(error) { it.cause }
                        .any { it is com.google.firebase.firestore.FirebaseFirestoreException }
                    if (!hasFirestore) throw error
                }
                emit(UiState.Error(msg))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    val myProfileState: StateFlow<UiState<UserProfile?>> =
        authRepository.observeUserProfile(currentUserId)
            .toUiState("Failed to load profile")

    val privateInfoState: StateFlow<UiState<UserPrivateInfo?>> =
        authRepository.observePrivateInfo(currentUserId)
            .toUiState("Failed to load preferences")

    private val _isAdmin = MutableStateFlow(false)
    val isAdmin: StateFlow<Boolean> = _isAdmin.asStateFlow()

    val globalSettings: StateFlow<PlatformSettings> =
        socialRepository.observeGlobalSettings()
            .catch { emit(PlatformSettings()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), PlatformSettings())

    private val _feedLimit = MutableStateFlow(20L)
    private val _feedSortMode = MutableStateFlow(FeedSortMode.RECOMMENDED)
    val feedSortMode: StateFlow<FeedSortMode> = _feedSortMode.asStateFlow()

    val followingState: StateFlow<List<FollowingEdge>> =
        socialRepository.observeMyFollowing()
            .catch { emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val followersState: StateFlow<List<FollowerEdge>> =
        socialRepository.observeMyFollowers()
            .catch { emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    private val rawPostsFlow: Flow<List<Post>> = _feedLimit.flatMapLatest { limit ->
        socialRepository.observePublicPosts(limit)
    }

    val feedPostsState: StateFlow<UiState<List<Post>>> = combine(
        rawPostsFlow,
        _feedSortMode,
        followingState
    ) { posts, sortMode, following ->
        val followedIds = following.map { it.targetUserId }.toSet()
        when (sortMode) {
            FeedSortMode.LATEST -> posts.sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            FeedSortMode.MOST_POPULAR -> posts.sortedByDescending {
                it.likesCount * 2L + it.commentsCount * 3L + it.sharesCount * 4L
            }
            FeedSortMode.FOLLOWING -> posts.filter { it.authorId in followedIds || it.authorId == currentUserId }
            FeedSortMode.RECOMMENDED -> posts.sortedByDescending { post ->
                val followBoost = if (post.authorId in followedIds) 15L else 0L
                val engagement = post.likesCount * 2L + post.commentsCount * 3L
                val recencyHours = ((Timestamp.now().seconds - (post.createdAt?.seconds ?: 0L)) / 3600L).coerceAtLeast(0L)
                followBoost + engagement - recencyHours
            }
        }
    }.toUiState("Failed to load home feed")

    val reelsState: StateFlow<UiState<List<Reel>>> =
        socialRepository.observeReels(25L)
            .toUiState("Failed to load reels")

    val storiesState: StateFlow<UiState<List<Story>>> =
        socialRepository.observeActiveStories()
            .toUiState("Failed to load stories")

    val myReactions: StateFlow<Map<String, Reaction>> =
        socialRepository.observeMyReactions()
            .catch { emit(emptyMap()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyMap())

    val myBookmarks: StateFlow<List<Bookmark>> =
        socialRepository.observeMyBookmarks()
            .catch { emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val activeUsersState: StateFlow<UiState<List<UserProfile>>> =
        socialRepository.observeActiveUsers()
            .toUiState("Failed to load creators")

    val conversationsState: StateFlow<UiState<List<Conversation>>> =
        messagingRepository.observeConversations()
            .toUiState("Failed to load conversations")

    val notificationsState: StateFlow<UiState<List<AppNotification>>> = combine(
        messagingRepository.observeNotifications(),
        authRepository.observePrivateInfo(currentUserId).catch { emit(null) }
    ) { notifications, prefs ->
        filterNotificationsByPrefs(notifications, prefs)
    }.toUiState("Failed to load notifications")

    val unreadNotificationCount: StateFlow<Int> = notificationsState
        .map { state ->
            if (state is UiState.Success) state.data.count { !it.readFlag } else 0
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), 0)

    private val _activeCommentTarget = MutableStateFlow<Pair<String, String>?>(null)
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val commentsState: StateFlow<UiState<List<Comment>>> = _activeCommentTarget
        .flatMapLatest { target ->
            if (target == null) flowOf(emptyList())
            else socialRepository.observeComments(target.first, target.second)
        }
        .toUiState("Failed to load comments")

    private val _activeStoryId = MutableStateFlow<String?>(null)
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val storyViewsState: StateFlow<List<StoryView>> = _activeStoryId
        .flatMapLatest { id ->
            if (id.isNullOrBlank()) flowOf(emptyList())
            else socialRepository.observeStoryViews(id)
        }
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val _activeConversationId = MutableStateFlow<String?>(null)
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val activeMessagesState: StateFlow<UiState<List<DirectMessage>>> = _activeConversationId
        .flatMapLatest { convId ->
            if (convId.isNullOrBlank()) flowOf(emptyList())
            else messagingRepository.observeMessages(convId)
        }
        .toUiState("Failed to load messages")

    private val _inspectedProfilePosts = MutableStateFlow<String?>(null)
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val inspectedUserProfileState: StateFlow<UiState<UserProfile?>> = _inspectedProfilePosts
        .flatMapLatest { uid ->
            val target = uid ?: currentUserId
            authRepository.observeUserProfile(target)
        }
        .toUiState("Failed to load user profile")

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val inspectedUserPosts: StateFlow<List<Post>> = _inspectedProfilePosts
        .flatMapLatest { uid ->
            val target = uid ?: currentUserId
            socialRepository.observeUserPosts(target)
        }
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val inspectedUserReels: StateFlow<List<Reel>> = _inspectedProfilePosts
        .flatMapLatest { uid ->
            val target = uid ?: currentUserId
            socialRepository.observeUserReels(target)
        }
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _uploadProgress = MutableStateFlow<Float?>(null)
    val uploadProgress: StateFlow<Float?> = _uploadProgress.asStateFlow()

    private val viewedReelIds = mutableSetOf<String>()

    val savedAccounts: StateFlow<List<SavedAccount>> =
        themePreferences.savedAccountsFlow
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val rememberLoginEnabled: StateFlow<Boolean> =
        themePreferences.rememberLoginEnabledFlow
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), true)

    init {
        viewModelScope.launch {
            _isAdmin.value = authRepository.checkIsAdmin(currentUserId)
            authRepository.updateOnlineStatus(true)
        }
        viewModelScope.launch {
            combine(
                myProfileState,
                privateInfoState,
                themePreferences.rememberLoginEnabledFlow
            ) { profileUi, privateUi, rememberEnabled ->
                Triple(profileUi, privateUi, rememberEnabled)
            }.collectLatest { (profileUi, privateUi, rememberEnabled) ->
                if (!rememberEnabled) return@collectLatest
                val profile = (profileUi as? UiState.Success)?.data ?: return@collectLatest
                val privateInfo = (privateUi as? UiState.Success)?.data
                val firebaseUser = Firebase.auth.currentUser
                val email = privateInfo?.email?.takeIf { it.isNotBlank() }
                    ?: firebaseUser?.email.orEmpty()
                val phone = privateInfo?.phoneNumber?.takeIf { it.isNotBlank() }
                    ?: firebaseUser?.phoneNumber.orEmpty()
                val provider = if (phone.isNotBlank() && email.isBlank()) "phone" else "google"
                themePreferences.upsertSavedAccount(
                    SavedAccount(
                        uid = profile.userId.ifBlank { currentUserId },
                        displayName = profile.displayName,
                        username = profile.username,
                        email = email,
                        phoneNumber = phone,
                        avatarUrl = profile.avatarUrl,
                        provider = provider,
                        lastUsedAtMillis = System.currentTimeMillis()
                    )
                )
            }
        }
    }

    fun setOnlineStatus(online: Boolean) {
        viewModelScope.launch {
            authRepository.updateOnlineStatus(online)
        }
    }

    fun prepareSignOut(onProceedSignOut: () -> Unit) {
        viewModelScope.launch {
            try {
                authRepository.updateOnlineStatus(false)
            } catch (_: Exception) {
            } finally {
                onProceedSignOut()
            }
        }
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    fun setFeedSortMode(mode: FeedSortMode) {
        _feedSortMode.value = mode
    }

    fun loadMoreFeedPosts() {
        _feedLimit.value = (_feedLimit.value + 20L).coerceAtMost(100L)
    }

    fun openComments(targetType: String, targetId: String) {
        _activeCommentTarget.value = targetType to targetId
    }

    fun closeComments() {
        _activeCommentTarget.value = null
    }

    fun openStory(story: Story) {
        _activeStoryId.value = story.id
        val profile = (myProfileState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            socialRepository.recordStoryView(story, profile)
        }
    }

    fun openConversation(conversationId: String) {
        _activeConversationId.value = conversationId
    }

    fun inspectProfile(userId: String?) {
        _inspectedProfilePosts.value = userId
    }

    fun refreshAdminRole() {
        viewModelScope.launch {
            _isAdmin.value = authRepository.checkIsAdmin(currentUserId)
        }
    }

    fun setDarkMode(enabled: Boolean) {
        viewModelScope.launch {
            themePreferences.setDarkMode(enabled)
            val priv = (privateInfoState.value as? UiState.Success)?.data
            if (priv != null) {
                authRepository.updatePrivatePreferences(
                    notifyLikes = priv.notifyLikes,
                    notifyComments = priv.notifyComments,
                    notifyFollows = priv.notifyFollows,
                    notifyMessages = priv.notifyMessages,
                    darkModeEnabled = enabled
                )
            }
        }
    }

    fun createInitialProfile(
        displayName: String,
        username: String,
        bio: String,
        location: String,
        visibility: String
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = authRepository.createInitialProfile(displayName, username, bio, location, visibility)
            _isBusy.value = false
            res.onSuccess {
                _statusMessage.value = "Welcome to Sphora!"
            }.onFailure {
                _statusMessage.value = it.localizedMessage ?: "Failed to create profile"
            }
        }
    }

    fun updateProfile(
        oldUsername: String,
        newUsername: String,
        displayName: String,
        bio: String,
        location: String,
        avatarUrl: String,
        coverUrl: String,
        visibility: String,
        onComplete: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = authRepository.updateProfile(
                oldUsername = oldUsername,
                newUsername = newUsername,
                displayName = displayName,
                bio = bio,
                location = location,
                avatarUrl = avatarUrl,
                coverUrl = coverUrl,
                accountVisibility = visibility
            )
            _isBusy.value = false
            res.onSuccess {
                _statusMessage.value = "Profile updated"
                onComplete()
            }.onFailure {
                _statusMessage.value = it.localizedMessage ?: "Failed to update profile"
            }
        }
    }

    fun processMediaUri(
        context: Context,
        uri: Uri,
        onResult: (ProcessedMedia) -> Unit
    ) {
        viewModelScope.launch {
            _uploadProgress.value = 0.05f
            val maxMb = globalSettings.value.maxUploadMb
            val res = MediaHelper.processPickedMedia(context, uri, maxMb) { progress ->
                _uploadProgress.value = progress
            }
            _uploadProgress.value = null
            res.onSuccess { processed ->
                onResult(processed)
            }.onFailure { err ->
                _statusMessage.value = err.localizedMessage ?: "Media processing failed. Tap to retry."
            }
        }
    }

    fun processMediaUris(
        context: Context,
        uris: List<Uri>,
        onItemProcessed: (ProcessedMedia) -> Unit,
        onItemFailed: (Uri, Throwable) -> Unit = { _, _ -> }
    ) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val total = uris.size.toFloat()
            val maxMb = globalSettings.value.maxUploadMb
            uris.forEachIndexed { idx, uri ->
                val base = idx / total
                val span = 1f / total
                _uploadProgress.value = (base + 0.05f * span).coerceIn(0.02f, 0.99f)
                val res = MediaHelper.processPickedMedia(context, uri, maxMb) { itemProgress ->
                    _uploadProgress.value = (base + itemProgress * span).coerceIn(0.02f, 1f)
                }
                res.onSuccess { processed ->
                    onItemProcessed(processed)
                }.onFailure { err ->
                    onItemFailed(uri, err)
                    _statusMessage.value = err.localizedMessage ?: "Media processing failed. Tap to retry."
                }
            }
            _uploadProgress.value = null
        }
    }

    fun publishPost(
        caption: String,
        mediaUrls: List<String>,
        mediaType: String,
        category: String,
        visibility: String,
        onSuccess: () -> Unit
    ) {
        val profile = (myProfileState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            _isBusy.value = true
            val res = socialRepository.createPost(profile, caption, mediaUrls, mediaType, category, visibility)
            _isBusy.value = false
            res.onSuccess {
                _statusMessage.value = "Post published"
                onSuccess()
            }.onFailure {
                _statusMessage.value = it.localizedMessage ?: "Could not publish post"
            }
        }
    }

    fun deletePost(context: Context, post: Post) {
        viewModelScope.launch {
            val res = socialRepository.deletePost(post)
            res.onSuccess {
                post.mediaUrls.forEach { MediaHelper.deleteLocalMediaIfOwned(context, it) }
                _statusMessage.value = "Post removed"
            }.onFailure {
                _statusMessage.value = it.localizedMessage ?: "Failed to delete post"
            }
        }
    }

    fun publishReel(
        videoUrl: String,
        thumbnailUrl: String,
        caption: String,
        audioTitle: String,
        durationSec: Long,
        onSuccess: () -> Unit
    ) {
        val profile = (myProfileState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            _isBusy.value = true
            val res = socialRepository.createReel(profile, videoUrl, thumbnailUrl, caption, audioTitle, durationSec)
            _isBusy.value = false
            res.onSuccess {
                _statusMessage.value = "Reel published"
                onSuccess()
            }.onFailure {
                _statusMessage.value = it.localizedMessage ?: "Could not publish reel"
            }
        }
    }

    fun incrementReelView(reelId: String) {
        if (!shouldRecordReelView(reelId, viewedReelIds)) return
        viewModelScope.launch {
            socialRepository.incrementReelView(reelId)
        }
    }

    fun publishStory(
        mediaUrl: String,
        mediaType: String,
        caption: String,
        onSuccess: () -> Unit
    ) {
        val profile = (myProfileState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            _isBusy.value = true
            val res = socialRepository.createStory(profile, mediaUrl, mediaType, caption)
            _isBusy.value = false
            res.onSuccess {
                _statusMessage.value = "Story shared for 24 hours"
                onSuccess()
            }.onFailure {
                _statusMessage.value = it.localizedMessage ?: "Could not publish story"
            }
        }
    }

    fun replyToStory(story: Story, replyText: String, onSuccess: () -> Unit) {
        val me = (myProfileState.value as? UiState.Success)?.data ?: return
        val clean = replyText.trim().take(1500)
        if (clean.isEmpty() || story.authorId == me.userId || story.authorId.isBlank()) return
        viewModelScope.launch {
            val target = UserProfile(
                userId = story.authorId,
                displayName = story.authorName,
                username = story.authorUsername,
                avatarUrl = story.authorAvatarUrl
            )
            val convRes = messagingRepository.getOrCreateConversation(me, target)
            convRes.onSuccess { convId ->
                val prefix = if (story.caption.isNotBlank()) {
                    "Replied to your story (\"${story.caption.take(40)}\"): "
                } else {
                    "Replied to your story: "
                }
                val sendRes = messagingRepository.sendMessage(
                    sender = me,
                    conversationId = convId,
                    recipientId = story.authorId,
                    text = "$prefix$clean"
                )
                sendRes.onSuccess {
                    _statusMessage.value = "Story reply sent to @${story.authorUsername}"
                    onSuccess()
                }.onFailure { err ->
                    _statusMessage.value = err.localizedMessage ?: "Failed to send story reply"
                }
            }.onFailure { err ->
                _statusMessage.value = err.localizedMessage ?: "Could not open conversation"
            }
        }
    }

    fun toggleReaction(
        targetType: String,
        targetId: String,
        targetOwnerId: String,
        reactionType: String
    ) {
        val profile = (myProfileState.value as? UiState.Success)?.data ?: return
        val existing = myReactions.value["${targetType}_$targetId"]
        viewModelScope.launch {
            val res = socialRepository.toggleReaction(
                actor = profile,
                targetType = targetType,
                targetId = targetId,
                targetOwnerId = targetOwnerId,
                reactionType = reactionType,
                existingReaction = existing
            )
            res.onFailure {
                _statusMessage.value = it.localizedMessage ?: "Action failed"
            }
        }
    }

    fun addComment(
        targetType: String,
        targetId: String,
        targetOwnerId: String,
        parentCommentId: String,
        text: String,
        onSuccess: () -> Unit
    ) {
        val profile = (myProfileState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            val res = socialRepository.addComment(profile, targetType, targetId, targetOwnerId, parentCommentId, text)
            res.onSuccess { onSuccess() }
                .onFailure { _statusMessage.value = it.localizedMessage ?: "Failed to comment" }
        }
    }

    fun deleteComment(comment: Comment) {
        viewModelScope.launch {
            val res = socialRepository.deleteComment(comment)
            res.onSuccess { _statusMessage.value = "Comment deleted" }
                .onFailure { _statusMessage.value = it.localizedMessage ?: "Failed to delete comment" }
        }
    }

    fun shareItem(targetType: String, targetId: String) {
        viewModelScope.launch {
            socialRepository.incrementShareCount(targetType, targetId)
        }
    }

    fun toggleBookmark(
        targetType: String,
        targetId: String,
        titleSnippet: String,
        mediaPreviewUrl: String,
        authorUsername: String
    ) {
        val saved = myBookmarks.value.any { it.targetType == targetType && it.targetId == targetId }
        viewModelScope.launch {
            val res = socialRepository.toggleBookmark(
                targetType = targetType,
                targetId = targetId,
                titleSnippet = titleSnippet,
                mediaPreviewUrl = mediaPreviewUrl,
                authorUsername = authorUsername,
                currentlySaved = saved
            )
            res.onSuccess {
                _statusMessage.value = if (saved) "Removed from Saved" else "Saved to bookmarks"
            }.onFailure {
                _statusMessage.value = it.localizedMessage ?: "Bookmark failed"
            }
        }
    }

    fun toggleFollow(target: UserProfile) {
        val me = (myProfileState.value as? UiState.Success)?.data ?: return
        val isFollowing = followingState.value.any { it.targetUserId == target.userId }
        viewModelScope.launch {
            val res = socialRepository.toggleFollow(me, target, isFollowing)
            res.onFailure {
                _statusMessage.value = it.localizedMessage ?: "Could not update follow state"
            }
        }
    }

    fun submitReport(
        targetType: String,
        targetId: String,
        targetOwnerId: String,
        reason: String,
        details: String
    ) {
        viewModelScope.launch {
            val res = socialRepository.submitReport(targetType, targetId, targetOwnerId, reason, details)
            res.onSuccess {
                _statusMessage.value = "Report submitted for moderator review"
            }.onFailure {
                _statusMessage.value = it.localizedMessage ?: "Report failed"
            }
        }
    }

    fun startConversation(other: UserProfile, onReady: (String) -> Unit) {
        val me = (myProfileState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            val res = messagingRepository.getOrCreateConversation(me, other)
            res.onSuccess { convId ->
                _activeConversationId.value = convId
                onReady(convId)
            }.onFailure {
                _statusMessage.value = it.localizedMessage ?: "Could not start chat"
            }
        }
    }

    fun sendMessage(
        conversationId: String,
        recipientId: String,
        text: String,
        mediaUrl: String = "",
        mediaType: String = "text",
        onSent: () -> Unit
    ) {
        val me = (myProfileState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            val res = messagingRepository.sendMessage(me, conversationId, recipientId, text, mediaUrl, mediaType)
            res.onSuccess { onSent() }
                .onFailure { _statusMessage.value = it.localizedMessage ?: "Failed to send message" }
        }
    }

    fun markMessagesRead(messages: List<DirectMessage>) {
        viewModelScope.launch {
            messagingRepository.markMessagesAsRead(messages)
        }
    }

    fun toggleBlockConversation(conversation: Conversation) {
        viewModelScope.launch {
            val res = messagingRepository.toggleBlockInConversation(conversation, currentUserId)
            res.onSuccess {
                val blocked = currentUserId !in conversation.blockedByUids
                _statusMessage.value = if (blocked) "User blocked in this chat" else "User unblocked"
            }
        }
    }

    fun markNotificationRead(id: String) {
        viewModelScope.launch {
            messagingRepository.markNotificationRead(id)
        }
    }

    fun markAllNotificationsRead() {
        val list = (notificationsState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            messagingRepository.markAllNotificationsRead(list)
        }
    }

    fun updateNotificationPrefs(
        notifyLikes: Boolean,
        notifyComments: Boolean,
        notifyFollows: Boolean,
        notifyMessages: Boolean
    ) {
        val dark = (privateInfoState.value as? UiState.Success)?.data?.darkModeEnabled ?: true
        viewModelScope.launch {
            themePreferences.setPushEnabled(notifyLikes || notifyComments || notifyFollows || notifyMessages)
            val res = authRepository.updatePrivatePreferences(
                notifyLikes = notifyLikes,
                notifyComments = notifyComments,
                notifyFollows = notifyFollows,
                notifyMessages = notifyMessages,
                darkModeEnabled = dark
            )
            res.onSuccess { _statusMessage.value = "Notification preferences saved" }
        }
    }

    fun setRememberLoginEnabled(enabled: Boolean) {
        viewModelScope.launch {
            themePreferences.setRememberLoginEnabled(enabled)
            if (enabled) {
                val profile = (myProfileState.value as? UiState.Success)?.data
                val privateInfo = (privateInfoState.value as? UiState.Success)?.data
                val firebaseUser = Firebase.auth.currentUser
                val email = privateInfo?.email?.ifBlank { firebaseUser?.email.orEmpty() }
                    ?: firebaseUser?.email.orEmpty()
                val phone = privateInfo?.phoneNumber?.ifBlank { firebaseUser?.phoneNumber.orEmpty() }
                    ?: firebaseUser?.phoneNumber.orEmpty()
                val provider = if (phone.isNotBlank() && email.isBlank()) "phone" else "google"
                themePreferences.upsertSavedAccount(
                    SavedAccount(
                        uid = currentUserId,
                        displayName = profile?.displayName ?: firebaseUser?.displayName ?: "Creator",
                        username = profile?.username ?: "",
                        email = email,
                        phoneNumber = phone,
                        avatarUrl = profile?.avatarUrl ?: firebaseUser?.photoUrl?.toString().orEmpty(),
                        provider = provider,
                        lastUsedAtMillis = System.currentTimeMillis()
                    )
                )
                _statusMessage.value = "Account will stay saved on this device"
            } else {
                _statusMessage.value = "Auto-saving new logins turned off"
            }
        }
    }

    fun removeSavedAccount(uid: String) {
        viewModelScope.launch {
            themePreferences.removeSavedAccount(uid)
            _statusMessage.value = "Removed from saved accounts"
        }
    }

    fun clearSavedAccounts() {
        viewModelScope.launch {
            themePreferences.clearSavedAccounts()
            _statusMessage.value = "Cleared saved accounts on this device"
        }
    }

    fun deleteAccount(username: String, onDeleted: () -> Unit) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = authRepository.deleteCurrentAccount(username)
            _isBusy.value = false
            res.onSuccess {
                themePreferences.removeSavedAccount(currentUserId)
                onDeleted()
            }.onFailure {
                _statusMessage.value = it.localizedMessage ?: "Re-sign in recently to delete account."
            }
        }
    }

    companion object {
        fun filterNotificationsByPrefs(
            notifications: List<AppNotification>,
            prefs: UserPrivateInfo?
        ): List<AppNotification> {
            if (prefs == null) return notifications
            return notifications.filter { n ->
                when (n.type) {
                    "like" -> prefs.notifyLikes
                    "comment", "reply" -> prefs.notifyComments
                    "follow" -> prefs.notifyFollows
                    "message" -> prefs.notifyMessages
                    else -> true
                }
            }
        }

        fun shouldRecordReelView(reelId: String, seenIds: MutableSet<String>): Boolean {
            if (reelId.isBlank()) return false
            return seenIds.add(reelId)
        }
    }
}
