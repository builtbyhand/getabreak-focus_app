# Pip the Penguin — Native Compose Mascot Specification

Pip is GetaBreak's original kawaii chibi penguin companion, rendered natively in Jetpack Compose (`PipCanvas` + `PenguinMascot`) on a `512x512` artboard (`BodyRig` origin `(256, 360)`).

## Components

- `PipPose` / `PipPoses` (`app/src/main/java/com/getabreak/app/scrollintelligence/mascot/PipPose.kt`): continuous numeric pose table and `PipPose.lerp(...)` / `PipPose.distanceTo(...)` for all 9 reachable `PipMood` states. See `docs/PIP_MOODS.md` for mood triggers and visual descriptions.
- `PipCanvas` (`app/src/main/java/com/getabreak/app/scrollintelligence/mascot/PipCanvas.kt`): zero-allocation `drawWithCache` + `onDrawBehind` `Path`-cached vector renderer with `zoomFace` crop centered around `(256, 186)`, purple scarf (`#5B3FC4` with lighter stripe `#7C5CD6` and mountain emblem at `>=48dp`), per-mood cream face tinting, and small-size (`<48dp`) level-of-detail scaling (thicker outlines/brows/effects, 15% larger eyes, dropped hairline/emblem details).
- `PenguinMascot` (`app/src/main/java/com/getabreak/app/scrollintelligence/mascot/PenguinMascot.kt`): animates pose transitions via springs (`dampingRatio = 0.68f`, `Spring.StiffnessMedium`), triggers a mid-transition blink, drives scarf tail secondary swing/bunching, renders `pipMoodBackdrop` (radial gradient + faint accent ring), runs idle breathing/blinking and mood loops inside the draw phase (no per-frame recomposition), and pauses loops when the lifecycle is below `STARTED` or reduced motion is active.

## Animation Rules

- **Mood transitions:** Spring interpolation (`dampingRatio = 0.68f`, `Spring.StiffnessMedium`) across all pose parameters, plus 360 ms `FastOutSlowInEasing` backdrop/tint color transitions and a quick mid-transition blink.
- **Idle breathing:** `BodyRig` y-offset `0 -> -6` over ~3 s (`RepeatMode.Reverse`).
- **Natural blink:** Eyelids `0.02 -> 1.0 -> 0.02` over ~0.19 s every ~2.6–3.6 s.
- **Mood loops:** `ANGRY` shakes and stomps feet; `NERVOUS` trembles and darts pupils; `EXCITED` hops with squash-and-stretch; `HAPPY` sways and waves wings; `SAD` droops slowly; `SLEEPY` nods slowly; `CALM` gently sways wings.
- **React bounce:** When `reactNonce` increments, `BodyRig` scales `(1, 1) -> (1.07, 0.93) -> (1, 1)` with spring recovery.
- **Reduced motion & lifecycle:** When `state.reducedMotion` is true or system `ANIMATOR_DURATION_SCALE == 0`, transitions snap and loops/blinks/bounces stop. Infinite transitions pause when the lifecycle is below `STARTED`.
