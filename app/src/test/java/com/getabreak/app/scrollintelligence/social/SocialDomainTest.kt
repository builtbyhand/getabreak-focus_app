package com.getabreak.app.scrollintelligence.social

import com.getabreak.app.data.AccountabilityChallenge
import com.getabreak.app.data.FriendConnection
import com.getabreak.app.data.SocialDao
import com.getabreak.app.scrollintelligence.habits.AchievementId
import com.getabreak.app.scrollintelligence.habits.HabitAchievement
import com.getabreak.app.scrollintelligence.habits.HabitProgressSummary
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SocialDomainTest {

    private class InMemorySocialDao : SocialDao {
        private val connections = MutableStateFlow<Map<String, FriendConnection>>(emptyMap())
        private val challenges = MutableStateFlow<Map<String, AccountabilityChallenge>>(emptyMap())

        override fun observeAllConnections(): Flow<List<FriendConnection>> =
            connections.map { it.values.sortedByDescending { c -> c.updatedAtMs } }

        override suspend fun getByUserId(userId: String): FriendConnection? =
            connections.value[userId]

        override suspend fun getByUsername(username: String): FriendConnection? =
            connections.value.values.firstOrNull { it.username == username }

        override suspend fun getByFriendCode(friendCode: String): FriendConnection? =
            connections.value.values.firstOrNull { it.friendCode == friendCode }

        override suspend fun upsertConnection(connection: FriendConnection) {
            connections.value = connections.value + (connection.userId to connection)
        }

        override suspend fun deleteConnection(userId: String) {
            connections.value = connections.value - userId
        }

        override fun observeChallenges(): Flow<List<AccountabilityChallenge>> =
            challenges.map { it.values.toList() }

        override suspend fun getChallenge(challengeId: String): AccountabilityChallenge? =
            challenges.value[challengeId]

        override suspend fun upsertChallenge(challenge: AccountabilityChallenge) {
            challenges.value = challenges.value + (challenge.challengeId to challenge)
        }

        override suspend fun deleteChallenge(challengeId: String) {
            challenges.value = challenges.value - challengeId
        }
    }

    private val me = SocialIdentity("user-me", "mizan", "PIP-ABCD-1234")

    @Test
    fun `friend request creation prevents duplicates and self-requests`() = runBlocking {
        val dao = InMemorySocialDao()
        val repo = SocialRepository(dao, OfflineOnlySocialSyncTransport())

        val first = repo.sendFriendRequestByInput(me.userId, "alex_focus")
        assertTrue(first is SocialActionResult.Success)

        val duplicate = repo.sendFriendRequestByInput(me.userId, "alex_focus")
        assertTrue(duplicate is SocialActionResult.Error)

        val selfToken = SocialPrivacyFilter.encodeInviteToken(
            SharedWellbeingSnapshot(me.userId, me.username, me.friendCode)
        )
        val selfAttempt = repo.sendFriendRequestByInput(me.userId, selfToken)
        assertTrue(selfAttempt is SocialActionResult.Error)
    }

    @Test
    fun `accept reject and authorization boundaries work properly`() = runBlocking {
        val dao = InMemorySocialDao()
        val repo = SocialRepository(dao, OfflineOnlySocialSyncTransport())

        val peerSnapshot = SharedWellbeingSnapshot(
            userId = "user-alex",
            username = "alex",
            friendCode = "PIP-WXYZ-5678",
            dailyGoalCompleted = true,
            currentStreak = 7,
            weeklyConsistencyPercent = 86,
            unlockedAchievements = listOf("7-Day Streak")
        )
        val token = SocialPrivacyFilter.encodeInviteToken(peerSnapshot)
        assertTrue(repo.sendFriendRequestByInput(me.userId, token) is SocialActionResult.Success)

        // Wrong recipient cannot accept
        val unauthorized = repo.acceptIncomingRequest("user-other", "user-alex")
        assertTrue(unauthorized is SocialActionResult.Error)

        // Correct recipient accepts
        val accepted = repo.acceptIncomingRequest(me.userId, "user-alex")
        assertTrue(accepted is SocialActionResult.Success)
        val conn = dao.getByUserId("user-alex")!!
        assertEquals(FriendStatus.ACCEPTED.name, conn.status)
        assertTrue(SocialAuthorizationGuard.canViewSharedProgress(conn))

        // Removal works for participant only
        assertTrue(repo.removeFriend("user-other", "user-alex") is SocialActionResult.Error)
        assertTrue(repo.removeFriend(me.userId, "user-alex") is SocialActionResult.Success)
        assertNull(dao.getByUserId("user-alex"))
    }

    @Test
    fun `block and report clears shared fields and prevents future requests`() = runBlocking {
        val dao = InMemorySocialDao()
        val repo = SocialRepository(dao, OfflineOnlySocialSyncTransport())

        val peerToken = SocialPrivacyFilter.encodeInviteToken(
            SharedWellbeingSnapshot("user-bad", "spammer", "PIP-9999-AAAA", currentStreak = 5)
        )
        repo.sendFriendRequestByInput(me.userId, peerToken)
        assertTrue(repo.blockAndReportUser(me.userId, "user-bad", "Spam") is SocialActionResult.Success)

        val blocked = dao.getByUserId("user-bad")!!
        assertEquals(FriendStatus.BLOCKED.name, blocked.status)
        assertNull(blocked.sharedCurrentStreak)
        assertEquals("Spam", blocked.reportReason)
        assertFalse(SocialAuthorizationGuard.canViewSharedProgress(blocked))

        val reRequest = repo.sendFriendRequestByInput(me.userId, "spammer")
        assertTrue(reRequest is SocialActionResult.Error)
    }

    @Test
    fun `privacy filter only exposes explicitly opted-in wellbeing fields`() {
        val summary = HabitProgressSummary(
            currentStreak = 12,
            bestStreak = 15,
            weeklyConsistencyPercent = 90,
            achievements = listOf(
                HabitAchievement(AchievementId.FIRST_DAY, unlocked = true, progressText = "Unlocked")
            )
        )

        val allOff = SocialPrivacyFilter.buildSharedSnapshot(
            identity = me,
            prefs = SocialSharingPreferences(),
            summary = summary,
            todayGoalCompleted = true
        )
        assertNull(allOff.dailyGoalCompleted)
        assertNull(allOff.currentStreak)
        assertNull(allOff.weeklyConsistencyPercent)
        assertTrue(allOff.unlockedAchievements.isEmpty())

        val selective = SocialPrivacyFilter.buildSharedSnapshot(
            identity = me,
            prefs = SocialSharingPreferences(
                shareDailyGoalStatus = true,
                shareCurrentStreak = true,
                shareWeeklyConsistency = false,
                shareAchievements = true
            ),
            summary = summary,
            todayGoalCompleted = true
        )
        assertEquals(true, selective.dailyGoalCompleted)
        assertEquals(12, selective.currentStreak)
        assertNull(selective.weeklyConsistencyPercent)
        assertEquals(listOf("First Calm Day"), selective.unlockedAchievements)
    }

    @Test
    fun `offline sync returns OFFLINE_LOCAL_ONLY gracefully without failing`() = runBlocking {
        val dao = InMemorySocialDao()
        val repo = SocialRepository(dao, OfflineOnlySocialSyncTransport())
        assertFalse(repo.isRemoteSyncConfigured)
        val status = repo.syncWithTransport(
            SharedWellbeingSnapshot(me.userId, me.username, me.friendCode)
        )
        assertEquals(SocialSyncStatus.OFFLINE_LOCAL_ONLY, status)
    }
}
