package com.getabreak.app.scrollintelligence.overlay

import com.getabreak.app.data.DailyGoal
import com.getabreak.app.scrollintelligence.mascot.PenguinMascotController
import com.getabreak.app.scrollintelligence.model.DetectionState
import com.getabreak.app.scrollintelligence.model.SupportedAppsRegistry
import org.json.JSONObject

/**
 * Pure mapping logic from live detection/Room state and user preferences to [FloatingCounterState].
 */
object FloatingCounterStateMapper {

    fun map(
        detectionState: DetectionState,
        persistedPerAppCounts: Map<String, Int>,
        persistedCombinedCount: Int,
        dailyGoal: DailyGoal?,
        config: FloatingCounterConfig,
        isServiceConnected: Boolean,
        hasOverlayPermission: Boolean,
        reducedMotion: Boolean = false,
        isBlocked: Boolean = false,
        mascotController: PenguinMascotController = PenguinMascotController.shared
    ): FloatingCounterState {
        val activePkg = detectionState.activePackage
        val supportedApp = activePkg?.let { SupportedAppsRegistry.findByPackage(it) }

        // Merge persisted Room counts with live in-memory counts via maxOf so UI is never stale
        // while Room writes are in flight, while keeping every package ID strictly independent.
        val activeAppCount = if (activePkg != null) {
            maxOf(
                persistedPerAppCounts[activePkg] ?: 0,
                detectionState.countFor(activePkg)
            )
        } else {
            0
        }

        val combinedCount = maxOf(persistedCombinedCount, detectionState.combinedDailyCount)
        val combinedTarget = dailyGoal?.combinedTarget?.takeIf { it > 0 }
        val perAppTargets = parsePerAppTargets(dailyGoal?.perAppTargetsJson)
        val mascotState = mascotController.computeState(
            combinedDailyCount = combinedCount,
            dailyTarget = combinedTarget,
            isPermissionDisabled = !hasOverlayPermission || !isServiceConnected,
            isBlocked = isBlocked,
            isTakingBreak = false,
            trackingPaused = detectionState.isTrackingPaused,
            goalCompleted = dailyGoal?.isCompleted == true,
            reducedMotion = reducedMotion
        )

        return FloatingCounterState(
            activePackage = activePkg,
            activeAppName = supportedApp?.displayName,
            activeShortFeedLabel = supportedApp?.shortFeedLabel,
            activeAppCount = activeAppCount,
            activeAppTarget = activePkg?.let { perAppTargets[it] },
            combinedDailyCount = combinedCount,
            combinedDailyTarget = combinedTarget,
            isExpanded = config.isExpanded,
            size = config.size,
            showDailyTargetProgress = config.showDailyTargetProgress,
            opacity = config.opacity,
            isServiceConnected = isServiceConnected,
            isTrackingPaused = detectionState.isTrackingPaused,
            hasOverlayPermission = hasOverlayPermission,
            mascotState = mascotState
        )
    }

    fun shouldShowOverlay(
        config: FloatingCounterConfig,
        activePackage: String?,
        isServiceConnected: Boolean,
        hasOverlayPermission: Boolean,
        isShortFormSurfaceActive: Boolean = true
    ): Boolean {
        if (!config.isEnabled || !config.isVisible) return false
        if (!hasOverlayPermission || !isServiceConnected) return false
        if (!isShortFormSurfaceActive) return false
        return activePackage != null && SupportedAppsRegistry.isSupported(activePackage)
    }

    fun clampPosition(
        x: Int,
        y: Int,
        screenWidthPx: Int,
        screenHeightPx: Int,
        overlayWidthPx: Int,
        overlayHeightPx: Int
    ): Pair<Int, Int> {
        val maxX = (screenWidthPx - overlayWidthPx).coerceAtLeast(0)
        val maxY = (screenHeightPx - overlayHeightPx).coerceAtLeast(0)
        return x.coerceIn(0, maxX) to y.coerceIn(0, maxY)
    }

    internal fun parsePerAppTargets(json: String?): Map<String, Int> {
        if (json.isNullOrBlank()) return emptyMap()
        return runCatching {
            val obj = JSONObject(json)
            buildMap {
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    val value = obj.optInt(key, -1)
                    if (value > 0) put(key, value)
                }
            }
        }.getOrDefault(emptyMap())
    }
}
