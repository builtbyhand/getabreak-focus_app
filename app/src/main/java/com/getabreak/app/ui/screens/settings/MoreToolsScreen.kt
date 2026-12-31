package com.getabreak.app.ui.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.getabreak.app.R
import com.getabreak.app.features.FeaturesProvider
import com.getabreak.app.rules.Step
import com.getabreak.app.ui.screens.home.OpenFeatureTile
import com.getabreak.app.ui.screens.nav_host.NavViewModel
import com.getabreak.app.ui.screens.rule_groups.RuleGroupsSection
import com.getabreak.app.ui.widgets.SectionHeader
import com.getabreak.app.ui.widgets.SettingsGroup

/**
 * Houses inherited DetoxDroid-era tools (Rule Groups, Grayscale/Dimming/Blur, Disable Apps,
 * Emergency Brake, Commitment Password, Do Not Disturb, Pause Button) in Settings > More tools.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MoreToolsScreen(
    navViewModel: NavViewModel = NavViewModel.navViewModel()
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("More tools") },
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
            contentPadding = PaddingValues(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                RuleGroupsSection()
            }
            item {
                SectionHeader(title = stringResource(id = R.string.home_section_more))
                SettingsGroup {
                    FeaturesProvider.featureList
                        .filter { feature -> Step.entries.none { it.feature == feature } }
                        .forEach { OpenFeatureTile(feature = it) }
                }
            }
        }
    }
}
