package com.getabreak.app.scrollintelligence.blocking

import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import com.getabreak.app.scrollintelligence.ScrollIntelligenceSettings
import com.getabreak.app.scrollintelligence.model.DetectionState
import com.getabreak.app.scrollintelligence.model.FeedVisibility
import com.getabreak.app.scrollintelligence.model.SupportedAppsRegistry
import com.getabreak.app.system_integration.GetabreakAccessibilityService
import com.getabreak.app.system_integration.OverlayService
import com.getabreak.app.system_integration.ScrollSurfaces
import com.getabreak.app.ui.screens.feature.break_doom_scrolling.BreakDoomScrollingOverlayService
import com.getabreak.app.ui.screens.feature.break_doom_scrolling.BreakScreenMode
import com.getabreak.app.ui.screens.feature.disable_apps.AppDisabledOverlayService
import com.getabreak.app.util.TrustedClock
import timber.log.Timber
import java.time.LocalDateTime

/**
 * Enforces Scroll Intelligence blocking decisions by reusing the existing
 * [AppDisabledOverlayService] (for whole-app blocks) and [BreakDoomScrollingOverlayService]
 * (for Reel-only blocks), without creating parallel overlay services.
 */
object ScrollIntelligenceBlockingEnforcer {

    private const val OVERLAY_THROTTLE_MS = 3_000L

    @Volatile
    private var lastOverlayShownElapsedMs: Long = 0L

    @Volatile
    private var lastBlockedWholeAppPackage: String? = null

    private val mainHandler by lazy { Handler(Looper.getMainLooper()) }

    fun evaluateForPackage(
        packageName: String,
        detectionState: DetectionState,
        now: LocalDateTime = LocalDateTime.now(),
        trustedNowMs: Long = TrustedClock.now()
    ): ScrollBlockDecision {
        val config = ScrollIntelligenceSettings.blockingSnapshot()
        return ScrollIntelligenceBlockingEvaluator.evaluatePackage(
            packageName = packageName,
            config = config,
            perAppCounts = detectionState.perAppCounts,
            confirmedPerAppCounts = detectionState.confirmedPerAppCounts,
            now = now,
            trustedNowMs = trustedNowMs
        )
    }

    fun evaluateOverall(
        detectionState: DetectionState,
        now: LocalDateTime = LocalDateTime.now(),
        trustedNowMs: Long = TrustedClock.now()
    ): ScrollBlockDecision {
        val config = ScrollIntelligenceSettings.blockingSnapshot()
        return ScrollIntelligenceBlockingEvaluator.evaluateOverall(
            config = config,
            perAppCounts = detectionState.perAppCounts,
            confirmedPerAppCounts = detectionState.confirmedPerAppCounts,
            now = now,
            trustedNowMs = trustedNowMs
        )
    }

    fun onAppOpened(
        context: Context,
        packageName: String,
        detectionState: DetectionState
    ) {
        if (!SupportedAppsRegistry.isSupported(packageName)) {
            if (lastBlockedWholeAppPackage != null) {
                lastBlockedWholeAppPackage = null
            }
            return
        }
        val trustedNow = TrustedClock.now()
        ScrollIntelligenceSettings.pruneExpiredTemporaryBlocks(trustedNow)
        val decision = evaluateForPackage(packageName, detectionState, trustedNowMs = trustedNow)
        if (!decision.isBlocked) {
            if (lastBlockedWholeAppPackage == packageName) {
                lastBlockedWholeAppPackage = null
                context.stopService(Intent(context, AppDisabledOverlayService::class.java))
            }
            return
        }
        if (decision.effectiveMode == ScrollBlockingMode.WHOLE_APP) {
            showWholeAppBlock(context, packageName)
        }
    }

