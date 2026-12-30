package com.getabreak.app.scrollintelligence.detection

import com.getabreak.app.scrollintelligence.model.DetectionConfidence
import com.getabreak.app.scrollintelligence.model.DetectionSource
import com.getabreak.app.scrollintelligence.model.FeedVisibility
import com.getabreak.app.scrollintelligence.model.ScrollSignal
import com.getabreak.app.scrollintelligence.model.SupportedAppsRegistry
import com.getabreak.app.util.ShortVideoRuns

class FacebookLiteDetectionStrategy : FeedDetectionStrategy {
    override val packageName: String = SupportedAppsRegistry.FACEBOOK_LITE

    override val limitationsNote: String =
        "Facebook Lite renders its UI with custom lightweight views that rarely expose standard " +
            "viewIdResourceName values. Only explicit Reels pager IDs or confirmed ViewPager " +
            "transitions are counted (as ESTIMATED); ambiguous News Feed scrolls are suppressed."

    private val confirmedPagerIds = setOf(
        "$packageName:id/reels_viewer_pager"
    )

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

        if ("viewpager" in signal.className.lowercase() &&
            currentVisibility == FeedVisibility.IN_SHORT_FEED_ESTIMATED
        ) {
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
