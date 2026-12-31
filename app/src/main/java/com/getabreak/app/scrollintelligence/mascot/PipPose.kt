package com.getabreak.app.scrollintelligence.mascot

import kotlin.math.sqrt

/**
 * Continuous rig pose for Pip the Penguin on a 512x512 kawaii chibi artboard.
 * Every visual dimension is numeric so mood transitions interpolate smoothly without hard cuts.
 */
data class PipPose(
    // Eyes & lids
    val leftEyeScaleX: Float = 1f,
    val leftEyeScaleY: Float = 1f,
    val rightEyeScaleX: Float = 1f,
    val rightEyeScaleY: Float = 1f,
    val pupilScale: Float = 1f,
    val pupilOffsetX: Float = 0f,
    val pupilOffsetY: Float = 0f,
    val highlightScale: Float = 1f,
    val starHighlightAlpha: Float = 0f,
    val happyArcAmount: Float = 0f,
    val sleepyArcAmount: Float = 0f,
    val upperLidCover: Float = 0f,
    val upperLidTiltRad: Float = 0f,
    val lowerLidWaterAlpha: Float = 0f,

    // Brows
    val leftBrowOpacity: Float = 0f,
    val rightBrowOpacity: Float = 0f,
    val leftBrowYOffset: Float = 0f,
    val rightBrowYOffset: Float = 0f,
    val leftBrowRotationRad: Float = 0f,
    val rightBrowRotationRad: Float = 0f,
    val browThicknessScale: Float = 1f,
    val furrowCreaseAlpha: Float = 0f,

    // Mouth, beak & cheeks
    val beakScaleX: Float = 1f,
    val beakScaleY: Float = 1f,
    val mouthCurve: Float = 0.45f,
    val mouthOpen: Float = 0f,
    val mouthWidthScale: Float = 1f,
    val mouthWavyAmount: Float = 0f,
    val mouthCrookedTilt: Float = 0f,
    val teethAlpha: Float = 0f,
    val tongueAlpha: Float = 0f,
    val blushAlpha: Float = 0.35f,
    val blushR: Float = 0.97f,
    val blushG: Float = 0.66f,
    val blushB: Float = 0.63f,

    // Face tint (RGB 0..1 + blend alpha clamped to max 0.08 so lobes stay near-white cream)
    val faceTintR: Float = 1f,
    val faceTintG: Float = 0.97f,
    val faceTintB: Float = 0.92f,
    val faceTintAlpha: Float = 0f,

    // Soft translucent flush overlay over cheeks and brow area (alpha at most 0.25)
    val flushR: Float = 0.97f,
    val flushG: Float = 0.66f,
    val flushB: Float = 0.63f,
    val flushAlpha: Float = 0f,

    // Head, body, wings & feet
    val headTiltRad: Float = 0f,
    val headOffsetY: Float = 0f,
    val bodyRotationRad: Float = 0f,
    val bodyScaleX: Float = 1f,
    val bodyScaleY: Float = 1f,
    val bodyOffsetY: Float = 0f,
    val leftWingRotationRad: Float = 0f,
    val rightWingRotationRad: Float = 0f,
    val leftWingRaiseY: Float = 0f,
    val rightWingRaiseY: Float = 0f,
    val leftFootLiftY: Float = 0f,
    val rightFootLiftY: Float = 0f,

    // Effect strengths (0..1)
    val angerMarkStrength: Float = 0f,
    val steamStrength: Float = 0f,
    val tearStrength: Float = 0f,
    val sweatStrength: Float = 0f,
    val sparkleStrength: Float = 0f,
    val confettiStrength: Float = 0f,
    val sleepZzzStrength: Float = 0f,
    val snoreBubbleStrength: Float = 0f,
    val questionMarkStrength: Float = 0f,
    val exclamationStrength: Float = 0f
) {
    fun allFinite(): Boolean = listOf(
        leftEyeScaleX, leftEyeScaleY, rightEyeScaleX, rightEyeScaleY,
        pupilScale, pupilOffsetX, pupilOffsetY, highlightScale, starHighlightAlpha,
        happyArcAmount, sleepyArcAmount, upperLidCover, upperLidTiltRad, lowerLidWaterAlpha,
        leftBrowOpacity, rightBrowOpacity, leftBrowYOffset, rightBrowYOffset,
        leftBrowRotationRad, rightBrowRotationRad, browThicknessScale, furrowCreaseAlpha,
        beakScaleX, beakScaleY, mouthCurve, mouthOpen, mouthWidthScale,
        mouthWavyAmount, mouthCrookedTilt, teethAlpha, tongueAlpha, blushAlpha, blushR, blushG, blushB,
        faceTintR, faceTintG, faceTintB, faceTintAlpha, flushR, flushG, flushB, flushAlpha,
        headTiltRad, headOffsetY,
        bodyRotationRad, bodyScaleX, bodyScaleY, bodyOffsetY,
        leftWingRotationRad, rightWingRotationRad, leftWingRaiseY, rightWingRaiseY,
        leftFootLiftY, rightFootLiftY,
        angerMarkStrength, steamStrength, tearStrength, sweatStrength,
        sparkleStrength, confettiStrength, sleepZzzStrength, snoreBubbleStrength,
        questionMarkStrength, exclamationStrength
    ).all { it.isFinite() }

    /**
     * Resolves the RGB components of the cream face lobes after applying the bounded
     * face tint (`<= 8%`) over `#FFF8EA`.
     */
    fun resolvedFaceRgb(): Triple<Float, Float, Float> {
        val baseR = 1.0f
        val baseG = 248f / 255f
        val baseB = 234f / 255f
        val a = faceTintAlpha.coerceIn(0f, 0.08f)
        return Triple(
            baseR + (faceTintR - baseR) * a,
            baseG + (faceTintG - baseG) * a,
            baseB + (faceTintB - baseB) * a
        )
    }

    /**
     * Euclidean distance over normalized key expressive parameters to verify
     * that every mood is visually distinct.
     */
    fun distanceTo(other: PipPose): Float {
        val diffs = floatArrayOf(
            (leftEyeScaleX - other.leftEyeScaleX) * 2f,
            (leftEyeScaleY - other.leftEyeScaleY) * 2f,
            (rightEyeScaleY - other.rightEyeScaleY) * 2f,
            (pupilScale - other.pupilScale) * 2f,
            (happyArcAmount - other.happyArcAmount) * 2.5f,
            (sleepyArcAmount - other.sleepyArcAmount) * 2.5f,
            (upperLidCover - other.upperLidCover) * 2.5f,
            (upperLidTiltRad - other.upperLidTiltRad) * 2.5f,
            (leftBrowRotationRad - other.leftBrowRotationRad) * 2.5f,
            (rightBrowRotationRad - other.rightBrowRotationRad) * 2.5f,
            (leftBrowYOffset - other.leftBrowYOffset) / 10f,
            (rightBrowYOffset - other.rightBrowYOffset) / 10f,
            (mouthCurve - other.mouthCurve) * 2f,
            (mouthOpen - other.mouthOpen) * 2.5f,
            (mouthWavyAmount - other.mouthWavyAmount) * 2f,
            (teethAlpha - other.teethAlpha) * 2.5f,
            (tongueAlpha - other.tongueAlpha) * 2f,
            (blushAlpha - other.blushAlpha) * 1.5f,
            (faceTintAlpha - other.faceTintAlpha) * 2f,
            (headTiltRad - other.headTiltRad) * 3f,
            (bodyScaleX - other.bodyScaleX) * 4f,
            (leftWingRotationRad - other.leftWingRotationRad) * 1.5f,
            (rightWingRotationRad - other.rightWingRotationRad) * 1.5f,
            (angerMarkStrength - other.angerMarkStrength) * 2.5f,
            (tearStrength - other.tearStrength) * 2.5f,
            (sweatStrength - other.sweatStrength) * 2.5f,
            (sparkleStrength - other.sparkleStrength) * 2f,
            (confettiStrength - other.confettiStrength) * 2f,
            (sleepZzzStrength - other.sleepZzzStrength) * 2.5f,
            (questionMarkStrength - other.questionMarkStrength) * 2.5f,
            (exclamationStrength - other.exclamationStrength) * 2.5f
        )
        var sumSq = 0f
        for (d in diffs) sumSq += d * d
        return sqrt(sumSq)
    }

    /**
     * Distance over posture, flipper, brow, and effect parameters that remain
     * clearly readable at 28dp and 48dp.
     */
    fun smallSizeDistanceTo(other: PipPose): Float {
        val diffs = floatArrayOf(
            (happyArcAmount - other.happyArcAmount) * 2f,
            (sleepyArcAmount - other.sleepyArcAmount) * 2f,
            (upperLidCover - other.upperLidCover) * 2f,
            (headTiltRad - other.headTiltRad) * 4f,
            (bodyOffsetY - other.bodyOffsetY) / 6f,
            (bodyScaleX - other.bodyScaleX) * 5f,
            (leftWingRotationRad - other.leftWingRotationRad) * 1.4f,
            (rightWingRotationRad - other.rightWingRotationRad) * 1.4f,
            (angerMarkStrength - other.angerMarkStrength) * 2.5f,
            (tearStrength - other.tearStrength) * 2.5f,
            (sweatStrength - other.sweatStrength) * 2.5f,
            (sparkleStrength - other.sparkleStrength) * 2f,
            (confettiStrength - other.confettiStrength) * 2f,
            (sleepZzzStrength - other.sleepZzzStrength) * 2.5f,
            (questionMarkStrength - other.questionMarkStrength) * 2.5f,
            (exclamationStrength - other.exclamationStrength) * 2.5f
        )
        var sumSq = 0f
        for (d in diffs) sumSq += d * d
        return sqrt(sumSq)
    }

    companion object {
        fun lerp(a: PipPose, b: PipPose, t: Float): PipPose {
            fun f(x: Float, y: Float) = x + (y - x) * t
            return PipPose(
                leftEyeScaleX = f(a.leftEyeScaleX, b.leftEyeScaleX),
                leftEyeScaleY = f(a.leftEyeScaleY, b.leftEyeScaleY),
                rightEyeScaleX = f(a.rightEyeScaleX, b.rightEyeScaleX),
                rightEyeScaleY = f(a.rightEyeScaleY, b.rightEyeScaleY),
                pupilScale = f(a.pupilScale, b.pupilScale),
                pupilOffsetX = f(a.pupilOffsetX, b.pupilOffsetX),
                pupilOffsetY = f(a.pupilOffsetY, b.pupilOffsetY),
                highlightScale = f(a.highlightScale, b.highlightScale),
                starHighlightAlpha = f(a.starHighlightAlpha, b.starHighlightAlpha),
                happyArcAmount = f(a.happyArcAmount, b.happyArcAmount),
                sleepyArcAmount = f(a.sleepyArcAmount, b.sleepyArcAmount),
                upperLidCover = f(a.upperLidCover, b.upperLidCover),
                upperLidTiltRad = f(a.upperLidTiltRad, b.upperLidTiltRad),
                lowerLidWaterAlpha = f(a.lowerLidWaterAlpha, b.lowerLidWaterAlpha),
                leftBrowOpacity = f(a.leftBrowOpacity, b.leftBrowOpacity),
                rightBrowOpacity = f(a.rightBrowOpacity, b.rightBrowOpacity),
                leftBrowYOffset = f(a.leftBrowYOffset, b.leftBrowYOffset),
                rightBrowYOffset = f(a.rightBrowYOffset, b.rightBrowYOffset),
                leftBrowRotationRad = f(a.leftBrowRotationRad, b.leftBrowRotationRad),
                rightBrowRotationRad = f(a.rightBrowRotationRad, b.rightBrowRotationRad),
                browThicknessScale = f(a.browThicknessScale, b.browThicknessScale),
                furrowCreaseAlpha = f(a.furrowCreaseAlpha, b.furrowCreaseAlpha),
                beakScaleX = f(a.beakScaleX, b.beakScaleX),
                beakScaleY = f(a.beakScaleY, b.beakScaleY),
                mouthCurve = f(a.mouthCurve, b.mouthCurve),
                mouthOpen = f(a.mouthOpen, b.mouthOpen),
                mouthWidthScale = f(a.mouthWidthScale, b.mouthWidthScale),
                mouthWavyAmount = f(a.mouthWavyAmount, b.mouthWavyAmount),
                mouthCrookedTilt = f(a.mouthCrookedTilt, b.mouthCrookedTilt),
                teethAlpha = f(a.teethAlpha, b.teethAlpha),
                tongueAlpha = f(a.tongueAlpha, b.tongueAlpha),
                blushAlpha = f(a.blushAlpha, b.blushAlpha),
                blushR = f(a.blushR, b.blushR),
                blushG = f(a.blushG, b.blushG),
                blushB = f(a.blushB, b.blushB),
                faceTintR = f(a.faceTintR, b.faceTintR),
                faceTintG = f(a.faceTintG, b.faceTintG),
                faceTintB = f(a.faceTintB, b.faceTintB),
                faceTintAlpha = f(a.faceTintAlpha, b.faceTintAlpha),
                flushR = f(a.flushR, b.flushR),
                flushG = f(a.flushG, b.flushG),
                flushB = f(a.flushB, b.flushB),
                flushAlpha = f(a.flushAlpha, b.flushAlpha),
                headTiltRad = f(a.headTiltRad, b.headTiltRad),
                headOffsetY = f(a.headOffsetY, b.headOffsetY),
                bodyRotationRad = f(a.bodyRotationRad, b.bodyRotationRad),
                bodyScaleX = f(a.bodyScaleX, b.bodyScaleX),
                bodyScaleY = f(a.bodyScaleY, b.bodyScaleY),
                bodyOffsetY = f(a.bodyOffsetY, b.bodyOffsetY),
                leftWingRotationRad = f(a.leftWingRotationRad, b.leftWingRotationRad),
                rightWingRotationRad = f(a.rightWingRotationRad, b.rightWingRotationRad),
                leftWingRaiseY = f(a.leftWingRaiseY, b.leftWingRaiseY),
                rightWingRaiseY = f(a.rightWingRaiseY, b.rightWingRaiseY),
                leftFootLiftY = f(a.leftFootLiftY, b.leftFootLiftY),
                rightFootLiftY = f(a.rightFootLiftY, b.rightFootLiftY),
                angerMarkStrength = f(a.angerMarkStrength, b.angerMarkStrength),
                steamStrength = f(a.steamStrength, b.steamStrength),
                tearStrength = f(a.tearStrength, b.tearStrength),
                sweatStrength = f(a.sweatStrength, b.sweatStrength),
                sparkleStrength = f(a.sparkleStrength, b.sparkleStrength),
                confettiStrength = f(a.confettiStrength, b.confettiStrength),
                sleepZzzStrength = f(a.sleepZzzStrength, b.sleepZzzStrength),
                snoreBubbleStrength = f(a.snoreBubbleStrength, b.snoreBubbleStrength),
                questionMarkStrength = f(a.questionMarkStrength, b.questionMarkStrength),
                exclamationStrength = f(a.exclamationStrength, b.exclamationStrength)
            )
        }
    }
}

