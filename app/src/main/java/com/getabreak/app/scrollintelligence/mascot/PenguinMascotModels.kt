package com.getabreak.app.scrollintelligence.mascot

/**
 * Pip's 10 discrete mood/reaction states.
 */
enum class PipMood(val id: Int) {
    CALM(0),
    HAPPY(1),
    EXCITED(2),
    SAD(3),
    ANGRY(4),
    SURPRISED(5),
    LOVE(6),
    SLEEPY(7),
    CURIOUS(8),
    NERVOUS(9);

    companion object {
        fun fromId(id: Int): PipMood = entries.firstOrNull { it.id == id } ?: CALM
    }
}

/**
 * Visual landmarks along the continuous [0.0f, 1.2f] `moodProgress` axis.
 */
enum class PenguinMoodLandmark {
    RELAXED,      // 0% - 20%
    UNIMPRESSED,  // 20% - 40%
    TENSE,        // 40% - 60%
    ANGRY,        // 60% - 80%
    EXHAUSTED,    // 80% - 100%
    OVERWHELMED   // > 100% (up to 1.2f)
}

/**
 * Contextual expressions that temporarily or situationally override the baseline
 * scrolling mood without destroying the underlying `moodProgress`.
 */
enum class PenguinExpression(val priority: Int) {
    PERMISSION_DISABLED(priority = 100),
    BLOCKING_ACTIVE(priority = 90),
    BREAK_SCREEN(priority = 80),
    TRACKING_PAUSED(priority = 70),
    NEW_PERSONAL_BEST(priority = 60),
    STREAK_ACHIEVED(priority = 50),
    GOAL_ACHIEVED(priority = 40),
    APPROACHING_GOAL(priority = 35),
    RETURNING_AFTER_MISSED_DAY(priority = 30),
    CONSISTENT_PROGRESS(priority = 25),
    NO_SCROLLING(priority = 20),
    NORMAL_MOOD(priority = 0)
}

/**
 * Resolved immutable mascot state consumed by [PenguinMascot] and overlays/screens.
 */
data class PenguinMascotState(
    val moodProgress: Float = 0.0f,
    val landmark: PenguinMoodLandmark = PenguinMoodLandmark.RELAXED,
    val activeExpression: PenguinExpression = PenguinExpression.NO_SCROLLING,
    val pipMood: PipMood = PipMood.HAPPY,
    val reactNonce: Long = 0L,
    val isTakingBreak: Boolean = false,
    val isBlocked: Boolean = false,
    val goalCompleted: Boolean = false,
    val trackingPaused: Boolean = false,
    val isNoScrolling: Boolean = true,
    val isPermissionDisabled: Boolean = false,
    val newPersonalBest: Boolean = false,
    val streakAchieved: Boolean = false,
    val reducedMotion: Boolean = false
)
