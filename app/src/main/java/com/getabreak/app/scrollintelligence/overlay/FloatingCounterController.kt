package com.getabreak.app.scrollintelligence.overlay

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import com.getabreak.app.system_integration.GetabreakAccessibilityService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import timber.log.Timber

/**
 * Coordinates the lifecycle of [FloatingCounterOverlayService] with overlay permissions,
 * user visibility preferences, and [GetabreakAccessibilityService] state.
 */
object FloatingCounterController {

    private val _missingOverlayPermission = MutableStateFlow(false)
    val missingOverlayPermission: StateFlow<Boolean> = _missingOverlayPermission.asStateFlow()

    fun hasOverlayPermission(context: Context): Boolean =
        Settings.canDrawOverlays(context)

    fun openOverlayPermissionSettings(context: Context) {
        val intent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:${context.packageName}")
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
            .onFailure { Timber.w(it, "Could not open overlay permission settings") }
    }

    /**
     * Evaluates whether the floating counter should currently be shown and starts or stops
     * [FloatingCounterOverlayService] without creating duplicate windows.
     */
    fun syncVisibility(context: Context, activePackage: String?) {
        val config = FloatingCounterSettings.snapshot()
        val hasPerm = hasOverlayPermission(context)
        _missingOverlayPermission.value = config.isEnabled && !hasPerm

        val serviceConnected = GetabreakAccessibilityService.instance != null
        val shouldShow = FloatingCounterStateMapper.shouldShowOverlay(
            config = config,
            activePackage = activePackage,
            isServiceConnected = serviceConnected,
            hasOverlayPermission = hasPerm
        )

        if (shouldShow) {
            show(context)
        } else {
            val stopPermanently = !config.isEnabled || !hasPerm || !serviceConnected
            hide(context, stopService = stopPermanently)
        }
    }

    private fun show(context: Context) {
        if (!hasOverlayPermission(context)) {
            _missingOverlayPermission.value = true
            return
        }
        _missingOverlayPermission.value = false
        val existing = FloatingCounterOverlayService.instance
        if (existing != null) {
            existing.setOverlayVisible(true)
            return
        }
        val intent = Intent(context, FloatingCounterOverlayService::class.java)
        runCatching { context.startService(intent) }
            .onFailure { Timber.w(it, "Failed to start FloatingCounterOverlayService") }
    }

    fun hide(context: Context, stopService: Boolean = false) {
        val existing = FloatingCounterOverlayService.instance
        if (existing != null) {
            if (stopService) {
                existing.stopOverlayService()
            } else {
                existing.setOverlayVisible(false)
            }
        } else if (stopService) {
            runCatching {
                context.stopService(Intent(context, FloatingCounterOverlayService::class.java))
            }
        }
    }
}
