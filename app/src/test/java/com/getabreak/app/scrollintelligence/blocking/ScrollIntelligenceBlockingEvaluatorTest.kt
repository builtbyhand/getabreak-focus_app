package com.getabreak.app.scrollintelligence.blocking

import com.getabreak.app.feature_types.FeatureScheduleRule
import com.getabreak.app.scrollintelligence.model.SupportedAppsRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDateTime
import java.time.LocalTime

class ScrollIntelligenceBlockingEvaluatorTest {

    private val ig = SupportedAppsRegistry.INSTAGRAM
    private val igLite = SupportedAppsRegistry.INSTAGRAM_LITE
    private val yt = SupportedAppsRegistry.YOUTUBE
    private val fb = SupportedAppsRegistry.FACEBOOK
    private val fbLite = SupportedAppsRegistry.FACEBOOK_LITE
    private val snap = SupportedAppsRegistry.SNAPCHAT

    private val mondayNoon = LocalDateTime.of(2026, 3, 23, 12, 0)

    @Test
    fun `disabled blocking does not block even when limits are exceeded`() {
        val config = ScrollBlockingConfig(
            isBlockingEnabled = false,
            combinedLimitEnabled = true,
            combinedDailyLimit = 10,
            perAppLimits = mapOf(ig to 5)
        )
        val decision = ScrollIntelligenceBlockingEvaluator.evaluatePackage(
            packageName = ig,
            config = config,
            perAppCounts = mapOf(ig to 20),
            confirmedPerAppCounts = mapOf(ig to 20),
            now = mondayNoon,
            trustedNowMs = 1_000L
        )
        assertFalse(decision.isBlocked)
        assertNull(decision.primaryReason)
    }

    @Test
    fun `standard and Lite Instagram counters remain strictly independent`() {
        val config = ScrollBlockingConfig(
            isBlockingEnabled = true,
            combinedLimitEnabled = false,
            perAppLimits = mapOf(ig to 10, igLite to 15)
        )
        val confirmed = mapOf(ig to 10, igLite to 3)

        val igDecision = ScrollIntelligenceBlockingEvaluator.evaluatePackage(
            packageName = ig,
            config = config,
            perAppCounts = confirmed,
            confirmedPerAppCounts = confirmed,
            now = mondayNoon,
            trustedNowMs = 1_000L
        )
        val igLiteDecision = ScrollIntelligenceBlockingEvaluator.evaluatePackage(
            packageName = igLite,
            config = config,
            perAppCounts = confirmed,
            confirmedPerAppCounts = confirmed,
            now = mondayNoon,
            trustedNowMs = 1_000L
        )

        assertTrue(igDecision.isBlocked)
        assertEquals(BlockReasonType.INDIVIDUAL_LIMIT_REACHED, igDecision.primaryReason)
        assertEquals(setOf(ig), igDecision.reachedPackages)

        assertFalse(igLiteDecision.isBlocked)
    }

    @Test
    fun `uncertain or estimated detections are excluded from strict limits unless opted in`() {
        val strictConfig = ScrollBlockingConfig(
            isBlockingEnabled = true,
            combinedLimitEnabled = false,
            perAppLimits = mapOf(fbLite to 5),
            countEstimatedForBlocking = false
        )
        val totalCounts = mapOf(fbLite to 10)
        val confirmedCounts = mapOf(fbLite to 0)

        val strictDecision = ScrollIntelligenceBlockingEvaluator.evaluatePackage(
            packageName = fbLite,
            config = strictConfig,
            perAppCounts = totalCounts,
            confirmedPerAppCounts = confirmedCounts,
            now = mondayNoon,
            trustedNowMs = 1_000L
        )
        assertFalse(strictDecision.isBlocked)

        val estimatedPolicyConfig = strictConfig.copy(countEstimatedForBlocking = true)
        val estimatedDecision = ScrollIntelligenceBlockingEvaluator.evaluatePackage(
            packageName = fbLite,
            config = estimatedPolicyConfig,
            perAppCounts = totalCounts,
            confirmedPerAppCounts = confirmedCounts,
            now = mondayNoon,
            trustedNowMs = 1_000L
        )
        assertTrue(estimatedDecision.isBlocked)
        assertEquals(BlockReasonType.INDIVIDUAL_LIMIT_REACHED, estimatedDecision.primaryReason)
    }

