package com.getabreak.app.scrollintelligence.detection

import com.getabreak.app.scrollintelligence.model.DetectionConfidence
import com.getabreak.app.scrollintelligence.model.DetectionSource
import com.getabreak.app.scrollintelligence.model.FeedVisibility
import com.getabreak.app.scrollintelligence.model.ScrollSignal
import com.getabreak.app.scrollintelligence.model.SupportedAppsRegistry
import com.getabreak.app.util.ShortVideoRuns

class YouTubeDetectionStrategy : FeedDetectionStrategy {
    override val packageName: String = SupportedAppsRegistry.YOUTUBE

    override val limitationsNote: String =
        "Relies on YouTube's reel_recycler view ID for Shorts. Long-form video watch pages, " +
            "home feed, and comments use separate lists and are excluded."

    private val confirmedPagerIds = setOf(
        "$packageName:id/reel_recycler",
        "$packageName:id/reel_player_page_container"
    )

    private val nonShortIds = setOf(
        "$packageName:id/results",
        "$packageName:id/watch_list",
        "$packageName:id/comments"
    )

    override fun evaluateWindowChange(
        className: String,
        currentVisibility: FeedVisibility
    ): FeedVisibility {
        val lower = className.lowercase()
        return when {
            "reel" in lower || "shorts" in lower -> FeedVisibility.IN_SHORT_FEED_CONFIRMED
            "watch" in lower || "search" in lower -> FeedVisibility.NOT_IN_SHORT_FEED
            else -> currentVisibility
        }
    }

    override fun evaluateScroll(
        signal: ScrollSignal,
        shortVideoRuns: ShortVideoRuns,
        currentVisibility: FeedVisibility
    ): StrategyResult {
        val viewId = signal.viewIdResourceName
        if (viewId != null && viewId in confirmedPagerIds) {
            return evaluatePagerWithRuns(
                packageName = packageName,
                surfaceKey = viewId,
                signal = signal,
                shortVideoRuns = shortVideoRuns,
                confidence = DetectionConfidence.CONFIRMED,
                source = DetectionSource.VIEW_ID_INDEX,
                feedVisibility = FeedVisibility.IN_SHORT_FEED_CONFIRMED
            )
        }
        if (viewId != null && viewId in nonShortIds) {
            return StrategyResult.UncertainOrNonShortFeed(FeedVisibility.NOT_IN_SHORT_FEED)
        }
        return StrategyResult.UncertainOrNonShortFeed(FeedVisibility.UNKNOWN)
    }
}
