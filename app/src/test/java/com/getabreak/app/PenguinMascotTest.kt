package com.getabreak.app

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.getabreak.app.data.DailyGoal
import com.getabreak.app.scrollintelligence.mascot.PenguinExpression
import com.getabreak.app.scrollintelligence.mascot.PenguinMascotController
import com.getabreak.app.scrollintelligence.mascot.PenguinMoodCalculator
import com.getabreak.app.scrollintelligence.mascot.PenguinMoodLandmark
import com.getabreak.app.scrollintelligence.mascot.PipMood
import com.getabreak.app.scrollintelligence.mascot.RiveAssetLoader
import com.getabreak.app.scrollintelligence.model.DetectionState
import com.getabreak.app.scrollintelligence.model.SupportedAppsRegistry
import com.getabreak.app.scrollintelligence.overlay.FloatingCounterConfig
import com.getabreak.app.scrollintelligence.overlay.FloatingCounterStateMapper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
class PenguinMascotTest {

    @Test
    fun `moodProgress maps cleanly across all six emotional landmarks and clamps at 1_2`() {
        assertEquals(0.0f, PenguinMoodCalculator.calculateMoodProgress(0, 100), 0.001f)
        assertEquals(PenguinMoodLandmark.RELAXED, PenguinMoodCalculator.landmarkFor(0.10f))
        assertEquals(PenguinMoodLandmark.UNIMPRESSED, PenguinMoodCalculator.landmarkFor(0.25f))
        assertEquals(PenguinMoodLandmark.TENSE, PenguinMoodCalculator.landmarkFor(0.45f))
        assertEquals(PenguinMoodLandmark.ANGRY, PenguinMoodCalculator.landmarkFor(0.75f))
        assertEquals(PenguinMoodLandmark.EXHAUSTED, PenguinMoodCalculator.landmarkFor(0.95f))
        assertEquals(PenguinMoodLandmark.OVERWHELMED, PenguinMoodCalculator.landmarkFor(1.15f))

        // Above-target clamping at 1.2f
        val overTarget = PenguinMoodCalculator.calculateMoodProgress(180, 100)
        assertEquals(1.2f, overTarget, 0.001f)
        assertEquals(PenguinMoodLandmark.OVERWHELMED, PenguinMoodCalculator.landmarkFor(overTarget))
    }

    @Test
    fun `missing or zero daily target safely returns 0_0f without crashing`() {
        assertEquals(0.0f, PenguinMoodCalculator.calculateMoodProgress(50, null), 0.001f)
        assertEquals(0.0f, PenguinMoodCalculator.calculateMoodProgress(50, 0), 0.001f)
        assertEquals(0.0f, PenguinMoodCalculator.calculateMoodProgress(50, -10), 0.001f)
    }

    @Test
    fun `smoothStep interpolates gradually without abrupt jumps`() {
        val step1 = PenguinMoodCalculator.smoothStep(current = 0.0f, target = 1.0f, smoothingFactor = 0.25f)
        assertEquals(0.25f, step1, 0.001f)
        val step2 = PenguinMoodCalculator.smoothStep(current = step1, target = 1.0f, smoothingFactor = 0.25f)
        assertTrue(step2 > step1 && step2 < 1.0f)
    }

    @Test
    fun `contextual expression priority and transient expiration preserve underlying mood`() {
        var now = 1_000L
        val controller = PenguinMascotController { now }

        // Trigger transient new personal best
        controller.triggerNewPersonalBest(durationMs = 5_000L)
        val duringBest = controller.computeState(
            combinedDailyCount = 50,
            dailyTarget = 100,
            goalCompleted = true
        )
        assertEquals(PenguinExpression.NEW_PERSONAL_BEST, duringBest.activeExpression)
        assertEquals(0.5f, duringBest.moodProgress, 0.001f)

        // Higher-priority permission disabled overrides personal best
        val permDisabled = controller.computeState(
            combinedDailyCount = 50,
            dailyTarget = 100,
            isPermissionDisabled = true
        )
        assertEquals(PenguinExpression.PERMISSION_DISABLED, permDisabled.activeExpression)

        // After transient expires, smoothly returns to underlying state
        now += 6_000L
        val afterExpiry = controller.computeState(
            combinedDailyCount = 50,
            dailyTarget = 100
        )
        assertEquals(PenguinExpression.NORMAL_MOOD, afterExpiry.activeExpression)
        assertEquals(PenguinMoodLandmark.TENSE, afterExpiry.landmark)
    }