object PipPoses {
    fun forMood(mood: PipMood): PipPose = when (mood) {
        PipMood.CALM -> PipPose(
            leftEyeScaleX = 1.0f,
            leftEyeScaleY = 1.0f,
            rightEyeScaleX = 1.0f,
            rightEyeScaleY = 1.0f,
            pupilScale = 1.0f,
            highlightScale = 1.0f,
            leftBrowOpacity = 0.0f,
            rightBrowOpacity = 0.0f,
            mouthCurve = 0.45f,
            mouthOpen = 0.0f,
            blushAlpha = 0.35f
        )

        PipMood.HAPPY -> PipPose(
            leftEyeScaleX = 1.05f,
            leftEyeScaleY = 1.05f,
            rightEyeScaleX = 1.05f,
            rightEyeScaleY = 1.05f,
            happyArcAmount = 0.92f,
            highlightScale = 1.1f,
            leftBrowOpacity = 1.0f,
            rightBrowOpacity = 1.0f,
            leftBrowYOffset = -8f,
            rightBrowYOffset = -8f,
            leftBrowRotationRad = -0.18f,
            rightBrowRotationRad = 0.18f,
            beakScaleX = 1.05f,
            beakScaleY = 0.92f,
            mouthCurve = 0.95f,
            mouthOpen = 0.65f,
            mouthWidthScale = 1.15f,
            tongueAlpha = 1.0f,
            blushAlpha = 0.85f,
            faceTintR = 1.0f,
            faceTintG = 0.86f,
            faceTintB = 0.82f,
            faceTintAlpha = 0.06f,
            flushR = 0.97f,
            flushG = 0.66f,
            flushB = 0.63f,
            flushAlpha = 0.14f,
            headTiltRad = -0.04f,
            bodyOffsetY = -6f,
            leftWingRotationRad = -0.65f,
            rightWingRotationRad = 0.65f,
            leftWingRaiseY = -4f,
            rightWingRaiseY = -4f,
            sparkleStrength = 0.65f
        )

        PipMood.EXCITED -> PipPose(
            leftEyeScaleX = 1.12f,
            leftEyeScaleY = 1.12f,
            rightEyeScaleX = 1.12f,
            rightEyeScaleY = 1.12f,
            pupilScale = 1.05f,
            highlightScale = 1.35f,
            starHighlightAlpha = 1.0f,
            leftBrowOpacity = 1.0f,
            rightBrowOpacity = 1.0f,
            leftBrowYOffset = -12f,
            rightBrowYOffset = -12f,
            leftBrowRotationRad = -0.22f,
            rightBrowRotationRad = 0.22f,
            beakScaleX = 1.08f,
            beakScaleY = 0.95f,
            mouthCurve = 1.0f,
            mouthOpen = 0.95f,
            mouthWidthScale = 1.25f,
            tongueAlpha = 1.0f,
            blushAlpha = 0.92f,
            faceTintR = 1.0f,
            faceTintG = 0.88f,
            faceTintB = 0.78f,
            faceTintAlpha = 0.06f,
            flushR = 0.98f,
            flushG = 0.68f,
            flushB = 0.60f,
            flushAlpha = 0.18f,
            bodyScaleX = 0.99f,
            bodyScaleY = 1.02f,
            bodyOffsetY = -10f,
            leftWingRotationRad = -1.95f,
            rightWingRotationRad = 1.95f,
            leftWingRaiseY = -6f,
            rightWingRaiseY = -6f,
            leftFootLiftY = -12f,
            rightFootLiftY = -12f,
            sparkleStrength = 1.0f,
            confettiStrength = 1.0f
        )

        PipMood.SAD -> PipPose(
            leftEyeScaleX = 1.15f,
            leftEyeScaleY = 1.15f,
            rightEyeScaleX = 1.15f,
            rightEyeScaleY = 1.15f,
            pupilScale = 1.15f,
            pupilOffsetY = 0.12f,
            highlightScale = 1.35f,
            lowerLidWaterAlpha = 1.0f,
            leftBrowOpacity = 1.0f,
            rightBrowOpacity = 1.0f,
            leftBrowYOffset = -6f,
            rightBrowYOffset = -6f,
            leftBrowRotationRad = -0.45f,
            rightBrowRotationRad = 0.45f,
            beakScaleX = 0.92f,
            beakScaleY = 0.88f,
            mouthCurve = -0.85f,
            mouthOpen = 0.18f,
            mouthWidthScale = 0.78f,
            blushAlpha = 0.15f,
            blushR = 0.65f,
            blushG = 0.78f,
            blushB = 0.94f,
            faceTintR = 0.75f,
            faceTintG = 0.86f,
            faceTintB = 0.98f,
            faceTintAlpha = 0.07f,
            flushR = 0.56f,
            flushG = 0.76f,
            flushB = 0.96f,
            flushAlpha = 0.18f,
            headTiltRad = -0.09f,
            headOffsetY = 10f,
            bodyScaleX = 1.04f,
            bodyScaleY = 0.94f,
            bodyOffsetY = 6f,
            leftWingRotationRad = 0.14f,
            rightWingRotationRad = -0.14f,
            leftWingRaiseY = 6f,
            rightWingRaiseY = 6f,
            tearStrength = 1.0f
        )

        PipMood.ANGRY -> PipPose(
            leftEyeScaleX = 0.92f,
            leftEyeScaleY = 0.82f,
            rightEyeScaleX = 0.92f,
            rightEyeScaleY = 0.82f,
            pupilScale = 0.55f,
            highlightScale = 0.55f,
            upperLidCover = 0.55f,
            upperLidTiltRad = 0.58f,
            leftBrowOpacity = 1.0f,
            rightBrowOpacity = 1.0f,
            leftBrowYOffset = 8f,
            rightBrowYOffset = 8f,
            leftBrowRotationRad = 0.55f,
            rightBrowRotationRad = -0.55f,
            browThicknessScale = 1.55f,
            furrowCreaseAlpha = 1.0f,
            beakScaleX = 1.08f,
            beakScaleY = 0.76f,
            mouthCurve = -0.95f,
            mouthOpen = 0.65f,
            mouthWidthScale = 1.32f,
            teethAlpha = 1.0f,
            blushAlpha = 0.72f,
            blushR = 0.94f,
            blushG = 0.36f,
            blushB = 0.30f,
            faceTintR = 0.98f,
            faceTintG = 0.76f,
            faceTintB = 0.70f,
            faceTintAlpha = 0.07f,
            flushR = 0.94f,
            flushG = 0.36f,
            flushB = 0.28f,
            flushAlpha = 0.24f,
            headTiltRad = 0.05f,
            headOffsetY = 6f,
            bodyScaleX = 1.07f,
            bodyScaleY = 0.96f,
            leftWingRotationRad = -0.22f,
            rightWingRotationRad = 0.22f,
            leftWingRaiseY = 4f,
            rightWingRaiseY = 4f,
            angerMarkStrength = 1.0f,
            steamStrength = 1.0f
        )

        PipMood.SURPRISED -> PipPose(
            leftEyeScaleX = 1.16f,
            leftEyeScaleY = 1.18f,
            rightEyeScaleX = 1.16f,
            rightEyeScaleY = 1.18f,
            pupilScale = 1.0f,
            highlightScale = 1.3f,
            leftBrowOpacity = 1.0f,
            rightBrowOpacity = 1.0f,
            leftBrowYOffset = -16f,
            rightBrowYOffset = -16f,
            leftBrowRotationRad = -0.22f,
            rightBrowRotationRad = 0.22f,
            beakScaleX = 0.82f,
            beakScaleY = 1.08f,
            mouthCurve = 0.0f,
            mouthOpen = 0.95f,
            mouthWidthScale = 0.65f,
            blushAlpha = 0.25f,
            bodyScaleX = 0.98f,
            bodyScaleY = 1.03f,
            bodyOffsetY = -8f,
            leftWingRotationRad = -1.25f,
            rightWingRotationRad = 1.25f,
            leftWingRaiseY = -4f,
            rightWingRaiseY = -4f,
            exclamationStrength = 1.0f
        )

        PipMood.SLEEPY -> PipPose(
            leftEyeScaleX = 1.0f,
            leftEyeScaleY = 1.0f,
            rightEyeScaleX = 1.0f,
            rightEyeScaleY = 1.0f,
            sleepyArcAmount = 1.0f,
            highlightScale = 0.0f,
            leftBrowOpacity = 0.7f,
            rightBrowOpacity = 0.7f,
            leftBrowYOffset = 4f,
            rightBrowYOffset = 4f,
            leftBrowRotationRad = -0.08f,
            rightBrowRotationRad = 0.08f,
            beakScaleX = 0.9f,
            beakScaleY = 0.78f,
            mouthCurve = 0.0f,
            mouthOpen = 0.28f,
            mouthWidthScale = 0.55f,
            blushAlpha = 0.25f,
            faceTintR = 0.85f,
            faceTintG = 0.84f,
            faceTintB = 0.96f,
            faceTintAlpha = 0.04f,
            flushR = 0.72f,
            flushG = 0.74f,
            flushB = 0.94f,
            flushAlpha = 0.12f,
            headTiltRad = 0.12f,
            headOffsetY = 8f,
            bodyScaleX = 1.03f,
            bodyScaleY = 0.96f,
            leftWingRotationRad = -0.1f,
            rightWingRotationRad = 0.1f,
            sleepZzzStrength = 1.0f,
            snoreBubbleStrength = 1.0f
        )

        PipMood.CURIOUS -> PipPose(
            leftEyeScaleX = 1.14f,
            leftEyeScaleY = 1.14f,
            rightEyeScaleX = 0.88f,
            rightEyeScaleY = 0.88f,
            pupilScale = 0.88f,
            pupilOffsetX = 0.25f,
            pupilOffsetY = -0.22f,
            highlightScale = 1.05f,
            leftBrowOpacity = 1.0f,
            rightBrowOpacity = 1.0f,
            leftBrowYOffset = -15f,
            rightBrowYOffset = 4f,
            leftBrowRotationRad = -0.28f,
            rightBrowRotationRad = 0.14f,
            beakScaleX = 0.96f,
            beakScaleY = 0.96f,
            mouthCurve = 0.05f,
            mouthOpen = 0.0f,
            mouthWidthScale = 0.82f,
            mouthCrookedTilt = 0.35f,
            blushAlpha = 0.22f,
            headTiltRad = 0.26f,
            bodyRotationRad = 0.06f,
            leftWingRotationRad = 0.08f,
            rightWingRotationRad = 1.65f,
            rightWingRaiseY = -6f,
            questionMarkStrength = 1.0f
        )

        PipMood.NERVOUS -> PipPose(
            leftEyeScaleX = 1.16f,
            leftEyeScaleY = 1.16f,
            rightEyeScaleX = 1.16f,
            rightEyeScaleY = 1.16f,
            pupilScale = 0.45f,
            pupilOffsetX = -0.25f,
            highlightScale = 0.9f,
            leftBrowOpacity = 1.0f,
            rightBrowOpacity = 1.0f,
            leftBrowYOffset = -8f,
            rightBrowYOffset = -8f,
            leftBrowRotationRad = -0.4f,
            rightBrowRotationRad = 0.4f,
            beakScaleX = 0.88f,
            beakScaleY = 0.82f,
            mouthCurve = -0.2f,
            mouthOpen = 0.12f,
            mouthWidthScale = 1.05f,
            mouthWavyAmount = 1.0f,
            blushAlpha = 0.04f,
            faceTintR = 0.80f,
            faceTintG = 0.94f,
            faceTintB = 0.90f,
            faceTintAlpha = 0.07f,
            flushR = 0.65f,
            flushG = 0.88f,
            flushB = 0.86f,
            flushAlpha = 0.14f,
            headOffsetY = 5f,
            bodyScaleX = 0.91f,
            bodyScaleY = 0.95f,
            leftWingRotationRad = -1.15f,
            rightWingRotationRad = 1.15f,
            leftWingRaiseY = -12f,
            rightWingRaiseY = -12f,
            sweatStrength = 1.0f
        )
    }
}
