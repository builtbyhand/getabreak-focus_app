package com.getabreak.app.ui.screens.about

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PauseCircleOutline
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import com.getabreak.app.scrollintelligence.detection.DetectionTraceRecorder
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.activity.compose.LocalActivity
import dev.olshevski.navigation.reimagined.hilt.hiltViewModel
import com.getabreak.app.BuildConfig
import com.getabreak.app.R
import com.getabreak.app.features.CommitmentPasswordFeature
import com.getabreak.app.features.EmergencyBrakeFeature
import com.getabreak.app.system_integration.GetabreakAccessibilityService
import com.getabreak.app.system_integration.ReliabilitySettings
import com.getabreak.app.ui.screens.nav_host.NavViewModel
import com.getabreak.app.ui.screens.nav_host.NavigationRoutes
import com.getabreak.app.ui.screens.onboarding.OnboardingState
import com.getabreak.app.ui.screens.scroll_intelligence.ScrollIntelligenceViewModel
import com.getabreak.app.ui.theme.AppearanceSettings
import com.getabreak.app.ui.widgets.SectionHeader
import com.getabreak.app.ui.widgets.SettingsGroup
import com.getabreak.app.ui.widgets.ThemeModeSelector
import com.getabreak.app.util.DebugLog
import com.getabreak.app.util.NavigationUtil
import java.text.NumberFormat

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutScreen(
    showBackButton: Boolean = true,
    navViewModel: NavViewModel = NavViewModel.navViewModel(),
    scrollViewModel: ScrollIntelligenceViewModel = hiltViewModel()
) {
    val uriHandler = LocalUriHandler.current
    val activity = LocalActivity.current
    val scrollState by scrollViewModel.uiState.collectAsState()
    var showDiagnostics by remember { mutableStateOf(false) }
    val reportIssueLink = stringResource(id = R.string.about_reportIssue_link)
    val githubLink = stringResource(id = R.string.about_github_link)
    val reportIssueTitle = stringResource(id = R.string.navigation_reportIssue)
    val githubTitle = stringResource(id = R.string.about_github)
    val onboardingTitle = stringResource(id = R.string.about_onboarding)
    val onboardingSubtitle = stringResource(id = R.string.about_onboarding_subtitle)
    val onboardingLockedSubtitle = stringResource(id = R.string.about_onboarding_locked_subtitle)
    val keepAliveTitle = stringResource(id = R.string.reliability_keepAlive_title)
    val keepAliveSubtitle = stringResource(id = R.string.reliability_keepAlive_subtitle)
    val keepAliveLockedSubtitle = stringResource(id = R.string.reliability_keepAlive_locked_subtitle)
    val brakingSubtitle = stringResource(id = R.string.settings_lockedByBrake_subtitle)
    val settingsSection = stringResource(id = R.string.about_section_settings)
    val backupSection = stringResource(id = R.string.about_section_backup)
    val projectSection = stringResource(id = R.string.about_section_project)
    var keepAlive by remember { mutableStateOf(ReliabilitySettings.keepServiceAliveEnabled) }
    // observed so the tiles open up the moment the passphrase is entered on a feature screen or
    // the brake ends, and close again when either comes back
    val commitmentPasswordToken by CommitmentPasswordFeature.stateToken.collectAsState()
    val brakeToken by EmergencyBrakeFeature.stateToken.collectAsState()
    val onboardingLocked = remember(commitmentPasswordToken, brakeToken) {
        OnboardingState.isOnboardingLocked
    }
    // switching the keep-alive off and swiping Break away is a way to stop it, which the
    // password and the brake both refuse on the home screen, so the switch follows their lock
    val braking = remember(brakeToken) { EmergencyBrakeFeature.isBraking() }
    val keepAliveLocked = remember(commitmentPasswordToken, braking) {
        braking || CommitmentPasswordFeature.isFeatureLocked(CommitmentPasswordFeature.id)
    }
    var debugLog by remember { mutableStateOf(DebugLog.isEnabled) }
    val versionTaps = remember(activity) { VersionTapCountdown(activity) }

    val context = androidx.compose.ui.platform.LocalContext.current
    val appVersion = remember(context) {
        runCatching {
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(
                    context.packageName,
                    android.content.pm.PackageManager.PackageInfoFlags.of(0)
                ).versionName
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(context.packageName, 0).versionName
            }
        }.getOrNull() ?: BuildConfig.VERSION_NAME
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(id = R.string.navigation_about)) },
                navigationIcon = {
                    if (showBackButton) {
                        IconButton(onClick = { navViewModel.onBackPress() }) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(id = R.string.action_back)
                            )
                        }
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
        ) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.break_settings_color),
                        contentDescription = null,
                        modifier = Modifier.size(80.dp)
                    )
                    Text(
                        text = stringResource(id = R.string.app_displayName),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(top = 12.dp)
                    )
                    Text(
                        text = stringResource(
                            id = R.string.about_version,
                            appVersion
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .padding(top = 2.dp)
                            .pointerInput(versionTaps) {
                                detectTapGestures { versionTaps.onTap() }
                            }
                    )
                    Text(
                        text = stringResource(id = R.string.about_summary),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        modifier = Modifier.padding(top = 8.dp, start = 16.dp, end = 16.dp)
                    )
                }
            }

            item {
                SectionHeader(settingsSection)
                SettingsGroup {
                    ThemeTile()
                    SwitchTile(
                        icon = if (keepAliveLocked) Icons.Default.Lock else Icons.Default.Notifications,
                        title = keepAliveTitle,
                        subtitle = when {
                            braking -> brakingSubtitle
                            keepAliveLocked -> keepAliveLockedSubtitle
                            else -> keepAliveSubtitle
                        },
                        checked = keepAlive,
                        enabled = !keepAliveLocked,
                        onCheckedChange = {
                            keepAlive = it
                            ReliabilitySettings.keepServiceAliveEnabled = it
                            GetabreakAccessibilityService.instance?.updateForegroundNotification()
                        }
                    )
                    // the wizard rewrites the app lists and budgets of the very features the
                    // commitment password protects, so it is out of reach while they are locked
                    LinkTile(
                        icon = if (onboardingLocked) Icons.Default.Lock else Icons.Default.RestartAlt,
                        title = onboardingTitle,
                        subtitle = if (onboardingLocked) onboardingLockedSubtitle else onboardingSubtitle,
                        enabled = !onboardingLocked,
                        onClick = { navViewModel.openRoute(NavigationRoutes.Onboarding) }
                    )
                }

                SectionHeader("Scroll Intelligence")
                SettingsGroup {
                    LinkTile(
                        icon = Icons.Default.Layers,
                        title = "Floating counter",
                        subtitle = if (scrollState.floatingCounterConfig.isEnabled) {
                            "Enabled • ${scrollState.floatingCounterConfig.size.name.lowercase().replaceFirstChar { it.uppercase() }}"
                        } else {
                            "Disabled — show live Reel counter over short-video feeds"
                        },
                        onClick = { navViewModel.openRoute(NavigationRoutes.FloatingCounterSettings) }
                    )
                    ListItem(
                        leadingContent = {
                            Icon(Icons.Default.AccessibilityNew, contentDescription = null)
                        },
                        headlineContent = { Text("Accessibility tracking") },
                        supportingContent = {
                            Text(
                                if (scrollState.isServiceConnected) {
                                    "Connected — detects short-form video feeds locally on device"
                                } else {
                                    "Disconnected — enable GetaBreak Accessibility Service to detect Reels"
                                }
                            )
                        },
                        trailingContent = {
                            if (!scrollState.isServiceConnected) {
                                OutlinedButton(
                                    onClick = { NavigationUtil.openAccessibilitySettings(context) }
                                ) {
                                    Text("Enable")
                                }
                            }
                        }
                    )
                    SwitchTile(
                        icon = Icons.Default.PauseCircleOutline,
                        title = "Pause Reel tracking",
                        subtitle = "Pauses Scroll Intelligence without changing app blocking",
                        checked = scrollState.isTrackingPaused,
                        onCheckedChange = { scrollViewModel.setTrackingPaused(it) }
                    )
                    LinkTile(
                        icon = Icons.Default.Extension,
                        title = "More tools",
                        subtitle = "Grayscale, dimming, blur, launcher, rules & commitment tools",
                        onClick = { navViewModel.openRoute(NavigationRoutes.MoreTools) }
                    )
                }

                com.getabreak.app.scrollintelligence.notifications.ScrollNotificationSettingsSection()

                SectionHeader(backupSection)
                SettingsGroup {
                    ConfigBackupTiles()
                }

                SectionHeader("Advanced & Diagnostics")
                SettingsGroup {
                    ListItem(
                        headlineContent = { Text("Detection diagnostics") },
                        supportingContent = {
                            Text("Confidence counts, suppressed duplicates, and adapter limitations")
                        },
                        trailingContent = {
                            Icon(
                                imageVector = if (showDiagnostics) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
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
                            scrollState.appRows.forEach { app ->
                                val diag = scrollState.diagnostics[app.packageName]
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
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    val traceState by DetectionTraceRecorder.state.collectAsState()
                    val clipboardManager = LocalClipboardManager.current
                    ListItem(
                        headlineContent = { Text("Detection trace") },
                        supportingContent = {
                            Text("Records last 200 scroll events in memory only (auto-off after 10 min; no text captured)")
                        },
                        trailingContent = {
                            Switch(
                                checked = traceState.enabled,
                                onCheckedChange = { DetectionTraceRecorder.setEnabled(it) }
                            )
                        }
                    )
                    if (traceState.enabled || traceState.entries.isNotEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val summaries = DetectionTraceRecorder.summarizeByApp(traceState.entries)
                            if (summaries.isEmpty()) {
                                Text(
                                    text = "No events recorded yet. Scroll Reels/Shorts in a supported app.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                summaries.forEach { s ->
                                    Text(
                                        text = "${s.packageName}: ${s.total} events (CONFIRMED=${s.confirmed}, EST=${s.estimated}, DUP=${s.duplicate}, UNC=${s.uncertain})",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        clipboardManager.setText(AnnotatedString(DetectionTraceRecorder.formatReport()))
                                        Toast.makeText(context, "Detection trace copied", Toast.LENGTH_SHORT).show()
                                    },
                                    enabled = traceState.entries.isNotEmpty()
                                ) {
                                    Text("Copy trace")
                                }
                                OutlinedButton(
                                    onClick = { DetectionTraceRecorder.clear() },
                                    enabled = traceState.entries.isNotEmpty()
                                ) {
                                    Text("Clear")
                                }
                            }
                        }
                    }
                }

                SectionHeader(projectSection)
                SettingsGroup {
                    LinkTile(
                        icon = Icons.Default.BugReport,
                        title = reportIssueTitle,
                        onClick = { uriHandler.openUri(reportIssueLink) }
                    )
                    LinkTile(
                        icon = Icons.Default.Code,
                        title = githubTitle,
                        onClick = { uriHandler.openUri(githubLink) }
                    )
                    val developerTitle = stringResource(id = R.string.about_developer)
                    val developerSubtitle = stringResource(id = R.string.about_developer_subtitle)
                    val developerLink = stringResource(id = R.string.about_developer_link)
                    val noBrowserMessage = stringResource(id = R.string.about_no_browser)
                    LinkTile(
                        icon = Icons.Default.Code,
                        title = developerTitle,
                        subtitle = developerSubtitle,
                        onClick = {
                            runCatching {
                                context.startActivity(
                                    Intent(Intent.ACTION_VIEW, Uri.parse(developerLink))
                                )
                            }.onFailure {
                                Toast.makeText(context, noBrowserMessage, Toast.LENGTH_SHORT).show()
                            }
                        }
                    )
                    SwitchTile(
                        icon = Icons.Default.Terminal,
                        title = stringResource(id = R.string.debugLog_title),
                        subtitle = stringResource(id = R.string.about_debugLog_subtitle),
                        checked = debugLog,
                        onCheckedChange = {
                            debugLog = it
                            DebugLog.isEnabled = it
                        }
                    )
                    if (debugLog) {
                        val entryCount = DebugLog.entries.collectAsState().value.size
                        LinkTile(
                            icon = Icons.AutoMirrored.Filled.ReceiptLong,
                            title = stringResource(id = R.string.about_debugLog_open),
                            subtitle = pluralStringResource(
                                id = R.plurals.debugLog_entries,
                                count = entryCount,
                                NumberFormat.getIntegerInstance().format(entryCount)
                            ),
                            onClick = { navViewModel.openRoute(NavigationRoutes.LogViewer) }
                        )
                    }
                }
            }
        }
    }
}

