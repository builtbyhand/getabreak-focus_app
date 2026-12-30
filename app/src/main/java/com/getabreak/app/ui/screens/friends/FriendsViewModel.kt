package com.getabreak.app.ui.screens.friends

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.getabreak.app.data.AccountabilityChallenge
import com.getabreak.app.data.DailyGoal
import com.getabreak.app.data.DailyReelTotal
import com.getabreak.app.data.FriendConnection
import com.getabreak.app.data.repository.ScrollIntelligenceRepository
import com.getabreak.app.scrollintelligence.ScrollIntelligenceConfig
import com.getabreak.app.scrollintelligence.ScrollIntelligenceSettings
import com.getabreak.app.scrollintelligence.habits.HabitProgressCalculator
import com.getabreak.app.scrollintelligence.habits.HabitProgressSummary
import com.getabreak.app.scrollintelligence.mascot.PenguinMascotController
import com.getabreak.app.scrollintelligence.mascot.PenguinMascotState
import com.getabreak.app.scrollintelligence.social.FriendStatus
import com.getabreak.app.scrollintelligence.social.SharedWellbeingSnapshot
import com.getabreak.app.scrollintelligence.social.SocialActionResult
import com.getabreak.app.scrollintelligence.social.SocialIdentity
import com.getabreak.app.scrollintelligence.social.SocialPrivacyFilter
import com.getabreak.app.scrollintelligence.social.SocialRepository
import com.getabreak.app.scrollintelligence.social.SocialSettings
import com.getabreak.app.scrollintelligence.social.SocialSharingPreferences
import com.getabreak.app.scrollintelligence.social.SocialSyncStatus
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import org.json.JSONArray
import java.time.LocalDate
import javax.inject.Inject

data class FriendCardUi(
    val connection: FriendConnection,
    val sharedAchievements: List<String>
)

data class FriendsUiState(
    val isLoading: Boolean = true,
    val identity: SocialIdentity = SocialSettings.ensureIdentity(),
    val sharingPrefs: SocialSharingPreferences = SocialSettings.sharingSnapshot(),
    val inviteToken: String = "",
    val syncStatus: SocialSyncStatus = SocialSyncStatus.OFFLINE_LOCAL_ONLY,
    val isRemoteSyncConfigured: Boolean = false,
    val acceptedFriends: List<FriendCardUi> = emptyList(),
    val incomingRequests: List<FriendConnection> = emptyList(),
    val outgoingRequests: List<FriendConnection> = emptyList(),
    val blockedUsers: List<FriendConnection> = emptyList(),
    val challenges: List<AccountabilityChallenge> = emptyList(),
    val mySummary: HabitProgressSummary = HabitProgressSummary(),
    val mascotState: PenguinMascotState = PenguinMascotState(),
    val feedbackMessage: String? = null,
    val errorMessage: String? = null
)

