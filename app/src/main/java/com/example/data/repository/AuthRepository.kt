package com.example.data.repository

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.example.R
import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.model.UserPrivateInfo
import com.example.data.model.UserProfile
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.FirebaseException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.PhoneAuthCredential
import com.google.firebase.auth.PhoneAuthOptions
import com.google.firebase.auth.PhoneAuthProvider
import com.google.firebase.auth.auth
import java.util.concurrent.TimeUnit
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlin.coroutines.cancellation.CancellationException

private const val AUTH_TAG = "Auth"

fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
        trySend(firebaseAuth.currentUser)
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

fun attemptAutoSignIn(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onUnauthenticated: () -> Unit,
    scope: CoroutineScope
) {
    if (Firebase.auth.currentUser != null) {
        onAuthSuccess()
        return
    }
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        onUnauthenticated()
        return
    }
    val googleIdOption = GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(true)
        .setServerClientId(clientId)
        .setAutoSelectEnabled(true)
        .build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(googleIdOption)
        .build()
    scope.launch {
        try {
            val activityContext = context.findActivity() ?: context
            val response = kotlinx.coroutines.withTimeoutOrNull(2500L) {
                credentialManager.getCredential(activityContext, request)
            }
            val cred = response?.credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                onAuthSuccess()
            } else {
                onUnauthenticated()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            onUnauthenticated()
        }
    }
}

tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

fun onGoogleSignInClicked(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    scope: CoroutineScope,
    onAuthCancelled: () -> Unit = {}
) {
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        onAuthError("Google Sign-In configuration missing: default_web_client_id not found")
        return
    }
    val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(signInOption)
        .build()
    scope.launch {
        try {
            val activityContext = context.findActivity()
                ?: throw IllegalStateException("Google Sign-In requires an Activity context.")
            val cred = credentialManager.getCredential(activityContext, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                onAuthSuccess()
            } else {
                onAuthError("Unexpected credential type received.")
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: GetCredentialCancellationException) {
            Log.w(AUTH_TAG, "Google Sign-In cancelled or dismissed: ${e.message}", e)
            onAuthCancelled()
        } catch (e: Exception) {
            Log.e(AUTH_TAG, "Google Sign-In failed", e)
            onAuthError(e.localizedMessage ?: "Sign in failed")
        }
    }
}

fun startPhoneVerification(
    context: Context,
    phoneNumberE164: String,
    resendToken: PhoneAuthProvider.ForceResendingToken?,
    scope: CoroutineScope,
    onCodeSent: (verificationId: String, token: PhoneAuthProvider.ForceResendingToken) -> Unit,
    onAutoVerified: () -> Unit,
    onError: (String) -> Unit
) {
    if (!AuthRepository.isValidE164PhoneNumber(phoneNumberE164)) {
        onError("Enter a valid mobile number with country code (e.g. +8801712345678).")
        return
    }
    val activity = context.findActivity()
    if (activity == null) {
        onError("Phone verification requires an active screen context.")
        return
    }

    val callbacks = object : PhoneAuthProvider.OnVerificationStateChangedCallbacks() {
        override fun onVerificationCompleted(credential: PhoneAuthCredential) {
            scope.launch {
                try {
                    Firebase.auth.signInWithCredential(credential).await()
                    onAutoVerified()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.e(AUTH_TAG, "Auto phone credential sign-in failed", e)
                    onError(mapPhoneAuthError(e))
                }
            }
        }

        override fun onVerificationFailed(e: FirebaseException) {
            Log.w(AUTH_TAG, "Phone verification failed: ${e.message}", e)
            onError(mapPhoneAuthError(e))
        }

        override fun onCodeSent(
            verificationId: String,
            token: PhoneAuthProvider.ForceResendingToken
        ) {
            onCodeSent(verificationId, token)
        }
    }

    val builder = PhoneAuthOptions.newBuilder(Firebase.auth)
        .setPhoneNumber(phoneNumberE164)
        .setTimeout(60L, TimeUnit.SECONDS)
        .setActivity(activity)
        .setCallbacks(callbacks)
    if (resendToken != null) {
        builder.setForceResendingToken(resendToken)
    }
    PhoneAuthProvider.verifyPhoneNumber(builder.build())
}

fun verifyPhoneOtpCode(
    verificationId: String,
    otpCode: String,
    scope: CoroutineScope,
    onSuccess: () -> Unit,
    onError: (String) -> Unit
) {
    val cleanCode = otpCode.filter(Char::isDigit)
    if (cleanCode.length != 6) {
        onError("Enter the 6-digit verification code sent to your mobile number.")
        return
    }
    scope.launch {
        try {
            val credential = PhoneAuthProvider.getCredential(verificationId, cleanCode)
            Firebase.auth.signInWithCredential(credential).await()
            onSuccess()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(AUTH_TAG, "OTP verification failed", e)
            onError(mapPhoneAuthError(e))
        }
    }
}

