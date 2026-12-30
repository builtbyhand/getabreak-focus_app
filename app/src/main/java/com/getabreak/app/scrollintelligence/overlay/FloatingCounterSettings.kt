package com.getabreak.app.scrollintelligence.overlay

import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import com.getabreak.app.data.DataStoreProperty
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class FloatingCounterConfig(
    val isEnabled: Boolean = false,
    val isVisible: Boolean = true,
    val isExpanded: Boolean = false,
    val positionX: Int = 24,
    val positionY: Int = 220,
    val opacity: Float = 0.92f,
    val hideOnUnsupportedApps: Boolean = true,
    val showDailyTargetProgress: Boolean = true
)

/**
 * Persisted preferences for the Scroll Intelligence floating counter.
 * Reuses the app's single [com.getabreak.app.data.DataStore] instance via [DataStoreProperty].
 */
object FloatingCounterSettings {
    private const val PREFIX = "scrollIntelligence_floatingCounter"

    private var isEnabled: Boolean by DataStoreProperty(
        booleanPreferencesKey("${PREFIX}_enabled"), false
    )

    private var isVisible: Boolean by DataStoreProperty(
        booleanPreferencesKey("${PREFIX}_visible"), true
    )

    private var isExpanded: Boolean by DataStoreProperty(
        booleanPreferencesKey("${PREFIX}_expanded"), false
    )

    private var positionX: Int by DataStoreProperty(
        intPreferencesKey("${PREFIX}_posX"), 24
    )

    private var positionY: Int by DataStoreProperty(
        intPreferencesKey("${PREFIX}_posY"), 220
    )

    private var opacity: Float by DataStoreProperty(
        floatPreferencesKey("${PREFIX}_opacity"), 0.92f
    )

    private var hideOnUnsupportedApps: Boolean by DataStoreProperty(
        booleanPreferencesKey("${PREFIX}_hideUnsupported"), true
    )

    private var showDailyTargetProgress: Boolean by DataStoreProperty(
        booleanPreferencesKey("${PREFIX}_showTargetProgress"), true
    )

    private val _config = MutableStateFlow(snapshot())
    val config: StateFlow<FloatingCounterConfig> = _config.asStateFlow()

    fun snapshot(): FloatingCounterConfig = FloatingCounterConfig(
        isEnabled = isEnabled,
        isVisible = isVisible,
        isExpanded = isExpanded,
        positionX = positionX,
        positionY = positionY,
        opacity = opacity.coerceIn(0.45f, 1.0f),
        hideOnUnsupportedApps = hideOnUnsupportedApps,
        showDailyTargetProgress = showDailyTargetProgress
    )

    fun updateEnabled(enabled: Boolean) {
        isEnabled = enabled
        if (enabled) isVisible = true
        publish()
    }

    fun updateVisible(visible: Boolean) {
        isVisible = visible
        publish()
    }

    fun updateExpanded(expanded: Boolean) {
        isExpanded = expanded
        publish()
    }

    fun toggleExpanded() {
        updateExpanded(!isExpanded)
    }

    fun updatePosition(x: Int, y: Int, maxWidthPx: Int = Int.MAX_VALUE, maxHeightPx: Int = Int.MAX_VALUE) {
        positionX = x.coerceIn(0, maxWidthPx.coerceAtLeast(0))
        positionY = y.coerceIn(0, maxHeightPx.coerceAtLeast(0))
        publish()
    }

    fun updateOpacity(value: Float) {
        opacity = value.coerceIn(0.45f, 1.0f)
        publish()
    }

    fun updateHideOnUnsupportedApps(hide: Boolean) {
        hideOnUnsupportedApps = hide
        publish()
    }

    fun updateShowDailyTargetProgress(show: Boolean) {
        showDailyTargetProgress = show
        publish()
    }

    private fun publish() {
        _config.value = snapshot()
    }
}
