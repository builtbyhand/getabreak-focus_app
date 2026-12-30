package com.getabreak.app.ui.screens.scroll_intelligence

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.getabreak.app.data.DailyGoal
import com.getabreak.app.data.ReelEvent
import com.getabreak.app.data.ScrollingSession
import com.getabreak.app.data.repository.ScrollIntelligenceRepository
import com.getabreak.app.feature_types.FeatureScheduleRule
import com.getabreak.app.features.CommitmentPasswordFeature
import com.getabreak.app.features.EmergencyBrakeFeature
import com.getabreak.app.scrollintelligence.ScrollIntelligenceConfig
import com.getabreak.app.scrollintelligence.ScrollIntelligenceSettings
import com.getabreak.app.scrollintelligence.blocking.ScrollBlockingConfig
import com.getabreak.app.scrollintelligence.blocking.ScrollBlockingMode
import com.getabreak.app.scrollintelligence.blocking.ScrollIntelligenceBlockingEnforcer
import com.getabreak.app.scrollintelligence.blocking.ScrollIntelligenceBlockingEvaluator
import com.getabreak.app.scrollintelligence.detection.DetectionCoordinator
import com.getabreak.app.scrollintelligence.habits.HabitProgressCalculator
import com.getabreak.app.scrollintelligence.mascot.PenguinMascotController
import com.getabreak.app.scrollintelligence.notifications.ScrollNotificationDispatcher
import com.getabreak.app.scrollintelligence.model.DetectionConfidence
import com.getabreak.app.scrollintelligence.model.DetectionDiagnostics
import com.getabreak.app.scrollintelligence.model.DetectionState
import com.getabreak.app.scrollintelligence.model.SupportedAppsRegistry
import com.getabreak.app.scrollintelligence.overlay.FloatingCounterConfig
import com.getabreak.app.scrollintelligence.overlay.FloatingCounterController
import com.getabreak.app.scrollintelligence.overlay.FloatingCounterSettings
import com.getabreak.app.system_integration.AccessibilityServiceController
import com.getabreak.app.util.TrustedClock
import com.getabreak.app.workers.ServiceReliabilityScheduler
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import timber.log.Timber
import java.time.LocalDate
import java.time.LocalDateTime
import javax.inject.Inject

