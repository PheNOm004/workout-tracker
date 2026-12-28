# TimeGo Panels & Motion Upgrade Proposal

**Date:** 2026-12-28
**Branch:** `design/panels-motion` (proposal only — no `app/` edits)
**Design System:** Plate Colours (`DESIGN.md`, `PRODUCT.md`, `ui/theme/Color.kt`, `Shapes.kt`, `Motion.kt`)
**Constraints:** No new dependencies; red reserved for actions only; frosted glass strictly limited to bottom dock, rest timer (bar/chip), and Progress segment selector; preserve recent Log/Progress scroll smoothness work (`bd0acb7`, `421aec3`, `e5ecc89`, `85145a1`).

---

## Executive Summary & Ranking Matrix

TimeGo's Plate Colours foundation is already strong: `TimeGoMotion` defines a coherent spring vocabulary, `G2RoundedCornerShape` gives cards smooth continuous corners, `TactilePress` animates in the RenderNode layer without recomposition, and `Glass.kt` unifies Haze blur radius (`11.dp`) and tint (`34%`).

Auditing the live Compose code reveals **10 targeted weaknesses** where panels or transitions either break the documented design contract (spring-driven alpha, red in loading skeletons, G1 corners on frosted panels), double-animate layout (`RestTimerBar`), or leave jarring instant snaps (`StatTile(inline = true)`, `RecordsCard`, `ExpandableCard`, `TimeGoDialog` scrim mismatch, `MuscleSetSummaryCard`).

| Rank | Upgrade | Scope | Impact | Effort | Size | Perf Risk |
|---:|---|---|---|---|:---:|---|
| 1 | Motion contract fixes & `LocalReducedMotion` gate | Global (`Motion.kt`, `Theme.kt`, transitions) | High | Low | **S** | Positive (fewer frames) |
| 2 | Modal surface grammar: sheet top rim, dialog scrim sync & button gap | `TimeGoSheet.kt`, `TimeGoDialog.kt` | High | Low | **S** | Low |
| 3 | Unified G2 squircle geometry & 1 dp calibrated rim on all frosted panels | Dock, Rest bar, Progress selector (`Glass.kt`) | High | Low | **S** | Negligible |
| 4 | Context-aware Rest Timer transitions & single-driver expand | `TimeGoNavHost.kt`, `RestTimerBar.kt` | High | Med | **M** | Positive (removes double height anim) |
| 5 | Progress `StatTile(inline)` odometer & `RecordsCard` spring expand | `WorkoutHistoryDialog.kt`, `ProgressScreen.kt`, `RecordsCard.kt` | High | Low | **S** | Negligible |
| 6 | Bottom Dock & `PillSelector` press-pill coherence + active icon settle | `TimeGoNavHost.kt`, `PillSelector.kt` | Med-High | Low | **S** | Zero during scroll |
| 7 | Directional Exercise Performance swap & crisp `SparklineChart` reveal | `ProgressScreen.kt`, `SparklineChart.kt` | Med-High | Med | **M** | Low |
| 8 | `TrainingPulse` inset bar, green save-rim & gated `CompletedSetBadge` pop | `TrainingPulse.kt`, `ActiveWorkoutSection.kt` | Medium | Low | **S** | Positive (fewer coroutines) |
| 9 | Plate-compliant neutral skeleton shimmer & single-Canvas heatmap skeleton | `PlaceholderShimmer.kt` | Medium | Low | **S** | Positive (-125 Box nodes, 1 clock) |
| 10 | `MuscleBodyDiagram` inspect popup panel polish & tabular mono stats | `MuscleBodyDiagram.kt` | Medium | Med | **M** | Negligible |

---

## Detailed Proposals

### 1. Motion Contract Fixes & First-Class `LocalReducedMotion` Gate

