package com.getabreak.app.scrollintelligence.blocking

import com.getabreak.app.feature_types.FeatureScheduleRule
import com.getabreak.app.feature_types.nextTransitionAfter
import com.getabreak.app.scrollintelligence.model.SupportedAppsRegistry
import java.time.LocalDateTime

/**
 * Pure, deterministic evaluator for Scroll Intelligence blocking decisions.
 *
 * Keeps package counters strictly independent (e.g. `com.instagram.android` vs
 * `com.instagram.lite`), respects emergency overrides, temporary blocks,
 * schedules, confirmed-vs-estimated detection policies, and multiple
 * simultaneous limits.
 */
object ScrollIntelligenceBlockingEvaluator {

    fun evaluatePackage(
        packageName: String,
        config: ScrollBlockingConfig,
        perAppCounts: Map<String, Int>,
        confirmedPerAppCounts: Map<String, Int>,
        now: LocalDateTime,
        trustedNowMs: Long
    ): ScrollBlockDecision {
        val nextSchedule = nextScheduleAfter(config, packageName, now)
        if (packageName !in config.blockedPackages) {
            return ScrollBlockDecision(nextScheduledAt = nextSchedule)
        }

        val overrideRemainingMs = (config.emergencyOverrideUntilTrustedMs - trustedNowMs)
            .coerceAtLeast(0L)
        if (overrideRemainingMs > 0L) {
            return ScrollBlockDecision(
                isBlocked = false,
                effectiveMode = config.modeFor(packageName),
                primaryReason = BlockReasonType.EMERGENCY_OVERRIDE_ACTIVE,
                isEmergencyOverrideActive = true,
                emergencyOverrideRemainingMs = overrideRemainingMs,
                nextScheduledAt = nextSchedule,
                summaryText = "Emergency override active"
            )
        }

        val pkgTempRemaining = ((config.temporaryBlocksUntilTrustedMs[packageName] ?: 0L) - trustedNowMs)
            .coerceAtLeast(0L)
        val combinedTempRemaining =
            ((config.temporaryBlocksUntilTrustedMs[ScrollBlockingConfig.COMBINED_TEMP_BLOCK_KEY] ?: 0L) - trustedNowMs)
                .coerceAtLeast(0L)
        val tempRemaining = maxOf(pkgTempRemaining, combinedTempRemaining)
        if (tempRemaining > 0L) {
            return ScrollBlockDecision(
                isBlocked = true,
                effectiveMode = ScrollBlockingMode.WHOLE_APP,
                primaryReason = BlockReasonType.TEMPORARY_BLOCK,
                temporaryBlockRemainingMs = tempRemaining,
                nextScheduledAt = nextSchedule,
                summaryText = "Temporary block active"
            )
        }

        val activeSchedule = activeScheduleFor(config, packageName, now)
        if (config.isBlockingEnabled && activeSchedule != null) {
            return ScrollBlockDecision(
                isBlocked = true,
                effectiveMode = config.modeFor(packageName),
                primaryReason = BlockReasonType.SCHEDULED_BLOCK,
                activeScheduleRule = activeSchedule,
                nextScheduledAt = nextSchedule,
                summaryText = "Scheduled blocking period active"
            )
        }

        if (!config.isBlockingEnabled) {
            return ScrollBlockDecision(nextScheduledAt = nextSchedule)
        }

        val countsForEnforcement = if (config.countEstimatedForBlocking) {
            perAppCounts
        } else {
            confirmedPerAppCounts
        }

        val pkgLimit = config.perAppLimits[packageName]
        val pkgCount = countsForEnforcement[packageName] ?: 0
        val pkgReached = pkgLimit != null && pkgLimit > 0 && pkgCount >= pkgLimit

        val combinedCount = countsForEnforcement.values.sum()
        val combinedReached = config.combinedLimitEnabled &&
            config.combinedDailyLimit > 0 &&
            combinedCount >= config.combinedDailyLimit

        if (!pkgReached && !combinedReached) {
            return ScrollBlockDecision(
                effectiveMode = config.modeFor(packageName),
                nextScheduledAt = nextSchedule
            )
        }

        val reachedPkgs = if (pkgReached) setOf(packageName) else emptySet()
        val reason = when {
            pkgReached && combinedReached -> BlockReasonType.MULTIPLE_LIMITS_REACHED
            pkgReached -> BlockReasonType.INDIVIDUAL_LIMIT_REACHED
            else -> BlockReasonType.COMBINED_LIMIT_REACHED
        }

        val label = SupportedAppsRegistry.findByPackage(packageName)?.displayName ?: packageName
        val summary = when (reason) {
            BlockReasonType.MULTIPLE_LIMITS_REACHED ->
                "$label limit ($pkgCount/$pkgLimit) and combined daily limit ($combinedCount/${config.combinedDailyLimit}) reached"
            BlockReasonType.INDIVIDUAL_LIMIT_REACHED ->
                "$label daily limit reached ($pkgCount/$pkgLimit)"
            BlockReasonType.COMBINED_LIMIT_REACHED ->
                "Combined daily limit reached ($combinedCount/${config.combinedDailyLimit})"
            else -> ""
        }

        return ScrollBlockDecision(
            isBlocked = true,
            effectiveMode = config.modeFor(packageName),
            primaryReason = reason,
            reachedPackages = reachedPkgs,
            combinedLimitReached = combinedReached,
            nextScheduledAt = nextSchedule,
            summaryText = summary
        )
    }

