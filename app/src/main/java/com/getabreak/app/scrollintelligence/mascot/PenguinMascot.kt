package com.getabreak.app.scrollintelligence.mascot

import android.provider.Settings
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlin.random.Random

/**
 * Returns a calm, expressive backdrop color for Pip's current [PipMood],
 * smoothly animated across mood transitions.
 */
fun moodBackdropColor(mood: PipMood): Color = when (mood) {
    PipMood.CALM -> Color(0xFFE3F2F1)
    PipMood.HAPPY -> Color(0xFFDDF5E4)
    PipMood.EXCITED -> Color(0xFFFFF3CC)
    PipMood.LOVE -> Color(0xFFFCE4EC)
    PipMood.CURIOUS -> Color(0xFFE1F0FF)
    PipMood.SLEEPY -> Color(0xFFE8E6F5)
    PipMood.NERVOUS -> Color(0xFFFFEDD5)
    PipMood.SAD -> Color(0xFFE0E7EF)
    PipMood.ANGRY -> Color(0xFFFEE2E2)
    PipMood.SURPRISED -> Color(0xFFFFE8D6)
}

fun moodAccentColor(mood: PipMood): Color = when (mood) {
    PipMood.CALM -> Color(0xFF43B7B5)
    PipMood.HAPPY -> Color(0xFF2E9E5B)
    PipMood.EXCITED -> Color(0xFFD97706)
    PipMood.LOVE -> Color(0xFFDB2777)
    PipMood.CURIOUS -> Color(0xFF2563EB)
    PipMood.SLEEPY -> Color(0xFF6366F1)
    PipMood.NERVOUS -> Color(0xFFEA580C)
    PipMood.SAD -> Color(0xFF64748B)
    PipMood.ANGRY -> Color(0xFFDC2626)
    PipMood.SURPRISED -> Color(0xFFE11D48)
}

/**
 * Native Compose animated Pip the Penguin mascot.
 *
 * Smoothly interpolates all [PipPose] properties over 350ms across mood transitions,
 * drives idle breathing, natural blinking, mood-specific loops (Excited bounce, Nervous wobble),
 * and one-shot react bounces, and respects reduced-motion and lifecycle visibility.
 */
