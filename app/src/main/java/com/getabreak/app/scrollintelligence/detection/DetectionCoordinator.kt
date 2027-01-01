package com.getabreak.app.scrollintelligence.detection

import com.getabreak.app.data.ReelEvent
import com.getabreak.app.data.ScrollingSession
import com.getabreak.app.data.repository.ScrollIntelligenceSink
import com.getabreak.app.scrollintelligence.model.CustomAppPreset
import com.getabreak.app.scrollintelligence.model.DetectionConfidence
import com.getabreak.app.scrollintelligence.model.DetectionDiagnostics
import com.getabreak.app.scrollintelligence.model.DetectionSource
import com.getabreak.app.scrollintelligence.model.DetectionState
import com.getabreak.app.scrollintelligence.model.FeedVisibility
import com.getabreak.app.scrollintelligence.model.PackageDiagnostics
import com.getabreak.app.scrollintelligence.model.ScrollSignal
import com.getabreak.app.scrollintelligence.model.SupportedAppsRegistry
import com.getabreak.app.util.ScrollSessionMonitor
import com.getabreak.app.util.ShortVideoRuns
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import timber.log.Timber
import java.time.LocalDate
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Central coordinator for Scroll Intelligence detection, per-package counting,
 * combined daily counting, session attribution, and diagnostics.
 *
 * Operates completely independently of app blocking, rules, and feature pause states.
 */
