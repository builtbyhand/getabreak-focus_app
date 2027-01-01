package com.getabreak.app

import com.getabreak.app.data.DailyGoal
import com.getabreak.app.scrollintelligence.model.DetectionState
import com.getabreak.app.scrollintelligence.model.SupportedAppsRegistry
import com.getabreak.app.scrollintelligence.overlay.FloatingCounterConfig
import com.getabreak.app.scrollintelligence.overlay.FloatingCounterSize
import com.getabreak.app.scrollintelligence.overlay.FloatingCounterState
import com.getabreak.app.scrollintelligence.overlay.FloatingCounterStateMapper
import com.getabreak.app.scrollintelligence.overlay.FloatingCounterWindowMath
import com.getabreak.app.scrollintelligence.overlay.buildFloatingCounterContentDescription
import com.getabreak.app.scrollintelligence.overlay.floatingCounterFontSize
import com.getabreak.app.scrollintelligence.overlay.formatFloatingCounterCount
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
class FloatingCounterTest {

    @Test
    fun `switching between supported apps displays independent package counts and preserves combined total`() {
        val persistedCounts = mapOf(
            SupportedAppsRegistry.INSTAGRAM to 82,
            SupportedAppsRegistry.INSTAGRAM_LITE to 24,
            SupportedAppsRegistry.YOUTUBE to 45
        )
        val combinedTotal = 151
        val goal = DailyGoal(
            date = LocalDate.now(),
            combinedTarget = 200,
            perAppTargetsJson = """{"com.instagram.android":100,"com.google.android.youtube":60}""",
            isCompleted = false,
            totalDetectedAtCompletion = 0
        )
        val config = FloatingCounterConfig(isEnabled = true, isExpanded = true)

        // Instagram active -> 82 / 100, combined = 151 / 200
        val igState = FloatingCounterStateMapper.map(
            detectionState = DetectionState(
                activePackage = SupportedAppsRegistry.INSTAGRAM,
                perAppCounts = persistedCounts,
                combinedDailyCount = combinedTotal
            ),
            persistedPerAppCounts = persistedCounts,
            persistedCombinedCount = combinedTotal,
            dailyGoal = goal,
            config = config,
            isServiceConnected = true,
            hasOverlayPermission = true
        )
        assertEquals("Instagram", igState.activeAppName)
        assertEquals(82, igState.activeAppCount)
        assertEquals(100, igState.activeAppTarget)
        assertEquals(151, igState.combinedDailyCount)
        assertEquals(200, igState.combinedDailyTarget)
        assertTrue(igState.isExpanded)

        // Switch to Instagram Lite -> 24 (never shares Instagram's 82 or target 100)
        val igLiteState = FloatingCounterStateMapper.map(
            detectionState = DetectionState(
                activePackage = SupportedAppsRegistry.INSTAGRAM_LITE,
                perAppCounts = persistedCounts,
                combinedDailyCount = combinedTotal
            ),
            persistedPerAppCounts = persistedCounts,
            persistedCombinedCount = combinedTotal,
            dailyGoal = goal,
            config = config,
            isServiceConnected = true,
            hasOverlayPermission = true
        )
        assertEquals("Instagram Lite", igLiteState.activeAppName)
        assertEquals(24, igLiteState.activeAppCount)
        assertEquals(null, igLiteState.activeAppTarget)
        assertEquals(151, igLiteState.combinedDailyCount)

        // Switch to YouTube -> 45 / 60, combined still 151
        val ytState = FloatingCounterStateMapper.map(
            detectionState = DetectionState(
                activePackage = SupportedAppsRegistry.YOUTUBE,
                perAppCounts = persistedCounts,
                combinedDailyCount = combinedTotal
            ),
            persistedPerAppCounts = persistedCounts,
            persistedCombinedCount = combinedTotal,
            dailyGoal = goal,
            config = config,
            isServiceConnected = true,
            hasOverlayPermission = true
        )
        assertEquals("YouTube", ytState.activeAppName)
        assertEquals(45, ytState.activeAppCount)
        assertEquals(60, ytState.activeAppTarget)
        assertEquals(151, ytState.combinedDailyCount)
    }

    @Test
    fun `overlay visibility respects permission, service connection, and short-form surface state`() {
        val enabledConfig = FloatingCounterConfig(
            isEnabled = true,
            isVisible = true
        )

        // Permission denied -> must not show
        assertFalse(
            FloatingCounterStateMapper.shouldShowOverlay(
                config = enabledConfig,
                activePackage = SupportedAppsRegistry.INSTAGRAM,
                isServiceConnected = true,
                hasOverlayPermission = false,
                isShortFormSurfaceActive = true
            )
        )

        // Service disconnected -> must not show
        assertFalse(
            FloatingCounterStateMapper.shouldShowOverlay(
                config = enabledConfig,
                activePackage = SupportedAppsRegistry.INSTAGRAM,
                isServiceConnected = false,
                hasOverlayPermission = true,
                isShortFormSurfaceActive = true
            )
        )

        // Unsupported app -> hidden
        assertFalse(
            FloatingCounterStateMapper.shouldShowOverlay(
                config = enabledConfig,
                activePackage = "com.android.settings",
                isServiceConnected = true,
                hasOverlayPermission = true,
                isShortFormSurfaceActive = false
            )
        )

        // Supported app outside short-form feed -> hidden
        assertFalse(
            FloatingCounterStateMapper.shouldShowOverlay(
                config = enabledConfig,
                activePackage = SupportedAppsRegistry.YOUTUBE,
                isServiceConnected = true,
                hasOverlayPermission = true,
                isShortFormSurfaceActive = false
            )
        )

        // Supported app with active short-form feed -> shown
        assertTrue(
            FloatingCounterStateMapper.shouldShowOverlay(
                config = enabledConfig,
                activePackage = SupportedAppsRegistry.YOUTUBE,
                isServiceConnected = true,
                hasOverlayPermission = true,
                isShortFormSurfaceActive = true
            )
        )
    }

