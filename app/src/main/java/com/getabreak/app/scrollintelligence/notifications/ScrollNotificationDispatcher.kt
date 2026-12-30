package com.getabreak.app.scrollintelligence.notifications

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.getabreak.app.GetabreakApplication
import com.getabreak.app.MainActivity
import com.getabreak.app.R
import com.getabreak.app.util.NotificationHelper
import timber.log.Timber
import java.time.LocalDate

/**
 * Posts respectful, deduplicated Scroll Intelligence notifications on [GetabreakApplication.ALERT_CHANNEL_ID].
 */
object ScrollNotificationDispatcher {

    private const val ID_APPROACHING_LIMIT = 7001
    private const val ID_GOAL_COMPLETED = 7002
    private const val ID_DAILY_REMINDER = 7003
    private const val ID_STREAK_MILESTONE = 7004
    private const val ID_EXTENDED_SESSION = 7005
    private const val ID_DAILY_SUMMARY = 7006

    fun notifyApproachingLimitIfNeeded(
        context: Context,
        today: LocalDate,
        todayCount: Int,
        dailyTarget: Int,
        isTrackingPaused: Boolean,
        isGoalCompleted: Boolean
    ) {
        val config = ScrollNotificationSettings.snapshot()
        val dedup = ScrollNotificationSettings.dedupSnapshot()
        if (!ScrollNotificationPolicy.shouldSendApproachingLimit(
                config, dedup, today, todayCount, dailyTarget, isTrackingPaused, isGoalCompleted
            )
        ) return
        if (!postNotification(
                context,
                ID_APPROACHING_LIMIT,
                "Approaching daily Reel goal",
                "$todayCount of $dailyTarget Reels watched today."
            )
        ) return
        ScrollNotificationSettings.markApproachingNotified(today)
    }

    fun notifyGoalCompletedIfNeeded(
        context: Context,
        today: LocalDate,
        isGoalCompleted: Boolean,
        todayCount: Int,
        dailyTarget: Int
    ) {
        val config = ScrollNotificationSettings.snapshot()
        val dedup = ScrollNotificationSettings.dedupSnapshot()
        if (!ScrollNotificationPolicy.shouldSendGoalCompleted(
                config, dedup, today, isGoalCompleted
            )
        ) return
        if (!postNotification(
                context,
                ID_GOAL_COMPLETED,
                "Daily Reel goal completed",
                "You finished today within your target ($todayCount / $dailyTarget)."
            )
        ) return
        ScrollNotificationSettings.markGoalCompletedNotified(today)
    }

    fun notifyDailyReminderIfNeeded(
        context: Context,
        today: LocalDate,
        todayCount: Int,
        dailyTarget: Int,
        isGoalCompleted: Boolean,
        isTrackingPaused: Boolean
    ) {
        val config = ScrollNotificationSettings.snapshot()
        val dedup = ScrollNotificationSettings.dedupSnapshot()
        if (!ScrollNotificationPolicy.shouldSendDailyReminder(
                config, dedup, today, isGoalCompleted, isTrackingPaused
            )
        ) return
        val body = if (dailyTarget > 0) {
            "You're at $todayCount of $dailyTarget Reels today. Check in on your progress."
        } else {
            "$todayCount Reels tracked today. Review your Scroll Intelligence progress."
        }
        if (!postNotification(
                context,
                ID_DAILY_REMINDER,
                "Daily Scroll Check-In",
                body
            )
        ) return
        ScrollNotificationSettings.markDailyReminderNotified(today)
    }

    fun notifyStreakMilestoneIfNeeded(
        context: Context,
        currentStreak: Int
    ) {
        val config = ScrollNotificationSettings.snapshot()
        val dedup = ScrollNotificationSettings.dedupSnapshot()
        if (!ScrollNotificationPolicy.shouldSendStreakMilestone(
                config, dedup, currentStreak
            )
        ) return
        if (!postNotification(
                context,
                ID_STREAK_MILESTONE,
                "$currentStreak-day streak reached",
                "You stayed within your daily goal for $currentStreak consecutive days."
            )
        ) return
        ScrollNotificationSettings.markStreakMilestoneNotified(currentStreak)
    }

    fun notifyExtendedSessionIfNeeded(
        context: Context,
        sessionId: String?,
        sessionDurationMs: Long,
        appLabel: String,
        isTrackingPaused: Boolean
    ) {
        val config = ScrollNotificationSettings.snapshot()
        val dedup = ScrollNotificationSettings.dedupSnapshot()
        if (!ScrollNotificationPolicy.shouldSendExtendedSession(
                config, dedup, sessionId, sessionDurationMs, isTrackingPaused
            )
        ) return
        val mins = (sessionDurationMs / 60_000L).coerceAtLeast(1L)
        if (!postNotification(
                context,
                ID_EXTENDED_SESSION,
                "Long scrolling session",
                "$mins minutes in $appLabel short-video feed. Consider taking a break."
            )
        ) return
        ScrollNotificationSettings.markExtendedSessionNotified(sessionId!!)
    }

    fun notifyDailySummaryIfNeeded(
        context: Context,
        today: LocalDate,
        todayCount: Int,
        dailyTarget: Int,
        currentStreak: Int
    ) {
        val config = ScrollNotificationSettings.snapshot()
        val dedup = ScrollNotificationSettings.dedupSnapshot()
        if (!ScrollNotificationPolicy.shouldSendDailySummary(config, dedup, today)) return
        val targetPart = if (dailyTarget > 0) " / $dailyTarget target" else ""
        val streakPart = if (currentStreak > 0) " • Streak: ${currentStreak}d" else ""
        if (!postNotification(
                context,
                ID_DAILY_SUMMARY,
                "Daily Scroll Summary",
                "Today: $todayCount Reels$targetPart$streakPart."
            )
        ) return
        ScrollNotificationSettings.markDailySummaryNotified(today)
    }

    @SuppressLint("MissingPermission")
    private fun postNotification(
        context: Context,
        id: Int,
        title: String,
        body: String
    ): Boolean {
        if (!NotificationHelper.hasNotificationPermission(context)) return false
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return false

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            id,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, GetabreakApplication.ALERT_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_break)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        return runCatching {
            NotificationManagerCompat.from(context).notify(id, notification)
            true
        }.onFailure {
            Timber.w(it, "Failed to post Scroll Intelligence notification id=$id")
        }.getOrDefault(false)
    }
}
