package com.getabreak.app.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "friend_connections",
    indices = [
        Index(value = ["username"], unique = true),
        Index(value = ["friendCode"], unique = true),
        Index(value = ["status"])
    ]
)
data class FriendConnection(
    @PrimaryKey
    @ColumnInfo(name = "user_id")
    val userId: String,
    val username: String,
    val friendCode: String,
    val status: String,
    val requesterUserId: String,
    val recipientUserId: String,
    val sharedDailyGoalCompleted: Boolean? = null,
    val sharedCurrentStreak: Int? = null,
    val sharedWeeklyConsistency: Int? = null,
    val sharedAchievementsJson: String = "[]",
    val lastEncouragementAtMs: Long = 0L,
    val reportReason: String? = null,
    val updatedAtMs: Long = 0L
)
