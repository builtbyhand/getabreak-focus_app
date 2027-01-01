package com.getabreak.app

import com.getabreak.app.scrollintelligence.detection.DetectionTraceEntry
import com.getabreak.app.scrollintelligence.detection.DetectionTraceRecorder
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class DetectionTraceRecorderTest {

    private var fakeNowMs = 10_000L

    @Before
    fun setUp() {
        DetectionTraceRecorder.nowMsProvider = { fakeNowMs }
        DetectionTraceRecorder.clear()
        DetectionTraceRecorder.setEnabled(false)
    }

    @After
    fun tearDown() {
        DetectionTraceRecorder.clear()
        DetectionTraceRecorder.setEnabled(false)
        DetectionTraceRecorder.nowMsProvider = { System.currentTimeMillis() }
    }

    private fun sampleEntry(pkg: String = "com.google.android.youtube", idx: Int = 1) = DetectionTraceEntry(
        timestampMs = fakeNowMs,
        packageName = pkg,
        className = "androidx.recyclerview.widget.RecyclerView",
        sourceViewId = null,
        matchedSurfaceId = "$pkg:id/reel_recycler",
        ancestorIds = listOf("$pkg:id/reel_recycler"),
        fromIndex = idx,
        toIndex = idx,
        itemCount = 10,
        scrollDeltaY = 500,
        resultCategory = "CONFIRMED",
        reason = "VIEW_ID_INDEX",
        feedVisibility = "IN_SHORT_FEED_CONFIRMED"
    )

    @Test
    fun `off by default, auto-disables after 10 minutes, and caps at 200 entries`() {
        assertFalse(DetectionTraceRecorder.isEnabled())
        DetectionTraceRecorder.record(sampleEntry())
        assertEquals(0, DetectionTraceRecorder.state.value.entries.size)

        DetectionTraceRecorder.setEnabled(true)
        assertTrue(DetectionTraceRecorder.isEnabled())

        repeat(210) { i ->
            fakeNowMs += 100
            DetectionTraceRecorder.record(sampleEntry(idx = i))
        }
        assertEquals(DetectionTraceRecorder.MAX_ENTRIES, DetectionTraceRecorder.state.value.entries.size)
        assertEquals(10, DetectionTraceRecorder.state.value.entries.first().fromIndex)
        assertEquals(209, DetectionTraceRecorder.state.value.entries.last().fromIndex)

        val report = DetectionTraceRecorder.formatReport()
        assertTrue(report.contains("com.google.android.youtube: total=200"))

        fakeNowMs += DetectionTraceRecorder.AUTO_OFF_MS + 1
        assertFalse(DetectionTraceRecorder.isEnabled())
    }
}
