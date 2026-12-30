package com.getabreak.app.scrollintelligence.notifications

import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.getabreak.app.data.DataStoreProperty
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.LocalDate

/**
 * Persisted preferences and deduplication markers for Scroll Intelligence smart notifications.
 * Reuses the app's single DataStore instance.
 */
object ScrollNotificationSettings {
    private const val PREFIX = "scrollNotif"

    private var masterEnabledProp: Boolean by DataStoreProperty(
        booleanPreferencesKey("${PREFIX}_masterEnabled"), true
    )
    private var approachingLimitEnabledProp: Boolean by DataStoreProperty(
        booleanPreferencesKey("${PREFIX}_approachingLimitEnabled"), true
    )
    private var goalCompletedEnabledProp: Boolean by DataStoreProperty(
        booleanPreferencesKey("${PREFIX}_goalCompletedEnabled"), true
    )
    private var dailyReminderEnabledProp: Boolean by DataStoreProperty(
        booleanPreferencesKey("${PREFIX}_dailyReminderEnabled"), true
    )
    private var dailyReminderHourProp: Int by DataStoreProperty(
        intPreferencesKey("${PREFIX}_dailyReminderHour"), 20
    )
    private var dailyReminderMinuteProp: Int by DataStoreProperty(
        intPreferencesKey("${PREFIX}_dailyReminderMinute"), 0
    )
    private var streakMilestoneEnabledProp: Boolean by DataStoreProperty(
        booleanPreferencesKey("${PREFIX}_streakMilestoneEnabled"), true
    )
    private var extendedSessionEnabledProp: Boolean by DataStoreProperty(
        booleanPreferencesKey("${PREFIX}_extendedSessionEnabled"), true
    )
    private var extendedSessionMinutesProp: Int by DataStoreProperty(
        intPreferencesKey("${PREFIX}_extendedSessionMinutes"), 20
    )
    private var dailySummaryEnabledProp: Boolean by DataStoreProperty(
        booleanPreferencesKey("${PREFIX}_dailySummaryEnabled"), false
    )
    private var dailySummaryHourProp: Int by DataStoreProperty(
        intPreferencesKey("${PREFIX}_dailySummaryHour"), 21
    )
    private var dailySummaryMinuteProp: Int by DataStoreProperty(
        intPreferencesKey("${PREFIX}_dailySummaryMinute"), 30
    )

    // Deduplication markers
    private var lastApproachingDateProp: String by DataStoreProperty(
        stringPreferencesKey("${PREFIX}_lastApproachingDate"), ""
    )
    private var lastGoalCompletedDateProp: String by DataStoreProperty(
        stringPreferencesKey("${PREFIX}_lastGoalCompletedDate"), ""
    )
    private var lastDailyReminderDateProp: String by DataStoreProperty(
        stringPreferencesKey("${PREFIX}_lastDailyReminderDate"), ""
    )
    private var lastDailySummaryDateProp: String by DataStoreProperty(
        stringPreferencesKey("${PREFIX}_lastDailySummaryDate"), ""
    )
    private var lastStreakMilestoneProp: Int by DataStoreProperty(
        intPreferencesKey("${PREFIX}_lastStreakMilestone"), 0
    )
    private var lastExtendedSessionIdProp: String by DataStoreProperty(
        stringPreferencesKey("${PREFIX}_lastExtendedSessionId"), ""
    )

    private val _config = MutableStateFlow(snapshot())
    val config: StateFlow<ScrollNotificationConfig> = _config.asStateFlow()

    fun snapshot(): ScrollNotificationConfig = ScrollNotificationConfig(
        masterEnabled = masterEnabledProp,
        approachingLimitEnabled = approachingLimitEnabledProp,
        goalCompletedEnabled = goalCompletedEnabledProp,
        dailyReminderEnabled = dailyReminderEnabledProp,
        dailyReminderHour = dailyReminderHourProp.coerceIn(0, 23),
        dailyReminderMinute = dailyReminderMinuteProp.coerceIn(0, 59),
        streakMilestoneEnabled = streakMilestoneEnabledProp,
        extendedSessionEnabled = extendedSessionEnabledProp,
        extendedSessionMinutes = extendedSessionMinutesProp.coerceIn(5, 120),
        dailySummaryEnabled = dailySummaryEnabledProp,
        dailySummaryHour = dailySummaryHourProp.coerceIn(0, 23),
        dailySummaryMinute = dailySummaryMinuteProp.coerceIn(0, 59)
    )

    fun dedupSnapshot(): ScrollNotificationDedupState = ScrollNotificationDedupState(
        lastApproachingDate = parseDate(lastApproachingDateProp),
        lastGoalCompletedDate = parseDate(lastGoalCompletedDateProp),
        lastDailyReminderDate = parseDate(lastDailyReminderDateProp),
        lastDailySummaryDate = parseDate(lastDailySummaryDateProp),
        lastStreakMilestoneNotified = lastStreakMilestoneProp,
        lastExtendedSessionId = lastExtendedSessionIdProp.takeIf { it.isNotBlank() }
    )

    fun setMasterEnabled(enabled: Boolean) {
        masterEnabledProp = enabled
        publish()
    }

    fun setApproachingLimitEnabled(enabled: Boolean) {
        approachingLimitEnabledProp = enabled
        publish()
    }

    fun setGoalCompletedEnabled(enabled: Boolean) {
        goalCompletedEnabledProp = enabled
        publish()
    }

    fun setDailyReminderEnabled(enabled: Boolean) {
        dailyReminderEnabledProp = enabled
        publish()
    }

    fun setDailyReminderTime(hour: Int, minute: Int) {
        dailyReminderHourProp = hour.coerceIn(0, 23)
        dailyReminderMinuteProp = minute.coerceIn(0, 59)
        publish()
    }

    fun setStreakMilestoneEnabled(enabled: Boolean) {
        streakMilestoneEnabledProp = enabled
        publish()
    }

    fun setExtendedSessionEnabled(enabled: Boolean) {
        extendedSessionEnabledProp = enabled
        publish()
    }

    fun setExtendedSessionMinutes(minutes: Int) {
        extendedSessionMinutesProp = minutes.coerceIn(5, 120)
        publish()
    }

    fun setDailySummaryEnabled(enabled: Boolean) {
        dailySummaryEnabledProp = enabled
        publish()
    }

    fun setDailySummaryTime(hour: Int, minute: Int) {
        dailySummaryHourProp = hour.coerceIn(0, 23)
        dailySummaryMinuteProp = minute.coerceIn(0, 59)
        publish()
    }

    fun markApproachingNotified(date: LocalDate) {
        lastApproachingDateProp = date.toString()
    }

    fun markGoalCompletedNotified(date: LocalDate) {
        lastGoalCompletedDateProp = date.toString()
    }

    fun markDailyReminderNotified(date: LocalDate) {
        lastDailyReminderDateProp = date.toString()
    }

    fun markDailySummaryNotified(date: LocalDate) {
        lastDailySummaryDateProp = date.toString()
    }

    fun markStreakMilestoneNotified(milestone: Int) {
        lastStreakMilestoneProp = milestone
    }

    fun markExtendedSessionNotified(sessionId: String) {
        lastExtendedSessionIdProp = sessionId
    }

    private fun parseDate(raw: String): LocalDate? =
        raw.takeIf { it.isNotBlank() }?.let { runCatching { LocalDate.parse(it) }.getOrNull() }

    private fun publish() {
        _config.value = snapshot()
    }
}