- **Size:** `S` | **Impact:** High | **Effort:** Low
- **What it looks like now:**
  - `TimeGoMotion.contentEnter` (`ui/theme/Motion.kt:36`) is a **spring** (`dampingRatio = 0.85f, stiffness = StiffnessMediumLow`), yet it is passed to `fadeIn(...)` in `ui/TimeGoNavHost.kt:322`, `ui/progress/ProgressScreen.kt:209,346,373,774`, `ui/log/LogScreen.kt:442,467`, `ui/common/HeatmapGrid.kt:132`, and `ui/common/MuscleBodyDiagram.kt:416` — and even to `fadeOut(...)` in `HeatmapGrid.kt:133`. An underdamped spring on opacity overshoots `1.0f` (clamping early and burning frames invisibly), violating `DESIGN.md` ("Opacity uses short asymmetric tweens: decelerate in 220 ms, accelerate out 120 ms").
  - `TimeGoBottomDock` (`ui/TimeGoNavHost.kt:387-390`) calls `animateColorAsState` without an `animationSpec`, defaulting to `spring()`, which violates `DESIGN.md` ("Colour never springs (`colorFade`)").
  - `ExpandableCard` (`ui/common/ExpandableCard.kt:52`) passes `hero = expanded` directly to `SurfaceCard`, so the fill snaps instantaneously from `CardFill` to `RaisedFill` while `AnimatedVisibility` springs the body open.
  - There is no app-level reduced-motion gate: infinite shimmer (`PlaceholderShimmer.kt:54`), chart reveal (`SparklineChart.kt:67`), and pointer scale springs (`TactilePress.kt:78`) run regardless of Android's "Remove animations" / `Settings.Global.ANIMATOR_DURATION_SCALE == 0f`.
- **The change:**
  1. Replace every `fadeIn(TimeGoMotion.contentEnter)` with `fadeIn(TimeGoMotion.fadeEnter)` and `HeatmapGrid.kt:133`'s `fadeOut(glide)` with `fadeOut(TimeGoMotion.fadeExit)`.
  2. Pass `animationSpec = TimeGoMotion.colorFade` to `TimeGoBottomDock`'s `animateColorAsState`.
  3. In `ExpandableCard`, animate `containerColor` between `CardFill` and `RaisedFill` via `animateColorAsState(if (expanded) RaisedFill else CardFill, TimeGoMotion.colorFade)` and pass it to `SurfaceCard(containerColor = ...)`.
  4. Provide `LocalReducedMotion = staticCompositionLocalOf { false }` from `TimeGoTheme` (`ui/theme/Theme.kt:14`), populated from `Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f` (refreshed on `ON_RESUME`), plus helper functions in `TimeGoMotion` (`fadeOrSnap`, `expandOrSnap`, `slideOrFade`).
- **Compose APIs & motion values:**
  - `fadeEnter`: `tween(220, easing = LinearOutSlowInEasing)`; `fadeExit`: `tween(120, easing = FastOutLinearInEasing)`.
  - `colorFade`: `tween(200, easing = LinearOutSlowInEasing)`.
  - `ExpandableCard` container color: `animateColorAsState(..., TimeGoMotion.colorFade)`.
  - Reduced-motion helper: returns `snap()` for spatial springs/slides and `tween(90, LinearEasing)` for state-change fades (or `snap()` when instant).
- **Reduced-motion behaviour:** All horizontal slides (`RetainedNavContent`, `ProgressScreen`, `LogScreen`), scale bounces (`TactilePress`, `CompletedSetBadge`), and infinite loops (`PlaceholderShimmer`) degrade cleanly to instant state or 90 ms opacity cross-fade with zero translation/scale.
- **Performance risk:** **None (net positive).** Eliminates clamped overshoot frames on alpha animations; `staticCompositionLocalOf` causes zero recompositions during scroll.

---

### 2. Modal Surface Grammar: Sheet Top Rim, Dialog Scrim Sync & Action Gap

- **Size:** `S` | **Impact:** High | **Effort:** Low
- **What it looks like now:**
  - `TimeGoBottomSheet` (`ui/common/TimeGoSheet.kt:48-65`) renders `containerColor = palette.raised` (`#232529` dark / `#F4F5F7` light) with `G2RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)` and **no border**. Unlike `SurfaceCard` (`SurfaceCard.kt:40`) and `TimeGoDialog` (`TimeGoDialog.kt:142`), which both have a `1.dp Hairline` edge, bottom sheets lose edge definition against dark rubber-black (`#0E0F12`) over blurred dark cards.
  - `TimeGoDialog` (`ui/common/TimeGoDialog.kt:99-103`) animates `scrimAlphaState` with symmetric `tween(200)` while the card exits in `120 ms` (`TimeGoMotion.fadeExit`, line 136) and enters in `220 ms` (`fadeEnter`, line 132). On dismiss, the card vanishes 80 ms before the scrim clears.
  - `TimeGoDialog` (`ui/common/TimeGoDialog.kt:186-197`) places `dismissButton` and `confirmButton` in `Row(horizontalArrangement = Arrangement.End)` with **no spacing** (`Arrangement.spacedBy` is absent).
  - Sheet header styling drifts across screens: `SettingsBottomSheet.kt:111-120` uses `EyebrowStyle` + `titleLarge`, while `ExerciseDetailSheet.kt:34-35` omits the eyebrow and uses `headlineSmall`.
