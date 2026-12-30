package com.getabreak.app.scrollintelligence.habits

import com.getabreak.app.data.DailyGoal
import com.getabreak.app.data.DailyReelTotal
import java.time.LocalDate
import kotlin.math.roundToInt

/**
 * Pure calculator for daily goal completion, consecutive-day streaks,
 * weekly/monthly consistency, missed-day detection, and achievements.
 *
 * All metrics are derived strictly from persisted [DailyGoal] and [DailyReelTotal]
 * records. Never fabricates progress for unrecorded days.
 */
object HabitProgressCalculator {

    fun evaluate(
        today: LocalDate,
        goals: List<DailyGoal>,
        dailyTotals: List<DailyReelTotal>,
        confirmedTotalsByDate: Map<LocalDate, Int> = emptyMap(),
        fallbackDailyTarget: Int = 0
    ): HabitProgressSummary {
        val goalsByDate = goals.associateBy { it.date }
        val totalsByDate = dailyTotals.associate { it.localDate to it.count }

        val allRecordedDates = (goalsByDate.keys + totalsByDate.keys + confirmedTotalsByDate.keys)
            .filter { !it.isAfter(today) }
            .toSortedSet()

        if (allRecordedDates.isEmpty()) {
            return HabitProgressSummary(
                achievements = buildAchievements(
                    completedTotal = 0,
                    bestStreak = 0,
                    weeklyCompleted = 0,
                    weeklyTracked = 0,
                    weeklyPercent = 0
                )
            )
        }

        val recordsByDate = LinkedHashMap<LocalDate, DailyHabitRecord>()
        for (date in allRecordedDates) {
            val goal = goalsByDate[date]
            val target = goal?.combinedTarget ?: fallbackDailyTarget
            val totalCount = totalsByDate[date] ?: 0
            val confirmedCount = confirmedTotalsByDate[date] ?: totalCount

            val status = when {
                goal?.isCompleted == true -> DailyGoalStatus.COMPLETED
                target <= 0 -> DailyGoalStatus.NO_GOAL
                date == today -> {
                    if (confirmedCount <= target) DailyGoalStatus.WITHIN_TARGET
                    else DailyGoalStatus.MISSED
                }
                else -> {
                    if (confirmedCount <= target) DailyGoalStatus.COMPLETED
                    else DailyGoalStatus.MISSED
                }
            }

            recordsByDate[date] = DailyHabitRecord(
                date = date,
                confirmedCount = confirmedCount,
                totalCount = totalCount,
                target = target,
                status = status
            )
        }

        fun isSuccessful(date: LocalDate): Boolean {
            val status = recordsByDate[date]?.status ?: return false
            return status == DailyGoalStatus.COMPLETED
        }

        // Current streak: consecutive completed days ending at today, or at yesterday if today is
        // still in progress (WITHIN_TARGET / NO_GOAL).
        var currentStreak = 0
        var cursor = if (isSuccessful(today)) {
            today
        } else if (recordsByDate[today]?.status == DailyGoalStatus.MISSED) {
            // Today is already missed -> current streak is 0
            null
        } else {
            today.minusDays(1)
        }
        while (cursor != null && isSuccessful(cursor)) {
            currentStreak++
            cursor = cursor.minusDays(1)
        }

        // Best streak across all persisted dates (requires contiguous calendar days)
        var bestStreak = 0
        var runningStreak = 0
        var prevSuccessDate: LocalDate? = null
        for (date in allRecordedDates) {
            if (isSuccessful(date)) {
                runningStreak = if (prevSuccessDate != null && prevSuccessDate.plusDays(1) == date) {
                    runningStreak + 1
                } else {
                    1
                }
                prevSuccessDate = date
                if (runningStreak > bestStreak) bestStreak = runningStreak
            } else if (recordsByDate[date]?.status == DailyGoalStatus.MISSED) {
                runningStreak = 0
                prevSuccessDate = null
            }
        }

        val completedTotal = recordsByDate.values.count { it.status == DailyGoalStatus.COMPLETED }

        val (weeklyCompleted, weeklyTracked, weeklyPercent) = computeWindowConsistency(
            endDate = today,
            days = 7L,
            recordsByDate = recordsByDate
        )
        val (monthlyCompleted, monthlyTracked, monthlyPercent) = computeWindowConsistency(
            endDate = today,
            days = 30L,
            recordsByDate = recordsByDate
        )

        val yesterdayStatus = recordsByDate[today.minusDays(1)]?.status
        val todayStatus = recordsByDate[today]?.status
        val isReturningAfterMissed = yesterdayStatus == DailyGoalStatus.MISSED &&
            (todayStatus == DailyGoalStatus.WITHIN_TARGET || todayStatus == DailyGoalStatus.COMPLETED)

        val isConsistent = currentStreak >= 3 ||
            (weeklyTracked >= 5 && weeklyPercent >= 80)

        return HabitProgressSummary(
            currentStreak = currentStreak,
            bestStreak = bestStreak,
            completedDaysTotal = completedTotal,
            weeklyConsistencyPercent = weeklyPercent,
            weeklyCompletedDays = weeklyCompleted,
            weeklyTrackedDays = weeklyTracked,
            monthlyConsistencyPercent = monthlyPercent,
            monthlyCompletedDays = monthlyCompleted,
            monthlyTrackedDays = monthlyTracked,
            isReturningAfterMissedDay = isReturningAfterMissed,
            isMakingConsistentProgress = isConsistent,
            history = recordsByDate.values.sortedByDescending { it.date },
            achievements = buildAchievements(
                completedTotal = completedTotal,
                bestStreak = bestStreak,
                weeklyCompleted = weeklyCompleted,
                weeklyTracked = weeklyTracked,
                weeklyPercent = weeklyPercent
            )
        )
    }

