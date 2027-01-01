package com.getabreak.app.util

import android.os.SystemClock

/**
 * Counts the short videos swiped past on a pager, one run per app. A run is the stretch of
 * swiping on one surface; it ends after [GAP_MS] without a swipe, or when the swiping moves to
 * another surface.
 *
 * A video counts when the pager moves forward past the highest index already counted ([Run.maxIndex]),
 * so momentum events and back-and-forth swiping never double count. If `fromIndex` is present
 * but stays constant across forward non-zero-delta events at least [CONSTANT_INDEX_SPACING_MS]
 * apart, the run switches to swipe-burst counting after 2 such events. A pager that reports no
 * position (`fromIndex < 0`) counts one video per forward swipe spaced at least [BURST_SPACING_MS]
 * apart. Backward swipes never count.
 */
class ShortVideoRuns(private val nowMs: () -> Long = { SystemClock.elapsedRealtime() }) {
    /**
     * How long the run has been going and how many videos were swiped past in it.
     * @param fresh whether this event started the run
     * @param newVideos how many new videos this single event added (0 or 1)
     */
    data class Snapshot(
        val durationMs: Long,
        val videos: Int,
        val fresh: Boolean,
        val newVideos: Int = 0
    )

    private class Run(val surfaceId: String, val startMs: Long) {
        var lastEventMs = startMs
        var maxIndex = -1
        var firstEventCounted = false
        var constantIndexSwipes = 0
        var lastConstantSwipeMs = startMs
        var useSwipeBurstFallback = false

        /** Far enough back that the first forward event of the run is a swipe of its own. */
        var lastSwipeMs = startMs - BURST_SPACING_MS
        var videos = 0
    }

    private val runs = HashMap<String, Run>()

    /**
     * Registers a scroll event on a short-video pager.
     * @param fromIndex the pager's first visible position after the event, or -1 where it reports
     * none
     * @param forward whether the event moved on rather than back
     * @param scrollDeltaY vertical scroll delta in pixels/units (non-zero indicates actual motion)
     */
    @Synchronized
    fun onScrollEvent(
        packageName: String,
        surfaceId: String,
        fromIndex: Int,
        forward: Boolean,
        scrollDeltaY: Int = 1
    ): Snapshot {
        val now = nowMs()
        var run = runs[packageName]
        val fresh = run == null || run.surfaceId != surfaceId || now - run.lastEventMs > GAP_MS
        if (fresh || run == null) {
            run = Run(surfaceId, now)
            runs[packageName] = run
        }
        run.lastEventMs = now
        val beforeVideos = run.videos

        if (fromIndex >= 0 && !run.useSwipeBurstFallback) {
            when {
                run.maxIndex < 0 -> {
                    run.maxIndex = fromIndex
                    run.lastConstantSwipeMs = now
                    if (fromIndex >= 1 && forward) {
                        run.videos++
                        run.firstEventCounted = true
                        run.lastSwipeMs = now
                    }
                }
                fromIndex > run.maxIndex -> {
                    val isInitialMomentum =
                        run.firstEventCounted && run.videos == 1 && (now - run.startMs) < INITIAL_MOMENTUM_MS
                    run.maxIndex = fromIndex
                    run.constantIndexSwipes = 0
                    if (!isInitialMomentum && forward) {
                        run.videos++
                        run.lastSwipeMs = now
                    }
                }
                fromIndex == run.maxIndex && forward && scrollDeltaY != 0 -> {
                    if (now - run.lastConstantSwipeMs >= CONSTANT_INDEX_SPACING_MS) {
                        run.constantIndexSwipes++
                        run.lastConstantSwipeMs = now
                        if (run.constantIndexSwipes >= 2) {
                            run.useSwipeBurstFallback = true
                            run.lastSwipeMs = now
                            run.videos++
                        }
                    }
                }
            }
        } else if (forward && now - run.lastSwipeMs >= BURST_SPACING_MS) {
            run.lastSwipeMs = now
            run.videos++
        }

        return Snapshot(now - run.startMs, run.videos, fresh, newVideos = run.videos - beforeVideos)
    }

    /** Forgets the app's run, after a break fired on it. */
    @Synchronized
    fun reset(packageName: String) {
        runs.remove(packageName)
    }

    companion object {
        /** A pause this long without a swipe ends the run. */
        const val GAP_MS = 45_000L

        /** Events closer than this are one swipe's momentum when no position is reported. */
        const val BURST_SPACING_MS = 600L

        /** Minimum gap between constant-index forward swipes before switching to burst mode. */
        const val CONSTANT_INDEX_SPACING_MS = 800L

        /** Window in which an index advance after a `fromIndex >= 1` start is treated as the same swipe's momentum. */
        private const val INITIAL_MOMENTUM_MS = 250L
    }
}