- **The change:**
  1. Add a `1.dp` top-rim stroke in `LocalTimeGoPalette.current.hairline` along the top G2 contour of `TimeGoBottomSheet` (clipped so side/bottom edges stay flush to the screen), and standardize the drag handle to a calibrated `36.dp × 4.dp` capsule in `outlineVariant` with `12.dp` top / `8.dp` bottom padding.
  2. Add optional `eyebrow: String? = null` and `title: String? = null` header parameters to `TimeGoBottomSheet` (matching `TimeGoDialog`), keeping existing callers source-compatible while unifying sheet headers (`EyebrowStyle` + `titleLarge` + subtle `0.5.dp Hairline` divider when scrolled).
  3. Synchronize `TimeGoDialog` scrim animation to `if (transitionState.targetState) TimeGoMotion.fadeEnter else TimeGoMotion.fadeExit` (`220 ms LinearOutSlowInEasing` in, `120 ms FastOutLinearInEasing` out) and add `horizontalArrangement = Arrangement.spacedBy(Spacing.Small, Alignment.End)` to the button row.
- **Compose APIs & motion values:**
  - `Modifier.drawWithContent` on the sheet container stroking the top G2 path with `Stroke(1.dp.toPx())` and `palette.hairline`.
  - `animateFloatAsState(targetValue = if (transitionState.targetState) 1f else 0f, animationSpec = if (transitionState.targetState) TimeGoMotion.fadeEnter else TimeGoMotion.fadeExit)`.
  - Dialog scale remains `0.92f → 1f` (`TimeGoMotion.contentEnter`: spring `0.85f / StiffnessMediumLow`) in, `1f → 0.96f` (`tween(120, FastOutLinearInEasing)`) out.
- **Reduced-motion behaviour:** Dialog opens/closes with `90 ms` fade-only (no `0.92f` scale); bottom sheet skips entrance overshoot via standard Material `SheetState` respect for animator scale.
- **Performance risk:** **Low.** Keep `BlurBehindWindow` (`TimeGoSheet.kt:27-39`) static per window open rather than mutating `window.attributes` every frame (WindowManager IPC per frame causes jank). One `drawPath` stroke on the sheet top rim is negligible and outside any `LazyColumn`.

---

### 3. Unified G2 Squircle Geometry & Calibrated 1 dp Rim on All Frosted Panels

- **Size:** `S` | **Impact:** High | **Effort:** Low
- **What it looks like now:**
  - Every card (`SurfaceCard.kt:34`) and sheet (`TimeGoSheet.kt:60`) uses `G2RoundedCornerShape`, but **all frosted floating panels** use standard G1 `RoundedCornerShape`:
    - `TimeGoBottomDock` (`ui/TimeGoNavHost.kt:356-357`): `RoundedCornerShape(36.dp)` outer, `RoundedCornerShape(28.dp)` inner pill.
    - `EffortPromptCard` (`ui/TimeGoNavHost.kt:255`) and `RestTimerBar` (`ui/log/RestTimerBar.kt:130`): `RoundedCornerShape(32.dp)`.
    - Progress `PillSelector` (`ui/common/PillSelector.kt:49`, `ui/progress/ProgressScreen.kt:752`): `RoundedCornerShape(22.dp)` inner, `RoundedCornerShape(32.dp)` outer.
  - Frosted border widths are inconsistent: `1.dp` default in `Glass.kt:69` (Dock, Progress selector) vs `0.5.dp` passed in `RestTimerBar.kt:130,219` and `TimeGoNavHost.kt:255`.
  - In light mode, `LightPalette.glassEdge` (`Color.kt:142`, `0x1F14161A` = 12% dark ink) fades out when white `LightSurface` cards (`#F9FAFC`) scroll behind the dock or Progress selector.
- **The change:**
  1. Replace G1 `RoundedCornerShape` on frosted rectangular/pill containers with `remember`-cached `G2RoundedCornerShape` tokens: Dock outer `32.dp` / active pill `24.dp`; Rest bar & Effort card `28.dp`; Progress selector outer `28.dp` / active pill `22.dp`. Keep `CircleShape` for `RestTimerChip` (true circular orb).
  2. Standardize `borderWidth = 1.dp` across all frosted panels so dock, rest bar, rest chip, and Progress selector read as one calibrated glass material (`DESIGN.md`).
  3. Add a subtle inner top-edge highlight inside `Modifier.frosted()` (`Glass.kt:69-85`): a `1.dp` top-weighted linear vertical brush (`onSurface 10% → 0%` in dark; `Color.White 55% → 0%` in light) composited onto the border stroke — keeping zero drop shadows while separating frosted panels cleanly over scrolling chalk/rubber cards.
