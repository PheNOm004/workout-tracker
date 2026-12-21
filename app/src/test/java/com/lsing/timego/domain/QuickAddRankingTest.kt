package com.lsing.timego.domain

import com.lsing.timego.data.Exercise
import com.lsing.timego.data.ExerciseCategory
import com.lsing.timego.data.LoggingType
import com.lsing.timego.data.MuscleGroup
import com.lsing.timego.data.SetLog
import com.lsing.timego.data.WorkoutSession
import com.lsing.timego.data.guidance.VariantMember
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class QuickAddRankingTest {
    private val today = LocalDate.of(2026, 12, 22)

    private fun exercise(
        id: Long,
        name: String,
        muscles: List<MuscleGroup>,
        catalogueKey: String? = null,
        category: ExerciseCategory = ExerciseCategory.STRENGTH,
        loggingType: LoggingType = LoggingType.WEIGHT_REPS,
        weights: Map<String, Int> = emptyMap(),
    ) = Exercise(
        id = id,
        name = name,
        catalogueKey = catalogueKey,
        muscleGroups = muscles.map { it.name },
        isCustom = catalogueKey == null,
        category = category.name,
        loggingType = loggingType.name,
        muscleWeights = weights,
    )

    private fun session(
        id: Long,
        daysAgo: Long,
        closed: Boolean = true,
    ): WorkoutSession {
        val date = today.minusDays(daysAgo)
        val startMs = date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        return WorkoutSession(
            id = id,
            date = date,
            routineId = null,
            startEpochMillis = startMs,
            endEpochMillis = if (closed) startMs + 3_600_000L else null,
        )
    }

    private fun set(
        sessionId: Long,
        exerciseId: Long,
        daysAgo: Long = 1,
        isWarmup: Boolean = false,
        weightKg: Double = 40.0,
        reps: Int = 10,
        holdSeconds: Int? = null,
        durationMinutes: Double? = null,
    ): SetLog {
        val ts = today.minusDays(daysAgo).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        return SetLog(
            sessionId = sessionId,
            exerciseId = exerciseId,
            weightKg = weightKg,
            reps = reps,
            targetReps = reps,
            loggedAtEpochMillis = ts,
            holdSeconds = holdSeconds,
            durationMinutes = durationMinutes,
            isWarmup = isWarmup,
        )
    }

    private fun emptyVariantIndex(library: List<Exercise>): VariantIndex =
        buildVariantIndex(library, equipmentOf = { null })

    private val benchFamilyMembers: Map<String, VariantMember> = mapOf(
        "barbell_bench_press" to VariantMember("bench_press", "Bench Press", "Barbell", "barbell_bench_press"),
        "dumbbell_bench_press" to VariantMember("bench_press", "Bench Press", "Dumbbell", "barbell_bench_press"),
    )

    @Test
    fun `excludes exercises already in session or favorites and their variant families`() {
        val barbellBench = exercise(1, "Barbell Bench Press", listOf(MuscleGroup.CHEST), catalogueKey = "barbell_bench_press")
        val dumbbellBench = exercise(2, "Dumbbell Bench Press", listOf(MuscleGroup.CHEST), catalogueKey = "dumbbell_bench_press")
        val cableFly = exercise(3, "Cable Fly", listOf(MuscleGroup.CHEST), catalogueKey = "cable_fly")
        val dips = exercise(4, "Chest Dips", listOf(MuscleGroup.CHEST), catalogueKey = "chest_dips", category = ExerciseCategory.CALISTHENICS)
        val library = listOf(barbellBench, dumbbellBench, cableFly, dips)
        val variantIndex = buildVariantIndex(library, equipmentOf = { null }, members = benchFamilyMembers)

        val sessions = listOf(session(1, daysAgo = 3), session(2, daysAgo = 7))
        val sets = listOf(
            set(1, barbellBench.id, 3),
            set(1, dumbbellBench.id, 3),
            set(1, cableFly.id, 3),
            set(2, dips.id, 7),
        )

        val ranked = rankQuickAddCandidates(
            allExercises = library,
            setLogs = sets,
            sessions = sessions,
            variantIndex = variantIndex,
            lastUsedVariants = mapOf("bench_press" to dumbbellBench.id),
            sessionExerciseIds = setOf(barbellBench.id),
            favoriteExerciseIds = setOf(cableFly.id),
            lastWorkedDatesByMuscleGroup = emptyMap(),
            today = today,
        )

        assertEquals(listOf(dips.id), ranked.map { it.exercise.id })
    }

    @Test
    fun `enforces familiarity bar excluding unlogged warmup-only and active-only exercises`() {
        val logged = exercise(1, "Leg Curl", listOf(MuscleGroup.HAMSTRINGS))
        val neverLogged = exercise(2, "Hip Thrust", listOf(MuscleGroup.GLUTES))
        val warmupOnly = exercise(3, "Calf Raise", listOf(MuscleGroup.CALVES))
        val activeOnly = exercise(4, "Leg Extension", listOf(MuscleGroup.QUADS))
        val library = listOf(logged, neverLogged, warmupOnly, activeOnly)

        val sessions = listOf(
            session(1, daysAgo = 5, closed = true),
            session(2, daysAgo = 0, closed = false),
        )
        val sets = listOf(
            set(1, logged.id, daysAgo = 5, isWarmup = false),
            set(1, warmupOnly.id, daysAgo = 5, isWarmup = true),
            set(2, activeOnly.id, daysAgo = 0, isWarmup = false),
        )

        val ranked = rankQuickAddCandidates(
            allExercises = library,
            setLogs = sets,
            sessions = sessions,
            variantIndex = emptyVariantIndex(library),
            lastUsedVariants = emptyMap(),
            sessionExerciseIds = emptySet(),
            favoriteExerciseIds = emptySet(),
            lastWorkedDatesByMuscleGroup = emptyMap(),
            today = today,
            activeSessionId = 2L,
        )

        assertEquals(listOf(logged.id), ranked.map { it.exercise.id })
    }

    @Test
    fun `deduplicates variant families and selects last used variant`() {
        val barbellBench = exercise(1, "Barbell Bench Press", listOf(MuscleGroup.CHEST), catalogueKey = "barbell_bench_press")
        val dumbbellBench = exercise(2, "Dumbbell Bench Press", listOf(MuscleGroup.CHEST), catalogueKey = "dumbbell_bench_press")
        val library = listOf(barbellBench, dumbbellBench)
        val variantIndex = buildVariantIndex(library, equipmentOf = { null }, members = benchFamilyMembers)

        val sessions = listOf(session(1, daysAgo = 10), session(2, daysAgo = 2))
        val sets = listOf(
            set(1, barbellBench.id, daysAgo = 10),
            set(2, dumbbellBench.id, daysAgo = 2),
        )

        val ranked = rankQuickAddCandidates(
            allExercises = library,
            setLogs = sets,
            sessions = sessions,
            variantIndex = variantIndex,
            lastUsedVariants = mapOf("bench_press" to dumbbellBench.id),
            sessionExerciseIds = emptySet(),
            favoriteExerciseIds = emptySet(),
            lastWorkedDatesByMuscleGroup = emptyMap(),
            today = today,
        )

        assertEquals(1, ranked.size)
        assertEquals(dumbbellBench.id, ranked.single().exercise.id)
        assertEquals(variantIndex.displayName(dumbbellBench), ranked.single().displayName)
    }

    @Test
    fun `counts distinct sessions with recency decay rather than raw all-time sets`() {
        val weeklyAccessory = exercise(1, "Seated Calf Raise", listOf(MuscleGroup.CALVES))
        val abandonedHeavy = exercise(2, "Hack Squat", listOf(MuscleGroup.QUADS))
        val library = listOf(weeklyAccessory, abandonedHeavy)

        val sessions = listOf(
            session(1, daysAgo = 180),
            session(2, daysAgo = 175),
            session(3, daysAgo = 21),
            session(4, daysAgo = 14),
            session(5, daysAgo = 7),
        )
        val sets = listOf(
            // 10 sets in 2 sessions 6 months ago
            set(1, abandonedHeavy.id, 180),
            set(1, abandonedHeavy.id, 180),
            set(1, abandonedHeavy.id, 180),
            set(1, abandonedHeavy.id, 180),
            set(1, abandonedHeavy.id, 180),
            set(2, abandonedHeavy.id, 175),
            set(2, abandonedHeavy.id, 175),
            set(2, abandonedHeavy.id, 175),
            set(2, abandonedHeavy.id, 175),
            set(2, abandonedHeavy.id, 175),
            // 1 set per week in the last 3 weeks
            set(3, weeklyAccessory.id, 21),
            set(4, weeklyAccessory.id, 14),
            set(5, weeklyAccessory.id, 7),
        )

        val ranked = rankQuickAddCandidates(
            allExercises = library,
            setLogs = sets,
            sessions = sessions,
            variantIndex = emptyVariantIndex(library),
            lastUsedVariants = emptyMap(),
            sessionExerciseIds = emptySet(),
            favoriteExerciseIds = emptySet(),
            lastWorkedDatesByMuscleGroup = emptyMap(),
            today = today,
        )

        assertEquals(listOf(weeklyAccessory.id, abandonedHeavy.id), ranked.map { it.exercise.id })
    }

    @Test
    fun `in-context mode orders same primary muscle above same region above core above unrelated`() {
        val rdl = exercise(1, "Romanian Deadlift", listOf(MuscleGroup.HAMSTRINGS))
        val legCurl = exercise(2, "Leg Curl", listOf(MuscleGroup.HAMSTRINGS))
        val calfRaise = exercise(3, "Seated Calf Raise", listOf(MuscleGroup.CALVES))
        val legRaise = exercise(4, "Hanging Leg Raise", listOf(MuscleGroup.ABS))
        val benchPress = exercise(5, "Bench Press", listOf(MuscleGroup.CHEST))
        val library = listOf(rdl, legCurl, calfRaise, legRaise, benchPress)

        // All candidates have identical recency and zero co-occurrence with RDL.
        val sessions = listOf(session(1, daysAgo = 4), session(2, daysAgo = 5))
        val sets = listOf(
            set(1, rdl.id, 4),
            set(2, legCurl.id, 5),
            set(2, calfRaise.id, 5),
            set(2, legRaise.id, 5),
            set(2, benchPress.id, 5),
        )

        val ranked = rankQuickAddCandidates(
            allExercises = library,
            setLogs = sets,
            sessions = sessions,
            variantIndex = emptyVariantIndex(library),
            lastUsedVariants = emptyMap(),
            sessionExerciseIds = setOf(rdl.id),
            favoriteExerciseIds = emptySet(),
            lastWorkedDatesByMuscleGroup = emptyMap(),
            today = today,
        )

        assertEquals(
            listOf(legCurl.id, calfRaise.id, legRaise.id, benchPress.id),
            ranked.map { it.exercise.id },
        )
        assertEquals(QuickAddReasonKind.FITS_FOCUS, ranked[0].reasonKind)
        assertEquals(QuickAddReasonKind.FITS_FOCUS, ranked[1].reasonKind)
    }

    @Test
    fun `strong co-occurrence surfaces cross-region finishers and reports pairs-with reason`() {
        val rdl = exercise(1, "Romanian Deadlift", listOf(MuscleGroup.HAMSTRINGS))
        val deadHang = exercise(2, "Dead Hang", listOf(MuscleGroup.FOREARMS), loggingType = LoggingType.HOLD)
        val benchPress = exercise(3, "Bench Press", listOf(MuscleGroup.CHEST))
        val library = listOf(rdl, deadHang, benchPress)

        val sessions = listOf(
            session(1, daysAgo = 21),
            session(2, daysAgo = 14),
            session(3, daysAgo = 7),
            session(4, daysAgo = 5),
        )
        val sets = listOf(
            set(1, rdl.id, 21), set(1, deadHang.id, 21, holdSeconds = 45),
            set(2, rdl.id, 14), set(2, deadHang.id, 14, holdSeconds = 48),
            set(3, rdl.id, 7), set(3, deadHang.id, 7, holdSeconds = 50),
            set(4, benchPress.id, 5),
        )

        val ranked = rankQuickAddCandidates(
            allExercises = library,
            setLogs = sets,
            sessions = sessions,
            variantIndex = emptyVariantIndex(library),
            lastUsedVariants = emptyMap(),
            sessionExerciseIds = setOf(rdl.id),
            favoriteExerciseIds = emptySet(),
            lastWorkedDatesByMuscleGroup = emptyMap(),
            today = today,
        )

        assertEquals(deadHang.id, ranked.first().exercise.id)
        assertEquals(QuickAddReasonKind.PAIRS_WITH, ranked.first().reasonKind)
        assertEquals("Romanian Deadlift", ranked.first().pairedWithExerciseName)
    }

    @Test
    fun `blank session mode boosts recovered muscles over recently fatigued ones`() {
        val benchPress = exercise(1, "Bench Press", listOf(MuscleGroup.CHEST))
        val legCurl = exercise(2, "Leg Curl", listOf(MuscleGroup.HAMSTRINGS))
        val library = listOf(benchPress, legCurl)

        val sessions = listOf(session(1, daysAgo = 1), session(2, daysAgo = 5))
        val sets = listOf(
            set(1, benchPress.id, 1),
            set(2, legCurl.id, 5),
        )

        val ranked = rankQuickAddCandidates(
            allExercises = library,
            setLogs = sets,
            sessions = sessions,
            variantIndex = emptyVariantIndex(library),
            lastUsedVariants = emptyMap(),
            sessionExerciseIds = emptySet(),
            favoriteExerciseIds = emptySet(),
            lastWorkedDatesByMuscleGroup = mapOf(
                MuscleGroup.CHEST.name to today.minusDays(1),
                MuscleGroup.HAMSTRINGS.name to today.minusDays(5),
            ),
            today = today,
        )

        assertEquals(listOf(legCurl.id, benchPress.id), ranked.map { it.exercise.id })
    }

    @Test
    fun `enforces diversity cap of two per primary muscle group when pool has enough candidates`() {
        val curl1 = exercise(1, "Barbell Curl", listOf(MuscleGroup.BICEPS))
        val curl2 = exercise(2, "Hammer Curl", listOf(MuscleGroup.BICEPS))
        val curl3 = exercise(3, "Incline Curl", listOf(MuscleGroup.BICEPS))
        val curl4 = exercise(4, "Preacher Curl", listOf(MuscleGroup.BICEPS))
        val tricep1 = exercise(5, "Triceps Pushdown", listOf(MuscleGroup.TRICEPS))
        val tricep2 = exercise(6, "Overhead Extension", listOf(MuscleGroup.TRICEPS))
        val squat = exercise(7, "Back Squat", listOf(MuscleGroup.QUADS))
        val rdl = exercise(8, "Romanian Deadlift", listOf(MuscleGroup.HAMSTRINGS))
        val library = listOf(curl1, curl2, curl3, curl4, tricep1, tricep2, squat, rdl)

        val sessions = listOf(session(1, daysAgo = 2), session(2, daysAgo = 3), session(3, daysAgo = 10))
        val sets = listOf(
            // Curls trained more recently so they dominate raw scores
            set(1, curl1.id, 2), set(2, curl1.id, 3),
            set(1, curl2.id, 2), set(2, curl2.id, 3),
            set(1, curl3.id, 2), set(2, curl3.id, 3),
            set(1, curl4.id, 2), set(2, curl4.id, 3),
            set(3, tricep1.id, 10),
            set(3, tricep2.id, 10),
            set(3, squat.id, 10),
            set(3, rdl.id, 10),
        )

        val ranked = rankQuickAddCandidates(
            allExercises = library,
            setLogs = sets,
            sessions = sessions,
            variantIndex = emptyVariantIndex(library),
            lastUsedVariants = emptyMap(),
            sessionExerciseIds = emptySet(),
            favoriteExerciseIds = emptySet(),
            lastWorkedDatesByMuscleGroup = emptyMap(),
            today = today,
            limit = 6,
        )

        assertEquals(6, ranked.size)
        val bicepsCount = ranked.count { it.exercise.muscleGroups.first() == MuscleGroup.BICEPS.name }
        assertEquals(2, bicepsCount)
    }

    @Test
    fun `returns empty list for brand-new user or when all familiar exercises are excluded`() {
        val bench = exercise(1, "Bench Press", listOf(MuscleGroup.CHEST))
        val library = listOf(bench)

        val emptyHistory = rankQuickAddCandidates(
            allExercises = library,
            setLogs = emptyList(),
            sessions = emptyList(),
            variantIndex = emptyVariantIndex(library),
            lastUsedVariants = emptyMap(),
            sessionExerciseIds = emptySet(),
            favoriteExerciseIds = emptySet(),
            lastWorkedDatesByMuscleGroup = emptyMap(),
            today = today,
        )
        assertTrue(emptyHistory.isEmpty())

        val allExcluded = rankQuickAddCandidates(
            allExercises = library,
            setLogs = listOf(set(1, bench.id, 3)),
            sessions = listOf(session(1, daysAgo = 3)),
            variantIndex = emptyVariantIndex(library),
            lastUsedVariants = emptyMap(),
            sessionExerciseIds = setOf(bench.id),
            favoriteExerciseIds = emptySet(),
            lastWorkedDatesByMuscleGroup = emptyMap(),
            today = today,
        )
        assertTrue(allExcluded.isEmpty())
    }

    @Test
    fun `scopes to cardio and warmup candidates when active session is strictly cardio or warmup`() {
        val run = exercise(1, "Treadmill Run", listOf(MuscleGroup.FULL_BODY), category = ExerciseCategory.CARDIO, loggingType = LoggingType.DURATION_DISTANCE)
        val bike = exercise(2, "Stationary Bike", listOf(MuscleGroup.FULL_BODY), category = ExerciseCategory.CARDIO, loggingType = LoggingType.DURATION_DISTANCE)
        val stretch = exercise(3, "Dynamic Stretch", listOf(MuscleGroup.FULL_BODY), category = ExerciseCategory.WARMUP, loggingType = LoggingType.DURATION_DISTANCE)
        val bench = exercise(4, "Bench Press", listOf(MuscleGroup.CHEST))
        val library = listOf(run, bike, stretch, bench)

        val sessions = listOf(session(1, daysAgo = 2), session(2, daysAgo = 10))
        val sets = listOf(
            set(1, bike.id, 2, durationMinutes = 20.0),
            set(2, stretch.id, 10, durationMinutes = 5.0),
            set(1, bench.id, 2),
        )

        val ranked = rankQuickAddCandidates(
            allExercises = library,
            setLogs = sets,
            sessions = sessions,
            variantIndex = emptyVariantIndex(library),
            lastUsedVariants = emptyMap(),
            sessionExerciseIds = setOf(run.id),
            favoriteExerciseIds = emptySet(),
            lastWorkedDatesByMuscleGroup = emptyMap(),
            today = today,
        )

        assertEquals(listOf(bike.id, stretch.id), ranked.map { it.exercise.id })
        assertTrue(ranked.none { it.exercise.id == bench.id })
    }

    @Test
    fun `never divides by zero even with very stale history`() {
        val ancient = exercise(1, "Bench Press", listOf(MuscleGroup.CHEST))
        val veryAncient = exercise(2, "Back Squat", listOf(MuscleGroup.QUADS))
        val library = listOf(ancient, veryAncient)

        val sessions = listOf(
            session(1, daysAgo = 400),
            session(2, daysAgo = 50_000),
        )
        val sets = listOf(
            set(1, ancient.id, 400),
            set(2, veryAncient.id, 50_000),
        )

        val ranked = rankQuickAddCandidates(
            allExercises = library,
            setLogs = sets,
            sessions = sessions,
            variantIndex = emptyVariantIndex(library),
            lastUsedVariants = emptyMap(),
            sessionExerciseIds = emptySet(),
            favoriteExerciseIds = emptySet(),
            lastWorkedDatesByMuscleGroup = emptyMap(),
            today = today,
        )

        assertEquals(2, ranked.size)
        ranked.forEach { candidate ->
            assertFalse(candidate.score.isNaN())
            assertFalse(candidate.score.isInfinite())
            assertFalse(candidate.normalizedRecency.isNaN())
            assertFalse(candidate.coOccurrence.isNaN())
        }
    }

    @Test
    fun `falls back to highest recency member when lastUsedVariants is absent`() {
        val barbellBench = exercise(1, "Barbell Bench Press", listOf(MuscleGroup.CHEST), catalogueKey = "barbell_bench_press")
        val dumbbellBench = exercise(2, "Dumbbell Bench Press", listOf(MuscleGroup.CHEST), catalogueKey = "dumbbell_bench_press")
        val library = listOf(barbellBench, dumbbellBench)
        val variantIndex = buildVariantIndex(library, equipmentOf = { null }, members = benchFamilyMembers)

        val sessions = listOf(session(1, daysAgo = 30), session(2, daysAgo = 2))
        val sets = listOf(
            set(1, barbellBench.id, daysAgo = 30),
            set(2, dumbbellBench.id, daysAgo = 2),
        )

        val ranked = rankQuickAddCandidates(
            allExercises = library,
            setLogs = sets,
            sessions = sessions,
            variantIndex = variantIndex,
            lastUsedVariants = emptyMap(),
            sessionExerciseIds = emptySet(),
            favoriteExerciseIds = emptySet(),
            lastWorkedDatesByMuscleGroup = emptyMap(),
            today = today,
        )

        assertEquals(1, ranked.size)
        assertEquals(dumbbellBench.id, ranked.single().exercise.id)
    }

    @Test
    fun `formats relative days and truthful reasons cleanly`() {
        assertEquals("today", formatRelativeDaysAgo(today, today))
        assertEquals("yesterday", formatRelativeDaysAgo(today.minusDays(1), today))
        assertEquals("5 days ago", formatRelativeDaysAgo(today.minusDays(5), today))
        assertEquals("2 weeks ago", formatRelativeDaysAgo(today.minusDays(14), today))
        assertEquals("3 months ago", formatRelativeDaysAgo(today.minusDays(90), today))

        val ex = exercise(1, "Leg Curl", listOf(MuscleGroup.HAMSTRINGS))
        val base = QuickAddCandidate(
            exercise = ex,
            familyKey = "id:1",
            displayName = "Leg Curl",
            score = 0.8,
            rawRecency = 1.0,
            normalizedRecency = 1.0,
            coOccurrence = 0.9,
            alignment = 1.0,
            reasonKind = QuickAddReasonKind.PAIRS_WITH,
            pairedWithExerciseName = "Romanian Deadlift",
            lastDoneDate = today.minusDays(4),
        )
        assertEquals("Pairs with Romanian Deadlift", formatQuickAddReason(base, "Lower B", today))
        assertEquals("Fits Lower B", formatQuickAddReason(base.copy(reasonKind = QuickAddReasonKind.FITS_FOCUS), "Lower B", today))
        assertEquals("Muscles fresh", formatQuickAddReason(base.copy(reasonKind = QuickAddReasonKind.READY_FRESH), null, today))
        assertEquals("Last done 4 days ago", formatQuickAddReason(base.copy(reasonKind = QuickAddReasonKind.LAST_DONE), "Lower B", today))
    }
}
