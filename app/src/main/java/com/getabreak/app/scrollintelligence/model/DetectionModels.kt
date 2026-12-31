package com.getabreak.app.scrollintelligence.model

import java.time.LocalDate

enum class DetectionConfidence {
    /** Matched a known short-form video pager view ID or explicit short-video player state. */
    CONFIRMED,

    /**
     * Inferred from a combination of package-specific container hints, full-screen vertical
     * paging behavior, and temporal debouncing where stable view IDs are unavailable (e.g. Lite apps).
     */
    ESTIMATED,

    /** Ambiguous or unsupported UI state; never increments any Reel counter. */
    UNCERTAIN
}

enum class DetectionSource {
    VIEW_ID_INDEX,
    VIEW_ID_SWIPE,
    CLASS_HIERARCHY,
    HEURISTIC_SCROLL
}

/**
 * Minimal, privacy-safe signal extracted from an AccessibilityEvent.
 * Contains no text content, messages, or screenshots.
 */
data class ScrollSignal(
    val packageName: String,
    val className: String,
    val viewIdResourceName: String?,
    val fromIndex: Int,
    val toIndex: Int,
    val itemCount: Int,
    val scrollDeltaY: Int,
    val isForward: Boolean,
    val timestampMs: Long
)

enum class FeedVisibility {
    IN_SHORT_FEED_CONFIRMED,
    IN_SHORT_FEED_ESTIMATED,
    NOT_IN_SHORT_FEED,
    UNKNOWN
}

data class DetectionEvent(
    val eventId: String,
    val packageName: String,
    val timestampMs: Long,
    val localDate: LocalDate,
    val sessionId: String,
    val confidence: DetectionConfidence,
    val source: DetectionSource
)

data class DetectionState(
    val localDate: LocalDate = LocalDate.now(),
    val isTrackingPaused: Boolean = false,
    val activePackage: String? = null,
    val activeFeedVisibility: FeedVisibility = FeedVisibility.UNKNOWN,
    val isShortFormSurfaceActive: Boolean = false,
    val activeSessionId: String? = null,
    val perAppCounts: Map<String, Int> = emptyMap(),
    val combinedDailyCount: Int = 0,
    val confirmedPerAppCounts: Map<String, Int> = emptyMap(),
    val confirmedCombinedDailyCount: Int = 0
) {
    fun countFor(packageName: String): Int = perAppCounts[packageName] ?: 0
    fun confirmedCountFor(packageName: String): Int = confirmedPerAppCounts[packageName] ?: 0
}

data class PackageDiagnostics(
    val packageName: String,
    val eventsReceived: Long = 0L,
    val confirmedDetections: Long = 0L,
    val estimatedDetections: Long = 0L,
    val duplicatesSuppressed: Long = 0L,
    val uncertainSuppressed: Long = 0L,
    val lastDetectionTimestampMs: Long? = null,
    val lastConfidence: DetectionConfidence? = null,
    val lastFeedVisibility: FeedVisibility = FeedVisibility.UNKNOWN
)

data class DetectionDiagnostics(
    val isServiceConnected: Boolean = false,
    val isTrackingPaused: Boolean = false,
    val perPackage: Map<String, PackageDiagnostics> = emptyMap()
)
