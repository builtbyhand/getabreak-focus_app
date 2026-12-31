# GetABreak UI & Information Architecture Audit

## Current State (6 Bottom Tabs)

1. **Home (`HomeScreen`)**
   - Displays `SleepyDroid` legacy mascot, accessibility service status card, setup/battery/force-stop cards, rule groups summary, "More" features, and a Screen Time link.
   - **Duplication**: Duplicates rule groups and feature tiles also shown in `BlockingScreen`, and duplicates a Screen Time link also shown in `ProgressScreen`. Legacy `SleepyDroid` mascot conflicts with the Pip Penguin identity.

2. **Scroll (`ScrollIntelligenceScreen`)**
   - Houses: Pip mascot overview card, Today's combined Reel count + target edit, Supported Apps per-app counts & limits, Daily/Weekly/Monthly stats & charts, Sessions list, Insights, Floating Counter settings, Pause/Service status, Blocking & Limits (`ScrollIntelligenceBlockingSection`), and Detection Diagnostics.
   - **Duplication**:
     - Statistics & sessions overlap with `ProgressScreen`.
     - Daily/per-app limits & blocking controls overlap with `BlockingScreen` / `RuleGroups`.
     - Floating Counter settings, Pause, and Detection Diagnostics belong in Settings rather than a primary dashboard.

3. **Blocking (`BlockingScreen`)**
   - Houses inherited `RuleGroupsSection` and non-step `FeaturesProvider` tiles (`EmergencyBrakeFeature`, `PauseButtonFeature`, `DoNotDisturbFeature`, `CommitmentPasswordFeature`).
   - **Duplication**: Overlaps conceptually with `ScrollIntelligenceBlockingSection` (limits, schedules, strict mode, override).

4. **Progress (`ProgressScreen`)**
   - Houses Habits & Streaks (Pip header, current/best streak, 7d/30d consistency), Milestones/Achievements, Daily Goal History, and Reports links (`Scroll Intelligence`, `Screen Time & App Usage`).
   - **Duplication**: Statistics, charts, and sessions live in `ScrollIntelligenceScreen`, forcing users to jump between two tabs for analytics.

5. **Friends (`FriendsScreen`)**
   - Social accountability, friend requests, invite tokens, challenges, and Supabase schema docs.
   - **Proposed Cut**: Remove completely (UI, routes, ViewModel, domain, Room tables via v7->v8 migration, strings, and docs).

6. **Settings (`AboutScreen`)**
   - App header, theme mode, accessibility reliability, onboarding re-run, `ScrollNotificationSettingsSection`, backup/restore, GitHub/issue links, debug log viewer, and Easter-egg stats.
   - **Gaps**: Lacks dedicated Floating Counter settings screen, Detection Diagnostics, and a "More tools" home for inherited DetoxDroid-era tools.

---

## Target Information Architecture (4 Bottom Tabs)

1. **Today** (`TodayScreen` / refactored `HomeScreen`)
   - Pip Penguin mascot reacting smoothly to progress & mood
   - Animated daily Reel count vs. combined target progress ring
   - Current streak badge & quick goal completion
   - Per-app today status (6 supported packages, strictly independent)
   - Essential setup/permission cards (Accessibility, Battery, Force-stop) when needed
   - **Cut/Moved**: Remove `SleepyDroid` mascot; move `RuleGroups` and feature tiles out of Today.

2. **Limits** (`LimitsScreen` / refactored `BlockingScreen`)
   - Combined daily Reel target & limit (wheel/number picker)
   - Per-app limits, tracking toggle, and blocking mode (`Reel-only` vs `Whole app`) merged into one unified flow per app
   - Schedules & sleep protection (standard Material `TimePicker`)
   - Temporary blocks (`15m`, `30m`, `1h`, custom wheel picker)
   - Strict mode (wheel picker wait duration) & Emergency Override

3. **Progress** (`ProgressScreen`)
   - Daily / Weekly / Monthly Reel charts & per-app comparison
   - Scrolling sessions & duration stats
   - Insights derived from persisted data
   - Current & best streaks, 7-day & 30-day consistency, daily goal history, and achievement milestones
   - Link to Device Screen Time (`UsageStatsScreen`)

4. **Settings** (`SettingsScreen` / refactored `AboutScreen`)
   - **Floating Counter**: Dedicated sub-screen (enable, Large/Small size selector, show daily progress, opacity, reset position, overlay permission)
   - **Notifications**: `ScrollNotificationSettingsSection` (with Material `TimePicker` for reminder & summary times)
   - **Accessibility & Permissions**: Service status, battery optimization, reliability
   - **Advanced & Diagnostics**: Pause tracking, estimated-count policy, detection diagnostics & adapter limitations, debug log, backup/restore
   - **More tools** (inherited DetoxDroid-era cut candidates, preserved here without deletion):
     - Grayscale / Dimming / Blur (`GrayscaleAppsFeature`)
     - Disable Apps (`DisableAppsFeature`)
     - Minimal Launcher & Widgets
     - Website Usage (`Websites`)
     - Rule Groups (`RuleGroupsSection`)
     - Emergency Brake (`EmergencyBrakeFeature`)
     - Commitment Password (`CommitmentPasswordFeature`)
   - **About**: Version, license, source links

---

## Cut Candidates (DetoxDroid-era, Moved to Settings > More tools)

- `GrayscaleAppsFeature` (grayscale / dimming / blur)
- `DisableAppsFeature` (legacy app deactivation / Shizuku suspend)
- Minimal Launcher & Widgets
- Website usage & website rule matching
- Legacy `RuleGroups` / `GroupBudgets`
- `EmergencyBrakeFeature` (redundant once Scroll Intelligence Emergency Override & Strict Mode are unified)
- `CommitmentPasswordFeature`
