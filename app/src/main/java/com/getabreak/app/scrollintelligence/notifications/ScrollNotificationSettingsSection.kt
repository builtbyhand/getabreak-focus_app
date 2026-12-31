package com.getabreak.app.scrollintelligence.notifications

import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.getabreak.app.ui.widgets.NumberPickerDialog
import com.getabreak.app.ui.widgets.SectionHeader
import com.getabreak.app.ui.widgets.SettingsGroup
import com.getabreak.app.util.NotificationHelper

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScrollNotificationSettingsSection() {
    val context = LocalContext.current
    val config by ScrollNotificationSettings.config.collectAsState()
    var hasPermission by remember {
        mutableStateOf(NotificationHelper.hasNotificationPermission(context))
    }
    var showReminderTimePicker by remember { mutableStateOf(false) }
    var showSummaryTimePicker by remember { mutableStateOf(false) }
    var showExtendedMinutesPicker by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasPermission = granted || NotificationHelper.hasNotificationPermission(context)
        if (hasPermission) {
            ScrollNotificationScheduler.syncSchedules(context)
        }
    }

    SectionHeader(title = "Habit & Scroll Notifications")
    SettingsGroup {
        if (!hasPermission) {
            ListItem(
                leadingContent = {
                    Icon(Icons.Outlined.NotificationsOff, contentDescription = null)
                },
                headlineContent = { Text("Notification permission needed") },
                supportingContent = {
                    Text("Allow notifications on Android 13+ for goal reminders and streak milestones.")
                },
                trailingContent = {
                    OutlinedButton(
                        onClick = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                permissionLauncher.launch(NotificationHelper.getNotificationPermission())
                            } else {
                                NotificationHelper.openNotificationSettings(context)
                            }
                        }
                    ) {
                        Text("Allow")
                    }
                }
            )
            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
        }

        ListItem(
            leadingContent = { Icon(Icons.Outlined.Notifications, contentDescription = null) },
            headlineContent = { Text("Scroll Intelligence Notifications") },
            supportingContent = {
                Text("Respectful goal reminders, milestone celebrations, and optional summaries")
            },
            trailingContent = {
                Switch(
                    checked = config.masterEnabled,
                    onCheckedChange = { enabled ->
                        ScrollNotificationSettings.setMasterEnabled(enabled)
                        ScrollNotificationScheduler.syncSchedules(context)
                    }
                )
            }
        )

        if (config.masterEnabled) {
            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))

            NotificationToggleRow(
                title = "Approaching daily limit",
                subtitle = "Notify once at 80% of your daily Reel target",
                checked = config.approachingLimitEnabled,
                onCheckedChange = { ScrollNotificationSettings.setApproachingLimitEnabled(it) }
            )
            NotificationToggleRow(
                title = "Daily goal completed",
                subtitle = "Celebrate when you complete your daily goal",
                checked = config.goalCompletedEnabled,
                onCheckedChange = { ScrollNotificationSettings.setGoalCompletedEnabled(it) }
            )
            NotificationToggleRow(
                title = "Streak milestones",
                subtitle = "Notify on 3, 7, 14, and 30-day streaks",
                checked = config.streakMilestoneEnabled,
                onCheckedChange = { ScrollNotificationSettings.setStreakMilestoneEnabled(it) }
            )
            ListItem(
                headlineContent = { Text("Extended scrolling sessions") },
                supportingContent = {
                    Text("Gentle nudge after ${config.extendedSessionMinutes}m in a short-video feed")
                },
                trailingContent = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (config.extendedSessionEnabled) {
                            TextButton(onClick = { showExtendedMinutesPicker = true }) {
                                Text("${config.extendedSessionMinutes}m")
                            }
                        }
                        Switch(
                            checked = config.extendedSessionEnabled,
                            onCheckedChange = { ScrollNotificationSettings.setExtendedSessionEnabled(it) }
                        )
                    }
                }
            )

            ListItem(
                headlineContent = { Text("Daily progress reminder") },
                supportingContent = {
                    Text(
                        "Scheduled at %02d:%02d (skipped if goal already completed)"
                            .format(config.dailyReminderHour, config.dailyReminderMinute)
                    )
                },
                trailingContent = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (config.dailyReminderEnabled) {
                            TextButton(onClick = { showReminderTimePicker = true }) {
                                Text("%02d:%02d".format(config.dailyReminderHour, config.dailyReminderMinute))
                            }
                        }
                        Switch(
                            checked = config.dailyReminderEnabled,
                            onCheckedChange = {
                                ScrollNotificationSettings.setDailyReminderEnabled(it)
                                ScrollNotificationScheduler.syncSchedules(context)
                            }
                        )
                    }
                }
            )

            ListItem(
                headlineContent = { Text("Optional daily summary") },
                supportingContent = {
                    Text(
                        "End-of-day Reel & streak recap at %02d:%02d"
                            .format(config.dailySummaryHour, config.dailySummaryMinute)
                    )
                },
                trailingContent = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (config.dailySummaryEnabled) {
                            TextButton(onClick = { showSummaryTimePicker = true }) {
                                Text("%02d:%02d".format(config.dailySummaryHour, config.dailySummaryMinute))
                            }
                        }
                        Switch(
                            checked = config.dailySummaryEnabled,
                            onCheckedChange = {
                                ScrollNotificationSettings.setDailySummaryEnabled(it)
                                ScrollNotificationScheduler.syncSchedules(context)
                            }
                        )
                    }
                }
            )
        }
    }

    if (showExtendedMinutesPicker) {
        NumberPickerDialog(
            titleText = "Extended session threshold",
            initialValue = config.extendedSessionMinutes,
            range = 5..120,
            label = { "$it min" },
            onValueSelected = { minutes ->
                ScrollNotificationSettings.setExtendedSessionMinutes(minutes)
                showExtendedMinutesPicker = false
            },
            onDismissRequest = { showExtendedMinutesPicker = false }
        )
    }

    if (showReminderTimePicker) {
        val pickerState = rememberTimePickerState(
            initialHour = config.dailyReminderHour,
            initialMinute = config.dailyReminderMinute
        )
        AlertDialog(
            onDismissRequest = { showReminderTimePicker = false },
            title = { Text("Daily reminder time") },
            text = { TimePicker(state = pickerState) },
            confirmButton = {
                TextButton(
                    onClick = {
                        ScrollNotificationSettings.setDailyReminderTime(
                            pickerState.hour,
                            pickerState.minute
                        )
                        ScrollNotificationScheduler.syncSchedules(context)
                        showReminderTimePicker = false
                    }
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showReminderTimePicker = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showSummaryTimePicker) {
        val pickerState = rememberTimePickerState(
            initialHour = config.dailySummaryHour,
            initialMinute = config.dailySummaryMinute
        )
        AlertDialog(
            onDismissRequest = { showSummaryTimePicker = false },
            title = { Text("Daily summary time") },
            text = { TimePicker(state = pickerState) },
            confirmButton = {
                TextButton(
                    onClick = {
                        ScrollNotificationSettings.setDailySummaryTime(
                            pickerState.hour,
                            pickerState.minute
                        )
                        ScrollNotificationScheduler.syncSchedules(context)
                        showSummaryTimePicker = false
                    }
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSummaryTimePicker = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun NotificationToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = { Text(subtitle) },
        trailingContent = {
            Switch(checked = checked, onCheckedChange = onCheckedChange)
        }
    )
}
