# GetABreak Penguin Mascot — Rive Animation Specification

## 1. Asset Location & Identifiers
- **File path:** `app/src/main/res/raw/penguin_mascot.riv`
- **Artboard name:** `Penguin`
- **State Machine name:** `PenguinStateMachine`

> **Note:** Until `penguin_mascot.riv` is authored in the Rive editor and placed in `app/src/main/res/raw/penguin_mascot.riv`, `PenguinRiveMascot` detects the missing asset cleanly and renders a minimal monochrome fallback without crashing.

## 2. Character Design Direction
- Original, monochrome black-and-white grumpy penguin.
- Clean geometric silhouette readable down to `28dp` in the Floating Counter and up to `120dp` on Scroll Intelligence / Break / Goal screens.
- Expressive rigged parts:
  - **Eyelids & Blinking** (natural periodic blink loop)
  - **Eyebrows** (angled outward when relaxed, flat when unimpressed, furrowed inward as `moodProgress` increases)
  - **Eye direction** (subtle horizontal glance / focus)
  - **Beak** (relaxed closed, slight frown, open grumble when angry/overwhelmed, smile when `goalCompleted` / `isNoScrolling`)
  - **Wings** (relaxed at sides, crossed/tightened at `0.4+`, slumped at `0.8+`, raised/celebrating on `goalCompleted` / `streakAchieved`)
  - **Head angle & Body posture** (upright -> leaning forward/tense -> slumped/exhausted -> dizzy/overwhelmed)

## 3. State Machine Inputs (`PenguinStateMachine`)

| Input Name | Type | Range / Values | Purpose |
|---|---|---|---|
| `moodProgress` | Number | `0.0` – `1.2` | Continuous 1D blend tree driving the 6 mood landmarks (`0.0–0.2` Relaxed, `0.2–0.4` Unimpressed, `0.4–0.6` Tense, `0.6–0.8` Angry, `0.8–1.0` Exhausted, `1.0–1.2` Overwhelmed) |
| `isTakingBreak` | Boolean | `true` / `false` | Sleeping peacefully (closed eyelids, gentle breathing posture) |
| `isBlocked` | Boolean | `true` / `false` | Stern and determined blocking stance |
| `goalCompleted` | Boolean | `true` / `false` | Proud and relieved |
| `trackingPaused` | Boolean | `true` / `false` | Neutral resting state |
| `isNoScrolling` | Boolean | `true` / `false` | Happy (0 Reels today) |
| `isPermissionDisabled` | Boolean | `true` / `false` | Confused / concerned |
| `newPersonalBest` | Boolean | `true` / `false` | Surprised (transient override) |
| `streakAchieved` | Boolean | `true` / `false` | Excited (transient override) |
