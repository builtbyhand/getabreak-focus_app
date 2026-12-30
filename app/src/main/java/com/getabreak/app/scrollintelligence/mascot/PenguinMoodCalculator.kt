package com.getabreak.app.scrollintelligence.mascot

import kotlin.math.abs

/**
 * Pure, deterministic calculator for [PenguinMascotState], continuous `moodProgress`,
 * landmark classification, and contextual expression priority resolution.
 */
object PenguinMoodCalculator {

    /**
     * Computes normalized `moodProgress` in `[0.0f, 1.2f]` from combined daily count and target.
     * Safely returns `0.0f` when [dailyTarget] is null or `<= 0`.
     */
    fun calculateMoodProgress(
        combinedDailyCount: Int,
        dailyTarget: Int?
    ): Float {
        if (dailyTarget == null || dailyTarget <= 0 || combinedDailyCount <= 0) {
            return PenguinRiveContract.MIN_MOOD_PROGRESS
        }
        val raw = combinedDailyCount.toFloat() / dailyTarget.toFloat()
        return raw.coerceIn(
            PenguinRiveContract.MIN_MOOD_PROGRESS,
            PenguinRiveContract.MAX_MOOD_PROGRESS
        )
    }

    /**
     * Maps a normalized [moodProgress] to its visual landmark.
     */
    fun landmarkFor(moodProgress: Float): PenguinMoodLandmark {
        val clamped = moodProgress.coerceIn(
            PenguinRiveContract.MIN_MOOD_PROGRESS,
            PenguinRiveContract.MAX_MOOD_PROGRESS
        )
        return when {
            clamped < 0.20f -> PenguinMoodLandmark.RELAXED
            clamped < 0.40f -> PenguinMoodLandmark.UNIMPRESSED
            clamped < 0.60f -> PenguinMoodLandmark.TENSE
            clamped < 0.80f -> PenguinMoodLandmark.ANGRY
            clamped <= 1.00f -> PenguinMoodLandmark.EXHAUSTED
            else -> PenguinMoodLandmark.OVERWHELMED
        }
    }

    /**
     * Smoothly steps [current] toward [target] to avoid jitter when accessibility events
     * fire rapidly. [smoothingFactor] in `(0f, 1f]` controls responsiveness.
     */
    fun smoothStep(
        current: Float,
        target: Float,
        smoothingFactor: Float = 0.25f
    ): Float {
        val clampedTarget = target.coerceIn(
            PenguinRiveContract.MIN_MOOD_PROGRESS,
            PenguinRiveContract.MAX_MOOD_PROGRESS
        )
        val alpha = smoothingFactor.coerceIn(0.01f, 1.0f)
        val next = current + (clampedTarget - current) * alpha
        return if (abs(clampedTarget - next) < 0.002f) clampedTarget else next
    }

    /**
     * Resolves the highest-priority [PenguinExpression] from all active contextual signals.
     */
    fun resolveExpression(
        combinedDailyCount: Int,
        isPermissionDisabled: Boolean = false,
        isBlocked: Boolean = false,
        isTakingBreak: Boolean = false,
        trackingPaused: Boolean = false,
        newPersonalBest: Boolean = false,
        streakAchieved: Boolean = false,
        goalCompleted: Boolean = false
    ): PenguinExpression {
        val candidates = buildList {
            if (isPermissionDisabled) add(PenguinExpression.PERMISSION_DISABLED)
            if (isBlocked) add(PenguinExpression.BLOCKING_ACTIVE)
            if (isTakingBreak) add(PenguinExpression.BREAK_SCREEN)
            if (trackingPaused) add(PenguinExpression.TRACKING_PAUSED)
            if (newPersonalBest) add(PenguinExpression.NEW_PERSONAL_BEST)
            if (streakAchieved) add(PenguinExpression.STREAK_ACHIEVED)
            if (goalCompleted) add(PenguinExpression.GOAL_ACHIEVED)
            if (combinedDailyCount <= 0) add(PenguinExpression.NO_SCROLLING)
            add(PenguinExpression.NORMAL_MOOD)
        }
        return candidates.maxBy { it.priority }
    }

    fun buildState(
        combinedDailyCount: Int,
        dailyTarget: Int?,
        isPermissionDisabled: Boolean = false,
        isBlocked: Boolean = false,
        isTakingBreak: Boolean = false,
        trackingPaused: Boolean = false,
        newPersonalBest: Boolean = false,
        streakAchieved: Boolean = false,
        goalCompleted: Boolean = false,
        reducedMotion: Boolean = false
    ): PenguinMascotState {
        val progress = calculateMoodProgress(combinedDailyCount, dailyTarget)
        val expression = resolveExpression(
            combinedDailyCount = combinedDailyCount,
            isPermissionDisabled = isPermissionDisabled,
            isBlocked = isBlocked,
            isTakingBreak = isTakingBreak,
            trackingPaused = trackingPaused,
            newPersonalBest = newPersonalBest,
            streakAchieved = streakAchieved,
            goalCompleted = goalCompleted
        )
        return PenguinMascotState(
            moodProgress = progress,
            landmark = landmarkFor(progress),
            activeExpression = expression,
            isTakingBreak = isTakingBreak,
            isBlocked = isBlocked,
            goalCompleted = goalCompleted,
            trackingPaused = trackingPaused,
            isNoScrolling = combinedDailyCount <= 0 && expression == PenguinExpression.NO_SCROLLING,
            isPermissionDisabled = isPermissionDisabled,
            newPersonalBest = newPersonalBest,
            streakAchieved = streakAchieved,
            reducedMotion = reducedMotion
        )
    }
}
