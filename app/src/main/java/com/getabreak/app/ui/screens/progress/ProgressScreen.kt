package com.getabreak.app.ui.screens.progress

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.QueryStats
import androidx.compose.material.icons.outlined.SlowMotionVideo
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.getabreak.app.scrollintelligence.habits.DailyGoalStatus
import com.getabreak.app.scrollintelligence.mascot.PenguinRiveMascot
import com.getabreak.app.ui.screens.nav_host.NavViewModel
import com.getabreak.app.ui.screens.nav_host.NavigationRoutes
import com.getabreak.app.ui.screens.scroll_intelligence.PeriodSelectorRow
import com.getabreak.app.ui.screens.scroll_intelligence.ScrollIntelligenceViewModel
import com.getabreak.app.ui.screens.scroll_intelligence.SessionsAndInsightsSection
import com.getabreak.app.ui.screens.scroll_intelligence.StatisticsSection
import com.getabreak.app.ui.widgets.SectionHeader
import com.getabreak.app.ui.widgets.SettingsGroup
import dev.olshevski.navigation.reimagined.hilt.hiltViewModel
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProgressScreen(
    navViewModel: NavViewModel = NavViewModel.navViewModel(),
    viewModel: ProgressViewModel = hiltViewModel(),
    siViewModel: ScrollIntelligenceViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsState()
    val siState by siViewModel.uiState.collectAsState()
    val summary = state.summary

    Scaffold(
        topBar = {
            TopAppBar(title = { Text("Progress") })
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
            contentPadding = PaddingValues(bottom = 24.dp, top = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // 1. Pip Habit Overview & Streaks
            item {
                SectionHeader(title = "Habits & Streaks")
                SettingsGroup {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        PenguinRiveMascot(
                            state = state.mascotState,
                            size = 64.dp
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${summary.currentStreak}-Day Streak",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = state.mascotCaption,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        HabitMetricItem(label = "Current", value = "${summary.currentStreak}d")
                        HabitMetricItem(label = "Best", value = "${summary.bestStreak}d")
                        HabitMetricItem(label = "7-Day", value = "${summary.weeklyConsistencyPercent}%")
                        HabitMetricItem(label = "30-Day", value = "${summary.monthlyConsistencyPercent}%")
                    }
                }
            }

            // 2. Reel Statistics, Sessions & Insights
            item {
                PeriodSelectorRow(
                    selected = siState.selectedPeriod,
                    onSelect = { siViewModel.selectPeriod(it) }
                )
            }
            item {
                StatisticsSection(state = siState)
            }
            item {
                SessionsAndInsightsSection(state = siState)
            }

            // 3. Achievement Milestones
            item {
                SectionHeader(title = "Milestones")
                SettingsGroup {
                    summary.achievements.forEachIndexed { index, achievement ->
                        ListItem(
                            headlineContent = { Text(achievement.id.title) },
                            supportingContent = { Text(achievement.id.description) },
                            leadingContent = {
                                Icon(
                                    imageVector = if (achievement.unlocked) {
                                        Icons.Outlined.EmojiEvents
                                    } else {
                                        Icons.Outlined.Lock
                                    },
                                    contentDescription = null,
                                    tint = if (achievement.unlocked) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                                    }
                                )
                            },
                            trailingContent = {
                                Text(
                                    text = achievement.progressText,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (achievement.unlocked) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }
                        )
                        if (index < summary.achievements.lastIndex) {
                            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                        }
                    }
                }
            }

            // 3. Daily Goal History
            item {
                SectionHeader(title = "Daily Goal History")
                SettingsGroup {
                    if (summary.history.isEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp)
                        ) {
                            Text(
                                text = "No goal history yet",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Your daily Reel counts and goal completions will appear here as you use GetABreak.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        val recent = summary.history.take(14)
                        recent.forEachIndexed { index, record ->
                            val statusLabel = when (record.status) {
                                DailyGoalStatus.COMPLETED -> "Completed"
                                DailyGoalStatus.WITHIN_TARGET -> "In progress"
                                DailyGoalStatus.MISSED -> "Over target"
                                DailyGoalStatus.NO_GOAL -> "No target"
                            }
                            ListItem(
                                headlineContent = {
                                    Text(
                                        record.date.format(
                                            DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)
                                        )
                                    )
                                },
                                supportingContent = {
                                    Text("${record.confirmedCount} / ${if (record.target > 0) record.target else "—"} Reels")
                                },
                                trailingContent = {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = if (record.status == DailyGoalStatus.COMPLETED) {
                                            MaterialTheme.colorScheme.primaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.surfaceVariant
                                        }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            if (record.status == DailyGoalStatus.COMPLETED) {
                                                Icon(
                                                    Icons.Outlined.CheckCircle,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                            }
                                            Text(
                                                text = statusLabel,
                                                style = MaterialTheme.typography.labelSmall
                                            )
                                        }
                                    }
                                }
                            )
                            if (index < recent.lastIndex) {
                                HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                            }
                        }
                    }
                }
            }

            // 4. Device Screen Time Report
            item {
                SectionHeader(title = "Device Usage")
                SettingsGroup {
                    ListItem(
                        headlineContent = { Text("Screen Time & App Usage") },
                        supportingContent = { Text("Device-wide screen time, launches, and scroll distance") },
                        leadingContent = {
                            Icon(Icons.Outlined.QueryStats, contentDescription = null)
                        },
                        trailingContent = {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
                        },
                        modifier = Modifier.clickable {
                            navViewModel.openRoute(NavigationRoutes.UsageStats())
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun HabitMetricItem(
    label: String,
    value: String
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
