package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.model.Bookmark
import com.example.data.model.Comment
import com.example.data.model.FollowerEdge
import com.example.data.model.FollowingEdge
import com.example.data.model.PlatformSettings
import com.example.data.model.Post
import com.example.data.model.Reaction
import com.example.data.model.Reel
import com.example.data.model.Story
import com.example.data.model.StoryView
import com.example.data.model.UserProfile
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.Firebase
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.Date
import kotlin.coroutines.cancellation.CancellationException

class SocialRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    private fun <T> Flow<T>.logFirestoreErrors(uid: String, op: OperationType, path: String): Flow<T> =
        catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val toLog = firestoreError ?: (error as? Exception)
            if (toLog != null && auth.currentUser?.uid == uid) {
                handleFirestoreError(toLog, op, path)
            }
            throw error
        }

    fun observePublicPosts(limitCount: Long = 30L): Flow<List<Post>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("posts")
                .whereEqualTo("moderationStatus", "active")
                .whereEqualTo("visibility", "public")
                .limit(limitCount)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Post::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(uid, OperationType.LIST, "posts")
        )
    }

    fun observeUserPosts(targetUid: String): Flow<List<Post>> = flow {
        val uid = requireUserId()
        val query = if (targetUid == uid) {
            db.collection("posts").whereEqualTo("authorId", targetUid)
        } else {
            db.collection("posts")
                .whereEqualTo("authorId", targetUid)
                .whereEqualTo("moderationStatus", "active")
                .whereEqualTo("visibility", "public")
        }
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(Post::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(uid, OperationType.LIST, "posts")
        )
    }

    fun observeReels(limitCount: Long = 25L): Flow<List<Reel>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("reels")
                .whereEqualTo("moderationStatus", "active")
                .limit(limitCount)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Reel::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(uid, OperationType.LIST, "reels")
        )
    }

    fun observeUserReels(targetUid: String): Flow<List<Reel>> = flow {
        val uid = requireUserId()
        val query = if (targetUid == uid) {
            db.collection("reels").whereEqualTo("authorId", targetUid)
        } else {
            db.collection("reels")
                .whereEqualTo("authorId", targetUid)
                .whereEqualTo("moderationStatus", "active")
        }
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(Reel::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(uid, OperationType.LIST, "reels")
        )
    }

    fun observeActiveStories(): Flow<List<Story>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("stories")
                .whereEqualTo("moderationStatus", "active")
                .snapshots()
                .map { snap ->
                    val nowSec = Timestamp.now().seconds
                    snap.toObjects(Story::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .filter { (it.expiresAt?.seconds ?: Long.MAX_VALUE) > nowSec }
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(uid, OperationType.LIST, "stories")
        )
    }

    fun observeStoryViews(storyId: String): Flow<List<StoryView>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("stories").document(storyId).collection("views")
                .snapshots()
                .map { snap ->
                    snap.toObjects(StoryView::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.viewedAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(uid, OperationType.LIST, "stories/$storyId/views")
        )
    }

    fun observeComments(targetType: String, targetId: String): Flow<List<Comment>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("comments")
                .whereEqualTo("targetId", targetId)
                .whereEqualTo("moderationStatus", "active")
                .snapshots()
                .map { snap ->
                    snap.toObjects(Comment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .filter { it.targetType == targetType }
                        .sortedBy { it.createdAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(uid, OperationType.LIST, "comments")
        )
    }

    fun observeMyReactions(): Flow<Map<String, Reaction>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("reactions")
                .whereEqualTo("userId", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Reaction::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .associateBy { "${it.targetType}_${it.targetId}" }
                }
                .logFirestoreErrors(uid, OperationType.LIST, "reactions")
        )
    }

    fun observeMyBookmarks(): Flow<List<Bookmark>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("bookmarks")
                .whereEqualTo("userId", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Bookmark::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(uid, OperationType.LIST, "bookmarks")
        )
    }

    fun observeMyFollowing(): Flow<List<FollowingEdge>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("following")
                .whereEqualTo("userId", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(FollowingEdge::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .logFirestoreErrors(uid, OperationType.LIST, "following")
        )
    }

    fun observeMyFollowers(): Flow<List<FollowerEdge>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("followers")
                .whereEqualTo("userId", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(FollowerEdge::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .logFirestoreErrors(uid, OperationType.LIST, "followers")
        )
    }

    fun observeActiveUsers(): Flow<List<UserProfile>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("users")
                .whereEqualTo("accountStatus", "active")
                .limit(50L)
                .snapshots()
                .map { snap ->
                    snap.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.followersCount }
                }
                .logFirestoreErrors(uid, OperationType.LIST, "users")
        )
    }

    fun observeGlobalSettings(): Flow<PlatformSettings> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("settings").document("global")
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        val parsed = snap.toObject(PlatformSettings::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            ?: PlatformSettings()
                        parsed.copy(
                            appName = parsed.appName.takeIf {
                                it.isNotBlank() && !it.equals("SocialSphere", ignoreCase = true)
                            } ?: "Sphora"
                        )
                    } else PlatformSettings()
                }
                .logFirestoreErrors(uid, OperationType.GET, "settings/global")
        )
    }

    suspend fun createPost(
        author: UserProfile,
        caption: String,
        mediaUrls: List<String>,
        mediaType: String,
        category: String,
        visibility: String
    ): Result<Unit> {
        var path = "posts"
        return try {
            val uid = requireUserId()
            val cleanCaption = caption.trim().take(2000)
            require(cleanCaption.isNotEmpty() || mediaUrls.isNotEmpty()) {
                "Add text or media before publishing."
            }
            val cleanMedia = mediaUrls.filter { it.isNotBlank() }.take(10).map { it.take(500) }
            val hashtags = extractHashtags(cleanCaption)
            val safeType = when {
                mediaType in listOf("text", "image", "video") -> mediaType
                cleanMedia.isNotEmpty() -> "image"
                else -> "text"
            }
            val safeVis = if (visibility in listOf("public", "followers", "private")) visibility else "public"
            val docRef = db.collection("posts").document()
            path = docRef.path

            val payload = mapOf(
                "authorId" to uid,
                "authorName" to author.displayName.ifBlank { "Creator" }.take(60),
                "authorUsername" to author.username.ifBlank { "user" }.take(30),
                "authorAvatarUrl" to author.avatarUrl.take(500),
                "caption" to cleanCaption,
                "mediaUrls" to cleanMedia,
                "mediaType" to safeType,
                "hashtags" to hashtags,
                "category" to category.ifBlank { "General" }.take(40),
                "visibility" to safeVis,
                "moderationStatus" to "active",
                "likesCount" to 0L,
                "commentsCount" to 0L,
                "sharesCount" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val batch = db.batch()
            batch.set(docRef, payload)
            batch.update(
                db.collection("users").document(uid),
                mapOf(
                    "postsCount" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deletePost(post: Post): Result<Unit> {
        val path = "posts/${post.id}"
        return try {
            val uid = requireUserId()
            require(post.id.isNotBlank())
            val batch = db.batch()
            batch.delete(db.collection("posts").document(post.id))
            if (post.authorId == uid) {
                batch.update(
                    db.collection("users").document(uid),
                    mapOf(
                        "postsCount" to FieldValue.increment(-1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun createReel(
        author: UserProfile,
        videoUrl: String,
        thumbnailUrl: String,
        caption: String,
        audioTitle: String,
        durationSec: Long
    ): Result<Unit> {
        var path = "reels"
        return try {
            val uid = requireUserId()
            require(videoUrl.isNotBlank()) { "Select or provide a video to publish a Reel." }
            val cleanCaption = caption.trim().take(1000)
            val hashtags = extractHashtags(cleanCaption)
            val docRef = db.collection("reels").document()
            path = docRef.path

            val payload = mapOf(
                "authorId" to uid,
                "authorName" to author.displayName.ifBlank { "Creator" }.take(60),
                "authorUsername" to author.username.ifBlank { "user" }.take(30),
                "authorAvatarUrl" to author.avatarUrl.take(500),
                "videoUrl" to videoUrl.trim().take(500),
                "thumbnailUrl" to thumbnailUrl.trim().take(500),
                "caption" to cleanCaption,
                "hashtags" to hashtags,
                "audioTitle" to audioTitle.ifBlank { "Original Audio" }.take(80),
                "durationSec" to durationSec.coerceIn(1L, 600L),
                "moderationStatus" to "active",
                "likesCount" to 0L,
                "commentsCount" to 0L,
                "sharesCount" to 0L,
                "viewsCount" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun incrementReelView(reelId: String): Result<Unit> {
        if (reelId.isBlank()) return Result.success(Unit)
        return try {
            requireUserId()
            db.collection("reels").document(reelId).update(
                mapOf(
                    "viewsCount" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "reels/$reelId")
            Result.failure(e)
        }
    }

    suspend fun toggleReaction(
        actor: UserProfile,
        targetType: String,
        targetId: String,
        targetOwnerId: String,
        reactionType: String,
        existingReaction: Reaction?
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val docId = "${targetType}_${targetId}_$uid"
        val reactionRef = db.collection("reactions").document(docId)
        val parentRef = when (targetType) {
            "reel" -> db.collection("reels").document(targetId)
            else -> db.collection("posts").document(targetId)
        }

        return try {
            val batch = db.batch()
            if (existingReaction != null && existingReaction.reactionType == reactionType) {
                batch.delete(reactionRef)
                if (targetType == "post" || targetType == "reel") {
                    batch.update(
                        parentRef,
                        mapOf(
                            "likesCount" to FieldValue.increment(-1L),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            } else if (existingReaction != null) {
                batch.update(
                    reactionRef,
                    mapOf(
                        "reactionType" to reactionType,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                batch.set(
                    reactionRef,
                    mapOf(
                        "userId" to uid,
                        "targetType" to targetType,
                        "targetId" to targetId,
                        "reactionType" to reactionType,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                if (targetType == "post" || targetType == "reel") {
                    batch.update(
                        parentRef,
                        mapOf(
                            "likesCount" to FieldValue.increment(1L),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                if (targetOwnerId.isNotBlank() && targetOwnerId != uid) {
                    val notifRef = db.collection("notifications").document()
                    batch.set(
                        notifRef,
                        mapOf(
                            "recipientId" to targetOwnerId,
                            "actorId" to uid,
                            "actorName" to actor.displayName.ifBlank { "Someone" }.take(60),
                            "actorAvatarUrl" to actor.avatarUrl.take(500),
                            "type" to "like",
                            "targetId" to targetId,
                            "message" to "reacted ($reactionType) to your $targetType",
                            "readFlag" to false,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "reactions/$docId")
            Result.failure(e)
        }
    }

    suspend fun addComment(
        author: UserProfile,
        targetType: String,
        targetId: String,
        targetOwnerId: String,
        parentCommentId: String,
        text: String
    ): Result<Unit> {
        var path = "comments"
        return try {
            val uid = requireUserId()
            val cleanText = text.trim().take(1000)
            require(cleanText.isNotEmpty()) { "Comment cannot be empty." }
            val commentRef = db.collection("comments").document()
            path = commentRef.path
            val parentRef = if (targetType == "reel") {
                db.collection("reels").document(targetId)
            } else {
                db.collection("posts").document(targetId)
            }

            val batch = db.batch()
            batch.set(
                commentRef,
                mapOf(
                    "targetType" to targetType,
                    "targetId" to targetId,
                    "parentCommentId" to parentCommentId,
                    "authorId" to uid,
                    "authorName" to author.displayName.ifBlank { "Creator" }.take(60),
                    "authorUsername" to author.username.ifBlank { "user" }.take(30),
                    "authorAvatarUrl" to author.avatarUrl.take(500),
                    "text" to cleanText,
                    "moderationStatus" to "active",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                parentRef,
                mapOf(
                    "commentsCount" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            if (targetOwnerId.isNotBlank() && targetOwnerId != uid) {
                val notifType = if (parentCommentId.isNotBlank()) "reply" else "comment"
                batch.set(
                    db.collection("notifications").document(),
                    mapOf(
                        "recipientId" to targetOwnerId,
                        "actorId" to uid,
                        "actorName" to author.displayName.ifBlank { "Someone" }.take(60),
                        "actorAvatarUrl" to author.avatarUrl.take(500),
                        "type" to notifType,
                        "targetId" to targetId,
                        "message" to if (notifType == "reply") "replied: ${cleanText.take(60)}" else "commented: ${cleanText.take(60)}",
                        "readFlag" to false,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteComment(comment: Comment): Result<Unit> {
        val path = "comments/${comment.id}"
        return try {
            val uid = requireUserId()
            require(comment.id.isNotBlank() && comment.authorId == uid) {
                "Only the comment author can delete this comment."
            }
            val parentRef = if (comment.targetType == "reel") {
                db.collection("reels").document(comment.targetId)
            } else {
                db.collection("posts").document(comment.targetId)
            }
            val batch = db.batch()
            batch.delete(db.collection("comments").document(comment.id))
            batch.update(
                parentRef,
                mapOf(
                    "commentsCount" to FieldValue.increment(-1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun incrementShareCount(targetType: String, targetId: String): Result<Unit> {
        val collection = if (targetType == "reel") "reels" else "posts"
        return try {
            requireUserId()
            db.collection(collection).document(targetId).update(
                mapOf(
                    "sharesCount" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "$collection/$targetId")
            Result.failure(e)
        }
    }

    suspend fun toggleBookmark(
        targetType: String,
        targetId: String,
        titleSnippet: String,
        mediaPreviewUrl: String,
        authorUsername: String,
        currentlySaved: Boolean
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val docId = "${uid}_${targetType}_$targetId"
        val docRef = db.collection("bookmarks").document(docId)
        return try {
            if (currentlySaved) {
                docRef.delete().await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "targetType" to targetType,
                        "targetId" to targetId,
                        "titleSnippet" to titleSnippet.take(200),
                        "mediaPreviewUrl" to mediaPreviewUrl.take(500),
                        "authorUsername" to authorUsername.take(30),
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun createStory(
        author: UserProfile,
        mediaUrl: String,
        mediaType: String,
        caption: String
    ): Result<Unit> {
        var path = "stories"
        return try {
            val uid = requireUserId()
            require(mediaUrl.isNotBlank()) { "Story media is required." }
            val docRef = db.collection("stories").document()
            path = docRef.path
            val expires = Timestamp(Date(System.currentTimeMillis() + 24L * 60L * 60L * 1000L))
            docRef.set(
                mapOf(
                    "authorId" to uid,
                    "authorName" to author.displayName.ifBlank { "Creator" }.take(60),
                    "authorUsername" to author.username.ifBlank { "user" }.take(30),
                    "authorAvatarUrl" to author.avatarUrl.take(500),
                    "mediaUrl" to mediaUrl.trim().take(500),
                    "mediaType" to if (mediaType == "video") "video" else "image",
                    "caption" to caption.trim().take(300),
                    "viewsCount" to 0L,
                    "moderationStatus" to "active",
                    "expiresAt" to expires,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun recordStoryView(story: Story, viewer: UserProfile): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        if (story.id.isBlank() || story.authorId == uid) return Result.success(Unit)
        val viewRef = db.collection("stories").document(story.id).collection("views").document(uid)
        return try {
            val existing = viewRef.get().await()
            if (!existing.exists()) {
                val batch = db.batch()
                batch.set(
                    viewRef,
                    mapOf(
                        "viewerId" to uid,
                        "viewerName" to viewer.displayName.ifBlank { "User" }.take(60),
                        "viewerUsername" to viewer.username.ifBlank { "user" }.take(30),
                        "viewerAvatarUrl" to viewer.avatarUrl.take(500),
                        "viewedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.update(
                    db.collection("stories").document(story.id),
                    mapOf(
                        "viewsCount" to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, viewRef.path)
            Result.failure(e)
        }
    }

    suspend fun toggleFollow(
        me: UserProfile,
        target: UserProfile,
        currentlyFollowing: Boolean
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        if (target.userId == uid || target.userId.isBlank()) return Result.success(Unit)
        val edgeId = "${uid}_${target.userId}"
        val followingRef = db.collection("following").document(edgeId)
        val followerRef = db.collection("followers").document(edgeId)
        return try {
            val batch = db.batch()
            if (currentlyFollowing) {
                batch.delete(followingRef)
                batch.delete(followerRef)
                batch.update(
                    db.collection("users").document(uid),
                    mapOf("followingCount" to FieldValue.increment(-1L), "updatedAt" to FieldValue.serverTimestamp())
                )
                batch.update(
                    db.collection("users").document(target.userId),
                    mapOf("followersCount" to FieldValue.increment(-1L), "updatedAt" to FieldValue.serverTimestamp())
                )
            } else {
                batch.set(
                    followingRef,
                    mapOf(
                        "userId" to uid,
                        "targetUserId" to target.userId,
                        "targetName" to target.displayName.ifBlank { "Creator" }.take(60),
                        "targetUsername" to target.username.ifBlank { "user" }.take(30),
                        "targetAvatarUrl" to target.avatarUrl.take(500),
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.set(
                    followerRef,
                    mapOf(
                        "userId" to target.userId,
                        "followerId" to uid,
                        "followerName" to me.displayName.ifBlank { "Creator" }.take(60),
                        "followerUsername" to me.username.ifBlank { "user" }.take(30),
                        "followerAvatarUrl" to me.avatarUrl.take(500),
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.update(
                    db.collection("users").document(uid),
                    mapOf("followingCount" to FieldValue.increment(1L), "updatedAt" to FieldValue.serverTimestamp())
                )
                batch.update(
                    db.collection("users").document(target.userId),
                    mapOf("followersCount" to FieldValue.increment(1L), "updatedAt" to FieldValue.serverTimestamp())
                )
                batch.set(
                    db.collection("notifications").document(),
                    mapOf(
                        "recipientId" to target.userId,
                        "actorId" to uid,
                        "actorName" to me.displayName.ifBlank { "Someone" }.take(60),
                        "actorAvatarUrl" to me.avatarUrl.take(500),
                        "type" to "follow",
                        "targetId" to uid,
                        "message" to "started following you",
                        "readFlag" to false,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "following/$edgeId")
            Result.failure(e)
        }
    }

    suspend fun submitReport(
        targetType: String,
        targetId: String,
        targetOwnerId: String,
        reason: String,
        details: String
    ): Result<Unit> {
        var path = "reports"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("reports").document()
            path = docRef.path
            docRef.set(
                mapOf(
                    "reporterId" to uid,
                    "targetType" to targetType,
                    "targetId" to targetId,
                    "targetOwnerId" to targetOwnerId.take(128),
                    "reason" to reason.trim().ifBlank { "Inappropriate content" }.take(120),
                    "details" to details.trim().take(1000),
                    "status" to "pending",
                    "moderatorNote" to "",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    companion object {
        fun extractHashtags(text: String): List<String> {
            return Regex("#([a-zA-Z0-9_]{2,30})")
                .findAll(text)
                .map { it.groupValues[1].lowercase() }
                .distinct()
                .take(15)
                .toList()
        }
    }
}
