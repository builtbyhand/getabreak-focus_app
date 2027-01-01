package com.getabreak.app

import com.getabreak.app.data.ReelEvent
import com.getabreak.app.data.ScrollingSession
import com.getabreak.app.data.repository.ScrollIntelligenceSink
import com.getabreak.app.scrollintelligence.detection.DetectionCoordinator
import com.getabreak.app.scrollintelligence.detection.StrategyResult
import com.getabreak.app.scrollintelligence.model.DetectionConfidence
import com.getabreak.app.scrollintelligence.model.ScrollSignal
import com.getabreak.app.scrollintelligence.model.SupportedAppsRegistry
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ScrollIntelligenceDetectionTest {

    private class FakeSink : ScrollIntelligenceSink {
        val events = mutableListOf<ReelEvent>()
        val sessions = linkedMapOf<String, ScrollingSession>()
        val rolloverGoals = linkedMapOf<LocalDate, Int>()

        override suspend fun recordReelEvent(event: ReelEvent) {
            events += event
        }

        override suspend fun upsertSession(session: ScrollingSession) {
            sessions[session.sessionId] = session
        }

        override suspend fun loadCountsForDate(date: LocalDate): Map<String, Int> {
            return events.filter { it.localDate == date }
                .groupingBy { it.packageName }
                .eachCount()
        }

        override suspend fun recordDailyRolloverGoal(date: LocalDate, totalDetected: Int) {
            rolloverGoals[date] = totalDetected
        }
    }

    private var elapsedMs = 1_000L
    private var wallMs = 1_700_000_000_000L
    private var today = LocalDate.of(2026, 12, 30)

    private fun createCoordinator(sink: FakeSink = FakeSink()): Pair<DetectionCoordinator, FakeSink> {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val coordinator = DetectionCoordinator(
            sink = sink,
            nowMs = { elapsedMs },
            wallClockMs = { wallMs },
            todayProvider = { today },
            scope = scope
        )
        return coordinator to sink
    }

    private fun signal(
        pkg: String,
        viewId: String? = null,
        className: String = "androidx.viewpager2.widget.ViewPager2",
        fromIndex: Int = 0,
        toIndex: Int = 0,
        itemCount: Int = 10,
        forward: Boolean = true
    ): ScrollSignal = ScrollSignal(
        packageName = pkg,
        className = className,
        viewIdResourceName = viewId,
        fromIndex = fromIndex,
        toIndex = toIndex,
        itemCount = itemCount,
        scrollDeltaY = if (forward) 500 else -500,
        isForward = forward,
        timestampMs = wallMs
    )

    @Test
    fun `instagram and instagram lite and all six packages maintain strictly separate counters`() {
        val (coordinator, _) = createCoordinator()

        // Instagram: 3 Reels
        coordinator.onForegroundApp(SupportedAppsRegistry.INSTAGRAM, "ClipsActivity")
        coordinator.onScrollEvent(signal(SupportedAppsRegistry.INSTAGRAM, "${SupportedAppsRegistry.INSTAGRAM}:id/clips_viewer_view_pager", fromIndex = 0))
        elapsedMs += 2_000
        coordinator.onScrollEvent(signal(SupportedAppsRegistry.INSTAGRAM, "${SupportedAppsRegistry.INSTAGRAM}:id/clips_viewer_view_pager", fromIndex = 1))
        elapsedMs += 2_000
        coordinator.onScrollEvent(signal(SupportedAppsRegistry.INSTAGRAM, "${SupportedAppsRegistry.INSTAGRAM}:id/clips_viewer_view_pager", fromIndex = 2))
        elapsedMs += 2_000
        coordinator.onScrollEvent(signal(SupportedAppsRegistry.INSTAGRAM, "${SupportedAppsRegistry.INSTAGRAM}:id/clips_viewer_view_pager", fromIndex = 3))

        // Instagram Lite: 2 Reels
        coordinator.onForegroundApp(SupportedAppsRegistry.INSTAGRAM_LITE, "ClipsViewerActivity")
        coordinator.onScrollEvent(signal(SupportedAppsRegistry.INSTAGRAM_LITE, null, fromIndex = 0))
        elapsedMs += 2_000
        coordinator.onScrollEvent(signal(SupportedAppsRegistry.INSTAGRAM_LITE, null, fromIndex = 1))
        elapsedMs += 2_000
        coordinator.onScrollEvent(signal(SupportedAppsRegistry.INSTAGRAM_LITE, null, fromIndex = 2))

        // YouTube Shorts: 1 Short
        coordinator.onForegroundApp(SupportedAppsRegistry.YOUTUBE, "ShortsActivity")
        coordinator.onScrollEvent(signal(SupportedAppsRegistry.YOUTUBE, "${SupportedAppsRegistry.YOUTUBE}:id/reel_recycler", fromIndex = 0))
        elapsedMs += 2_000
        coordinator.onScrollEvent(signal(SupportedAppsRegistry.YOUTUBE, "${SupportedAppsRegistry.YOUTUBE}:id/reel_recycler", fromIndex = 1))

        // Facebook: 1 Reel
        coordinator.onForegroundApp(SupportedAppsRegistry.FACEBOOK, "ReelsActivity")
        coordinator.onScrollEvent(signal(SupportedAppsRegistry.FACEBOOK, "${SupportedAppsRegistry.FACEBOOK}:id/reels_viewer_pager", fromIndex = 0))
        elapsedMs += 2_000
        coordinator.onScrollEvent(signal(SupportedAppsRegistry.FACEBOOK, "${SupportedAppsRegistry.FACEBOOK}:id/reels_viewer_pager", fromIndex = 1))

        // Facebook Lite: 1 Reel
        coordinator.onForegroundApp(SupportedAppsRegistry.FACEBOOK_LITE, "ReelsActivity")
        coordinator.onScrollEvent(signal(SupportedAppsRegistry.FACEBOOK_LITE, null, fromIndex = 0))
        elapsedMs += 2_000
        coordinator.onScrollEvent(signal(SupportedAppsRegistry.FACEBOOK_LITE, null, fromIndex = 1))

        // Snapchat Spotlight: 1 Spotlight
        coordinator.onForegroundApp(SupportedAppsRegistry.SNAPCHAT, "SpotlightActivity")
        coordinator.onScrollEvent(signal(SupportedAppsRegistry.SNAPCHAT, "${SupportedAppsRegistry.SNAPCHAT}:id/spotlight_container", fromIndex = 0))
        elapsedMs += 2_000
        coordinator.onScrollEvent(signal(SupportedAppsRegistry.SNAPCHAT, "${SupportedAppsRegistry.SNAPCHAT}:id/spotlight_container", fromIndex = 1))

        val state = coordinator.state.value
        assertEquals(3, state.countFor(SupportedAppsRegistry.INSTAGRAM))
        assertEquals(2, state.countFor(SupportedAppsRegistry.INSTAGRAM_LITE))
        assertEquals(1, state.countFor(SupportedAppsRegistry.YOUTUBE))
        assertEquals(1, state.countFor(SupportedAppsRegistry.FACEBOOK))
        assertEquals(1, state.countFor(SupportedAppsRegistry.FACEBOOK_LITE))
        assertEquals(1, state.countFor(SupportedAppsRegistry.SNAPCHAT))
        assertEquals(9, state.combinedDailyCount)
    }

    @Test
    fun `duplicate momentum events and backward swipes do not double count`() {
        val (coordinator, _) = createCoordinator()
        val ytPager = "${SupportedAppsRegistry.YOUTUBE}:id/reel_recycler"

        coordinator.onScrollEvent(signal(SupportedAppsRegistry.YOUTUBE, ytPager, fromIndex = 0))
        // Momentum events on index 1
        elapsedMs += 50
        coordinator.onScrollEvent(signal(SupportedAppsRegistry.YOUTUBE, ytPager, fromIndex = 1))
        elapsedMs += 50
        coordinator.onScrollEvent(signal(SupportedAppsRegistry.YOUTUBE, ytPager, fromIndex = 1))
        elapsedMs += 50
        coordinator.onScrollEvent(signal(SupportedAppsRegistry.YOUTUBE, ytPager, fromIndex = 1))
        // Swipe back to index 0
        elapsedMs += 5_000
        coordinator.onScrollEvent(signal(SupportedAppsRegistry.YOUTUBE, ytPager, fromIndex = 0, forward = false))

        assertEquals(1, coordinator.state.value.countFor(SupportedAppsRegistry.YOUTUBE))
        assertEquals(1, coordinator.state.value.combinedDailyCount)
    }

    @Test
    fun `uncertain or non-short-feed scrolls are never counted and confidence is distinguished`() {
        val (coordinator, sink) = createCoordinator()

        // Instagram home feed (not Reels)
        val homeResult = coordinator.onScrollEvent(
            signal(SupportedAppsRegistry.INSTAGRAM, "${SupportedAppsRegistry.INSTAGRAM}:id/recycler_view", fromIndex = 0)
        )
        assertTrue(homeResult is StrategyResult.UncertainOrNonShortFeed)

        // YouTube watch list
        val ytWatch = coordinator.onScrollEvent(
            signal(SupportedAppsRegistry.YOUTUBE, "${SupportedAppsRegistry.YOUTUBE}:id/watch_list", fromIndex = 1)
        )
        assertTrue(ytWatch is StrategyResult.UncertainOrNonShortFeed)

        // Confirmed Instagram Reel
        coordinator.onScrollEvent(signal(SupportedAppsRegistry.INSTAGRAM, "${SupportedAppsRegistry.INSTAGRAM}:id/clips_viewer_view_pager", fromIndex = 0))
        elapsedMs += 2_000
        val confirmed = coordinator.onScrollEvent(signal(SupportedAppsRegistry.INSTAGRAM, "${SupportedAppsRegistry.INSTAGRAM}:id/clips_viewer_view_pager", fromIndex = 1))
        assertTrue(confirmed is StrategyResult.VideoDetected && confirmed.confidence == DetectionConfidence.CONFIRMED)

        // Estimated Instagram Lite Reel
        coordinator.onForegroundApp(SupportedAppsRegistry.INSTAGRAM_LITE, "ClipsActivity")
        coordinator.onScrollEvent(signal(SupportedAppsRegistry.INSTAGRAM_LITE, null, fromIndex = 0))
        elapsedMs += 2_000
        val estimated = coordinator.onScrollEvent(signal(SupportedAppsRegistry.INSTAGRAM_LITE, null, fromIndex = 1))
        assertTrue(estimated is StrategyResult.VideoDetected && estimated.confidence == DetectionConfidence.ESTIMATED)

        assertEquals(2, coordinator.state.value.combinedDailyCount)
        assertEquals(2, sink.events.size)
        assertEquals(DetectionConfidence.CONFIRMED.name, sink.events[0].confidence)
        assertEquals(DetectionConfidence.ESTIMATED.name, sink.events[1].confidence)
    }

    @Test
    fun `date rollover resets active daily counters while preserving historical events`() {
        val (coordinator, sink) = createCoordinator()
        val igPager = "${SupportedAppsRegistry.INSTAGRAM}:id/clips_viewer_view_pager"

        coordinator.onScrollEvent(signal(SupportedAppsRegistry.INSTAGRAM, igPager, fromIndex = 0))
        elapsedMs += 2_000
        coordinator.onScrollEvent(signal(SupportedAppsRegistry.INSTAGRAM, igPager, fromIndex = 1))
        assertEquals(1, coordinator.state.value.combinedDailyCount)

        // Advance to next local calendar day
        today = today.plusDays(1)
        wallMs += 86_400_000L
        elapsedMs += 10_000L

        coordinator.onForegroundApp(SupportedAppsRegistry.INSTAGRAM, "ClipsActivity")
        assertEquals(0, coordinator.state.value.combinedDailyCount)
        assertEquals(0, coordinator.state.value.countFor(SupportedAppsRegistry.INSTAGRAM))

        // Historical event from previous day is preserved
        assertEquals(1, runBlocking { sink.loadCountsForDate(LocalDate.of(2026, 12, 30))[SupportedAppsRegistry.INSTAGRAM] })
    }

    @Test
    fun `tracking pause stops counting until resumed`() {
        val (coordinator, _) = createCoordinator()
        val ytPager = "${SupportedAppsRegistry.YOUTUBE}:id/reel_recycler"

        coordinator.setTrackingPaused(true)
        coordinator.onScrollEvent(signal(SupportedAppsRegistry.YOUTUBE, ytPager, fromIndex = 0))
        elapsedMs += 2_000
        coordinator.onScrollEvent(signal(SupportedAppsRegistry.YOUTUBE, ytPager, fromIndex = 1))
        assertEquals(0, coordinator.state.value.combinedDailyCount)

        coordinator.setTrackingPaused(false)
        coordinator.onScrollEvent(signal(SupportedAppsRegistry.YOUTUBE, ytPager, fromIndex = 0))
        elapsedMs += 2_000
        coordinator.onScrollEvent(signal(SupportedAppsRegistry.YOUTUBE, ytPager, fromIndex = 1))
        assertEquals(1, coordinator.state.value.combinedDailyCount)
    }

    @Test
    fun `midnight rollover records daily goal even with zero reels when service is connected`() {
        val (coordinator, sink) = createCoordinator()
        coordinator.setServiceConnected(true)

        today = today.plusDays(1)
        wallMs += 86_400_000L
        elapsedMs += 10_000L

        coordinator.onForegroundApp("com.android.launcher", "Launcher")
        assertEquals(0, sink.rolloverGoals[LocalDate.of(2026, 12, 30)])
    }

    @Test
    fun `re-entering app resets stale short-form surface state until a new confirming signal`() {
        val (coordinator, _) = createCoordinator()
        val igPager = "${SupportedAppsRegistry.INSTAGRAM}:id/clips_viewer_view_pager"

        coordinator.onForegroundApp(SupportedAppsRegistry.INSTAGRAM, "MainActivity")
        coordinator.onScrollEvent(signal(SupportedAppsRegistry.INSTAGRAM, igPager, fromIndex = 0))
        assertTrue(coordinator.state.value.isShortFormSurfaceActive)

        // Switch away to launcher, then reopen Instagram on a non-Reels screen
        coordinator.onForegroundApp("com.android.launcher", "Launcher")
        assertFalse(coordinator.state.value.isShortFormSurfaceActive)

        coordinator.onForegroundApp(SupportedAppsRegistry.INSTAGRAM, "MainActivity")
        // Second dispatchAppOpened call without className must not break or resurrect state
        coordinator.onForegroundApp(SupportedAppsRegistry.INSTAGRAM)
        assertFalse(coordinator.state.value.isShortFormSurfaceActive)

        // Confirming signal re-activates short-form surface
        coordinator.onScrollEvent(signal(SupportedAppsRegistry.INSTAGRAM, igPager, fromIndex = 1))
        assertTrue(coordinator.state.value.isShortFormSurfaceActive)
    }

    @Test
    fun `youtube shorts tracks viewpager fallback and newer ids while ignoring watch list`() {
        val (coordinator, _) = createCoordinator()
        coordinator.onForegroundApp(SupportedAppsRegistry.YOUTUBE, "WatchWhileActivity")

        // Watch list must NOT count
        coordinator.onScrollEvent(signal(SupportedAppsRegistry.YOUTUBE, "${SupportedAppsRegistry.YOUTUBE}:id/watch_list", className = "androidx.recyclerview.widget.RecyclerView", fromIndex = 0, toIndex = 4))
        elapsedMs += 2_000
        coordinator.onScrollEvent(signal(SupportedAppsRegistry.YOUTUBE, "${SupportedAppsRegistry.YOUTUBE}:id/watch_list", className = "androidx.recyclerview.widget.RecyclerView", fromIndex = 4, toIndex = 8))
        assertEquals(0, coordinator.state.value.countFor(SupportedAppsRegistry.YOUTUBE))

        // Full-screen ViewPager2 without ID (tab switch without window event) -> ESTIMATED Shorts
        coordinator.onScrollEvent(signal(SupportedAppsRegistry.YOUTUBE, viewId = null, fromIndex = 0, toIndex = 0, itemCount = 10))
        elapsedMs += 2_000
        val res = coordinator.onScrollEvent(signal(SupportedAppsRegistry.YOUTUBE, viewId = null, fromIndex = 1, toIndex = 1, itemCount = 10))
        assertTrue(res is StrategyResult.VideoDetected)
        assertEquals(DetectionConfidence.ESTIMATED, (res as StrategyResult.VideoDetected).confidence)
        assertEquals(1, coordinator.state.value.countFor(SupportedAppsRegistry.YOUTUBE))

        // Full-screen single-item RecyclerView without ID in WatchWhileActivity -> ESTIMATED Shorts
        coordinator.onScrollEvent(signal(SupportedAppsRegistry.YOUTUBE, viewId = null, className = "androidx.recyclerview.widget.RecyclerView", fromIndex = 2, toIndex = 2, itemCount = 10))
        assertEquals(2, coordinator.state.value.countFor(SupportedAppsRegistry.YOUTUBE))

        // Generic WatchWhileActivity window change does not clear Shorts visibility
        coordinator.onForegroundApp(SupportedAppsRegistry.YOUTUBE, "com.google.android.apps.youtube.app.watchwhile.WatchWhileActivity")
        assertTrue(coordinator.state.value.isShortFormSurfaceActive)
    }

    @Test
    fun `facebook lite and snapchat opera fallback track without exact viewpager or spotlight id`() {
        val (coordinator, _) = createCoordinator()

        // Facebook Lite single-item pager without ViewPager className
        coordinator.onForegroundApp(SupportedAppsRegistry.FACEBOOK_LITE, "LiteMainActivity")
        coordinator.onScrollEvent(signal(SupportedAppsRegistry.FACEBOOK_LITE, viewId = null, className = "com.facebook.lite.CustomPager", fromIndex = 0, toIndex = 0, itemCount = 8))
        elapsedMs += 2_000
        coordinator.onScrollEvent(signal(SupportedAppsRegistry.FACEBOOK_LITE, viewId = null, className = "com.facebook.lite.CustomPager", fromIndex = 1, toIndex = 1, itemCount = 8))
        assertEquals(1, coordinator.state.value.countFor(SupportedAppsRegistry.FACEBOOK_LITE))

        // Snapchat OperaPageView without spotlight window class
        coordinator.onForegroundApp(SupportedAppsRegistry.SNAPCHAT, "MainActivity")
        coordinator.onScrollEvent(signal(SupportedAppsRegistry.SNAPCHAT, viewId = null, className = "com.snap.opera.view.OperaPageView", fromIndex = 0, toIndex = 0, itemCount = 8))
        elapsedMs += 2_000
        coordinator.onScrollEvent(signal(SupportedAppsRegistry.SNAPCHAT, viewId = null, className = "com.snap.opera.view.OperaPageView", fromIndex = 1, toIndex = 1, itemCount = 8))
        assertEquals(1, coordinator.state.value.countFor(SupportedAppsRegistry.SNAPCHAT))
    }

    @Test
    fun `custom morphe youtube package tracks independently from stock youtube`() {
        val morphePkg = SupportedAppsRegistry.MORPHE_YOUTUBE
        val customApp = SupportedAppsRegistry.createCustomApp(morphePkg)
        SupportedAppsRegistry.register(customApp)
        try {
            val (coordinator, _) = createCoordinator()
            val morphePager = "$morphePkg:id/reel_recycler"
            coordinator.onForegroundApp(morphePkg, "ShortsActivity")
            coordinator.onScrollEvent(signal(morphePkg, morphePager, fromIndex = 0))
            elapsedMs += 2_000
            coordinator.onScrollEvent(signal(morphePkg, morphePager, fromIndex = 1))
            elapsedMs += 2_000
            coordinator.onScrollEvent(signal(morphePkg, morphePager, fromIndex = 2))

            assertEquals(2, coordinator.state.value.countFor(morphePkg))
            assertEquals(0, coordinator.state.value.countFor(SupportedAppsRegistry.YOUTUBE))
            assertEquals(2, coordinator.state.value.combinedDailyCount)
        } finally {
            SupportedAppsRegistry.unregisterCustom(morphePkg)
        }
    }

    @Test
    fun `unrecognized non-null viewId falls back to single-item RecyclerView pager while excluded ids stay uncounted`() {
        val (coordinator, _) = createCoordinator()

        // Instagram with obfuscated non-null viewId on RecyclerView single-item pager -> ESTIMATED
        coordinator.onForegroundApp(SupportedAppsRegistry.INSTAGRAM, "MainActivity")
        coordinator.onScrollEvent(signal(SupportedAppsRegistry.INSTAGRAM, "${SupportedAppsRegistry.INSTAGRAM}:id/obfuscated_pager_99", className = "androidx.recyclerview.widget.RecyclerView", fromIndex = 0, toIndex = 0, itemCount = 10))
        elapsedMs += 2_000
        val igRes = coordinator.onScrollEvent(signal(SupportedAppsRegistry.INSTAGRAM, "${SupportedAppsRegistry.INSTAGRAM}:id/obfuscated_pager_99", className = "androidx.recyclerview.widget.RecyclerView", fromIndex = 1, toIndex = 1, itemCount = 10))
        assertTrue(igRes is StrategyResult.VideoDetected)
        assertEquals(1, coordinator.state.value.countFor(SupportedAppsRegistry.INSTAGRAM))

        // Instagram excluded home feed id must still not count even with single-item index
        val igExcluded = coordinator.onScrollEvent(signal(SupportedAppsRegistry.INSTAGRAM, "${SupportedAppsRegistry.INSTAGRAM}:id/recycler_view", className = "androidx.recyclerview.widget.RecyclerView", fromIndex = 2, toIndex = 2, itemCount = 10))
        assertTrue(igExcluded is StrategyResult.UncertainOrNonShortFeed)

        // Facebook with obfuscated non-null viewId on RecyclerView single-item pager -> ESTIMATED
        coordinator.onForegroundApp(SupportedAppsRegistry.FACEBOOK, "MainActivity")
        coordinator.onScrollEvent(signal(SupportedAppsRegistry.FACEBOOK, "${SupportedAppsRegistry.FACEBOOK}:id/unknown_reels_container", className = "androidx.recyclerview.widget.RecyclerView", fromIndex = 0, toIndex = 0, itemCount = 8))
        elapsedMs += 2_000
        val fbRes = coordinator.onScrollEvent(signal(SupportedAppsRegistry.FACEBOOK, "${SupportedAppsRegistry.FACEBOOK}:id/unknown_reels_container", className = "androidx.recyclerview.widget.RecyclerView", fromIndex = 1, toIndex = 1, itemCount = 8))
        assertTrue(fbRes is StrategyResult.VideoDetected)
        assertEquals(1, coordinator.state.value.countFor(SupportedAppsRegistry.FACEBOOK))
    }

    @Test
    fun `uncertain scroll triggers throttled content-tree probe safety net`() {
        com.getabreak.app.scrollintelligence.detection.ContentTreeProbe.resetCooldowns()
        val (coordinator, _) = createCoordinator()
        coordinator.onForegroundApp(SupportedAppsRegistry.YOUTUBE, "WatchWhileActivity")

        var probeCalls = 0
        // Ambiguous scroll event (no pager class, fromIndex = -1) -> triggers probe
        val res1 = coordinator.onScrollEvent(
            signal = signal(SupportedAppsRegistry.YOUTUBE, viewId = null, className = "android.view.ViewGroup", fromIndex = -1, toIndex = -1, itemCount = -1),
            probeShortFeedId = {
                probeCalls++
                "${SupportedAppsRegistry.YOUTUBE}:id/reel_player_container"
            }
        )
        assertTrue(res1 is StrategyResult.VideoDetected)
        assertEquals(1, probeCalls)
        assertEquals(1, coordinator.state.value.countFor(SupportedAppsRegistry.YOUTUBE))

        // Within 1500ms cooldown -> does not re-probe
        elapsedMs += 500
        coordinator.onScrollEvent(
            signal = signal(SupportedAppsRegistry.YOUTUBE, viewId = null, className = "android.view.ViewGroup", fromIndex = -1, toIndex = -1, itemCount = -1),
            probeShortFeedId = {
                probeCalls++
                null
            }
        )
        assertEquals(1, probeCalls)
    }
}
