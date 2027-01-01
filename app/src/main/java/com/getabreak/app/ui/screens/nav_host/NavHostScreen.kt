package com.getabreak.app.ui.screens.nav_host

import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.AnimatedContentTransitionScope.SlideDirection
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SlowMotionVideo
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.getabreak.app.BugButton
import com.getabreak.app.FeedbackStepOnce
import com.getabreak.app.PublikReport
import com.getabreak.app.ReportPage
import com.getabreak.app.scrollintelligence.overlay.FloatingCounterSettingsScreen
import com.getabreak.app.ui.screens.about.AboutScreen
import com.getabreak.app.ui.screens.app_exceptions.ManageAppExceptionsScreen
import com.getabreak.app.ui.screens.blocking.BlockingScreen
import com.getabreak.app.ui.screens.feature.FeatureScreen
import com.getabreak.app.ui.screens.home.HomeScreen
import com.getabreak.app.ui.screens.logs.LogViewerScreen
import com.getabreak.app.ui.screens.onboarding.OnboardingScreen
import com.getabreak.app.ui.screens.permissions_required.PermissionsRequiredScreen
import com.getabreak.app.ui.screens.premium.PremiumSheetHost
import com.getabreak.app.ui.screens.progress.ProgressScreen
import com.getabreak.app.ui.screens.rule_groups.GroupBudgetScreen
import com.getabreak.app.ui.screens.rule_groups.NewRuleGroupScreen
import com.getabreak.app.ui.screens.rule_groups.RuleGroupScreen
import com.getabreak.app.ui.screens.schedule.FeatureScheduleScreen
import com.getabreak.app.ui.screens.scroll_intelligence.ScrollIntelligenceScreen
import com.getabreak.app.ui.screens.settings.MoreToolsScreen
import com.getabreak.app.ui.screens.shizuku_setup.ShizukuSetupScreen
import com.getabreak.app.ui.screens.usage_stats.UsageStatsScreen
import dev.olshevski.navigation.reimagined.AnimatedNavHost
import dev.olshevski.navigation.reimagined.NavAction
import dev.olshevski.navigation.reimagined.NavTransitionSpec

private const val TransitionMillis = 300

/**
 * Going deeper slides the next screen in from the end as it fades in, going back slides the other
 * way, the way Android's own settings move. Replacing the whole backstack, as leaving the
 * onboarding does, only fades.
 */
private val ScreenTransitions = NavTransitionSpec<NavigationRoutes> { action, _, _ ->
    val towards = when (action) {
        NavAction.Navigate -> SlideDirection.Start
        NavAction.Pop -> SlideDirection.End
        else -> null
    }
    val slide = tween<IntOffset>(TransitionMillis, easing = FastOutSlowInEasing)
    val fadeIn = fadeIn(tween(TransitionMillis * 2 / 3, delayMillis = TransitionMillis / 3))
    val fadeOut = fadeOut(tween(TransitionMillis / 3))
    if (towards == null) {
        fadeIn togetherWith fadeOut
    } else {
        (fadeIn + slideIntoContainer(towards, slide) { it / 10 }) togetherWith
                (fadeOut + slideOutOfContainer(towards, slide) { it / 10 })
    }
}

private data class TopLevelTab(
    val route: NavigationRoutes,
    val label: String,
    val icon: ImageVector
)

private val TopLevelTabs = listOf(
    TopLevelTab(NavigationRoutes.Home, "Today", Icons.Outlined.Home),
    TopLevelTab(NavigationRoutes.Blocking, "Limits", Icons.Outlined.Block),
    TopLevelTab(NavigationRoutes.Progress, "Progress", Icons.Outlined.Insights),
    TopLevelTab(NavigationRoutes.Settings, "Settings", Icons.Outlined.Settings),
)

/**
 * The navigation host for the app. It is responsible for routing to the correct screen based on
 * the current navigation state.
 */
@Composable
fun NavHostScreen(navViewModel: NavViewModel = viewModel(viewModelStoreOwner = LocalActivity.current as ComponentActivity)) {
    BackHandler(navViewModel.isBackHandlerEnabled) {
        navViewModel.onBackPress()
    }

    val currentRoute = navViewModel.backstack.entries.lastOrNull()?.destination
    val isTopLevelRoute = TopLevelTabs.any { it.route == currentRoute }
    val isOnboarding = currentRoute is NavigationRoutes.Onboarding
    var showBugReport by remember { mutableStateOf(false) }

    LaunchedEffect(currentRoute) {
        currentRoute?.let { PublikReport.page(it::class.java.simpleName) }
    }

    Scaffold(
        bottomBar = {
            if (isTopLevelRoute) {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer
                ) {
                    TopLevelTabs.forEach { tab ->
                        val selected = currentRoute == tab.route
                        NavigationBarItem(
                            selected = selected,
                            onClick = { navViewModel.switchTopLevelTab(tab.route) },
                            icon = { Icon(tab.icon, contentDescription = tab.label) },
                            label = {
                                Text(
                                    text = tab.label,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = if (isTopLevelRoute) innerPadding.calculateBottomPadding() else androidx.compose.ui.unit.Dp(0f))
        ) {
            AnimatedNavHost(
                backstack = navViewModel.backstack,
                transitionSpec = ScreenTransitions
            ) { route ->
                when (route) {
                    is NavigationRoutes.Home -> HomeScreen()

                    is NavigationRoutes.ScrollIntelligence -> ScrollIntelligenceScreen()

                    is NavigationRoutes.Blocking -> BlockingScreen()

                    is NavigationRoutes.Progress -> ProgressScreen()

                    is NavigationRoutes.Settings -> AboutScreen(showBackButton = false)

                    is NavigationRoutes.FloatingCounterSettings -> FloatingCounterSettingsScreen()

                    is NavigationRoutes.MoreTools -> MoreToolsScreen()

                    is NavigationRoutes.Onboarding -> OnboardingScreen()

                    is NavigationRoutes.ShizukuSetup -> ShizukuSetupScreen(goal = route.goal)

                    is NavigationRoutes.ManageFeature -> FeatureScreen(
                        featureId = route.featureId
                    )

                    is NavigationRoutes.AppExceptions -> ManageAppExceptionsScreen(
                        featureId = route.featureId
                    )

                    is NavigationRoutes.FeatureSchedule -> FeatureScheduleScreen(
                        featureId = route.featureId
                    )

                    is NavigationRoutes.RuleGroup -> RuleGroupScreen(groupId = route.groupId)

                    is NavigationRoutes.GroupBudget -> GroupBudgetScreen(groupId = route.groupId)

                    is NavigationRoutes.NewRuleGroup -> NewRuleGroupScreen()

                    is NavigationRoutes.PermissionsRequired -> PermissionsRequiredScreen(
                        grantPermissionsCommand = route.grantPermissionsCommand
                    )

                    is NavigationRoutes.UsageStats -> UsageStatsScreen(
                        showExclusions = route.showExclusions,
                        openApp = route.openApp
                    )

                    is NavigationRoutes.About -> AboutScreen()

                    is NavigationRoutes.LogViewer -> LogViewerScreen()
                }
            }

            if (isTopLevelRoute || currentRoute is NavigationRoutes.ScrollIntelligence) {
                BugButton(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .statusBarsPadding()
                        .padding(end = 16.dp, top = 8.dp),
                    onClick = { showBugReport = true }
                )
            }

            if (showBugReport) {
                ReportPage(onClose = { showBugReport = false })
            }

            FeedbackStepOnce(ready = !isOnboarding && !showBugReport)
        }
    }

    PremiumSheetHost()
}