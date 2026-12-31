package com.getabreak.app.scrollintelligence.overlay

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.getabreak.app.scrollintelligence.detection.DetectionCoordinator
import com.getabreak.app.scrollintelligence.mascot.PenguinMascotState
import com.getabreak.app.ui.screens.nav_host.NavViewModel
import com.getabreak.app.ui.widgets.SectionHeader
import com.getabreak.app.ui.widgets.SettingsGroup

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FloatingCounterSettingsScreen(
    navViewModel: NavViewModel = NavViewModel.navViewModel()
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val haptics = LocalHapticFeedback.current
    val config by FloatingCounterSettings.config.collectAsState()
    var hasPermission by remember {
        mutableStateOf(FloatingCounterController.hasOverlayPermission(context))
    }

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasPermission = FloatingCounterController.hasOverlayPermission(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Floating Counter") },
                navigationIcon = {
                    IconButton(onClick = { navViewModel.onBackPress() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues),
            contentPadding = PaddingValues(vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (!hasPermission) {
                item {
                    FloatingCounterPermissionCard(
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
            }

            item {
                SectionHeader(title = "Overlay")
                SettingsGroup {
                    ListItem(
                        headlineContent = { Text("Enable floating counter") },
                        supportingContent = {
                            Text("Appears automatically while watching Reels or Shorts, and hides ~2s after leaving")
                        },
                        trailingContent = {
                            Switch(
                                checked = config.isEnabled,
                                onCheckedChange = { enabled ->
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    FloatingCounterSettings.updateEnabled(enabled)
                                    val det = com.getabreak.app.system_integration.GetabreakAccessibilityService.instance
                                        ?.currentScrollDetectionState()
                                    FloatingCounterController.syncVisibility(
                                        context = context,
                                        activePackage = det?.activePackage,
                                        isShortFormSurfaceActive = det?.isShortFormSurfaceActive == true
                                    )
                                }
                            )
                        }
                    )

                    if (config.isEnabled) {
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                        ListItem(
                            headlineContent = { Text("Show counter") },
                            supportingContent = { Text("Turns off when you tap ✕ on the counter") },
                            trailingContent = {
                                Switch(
                                    checked = config.isVisible,
                                    onCheckedChange = { visible ->
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        FloatingCounterSettings.updateVisible(visible)
                                        val det = com.getabreak.app.system_integration.GetabreakAccessibilityService.instance
                                            ?.currentScrollDetectionState()
                                        FloatingCounterController.syncVisibility(
                                            context = context,
                                            activePackage = det?.activePackage,
                                            isShortFormSurfaceActive = det?.isShortFormSurfaceActive == true
                                        )
                                    }
                                )
                            }
                        )
                    }

                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                    ) {
                        Text(
                            text = "Counter Size",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = config.size == FloatingCounterSize.LARGE,
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    FloatingCounterSettings.updateSize(FloatingCounterSize.LARGE)
                                },
                                label = { Text("Large (Pip + Pill)") }
                            )
                            FilterChip(
                                selected = config.size == FloatingCounterSize.SMALL,
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    FloatingCounterSettings.updateSize(FloatingCounterSize.SMALL)
                                },
                                label = { Text("Small (Pill only)") }
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FloatingCounterOverlayContent(
                                state = FloatingCounterState(
                                    activePackage = "com.instagram.android",
                                    activeAppName = "Instagram",
                                    activeAppCount = 18,
                                    activeAppTarget = 50,
                                    combinedDailyCount = 32,
                                    combinedDailyTarget = 100,
                                    isExpanded = false,
                                    size = config.size,
                                    showDailyTargetProgress = config.showDailyTargetProgress,
                                    opacity = config.opacity,
                                    mascotState = PenguinMascotState()
                                ),
                                onToggleExpand = {},
                                onHide = {},
                                onDragDelta = { _, _ -> },
                                onDragEnd = {}
                            )
                        }
                    }

                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))

                    ListItem(
                        headlineContent = { Text("Show daily target progress") },
                        supportingContent = { Text("Display count / target instead of raw count") },
                        trailingContent = {
                            Switch(
                                checked = config.showDailyTargetProgress,
                                onCheckedChange = {
                                    FloatingCounterSettings.updateShowDailyTargetProgress(it)
                                }
                            )
                        }
                    )

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = "Overlay opacity (${(config.opacity * 100).toInt()}%)",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Slider(
                            value = config.opacity,
                            onValueChange = { FloatingCounterSettings.updateOpacity(it) },
                            valueRange = 0.45f..1.0f
                        )
                    }

                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))

                    ListItem(
                        headlineContent = { Text("Reset overlay position") },
                        supportingContent = { Text("Moves the counter back to top-centre below the status bar") },
                        trailingContent = {
                            OutlinedButton(
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    FloatingCounterSettings.resetPosition()
                                }
                            ) {
                                Icon(Icons.Outlined.RestartAlt, contentDescription = null)
                                Text("Reset", modifier = Modifier.padding(start = 6.dp))
                            }
                        }
                    )
                }
            }
        }
    }
}
