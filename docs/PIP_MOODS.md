# Pip Reachable Moods

All 9 reachable `PipMood` states in GetaBreak (`PenguinMoodCalculator.resolvePipMood`), their triggers, and their visual appearance matching the "Pip — Penguin Mascot Emotion Set" design.

| Mood | Trigger | Look |
| --- | --- | --- |
| `CALM` | On track, little scrolling (`0–20%` of target, default baseline) | Open round glossy eyes, tiny soft smile, purple scarf with mountain emblem, tiny drifting purple sparkles. |
| `HAPPY` | Zero Reels today (`NO_SCROLLING`) or consistent progress (`CONSISTENT_PROGRESS`) | Upward happy eye arcs, big open smile with tongue, strong rosy blush, flippers out and waving, gold spark lines at upper right. |
| `EXCITED` | Daily goal completed (`GOAL_ACHIEVED`) or streak achieved (`STREAK_ACHIEVED`) | Four-point star sparkles in eyes, wide open smile, flippers raised high, hopping squash-and-stretch, flapping scarf tail, gold burst lines. |
| `SAD` | Missed day (`RETURNING_AFTER_MISSED_DAY`) or exhausted (`80–100%` of target) | Hunched low posture, big glossy watery eyes, raised inner brows, wobbling downturned mouth, thick blue tear streams over scarf, rain ticks, limp flippers, feet turned inward. |
| `ANGRY` | Over limit (`>100%` or `60–80%`), blocking active (`BLOCKING_ACTIVE`), or emergency brake | Deep V-furrowed brows with crease, narrowed glaring eyes with small pupils, scrunched beak, clenched-teeth frown, red anger mark, white steam puffs, puffed trembling body, bunched scarf, stomping feet. |
| `SURPRISED` | Transient celebration for new personal best (`NEW_PERSONAL_BEST`) or react | Wide round eyes with small pupils, high arched brows, tall open `O` mouth, orange `!` at upper right with side shake lines, spring pop-up, flippers flung out. |
| `SLEEPY` | Tracking paused (`TRACKING_PAUSED`) or taking a break (`BREAK_SCREEN`) | Sitting squat pose with feet forward, drooping nodding head, heavy downward closed eye arcs, inflating snot bubble from beak, floating purple `Zzz`, flippers resting on belly. |
| `CURIOUS` | Accessibility or overlay permission disabled (`PERMISSION_DISABLED`), or `20–40%` progress | ~14° head tilt, asymmetric brows and eyes glancing up-sideways, crooked `hmm` mouth, bobbing purple `?` at upper right, one flipper raised to chin. |
| `NERVOUS` | Approaching daily limit (`APPROACHING_GOAL`, ~80%+ of target) or `40–60%` progress | Hunched trembling body, wide eyes with small pupils inside white rings, worried brows, wobbly mouth, large blue sweat drop, side tremble squiggles, flippers pulled toward cheeks. |
