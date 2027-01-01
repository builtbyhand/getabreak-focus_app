package com.getabreak.app.scrollintelligence.detection

import com.getabreak.app.scrollintelligence.model.DetectionConfidence
import com.getabreak.app.scrollintelligence.model.DetectionSource
import com.getabreak.app.scrollintelligence.model.FeedVisibility
import com.getabreak.app.scrollintelligence.model.ScrollSignal
import com.getabreak.app.scrollintelligence.model.SupportedAppsRegistry
import com.getabreak.app.util.ShortVideoRuns

class FacebookDetectionStrategy(
    override val packageName: String = SupportedAppsRegistry.FACEBOOK
) : FeedDetectionStrategy {

    override val limitationsNote: String =
        "Relies on Facebook Reels pager IDs (reels_viewer_pager / fb_shorts_viewer_pager) and " +
            "Reels window class hints, with single-item pager and ContentTreeProbe full-screen pager " +
            "fallbacks when IDs are renamed. Inline Reels previews inside the main News Feed are excluded."

    private val confirmedPagerIds = setOf(
        "$packageName:id/reels_viewer_pager",
        "$packageName:id/fb_shorts_viewer_pager"
    )

    override fun evaluateWindowChange(
        className: String,
        currentVisibility: FeedVisibility
    ): FeedVisibility {
        val lower = className.lowercase()
        return when {
            "reels" in lower || "fbshorts" in lower || "short_video" in lower ->
                FeedVisibility.IN_SHORT_FEED_CONFIRMED
            "newsfeed" in lower || "composer" in lower || "messenger" in lower ->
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
        if (viewId != null) {
            val lowerId = viewId.lowercase()
            if ("feed" in lowerId || "comment" in lowerId || "messenger" in lowerId) {
                return StrategyResult.UncertainOrNonShortFeed(FeedVisibility.NOT_IN_SHORT_FEED)
            }
        }
        val lowerClass = signal.className.lowercase()
        val isPagerLike = "viewpager" in lowerClass || "pager" in lowerClass
        val isSingleItemPager = signal.fromIndex >= 0 && signal.toIndex == signal.fromIndex && signal.itemCount > 1
        val isSingleItemRecycler = "recycler" in lowerClass && isSingleItemPager
        if ((isPagerLike || isSingleItemRecycler) && (currentVisibility == FeedVisibility.IN_SHORT_FEED_CONFIRMED || isSingleItemPager)) {
            return evaluatePagerWithRuns(
                packageName = packageName,
                surfaceKey = "fb_reels_viewpager_fallback",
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
