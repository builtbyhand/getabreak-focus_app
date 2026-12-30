package com.getabreak.app.ui.screens.progress

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.getabreak.app.data.DailyGoal
import com.getabreak.app.data.DailyReelTotal
import com.getabreak.app.data.repository.ScrollIntelligenceRepository
import com.getabreak.app.scrollintelligence.ScrollIntelligenceConfig
import com.getabreak.app.scrollintelligence.ScrollIntelligenceSettings
import com.getabreak.app.scrollintelligence.detection.DetectionCoordinator
import com.getabreak.app.scrollintelligence.habits.HabitProgressCalculator
import com.getabreak.app.scrollintelligence.habits.HabitProgressSummary
import com.getabreak.app.scrollintelligence.mascot.PenguinMascotController
import com.getabreak.app.scrollintelligence.mascot.PenguinMascotState
import com.getabreak.app.scrollintelligence.model.DetectionState
import com.getabreak.app.system_integration.AccessibilityServiceController
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

data class ProgressUiState(
    val isLoading: Boolean = true,
    val summary: HabitProgressSummary = HabitProgressSummary(),
    val todayCount: Int = 0,
    val todayTarget: Int = 100,
    val mascotState: PenguinMascotState = PenguinMascotState(),
    val mascotCaption: String = "Track Reels to build your daily streak."
)

@HiltViewModel
class ProgressViewModel @Inject constructor(
    private val application: Application,
    private val repository: ScrollIntelligenceRepository,
    private val detectionCoordinator: DetectionCoordinator
) : AndroidViewModel(application) {

    private val _uiState = MutableStateFlow(ProgressUiState())
    val uiState: StateFlow<ProgressUiState> = _uiState.asStateFlow()

    init {
        observeProgress()
    }

    private fun observeProgress() {
        val today = LocalDate.now()
        viewModelScope.launch {
            combine(
                repository.observeRecentGoals(60),
                repository.observeDailyTotalsInRange(today.minusDays(59), today),
                repository.observeCombinedCountForDate(today),
                detectionCoordinator.state,
                ScrollIntelligenceSettings.config
            ) { goals, totals, persistedToday, detectionState, siConfig ->
                @Suppress("UNCHECKED_CAST")
                val goalList = goals as List<DailyGoal>
                @Suppress("UNCHECKED_CAST")
                val totalList = totals as List<DailyReelTotal>
                val det = detectionState as DetectionState
                val cfg = siConfig as ScrollIntelligenceConfig

                val todayCount = maxOf(persistedToday as Int, det.combinedDailyCount)
                val mergedTotals = totalList.filter { it.localDate != today } +
                    listOf(DailyReelTotal(today, todayCount))

                val summary = HabitProgressCalculator.evaluate(
                    today = today,
                    goals = goalList,
                    dailyTotals = mergedTotals,
                    fallbackDailyTarget = cfg.combinedDailyTarget
                )

                val target = cfg.combinedDailyTarget.takeIf { it > 0 }
                val goalCompleted = goalList.firstOrNull { it.date == today }?.isCompleted == true
                val approachingGoal = target != null && todayCount >= (target * 0.8f).toInt() && todayCount < target
                val serviceConnected = AccessibilityServiceController.isEnabledInSettings(application)

                val mascotState = PenguinMascotController.shared.computeState(
                    combinedDailyCount = todayCount,
                    dailyTarget = target,
                    isPermissionDisabled = !serviceConnected,
                    trackingPaused = det.isTrackingPaused,
                    goalCompleted = goalCompleted,
                    approachingGoal = approachingGoal,
                    returningAfterMissedDay = summary.isReturningAfterMissedDay,
                    makingConsistentProgress = summary.isMakingConsistentProgress,
                    reducedMotion = PenguinMascotController.isReducedMotionEnabled(application)
                )

                val caption = when {
                    goalCompleted -> "Daily goal completed! Streak: ${summary.currentStreak} days."
                    summary.currentStreak >= 3 -> "Consistent progress — ${summary.currentStreak}-day streak active."
                    summary.isReturningAfterMissedDay -> "Fresh start today. Stay within your target to rebuild your streak."
                    approachingGoal -> "Approaching today's target ($todayCount / ${target ?: 0})."
                    summary.history.isEmpty() -> "No goal history recorded yet."
                    else -> "Today: $todayCount / ${target ?: 0} Reels."
                }

                ProgressUiState(
                    isLoading = false,
                    summary = summary,
                    todayCount = todayCount,
                    todayTarget = cfg.combinedDailyTarget,
                    mascotState = mascotState,
                    mascotCaption = caption
                )
            }.collect { _uiState.value = it }
        }
    }
}