    @Test
    fun `dragging position clamps cleanly within screen bounds`() {
        val (x1, y1) = FloatingCounterStateMapper.clampPosition(
            x = -50,
            y = 3000,
            screenWidthPx = 1080,
            screenHeightPx = 2400,
            overlayWidthPx = 240,
            overlayHeightPx = 120
        )
        assertEquals(0, x1)
        assertEquals(2280, y1)

        val (x2, y2) = FloatingCounterStateMapper.clampPosition(
            x = 900,
            y = 500,
            screenWidthPx = 1080,
            screenHeightPx = 2400,
            overlayWidthPx = 240,
            overlayHeightPx = 120
        )
        assertEquals(840, x2)
        assertEquals(500, y2)
    }

    @Test
    fun `pill formats numbers compactly and shrinks font for 3 and 4 plus digits`() {
        assertEquals("0", formatFloatingCounterCount(0))
        assertEquals("8", formatFloatingCounterCount(8))
        assertEquals("99", formatFloatingCounterCount(99))
        assertEquals("100", formatFloatingCounterCount(100))
        assertEquals("999", formatFloatingCounterCount(999))
        assertEquals("1k", formatFloatingCounterCount(1000))
        assertEquals("1.2k", formatFloatingCounterCount(1234))
        assertEquals("12k", formatFloatingCounterCount(12345))

        assertTrue(floatingCounterFontSize("8").value > floatingCounterFontSize("100").value)
        assertTrue(floatingCounterFontSize("999").value > floatingCounterFontSize("1.2k").value)
    }

    @Test
    fun `accessibility description preserves full count target and app name`() {
        val withTarget = FloatingCounterState(
            activeAppName = "Instagram",
            activeAppCount = 8,
            activeAppTarget = 300
        )
        assertEquals("8 of 300 Reels on Instagram", buildFloatingCounterContentDescription(withTarget))

        val withoutTarget = FloatingCounterState(
            activeAppName = "YouTube",
            activeAppCount = 45,
            activeAppTarget = null
        )
        assertEquals("45 Reels on YouTube", buildFloatingCounterContentDescription(withoutTarget))
    }

    @Test
    fun `window math keeps centered overlay unshifted and clamps near edges with offset`() {
        // Centered on 1080px screen with 528px expanded window -> x = 276, offset = 0
        val centered = FloatingCounterWindowMath.computeWindowBounds(
            anchorCenterX = 540,
            screenWidthPx = 1080,
            windowWidthPx = 528,
            windowHeightPx = 420
        )
        assertEquals(276, centered.x)
        assertEquals(0, centered.contentOffsetXPx)

        // Near left edge (anchorCenterX = 99) -> x clamped to 0, offset = -165 so circle stays at 99
        val leftEdge = FloatingCounterWindowMath.computeWindowBounds(
            anchorCenterX = 99,
            screenWidthPx = 1080,
            windowWidthPx = 528,
            windowHeightPx = 420
        )
        assertEquals(0, leftEdge.x)
        assertEquals(-165, leftEdge.contentOffsetXPx)

        // Near right edge (anchorCenterX = 981) -> x clamped to 552, offset = +165
        val rightEdge = FloatingCounterWindowMath.computeWindowBounds(
            anchorCenterX = 981,
            screenWidthPx = 1080,
            windowWidthPx = 528,
            windowHeightPx = 420
        )
        assertEquals(552, rightEdge.x)
        assertEquals(165, rightEdge.contentOffsetXPx)
    }

    @Test
    fun `window math uses fixed collapsed and expanded dimensions`() {
        assertEquals(66, FloatingCounterWindowMath.windowWidthDp(isExpanded = false))
        assertEquals(176, FloatingCounterWindowMath.windowWidthDp(isExpanded = true))
        assertEquals(92, FloatingCounterWindowMath.windowHeightDp(FloatingCounterSize.LARGE, isExpanded = false))
        assertEquals(140, FloatingCounterWindowMath.windowHeightDp(FloatingCounterSize.LARGE, isExpanded = true))
        assertEquals(36, FloatingCounterWindowMath.windowHeightDp(FloatingCounterSize.SMALL, isExpanded = false))
        assertEquals(96, FloatingCounterWindowMath.windowHeightDp(FloatingCounterSize.SMALL, isExpanded = true))
    }
}
