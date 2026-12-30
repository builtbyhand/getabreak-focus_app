package com.getabreak.app.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "accountability_challenges")
data class AccountabilityChallenge(
    @PrimaryKey
    @ColumnInfo(name = "challenge_id")
    val challengeId: String,
    val title: String,
    val description: String,
    val targetDays: Int,
    val isJoined: Boolean,
    val participantUserIdsJson: String = "[]",
    val createdAtMs: Long = 0L
)
