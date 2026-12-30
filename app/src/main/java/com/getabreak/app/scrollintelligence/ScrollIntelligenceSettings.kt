package com.getabreak.app.scrollintelligence

import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import com.getabreak.app.data.DataStoreProperty
import com.getabreak.app.data.DataStorePropertyTransformer
import com.getabreak.app.feature_types.FeatureScheduleRule
import com.getabreak.app.scrollintelligence.blocking.ScrollBlockingConfig
import com.getabreak.app.scrollintelligence.blocking.ScrollBlockingMode
import com.getabreak.app.scrollintelligence.model.SupportedAppsRegistry
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

data class ScrollIntelligenceConfig(
    val trackedPackages: Set<String> = SupportedAppsRegistry.allPackageNames(),
    val combinedDailyTarget: Int = 100,
    val perAppLimits: Map<String, Int> = emptyMap()
)

/**
 * Persisted Scroll Intelligence goals, limits, and tracked-package selection.
 * Reuses the app's single [com.getabreak.app.data.DataStore] instance.
 */
object ScrollIntelligenceSettings {
    private const val PREFIX = "scrollIntelligence"
    const val DEFAULT_COMBINED_TARGET = 100

    private var trackedPackagesProp: Set<String> by DataStoreProperty(
        stringSetPreferencesKey("${PREFIX}_trackedPackages"),
        SupportedAppsRegistry.allPackageNames()
    )

    private var combinedDailyTargetProp: Int by DataStoreProperty(
        intPreferencesKey("${PREFIX}_combinedDailyTarget"),
        DEFAULT_COMBINED_TARGET
    )

    private var perAppLimitsJsonProp: String by DataStoreProperty(
        stringPreferencesKey("${PREFIX}_perAppLimitsJson"),
        "{}"
    )

    // --- Phase 6: Blocking & Limits persistence ---

    private var blockingEnabledProp: Boolean by DataStoreProperty(
        booleanPreferencesKey("${PREFIX}_blockingEnabled"),
        false
    )

    private var defaultBlockingModeProp: ScrollBlockingMode by DataStoreProperty(
        stringPreferencesKey("${PREFIX}_defaultBlockingMode"),
        ScrollBlockingMode.REEL_ONLY,
        dataTransformer = DataStorePropertyTransformer.EnumStorePropertyTransformer(
            ScrollBlockingMode::class.java
        )
    )

    private var perAppModesJsonProp: String by DataStoreProperty(
        stringPreferencesKey("${PREFIX}_perAppModesJson"),
        "{}"
    )

    private var blockedPackagesProp: Set<String> by DataStoreProperty(
        stringSetPreferencesKey("${PREFIX}_blockedPackages"),
        SupportedAppsRegistry.allPackageNames()
    )

    private var combinedLimitEnabledProp: Boolean by DataStoreProperty(
        booleanPreferencesKey("${PREFIX}_combinedLimitEnabled"),
        true
    )

    private var combinedDailyLimitProp: Int by DataStoreProperty(
        intPreferencesKey("${PREFIX}_combinedDailyLimit"),
        DEFAULT_COMBINED_TARGET
    )

    private var countEstimatedForBlockingProp: Boolean by DataStoreProperty(
        booleanPreferencesKey("${PREFIX}_countEstimatedForBlocking"),
        false
    )

    private var fallbackToWholeAppProp: Boolean by DataStoreProperty(
        booleanPreferencesKey("${PREFIX}_fallbackToWholeApp"),
        true
    )

    private var temporaryBlocksJsonProp: String by DataStoreProperty(
        stringPreferencesKey("${PREFIX}_temporaryBlocksJson"),
        "{}"
    )

    private var combinedSchedulesProp: Set<FeatureScheduleRule> by DataStoreProperty(
        stringSetPreferencesKey("${PREFIX}_combinedSchedules"),
        emptySet(),
        dataTransformer = DataStorePropertyTransformer.SetStorePropertyTransformer(
            itemFromString = { FeatureScheduleRule.fromString(it) },
            itemToString = { it.toString() }
        )
    )

    private var perAppSchedulesJsonProp: String by DataStoreProperty(
        stringPreferencesKey("${PREFIX}_perAppSchedulesJson"),
        "{}"
    )

    private var strictModeEnabledProp: Boolean by DataStoreProperty(
        booleanPreferencesKey("${PREFIX}_strictModeEnabled"),
        false
    )

