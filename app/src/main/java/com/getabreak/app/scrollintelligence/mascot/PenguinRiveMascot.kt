package com.getabreak.app.scrollintelligence.mascot

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import app.rive.runtime.kotlin.RiveAnimationView
import timber.log.Timber

/**
 * Reusable Rive-powered Penguin Mascot component.
 *
 * - Smoothly eases `moodProgress` (`0.0f..1.2f`) and respects Android reduced-motion settings.
 * - Drives [PenguinRiveContract.STATE_MACHINE_NAME] inputs when `res/raw/penguin_mascot.riv` is
 *   present and valid.
 * - Falls back cleanly to a minimal monochrome badge when the `.riv` asset is missing/invalid.
 */
@Composable
fun PenguinRiveMascot(
    state: PenguinMascotState,
    modifier: Modifier = Modifier,
    size: Dp = 28.dp
) {
    val context = LocalContext.current
    val smoothedMood by animateFloatAsState(
        targetValue = state.moodProgress.coerceIn(
            PenguinRiveContract.MIN_MOOD_PROGRESS,
            PenguinRiveContract.MAX_MOOD_PROGRESS
        ),
        animationSpec = if (state.reducedMotion) {
            snap()
        } else {
            tween(durationMillis = 650, easing = FastOutSlowInEasing)
        },
        label = "penguin_mood_progress"
    )

    val rawResId = remember(context) {
        if (RiveAssetLoader.isAssetAvailable(context)) {
            RiveAssetLoader.resolveRawResId(context)
        } else {
            0
        }
    }

    if (rawResId != 0) {
        val riveView = remember(context, rawResId) {
            runCatching {
                RiveAnimationView(context).apply {
                    setRiveResource(
                        resId = rawResId,
                        artboardName = PenguinRiveContract.ARTBOARD_NAME,
                        stateMachineName = PenguinRiveContract.STATE_MACHINE_NAME,
                        autoplay = !state.reducedMotion
                    )
                }
            }.onFailure {
                Timber.w(it, "Could not initialize RiveAnimationView for penguin mascot")
            }.getOrNull()
        }

        if (riveView != null) {
            DisposableEffect(riveView) {
                onDispose {
                    runCatching { riveView.stop() }
                }
            }

            AndroidView(
                factory = { riveView },
                update = { view ->
                    applyStateMachineInputs(
                        view = view,
                        state = state,
                        smoothedMoodProgress = smoothedMood
                    )
                },
                modifier = modifier.size(size)
            )
            return
        }
    }

    // Minimal monochrome fallback when penguin_mascot.riv is not yet bundled
    PenguinFallbackBadge(
        isPaused = state.trackingPaused || state.isPermissionDisabled,
        size = size,
        modifier = modifier
    )
}

private fun applyStateMachineInputs(
    view: RiveAnimationView,
    state: PenguinMascotState,
    smoothedMoodProgress: Float
) {
    val sm = PenguinRiveContract.STATE_MACHINE_NAME
    runCatching {
        if (state.reducedMotion) {
            view.pause()
        } else if (!view.isPlaying) {
            view.play(sm, isStateMachine = true)
        }
        view.setNumberState(sm, PenguinRiveContract.INPUT_MOOD_PROGRESS, smoothedMoodProgress)
        view.setBooleanState(sm, PenguinRiveContract.INPUT_IS_TAKING_BREAK, state.isTakingBreak)
        view.setBooleanState(sm, PenguinRiveContract.INPUT_IS_BLOCKED, state.isBlocked)
        view.setBooleanState(sm, PenguinRiveContract.INPUT_GOAL_COMPLETED, state.goalCompleted)
        view.setBooleanState(sm, PenguinRiveContract.INPUT_TRACKING_PAUSED, state.trackingPaused)
        view.setBooleanState(sm, PenguinRiveContract.INPUT_IS_NO_SCROLLING, state.isNoScrolling)
        view.setBooleanState(sm, PenguinRiveContract.INPUT_PERMISSION_DISABLED, state.isPermissionDisabled)
        view.setBooleanState(sm, PenguinRiveContract.INPUT_NEW_PERSONAL_BEST, state.newPersonalBest)
        view.setBooleanState(sm, PenguinRiveContract.INPUT_STREAK_ACHIEVED, state.streakAchieved)
    }.onFailure {
        Timber.w(it, "Failed to apply Rive state machine inputs")
    }
}

@Composable
private fun PenguinFallbackBadge(
    isPaused: Boolean,
    size: Dp,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(if (isPaused) colors.surfaceVariant else colors.primaryContainer)
            .border(1.dp, colors.outlineVariant, CircleShape)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Box(
                    modifier = Modifier
                        .size(3.dp)
                        .clip(CircleShape)
                        .background(colors.onPrimaryContainer)
                )
                Box(
                    modifier = Modifier
                        .size(3.dp)
                        .clip(CircleShape)
                        .background(colors.onPrimaryContainer)
                )
            }
            Spacer(modifier = Modifier.height(2.dp))
            Box(
                modifier = Modifier
                    .width(6.dp)
                    .height(3.dp)
                    .clip(RoundedCornerShape(1.dp))
                    .background(colors.onPrimaryContainer.copy(alpha = 0.8f))
            )
        }
    }
}