private fun mapPhoneAuthError(e: Exception): String {
    val authErr = e as? FirebaseAuthException
    return when (authErr?.errorCode) {
        "ERROR_OPERATION_NOT_ALLOWED" ->
            "Phone sign-in is not yet enabled in Firebase Console (Authentication -> Sign-in method -> Phone)."
        "ERROR_INVALID_PHONE_NUMBER" ->
            "Invalid mobile number. Include your country code (e.g. +8801712345678)."
        "ERROR_INVALID_VERIFICATION_CODE" ->
            "Incorrect 6-digit OTP code. Please check and try again."
        "ERROR_SESSION_EXPIRED" ->
            "OTP expired. Tap Resend Code to get a new verification code."
        "ERROR_TOO_MANY_REQUESTS", "ERROR_QUOTA_EXCEEDED" ->
            "Too many SMS requests right now. Please wait a moment before trying again."
        else -> e.localizedMessage ?: "Mobile verification failed. Please try again."
    }
}

fun signOutUser(
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onSignOutComplete: () -> Unit = {}
) {
    scope.launch {
        withContext(NonCancellable) {
            try {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w(AUTH_TAG, "Failed to clear credential state: ${e.message}")
            } finally {
                Firebase.auth.signOut()
                onSignOutComplete()
            }
        }
    }
}

class AuthRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val docRef = db.collection("users").document(userId)
        emitAll(
            docRef.snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(toLog, OperationType.GET, docRef.path)
                    }
                    throw error
                }
        )
    }

    fun observePrivateInfo(userId: String): Flow<UserPrivateInfo?> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val docRef = db.collection("users").document(userId).collection("private").document("info")
        emitAll(
            docRef.snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(UserPrivateInfo::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(toLog, OperationType.GET, docRef.path)
                    }
                    throw error
                }
        )
    }

    suspend fun checkIsAdmin(userId: String): Boolean {
        val current = auth.currentUser ?: return false
        if (current.uid != userId) return false
        if (current.email == BOOTSTRAP_ADMIN_EMAIL && current.isEmailVerified) {
            return true
        }
        return try {
            db.collection("admins").document(userId).get().await().exists()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            false
        }
    }

    suspend fun isUsernameAvailable(username: String, currentUid: String): Result<Boolean> {
        val sanitized = sanitizeUsername(username)
        if (sanitized.length !in 3..30) {
            return Result.failure(IllegalArgumentException("Username must be 3-30 lowercase letters, numbers, underscores, or dots."))
        }
        return try {
            val snap = db.collection("usernames").document(sanitized).get().await()
            val ownerId = snap.getString("userId")
            Result.success(!snap.exists() || ownerId == currentUid)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "usernames/$sanitized")
            Result.failure(e)
        }
    }

    suspend fun createInitialProfile(
        displayName: String,
        username: String,
        bio: String,
        location: String,
        visibility: String
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val email = auth.currentUser?.email ?: ""
        val phoneNumber = auth.currentUser?.phoneNumber ?: ""
        val cleanName = displayName.trim().take(60)
        val cleanUsername = sanitizeUsername(username)
        val cleanBio = bio.trim().take(240)
        val cleanLocation = location.trim().take(80)
        val cleanVis = if (visibility == "private") "private" else "public"
        val avatarUrl = auth.currentUser?.photoUrl?.toString()?.take(500) ?: ""

        if (cleanName.isEmpty()) {
            return Result.failure(IllegalArgumentException("Display name is required."))
        }
        if (cleanUsername.length !in 3..30) {
            return Result.failure(IllegalArgumentException("Username must be 3-30 characters (a-z, 0-9, _)."))
        }

        return try {
            val usernameDoc = db.collection("usernames").document(cleanUsername).get().await()
            if (usernameDoc.exists() && usernameDoc.getString("userId") != uid) {
                return Result.failure(IllegalStateException("Username @$cleanUsername is already taken."))
            }

            val batch = db.batch()
            val usernameRef = db.collection("usernames").document(cleanUsername)
            batch.set(
                usernameRef,
                mapOf(
                    "userId" to uid,
                    "username" to cleanUsername,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )

            val userRef = db.collection("users").document(uid)
            val profilePayload = mapOf(
                "userId" to uid,
                "username" to cleanUsername,
                "displayName" to cleanName,
                "bio" to cleanBio,
                "location" to cleanLocation,
                "avatarUrl" to avatarUrl,
                "coverUrl" to "",
                "accountVisibility" to cleanVis,
                "accountStatus" to "active",
                "verifiedBadge" to false,
                "onlineStatus" to "online",
                "followersCount" to 0L,
                "followingCount" to 0L,
                "postsCount" to 0L,
                "lastActiveAt" to FieldValue.serverTimestamp(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            batch.set(userRef, profilePayload)

            val privateRef = userRef.collection("private").document("info")
            batch.set(
                privateRef,
                mapOf(
                    "userId" to uid,
                    "email" to email.take(200),
                    "phoneNumber" to phoneNumber.take(32),
                    "notifyLikes" to true,
                    "notifyComments" to true,
                    "notifyFollows" to true,
                    "notifyMessages" to true,
                    "darkModeEnabled" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "users/$uid")
            Result.failure(e)
        }
    }

    suspend fun updateProfile(
        oldUsername: String,
        newUsername: String,
        displayName: String,
        bio: String,
        location: String,
        avatarUrl: String,
        coverUrl: String,
        accountVisibility: String
    ): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            path = "users/$uid"
            val cleanName = displayName.trim().take(60)
            val cleanUsername = sanitizeUsername(newUsername)
            require(cleanName.isNotEmpty()) { "Display name cannot be empty." }
            require(cleanUsername.length in 3..30) { "Username must be 3-30 lowercase alphanumeric/_ characters." }
            val cleanVis = if (accountVisibility == "private") "private" else "public"

            if (cleanUsername != oldUsername) {
                val existing = db.collection("usernames").document(cleanUsername).get().await()
                if (existing.exists() && existing.getString("userId") != uid) {
                    return Result.failure(IllegalStateException("Username @$cleanUsername is already taken."))
                }
                val batch = db.batch()
                if (oldUsername.isNotBlank()) {
                    batch.delete(db.collection("usernames").document(oldUsername))
                }
                batch.set(
                    db.collection("usernames").document(cleanUsername),
                    mapOf(
                        "userId" to uid,
                        "username" to cleanUsername,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.update(
                    db.collection("users").document(uid),
                    mapOf(
                        "username" to cleanUsername,
                        "displayName" to cleanName,
                        "bio" to bio.trim().take(240),
                        "location" to location.trim().take(80),
                        "avatarUrl" to avatarUrl.take(500),
                        "coverUrl" to coverUrl.take(500),
                        "accountVisibility" to cleanVis,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.commit().await()
            } else {
                db.collection("users").document(uid).update(
                    mapOf(
                        "displayName" to cleanName,
                        "bio" to bio.trim().take(240),
                        "location" to location.trim().take(80),
                        "avatarUrl" to avatarUrl.take(500),
                        "coverUrl" to coverUrl.take(500),
                        "accountVisibility" to cleanVis,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateOnlineStatus(online: Boolean): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        return try {
            db.collection("users").document(uid).update(
                mapOf(
                    "onlineStatus" to if (online) "online" else "offline",
                    "lastActiveAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$uid")
            Result.failure(e)
        }
    }

    suspend fun updatePrivatePreferences(
        notifyLikes: Boolean,
        notifyComments: Boolean,
        notifyFollows: Boolean,
        notifyMessages: Boolean,
        darkModeEnabled: Boolean
    ): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            path = "users/$uid/private/info"
            db.collection("users").document(uid).collection("private").document("info")
                .update(
                    mapOf(
                        "notifyLikes" to notifyLikes,
                        "notifyComments" to notifyComments,
                        "notifyFollows" to notifyFollows,
                        "notifyMessages" to notifyMessages,
                        "darkModeEnabled" to darkModeEnabled,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteCurrentAccount(username: String): Result<Unit> {
        var path = "users"
        return try {
            val user = auth.currentUser ?: throw IllegalStateException("No signed-in user.")
            val uid = user.uid
            path = "users/$uid"
            // Clean up user-owned records first
            val postsSnap = db.collection("posts").whereEqualTo("authorId", uid).get().await()
            val reelsSnap = db.collection("reels").whereEqualTo("authorId", uid).get().await()
            val bookmarksSnap = db.collection("bookmarks").whereEqualTo("userId", uid).get().await()

            val batch = db.batch()
            postsSnap.documents.forEach { batch.delete(it.reference) }
            reelsSnap.documents.forEach { batch.delete(it.reference) }
            bookmarksSnap.documents.forEach { batch.delete(it.reference) }
            if (username.isNotBlank()) {
                batch.delete(db.collection("usernames").document(username))
            }
            batch.delete(db.collection("users").document(uid).collection("private").document("info"))
            batch.delete(db.collection("users").document(uid))
            batch.commit().await()

            user.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    companion object {
        const val BOOTSTRAP_ADMIN_EMAIL = "tsahamed2014@gmail.com"
        private val E164_REGEX = Regex("^\\+[1-9][0-9]{6,14}$")

        fun sanitizeUsername(input: String): String {
            return input.trim().lowercase().replace(Regex("[^a-z0-9_]"), "")
        }

        fun normalizePhoneNumber(countryCode: String, rawNumber: String): String {
            val trimmedRaw = rawNumber.trim()
            if (trimmedRaw.startsWith("+")) {
                val allDigits = trimmedRaw.filter(Char::isDigit)
                return if (allDigits.isNotEmpty()) "+$allDigits" else ""
            }
            val ccDigits = countryCode.filter(Char::isDigit)
            var localDigits = trimmedRaw.filter(Char::isDigit)
            if (ccDigits.isEmpty() || localDigits.isEmpty()) return ""
            if (ccDigits == "880" && localDigits.startsWith("0") && localDigits.length == 11) {
                localDigits = localDigits.drop(1)
            }
            return "+$ccDigits$localDigits"
        }

        fun isValidE164PhoneNumber(phoneE164: String): Boolean {
            return E164_REGEX.matches(phoneE164)
        }
    }
}
