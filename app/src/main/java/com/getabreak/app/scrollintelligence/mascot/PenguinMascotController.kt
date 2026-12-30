package com.getabreak.app.scrollintelligence.mascot

import android.content.Context
import android.provider.Settings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Manages transient contextual mascot expressions (such as new personal best or streak achieved)
 * with bounded lifetimes so they temporarily override the baseline mood and then smoothly
 * return to [PenguinExpression.NORMAL_MOOD].
 */
class PenguinMascotController(
    private val nowMs: () -> Long = { System.currentTimeMillis() }
) {
    private var personalBestUntilMs: Long = 0L
    private var streakAchievedUntilMs: Long = 0L

    private val _transientTick = MutableStateFlow(0L)
    val transientTick: StateFlow<Long> = _transientTick.asStateFlow()

    fun triggerNewPersonalBest(durationMs: Long = DEFAULT_TRANSIENT_MS) {
        personalBestUntilMs = nowMs() + durationMs
        _transientTick.value = nowMs()
    }

    fun triggerStreakAchieved(durationMs: Long = DEFAULT_TRANSIENT_MS) {
        streakAchievedUntilMs = nowMs() + durationMs
        _transientTick.value = nowMs()
    }

    fun triggerGoalCompleted() {
        _transientTick.value = nowMs()
    }

    fun isNewPersonalBestActive(): Boolean = nowMs() < personalBestUntilMs

    fun isStreakAchievedActive(): Boolean = nowMs() < streakAchievedUntilMs

    fun computeState(
        combinedDailyCount: Int,
        dailyTarget: Int?,
        isPermissionDisabled: Boolean = false,
        isBlocked: Boolean = false,
        isTakingBreak: Boolean = false,
        trackingPaused: Boolean = false,
        goalCompleted: Boolean = false,
        approachingGoal: Boolean = false,
        returningAfterMissedDay: Boolean = false,
        makingConsistentProgress: Boolean = false,
        reducedMotion: Boolean = false
    ): PenguinMascotState = PenguinMoodCalculator.buildState(
        combinedDailyCount = combinedDailyCount,
        dailyTarget = dailyTarget,
        isPermissionDisabled = isPermissionDisabled,
        isBlocked = isBlocked,
        isTakingBreak = isTakingBreak,
        trackingPaused = trackingPaused,
        newPersonalBest = isNewPersonalBestActive(),
        streakAchieved = isStreakAchievedActive(),
        goalCompleted = goalCompleted,
        approachingGoal = approachingGoal,
        returningAfterMissedDay = returningAfterMissedDay,
        makingConsistentProgress = makingConsistentProgress,
        reducedMotion = reducedMotion,
        reactNonce = _transientTick.value
    )

    companion object {
        const val DEFAULT_TRANSIENT_MS = 6_000L

        val shared = PenguinMascotController()

        fun isReducedMotionEnabled(context: Context): Boolean {
            val scale = runCatching {
                Settings.Global.getFloat(
                    context.contentResolver,
                    Settings.Global.ANIMATOR_DURATION_SCALE,
                    1.0f
                )
            }.getOrDefault(1.0f)
            return scale == 0f
        }
    }
}
