package com.getabreak.app.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.time.LocalDate

/**
 * Persisted daily scrolling goal and optional per-package limits for a local calendar date.
 */
@Entity(tableName = "daily_goals")
data class DailyGoal(
    @PrimaryKey
    val date: LocalDate,
    val combinedTarget: Int,
    val perAppTargetsJson: String,
    val isCompleted: Boolean,
    val totalDetectedAtCompletion: Int
)
