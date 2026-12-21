# Catalogue Duplicate Merge and Look-alike Labels Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans (inline, this session). Steps use checkbox (`- [ ]`) syntax.

**Goal:** Merge 9 duplicate catalogue exercises (keeping all history), keep old names searchable, and show a muscles/equipment subtitle on picker rows.

**Architecture:** A static `EXERCISE_MERGES` map (dropped name to kept name) drives (a) removal from the seed and catalogue, (b) a pure planner that computes the one-time data merge, applied idempotently at startup after `seedMissingExercises`, (c) a fallback in backup restore, (d) search aliases. No Room schema change.

**Tech Stack:** Kotlin, Room, DataStore, Compose, JUnit unit tests, Node catalogue scripts.

**Spec:** `docs/superpowers/specs/2026-12-21-catalogue-dedupe-and-labels-design.md`. One simplification: the map lives in Kotlin (`data/ExerciseMerges.kt`), not `catalogue/merges.json`; a test keeps it consistent with the seed.

## Global Constraints

- Branch off `fix/unslop-and-quality`: `feat/catalogue-dedupe`. Commit per task.
- Custom exercises (`isCustom = true`) are never merged or deleted.
- Final catalogue size is 839 (848 minus 9); `catalogueVersion` becomes 5. `validate-catalogue.mjs --generate` resets `catalogueVersion` to 1, so set it back to 5 in `catalogue/exercises.json` after generating.
- adb install only; the user verifies on the S23. No screenshots, no device interaction.
- No em dashes in user-facing text.

## Review Focus

- A routine already holds both dropped and kept exercise: drop the dropped link, keep the kept one's position.
- Only the dropped row exists (kept missing): rename it to the kept name instead of deleting.
- Merge runs twice (every launch): second run changes nothing.
- A user-created custom exercise that shares a dropped name: left untouched.
- Favourite is the dropped exercise: the kept one becomes a favourite.

## File Structure

- Create `data/ExerciseMerges.kt`: `EXERCISE_MERGES` map and `searchAliasesFor(keptName)`.
- Create `domain/ExerciseMergePlan.kt`: pure planner.
- Modify `data/WorkoutRepository.kt` (apply plan), `data/SetLogDao.kt`, `data/RoutineDao.kt`, `data/ExerciseDao.kt` (repoint and delete queries), `data/SettingsRepository.kt` (favourites rewrite), `ui/log/LogViewModel.kt:388` (call after seeding), `domain/BackupMerge.kt:38` (fallback), `ui/common/ExerciseListSections.kt:309` (aliases), `ui/log/LogScreen.kt` (subtitle).
- Modify `data/SeedExercises.kt`, `catalogue/exercises.json`, `BundledCatalogue.kt` (generated), `scripts/validate-catalogue.mjs:72`, tests `CatalogueContractTest.kt:18`, `CatalogueRepositoryTest.kt:12-13`.

---

### Task 1: Merge map and catalogue removal

**Files:** Create `data/ExerciseMerges.kt`, `app/src/test/.../data/ExerciseMergesTest.kt`. Modify the seed, catalogue, validator, two tests above.

**Interfaces:**
- Produces: `val EXERCISE_MERGES: Map<String, String>` (dropped to kept, the 9 pairs in the spec); `fun searchAliasesFor(keptName: String): List<String>` (dropped names whose kept name matches).

- [ ] **Step 1: Write `ExerciseMergesTest`.** `everyKeptNameIsInSeed` (all values in `SEED_EXERCISES` names), `noDroppedNameIsInSeedOrSeedRoutines` (no key in `SEED_EXERCISES` names or any `ALL_SEED_ROUTINES.exerciseNames`), `searchAliasesForRearDeltFlyContainsReverseFly`. Run: `.\gradlew.bat testDebugUnitTest --tests "*ExerciseMergesTest"`. Expected: FAIL (no file).
- [ ] **Step 2: Create `ExerciseMerges.kt`** with the map (spec table) and `searchAliasesFor`.
- [ ] **Step 3: Remove the 9 dropped entries from `SeedExercises.kt`**, run `node scripts/validate-catalogue.mjs --generate --allow-incomplete`, set `catalogueVersion` to 5 in `catalogue/exercises.json`, then `node scripts/generate-catalogue-kotlin.mjs`.
- [ ] **Step 4: Change 848 to 839** in `validate-catalogue.mjs`, `CatalogueContractTest`, `CatalogueRepositoryTest`.
- [ ] **Step 5: Run** `.\gradlew.bat testDebugUnitTest`. Expected: PASS.
- [ ] **Step 6: Commit** `feat(catalogue): drop 9 duplicate exercises, catalogue v5`.

### Task 2: Pure merge planner

**Files:** Create `domain/ExerciseMergePlan.kt`, `app/src/test/.../domain/ExerciseMergePlanTest.kt`.

