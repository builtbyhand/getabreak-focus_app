package com.getabreak.app.scrollintelligence.detection

import com.getabreak.app.scrollintelligence.model.DetectionConfidence
import com.getabreak.app.scrollintelligence.model.DetectionSource
import com.getabreak.app.scrollintelligence.model.FeedVisibility
import com.getabreak.app.scrollintelligence.model.ScrollSignal
import com.getabreak.app.scrollintelligence.model.SupportedAppsRegistry
import com.getabreak.app.util.ShortVideoRuns

class YouTubeDetectionStrategy(
    override val packageName: String = SupportedAppsRegistry.YOUTUBE
) : FeedDetectionStrategy {
    override val limitationsNote: String =
        "Relies on YouTube's reel_recycler / reel_player_page_container IDs for confirmed Shorts " +
            "tracking, with a ViewPager/single-item pager fallback when YouTube omits or renames IDs. " +
            "Long-form video watch pages, home feed, and comments are excluded."

    private val confirmedPagerIds = setOf(
        "$packageName:id/reel_recycler",
        "$packageName:id/reel_player_page_container",
        "$packageName:id/reel_watch_pager",
        "$packageName:id/shorts_player_pager"
    )

    private val nonShortIds = setOf(
        "$packageName:id/results",
        "$packageName:id/watch_list",
        "$packageName:id/comments"
    )

    private fun isConfirmedShortsId(viewId: String): Boolean {
        if (viewId in confirmedPagerIds) return true
        val lower = viewId.lowercase()
        return ("reel_recycler" in lower || "reel_player" in lower || "reel_watch" in lower || "shorts_pager" in lower) &&
            "comment" !in lower && "watch_list" !in lower && "results" !in lower
    }

    private fun isNonShortId(viewId: String): Boolean {
        if (viewId in nonShortIds) return true
        val lower = viewId.lowercase()
        return "watch_list" in lower || "comments" in lower || "results" in lower
    }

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
        if (viewId != null && isConfirmedShortsId(viewId)) {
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
        if (viewId != null && isNonShortId(viewId)) {
            return StrategyResult.UncertainOrNonShortFeed(FeedVisibility.NOT_IN_SHORT_FEED)
        }

        val lowerClass = signal.className.lowercase()
        val isSingleItemPager = signal.fromIndex >= 0 && signal.toIndex == signal.fromIndex && signal.itemCount > 1
        val isViewPager = "viewpager" in lowerClass || "pager" in lowerClass
        val inConfirmedOrEstimatedShorts =
            currentVisibility == FeedVisibility.IN_SHORT_FEED_CONFIRMED ||
                currentVisibility == FeedVisibility.IN_SHORT_FEED_ESTIMATED

        if (inConfirmedOrEstimatedShorts && (isViewPager || ("recycler" in lowerClass && isSingleItemPager))) {
            return evaluatePagerWithRuns(
                packageName = packageName,
                surfaceKey = "yt_shorts_pager_fallback",
                signal = signal,
                shortVideoRuns = shortVideoRuns,
                confidence = DetectionConfidence.ESTIMATED,
                source = DetectionSource.CLASS_HIERARCHY,
                feedVisibility = FeedVisibility.IN_SHORT_FEED_ESTIMATED
            )
        }

        // Single-Activity tab switches into Shorts may not emit a Shorts window class name;
        // a full-screen ViewPager or single-item RecyclerView pager without a non-short ID is treated as ESTIMATED Shorts.
        if (viewId == null && isSingleItemPager && (isViewPager || "recycler" in lowerClass)) {
            return evaluatePagerWithRuns(
                packageName = packageName,
                surfaceKey = "yt_shorts_pager_fallback",
                signal = signal,
                shortVideoRuns = shortVideoRuns,
                confidence = DetectionConfidence.ESTIMATED,
                source = DetectionSource.HEURISTIC_SCROLL,
                feedVisibility = FeedVisibility.IN_SHORT_FEED_ESTIMATED
            )
        }

        return StrategyResult.UncertainOrNonShortFeed(FeedVisibility.UNKNOWN)
    }
}