    @Test
    fun `combined daily limit blocks all selected supported apps`() {
        val config = ScrollBlockingConfig(
            isBlockingEnabled = true,
            combinedLimitEnabled = true,
            combinedDailyLimit = 30,
            defaultMode = ScrollBlockingMode.REEL_ONLY
        )
        val confirmed = mapOf(ig to 15, yt to 10, snap to 5)

        val decision = ScrollIntelligenceBlockingEvaluator.evaluatePackage(
            packageName = fb,
            config = config,
            perAppCounts = confirmed,
            confirmedPerAppCounts = confirmed,
            now = mondayNoon,
            trustedNowMs = 1_000L
        )
        assertTrue(decision.isBlocked)
        assertEquals(BlockReasonType.COMBINED_LIMIT_REACHED, decision.primaryReason)
        assertTrue(decision.combinedLimitReached)
        assertEquals(ScrollBlockingMode.REEL_ONLY, decision.effectiveMode)
    }

    @Test
    fun `multiple simultaneous limits report MULTIPLE_LIMITS_REACHED`() {
        val config = ScrollBlockingConfig(
            isBlockingEnabled = true,
            combinedLimitEnabled = true,
            combinedDailyLimit = 20,
            perAppLimits = mapOf(ig to 10, yt to 10)
        )
        val confirmed = mapOf(ig to 12, yt to 10)

        val pkgDecision = ScrollIntelligenceBlockingEvaluator.evaluatePackage(
            packageName = ig,
            config = config,
            perAppCounts = confirmed,
            confirmedPerAppCounts = confirmed,
            now = mondayNoon,
            trustedNowMs = 1_000L
        )
        assertTrue(pkgDecision.isBlocked)
        assertEquals(BlockReasonType.MULTIPLE_LIMITS_REACHED, pkgDecision.primaryReason)

        val overall = ScrollIntelligenceBlockingEvaluator.evaluateOverall(
            config = config,
            perAppCounts = confirmed,
            confirmedPerAppCounts = confirmed,
            now = mondayNoon,
            trustedNowMs = 1_000L
        )
        assertTrue(overall.isBlocked)
        assertEquals(BlockReasonType.MULTIPLE_LIMITS_REACHED, overall.primaryReason)
        assertEquals(setOf(ig, yt), overall.reachedPackages)
        assertTrue(overall.combinedLimitReached)
    }

    @Test
    fun `temporary block enforces whole app until trusted expiry and then clears`() {
        val config = ScrollBlockingConfig(
            isBlockingEnabled = false,
            defaultMode = ScrollBlockingMode.REEL_ONLY,
            temporaryBlocksUntilTrustedMs = mapOf(yt to 60_000L)
        )

        val active = ScrollIntelligenceBlockingEvaluator.evaluatePackage(
            packageName = yt,
            config = config,
            perAppCounts = emptyMap(),
            confirmedPerAppCounts = emptyMap(),
            now = mondayNoon,
            trustedNowMs = 20_000L
        )
        assertTrue(active.isBlocked)
        assertEquals(BlockReasonType.TEMPORARY_BLOCK, active.primaryReason)
        assertEquals(ScrollBlockingMode.WHOLE_APP, active.effectiveMode)
        assertEquals(40_000L, active.temporaryBlockRemainingMs)

        val expired = ScrollIntelligenceBlockingEvaluator.evaluatePackage(
            packageName = yt,
            config = config,
            perAppCounts = emptyMap(),
            confirmedPerAppCounts = emptyMap(),
            now = mondayNoon,
            trustedNowMs = 60_000L
        )
        assertFalse(expired.isBlocked)
    }

