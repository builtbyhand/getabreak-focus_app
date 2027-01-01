package com.getabreak.app.scrollintelligence.mascot

import android.provider.Settings
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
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
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.random.Random

fun moodBackdropColor(mood: PipMood): Color = when (mood) {
    PipMood.CALM -> Color(0xFFECE9FA)
    PipMood.HAPPY -> Color(0xFFDDF5E4)
    PipMood.EXCITED -> Color(0xFFFFF3CC)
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
    PipMood.CURIOUS -> Color(0xFF2563EB)
    PipMood.SLEEPY -> Color(0xFF6366F1)
    PipMood.NERVOUS -> Color(0xFFEA580C)
    PipMood.SAD -> Color(0xFF64748B)
    PipMood.ANGRY -> Color(0xFFDC2626)
    PipMood.SURPRISED -> Color(0xFFE11D48)
}

fun Modifier.pipMoodBackdrop(
    backdropColor: Color,
    accentColor: Color
): Modifier = drawBehind {
    val centerColor = lerp(Color.White, backdropColor, 0.35f)
    val edgeColor = backdropColor.copy(alpha = 0.72f)
    val radius = size.minDimension * 0.5f
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(centerColor, backdropColor, edgeColor),
            center = center,
            radius = radius.coerceAtLeast(1f)
        ),
        radius = radius
    )
    val ringStroke = 1.5.dp.toPx()
    drawCircle(
        color = accentColor.copy(alpha = 0.16f),
        radius = (radius - ringStroke * 0.5f).coerceAtLeast(1f),
        style = Stroke(width = ringStroke)
    )
}

private val PoseTransitionSpring = spring<Float>(
    dampingRatio = 0.68f,
    stiffness = Spring.StiffnessMedium
)

