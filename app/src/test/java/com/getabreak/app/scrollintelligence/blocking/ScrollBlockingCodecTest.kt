package com.getabreak.app.scrollintelligence.blocking

import com.getabreak.app.feature_types.FeatureScheduleRule
import com.getabreak.app.scrollintelligence.model.SupportedAppsRegistry
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.DayOfWeek
import java.time.LocalTime

@RunWith(RobolectricTestRunner::class)
class ScrollBlockingCodecTest {

    @Test
    fun `settings serialization round trips temporary blocks modes and per-app schedules for reboot recovery`() {
        val ig = SupportedAppsRegistry.INSTAGRAM
        val yt = SupportedAppsRegistry.YOUTUBE
        val snap = SupportedAppsRegistry.SNAPCHAT

        val tempMap = mapOf(ig to 999_999L, ScrollBlockingConfig.COMBINED_TEMP_BLOCK_KEY to 888_888L)
        assertEquals(tempMap, ScrollBlockingCodec.parseLongMap(ScrollBlockingCodec.encodeLongMap(tempMap)))

        val modes = mapOf(ig to ScrollBlockingMode.REEL_ONLY, yt to ScrollBlockingMode.WHOLE_APP)
        assertEquals(modes, ScrollBlockingCodec.parseModes(ScrollBlockingCodec.encodeModes(modes)))

        val rule = FeatureScheduleRule(
            listOf(DayOfWeek.MONDAY, DayOfWeek.FRIDAY),
            LocalTime.of(22, 30),
            LocalTime.of(6, 30)
        )
        val schedules = mapOf(snap to setOf(rule))
        assertEquals(
            schedules,
            ScrollBlockingCodec.parsePerAppSchedules(ScrollBlockingCodec.encodePerAppSchedules(schedules))
        )
    }
}
