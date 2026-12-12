package com.example.ui.admin

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.data.firebase.MediaHelper
import com.example.data.model.AdminAuditLog
import com.example.data.model.AdminUser
import com.example.data.model.Comment
import com.example.data.model.PlatformSettings
import com.example.data.model.Post
import com.example.data.model.Reel
import com.example.data.model.Report
import com.example.data.model.UserProfile
import com.example.data.repository.ReleaseAssetKind
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorBanner
import com.example.ui.components.LoadingSkeletonList
import com.example.ui.components.formatRelativeTime
import com.example.ui.state.AdminViewModel
import com.example.ui.state.UiState
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminScreen(
    isAuthorizedAdmin: Boolean,
    adminViewModel: AdminViewModel,
    onBack: () -> Unit,
    onSignOut: () -> Unit = {}
) {
    BackHandler(onBack = onBack)

    if (!isAuthorizedAdmin) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("/admin") },
                    navigationIcon = {
                        IconButton(onClick = onBack, modifier = Modifier.minimumInteractiveComponentSize()) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                    }
                )
            }
        ) { padding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center
            ) {
                EmptyStateCard(
                    icon = Icons.Filled.Shield,
                    title = "Administrator Access Required",
                    subtitle = "Access to /admin requires a server-verified administrator record in Firestore.",
                    actionLabel = "Switch Account",
                    onAction = onSignOut
                )
            }
        }
        return
    }

    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    val usersState by adminViewModel.usersState.collectAsStateWithLifecycle()
    val adminsState by adminViewModel.adminsState.collectAsStateWithLifecycle()
    val postsState by adminViewModel.postsState.collectAsStateWithLifecycle()
    val reelsState by adminViewModel.reelsState.collectAsStateWithLifecycle()
    val commentsState by adminViewModel.commentsState.collectAsStateWithLifecycle()
    val reportsState by adminViewModel.reportsState.collectAsStateWithLifecycle()
    val logsState by adminViewModel.logsState.collectAsStateWithLifecycle()
    val settings by adminViewModel.settingsState.collectAsStateWithLifecycle()
    val adminMsg by adminViewModel.adminMessage.collectAsStateWithLifecycle()

    LaunchedEffect(adminMsg) {
        if (!adminMsg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(adminMsg!!)
            adminViewModel.clearMessage()
        }
    }

    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf(
        "Overview" to Icons.Filled.Analytics,
        "Users" to Icons.Filled.Group,
        "Moderation" to Icons.Filled.Gavel,
        "Settings" to Icons.Filled.Settings,
        "Audit Logs" to Icons.Filled.History,
        "Download Center" to Icons.Filled.Download
    )

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Admin Control Center", style = MaterialTheme.typography.titleLarge)
                        Text("/admin • Role-verified", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.minimumInteractiveComponentSize()) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Exit Admin")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            ScrollableTabRow(selectedTabIndex = selectedTab, edgePadding = 12.dp) {
                tabs.forEachIndexed { idx, (label, icon) ->
                    Tab(
                        selected = selectedTab == idx,
                        onClick = { selectedTab = idx },
                        text = { Text(label) },
                        icon = { Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp)) }
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 820.dp)
            ) {
                when (selectedTab) {
                    0 -> AdminOverviewTab(usersState, postsState, reelsState, reportsState)
                    1 -> AdminUsersTab(usersState, adminsState, adminViewModel)
                    2 -> AdminModerationTab(postsState, reelsState, commentsState, reportsState, adminViewModel)
                    3 -> AdminSettingsTab(settings, adminViewModel)
                    4 -> AdminAuditLogsTab(logsState)
                    else -> AdminDownloadCenterTab(
                        settings = settings,
                        onExportAsset = { kind ->
                            adminViewModel.exportReleaseAsset(context, kind) { uri, exported ->
                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = exported.mimeType
                                    putExtra(Intent.EXTRA_STREAM, uri)
                                    putExtra(Intent.EXTRA_SUBJECT, exported.title)
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                context.startActivity(Intent.createChooser(shareIntent, "Export ${exported.fileName}"))
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun AdminOverviewTab(
    usersState: UiState<List<UserProfile>>,
    postsState: UiState<List<Post>>,
    reelsState: UiState<List<Reel>>,
    reportsState: UiState<List<Report>>
) {
    val context = LocalContext.current
    val users = (usersState as? UiState.Success)?.data ?: emptyList()
    val posts = (postsState as? UiState.Success)?.data ?: emptyList()
    val reels = (reelsState as? UiState.Success)?.data ?: emptyList()
    val reports = (reportsState as? UiState.Success)?.data ?: emptyList()

    val activeUsers = users.count { it.accountStatus == "active" }
    val onlineUsers = users.count { it.onlineStatus == "online" }
    val totalLikes = posts.sumOf { it.likesCount } + reels.sumOf { it.likesCount }
    val totalComments = posts.sumOf { it.commentsCount } + reels.sumOf { it.commentsCount }
    val pendingReports = reports.count { it.status == "pending" }
    val cacheMb = remember { String.format(Locale.US, "%.2f MB", MediaHelper.getMediaCacheSizeMb(context)) }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricTile(Modifier.weight(1f), "Registered Users", "${users.size}", "$activeUsers active")
                MetricTile(Modifier.weight(1f), "Online Now", "$onlineUsers", "Live presence")
            }
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricTile(Modifier.weight(1f), "Posts & Reels", "${posts.size + reels.size}", "${posts.size} posts • ${reels.size} reels")
                MetricTile(Modifier.weight(1f), "Engagement", "${totalLikes + totalComments}", "$totalLikes reactions • $totalComments comments")
            }
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricTile(Modifier.weight(1f), "Pending Reports", "$pendingReports", "${reports.size} total")
                MetricTile(Modifier.weight(1f), "DB & Media Health", "Healthy", "Cache: $cacheMb")
            }
        }

        item {
            Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Platform Content & Engagement Chart", style = MaterialTheme.typography.titleMedium)
                    val chartValues = listOf(
                        "Users" to users.size.toFloat(),
                        "Posts" to posts.size.toFloat(),
                        "Reels" to reels.size.toFloat(),
                        "Likes" to totalLikes.toFloat(),
                        "Comments" to totalComments.toFloat(),
                        "Reports" to reports.size.toFloat()
                    )
                    val maxVal = (chartValues.maxOfOrNull { it.second } ?: 1f).coerceAtLeast(1f)
                    val barPrimary = MaterialTheme.colorScheme.primary
                    val barSecondary = MaterialTheme.colorScheme.secondary

                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(150.dp)
                    ) {
                        val slotW = size.width / chartValues.size
                        val barW = slotW * 0.55f
                        chartValues.forEachIndexed { idx, (_, value) ->
                            val barH = ((value / maxVal) * (size.height - 12f)).coerceAtLeast(8f)
                            val x = idx * slotW + (slotW - barW) / 2f
                            drawRoundRect(
                                color = if (idx % 2 == 0) barPrimary else barSecondary,
                                topLeft = Offset(x, size.height - barH),
                                size = Size(barW, barH),
                                cornerRadius = CornerRadius(10f, 10f)
                            )
                        }
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
                        chartValues.forEach { (label, valFloat) ->
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("${valFloat.toInt()}", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricTile(modifier: Modifier, title: String, value: String, subtitle: String) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
        }
    }
}

@Composable
private fun AdminUsersTab(
    usersState: UiState<List<UserProfile>>,
    adminsState: UiState<List<AdminUser>>,
    adminViewModel: AdminViewModel
) {
    var filterQuery by remember { mutableStateOf("") }
    val adminsByUid = remember(adminsState) {
        ((adminsState as? UiState.Success)?.data ?: emptyList()).associateBy { it.userId }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        OutlinedTextField(
            value = filterQuery,
            onValueChange = { filterQuery = it },
            label = { Text("Filter users by name or @username") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        )

        when (usersState) {
            is UiState.Loading -> LoadingSkeletonList(3)
            is UiState.Error -> ErrorBanner(usersState.message)
            is UiState.Success -> {
                val filtered = usersState.data.filter {
                    filterQuery.isBlank() ||
                        it.displayName.contains(filterQuery, ignoreCase = true) ||
                        it.username.contains(filterQuery, ignoreCase = true)
                }
                LazyColumn(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filtered, key = { it.userId }) { user ->
                        val adminRecord = adminsByUid[user.userId]
                        Card(shape = RoundedCornerShape(18.dp)) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(user.displayName, style = MaterialTheme.typography.titleSmall)
                                            if (user.verifiedBadge) {
                                                Spacer(Modifier.width(4.dp))
                                                Icon(Icons.Filled.Verified, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(16.dp))
                                            }
                                            if (adminRecord != null) {
                                                Spacer(Modifier.width(6.dp))
                                                Surface(
                                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                                    shape = RoundedCornerShape(6.dp)
                                                ) {
                                                    Text(
                                                        text = adminRecord.role.uppercase(),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                        }
                                        Text("@${user.username} • Status: ${user.accountStatus}", style = MaterialTheme.typography.bodySmall)
                                    }
                                    OutlinedButton(onClick = { adminViewModel.setUserVerified(user.userId, !user.verifiedBadge) }) {
                                        Text(if (user.verifiedBadge) "Unverify" else "Verify")
                                    }
                                }
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (user.accountStatus != "active") {
                                        Button(onClick = { adminViewModel.setUserStatus(user.userId, "active") }) {
                                            Text("Restore")
                                        }
                                    }
                                    if (user.accountStatus != "suspended") {
                                        OutlinedButton(onClick = { adminViewModel.setUserStatus(user.userId, "suspended") }) {
                                            Text("Suspend")
                                        }
                                    }
                                    if (user.accountStatus != "banned") {
                                        Button(
                                            onClick = { adminViewModel.setUserStatus(user.userId, "banned") },
                                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                                        ) {
                                            Text("Ban")
                                        }
                                    }
                                    if (adminRecord == null) {
                                        OutlinedButton(onClick = {
                                            adminViewModel.grantModeratorRole(user.userId, "${user.username}@socialsphere.app")
                                        }) {
                                            Text("Grant Mod")
                                        }
                                    } else {
                                        OutlinedButton(onClick = { adminViewModel.revokeModeratorRole(user.userId) }) {
                                            Text("Revoke Mod")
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
}

@Composable
private fun AdminModerationTab(
    postsState: UiState<List<Post>>,
    reelsState: UiState<List<Reel>>,
    commentsState: UiState<List<Comment>>,
    reportsState: UiState<List<Report>>,
    adminViewModel: AdminViewModel
) {
    var section by remember { mutableIntStateOf(0) }
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf("Reports", "Posts", "Reels", "Comments").forEachIndexed { idx, label ->
                FilterChip(selected = section == idx, onClick = { section = idx }, label = { Text(label) })
            }
        }

        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            when (section) {
                0 -> {
                    val reports = (reportsState as? UiState.Success)?.data ?: emptyList()
                    if (reports.isEmpty()) {
                        item { EmptyStateCard(Icons.Filled.CheckCircle, "Zero reports", "No reports in the moderation queue.") }
                    } else {
                        items(reports, key = { it.id }) { report ->
                            Card(shape = RoundedCornerShape(16.dp)) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text("${report.targetType.uppercase()} • ${report.reason}", style = MaterialTheme.typography.titleSmall)
                                    Text("Target ID: ${report.targetId} • Status: ${report.status}", style = MaterialTheme.typography.bodySmall)
                                    if (report.details.isNotBlank()) Text(report.details, style = MaterialTheme.typography.bodyMedium)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(onClick = { adminViewModel.resolveReport(report.id, "resolved", "Action taken by admin") }) {
                                            Text("Resolve")
                                        }
                                        OutlinedButton(onClick = { adminViewModel.resolveReport(report.id, "dismissed", "No violation found") }) {
                                            Text("Dismiss")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                1 -> {
                    val posts = (postsState as? UiState.Success)?.data ?: emptyList()
                    items(posts, key = { it.id }) { post ->
                        ModerationItemCard(
                            title = "@${post.authorUsername} • ${post.moderationStatus}",
                            body = post.caption.ifBlank { "[Media post]" },
                            onToggleHide = {
                                val next = if (post.moderationStatus == "active") "removed" else "active"
                                adminViewModel.moderateContent("posts", post.id, next)
                            },
                            isHidden = post.moderationStatus != "active",
                            onDelete = { adminViewModel.deleteContent("posts", post.id) }
                        )
                    }
                }
                2 -> {
                    val reels = (reelsState as? UiState.Success)?.data ?: emptyList()
                    items(reels, key = { it.id }) { reel ->
                        ModerationItemCard(
                            title = "@${reel.authorUsername} • ${reel.moderationStatus}",
                            body = reel.caption.ifBlank { "[Reel video]" },
                            onToggleHide = {
                                val next = if (reel.moderationStatus == "active") "removed" else "active"
                                adminViewModel.moderateContent("reels", reel.id, next)
                            },
                            isHidden = reel.moderationStatus != "active",
                            onDelete = { adminViewModel.deleteContent("reels", reel.id) }
                        )
                    }
                }
                else -> {
                    val comments = (commentsState as? UiState.Success)?.data ?: emptyList()
                    items(comments, key = { it.id }) { comment ->
                        ModerationItemCard(
                            title = "@${comment.authorUsername} • ${comment.moderationStatus}",
                            body = comment.text,
                            onToggleHide = {
                                val next = if (comment.moderationStatus == "active") "removed" else "active"
                                adminViewModel.moderateContent("comments", comment.id, next)
                            },
                            isHidden = comment.moderationStatus != "active",
                            onDelete = { adminViewModel.deleteContent("comments", comment.id) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ModerationItemCard(
    title: String,
    body: String,
    isHidden: Boolean,
    onToggleHide: () -> Unit,
    onDelete: () -> Unit
) {
    Card(shape = RoundedCornerShape(16.dp)) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.labelLarge)
            Text(body, style = MaterialTheme.typography.bodyMedium, maxLines = 3)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onToggleHide) {
                    Text(if (isHidden) "Restore" else "Remove")
                }
                IconButton(onClick = onDelete, modifier = Modifier.minimumInteractiveComponentSize()) {
                    Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete permanently", tint = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

@Composable
private fun AdminSettingsTab(settings: PlatformSettings, adminViewModel: AdminViewModel) {
    var appName by remember(settings) { mutableStateOf(settings.appName) }
    var maintenance by remember(settings) { mutableStateOf(settings.maintenanceMode) }
    var allowReg by remember(settings) { mutableStateOf(settings.allowRegistrations) }
    var maxMb by remember(settings) { mutableStateOf(settings.maxUploadMb.toString()) }
    var categoriesCsv by remember(settings) { mutableStateOf(settings.categories.joinToString(", ")) }
    var hashtagsCsv by remember(settings) { mutableStateOf(settings.trendingHashtags.joinToString(", ")) }
    var announcement by remember { mutableStateOf("") }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(shape = RoundedCornerShape(20.dp)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Platform Configuration", style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(value = appName, onValueChange = { appName = it.take(40) }, label = { Text("App Display Name") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = maxMb, onValueChange = { maxMb = it.filter(Char::isDigit).take(3) }, label = { Text("Max Media Upload (MB)") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = categoriesCsv, onValueChange = { categoriesCsv = it }, label = { Text("Categories (comma separated)") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = hashtagsCsv, onValueChange = { hashtagsCsv = it }, label = { Text("Trending Hashtags (comma separated)") }, modifier = Modifier.fillMaxWidth())
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Maintenance Mode")
                        Switch(checked = maintenance, onCheckedChange = { maintenance = it })
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Allow New Registrations")
                        Switch(checked = allowReg, onCheckedChange = { allowReg = it })
                    }
                    Button(
                        onClick = {
                            adminViewModel.saveSettings(
                                settings.copy(
                                    appName = appName.ifBlank { "Sphora" },
                                    maintenanceMode = maintenance,
                                    allowRegistrations = allowReg,
                                    maxUploadMb = (maxMb.toLongOrNull() ?: 50L).coerceIn(1L, 500L),
                                    categories = categoriesCsv.split(",").map { it.trim() }.filter { it.isNotBlank() }.take(30),
                                    trendingHashtags = hashtagsCsv.split(",").map { it.trim().removePrefix("#") }.filter { it.isNotBlank() }.take(30)
                                )
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Save Settings")
                    }
                }
            }
        }

        item {
            Card(shape = RoundedCornerShape(20.dp)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Campaign, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Text("Broadcast Announcement", style = MaterialTheme.typography.titleMedium)
                    }
                    OutlinedTextField(
                        value = announcement,
                        onValueChange = { announcement = it.take(400) },
                        label = { Text("Announcement to all registered users") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            if (announcement.isNotBlank()) {
                                adminViewModel.broadcastAnnouncement(announcement)
                                announcement = ""
                            }
                        },
                        enabled = announcement.isNotBlank(),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Send Broadcast")
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminAuditLogsTab(logsState: UiState<List<AdminAuditLog>>) {
    when (logsState) {
        is UiState.Loading -> LoadingSkeletonList(3)
        is UiState.Error -> ErrorBanner(logsState.message)
        is UiState.Success -> {
            val logs = logsState.data
            if (logs.isEmpty()) {
                EmptyStateCard(Icons.Filled.History, "No audit events yet", "Admin actions are automatically recorded in an immutable audit trail.")
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(logs, key = { it.id }) { log ->
                        Card(shape = RoundedCornerShape(14.dp)) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(log.action, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                                    Text(formatRelativeTime(log.createdAt), style = MaterialTheme.typography.labelSmall)
                                }
                                Text("${log.targetType}/${log.targetId}", style = MaterialTheme.typography.labelSmall)
                                Text(log.details, style = MaterialTheme.typography.bodySmall)
                                Text("By ${log.adminEmail}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminDownloadCenterTab(
    settings: PlatformSettings,
    onExportAsset: (ReleaseAssetKind) -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Build, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Text("Download & Release Center", style = MaterialTheme.typography.titleLarge)
                    }
                    Text(
                        "Application ID: ${BuildConfig.APPLICATION_ID}\nVersion: ${BuildConfig.VERSION_NAME} (Code ${BuildConfig.VERSION_CODE}) • Target SDK 36",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Image(
                        painter = painterResource(id = R.drawable.img_feature_graphic),
                        contentDescription = "Play Store Feature Graphic",
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(150.dp)
                            .clip(RoundedCornerShape(16.dp)),
                        contentScale = ContentScale.Crop
                    )
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Release Build Commands:\n• Signed AAB: ./gradlew :app:bundleRelease\n  -> app/build/outputs/bundle/release/app-release.aab\n• Signed APK: ./gradlew :app:assembleRelease\nSet KEYSTORE_PATH, STORE_PASSWORD, and KEY_PASSWORD in CI/Secrets.",
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }
        }

        items(ReleaseAssetKind.entries) { asset ->
            Card(shape = RoundedCornerShape(18.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(asset.title, style = MaterialTheme.typography.titleSmall)
                            Spacer(Modifier.width(8.dp))
                            Surface(
                                color = Color(0xFF10B981).copy(alpha = 0.16f),
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    asset.statusBadge,
                                    color = Color(0xFF10B981),
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Text(asset.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(asset.fileName, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                    }
                    Spacer(Modifier.width(10.dp))
                    Button(
                        onClick = { onExportAsset(asset) },
                        modifier = Modifier.testTag("export_${asset.name.lowercase()}")
                    ) {
                        Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Export")
                    }
                }
            }
        }
    }
}
