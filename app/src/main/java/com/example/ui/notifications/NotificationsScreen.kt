package com.example.ui.notifications

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.data.model.AppNotification
import com.example.data.model.UserPrivateInfo
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorBanner
import com.example.ui.components.LoadingSkeletonList
import com.example.ui.components.UserAvatar
import com.example.ui.components.formatRelativeTime
import com.example.ui.state.UiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationsScreen(
    notificationsState: UiState<List<AppNotification>>,
    privateInfo: UserPrivateInfo?,
    onMarkRead: (String) -> Unit,
    onMarkAllRead: () -> Unit,
    onSavePrefs: (Boolean, Boolean, Boolean, Boolean) -> Unit
) {
    var showPrefsDialog by remember { mutableStateOf(false) }
    var permissionMessage by remember { mutableStateOf<String?>(null) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        permissionMessage = if (granted) {
            "Push notifications enabled for this device."
        } else {
            "Notification permission denied. In-app activity alerts remain active."
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Activity & Notifications") },
                actions = {
                    IconButton(
                        onClick = onMarkAllRead,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(Icons.Filled.DoneAll, contentDescription = "Mark all read")
                    }
                    IconButton(
                        onClick = { showPrefsDialog = true },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(Icons.Filled.Settings, contentDescription = "Notification settings")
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
                    .widthIn(max = 680.dp),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    item {
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Filled.NotificationsActive, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Android Push Alerts", style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        permissionMessage ?: "Enable system notifications for replies, follows, and messages.",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                                TextButton(onClick = {
                                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }) {
                                    Text("Allow")
                                }
                            }
                        }
                    }
                }

                when (notificationsState) {
                    is UiState.Loading -> item { LoadingSkeletonList(3) }
                    is UiState.Error -> item { ErrorBanner(notificationsState.message) }
                    is UiState.Success -> {
                        val itemsList = notificationsState.data
                        if (itemsList.isEmpty()) {
                            item {
                                EmptyStateCard(
                                    icon = Icons.Filled.Notifications,
                                    title = "All caught up",
                                    subtitle = "Likes, comments, replies, follows, and platform announcements will appear here."
                                )
                            }
                        } else {
                            items(itemsList, key = { it.id }) { item ->
                                Card(
                                    shape = RoundedCornerShape(18.dp),
                                    colors = CardDefaults.cardColors(
                                        containerColor = if (item.readFlag) {
                                            MaterialTheme.colorScheme.surface
                                        } else {
                                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f)
                                        }
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { if (!item.readFlag) onMarkRead(item.id) }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        if (item.type == "announcement") {
                                            Surface(
                                                shape = CircleShape,
                                                color = MaterialTheme.colorScheme.tertiaryContainer,
                                                modifier = Modifier.size(42.dp)
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Icon(Icons.Filled.Campaign, contentDescription = "Announcement", tint = MaterialTheme.colorScheme.tertiary)
                                                }
                                            }
                                        } else {
                                            UserAvatar(
                                                avatarUrl = item.actorAvatarUrl,
                                                displayName = item.actorName,
                                                size = 42.dp
                                            )
                                        }
                                        Spacer(Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "${item.actorName} ${item.message}",
                                                style = MaterialTheme.typography.bodyMedium
                                            )
                                            Text(
                                                text = "${item.type.uppercase()} • ${formatRelativeTime(item.createdAt)}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        if (!item.readFlag) {
                                            Surface(
                                                shape = CircleShape,
                                                color = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(10.dp)
                                            ) {}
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

    if (showPrefsDialog) {
        var likes by remember(privateInfo) { mutableStateOf(privateInfo?.notifyLikes ?: true) }
        var comments by remember(privateInfo) { mutableStateOf(privateInfo?.notifyComments ?: true) }
        var follows by remember(privateInfo) { mutableStateOf(privateInfo?.notifyFollows ?: true) }
        var messages by remember(privateInfo) { mutableStateOf(privateInfo?.notifyMessages ?: true) }

        AlertDialog(
            onDismissRequest = { showPrefsDialog = false },
            title = { Text("Notification Settings") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    PrefSwitchRow("Likes & Reactions", likes) { likes = it }
                    PrefSwitchRow("Comments & Replies", comments) { comments = it }
                    PrefSwitchRow("New Followers", follows) { follows = it }
                    PrefSwitchRow("Direct Messages", messages) { messages = it }
                }
            },
            confirmButton = {
                Button(onClick = {
                    onSavePrefs(likes, comments, follows, messages)
                    showPrefsDialog = false
                }) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showPrefsDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun PrefSwitchRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