@Composable
fun PenguinMascot(
    state: PenguinMascotState,
    modifier: Modifier = Modifier,
    size: Dp = 28.dp,
    zoomFace: Boolean = false,
    showMoodBackdrop: Boolean = false
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val systemReducedMotion = remember(context) {
        runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            ) == 0f
        }.getOrDefault(false)
    }
    val skipAnimation = state.reducedMotion || systemReducedMotion

    var isLifecycleActive by remember(lifecycleOwner) {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED))
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, _ ->
            isLifecycleActive = lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val targetPose = remember(state.pipMood) { PipPoses.forMood(state.pipMood) }
    val floatSpec = if (skipAnimation) {
        snap<Float>()
    } else {
        tween<Float>(durationMillis = 350, easing = FastOutSlowInEasing)
    }
    val colorSpec = if (skipAnimation) {
        snap<Color>()
    } else {
        tween<Color>(durationMillis = 350, easing = FastOutSlowInEasing)
    }

    val backdropColor by animateColorAsState(
        targetValue = moodBackdropColor(state.pipMood),
        animationSpec = colorSpec,
        label = "pipMoodBackdrop"
    )
    val faceTintColor by animateColorAsState(
        targetValue = moodAccentColor(state.pipMood),
        animationSpec = colorSpec,
        label = "pipFaceTint"
    )

    val bodyRotationBase by animateFloatAsState(targetPose.bodyRotationRad, floatSpec, label = "bodyRot")
    val leftBrowOpacity by animateFloatAsState(targetPose.leftBrowOpacity, floatSpec, label = "lBrowOp")
    val leftBrowY by animateFloatAsState(targetPose.leftBrowY, floatSpec, label = "lBrowY")
    val leftBrowRotationRad by animateFloatAsState(targetPose.leftBrowRotationRad, floatSpec, label = "lBrowRot")
    val rightBrowOpacity by animateFloatAsState(targetPose.rightBrowOpacity, floatSpec, label = "rBrowOp")
    val rightBrowY by animateFloatAsState(targetPose.rightBrowY, floatSpec, label = "rBrowY")
    val rightBrowRotationRad by animateFloatAsState(targetPose.rightBrowRotationRad, floatSpec, label = "rBrowRot")
    val blushAlpha by animateFloatAsState(targetPose.blushAlpha, floatSpec, label = "blush")
    val beakScaleX by animateFloatAsState(targetPose.beakScaleX, floatSpec, label = "beakX")
    val beakScaleY by animateFloatAsState(targetPose.beakScaleY, floatSpec, label = "beakY")
    val leftEyeScaleX by animateFloatAsState(targetPose.leftEyeScaleX, floatSpec, label = "lEyeX")
    val leftEyeScaleY by animateFloatAsState(targetPose.leftEyeScaleY, floatSpec, label = "lEyeY")
    val rightEyeScaleX by animateFloatAsState(targetPose.rightEyeScaleX, floatSpec, label = "rEyeX")
    val rightEyeScaleY by animateFloatAsState(targetPose.rightEyeScaleY, floatSpec, label = "rEyeY")
    val eyelidScaleY by animateFloatAsState(targetPose.eyelidScaleY, floatSpec, label = "eyelidY")
    val rightWingRotationRad by animateFloatAsState(targetPose.rightWingRotationRad, floatSpec, label = "rWing")
    val leftWingRotationRad by animateFloatAsState(targetPose.leftWingRotationRad, floatSpec, label = "lWing")

    val animateLoops = !skipAnimation && isLifecycleActive
    val breathingOffsetY: Float
    val excitedOffsetY: Float
    val nervousWobbleRad: Float

    if (animateLoops) {
        val infiniteTransition = rememberInfiniteTransition(label = "pipLoops")
        val breathing by infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = -6f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1500, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "breathing"
        )
        breathingOffsetY = breathing

        excitedOffsetY = if (state.pipMood == PipMood.EXCITED) {
            val bounce by infiniteTransition.animateFloat(
                initialValue = 0f,
                targetValue = -16f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 365, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "excitedBounce"
            )
            bounce
        } else {
            0f
        }

        nervousWobbleRad = if (state.pipMood == PipMood.NERVOUS) {
            val wobble by infiniteTransition.animateFloat(
                initialValue = -0.03f,
                targetValue = 0.03f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 200, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "nervousWobble"
            )
            wobble
        } else {
            0f
        }
    } else {
        breathingOffsetY = 0f
        excitedOffsetY = 0f
        nervousWobbleRad = 0f
    }

    // Natural blink loop (~0.2s blink every ~3s with slight randomness)
    val blinkAnim = remember { Animatable(0.02f) }
    LaunchedEffect(animateLoops) {
        if (!animateLoops) {
            blinkAnim.snapTo(0.02f)
            return@LaunchedEffect
        }
        while (isActive) {
            delay(Random.nextLong(2600L, 3500L))
            blinkAnim.animateTo(1f, tween(durationMillis = 85, easing = FastOutSlowInEasing))
            blinkAnim.animateTo(0.02f, tween(durationMillis = 115, easing = FastOutSlowInEasing))
        }
    }

    // One-shot react squash-and-stretch bounce (~0.4s)
    val reactProgress = remember { Animatable(0f) }
    var lastReactNonce by remember { mutableLongStateOf(state.reactNonce) }
    LaunchedEffect(state.reactNonce, skipAnimation) {
        if (state.reactNonce > 0L && state.reactNonce != lastReactNonce) {
            lastReactNonce = state.reactNonce
            if (!skipAnimation) {
                reactProgress.snapTo(0f)
                reactProgress.animateTo(1f, tween(durationMillis = 160, easing = FastOutSlowInEasing))
                reactProgress.animateTo(0f, tween(durationMillis = 240, easing = FastOutSlowInEasing))
            } else {
                reactProgress.snapTo(0f)
            }
        }
    }

    val animatedPose = PipPose(
        bodyRotationRad = bodyRotationBase + nervousWobbleRad,
        leftBrowOpacity = leftBrowOpacity,
        leftBrowY = leftBrowY,
        leftBrowRotationRad = leftBrowRotationRad,
        rightBrowOpacity = rightBrowOpacity,
        rightBrowY = rightBrowY,
        rightBrowRotationRad = rightBrowRotationRad,
        blushAlpha = blushAlpha,
        beakScaleX = beakScaleX,
        beakScaleY = beakScaleY,
        leftEyeScaleX = leftEyeScaleX,
        leftEyeScaleY = leftEyeScaleY,
        rightEyeScaleX = rightEyeScaleX,
        rightEyeScaleY = rightEyeScaleY,
        eyelidScaleY = eyelidScaleY,
        rightWingRotationRad = rightWingRotationRad,
        leftWingRotationRad = leftWingRotationRad,
        deco = targetPose.deco
    )

    val reactT = reactProgress.value
    val bodyScaleX = 1f + 0.07f * reactT
    val bodyScaleY = 1f - 0.07f * reactT
    val description = "Pip, ${state.pipMood.name.lowercase()}"

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .semantics { contentDescription = description }
            .size(size)
            .clip(CircleShape)
            .let { if (showMoodBackdrop) it.background(backdropColor) else it }
    ) {
        PipCanvas(
            pose = animatedPose,
            faceTint = faceTintColor,
            bodyYOffset = breathingOffsetY + excitedOffsetY,
            bodyScaleX = bodyScaleX,
            bodyScaleY = bodyScaleY,
            blinkScaleY = blinkAnim.value,
            zoomFace = zoomFace,
            modifier = Modifier.fillMaxSize()
        )
    }
}

@Preview(name = "PenguinMascot Zoomed 2x & 3x", showBackground = true)
@Composable
private fun PenguinMascotZoomedPreview() {
    Row(
        modifier = Modifier.padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CompositionLocalProvider(LocalDensity provides Density(2f)) {
            PenguinMascot(
                state = PenguinMascotState(pipMood = PipMood.HAPPY),
                size = 62.dp,
                zoomFace = true,
                showMoodBackdrop = true
            )
        }
        CompositionLocalProvider(LocalDensity provides Density(3f)) {
            PenguinMascot(
                state = PenguinMascotState(pipMood = PipMood.CURIOUS),
                size = 62.dp,
                zoomFace = true,
                showMoodBackdrop = true
            )
        }
    }
}