@HiltViewModel
class FriendsViewModel @Inject constructor(
    private val application: Application,
    private val socialRepository: SocialRepository,
    private val scrollRepository: ScrollIntelligenceRepository
) : AndroidViewModel(application) {

    private val syncStatusFlow = MutableStateFlow(
        if (socialRepository.isRemoteSyncConfigured) SocialSyncStatus.SYNCED else SocialSyncStatus.OFFLINE_LOCAL_ONLY
    )
    private val feedbackFlow = MutableStateFlow<String?>(null)
    private val errorFlow = MutableStateFlow<String?>(null)

    private val _uiState = MutableStateFlow(FriendsUiState())
    val uiState: StateFlow<FriendsUiState> = _uiState.asStateFlow()

    private var latestSnapshot: SharedWellbeingSnapshot? = null

    init {
        viewModelScope.launch {
            socialRepository.ensureDefaultChallenges()
        }
        observeSocial()
    }

    private fun observeSocial() {
        val today = LocalDate.now()
        viewModelScope.launch {
            combine(
                socialRepository.observeConnections(),
                socialRepository.observeChallenges(),
                SocialSettings.identity,
                SocialSettings.sharingPrefs,
                scrollRepository.observeRecentGoals(30),
                scrollRepository.observeDailyTotalsInRange(today.minusDays(29), today),
                ScrollIntelligenceSettings.config,
                syncStatusFlow,
                feedbackFlow,
                errorFlow
            ) { values ->
                @Suppress("UNCHECKED_CAST")
                val connections = values[0] as List<FriendConnection>
                @Suppress("UNCHECKED_CAST")
                val challenges = values[1] as List<AccountabilityChallenge>
                val identity = values[2] as SocialIdentity
                val prefs = values[3] as SocialSharingPreferences
                @Suppress("UNCHECKED_CAST")
                val goals = values[4] as List<DailyGoal>
                @Suppress("UNCHECKED_CAST")
                val totals = values[5] as List<DailyReelTotal>
                val siConfig = values[6] as ScrollIntelligenceConfig
                val syncStatus = values[7] as SocialSyncStatus
                val feedback = values[8] as String?
                val error = values[9] as String?

                val summary = HabitProgressCalculator.evaluate(
                    today = today,
                    goals = goals,
                    dailyTotals = totals,
                    fallbackDailyTarget = siConfig.combinedDailyTarget
                )
                val todayGoalCompleted = goals.firstOrNull { it.date == today }?.isCompleted == true
                val snapshot = SocialPrivacyFilter.buildSharedSnapshot(
                    identity = identity,
                    prefs = prefs,
                    summary = summary,
                    todayGoalCompleted = todayGoalCompleted
                )
                latestSnapshot = snapshot
                val inviteToken = SocialPrivacyFilter.encodeInviteToken(snapshot)

                val accepted = connections
                    .filter { it.status == FriendStatus.ACCEPTED.name }
                    .map { conn ->
                        FriendCardUi(
                            connection = conn,
                            sharedAchievements = parseAchievements(conn.sharedAchievementsJson)
                        )
                    }
                val incoming = connections.filter { it.status == FriendStatus.PENDING_INCOMING.name }
                val outgoing = connections.filter { it.status == FriendStatus.PENDING_OUTGOING.name }
                val blocked = connections.filter { it.status == FriendStatus.BLOCKED.name }

                val mascot = PenguinMascotController.shared.computeState(
                    combinedDailyCount = totals.firstOrNull { it.localDate == today }?.count ?: 0,
                    dailyTarget = siConfig.combinedDailyTarget.takeIf { it > 0 },
                    goalCompleted = todayGoalCompleted,
                    makingConsistentProgress = summary.isMakingConsistentProgress,
                    reducedMotion = PenguinMascotController.isReducedMotionEnabled(application)
                )

                FriendsUiState(
                    isLoading = false,
                    identity = identity,
                    sharingPrefs = prefs,
                    inviteToken = inviteToken,
                    syncStatus = syncStatus,
                    isRemoteSyncConfigured = socialRepository.isRemoteSyncConfigured,
                    acceptedFriends = accepted,
                    incomingRequests = incoming,
                    outgoingRequests = outgoing,
                    blockedUsers = blocked,
                    challenges = challenges,
                    mySummary = summary,
                    mascotState = mascot,
                    feedbackMessage = feedback,
                    errorMessage = error
                )
            }.collect { _uiState.value = it }
        }
    }

    fun updateUsername(raw: String) {
        when (val result = SocialSettings.updateUsername(raw)) {
            is SocialActionResult.Success -> {
                errorFlow.value = null
                feedbackFlow.value = "Username updated"
            }
            is SocialActionResult.Error -> errorFlow.value = result.message
        }
    }

    fun setShareDailyGoal(enabled: Boolean) = SocialSettings.setShareDailyGoal(enabled)
    fun setShareCurrentStreak(enabled: Boolean) = SocialSettings.setShareCurrentStreak(enabled)
    fun setShareWeeklyConsistency(enabled: Boolean) = SocialSettings.setShareWeeklyConsistency(enabled)
    fun setShareAchievements(enabled: Boolean) = SocialSettings.setShareAchievements(enabled)

    fun revokeAllSharing() {
        SocialSettings.revokeAllSharing()
        feedbackFlow.value = "All shared progress revoked"
    }

    fun sendFriendRequest(rawInput: String) {
        val myId = _uiState.value.identity.userId
        viewModelScope.launch {
            when (val res = socialRepository.sendFriendRequestByInput(myId, rawInput)) {
                is SocialActionResult.Success -> {
                    errorFlow.value = null
                    feedbackFlow.value = "Friend request saved"
                }
                is SocialActionResult.Error -> errorFlow.value = res.message
            }
        }
    }

    fun acceptRequest(peerUserId: String) {
        val myId = _uiState.value.identity.userId
        viewModelScope.launch {
            when (val res = socialRepository.acceptIncomingRequest(myId, peerUserId)) {
                is SocialActionResult.Success -> feedbackFlow.value = "Friend request accepted"
                is SocialActionResult.Error -> errorFlow.value = res.message
            }
        }
    }

    fun rejectRequest(peerUserId: String) {
        val myId = _uiState.value.identity.userId
        viewModelScope.launch {
            when (val res = socialRepository.rejectIncomingRequest(myId, peerUserId)) {
                is SocialActionResult.Success -> feedbackFlow.value = "Request declined"
                is SocialActionResult.Error -> errorFlow.value = res.message
            }
        }
    }

    fun removeFriend(peerUserId: String) {
        val myId = _uiState.value.identity.userId
        viewModelScope.launch {
            when (val res = socialRepository.removeFriend(myId, peerUserId)) {
                is SocialActionResult.Success -> feedbackFlow.value = "Friend removed"
                is SocialActionResult.Error -> errorFlow.value = res.message
            }
        }
    }

    fun blockAndReport(peerUserId: String, reason: String) {
        val myId = _uiState.value.identity.userId
        viewModelScope.launch {
            when (val res = socialRepository.blockAndReportUser(myId, peerUserId, reason)) {
                is SocialActionResult.Success -> feedbackFlow.value = "User blocked and reported"
                is SocialActionResult.Error -> errorFlow.value = res.message
            }
        }
    }

    fun unblockUser(peerUserId: String) {
        viewModelScope.launch {
            when (val res = socialRepository.unblockUser(peerUserId)) {
                is SocialActionResult.Success -> feedbackFlow.value = "User unblocked"
                is SocialActionResult.Error -> errorFlow.value = res.message
            }
        }
    }

    fun sendEncouragement(peerUserId: String) {
        viewModelScope.launch {
            when (val res = socialRepository.sendEncouragement(peerUserId)) {
                is SocialActionResult.Success -> feedbackFlow.value = "Encouragement sent!"
                is SocialActionResult.Error -> errorFlow.value = res.message
            }
        }
    }

    fun toggleChallenge(challengeId: String) {
        viewModelScope.launch {
            when (val res = socialRepository.toggleChallengeJoined(challengeId)) {
                is SocialActionResult.Success -> Unit
                is SocialActionResult.Error -> errorFlow.value = res.message
            }
        }
    }

    fun syncNow() {
        val snapshot = latestSnapshot ?: return
        viewModelScope.launch {
            syncStatusFlow.value = SocialSyncStatus.SYNCING
            val result = socialRepository.syncWithTransport(snapshot)
            syncStatusFlow.value = result
            if (result == SocialSyncStatus.OFFLINE_LOCAL_ONLY) {
                feedbackFlow.value = "Offline-first mode: cached friend data shown locally."
            }
        }
    }

    fun clearMessages() {
        feedbackFlow.value = null
        errorFlow.value = null
    }

    private fun parseAchievements(json: String): List<String> = runCatching {
        val arr = JSONArray(json)
        buildList {
            for (i in 0 until arr.length()) {
                arr.optString(i).takeIf { it.isNotBlank() }?.let { add(it) }
            }
        }
    }.getOrDefault(emptyList())
}
