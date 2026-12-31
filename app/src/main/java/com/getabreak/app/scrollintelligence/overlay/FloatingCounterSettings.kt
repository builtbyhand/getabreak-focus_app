package com.getabreak.app.scrollintelligence.overlay

import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.getabreak.app.data.DataStoreProperty
import com.getabreak.app.data.DataStorePropertyTransformer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class FloatingCounterSize {
    LARGE,
    SMALL
}

data class FloatingCounterConfig(
    val isEnabled: Boolean = false,
    val isVisible: Boolean = true,
    val isExpanded: Boolean = false,
    val size: FloatingCounterSize = FloatingCounterSize.LARGE,
    val positionX: Int = FloatingCounterSettings.POSITION_UNSET,
    val positionY: Int = FloatingCounterSettings.POSITION_UNSET,
    val opacity: Float = 0.92f,
    val showDailyTargetProgress: Boolean = true
)

/**
 * Persisted preferences for the Scroll Intelligence floating counter.
 * Reuses the app's single [com.getabreak.app.data.DataStore] instance via [DataStoreProperty].
 */
object FloatingCounterSettings {
    private const val PREFIX = "scrollIntelligence_floatingCounter"
    const val POSITION_UNSET = -1

    private var isEnabled: Boolean by DataStoreProperty(
        booleanPreferencesKey("${PREFIX}_enabled"), false
    )

    private var isVisible: Boolean by DataStoreProperty(
        booleanPreferencesKey("${PREFIX}_visible"), true
    )

    private var isExpanded: Boolean by DataStoreProperty(
        booleanPreferencesKey("${PREFIX}_expanded"), false
    )

    private var sizeProp: FloatingCounterSize by DataStoreProperty(
        stringPreferencesKey("${PREFIX}_size"),
        FloatingCounterSize.LARGE,
        dataTransformer = DataStorePropertyTransformer.EnumStorePropertyTransformer(
            FloatingCounterSize::class.java
        )
    )

    private var positionX: Int by DataStoreProperty(
        intPreferencesKey("${PREFIX}_posX"), POSITION_UNSET
    )

    private var positionY: Int by DataStoreProperty(
        intPreferencesKey("${PREFIX}_posY"), POSITION_UNSET
    )

    private var opacity: Float by DataStoreProperty(
        floatPreferencesKey("${PREFIX}_opacity"), 0.92f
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
        size = sizeProp,
        positionX = positionX,
        positionY = positionY,
        opacity = opacity.coerceIn(0.45f, 1.0f),
        showDailyTargetProgress = showDailyTargetProgress
    )

    fun updateSize(size: FloatingCounterSize) {
        sizeProp = size
        publish()
    }

    fun resetPosition() {
        positionX = POSITION_UNSET
        positionY = POSITION_UNSET
        publish()
    }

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

    fun updateShowDailyTargetProgress(show: Boolean) {
        showDailyTargetProgress = show
        publish()
    }

    private fun publish() {
        _config.value = snapshot()
    }
}
