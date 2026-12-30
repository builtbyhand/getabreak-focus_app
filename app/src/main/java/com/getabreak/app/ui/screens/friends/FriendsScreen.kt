package com.getabreak.app.ui.screens.friends

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.getabreak.app.scrollintelligence.mascot.PenguinRiveMascot
import com.getabreak.app.scrollintelligence.social.SocialSyncStatus
import com.getabreak.app.ui.widgets.SectionHeader
import com.getabreak.app.ui.widgets.SettingsGroup
import dev.olshevski.navigation.reimagined.hilt.hiltViewModel

/**
 * Optional social accountability screen (Phase 8).
 * Works completely offline-first; core tracking and blocking never depend on it.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun FriendsScreen(
    viewModel: FriendsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsState()
    val context = LocalContext.current

    var friendInput by remember { mutableStateOf("") }
    var showEditUsernameDialog by remember { mutableStateOf(false) }
    var blockTarget by remember { mutableStateOf<FriendCardUi?>(null) }
    var showBlockedSection by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Friends") },
                actions = {
                    IconButton(onClick = { viewModel.syncNow() }) {
                        Icon(Icons.Outlined.Sync, contentDescription = "Sync friends")
                    }
                }
            )
        }
    ) { paddingValues ->
        if (state.isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
            return@Scaffold
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues),
            contentPadding = PaddingValues(bottom = 28.dp, top = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Feedback / Error Banner
            if (state.errorMessage != null || state.feedbackMessage != null) {
                item {
                    val isError = state.errorMessage != null
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        shape = RoundedCornerShape(12.dp),
                        color = if (isError) {
                            MaterialTheme.colorScheme.errorContainer
                        } else {
                            MaterialTheme.colorScheme.secondaryContainer
                        }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = state.errorMessage ?: state.feedbackMessage.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = { viewModel.clearMessages() },
                                modifier = Modifier.size(24.dp)
                            ) {
                                Icon(Icons.Outlined.Close, contentDescription = "Dismiss", modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }

            // 1. Offline-First & Sync Status
            item {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = if (state.syncStatus == SocialSyncStatus.OFFLINE_LOCAL_ONLY) {
                                Icons.Outlined.CloudOff
                            } else {
                                Icons.Outlined.Sync
                            },
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (state.isRemoteSyncConfigured) "Synced" else "Offline-First Mode",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Showing cached local connections. Tracking and blocking always work offline.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // 2. Identity & Invite
            item {
                SectionHeader(title = "Your Profile & Invite")
                SettingsGroup {
                    ListItem(
                        headlineContent = { Text("@${state.identity.username}") },
                        supportingContent = { Text("Friend code: ${state.identity.friendCode}") },
                        trailingContent = {
                            Row {
                                IconButton(onClick = { showEditUsernameDialog = true }) {
                                    Icon(Icons.Outlined.Edit, contentDescription = "Edit username")
                                }
                                IconButton(
                                    onClick = {
                                        copyToClipboard(context, state.inviteToken)
                                    }
                                ) {
                                    Icon(Icons.Outlined.ContentCopy, contentDescription = "Copy invite")
                                }
                                IconButton(
                                    onClick = {
                                        shareInvite(context, state.identity.username, state.inviteToken)
                                    }
                                ) {
                                    Icon(Icons.Outlined.Share, contentDescription = "Share invite")
                                }
                            }
                        }
                    )
                }
            }

            // 3. Opt-In Privacy Controls
            item {
                SectionHeader(title = "What You Share (Opt-In)")
                SettingsGroup {
                    PrivacySwitchRow(
                        title = "Daily goal completion",
                        checked = state.sharingPrefs.shareDailyGoalStatus,
                        onCheckedChange = { viewModel.setShareDailyGoal(it) }
                    )
                    PrivacySwitchRow(
                        title = "Current streak",
                        checked = state.sharingPrefs.shareCurrentStreak,
                        onCheckedChange = { viewModel.setShareCurrentStreak(it) }
                    )
                    PrivacySwitchRow(
                        title = "Weekly consistency %",
                        checked = state.sharingPrefs.shareWeeklyConsistency,
                        onCheckedChange = { viewModel.setShareWeeklyConsistency(it) }
                    )
                    PrivacySwitchRow(
                        title = "Unlocked achievements",
                        checked = state.sharingPrefs.shareAchievements,
                        onCheckedChange = { viewModel.setShareAchievements(it) }
                    )
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                        Text(
                            text = "Exact app usage, Reel logs, schedules, and notification settings are never shared.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        TextButton(onClick = { viewModel.revokeAllSharing() }) {
                            Text("Revoke all sharing")
                        }
                    }
                }
            }

            // 4. Add Friend
            item {
                SectionHeader(title = "Add Friend")
                SettingsGroup {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = friendInput,
                            onValueChange = { friendInput = it },
                            label = { Text("Username, friend code, or invite token") },
                            placeholder = { Text("e.g. alex_focus or PIP-ABCD-1234") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            onClick = {
                                if (friendInput.isNotBlank()) {
                                    viewModel.sendFriendRequest(friendInput)
                                    friendInput = ""
                                }
                            },
                            enabled = friendInput.isNotBlank()
                        ) {
                            Icon(Icons.Outlined.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.size(8.dp))
                            Text("Send / Import Request")
                        }
                    }
                }
            }

            // 5. Pending Requests
            if (state.incomingRequests.isNotEmpty() || state.outgoingRequests.isNotEmpty()) {
                item {
                    SectionHeader(title = "Pending Requests")
                    SettingsGroup {
                        state.incomingRequests.forEach { req ->
                            ListItem(
                                headlineContent = { Text("@${req.username}") },
                                supportingContent = { Text("Incoming request • ${req.friendCode}") },
                                trailingContent = {
                                    Row {
                                        IconButton(onClick = { viewModel.acceptRequest(req.userId) }) {
                                            Icon(Icons.Outlined.Check, contentDescription = "Accept")
                                        }
                                        IconButton(onClick = { viewModel.rejectRequest(req.userId) }) {
                                            Icon(Icons.Outlined.Close, contentDescription = "Decline")
                                        }
                                    }
                                }
                            )
                        }
                        state.outgoingRequests.forEach { req ->
                            ListItem(
                                headlineContent = { Text("@${req.username}") },
                                supportingContent = { Text("Pending outgoing • ${req.friendCode}") },
                                trailingContent = {
                                    IconButton(onClick = { viewModel.removeFriend(req.userId) }) {
                                        Icon(Icons.Outlined.Close, contentDescription = "Cancel request")
                                    }
                                }
                            )
                        }
                    }
                }
            }

            // 6. Friends List
            item {
                SectionHeader(title = "Friends (${state.acceptedFriends.size})")
                SettingsGroup {
                    if (state.acceptedFriends.isEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            PenguinRiveMascot(state = state.mascotState, size = 56.dp)
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "No accountability friends yet",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Medium
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Share your invite token above or add a friend by username/code to support each other's goals.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    } else {
                        state.acceptedFriends.forEachIndexed { idx, card ->
                            val conn = card.connection
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(
                                            text = "@${conn.username}",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = conn.friendCode,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Row {
                                        IconButton(onClick = { viewModel.sendEncouragement(conn.userId) }) {
                                            Icon(Icons.Outlined.FavoriteBorder, contentDescription = "Encourage")
                                        }
                                        IconButton(onClick = { blockTarget = card }) {
                                            Icon(Icons.Outlined.Block, contentDescription = "Block or report")
                                        }
                                        IconButton(onClick = { viewModel.removeFriend(conn.userId) }) {
                                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "Remove friend")
                                        }
                                    }
                                }
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    conn.sharedDailyGoalCompleted?.let { done ->
                                        FilterChip(
                                            selected = done,
                                            onClick = {},
                                            label = { Text(if (done) "Goal done today" else "In progress") }
                                        )
                                    }
                                    conn.sharedCurrentStreak?.let { streak ->
                                        FilterChip(
                                            selected = false,
                                            onClick = {},
                                            label = { Text("${streak}d streak") }
                                        )
                                    }
                                    conn.sharedWeeklyConsistency?.let { pct ->
                                        FilterChip(
                                            selected = false,
                                            onClick = {},
                                            label = { Text("$pct% weekly") }
                                        )
                                    }
                                }
                                if (card.sharedAchievements.isNotEmpty()) {
                                    Text(
                                        text = "Achievements: ${card.sharedAchievements.joinToString(", ")}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            if (idx < state.acceptedFriends.lastIndex) {
                                HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                            }
                        }
                    }
                }
            }

            // 7. Voluntary Accountability Challenges
            item {
                SectionHeader(title = "Weekly Accountability Challenges")
                SettingsGroup {
                    state.challenges.forEachIndexed { idx, challenge ->
                        val completedThisWeek = state.mySummary.weeklyCompletedDays
                        ListItem(
                            headlineContent = { Text(challenge.title) },
                            supportingContent = {
                                Text("${challenge.description} ($completedThisWeek / ${challenge.targetDays} days)")
                            },
                            trailingContent = {
                                OutlinedButton(onClick = { viewModel.toggleChallenge(challenge.challengeId) }) {
                                    Text(if (challenge.isJoined) "Leave" else "Join")
                                }
                            }
                        )
                        if (idx < state.challenges.lastIndex) {
                            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                        }
                    }
                }
            }

            // 8. Blocked Users
            if (state.blockedUsers.isNotEmpty()) {
                item {
                    SectionHeader(title = "Safety")
                    SettingsGroup {
                        ListItem(
                            headlineContent = { Text("Blocked users (${state.blockedUsers.size})") },
                            modifier = Modifier.clickable { showBlockedSection = !showBlockedSection }
                        )
                        if (showBlockedSection) {
                            state.blockedUsers.forEach { blocked ->
                                ListItem(
                                    headlineContent = { Text("@${blocked.username}") },
                                    supportingContent = {
                                        Text(blocked.reportReason?.let { "Reported: $it" } ?: "Blocked")
                                    },
                                    trailingContent = {
                                        TextButton(onClick = { viewModel.unblockUser(blocked.userId) }) {
                                            Text("Unblock")
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showEditUsernameDialog) {
        var text by remember { mutableStateOf(state.identity.username) }
        AlertDialog(
            onDismissRequest = { showEditUsernameDialog = false },
            title = { Text("Edit Username") },
            text = {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("Username (3–20 lowercase chars)") },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.updateUsername(text)
                        showEditUsernameDialog = false
                    }
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showEditUsernameDialog = false }) { Text("Cancel") }
            }
        )
    }

    blockTarget?.let { target ->
        var reason by remember { mutableStateOf("Unwanted contact") }
        AlertDialog(
            onDismissRequest = { blockTarget = null },
            title = { Text("Block & Report @${target.connection.username}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Blocking revokes shared progress and prevents future friend requests.")
                    OutlinedTextField(
                        value = reason,
                        onValueChange = { reason = it },
                        label = { Text("Reason (optional)") },
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.blockAndReport(target.connection.userId, reason)
                        blockTarget = null
                    }
                ) { Text("Block & Report") }
            },
            dismissButton = {
                TextButton(onClick = { blockTarget = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun PrivacySwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    ListItem(
        headlineContent = { Text(title) },
        trailingContent = {
            Switch(checked = checked, onCheckedChange = onCheckedChange)
        }
    )
}

private fun copyToClipboard(context: Context, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    cm?.setPrimaryClip(ClipData.newPlainText("GetABreak Invite", text))
}

private fun shareInvite(context: Context, username: String, inviteToken: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(
            Intent.EXTRA_TEXT,
            "Join me for mindful scrolling accountability on GetABreak (@$username).\nInvite token:\n$inviteToken"
        )
    }
    context.startActivity(Intent.createChooser(intent, "Share GetABreak Invite"))
}
