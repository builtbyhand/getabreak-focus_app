package com.getabreak.app.scrollintelligence.detection

import com.getabreak.app.scrollintelligence.model.DetectionConfidence
import com.getabreak.app.scrollintelligence.model.DetectionSource
import com.getabreak.app.scrollintelligence.model.FeedVisibility
import com.getabreak.app.scrollintelligence.model.ScrollSignal
import com.getabreak.app.scrollintelligence.model.SupportedAppsRegistry
import com.getabreak.app.util.ShortVideoRuns

class FacebookLiteDetectionStrategy(
    override val packageName: String = SupportedAppsRegistry.FACEBOOK_LITE
) : FeedDetectionStrategy {
    override val limitationsNote: String =
        "Facebook Lite renders its UI with custom lightweight views that rarely expose standard " +
            "viewIdResourceName values. Explicit Reels pager IDs, confirmed ViewPager/single-item " +
            "pager transitions, or ContentTreeProbe full-screen pagers are counted (as ESTIMATED); " +
            "ambiguous News Feed scrolls are suppressed."

    private val confirmedPagerIds = setOf(
        "$packageName:id/reels_viewer_pager",
        "$packageName:id/fb_shorts_viewer_pager"
    )

    private fun isConfirmedReelsId(viewId: String): Boolean {
        if (viewId in confirmedPagerIds) return true
        val lower = viewId.lowercase()
        return ("reels_viewer" in lower || "fb_shorts" in lower) && "comment" !in lower
    }

    override fun evaluateWindowChange(
        className: String,
        currentVisibility: FeedVisibility
    ): FeedVisibility {
        val lower = className.lowercase()
        return when {
            "reels" in lower || "shorts" in lower -> FeedVisibility.IN_SHORT_FEED_ESTIMATED
            "feed" in lower || "chat" in lower || "message" in lower ->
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
        if (viewId != null && isConfirmedReelsId(viewId)) {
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
            if ("feed" in lowerId || "comment" in lowerId || "chat" in lowerId || "message" in lowerId) {
                return StrategyResult.UncertainOrNonShortFeed(FeedVisibility.NOT_IN_SHORT_FEED)
            }
        }

        val lowerClass = signal.className.lowercase()
        val isSingleItemPager = signal.fromIndex >= 0 && signal.toIndex == signal.fromIndex && signal.itemCount > 1
        val isPagerLike = "viewpager" in lowerClass || "pager" in lowerClass || isSingleItemPager
        val inReelsWindow = currentVisibility == FeedVisibility.IN_SHORT_FEED_ESTIMATED ||
            currentVisibility == FeedVisibility.IN_SHORT_FEED_CONFIRMED

        if (isPagerLike && (inReelsWindow || isSingleItemPager)) {
            return evaluatePagerWithRuns(
                packageName = packageName,
                surfaceKey = "fb_lite_pager",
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
