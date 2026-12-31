package com.getabreak.app.scrollintelligence.overlay

import com.getabreak.app.scrollintelligence.mascot.PenguinMascotState
import com.getabreak.app.scrollintelligence.model.SupportedAppsRegistry

/**
 * Immutable UI state for the floating counter overlay.
 *
 * Keeps the active package's count strictly independent from [combinedDailyCount].
 */
data class FloatingCounterState(
    val activePackage: String? = null,
    val activeAppName: String? = null,
    val activeShortFeedLabel: String? = null,
    val activeAppCount: Int = 0,
    val activeAppTarget: Int? = null,
    val combinedDailyCount: Int = 0,
    val combinedDailyTarget: Int? = null,
    val isExpanded: Boolean = false,
    val size: FloatingCounterSize = FloatingCounterSize.LARGE,
    val showDailyTargetProgress: Boolean = true,
    val opacity: Float = 0.92f,
    val isServiceConnected: Boolean = false,
    val isTrackingPaused: Boolean = false,
    val hasOverlayPermission: Boolean = true,
    val mascotState: PenguinMascotState = PenguinMascotState()
) {
    val isSupportedAppActive: Boolean
        get() = activePackage != null && SupportedAppsRegistry.isSupported(activePackage)

    val activeProgressFraction: Float?
        get() = activeAppTarget?.takeIf { it > 0 }?.let { (activeAppCount.toFloat() / it).coerceIn(0f, 1f) }

    val combinedProgressFraction: Float?
        get() = combinedDailyTarget?.takeIf { it > 0 }?.let { (combinedDailyCount.toFloat() / it).coerceIn(0f, 1f) }
}
