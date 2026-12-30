package com.getabreak.app.ui.screens.progress

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.QueryStats
import androidx.compose.material.icons.outlined.SlowMotionVideo
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.getabreak.app.ui.screens.nav_host.NavViewModel
import com.getabreak.app.ui.screens.nav_host.NavigationRoutes
import com.getabreak.app.ui.widgets.SectionHeader
import com.getabreak.app.ui.widgets.SettingsGroup

/**
 * Progress hub connecting Scroll Intelligence trends and device Usage Stats.
 * Streak and extended multi-period progress analytics expand here in Phase 7.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProgressScreen(
    navViewModel: NavViewModel = NavViewModel.navViewModel()
) {
    Scaffold(
        topBar = {
            TopAppBar(title = { Text("Progress") })
        }
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues),
            contentPadding = PaddingValues(vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                SectionHeader(title = "Reports")
                SettingsGroup {
                    ListItem(
                        headlineContent = { Text("Scroll Intelligence") },
                        supportingContent = { Text("Daily, weekly, and monthly Reel counts and sessions") },
                        leadingContent = {
                            Icon(Icons.Outlined.SlowMotionVideo, contentDescription = null)
                        },
                        trailingContent = {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
                        },
                        modifier = Modifier.clickable {
                            navViewModel.switchTopLevelTab(NavigationRoutes.ScrollIntelligence)
                        }
                    )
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
