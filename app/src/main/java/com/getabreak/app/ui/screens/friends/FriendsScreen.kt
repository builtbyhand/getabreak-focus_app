package com.getabreak.app.ui.screens.friends

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.getabreak.app.scrollintelligence.mascot.PenguinMascotState
import com.getabreak.app.scrollintelligence.mascot.PenguinRiveMascot

/**
 * Optional social destination (Phase 8). Remains completely optional and offline-safe.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FriendsScreen() {
    Scaffold(
        topBar = {
            TopAppBar(title = { Text("Friends") })
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = 32.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            PenguinRiveMascot(
                state = PenguinMascotState(),
                size = 56.dp
            )
            Text(
                text = "Optional Social & Scroll Battles",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(top = 16.dp)
            )
            Text(
                text = "Tracking and blocking work 100% offline. Optional friend connections, leaderboards, and Scroll Battles will be added in Phase 8.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 8.dp)
            )
        }
    }
}
