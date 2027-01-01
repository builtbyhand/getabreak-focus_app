package com.getabreak.app.scrollintelligence.detection

import com.getabreak.app.scrollintelligence.model.DetectionConfidence
import com.getabreak.app.scrollintelligence.model.DetectionSource
import com.getabreak.app.scrollintelligence.model.FeedVisibility
import com.getabreak.app.scrollintelligence.model.ScrollSignal
import com.getabreak.app.scrollintelligence.model.SupportedAppsRegistry
import com.getabreak.app.util.ShortVideoRuns

class InstagramDetectionStrategy(
    override val packageName: String = SupportedAppsRegistry.INSTAGRAM
) : FeedDetectionStrategy {

    override val limitationsNote: String =
        "Relies on Instagram's clips_viewer_view_pager resource ID and Reels window class hints, " +
            "with single-item pager and ContentTreeProbe full-screen pager fallbacks when view IDs " +
            "are omitted or renamed. Main feed, DMs, and comments are excluded."

    private val confirmedPagerIds = setOf(
        "$packageName:id/clips_viewer_view_pager",
        "$packageName:id/clips_viewer_recycler_view"
    )

    private val nonShortFeedIds = setOf(
        "$packageName:id/recycler_view",
        "$packageName:id/comment_composer_parent",
        "$packageName:id/direct_thread_recycler_view"
    )

    override fun evaluateWindowChange(
        className: String,
        currentVisibility: FeedVisibility
    ): FeedVisibility {
        val lower = className.lowercase()
        return when {
            "clips" in lower || "reels" in lower -> FeedVisibility.IN_SHORT_FEED_CONFIRMED
            "direct" in lower || "comment" in lower || "profile" in lower || "camera" in lower ->
                FeedVisibility.NOT_IN_SHORT_FEED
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
        if (viewId != null && (viewId in nonShortFeedIds || "comment" in viewId.lowercase() || "direct" in viewId.lowercase())) {
            return StrategyResult.UncertainOrNonShortFeed(FeedVisibility.NOT_IN_SHORT_FEED)
        }
        // If window state confirmed we are in Clips/Reels, or a single-item ViewPager/RecyclerView scrolled
        val lowerClass = signal.className.lowercase()
        val isPagerLike = "viewpager" in lowerClass || "pager" in lowerClass
        val isSingleItemPager = signal.fromIndex >= 0 && signal.toIndex == signal.fromIndex && signal.itemCount > 1
        val isSingleItemRecycler = "recycler" in lowerClass && isSingleItemPager
        if ((isPagerLike || isSingleItemRecycler) && (currentVisibility == FeedVisibility.IN_SHORT_FEED_CONFIRMED || isSingleItemPager)) {
            return evaluatePagerWithRuns(
                packageName = packageName,
                surfaceKey = "ig_clips_viewpager_fallback",
                signal = signal,
                shortVideoRuns = shortVideoRuns,
                confidence = DetectionConfidence.ESTIMATED,
                source = DetectionSource.CLASS_HIERARCHY,
                feedVisibility = FeedVisibility.IN_SHORT_FEED_ESTIMATED
            )
        }
        return StrategyResult.UncertainOrNonShortFeed(FeedVisibility.UNKNOWN)
    }
}