@Singleton
class DetectionCoordinator(
    private val sink: ScrollIntelligenceSink?,
    private val nowMs: () -> Long,
    private val wallClockMs: () -> Long,
    private val todayProvider: () -> LocalDate,
    private val scope: CoroutineScope,
    strategies: List<FeedDetectionStrategy> = defaultStrategies(),
    private val isPackageTracked: (String) -> Boolean = { true }
) {
    @Inject
    constructor(sink: ScrollIntelligenceSink) : this(
        sink = sink,
        nowMs = { android.os.SystemClock.elapsedRealtime() },
        wallClockMs = { System.currentTimeMillis() },
        todayProvider = { LocalDate.now() },
        scope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
        strategies = defaultStrategies(),
        isPackageTracked = com.getabreak.app.scrollintelligence.ScrollIntelligenceSettings::isPackageTracked
    )

    private val strategyMap: MutableMap<String, FeedDetectionStrategy> =
        strategies.associateByTo(HashMap()) { it.packageName }

    private fun resolveStrategy(packageName: String): FeedDetectionStrategy? {
        strategyMap[packageName]?.let { return it }
        val app = SupportedAppsRegistry.findByPackage(packageName) ?: return null
        val created = when (app.preset) {
            CustomAppPreset.YOUTUBE_SHORTS -> YouTubeDetectionStrategy(packageName)
            CustomAppPreset.INSTAGRAM_REELS -> InstagramDetectionStrategy(packageName)
            CustomAppPreset.FACEBOOK_REELS -> FacebookDetectionStrategy(packageName)
            CustomAppPreset.SNAPCHAT_SPOTLIGHT -> SnapchatDetectionStrategy(packageName)
            CustomAppPreset.GENERIC_PAGER, null -> GenericShortVideoDetectionStrategy(packageName)
        }
        strategyMap[packageName] = created
        return created
    }

    private val shortVideoRuns = ShortVideoRuns(nowMs = nowMs)
    private val scrollSessionMonitor = ScrollSessionMonitor(screenHeightPx = 1080, nowMs = nowMs)

    private var currentDate: LocalDate = todayProvider()
    private val perAppCounts = LinkedHashMap<String, Int>()
    private val confirmedPerAppCounts = LinkedHashMap<String, Int>()
    private val feedVisibilityByPackage = HashMap<String, FeedVisibility>()
    private val diagnosticsByPackage = LinkedHashMap<String, PackageDiagnostics>()

    private var activePackage: String? = null
    private var activeSession: ActiveSession? = null
    private var isServiceConnected: Boolean = false
    private var isTrackingPaused: Boolean = false

    private val _state = MutableStateFlow(DetectionState(localDate = currentDate))
    val state: StateFlow<DetectionState> = _state.asStateFlow()

    private val _diagnostics = MutableStateFlow(DetectionDiagnostics())
    val diagnostics: StateFlow<DetectionDiagnostics> = _diagnostics.asStateFlow()

    private data class ActiveSession(
        val sessionId: String,
        val packageName: String,
        val localDate: LocalDate,
        val startWallMs: Long,
        val startElapsedMs: Long,
        var lastActivityWallMs: Long,
        var lastActivityElapsedMs: Long,
        var videosDetected: Int = 0,
        var confirmedVideos: Int = 0,
        var estimatedVideos: Int = 0,
        var isFeedConfirmed: Boolean = false
    )

    init {
        SupportedAppsRegistry.allPackageNames().forEach { pkg ->
            diagnosticsByPackage[pkg] = PackageDiagnostics(packageName = pkg)
        }
        publishState()
        publishDiagnostics()
    }

    /**
     * Restores today's persisted per-package counts from Room so counts survive
     * process restarts and device reboots.
     */
    fun restoreTodayCounts() {
        val currentSink = sink ?: return
        scope.launch {
            runCatching {
                val today = todayProvider()
                currentSink.backfillMissingZeroDays(today)
                val persisted = currentSink.loadCountsForDate(today)
                val persistedConfirmed = currentSink.loadConfirmedCountsForDate(today)
                synchronized(this@DetectionCoordinator) {
                    rollOverDateIfNeededLocked(today)
                    for ((pkg, count) in persisted) {
                        val existing = perAppCounts[pkg] ?: 0
                        perAppCounts[pkg] = maxOf(existing, count)
                    }
                    for ((pkg, count) in persistedConfirmed) {
                        val existing = confirmedPerAppCounts[pkg] ?: 0
                        confirmedPerAppCounts[pkg] = maxOf(existing, count)
                    }
                    publishState()
                }
            }.onFailure { Timber.w(it, "Failed to restore Scroll Intelligence counts") }
        }
    }

    @Synchronized
    fun setServiceConnected(connected: Boolean) {
        isServiceConnected = connected
        if (!connected) {
            closeActiveSessionLocked(wallClockMs())
            activePackage = null
        }
        publishState()
        publishDiagnostics()
    }

    @Synchronized
    fun setTrackingPaused(paused: Boolean) {
        isTrackingPaused = paused
        if (paused) {
            closeActiveSessionLocked(wallClockMs())
        }
        publishState()
        publishDiagnostics()
    }

    @Synchronized
    fun onForegroundApp(packageName: String, className: String = "") {
        rollOverDateIfNeededLocked(todayProvider())
        if (packageName.isEmpty()) return

        if (activePackage != null && activePackage != packageName) {
            closeActiveSessionLocked(wallClockMs())
        }
        if (activePackage != packageName) {
            feedVisibilityByPackage[packageName] = FeedVisibility.UNKNOWN
        }
        activePackage = packageName

        val strategy = resolveStrategy(packageName)
        if (strategy != null && className.isNotEmpty()) {
            val prev = feedVisibilityByPackage[packageName] ?: FeedVisibility.UNKNOWN
            val updated = strategy.evaluateWindowChange(className, prev)
            feedVisibilityByPackage[packageName] = updated
            updatePackageDiagnosticsLocked(packageName) { it.copy(lastFeedVisibility = updated) }
            if (updated == FeedVisibility.NOT_IN_SHORT_FEED) {
                closeActiveSessionLocked(wallClockMs())
            }
        }
        publishState()
        publishDiagnostics()
    }

    @Synchronized
    fun onScreenOff() {
        closeActiveSessionLocked(wallClockMs())
        activePackage = null
        feedVisibilityByPackage.clear()
        publishState()
    }

    /**
     * Processes a scroll signal for a package. Returns the [StrategyResult] if the package
     * is supported and tracking is active, or null otherwise.
     */
    @Synchronized
    fun onScrollEvent(
        signal: ScrollSignal,
        estimatedDistancePx: Int = 0,
        sourceViewId: String? = signal.viewIdResourceName,
        ancestorIds: List<String> = emptyList(),
        probeShortFeedId: (() -> String?)? = null
    ): StrategyResult? {
        rollOverDateIfNeededLocked(todayProvider())
        if (isTrackingPaused) return null
        if (!isPackageTracked(signal.packageName)) return null

        val pkg = signal.packageName
        val strategy = resolveStrategy(pkg) ?: return null

        // Keep ScrollSessionMonitor in sync for scroll-intensity telemetry
        scrollSessionMonitor.onScrollEvent(pkg, estimatedDistancePx, signal.isForward)

        // Close stale session if inactivity gap exceeded
        val elapsedNow = nowMs()
        activeSession?.let { session ->
            if (session.packageName != pkg ||
                elapsedNow - session.lastActivityElapsedMs > ScrollSessionMonitor.SESSION_GAP_MS
            ) {
                closeActiveSessionLocked(wallClockMs())
            }
        }
        activePackage = pkg

        updatePackageDiagnosticsLocked(pkg) { it.copy(eventsReceived = it.eventsReceived + 1) }

        val prevVisibility = feedVisibilityByPackage[pkg] ?: FeedVisibility.UNKNOWN
        var result = strategy.evaluateScroll(signal, shortVideoRuns, prevVisibility)
        var effectiveSurfaceId = signal.viewIdResourceName

        if (result is StrategyResult.UncertainOrNonShortFeed &&
            result.feedVisibility == FeedVisibility.UNKNOWN &&
            probeShortFeedId != null &&
            ContentTreeProbe.canProbe(pkg, elapsedNow)
        ) {
            val probedId = probeShortFeedId()
            if (probedId != null) {
                effectiveSurfaceId = "probe:$probedId"
                feedVisibilityByPackage[pkg] = FeedVisibility.IN_SHORT_FEED_ESTIMATED
                val probeSnap = shortVideoRuns.onScrollEvent(
                    packageName = pkg,
                    surfaceId = effectiveSurfaceId,
                    fromIndex = -1,
                    forward = signal.isForward,
                    scrollDeltaY = signal.scrollDeltaY
                )
                result = if (probeSnap.newVideos > 0) {
                    StrategyResult.VideoDetected(
                        confidence = DetectionConfidence.ESTIMATED,
                        source = DetectionSource.HEURISTIC_SCROLL,
                        feedVisibility = FeedVisibility.IN_SHORT_FEED_ESTIMATED
                    )
                } else {
                    StrategyResult.DuplicateOrMomentumSuppressed(FeedVisibility.IN_SHORT_FEED_ESTIMATED)
                }
            }
        }

        if (result.feedVisibility != FeedVisibility.UNKNOWN) {
            feedVisibilityByPackage[pkg] = result.feedVisibility
        }

        when (result) {
            is StrategyResult.VideoDetected -> {
                if (result.confidence == DetectionConfidence.UNCERTAIN) {
                    updatePackageDiagnosticsLocked(pkg) {
                        it.copy(
                            uncertainSuppressed = it.uncertainSuppressed + 1,
                            lastFeedVisibility = result.feedVisibility
                        )
                    }
                } else {
                    handleDetectedVideoLocked(pkg, result)
                }
            }

            is StrategyResult.DuplicateOrMomentumSuppressed -> {
                activeSession?.takeIf { it.packageName == pkg }?.let { session ->
                    session.lastActivityWallMs = wallClockMs()
                    session.lastActivityElapsedMs = elapsedNow
                }
                updatePackageDiagnosticsLocked(pkg) {
                    it.copy(
                        duplicatesSuppressed = it.duplicatesSuppressed + 1,
                        lastFeedVisibility = result.feedVisibility
                    )
                }
            }

            is StrategyResult.UncertainOrNonShortFeed -> {
                if (result.feedVisibility == FeedVisibility.NOT_IN_SHORT_FEED) {
                    closeActiveSessionLocked(wallClockMs())
                }
                updatePackageDiagnosticsLocked(pkg) {
                    it.copy(
                        uncertainSuppressed = it.uncertainSuppressed + 1,
                        lastFeedVisibility = result.feedVisibility
                    )
                }
            }
        }

        if (DetectionTraceRecorder.isEnabled()) {
            val (category, reason) = when (result) {
                is StrategyResult.VideoDetected ->
                    result.confidence.name to "${result.source.name}"
                is StrategyResult.DuplicateOrMomentumSuppressed ->
                    "DUPLICATE" to "momentum_or_same_index"
                is StrategyResult.UncertainOrNonShortFeed ->
                    "UNCERTAIN" to "unmatched_or_excluded"
            }
            DetectionTraceRecorder.record(
                DetectionTraceEntry(
                    timestampMs = signal.timestampMs,
                    packageName = pkg,
                    className = signal.className,
                    sourceViewId = sourceViewId,
                    matchedSurfaceId = effectiveSurfaceId,
                    ancestorIds = ancestorIds,
                    fromIndex = signal.fromIndex,
                    toIndex = signal.toIndex,
                    itemCount = signal.itemCount,
                    scrollDeltaY = signal.scrollDeltaY,
                    resultCategory = category,
                    reason = reason,
                    feedVisibility = (feedVisibilityByPackage[pkg] ?: result.feedVisibility).name
                )
            )
        }

        publishState()
        publishDiagnostics()
        return result
    }

    private fun handleDetectedVideoLocked(
        packageName: String,
        result: StrategyResult.VideoDetected
    ) {
        val wallNow = wallClockMs()
        val elapsedNow = nowMs()
        val session = activeSession?.takeIf { it.packageName == packageName }
            ?: ActiveSession(
                sessionId = UUID.randomUUID().toString(),
                packageName = packageName,
                localDate = currentDate,
                startWallMs = wallNow,
                startElapsedMs = elapsedNow,
                lastActivityWallMs = wallNow,
                lastActivityElapsedMs = elapsedNow,
                isFeedConfirmed = result.confidence == DetectionConfidence.CONFIRMED
            ).also { activeSession = it }

        session.lastActivityWallMs = wallNow
        session.lastActivityElapsedMs = elapsedNow
        session.videosDetected += 1
        if (result.confidence == DetectionConfidence.CONFIRMED) {
            session.confirmedVideos += 1
            session.isFeedConfirmed = true
        } else {
            session.estimatedVideos += 1
        }

        perAppCounts[packageName] = (perAppCounts[packageName] ?: 0) + 1
        if (result.confidence == DetectionConfidence.CONFIRMED) {
            confirmedPerAppCounts[packageName] = (confirmedPerAppCounts[packageName] ?: 0) + 1
        }

        updatePackageDiagnosticsLocked(packageName) { diag ->
            diag.copy(
                confirmedDetections = if (result.confidence == DetectionConfidence.CONFIRMED) {
                    diag.confirmedDetections + 1
                } else diag.confirmedDetections,
                estimatedDetections = if (result.confidence == DetectionConfidence.ESTIMATED) {
                    diag.estimatedDetections + 1
                } else diag.estimatedDetections,
                lastDetectionTimestampMs = wallNow,
                lastConfidence = result.confidence,
                lastFeedVisibility = result.feedVisibility
            )
        }

        val event = ReelEvent(
            eventId = UUID.randomUUID().toString(),
            packageName = packageName,
            timestampMs = wallNow,
            localDate = currentDate,
            sessionId = session.sessionId,
            confidence = result.confidence.name,
            sourceType = result.source.name
        )
        val sessionSnapshot = session.toEntity()

        sink?.let { s ->
            scope.launch {
                runCatching {
                    s.recordReelEvent(event)
                    s.upsertSession(sessionSnapshot)
                }.onFailure { Timber.w(it, "Failed to persist ReelEvent/ScrollingSession") }
            }
        }
    }

    private fun closeActiveSessionLocked(endWallMs: Long) {
        val session = activeSession ?: return
        activeSession = null
        if (session.videosDetected <= 0) return

        session.lastActivityWallMs = maxOf(session.lastActivityWallMs, endWallMs)
        val entity = session.toEntity()
        sink?.let { s ->
            scope.launch {
                runCatching { s.upsertSession(entity) }
                    .onFailure { Timber.w(it, "Failed to finalize ScrollingSession") }
            }
        }
    }

    private fun rollOverDateIfNeededLocked(today: LocalDate) {
        if (today == currentDate) return
        val previousDate = currentDate
        val previousTotal = perAppCounts.values.sum()
        val wasConnected = isServiceConnected
        closeActiveSessionLocked(wallClockMs())
        currentDate = today
        perAppCounts.clear()
        confirmedPerAppCounts.clear()
        shortVideoRuns.let { runs ->
            SupportedAppsRegistry.allPackageNames().forEach { runs.reset(it) }
        }
        if (wasConnected) {
            sink?.let { s ->
                scope.launch {
                    runCatching { s.recordDailyRolloverGoal(previousDate, previousTotal) }
                        .onFailure { Timber.w(it, "Failed to record rollover DailyGoal for $previousDate") }
                }
            }
        }
    }

    private fun updatePackageDiagnosticsLocked(
        packageName: String,
        transform: (PackageDiagnostics) -> PackageDiagnostics
    ) {
        val current = diagnosticsByPackage[packageName] ?: PackageDiagnostics(packageName)
        diagnosticsByPackage[packageName] = transform(current)
    }

    private fun ActiveSession.toEntity(): ScrollingSession = ScrollingSession(
        sessionId = sessionId,
        packageName = packageName,
        localDate = localDate,
        startTimestampMs = startWallMs,
        endTimestampMs = lastActivityWallMs,
        videosDetected = videosDetected,
        confirmedVideos = confirmedVideos,
        estimatedVideos = estimatedVideos,
        durationMs = (lastActivityWallMs - startWallMs).coerceAtLeast(0L),
        isFeedConfirmed = isFeedConfirmed
    )

    private fun publishState() {
        val countsCopy = perAppCounts.toMap()
        val confirmedCopy = confirmedPerAppCounts.toMap()
        val pkg = activePackage
        val visibility = pkg?.let { feedVisibilityByPackage[it] } ?: FeedVisibility.UNKNOWN
        val shortSurfaceActive = pkg != null &&
            SupportedAppsRegistry.isSupported(pkg) &&
            (visibility == FeedVisibility.IN_SHORT_FEED_CONFIRMED ||
                visibility == FeedVisibility.IN_SHORT_FEED_ESTIMATED)
        _state.value = DetectionState(
            localDate = currentDate,
            isTrackingPaused = isTrackingPaused,
            activePackage = pkg,
            activeFeedVisibility = visibility,
            isShortFormSurfaceActive = shortSurfaceActive,
            activeSessionId = activeSession?.sessionId,
            perAppCounts = countsCopy,
            combinedDailyCount = countsCopy.values.sum(),
            confirmedPerAppCounts = confirmedCopy,
            confirmedCombinedDailyCount = confirmedCopy.values.sum()
        )
    }

    private fun publishDiagnostics() {
        _diagnostics.value = DetectionDiagnostics(
            isServiceConnected = isServiceConnected,
            isTrackingPaused = isTrackingPaused,
            perPackage = diagnosticsByPackage.toMap()
        )
    }

    @Synchronized
    fun activeSessionDurationMs(): Long {
        val session = activeSession ?: return 0L
        return (nowMs() - session.startElapsedMs).coerceAtLeast(0L)
    }

    fun getStrategyLimitations(): Map<String, String> =
        SupportedAppsRegistry.allPackageNames()
            .mapNotNull { pkg -> resolveStrategy(pkg)?.let { pkg to it.limitationsNote } }
            .toMap()

    companion object {
        fun defaultStrategies(): List<FeedDetectionStrategy> = listOf(
            InstagramDetectionStrategy(),
            InstagramLiteDetectionStrategy(),
            YouTubeDetectionStrategy(),
            FacebookDetectionStrategy(),
            FacebookLiteDetectionStrategy(),
            SnapchatDetectionStrategy()
        )
    }
}
