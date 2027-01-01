package com.getabreak.app.ui.screens.scroll_intelligence

import android.text.format.DateUtils
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccessibilityNew
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.getabreak.app.data.ScrollingSession
import com.getabreak.app.scrollintelligence.mascot.PenguinMascot
import com.getabreak.app.scrollintelligence.ScrollIntelligenceSettings
import com.getabreak.app.scrollintelligence.model.CustomAppPreset
import com.getabreak.app.scrollintelligence.model.SupportedAppsRegistry
import com.getabreak.app.scrollintelligence.overlay.FloatingCounterPermissionCard
import com.getabreak.app.ui.widgets.SectionHeader
import com.getabreak.app.ui.widgets.SettingsGroup
import com.getabreak.app.util.NavigationUtil
import dev.olshevski.navigation.reimagined.hilt.hiltViewModel
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScrollIntelligenceScreen(
    viewModel: ScrollIntelligenceViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsState()
    val context = LocalContext.current

    var showEditCombinedTarget by remember { mutableStateOf(false) }
    var editingAppLimit by remember { mutableStateOf<SupportedAppRowState?>(null) }
    var showResetConfirm by remember { mutableStateOf(false) }
    var showDiagnostics by remember { mutableStateOf(false) }
    var showAddCustomPackage by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Scroll Intelligence") },
                actions = {
                    IconButton(onClick = { showResetConfirm = true }) {
                        Icon(
                            imageVector = Icons.Outlined.RestartAlt,
                            contentDescription = "Reset goals"
                        )
                    }
                }
            )
        }
    ) { paddingValues ->
        if (state.isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
            return@Scaffold
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues),
            contentPadding = PaddingValues(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // 1. Daily Overview + Penguin Mascot
            item {
                DailyOverviewSection(
                    state = state,
                    onEditTarget = { showEditCombinedTarget = true }
                )
            }

            // Missing overlay permission explanation if floating counter is enabled
            if (state.floatingCounterConfig.isEnabled && !state.hasOverlayPermission) {
                item {
                    Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                        FloatingCounterPermissionCard()
                    }
                }
            }

            // 2. Supported Applications (independent per package ID)
            item {
                SectionHeader(title = "Supported Applications")
                SettingsGroup {
                    state.appRows.forEach { app ->
                        SupportedAppRow(
                            app = app,
                            onToggleTracked = { tracked ->
                                viewModel.setPackageTracked(app.packageName, tracked)
                            },
                            onEditLimit = { editingAppLimit = app },
                            onRemoveCustom = if (app.isCustom) {
                                { viewModel.removeCustomPackage(app.packageName) }
                            } else {
                                null
                            }
                        )
                    }
                    ListItem(
                        modifier = Modifier.clickable { showAddCustomPackage = true },
                        headlineContent = { Text("Add custom package") },
                        supportingContent = { Text("Track Morphe YouTube, ReVanced, or any custom app package") },
                        leadingContent = {
                            Icon(Icons.Outlined.Add, contentDescription = null)
                        }
                    )
                }
            }

            // 3. Statistics (Daily / Weekly / Monthly)
            item {
                SectionHeader(title = "Statistics")
                PeriodSelectorRow(
                    selected = state.selectedPeriod,
                    onSelect = { viewModel.selectPeriod(it) }
                )
                StatisticsSection(state = state)
            }

            // 4. Insights & Sessions
            item {
                SectionHeader(title = "Sessions & Insights")
                SessionsAndInsightsSection(state = state)
            }

            // 5. Detection Settings & Floating Counter
            item {
                SectionHeader(title = "Detection & Floating Counter")
                SettingsGroup {
                    ListItem(
                        headlineContent = { Text("Accessibility tracking") },
                        supportingContent = {
                            Text(
                                if (state.isServiceConnected) {
                                    "Connected — detects short-form video feeds locally on device"
                                } else {
                                    "Disconnected — enable GetaBreak Accessibility Service to detect Reels"
                                }
                            )
                        },
                        leadingContent = {
                            Icon(Icons.Outlined.AccessibilityNew, contentDescription = null)
                        },
                        trailingContent = {
                            if (!state.isServiceConnected) {
                                OutlinedButton(
                                    onClick = { NavigationUtil.openAccessibilitySettings(context) }
                                ) {
                                    Text("Enable")
                                }
                            }
                        }
                    )
                    ListItem(
                        headlineContent = { Text("Pause Reel tracking") },
                        supportingContent = {
                            Text("Pauses Scroll Intelligence without changing app blocking")
                        },
                        trailingContent = {
                            Switch(
                                checked = state.isTrackingPaused,
                                onCheckedChange = { viewModel.setTrackingPaused(it) }
                            )
                        }
                    )
                    ListItem(
                        headlineContent = { Text("Floating counter") },
                        supportingContent = {
                            Text("Draggable counter over supported short-video apps")
                        },
                        trailingContent = {
                            Switch(
                                checked = state.floatingCounterConfig.isEnabled,
                                onCheckedChange = { viewModel.setFloatingCounterEnabled(it) }
                            )
                        }
                    )
                    if (state.floatingCounterConfig.isEnabled) {
                        ListItem(
                            headlineContent = { Text("Show daily target progress") },
                            trailingContent = {
                                Switch(
                                    checked = state.floatingCounterConfig.showDailyTargetProgress,
                                    onCheckedChange = { viewModel.setFloatingCounterShowProgress(it) }
                                )
                            }
                        )
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = "Overlay opacity (${(state.floatingCounterConfig.opacity * 100).toInt()}%)",
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Slider(
                                value = state.floatingCounterConfig.opacity,
                                onValueChange = { viewModel.setFloatingCounterOpacity(it) },
                                valueRange = 0.45f..1.0f
                            )
                        }
                    }
                }
            }

            // 5b. Blocking & Limits
            item {
                ScrollIntelligenceBlockingSection(state = state, viewModel = viewModel)
            }

            // 6. Diagnostics
            item {
                SectionHeader(title = "Diagnostics")
                SettingsGroup {
                    ListItem(
                        headlineContent = { Text("Detection diagnostics") },
                        supportingContent = {
                            Text("Confidence counts, suppressed duplicates, and adapter limitations")
                        },
                        trailingContent = {
                            Icon(
                                imageVector = if (showDiagnostics) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                                contentDescription = null
                            )
                        },
                        modifier = Modifier.clickable { showDiagnostics = !showDiagnostics }
                    )
                    AnimatedVisibility(visible = showDiagnostics) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            state.appRows.forEach { app ->
                                val diag = state.diagnostics[app.packageName]
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = "${app.displayName} (${app.packageName})",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Medium
                                    )
                                    Text(
                                        text = "Events: ${diag?.eventsReceived ?: 0} • Confirmed: ${diag?.confirmedDetections ?: 0} • Estimated: ${diag?.estimatedDetections ?: 0} • Duplicates suppressed: ${diag?.duplicatesSuppressed ?: 0} • Uncertain suppressed: ${diag?.uncertainSuppressed ?: 0}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = app.strategyLimitationsNote,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showEditCombinedTarget) {
        EditNumberLimitDialog(
            title = "Combined daily Reel target",
            initialValue = state.combinedDailyTarget ?: 0,
            helperText = "Set to 0 to disable the daily target while keeping tracking active.",
            onDismiss = { showEditCombinedTarget = false },
            onSave = { newValue ->
                viewModel.updateCombinedDailyTarget(newValue)
                showEditCombinedTarget = false
            }
        )
    }

    editingAppLimit?.let { app ->
        EditNumberLimitDialog(
            title = "${app.displayName} daily limit",
            initialValue = app.dailyLimit ?: 0,
            helperText = "Applies only to ${app.packageName}. Set to 0 to remove this app's limit.",
            onDismiss = { editingAppLimit = null },
            onSave = { newValue ->
                viewModel.updatePerAppLimit(app.packageName, newValue.takeIf { it > 0 })
                editingAppLimit = null
            }
        )
    }

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            title = { Text("Reset daily targets?") },
            text = { Text("This resets your combined target to 100 and clears per-app limits. Historical Reel counts are preserved.") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.resetGoals()
                    showResetConfirm = false
                }) {
                    Text("Reset")
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirm = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showAddCustomPackage) {
        AddCustomPackageDialog(
            onDismiss = { showAddCustomPackage = false },
            onAdd = { pkg, name, preset ->
                val added = viewModel.addCustomPackage(pkg, name, preset)
                if (added) showAddCustomPackage = false
                added
            }
        )
    }
}

