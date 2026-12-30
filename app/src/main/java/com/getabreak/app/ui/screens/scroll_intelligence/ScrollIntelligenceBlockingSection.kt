package com.getabreak.app.ui.screens.scroll_intelligence

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.getabreak.app.feature_types.FeatureScheduleRule
import com.getabreak.app.scrollintelligence.blocking.ScrollBlockingConfig
import com.getabreak.app.scrollintelligence.blocking.ScrollBlockingMode
import com.getabreak.app.ui.widgets.SectionHeader
import com.getabreak.app.ui.widgets.SettingsGroup
import kotlinx.coroutines.delay
import java.time.DayOfWeek
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ScrollIntelligenceBlockingSection(
    state: ScrollIntelligenceUiState,
    viewModel: ScrollIntelligenceViewModel
) {
    val config = state.blockingConfig
    val decision = state.blockingDecision

    var showCombinedLimitDialog by remember { mutableStateOf(false) }
    var showCustomTempBlockDialog by remember { mutableStateOf(false) }
    var showAddScheduleDialog by remember { mutableStateOf(false) }
    var showEmergencyOverrideDialog by remember { mutableStateOf(false) }
    var pendingStrictAction by remember { mutableStateOf<Pair<String, () -> Unit>?>(null) }

    fun guardWithStrictMode(label: String, action: () -> Unit) {
        val requiresGuard = config.strictModeEnabled &&
            (decision.isBlocked || config.isBlockingEnabled)
        if (requiresGuard) {
            pendingStrictAction = label to action
        } else {
            action()
        }
    }

    SectionHeader(title = "Blocking & Limits")
    SettingsGroup {
        // Live Blocking Status Banner
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            shape = RoundedCornerShape(14.dp),
            color = when {
                decision.isEmergencyOverrideActive ->
                    MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.45f)
                decision.isBlocked ->
                    MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f)
                else ->
                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
            }
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = when {
                            decision.isEmergencyOverrideActive -> Icons.Outlined.WarningAmber
                            decision.isBlocked -> Icons.Outlined.Block
                            else -> Icons.Outlined.Shield
                        },
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = when {
                            decision.isEmergencyOverrideActive ->
                                "Emergency Override Active (${formatCompactRemaining(decision.emergencyOverrideRemainingMs)} left)"
                            decision.isBlocked ->
                                "Blocking Active (${if (decision.effectiveMode == ScrollBlockingMode.REEL_ONLY) "Reel-only" else "Whole app"})"
                            config.isBlockingEnabled -> "Monitoring & Ready"
                            else -> "Blocking Disabled (Tracking Only)"
                        },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                if (decision.summaryText.isNotBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = decision.summaryText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (decision.temporaryBlockRemainingMs > 0L) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Temporary block remaining: ${formatCompactRemaining(decision.temporaryBlockRemainingMs)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                decision.nextScheduledAt?.let { next ->
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Next schedule boundary: ${
                            next.format(DateTimeFormatter.ofLocalizedDateTime(FormatStyle.SHORT))
                        }",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Master Enable Toggle
        ListItem(
            headlineContent = { Text("Automatic Reel-Limit Blocking") },
            supportingContent = {
                Text(
                    if (state.isCommitmentPasswordProtected) {
                        "Protected by Commitment Password"
                    } else {
                        "Enforce Reel-only or whole-app blocks when limits or schedules trigger"
                    }
                )
            },
            trailingContent = {
                Switch(
                    checked = config.isBlockingEnabled,
                    onCheckedChange = { enable ->
                        if (!enable) {
                            guardWithStrictMode("Disable Automatic Blocking") {
                                viewModel.setBlockingEnabled(false)
                            }
                        } else {
                            viewModel.setBlockingEnabled(true)
                        }
                    }
                )
            }
        )

        // Blocking Mode Selector
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
            Text(
                text = "Blocking Mode",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = config.defaultMode == ScrollBlockingMode.REEL_ONLY,
                    onClick = {
                        if (config.defaultMode == ScrollBlockingMode.WHOLE_APP) {
                            guardWithStrictMode("Switch to Reel-only mode") {
                                viewModel.setDefaultBlockingMode(ScrollBlockingMode.REEL_ONLY)
                            }
                        } else {
                            viewModel.setDefaultBlockingMode(ScrollBlockingMode.REEL_ONLY)
                        }
                    },
                    label = { Text("Reel-only") }
                )
                FilterChip(
                    selected = config.defaultMode == ScrollBlockingMode.WHOLE_APP,
                    onClick = { viewModel.setDefaultBlockingMode(ScrollBlockingMode.WHOLE_APP) },
                    label = { Text("Whole app") }
                )
            }
            Text(
                text = if (config.defaultMode == ScrollBlockingMode.REEL_ONLY) {
                    "Blocks short-video feeds while keeping DMs and search accessible where supported."
                } else {
                    "Blocks the entire app once a limit or schedule is reached."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))

        // Combined Daily Limit
        ListItem(
            headlineContent = { Text("Combined Daily Reel Limit") },
            supportingContent = {
                Text(
                    if (config.combinedLimitEnabled) {
                        "Triggers after ${config.combinedDailyLimit} confirmed Reels/Shorts across all apps"
                    } else {
                        "Combined limit off (per-app limits still apply)"
                    }
                )
            },
            trailingContent = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (config.combinedLimitEnabled) {
                        TextButton(onClick = { showCombinedLimitDialog = true }) {
                            Text("${config.combinedDailyLimit}")
                        }
                    }
                    Switch(
                        checked = config.combinedLimitEnabled,
                        onCheckedChange = { enable ->
                            if (!enable) {
                                guardWithStrictMode("Disable Combined Daily Limit") {
                                    viewModel.setCombinedLimitEnabled(false)
                                }
                            } else {
                                viewModel.setCombinedLimitEnabled(true)
                            }
                        }
                    )
                }
            }
        )

        // Detection Confidence Policy
        ListItem(
            headlineContent = { Text("Include Estimated Detections") },
            supportingContent = {
                Text("Count estimated Lite-app heuristics toward strict blocking limits")
            },
            trailingContent = {
                Switch(
                    checked = config.countEstimatedForBlocking,
                    onCheckedChange = { viewModel.setCountEstimatedForBlocking(it) }
                )
            }
        )

        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))

        // Per-App Blocking Toggles
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
            Text(
                text = "Per-App Enforcement",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(4.dp))
            state.appRows.forEach { app ->
                val isAppBlocked = app.packageName in config.blockedPackages
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = app.displayName,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = buildString {
                                append("Limit: ${app.dailyLimit ?: "None"}")
                                if (app.packageName in decision.reachedPackages) {
                                    append(" • Reached")
                                }
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = isAppBlocked,
                        onCheckedChange = { enabled ->
                            if (!enabled) {
                                guardWithStrictMode("Disable blocking for ${app.displayName}") {
                                    viewModel.setPackageBlockingEnabled(app.packageName, false)
                                }
                            } else {
                                viewModel.setPackageBlockingEnabled(app.packageName, true)
                            }
                        }
                    )
                }
            }
        }

        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))

        // Temporary Block Controls
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Outlined.Timer, contentDescription = null, modifier = Modifier.size(18.dp))
                Text(
                    text = "Temporary Block (All Supported Apps)",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(15 to "15m", 30 to "30m", 60 to "1h").forEach { (mins, label) ->
                    OutlinedButton(
                        onClick = {
                            viewModel.startTemporaryBlock(
                                ScrollBlockingConfig.COMBINED_TEMP_BLOCK_KEY,
                                mins * 60_000L
                            )
                        }
                    ) {
                        Text(label)
                    }
                }
                OutlinedButton(onClick = { showCustomTempBlockDialog = true }) {
                    Text("Custom")
                }
                if (decision.temporaryBlockRemainingMs > 0L) {
                    TextButton(
                        onClick = {
                            guardWithStrictMode("End Temporary Block") {
                                viewModel.clearTemporaryBlock(
                                    ScrollBlockingConfig.COMBINED_TEMP_BLOCK_KEY
                                )
                            }
                        }
                    ) {
                        Text("Clear")
                    }
                }
            }
        }

        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))

        // Scheduled Blocking & Sleep Protection
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Outlined.Schedule, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text(
                        text = "Schedules & Sleep Protection",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium
                    )
                }
                IconButton(onClick = { showAddScheduleDialog = true }) {
                    Icon(Icons.Outlined.Add, contentDescription = "Add schedule")
                }
            }
            if (config.combinedSchedules.isEmpty()) {
                Text(
                    text = "No Scroll Intelligence schedules configured.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                config.combinedSchedules.forEach { rule ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${rule.start} – ${rule.end}",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = if (rule.daysOfWeek.size == 7) {
                                    "Every day"
                                } else {
                                    rule.daysOfWeek.joinToString(", ") {
                                        it.getDisplayName(TextStyle.SHORT, Locale.getDefault())
                                    }
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(
                            onClick = {
                                guardWithStrictMode("Remove Schedule") {
                                    viewModel.removeCombinedSchedule(rule)
                                }
                            }
                        ) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "Remove schedule")
                        }
                    }
                }
            }
        }

        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))

        // Strict Mode
        ListItem(
            leadingContent = { Icon(Icons.Outlined.Lock, contentDescription = null) },
            headlineContent = { Text("Strict Mode") },
            supportingContent = {
                Text("Require a ${config.strictModeWaitSeconds}s wait before weakening or disabling active blocks")
            },
            trailingContent = {
                Switch(
                    checked = config.strictModeEnabled,
                    onCheckedChange = { enable ->
                        if (!enable) {
                            guardWithStrictMode("Disable Strict Mode") {
                                viewModel.setStrictModeEnabled(false)
                            }
                        } else {
                            viewModel.setStrictModeEnabled(true)
                        }
                    }
                )
            }
        )
        if (config.strictModeEnabled) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(15, 30, 60).forEach { secs ->
                    FilterChip(
                        selected = config.strictModeWaitSeconds == secs,
                        onClick = { viewModel.setStrictModeWaitSeconds(secs) },
                        label = { Text("${secs}s wait") }
                    )
                }
            }
        }

        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))

        // Emergency Override
        ListItem(
            leadingContent = { Icon(Icons.Outlined.WarningAmber, contentDescription = null) },
            headlineContent = { Text("Emergency Override") },
            supportingContent = {
                Text(
                    if (decision.isEmergencyOverrideActive) {
                        "Active for ${formatCompactRemaining(decision.emergencyOverrideRemainingMs)}. Tracking continues normally."
                    } else {
                        "Temporarily pause all Scroll Intelligence blocks without erasing counts."
                    }
                )
            },
            trailingContent = {
                if (decision.isEmergencyOverrideActive) {
                    TextButton(onClick = { viewModel.cancelEmergencyOverride() }) {
                        Text("Restore")
                    }
                } else {
                    OutlinedButton(onClick = { showEmergencyOverrideDialog = true }) {
                        Text("Override")
                    }
                }
            }
        )
    }

    // Combined Limit Dialog
    if (showCombinedLimitDialog) {
        var text by remember { mutableStateOf(config.combinedDailyLimit.toString()) }
        AlertDialog(
            onDismissRequest = { showCombinedLimitDialog = false },
            title = { Text("Combined Daily Reel Limit") },
            text = {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it.filter(Char::isDigit) },
                    label = { Text("Max confirmed Reels/Shorts per day") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val parsed = text.toIntOrNull()
                        if (parsed != null && parsed > 0) {
                            if (parsed > config.combinedDailyLimit && decision.isBlocked) {
                                guardWithStrictMode("Raise Combined Limit to $parsed") {
                                    viewModel.setCombinedDailyLimit(parsed)
                                }
                            } else {
                                viewModel.setCombinedDailyLimit(parsed)
                            }
                        }
                        showCombinedLimitDialog = false
                    }
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showCombinedLimitDialog = false }) { Text("Cancel") }
            }
        )
    }

    // Custom Temporary Block Dialog
    if (showCustomTempBlockDialog) {
        var minsText by remember { mutableStateOf("45") }
        AlertDialog(
            onDismissRequest = { showCustomTempBlockDialog = false },
            title = { Text("Custom Temporary Block") },
            text = {
                OutlinedTextField(
                    value = minsText,
                    onValueChange = { minsText = it.filter(Char::isDigit) },
                    label = { Text("Duration (minutes)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val mins = minsText.toIntOrNull()
                        if (mins != null && mins > 0) {
                            viewModel.startTemporaryBlock(
                                ScrollBlockingConfig.COMBINED_TEMP_BLOCK_KEY,
                                mins * 60_000L
                            )
                        }
                        showCustomTempBlockDialog = false
                    }
                ) { Text("Start Block") }
            },
            dismissButton = {
                TextButton(onClick = { showCustomTempBlockDialog = false }) { Text("Cancel") }
            }
        )
    }

    // Add Schedule Dialog
    if (showAddScheduleDialog) {
        AddScheduleRuleDialog(
            onDismiss = { showAddScheduleDialog = false },
            onSave = { rule ->
                viewModel.addCombinedSchedule(rule)
                showAddScheduleDialog = false
            }
        )
    }

    // Emergency Override Confirmation Dialog
    if (showEmergencyOverrideDialog) {
        var selectedMinutes by remember { mutableIntStateOf(15) }
        AlertDialog(
            onDismissRequest = { showEmergencyOverrideDialog = false },
            title = { Text("Confirm Emergency Override") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Emergency override temporarily pauses Scroll Intelligence blocking so you can access blocked apps. Your Reel counts, sessions, and limits remain intact and blocking restores automatically when the timer ends."
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(5, 15, 30).forEach { mins ->
                            FilterChip(
                                selected = selectedMinutes == mins,
                                onClick = { selectedMinutes = mins },
                                label = { Text("${mins}m") }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.activateEmergencyOverride(selectedMinutes * 60_000L)
                        showEmergencyOverrideDialog = false
                    }
                ) { Text("Activate Override") }
            },
            dismissButton = {
                TextButton(onClick = { showEmergencyOverrideDialog = false }) { Text("Cancel") }
            }
        )
    }

    // Strict Mode Wait Dialog
    pendingStrictAction?.let { (label, action) ->
        var secondsLeft by remember(label) { mutableIntStateOf(config.strictModeWaitSeconds) }
        LaunchedEffect(label) {
            while (secondsLeft > 0) {
                delay(1_000L)
                secondsLeft -= 1
            }
        }
        AlertDialog(
            onDismissRequest = { pendingStrictAction = null },
            title = { Text("Strict Mode Confirmation") },
            text = {
                Text(
                    if (secondsLeft > 0) {
                        "Wait ${secondsLeft}s before confirming: $label"
                    } else {
                        "Ready to confirm: $label"
                    }
                )
            },
            confirmButton = {
                Button(
                    enabled = secondsLeft <= 0,
                    onClick = {
                        action()
                        pendingStrictAction = null
                    }
                ) {
                    Text(if (secondsLeft > 0) "Wait (${secondsLeft}s)" else "Confirm")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingStrictAction = null }) { Text("Keep Protected") }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddScheduleRuleDialog(
    onDismiss: () -> Unit,
    onSave: (FeatureScheduleRule) -> Unit
) {
    var startHour by remember { mutableIntStateOf(23) }
    var startMin by remember { mutableIntStateOf(0) }
    var endHour by remember { mutableIntStateOf(7) }
    var endMin by remember { mutableIntStateOf(0) }
    var selectedDays by remember { mutableStateOf(DayOfWeek.entries.toSet()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Blocking Schedule") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = startHour == 23 && endHour == 7,
                        onClick = {
                            startHour = 23; startMin = 0; endHour = 7; endMin = 0
                            selectedDays = DayOfWeek.entries.toSet()
                        },
                        label = { Text("Sleep (23:00–07:00)") }
                    )
                    FilterChip(
                        selected = startHour == 9 && endHour == 17,
                        onClick = {
                            startHour = 9; startMin = 0; endHour = 17; endMin = 0
                            selectedDays = setOf(
                                DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY,
                                DayOfWeek.THURSDAY, DayOfWeek.FRIDAY
                            )
                        },
                        label = { Text("Workday") }
                    )
                }
                Text(
                    text = "Window: %02d:%02d – %02d:%02d".format(startHour, startMin, endHour, endMin),
                    style = MaterialTheme.typography.titleSmall
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { startHour = (startHour + 1) % 24 }) {
                        Text("Start +1h")
                    }
                    OutlinedButton(onClick = { endHour = (endHour + 1) % 24 }) {
                        Text("End +1h")
                    }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    DayOfWeek.entries.forEach { day ->
                        FilterChip(
                            selected = day in selectedDays,
                            onClick = {
                                selectedDays = if (day in selectedDays && selectedDays.size > 1) {
                                    selectedDays - day
                                } else {
                                    selectedDays + day
                                }
                            },
                            label = { Text(day.getDisplayName(TextStyle.NARROW, Locale.getDefault())) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        FeatureScheduleRule(
                            daysOfWeek = selectedDays.toList().sortedBy { it.value },
                            start = LocalTime.of(startHour, startMin),
                            end = LocalTime.of(endHour, endMin)
                        )
                    )
                }
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

private fun formatCompactRemaining(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(1L)
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    val hrs = mins / 60L
    val remMins = mins % 60L
    return when {
        hrs > 0 -> "${hrs}h ${remMins}m"
        mins > 0 -> "${mins}m ${secs}s"
        else -> "${secs}s"
    }
}
