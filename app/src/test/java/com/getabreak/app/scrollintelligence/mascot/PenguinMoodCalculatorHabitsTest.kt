package com.getabreak.app.scrollintelligence.mascot

import org.junit.Assert.assertEquals
import org.junit.Test

class PenguinMoodCalculatorHabitsTest {

    @Test
    fun `habit contextual reactions resolve expected priority and Pip moods`() {
        val approaching = PenguinMoodCalculator.buildState(
            combinedDailyCount = 85,
            dailyTarget = 100,
            approachingGoal = true
        )
        assertEquals(PenguinExpression.APPROACHING_GOAL, approaching.activeExpression)
        assertEquals(PipMood.NERVOUS, approaching.pipMood)

        val returning = PenguinMoodCalculator.buildState(
            combinedDailyCount = 10,
            dailyTarget = 100,
            returningAfterMissedDay = true
        )
        assertEquals(PenguinExpression.RETURNING_AFTER_MISSED_DAY, returning.activeExpression)
        assertEquals(PipMood.CURIOUS, returning.pipMood)

        val consistent = PenguinMoodCalculator.buildState(
            combinedDailyCount = 20,
            dailyTarget = 100,
            makingConsistentProgress = true
        )
        assertEquals(PenguinExpression.CONSISTENT_PROGRESS, consistent.activeExpression)
        assertEquals(PipMood.HAPPY, consistent.pipMood)

        val goalCompletedOverridesApproaching = PenguinMoodCalculator.buildState(
            combinedDailyCount = 85,
            dailyTarget = 100,
            approachingGoal = true,
            goalCompleted = true
        )
        assertEquals(PenguinExpression.GOAL_ACHIEVED, goalCompletedOverridesApproaching.activeExpression)
        assertEquals(PipMood.LOVE, goalCompletedOverridesApproaching.pipMood)
    }
}