@Composable
private fun DailyOverviewSection(
    state: ScrollIntelligenceUiState,
    onEditTarget: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    SettingsGroup {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Today's Reels",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.onSurfaceVariant
                    )
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            text = "${state.combinedTodayCount}",
                            style = MaterialTheme.typography.displaySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.onSurface
                        )
                        if (state.combinedDailyTarget != null) {
                            Text(
                                text = " / ${state.combinedDailyTarget}",
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.onSurfaceVariant,
                                modifier = Modifier.padding(bottom = 4.dp)
                            )
                        }
                    }
                    val subtitle = buildString {
                        val rem = state.remainingAllowance
                        if (rem != null) {
                            append("$rem remaining")
                        } else {
                            append("No daily target set")
                        }
                        if (state.confirmedTodayCount > 0 || state.estimatedTodayCount > 0) {
                            append(" • ${state.confirmedTodayCount} confirmed, ${state.estimatedTodayCount} est.")
                        }
                    }
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant
                    )
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    PenguinMascot(
                        state = state.mascotState,
                        size = 52.dp
                    )
                    Text(
                        text = state.mascotState.landmark.name.lowercase()
                            .replaceFirstChar { it.titlecase(Locale.getDefault()) },
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.onSurfaceVariant,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            }

            state.combinedDailyTarget?.let { target ->
                val progress = (state.combinedTodayCount.toFloat() / target.toFloat()).coerceIn(0f, 1f)
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp)),
                    color = colors.primary,
                    trackColor = colors.surfaceVariant
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(onClick = onEditTarget) {
                    Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Edit target")
                }
                if (state.isGoalCompleted) {
                    Text(
                        text = "Goal completed",
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.primary,
                        modifier = Modifier.align(Alignment.CenterVertically)
                    )
                } else if (state.combinedDailyTarget != null) {
                    val onTrack = state.combinedTodayCount <= state.combinedDailyTarget
                    Text(
                        text = if (onTrack) {
                            "On track · ${state.remainingAllowance ?: 0} left"
                        } else {
                            "Over target"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = if (onTrack) colors.onSurfaceVariant else colors.error,
                        modifier = Modifier.align(Alignment.CenterVertically)
                    )
                }
            }
        }
    }
}

