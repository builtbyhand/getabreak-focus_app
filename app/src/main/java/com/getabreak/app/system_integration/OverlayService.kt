package com.getabreak.app.system_integration

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.os.Build
import android.os.SystemClock
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.getabreak.app.util.ForceStopUtil
import com.getabreak.app.util.NavigationUtil
import com.getabreak.app.websites.Websites
import timber.log.Timber

/**
 * Service that can display an overlay on top of other apps
 * @param content the content to display
 */
abstract class OverlayService(private val overlayContent: OverlayContent) : LifecycleService(),
    SavedStateRegistryOwner {
    companion object {
        /**
         * May be used to pass the package name of the app that is currently running in the
         * foreground to the overlay service via an intent.
         */
        const val EXTRA_RUNNING_APP_PACKAGE_NAME: String = "runningAppPackageName"
    }

    private lateinit var savedStateRegistryController: SavedStateRegistryController
    override val savedStateRegistry: SavedStateRegistry
        get() = savedStateRegistryController.savedStateRegistry
    protected lateinit var contentView: View
        private set
    protected lateinit var windowLayoutParams: WindowManager.LayoutParams
        private set

    /** Guards against a second dismiss (e.g. double tap) removing an already-removed view. */
    private var dismissed = false

    /** Whether the overlay fills the entire screen (true for intervention screens) or wraps content. */
    protected open val isFullscreenOverlay: Boolean = true

    /** Subclasses can return false to skip attaching a window (e.g. duplicate service instance). */
    protected open fun shouldAttachOverlayOnCreate(): Boolean = true

    /**
     * The package name of the app that was in the foreground when the overlay was requested, or
     * the website entry a feature was told about instead (empty if the launching intent did not
     * carry [EXTRA_RUNNING_APP_PACKAGE_NAME]). Compose state, because the content is set up before
     * the intent arrives.
     */
    var runningAppPackageName: String by mutableStateOf("")
        private set

    /** Whether the overlay is up over a website rather than an app, see [leave]. */
    val isOverWebsite: Boolean get() = Websites.isWebsite(runningAppPackageName)

    override fun onCreate() {
        super.onCreate()

        // initialize SavedStateRegistry
        savedStateRegistryController = SavedStateRegistryController.create(this)
        savedStateRegistryController.performAttach()
        savedStateRegistryController.performRestore(null)

        if (!shouldAttachOverlayOnCreate()) return

        // configuration of ComposeView
        contentView = ComposeView(this).apply {
            alpha = 0f
            setViewTreeSavedStateRegistryOwner(this@OverlayService)
            setViewTreeLifecycleOwner(this@OverlayService)
            setContent {
                Box(
                    modifier = if (isFullscreenOverlay) Modifier.fillMaxSize() else Modifier
                ) {
                    overlayContent.content()
                }
            }
            animate().alpha(1f).duration = 250
        }

        val windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        windowLayoutParams = createLayoutParams()
        // addView throws (BadTokenException) if the overlay permission was revoked after the
        // feature was activated — degrade to not showing the overlay instead of crashing
        kotlin.runCatching { windowManager.addView(contentView, windowLayoutParams) }.onFailure {
            Timber.e(it, "Could not attach overlay window")
            dismissed = true
            stopSelf()
        }
    }

    /**
     * Builds the [WindowManager.LayoutParams] for this overlay. Subclasses such as a draggable
     * floating counter can override this to use `WRAP_CONTENT` and `FLAG_NOT_TOUCH_MODAL`.
     */
    protected open fun createLayoutParams(): WindowManager.LayoutParams {
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_FULLSCREEN or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                    or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                    or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            params.layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
        params.gravity = Gravity.RIGHT or Gravity.TOP
        return params
    }

    /** Returns the current measured width and height of [contentView], or `(0, 0)` if not ready. */
    protected fun overlayViewDimensions(): Pair<Int, Int> =
        if (::contentView.isInitialized) contentView.width to contentView.height else 0 to 0

    /** Toggles overlay view visibility without tearing down the service. */
    protected fun setContentVisibility(visible: Boolean) {
        if (dismissed || !::contentView.isInitialized) return
        contentView.animate().cancel()
        if (visible) {
            contentView.alpha = 1f
            contentView.visibility = View.VISIBLE
        } else {
            contentView.visibility = View.GONE
        }
    }

    /** Updates the overlay window position safely without recreating the window. */
    protected fun updateWindowPosition(x: Int, y: Int) {
        if (dismissed || !::contentView.isInitialized || !::windowLayoutParams.isInitialized) return
        windowLayoutParams.x = x
        windowLayoutParams.y = y
        val windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        kotlin.runCatching { windowManager.updateViewLayout(contentView, windowLayoutParams) }
            .onFailure { Timber.w(it, "Failed to update overlay window position") }
    }

    /** Updates the overlay window position and dimensions in a single WindowManager layout pass. */
    protected fun updateWindowBounds(x: Int, y: Int, width: Int, height: Int) {
        if (dismissed || !::contentView.isInitialized || !::windowLayoutParams.isInitialized) return
        windowLayoutParams.x = x
        windowLayoutParams.y = y
        windowLayoutParams.width = width
        windowLayoutParams.height = height
        val windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        kotlin.runCatching { windowManager.updateViewLayout(contentView, windowLayoutParams) }
            .onFailure { Timber.w(it, "Failed to update overlay window bounds") }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // get the package name of the app that is currently running in the foreground
        runningAppPackageName = intent?.getStringExtra(EXTRA_RUNNING_APP_PACKAGE_NAME) ?: ""
        return super.onStartCommand(intent, flags, startId)
    }

    /**
     * Close the overlay, stop the service and go to the home screen
     * @param secondsUntilGoToHomeScreen Seconds that have to pass after the overlay closed until
     * the user is directed to the home screen. This is for cases where we want to allow the user
     * to finish a task before going to the home screen.
     */
    fun closeOverlay(secondsUntilGoToHomeScreen: Long = 0) {
        val intentToHome = NavigationUtil.homeScreenIntent()
        if (secondsUntilGoToHomeScreen <= 0) {
            // go to home screen immediately
            startActivity(intentToHome)
        } else {
            // use the AlarmManager to go to home screen after a certain amount of time
            val pendingIntentToHome = PendingIntent.getActivity(
                this,
                0,
                intentToHome,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val triggerTime = SystemClock.elapsedRealtime() + secondsUntilGoToHomeScreen * 1000
            val alarmManager = getSystemService(Context.ALARM_SERVICE) as AlarmManager
            alarmManager.set(AlarmManager.ELAPSED_REALTIME, triggerTime, pendingIntentToHome)
        }
        dismissOverlay()
    }

    /**
     * Closes the overlay and takes the user out of what it was shown over: home from an app (and
     * with [forceStop], the app out of the recent apps as well, where that is possible), back in the
     * browser from a website, see [GetabreakAccessibilityService.leaveWebsite].
     */
    fun leave(forceStop: Boolean = false) {
        if (isOverWebsite) {
            dismissOverlay()
            GetabreakAccessibilityService.instance?.leaveWebsite()
            return
        }
        closeOverlay()
        if (forceStop) ForceStopUtil.tryForceStop(this, runningAppPackageName)
    }

    /**
     * Dismisses the overlay and stops the service without redirecting to the home screen.
     */
    fun dismissOverlay() {
        if (dismissed) return
        dismissed = true
        // remove overlay after animation and stop service
        contentView.animate().alpha(0f).setDuration(250L).withEndAction {
            contentView.visibility = View.GONE
            val windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
            kotlin.runCatching { windowManager.removeView(contentView) }
            stopSelf()
        }.start()
    }

    /**
     * If the service is stopped externally (system pressure, stopService) without going through
     * [dismissOverlay], the window would outlive the service — remove it here so it cannot leak.
     */
    override fun onDestroy() {
        if (!dismissed && ::contentView.isInitialized) {
            dismissed = true
            val windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
            kotlin.runCatching { windowManager.removeView(contentView) }
        }
        super.onDestroy()
    }
}

/**
 * Workaround:
 * This is just a wrapper for the content that should be displayed in the overlay.
 * If we passed the content directly to the service via the constructor, we occasionally got an
 * error, probably due to bugs in the Jetpack Compose library:
 *
 * > `androidx.compose.runtime.internal.ComposableLambdaImpl cannot be cast to kotlin.jvm.functions.Function0`
 *
 * @see <a href="https://stackoverflow.com/questions/68083934/jetpack-compose-androidx-compose-runtime-internal-composablelambdaimpl-cannot">StackOverflow</a>
 */
class OverlayContent(val content: @Composable () -> Unit)
