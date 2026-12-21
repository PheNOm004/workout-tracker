# Exercise alternatives (program-level swaps)

Date: 2026-12-21. Status: built on `feat/exercise-alternatives` (user approved building from this doc on 2026-12-21). Deviations: alternatives ship as a generated static map (`BundledAlternatives.kt`), not a Room column, so there is no migration and the catalogue version stays 5; the stall nudge reuses the existing `plateauStatus` (PLATEAUING or REGRESSING); the "user taps skip" trigger is not built because the app has no per-exercise skip action (the rest bar Skip only ends rest). Builds on the 2026-12-18 "Similar exercise swaps" decision in the vault (`Projects/TimeGo/20 Backlog and Ideas.md`).

## Intent

Every catalogue exercise ships with 3-4 curated alternatives. In logging, the user can swap an exercise for one of its alternatives at any time, whether or not they follow variation cycling. Programs benefit directly: any program exercise can be substituted without leaving the workout.

Why: equipment is taken or missing, a lift stalls, or the user wants variety. Research (Kassiano et al. 2022; Baz-Valle et al. 2019) supports systematic variation with a different stimulus and warns against frequent random or redundant swapping. The user wants the convenience of a one-time, heavy, offline computation rather than runtime logic.

## Goals

- All 848 catalogue exercises carry `alternativeKeys` (3-4 each; fewer only where the catalogue genuinely has no suitable match, flagged in the review).
- Swap icon beside the exercise name in logging opens a bottom sheet listing the alternatives.
- Swapping carries history: sets logged under the alternative count toward the original's movement group (see Open design points).
- Alternatives are reviewed by hand (by Claude, in batches) and marked reviewed.

## Non-goals

- No automatic block cycling or scheduled rotation in this change (variation cycling stays a later feature that can reuse these lists).
- No "rack is taken" session-only mode; this swap is a real substitution.
- Custom exercises (no `catalogueKey`) get no alternatives.
- No runtime similarity computation.

## Anti-goals

- A twin counts as a failure: an alternative that gives the same stimulus (same muscles, same equipment, same angle) defeats the purpose.
- Crowding the logging screen: the icon is the only permanent addition. The stall nudge is quiet and only appears after 2-3 stalled sessions or a skip tap.

## Constraints

- Catalogue source is `catalogue/exercises.json`, rendered by `scripts/generate-catalogue-kotlin.mjs` into `BundledCatalogue.kt` (generated, never hand-edited). It has 848 entries; 137 have easier/harder variation links.
- `ExerciseGuidance` is a Room entity; a new field needs a Room migration. `CatalogueRepository` re-seeds when `dao.newestVersion() < BUNDLED_CATALOGUE_VERSION`, so bumping the version 4 to 5 refreshes the rows.
- `MovementPattern` (domain/ai) has 9 coarse values (one `KNEE_DOMINANT`), too coarse for "squat group". Exercises carry `muscleGroups`, `muscleWeights` and `equipment` in the catalogue instead.
- `Exercise.catalogueKey` links a user's seeded exercise to its catalogue row.
- Backup, sync and `validate-catalogue.mjs` must accept the new field.

## Approaches considered

- A. Script only: generator ranks and writes alternatives; unreviewed. Rejected: 848 unchecked lists would ship odd pairs.
- B. Script shortlist, then reviewed by hand in batches. **Chosen by the user.**
- C. All 848 lists hand-written, no script. Rejected: B reaches the same quality for less work.

## Design

1. **Shortlist script** (`scripts/rank-alternatives.mjs`): for each exercise, score every other exercise by weighted muscle overlap (`muscleWeights`, default 100), same `category` and `loggingType`, and require a different stimulus: differ in equipment or in an angle or position cue in the name (incline, decline, close grip, single-arm, and similar). Exclude the exercise's own easier/harder chain only if it is a plain progression twin; otherwise keep them (a harder variation is a legitimate alternative). Output a top-8 candidate list per exercise to a review file.
2. **Review pass:** Claude reviews the candidates in batches, picks 3-4 per exercise, replaces weak ones, and records the result in `catalogue/exercises.json` as `alternativeKeys`. Flag exercises with no good match.
3. **Catalogue pipeline:** add `alternativeKeys: List<String>` to `ExerciseGuidance`, emit it in `generate-catalogue-kotlin.mjs`, extend `validate-catalogue.mjs` (keys exist, no self-reference, 3-4 entries or an explicit exemption, no duplicates), bump `catalogueVersion` to 5, add a Room migration for the new column.
4. **Swap sheet:** a swap icon in the logging exercise header opens a bottom sheet of the alternatives (name, equipment, primary muscles). Choosing one replaces the exercise in the current session and logs sets under the alternative.
5. **Quiet nudge:** one line under the exercise only when it stalls 2-3 sessions or the user taps skip; tapping it opens the same sheet.

## Open design points (builder settles, flagged)

- **History carry-over:** requirement is that history survives a swap. Mechanism is the builder's call (a shared group key derived from the catalogue, versus linking sessions to the original exercise). Check how `LogViewModel` and `ProgressionRecommender` read history first.
- **Saved routine (decided by user, 2026-12-21):** a swap during active logging is session-only and never edits the saved routine or program. A permanent swap is done from the program/routine settings (routine editor), not from logging. The swap keeps the original exercise's position (`orderIndex`) in the session. Routine exercise order is already honoured: `RoutineDao` sorts by `orderIndex`, seeding writes the seed list order, and `LogViewModel` sorts links by `orderIndex`.
- **Stall definition:** reuse whatever `ProgressionRecommender` already considers a stall; do not invent a second one.
- **Sheet when no alternatives:** hide the icon for custom exercises.

## Out of scope for the plan

Variation cycling by 6-8 week block, programs UI for choosing alternatives ahead of time, Play release.

## Verification

Catalogue validator green; unit tests for the ranker's different-stimulus rule and the validator; migration test; adb install only, user verifies on device.
