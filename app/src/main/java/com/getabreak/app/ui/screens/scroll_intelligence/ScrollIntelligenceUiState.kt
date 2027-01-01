package com.getabreak.app.ui.screens.scroll_intelligence

import com.getabreak.app.data.ScrollingSession
import com.getabreak.app.scrollintelligence.blocking.ScrollBlockDecision
import com.getabreak.app.scrollintelligence.blocking.ScrollBlockingConfig
import com.getabreak.app.scrollintelligence.mascot.PenguinMascotState
import com.getabreak.app.scrollintelligence.model.PackageDiagnostics
import com.getabreak.app.scrollintelligence.overlay.FloatingCounterConfig
import java.time.LocalDate

enum class ScrollStatsPeriod(val label: String, val dayCount: Long) {
    DAILY("Today", 1L),
    WEEKLY("7 Days", 7L),
    MONTHLY("30 Days", 30L)
}

data class SupportedAppRowState(
    val packageName: String,
    val displayName: String,
    val shortFeedLabel: String,
    val todayCount: Int,
    val dailyLimit: Int?,
    val confirmedToday: Int,
    val estimatedToday: Int,
    val isTracked: Boolean,
    val supportsConfirmedPagerId: Boolean,
    val strategyLimitationsNote: String,
    val isCustom: Boolean = false
)

data class DailyBarPoint(
    val date: LocalDate,
    val count: Int
)

data class AppComparisonItem(
    val packageName: String,
    val displayName: String,
    val count: Int,
    val confirmedCount: Int,
    val estimatedCount: Int
)

data class PeriodSummary(
    val period: ScrollStatsPeriod,
    val totalCount: Int,
    val dailyAverage: Float,
    val highestDay: DailyBarPoint?,
    val lowestDay: DailyBarPoint?,
    val dailyPoints: List<DailyBarPoint>,
    val perAppComparison: List<AppComparisonItem>
)

data class ScrollIntelligenceUiState(
    val isLoading: Boolean = true,
    val selectedPeriod: ScrollStatsPeriod = ScrollStatsPeriod.DAILY,
    val combinedTodayCount: Int = 0,
    val combinedDailyTarget: Int? = 100,
    val remainingAllowance: Int? = 100,
    val isGoalCompleted: Boolean = false,
    val confirmedTodayCount: Int = 0,
    val estimatedTodayCount: Int = 0,
    val todaySessionCount: Int = 0,
    val totalSessionDurationMs: Long = 0L,
    val averageSessionDurationMs: Long = 0L,
    val longestSessionDurationMs: Long = 0L,
    val activeSessionId: String? = null,
    val activePackage: String? = null,
    val todaySessions: List<ScrollingSession> = emptyList(),
    val appRows: List<SupportedAppRowState> = emptyList(),
    val periodSummary: PeriodSummary = PeriodSummary(
        period = ScrollStatsPeriod.DAILY,
        totalCount = 0,
        dailyAverage = 0f,
        highestDay = null,
        lowestDay = null,
        dailyPoints = emptyList(),
        perAppComparison = emptyList()
    ),
    val insights: List<String> = emptyList(),
    val mascotState: PenguinMascotState = PenguinMascotState(),
    val isServiceConnected: Boolean = false,
    val isTrackingPaused: Boolean = false,
    val hasOverlayPermission: Boolean = false,
    val floatingCounterConfig: FloatingCounterConfig = FloatingCounterConfig(),
    val blockingConfig: ScrollBlockingConfig = ScrollBlockingConfig(),
    val blockingDecision: ScrollBlockDecision = ScrollBlockDecision(),
    val isCommitmentPasswordProtected: Boolean = false,
    val diagnostics: Map<String, PackageDiagnostics> = emptyMap(),
    val errorMessage: String? = null
)