- **Compose APIs & motion values:**
  - `private val DockShape = G2RoundedCornerShape(32.dp)`, `private val DockPillShape = G2RoundedCornerShape(24.dp)`, `private val FloatingBarShape = G2RoundedCornerShape(28.dp)` (top-level `val`s so `G2RoundedCornerShape` is never reallocated).
  - `Modifier.border(width = 1.dp, brush = Brush.verticalGradient(...), shape = shape)` inside `Modifier.frosted()`.
- **Reduced-motion behaviour:** Purely static geometry/surface treatment; unaffected by reduced motion.
- **Performance risk:** **Negligible.** Top-level `G2RoundedCornerShape` instances allow Compose to cache the `Outline` per size; no extra Haze blur passes or `CompositingStrategy.Offscreen` layers are added.

---

### 4. Context-Aware Rest Timer Entry, Container Morph & Single-Driver Expand

- **Size:** `M` | **Impact:** High | **Effort:** Medium
- **What it looks like now:**
  - `RestTimerOverlay` (`ui/TimeGoNavHost.kt:287-300`) uses a single `AnimatedContent` spec for every transition (`Hidden ↔ Bar`, `Hidden ↔ Chip`, `Chip ↔ Bar`): `scaleIn(0.7f, TransformOrigin(0f, 1f)) + fadeIn`. When a set is logged on the Log tab (`Hidden → Bar`), the full-width bar scales awkwardly out of the bottom-left corner instead of lifting from bottom-center above the dock. When expanding `Chip → Bar` off-Log, two frosted surfaces cross-fade over each other, causing brief double-blur ghosting.
  - `RestTimerBar` (`ui/log/RestTimerBar.kt:131` and `:163`) applies **both** `.animateContentSize(TimeGoMotion.expandEnter)` on the outer `Column` **and** an unconfigured `AnimatedVisibility(visible = expanded)` on the `-15s / +15s` row — double-animating height with mismatched specs.
  - `RestRing` (`ui/log/RestTimerBar.kt:85`) snaps `ringColor` from `PlateBlue` to `PlateYellow` when `over` flips true.
- **The change:**
  1. Branch `RestTimerOverlay`'s `transitionSpec` by `(initialState, targetState)`:
     - `Hidden ↔ Bar` (on Log): vertical lift from bottom-center — `slideInVertically(TimeGoMotion.navigationInOffset) { it / 2 } + fadeIn(TimeGoMotion.fadeEnter)` / `slideOutVertically(TimeGoMotion.navigationOutOffset) { it / 2 } + fadeOut(TimeGoMotion.fadeExit)`.
     - `Hidden ↔ Chip`: centered pop — `scaleIn(TimeGoMotion.contentEnter, 0.82f, TransformOrigin.Center) + fadeIn(TimeGoMotion.fadeEnter)` / `scaleOut(TimeGoMotion.contentExit, 0.82f, TransformOrigin.Center) + fadeOut(TimeGoMotion.fadeExit)`.
     - `Chip ↔ Bar`: single frosted container morphing width/corner-radius via `animateDpAsState` (`spring(dampingRatio = 0.85f, stiffness = StiffnessMediumLow)`) with cross-faded inner content (`fadeEnter`/`fadeExit`), so the glass surface itself smoothly stretches from the `56.dp` circle to the full bar without double-blurring.
  2. Remove `.animateContentSize(...)` from `RestTimerBar.kt:131` and configure `AnimatedVisibility(visible = expanded)` with `expandVertically(TimeGoMotion.expandEnter) + fadeIn(TimeGoMotion.fadeEnter)` and `shrinkVertically(TimeGoMotion.expandExit) + fadeOut(TimeGoMotion.fadeExit)` (single height driver).
  3. Animate `RestRing` color (`PlateBlue → PlateYellow`) with `animateColorAsState(..., TimeGoMotion.colorFade)` and trigger a one-shot ring settle (`1.0f → 1.06f → 1.0f` via `Animatable` + `TimeGoMotion.settle`) in `graphicsLayer` when `over` transitions `false → true`.