    @Test
    fun `bundled Rive asset is present with valid RIVE header and invalid headers fail gracefully`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertTrue(RiveAssetLoader.resolveRawResId(context) != 0)
        assertTrue(RiveAssetLoader.isAssetAvailable(context))
        assertFalse(RiveAssetLoader.isValidRiveHeader("FAKE".toByteArray()))
        assertFalse(RiveAssetLoader.isValidRiveHeader(byteArrayOf(0x00, 0x01)))
    }

    @Test
    fun `floating counter state mapper connects real Room counts to mascot state and reduced motion`() {
        val goal = DailyGoal(
            date = LocalDate.now(),
            combinedTarget = 100,
            perAppTargetsJson = "{}",
            isCompleted = false,
            totalDetectedAtCompletion = 0
        )
        val state = FloatingCounterStateMapper.map(
            detectionState = DetectionState(
                activePackage = SupportedAppsRegistry.INSTAGRAM,
                perAppCounts = mapOf(SupportedAppsRegistry.INSTAGRAM to 65),
                combinedDailyCount = 65
            ),
            persistedPerAppCounts = mapOf(SupportedAppsRegistry.INSTAGRAM to 65),
            persistedCombinedCount = 65,
            dailyGoal = goal,
            config = FloatingCounterConfig(isEnabled = true),
            isServiceConnected = true,
            hasOverlayPermission = true,
            reducedMotion = true
        )

        assertEquals(0.65f, state.mascotState.moodProgress, 0.001f)
        assertEquals(PenguinMoodLandmark.ANGRY, state.mascotState.landmark)
        assertEquals(PipMood.ANGRY, state.mascotState.pipMood)
        assertTrue(state.mascotState.reducedMotion)
    }

    @Test
    fun `all ten Pip moods have sequential ids 0 to 9 and resolve from contextual states`() {
        assertEquals(listOf(0, 1, 2, 3, 4, 5, 6, 7, 8, 9), PipMood.entries.map { it.id })
        assertEquals(PipMood.SLEEPY, PenguinMoodCalculator.resolvePipMood(PenguinMoodLandmark.RELAXED, PenguinExpression.BREAK_SCREEN))
        assertEquals(PipMood.ANGRY, PenguinMoodCalculator.resolvePipMood(PenguinMoodLandmark.RELAXED, PenguinExpression.BLOCKING_ACTIVE))
        assertEquals(PipMood.CURIOUS, PenguinMoodCalculator.resolvePipMood(PenguinMoodLandmark.RELAXED, PenguinExpression.PERMISSION_DISABLED))
        assertEquals(PipMood.LOVE, PenguinMoodCalculator.resolvePipMood(PenguinMoodLandmark.RELAXED, PenguinExpression.GOAL_ACHIEVED))
        assertEquals(PipMood.EXCITED, PenguinMoodCalculator.resolvePipMood(PenguinMoodLandmark.RELAXED, PenguinExpression.STREAK_ACHIEVED))
        assertEquals(PipMood.SURPRISED, PenguinMoodCalculator.resolvePipMood(PenguinMoodLandmark.RELAXED, PenguinExpression.NEW_PERSONAL_BEST))
        assertEquals(PipMood.HAPPY, PenguinMoodCalculator.resolvePipMood(PenguinMoodLandmark.RELAXED, PenguinExpression.NO_SCROLLING))
        assertEquals(PipMood.SAD, PenguinMoodCalculator.resolvePipMood(PenguinMoodLandmark.EXHAUSTED, PenguinExpression.NORMAL_MOOD))
        assertEquals(PipMood.NERVOUS, PenguinMoodCalculator.resolvePipMood(PenguinMoodLandmark.TENSE, PenguinExpression.NORMAL_MOOD))
        assertEquals(PipMood.CALM, PenguinMoodCalculator.resolvePipMood(PenguinMoodLandmark.RELAXED, PenguinExpression.TRACKING_PAUSED))
    }
}