    private var strictModeWaitSecondsProp: Int by DataStoreProperty(
        intPreferencesKey("${PREFIX}_strictModeWaitSeconds"),
        15
    )

    private var emergencyOverrideUntilProp: Long by DataStoreProperty(
        longPreferencesKey("${PREFIX}_emergencyOverrideUntil"),
        0L
    )

    private var emergencyOverrideDurationMsProp: Long by DataStoreProperty(
        longPreferencesKey("${PREFIX}_emergencyOverrideDurationMs"),
        15 * 60_000L
    )

    private val _config = MutableStateFlow(snapshot())
    val config: StateFlow<ScrollIntelligenceConfig> = _config.asStateFlow()

    private val _blockingConfig = MutableStateFlow(blockingSnapshot())
    val blockingConfig: StateFlow<ScrollBlockingConfig> = _blockingConfig.asStateFlow()

    fun snapshot(): ScrollIntelligenceConfig = ScrollIntelligenceConfig(
        trackedPackages = trackedPackagesProp,
        combinedDailyTarget = combinedDailyTargetProp.coerceAtLeast(0),
        perAppLimits = parseLimits(perAppLimitsJsonProp)
    )

    fun blockingSnapshot(): ScrollBlockingConfig = ScrollBlockingConfig(
        isBlockingEnabled = blockingEnabledProp,
        defaultMode = defaultBlockingModeProp,
        perAppModes = parseModes(perAppModesJsonProp),
        blockedPackages = blockedPackagesProp,
        combinedLimitEnabled = combinedLimitEnabledProp,
        combinedDailyLimit = combinedDailyLimitProp.coerceAtLeast(0),
        perAppLimits = parseLimits(perAppLimitsJsonProp),
        countEstimatedForBlocking = countEstimatedForBlockingProp,
        fallbackToWholeAppWhenFeedUncertain = fallbackToWholeAppProp,
        temporaryBlocksUntilTrustedMs = parseLongMap(temporaryBlocksJsonProp),
        combinedSchedules = combinedSchedulesProp,
        perAppSchedules = parsePerAppSchedules(perAppSchedulesJsonProp),
        strictModeEnabled = strictModeEnabledProp,
        strictModeWaitSeconds = strictModeWaitSecondsProp.coerceIn(5, 120),
        emergencyOverrideUntilTrustedMs = emergencyOverrideUntilProp,
        emergencyOverrideDurationMs = emergencyOverrideDurationMsProp.coerceAtLeast(60_000L)
    )

    fun isPackageTracked(packageName: String): Boolean =
        packageName in trackedPackagesProp

    fun setPackageTracked(packageName: String, tracked: Boolean) {
        trackedPackagesProp = if (tracked) {
            trackedPackagesProp + packageName
        } else {
            trackedPackagesProp - packageName
        }
        publish()
    }

    fun updateCombinedDailyTarget(target: Int) {
        combinedDailyTargetProp = target.coerceAtLeast(0)
        publish()
    }

    fun updatePerAppLimit(packageName: String, limit: Int?) {
        val current = parseLimits(perAppLimitsJsonProp).toMutableMap()
        if (limit == null || limit <= 0) {
            current.remove(packageName)
        } else {
            current[packageName] = limit
        }
        perAppLimitsJsonProp = encodeLimits(current)
        publish()
    }

    fun resetGoalsToDefault() {
        combinedDailyTargetProp = DEFAULT_COMBINED_TARGET
        perAppLimitsJsonProp = "{}"
        publish()
    }

    fun perAppLimitsAsJson(): String = perAppLimitsJsonProp

