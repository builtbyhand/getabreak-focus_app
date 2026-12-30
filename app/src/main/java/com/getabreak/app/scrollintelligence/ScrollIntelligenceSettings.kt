package com.getabreak.app.scrollintelligence

import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import com.getabreak.app.data.DataStoreProperty
import com.getabreak.app.scrollintelligence.model.SupportedAppsRegistry
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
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

    private val _config = MutableStateFlow(snapshot())
    val config: StateFlow<ScrollIntelligenceConfig> = _config.asStateFlow()

    fun snapshot(): ScrollIntelligenceConfig = ScrollIntelligenceConfig(
        trackedPackages = trackedPackagesProp,
        combinedDailyTarget = combinedDailyTargetProp.coerceAtLeast(0),
        perAppLimits = parseLimits(perAppLimitsJsonProp)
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

    private fun publish() {
        _config.value = snapshot()
    }
}
