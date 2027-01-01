<p align="center">
  <a href="https://github.com/builtbyhand/getabreak-focus_app">
    <img src="docs/icon.png" alt="GetaBreak Logo" width="100" height="100" style="border-radius: 20px;">
  </a>
</p>

<div align="center">

# GetaBreak

### Offline-first Android focus and short-form video awareness utility — Scroll Intelligence, Reel/Shorts limits, floating Pip companion, streaks, and system-level focus tools built with Kotlin & Jetpack Compose.

<br/>

<a href="#-quick-start"><img src="https://img.shields.io/badge/Docs-Quickstart-111111?style=for-the-badge&logo=gitbook&logoColor=white" alt="Docs"></a>
<a href="https://github.com/builtbyhand/getabreak-focus_app"><img src="https://img.shields.io/badge/Source-GitHub-111111?style=for-the-badge&logo=github&logoColor=white" alt="GitHub Source"></a>
<a href="https://github.com/builtbyhand/getabreak-focus_app/issues"><img src="https://img.shields.io/badge/Community-Issues%20%26%20Feedback-111111?style=for-the-badge&logo=github&logoColor=white" alt="Issues"></a>

<a href="#technical-architecture"><img src="https://img.shields.io/badge/Platform-Android%208.0%2B%20(API%2026%2B)-2E7D32?style=for-the-badge&logo=android&logoColor=white" alt="Android"></a>
<a href="#technical-architecture"><img src="https://img.shields.io/badge/UI-Jetpack%20Compose%20%2B%20Material%203-111111?style=for-the-badge&logo=jetpackcompose&logoColor=white" alt="Jetpack Compose"></a>

<a href="LICENSE"><img src="https://img.shields.io/badge/License-GPL--3.0-blue?style=flat-square" alt="License"></a>
<a href="https://kotlinlang.org"><img src="https://img.shields.io/badge/Kotlin-2.2-7F52FF?style=flat-square&logo=kotlin" alt="Kotlin"></a>
<a href="https://developer.android.com/jetpack/compose"><img src="https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?style=flat-square&logo=jetpackcompose" alt="Compose"></a>
<a href="https://developer.android.com/training/data-storage/room"><img src="https://img.shields.io/badge/Storage-Room%20DB%20%2B%20DataStore-3DDC84?style=flat-square&logo=sqlite" alt="Storage"></a>
<a href="https://developer.android.com/guide/topics/text/accessibility-services"><img src="https://img.shields.io/badge/Core-Accessibility%20Service-black?style=flat-square" alt="Accessibility"></a>

</div>

> [!TIP]
> **100% On-Device & Offline:** GetaBreak has no ads, no subscriptions, no accounts, and no `INTERNET` permission. All Reel detection, limits, sessions, streaks, and blocking run locally on your device.

---

## Overview

GetaBreak helps you notice and curb compulsive short-form video scrolling without locking you into a rigid subscription or cloud service. It is organized around four focused tabs: **Today**, **Limits**, **Progress**, and **Settings**.

### Core Capabilities

#### 1. Scroll Intelligence
Tracks short-form video feeds locally via Android Accessibility Services with independent, package-specific counters (standard and Lite apps never share a counter):
- **Instagram** (`com.instagram.android`)
- **Instagram Lite** (`com.instagram.lite`)
- **YouTube Shorts** (`com.google.android.youtube`)
- **Facebook Reels** (`com.facebook.katana`)
- **Facebook Lite** (`com.facebook.lite`)
- **Snapchat Spotlight** (`com.snapchat.android`)
- **Custom Apps:** Add extra short-video apps in Scroll Intelligence settings to track them independently.
- **Resilient Detection & Privacy-Safe Diagnostics:** Combines resource-ID matching, `RecyclerView`/single-item pager heuristics, swipe-burst tracking, and a throttled `ContentTreeProbe` full-screen pager fallback (`flagIncludeNotImportantViews`). Includes an optional in-memory **Detection Trace** under **Settings → Advanced & Diagnostics** (off by default, auto-disables after 10 min, never persisted, and never records text or content descriptions).

#### 2. Floating Counter & Pip the Penguin Mascot
- **Context-Aware Floating Overlay:** Appears automatically at top-centre when a Reels/Shorts surface is active and hides immediately when you leave the app (or after 8 s of scroll inactivity).
- **Smooth Fixed-Window Expansion:** Animates inside a pre-sized overlay window (`280 ms` `FastOutSlowInEasing`) with edge-anchored positioning so tapping to expand or collapse never shifts the counter horizontally.
- **Two Sizes & Compact Formatting:** **Large** (zoomed Pip face circle overlapping the counter pill) and **Small** (compact pill only), with compact number formatting (`1.2k`), draggable position persistence, opacity controls, and a **Show counter** toggle in settings to restore it after tapping `✕`.
- **Pip the Penguin (Native Compose):** Vector-drawn kawaii chibi penguin companion with a purple mountain-emblem scarf, radial mood-backdrop ring, continuous mood progression (`moodProgress` + 9 reachable mood poses), spring pose transitions, idle breathing/blinking, react bounce, small-size level of detail, and reduced-motion support.

