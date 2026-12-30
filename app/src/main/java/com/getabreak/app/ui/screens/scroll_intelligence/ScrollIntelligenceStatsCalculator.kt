package com.getabreak.app.ui.screens.scroll_intelligence

import com.getabreak.app.data.DailyReelTotal
import com.getabreak.app.data.ReelEvent
import com.getabreak.app.data.ScrollingSession
import com.getabreak.app.scrollintelligence.model.DetectionConfidence
import com.getabreak.app.scrollintelligence.model.SupportedAppsRegistry
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/**
 * Pure, deterministic statistics & insights calculator for Scroll Intelligence.
 * Only derives values from persisted Room data and live coordinator state — never fabricates metrics.
 */
object ScrollIntelligenceStatsCalculator {

    private val shortDateFormatter = DateTimeFormatter.ofPattern("MMM d")

    fun buildPeriodSummary(
        period: ScrollStatsPeriod,
        endDate: LocalDate,
        dailyTotals: List<DailyReelTotal>,
        eventsInRange: List<ReelEvent>
    ): PeriodSummary {
        val startDate = endDate.minusDays(period.dayCount - 1L)
        val totalsByDate = dailyTotals.associate { it.localDate to it.count }

        val dailyPoints = buildList {
            var d = startDate
            while (!d.isAfter(endDate)) {
                add(DailyBarPoint(date = d, count = totalsByDate[d] ?: 0))
                d = d.plusDays(1)
            }
        }

        val totalCount = dailyPoints.sumOf { it.count }
        val dailyAverage = if (dailyPoints.isNotEmpty()) {
            totalCount.toFloat() / dailyPoints.size.toFloat()
        } else 0f

        val nonZeroDays = dailyPoints.filter { it.count > 0 }
        val highestDay = nonZeroDays.maxByOrNull { it.count }
        val lowestDay = nonZeroDays.minByOrNull { it.count }

        val perAppComparison = eventsInRange
            .groupBy { it.packageName }
            .map { (pkg, pkgEvents) ->
                val confirmed = pkgEvents.count { it.confidence == DetectionConfidence.CONFIRMED.name }
                val estimated = pkgEvents.count { it.confidence == DetectionConfidence.ESTIMATED.name }
                AppComparisonItem(
                    packageName = pkg,
                    displayName = SupportedAppsRegistry.findByPackage(pkg)?.displayName ?: pkg,
                    count = pkgEvents.size,
                    confirmedCount = confirmed,
                    estimatedCount = estimated
                )
            }
            .sortedByDescending { it.count }

        return PeriodSummary(
            period = period,
            totalCount = totalCount,
            dailyAverage = dailyAverage,
            highestDay = highestDay,
            lowestDay = lowestDay,
            dailyPoints = dailyPoints,
            perAppComparison = perAppComparison
        )
    }

    fun buildInsights(
        todayCount: Int,
        combinedTarget: Int?,
        confirmedToday: Int,
        estimatedToday: Int,
        todaySessions: List<ScrollingSession>,
        weeklySummary: PeriodSummary
    ): List<String> {
        if (todayCount == 0 && weeklySummary.totalCount == 0) {
            return emptyList()
        }
        val result = mutableListOf<String>()

        if (combinedTarget != null && combinedTarget > 0) {
            val remaining = (combinedTarget - todayCount).coerceAtLeast(0)
            if (todayCount <= combinedTarget) {
                result += "$remaining Reels remaining in today's $combinedTarget-video target."
            } else {
                result += "${todayCount - combinedTarget} Reels above today's $combinedTarget-video target."
            }
        }

        val topApp = weeklySummary.perAppComparison.firstOrNull()
        if (topApp != null && weeklySummary.totalCount > 0) {
            val pct = (topApp.count * 100f / weeklySummary.totalCount).toInt()
            result += "${topApp.displayName} accounts for $pct% of your last 7 days (${topApp.count} videos)."
        }

        if (todaySessions.isNotEmpty()) {
            val longestMs = todaySessions.maxOf { it.durationMs }
            val longestMin = (longestMs / 60_000L).coerceAtLeast(1L)
            result += "Longest session today: ${longestMin}m across ${todaySessions.size} session(s)."
        }

        if (estimatedToday > 0 && confirmedToday + estimatedToday > 0) {
            result += "$confirmedToday confirmed and $estimatedToday estimated detections today."
        }

        weeklySummary.highestDay?.let { peak ->
            result += "Highest day in the last 7 days: ${peak.date.format(shortDateFormatter)} (${peak.count})."
        }

        return result
    }

    fun calculateRemainingAllowance(todayCount: Int, combinedTarget: Int?): Int? {
        val target = combinedTarget?.takeIf { it > 0 } ?: return null
        return (target - todayCount).coerceAtLeast(0)
    }
}
