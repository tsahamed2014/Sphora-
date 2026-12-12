package com.example.data.repository

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.R
import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.model.AdminAuditLog
import com.example.data.model.AdminUser
import com.example.data.model.Comment
import com.example.data.model.PlatformSettings
import com.example.data.model.Post
import com.example.data.model.Reel
import com.example.data.model.Report
import com.example.data.model.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.coroutines.cancellation.CancellationException

enum class ReleaseAssetKind(
    val title: String,
    val subtitle: String,
    val fileName: String,
    val mimeType: String,
    val statusBadge: String
) {
    GRADLE_AAB_GUIDE(
        "Signed Release AAB Build Script",
        "Generates app/build/outputs/bundle/release/app-release.aab & signed APK",
        "build_play_release.sh",
        "text/plain",
        "Ready"
    ),
    PRIVACY_POLICY(
        "Play Store Privacy Policy",
        "Complete GDPR/CCPA & Google Play compliant policy template",
        "sphora_privacy_policy.md",
        "text/markdown",
        "Ready"
    ),
    DATA_SAFETY(
        "Data Safety Declaration Checklist",
        "Play Console Data Safety form mapping for Auth & Firestore",
        "sphora_data_safety.md",
        "text/markdown",
        "Ready"
    ),
    STORE_LISTING(
        "Play Store Listing & Screenshots Guide",
        "Title, short/full description, release checklist, screenshot specs",
        "sphora_store_listing.md",
        "text/markdown",
        "Ready"
    ),
    FEATURE_GRAPHIC(
        "Play Store Feature Graphic (16:9)",
        "High-resolution Sphora promotional hero artwork",
        "sphora_feature_graphic.jpg",
        "image/jpeg",
        "Bundled"
    ),
    LAUNCHER_ICON(
        "Adaptive App Icon Master (PNG)",
        "Custom Sphora adaptive launcher emblem",
        "sphora_app_icon.png",
        "image/png",
        "Bundled"
    )
}

class AdminRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireAdminIdentity(): Pair<String, String> {
        val user = auth.currentUser
            ?: throw IllegalStateException("Admin must be signed in.")
        return user.uid to (user.email ?: "admin@socialsphere.app")
    }

    private fun <T> Flow<T>.logAdminErrors(uid: String, op: OperationType, path: String): Flow<T> =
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

    fun observeAllUsers(): Flow<List<UserProfile>> = flow {
        val (uid, _) = requireAdminIdentity()
        emitAll(
            db.collection("users")
                .snapshots()
                .map { snap ->
                    snap.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logAdminErrors(uid, OperationType.LIST, "users")
        )
    }

    fun observeAllPosts(): Flow<List<Post>> = flow {
        val (uid, _) = requireAdminIdentity()
        emitAll(
            db.collection("posts")
                .snapshots()
                .map { snap ->
                    snap.toObjects(Post::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logAdminErrors(uid, OperationType.LIST, "posts")
        )
    }

    fun observeAllReels(): Flow<List<Reel>> = flow {
        val (uid, _) = requireAdminIdentity()
        emitAll(
            db.collection("reels")
                .snapshots()
                .map { snap ->
                    snap.toObjects(Reel::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logAdminErrors(uid, OperationType.LIST, "reels")
        )
    }

    fun observeAllComments(): Flow<List<Comment>> = flow {
        val (uid, _) = requireAdminIdentity()
        emitAll(
            db.collection("comments")
                .snapshots()
                .map { snap ->
                    snap.toObjects(Comment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logAdminErrors(uid, OperationType.LIST, "comments")
        )
    }

    fun observeAllReports(): Flow<List<Report>> = flow {
        val (uid, _) = requireAdminIdentity()
        emitAll(
            db.collection("reports")
                .snapshots()
                .map { snap ->
                    snap.toObjects(Report::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logAdminErrors(uid, OperationType.LIST, "reports")
        )
    }

    fun observeAdmins(): Flow<List<AdminUser>> = flow {
        val (uid, _) = requireAdminIdentity()
        emitAll(
            db.collection("admins")
                .snapshots()
                .map { snap ->
                    snap.toObjects(AdminUser::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .logAdminErrors(uid, OperationType.LIST, "admins")
        )
    }

    fun observeAuditLogs(): Flow<List<AdminAuditLog>> = flow {
        val (uid, _) = requireAdminIdentity()
        emitAll(
            db.collection("admin_logs")
                .limit(60L)
                .snapshots()
                .map { snap ->
                    snap.toObjects(AdminAuditLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logAdminErrors(uid, OperationType.LIST, "admin_logs")
        )
    }

    suspend fun setUserStatus(targetUid: String, newStatus: String): Result<Unit> {
        return try {
            val (adminUid, adminEmail) = requireAdminIdentity()
            require(newStatus in listOf("active", "suspended", "banned"))
            val batch = db.batch()
            batch.update(
                db.collection("users").document(targetUid),
                mapOf("accountStatus" to newStatus, "updatedAt" to FieldValue.serverTimestamp())
            )
            batch.set(
                db.collection("admin_logs").document(),
                auditPayload(adminUid, adminEmail, "USER_STATUS_$newStatus".uppercase(), "user", targetUid, "Updated account status to $newStatus")
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$targetUid")
            Result.failure(e)
        }
    }

    suspend fun setUserVerified(targetUid: String, verified: Boolean): Result<Unit> {
        return try {
            val (adminUid, adminEmail) = requireAdminIdentity()
            val batch = db.batch()
            batch.update(
                db.collection("users").document(targetUid),
                mapOf("verifiedBadge" to verified, "updatedAt" to FieldValue.serverTimestamp())
            )
            batch.set(
                db.collection("admin_logs").document(),
                auditPayload(adminUid, adminEmail, if (verified) "VERIFY_USER" else "UNVERIFY_USER", "user", targetUid, "Verified badge set to $verified")
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$targetUid")
            Result.failure(e)
        }
    }

    suspend fun grantModeratorRole(targetUid: String, targetEmailOrHandle: String, role: String = "moderator"): Result<Unit> {
        return try {
            val (adminUid, adminEmail) = requireAdminIdentity()
            require(role in listOf("moderator", "super_admin"))
            val safeEmail = targetEmailOrHandle.trim().ifBlank { "$targetUid@socialsphere.app" }.take(200)
            val adminDocRef = db.collection("admins").document(targetUid)
            val existing = adminDocRef.get().await()
            val batch = db.batch()
            if (existing.exists()) {
                batch.update(
                    adminDocRef,
                    mapOf(
                        "email" to safeEmail,
                        "role" to role,
                        "grantedBy" to adminUid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                batch.set(
                    adminDocRef,
                    mapOf(
                        "userId" to targetUid,
                        "email" to safeEmail,
                        "role" to role,
                        "grantedBy" to adminUid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.set(
                db.collection("admin_logs").document(),
                auditPayload(adminUid, adminEmail, "GRANT_ADMIN_ROLE", "admins", targetUid, "Granted $role role to $safeEmail")
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "admins/$targetUid")
            Result.failure(e)
        }
    }

    suspend fun revokeModeratorRole(targetUid: String): Result<Unit> {
        return try {
            val (adminUid, adminEmail) = requireAdminIdentity()
            require(targetUid != adminUid) { "You cannot revoke your own active administrator session." }
            val batch = db.batch()
            batch.delete(db.collection("admins").document(targetUid))
            batch.set(
                db.collection("admin_logs").document(),
                auditPayload(adminUid, adminEmail, "REVOKE_ADMIN_ROLE", "admins", targetUid, "Revoked admin role from $targetUid")
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "admins/$targetUid")
            Result.failure(e)
        }
    }

    suspend fun moderateContent(collection: String, docId: String, newStatus: String): Result<Unit> {
        return try {
            val (adminUid, adminEmail) = requireAdminIdentity()
            require(collection in listOf("posts", "reels", "comments"))
            val batch = db.batch()
            batch.update(
                db.collection(collection).document(docId),
                mapOf("moderationStatus" to newStatus, "updatedAt" to FieldValue.serverTimestamp())
            )
            batch.set(
                db.collection("admin_logs").document(),
                auditPayload(adminUid, adminEmail, "MODERATE_${collection.uppercase()}", collection, docId, "Set moderationStatus=$newStatus")
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "$collection/$docId")
            Result.failure(e)
        }
    }

    suspend fun deleteContentPermanently(collection: String, docId: String): Result<Unit> {
        return try {
            val (adminUid, adminEmail) = requireAdminIdentity()
            require(collection in listOf("posts", "reels", "comments"))
            val batch = db.batch()
            batch.delete(db.collection(collection).document(docId))
            batch.set(
                db.collection("admin_logs").document(),
                auditPayload(adminUid, adminEmail, "DELETE_${collection.uppercase()}", collection, docId, "Permanently removed $collection/$docId")
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "$collection/$docId")
            Result.failure(e)
        }
    }

    suspend fun resolveReport(reportId: String, newStatus: String, moderatorNote: String): Result<Unit> {
        return try {
            val (adminUid, adminEmail) = requireAdminIdentity()
            require(newStatus in listOf("pending", "reviewed", "resolved", "dismissed"))
            val batch = db.batch()
            batch.update(
                db.collection("reports").document(reportId),
                mapOf(
                    "status" to newStatus,
                    "moderatorNote" to moderatorNote.trim().take(500),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                db.collection("admin_logs").document(),
                auditPayload(adminUid, adminEmail, "REPORT_$newStatus".uppercase(), "report", reportId, moderatorNote.take(200))
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "reports/$reportId")
            Result.failure(e)
        }
    }

    suspend fun savePlatformSettings(settings: PlatformSettings): Result<Unit> {
        return try {
            val (adminUid, adminEmail) = requireAdminIdentity()
            val batch = db.batch()
            batch.set(
                db.collection("settings").document("global"),
                mapOf(
                    "appName" to settings.appName.ifBlank { "Sphora" }.take(40),
                    "maintenanceMode" to settings.maintenanceMode,
                    "allowRegistrations" to settings.allowRegistrations,
                    "maxUploadMb" to settings.maxUploadMb.coerceIn(1L, 500L),
                    "categories" to settings.categories.take(30),
                    "trendingHashtags" to settings.trendingHashtags.take(30),
                    "releaseVersionName" to settings.releaseVersionName.ifBlank { "1.0.0" }.take(30),
                    "releaseVersionCode" to settings.releaseVersionCode.coerceAtLeast(1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                db.collection("admin_logs").document(),
                auditPayload(adminUid, adminEmail, "UPDATE_SETTINGS", "settings", "global", "Updated platform configuration")
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "settings/global")
            Result.failure(e)
        }
    }

    suspend fun broadcastAnnouncement(
        message: String,
        recipientIds: List<String>
    ): Result<Unit> {
        return try {
            val (adminUid, adminEmail) = requireAdminIdentity()
            val cleanMsg = message.trim().take(400)
            require(cleanMsg.isNotEmpty()) { "Announcement message cannot be empty." }
            val targets = recipientIds.distinct().take(40)
            val batch = db.batch()
            targets.forEach { targetUid ->
                batch.set(
                    db.collection("notifications").document(),
                    mapOf(
                        "recipientId" to targetUid,
                        "actorId" to adminUid,
                        "actorName" to "Sphora Admin",
                        "actorAvatarUrl" to "",
                        "type" to "announcement",
                        "targetId" to "global",
                        "message" to cleanMsg,
                        "readFlag" to false,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.set(
                db.collection("admin_logs").document(),
                auditPayload(adminUid, adminEmail, "BROADCAST_ANNOUNCEMENT", "notifications", "batch_${targets.size}", cleanMsg.take(200))
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "notifications")
            Result.failure(e)
        }
    }

    suspend fun exportReleaseAsset(context: Context, kind: ReleaseAssetKind): Result<Uri> =
        withContext(Dispatchers.IO) {
            try {
                val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
                val outFile = File(exportDir, kind.fileName)
                when (kind) {
                    ReleaseAssetKind.FEATURE_GRAPHIC -> {
                        context.resources.openRawResource(R.drawable.img_feature_graphic).use { input ->
                            FileOutputStream(outFile).use { output -> input.copyTo(output) }
                        }
                    }
                    ReleaseAssetKind.LAUNCHER_ICON -> {
                        context.resources.openRawResource(R.drawable.ic_launcher_art).use { input ->
                            FileOutputStream(outFile).use { output -> input.copyTo(output) }
                        }
                    }
                    ReleaseAssetKind.GRADLE_AAB_GUIDE -> outFile.writeText(buildReleaseScriptText())
                    ReleaseAssetKind.PRIVACY_POLICY -> outFile.writeText(buildPrivacyPolicyText())
                    ReleaseAssetKind.DATA_SAFETY -> outFile.writeText(buildDataSafetyText())
                    ReleaseAssetKind.STORE_LISTING -> outFile.writeText(buildStoreListingText())
                }
                val uri = FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    outFile
                )
                Result.success(uri)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    private fun auditPayload(
        adminUid: String,
        adminEmail: String,
        action: String,
        targetType: String,
        targetId: String,
        details: String
    ): Map<String, Any> = mapOf(
        "adminUid" to adminUid,
        "adminEmail" to adminEmail.take(200),
        "action" to action.take(80),
        "targetType" to targetType.take(40),
        "targetId" to targetId.take(128),
        "details" to details.take(500),
        "createdAt" to FieldValue.serverTimestamp()
    )

    private fun buildReleaseScriptText(): String = """
        #!/usr/bin/env bash
        set -euo pipefail

        # Sphora Play Store Release Build Script
        # Configure signing credentials via environment variables (never commit keystores or passwords):
        #   export KEYSTORE_PATH="/secure/path/my-upload-key.jks"
        #   export STORE_PASSWORD="your-store-password"
        #   export KEY_PASSWORD="your-key-password"

        echo "1. Running Kotlin compilation & unit tests..."
        ./gradlew :app:testDebugUnitTest

        echo "2. Building signed Android App Bundle (app-release.aab)..."
        ./gradlew :app:bundleRelease

        echo "3. Building signed Release APK (app-release.apk)..."
        ./gradlew :app:assembleRelease

        echo "Outputs:"
        echo " - AAB: app/build/outputs/bundle/release/app-release.aab"
        echo " - APK: app/build/outputs/apk/release/app-release.apk"
    """.trimIndent()

    private fun buildPrivacyPolicyText(): String = """
        # Sphora Privacy Policy

        Effective Date: December 11, 2026

        Sphora ("we", "our", or "us") respects your privacy and protects your personal information.

        ## 1. Information We Collect
        - Account & Authentication Data: Google Sign-In display name, email address (isolated in private user settings), and Firebase UID.
        - Creator Profile Data: Public username, display name, bio, location, and profile/cover media you choose to publish.
        - User Content & Social Activity: Posts, Reels, 24-hour Stories, comments, reactions, bookmarks, and direct messages.

        ## 2. How We Use Information
        - To authenticate your session securely via Firebase Authentication and Jetpack Credential Manager.
        - To power real-time social feeds, messaging, discovery, and moderation safety workflows.
        - To enforce community guidelines and respond to user-submitted moderation reports.

        ## 3. Data Security & Isolation
        - All Firestore collections enforce zero-trust security rules with user ownership checks.
        - Personal email addresses are isolated in `/users/{uid}/private/info` and are never exposed on public profiles.

        ## 4. Account Deletion & Data Rights
        - You may permanently delete your account and authored records directly inside Profile -> Settings -> Delete Account.
    """.trimIndent()

    private fun buildDataSafetyText(): String = """
        # Google Play Data Safety Declaration Checklist — Sphora

        - Does your app collect or share required user data types? Yes (Account info & User-generated content)
        - Is all user data encrypted in transit? Yes (HTTPS / TLS via Firebase SDKs)
        - Do you provide a way for users to request data deletion? Yes (In-app Delete Account flow)

        Data Types Collected:
        1. Personal Info -> Name, Email Address (isolated in private subcollection), User IDs (Firebase UID)
           - Purpose: Account management, App functionality
           - Collected: Yes | Shared: No | Ephemeral: No
        2. Photos & Videos -> User-uploaded post/reel/story media via Android Photo Picker
           - Purpose: App functionality
           - Zero-permission Photo Picker (no READ_MEDIA_* permissions requested)
        3. Messages -> In-app 1:1 Direct Messages
           - Purpose: App functionality
        4. App Activity -> Likes, comments, views, bookmarks, reports
           - Purpose: App functionality, Fraud prevention & safety moderation
    """.trimIndent()

    private fun buildStoreListingText(): String = """
        # Sphora — Google Play Store Listing & Release Checklist

        App Name: Sphora
        Application ID: com.aistudio.socialsphere.xmktqv
        Category: Social

        Short Description (<= 80 chars):
        Connect, create reels, share 24h stories, and message friends in real time.

        Full Description:
        Sphora brings creators and communities together in a fast, modern Android social experience.
        - Express Yourself: Publish text, multi-photo carousels, and video posts with hashtags and categories.
        - Vertical Reels: Discover full-screen short videos with live view counts, reactions, and nested comments.
        - 24-Hour Stories: Share ephemeral moments and see who viewed your story.
        - Real-Time Messaging: Chat 1-on-1 with read receipts, media attachments, and safety controls.
        - Privacy & Safety First: Public/private account controls, zero-permission Photo Picker, and community moderation.

        Release Checklist:
        [x] Custom adaptive app icon configured (mipmap-anydpi-v26 + legacy PNGs)
        [x] Edge-to-edge layout & dark/light Material 3 themes
        [x] Zero-permission Android Photo Picker (Play Policy compliant)
        [x] Hardened Firestore Security Rules deployed & verified
        [ ] Export signed AAB via `./gradlew :app:bundleRelease` with release upload keystore
        [ ] Upload 2-8 phone screenshots (1080x1920), 512x512 icon, and 1024x500 feature graphic
    """.trimIndent()
}
