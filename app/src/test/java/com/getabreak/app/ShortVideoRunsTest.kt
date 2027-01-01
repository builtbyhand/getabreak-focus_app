package com.getabreak.app

import com.getabreak.app.util.ShortVideoRuns
import org.junit.Assert.assertEquals
import org.junit.Test

class ShortVideoRunsTest {
    private var now = 0L
    private val runs = ShortVideoRuns { now }

    @Test
    fun `one swipe is one video, whether or not the pager reports positions, and a swipe back is none`() {
        // the momentum of one swipe reports the old page and then the new one, several times over
        var run = runs.onScrollEvent("app", "pager", fromIndex = 3, forward = true)
        repeat(4) {
            now += 50
            run = runs.onScrollEvent("app", "pager", fromIndex = 4, forward = true)
        }
        assertEquals(1, run.videos)
        now += 10_000
        run = runs.onScrollEvent("app", "pager", fromIndex = 3, forward = false)
        assertEquals(1, run.videos)

        // a pager that reports no positions: the events of one swipe are one video
        runs.reset("app")
        repeat(5) {
            now += 50
            run = runs.onScrollEvent("app", "pager", fromIndex = -1, forward = true)
        }
        assertEquals(1, run.videos)
        now += 10_000
        run = runs.onScrollEvent("app", "pager", fromIndex = -1, forward = true)
        assertEquals(2, run.videos)
    }

    @Test
    fun `increasing index counts cleanly and back-and-forth never double counts`() {
        var snap = runs.onScrollEvent("yt", "pager", fromIndex = 0, forward = true)
        assertEquals(0, snap.newVideos)
        now += 1_500
        snap = runs.onScrollEvent("yt", "pager", fromIndex = 1, forward = true)
        assertEquals(1, snap.videos)
        now += 1_500
        snap = runs.onScrollEvent("yt", "pager", fromIndex = 2, forward = true)
        assertEquals(2, snap.videos)

        // Swipe back to 1, then forward to 2 again -> must NOT double count 2
        now += 1_500
        snap = runs.onScrollEvent("yt", "pager", fromIndex = 1, forward = false)
        assertEquals(2, snap.videos)
        now += 1_500
        snap = runs.onScrollEvent("yt", "pager", fromIndex = 2, forward = true)
        assertEquals(2, snap.videos)

        // Advance past highest counted index (2 -> 3) -> counts
        now += 1_500
        snap = runs.onScrollEvent("yt", "pager", fromIndex = 3, forward = true)
        assertEquals(3, snap.videos)
    }

    @Test
    fun `constant index switches to swipe-burst counting after 2 spaced forward events`() {
        var snap = runs.onScrollEvent("yt", "pager", fromIndex = 0, forward = true, scrollDeltaY = 400)
        assertEquals(0, snap.videos)

        // 1st constant-index forward swipe (>= 800ms later)
        now += 900
        snap = runs.onScrollEvent("yt", "pager", fromIndex = 0, forward = true, scrollDeltaY = 400)
        assertEquals(0, snap.videos)

        // 2nd constant-index forward swipe -> switches to swipe-burst and counts
        now += 900
        snap = runs.onScrollEvent("yt", "pager", fromIndex = 0, forward = true, scrollDeltaY = 400)
        assertEquals(1, snap.videos)

        // Momentum within 600ms does not double count
        now += 100
        snap = runs.onScrollEvent("yt", "pager", fromIndex = 0, forward = true, scrollDeltaY = 200)
        assertEquals(1, snap.videos)

        // Next swipe after 600ms counts
        now += 800
        snap = runs.onScrollEvent("yt", "pager", fromIndex = 0, forward = true, scrollDeltaY = 400)
        assertEquals(2, snap.videos)
    }

    @Test
    fun `idle resumption with fromIndex greater than or equal to 1 counts the first forward swipe`() {
        var snap = runs.onScrollEvent("yt", "pager", fromIndex = 0, forward = true)
        now += 1_000
        snap = runs.onScrollEvent("yt", "pager", fromIndex = 1, forward = true)
        assertEquals(1, snap.videos)

        // Idle gap > 45s starts a new run; resuming at fromIndex = 2 counts immediately
        now += 50_000
        snap = runs.onScrollEvent("yt", "pager", fromIndex = 2, forward = true)
        assertEquals(1, snap.newVideos)
        assertEquals(1, snap.videos)
    }
}
