package com.getabreak.app.scrollintelligence.social

import com.getabreak.app.data.AccountabilityChallenge
import com.getabreak.app.data.FriendConnection
import com.getabreak.app.data.SocialDao
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import org.json.JSONArray
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Offline-first repository for optional friend connections, privacy-filtered
 * accountability sharing, and voluntary challenges.
 */
@Singleton
class SocialRepository @Inject constructor(
    private val socialDao: SocialDao,
    private val syncTransport: SocialSyncTransport
) {
    fun observeConnections(): Flow<List<FriendConnection>> =
        socialDao.observeAllConnections()

    fun observeChallenges(): Flow<List<AccountabilityChallenge>> =
        socialDao.observeChallenges()

    val isRemoteSyncConfigured: Boolean
        get() = syncTransport.isRemoteConfigured

    suspend fun sendFriendRequestByInput(
        currentUserId: String,
        rawInput: String,
        nowMs: Long = System.currentTimeMillis()
    ): SocialActionResult {
        val existing = socialDao.observeAllConnections().first()

        // Support importing a shared friend invite token directly offline
        SocialPrivacyFilter.decodeInviteToken(rawInput)?.let { token ->
            val guard = SocialAuthorizationGuard.canSendFriendRequest(
                currentUserId = currentUserId,
                targetUserId = token.userId,
                targetUsername = token.username,
                targetFriendCode = token.friendCode,
                existing = existing
            )
            if (guard is SocialActionResult.Error) return guard

            val achArr = JSONArray().apply { token.unlockedAchievements.forEach { put(it) } }
            socialDao.upsertConnection(
                FriendConnection(
                    userId = token.userId,
                    username = token.username,
                    friendCode = token.friendCode,
                    status = FriendStatus.PENDING_INCOMING.name,
                    requesterUserId = token.userId,
                    recipientUserId = currentUserId,
                    sharedDailyGoalCompleted = token.dailyGoalCompleted,
                    sharedCurrentStreak = token.currentStreak,
                    sharedWeeklyConsistency = token.weeklyConsistencyPercent,
                    sharedAchievementsJson = achArr.toString(),
                    updatedAtMs = nowMs
                )
            )
            return SocialActionResult.Success
        }

        val normalizedCode = SocialPrivacyFilter.normalizeFriendCode(rawInput)
        val normalizedUsername = SocialPrivacyFilter.normalizeUsername(rawInput)
        val isCode = SocialPrivacyFilter.isValidFriendCode(normalizedCode)
        val isUser = SocialPrivacyFilter.isValidUsername(normalizedUsername)

        if (!isCode && !isUser) {
            return SocialActionResult.Error("Enter a valid username (3–20 chars), friend code (PIP-XXXX-XXXX), or invite token.")
        }

        val targetUsername = if (isUser) normalizedUsername else "friend_${normalizedCode.takeLast(4).lowercase()}"
        val targetCode = if (isCode) normalizedCode else "PIP-${normalizedUsername.take(4).uppercase().padEnd(4, 'X')}-0000"

        val guard = SocialAuthorizationGuard.canSendFriendRequest(
            currentUserId = currentUserId,
            targetUserId = null,
            targetUsername = targetUsername,
            targetFriendCode = targetCode,
            existing = existing
        )
        if (guard is SocialActionResult.Error) return guard

        socialDao.upsertConnection(
            FriendConnection(
                userId = "peer_${UUID.randomUUID()}",
                username = targetUsername,
                friendCode = targetCode,
                status = FriendStatus.PENDING_OUTGOING.name,
                requesterUserId = currentUserId,
                recipientUserId = targetUsername,
                updatedAtMs = nowMs
            )
        )
        return SocialActionResult.Success
    }

    suspend fun acceptIncomingRequest(
        currentUserId: String,
        peerUserId: String,
        nowMs: Long = System.currentTimeMillis()
    ): SocialActionResult {
        val conn = socialDao.getByUserId(peerUserId)
        val guard = SocialAuthorizationGuard.canRespondToIncomingRequest(currentUserId, conn)
        if (guard is SocialActionResult.Error) return guard

        socialDao.upsertConnection(
            conn!!.copy(
                status = FriendStatus.ACCEPTED.name,
                updatedAtMs = nowMs
            )
        )
        return SocialActionResult.Success
    }

    suspend fun rejectIncomingRequest(
        currentUserId: String,
        peerUserId: String
    ): SocialActionResult {
        val conn = socialDao.getByUserId(peerUserId)
        val guard = SocialAuthorizationGuard.canRespondToIncomingRequest(currentUserId, conn)
        if (guard is SocialActionResult.Error) return guard

        socialDao.deleteConnection(peerUserId)
        return SocialActionResult.Success
    }

    suspend fun removeFriend(
        currentUserId: String,
        peerUserId: String
    ): SocialActionResult {
        val conn = socialDao.getByUserId(peerUserId)
        val guard = SocialAuthorizationGuard.canRemoveConnection(currentUserId, conn)
        if (guard is SocialActionResult.Error) return guard

        socialDao.deleteConnection(peerUserId)
        return SocialActionResult.Success
    }

    suspend fun blockAndReportUser(
        currentUserId: String,
        peerUserId: String,
        reportReason: String? = null,
        nowMs: Long = System.currentTimeMillis()
    ): SocialActionResult {
        val conn = socialDao.getByUserId(peerUserId)
            ?: return SocialActionResult.Error("User not found.")
        val guard = SocialAuthorizationGuard.canRemoveConnection(currentUserId, conn)
        if (guard is SocialActionResult.Error) return guard

        socialDao.upsertConnection(
            conn.copy(
                status = FriendStatus.BLOCKED.name,
                sharedDailyGoalCompleted = null,
                sharedCurrentStreak = null,
                sharedWeeklyConsistency = null,
                sharedAchievementsJson = "[]",
                reportReason = reportReason?.take(200),
                updatedAtMs = nowMs
            )
        )
        return SocialActionResult.Success
    }

    suspend fun unblockUser(peerUserId: String): SocialActionResult {
        val conn = socialDao.getByUserId(peerUserId)
            ?: return SocialActionResult.Error("User not found.")
        if (conn.status != FriendStatus.BLOCKED.name) {
            return SocialActionResult.Error("User is not blocked.")
        }
        socialDao.deleteConnection(peerUserId)
        return SocialActionResult.Success
    }

    suspend fun sendEncouragement(
        peerUserId: String,
        nowMs: Long = System.currentTimeMillis()
    ): SocialActionResult {
        val conn = socialDao.getByUserId(peerUserId)
            ?: return SocialActionResult.Error("Friend not found.")
        if (conn.status != FriendStatus.ACCEPTED.name) {
            return SocialActionResult.Error("You can only encourage accepted friends.")
        }
        socialDao.upsertConnection(conn.copy(lastEncouragementAtMs = nowMs, updatedAtMs = nowMs))
        return SocialActionResult.Success
    }

    suspend fun ensureDefaultChallenges(nowMs: Long = System.currentTimeMillis()) {
        val existing = socialDao.observeChallenges().first()
        if (existing.isNotEmpty()) return
        socialDao.upsertChallenge(
            AccountabilityChallenge(
                challengeId = "weekly_5_calm_days",
                title = "5 Calm Days This Week",
                description = "Stay within your daily Reel target on at least 5 days this week.",
                targetDays = 5,
                isJoined = false,
                createdAtMs = nowMs
            )
        )
        socialDao.upsertChallenge(
            AccountabilityChallenge(
                challengeId = "weekly_full_7_days",
                title = "Steady 7-Day Week",
                description = "Complete your daily goal every day for a full week.",
                targetDays = 7,
                isJoined = false,
                createdAtMs = nowMs
            )
        )
    }

    suspend fun toggleChallengeJoined(challengeId: String): SocialActionResult {
        val challenge = socialDao.getChallenge(challengeId)
            ?: return SocialActionResult.Error("Challenge not found.")
        socialDao.upsertChallenge(challenge.copy(isJoined = !challenge.isJoined))
        return SocialActionResult.Success
    }

    suspend fun syncWithTransport(snapshot: SharedWellbeingSnapshot): SocialSyncStatus {
        val status = syncTransport.syncSnapshot(snapshot)
        if (status == SocialSyncStatus.SYNCED) {
            syncTransport.fetchUpdates(snapshot.userId).onSuccess { updates ->
                updates.forEach { peer ->
                    val existing = socialDao.getByUserId(peer.userId)
                    if (existing != null && existing.status == FriendStatus.ACCEPTED.name) {
                        val achArr = JSONArray().apply { peer.unlockedAchievements.forEach { put(it) } }
                        socialDao.upsertConnection(
                            existing.copy(
                                sharedDailyGoalCompleted = peer.dailyGoalCompleted,
                                sharedCurrentStreak = peer.currentStreak,
                                sharedWeeklyConsistency = peer.weeklyConsistencyPercent,
                                sharedAchievementsJson = achArr.toString(),
                                updatedAtMs = peer.generatedAtMs
                            )
                        )
                    }
                }
            }
        }
        return status
    }
}