- **Compose APIs & motion values:**
  - `AnimatedContent` with state-branched `transitionSpec`, or `SharedTransitionLayout` / single-container `animateDpAsState` (`dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow`).
  - `RestRing` color: `TimeGoMotion.colorFade` (`200 ms LinearOutSlowInEasing`); zero-crossing settle: `TimeGoMotion.settle` (`dampingRatio = 0.7f, stiffness = StiffnessLow`).
- **Reduced-motion behaviour:** All `Hidden / Chip / Bar` transitions collapse to `90 ms` crossfade; `RestRing` keeps the `colorFade` to `PlateYellow` without the `1.06f` scale pop.
- **Performance risk:** **Positive.** Removing redundant `animateContentSize` eliminates duplicate measure/layout passes on expand; single-container morph avoids running two simultaneous Haze `hazeEffect` nodes during `Chip ↔ Bar`.

---

### 5. Progress `StatTile(inline)` Odometer & `RecordsCard` Spring Expand

- **Size:** `S` | **Impact:** High | **Effort:** Low
- **What it looks like now:**
  - The 2×2 summary grid on Progress (`ui/progress/ProgressScreen.kt:303-310`) uses `StatTile(..., inline = true)` (`ui/common/WorkoutHistoryDialog.kt:478-488`). Unlike the stacked `StatTile` branch (`:496-515`), `inline = true` omits `AnimatedContent` — so tapping timeframe chips (`7d / 30d / 90d / All`) smoothly springs the `MuscleBodyDiagram` heat colors while the four summary numbers directly underneath snap abruptly.
  - Those 4 tiles are tappable (`ProgressScreen.kt:296`, opens `PeriodBreakdownDialog`), yet they have no `tactilePress()` and no visual tap cue.
  - `RecordsCard` (`ui/progress/RecordsCard.kt:48-61`) toggles between 6 PRs and all PRs via a plain `if (showAll)`, causing an instant layout jump in the Progress `LazyColumn`.
- **The change:**
  1. Add directional `AnimatedContent` to `StatTile(inline = true)` matching the stacked variant (`slideInVertically(navigationInOffset) { ±it / 2 } + fadeIn(fadeEnter)` togetherWith `slideOutVertically(navigationOutOffset) { ∓it / 2 } + fadeOut(fadeExit)`), with `SizeTransform(clip = true)` so numbers roll cleanly inside the fixed row height.
  2. Apply `Modifier.tactilePress(0.97f)` on the interactive 2×2 summary tiles and add a subtle `Period breakdown ›` affordance or compact `14.dp` muted chevron on the section/tiles so tapability is discoverable without adding red clutter.
  3. Split `RecordsCard` into the always-visible first 6 items plus `AnimatedExpand(visible = showAll)` (`ui/common/AnimatedExpand.kt:16`) for the remaining chunked pairs, reusing `TimeGoMotion.expandEnter` / `expandExit`.
- **Compose APIs & motion values:**
  - `AnimatedContent` + `slideInVertically(TimeGoMotion.navigationInOffset)` + `fadeIn(TimeGoMotion.fadeEnter)` / `fadeOut(TimeGoMotion.fadeExit)`.
  - `AnimatedExpand` (`expandEnter`: spring `0.9f / StiffnessMediumLow`; `expandExit`: spring `1f / StiffnessMedium`).
  - `tactilePress(pressedScale = 0.97f)` (RenderNode-only).
- **Reduced-motion behaviour:** `StatTile` swaps values with `90 ms` crossfade (no vertical slide); `RecordsCard` expands/collapses immediately with `snap()`.
- **Performance risk:** **Negligible.** Only animates on explicit chip tap or "Show all" tap; zero cost during `LazyColumn` scroll.

---

### 6. Bottom Dock & `PillSelector` Press-Pill Coherence + Active Icon Settle

- **Size:** `S` | **Impact:** Medium-High | **Effort:** Low
- **What it looks like now:**
  - In `TimeGoBottomDock` (`ui/TimeGoNavHost.kt:372-415`) and `PillSelector` (`ui/common/PillSelector.kt:55-84`), the sliding red-tinted active pill is a sibling `Box` behind the `Row` of tabs, while `.tactilePress(0.94f / 0.96f)` is attached to each tab item. Pressing the **already-active** tab scales the icon/text down while the red pill frame behind it stays rigid — creating a subtle visual shear.
  - Switching tabs only slides the pill and changes tint (which currently springs by mistake on Dock); the newly selected icon has no subtle physical settle to confirm the tap.
