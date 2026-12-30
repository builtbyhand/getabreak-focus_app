package com.getabreak.app.scrollintelligence.overlay

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.getabreak.app.ui.theme.GetabreakTheme

/**
 * Compact, draggable floating counter overlay for Scroll Intelligence.
 *
 * Shows a monochrome penguin mascot placeholder (to be replaced by the Rive mascot in Phase 4),
 * the active supported application's independent Reel count, optional target progress, and
 * (in expanded mode) the independent combined daily count.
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
        Surface(
            modifier = modifier
                .alpha(state.opacity.coerceIn(0.45f, 1.0f))
                .widthIn(min = 96.dp, max = 232.dp)
                .pointerInput(Unit) {
                    detectDragGestures(
                        onDragEnd = onDragEnd,
                        onDragCancel = onDragEnd
                    ) { change, dragAmount ->
                        change.consume()
                        onDragDelta(dragAmount.x, dragAmount.y)
                    }
                },
            shape = RoundedCornerShape(18.dp),
            color = colors.surfaceContainerHigh,
            tonalElevation = 4.dp,
            shadowElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .border(
                        width = 1.dp,
                        color = colors.outlineVariant.copy(alpha = 0.6f),
                        shape = RoundedCornerShape(18.dp)
                    )
                    .padding(horizontal = 10.dp, vertical = 8.dp)
            ) {
                // Compact header row (always visible)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.clickable(onClick = onToggleExpand)
                ) {
                    PenguinMascotPlaceholder(
                        isPaused = state.isTrackingPaused || !state.isServiceConnected
                    )

                    Column(modifier = Modifier.weight(1f, fill = false)) {
                        val primaryCountText = if (state.activeAppTarget != null && state.showDailyTargetProgress) {
                            "${state.activeAppCount} / ${state.activeAppTarget}"
                        } else {
                            "${state.activeAppCount}"
                        }
                        Text(
                            text = primaryCountText,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = state.activeAppName ?: "All apps",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Icon(
                        imageVector = if (state.isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = if (state.isExpanded) "Collapse" else "Expand",
                        tint = colors.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }

                // Expanded details: target progress + independent combined daily count + hide action
                AnimatedVisibility(
                    visible = state.isExpanded,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (state.showDailyTargetProgress && state.activeProgressFraction != null) {
                            LinearProgressIndicator(
                                progress = { state.activeProgressFraction!! },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(2.dp)),
                                color = colors.primary,
                                trackColor = colors.surfaceVariant
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Combined today",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.onSurfaceVariant
                                )
                                val combinedText = if (state.combinedDailyTarget != null && state.showDailyTargetProgress) {
                                    "${state.combinedDailyCount} / ${state.combinedDailyTarget}"
                                } else {
                                    "${state.combinedDailyCount}"
                                }
                                Text(
                                    text = combinedText,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = colors.onSurface
                                )
                            }

                            IconButton(
                                onClick = onHide,
                                modifier = Modifier.size(26.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Hide floating counter",
                                    tint = colors.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }

                        if (!state.isServiceConnected || state.isTrackingPaused) {
                            Text(
                                text = if (!state.isServiceConnected) "Service disconnected" else "Tracking paused",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Monochrome placeholder badge for the penguin mascot.
 * Will be replaced by the Rive-animated penguin in Phase 4.
 */
@Composable
private fun PenguinMascotPlaceholder(
    isPaused: Boolean,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(28.dp)
            .clip(CircleShape)
            .background(if (isPaused) colors.surfaceVariant else colors.primaryContainer)
            .border(1.dp, colors.outlineVariant, CircleShape)
    ) {
        // Minimalist geometric penguin head silhouette placeholder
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