**Interfaces:**
- Consumes: `Exercise`, `RoutineExercise`, `EXERCISE_MERGES`.
- Produces: `data class ExerciseMergePlan(val setLogRepoints: Map<Long, Long>, val routineLinkRepoints: List<Pair<Long, Long>> /* link id to new exerciseId */, val routineLinkDeletes: List<Long>, val favouriteRepoints: Map<Long, Long>, val exerciseDeletes: List<Long>, val exerciseRenames: Map<Long, String>)` and `fun planExerciseMerges(exercises: List<Exercise>, links: List<RoutineExercise>, merges: Map<String, String>): ExerciseMergePlan`.

- [ ] **Step 1: Write tests** named for the five Review Focus lines plus `repointsSetsAndLinks` (dropped id 1 to kept id 2) and `emptyPlanWhenNothingToMerge`; assert exact plan fields.
- [ ] **Step 2: Run, expect FAIL. Step 3: Implement** `planExerciseMerges` (match by exact name, skip `isCustom`, kept missing means rename, link whose routine already has kept means delete, favourites map equals set repoints). **Step 4: Run, expect PASS. Step 5: Commit** `feat(domain): plan duplicate exercise merges`.

### Task 3: Apply the plan at startup

**Files:** Modify `SetLogDao.kt` (`@Query("UPDATE set_logs SET exerciseId = :to WHERE exerciseId = :from") suspend fun repoint(from: Long, to: Long)`, plus `idsForExercise(id): List<Long>`), `RoutineDao.kt` (`repointLink(linkId, to)`, `deleteLink(linkId)`), `ExerciseDao.kt` (`deleteById(id)`), `SettingsRepository.kt` (`suspend fun repointFavouriteExercises(map: Map<Long, Long>)`), `WorkoutRepository.kt` (`suspend fun mergeDuplicateExercises(merges: Map<String, String> = EXERCISE_MERGES)`), `LogViewModel.kt:388` (call right after `seedMissingExercises`, before `seedMissingRoutines`).

- [ ] **Step 1:** Add the DAO queries and `repointFavouriteExercises` (replace ids in `FAVORITE_EXERCISE_IDS_KEY`).
- [ ] **Step 2:** `mergeDuplicateExercises` reads exercises and links once, calls `planExerciseMerges`, applies everything in one `db.withTransaction` (set repoints, link repoints/deletes, renames via `updateAll`, deletes), then `markPending("set_log", id)` for each moved set and `markDeleted("exercise", id)` for deleted rows; favourites updated after the transaction.
- [ ] **Step 3:** Compile and run `.\gradlew.bat testDebugUnitTest`. Expected: PASS.
- [ ] **Step 4: Commit** `feat(data): merge duplicate exercises at startup`.

### Task 4: Backup restore fallback and search aliases

**Files:** Modify `domain/BackupMerge.kt:38`, `ui/common/ExerciseListSections.kt:309`; tests `BackupMergeTest` (existing file, extend) and `ExerciseSearchTest`.

- [ ] **Step 1: Tests:** a backup set logged under "Reverse Fly" resolves to the live "Rear Delt Fly" id; `boundedExerciseSearch(listOf(rearDeltFly), "reverse fly")` returns Rear Delt Fly.
- [ ] **Step 2: Run, expect FAIL. Step 3: Implement:** in `resolveLiveExerciseId`, after the name lookup, retry with `EXERCISE_MERGES[backupExercise.name]`; in `boundedExerciseSearch`, also match `searchAliasesFor(it.name)` using the existing `normalizeForSearch`. **Step 4: Run, expect PASS. Step 5: Commit** `feat: old exercise names still restore and search`.

### Task 5: Picker subtitle

**Files:** Modify `ui/log/LogScreen.kt` (`ExercisePickerRow`, `ExerciseRowHeader`), a small pure helper `ui/log/ExerciseSubtitle.kt` with test.

**Interfaces:**
- Produces: `fun exerciseSubtitle(guidance: ExerciseGuidance?, exercise: Exercise): String` returning `"<top 2 muscle labels> · <equipment joined by ' + '>"`, or muscles only when equipment is empty or `"appropriate resistance"`.

- [ ] **Step 1: Test** `exerciseSubtitle` for Hyperextension ("Lower back, glutes · bodyweight" shape) and a null guidance (muscles only).
- [ ] **Step 2: Run, expect FAIL. Step 3: Implement** the helper and thread `guidanceByKey[exercise.catalogueKey]` from `LogViewModel.guidanceByKey` into `ExerciseRowHeader` as a quiet `labelSmall` second line in `onSurfaceVariant`, collapsed rows only. **Step 4: Run tests, expect PASS. Step 5: Commit** `feat(log): muscles and equipment subtitle on picker rows`.

### Task 6: Full verification

- [ ] **Step 1:** `.\gradlew.bat testDebugUnitTest` then `.\gradlew.bat installDebug`. Expected: BUILD SUCCESSFUL, installed on SM-S918B.
- [ ] **Step 2:** Update the vault TimeGo notes (06 Decisions, 05 Verification, 20 Backlog) per the vault checklist, then hand off to the user for on-device verification of the picker subtitles and merged exercises.