- **The change:**
  1. Suppress redundant scale-down on the already-selected tab (or share a `pressedTabIndex` float so the active pill and its label scale together at `0.97f`), keeping `tactilePress(0.94f)` crisp on inactive tabs.
  2. When a tab becomes selected, run a one-shot draw-phase icon settle (`1.0f → 1.10f → 1.0f` via `Animatable` + `TimeGoMotion.rotate`, `dampingRatio = 0.8f, stiffness = StiffnessMedium`) inside `Modifier.graphicsLayer`, and dim inactive icons slightly (`0.80f` alpha) for faster scanning in bright gym light.
  3. Keep `indicatorX` spring (`dampingRatio = 0.8f, stiffness = StiffnessMediumLow`) and fix Dock `contentColor` to `TimeGoMotion.colorFade` (already done in `PillSelector.kt:67`).
- **Compose APIs & motion values:**
  - `LaunchedEffect(isSelected)` driving `Animatable(1f)` → `1.10f` (`tween(70, LinearOutSlowInEasing)`) → `1.0f` (`TimeGoMotion.rotate`), read exclusively inside `Modifier.graphicsLayer { scaleX = s; scaleY = s }`.
- **Reduced-motion behaviour:** `indicatorX` snaps to the new tab (`snap()`); icon scale settle is skipped; `colorFade` transitions cleanly in `90 ms`.
- **Performance risk:** **Zero during scroll.** Draw-phase `graphicsLayer` mutation triggers zero recomposition and zero layout passes.

---

### 7. Directional Exercise Performance Swap & Crisp `SparklineChart` Reveal

- **Size:** `M` | **Impact:** Medium-High | **Effort:** Medium
- **What it looks like now:**
  - Swiping `HorizontalWheelPicker` (`ui/progress/ProgressScreen.kt:361-375`) swaps the PR card (`exercisePerformanceTransition`, `:371`) and `AnimatedStrengthCurve` (`:771`) with an omnidirectional cross-fade (`fadeIn(contentEnter) togetherWith fadeOut(contentExit)`), disconnecting the panel from the wheel's left/right swipe direction.
  - `SparklineChart` (`ui/common/SparklineChart.kt:67-70`) animates `reveal` with `spring(dampingRatio = 1f, stiffness = Spring.StiffnessVeryLow)` (~750–900 ms tail), feeling sluggish when flipping through exercises, and pops the latest-point value tag in abruptly at `revealValue > 0.97f` (`SparklineChart.kt:211`).
- **The change:**
  1. Track the previous exercise index and pass a directional micro-slide (`±16.dp` via `slideInHorizontally(TimeGoMotion.navigationInOffset)` + `fadeIn(TimeGoMotion.fadeEnter)` / `slideOutHorizontally(TimeGoMotion.navigationOutOffset)` + `fadeOut(TimeGoMotion.fadeExit)`) to `exercisePerformanceTransition` and `AnimatedStrengthCurve`.
  2. Tighten `SparklineChart` reveal to `tween(durationMillis = 360, easing = LinearOutSlowInEasing)` so the curve draws crisply in under 0.4 s, and smoothly ramp the latest-point halo/tag alpha over `revealValue in 0.82f..1.0f` (`val tagAlpha = ((revealValue - 0.82f) / 0.18f).coerceIn(0f, 1f)`) instead of a hard boolean pop at `0.97f`.
- **Compose APIs & motion values:**
  - `AnimatedContent` directional slide: `±16.dp` (`navigationInOffset` / `navigationOutOffset`), alpha `fadeEnter` (220 ms) / `fadeExit` (120 ms).
  - `SparklineChart` reveal: `tween(360, easing = LinearOutSlowInEasing)`; tag fade derived from `reveal.value` inside `onDrawBehind` (no extra `Animatable`).
- **Reduced-motion behaviour:** `SparklineChart` snaps `reveal.snapTo(1f)` immediately (no left-to-right sweep); exercise panel swaps with `90 ms` fade-only.
- **Performance risk:** **Low.** `SparklineChart` already uses `drawWithCache`; deriving `tagAlpha` from `reveal.value` adds zero allocations and runs only when the user changes exercises.

---

### 8. Active Exercise Panel Hierarchy: Inset `TrainingPulse`, Green Save-Rim & Gated Badge Pop

