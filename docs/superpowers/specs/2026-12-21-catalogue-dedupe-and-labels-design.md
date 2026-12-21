# Catalogue duplicate merge and look-alike labels

Date: 2026-12-21. Size: small change (update-only; online catalogue is a later, separate project).

## Why

Near-identical exercise names caused mislogs (Hyperextension vs Reverse Crunch, T-Bar Row vs Chest-Supported T-Bar Row, Rear Delt Fly vs Reverse Fly). The root cause was the user not being able to tell the entries apart in the picker. The catalogue also holds true duplicates.

## Goals

- Merge true duplicates into one entry each, keeping all logged history, routine entries and favourites.
- Keep dropped names searchable (alias) so nobody loses an exercise they remember by the old name.
- Make look-alikes distinguishable in the picker with a quiet subtitle (primary muscles and equipment from the catalogue).

## Non-goals

- No online/remote catalogue (later project).
- No merging of legitimately different variants (grip, angle, equipment): Prone Trap Raise vs Prone Trap 3 Raise, both Machine Lat Pulldowns, Cross-Body curls, seated vs standing Dumbbell Shoulder Press, T-Bar Row vs Chest-Supported T-Bar Row, Hyperextension vs Reverse Hyperextension stay separate.
- Custom exercises are never merged.

## Merge map (dropped to kept) -- Claude's calls, user may veto

| Dropped | Kept |
|---|---|
| Machine Incline Press | Incline Machine Press |
| Incline Smith Machine Press | Smith Machine Incline Press |
| Smith Machine Incline Bench Press | Smith Machine Incline Press |
| Cable Bicep Curl | Cable Curl |
| Cable Overhead Triceps Extension | Cable Overhead Tricep Extension |
| Bayesian Curl | Bayesian Cable Curl |
| Cable Rope Hammer Curl | Rope Hammer Curl |
| Bodyweight Single-Leg Calf Raise | Single-Leg Calf Raise |
| Reverse Fly | Rear Delt Fly |

No seeded routine references a dropped name (checked in `SeedRoutines.kt`).

## Approach (update-only, no Room schema change)

1. `catalogue/exercises.json` and `SeedExercises.kt` drop the merged entries; `catalogue/merges.json` holds the map, and the generator emits it as Kotlin (`EXERCISE_MERGES`) next to `BundledCatalogue.kt`. Bump `catalogueVersion` to 5.
2. A one-time, idempotent merge runs in the existing seeding step in `WorkoutRepository`, in one transaction: for each pair where both rows exist and the dropped one is not custom, repoint `set_logs.exerciseId` and `routine_exercises.exerciseId` (if a routine already holds the kept exercise, delete the dropped link instead), rewrite the favourites set in `SettingsRepository`, delete the dropped row, and mark touched rows pending for sync. A dropped row with no kept row is renamed to the kept name.
3. Backup restore (`BackupMerge.resolveLiveExerciseId`) falls back through the merge map so old backups still import.
4. Search: `boundedExerciseSearch` also matches the dropped names (alias map from `EXERCISE_MERGES`).
5. Picker subtitle: muscles and equipment from `ExerciseGuidance` via `catalogueKey`, shown as a quiet second line on collapsed picker rows.

## Risks and checks

- Sync identity uses `catalogueKey`; a remote document keyed to a dropped key must resolve through the merge map (check `SyncPayloadFactory` and the pull path).
- Unit tests: merge repoints sets, routines and favourites; is idempotent; skips custom; handles a routine holding both. Catalogue validator accepts the new file and no seed or routine references a dropped name.
- Verification: adb install only; user checks the picker on the S23.
