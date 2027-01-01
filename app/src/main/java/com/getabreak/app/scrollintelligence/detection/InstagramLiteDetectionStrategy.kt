package com.getabreak.app.scrollintelligence.detection

import com.getabreak.app.scrollintelligence.model.DetectionConfidence
import com.getabreak.app.scrollintelligence.model.DetectionSource
import com.getabreak.app.scrollintelligence.model.FeedVisibility
import com.getabreak.app.scrollintelligence.model.ScrollSignal
import com.getabreak.app.scrollintelligence.model.SupportedAppsRegistry
import com.getabreak.app.util.ShortVideoRuns

class InstagramLiteDetectionStrategy(
    override val packageName: String = SupportedAppsRegistry.INSTAGRAM_LITE
) : FeedDetectionStrategy {

    override val limitationsNote: String =
        "Instagram Lite uses a lightweight rendering shell that frequently omits viewIdResourceName. " +
            "Detections without a confirmed pager ID are marked ESTIMATED and require ViewPager-like " +
            "paging signals; regular feed scrolling may be ignored to avoid false positives."

    private val confirmedPagerIds = setOf(
        "$packageName:id/clips_viewer_view_pager",
        "$packageName:id/reel_viewer_view_pager"
    )

    override fun evaluateWindowChange(
        className: String,
        currentVisibility: FeedVisibility
    ): FeedVisibility {
        val lower = className.lowercase()
        return when {
            "clips" in lower || "reel" in lower -> FeedVisibility.IN_SHORT_FEED_ESTIMATED
            "direct" in lower || "comment" in lower || "login" in lower ->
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

        val lowerClass = signal.className.lowercase()
        val isPagerLike = "viewpager" in lowerClass ||
            (signal.fromIndex >= 0 && signal.toIndex == signal.fromIndex && signal.itemCount > 1)
        if (isPagerLike && (currentVisibility == FeedVisibility.IN_SHORT_FEED_ESTIMATED || signal.fromIndex >= 0)) {
            return evaluatePagerWithRuns(
                packageName = packageName,
                surfaceKey = "ig_lite_pager",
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
