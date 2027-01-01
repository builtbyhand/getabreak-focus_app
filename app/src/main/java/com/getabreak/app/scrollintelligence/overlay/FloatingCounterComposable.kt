package com.getabreak.app.scrollintelligence.overlay

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
    modifier: Modifier = Modifier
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
                        .clickable(onClick = onToggleExpand)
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
            val expandSpec = if (skipMotion) {
                snap<androidx.compose.ui.unit.Dp>()
            } else {
                spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            }
            val pillWidth by animateDpAsState(
                targetValue = if (state.isExpanded) 168.dp else 64.dp,
                animationSpec = expandSpec,
                label = "floatingCounterPillWidth"
            )
            val pillHorizontalPadding by animateDpAsState(
                targetValue = if (state.isExpanded) 12.dp else 6.dp,
                animationSpec = expandSpec,
                label = "floatingCounterPillPadding"
            )

            Surface(
                modifier = Modifier
                    .width(pillWidth)
                    .clickable(onClick = onToggleExpand),
                shape = RoundedCornerShape(24.dp),
                color = colors.surfaceContainerHigh,
                tonalElevation = 4.dp,
                shadowElevation = 6.dp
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

                    AnimatedVisibility(
                        visible = state.isExpanded,
                        enter = if (skipMotion) {
                            EnterTransition.None
                        } else {
                            fadeIn(tween(durationMillis = 200, delayMillis = 40)) +
                                expandVertically(
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioNoBouncy,
                                        stiffness = Spring.StiffnessMediumLow
                                    ),
                                    expandFrom = Alignment.Top
                                )
                        },
                        exit = if (skipMotion) {
                            ExitTransition.None
                        } else {
                            fadeOut(tween(durationMillis = 130)) +
                                shrinkVertically(
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioNoBouncy,
                                        stiffness = Spring.StiffnessMedium
                                    ),
                                    shrinkTowards = Alignment.Top
                                )
                        }
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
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
            val width = placeables.maxOfOrNull { it.width } ?: 0
            val totalHeight = if (placeables.size == 2) {
                (placeables[0].height + placeables[1].height - overlapPx).coerceAtLeast(0)
            } else {
                placeables.sumOf { it.height }
            }
            layout(width, totalHeight) {
                if (placeables.size == 2) {
                    val circle = placeables[0]
                    val pill = placeables[1]
                    circle.placeRelative((width - circle.width) / 2, 0)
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
