package com.getabreak.app.scrollintelligence.habits

import com.getabreak.app.data.DailyGoal
import com.getabreak.app.data.DailyReelTotal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class HabitProgressCalculatorTest {

    private val today = LocalDate.of(2026, 3, 25)

    private fun goal(date: LocalDate, target: Int = 50, completed: Boolean = false) = DailyGoal(
        date = date,
        combinedTarget = target,
        perAppTargetsJson = "{}",
        isCompleted = completed,
        totalDetectedAtCompletion = 0
    )

    private fun total(date: LocalDate, count: Int) = DailyReelTotal(
        localDate = date,
        count = count
    )

    @Test
    fun `empty persisted history yields zero streaks and locked achievements`() {
        val summary = HabitProgressCalculator.evaluate(
            today = today,
            goals = emptyList(),
            dailyTotals = emptyList()
        )
        assertEquals(0, summary.currentStreak)
        assertEquals(0, summary.bestStreak)
        assertEquals(0, summary.weeklyConsistencyPercent)
        assertEquals(0, summary.monthlyConsistencyPercent)
        assertTrue(summary.achievements.none { it.unlocked })
    }

    @Test
    fun `consecutive completed days compute current and best streak accurately`() {
        val goals = (1L..5L).map { offset ->
            goal(today.minusDays(offset), target = 50, completed = true)
        } + goal(today, target = 50, completed = false)
        val totals = (1L..5L).map { offset ->
            total(today.minusDays(offset), 30)
        } + total(today, 10)

        val summary = HabitProgressCalculator.evaluate(today, goals, totals)

        assertEquals(5, summary.currentStreak)
        assertEquals(5, summary.bestStreak)
        assertEquals(100, summary.weeklyConsistencyPercent)
        assertTrue(summary.isMakingConsistentProgress)
        assertTrue(summary.achievements.first { it.id == AchievementId.FIRST_DAY }.unlocked)
        assertTrue(summary.achievements.first { it.id == AchievementId.STREAK_3 }.unlocked)
        assertTrue(summary.achievements.first { it.id == AchievementId.WEEKLY_CONSISTENCY }.unlocked)
    }

    @Test
    fun `stale isCompleted true does not override over-target past day or mark today completed`() {
        val goals = listOf(
            goal(today.minusDays(2), target = 50, completed = true),
            goal(today.minusDays(1), target = 50, completed = true), // stale isCompleted=true!
            goal(today, target = 50, completed = true)              // stale isCompleted=true!
        )
        val totals = listOf(
            total(today.minusDays(2), 20),
            total(today.minusDays(1), 80), // exceeded target -> must be MISSED
            total(today, 60)               // exceeded target -> must be MISSED, not COMPLETED
        )

        val summary = HabitProgressCalculator.evaluate(today, goals, totals)

        assertEquals(0, summary.currentStreak)
        assertEquals(DailyGoalStatus.MISSED, summary.history.first { it.date == today.minusDays(1) }.status)
        assertEquals(DailyGoalStatus.MISSED, summary.history.first { it.date == today }.status)
    }

    @Test
    fun `past day under target counts as completed after rollover even if isCompleted flag was false`() {
        val goals = listOf(
            goal(today.minusDays(1), target = 50, completed = false),
            goal(today, target = 50, completed = false)
        )
        val totals = listOf(
            total(today.minusDays(1), 25),
            total(today, 10)
        )

        val summary = HabitProgressCalculator.evaluate(today, goals, totals)

        assertEquals(1, summary.currentStreak)
        assertEquals(DailyGoalStatus.COMPLETED, summary.history.first { it.date == today.minusDays(1) }.status)
        assertEquals(DailyGoalStatus.WITHIN_TARGET, summary.history.first { it.date == today }.status)
    }

    @Test
    fun `missed day breaks current streak while preserving best streak and detecting return`() {
        val goals = listOf(
            goal(today.minusDays(5), target = 50, completed = true),
            goal(today.minusDays(4), target = 50, completed = true),
            goal(today.minusDays(3), target = 50, completed = true),
            goal(today.minusDays(2), target = 50, completed = true),
            goal(today.minusDays(1), target = 50, completed = false), // missed
            goal(today, target = 50, completed = false)
        )
        val totals = listOf(
            total(today.minusDays(5), 20),
            total(today.minusDays(4), 25),
            total(today.minusDays(3), 15),
            total(today.minusDays(2), 40),
            total(today.minusDays(1), 95), // over target
            total(today, 10)               // today within target
        )

        val summary = HabitProgressCalculator.evaluate(today, goals, totals)

        assertEquals(0, summary.currentStreak)
        assertEquals(4, summary.bestStreak)
        assertTrue(summary.isReturningAfterMissedDay)
        assertEquals(80, summary.weeklyConsistencyPercent) // 4 out of 5 finalized days
    }

    @Test
    fun `local day rollover preserves yesterday streak while today is in progress`() {
        val goals = listOf(
            goal(today.minusDays(3), target = 50, completed = true),
            goal(today.minusDays(2), target = 50, completed = true),
            goal(today.minusDays(1), target = 50, completed = true),
            goal(today, target = 50, completed = false)
        )
        val totals = listOf(
            total(today.minusDays(3), 20),
            total(today.minusDays(2), 30),
            total(today.minusDays(1), 40),
            total(today, 5)
        )

        val summary = HabitProgressCalculator.evaluate(today, goals, totals)

        assertEquals(3, summary.currentStreak)
        assertEquals(3, summary.bestStreak)
        assertFalse(summary.isReturningAfterMissedDay)
    }

    @Test
    fun `today exceeding target drops current streak to zero immediately`() {
        val goals = listOf(
            goal(today.minusDays(2), target = 50, completed = true),
            goal(today.minusDays(1), target = 50, completed = true),
            goal(today, target = 50, completed = false)
        )
        val totals = listOf(
            total(today.minusDays(2), 20),
            total(today.minusDays(1), 30),
            total(today, 60)
        )

        val summary = HabitProgressCalculator.evaluate(today, goals, totals)

        assertEquals(0, summary.currentStreak)
        assertEquals(2, summary.bestStreak)
    }

    @Test
    fun `monthly consistency and 7-day 14-day 30-day achievements unlock at exact thresholds`() {
        val goals = (1L..30L).map { offset ->
            goal(today.minusDays(offset), target = 50, completed = true)
        }
        val totals = (1L..30L).map { offset ->
            total(today.minusDays(offset), 25)
        }

        val summary = HabitProgressCalculator.evaluate(today, goals, totals)

        assertEquals(30, summary.currentStreak)
        assertEquals(30, summary.bestStreak)
        assertEquals(100, summary.monthlyConsistencyPercent)
        assertTrue(summary.achievements.all { it.unlocked })
    }
}
