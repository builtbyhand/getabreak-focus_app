package com.getabreak.app.scrollintelligence.detection

import com.getabreak.app.scrollintelligence.model.DetectionConfidence
import com.getabreak.app.scrollintelligence.model.DetectionSource
import com.getabreak.app.scrollintelligence.model.FeedVisibility
import com.getabreak.app.scrollintelligence.model.ScrollSignal
import com.getabreak.app.scrollintelligence.model.SupportedAppsRegistry
import com.getabreak.app.util.ShortVideoRuns

class SnapchatDetectionStrategy(
    override val packageName: String = SupportedAppsRegistry.SNAPCHAT
) : FeedDetectionStrategy {
    override val limitationsNote: String =
        "Relies on Snapchat's spotlight_container / spotlight_view_pager IDs and Opera/Spotlight " +
            "window hints, with single-item pager and ContentTreeProbe full-screen pager fallbacks. " +
            "Chat, Camera, Map, and non-Spotlight Stories are excluded."

    private val confirmedPagerIds = setOf(
        "$packageName:id/spotlight_container",
        "$packageName:id/spotlight_view_pager",
        "$packageName:id/opera_page_view"
    )

    private fun isConfirmedSpotlightId(viewId: String): Boolean {
        if (viewId in confirmedPagerIds) return true
        val lower = viewId.lowercase()
        return ("spotlight" in lower || "opera_page" in lower) &&
            "chat" !in lower && "camera" !in lower && "map" !in lower && "stories" !in lower
    }

    private fun isExcludedId(viewId: String): Boolean {
        val lower = viewId.lowercase()
        return "chat" in lower || "camera" in lower || "map" in lower || "stories" in lower
    }

    override fun evaluateWindowChange(
        className: String,
        currentVisibility: FeedVisibility
    ): FeedVisibility {
        val lower = className.lowercase()
        return when {
            "spotlight" in lower -> FeedVisibility.IN_SHORT_FEED_CONFIRMED
            "chat" in lower || "camera" in lower || "map" in lower ->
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
        if (viewId != null && isConfirmedSpotlightId(viewId)) {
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
        if (viewId != null && isExcludedId(viewId)) {
            return StrategyResult.UncertainOrNonShortFeed(FeedVisibility.NOT_IN_SHORT_FEED)
        }

        val lowerClass = signal.className.lowercase()
        val isSingleItemPager = signal.fromIndex >= 0 && signal.toIndex == signal.fromIndex && signal.itemCount > 1
        val isOperaOrPager = "viewpager" in lowerClass || "opera" in lowerClass || "pager" in lowerClass

        if ((currentVisibility == FeedVisibility.IN_SHORT_FEED_CONFIRMED ||
                currentVisibility == FeedVisibility.IN_SHORT_FEED_ESTIMATED) &&
            (isOperaOrPager || isSingleItemPager)
        ) {
            return evaluatePagerWithRuns(
                packageName = packageName,
                surfaceKey = "snap_spotlight_fallback",
                signal = signal,
                shortVideoRuns = shortVideoRuns,
                confidence = DetectionConfidence.ESTIMATED,
                source = DetectionSource.CLASS_HIERARCHY,
                feedVisibility = FeedVisibility.IN_SHORT_FEED_ESTIMATED
            )
        }

        if (("opera" in lowerClass || "pager" in lowerClass || "recycler" in lowerClass) && isSingleItemPager) {
            return evaluatePagerWithRuns(
                packageName = packageName,
                surfaceKey = "snap_spotlight_fallback",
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
