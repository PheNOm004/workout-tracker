# Quick Add Redesign: Maths, Logic, and UI Spec

Date: 2026-12-22
Status: Proposed (design only, pending owner approval before implementation)
Current code: `domain/ExerciseUsageFrequency.kt`, `ui/log/LogViewModel.kt` (`refreshDisplayedExercises`), `ui/log/LogScreen.kt` (`item(key = "quickAdd")`)

---

## 1. What is concretely wrong with current Quick Add

Reading the live implementation reveals six structural flaws in its maths, logic, and UX:

1. **Empty when you need it most (`LogViewModel.kt:703-715`).**
   `_quickAddExercises` is gated on `hasLoggedSet && strengthContext` (at least one logged strength or calisthenics set in the active session). At the start of a freeform session, or before set 1 of a routine when you want to add an extra movement, Quick Add is locked behind `"Log a strength or calisthenics set to unlock session-aware quick add."`
2. **Not actually session-aware (`LogViewModel.kt:709-713`).**
   Despite the copy, `quickAddExercises` ranks `allExercises` purely by global all-time set count. It has zero knowledge of:
   - The active session's muscle focus (on a Lower B day, it suggests Bench Press, Pull-Up, and Lateral Raise).
   - Exercises already in the current session (`selectedExerciseIds` or `activeSessionSetsByExercise.keys`), wasting slots on movements already on screen.
   - Exercises already shown in the `Favorites` row directly above it, creating duplicate chips.
3. **Biased frequency metric: raw all-time set count (`ExerciseUsageFrequency.kt:8-18`).**
   - Counts *sets*, not *sessions*: a 5-set exercise scores 2.5x higher than a 2-set accessory trained at the exact same cadence.
   - No recency decay: an exercise logged 120 times in an abandoned program 8 months ago permanently outranks an exercise logged every week for the last 6 weeks.
4. **No equipment-family deduplication.**
   `quickAddExercises` operates on raw `Exercise` rows rather than `VariantIndex` families. Switching between Dumbbell and Barbell versions of the same lift lets two variants occupy 2 of the 6 slots.
5. **No co-occurrence or session-type awareness.**
   Cardio or warm-up sessions cannot use Quick Add at all. Strength sessions ignore which exercises the lifter actually pairs together in past sessions (e.g. Dead Hang or Wrist Curls frequently added at the end of Pull/Upper days).
6. **Weak UI signal (`LogScreen.kt:1538-1565`).**
   Renders an undifferentiated `FlowRow` of plain `AnimatedAssistChip`s identical to `Favorites`, with no region plate-colour cue, no reason tag, and no one-tap visual distinction between "fits today's muscles" and "recent staple".

---

## 2. What Quick Add should do

Quick Add should be a **deterministic, zero-latency, on-device contextual shortcut strip** (up to 6 chips) that answers: *"What exercise am I most likely to add to THIS session right now?"*

### Core rules
- **Always available** during an active session (no artificial lock before set 1).
- **Zero redundancy**: exclude exercises already in the current session (including via swaps or logged sets) and exclude exercises already displayed in `Favorites`.
- **One chip per variant family**: collapse equipment variants via `VariantIndex`, picking the family's most recently used variant (`lastUsedVariants`) and showing the family's clean display name.
- **Session-context aware**:
  - When a routine is active or sets have been logged today, determine the session's active primary muscle set `M_session` (from routine exercises + logged exercises, weighted >= 70% primary movers, plus any routine category context).
  - Rank candidates by a transparent composite score combining **session co-occurrence**, **recency-weighted session frequency**, **muscle-focus alignment**, and **equipment/profile fit**.
  - When starting a blank freeform session (no routine, 0 sets logged), rank by **recency-weighted session frequency** boosted by **muscle freshness** (favoring ready/recovered primary regions so you see relevant openers immediately).

---

## 3. Scoring Maths & Formulas

All inputs are already in memory in `LogViewModel` (`allExercises`, `latestSetLogs`, `latestSessions`, `variantIndex`, `lastUsedVariants`, `routineExercisesById`, `activeSessionSetsByExercise`, `favoriteExerciseIds`). All math runs in a pure domain function `rankQuickAddCandidates(...)`.