    /**
     * Evaluates overall blocking status across all supported packages for dashboard display
     * and Pip mascot state.
     */
    fun evaluateOverall(
        config: ScrollBlockingConfig,
        perAppCounts: Map<String, Int>,
        confirmedPerAppCounts: Map<String, Int>,
        now: LocalDateTime,
        trustedNowMs: Long
    ): ScrollBlockDecision {
        val nextSchedule = nextScheduleAfter(config, packageName = null, now = now)
        val overrideRemainingMs = (config.emergencyOverrideUntilTrustedMs - trustedNowMs)
            .coerceAtLeast(0L)
        if (overrideRemainingMs > 0L) {
            return ScrollBlockDecision(
                isBlocked = false,
                effectiveMode = config.defaultMode,
                primaryReason = BlockReasonType.EMERGENCY_OVERRIDE_ACTIVE,
                isEmergencyOverrideActive = true,
                emergencyOverrideRemainingMs = overrideRemainingMs,
                nextScheduledAt = nextSchedule,
                summaryText = "Emergency override active"
            )
        }

        val maxTempRemaining = config.temporaryBlocksUntilTrustedMs.values
            .maxOfOrNull { (it - trustedNowMs).coerceAtLeast(0L) } ?: 0L
        if (maxTempRemaining > 0L) {
            return ScrollBlockDecision(
                isBlocked = true,
                effectiveMode = ScrollBlockingMode.WHOLE_APP,
                primaryReason = BlockReasonType.TEMPORARY_BLOCK,
                temporaryBlockRemainingMs = maxTempRemaining,
                nextScheduledAt = nextSchedule,
                summaryText = "Temporary block active"
            )
        }

        val anyActiveSchedule = config.combinedSchedules.firstOrNull { it.isActive(now) }
            ?: config.perAppSchedules.values.flatten().firstOrNull { it.isActive(now) }
        if (config.isBlockingEnabled && anyActiveSchedule != null) {
            return ScrollBlockDecision(
                isBlocked = true,
                effectiveMode = config.defaultMode,
                primaryReason = BlockReasonType.SCHEDULED_BLOCK,
                activeScheduleRule = anyActiveSchedule,
                nextScheduledAt = nextSchedule,
                summaryText = "Scheduled blocking period active"
            )
        }

        if (!config.isBlockingEnabled) {
            return ScrollBlockDecision(
                effectiveMode = config.defaultMode,
                nextScheduledAt = nextSchedule
            )
        }

        val countsForEnforcement = if (config.countEstimatedForBlocking) {
            perAppCounts
        } else {
            confirmedPerAppCounts
        }

        val reachedPackages = config.blockedPackages.filterTo(mutableSetOf()) { pkg ->
            val limit = config.perAppLimits[pkg]
            limit != null && limit > 0 && (countsForEnforcement[pkg] ?: 0) >= limit
        }

        val combinedCount = countsForEnforcement.values.sum()
        val combinedReached = config.combinedLimitEnabled &&
            config.combinedDailyLimit > 0 &&
            combinedCount >= config.combinedDailyLimit

        if (reachedPackages.isEmpty() && !combinedReached) {
            return ScrollBlockDecision(
                effectiveMode = config.defaultMode,
                nextScheduledAt = nextSchedule
            )
        }

        val reason = when {
            reachedPackages.size > 1 || (reachedPackages.isNotEmpty() && combinedReached) ->
                BlockReasonType.MULTIPLE_LIMITS_REACHED
            reachedPackages.size == 1 ->
                BlockReasonType.INDIVIDUAL_LIMIT_REACHED
            else ->
                BlockReasonType.COMBINED_LIMIT_REACHED
        }

        val summary = when (reason) {
            BlockReasonType.MULTIPLE_LIMITS_REACHED -> {
                val names = reachedPackages.mapNotNull {
                    SupportedAppsRegistry.findByPackage(it)?.displayName ?: it
                }
                val parts = buildList {
                    if (names.isNotEmpty()) add("${names.joinToString(", ")} limit reached")
                    if (combinedReached) add("Combined limit ($combinedCount/${config.combinedDailyLimit}) reached")
                }
                parts.joinToString(" • ")
            }
            BlockReasonType.INDIVIDUAL_LIMIT_REACHED -> {
                val pkg = reachedPackages.first()
                val name = SupportedAppsRegistry.findByPackage(pkg)?.displayName ?: pkg
                val count = countsForEnforcement[pkg] ?: 0
                val limit = config.perAppLimits[pkg] ?: 0
                "$name limit reached ($count/$limit)"
            }
            BlockReasonType.COMBINED_LIMIT_REACHED ->
                "Combined daily limit reached ($combinedCount/${config.combinedDailyLimit})"
            else -> ""
        }

        return ScrollBlockDecision(
            isBlocked = true,
            effectiveMode = config.defaultMode,
            primaryReason = reason,
            reachedPackages = reachedPackages,
            combinedLimitReached = combinedReached,
            nextScheduledAt = nextSchedule,
            summaryText = summary
        )
    }

    fun activeScheduleFor(
        config: ScrollBlockingConfig,
        packageName: String,
        now: LocalDateTime
    ): FeatureScheduleRule? {
        config.combinedSchedules.firstOrNull { it.isActive(now) }?.let { return it }
        return config.perAppSchedules[packageName]?.firstOrNull { it.isActive(now) }
    }

    fun nextScheduleAfter(
        config: ScrollBlockingConfig,
        packageName: String?,
        now: LocalDateTime
    ): LocalDateTime? {
        val rules = if (packageName != null) {
            config.combinedSchedules + (config.perAppSchedules[packageName] ?: emptySet())
        } else {
            config.combinedSchedules + config.perAppSchedules.values.flatten()
        }
        return rules.nextTransitionAfter(now)
    }
}
