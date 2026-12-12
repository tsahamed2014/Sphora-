package com.example

import android.content.Context
import android.content.pm.PackageManager
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.ViewModel
import androidx.test.core.app.ApplicationProvider
import com.example.data.firebase.MediaHelper
import com.example.data.model.PlatformSettings
import com.example.data.model.Post
import com.example.data.model.UserProfile
import com.example.data.repository.AdminRepository
import com.example.data.repository.SocialRepository
import com.example.ui.admin.AdminScreen
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.ProfileOnboardingScreen
import com.example.ui.feed.HomeFeedScreen
import com.example.ui.state.AdminViewModel
import com.example.ui.state.UiState
import com.example.ui.theme.SocialSphereTheme
import com.google.firebase.FirebaseApp
import com.google.firebase.firestore.FirebaseFirestore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        }
    }

    @Test
    fun `app name and database id resources match Sphora`() {
        assertEquals("Sphora", context.getString(R.string.app_name))
        assertTrue(context.getString(R.string.firestore_database_id).isNotBlank())
    }

    @Test
    fun `manifest omits broad storage permissions for Play Policy compliance`() {
        val pkgInfo = context.packageManager.getPackageInfo(
            context.packageName,
            PackageManager.GET_PERMISSIONS
        )
        val perms = pkgInfo.requestedPermissions?.toSet() ?: emptySet()
        assertFalse(perms.contains("android.permission.READ_MEDIA_IMAGES"))
        assertFalse(perms.contains("android.permission.READ_MEDIA_VIDEO"))
        assertFalse(perms.contains("android.permission.READ_EXTERNAL_STORAGE"))
        assertFalse(perms.contains("android.permission.READ_SMS"))
        assertFalse(perms.contains("android.permission.RECEIVE_SMS"))
        assertTrue(perms.contains("android.permission.INTERNET"))
        assertTrue(perms.contains("android.permission.POST_NOTIFICATIONS"))
    }

    @Test
    fun `media cache helper safely computes zero when empty`() {
        assertEquals(0.0, MediaHelper.getMediaCacheSizeMb(context), 0.01)
    }

    @Test
    fun `auth screen renders Google Sign-In and Mobile Number OTP options`() {
        composeRule.setContent {
            SocialSphereTheme(darkTheme = true) {
                AuthScreen(onAuthSuccess = {})
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Sphora").assertIsDisplayed()
        composeRule.onNodeWithTag("google_sign_in_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("phone_country_code_input").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("send_otp_button").performScrollTo().assertIsNotEnabled()
        composeRule.onNodeWithTag("phone_number_input").performScrollTo().performTextInput("01712345678")
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Verification SMS target: +8801712345678").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("send_otp_button").performScrollTo().assertIsEnabled()
    }

    @Test
    fun `profile onboarding validates display name and username`() {
        var submittedHandle = ""
        composeRule.setContent {
            SocialSphereTheme(darkTheme = true) {
                ProfileOnboardingScreen(
                    isBusy = false,
                    statusMessage = null,
                    onCreateProfile = { _, handle, _, _, _ -> submittedHandle = handle },
                    onSignOut = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("onboarding_display_name").assertIsDisplayed()
        composeRule.onNodeWithTag("onboarding_username").assertIsDisplayed()
        composeRule.onNodeWithTag("complete_onboarding_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("complete_onboarding_button").performClick()
        assertTrue(submittedHandle.length >= 3)
    }

    @Test
    fun `home feed displays creator post and admin shortcut only for verified admin`() {
        val user = UserProfile(
            userId = "u1",
            username = "alex_creator",
            displayName = "Alex Creator"
        )
        val samplePost = Post(
            id = "p1",
            authorId = "u1",
            authorName = "Alex Creator",
            authorUsername = "alex_creator",
            caption = "Hello #SocialSphere community!",
            mediaType = "text",
            hashtags = listOf("socialsphere"),
            likesCount = 12L
        )

        composeRule.setContent {
            SocialSphereTheme(darkTheme = true) {
                HomeFeedScreen(
                    currentUser = user,
                    isAdmin = true,
                    postsState = UiState.Success(listOf(samplePost)),
                    storiesState = UiState.Success(emptyList()),
                    commentsState = UiState.Success(emptyList()),
                    storyViews = emptyList(),
                    myReactions = emptyMap(),
                    myBookmarks = emptyList(),
                    sortMode = com.example.data.model.FeedSortMode.RECOMMENDED,
                    settings = PlatformSettings(),
                    uploadProgress = null,
                    isBusy = false,
                    onSelectSortMode = {},
                    onLoadMore = {},
                    onOpenMessages = {},
                    onOpenAdmin = {},
                    onAuthorClick = {},
                    onHashtagClick = {},
                    onReact = { _, _, _, _ -> },
                    onOpenComments = { _, _ -> },
                    onCloseComments = {},
                    onSubmitComment = { _, _, _, _, _, _ -> },
                    onShare = { _, _ -> },
                    onToggleSave = { _, _ -> },
                    onDeletePost = {},
                    onReport = { _, _, _, _, _ -> },
                    onProcessMedia = { _, _ -> },
                    onPublishPost = { _, _, _, _, _, _ -> },
                    onOpenStory = {},
                    onPublishStory = { _, _, _, _ -> }
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("admin_entry_button").assertIsDisplayed()
        composeRule.onNodeWithTag("messages_entry_button").assertIsDisplayed()
        composeRule.onNodeWithTag("create_post_fab").assertIsDisplayed()
        composeRule.onNodeWithText("Hello #SocialSphere community!").assertExists()
    }

    @Test
    fun `admin route blocks unauthorized non-admin user`() {
        val db = FirebaseFirestore.getInstance(context.getString(R.string.firestore_database_id))
        val vm = AdminViewModel(
            currentUserId = "u_regular",
            adminRepository = AdminRepository(db),
            socialRepository = SocialRepository(db)
        )
        composeRule.setContent {
            SocialSphereTheme(darkTheme = true) {
                AdminScreen(
                    isAuthorizedAdmin = false,
                    adminViewModel = vm,
                    onBack = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Administrator Access Required").assertIsDisplayed()
        composeRule.onNodeWithText("Switch Account").assertIsDisplayed()
    }

    @Test
    fun `story viewer renders reply bar for non-owners and invokes callback`() {
        var repliedText = ""
        val story = com.example.data.model.Story(
            id = "s1",
            authorId = "author_2",
            authorName = "Maya Lin",
            authorUsername = "maya_lin",
            mediaUrl = "https://example.com/story.jpg",
            mediaType = "image",
            caption = "Studio lighting"
        )
        composeRule.setContent {
            SocialSphereTheme(darkTheme = true) {
                com.example.ui.feed.StoryViewerDialog(
                    story = story,
                    isOwner = false,
                    viewers = emptyList(),
                    onReact = {},
                    onReply = { text, done ->
                        repliedText = text
                        done()
                    },
                    onDismiss = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("story_reply_input").performTextInput("Love this setup!")
        composeRule.onNodeWithTag("story_reply_send_button").performClick()
        assertEquals("Love this setup!", repliedText)
    }

    @Test
    fun `comments sheet shows delete only for comment author and invokes delete callback`() {
        var deletedId = ""
        val myComment = com.example.data.model.Comment(
            id = "c_mine",
            targetType = "post",
            targetId = "p1",
            authorId = "u1",
            authorName = "Alex",
            authorUsername = "alex",
            text = "My own comment"
        )
        val otherComment = com.example.data.model.Comment(
            id = "c_other",
            targetType = "post",
            targetId = "p1",
            authorId = "u2",
            authorName = "Sam",
            authorUsername = "sam",
            text = "Someone else's comment"
        )
        composeRule.setContent {
            SocialSphereTheme(darkTheme = true) {
                com.example.ui.feed.CommentsBottomSheet(
                    targetTitle = "Comments",
                    commentsState = UiState.Success(listOf(myComment, otherComment)),
                    currentUserId = "u1",
                    onDismiss = {},
                    onSendComment = { _, _, _ -> },
                    onDeleteComment = { deletedId = it.id }
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("delete_comment_c_mine").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("delete_comment_c_other").assertDoesNotExist()
        assertEquals("c_mine", deletedId)
    }

    @Test
    fun `private profile locks content from non-followers`() {
        val privateUser = UserProfile(
            userId = "u_private",
            username = "private_creator",
            displayName = "Private Creator",
            accountVisibility = "private",
            followersCount = 12L,
            followingCount = 4L,
            postsCount = 3L
        )
        composeRule.setContent {
            SocialSphereTheme(darkTheme = true) {
                com.example.ui.profile.ProfileScreen(
                    profile = privateUser,
                    isOwnProfile = false,
                    isAdmin = false,
                    isFollowing = false,
                    darkMode = true,
                    posts = emptyList(),
                    reels = emptyList(),
                    bookmarks = emptyList(),
                    myReactions = emptyMap(),
                    uploadProgress = null,
                    isBusy = false,
                    onBack = {},
                    onToggleTheme = {},
                    onToggleFollow = {},
                    onStartChat = {},
                    onOpenAdmin = {},
                    onSignOut = {},
                    onDeleteAccount = {},
                    onProcessMedia = { _, _ -> },
                    onSaveProfile = { _, _, _, _, _, _, _, _, _ -> },
                    onReact = { _, _, _, _ -> },
                    onOpenComments = {},
                    onShare = {},
                    onToggleSave = { _, _ -> },
                    onDeletePost = {},
                    onReportPost = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("profile_list").performScrollToIndex(1)
        composeRule.onNodeWithText("This Account Is Private").assertIsDisplayed()
        composeRule.onNodeWithText("Follow @private_creator").assertIsDisplayed()
        composeRule.onNodeWithText("Reels").assertDoesNotExist()
    }

    @Test
    fun `admin release center exports play store assets via FileProvider`() {
        val db = FirebaseFirestore.getInstance(context.getString(R.string.firestore_database_id))
        val repo = AdminRepository(db)
        kotlinx.coroutines.runBlocking {
            val scriptRes = repo.exportReleaseAsset(context, com.example.data.repository.ReleaseAssetKind.GRADLE_AAB_GUIDE)
            assertTrue(scriptRes.isSuccess)
            val graphicRes = repo.exportReleaseAsset(context, com.example.data.repository.ReleaseAssetKind.FEATURE_GRAPHIC)
            assertTrue(graphicRes.isSuccess)
            val iconRes = repo.exportReleaseAsset(context, com.example.data.repository.ReleaseAssetKind.LAUNCHER_ICON)
            assertTrue(iconRes.isSuccess)
        }
    }

    @Test
    fun `saved accounts persist across ThemePreferences reads and render on AuthScreen`() {
        val prefs = com.example.data.firebase.ThemePreferences(context)
        kotlinx.coroutines.runBlocking {
            prefs.clearSavedAccounts()
            prefs.upsertSavedAccount(
                com.example.data.model.SavedAccount(
                    uid = "uid_google_1",
                    displayName = "Taslim Ahamed",
                    username = "taslim_dev",
                    email = "tsahamed2014@gmail.com",
                    provider = "google",
                    lastUsedAtMillis = 1000L
                )
            )
            prefs.upsertSavedAccount(
                com.example.data.model.SavedAccount(
                    uid = "uid_phone_2",
                    displayName = "Rafi Ahmed",
                    username = "rafi_bd",
                    phoneNumber = "+8801712345678",
                    provider = "phone",
                    lastUsedAtMillis = 2000L
                )
            )
        }

        // Verify JSON serialization round-trip as well
        val encoded = com.example.data.firebase.ThemePreferences.encodeSavedAccounts(
            listOf(
                com.example.data.model.SavedAccount(
                    uid = "uid_phone_2",
                    displayName = "Rafi Ahmed",
                    username = "rafi_bd",
                    phoneNumber = "+8801712345678",
                    provider = "phone",
                    lastUsedAtMillis = 2000L
                )
            )
        )
        val decoded = com.example.data.firebase.ThemePreferences.decodeSavedAccounts(encoded)
        assertEquals(1, decoded.size)
        assertEquals("+8801712345678", decoded.first().phoneNumber)

        composeRule.setContent {
            SocialSphereTheme(darkTheme = true) {
                AuthScreen(themePreferences = prefs, onAuthSuccess = {})
            }
        }
        composeRule.waitUntil(timeoutMillis = 3000L) {
            composeRule.onAllNodes(androidx.compose.ui.test.hasTestTag("saved_accounts_section"))
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("saved_accounts_section").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("saved_account_uid_phone_2").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("saved_account_uid_google_1").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("remember_account_switch").performScrollTo().assertIsDisplayed()

        // Removing one saved account updates UI and DataStore cleanly
        composeRule.onNodeWithTag("remove_saved_account_uid_phone_2").performScrollTo().performClick()
        composeRule.waitUntil(timeoutMillis = 3000L) {
            composeRule.onAllNodes(androidx.compose.ui.test.hasTestTag("saved_account_uid_phone_2"))
                .fetchSemanticsNodes().isEmpty()
        }
        composeRule.onNodeWithTag("saved_account_uid_google_1").assertExists()
    }

    @Test
    fun `guest posts reels and bookmarks encode and decode cleanly`() {
        val samplePost = com.example.data.model.Post(
            id = "gp1",
            authorId = com.example.data.firebase.ThemePreferences.GUEST_USER_ID,
            authorName = com.example.data.firebase.ThemePreferences.GUEST_DISPLAY_NAME,
            authorUsername = com.example.data.firebase.ThemePreferences.GUEST_USERNAME,
            caption = "Testing #sphora guest post",
            mediaUrls = listOf("file:///tmp/photo.jpg"),
            mediaType = "image",
            hashtags = listOf("sphora"),
            category = "Design",
            likesCount = 3L,
            commentsCount = 1L,
            sharesCount = 2L,
            createdAt = com.google.firebase.Timestamp(1_700_000_000L, 0)
        )
        val decodedPosts = com.example.data.firebase.ThemePreferences.decodeGuestPosts(
            com.example.data.firebase.ThemePreferences.encodeGuestPosts(listOf(samplePost))
        )
        assertEquals(1, decodedPosts.size)
        assertEquals("gp1", decodedPosts.first().id)
        assertEquals(listOf("sphora"), decodedPosts.first().hashtags)
        assertEquals(3L, decodedPosts.first().likesCount)

        val sampleReel = com.example.data.model.Reel(
            id = "gr1",
            videoUrl = "file:///tmp/reel.mp4",
            thumbnailUrl = "file:///tmp/thumb.jpg",
            caption = "Local #reels clip",
            hashtags = listOf("reels"),
            durationSec = 18L
        )
        val decodedReels = com.example.data.firebase.ThemePreferences.decodeGuestReels(
            com.example.data.firebase.ThemePreferences.encodeGuestReels(listOf(sampleReel))
        )
        assertEquals(1, decodedReels.size)
        assertEquals("gr1", decodedReels.first().id)
        assertEquals(18L, decodedReels.first().durationSec)

        val decodedBookmarks = com.example.data.firebase.ThemePreferences.decodeGuestBookmarkIds(
            com.example.data.firebase.ThemePreferences.encodeGuestBookmarkIds(setOf("post_gp1", "reel_gr1"))
        )
        assertEquals(setOf("post_gp1", "reel_gr1"), decodedBookmarks)
    }

    @Test
    fun `auth screen exposes Continue as Guest button and invokes callback`() {
        val prefs = com.example.data.firebase.ThemePreferences(context)
        var guestEntered = false
        composeRule.setContent {
            SocialSphereTheme(darkTheme = true) {
                AuthScreen(
                    themePreferences = prefs,
                    onAuthSuccess = {},
                    onContinueAsGuest = { guestEntered = true }
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("guest_sign_in_button")
            .performScrollTo()
            .assertIsDisplayed()
            .assertIsEnabled()
            .performClick()
        composeRule.waitUntil(timeoutMillis = 3000L) { guestEntered }
        assertTrue(guestEntered)
    }

    @Test
    fun `guest mode shell renders banner, local feed, and profile sign-in upgrade`() {
        val prefs = com.example.data.firebase.ThemePreferences(context)
        var exitedToAuth = false
        composeRule.setContent {
            SocialSphereTheme(darkTheme = true) {
                com.example.ui.guest.GuestModeShell(
                    themePreferences = prefs,
                    darkMode = true,
                    onExitGuestToAuth = { exitedToAuth = true }
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("guest_mode_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("guest_banner_sign_in_button").assertIsDisplayed().performClick()
        composeRule.waitUntil(timeoutMillis = 3000L) { exitedToAuth }
        assertTrue(exitedToAuth)
    }

    @Test
    fun `own profile hides saved-account card and edit dustbin`() {
        val ownUser = UserProfile(
            userId = "u_me",
            username = "taslim",
            displayName = "Taslim",
            followersCount = 10L,
            followingCount = 5L,
            postsCount = 1L
        )
        composeRule.setContent {
            SocialSphereTheme(darkTheme = true) {
                com.example.ui.profile.ProfileScreen(
                    profile = ownUser,
                    isOwnProfile = true,
                    isAdmin = false,
                    isFollowing = false,
                    darkMode = true,
                    posts = emptyList(),
                    reels = emptyList(),
                    bookmarks = emptyList(),
                    myReactions = emptyMap(),
                    uploadProgress = null,
                    isBusy = false,
                    onBack = null,
                    onToggleTheme = {},
                    onToggleFollow = {},
                    onStartChat = {},
                    onOpenAdmin = {},
                    onSignOut = {},
                    onDeleteAccount = {},
                    onProcessMedia = { _, _ -> },
                    onSaveProfile = { _, _, _, _, _, _, _, _, _ -> },
                    onReact = { _, _, _, _ -> },
                    onOpenComments = {},
                    onShare = {},
                    onToggleSave = { _, _ -> },
                    onDeletePost = {},
                    onReportPost = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("edit_profile_button").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Delete Account").assertDoesNotExist()
        composeRule.onNodeWithText("Save Login & Signup Account").assertDoesNotExist()
        composeRule.onNodeWithTag("keep_account_saved_switch").assertDoesNotExist()
    }

    @Test
    fun `other profile exposes Report action and submits user report`() {
        var reportedUserId = ""
        var reportedReason = ""
        val otherUser = UserProfile(
            userId = "u_other",
            username = "creator_two",
            displayName = "Creator Two"
        )
        composeRule.setContent {
            SocialSphereTheme(darkTheme = true) {
                com.example.ui.profile.ProfileScreen(
                    profile = otherUser,
                    isOwnProfile = false,
                    isAdmin = false,
                    isFollowing = false,
                    darkMode = true,
                    posts = emptyList(),
                    reels = emptyList(),
                    bookmarks = emptyList(),
                    myReactions = emptyMap(),
                    uploadProgress = null,
                    isBusy = false,
                    onBack = {},
                    onToggleTheme = {},
                    onToggleFollow = {},
                    onStartChat = {},
                    onOpenAdmin = {},
                    onSignOut = {},
                    onDeleteAccount = {},
                    onProcessMedia = { _, _ -> },
                    onSaveProfile = { _, _, _, _, _, _, _, _, _ -> },
                    onReact = { _, _, _, _ -> },
                    onOpenComments = {},
                    onShare = {},
                    onToggleSave = { _, _ -> },
                    onDeletePost = {},
                    onReportPost = {},
                    onReportUser = { u, reason, _ ->
                        reportedUserId = u.userId
                        reportedReason = reason
                    }
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("report_profile_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Submit Report").performClick()
        composeRule.waitForIdle()
        assertEquals("u_other", reportedUserId)
        assertTrue(reportedReason.isNotBlank())
    }

    @Test
    fun `home feed shows everyone stories and cycles across stories in viewer`() {
        val me = UserProfile(userId = "u1", username = "me", displayName = "Me")
        val story1 = com.example.data.model.Story(
            id = "s1",
            authorId = "u2",
            authorName = "Alice",
            authorUsername = "alice",
            mediaUrl = "sphora://story-bg/sunset",
            mediaType = "image",
            caption = "Sunset vibes"
        )
        val story2 = com.example.data.model.Story(
            id = "s2",
            authorId = "u3",
            authorName = "Bob",
            authorUsername = "bob",
            mediaUrl = "sphora://story-bg/ocean",
            mediaType = "image",
            caption = "Ocean breeze"
        )
        composeRule.setContent {
            SocialSphereTheme(darkTheme = true) {
                HomeFeedScreen(
                    currentUser = me,
                    isAdmin = false,
                    postsState = UiState.Success(emptyList()),
                    storiesState = UiState.Success(listOf(story1, story2)),
                    commentsState = UiState.Success(emptyList()),
                    storyViews = emptyList(),
                    myReactions = emptyMap(),
                    myBookmarks = emptyList(),
                    sortMode = com.example.data.model.FeedSortMode.LATEST,
                    settings = PlatformSettings(),
                    uploadProgress = null,
                    isBusy = false,
                    onSelectSortMode = {},
                    onLoadMore = {},
                    onOpenMessages = {},
                    onOpenAdmin = {},
                    onAuthorClick = {},
                    onHashtagClick = {},
                    onReact = { _, _, _, _ -> },
                    onOpenComments = { _, _ -> },
                    onCloseComments = {},
                    onSubmitComment = { _, _, _, _, _, _ -> },
                    onShare = { _, _ -> },
                    onToggleSave = { _, _ -> },
                    onDeletePost = {},
                    onReport = { _, _, _, _, _ -> },
                    onProcessMedia = { _, _ -> },
                    onPublishPost = { _, _, _, _, _, _ -> },
                    onOpenStory = {},
                    onPublishStory = { _, _, _, _ -> }
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Everyone • 2 active").assertIsDisplayed()
        composeRule.onNodeWithTag("story_bubble_s1").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Sunset vibes").assertIsDisplayed()
        composeRule.onNodeWithTag("story_next_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Ocean breeze").assertIsDisplayed()
    }

    @Test
    fun `guest stories encode decode filters expired entries`() {
        val nowSec = System.currentTimeMillis() / 1000L
        val active = com.example.data.model.Story(
            id = "gs_active",
            authorId = com.example.data.firebase.ThemePreferences.GUEST_USER_ID,
            authorName = com.example.data.firebase.ThemePreferences.GUEST_DISPLAY_NAME,
            authorUsername = com.example.data.firebase.ThemePreferences.GUEST_USERNAME,
            mediaUrl = "sphora://story-bg/emerald",
            mediaType = "image",
            caption = "Active story",
            createdAt = com.google.firebase.Timestamp(nowSec, 0),
            expiresAt = com.google.firebase.Timestamp(nowSec + 3600L, 0)
        )
        val expired = active.copy(
            id = "gs_expired",
            caption = "Expired story",
            expiresAt = com.google.firebase.Timestamp(nowSec - 60L, 0)
        )
        val encoded = com.example.data.firebase.ThemePreferences.encodeGuestStories(listOf(active, expired))
        val decoded = com.example.data.firebase.ThemePreferences.decodeGuestStories(encoded)
        assertEquals(1, decoded.size)
        assertEquals("gs_active", decoded.first().id)
        assertEquals("Active story", decoded.first().caption)
    }
}
