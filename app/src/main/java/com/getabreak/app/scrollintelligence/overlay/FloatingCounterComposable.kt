package com.getabreak.app.scrollintelligence.overlay

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDp
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt
import com.getabreak.app.scrollintelligence.mascot.PenguinMascot
import com.getabreak.app.scrollintelligence.mascot.PenguinMascotState
import com.getabreak.app.scrollintelligence.mascot.PipMood
import com.getabreak.app.scrollintelligence.mascot.moodAccentColor
import com.getabreak.app.scrollintelligence.mascot.moodBackdropColor
import com.getabreak.app.ui.theme.GetabreakTheme

internal fun formatFloatingCounterCount(count: Int): String {
    val safe = count.coerceAtLeast(0)
    return when {
        safe < 1000 -> safe.toString()
        safe < 10_000 -> {
            val thousands = safe / 1000
            val tenths = (safe % 1000) / 100
            if (tenths == 0) "${thousands}k" else "$thousands.${tenths}k"
        }
        else -> "${safe / 1000}k"
    }
}

internal fun floatingCounterFontSize(formattedCount: String): TextUnit = when {
    formattedCount.length <= 2 -> 14.sp
    formattedCount.length == 3 -> 12.5.sp
    else -> 11.sp
}

internal fun buildFloatingCounterContentDescription(state: FloatingCounterState): String {
    val targetPart = state.activeAppTarget?.let { " of $it" } ?: ""
    val appPart = state.activeAppName?.let { " on $it" } ?: ""
    return "${state.activeAppCount}$targetPart Reels$appPart"
}

internal data class FloatingCounterWindowBounds(
    val x: Int,
    val widthPx: Int,
    val heightPx: Int,
    val contentOffsetXPx: Int
)

internal object FloatingCounterWindowMath {
    const val COLLAPSED_WIDTH_DP = 66
    const val WINDOW_WIDTH_DP = 176
    const val WINDOW_HEIGHT_LARGE_DP = 140
    const val WINDOW_HEIGHT_SMALL_DP = 96
    const val EXPAND_DURATION_MS = 280

    fun windowWidthDp(): Int = WINDOW_WIDTH_DP

    fun windowHeightDp(size: FloatingCounterSize): Int = when (size) {
        FloatingCounterSize.LARGE -> WINDOW_HEIGHT_LARGE_DP
        FloatingCounterSize.SMALL -> WINDOW_HEIGHT_SMALL_DP
    }

    fun computeWindowBounds(
        anchorCenterX: Int,
        screenWidthPx: Int,
        windowWidthPx: Int,
        windowHeightPx: Int
    ): FloatingCounterWindowBounds {
        val maxX = (screenWidthPx - windowWidthPx).coerceAtLeast(0)
        val idealX = anchorCenterX - windowWidthPx / 2
        val clampedX = idealX.coerceIn(0, maxX)
        return FloatingCounterWindowBounds(
            x = clampedX,
            widthPx = windowWidthPx,
            heightPx = windowHeightPx,
            contentOffsetXPx = idealX - clampedX
        )
    }
}

/**
 * Draggable floating counter overlay for Scroll Intelligence.
 *
 * - [FloatingCounterSize.LARGE]: Filled mood-tinted circle holding Pip (zoomed in on the face)
 *   with an overlapping number-only pill no wider than the circle beneath its bottom edge.
 * - [FloatingCounterSize.SMALL]: Compact number-only pill.
 */