### Step 1: Candidate pool & exclusions
Let `E_excluded = sessionExerciseIds ∪ favoriteExerciseIds`.
Group remaining `STRENGTH` and `CALISTHENICS` (including `HOLD`) exercises by `familyKey = variantIndex.infoOf(e)?.familyKey ?: "id:${e.id}"`.
Also exclude any family whose `familyKey` is already represented in `sessionExerciseIds` or `favoriteExerciseIds` (so if Barbell Bench is in the session, Dumbbell Bench is not suggested as a Quick Add).
For each surviving family `f`, pick its representative exercise `rep(f)`: `lastUsedVariants[f]`, else highest recency-weighted session count in `f`.
Only include families the user has logged in at least 1 past non-warmup session (familiarity bar; new discovery belongs in the Exercise Picker or landing recommendation).

### Step 2: Recency-weighted session frequency `R(f)`
Instead of raw all-time set count, count **distinct sessions** where any member of family `f` had >= 1 non-warmup set, with exponential half-life decay `H = 42` days (6 weeks):

```
R_raw(f) = sum over distinct sessions s containing f of:
             2 ^ ( -daysAgo(s) / 42.0 )
```

Normalize across the candidate pool to `[0, 1]` using log compression so one dominant staple doesn't crush everything else:

```
R(f) = ln(1 + R_raw(f)) / ln(1 + max_g R_raw(g))
```

Properties:
- Counts *sessions*, not *sets* (a 2-set calf raise trained weekly beats a 5-set lift abandoned 6 months ago).
- Half-life of 42 days means a lift from 6 weeks ago counts 0.5, 12 weeks ago counts 0.25, and 1 year ago counts ~0.002.

