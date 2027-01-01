package com.getabreak.app.scrollintelligence

import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import com.getabreak.app.data.DataStoreProperty
import com.getabreak.app.data.DataStorePropertyTransformer
import com.getabreak.app.feature_types.FeatureScheduleRule
import com.getabreak.app.scrollintelligence.blocking.ScrollBlockingCodec
import com.getabreak.app.scrollintelligence.blocking.ScrollBlockingConfig
import com.getabreak.app.scrollintelligence.blocking.ScrollBlockingMode
import com.getabreak.app.scrollintelligence.model.CustomAppPreset
import com.getabreak.app.scrollintelligence.model.SupportedApp
import com.getabreak.app.scrollintelligence.model.SupportedAppsRegistry
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

data class ScrollIntelligenceConfig(
    val trackedPackages: Set<String> = SupportedAppsRegistry.allPackageNames(),
    val combinedDailyTarget: Int = 100,
    val perAppLimits: Map<String, Int> = emptyMap(),
    val customApps: List<SupportedApp> = emptyList()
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

    private var customAppsJsonProp: String by DataStoreProperty(
        stringPreferencesKey("${PREFIX}_customAppsJson"),
        "[]"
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
        true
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

    fun snapshot(): ScrollIntelligenceConfig {
        val customApps = parseCustomApps(customAppsJsonProp)
        SupportedAppsRegistry.syncCustomApps(customApps)
        return ScrollIntelligenceConfig(
            trackedPackages = trackedPackagesProp,
            combinedDailyTarget = combinedDailyTargetProp.coerceAtLeast(0),
            perAppLimits = parseLimits(perAppLimitsJsonProp),
            customApps = customApps
        )
    }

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

    fun isValidPackageName(packageName: String): Boolean {
        val trimmed = packageName.trim()
        if (trimmed.length < 3 || '.' !in trimmed) return false
        return trimmed.matches(Regex("^[a-zA-Z][a-zA-Z0-9_]*(\\.[a-zA-Z][a-zA-Z0-9_]*)+$"))
    }

    fun addCustomPackage(
        packageName: String,
        displayName: String? = null,
        preset: CustomAppPreset = SupportedAppsRegistry.inferPreset(packageName)
    ): Boolean {
        val cleanPkg = packageName.trim()
        if (!isValidPackageName(cleanPkg) || SupportedAppsRegistry.isBuiltIn(cleanPkg)) {
            return false
        }
        val app = SupportedAppsRegistry.createCustomApp(
            packageName = cleanPkg,
            displayName = displayName,
            preset = preset
        )
        val updated = parseCustomApps(customAppsJsonProp)
            .filterNot { it.packageName == cleanPkg } + app
        customAppsJsonProp = encodeCustomApps(updated)
        SupportedAppsRegistry.syncCustomApps(updated)
        trackedPackagesProp = trackedPackagesProp + cleanPkg
        blockedPackagesProp = blockedPackagesProp + cleanPkg
        publish()
        return true
    }

    fun removeCustomPackage(packageName: String) {
        if (SupportedAppsRegistry.isBuiltIn(packageName)) return
        val updated = parseCustomApps(customAppsJsonProp)
            .filterNot { it.packageName == packageName }
        customAppsJsonProp = encodeCustomApps(updated)
        SupportedAppsRegistry.syncCustomApps(updated)
        trackedPackagesProp = trackedPackagesProp - packageName
        blockedPackagesProp = blockedPackagesProp - packageName
        publish()
    }

    internal fun parseCustomApps(json: String?): List<SupportedApp> {
        if (json.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(json)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val pkg = obj.optString("packageName").trim()
                    if (!isValidPackageName(pkg) || SupportedAppsRegistry.isBuiltIn(pkg)) continue
                    val name = obj.optString("displayName").takeIf { it.isNotBlank() }
                    val presetName = obj.optString("preset")
                    val preset = CustomAppPreset.entries.firstOrNull { it.name == presetName }
                        ?: SupportedAppsRegistry.inferPreset(pkg)
                    add(SupportedAppsRegistry.createCustomApp(pkg, name, preset))
                }
            }
        }.getOrDefault(emptyList())
    }

    internal fun encodeCustomApps(apps: List<SupportedApp>): String {
        val arr = JSONArray()
        apps.forEach { app ->
            arr.put(
                JSONObject().apply {
                    put("packageName", app.packageName)
                    put("displayName", app.displayName)
                    put("preset", (app.preset ?: SupportedAppsRegistry.inferPreset(app.packageName)).name)
                }
            )
        }
        return arr.toString()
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

    internal fun parseModes(json: String?): Map<String, ScrollBlockingMode> =
        ScrollBlockingCodec.parseModes(json)

    internal fun encodeModes(modes: Map<String, ScrollBlockingMode>): String =
        ScrollBlockingCodec.encodeModes(modes)

    internal fun parseLongMap(json: String?): Map<String, Long> =
        ScrollBlockingCodec.parseLongMap(json)

    internal fun encodeLongMap(map: Map<String, Long>): String =
        ScrollBlockingCodec.encodeLongMap(map)

    internal fun parsePerAppSchedules(json: String?): Map<String, Set<FeatureScheduleRule>> =
        ScrollBlockingCodec.parsePerAppSchedules(json)

    internal fun encodePerAppSchedules(map: Map<String, Set<FeatureScheduleRule>>): String =
        ScrollBlockingCodec.encodePerAppSchedules(map)

    private fun publish() {
        _config.value = snapshot()
        _blockingConfig.value = blockingSnapshot()
    }
}
