package com.getabreak.app.scrollintelligence.blocking

import com.getabreak.app.feature_types.FeatureScheduleRule
import com.getabreak.app.scrollintelligence.model.SupportedAppsRegistry
import java.time.LocalDateTime

enum class ScrollBlockingMode {
    /** Block only short-form video feeds (Reels / Shorts / Spotlight) when a pager is detected. */
    REEL_ONLY,

    /** Block the entire supported application once a limit, schedule, or temporary block is active. */
    WHOLE_APP
}

enum class BlockReasonType {
    EMERGENCY_OVERRIDE_ACTIVE,
    TEMPORARY_BLOCK,
    SCHEDULED_BLOCK,
    INDIVIDUAL_LIMIT_REACHED,
    COMBINED_LIMIT_REACHED,
    MULTIPLE_LIMITS_REACHED
}

data class ScrollBlockingConfig(
    val isBlockingEnabled: Boolean = false,
    val defaultMode: ScrollBlockingMode = ScrollBlockingMode.REEL_ONLY,
    val perAppModes: Map<String, ScrollBlockingMode> = emptyMap(),
    val blockedPackages: Set<String> = SupportedAppsRegistry.allPackageNames(),
    val combinedLimitEnabled: Boolean = true,
    val combinedDailyLimit: Int = 100,
    val perAppLimits: Map<String, Int> = emptyMap(),
    val countEstimatedForBlocking: Boolean = false,
    val fallbackToWholeAppWhenFeedUncertain: Boolean = true,
    val temporaryBlocksUntilTrustedMs: Map<String, Long> = emptyMap(),
    val combinedSchedules: Set<FeatureScheduleRule> = emptySet(),
    val perAppSchedules: Map<String, Set<FeatureScheduleRule>> = emptyMap(),
    val strictModeEnabled: Boolean = false,
    val strictModeWaitSeconds: Int = 15,
    val emergencyOverrideUntilTrustedMs: Long = 0L,
    val emergencyOverrideDurationMs: Long = 15 * 60_000L
) {
    fun modeFor(packageName: String): ScrollBlockingMode =
        perAppModes[packageName] ?: defaultMode

    companion object {
        const val COMBINED_TEMP_BLOCK_KEY = "__COMBINED__"
    }
}

data class ScrollBlockDecision(
    val isBlocked: Boolean = false,
    val effectiveMode: ScrollBlockingMode = ScrollBlockingMode.REEL_ONLY,
    val primaryReason: BlockReasonType? = null,
    val reachedPackages: Set<String> = emptySet(),
    val combinedLimitReached: Boolean = false,
    val temporaryBlockRemainingMs: Long = 0L,
    val isEmergencyOverrideActive: Boolean = false,
    val emergencyOverrideRemainingMs: Long = 0L,
    val activeScheduleRule: FeatureScheduleRule? = null,
    val nextScheduledAt: LocalDateTime? = null,
    val summaryText: String = ""
)
