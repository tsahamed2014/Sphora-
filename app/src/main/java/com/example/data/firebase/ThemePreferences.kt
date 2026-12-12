package com.example.data.firebase

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.SavedAccount
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.dataStore by preferencesDataStore(name = "socialsphere_prefs")

class ThemePreferences(private val context: Context) {
    private val darkModeKey = booleanPreferencesKey("dark_mode_enabled")
    private val pushEnabledKey = booleanPreferencesKey("push_notifications_enabled")
    private val rememberLoginKey = booleanPreferencesKey("remember_login_enabled")
    private val savedAccountsJsonKey = stringPreferencesKey("saved_accounts_json")
    private val guestModeEnabledKey = booleanPreferencesKey("guest_mode_enabled")
    private val guestPostsJsonKey = stringPreferencesKey("guest_posts_json")
    private val guestReelsJsonKey = stringPreferencesKey("guest_reels_json")
    private val guestStoriesJsonKey = stringPreferencesKey("guest_stories_json")
    private val guestBookmarkIdsKey = stringPreferencesKey("guest_bookmark_ids_json")

    val darkModeFlow: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[darkModeKey] ?: true
    }

    val pushEnabledFlow: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[pushEnabledKey] ?: true
    }

    val rememberLoginEnabledFlow: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[rememberLoginKey] ?: true
    }

    val savedAccountsFlow: Flow<List<SavedAccount>> = context.dataStore.data.map { prefs ->
        decodeSavedAccounts(prefs[savedAccountsJsonKey] ?: "")
    }

    val guestModeEnabledFlow: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[guestModeEnabledKey] ?: false
    }

    val guestPostsFlow: Flow<List<com.example.data.model.Post>> = context.dataStore.data.map { prefs ->
        decodeGuestPosts(prefs[guestPostsJsonKey] ?: "")
    }

    val guestReelsFlow: Flow<List<com.example.data.model.Reel>> = context.dataStore.data.map { prefs ->
        decodeGuestReels(prefs[guestReelsJsonKey] ?: "")
    }

    val guestStoriesFlow: Flow<List<com.example.data.model.Story>> = context.dataStore.data.map { prefs ->
        decodeGuestStories(prefs[guestStoriesJsonKey] ?: "")
    }

    val guestBookmarkIdsFlow: Flow<Set<String>> = context.dataStore.data.map { prefs ->
        decodeGuestBookmarkIds(prefs[guestBookmarkIdsKey] ?: "")
    }

    suspend fun setDarkMode(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[darkModeKey] = enabled
        }
    }

    suspend fun setPushEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[pushEnabledKey] = enabled
        }
    }

    suspend fun setRememberLoginEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[rememberLoginKey] = enabled
        }
    }

    suspend fun setGuestModeEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[guestModeEnabledKey] = enabled
        }
    }

    suspend fun saveGuestPosts(posts: List<com.example.data.model.Post>) {
        context.dataStore.edit { prefs ->
            prefs[guestPostsJsonKey] = encodeGuestPosts(posts)
        }
    }

    suspend fun saveGuestReels(reels: List<com.example.data.model.Reel>) {
        context.dataStore.edit { prefs ->
            prefs[guestReelsJsonKey] = encodeGuestReels(reels)
        }
    }

    suspend fun saveGuestStories(stories: List<com.example.data.model.Story>) {
        context.dataStore.edit { prefs ->
            prefs[guestStoriesJsonKey] = encodeGuestStories(stories)
        }
    }

    suspend fun saveGuestBookmarkIds(ids: Set<String>) {
        context.dataStore.edit { prefs ->
            prefs[guestBookmarkIdsKey] = encodeGuestBookmarkIds(ids)
        }
    }

    suspend fun clearGuestData() {
        context.dataStore.edit { prefs ->
            prefs[guestModeEnabledKey] = false
            prefs.remove(guestPostsJsonKey)
            prefs.remove(guestReelsJsonKey)
            prefs.remove(guestStoriesJsonKey)
            prefs.remove(guestBookmarkIdsKey)
        }
    }

    suspend fun upsertSavedAccount(account: SavedAccount) {
        if (account.uid.isBlank()) return
        context.dataStore.edit { prefs ->
            val current = decodeSavedAccounts(prefs[savedAccountsJsonKey] ?: "")
            val updated = mergeSavedAccount(current, account)
            prefs[savedAccountsJsonKey] = encodeSavedAccounts(updated)
        }
    }

    suspend fun removeSavedAccount(uid: String) {
        if (uid.isBlank()) return
        context.dataStore.edit { prefs ->
            val current = decodeSavedAccounts(prefs[savedAccountsJsonKey] ?: "")
            val updated = current.filterNot { it.uid == uid }
            prefs[savedAccountsJsonKey] = encodeSavedAccounts(updated)
        }
    }

    suspend fun clearSavedAccounts() {
        context.dataStore.edit { prefs ->
            prefs.remove(savedAccountsJsonKey)
        }
    }

    companion object {
        private const val MAX_SAVED_ACCOUNTS = 8
        private const val MAX_GUEST_ITEMS = 40
        private val KNOWN_COUNTRY_CODES = listOf("+880", "+91", "+44", "+81", "+86", "+49", "+33", "+61", "+1")

        fun mergeSavedAccount(
            existing: List<SavedAccount>,
            incoming: SavedAccount
        ): List<SavedAccount> {
            if (incoming.uid.isBlank()) return existing
            val previous = existing.firstOrNull { it.uid == incoming.uid }
            val merged = SavedAccount(
                uid = incoming.uid,
                displayName = incoming.displayName.ifBlank { previous?.displayName ?: "Creator" },
                username = incoming.username.ifBlank { previous?.username ?: "" },
                email = incoming.email.ifBlank { previous?.email ?: "" },
                phoneNumber = incoming.phoneNumber.ifBlank { previous?.phoneNumber ?: "" },
                avatarUrl = incoming.avatarUrl.ifBlank { previous?.avatarUrl ?: "" },
                provider = incoming.provider.ifBlank { previous?.provider ?: "google" },
                lastUsedAtMillis = if (incoming.lastUsedAtMillis > 0L) incoming.lastUsedAtMillis else System.currentTimeMillis()
            )
            return (listOf(merged) + existing.filterNot { it.uid == incoming.uid })
                .sortedByDescending { it.lastUsedAtMillis }
                .take(MAX_SAVED_ACCOUNTS)
        }

        fun encodeSavedAccounts(accounts: List<SavedAccount>): String {
            val array = JSONArray()
            accounts.take(MAX_SAVED_ACCOUNTS).forEach { acc ->
                val obj = JSONObject().apply {
                    put("uid", acc.uid)
                    put("displayName", acc.displayName)
                    put("username", acc.username)
                    put("email", acc.email)
                    put("phoneNumber", acc.phoneNumber)
                    put("avatarUrl", acc.avatarUrl)
                    put("provider", acc.provider)
                    put("lastUsedAtMillis", acc.lastUsedAtMillis)
                }
                array.put(obj)
            }
            return array.toString()
        }

        fun decodeSavedAccounts(rawJson: String): List<SavedAccount> {
            if (rawJson.isBlank()) return emptyList()
            return try {
                val array = JSONArray(rawJson)
                buildList {
                    for (i in 0 until array.length()) {
                        val obj = array.optJSONObject(i) ?: continue
                        val uid = obj.optString("uid", "")
                        if (uid.isNotBlank()) {
                            add(
                                SavedAccount(
                                    uid = uid,
                                    displayName = obj.optString("displayName", ""),
                                    username = obj.optString("username", ""),
                                    email = obj.optString("email", ""),
                                    phoneNumber = obj.optString("phoneNumber", ""),
                                    avatarUrl = obj.optString("avatarUrl", ""),
                                    provider = obj.optString("provider", "google"),
                                    lastUsedAtMillis = obj.optLong("lastUsedAtMillis", 0L)
                                )
                            )
                        }
                    }
                }.sortedByDescending { it.lastUsedAtMillis }
            } catch (_: Exception) {
                emptyList()
            }
        }

        fun encodeGuestPosts(posts: List<com.example.data.model.Post>): String {
            val array = JSONArray()
            posts.take(MAX_GUEST_ITEMS).forEach { post ->
                val mediaArray = JSONArray().apply { post.mediaUrls.forEach { put(it) } }
                val tagsArray = JSONArray().apply { post.hashtags.forEach { put(it) } }
                val obj = JSONObject().apply {
                    put("id", post.id)
                    put("caption", post.caption)
                    put("mediaUrls", mediaArray)
                    put("mediaType", post.mediaType)
                    put("hashtags", tagsArray)
                    put("category", post.category)
                    put("likesCount", post.likesCount)
                    put("commentsCount", post.commentsCount)
                    put("sharesCount", post.sharesCount)
                    put("createdAtSeconds", post.createdAt?.seconds ?: (System.currentTimeMillis() / 1000L))
                }
                array.put(obj)
            }
            return array.toString()
        }

        fun decodeGuestPosts(rawJson: String): List<com.example.data.model.Post> {
            if (rawJson.isBlank()) return emptyList()
            return try {
                val array = JSONArray(rawJson)
                buildList {
                    for (i in 0 until array.length()) {
                        val obj = array.optJSONObject(i) ?: continue
                        val id = obj.optString("id", "")
                        if (id.isNotBlank()) {
                            val mediaArr = obj.optJSONArray("mediaUrls") ?: JSONArray()
                            val mediaList = buildList {
                                for (m in 0 until mediaArr.length()) {
                                    val v = mediaArr.optString(m, "")
                                    if (v.isNotBlank()) add(v)
                                }
                            }
                            val tagsArr = obj.optJSONArray("hashtags") ?: JSONArray()
                            val tagsList = buildList {
                                for (t in 0 until tagsArr.length()) {
                                    val v = tagsArr.optString(t, "")
                                    if (v.isNotBlank()) add(v)
                                }
                            }
                            val sec = obj.optLong("createdAtSeconds", 0L)
                            add(
                                com.example.data.model.Post(
                                    id = id,
                                    authorId = GUEST_USER_ID,
                                    authorName = GUEST_DISPLAY_NAME,
                                    authorUsername = GUEST_USERNAME,
                                    caption = obj.optString("caption", ""),
                                    mediaUrls = mediaList,
                                    mediaType = obj.optString("mediaType", "text"),
                                    hashtags = tagsList,
                                    category = obj.optString("category", "General"),
                                    visibility = "public",
                                    moderationStatus = "active",
                                    likesCount = obj.optLong("likesCount", 0L),
                                    commentsCount = obj.optLong("commentsCount", 0L),
                                    sharesCount = obj.optLong("sharesCount", 0L),
                                    createdAt = if (sec > 0L) com.google.firebase.Timestamp(sec, 0) else null
                                )
                            )
                        }
                    }
                }
            } catch (_: Exception) {
                emptyList()
            }
        }

        fun encodeGuestReels(reels: List<com.example.data.model.Reel>): String {
            val array = JSONArray()
            reels.take(MAX_GUEST_ITEMS).forEach { reel ->
                val tagsArray = JSONArray().apply { reel.hashtags.forEach { put(it) } }
                val obj = JSONObject().apply {
                    put("id", reel.id)
                    put("videoUrl", reel.videoUrl)
                    put("thumbnailUrl", reel.thumbnailUrl)
                    put("caption", reel.caption)
                    put("hashtags", tagsArray)
                    put("audioTitle", reel.audioTitle)
                    put("durationSec", reel.durationSec)
                    put("likesCount", reel.likesCount)
                    put("commentsCount", reel.commentsCount)
                    put("sharesCount", reel.sharesCount)
                    put("viewsCount", reel.viewsCount)
                    put("createdAtSeconds", reel.createdAt?.seconds ?: (System.currentTimeMillis() / 1000L))
                }
                array.put(obj)
            }
            return array.toString()
        }

        fun decodeGuestReels(rawJson: String): List<com.example.data.model.Reel> {
            if (rawJson.isBlank()) return emptyList()
            return try {
                val array = JSONArray(rawJson)
                buildList {
                    for (i in 0 until array.length()) {
                        val obj = array.optJSONObject(i) ?: continue
                        val id = obj.optString("id", "")
                        val videoUrl = obj.optString("videoUrl", "")
                        if (id.isNotBlank() && videoUrl.isNotBlank()) {
                            val tagsArr = obj.optJSONArray("hashtags") ?: JSONArray()
                            val tagsList = buildList {
                                for (t in 0 until tagsArr.length()) {
                                    val v = tagsArr.optString(t, "")
                                    if (v.isNotBlank()) add(v)
                                }
                            }
                            val sec = obj.optLong("createdAtSeconds", 0L)
                            add(
                                com.example.data.model.Reel(
                                    id = id,
                                    authorId = GUEST_USER_ID,
                                    authorName = GUEST_DISPLAY_NAME,
                                    authorUsername = GUEST_USERNAME,
                                    videoUrl = videoUrl,
                                    thumbnailUrl = obj.optString("thumbnailUrl", ""),
                                    caption = obj.optString("caption", ""),
                                    hashtags = tagsList,
                                    audioTitle = obj.optString("audioTitle", "Original Audio"),
                                    durationSec = obj.optLong("durationSec", 15L),
                                    moderationStatus = "active",
                                    likesCount = obj.optLong("likesCount", 0L),
                                    commentsCount = obj.optLong("commentsCount", 0L),
                                    sharesCount = obj.optLong("sharesCount", 0L),
                                    viewsCount = obj.optLong("viewsCount", 0L),
                                    createdAt = if (sec > 0L) com.google.firebase.Timestamp(sec, 0) else null
                                )
                            )
                        }
                    }
                }
            } catch (_: Exception) {
                emptyList()
            }
        }

        fun encodeGuestStories(stories: List<com.example.data.model.Story>): String {
            val array = JSONArray()
            val nowSec = System.currentTimeMillis() / 1000L
            stories.take(MAX_GUEST_ITEMS).forEach { story ->
                val obj = JSONObject().apply {
                    put("id", story.id)
                    put("authorId", story.authorId)
                    put("authorName", story.authorName)
                    put("authorUsername", story.authorUsername)
                    put("authorAvatarUrl", story.authorAvatarUrl)
                    put("mediaUrl", story.mediaUrl)
                    put("mediaType", story.mediaType)
                    put("caption", story.caption)
                    put("viewsCount", story.viewsCount)
                    put("createdAtSeconds", story.createdAt?.seconds ?: nowSec)
                    put("expiresAtSeconds", story.expiresAt?.seconds ?: (nowSec + 24L * 60L * 60L))
                }
                array.put(obj)
            }
            return array.toString()
        }

        fun decodeGuestStories(rawJson: String): List<com.example.data.model.Story> {
            if (rawJson.isBlank()) return emptyList()
            val nowSec = System.currentTimeMillis() / 1000L
            return try {
                val array = JSONArray(rawJson)
                buildList {
                    for (i in 0 until array.length()) {
                        val obj = array.optJSONObject(i) ?: continue
                        val id = obj.optString("id", "")
                        val mediaUrl = obj.optString("mediaUrl", "")
                        val expiresSec = obj.optLong("expiresAtSeconds", nowSec + 24L * 60L * 60L)
                        if (id.isNotBlank() && mediaUrl.isNotBlank() && expiresSec > nowSec) {
                            val createdSec = obj.optLong("createdAtSeconds", nowSec)
                            add(
                                com.example.data.model.Story(
                                    id = id,
                                    authorId = obj.optString("authorId", GUEST_USER_ID),
                                    authorName = obj.optString("authorName", GUEST_DISPLAY_NAME),
                                    authorUsername = obj.optString("authorUsername", GUEST_USERNAME),
                                    authorAvatarUrl = obj.optString("authorAvatarUrl", ""),
                                    mediaUrl = mediaUrl,
                                    mediaType = obj.optString("mediaType", "image"),
                                    caption = obj.optString("caption", ""),
                                    viewsCount = obj.optLong("viewsCount", 0L),
                                    moderationStatus = "active",
                                    createdAt = com.google.firebase.Timestamp(createdSec, 0),
                                    expiresAt = com.google.firebase.Timestamp(expiresSec, 0)
                                )
                            )
                        }
                    }
                }
            } catch (_: Exception) {
                emptyList()
            }
        }

        fun encodeGuestBookmarkIds(ids: Set<String>): String {
            val array = JSONArray()
            ids.take(MAX_GUEST_ITEMS * 2).forEach { array.put(it) }
            return array.toString()
        }

        fun decodeGuestBookmarkIds(rawJson: String): Set<String> {
            if (rawJson.isBlank()) return emptySet()
            return try {
                val array = JSONArray(rawJson)
                buildSet {
                    for (i in 0 until array.length()) {
                        val v = array.optString(i, "")
                        if (v.isNotBlank()) add(v)
                    }
                }
            } catch (_: Exception) {
                emptySet()
            }
        }

        const val GUEST_USER_ID = "guest_local"
        const val GUEST_USERNAME = "guest"
        const val GUEST_DISPLAY_NAME = "Guest Explorer"

        fun splitPhoneE164(phoneE164: String): Pair<String, String> {
            val clean = phoneE164.trim()
            if (!clean.startsWith("+")) return "+880" to clean
            val matchedCode = KNOWN_COUNTRY_CODES.firstOrNull { clean.startsWith(it) }
            return if (matchedCode != null) {
                matchedCode to clean.removePrefix(matchedCode)
            } else {
                val digits = clean.drop(1)
                if (digits.length > 10) {
                    val codeLen = (digits.length - 10).coerceIn(1, 3)
                    "+${digits.take(codeLen)}" to digits.drop(codeLen)
                } else {
                    "+880" to clean
                }
            }
        }
    }
}
