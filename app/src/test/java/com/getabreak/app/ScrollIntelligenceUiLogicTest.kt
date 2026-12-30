package com.getabreak.app

import com.getabreak.app.data.DailyReelTotal
import com.getabreak.app.data.ReelEvent
import com.getabreak.app.data.ScrollingSession
import com.getabreak.app.scrollintelligence.model.DetectionConfidence
import com.getabreak.app.scrollintelligence.model.SupportedAppsRegistry
import com.getabreak.app.ui.screens.scroll_intelligence.ScrollIntelligenceStatsCalculator
import com.getabreak.app.ui.screens.scroll_intelligence.ScrollStatsPeriod
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ScrollIntelligenceUiLogicTest {

    @Test
    fun `weekly summary fills zero days, distinguishes confirmed vs estimated, and separates IG from IG Lite`() {
        val today = LocalDate.of(2026, 12, 30)
        val dailyTotals = listOf(
            DailyReelTotal(today.minusDays(2), 3),
            DailyReelTotal(today, 2)
        )
        val events = listOf(
            ReelEvent("1", SupportedAppsRegistry.INSTAGRAM, 1000L, today, "s1", DetectionConfidence.CONFIRMED.name, "VIEW_ID_INDEX"),
            ReelEvent("2", SupportedAppsRegistry.INSTAGRAM, 2000L, today, "s1", DetectionConfidence.CONFIRMED.name, "VIEW_ID_INDEX"),
            ReelEvent("3", SupportedAppsRegistry.INSTAGRAM_LITE, 3000L, today.minusDays(2), "s2", DetectionConfidence.ESTIMATED.name, "HEURISTIC_SCROLL"),
            ReelEvent("4", SupportedAppsRegistry.YOUTUBE, 4000L, today.minusDays(2), "s3", DetectionConfidence.CONFIRMED.name, "VIEW_ID_INDEX"),
            ReelEvent("5", SupportedAppsRegistry.YOUTUBE, 5000L, today.minusDays(2), "s3", DetectionConfidence.CONFIRMED.name, "VIEW_ID_INDEX")
        )

        val summary = ScrollIntelligenceStatsCalculator.buildPeriodSummary(
            period = ScrollStatsPeriod.WEEKLY,
            endDate = today,
            dailyTotals = dailyTotals,
            eventsInRange = events
        )

        assertEquals(7, summary.dailyPoints.size)
        assertEquals(5, summary.totalCount)
        assertEquals(today.minusDays(2), summary.highestDay?.date)
        assertEquals(3, summary.highestDay?.count)
        assertEquals(today, summary.lowestDay?.date)
        assertEquals(2, summary.lowestDay?.count)

        val ig = summary.perAppComparison.first { it.packageName == SupportedAppsRegistry.INSTAGRAM }
        val igLite = summary.perAppComparison.first { it.packageName == SupportedAppsRegistry.INSTAGRAM_LITE }
        assertEquals(2, ig.count)
        assertEquals(2, ig.confirmedCount)
        assertEquals(0, ig.estimatedCount)
        assertEquals(1, igLite.count)
        assertEquals(0, igLite.confirmedCount)
        assertEquals(1, igLite.estimatedCount)
    }

    @Test
    fun `empty data returns no fabricated insights and null remaining allowance when target disabled`() {
        val today = LocalDate.of(2026, 12, 30)
        val emptyWeekly = ScrollIntelligenceStatsCalculator.buildPeriodSummary(
            period = ScrollStatsPeriod.WEEKLY,
            endDate = today,
            dailyTotals = emptyList(),
            eventsInRange = emptyList()
        )
        assertEquals(0, emptyWeekly.totalCount)
        assertNull(emptyWeekly.highestDay)
        assertTrue(emptyWeekly.perAppComparison.isEmpty())

        val insights = ScrollIntelligenceStatsCalculator.buildInsights(
            todayCount = 0,
            combinedTarget = null,
            confirmedToday = 0,
            estimatedToday = 0,
            todaySessions = emptyList(),
            weeklySummary = emptyWeekly
        )
        assertTrue(insights.isEmpty())
        assertNull(ScrollIntelligenceStatsCalculator.calculateRemainingAllowance(10, null))
        assertNull(ScrollIntelligenceStatsCalculator.calculateRemainingAllowance(10, 0))
        assertEquals(25, ScrollIntelligenceStatsCalculator.calculateRemainingAllowance(75, 100))
        assertEquals(0, ScrollIntelligenceStatsCalculator.calculateRemainingAllowance(120, 100))
    }

    @Test
    fun `insights reflect real session and target data`() {
        val today = LocalDate.of(2026, 12, 30)
        val sessions = listOf(
            ScrollingSession(
                sessionId = "s1",
                packageName = SupportedAppsRegistry.YOUTUBE,
                localDate = today,
                startTimestampMs = 1000L,
                endTimestampMs = 121_000L,
                videosDetected = 10,
                confirmedVideos = 10,
                estimatedVideos = 0,
                durationMs = 120_000L,
                isFeedConfirmed = true
            )
        )
        val events = (1..10).map {
            ReelEvent("e$it", SupportedAppsRegistry.YOUTUBE, it * 1000L, today, "s1", DetectionConfidence.CONFIRMED.name, "VIEW_ID_INDEX")
        }
        val weekly = ScrollIntelligenceStatsCalculator.buildPeriodSummary(
            period = ScrollStatsPeriod.WEEKLY,
            endDate = today,
            dailyTotals = listOf(DailyReelTotal(today, 10)),
            eventsInRange = events
        )
        val insights = ScrollIntelligenceStatsCalculator.buildInsights(
            todayCount = 10,
            combinedTarget = 100,
            confirmedToday = 10,
            estimatedToday = 0,
            todaySessions = sessions,
            weeklySummary = weekly
        )
        assertTrue(insights.any { it.contains("90 Reels remaining") })
        assertTrue(insights.any { it.contains("YouTube accounts for 100%") })
        assertTrue(insights.any { it.contains("Longest session today: 2m") })
    }
}
