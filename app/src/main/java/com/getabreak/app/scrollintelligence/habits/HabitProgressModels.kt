package com.getabreak.app.scrollintelligence.habits

import java.time.LocalDate

enum class DailyGoalStatus {
    COMPLETED,
    WITHIN_TARGET,
    MISSED,
    NO_GOAL
}

data class DailyHabitRecord(
    val date: LocalDate,
    val confirmedCount: Int,
    val totalCount: Int,
    val target: Int,
    val status: DailyGoalStatus
)

enum class AchievementId(
    val title: String,
    val description: String
) {
    FIRST_DAY("First Calm Day", "Completed your daily Reel goal for the first time."),
    STREAK_3("3-Day Streak", "Stayed within your daily goal 3 days in a row."),
    STREAK_7("7-Day Streak", "Maintained a full 7-day goal streak."),
    STREAK_14("14-Day Streak", "Two consecutive weeks of mindful scrolling."),
    STREAK_30("30-Day Streak", "A full 30-day streak of hitting your daily goal."),
    WEEKLY_CONSISTENCY("Steady Week", "Completed at least 80% of tracked days over 7 days.")
}

data class HabitAchievement(
    val id: AchievementId,
    val unlocked: Boolean,
    val progressText: String
)

data class HabitProgressSummary(
    val currentStreak: Int = 0,
    val bestStreak: Int = 0,
    val completedDaysTotal: Int = 0,
    val weeklyConsistencyPercent: Int = 0,
    val weeklyCompletedDays: Int = 0,
    val weeklyTrackedDays: Int = 0,
    val monthlyConsistencyPercent: Int = 0,
    val monthlyCompletedDays: Int = 0,
    val monthlyTrackedDays: Int = 0,
    val isReturningAfterMissedDay: Boolean = false,
    val isMakingConsistentProgress: Boolean = false,
    val history: List<DailyHabitRecord> = emptyList(),
    val achievements: List<HabitAchievement> = emptyList()
)
