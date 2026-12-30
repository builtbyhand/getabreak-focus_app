package com.getabreak.app.scrollintelligence.notifications

import android.content.Context
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.getabreak.app.workers.ScrollNotificationWorker
import java.time.LocalDateTime
import java.util.concurrent.TimeUnit

/**
 * Idempotent WorkManager scheduler for Scroll Intelligence timed notifications
 * (daily reminder and daily summary). Automatically cancels obsolete work when
 * disabled or when the master toggle is turned off.
 */
object ScrollNotificationScheduler {

    const val WORK_DAILY_REMINDER = "scroll_intelligence_daily_reminder"
    const val WORK_DAILY_SUMMARY = "scroll_intelligence_daily_summary"

    fun syncSchedules(context: Context, now: LocalDateTime = LocalDateTime.now()) {
        val workManager = WorkManager.getInstance(context)
        val config = ScrollNotificationSettings.snapshot()

        if (ScrollNotificationPolicy.shouldScheduleDailyReminder(config)) {
            val delayMs = ScrollNotificationPolicy.computeDelayToNextTimeMs(
                now, config.dailyReminderHour, config.dailyReminderMinute
            )
            val request = OneTimeWorkRequestBuilder<ScrollNotificationWorker>()
                .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
                .setInputData(
                    Data.Builder()
                        .putString(
                            ScrollNotificationWorker.KEY_KIND,
                            ScrollNotificationWorker.KIND_REMINDER
                        )
                        .build()
                )
                .build()
            workManager.enqueueUniqueWork(
                WORK_DAILY_REMINDER,
                ExistingWorkPolicy.REPLACE,
                request
            )
        } else {
            workManager.cancelUniqueWork(WORK_DAILY_REMINDER)
        }

        if (ScrollNotificationPolicy.shouldScheduleDailySummary(config)) {
            val delayMs = ScrollNotificationPolicy.computeDelayToNextTimeMs(
                now, config.dailySummaryHour, config.dailySummaryMinute
            )
            val request = OneTimeWorkRequestBuilder<ScrollNotificationWorker>()
                .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
                .setInputData(
                    Data.Builder()
                        .putString(
                            ScrollNotificationWorker.KEY_KIND,
                            ScrollNotificationWorker.KIND_SUMMARY
                        )
                        .build()
                )
                .build()
            workManager.enqueueUniqueWork(
                WORK_DAILY_SUMMARY,
                ExistingWorkPolicy.REPLACE,
                request
            )
        } else {
            workManager.cancelUniqueWork(WORK_DAILY_SUMMARY)
        }
    }
}
