package com.getabreak.app.scrollintelligence.blocking

import com.getabreak.app.feature_types.FeatureScheduleRule
import com.getabreak.app.scrollintelligence.model.SupportedAppsRegistry
import org.json.JSONArray
import org.json.JSONObject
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

object ScrollBlockingCodec {
    fun parseModes(json: String?): Map<String, ScrollBlockingMode> {
        if (json.isNullOrBlank()) return emptyMap()
        return runCatching {
            val obj = JSONObject(json)
            buildMap {
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    val v = runCatching { ScrollBlockingMode.valueOf(obj.optString(k)) }.getOrNull()
                    if (v != null) put(k, v)
                }
            }
        }.getOrDefault(emptyMap())
    }

    fun encodeModes(modes: Map<String, ScrollBlockingMode>): String {
        val obj = JSONObject()
        modes.forEach { (k, v) -> obj.put(k, v.name) }
        return obj.toString()
    }

    fun parseLongMap(json: String?): Map<String, Long> {
        if (json.isNullOrBlank()) return emptyMap()
        return runCatching {
            val obj = JSONObject(json)
            buildMap {
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    val v = obj.optLong(k, 0L)
                    if (v > 0L) put(k, v)
                }
            }
        }.getOrDefault(emptyMap())
    }

    fun encodeLongMap(map: Map<String, Long>): String {
        val obj = JSONObject()
        map.forEach { (k, v) -> if (v > 0L) obj.put(k, v) }
        return obj.toString()
    }

    fun parsePerAppSchedules(json: String?): Map<String, Set<FeatureScheduleRule>> {
        if (json.isNullOrBlank()) return emptyMap()
        return runCatching {
            val obj = JSONObject(json)
            buildMap {
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val pkg = keys.next()
                    val arr = obj.optJSONArray(pkg) ?: continue
                    val rules = buildSet {
                        for (i in 0 until arr.length()) {
                            FeatureScheduleRule.fromString(arr.optString(i))?.let { add(it) }
                        }
                    }
                    if (rules.isNotEmpty()) put(pkg, rules)
                }
            }
        }.getOrDefault(emptyMap())
    }

    fun encodePerAppSchedules(map: Map<String, Set<FeatureScheduleRule>>): String {
        val obj = JSONObject()
        map.forEach { (pkg, rules) ->
            if (rules.isNotEmpty()) {
                val arr = JSONArray()
                rules.forEach { arr.put(it.toString()) }
                obj.put(pkg, arr)
            }
        }
        return obj.toString()
    }
}
