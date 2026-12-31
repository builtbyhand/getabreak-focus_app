# Pip Reachable Moods

All reachable `PipMood` states in GetaBreak (`PenguinMoodCalculator.resolvePipMood`), their triggers, and their visual appearance. (`LOVE` was removed as unreachable.)

| Mood | Trigger | Look |
| --- | --- | --- |
| `CALM` | On track, little scrolling (`0–20%` of target, default baseline) | Round highlighted eyes, soft small closed smile, gentle breathing and slow blink. |
| `HAPPY` | Zero Reels today (`NO_SCROLLING`) or consistent progress (`CONSISTENT_PROGRESS`) | Happy upward-arc squint or bright eyes, open smile with tongue, strong blush, raised waving wings, small sparkles. |
| `EXCITED` | Daily goal completed (`GOAL_ACHIEVED`) or streak achieved (`STREAK_ACHIEVED`) | Sparkling/wide eyes, huge open smile with tongue, wings straight up, hopping squash-and-stretch, sparkles and confetti. |
| `NERVOUS` | Approaching daily limit (`APPROACHING_GOAL`, ~80%+ of target) or `40–60%` progress | Wide white eyes with darting tiny pupils, worried brows, wavy wobbling mouth, sweat drops, trembling hunched posture. |
| `ANGRY` | Over limit (`>100%` or `60–80%`), blocking active (`BLOCKING_ACTIVE`), or emergency brake | Heavy slanted glare lids, tight pupils, deep V-furrowed brows, clenched-teeth snarl, flushed face, pulsing anger mark, steam puffs, shaking and stomping. |
| `SAD` | Missed day (`RETURNING_AFTER_MISSED_DAY`) or exhausted (`80–100%` of target) | Huge glossy brimming eyes, worried raised inner brows, continuous tear streams, trembling frown, cool blue tint, slumped drooping posture. |
| `SLEEPY` | Tracking paused (`TRACKING_PAUSED`) or taking a break (`BREAK_SCREEN`) | Heavy closed downward-arc eyes, tiny open mouth with inflating snore bubble, slow nodding head, floating Zzz. |
| `CURIOUS` | Accessibility or overlay permission disabled (`PERMISSION_DISABLED`), or `20–40%` progress | ~12° head tilt, asymmetric brows and eyes looking sideways, crooked mouth, bobbing `?`, wing raised to chin. |
| `SURPRISED` | Transient celebration for new personal best (`NEW_PERSONAL_BEST`) or react | Huge round eyes with tiny pupils, high arched brows, tall `O` mouth, upright hair tuft, spring pop-up, flung-out wings, `!` and shake lines. |
