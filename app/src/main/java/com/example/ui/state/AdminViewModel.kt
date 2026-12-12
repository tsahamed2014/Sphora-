package com.example.ui.state

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firebase.unwrapFirestoreErrorMessage
import com.example.data.model.AdminAuditLog
import com.example.data.model.AdminUser
import com.example.data.model.Comment
import com.example.data.model.PlatformSettings
import com.example.data.model.Post
import com.example.data.model.Reel
import com.example.data.model.Report
import com.example.data.model.UserProfile
import com.example.data.repository.AdminRepository
import com.example.data.repository.ReleaseAssetKind
import com.example.data.repository.SocialRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException

class AdminViewModel(
    private val currentUserId: String,
    private val adminRepository: AdminRepository,
    socialRepository: SocialRepository
) : ViewModel() {

    private fun <T> Flow<T>.toAdminState(fallback: String): StateFlow<UiState<T>> =
        map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val msg = unwrapFirestoreErrorMessage(error, fallback)
                if (error is CancellationException && msg == error.message) {
                    val hasFirestore = generateSequence<Throwable>(error) { it.cause }
                        .any { it is com.google.firebase.firestore.FirebaseFirestoreException }
                    if (!hasFirestore) throw error
                }
                emit(UiState.Error(msg))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val usersState: StateFlow<UiState<List<UserProfile>>> =
        adminRepository.observeAllUsers().toAdminState("Admin permission required to list users")

    val postsState: StateFlow<UiState<List<Post>>> =
        adminRepository.observeAllPosts().toAdminState("Failed to load posts")

    val reelsState: StateFlow<UiState<List<Reel>>> =
        adminRepository.observeAllReels().toAdminState("Failed to load reels")

    val commentsState: StateFlow<UiState<List<Comment>>> =
        adminRepository.observeAllComments().toAdminState("Failed to load comments")

    val reportsState: StateFlow<UiState<List<Report>>> =
        adminRepository.observeAllReports().toAdminState("Failed to load reports")

    val logsState: StateFlow<UiState<List<AdminAuditLog>>> =
        adminRepository.observeAuditLogs().toAdminState("Failed to load audit logs")

    val adminsState: StateFlow<UiState<List<AdminUser>>> =
        adminRepository.observeAdmins().toAdminState("Failed to load admin roles")

    val settingsState: StateFlow<PlatformSettings> =
        socialRepository.observeGlobalSettings()
            .catch { emit(PlatformSettings()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), PlatformSettings())

    private val _adminMessage = MutableStateFlow<String?>(null)
    val adminMessage: StateFlow<String?> = _adminMessage.asStateFlow()

    fun clearMessage() {
        _adminMessage.value = null
    }

    fun setUserStatus(uid: String, status: String) {
        viewModelScope.launch {
            adminRepository.setUserStatus(uid, status)
                .onSuccess { _adminMessage.value = "Account status set to $status" }
                .onFailure { _adminMessage.value = it.localizedMessage ?: "Failed to update user" }
        }
    }

    fun setUserVerified(uid: String, verified: Boolean) {
        viewModelScope.launch {
            adminRepository.setUserVerified(uid, verified)
                .onSuccess { _adminMessage.value = if (verified) "Verified badge granted" else "Verified badge removed" }
                .onFailure { _adminMessage.value = it.localizedMessage ?: "Failed to update verification" }
        }
    }

    fun grantModeratorRole(uid: String, emailOrUsername: String) {
        viewModelScope.launch {
            adminRepository.grantModeratorRole(uid, emailOrUsername, "moderator")
                .onSuccess { _adminMessage.value = "Moderator role granted" }
                .onFailure { _adminMessage.value = it.localizedMessage ?: "Failed to grant moderator role" }
        }
    }

    fun revokeModeratorRole(uid: String) {
        viewModelScope.launch {
            adminRepository.revokeModeratorRole(uid)
                .onSuccess { _adminMessage.value = "Admin role revoked" }
                .onFailure { _adminMessage.value = it.localizedMessage ?: "Failed to revoke role" }
        }
    }

    fun moderateContent(collection: String, docId: String, status: String) {
        viewModelScope.launch {
            adminRepository.moderateContent(collection, docId, status)
                .onSuccess { _adminMessage.value = "Content marked as $status" }
                .onFailure { _adminMessage.value = it.localizedMessage ?: "Moderation failed" }
        }
    }

    fun deleteContent(collection: String, docId: String) {
        viewModelScope.launch {
            adminRepository.deleteContentPermanently(collection, docId)
                .onSuccess { _adminMessage.value = "Content permanently removed" }
                .onFailure { _adminMessage.value = it.localizedMessage ?: "Delete failed" }
        }
    }

    fun resolveReport(reportId: String, status: String, note: String) {
        viewModelScope.launch {
            adminRepository.resolveReport(reportId, status, note)
                .onSuccess { _adminMessage.value = "Report marked $status" }
                .onFailure { _adminMessage.value = it.localizedMessage ?: "Failed to resolve report" }
        }
    }

    fun saveSettings(settings: PlatformSettings) {
        viewModelScope.launch {
            adminRepository.savePlatformSettings(settings)
                .onSuccess { _adminMessage.value = "Platform settings saved" }
                .onFailure { _adminMessage.value = it.localizedMessage ?: "Failed to save settings" }
        }
    }

    fun broadcastAnnouncement(message: String) {
        val users = (usersState.value as? UiState.Success)?.data ?: emptyList()
        val targetUids = users.map { it.userId }.ifEmpty { listOf(currentUserId) }
        viewModelScope.launch {
            adminRepository.broadcastAnnouncement(message, targetUids)
                .onSuccess { _adminMessage.value = "Announcement sent to ${targetUids.size} users" }
                .onFailure { _adminMessage.value = it.localizedMessage ?: "Announcement failed" }
        }
    }

    fun exportReleaseAsset(
        context: Context,
        kind: ReleaseAssetKind,
        onReady: (Uri, ReleaseAssetKind) -> Unit
    ) {
        viewModelScope.launch {
            adminRepository.exportReleaseAsset(context, kind)
                .onSuccess { uri -> onReady(uri, kind) }
                .onFailure { _adminMessage.value = it.localizedMessage ?: "Export failed" }
        }
    }
}