@Composable
fun FloatingCounterOverlayContent(
    state: FloatingCounterState,
    onToggleExpand: () -> Unit,
    onHide: () -> Unit,
    onDragDelta: (dx: Float, dy: Float) -> Unit,
    onDragEnd: () -> Unit,
    modifier: Modifier = Modifier,
    contentOffsetXPx: Int = 0
) {
    GetabreakTheme {
        val colors = MaterialTheme.colorScheme
        val moodAccent by animateColorAsState(
            targetValue = moodAccentColor(state.mascotState.pipMood),
            animationSpec = tween(durationMillis = 400, easing = FastOutSlowInEasing),
            label = "floatingCounterMoodAccent"
        )
        val moodBackdrop by animateColorAsState(
            targetValue = moodBackdropColor(state.mascotState.pipMood),
            animationSpec = tween(durationMillis = 400, easing = FastOutSlowInEasing),
            label = "floatingCounterMoodBackdrop"
        )

        val primaryCountText = formatFloatingCounterCount(state.activeAppCount)
        val countFontSize = floatingCounterFontSize(primaryCountText)
        val accessibilityText = buildFloatingCounterContentDescription(state)

        Layout(
            modifier = modifier
                .alpha(state.opacity.coerceIn(0.45f, 1.0f))
                .semantics(mergeDescendants = true) {
                    contentDescription = accessibilityText
                }
                .pointerInput(Unit) {
                    detectDragGestures(
                        onDragEnd = onDragEnd,
                        onDragCancel = onDragEnd
                    ) { change, dragAmount ->
                        change.consume()
                        onDragDelta(dragAmount.x, dragAmount.y)
                    }
                },
            content = {
            if (state.size == FloatingCounterSize.LARGE) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(66.dp)
                        .clip(CircleShape)
                        .background(moodBackdrop)
                        .border(2.dp, moodAccent, CircleShape)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onToggleExpand
                        )
                ) {
                    PenguinMascot(
                        state = state.mascotState,
                        size = 62.dp,
                        zoomFace = true,
                        showMoodBackdrop = true
                    )
                }
            }

            val skipMotion = state.mascotState.reducedMotion
            val expandTransition = updateTransition(
                targetState = state.isExpanded,
                label = "floatingCounterExpand"
            )
            val dpSpec = if (skipMotion) {
                snap<androidx.compose.ui.unit.Dp>()
            } else {
                tween(
                    durationMillis = FloatingCounterWindowMath.EXPAND_DURATION_MS,
                    easing = FastOutSlowInEasing
                )
            }
            val floatSpec = if (skipMotion) {
                snap<Float>()
            } else {
                tween(
                    durationMillis = FloatingCounterWindowMath.EXPAND_DURATION_MS,
                    easing = FastOutSlowInEasing
                )
            }
            val pillWidth by expandTransition.animateDp(
                transitionSpec = { dpSpec },
                label = "floatingCounterPillWidth"
            ) { expanded ->
                if (expanded) 168.dp else 64.dp
            }
            val pillHorizontalPadding by expandTransition.animateDp(
                transitionSpec = { dpSpec },
                label = "floatingCounterPillPadding"
            ) { expanded ->
                if (expanded) 12.dp else 6.dp
            }
            val detailsProgress by expandTransition.animateFloat(
                transitionSpec = { floatSpec },
                label = "floatingCounterDetailsProgress"
            ) { expanded ->
                if (expanded) 1f else 0f
            }

            Surface(
                modifier = Modifier
                    .width(pillWidth)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onToggleExpand
                    ),
                shape = RoundedCornerShape(24.dp),
                color = colors.surfaceContainerHigh,
                tonalElevation = 4.dp,
                shadowElevation = 0.dp
            ) {
                Column(
                    modifier = Modifier
                        .border(
                            width = 1.5.dp,
                            color = moodAccent.copy(alpha = 0.75f),
                            shape = RoundedCornerShape(24.dp)
                        )
                        .padding(
                            horizontal = pillHorizontalPadding,
                            vertical = 6.dp
                        ),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        if (state.size == FloatingCounterSize.SMALL) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(moodAccent)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                        }
                        Text(
                            text = primaryCountText,
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontSize = countFontSize,
                                fontFeatureSettings = "tnum"
                            ),
                            fontWeight = FontWeight.Bold,
                            color = colors.onSurface,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Clip
                        )
                    }

                    if (detailsProgress > 0.01f) {
                        val detailsAlpha = ((detailsProgress - 0.15f) / 0.85f).coerceIn(0f, 1f)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clipToBounds()
                                .layout { measurable, constraints ->
                                    val placeable = measurable.measure(constraints)
                                    val revealedHeight = (placeable.height * detailsProgress).roundToInt()
                                    layout(placeable.width, revealedHeight) {
                                        placeable.placeRelative(0, 0)
                                    }
                                }
                                .alpha(detailsAlpha)
                                .padding(top = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (state.showDailyTargetProgress && state.activeProgressFraction != null) {
                                LinearProgressIndicator(
                                    progress = { state.activeProgressFraction!! },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(4.dp)
                                        .clip(RoundedCornerShape(2.dp)),
                                    color = moodAccent,
                                    trackColor = colors.surfaceVariant
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                val combinedText = if (state.combinedDailyTarget != null && state.showDailyTargetProgress) {
                                    "Total: ${state.combinedDailyCount} / ${state.combinedDailyTarget}"
                                } else {
                                    "Total: ${state.combinedDailyCount}"
                                }
                                Text(
                                    text = combinedText,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Medium,
                                    color = colors.onSurfaceVariant
                                )
                                IconButton(
                                    onClick = onHide,
                                    modifier = Modifier.size(22.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Hide floating counter",
                                        tint = colors.onSurfaceVariant,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
            }
        ) { measurables, constraints ->
            val overlapPx = if (state.size == FloatingCounterSize.LARGE) 12.dp.roundToPx() else 0
            val placeables = measurables.map { it.measure(constraints.copy(minWidth = 0, minHeight = 0)) }
            val contentWidth = placeables.maxOfOrNull { it.width } ?: 0
            val width = if (constraints.hasBoundedWidth) {
                constraints.maxWidth.coerceAtLeast(contentWidth)
            } else {
                contentWidth
            }
            val totalHeight = if (placeables.size == 2) {
                (placeables[0].height + placeables[1].height - overlapPx).coerceAtLeast(0)
            } else {
                placeables.sumOf { it.height }
            }
            layout(width, totalHeight) {
                if (placeables.size == 2) {
                    val circle = placeables[0]
                    val pill = placeables[1]
                    val circleX = ((width - circle.width) / 2 + contentOffsetXPx)
                        .coerceIn(0, (width - circle.width).coerceAtLeast(0))
                    circle.placeRelative(circleX, 0)
                    pill.placeRelative((width - pill.width) / 2, (circle.height - overlapPx).coerceAtLeast(0))
                } else if (placeables.size == 1) {
                    val pill = placeables[0]
                    pill.placeRelative((width - pill.width) / 2, 0)
                }
            }
        }
    }
}

@Preview(name = "Floating Counter Large, Small & Digit Fits", showBackground = true, widthDp = 460)
@Composable
private fun FloatingCounterPreview() {
    Column(
        modifier = Modifier.padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top
        ) {
            listOf(0, 8, 99, 100, 999, 1234).forEach { count ->
                FloatingCounterOverlayContent(
                    state = FloatingCounterState(
                        activePackage = "com.instagram.android",
                        activeAppName = "Instagram",
                        activeAppCount = count,
                        activeAppTarget = 300,
                        size = FloatingCounterSize.LARGE,
                        mascotState = PenguinMascotState(
                            pipMood = if (count >= 300) PipMood.ANGRY else PipMood.CALM
                        )
                    ),
                    onToggleExpand = {},
                    onHide = {},
                    onDragDelta = { _, _ -> },
                    onDragEnd = {}
                )
            }
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            listOf(0, 8, 99, 100, 999, 1234).forEach { count ->
                FloatingCounterOverlayContent(
                    state = FloatingCounterState(
                        activePackage = "com.instagram.android",
                        activeAppName = "Instagram",
                        activeAppCount = count,
                        activeAppTarget = 300,
                        size = FloatingCounterSize.SMALL,
                        mascotState = PenguinMascotState(
                            pipMood = if (count >= 300) PipMood.ANGRY else PipMood.HAPPY
                        )
                    ),
                    onToggleExpand = {},
                    onHide = {},
                    onDragDelta = { _, _ -> },
                    onDragEnd = {}
                )
            }
        }
        FloatingCounterOverlayContent(
            state = FloatingCounterState(
                activePackage = "com.instagram.android",
                activeAppName = "Instagram",
                activeAppCount = 8,
                activeAppTarget = 300,
                combinedDailyCount = 42,
                combinedDailyTarget = 300,
                isExpanded = true,
                size = FloatingCounterSize.LARGE,
                mascotState = PenguinMascotState(pipMood = PipMood.CALM)
            ),
            onToggleExpand = {},
            onHide = {},
            onDragDelta = { _, _ -> },
            onDragEnd = {}
        )
    }
}