- **Size:** `S` | **Impact:** Medium | **Effort:** Low
- **What it looks like now:**
  - `TrainingPulse` (`ui/common/TrainingPulse.kt:50-56`) draws a full-height `drawRect(color = primaryColor, size = Size(barWidthPx, size.height))` along the left edge of active exercise cards. Because `SurfaceCard` clips to `G2RoundedCornerShape(24.dp)`, the top and bottom ends of the bar get sliced into sharp wedges by the corner curve. When a set is saved, `TrainingPulse` washes the entire card in `primaryColor.copy(alpha = 0.14f)` (red over non-tappable figures).
  - `ActiveWorkoutSection` (`ui/log/ActiveWorkoutSection.kt:114`) clips inner exercise rows with G1 `RoundedCornerShape(16.dp)` inside a G2 `SurfaceCard(24.dp)`, and `CompletedSetBadge` (`ActiveWorkoutSection.kt:184-193`) runs a `0.4f → 1f` bouncy scale on **every** badge whenever the section enters composition (e.g., returning from Exercise Picker or switching tabs), making already-logged sets pop repeatedly.
- **The change:**
  1. Inset `TrainingPulse`'s active indicator bar vertically (`top = 14.dp`, `bottom = 14.dp`, `left = 4.dp`) as a rounded pill (`drawRoundRect`, `CornerRadius(barWidthPx / 2f)`) so it sits cleanly inside the `24.dp` G2 corners without clipping.
  2. Replace the full-card red wash on set-save with a crisp `1.5.dp` `PlateGreen` border pulse (`alpha: 0.75f → 0f` over `320 ms LinearOutSlowInEasing`), reinforcing `DESIGN.md` ("Green is progress and consistency; red is action only").
  3. Switch `ActiveWorkoutSection` inner rows to `G2RoundedCornerShape(16.dp)` and gate `CompletedSetBadge`'s `0.4f → 1f` pop to `set.id == latestLoggedSetId` (initializing `Animatable(1f)` for historical badges).
- **Compose APIs & motion values:**
  - `drawWithContent` with `drawRoundRect` (`TimeGoMotion.pulseWidth`: spring `0.85f / StiffnessMedium`).
  - Save confirmation rim: `Animatable(0f)` → `snapTo(0.75f)` → `animateTo(0f, tween(320, LinearOutSlowInEasing))` in `PlateGreen`.
- **Reduced-motion behaviour:** Active bar renders statically at `3.dp` without width burst; save confirmation shows a brief `200 ms` `PlateGreen` border fade; `CompletedSetBadge` appears at `1f` scale immediately.
- **Performance risk:** **Positive.** Gating `CompletedSetBadge` eliminates `N` redundant `Animatable` coroutines when returning to the active session; `TrainingPulse` stays 100% draw-phase.

---

### 9. Plate-Compliant Neutral Skeleton Shimmer & Single-Canvas Heatmap Skeleton

- **Size:** `S` | **Impact:** Medium | **Effort:** Low
- **What it looks like now:**
  - `PlaceholderShimmer.kt:67` mixes `colors.primary.copy(alpha = 0.35f)` (Action Red) into `rememberShimmerBrush()`, and `ShimmerChip(highlighted = true)` (`:112`) draws a red border on non-tappable placeholders — contradicting `DESIGN.md` ("Only tappable things are red").
  - `ShimmerLine` (`:88`) and `ShimmerChip` (`:104`) each invoke `rememberShimmerBrush()` independently, spawning ~8–12 separate `InfiniteTransition` animations per loading screen.
  - `ConsistencyHeatmapSkeleton` (`:149-165`) composes **126 individual `Box` nodes** with `.clip(CircleShape)` and `.border(...)`, even though the real `HeatmapGrid.kt:175` was specifically rewritten as a single `Canvas` for scroll/load smoothness.
- **The change:**
  1. Replace the red shimmer crest with a pure neutral Plate Colours tonal sweep: `surfaceContainer` → `surfaceContainerHighest` → `surfaceContainer` (`1200 ms`, `LinearOutSlowInEasing`), and use `Hairline` / `outlineVariant` for skeleton chip borders.
  2. Hoist a single `rememberShimmerBrush()` at the skeleton screen/section level (or provide via `LocalShimmerBrush`) so all placeholders sweep in phase from one animation clock.
  3. Render `ConsistencyHeatmapSkeleton`'s 18×7 dot matrix on a single `Canvas` (mirroring `HeatmapDotsCanvas`).
- **Compose APIs & motion values:**
  - Single `rememberInfiniteTransition` with `tween(1200, easing = LinearOutSlowInEasing)` driving a `Brush.linearGradient` over neutral container tokens.