/**
 * Native Compose animated Pip the Penguin mascot.
 *
 * Smoothly interpolates all [PipPose] properties with springs, triggers a quick blink
 * mid-transition, runs idle breathing/blinking and mood-specific loops without per-frame
 * recomposition, and respects reduced-motion and lifecycle visibility.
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

    val colorSpec = if (skipAnimation) {
        snap<Color>()
    } else {
        tween<Color>(durationMillis = 360, easing = FastOutSlowInEasing)
    }
    val backdropColor by animateColorAsState(
        targetValue = moodBackdropColor(state.pipMood),
        animationSpec = colorSpec,
        label = "pipMoodBackdrop"
    )
    val faceTintColorState = animateColorAsState(
        targetValue = moodAccentColor(state.pipMood),
        animationSpec = colorSpec,
        label = "pipFaceTint"
    )

    // Spring-driven continuous pose transition (read inside Canvas draw lambda, zero recomposition)
    val targetPose = remember(state.pipMood) { PipPoses.forMood(state.pipMood) }
    var fromPose by remember { mutableStateOf(targetPose) }
    var currentTargetPose by remember { mutableStateOf(targetPose) }
    val transitionAnim = remember { Animatable(1f) }
    val blinkAnim = remember { Animatable(0.02f) }

    LaunchedEffect(targetPose, skipAnimation) {
        if (targetPose == currentTargetPose) {
            if (skipAnimation) transitionAnim.snapTo(1f)
            return@LaunchedEffect
        }
        fromPose = PipPose.lerp(fromPose, currentTargetPose, transitionAnim.value)
        currentTargetPose = targetPose
        if (skipAnimation) {
            transitionAnim.snapTo(1f)
        } else {
            transitionAnim.snapTo(0f)
            launch {
                delay(140L)
                blinkAnim.animateTo(1f, tween(durationMillis = 65, easing = FastOutSlowInEasing))
                blinkAnim.animateTo(0.02f, tween(durationMillis = 85, easing = FastOutSlowInEasing))
            }
            transitionAnim.animateTo(1f, PoseTransitionSpring)
        }
    }

    val animateLoops = !skipAnimation && isLifecycleActive
    val loopClockState: androidx.compose.runtime.State<Float>?
    val breathClockState: androidx.compose.runtime.State<Float>?
    val fastClockState: androidx.compose.runtime.State<Float>?

    if (animateLoops) {
        val infiniteTransition = rememberInfiniteTransition(label = "pipLoops")
        loopClockState = infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "pipEffectClock"
        )
        breathClockState = infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 3000, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "pipBreathClock"
        )
        fastClockState = infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 420, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "pipFastClock"
        )
    } else {
        loopClockState = null
        breathClockState = null
        fastClockState = null
    }

    // Natural blink loop (~0.2s blink every ~3s with slight randomness)
    LaunchedEffect(animateLoops) {
        if (!animateLoops) {
            blinkAnim.snapTo(0.02f)
            return@LaunchedEffect
        }
        while (isActive) {
            delay(Random.nextLong(2600L, 3600L))
            blinkAnim.animateTo(1f, tween(durationMillis = 80, easing = FastOutSlowInEasing))
            blinkAnim.animateTo(0.02f, tween(durationMillis = 110, easing = FastOutSlowInEasing))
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
                reactProgress.animateTo(1f, tween(durationMillis = 150, easing = FastOutSlowInEasing))
                reactProgress.animateTo(0f, spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium))
            } else {
                reactProgress.snapTo(0f)
            }
        }
    }

    val description = "Pip, ${state.pipMood.name.lowercase()}"

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .semantics { contentDescription = description }
            .size(size)
            .clip(CircleShape)
            .let {
                if (showMoodBackdrop) it.pipMoodBackdrop(backdropColor, faceTintColorState.value) else it
            }
    ) {
        PipCanvas(
            poseProvider = {
                val base = PipPose.lerp(fromPose, currentTargetPose, transitionAnim.value)
                if (!animateLoops) {
                    base
                } else {
                    val fastWave = sin((fastClockState?.value ?: 0f) * 2f * PI.toFloat())
                    val slowWave = sin((loopClockState?.value ?: 0f) * 2f * PI.toFloat())
                    when (state.pipMood) {
                        PipMood.ANGRY -> base.copy(
                            bodyRotationRad = base.bodyRotationRad + fastWave * 0.035f,
                            leftFootLiftY = if (fastWave > 0f) -10f * fastWave else 0f,
                            rightFootLiftY = if (fastWave < 0f) 10f * fastWave else 0f
                        )
                        PipMood.NERVOUS -> base.copy(
                            bodyRotationRad = base.bodyRotationRad + fastWave * 0.032f,
                            pupilOffsetX = slowWave * 0.35f
                        )
                        PipMood.EXCITED -> {
                            val hop = abs(fastWave)
                            base.copy(
                                bodyOffsetY = base.bodyOffsetY - hop * 16f,
                                bodyScaleX = base.bodyScaleX - hop * 0.04f,
                                bodyScaleY = base.bodyScaleY + hop * 0.05f,
                                leftFootLiftY = -hop * 14f,
                                rightFootLiftY = -hop * 14f,
                                scarfTailSwingRad = base.scarfTailSwingRad - hop * 0.28f
                            )
                        }
                        PipMood.HAPPY -> base.copy(
                            bodyRotationRad = base.bodyRotationRad + slowWave * 0.045f,
                            leftWingRotationRad = base.leftWingRotationRad + slowWave * 0.14f,
                            rightWingRotationRad = base.rightWingRotationRad - slowWave * 0.14f,
                            scarfTailSwingRad = base.scarfTailSwingRad + slowWave * 0.10f
                        )
                        PipMood.SAD -> base.copy(
                            headTiltRad = base.headTiltRad + slowWave * 0.035f
                        )
                        PipMood.SLEEPY -> base.copy(
                            headOffsetY = base.headOffsetY + slowWave * 4f,
                            headTiltRad = base.headTiltRad + slowWave * 0.04f
                        )
                        PipMood.CALM -> base.copy(
                            leftWingRotationRad = base.leftWingRotationRad + slowWave * 0.04f,
                            rightWingRotationRad = base.rightWingRotationRad - slowWave * 0.04f
                        )
                        else -> base
                    }
                }
            },
            faceTintProvider = { faceTintColorState.value },
            bodyYOffsetProvider = {
                if (!animateLoops) 0f else -6f * (breathClockState?.value ?: 0f)
            },
            bodyScaleXProvider = { 1f + 0.07f * reactProgress.value },
            bodyScaleYProvider = { 1f - 0.07f * reactProgress.value },
            blinkScaleYProvider = { blinkAnim.value },
            effectPhaseProvider = { if (!animateLoops) 0.25f else (loopClockState?.value ?: 0.25f) },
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
