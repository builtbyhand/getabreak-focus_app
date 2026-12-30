package com.getabreak.app.scrollintelligence.mascot

/**
 * Visual landmarks along the continuous [0.0f, 1.2f] `moodProgress` axis.
 * These are continuous animation landmarks, not discrete static image swaps.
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
    NO_SCROLLING(priority = 20),
    NORMAL_MOOD(priority = 0)
}

/**
 * Exact Rive State Machine contract for `penguin_mascot.riv`.
 */
object PenguinRiveContract {
    const val RAW_RESOURCE_NAME = "penguin_mascot"
    const val STATE_MACHINE_NAME = "PenguinStateMachine"
    const val ARTBOARD_NAME = "Penguin"

    // Core continuous & primary state inputs
    const val INPUT_MOOD_PROGRESS = "moodProgress"       // Number: 0.0 .. 1.2
    const val INPUT_IS_TAKING_BREAK = "isTakingBreak"    // Boolean
    const val INPUT_IS_BLOCKED = "isBlocked"             // Boolean
    const val INPUT_GOAL_COMPLETED = "goalCompleted"     // Boolean
    const val INPUT_TRACKING_PAUSED = "trackingPaused"   // Boolean

    // Extended contextual inputs
    const val INPUT_IS_NO_SCROLLING = "isNoScrolling"    // Boolean
    const val INPUT_PERMISSION_DISABLED = "isPermissionDisabled" // Boolean
    const val INPUT_NEW_PERSONAL_BEST = "newPersonalBest" // Boolean
    const val INPUT_STREAK_ACHIEVED = "streakAchieved"   // Boolean

    const val MIN_MOOD_PROGRESS = 0.0f
    const val MAX_MOOD_PROGRESS = 1.2f
}

/**
 * Resolved immutable mascot state consumed by [PenguinRiveMascot] and overlays/screens.
 */
data class PenguinMascotState(
    val moodProgress: Float = 0.0f,
    val landmark: PenguinMoodLandmark = PenguinMoodLandmark.RELAXED,
    val activeExpression: PenguinExpression = PenguinExpression.NO_SCROLLING,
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
