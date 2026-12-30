package com.getabreak.app.scrollintelligence.notifications

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

class ScrollNotificationPolicyTest {

    private val today = LocalDate.of(2026, 3, 25)

    @Test
    fun `master toggle disabled suppresses every notification category and cancels schedules`() {
        val config = ScrollNotificationConfig(masterEnabled = false)
        val dedup = ScrollNotificationDedupState()

        assertFalse(
            ScrollNotificationPolicy.shouldSendApproachingLimit(
                config, dedup, today, todayCount = 85, dailyTarget = 100,
                isTrackingPaused = false, isGoalCompleted = false
            )
        )
        assertFalse(
            ScrollNotificationPolicy.shouldSendGoalCompleted(
                config, dedup, today, isGoalCompleted = true
            )
        )
        assertFalse(
            ScrollNotificationPolicy.shouldSendDailyReminder(
                config, dedup, today, isGoalCompleted = false, isTrackingPaused = false
            )
        )
        assertFalse(
            ScrollNotificationPolicy.shouldSendStreakMilestone(config, dedup, currentStreak = 7)
        )
        assertFalse(
            ScrollNotificationPolicy.shouldSendExtendedSession(
                config, dedup, sessionId = "s1", sessionDurationMs = 30 * 60_000L, isTrackingPaused = false
            )
        )
        assertFalse(ScrollNotificationPolicy.shouldSendDailySummary(config, dedup, today))
        assertFalse(ScrollNotificationPolicy.shouldScheduleDailyReminder(config))
        assertFalse(ScrollNotificationPolicy.shouldScheduleDailySummary(config))
    }

    @Test
    fun `completed goal suppresses daily reminder and approaching limit notifications`() {
        val config = ScrollNotificationConfig(masterEnabled = true)
        val dedup = ScrollNotificationDedupState()

        assertFalse(
            ScrollNotificationPolicy.shouldSendDailyReminder(
                config, dedup, today, isGoalCompleted = true, isTrackingPaused = false
            )
        )
        assertFalse(
            ScrollNotificationPolicy.shouldSendApproachingLimit(
                config, dedup, today, todayCount = 90, dailyTarget = 100,
                isTrackingPaused = false, isGoalCompleted = true
            )
        )
        assertTrue(
            ScrollNotificationPolicy.shouldSendGoalCompleted(
                config, dedup, today, isGoalCompleted = true
            )
        )
    }

    @Test
    fun `duplicate notifications are prevented on the same day or same session`() {
        val config = ScrollNotificationConfig(masterEnabled = true, dailySummaryEnabled = true)
        val dedup = ScrollNotificationDedupState(
            lastApproachingDate = today,
            lastGoalCompletedDate = today,
            lastDailyReminderDate = today,
            lastDailySummaryDate = today,
            lastStreakMilestoneNotified = 7,
            lastExtendedSessionId = "session-123"
        )

        assertFalse(
            ScrollNotificationPolicy.shouldSendApproachingLimit(
                config, dedup, today, 85, 100, false, false
            )
        )
        assertFalse(ScrollNotificationPolicy.shouldSendGoalCompleted(config, dedup, today, true))
        assertFalse(ScrollNotificationPolicy.shouldSendDailyReminder(config, dedup, today, false, false))
        assertFalse(ScrollNotificationPolicy.shouldSendDailySummary(config, dedup, today))
        assertFalse(ScrollNotificationPolicy.shouldSendStreakMilestone(config, dedup, 7))
        assertTrue(ScrollNotificationPolicy.shouldSendStreakMilestone(config, dedup, 14))
        assertFalse(
            ScrollNotificationPolicy.shouldSendExtendedSession(
                config, dedup, "session-123", 45 * 60_000L, false
            )
        )
        assertTrue(
            ScrollNotificationPolicy.shouldSendExtendedSession(
                config, dedup, "session-456", 25 * 60_000L, false
            )
        )
    }

    @Test
    fun `disabled individual category suppresses only that category`() {
        val config = ScrollNotificationConfig(
            masterEnabled = true,
            dailyReminderEnabled = false,
            dailySummaryEnabled = true
        )
        assertFalse(ScrollNotificationPolicy.shouldScheduleDailyReminder(config))
        assertTrue(ScrollNotificationPolicy.shouldScheduleDailySummary(config))
    }

    @Test
    fun `computeDelayToNextTimeMs schedules same day if future or next day if passed`() {
        val morning = LocalDateTime.of(2026, 3, 25, 10, 0)
        val sameDayDelay = ScrollNotificationPolicy.computeDelayToNextTimeMs(morning, 20, 0)
        assertEquals(10 * 3_600_000L, sameDayDelay)

        val night = LocalDateTime.of(2026, 3, 25, 22, 0)
        val nextDayDelay = ScrollNotificationPolicy.computeDelayToNextTimeMs(night, 20, 0)
        assertEquals(22 * 3_600_000L, nextDayDelay)
    }
}
