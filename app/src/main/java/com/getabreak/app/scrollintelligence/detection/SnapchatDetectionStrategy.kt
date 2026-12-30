package com.getabreak.app.scrollintelligence.detection

import com.getabreak.app.scrollintelligence.model.DetectionConfidence
import com.getabreak.app.scrollintelligence.model.DetectionSource
import com.getabreak.app.scrollintelligence.model.FeedVisibility
import com.getabreak.app.scrollintelligence.model.ScrollSignal
import com.getabreak.app.scrollintelligence.model.SupportedAppsRegistry
import com.getabreak.app.util.ShortVideoRuns

class SnapchatDetectionStrategy : FeedDetectionStrategy {
    override val packageName: String = SupportedAppsRegistry.SNAPCHAT

    override val limitationsNote: String =
        "Relies on Snapchat's spotlight_container view ID and Spotlight window hints. " +
            "Chat, Camera, Map, and non-Spotlight Stories are excluded."

    private val confirmedPagerIds = setOf(
        "$packageName:id/spotlight_container",
        "$packageName:id/spotlight_view_pager"
    )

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
        if (currentVisibility == FeedVisibility.IN_SHORT_FEED_CONFIRMED &&
            viewId == null &&
            ("viewpager" in signal.className.lowercase() || "opera" in signal.className.lowercase())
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
        return StrategyResult.UncertainOrNonShortFeed(FeedVisibility.UNKNOWN)
    }
}
