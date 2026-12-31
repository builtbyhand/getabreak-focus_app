package com.getabreak.app.data.repository

import com.getabreak.app.data.DailyGoal
import com.getabreak.app.data.DailyGoalDao
import com.getabreak.app.data.DailyReelTotal
import com.getabreak.app.data.ReelEvent
import com.getabreak.app.data.ReelEventDao
import com.getabreak.app.data.ScrollingSession
import com.getabreak.app.data.ScrollingSessionDao
import com.getabreak.app.scrollintelligence.ScrollIntelligenceSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Persistence sink used by [com.getabreak.app.scrollintelligence.detection.DetectionCoordinator].
 * Abstracted so detection and session logic can be unit-tested without Room.
 */
interface ScrollIntelligenceSink {
    suspend fun recordReelEvent(event: ReelEvent)
    suspend fun upsertSession(session: ScrollingSession)
    suspend fun loadCountsForDate(date: LocalDate): Map<String, Int>
    suspend fun loadConfirmedCountsForDate(date: LocalDate): Map<String, Int> = emptyMap()
    suspend fun recordDailyRolloverGoal(date: LocalDate, totalDetected: Int) {}
}

@Singleton
class ScrollIntelligenceRepository @Inject constructor(
    private val reelEventDao: ReelEventDao,
    private val scrollingSessionDao: ScrollingSessionDao,
    private val dailyGoalDao: DailyGoalDao
) : ScrollIntelligenceSink {

    override suspend fun recordReelEvent(event: ReelEvent) {
        reelEventDao.insert(event)
    }

    override suspend fun upsertSession(session: ScrollingSession) {
        scrollingSessionDao.upsert(session)
    }

    override suspend fun loadCountsForDate(date: LocalDate): Map<String, Int> {
        return reelEventDao.getCountsByPackageForDate(date)
            .associate { it.packageName to it.count }
    }

    override suspend fun loadConfirmedCountsForDate(date: LocalDate): Map<String, Int> {
        return reelEventDao.getConfirmedCountsByPackageForDate(date)
            .associate { it.packageName to it.count }
    }

    fun observeConfirmedPerPackageCountsForDate(date: LocalDate): Flow<Map<String, Int>> =
        reelEventDao.observeConfirmedCountsByPackageForDate(date).map { list ->
            list.associate { it.packageName to it.count }
        }

    fun observeCombinedCountForDate(date: LocalDate): Flow<Int> =
        reelEventDao.observeCountForDate(date)

    fun observePerPackageCountsForDate(date: LocalDate): Flow<Map<String, Int>> =
        reelEventDao.observeCountsByPackageForDate(date).map { list ->
            list.associate { it.packageName to it.count }
        }

    fun observeSessionsForDate(date: LocalDate): Flow<List<ScrollingSession>> =
        scrollingSessionDao.observeSessionsForDate(date)

    suspend fun getSessionsInRange(startDate: LocalDate, endDate: LocalDate): List<ScrollingSession> =
        scrollingSessionDao.getSessionsInRange(startDate, endDate)

    suspend fun getEventsInRange(startDate: LocalDate, endDate: LocalDate): List<ReelEvent> =
        reelEventDao.getEventsInRange(startDate, endDate)

    fun observeDailyTotalsInRange(
        startDate: LocalDate,
        endDate: LocalDate
    ): Flow<List<DailyReelTotal>> =
        reelEventDao.observeDailyTotalsInRange(startDate, endDate)

    fun observeGoalForDate(date: LocalDate): Flow<DailyGoal?> =
        dailyGoalDao.observeGoalForDate(date)

    fun observeRecentGoals(limit: Int = 60): Flow<List<DailyGoal>> =
        dailyGoalDao.observeRecentGoals(limit)

    suspend fun getGoalsInRange(startDate: LocalDate, endDate: LocalDate): List<DailyGoal> =
        dailyGoalDao.getGoalsInRange(startDate, endDate)

    suspend fun getAllGoals(): List<DailyGoal> =
        dailyGoalDao.getAllGoals()

    suspend fun upsertGoal(goal: DailyGoal) {
        dailyGoalDao.upsert(goal)
    }

    override suspend fun recordDailyRolloverGoal(date: LocalDate, totalDetected: Int) {
        val existing = dailyGoalDao.getGoalForDate(date)
        val config = ScrollIntelligenceSettings.snapshot()
        val target = existing?.combinedTarget ?: config.combinedDailyTarget
        val completed = existing?.isCompleted ?: (totalDetected <= target)
        dailyGoalDao.upsert(
            DailyGoal(
                date = date,
                combinedTarget = target,
                perAppTargetsJson = existing?.perAppTargetsJson
                    ?: ScrollIntelligenceSettings.perAppLimitsAsJson(),
                isCompleted = completed,
                totalDetectedAtCompletion = if (completed) {
                    existing?.totalDetectedAtCompletion ?: totalDetected
                } else {
                    existing?.totalDetectedAtCompletion ?: totalDetected
                }
            )
        )
    }
}
