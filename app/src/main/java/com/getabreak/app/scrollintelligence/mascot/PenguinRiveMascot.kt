package com.getabreak.app.scrollintelligence.mascot

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import app.rive.runtime.kotlin.RiveAnimationView
import app.rive.runtime.kotlin.core.Fit
import timber.log.Timber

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
 * Reusable Rive-powered Penguin Mascot component.
 *
 * - Creates [RiveAnimationView] inside `AndroidView(factory)` to prevent parent-attachment crashes.
 * - Retries with default artboard/state machine before falling back to a Compose-drawn Pip face.
 * - Smoothly animates mood backdrop tinting over 400ms.
 */
@Composable
fun PenguinRiveMascot(
    state: PenguinMascotState,
    modifier: Modifier = Modifier,
    size: Dp = 28.dp,
    zoomFace: Boolean = false,
    showMoodBackdrop: Boolean = false
) {
    val context = LocalContext.current
    val systemReducedMotion = remember(context) {
        runCatching {
            android.provider.Settings.Global.getFloat(
                context.contentResolver,
                android.provider.Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            ) == 0f
        }.getOrDefault(false)
    }
    val skipAnimation = state.reducedMotion || systemReducedMotion
    val colorSpec = if (skipAnimation) {
        snap<Color>()
    } else {
        tween(durationMillis = 400, easing = FastOutSlowInEasing)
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

    val rawResId = remember(context) {
        if (RiveAssetLoader.isAssetAvailable(context)) {
            RiveAssetLoader.resolveRawResId(context)
        } else {
            Timber.w("penguin_mascot.riv unavailable in res/raw")
            0
        }
    }

    var useFallback by remember(rawResId) { mutableStateOf(rawResId == 0) }
    var lastFiredReactNonce by remember { mutableLongStateOf(state.reactNonce) }

    val containerMod = modifier
        .size(size)
        .clip(CircleShape)
        .let { if (showMoodBackdrop) it.background(backdropColor) else it }

    Box(
        contentAlignment = Alignment.Center,
        modifier = containerMod
    ) {
        if (!useFallback && rawResId != 0) {
            val sizePx = with(LocalDensity.current) { size.toPx() }
            val riveModifier = if (zoomFace) {
                Modifier
                    .fillMaxSize()
                    .graphicsLayer(
                        scaleX = 1.65f,
                        scaleY = 1.65f,
                        translationY = sizePx * 0.35f
                    )
            } else {
                Modifier.fillMaxSize()
            }

            AndroidView(
                factory = { ctx ->
                    RiveAssetLoader.ensureRiveInitialized(ctx)
                    RiveAnimationView(ctx).apply {
                        val loadedNamed = runCatching {
                            setRiveResource(
                                resId = rawResId,
                                artboardName = PenguinRiveContract.ARTBOARD_NAME,
                                stateMachineName = PenguinRiveContract.STATE_MACHINE_NAME,
                                fit = Fit.CONTAIN,
                                autoplay = !state.reducedMotion
                            )
                        }.onFailure {
                            Timber.w(
                                it,
                                "Failed loading Rive artboard='%s' sm='%s'; retrying default",
                                PenguinRiveContract.ARTBOARD_NAME,
                                PenguinRiveContract.STATE_MACHINE_NAME
                            )
                        }.isSuccess

                        if (!loadedNamed) {
                            val loadedDefault = runCatching {
                                setRiveResource(
                                    resId = rawResId,
                                    fit = Fit.CONTAIN,
                                    autoplay = !state.reducedMotion
                                )
                            }.onFailure {
                                Timber.e(it, "Failed loading default Rive resource for Pip")
                            }.isSuccess
                            if (!loadedDefault) {
                                useFallback = true
                            }
                        }
                    }
                },
                update = { view ->
                    if (skipAnimation) {
                        runCatching { view.pause() }
                    }
                    val shouldFireReact = state.reactNonce > 0L && state.reactNonce != lastFiredReactNonce
                    if (shouldFireReact) {
                        lastFiredReactNonce = state.reactNonce
                    }
                    applyStateMachineInputs(
                        view = view,
                        state = state,
                        fireReact = shouldFireReact
                    )
                },
                onRelease = { view ->
                    runCatching { view.stop() }
                },
                modifier = riveModifier
            )
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = this.size.width
                val h = this.size.height
                val ovalW = if (zoomFace) w * 0.64f else w * 0.44f
                val ovalH = if (zoomFace) h * 0.52f else h * 0.34f
                val topY = if (zoomFace) (h - ovalH) * 0.46f else h * 0.19f
                drawOval(
                    color = faceTintColor.copy(alpha = 0.14f),
                    topLeft = Offset((w - ovalW) / 2f, topY),
                    size = Size(ovalW, ovalH)
                )
            }
        } else {
            PenguinFaceFallback(
                mood = state.pipMood,
                backdropColor = backdropColor,
                faceTintColor = faceTintColor,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

private fun applyStateMachineInputs(
    view: RiveAnimationView,
    state: PenguinMascotState,
    fireReact: Boolean
) {
    val sm = PenguinRiveContract.STATE_MACHINE_NAME
    runCatching {
        if (state.reducedMotion) {
            view.pause()
        } else if (!view.isPlaying) {
            view.play(sm, isStateMachine = true)
        }
        view.setNumberState(sm, PenguinRiveContract.INPUT_MOOD, state.pipMood.id.toFloat())
        if (fireReact && !state.reducedMotion) {
            view.fireState(sm, PenguinRiveContract.INPUT_REACT)
        }
    }.onFailure {
        Timber.w(it, "Failed to apply Rive state machine inputs for mood=%s", state.pipMood)
    }
}

/**
 * Expressive Compose-drawn fallback of Pip's face supporting all 10 [PipMood]s.
 */
@Composable
private fun PenguinFaceFallback(
    mood: PipMood,
    backdropColor: Color,
    faceTintColor: Color = moodAccentColor(mood),
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cx = w / 2f
        val cy = h / 2f

        // Mood backdrop circle
        drawCircle(color = backdropColor)

        // Black penguin head silhouette
        drawCircle(
            color = Color(0xFF141418),
            radius = w * 0.42f,
            center = Offset(cx, cy + h * 0.04f)
        )

        // Mood-tinted face patch
        drawOval(
            color = lerp(Color.White, faceTintColor, 0.16f),
            topLeft = Offset(cx - w * 0.28f, cy - h * 0.20f),
            size = Size(w * 0.56f, h * 0.46f)
        )

        // Teal scarf collar at bottom
        drawRoundRect(
            color = Color(0xFF51C8C4),
            topLeft = Offset(cx - w * 0.30f, cy + h * 0.26f),
            size = Size(w * 0.60f, h * 0.14f),
            cornerRadius = CornerRadius(w * 0.07f, w * 0.07f)
        )

        val leftEye = Offset(cx - w * 0.12f, cy - h * 0.04f)
        val rightEye = Offset(cx + w * 0.12f, cy - h * 0.04f)
        val eyeColor = Color(0xFF111115)

        // Eyes & eyebrows per mood
        when (mood) {
            PipMood.SLEEPY -> {
                drawLine(eyeColor, Offset(leftEye.x - w * 0.05f, leftEye.y), Offset(leftEye.x + w * 0.05f, leftEye.y), strokeWidth = w * 0.04f, cap = StrokeCap.Round)
                drawLine(eyeColor, Offset(rightEye.x - w * 0.05f, rightEye.y), Offset(rightEye.x + w * 0.05f, rightEye.y), strokeWidth = w * 0.04f, cap = StrokeCap.Round)
            }
            PipMood.LOVE -> {
                drawCircle(Color(0xFFDB2777), radius = w * 0.055f, center = leftEye)
                drawCircle(Color(0xFFDB2777), radius = w * 0.055f, center = rightEye)
            }
            else -> {
                val eyeRadius = if (mood == PipMood.SURPRISED || mood == PipMood.EXCITED) w * 0.058f else w * 0.045f
                drawCircle(eyeColor, radius = eyeRadius, center = leftEye)
                drawCircle(eyeColor, radius = eyeRadius, center = rightEye)
            }
        }

        // Eyebrows
        val browY = cy - h * 0.13f
        when (mood) {
            PipMood.ANGRY -> {
                drawLine(eyeColor, Offset(leftEye.x - w * 0.06f, browY - h * 0.02f), Offset(leftEye.x + w * 0.05f, browY + h * 0.03f), strokeWidth = w * 0.035f, cap = StrokeCap.Round)
                drawLine(eyeColor, Offset(rightEye.x - w * 0.05f, browY + h * 0.03f), Offset(rightEye.x + w * 0.06f, browY - h * 0.02f), strokeWidth = w * 0.035f, cap = StrokeCap.Round)
            }
            PipMood.SAD, PipMood.NERVOUS -> {
                drawLine(eyeColor, Offset(leftEye.x - w * 0.06f, browY + h * 0.03f), Offset(leftEye.x + w * 0.05f, browY - h * 0.01f), strokeWidth = w * 0.035f, cap = StrokeCap.Round)
                drawLine(eyeColor, Offset(rightEye.x - w * 0.05f, browY - h * 0.01f), Offset(rightEye.x + w * 0.06f, browY + h * 0.03f), strokeWidth = w * 0.035f, cap = StrokeCap.Round)
            }
            PipMood.CURIOUS -> {
                drawLine(eyeColor, Offset(leftEye.x - w * 0.05f, browY - h * 0.03f), Offset(leftEye.x + w * 0.05f, browY - h * 0.03f), strokeWidth = w * 0.035f, cap = StrokeCap.Round)
                drawLine(eyeColor, Offset(rightEye.x - w * 0.05f, browY + h * 0.01f), Offset(rightEye.x + w * 0.05f, browY + h * 0.01f), strokeWidth = w * 0.035f, cap = StrokeCap.Round)
            }
            else -> Unit
        }

        // Orange beak
        drawOval(
            color = Color(0xFFF18A56),
            topLeft = Offset(cx - w * 0.08f, cy + h * 0.04f),
            size = Size(w * 0.16f, if (mood == PipMood.SURPRISED || mood == PipMood.EXCITED) h * 0.13f else h * 0.09f)
        )

        // Subtle outer ring
        drawCircle(
            color = Color(0x22000000),
            style = Stroke(width = w * 0.02f)
        )
    }
}

@Preview(name = "Pip Zoomed 2x")
@Composable
private fun PenguinMascotZoomed2xPreview() {
    androidx.compose.runtime.CompositionLocalProvider(LocalDensity provides Density(2f)) {
        PenguinFaceFallback(
            mood = PipMood.CALM,
            backdropColor = moodBackdropColor(PipMood.CALM),
            modifier = Modifier.size(60.dp)
        )
    }
}

@Preview(name = "Pip Zoomed 3x")
@Composable
private fun PenguinMascotZoomed3xPreview() {
    androidx.compose.runtime.CompositionLocalProvider(LocalDensity provides Density(3f)) {
        PenguinFaceFallback(
            mood = PipMood.HAPPY,
            backdropColor = moodBackdropColor(PipMood.HAPPY),
            modifier = Modifier.size(60.dp)
        )
    }
}
