package com.example

import com.example.data.model.FeedSortMode
import com.example.data.model.ReactionKind
import com.example.data.repository.AuthRepository
import com.example.data.repository.SocialRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun `sanitizeUsername normalizes spaces symbols and case`() {
        assertEquals("alexcreator99", AuthRepository.sanitizeUsername("  Alex.Creator!@#99 "))
        assertEquals("alex_creator", AuthRepository.sanitizeUsername("Alex_Creator!"))
        assertEquals("tsahamed2014", AuthRepository.sanitizeUsername("tsahamed2014"))
        assertEquals("", AuthRepository.sanitizeUsername("!!!"))
    }

    @Test
    fun `extractHashtags deduplicates lowercases and bounds results`() {
        val caption = "Loving #Compose #androidDev and #compose on #SocialSphere_2026 #a"
        val tags = SocialRepository.extractHashtags(caption)
        assertEquals(listOf("compose", "androiddev", "socialsphere_2026"), tags)
    }

    @Test
    fun `reaction kind resolves known keys and defaults cleanly`() {
        assertEquals(ReactionKind.LOVE, ReactionKind.fromKey("love"))
        assertEquals(ReactionKind.FIRE, ReactionKind.fromKey("fire"))
        assertEquals(ReactionKind.LIKE, ReactionKind.fromKey("unknown"))
        assertTrue(ReactionKind.entries.size >= 5)
    }

    @Test
    fun `feed sort modes have user facing labels`() {
        assertEquals(4, FeedSortMode.entries.size)
        assertFalse(FeedSortMode.RECOMMENDED.label.isBlank())
        assertEquals("Following", FeedSortMode.FOLLOWING.label)
    }

    @Test
    fun `normalizePhoneNumber and isValidE164PhoneNumber handle local and international inputs`() {
        assertEquals("+8801712345678", AuthRepository.normalizePhoneNumber("+880", "01712-345678"))
        assertEquals("+8801712345678", AuthRepository.normalizePhoneNumber("+880", "1712345678"))
        assertEquals("+14155552671", AuthRepository.normalizePhoneNumber("+880", "+1 415-555-2671"))
        assertTrue(AuthRepository.isValidE164PhoneNumber("+8801712345678"))
        assertFalse(AuthRepository.isValidE164PhoneNumber("+88012"))
        assertFalse(AuthRepository.isValidE164PhoneNumber("01712345678"))
    }

    @Test
    fun `filterNotificationsByPrefs respects user toggles and always keeps announcements`() {
        val sample = listOf(
            com.example.data.model.AppNotification(id = "n1", type = "like", message = "liked"),
            com.example.data.model.AppNotification(id = "n2", type = "comment", message = "commented"),
            com.example.data.model.AppNotification(id = "n3", type = "reply", message = "replied"),
            com.example.data.model.AppNotification(id = "n4", type = "follow", message = "followed"),
            com.example.data.model.AppNotification(id = "n5", type = "message", message = "messaged"),
            com.example.data.model.AppNotification(id = "n6", type = "announcement", message = "launch")
        )
        val prefs = com.example.data.model.UserPrivateInfo(
            userId = "u1",
            notifyLikes = false,
            notifyComments = true,
            notifyFollows = false,
            notifyMessages = true
        )
        val filtered = com.example.ui.state.SocialViewModel.filterNotificationsByPrefs(sample, prefs)
        assertEquals(listOf("n2", "n3", "n5", "n6"), filtered.map { it.id })
    }

    @Test
    fun `shouldRecordReelView prevents duplicate increments within a session`() {
        val seen = mutableSetOf<String>()
        assertFalse(com.example.ui.state.SocialViewModel.shouldRecordReelView("", seen))
        assertTrue(com.example.ui.state.SocialViewModel.shouldRecordReelView("reel_1", seen))
        assertFalse(com.example.ui.state.SocialViewModel.shouldRecordReelView("reel_1", seen))
        assertTrue(com.example.ui.state.SocialViewModel.shouldRecordReelView("reel_2", seen))
    }

    @Test
    fun `mergeSavedAccount merges metadata cleanly and keeps newest first`() {
        val initial = listOf(
            com.example.data.model.SavedAccount(
                uid = "u_google",
                displayName = "Alex Creator",
                username = "alex_dev",
                email = "alex@example.com",
                provider = "google",
                lastUsedAtMillis = 100L
            )
        )
        // Updating same uid without username preserves username and updates timestamp
        val updated = com.example.data.firebase.ThemePreferences.mergeSavedAccount(
            initial,
            com.example.data.model.SavedAccount(
                uid = "u_google",
                displayName = "Alex Creator",
                username = "",
                email = "alex@example.com",
                provider = "google",
                lastUsedAtMillis = 200L
            )
        )
        assertEquals(1, updated.size)
        assertEquals("alex_dev", updated.first().username)
        assertEquals(200L, updated.first().lastUsedAtMillis)

        // Adding newer phone signup places it first
        val withPhone = com.example.data.firebase.ThemePreferences.mergeSavedAccount(
            updated,
            com.example.data.model.SavedAccount(
                uid = "u_phone",
                displayName = "Tariq",
                username = "tariq_bd",
                phoneNumber = "+8801712345678",
                provider = "phone",
                lastUsedAtMillis = 300L
            )
        )
        assertEquals(listOf("u_phone", "u_google"), withPhone.map { it.uid })
    }

    @Test
    fun `splitPhoneE164 extracts country code and local number cleanly`() {
        assertEquals("+880" to "1712345678", com.example.data.firebase.ThemePreferences.splitPhoneE164("+8801712345678"))
        assertEquals("+1" to "4155552671", com.example.data.firebase.ThemePreferences.splitPhoneE164("+14155552671"))
        assertEquals("+91" to "9876543210", com.example.data.firebase.ThemePreferences.splitPhoneE164("+919876543210"))
    }
}
