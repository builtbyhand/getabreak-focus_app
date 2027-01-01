package com.getabreak.app.scrollintelligence.overlay

import android.content.Intent
import android.graphics.PixelFormat
import android.os.Build
import android.provider.Settings
import android.view.Gravity
import android.view.WindowManager
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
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
 * Uses fixed collapsed/expanded window dimensions and `FLAG_NOT_FOCUSABLE | FLAG_NOT_TOUCH_MODAL`
 * so expand/collapse animates inside a pre-sized window without per-frame `updateViewLayout` calls
 * and never intercepts scrolling or touches in the underlying application.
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

    private val _contentOffsetXPx = MutableStateFlow(0)
    val contentOffsetXPx: StateFlow<Int> = _contentOffsetXPx.asStateFlow()

    private var currentX: Int = 0
    private var currentY: Int = 0
    private var anchorCenterX: Int = 0
    private var currentSize: FloatingCounterSize = FloatingCounterSettings.snapshot().size
    private var localIsExpanded: Boolean = FloatingCounterSettings.snapshot().isExpanded
    private var lastConfigIsExpanded: Boolean = localIsExpanded
    private var pendingShrinkJob: Job? = null

    private fun dpToPx(dp: Int): Int =
        (dp * resources.displayMetrics.density).roundToInt()

    private fun statusBarHeightPx(): Int {
        val resId = resources.getIdentifier("status_bar_height", "dimen", "android")
        return if (resId > 0) resources.getDimensionPixelSize(resId) else dpToPx(28)
    }

    private fun defaultTopY(): Int =
        statusBarHeightPx() + dpToPx(10)

    private fun resolveAnchorAndY(config: FloatingCounterConfig): Pair<Int, Int> {
        val collapsedW = dpToPx(FloatingCounterWindowMath.windowWidthDp(false))
        val anchorX = if (config.positionX == FloatingCounterSettings.POSITION_UNSET) {
            resources.displayMetrics.widthPixels / 2
        } else {
            config.positionX + collapsedW / 2
        }
        val y = if (config.positionY == FloatingCounterSettings.POSITION_UNSET) {
            defaultTopY()
        } else {
            config.positionY
        }
        return anchorX to y
    }

    private fun windowBoundsFor(
        size: FloatingCounterSize,
        expanded: Boolean
    ): FloatingCounterWindowBounds = FloatingCounterWindowMath.computeWindowBounds(
        anchorCenterX = anchorCenterX,
        screenWidthPx = resources.displayMetrics.widthPixels,
        windowWidthPx = dpToPx(FloatingCounterWindowMath.windowWidthDp(expanded)),
        windowHeightPx = dpToPx(FloatingCounterWindowMath.windowHeightDp(size, expanded))
    )

    override fun createLayoutParams(): WindowManager.LayoutParams {
        val config = FloatingCounterSettings.snapshot()
        currentSize = config.size
        localIsExpanded = config.isExpanded
        lastConfigIsExpanded = config.isExpanded
        val (anchorX, y) = resolveAnchorAndY(config)
        anchorCenterX = anchorX
        currentY = y
        val bounds = windowBoundsFor(currentSize, localIsExpanded)
        currentX = bounds.x
        _contentOffsetXPx.value = bounds.contentOffsetXPx
        val params = WindowManager.LayoutParams(
            bounds.widthPx,
            bounds.heightPx,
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
        val config = FloatingCounterSettings.snapshot()
        val (anchorX, targetY) = resolveAnchorAndY(config)
        val sizeChanged = currentSize != config.size
        currentSize = config.size
        if (anchorCenterX != anchorX || currentY != targetY || sizeChanged) {
            anchorCenterX = anchorX
            currentY = targetY
            val bounds = windowBoundsFor(currentSize, localIsExpanded)
            currentX = bounds.x
            _contentOffsetXPx.value = bounds.contentOffsetXPx
            updateWindowBounds(bounds.x, currentY, bounds.widthPx, bounds.heightPx)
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

                if (config.isExpanded != lastConfigIsExpanded) {
                    lastConfigIsExpanded = config.isExpanded
                    setExpanded(config.isExpanded, persist = false)
                }

                if (config.size != currentSize) {
                    currentSize = config.size
                    val bounds = windowBoundsFor(currentSize, localIsExpanded)
                    currentX = bounds.x
                    _contentOffsetXPx.value = bounds.contentOffsetXPx
                    updateWindowBounds(bounds.x, currentY, bounds.widthPx, bounds.heightPx)
                }

                val (anchorX, targetY) = resolveAnchorAndY(config)
                if (config.positionX == FloatingCounterSettings.POSITION_UNSET &&
                    (anchorCenterX != anchorX || currentY != targetY)
                ) {
                    anchorCenterX = anchorX
                    currentY = targetY
                    val bounds = windowBoundsFor(currentSize, localIsExpanded)
                    currentX = bounds.x
                    _contentOffsetXPx.value = bounds.contentOffsetXPx
                    updateWindowBounds(bounds.x, currentY, bounds.widthPx, bounds.heightPx)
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
                    config = config.copy(isExpanded = localIsExpanded),
                    isServiceConnected = diagnostics.isServiceConnected,
                    hasOverlayPermission = Settings.canDrawOverlays(this@FloatingCounterOverlayService),
                    reducedMotion = PenguinMascotController.isReducedMotionEnabled(this@FloatingCounterOverlayService),
                    isBlocked = isBlocked
                )
            }.collect { mapped ->
                if (mapped.isSupportedAppActive) {
                    _uiState.value = mapped.copy(isExpanded = localIsExpanded)
                }
            }
        }
    }

    fun toggleExpanded() {
        setExpanded(!localIsExpanded, persist = true)
    }

    private fun setExpanded(expanded: Boolean, persist: Boolean) {
        if (localIsExpanded == expanded) return
        localIsExpanded = expanded
        pendingShrinkJob?.cancel()
        pendingShrinkJob = null

        if (expanded) {
            val bounds = windowBoundsFor(currentSize, expanded = true)
            currentX = bounds.x
            _contentOffsetXPx.value = bounds.contentOffsetXPx
            updateWindowBounds(bounds.x, currentY, bounds.widthPx, bounds.heightPx)
            _uiState.value = _uiState.value.copy(isExpanded = true)
        } else {
            _uiState.value = _uiState.value.copy(isExpanded = false)
            val reducedMotion = PenguinMascotController.isReducedMotionEnabled(this)
            pendingShrinkJob = lifecycleScope.launch {
                if (!reducedMotion) {
                    delay(FloatingCounterWindowMath.EXPAND_DURATION_MS + 16L)
                }
                val bounds = windowBoundsFor(currentSize, expanded = false)
                currentX = bounds.x
                _contentOffsetXPx.value = bounds.contentOffsetXPx
                updateWindowBounds(bounds.x, currentY, bounds.widthPx, bounds.heightPx)
            }
        }

        if (persist) {
            lastConfigIsExpanded = expanded
            FloatingCounterSettings.updateExpanded(expanded)
        }
    }

    fun onDragDelta(dx: Float, dy: Float) {
        val metrics = resources.displayMetrics
        val viewWidth = dpToPx(FloatingCounterWindowMath.windowWidthDp(localIsExpanded))
        val viewHeight = dpToPx(FloatingCounterWindowMath.windowHeightDp(currentSize, localIsExpanded))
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
        anchorCenterX = currentX + viewWidth / 2 - _contentOffsetXPx.value
        updateWindowPosition(currentX, currentY)
    }

    fun onDragEnd() {
        val metrics = resources.displayMetrics
        val collapsedW = dpToPx(FloatingCounterWindowMath.windowWidthDp(false))
        val maxCollapsedX = (metrics.widthPixels - collapsedW).coerceAtLeast(0)
        val collapsedX = (anchorCenterX - collapsedW / 2).coerceIn(0, maxCollapsedX)
        FloatingCounterSettings.updatePosition(
            x = collapsedX,
            y = currentY,
            maxWidthPx = metrics.widthPixels,
            maxHeightPx = metrics.heightPixels
        )
    }

    override fun onDestroy() {
        pendingShrinkJob?.cancel()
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
    val contentOffsetXPx by service.contentOffsetXPx.collectAsState()

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        FloatingCounterOverlayContent(
            state = state,
            contentOffsetXPx = contentOffsetXPx,
            onToggleExpand = { service.toggleExpanded() },
            onHide = {
                FloatingCounterSettings.updateVisible(false)
                service.setOverlayVisible(false)
            },
            onDragDelta = { dx, dy -> service.onDragDelta(dx, dy) },
            onDragEnd = { service.onDragEnd() }
        )
    }
}