    private fun computeWindowConsistency(
        endDate: LocalDate,
        days: Long,
        recordsByDate: Map<LocalDate, DailyHabitRecord>
    ): Triple<Int, Int, Int> {
        val startDate = endDate.minusDays(days - 1)
        val windowRecords = recordsByDate.values.filter { record ->
            !record.date.isBefore(startDate) &&
                !record.date.isAfter(endDate) &&
                record.status != DailyGoalStatus.NO_GOAL
        }
        if (windowRecords.isEmpty()) return Triple(0, 0, 0)
        // Exclude today's in-progress WITHIN_TARGET from denominator unless completed/missed,
        // or count WITHIN_TARGET only if no past days exist? Wait: only count finalized days
        // (COMPLETED or MISSED) for consistency, or include today when completed/missed.
        val finalized = windowRecords.filter {
            it.status == DailyGoalStatus.COMPLETED || it.status == DailyGoalStatus.MISSED
        }
        if (finalized.isEmpty()) return Triple(0, 0, 0)
        val completed = finalized.count { it.status == DailyGoalStatus.COMPLETED }
        val percent = ((completed.toFloat() / finalized.size.toFloat()) * 100f).roundToInt()
        return Triple(completed, finalized.size, percent.coerceIn(0, 100))
    }

    private fun buildAchievements(
        completedTotal: Int,
        bestStreak: Int,
        weeklyCompleted: Int,
        weeklyTracked: Int,
        weeklyPercent: Int
    ): List<HabitAchievement> = listOf(
        HabitAchievement(
            id = AchievementId.FIRST_DAY,
            unlocked = completedTotal >= 1,
            progressText = if (completedTotal >= 1) "Unlocked" else "0 / 1 day"
        ),
        HabitAchievement(
            id = AchievementId.STREAK_3,
            unlocked = bestStreak >= 3,
            progressText = if (bestStreak >= 3) "Unlocked" else "$bestStreak / 3 days"
        ),
        HabitAchievement(
            id = AchievementId.STREAK_7,
            unlocked = bestStreak >= 7,
            progressText = if (bestStreak >= 7) "Unlocked" else "$bestStreak / 7 days"
        ),
        HabitAchievement(
            id = AchievementId.STREAK_14,
            unlocked = bestStreak >= 14,
            progressText = if (bestStreak >= 14) "Unlocked" else "$bestStreak / 14 days"
        ),
        HabitAchievement(
            id = AchievementId.STREAK_30,
            unlocked = bestStreak >= 30,
            progressText = if (bestStreak >= 30) "Unlocked" else "$bestStreak / 30 days"
        ),
        HabitAchievement(
            id = AchievementId.WEEKLY_CONSISTENCY,
            unlocked = weeklyTracked >= 5 && weeklyPercent >= 80,
            progressText = if (weeklyTracked >= 5 && weeklyPercent >= 80) {
                "Unlocked ($weeklyPercent%)"
            } else {
                "$weeklyCompleted/$weeklyTracked days ($weeklyPercent%)"
            }
        )
    )
}