### Step 3: Session co-occurrence `C(f)` (when session has >= 1 exercise)
Let `F_today` be the set of families currently in the active session (routine exercises + logged exercises).
For each candidate family `f`, compute smoothed conditional co-occurrence with `F_today` across past completed sessions (using Laplace smoothing `alpha = 1.0`, `beta = 3.0` so a single accidental pairing doesn't score 1.0):

```
coSessions(f, F_today) = count of past sessions containing f AND at least one g in F_today
pairBase(F_today)      = count of past sessions containing at least one g in F_today

C(f) = (coSessions(f, F_today) + 0.0) / (pairBase(F_today) + 3.0)
```

Normalize `C(f)` to `[0, 1]` by dividing by `max(0.25, max_g C(g))` and clamping to `1.0`.
(If `F_today` is empty, `C(f) = 0`.)

### Step 4: Muscle-focus alignment `A(f)`
Let `M_today` be the set of primary muscle groups (`muscleWeight >= 70`) in the active session's exercises, and `Regions_today` be their anatomical regions (Chest, Back, Shoulders, Legs, Arms, Core).
For candidate `rep(f)` with primary muscles `M(f)` and primary region `Region(f)`:

- **When `F_today` is non-empty** (routine or sets logged):
  - `A(f) = 1.0` if `M(f) ∩ M_today` is non-empty (same primary muscle group, e.g. adding Hamstring Curl on a Lower day).
  - `A(f) = 0.65` if `Region(f) ∈ Regions_today` (same region, e.g. adding Calves or Quads on a Lower day, or Triceps on an Upper Push day).
  - `A(f) = 0.40` if `Region(f) == CORE` (core finishers pair cleanly with any split).
  - `A(f) = 0.0` otherwise (prevents Chest/Bench Press from cluttering a Lower day unless co-occurrence is overwhelmingly strong).
- **When `F_today` is empty** (blank freeform session, 0 sets logged):
  - Use muscle freshness from `lastWorkedDatesByMuscleGroup`:
    - `A(f) = 1.0` if all primary muscles of `f` are recovered (>= 48h since last worked).
    - `A(f) = 0.2` if any primary muscle was trained in the last 48h.

### Step 5: Composite score & tie-breaking
- **In-context mode (`F_today` non-empty):**
  ```
  score(f) = 0.45 * A(f) + 0.35 * C(f) + 0.20 * R(f)
  ```
- **Blank freeform mode (`F_today` empty):**
  ```
  score(f) = 0.60 * R(f) + 0.40 * A(f)
  ```

Sort descending by `score(f)`, tie-break by `R_raw(f)` descending, then `displayName` ascending.
Take top `6` candidates, enforcing a diversity cap: at most `2` candidates per primary muscle group when >= 6 candidates exist across multiple groups, so Quick Add doesn't show 5 different bicep curls.

---

## 4. Edge Cases

| Edge case | Behaviour |
|---|---|
| Brand-new user (0 past sessions) | Candidate pool is empty. Hide the empty Quick Add section completely (or show a single subtle hint `"Quick add learns from your logged sessions"` without taking chip height), letting `"Log exercise"` take prominence. |
| All familiar exercises are already in Favorites or the session | Pool is empty; omit the Quick Add section rather than showing duplicate chips or an error-looking empty message. |
| Cardio / Warm-up only session | If active sets are strictly `CARDIO` or `WARMUP`, scope candidate pool to `CARDIO`/`WARMUP` with `R(f)` instead of locking Quick Add out. |
| Routine swapped mid-session | `F_today` uses `selectedExercises` (post-swap), so swapping an exercise immediately excludes the new family and updates `M_today`. |
| User logs a new set during freeform session | `F_today` transitions from empty to non-empty; Quick Add smoothly pivots from "fresh recent openers" to "exercises that pair with what you just logged". |
| Stale 1-year-old history only | Half-life decay still keeps `R_raw(f) > 0` for all past exercises, so normalization preserves relative recency without ever dividing by zero or returning empty. |
| Equipment variant family | If user trained Barbell RDL and Dumbbell RDL, only one chip ("Romanian Deadlift") appears, opening on `lastUsedVariants[family]`. |

---

## 5. Text Sketch of the UI (Plate Colours Design System)

Follows `DESIGN.md`: no red (red is action only), Plate Colours region dots (`regionColor`), `CardFill` / `Hairline`, JetBrains Mono eyebrows, Manrope names.

```text
QUICK ADD  ·  MATCHES LOWER BODY                 (EyebrowStyle, onSurfaceVariant)

[ (green dot) Leg Curl             ]  [ (green dot) Hip Thrust          ]
[ (green dot) Bulgarian Split Squat]  [ (steel dot) Hanging Leg Raise   ]
[ (steel dot) Dead Hang            ]  [ (green dot) Seated Calf Raise   ]
```

Chip anatomy:
- Container: `Surface` with `RoundedCornerShape(10.dp)`, `surfaceContainerLow` fill, `1.dp` `Hairline` border, `tactilePress(0.96f)`.
- Leading 6.dp circle tinted with `regionColor(primaryRegion)` (legs green, back blue, chest violet, shoulders yellow, arms white, core/cardio steel).
- Label: `variantIndex.displayName(exercise)` in `labelMedium`, `onSurface`, max 1 line.
- Header eyebrow dynamically states the context:
  - Routine / logged sets active: `QUICK ADD · MATCHES <DAY LABEL>` (e.g., `QUICK ADD · MATCHES LOWER BODY`)
  - Blank freeform session: `QUICK ADD · READY & RECENT`
- Tapping a chip adds the exercise to the active session and expands its logging card (same `onSelectExercise(exercise.id)` contract as today).

---

## 6. Alternatives Considered & Recommendation

### Alternative A: Purely Recent + Muscle-Filter (Simple Rule)
- **How it works**: Filter user's history to exercises logged in the last 60 days whose primary region matches today's session regions, sorted by most recently logged.
- **Pros**: Trivial to implement (~25 lines), zero weights to tune, very predictable.
- **Cons**: Fails for cross-region finishers the user regularly pairs (e.g., Dead Hang or Forearms at the end of a Lower day, or Rear Delts on Pull days); hard 60-day cutoff drops seasonal staples abruptly; no protection against showing 5 exercises for the same muscle.

### Alternative B: Composite Contextual Ranker (Muscle Alignment + Smoothed Co-occurrence + Recency Decay)
- **How it works**: The 3-signal formula in Section 3 (`0.45 * A + 0.35 * C + 0.20 * R` in context, `0.60 * R + 0.40 * A` when blank), with family deduplication, session/favorite exclusion, and a per-muscle diversity cap.
- **Pros**: Solves every observed failure mode: respects today's split while still surfacing real user pairings (like Dead Hang on leg day) via co-occurrence; smooth exponential decay avoids abrupt cutoffs; counts sessions instead of raw sets; 100% deterministic, inspectable, fast (<1 ms on-device), and trivially unit-testable.
- **Cons**: Three weights (`0.45 / 0.35 / 0.20`) and a half-life (`42d`) need sensible defaults, though all are plain constants in one pure domain file.

### Recommendation: **Alternative B**
Alternative B is still small (~90 lines of pure Kotlin in a single domain file, no DB/schema changes, no ML overhead), completely deterministic, and handles both strict split days and personal cross-region pairings (like Dead Hang or core finishers) cleanly. Once approved, implementation will be a single pure domain module + unit tests + swapping the chip row in `LogScreen.kt` and `LogViewModel.kt`.