@Composable
private fun SupportedAppRow(
    app: SupportedAppRowState,
    onToggleTracked: (Boolean) -> Unit,
    onEditLimit: () -> Unit,
    onRemoveCustom: (() -> Unit)? = null
) {
    ListItem(
        headlineContent = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(app.displayName)
                if (!app.supportsConfirmedPagerId) {
                    Text(
                        text = "Est.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        supportingContent = {
            val limitPart = app.dailyLimit?.let { " / $it limit" } ?: ""
            val confPart = if (app.todayCount > 0) {
                " (${app.confirmedToday} conf, ${app.estimatedToday} est)"
            } else ""
            Text("${app.todayCount}$limitPart ${app.shortFeedLabel}$confPart")
        },
        trailingContent = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (onRemoveCustom != null) {
                    IconButton(onClick = onRemoveCustom) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = "Remove ${app.displayName}",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                IconButton(onClick = onEditLimit) {
                    Icon(
                        imageVector = Icons.Outlined.Edit,
                        contentDescription = "Edit ${app.displayName} limit",
                        modifier = Modifier.size(18.dp)
                    )
                }
                Switch(
                    checked = app.isTracked,
                    onCheckedChange = onToggleTracked
                )
            }
        }
    )
}

@Composable
private fun AddCustomPackageDialog(
    onDismiss: () -> Unit,
    onAdd: (packageName: String, displayName: String?, preset: CustomAppPreset) -> Boolean
) {
    var packageInput by remember { mutableStateOf("") }
    var displayNameInput by remember { mutableStateOf("") }
    var selectedPreset by remember { mutableStateOf(CustomAppPreset.YOUTUBE_SHORTS) }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add custom package") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Enter an Android package ID to track Shorts or Reels independently.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = packageInput.trim() == SupportedAppsRegistry.MORPHE_YOUTUBE,
                        onClick = {
                            packageInput = SupportedAppsRegistry.MORPHE_YOUTUBE
                            if (displayNameInput.isBlank()) displayNameInput = "YouTube (Morphe)"
                            selectedPreset = CustomAppPreset.YOUTUBE_SHORTS
                            errorText = null
                        },
                        label = { Text("Morphe YT") }
                    )
                    FilterChip(
                        selected = packageInput.trim() == SupportedAppsRegistry.REVANCED_YOUTUBE,
                        onClick = {
                            packageInput = SupportedAppsRegistry.REVANCED_YOUTUBE
                            if (displayNameInput.isBlank()) displayNameInput = "YouTube (ReVanced)"
                            selectedPreset = CustomAppPreset.YOUTUBE_SHORTS
                            errorText = null
                        },
                        label = { Text("ReVanced YT") }
                    )
                }
                OutlinedTextField(
                    value = packageInput,
                    onValueChange = {
                        packageInput = it
                        selectedPreset = SupportedAppsRegistry.inferPreset(it)
                        errorText = null
                    },
                    label = { Text("Package name") },
                    placeholder = { Text("app.morphe.android.youtube") },
                    singleLine = true,
                    isError = errorText != null,
                    supportingText = errorText?.let { err -> { Text(err) } },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = displayNameInput,
                    onValueChange = { displayNameInput = it },
                    label = { Text("Display name (optional)") },
                    placeholder = { Text("YouTube (Morphe)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Detection style",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(
                            CustomAppPreset.YOUTUBE_SHORTS to "Shorts",
                            CustomAppPreset.INSTAGRAM_REELS to "Reels",
                            CustomAppPreset.GENERIC_PAGER to "Generic"
                        ).forEach { (preset, label) ->
                            FilterChip(
                                selected = selectedPreset == preset,
                                onClick = { selectedPreset = preset },
                                label = { Text(label) }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val clean = packageInput.trim()
                    when {
                        !ScrollIntelligenceSettings.isValidPackageName(clean) ->
                            errorText = "Enter a valid package ID (e.g. app.morphe.android.youtube)"
                        SupportedAppsRegistry.isBuiltIn(clean) ->
                            errorText = "This package is already built in"
                        !onAdd(clean, displayNameInput.trim().takeIf { it.isNotEmpty() }, selectedPreset) ->
                            errorText = "Could not add package"
                    }
                }
            ) {
                Text("Add")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
internal fun PeriodSelectorRow(
    selected: ScrollStatsPeriod,
    onSelect: (ScrollStatsPeriod) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        ScrollStatsPeriod.entries.forEach { period ->
            FilterChip(
                selected = selected == period,
                onClick = { onSelect(period) },
                label = { Text(period.label) }
            )
        }
    }
}

@Composable
internal fun StatisticsSection(state: ScrollIntelligenceUiState) {
    val summary = state.periodSummary
    val colors = MaterialTheme.colorScheme
    val dateFormatter = remember { DateTimeFormatter.ofPattern("MMM d") }

    SettingsGroup {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (summary.totalCount == 0) {
                Text(
                    text = "No Reels recorded for ${summary.period.label.lowercase()} yet.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant
                )
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    StatMetric("Total", "${summary.totalCount}")
                    StatMetric("Daily avg", String.format(Locale.getDefault(), "%.1f", summary.dailyAverage))
                    StatMetric(
                        "Peak",
                        summary.highestDay?.let { "${it.count} (${it.date.format(dateFormatter)})" } ?: "—"
                    )
                }

                if (summary.dailyPoints.size > 1) {
                    val maxCount = (summary.dailyPoints.maxOfOrNull { it.count } ?: 1).coerceAtLeast(1)
                    val barColor = colors.primary
                    val trackColor = colors.surfaceVariant
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(110.dp)
                    ) {
                        val count = summary.dailyPoints.size
                        val slotWidth = size.width / count
                        val barWidth = (slotWidth * 0.6f).coerceAtLeast(4f)
                        summary.dailyPoints.forEachIndexed { index, point ->
                            val x = index * slotWidth + (slotWidth - barWidth) / 2f
                            drawRoundRect(
                                color = trackColor,
                                topLeft = Offset(x, 0f),
                                size = Size(barWidth, size.height),
                                cornerRadius = CornerRadius(4f, 4f)
                            )
                            if (point.count > 0) {
                                val h = (point.count.toFloat() / maxCount) * size.height
                                drawRoundRect(
                                    color = barColor,
                                    topLeft = Offset(x, size.height - h),
                                    size = Size(barWidth, h),
                                    cornerRadius = CornerRadius(4f, 4f)
                                )
                            }
                        }
                    }
                }

                if (summary.perAppComparison.isNotEmpty()) {
                    Text(
                        text = "Per-app breakdown",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.onSurfaceVariant
                    )
                    val topMax = summary.perAppComparison.maxOf { it.count }.coerceAtLeast(1)
                    summary.perAppComparison.forEach { item ->
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(item.displayName, style = MaterialTheme.typography.bodySmall)
                                Text(
                                    text = "${item.count} (${item.confirmedCount}c / ${item.estimatedCount}e)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onSurfaceVariant
                                )
                            }
                            LinearProgressIndicator(
                                progress = { item.count.toFloat() / topMax.toFloat() },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(2.dp))
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatMetric(label: String, value: String) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
internal fun SessionsAndInsightsSection(state: ScrollIntelligenceUiState) {
    val colors = MaterialTheme.colorScheme
    SettingsGroup {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (state.todaySessions.isEmpty() && state.insights.isEmpty()) {
                Text(
                    text = "No scrolling sessions recorded today.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant
                )
            } else {
                if (state.todaySessions.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        StatMetric("Sessions", "${state.todaySessionCount}")
                        StatMetric("Total time", formatDurationCompact(state.totalSessionDurationMs))
                        StatMetric("Avg", formatDurationCompact(state.averageSessionDurationMs))
                        StatMetric("Longest", formatDurationCompact(state.longestSessionDurationMs))
                    }

                    state.todaySessions.take(5).forEach { session ->
                        SessionRow(
                            session = session,
                            isActive = session.sessionId == state.activeSessionId
                        )
                    }
                }

                if (state.insights.isNotEmpty()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(top = 4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Insights,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = colors.onSurfaceVariant
                        )
                        Text(
                            text = "Insights",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.onSurfaceVariant
                        )
                    }
                    state.insights.forEach { line ->
                        Text(
                            text = "• $line",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurface
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SessionRow(session: ScrollingSession, isActive: Boolean) {
    val appName = SupportedAppsRegistry.findByPackage(session.packageName)?.displayName ?: session.packageName
    val timeLabel = DateUtils.formatDateTime(
        LocalContext.current,
        session.startTimestampMs,
        DateUtils.FORMAT_SHOW_TIME
    )
    val confidenceLabel = if (session.isFeedConfirmed) "Confirmed" else "Estimated"
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = if (isActive) "$appName (Active)" else appName,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Normal
            )
            Text(
                text = "$timeLabel • ${formatDurationCompact(session.durationMs)} • $confidenceLabel",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Text(
            text = "${session.videosDetected} videos",
            style = MaterialTheme.typography.labelMedium
        )
    }
}

@Composable
private fun EditNumberLimitDialog(
    title: String,
    initialValue: Int,
    helperText: String,
    onDismiss: () -> Unit,
    onSave: (Int) -> Unit
) {
    com.getabreak.app.ui.widgets.NumberPickerDialog(
        titleText = title,
        initialValue = initialValue.coerceIn(0, 2000),
        range = (0..2000 step 5),
        label = { if (it == 0) "No limit" else "$it Reels" },
        onValueSelected = onSave,
        onDismissRequest = onDismiss
    )
}

private fun formatDurationCompact(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    return if (mins > 0) "${mins}m ${secs}s" else "${secs}s"
}
