# Pip the Penguin — Native Compose Mascot Specification

Pip is GetaBreak's original penguin companion, rendered natively in Jetpack Compose (`PipCanvas` + `PenguinMascot`) from the vector paths and animation poses defined in `penguin-mascot/scene.rml` (`512x600` artboard, `BodyRig` origin `(256, 420)`).

## Components

- `PipPose` / `PipPoses` (`app/src/main/java/com/getabreak/app/scrollintelligence/mascot/PipPose.kt`): immutable pose table for all 10 `PipMood` states.
- `PipCanvas` (`app/src/main/java/com/getabreak/app/scrollintelligence/mascot/PipCanvas.kt`): cached `Path` vector renderer with `zoomFace` crop centered around artboard `(256, 225)` and mood-tinted face patch (`lerp(White, faceTint, 0.16f)`).
- `PenguinMascot` (`app/src/main/java/com/getabreak/app/scrollintelligence/mascot/PenguinMascot.kt`): animates all pose properties and mood colors (`moodBackdropColor`, `moodAccentColor`) with `tween(350ms, FastOutSlowInEasing)`.

## Mood Pose Table

| ID | Mood | Body Rot (rad) | Brows (opacity, y, L/R rad) | Blush Alpha | Beak (scaleX, scaleY) | Eyes (L, R scale) | Wings (R, L rad) | Deco |
| --- | --- | --- | --- | --- | --- | --- | --- | --- |
| 0 | `CALM` | `0` | `0` (hidden) | `0.25` | `1, 1` | `1, 1` | `0, 0` | `NONE` |
| 1 | `HAPPY` | `-0.03` | `1`, `192`, `-0.14 / +0.14` | `0.65` | `1.08, 0.9` | `1.05x0.85`, `1.05x0.85` | `-0.18, +0.18` | `SPARKLES` |
| 2 | `EXCITED` | `0` (+ `y` bounce) | `1`, `188`, `-0.18 / +0.18` | `0.7` | `1.15, 1.2` | `1.18, 1.18` | `-0.38, +0.38` | `SPARKLES` |
| 3 | `SAD` | `-0.04` | `1`, `196`, `-0.25 / +0.25` | `0.2` | `0.9, 0.8` | `0.88x0.82`, `0.88x0.82` | `+0.14, -0.14` | `TEAR` |
| 4 | `ANGRY` | `0.04` | `1`, `202`, `+0.36 / -0.36` | `0.55` | `1.05, 0.78` | `0.9x0.72`, `0.9x0.72` | `-0.22, +0.22` | `ANGRY_MARKS` |
| 5 | `SURPRISED` | `0` | `1`, `184`, `-0.15 / +0.15` | `0.3` | `0.65, 1.15` | `1.25, 1.25` | `-0.4, +0.4` | `SPARKLES` |
| 6 | `LOVE` | `0.05` | `1`, `194`, `-0.12 / +0.12` | `0.85` | `1.05, 0.95` | `1.1, 1.1` | `-0.25, +0.25` | `HEARTS` |
| 7 | `SLEEPY` | `0.06` | `1`, `202`, `0 / 0` (eyelid `0.88`) | `0.2` | `0.9, 0.7` | `1, 1` | `+0.05, -0.05` | `SLEEP` |
| 8 | `CURIOUS` | `0.1` | L `188/-0.2`, R `198/+0.06` | `0.25` | `0.95, 0.95` | L `1.1`, R `0.9` | `-0.1, -0.05` | `CURIOUS` |
| 9 | `NERVOUS` | `±0.03` loop | `1`, `194`, `-0.22 / +0.22` | `0.35` | `0.85, 0.75` | `1.15, 1.15` | `+0.08, -0.08` | `SWEAT` |

## Animation Rules

- **Mood transitions:** 350 ms `FastOutSlowInEasing` across all pose parameters, backdrop colour, and face tint.
- **Idle breathing:** `BodyRig` y-offset `0 -> -6` (`420 -> 414`) over ~3 s (`RepeatMode.Reverse`).
- **Natural blink:** Eyelids `scaleY` `0.02 -> 1.0 -> 0.02` over ~0.2 s every ~2.6–3.5 s.
- **Mood loops:** `EXCITED` bounces `y` `0 -> -16` (~0.73 s cycle); `NERVOUS` wobbles `±0.03` rad (~0.4 s cycle).
- **React bounce:** When `reactNonce` increments, `BodyRig` scales `(1, 1) -> (1.07, 0.93) -> (1, 1)` over ~0.4 s.
- **Reduced motion & lifecycle:** When `state.reducedMotion` is true or system `ANIMATOR_DURATION_SCALE == 0`, tweens use `snap()` and loops/blinks/bounces stop. Infinite transitions pause when the lifecycle is below `STARTED`.
