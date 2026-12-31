package com.getabreak.app.scrollintelligence.mascot

/**
 * Decorative overlay active for a given [PipMood].
 */
enum class PipDeco {
    NONE,
    SPARKLES,
    HEARTS,
    TEAR,
    ANGRY_MARKS,
    SLEEP,
    CURIOUS,
    SWEAT
}

/**
 * Rig pose values for Pip the Penguin, matching `penguin-mascot/scene.rml`
 * on a 512x600 artboard with `BodyRig` origin at (256, 420).
 */
data class PipPose(
    val bodyRotationRad: Float = 0f,
    val leftBrowOpacity: Float = 0f,
    val leftBrowY: Float = 198f,
    val leftBrowRotationRad: Float = 0f,
    val rightBrowOpacity: Float = 0f,
    val rightBrowY: Float = 198f,
    val rightBrowRotationRad: Float = 0f,
    val blushAlpha: Float = 0.25f,
    val beakScaleX: Float = 1f,
    val beakScaleY: Float = 1f,
    val leftEyeScaleX: Float = 1f,
    val leftEyeScaleY: Float = 1f,
    val rightEyeScaleX: Float = 1f,
    val rightEyeScaleY: Float = 1f,
    val eyelidScaleY: Float = 0.02f,
    val rightWingRotationRad: Float = 0f,
    val leftWingRotationRad: Float = 0f,
    val deco: PipDeco = PipDeco.NONE
)

/**
 * Pose lookup table matching the 10 `LinearAnimation` states in `penguin-mascot/scene.rml`.
 */
object PipPoses {

