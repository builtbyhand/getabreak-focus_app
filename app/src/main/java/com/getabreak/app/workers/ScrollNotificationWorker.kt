package com.getabreak.app.workers

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.getabreak.app.data.repository.ScrollIntelligenceRepository
import com.getabreak.app.scrollintelligence.ScrollIntelligenceSettings
import com.getabreak.app.scrollintelligence.detection.DetectionCoordinator
import com.getabreak.app.scrollintelligence.habits.HabitProgressCalculator
import com.getabreak.app.scrollintelligence.notifications.ScrollNotificationDispatcher
import com.getabreak.app.scrollintelligence.notifications.ScrollNotificationScheduler
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.flow.first
import timber.log.Timber
import java.time.LocalDate

@HiltWorker
class ScrollNotificationWorker @AssistedInject constructor(
    @Assisted private val appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val repository: ScrollIntelligenceRepository,
    private val detectionCoordinator: DetectionCoordinator
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val kind = inputData.getString(KEY_KIND) ?: KIND_REMINDER
        runCatching {
            val today = LocalDate.now()
            val config = ScrollIntelligenceSettings.snapshot()
            val detectionState = detectionCoordinator.state.value
            val persistedCounts = repository.loadCountsForDate(today)
            val todayCount = maxOf(persistedCounts.values.sum(), detectionState.combinedDailyCount)
            val todayGoal = repository.observeGoalForDate(today).first()
            val target = todayGoal?.combinedTarget ?: config.combinedDailyTarget
            val isCompleted = todayGoal?.isCompleted == true
            val isPaused = detectionState.isTrackingPaused

            when (kind) {
                KIND_REMINDER -> {
                    ScrollNotificationDispatcher.notifyDailyReminderIfNeeded(
                        context = appContext,
                        today = today,
                        todayCount = todayCount,
                        dailyTarget = target,
                        isGoalCompleted = isCompleted,
                        isTrackingPaused = isPaused
                    )
                }
                KIND_SUMMARY -> {
                    val isCompletedToday = todayCount <= target
                    if (isCompletedToday || todayGoal == null) {
                        repository.recordDailyRolloverGoal(today, todayCount)
                    }
                    val goals = repository.getGoalsInRange(today.minusDays(30), today)
                    val totals = repository.observeDailyTotalsInRange(today.minusDays(30), today).first()
                    val habitSummary = HabitProgressCalculator.evaluate(
                        today = today,
                        goals = goals,
                        dailyTotals = totals,
                        fallbackDailyTarget = config.combinedDailyTarget
                    )
                    ScrollNotificationDispatcher.notifyGoalCompletedIfNeeded(
                        context = appContext,
                        today = today,
                        isGoalCompleted = isCompletedToday,
                        todayCount = todayCount,
                        dailyTarget = target
                    )
                    if (habitSummary.currentStreak in com.getabreak.app.scrollintelligence.notifications.ScrollNotificationPolicy.STREAK_MILESTONES) {
                        ScrollNotificationDispatcher.notifyStreakMilestoneIfNeeded(
                            context = appContext,
                            currentStreak = habitSummary.currentStreak
                        )
                    }
                    ScrollNotificationDispatcher.notifyDailySummaryIfNeeded(
                        context = appContext,
                        today = today,
                        todayCount = todayCount,
                        dailyTarget = target,
                        currentStreak = habitSummary.currentStreak
                    )
                }
            }
        }.onFailure {
            Timber.w(it, "ScrollNotificationWorker failed for kind=$kind")
        }

        ScrollNotificationScheduler.syncSchedules(appContext)
        return Result.success()
    }

    companion object {
        const val KEY_KIND = "notification_kind"
        const val KIND_REMINDER = "reminder"
        const val KIND_SUMMARY = "summary"
    }
}