/**
 * The build number countdown from Android's settings, with a different reward: [TAPS] taps on the
 * version line close the app. The last few taps count down in a toast, as they do there.
 */
private class VersionTapCountdown(private val activity: Activity?) {
    private var taps = 0
    private var toast: Toast? = null

    fun onTap() {
        val activity = activity ?: return
        taps++
        val tapsLeft = TAPS - taps
        val message = when {
            tapsLeft <= 0 -> activity.getString(R.string.about_version_putItDown)
            tapsLeft <= COUNTED_DOWN_TAPS -> activity.resources.getQuantityString(
                R.plurals.about_version_tapsLeft, tapsLeft, tapsLeft
            )

            else -> return
        }
        // one toast replaces the other, instead of a queue that runs on after the last tap
        toast?.cancel()
        toast = Toast.makeText(activity.applicationContext, message, Toast.LENGTH_SHORT).also {
            it.show()
        }
        if (tapsLeft <= 0) {
            taps = 0
            activity.finish()
        }
    }

    private companion object {
        const val TAPS = 7
        const val COUNTED_DOWN_TAPS = 4
    }
}

@Composable
internal fun LinkTile(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = subtitle?.let { { Text(it) } },
        leadingContent = { Icon(icon, contentDescription = null) },
        modifier = Modifier
            .alpha(if (enabled) 1f else 0.5f)
            .clickable(enabled = enabled, onClick = onClick)
    )
}

@Composable
private fun SwitchTile(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit,
) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = subtitle?.let { { Text(it) } },
        leadingContent = { Icon(icon, contentDescription = null) },
        trailingContent = {
            Switch(checked = checked, enabled = enabled, onCheckedChange = onCheckedChange)
        },
        modifier = Modifier.clickable(enabled = enabled) { onCheckedChange(!checked) }
    )
}

/**
 * The app's theme. The choice applies on the spot, every open screen included, see
 * [AppearanceSettings].
 */
@Composable
private fun ThemeTile() {
    val mode by AppearanceSettings.themeMode.collectAsState()
    ListItem(
        headlineContent = { Text(stringResource(id = R.string.about_theme)) },
        leadingContent = { Icon(Icons.Default.Palette, contentDescription = null) },
        supportingContent = {
            ThemeModeSelector(
                mode = mode,
                onModeSelected = AppearanceSettings::setThemeMode,
                modifier = Modifier.padding(top = 8.dp)
            )
        }
    )
}
