package com.getabreak.app.ui.screens.blocking

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import com.getabreak.app.ui.screens.scroll_intelligence.ScrollIntelligenceBlockingSection
import com.getabreak.app.ui.screens.scroll_intelligence.ScrollIntelligenceViewModel
import com.getabreak.app.ui.screens.scroll_intelligence.SupportedAppRowState
import com.getabreak.app.ui.widgets.NumberPickerDialog
import com.getabreak.app.ui.widgets.SectionHeader
import com.getabreak.app.ui.widgets.SettingsGroup
import dev.olshevski.navigation.reimagined.hilt.hiltViewModel

/**
 * Unified Limits tab: combines daily Reel targets, per-app limits & tracking/blocking toggles,
 * blocking modes, schedules, temporary blocks, strict mode, and emergency override.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BlockingScreen(
    viewModel: ScrollIntelligenceViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsState()
    val haptics = LocalHapticFeedback.current
    var showTargetPicker by remember { mutableStateOf(false) }
    var editingApp by remember { mutableStateOf<SupportedAppRowState?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Limits") },
                actions = {
                    IconButton(
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            viewModel.resetGoals()
                        }
                    ) {
                        Icon(Icons.Outlined.RestartAlt, contentDescription = "Reset limits")
                    }
                }
            )
        }
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues),
            contentPadding = PaddingValues(bottom = 28.dp, top = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                SectionHeader(title = "Daily Goal")
                SettingsGroup {
                    ListItem(
                        headlineContent = { Text("Combined daily Reel target") },
                        supportingContent = {
                            Text(
                                state.combinedDailyTarget?.let { "$it Reels/day across all tracked apps" }
                                    ?: "No combined target set"
                            )
                        },
                        trailingContent = {
                            IconButton(onClick = { showTargetPicker = true }) {
                                Icon(Icons.Outlined.Edit, contentDescription = "Edit daily target")
                            }
                        }
                    )
                }
            }

            item {
                SectionHeader(title = "Per-App Tracking & Limits")
                SettingsGroup {
                    state.appRows.forEachIndexed { idx, app ->
                        ListItem(
                            headlineContent = { Text(app.displayName) },
                            supportingContent = {
                                Text(
                                    "${app.shortFeedLabel} • Today: ${app.todayCount}" +
                                        (app.dailyLimit?.let { " / $it" } ?: " (no limit)")
                                )
                            },
                            trailingContent = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    TextButton(onClick = { editingApp = app }) {
                                        Text(app.dailyLimit?.toString() ?: "Limit")
                                    }
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Switch(
                                        checked = app.isTracked,
                                        onCheckedChange = { tracked ->
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            viewModel.setPackageTracked(app.packageName, tracked)
                                        }
                                    )
                                }
                            }
                        )
                        if (idx < state.appRows.lastIndex) {
                            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                        }
                    }
                }
            }

            item {
                ScrollIntelligenceBlockingSection(state = state, viewModel = viewModel)
            }
        }
    }

    if (showTargetPicker) {
        NumberPickerDialog(
            titleText = "Combined Daily Target",
            initialValue = (state.combinedDailyTarget ?: 100).coerceIn(5, 2000),
            range = (5..2000 step 5),
            label = { "$it Reels" },
            onValueSelected = { viewModel.updateCombinedDailyTarget(it) },
            onDismissRequest = { showTargetPicker = false }
        )
    }

    editingApp?.let { app ->
        NumberPickerDialog(
            titleText = "${app.displayName} Daily Limit",
            initialValue = (app.dailyLimit ?: 30).coerceIn(0, 2000),
            range = (0..2000 step 5),
            label = { if (it == 0) "No limit" else "$it Reels" },
            onValueSelected = { picked ->
                viewModel.updatePerAppLimit(app.packageName, picked.takeIf { it > 0 })
            },
            onDismissRequest = { editingApp = null }
        )
    }
}
