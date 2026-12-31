# Pip Reachable Moods

All reachable `PipMood` states in GetaBreak (`PenguinMoodCalculator.resolvePipMood`), their triggers, and their visual appearance. (`LOVE` was removed as unreachable.)

| Mood | Trigger | Look |
| --- | --- | --- |
| `CALM` | On track, little scrolling (`0–20%` of target, default baseline) | Upright posture, big glossy black eyes with dual highlights, small rounded beak, soft closed smile. |
| `HAPPY` | Zero Reels today (`NO_SCROLLING`) or consistent progress (`CONSISTENT_PROGRESS`) | Upward happy squint arcs, raised rosy blush, open smile with tongue, cheerful bounce, waving paddle flippers, sparkles. |
| `EXCITED` | Daily goal completed (`GOAL_ACHIEVED`) or streak achieved (`STREAK_ACHIEVED`) | Big star-highlight eyes, wide open smile with tongue, paddle flippers raised up, hopping squash-and-stretch, sparkles and confetti. |
| `NERVOUS` | Approaching daily limit (`APPROACHING_GOAL`, ~80%+ of target) or `40–60%` progress | Hunched narrower posture, wide eyes with darting tiny pupils, worried brows, wavy mouth, flippers up at cheeks, large sweat drop, visible tremble. |
| `ANGRY` | Over limit (`>100%` or `60–80%`), blocking active (`BLOCKING_ACTIVE`), or emergency brake | Heavy slanted glare lids, tight pupils, deep V-furrowed brows with crease, clenched-teeth snarl, red cheek/brow flush (lobes stay cream), pulsing anger mark, steam puffs, shaking and stomping. |
| `SAD` | Missed day (`RETURNING_AFTER_MISSED_DAY`) or exhausted (`80–100%` of target) | Huge glossy brimming eyes, worried raised inner brows, continuous tear streams, downturned frown, cool blue brow/cheek flush, slumped drooping posture. |
| `SLEEPY` | Tracking paused (`TRACKING_PAUSED`) or taking a break (`BREAK_SCREEN`) | Heavy closed downward-arc eyes, tiny open mouth with inflating snore bubble, slow nodding head, floating Zzz. |
| `CURIOUS` | Accessibility or overlay permission disabled (`PERMISSION_DISABLED`), or `20–40%` progress | ~15° head tilt, asymmetric brows and eyes looking sideways, crooked mouth, bobbing `?`, one paddle flipper raised toward chin. |
| `SURPRISED` | Transient celebration for new personal best (`NEW_PERSONAL_BEST`) or react | Big glossy black eyes (no white owl ring), high arched brows, tall `O` mouth, body pop-up, flung-out flippers, `!` and side shake lines. |
