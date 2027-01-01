package com.getabreak.app.scrollintelligence.detection

import com.getabreak.app.scrollintelligence.model.DetectionConfidence
import com.getabreak.app.scrollintelligence.model.DetectionSource
import com.getabreak.app.scrollintelligence.model.FeedVisibility
import com.getabreak.app.scrollintelligence.model.ScrollSignal
import com.getabreak.app.util.ShortVideoRuns

sealed class StrategyResult {
    abstract val feedVisibility: FeedVisibility

    data class VideoDetected(
        val confidence: DetectionConfidence,
        val source: DetectionSource,
        override val feedVisibility: FeedVisibility
    ) : StrategyResult()

    data class DuplicateOrMomentumSuppressed(
        override val feedVisibility: FeedVisibility
    ) : StrategyResult()

    data class UncertainOrNonShortFeed(
        override val feedVisibility: FeedVisibility
    ) : StrategyResult()
}

/**
 * Package-specific strategy for determining whether the user is in an app's short-form video
 * feed and recognizing distinct video transitions without false positives.
 */
interface FeedDetectionStrategy {
    val packageName: String
    val limitationsNote: String

    fun evaluateWindowChange(
        className: String,
        currentVisibility: FeedVisibility
    ): FeedVisibility

    fun evaluateScroll(
        signal: ScrollSignal,
        shortVideoRuns: ShortVideoRuns,
        currentVisibility: FeedVisibility
    ): StrategyResult
}

/**
 * Shared helper for strategies that rely on [ShortVideoRuns] once a surface is classified.
 */
internal fun evaluatePagerWithRuns(
    packageName: String,
    surfaceKey: String,
    signal: ScrollSignal,
    shortVideoRuns: ShortVideoRuns,
    confidence: DetectionConfidence,
    source: DetectionSource,
    feedVisibility: FeedVisibility
): StrategyResult {
    val snapshot = shortVideoRuns.onScrollEvent(
        packageName = packageName,
        surfaceId = surfaceKey,
        fromIndex = signal.fromIndex,
        forward = signal.isForward,
        scrollDeltaY = signal.scrollDeltaY
    )
    return if (snapshot.newVideos > 0) {
        StrategyResult.VideoDetected(
            confidence = confidence,
            source = if (signal.fromIndex >= 0) source else DetectionSource.VIEW_ID_SWIPE,
            feedVisibility = feedVisibility
        )
    } else {
        StrategyResult.DuplicateOrMomentumSuppressed(feedVisibility)
    }
}

/**
 * Fallback strategy for user-added custom short-video packages that use a ViewPager or
 * single-item RecyclerView pager.
 */
class GenericShortVideoDetectionStrategy(
    override val packageName: String
) : FeedDetectionStrategy {
    override val limitationsNote: String =
        "Custom package detection relies on ViewPager / single-item pager scroll events and " +
            "reel/shorts window hints."

    override fun evaluateWindowChange(
        className: String,
        currentVisibility: FeedVisibility
    ): FeedVisibility {
        val lower = className.lowercase()
        return when {
            "reel" in lower || "shorts" in lower || "clips" in lower || "spotlight" in lower ->
                FeedVisibility.IN_SHORT_FEED_ESTIMATED
            "comment" in lower || "chat" in lower || "search" in lower || "settings" in lower ->
                FeedVisibility.NOT_IN_SHORT_FEED
            else -> currentVisibility
        }
    }

    override fun evaluateScroll(
        signal: ScrollSignal,
        shortVideoRuns: ShortVideoRuns,
        currentVisibility: FeedVisibility
    ): StrategyResult {
        val viewId = signal.viewIdResourceName?.lowercase().orEmpty()
        if ("reel" in viewId || "shorts" in viewId || "clips" in viewId || "spotlight" in viewId) {
            return evaluatePagerWithRuns(
                packageName = packageName,
                surfaceKey = signal.viewIdResourceName ?: "custom_id_pager",
                signal = signal,
                shortVideoRuns = shortVideoRuns,
                confidence = DetectionConfidence.CONFIRMED,
                source = DetectionSource.VIEW_ID_INDEX,
                feedVisibility = FeedVisibility.IN_SHORT_FEED_CONFIRMED
            )
        }
        val lowerClass = signal.className.lowercase()
        val isSingleItemPager = signal.fromIndex >= 0 && signal.toIndex == signal.fromIndex && signal.itemCount > 1
        val isPager = "viewpager" in lowerClass || "pager" in lowerClass
        if (isPager || (isSingleItemPager && currentVisibility == FeedVisibility.IN_SHORT_FEED_ESTIMATED)) {
            return evaluatePagerWithRuns(
                packageName = packageName,
                surfaceKey = "custom_generic_pager",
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
