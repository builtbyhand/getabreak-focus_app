package com.getabreak.app.scrollintelligence.social

enum class FriendStatus {
    PENDING_INCOMING,
    PENDING_OUTGOING,
    ACCEPTED,
    BLOCKED
}

data class SocialIdentity(
    val userId: String,
    val username: String,
    val friendCode: String
)

/**
 * Strictly opt-in and reversible sharing preferences.
 * Defaults to false so no wellbeing data is ever shared without explicit user consent.
 */
data class SocialSharingPreferences(
    val shareDailyGoalStatus: Boolean = false,
    val shareCurrentStreak: Boolean = false,
    val shareWeeklyConsistency: Boolean = false,
    val shareAchievements: Boolean = false
)

/**
 * Privacy-filtered wellbeing summary safe to share with accepted friends.
 * Never contains app usage history, Reel logs, schedules, notification settings, or PII.
 */
data class SharedWellbeingSnapshot(
    val userId: String,
    val username: String,
    val friendCode: String,
    val dailyGoalCompleted: Boolean? = null,
    val currentStreak: Int? = null,
    val weeklyConsistencyPercent: Int? = null,
    val unlockedAchievements: List<String> = emptyList(),
    val generatedAtMs: Long = 0L
)

enum class SocialSyncStatus {
    OFFLINE_LOCAL_ONLY,
    SYNCING,
    SYNCED,
    SYNC_FAILED
}

sealed class SocialActionResult {
    data object Success : SocialActionResult()
    data class Error(val message: String) : SocialActionResult()
}
