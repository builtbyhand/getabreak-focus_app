package com.getabreak.app.scrollintelligence.overlay

import android.content.Intent
import android.graphics.PixelFormat
import android.os.Build
import android.provider.Settings
import android.view.Gravity
import android.view.WindowManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.lifecycleScope
import com.getabreak.app.data.repository.ScrollIntelligenceRepository
import com.getabreak.app.scrollintelligence.detection.DetectionCoordinator
import com.getabreak.app.scrollintelligence.mascot.PenguinMascotController
import com.getabreak.app.system_integration.OverlayContent
import com.getabreak.app.system_integration.OverlayService
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import java.time.LocalDate
import kotlin.math.roundToInt

@EntryPoint
@InstallIn(SingletonComponent::class)
interface FloatingCounterEntryPoint {
    fun scrollIntelligenceRepository(): ScrollIntelligenceRepository
    fun detectionCoordinator(): DetectionCoordinator
}

/**
 * Floating counter overlay reusing [OverlayService] infrastructure.
 *
 * Uses `WRAP_CONTENT` and `FLAG_NOT_FOCUSABLE | FLAG_NOT_TOUCH_MODAL` so it never intercepts
 * scrolling or touches in the underlying application.
 */
class FloatingCounterOverlayService :
    OverlayService(OverlayContent { FloatingCounterOverlayHost() }) {

    companion object {
        @Volatile
        var instance: FloatingCounterOverlayService? = null
            private set
    }

    override val isFullscreenOverlay: Boolean = false

    override fun shouldAttachOverlayOnCreate(): Boolean =
        instance == null || instance === this

    private val entryPoint by lazy {
        EntryPointAccessors.fromApplication(
            applicationContext,
            FloatingCounterEntryPoint::class.java
        )
    }

    private val _uiState = MutableStateFlow(FloatingCounterState())
    val uiState: StateFlow<FloatingCounterState> = _uiState.asStateFlow()

    private var currentX: Int = 0
    private var currentY: Int = 0
    private var lastOverlayWidthPx: Int = 0

    private fun statusBarHeightPx(): Int {
        val resId = resources.getIdentifier("status_bar_height", "dimen", "android")
        return if (resId > 0) resources.getDimensionPixelSize(resId) else (28 * resources.displayMetrics.density).roundToInt()
    }

    private fun defaultCenterX(): Int {
        val metrics = resources.displayMetrics
        val (measuredW, _) = overlayViewDimensions()
        val estW = if (measuredW > 0) measuredW else (66 * metrics.density).roundToInt()
        return ((metrics.widthPixels - estW) / 2).coerceAtLeast(0)
    }

    private fun defaultTopY(): Int =
        statusBarHeightPx() + (10 * resources.displayMetrics.density).roundToInt()

    private fun resolvePositionFrom(config: FloatingCounterConfig): Pair<Int, Int> {
        val x = if (config.positionX == FloatingCounterSettings.POSITION_UNSET) {
            defaultCenterX()
        } else {
            config.positionX
        }
        val y = if (config.positionY == FloatingCounterSettings.POSITION_UNSET) {
            defaultTopY()
        } else {
            config.positionY
        }
        return x to y
    }

    override fun createLayoutParams(): WindowManager.LayoutParams {
        val (x, y) = resolvePositionFrom(FloatingCounterSettings.snapshot())
        currentX = x
        currentY = y
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
            PixelFormat.TRANSLUCENT
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            params.layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
        params.gravity = Gravity.TOP or Gravity.START
        params.x = currentX
        params.y = currentY
        return params
    }

    override fun onCreate() {
        val isDuplicate = instance != null && instance !== this
        if (!isDuplicate) {
            instance = this
        }
        super.onCreate()
        if (isDuplicate) {
            stopSelf()
            return
        }
        observeLiveCounters()
    }

    fun setOverlayVisible(visible: Boolean) {
        setContentVisibility(visible)
    }

    fun stopOverlayService() {
        dismissOverlay()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // Re-sync position if updated or reset from settings
        val (targetX, targetY) = resolvePositionFrom(FloatingCounterSettings.snapshot())
        if (currentX != targetX || currentY != targetY) {
            currentX = targetX
            currentY = targetY
            updateWindowPosition(currentX, currentY)
        }
        return super.onStartCommand(intent, flags, startId)
    }

    private fun observeLiveCounters() {
        val repository = entryPoint.scrollIntelligenceRepository()
        val coordinator = entryPoint.detectionCoordinator()
        val today = LocalDate.now()

        lifecycleScope.launch {
            combine(
                coordinator.state,
                coordinator.diagnostics,
                repository.observePerPackageCountsForDate(today),
                repository.observeCombinedCountForDate(today),
                repository.observeGoalForDate(today),
                FloatingCounterSettings.config
            ) { array ->
                val detectionState = array[0] as com.getabreak.app.scrollintelligence.model.DetectionState
                val diagnostics = array[1] as com.getabreak.app.scrollintelligence.model.DetectionDiagnostics
                @Suppress("UNCHECKED_CAST")
                val perAppCounts = array[2] as Map<String, Int>
                val combinedCount = array[3] as Int
                val goal = array[4] as com.getabreak.app.data.DailyGoal?
                val config = array[5] as FloatingCounterConfig

                val (targetX, targetY) = resolvePositionFrom(config)
                if (config.positionX == FloatingCounterSettings.POSITION_UNSET &&
                    (currentX != targetX || currentY != targetY)
                ) {
                    currentX = targetX
                    currentY = targetY
                    updateWindowPosition(currentX, currentY)
                }

                val blockDecision = com.getabreak.app.scrollintelligence.blocking.ScrollIntelligenceBlockingEnforcer
                    .let { enforcer ->
                        val pkg = detectionState.activePackage
                        if (pkg != null) enforcer.evaluateForPackage(pkg, detectionState)
                        else enforcer.evaluateOverall(detectionState)
                    }
                val isBlocked = blockDecision.isBlocked ||
                    com.getabreak.app.features.EmergencyBrakeFeature.isBraking()

                FloatingCounterStateMapper.map(
                    detectionState = detectionState,
                    persistedPerAppCounts = perAppCounts,
                    persistedCombinedCount = combinedCount,
                    dailyGoal = goal,
                    config = config,
                    isServiceConnected = diagnostics.isServiceConnected,
                    hasOverlayPermission = Settings.canDrawOverlays(this@FloatingCounterOverlayService),
                    reducedMotion = PenguinMascotController.isReducedMotionEnabled(this@FloatingCounterOverlayService),
                    isBlocked = isBlocked
                )
            }.collect { mapped ->
                if (mapped.isSupportedAppActive) {
                    _uiState.value = mapped
                }
            }
        }
    }

    fun onOverlayWidthChanged(newWidthPx: Int) {
        if (newWidthPx <= 0) return
        val previous = lastOverlayWidthPx
        lastOverlayWidthPx = newWidthPx
        if (previous <= 0 || previous == newWidthPx) return
        val metrics = resources.displayMetrics
        val maxX = (metrics.widthPixels - newWidthPx).coerceAtLeast(0)
        currentX = (currentX - (newWidthPx - previous) / 2).coerceIn(0, maxX)
        updateWindowPosition(currentX, currentY)
    }

    fun onDragDelta(dx: Float, dy: Float) {
        val metrics = resources.displayMetrics
        val (measuredW, measuredH) = overlayViewDimensions()
        val viewWidth = if (measuredW > 0) measuredW else (66 * metrics.density).roundToInt()
        val viewHeight = if (measuredH > 0) measuredH else (86 * metrics.density).roundToInt()
        val (clampedX, clampedY) = FloatingCounterStateMapper.clampPosition(
            x = (currentX + dx).roundToInt(),
            y = (currentY + dy).roundToInt(),
            screenWidthPx = metrics.widthPixels,
            screenHeightPx = metrics.heightPixels,
            overlayWidthPx = viewWidth,
            overlayHeightPx = viewHeight
        )
        currentX = clampedX
        currentY = clampedY
        updateWindowPosition(currentX, currentY)
    }

    fun onDragEnd() {
        val metrics = resources.displayMetrics
        FloatingCounterSettings.updatePosition(
            x = currentX,
            y = currentY,
            maxWidthPx = metrics.widthPixels,
            maxHeightPx = metrics.heightPixels
        )
    }

    override fun onDestroy() {
        if (instance === this) {
            instance = null
        }
        super.onDestroy()
    }
}

@Composable
private fun FloatingCounterOverlayHost() {
    val service = LocalContext.current as? FloatingCounterOverlayService ?: return
    val state by service.uiState.collectAsState()

    FloatingCounterOverlayContent(
        state = state,
        modifier = Modifier.onSizeChanged { service.onOverlayWidthChanged(it.width) },
        onToggleExpand = { FloatingCounterSettings.toggleExpanded() },
        onHide = {
            FloatingCounterSettings.updateVisible(false)
            service.setOverlayVisible(false)
        },
        onDragDelta = { dx, dy -> service.onDragDelta(dx, dy) },
        onDragEnd = { service.onDragEnd() }
    )
}