    internal fun parseLimits(json: String?): Map<String, Int> {
        if (json.isNullOrBlank()) return emptyMap()
        return runCatching {
            val obj = JSONObject(json)
            buildMap {
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    val v = obj.optInt(k, -1)
                    if (v > 0) put(k, v)
                }
            }
        }.getOrDefault(emptyMap())
    }

    internal fun encodeLimits(limits: Map<String, Int>): String {
        val obj = JSONObject()
        limits.forEach { (k, v) -> if (v > 0) obj.put(k, v) }
        return obj.toString()
    }

    // --- Phase 6 setters ---

    fun setBlockingEnabled(enabled: Boolean) {
        blockingEnabledProp = enabled
        publish()
    }

    fun setDefaultBlockingMode(mode: ScrollBlockingMode) {
        defaultBlockingModeProp = mode
        publish()
    }

    fun setPackageBlockingEnabled(packageName: String, enabled: Boolean) {
        blockedPackagesProp = if (enabled) {
            blockedPackagesProp + packageName
        } else {
            blockedPackagesProp - packageName
        }
        publish()
    }

    fun setPackageBlockingMode(packageName: String, mode: ScrollBlockingMode?) {
        val current = parseModes(perAppModesJsonProp).toMutableMap()
        if (mode == null) {
            current.remove(packageName)
        } else {
            current[packageName] = mode
        }
        perAppModesJsonProp = encodeModes(current)
        publish()
    }

    fun setCombinedLimitEnabled(enabled: Boolean) {
        combinedLimitEnabledProp = enabled
        publish()
    }

    fun setCombinedDailyLimit(limit: Int) {
        combinedDailyLimitProp = limit.coerceAtLeast(0)
        publish()
    }

    fun setCountEstimatedForBlocking(enabled: Boolean) {
        countEstimatedForBlockingProp = enabled
        publish()
    }

    fun setFallbackToWholeApp(enabled: Boolean) {
        fallbackToWholeAppProp = enabled
        publish()
    }

    fun startTemporaryBlock(targetKey: String, durationMs: Long, trustedNowMs: Long) {
        if (durationMs <= 0L) return
        val current = parseLongMap(temporaryBlocksJsonProp).toMutableMap()
        current[targetKey] = trustedNowMs + durationMs
        temporaryBlocksJsonProp = encodeLongMap(current)
        publish()
    }

    fun clearTemporaryBlock(targetKey: String) {
        val current = parseLongMap(temporaryBlocksJsonProp).toMutableMap()
        if (current.remove(targetKey) != null) {
            temporaryBlocksJsonProp = encodeLongMap(current)
            publish()
        }
    }

    fun pruneExpiredTemporaryBlocks(trustedNowMs: Long) {
        val current = parseLongMap(temporaryBlocksJsonProp)
        val active = current.filterValues { it > trustedNowMs }
        if (active.size != current.size) {
            temporaryBlocksJsonProp = encodeLongMap(active)
            publish()
        }
    }

    fun setCombinedSchedules(rules: Set<FeatureScheduleRule>) {
        combinedSchedulesProp = rules
        publish()
    }

    fun setPackageSchedules(packageName: String, rules: Set<FeatureScheduleRule>) {
        val current = parsePerAppSchedules(perAppSchedulesJsonProp).toMutableMap()
        if (rules.isEmpty()) {
            current.remove(packageName)
        } else {
            current[packageName] = rules
        }
        perAppSchedulesJsonProp = encodePerAppSchedules(current)
        publish()
    }

    fun setStrictModeEnabled(enabled: Boolean) {
        strictModeEnabledProp = enabled
        publish()
    }

    fun setStrictModeWaitSeconds(seconds: Int) {
        strictModeWaitSecondsProp = seconds.coerceIn(5, 120)
        publish()
    }

    fun activateEmergencyOverride(durationMs: Long, trustedNowMs: Long) {
        if (durationMs <= 0L) return
        emergencyOverrideUntilProp = trustedNowMs + durationMs
        publish()
    }

    fun cancelEmergencyOverride() {
        if (emergencyOverrideUntilProp != 0L) {
            emergencyOverrideUntilProp = 0L
            publish()
        }
    }

    fun setEmergencyOverrideDurationMs(durationMs: Long) {
        emergencyOverrideDurationMsProp = durationMs.coerceAtLeast(60_000L)
        publish()
    }

    internal fun parseModes(json: String?): Map<String, ScrollBlockingMode> {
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

    internal fun encodeModes(modes: Map<String, ScrollBlockingMode>): String {
        val obj = JSONObject()
        modes.forEach { (k, v) -> obj.put(k, v.name) }
        return obj.toString()
    }

    internal fun parseLongMap(json: String?): Map<String, Long> {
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

    internal fun encodeLongMap(map: Map<String, Long>): String {
        val obj = JSONObject()
        map.forEach { (k, v) -> if (v > 0L) obj.put(k, v) }
        return obj.toString()
    }

    internal fun parsePerAppSchedules(json: String?): Map<String, Set<FeatureScheduleRule>> {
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

    internal fun encodePerAppSchedules(map: Map<String, Set<FeatureScheduleRule>>): String {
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

    private fun publish() {
        _config.value = snapshot()
        _blockingConfig.value = blockingSnapshot()
    }
}