@HiltViewModel
class ScrollIntelligenceViewModel @Inject constructor(
    private val application: Application,
    private val repository: ScrollIntelligenceRepository,
    private val detectionCoordinator: DetectionCoordinator
) : AndroidViewModel(application) {

    private val selectedPeriod = MutableStateFlow(ScrollStatsPeriod.DAILY)
    private val clockTick = MutableStateFlow(0L)
    private val _uiState = MutableStateFlow(ScrollIntelligenceUiState())
    val uiState: StateFlow<ScrollIntelligenceUiState> = _uiState.asStateFlow()

    private var cachedWeeklyEvents: List<ReelEvent> = emptyList()
    private var cachedMonthlyEvents: List<ReelEvent> = emptyList()

    init {
        observeDashboard()
        refreshRangeEvents()
        startCountdownTicker()
    }

    private fun startCountdownTicker() {
        viewModelScope.launch {
            while (isActive) {
                delay(1_000L)
                val cfg = ScrollIntelligenceSettings.blockingSnapshot()
                val now = TrustedClock.now()
                val hasActiveTimer = cfg.emergencyOverrideUntilTrustedMs > now ||
                    cfg.temporaryBlocksUntilTrustedMs.values.any { it > now }
                if (hasActiveTimer) {
                    ScrollIntelligenceSettings.pruneExpiredTemporaryBlocks(now)
                    if (cfg.emergencyOverrideUntilTrustedMs in 1L..now) {
                        ScrollIntelligenceSettings.cancelEmergencyOverride()
                    }
                    clockTick.value = now
                }
            }
        }
    }

    fun refreshRangeEvents() {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val today = LocalDate.now()
                cachedWeeklyEvents = repository.getEventsInRange(today.minusDays(6), today)
                cachedMonthlyEvents = repository.getEventsInRange(today.minusDays(29), today)
            }.onFailure {
                Timber.w(it, "Failed to load range ReelEvents")
            }
        }
    }

    private fun observeDashboard() {
        val today = LocalDate.now()
        viewModelScope.launch {
            combine(
                detectionCoordinator.state,
                detectionCoordinator.diagnostics,
                repository.observePerPackageCountsForDate(today),
                repository.observeConfirmedPerPackageCountsForDate(today),
                repository.observeCombinedCountForDate(today),
                repository.observeSessionsForDate(today),
                repository.observeDailyTotalsInRange(today.minusDays(29), today),
                repository.observeGoalForDate(today),
                ScrollIntelligenceSettings.config,
                ScrollIntelligenceSettings.blockingConfig,
                FloatingCounterSettings.config,
                selectedPeriod,
                clockTick
            ) { values ->
                val detectionState = values[0] as DetectionState
                val diagnostics = values[1] as DetectionDiagnostics
                @Suppress("UNCHECKED_CAST")
                val persistedPerApp = values[2] as Map<String, Int>
                @Suppress("UNCHECKED_CAST")
                val persistedConfirmedPerApp = values[3] as Map<String, Int>
                val persistedCombined = values[4] as Int
                @Suppress("UNCHECKED_CAST")
                val sessions = values[5] as List<ScrollingSession>
                @Suppress("UNCHECKED_CAST")
                val monthlyTotals = values[6] as List<com.getabreak.app.data.DailyReelTotal>
                val dailyGoal = values[7] as DailyGoal?
                val siConfig = values[8] as ScrollIntelligenceConfig
                val blockingConfig = values[9] as ScrollBlockingConfig
                val fcConfig = values[10] as FloatingCounterConfig
                val period = values[11] as ScrollStatsPeriod

                val mergedPerApp = SupportedAppsRegistry.allPackageNames().associateWith { pkg ->
                    maxOf(persistedPerApp[pkg] ?: 0, detectionState.countFor(pkg))
                }
                val mergedConfirmedPerApp = SupportedAppsRegistry.allPackageNames().associateWith { pkg ->
                    maxOf(persistedConfirmedPerApp[pkg] ?: 0, detectionState.confirmedCountFor(pkg))
                }
                val blockingDecision = ScrollIntelligenceBlockingEvaluator.evaluateOverall(
                    config = blockingConfig,
                    perAppCounts = mergedPerApp,
                    confirmedPerAppCounts = mergedConfirmedPerApp,
                    now = LocalDateTime.now(),
                    trustedNowMs = TrustedClock.now()
                )

                val todayCount = maxOf(persistedCombined, detectionState.combinedDailyCount)
                val target = siConfig.combinedDailyTarget.takeIf { it > 0 }
                val remaining = ScrollIntelligenceStatsCalculator.calculateRemainingAllowance(todayCount, target)
                val goalCompleted = target != null && todayCount <= target && dailyGoal?.isCompleted == true

                val confirmedToday = sessions.sumOf { it.confirmedVideos }
                val estimatedToday = sessions.sumOf { it.estimatedVideos }
                val totalDuration = sessions.sumOf { it.durationMs }
                val avgDuration = if (sessions.isNotEmpty()) totalDuration / sessions.size else 0L
                val longestDuration = sessions.maxOfOrNull { it.durationMs } ?: 0L

                val limitations = detectionCoordinator.getStrategyLimitations()
                val appRows = SupportedAppsRegistry.all().map { app ->
                    val pkg = app.packageName
                    val count = maxOf(persistedPerApp[pkg] ?: 0, detectionState.countFor(pkg))
                    val pkgSessions = sessions.filter { it.packageName == pkg }
                    SupportedAppRowState(
                        packageName = pkg,
                        displayName = app.displayName,
                        shortFeedLabel = app.shortFeedLabel,
                        todayCount = count,
                        dailyLimit = siConfig.perAppLimits[pkg],
                        confirmedToday = pkgSessions.sumOf { it.confirmedVideos },
                        estimatedToday = pkgSessions.sumOf { it.estimatedVideos },
                        isTracked = pkg in siConfig.trackedPackages,
                        supportsConfirmedPagerId = app.supportsConfirmedPagerId,
                        strategyLimitationsNote = limitations[pkg].orEmpty()
                    )
                }

                val weeklyTotals = monthlyTotals.filter { !it.localDate.isBefore(today.minusDays(6)) }
                val weeklySummary = ScrollIntelligenceStatsCalculator.buildPeriodSummary(
                    period = ScrollStatsPeriod.WEEKLY,
                    endDate = today,
                    dailyTotals = weeklyTotals,
                    eventsInRange = cachedWeeklyEvents
                )

                val periodSummary = when (period) {
                    ScrollStatsPeriod.DAILY -> {
                        val todayEvents = cachedWeeklyEvents.filter { it.localDate == today }
                        ScrollIntelligenceStatsCalculator.buildPeriodSummary(
                            period = ScrollStatsPeriod.DAILY,
                            endDate = today,
                            dailyTotals = listOf(com.getabreak.app.data.DailyReelTotal(today, todayCount)),
                            eventsInRange = todayEvents
                        )
                    }
                    ScrollStatsPeriod.WEEKLY -> weeklySummary
                    ScrollStatsPeriod.MONTHLY -> ScrollIntelligenceStatsCalculator.buildPeriodSummary(
                        period = ScrollStatsPeriod.MONTHLY,
                        endDate = today,
                        dailyTotals = monthlyTotals,
                        eventsInRange = cachedMonthlyEvents
                    )
                }

                val hasOverlayPerm = FloatingCounterController.hasOverlayPermission(application)
                val serviceConnected = diagnostics.isServiceConnected ||
                    AccessibilityServiceController.isEnabledInSettings(application)
                val mascotState = PenguinMascotController.shared.computeState(
                    combinedDailyCount = todayCount,
                    dailyTarget = target,
                    isPermissionDisabled = !serviceConnected,
                    isBlocked = blockingDecision.isBlocked || EmergencyBrakeFeature.isBraking(),
                    trackingPaused = diagnostics.isTrackingPaused,
                    goalCompleted = goalCompleted,
                    reducedMotion = PenguinMascotController.isReducedMotionEnabled(application)
                )

                val insights = ScrollIntelligenceStatsCalculator.buildInsights(
                    todayCount = todayCount,
                    combinedTarget = target,
                    confirmedToday = confirmedToday,
                    estimatedToday = estimatedToday,
                    todaySessions = sessions,
                    weeklySummary = weeklySummary
                )

                ScrollIntelligenceUiState(
                    isLoading = false,
                    selectedPeriod = period,
                    combinedTodayCount = todayCount,
                    combinedDailyTarget = target,
                    remainingAllowance = remaining,
                    isGoalCompleted = goalCompleted,
                    confirmedTodayCount = confirmedToday,
                    estimatedTodayCount = estimatedToday,
                    todaySessionCount = sessions.size,
                    totalSessionDurationMs = totalDuration,
                    averageSessionDurationMs = avgDuration,
                    longestSessionDurationMs = longestDuration,
                    activeSessionId = detectionState.activeSessionId,
                    activePackage = detectionState.activePackage,
                    todaySessions = sessions,
                    appRows = appRows,
                    periodSummary = periodSummary,
                    insights = insights,
                    mascotState = mascotState,
                    isServiceConnected = diagnostics.isServiceConnected,
                    isTrackingPaused = diagnostics.isTrackingPaused,
                    hasOverlayPermission = hasOverlayPerm,
                    floatingCounterConfig = fcConfig,
                    blockingConfig = blockingConfig,
                    blockingDecision = blockingDecision,
                    isCommitmentPasswordProtected = CommitmentPasswordFeature.isActivated &&
                        CommitmentPasswordFeature.isPasswordSet(application) &&
                        !CommitmentPasswordFeature.isSessionUnlocked(),
                    diagnostics = diagnostics.perPackage
                )
            }.collect { state ->
                _uiState.value = state
            }
        }
    }

    fun selectPeriod(period: ScrollStatsPeriod) {
        selectedPeriod.value = period
        refreshRangeEvents()
    }

    fun setTrackingPaused(paused: Boolean) {
        detectionCoordinator.setTrackingPaused(paused)
    }

    fun setPackageTracked(packageName: String, tracked: Boolean) {
        ScrollIntelligenceSettings.setPackageTracked(packageName, tracked)
    }

    fun updateCombinedDailyTarget(target: Int) {
        ScrollIntelligenceSettings.updateCombinedDailyTarget(target)
        persistTodayGoal()
    }

    fun updatePerAppLimit(packageName: String, limit: Int?) {
        ScrollIntelligenceSettings.updatePerAppLimit(packageName, limit)
        persistTodayGoal()
    }

    fun resetGoals() {
        ScrollIntelligenceSettings.resetGoalsToDefault()
        persistTodayGoal()
    }

    fun markGoalCompletedToday() {
        val current = _uiState.value
        viewModelScope.launch(Dispatchers.IO) {
            val today = LocalDate.now()
            val config = ScrollIntelligenceSettings.snapshot()
            repository.upsertGoal(
                DailyGoal(
                    date = today,
                    combinedTarget = config.combinedDailyTarget,
                    perAppTargetsJson = ScrollIntelligenceSettings.perAppLimitsAsJson(),
                    isCompleted = true,
                    totalDetectedAtCompletion = current.combinedTodayCount
                )
            )
            PenguinMascotController.shared.triggerGoalCompleted()
            ScrollNotificationDispatcher.notifyGoalCompletedIfNeeded(
                context = application,
                today = today,
                isGoalCompleted = true,
                todayCount = current.combinedTodayCount,
                dailyTarget = config.combinedDailyTarget
            )
            val goals = repository.getGoalsInRange(today.minusDays(60), today)
            val totals = repository.getEventsInRange(today.minusDays(60), today)
                .groupBy { it.localDate }
                .map { (d, evs) -> com.getabreak.app.data.DailyReelTotal(d, evs.size) }
            val summary = HabitProgressCalculator.evaluate(
                today = today,
                goals = goals,
                dailyTotals = totals,
                fallbackDailyTarget = config.combinedDailyTarget
            )
            if (summary.currentStreak in com.getabreak.app.scrollintelligence.notifications.ScrollNotificationPolicy.STREAK_MILESTONES) {
                PenguinMascotController.shared.triggerStreakAchieved()
                ScrollNotificationDispatcher.notifyStreakMilestoneIfNeeded(
                    context = application,
                    currentStreak = summary.currentStreak
                )
            }
        }
    }

    fun setFloatingCounterEnabled(enabled: Boolean) {
        FloatingCounterSettings.updateEnabled(enabled)
        FloatingCounterController.syncVisibility(application, _uiState.value.activePackage)
    }

    fun setFloatingCounterOpacity(opacity: Float) {
        FloatingCounterSettings.updateOpacity(opacity)
    }

    fun setFloatingCounterHideOnUnsupported(hide: Boolean) {
        FloatingCounterSettings.updateHideOnUnsupportedApps(hide)
        FloatingCounterController.syncVisibility(application, _uiState.value.activePackage)
    }

    fun setFloatingCounterShowProgress(show: Boolean) {
        FloatingCounterSettings.updateShowDailyTargetProgress(show)
    }

    // --- Phase 6: Blocking actions ---

    fun setBlockingEnabled(enabled: Boolean) {
        ScrollIntelligenceSettings.setBlockingEnabled(enabled)
        syncBlockingInfrastructure()
    }

    fun setDefaultBlockingMode(mode: ScrollBlockingMode) {
        ScrollIntelligenceSettings.setDefaultBlockingMode(mode)
        syncBlockingInfrastructure()
    }

    fun setPackageBlockingEnabled(packageName: String, enabled: Boolean) {
        ScrollIntelligenceSettings.setPackageBlockingEnabled(packageName, enabled)
        syncBlockingInfrastructure()
    }

    fun setPackageBlockingMode(packageName: String, mode: ScrollBlockingMode?) {
        ScrollIntelligenceSettings.setPackageBlockingMode(packageName, mode)
        syncBlockingInfrastructure()
    }

    fun setCombinedLimitEnabled(enabled: Boolean) {
        ScrollIntelligenceSettings.setCombinedLimitEnabled(enabled)
        syncBlockingInfrastructure()
    }

    fun setCombinedDailyLimit(limit: Int) {
        ScrollIntelligenceSettings.setCombinedDailyLimit(limit)
        syncBlockingInfrastructure()
    }

    fun setCountEstimatedForBlocking(enabled: Boolean) {
        ScrollIntelligenceSettings.setCountEstimatedForBlocking(enabled)
        syncBlockingInfrastructure()
    }

    fun setFallbackToWholeApp(enabled: Boolean) {
        ScrollIntelligenceSettings.setFallbackToWholeApp(enabled)
        syncBlockingInfrastructure()
    }

    fun startTemporaryBlock(targetKey: String, durationMs: Long) {
        ScrollIntelligenceSettings.startTemporaryBlock(targetKey, durationMs, TrustedClock.now())
        syncBlockingInfrastructure()
    }

    fun clearTemporaryBlock(targetKey: String) {
        ScrollIntelligenceSettings.clearTemporaryBlock(targetKey)
        syncBlockingInfrastructure()
    }

    fun addCombinedSchedule(rule: FeatureScheduleRule) {
        val current = ScrollIntelligenceSettings.blockingSnapshot().combinedSchedules
        ScrollIntelligenceSettings.setCombinedSchedules(current + rule)
        syncBlockingInfrastructure()
    }

    fun removeCombinedSchedule(rule: FeatureScheduleRule) {
        val current = ScrollIntelligenceSettings.blockingSnapshot().combinedSchedules
        ScrollIntelligenceSettings.setCombinedSchedules(current - rule)
        syncBlockingInfrastructure()
    }

    fun addPackageSchedule(packageName: String, rule: FeatureScheduleRule) {
        val current = ScrollIntelligenceSettings.blockingSnapshot().perAppSchedules[packageName].orEmpty()
        ScrollIntelligenceSettings.setPackageSchedules(packageName, current + rule)
        syncBlockingInfrastructure()
    }

    fun removePackageSchedule(packageName: String, rule: FeatureScheduleRule) {
        val current = ScrollIntelligenceSettings.blockingSnapshot().perAppSchedules[packageName].orEmpty()
        ScrollIntelligenceSettings.setPackageSchedules(packageName, current - rule)
        syncBlockingInfrastructure()
    }

    fun setStrictModeEnabled(enabled: Boolean) {
        ScrollIntelligenceSettings.setStrictModeEnabled(enabled)
    }

    fun setStrictModeWaitSeconds(seconds: Int) {
        ScrollIntelligenceSettings.setStrictModeWaitSeconds(seconds)
    }

    fun activateEmergencyOverride(durationMs: Long) {
        ScrollIntelligenceSettings.activateEmergencyOverride(durationMs, TrustedClock.now())
        syncBlockingInfrastructure()
    }

    fun cancelEmergencyOverride() {
        ScrollIntelligenceSettings.cancelEmergencyOverride()
        syncBlockingInfrastructure()
    }

    fun setEmergencyOverrideDurationMs(durationMs: Long) {
        ScrollIntelligenceSettings.setEmergencyOverrideDurationMs(durationMs)
    }

    private fun syncBlockingInfrastructure() {
        ScrollIntelligenceBlockingEnforcer.reevaluateForeground(
            application,
            detectionCoordinator.state.value
        )
        runCatching { ServiceReliabilityScheduler.scheduleNextScheduleBoundary(application) }
            .onFailure { Timber.w(it, "Could not schedule next Scroll Intelligence boundary") }
    }

    private fun persistTodayGoal() {
        viewModelScope.launch(Dispatchers.IO) {
            val today = LocalDate.now()
            val config = ScrollIntelligenceSettings.snapshot()
            repository.upsertGoal(
                DailyGoal(
                    date = today,
                    combinedTarget = config.combinedDailyTarget,
                    perAppTargetsJson = ScrollIntelligenceSettings.perAppLimitsAsJson(),
                    isCompleted = _uiState.value.isGoalCompleted,
                    totalDetectedAtCompletion = _uiState.value.combinedTodayCount
                )
            )
        }
    }
}
