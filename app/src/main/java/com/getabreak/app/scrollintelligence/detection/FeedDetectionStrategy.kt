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
        forward = signal.isForward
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