- **Reduced-motion behaviour:** When `LocalReducedMotion.current` is `true`, `rememberShimmerBrush()` returns `SolidColor(MaterialTheme.colorScheme.surfaceContainerHigh)` — zero infinite animation, zero GPU wakeups.
- **Performance risk:** **Positive.** Cuts ~125 composable nodes and ~10 redundant `InfiniteTransition` clocks during cold-start hydration on Progress and Routines.

---

### 10. Progress `MuscleBodyDiagram` Inspect Popup Panel Polish & Tabular Mono Stats

- **Size:** `M` | **Impact:** Medium | **Effort:** Medium
- **What it looks like now:**
  - `MuscleSetSummaryCard` (`ui/common/MuscleBodyDiagram.kt:433-463`) uses `SurfaceCard(hero = true)` with the default `24.dp` card radius on a compact `240.dp` floating popup, making the corners disproportionately round.
  - `MiniStat` (`MuscleBodyDiagram.kt:458-463`) renders logged numbers (`Weight`, `Reps`, `Sets`) in `MaterialTheme.typography.titleSmall` (Manrope) instead of `LedgerFigureValue` (JetBrains Mono), violating `DESIGN.md` ("JetBrains Mono for every logged number").
  - The popup omits a region-color dot and hides `periodLabel` whenever sets exist (`MuscleBodyDiagram.kt:437-452`). Its entrance (`:416`) uses `fadeIn(TimeGoMotion.contentEnter)` (spring alpha) with a centered `scaleIn(0.9f)` regardless of whether the popup placed above or below the tapped muscle.
- **The change:**
  1. Tighten `MuscleSetSummaryCard` to `SurfaceCard(hero = true, cornerRadius = 16.dp)`, add an `8.dp` `CircleShape` dot in `muscleGroupColor(group.name, ...)` beside the muscle name, and display `periodLabel` in `EyebrowStyle` uppercase (`onSurfaceVariant`) above the name.
  2. Switch `MiniStat` values to `LedgerFigureValue.copy(fontSize = 16.sp)` (JetBrains Mono) so numbers align with the rest of the Progress screen.
  3. Fix popup entrance to `fadeIn(TimeGoMotion.fadeEnter) + scaleIn(TimeGoMotion.contentEnter, initialScale = 0.92f, transformOrigin = origin)` where `origin` points toward the tapped muscle (`TransformOrigin(0.5f, 1f)` when placed above, `TransformOrigin(0.5f, 0f)` when placed below).
- **Compose APIs & motion values:**
  - `fadeIn(TimeGoMotion.fadeEnter)` (220 ms `LinearOutSlowInEasing`) + `scaleIn(TimeGoMotion.contentEnter, 0.92f, origin)` / `fadeOut(TimeGoMotion.fadeExit)` (120 ms `FastOutLinearInEasing`) + `scaleOut(TimeGoMotion.contentExit, 0.96f, origin)`.
- **Reduced-motion behaviour:** `90 ms` opacity crossfade with no `scaleIn`/`scaleOut`.
- **Performance risk:** **Negligible.** Only composed while the user explicitly inspects a muscle group; never active during scroll.

---

## Open Questions for Owner Sign-Off

1. **Rest Timer Chip ↔ Bar morph (`#4`):** Do you prefer a single-container `animateDpAsState` width/radius morph (zero new APIs, guaranteed single Haze blur pass) or Compose's experimental `SharedTransitionLayout`? Recommendation: **single-container `animateDpAsState`** for stability and single Haze pass.
2. **Active-set save feedback color (`#8`):** Replacing the red full-card wash in `TrainingPulse` with a `PlateGreen` `1.5.dp` border pulse aligns strictly with "red = action, green = progress". Confirm you want green for save confirmation while keeping the left active-exercise bar in `PlateRed` (or should the active bar be `PlateBlue` since it is a status indicator, not tappable?).
3. **Sheet header unification (`#2`):** Adding optional `eyebrow` + `title` to `TimeGoBottomSheet` is non-breaking; should `ExerciseDetailSheet` and `SwapExerciseSheet` adopt the `EyebrowStyle` header right away or keep their current custom headers?
4. **Interactive preview:** See [panels-motion-preview.html](panels-motion-preview.html) for an offline side-by-side interactive comparison of the top 6 items at phone width (`390 px`), with real `DarkPalette` / `LightPalette` tokens, light/dark toggle, replay controls, and `prefers-reduced-motion` toggle + OS fallback.