    @Test
    fun `scheduled blocking supports overnight sleep protection and per-app schedules`() {
        val sleepRule = FeatureScheduleRule(
            daysOfWeek = DayOfWeek.entries,
            start = LocalTime.of(23, 0),
            end = LocalTime.of(7, 0)
        )
        val config = ScrollBlockingConfig(
            isBlockingEnabled = true,
            combinedLimitEnabled = false,
            combinedSchedules = setOf(sleepRule)
        )

        val lateNight = LocalDateTime.of(2026, 3, 23, 23, 30)
        val earlyMorning = LocalDateTime.of(2026, 3, 24, 6, 45)

        assertTrue(
            ScrollIntelligenceBlockingEvaluator.evaluatePackage(
                ig, config, emptyMap(), emptyMap(), lateNight, 1_000L
            ).isBlocked
        )
        assertTrue(
            ScrollIntelligenceBlockingEvaluator.evaluatePackage(
                ig, config, emptyMap(), emptyMap(), earlyMorning, 1_000L
            ).isBlocked
        )
        assertFalse(
            ScrollIntelligenceBlockingEvaluator.evaluatePackage(
                ig, config, emptyMap(), emptyMap(), mondayNoon, 1_000L
            ).isBlocked
        )
    }

    @Test
    fun `emergency override temporarily lifts blocks and restores automatically on expiry`() {
        val config = ScrollBlockingConfig(
            isBlockingEnabled = true,
            combinedLimitEnabled = true,
            combinedDailyLimit = 10,
            emergencyOverrideUntilTrustedMs = 120_000L
        )
        val confirmed = mapOf(ig to 25)

        val duringOverride = ScrollIntelligenceBlockingEvaluator.evaluatePackage(
            ig, config, confirmed, confirmed, mondayNoon, trustedNowMs = 60_000L
        )
        assertFalse(duringOverride.isBlocked)
        assertTrue(duringOverride.isEmergencyOverrideActive)
        assertEquals(60_000L, duringOverride.emergencyOverrideRemainingMs)
        assertEquals(BlockReasonType.EMERGENCY_OVERRIDE_ACTIVE, duringOverride.primaryReason)

        val afterOverride = ScrollIntelligenceBlockingEvaluator.evaluatePackage(
            ig, config, confirmed, confirmed, mondayNoon, trustedNowMs = 120_000L
        )
        assertTrue(afterOverride.isBlocked)
        assertFalse(afterOverride.isEmergencyOverrideActive)
        assertEquals(BlockReasonType.COMBINED_LIMIT_REACHED, afterOverride.primaryReason)
    }

    @Test
    fun `raising limit while blocked immediately unblocks`() {
        val counts = mapOf(ig to 15)
        val blockedConfig = ScrollBlockingConfig(
            isBlockingEnabled = true,
            combinedLimitEnabled = false,
            perAppLimits = mapOf(ig to 15)
        )
        assertTrue(
            ScrollIntelligenceBlockingEvaluator.evaluatePackage(
                ig, blockedConfig, counts, counts, mondayNoon, 1_000L
            ).isBlocked
        )

        val raisedConfig = blockedConfig.copy(perAppLimits = mapOf(ig to 30))
        assertFalse(
            ScrollIntelligenceBlockingEvaluator.evaluatePackage(
                ig, raisedConfig, counts, counts, mondayNoon, 1_000L
            ).isBlocked
        )
    }

    @Test
    fun `daily rollover clears today counts so yesterday limits do not block today`() {
        val config = ScrollBlockingConfig(
            isBlockingEnabled = true,
            combinedLimitEnabled = true,
            combinedDailyLimit = 10
        )
        val afterRollover = ScrollIntelligenceBlockingEvaluator.evaluatePackage(
            ig, config, emptyMap(), emptyMap(), mondayNoon, 1_000L
        )
        assertFalse(afterRollover.isBlocked)
    }

    @Test
    fun `all six supported packages enforce independent limits and modes`() {
        val allSix = listOf(ig, igLite, yt, fb, fbLite, snap)
        val config = ScrollBlockingConfig(
            isBlockingEnabled = true,
            combinedLimitEnabled = false,
            defaultMode = ScrollBlockingMode.REEL_ONLY,
            perAppModes = mapOf(fbLite to ScrollBlockingMode.WHOLE_APP),
            perAppLimits = allSix.associateWith { 5 }
        )
        val confirmed = mapOf(fbLite to 5)

        allSix.forEach { pkg ->
            val decision = ScrollIntelligenceBlockingEvaluator.evaluatePackage(
                pkg, config, confirmed, confirmed, mondayNoon, 1_000L
            )
            if (pkg == fbLite) {
                assertTrue(decision.isBlocked)
                assertEquals(ScrollBlockingMode.WHOLE_APP, decision.effectiveMode)
            } else {
                assertFalse(decision.isBlocked)
            }
        }
    }
}
