package com.getabreak.app.scrollintelligence.overlay

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.getabreak.app.scrollintelligence.mascot.PenguinRiveMascot
import com.getabreak.app.scrollintelligence.mascot.moodAccentColor
import com.getabreak.app.scrollintelligence.mascot.moodBackdropColor
import com.getabreak.app.ui.theme.GetabreakTheme

/**
 * Draggable floating counter overlay for Scroll Intelligence.
 *
 * - [FloatingCounterSize.LARGE]: Filled mood-tinted circle holding Pip (zoomed in on the face)
 *   with an overlapping outlined rounded pill counter beneath its bottom edge.
 * - [FloatingCounterSize.SMALL]: Compact outlined pill counter only.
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

        val primaryCountText = if (state.activeAppTarget != null && state.showDailyTargetProgress) {
            "${state.activeAppCount} / ${state.activeAppTarget}"
        } else {
            "${state.activeAppCount}"
        }

        Layout(
            modifier = modifier
                .alpha(state.opacity.coerceIn(0.45f, 1.0f))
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
                    PenguinRiveMascot(
                        state = state.mascotState,
                        size = 62.dp,
                        zoomFace = true,
                        showMoodBackdrop = true
                    )
                }
            }

            Surface(
                modifier = Modifier
                    .widthIn(min = 84.dp, max = 216.dp)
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
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (state.size == FloatingCounterSize.SMALL) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(moodAccent)
                            )
                        }
                        Text(
                            text = primaryCountText,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = colors.onSurface,
                            maxLines = 1
                        )
                        state.activeAppName?.let { appName ->
                            Text(
                                text = appName,
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    AnimatedVisibility(
                        visible = state.isExpanded,
                        enter = fadeIn(),
                        exit = fadeOut()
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