#### 3. Limits
- **Daily Targets & Per-App Limits:** Combined daily Reel target plus independent per-package limits up to **2,000** Reels/day, configured via wheel number pickers.
- **Reel-Only vs Whole-App Blocking:** Reel-only mode exits the Reels surface (`GLOBAL_ACTION_BACK`) while keeping the rest of the app usable; whole-app mode blocks the entire app once its limit is reached.
- **Schedules & Temporary Blocks:** Multiple recurring schedules (Material `TimePicker`), weekday/weekend rules, and 15 min / 30 min / 1 hr / custom temporary blocks.
- **Strict Mode & Emergency Override:** Optional wait-timer guard before weakening active blocks, plus time-boxed emergency overrides.

#### 4. Progress
- **Daily, Weekly & Monthly Analytics:** Persisted Reel counts, confirmed vs estimated breakdowns, session counts, total/average/longest session duration, and daily trends.
- **Count-Derived Goals, Streaks & Achievements:** Daily goal completion is derived strictly from persisted counts (live on-track status during the day, finalized at rollover), tracking consecutive days within target, best streak, consistency percentages, and milestone achievements with respectful WorkManager notifications.

#### 5. More Tools (in Settings)
Inherited system-level digital wellbeing tools remain accessible under **Settings → More tools**:
- **Make Apps Boring:** Grayscale, display dimming, and blur filters (`WRITE_SECURE_SETTINGS` via Shizuku/ADB).
- **Disable Apps & Rule Groups:** Daily app budgets, friction delays, and grouped rules.
- **Website Usage:** Browser domain tracking where supported.
- **Minimal Launcher & Screen Time Widgets:** Clean home screen launcher and usage overview widgets.
- **Emergency Brake & Commitment Password:** Instant lockdown mode and passphrase-protected settings/uninstall guard.

---

## 🚀 Quick Start

### Prerequisites
- **Android Device / Emulator:** Android 8.0+ (API Level 26 or higher)
- **Development Environment:** JDK 17+, Android SDK, Gradle

### Building from Source

```bash
git clone https://github.com/builtbyhand/getabreak-focus_app.git
cd getabreak-focus_app

# Build the FOSS debug APK
./gradlew assembleFossDebug

# Run unit tests
./gradlew testFossDebugUnitTest

# Install on a connected device
adb install -r app/build/outputs/apk/foss/debug/app-foss-debug.apk
```

---

## System Integration & Permissions

| Permission | Purpose |
| :--- | :--- |
| **Accessibility Service** (`BIND_ACCESSIBILITY_SERVICE`) | Monitors foreground app changes and short-form feed scroll events locally on-device (`GetaBreak` in Accessibility Settings). |
| **Display Over Other Apps** (`SYSTEM_ALERT_WINDOW`) | Renders the floating Reel counter and blocking/intervention overlays. |
| **Usage Stats** (`PACKAGE_USAGE_STATS`) | Reads local app screen time for More Tools usage stats and widgets. |
| **Post Notifications** (`POST_NOTIFICATIONS`) | Delivers optional habit reminders, goal completions, streak milestones, and service reliability alerts on Android 13+. |
| **Foreground Service** (`FOREGROUND_SERVICE` / `SPECIAL_USE`) | Keeps the floating counter and reliability notification alive when enabled. |
| **Boot Completed** (`RECEIVE_BOOT_COMPLETED`) | Restores scheduled notification/blocking state after device reboot. |
| **Do Not Disturb Access** (`ACCESS_NOTIFICATION_POLICY`) | Optional DND toggle during active focus rules in More Tools. |
| **Shizuku / Secure Settings** (Optional) | Optional hardware grayscale / Extra Dim via Shizuku or `adb shell pm grant com.getabreak.app android.permission.WRITE_SECURE_SETTINGS`. |

---

## Technical Architecture

```
app/src/main/java/com/getabreak/app/
├── data/                    # Room Database (v8), DAOs, entities, and repositories
├── features/                # Legacy features (Brake, Doomscroll, CommitmentPassword, etc.)
├── rules/                   # Rule groups, thresholds, steps, and scheduling logic
├── scrollintelligence/      # Detection strategies, coordinator, floating counter, Pip mascot, habits, blocking, notifications
├── system_integration/      # GetabreakAccessibilityService, DeviceAdmin, OverlayService, ScrollSurfaces
├── ui/
│   ├── screens/             # Compose screens (Today/Home, Limits/Blocking, Progress, Settings/About, MoreTools)
│   ├── theme/               # Material 3 monochromatic theme
│   └── widgets/             # Reusable UI components (NumberPickerDialog, SettingsGroups, etc.)
├── util/                    # Usage access helpers, TrustedClock, navigation, and formatters
└── workers/                 # WorkManager jobs for notifications and service reliability
```

- **Language:** Kotlin 2.2
- **UI Framework:** Jetpack Compose + Material 3
- **Dependency Injection:** Dagger Hilt
- **Local Persistence:** Room (SQLite) + Jetpack DataStore Preferences
- **Background Execution:** Android WorkManager + AccessibilityService

---

## Open Source & Licence

getabreak is free and open-source software licensed under the **GNU General Public License v3.0** ([GPL-3.0](LICENSE)).