    fun onScrollEvent(
        context: Context,
        packageName: String,
        surfaceId: String?,
        detectionState: DetectionState
    ) {
        if (!SupportedAppsRegistry.isSupported(packageName)) return
        val trustedNow = TrustedClock.now()
        val config = ScrollIntelligenceSettings.blockingSnapshot()
        val decision = ScrollIntelligenceBlockingEvaluator.evaluatePackage(
            packageName = packageName,
            config = config,
            perAppCounts = detectionState.perAppCounts,
            confirmedPerAppCounts = detectionState.confirmedPerAppCounts,
            now = LocalDateTime.now(),
            trustedNowMs = trustedNow
        )
        if (!decision.isBlocked) return

        if (decision.effectiveMode == ScrollBlockingMode.WHOLE_APP) {
            showWholeAppBlock(context, packageName)
            return
        }

        val isKnownPager = surfaceId != null &&
            ScrollSurfaces.isShortVideoPager(context, packageName, surfaceId)
        val isConfirmedFeed = detectionState.activeFeedVisibility == FeedVisibility.IN_SHORT_FEED_CONFIRMED
        val isEstimatedFeed = detectionState.activeFeedVisibility == FeedVisibility.IN_SHORT_FEED_ESTIMATED

        when {
            isKnownPager || isConfirmedFeed -> {
                showReelOnlyBlock(context, packageName, decision.summaryText)
            }
            isEstimatedFeed && config.countEstimatedForBlocking -> {
                showReelOnlyBlock(context, packageName, decision.summaryText)
            }
            !isKnownPager &&
                SupportedAppsRegistry.findByPackage(packageName)?.supportsConfirmedPagerId == false &&
                config.fallbackToWholeAppWhenFeedUncertain -> {
                showWholeAppBlock(context, packageName)
            }
        }
    }

    fun reevaluateForeground(context: Context, detectionState: DetectionState) {
        val run = {
            val activePkg = detectionState.activePackage
                ?: GetabreakAccessibilityService.instance?.currentForegroundPackage?.ifEmpty { null }
            if (activePkg != null && SupportedAppsRegistry.isSupported(activePkg)) {
                onAppOpened(context, activePkg, detectionState)
            } else if (lastBlockedWholeAppPackage != null) {
                val pkg = lastBlockedWholeAppPackage!!
                val decision = evaluateForPackage(pkg, detectionState)
                if (!decision.isBlocked) {
                    lastBlockedWholeAppPackage = null
                    context.stopService(Intent(context, AppDisabledOverlayService::class.java))
                }
            }
        }
        if (Looper.myLooper() == Looper.getMainLooper()) run() else mainHandler.post(run)
    }

    private fun showWholeAppBlock(context: Context, packageName: String) {
        if (!Settings.canDrawOverlays(context)) return
        val now = SystemClock.elapsedRealtime()
        if (lastBlockedWholeAppPackage == packageName &&
            now - lastOverlayShownElapsedMs < OVERLAY_THROTTLE_MS
        ) {
            return
        }
        lastOverlayShownElapsedMs = now
        lastBlockedWholeAppPackage = packageName
        runCatching {
            context.startService(Intent(context, AppDisabledOverlayService::class.java).apply {
                putExtra(OverlayService.EXTRA_RUNNING_APP_PACKAGE_NAME, packageName)
            })
        }.onFailure { Timber.w(it, "Could not start AppDisabledOverlayService for $packageName") }
    }

    private fun showReelOnlyBlock(context: Context, packageName: String, summary: String) {
        if (!Settings.canDrawOverlays(context)) return
        val now = SystemClock.elapsedRealtime()
        if (now - lastOverlayShownElapsedMs < OVERLAY_THROTTLE_MS) return
        lastOverlayShownElapsedMs = now
        val message = summary.ifBlank {
            val label = SupportedAppsRegistry.findByPackage(packageName)?.displayName ?: packageName
            "$label short-video limit reached"
        }
        runCatching {
            context.startService(Intent(context, BreakDoomScrollingOverlayService::class.java).apply {
                putExtra(OverlayService.EXTRA_RUNNING_APP_PACKAGE_NAME, packageName)
                putExtra(BreakDoomScrollingOverlayService.EXTRA_MODE, BreakScreenMode.REEL_LIMIT.name)
                putExtra(BreakDoomScrollingOverlayService.EXTRA_CONTEXT_TEXT, message)
            })
        }.onFailure { Timber.w(it, "Could not start BreakDoomScrollingOverlayService for $packageName") }
    }
}
