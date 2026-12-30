package com.getabreak.app.scrollintelligence.social

import com.getabreak.app.data.FriendConnection
import com.getabreak.app.scrollintelligence.habits.HabitProgressSummary
import org.json.JSONArray
import org.json.JSONObject
import java.security.SecureRandom
import java.util.UUID

/**
 * Enforces privacy filtering, input sanitization, and invite encoding without
 * exposing app usage history, Reel logs, schedules, or sensitive device metadata.
 */
object SocialPrivacyFilter {

    private val USERNAME_REGEX = Regex("^[a-z0-9_]{3,20}$")
    private val FRIEND_CODE_REGEX = Regex("^PIP-[A-Z0-9]{4}-[A-Z0-9]{4}$")
    private val CODE_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    private val random = SecureRandom()

    fun normalizeUsername(raw: String): String =
        raw.trim().lowercase().replace(Regex("[^a-z0-9_]"), "")

    fun isValidUsername(username: String): Boolean = USERNAME_REGEX.matches(username)

    fun normalizeFriendCode(raw: String): String = raw.trim().uppercase()

    fun isValidFriendCode(code: String): Boolean = FRIEND_CODE_REGEX.matches(code)

    fun generateDefaultIdentity(): SocialIdentity {
        val id = UUID.randomUUID().toString()
        val suffix = randomCodeSegment(4).lowercase()
        val username = "pip_$suffix"
        val friendCode = "PIP-${randomCodeSegment(4)}-${randomCodeSegment(4)}"
        return SocialIdentity(userId = id, username = username, friendCode = friendCode)
    }

    private fun randomCodeSegment(length: Int): String = buildString(length) {
        repeat(length) {
            append(CODE_CHARS[random.nextInt(CODE_CHARS.length)])
        }
    }

    fun buildSharedSnapshot(
        identity: SocialIdentity,
        prefs: SocialSharingPreferences,
        summary: HabitProgressSummary,
        todayGoalCompleted: Boolean,
        nowMs: Long = System.currentTimeMillis()
    ): SharedWellbeingSnapshot = SharedWellbeingSnapshot(
        userId = identity.userId,
        username = identity.username,
        friendCode = identity.friendCode,
        dailyGoalCompleted = if (prefs.shareDailyGoalStatus) todayGoalCompleted else null,
        currentStreak = if (prefs.shareCurrentStreak) summary.currentStreak else null,
        weeklyConsistencyPercent = if (prefs.shareWeeklyConsistency) summary.weeklyConsistencyPercent else null,
        unlockedAchievements = if (prefs.shareAchievements) {
            summary.achievements.filter { it.unlocked }.map { it.id.title }
        } else {
            emptyList()
        },
        generatedAtMs = nowMs
    )

    fun encodeInviteToken(snapshot: SharedWellbeingSnapshot): String {
        val obj = JSONObject().apply {
            put("v", 1)
            put("uid", snapshot.userId)
            put("u", snapshot.username)
            put("fc", snapshot.friendCode)
            snapshot.dailyGoalCompleted?.let { put("dg", it) }
            snapshot.currentStreak?.let { put("cs", it) }
            snapshot.weeklyConsistencyPercent?.let { put("wc", it) }
            if (snapshot.unlockedAchievements.isNotEmpty()) {
                val arr = JSONArray()
                snapshot.unlockedAchievements.forEach { arr.put(it) }
                put("ach", arr)
            }
        }
        return obj.toString()
    }

    fun decodeInviteToken(raw: String): SharedWellbeingSnapshot? {
        val trimmed = raw.trim()
        if (!trimmed.startsWith("{")) return null
        return runCatching {
            val obj = JSONObject(trimmed)
            val uid = obj.optString("uid").takeIf { it.isNotBlank() } ?: return null
            val username = normalizeUsername(obj.optString("u"))
            val code = normalizeFriendCode(obj.optString("fc"))
            if (!isValidUsername(username) || !isValidFriendCode(code)) return null
            val achArr = obj.optJSONArray("ach")
            val ach = buildList {
                if (achArr != null) {
                    for (i in 0 until achArr.length()) {
                        achArr.optString(i).takeIf { it.isNotBlank() }?.let { add(it) }
                    }
                }
            }
            SharedWellbeingSnapshot(
                userId = uid,
                username = username,
                friendCode = code,
                dailyGoalCompleted = if (obj.has("dg")) obj.optBoolean("dg") else null,
                currentStreak = if (obj.has("cs")) obj.optInt("cs") else null,
                weeklyConsistencyPercent = if (obj.has("wc")) obj.optInt("wc") else null,
                unlockedAchievements = ach
            )
        }.getOrNull()
    }
}

/**
 * Pure authorization & anti-abuse guard for friend relationships.
 */
object SocialAuthorizationGuard {

    fun canSendFriendRequest(
        currentUserId: String,
        targetUserId: String?,
        targetUsername: String?,
        targetFriendCode: String?,
        existing: List<FriendConnection>
    ): SocialActionResult {
        if (targetUserId != null && targetUserId == currentUserId) {
            return SocialActionResult.Error("You cannot add yourself as a friend.")
        }
        val match = existing.firstOrNull { conn ->
            (targetUserId != null && conn.userId == targetUserId) ||
                (!targetUsername.isNullOrBlank() && conn.username == targetUsername) ||
                (!targetFriendCode.isNullOrBlank() && conn.friendCode == targetFriendCode)
        }
        if (match != null) {
            return when (match.status) {
                FriendStatus.BLOCKED.name ->
                    SocialActionResult.Error("This user is blocked.")
                FriendStatus.ACCEPTED.name ->
                    SocialActionResult.Error("You are already connected with @${match.username}.")
                FriendStatus.PENDING_OUTGOING.name,
                FriendStatus.PENDING_INCOMING.name ->
                    SocialActionResult.Error("A friend request already exists for @${match.username}.")
                else -> SocialActionResult.Error("Request already exists.")
            }
        }
        return SocialActionResult.Success
    }

    fun canRespondToIncomingRequest(
        currentUserId: String,
        connection: FriendConnection?
    ): SocialActionResult {
        if (connection == null) return SocialActionResult.Error("Friend request not found.")
        if (connection.status == FriendStatus.BLOCKED.name) {
            return SocialActionResult.Error("Cannot accept a request from a blocked user.")
        }
        if (connection.status != FriendStatus.PENDING_INCOMING.name) {
            return SocialActionResult.Error("This request is no longer pending.")
        }
        if (connection.recipientUserId != currentUserId) {
            return SocialActionResult.Error("Not authorized to respond to this request.")
        }
        return SocialActionResult.Success
    }

    fun canRemoveConnection(
        currentUserId: String,
        connection: FriendConnection?
    ): SocialActionResult {
        if (connection == null) return SocialActionResult.Error("Connection not found.")
        if (connection.requesterUserId != currentUserId && connection.recipientUserId != currentUserId) {
            return SocialActionResult.Error("Not authorized to modify this connection.")
        }
        return SocialActionResult.Success
    }

    fun canViewSharedProgress(connection: FriendConnection): Boolean =
        connection.status == FriendStatus.ACCEPTED.name
}
