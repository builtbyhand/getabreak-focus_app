package com.getabreak.app.scrollintelligence.notifications

import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime

data class ScrollNotificationConfig(
    val masterEnabled: Boolean = true,
    val approachingLimitEnabled: Boolean = true,
    val goalCompletedEnabled: Boolean = true,
    val dailyReminderEnabled: Boolean = true,
    val dailyReminderHour: Int = 20,
    val dailyReminderMinute: Int = 0,
    val streakMilestoneEnabled: Boolean = true,
    val extendedSessionEnabled: Boolean = true,
    val extendedSessionMinutes: Int = 20,
    val dailySummaryEnabled: Boolean = false,
    val dailySummaryHour: Int = 21,
    val dailySummaryMinute: Int = 30
)

data class ScrollNotificationDedupState(
    val lastApproachingDate: LocalDate? = null,
    val lastGoalCompletedDate: LocalDate? = null,
    val lastDailyReminderDate: LocalDate? = null,
    val lastDailySummaryDate: LocalDate? = null,
    val lastStreakMilestoneNotified: Int = 0,
    val lastExtendedSessionId: String? = null
)

/**
 * Pure, deterministic notification policy & scheduling math.
 */
object ScrollNotificationPolicy {

    val STREAK_MILESTONES = setOf(3, 7, 14, 30, 60, 100)

    fun shouldSendApproachingLimit(
        config: ScrollNotificationConfig,
        dedup: ScrollNotificationDedupState,
        today: LocalDate,
        todayCount: Int,
        dailyTarget: Int,
        isTrackingPaused: Boolean,
        isGoalCompleted: Boolean
    ): Boolean {
        if (!config.masterEnabled || !config.approachingLimitEnabled) return false
        if (isTrackingPaused || isGoalCompleted || dailyTarget <= 0) return false
        if (dedup.lastApproachingDate == today) return false
        val threshold = (dailyTarget * 0.8f).toInt().coerceAtLeast(1)
        return todayCount in threshold until dailyTarget
    }

    fun shouldSendGoalCompleted(
        config: ScrollNotificationConfig,
        dedup: ScrollNotificationDedupState,
        today: LocalDate,
        isGoalCompleted: Boolean
    ): Boolean {
        if (!config.masterEnabled || !config.goalCompletedEnabled) return false
        if (!isGoalCompleted) return false
        return dedup.lastGoalCompletedDate != today
    }

    fun shouldSendDailyReminder(
        config: ScrollNotificationConfig,
        dedup: ScrollNotificationDedupState,
        today: LocalDate,
        isGoalCompleted: Boolean,
        isTrackingPaused: Boolean
    ): Boolean {
        if (!config.masterEnabled || !config.dailyReminderEnabled) return false
        if (isGoalCompleted || isTrackingPaused) return false
        return dedup.lastDailyReminderDate != today
    }

    fun shouldSendStreakMilestone(
        config: ScrollNotificationConfig,
        dedup: ScrollNotificationDedupState,
        currentStreak: Int
    ): Boolean {
        if (!config.masterEnabled || !config.streakMilestoneEnabled) return false
        if (currentStreak !in STREAK_MILESTONES) return false
        return currentStreak > dedup.lastStreakMilestoneNotified
    }

    fun shouldSendExtendedSession(
        config: ScrollNotificationConfig,
        dedup: ScrollNotificationDedupState,
        sessionId: String?,
        sessionDurationMs: Long,
        isTrackingPaused: Boolean
    ): Boolean {
        if (!config.masterEnabled || !config.extendedSessionEnabled) return false
        if (isTrackingPaused || sessionId.isNullOrBlank()) return false
        if (sessionId == dedup.lastExtendedSessionId) return false
        val thresholdMs = config.extendedSessionMinutes.coerceAtLeast(5) * 60_000L
        return sessionDurationMs >= thresholdMs
    }

    fun shouldSendDailySummary(
        config: ScrollNotificationConfig,
        dedup: ScrollNotificationDedupState,
        today: LocalDate
    ): Boolean {
        if (!config.masterEnabled || !config.dailySummaryEnabled) return false
        return dedup.lastDailySummaryDate != today
    }

    fun shouldScheduleDailyReminder(config: ScrollNotificationConfig): Boolean =
        config.masterEnabled && config.dailyReminderEnabled

    fun shouldScheduleDailySummary(config: ScrollNotificationConfig): Boolean =
        config.masterEnabled && config.dailySummaryEnabled

    fun computeDelayToNextTimeMs(
        now: LocalDateTime,
        hour: Int,
        minute: Int
    ): Long {
        val safeHour = hour.coerceIn(0, 23)
        val safeMin = minute.coerceIn(0, 59)
        var target = now.toLocalDate().atTime(safeHour, safeMin)
        if (!target.isAfter(now)) {
            target = target.plusDays(1)
        }
        return Duration.between(now, target).toMillis().coerceAtLeast(60_000L)
    }
}
