package com.getabreak.app.scrollintelligence.overlay

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Handler
import android.os.Looper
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

    private const val HIDE_DEBOUNCE_MS = 2_000L

    // Tab switches inside single-Activity apps (e.g., Instagram/YouTube bottom tabs) may not emit
    // TYPE_WINDOW_STATE_CHANGED; hide after 8s of no short-form scroll events and re-show on the next one.
    private const val IDLE_HIDE_TIMEOUT_MS = 8_000L
    private val mainHandler by lazy { Handler(Looper.getMainLooper()) }
    private var pendingHideRunnable: Runnable? = null
    private var pendingIdleHideRunnable: Runnable? = null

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
    fun syncVisibility(
        context: Context,
        activePackage: String?,
        isShortFormSurfaceActive: Boolean = false
    ) {
        val config = FloatingCounterSettings.snapshot()
        val hasPerm = hasOverlayPermission(context)
        _missingOverlayPermission.value = config.isEnabled && !hasPerm

        val serviceConnected = GetabreakAccessibilityService.instance != null
        val shouldShow = FloatingCounterStateMapper.shouldShowOverlay(
            config = config,
            activePackage = activePackage,
            isServiceConnected = serviceConnected,
            hasOverlayPermission = hasPerm,
            isShortFormSurfaceActive = isShortFormSurfaceActive
        )

        if (shouldShow) {
            cancelPendingHide()
            show(context)
            scheduleIdleHide(context)
        } else {
            cancelIdleHide()
            val stopPermanently = !config.isEnabled || !hasPerm || !serviceConnected
            if (stopPermanently) {
                cancelPendingHide()
                hide(context, stopService = true)
            } else {
                scheduleDebouncedHide(context)
            }
        }
    }

    private fun cancelPendingHide() {
        pendingHideRunnable?.let { mainHandler.removeCallbacks(it) }
        pendingHideRunnable = null
    }

    private fun cancelIdleHide() {
        pendingIdleHideRunnable?.let { mainHandler.removeCallbacks(it) }
        pendingIdleHideRunnable = null
    }

    private fun scheduleIdleHide(context: Context) {
        cancelIdleHide()
        val appContext = context.applicationContext
        val runnable = Runnable {
            pendingIdleHideRunnable = null
            hide(appContext, stopService = false)
        }
        pendingIdleHideRunnable = runnable
        mainHandler.postDelayed(runnable, IDLE_HIDE_TIMEOUT_MS)
    }

    private fun scheduleDebouncedHide(context: Context) {
        if (pendingHideRunnable != null) return
        val appContext = context.applicationContext
        val runnable = Runnable {
            pendingHideRunnable = null
            hide(appContext, stopService = false)
        }
        pendingHideRunnable = runnable
        mainHandler.postDelayed(runnable, HIDE_DEBOUNCE_MS)
    }

    fun hideImmediately(context: Context) {
        cancelPendingHide()
        hide(context, stopService = false)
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