    fun forMood(mood: PipMood): PipPose = when (mood) {
        PipMood.CALM -> PipPose(
            bodyRotationRad = 0f,
            leftBrowOpacity = 0f,
            leftBrowY = 198f,
            leftBrowRotationRad = 0f,
            rightBrowOpacity = 0f,
            rightBrowY = 198f,
            rightBrowRotationRad = 0f,
            blushAlpha = 0.25f,
            beakScaleX = 1f,
            beakScaleY = 1f,
            leftEyeScaleX = 1f,
            leftEyeScaleY = 1f,
            rightEyeScaleX = 1f,
            rightEyeScaleY = 1f,
            eyelidScaleY = 0.02f,
            rightWingRotationRad = 0f,
            leftWingRotationRad = 0f,
            deco = PipDeco.NONE
        )

        PipMood.HAPPY -> PipPose(
            bodyRotationRad = -0.03f,
            leftBrowOpacity = 1f,
            leftBrowY = 192f,
            leftBrowRotationRad = -0.14f,
            rightBrowOpacity = 1f,
            rightBrowY = 192f,
            rightBrowRotationRad = 0.14f,
            blushAlpha = 0.65f,
            beakScaleX = 1.08f,
            beakScaleY = 0.9f,
            leftEyeScaleX = 1.05f,
            leftEyeScaleY = 0.85f,
            rightEyeScaleX = 1.05f,
            rightEyeScaleY = 0.85f,
            eyelidScaleY = 0.02f,
            rightWingRotationRad = -0.18f,
            leftWingRotationRad = 0.18f,
            deco = PipDeco.SPARKLES
        )

        PipMood.EXCITED -> PipPose(
            bodyRotationRad = 0f,
            leftBrowOpacity = 1f,
            leftBrowY = 188f,
            leftBrowRotationRad = -0.18f,
            rightBrowOpacity = 1f,
            rightBrowY = 188f,
            rightBrowRotationRad = 0.18f,
            blushAlpha = 0.7f,
            beakScaleX = 1.15f,
            beakScaleY = 1.2f,
            leftEyeScaleX = 1.18f,
            leftEyeScaleY = 1.18f,
            rightEyeScaleX = 1.18f,
            rightEyeScaleY = 1.18f,
            eyelidScaleY = 0.02f,
            rightWingRotationRad = -0.38f,
            leftWingRotationRad = 0.38f,
            deco = PipDeco.SPARKLES
        )

        PipMood.SAD -> PipPose(
            bodyRotationRad = -0.04f,
            leftBrowOpacity = 1f,
            leftBrowY = 196f,
            leftBrowRotationRad = -0.25f,
            rightBrowOpacity = 1f,
            rightBrowY = 196f,
            rightBrowRotationRad = 0.25f,
            blushAlpha = 0.2f,
            beakScaleX = 0.9f,
            beakScaleY = 0.8f,
            leftEyeScaleX = 0.88f,
            leftEyeScaleY = 0.82f,
            rightEyeScaleX = 0.88f,
            rightEyeScaleY = 0.82f,
            eyelidScaleY = 0.02f,
            rightWingRotationRad = 0.14f,
            leftWingRotationRad = -0.14f,
            deco = PipDeco.TEAR
        )

        PipMood.ANGRY -> PipPose(
            bodyRotationRad = 0.04f,
            leftBrowOpacity = 1f,
            leftBrowY = 202f,
            leftBrowRotationRad = 0.36f,
            rightBrowOpacity = 1f,
            rightBrowY = 202f,
            rightBrowRotationRad = -0.36f,
            blushAlpha = 0.55f,
            beakScaleX = 1.05f,
            beakScaleY = 0.78f,
            leftEyeScaleX = 0.9f,
            leftEyeScaleY = 0.72f,
            rightEyeScaleX = 0.9f,
            rightEyeScaleY = 0.72f,
            eyelidScaleY = 0.02f,
            rightWingRotationRad = -0.22f,
            leftWingRotationRad = 0.22f,
            deco = PipDeco.ANGRY_MARKS
        )

        PipMood.SURPRISED -> PipPose(
            bodyRotationRad = 0f,
            leftBrowOpacity = 1f,
            leftBrowY = 184f,
            leftBrowRotationRad = -0.15f,
            rightBrowOpacity = 1f,
            rightBrowY = 184f,
            rightBrowRotationRad = 0.15f,
            blushAlpha = 0.3f,
            beakScaleX = 0.65f,
            beakScaleY = 1.15f,
            leftEyeScaleX = 1.25f,
            leftEyeScaleY = 1.25f,
            rightEyeScaleX = 1.25f,
            rightEyeScaleY = 1.25f,
            eyelidScaleY = 0.02f,
            rightWingRotationRad = -0.4f,
            leftWingRotationRad = 0.4f,
            deco = PipDeco.SPARKLES
        )

        PipMood.LOVE -> PipPose(
            bodyRotationRad = 0.05f,
            leftBrowOpacity = 1f,
            leftBrowY = 194f,
            leftBrowRotationRad = -0.12f,
            rightBrowOpacity = 1f,
            rightBrowY = 194f,
            rightBrowRotationRad = 0.12f,
            blushAlpha = 0.85f,
            beakScaleX = 1.05f,
            beakScaleY = 0.95f,
            leftEyeScaleX = 1.1f,
            leftEyeScaleY = 1.1f,
            rightEyeScaleX = 1.1f,
            rightEyeScaleY = 1.1f,
            eyelidScaleY = 0.02f,
            rightWingRotationRad = -0.25f,
            leftWingRotationRad = 0.25f,
            deco = PipDeco.HEARTS
        )

        PipMood.SLEEPY -> PipPose(
            bodyRotationRad = 0.06f,
            leftBrowOpacity = 1f,
            leftBrowY = 202f,
            leftBrowRotationRad = 0f,
            rightBrowOpacity = 1f,
            rightBrowY = 202f,
            rightBrowRotationRad = 0f,
            blushAlpha = 0.2f,
            beakScaleX = 0.9f,
            beakScaleY = 0.7f,
            leftEyeScaleX = 1f,
            leftEyeScaleY = 1f,
            rightEyeScaleX = 1f,
            rightEyeScaleY = 1f,
            eyelidScaleY = 0.88f,
            rightWingRotationRad = 0.05f,
            leftWingRotationRad = -0.05f,
            deco = PipDeco.SLEEP
        )

        PipMood.CURIOUS -> PipPose(
            bodyRotationRad = 0.1f,
            leftBrowOpacity = 1f,
            leftBrowY = 188f,
            leftBrowRotationRad = -0.2f,
            rightBrowOpacity = 1f,
            rightBrowY = 198f,
            rightBrowRotationRad = 0.06f,
            blushAlpha = 0.25f,
            beakScaleX = 0.95f,
            beakScaleY = 0.95f,
            leftEyeScaleX = 1.1f,
            leftEyeScaleY = 1.1f,
            rightEyeScaleX = 0.9f,
            rightEyeScaleY = 0.9f,
            eyelidScaleY = 0.02f,
            rightWingRotationRad = -0.1f,
            leftWingRotationRad = -0.05f,
            deco = PipDeco.CURIOUS
        )

        PipMood.NERVOUS -> PipPose(
            bodyRotationRad = 0f,
            leftBrowOpacity = 1f,
            leftBrowY = 194f,
            leftBrowRotationRad = -0.22f,
            rightBrowOpacity = 1f,
            rightBrowY = 194f,
            rightBrowRotationRad = 0.22f,
            blushAlpha = 0.35f,
            beakScaleX = 0.85f,
            beakScaleY = 0.75f,
            leftEyeScaleX = 1.15f,
            leftEyeScaleY = 1.15f,
            rightEyeScaleX = 1.15f,
            rightEyeScaleY = 1.15f,
            eyelidScaleY = 0.02f,
            rightWingRotationRad = 0.08f,
            leftWingRotationRad = -0.08f,
            deco = PipDeco.SWEAT
        )
    }
}
