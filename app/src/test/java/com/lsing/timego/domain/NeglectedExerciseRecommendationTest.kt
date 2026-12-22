package com.lsing.timego.domain

import com.lsing.timego.data.Exercise
import com.lsing.timego.data.ExerciseCategory
import com.lsing.timego.data.LoggingType
import com.lsing.timego.data.MuscleGroup
import com.lsing.timego.data.SetLog
import com.lsing.timego.data.TrainingLean
import com.lsing.timego.data.WorkoutSession
import com.lsing.timego.data.guidance.VariantMember
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class NeglectedExerciseRecommendationTest {
    private val today = LocalDate.of(2026, 12, 22)

    private fun exercise(
        id: Long,
        name: String,
        muscles: List<MuscleGroup>,
        catalogueKey: String? = "seed_$id",
        isCustom: Boolean = false,
        category: ExerciseCategory = ExerciseCategory.STRENGTH,
        loggingType: LoggingType = LoggingType.WEIGHT_REPS,
        weights: Map<String, Int> = emptyMap(),
    ) = Exercise(
        id = id,
        name = name,
        catalogueKey = catalogueKey,
        muscleGroups = muscles.map { it.name },
        isCustom = isCustom,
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
        daysAgo: Long,
        isWarmup: Boolean = false,
    ): SetLog {
        val ts = today.minusDays(daysAgo).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        return SetLog(
            sessionId = sessionId,
            exerciseId = exerciseId,
            weightKg = 40.0,
            reps = 10,
            targetReps = 10,
            loggedAtEpochMillis = ts,
            isWarmup = isWarmup,
        )
    }

    private fun rhythm(group: MuscleGroup, daysSince: Int?): MuscleTrainingRhythm =
        MuscleTrainingRhythm(
            muscleGroup = group.name,
            daysSince = daysSince,
            weeklySetCounts = List(12) { 0 },
            lastTrainedDate = daysSince?.let { today.minusDays(it.toLong()) },
            lastExerciseName = null,
            lastExerciseSetCount = 0,
        )

    private fun emptyVariantIndex(library: List<Exercise>): VariantIndex =
        buildVariantIndex(library, equipmentOf = { null })

    private val calfFamilyMembers: Map<String, VariantMember> = mapOf(
        "standing_calf_raise" to VariantMember("calf_raise", "Calf Raise", "Machine", "standing_calf_raise"),
        "dumbbell_calf_raise" to VariantMember("calf_raise", "Calf Raise", "Dumbbell", "standing_calf_raise"),
    )

    @Test
    fun `picks familiar exercise with highest recency-weighted session score`() {
        val seatedCalf = exercise(1, "Seated Calf Raise", listOf(MuscleGroup.CALVES))
        val donkeyCalf = exercise(2, "Donkey Calf Raise", listOf(MuscleGroup.CALVES))
        val neverDoneCalf = exercise(3, "Barbell Calf Raise", listOf(MuscleGroup.CALVES))
        val library = listOf(seatedCalf, donkeyCalf, neverDoneCalf)

        val sessions = listOf(
            session(1, daysAgo = 180),
            session(2, daysAgo = 45),
            session(3, daysAgo = 30),
            session(4, daysAgo = 20),
        )
        val sets = listOf(
            // Donkey calf has 6 sets in 1 old session
            set(1, donkeyCalf.id, 180),
            set(1, donkeyCalf.id, 180),
            set(1, donkeyCalf.id, 180),
            set(1, donkeyCalf.id, 180),
            set(1, donkeyCalf.id, 180),
            set(1, donkeyCalf.id, 180),
            // Seated calf has 3 more recent sessions
            set(2, seatedCalf.id, 45),
            set(3, seatedCalf.id, 30),
            set(4, seatedCalf.id, 20),
        )

        val result = recommendNeglectedMuscleExercises(
            neglectedMuscles = listOf(rhythm(MuscleGroup.CALVES, 20)),
            allExercises = library,
            setLogs = sets,
            sessions = sessions,
            variantIndex = emptyVariantIndex(library),
            lastUsedVariants = emptyMap(),
            sessionExerciseIds = emptySet(),
            favoriteExerciseIds = emptySet(),
            today = today,
        )

        assertEquals(1, result.size)
        val rec = result.single()
        assertEquals(MuscleGroup.CALVES.name, rec.muscleGroup)
        assertEquals(20, rec.daysSince)
        assertEquals(seatedCalf.id, rec.exercise.id)
        assertTrue(rec.isFamiliar)
        assertEquals(today.minusDays(20), rec.lastDoneDate)
        assertTrue(rec.rawRecency > 0.0)
    }

    @Test
    fun `falls back to highest-weight seed catalogue exercise when group was never trained`() {
        val customCalf = exercise(1, "AAA Custom Calf", listOf(MuscleGroup.CALVES), catalogueKey = null, isCustom = true)
        val synergistOnly = exercise(
            2,
            "Aerobic Squat",
            listOf(MuscleGroup.QUADS, MuscleGroup.CALVES),
            weights = mapOf(MuscleGroup.QUADS.name to 100, MuscleGroup.CALVES.name to 50),
        )
        val lowerPrimary = exercise(
            3,
            "Box Jump",
            listOf(MuscleGroup.QUADS, MuscleGroup.CALVES),
            weights = mapOf(MuscleGroup.QUADS.name to 90, MuscleGroup.CALVES.name to 75),
        )
        val topSeedB = exercise(4, "Standing Calf Raise", listOf(MuscleGroup.CALVES))
        val topSeedA = exercise(5, "Seated Calf Raise", listOf(MuscleGroup.CALVES))
        val library = listOf(customCalf, synergistOnly, lowerPrimary, topSeedB, topSeedA)

        val result = recommendNeglectedMuscleExercises(
            neglectedMuscles = listOf(rhythm(MuscleGroup.CALVES, null)),
            allExercises = library,
            setLogs = emptyList(),
            sessions = emptyList(),
            variantIndex = emptyVariantIndex(library),
            lastUsedVariants = emptyMap(),
            sessionExerciseIds = emptySet(),
            favoriteExerciseIds = emptySet(),
            today = today,
        )

        assertEquals(1, result.size)
        val rec = result.single()
        assertEquals(topSeedA.id, rec.exercise.id)
        assertFalse(rec.isFamiliar)
        assertNull(rec.daysSince)
        assertNull(rec.lastDoneDate)
        assertEquals(0.0, rec.rawRecency, 0.0001)
    }

    @Test
    fun `never-trained fallback respects training lean softly`() {
        val strengthCore = exercise(1, "Ab Crunch Machine", listOf(MuscleGroup.ABS), category = ExerciseCategory.STRENGTH)
        val caliCore = exercise(2, "Hanging Leg Raise", listOf(MuscleGroup.ABS), category = ExerciseCategory.CALISTHENICS)
        val library = listOf(strengthCore, caliCore)

        val caliResult = recommendNeglectedMuscleExercises(
            neglectedMuscles = listOf(rhythm(MuscleGroup.ABS, null)),
            allExercises = library,
            setLogs = emptyList(),
            sessions = emptyList(),
            variantIndex = emptyVariantIndex(library),
            lastUsedVariants = emptyMap(),
            sessionExerciseIds = emptySet(),
            favoriteExerciseIds = emptySet(),
            today = today,
            trainingLean = TrainingLean.CALISTHENICS,
        )

        assertEquals(listOf(caliCore.id), caliResult.map { it.exercise.id })
    }

    @Test
    fun `excludes exercises and families in session or favorites and ignores warmup-only logs`() {
        val standingCalf = exercise(1, "Standing Calf Raise", listOf(MuscleGroup.CALVES), catalogueKey = "standing_calf_raise")
        val dumbbellCalf = exercise(2, "Dumbbell Calf Raise", listOf(MuscleGroup.CALVES), catalogueKey = "dumbbell_calf_raise")
        val favCalf = exercise(3, "Seated Calf Raise", listOf(MuscleGroup.CALVES), catalogueKey = "seated_calf_raise")
        val warmupOnlyCalf = exercise(4, "Tibialis Raise", listOf(MuscleGroup.CALVES), catalogueKey = "tibialis_raise")
        val library = listOf(standingCalf, dumbbellCalf, favCalf, warmupOnlyCalf)
        val variantIndex = buildVariantIndex(library, equipmentOf = { null }, members = calfFamilyMembers)

        val sessions = listOf(session(1, daysAgo = 15))
        val sets = listOf(
            set(1, standingCalf.id, 15),
            set(1, favCalf.id, 15),
            set(1, warmupOnlyCalf.id, 15, isWarmup = true),
        )

        val result = recommendNeglectedMuscleExercises(
            neglectedMuscles = listOf(rhythm(MuscleGroup.CALVES, 15)),
            allExercises = library,
            setLogs = sets,
            sessions = sessions,
            variantIndex = variantIndex,
            lastUsedVariants = emptyMap(),
            sessionExerciseIds = setOf(standingCalf.id),
            favoriteExerciseIds = setOf(favCalf.id),
            today = today,
        )

        // standingCalf (and its variant dumbbellCalf) are excluded by session; favCalf excluded by favorites.
        // warmupOnlyCalf survives only as never-trained fallback (not familiar).
        assertEquals(1, result.size)
        assertEquals(warmupOnlyCalf.id, result.single().exercise.id)
        assertFalse(result.single().isFamiliar)
    }

    @Test
    fun `deduplicates variant families using lastUsedVariants or canonical default`() {
        val standingCalf = exercise(1, "Standing Calf Raise", listOf(MuscleGroup.CALVES), catalogueKey = "standing_calf_raise")
        val dumbbellCalf = exercise(2, "Dumbbell Calf Raise", listOf(MuscleGroup.CALVES), catalogueKey = "dumbbell_calf_raise")
        val library = listOf(standingCalf, dumbbellCalf)
        val variantIndex = buildVariantIndex(library, equipmentOf = { null }, members = calfFamilyMembers)

        // Familiar case: picks lastUsedVariants member
        val sessions = listOf(session(1, daysAgo = 12))
        val sets = listOf(set(1, standingCalf.id, 12))
        val familiar = recommendNeglectedMuscleExercises(
            neglectedMuscles = listOf(rhythm(MuscleGroup.CALVES, 12)),
            allExercises = library,
            setLogs = sets,
            sessions = sessions,
            variantIndex = variantIndex,
            lastUsedVariants = mapOf("calf_raise" to dumbbellCalf.id),
            sessionExerciseIds = emptySet(),
            favoriteExerciseIds = emptySet(),
            today = today,
        )
        assertEquals(dumbbellCalf.id, familiar.single().exercise.id)
        assertEquals(variantIndex.displayName(dumbbellCalf), familiar.single().displayName)

        // Never-trained case: prefers canonical default key (standing_calf_raise) over alphabetical (dumbbell_calf_raise)
        val fallback = recommendNeglectedMuscleExercises(
            neglectedMuscles = listOf(rhythm(MuscleGroup.CALVES, null)),
            allExercises = library,
            setLogs = emptyList(),
            sessions = emptyList(),
            variantIndex = variantIndex,
            lastUsedVariants = emptyMap(),
            sessionExerciseIds = emptySet(),
            favoriteExerciseIds = emptySet(),
            today = today,
        )
        assertEquals(standingCalf.id, fallback.single().exercise.id)
        assertEquals(variantIndex.displayName(standingCalf), fallback.single().displayName)
    }

    @Test
    fun `never recommends the same exercise across two neglected groups`() {
        val rdl = exercise(
            1,
            "Romanian Deadlift",
            listOf(MuscleGroup.HAMSTRINGS, MuscleGroup.GLUTES),
            weights = mapOf(MuscleGroup.HAMSTRINGS.name to 100, MuscleGroup.GLUTES.name to 85),
        )
        val hipThrust = exercise(2, "Hip Thrust", listOf(MuscleGroup.GLUTES))
        val library = listOf(rdl, hipThrust)

        val sessions = listOf(session(1, daysAgo = 15), session(2, daysAgo = 25))
        val sets = listOf(
            set(1, rdl.id, 15),
            set(2, rdl.id, 25),
            set(2, hipThrust.id, 25),
        )

        val result = recommendNeglectedMuscleExercises(
            neglectedMuscles = listOf(
                rhythm(MuscleGroup.HAMSTRINGS, 15),
                rhythm(MuscleGroup.GLUTES, 15),
            ),
            allExercises = library,
            setLogs = sets,
            sessions = sessions,
            variantIndex = emptyVariantIndex(library),
            lastUsedVariants = emptyMap(),
            sessionExerciseIds = emptySet(),
            favoriteExerciseIds = emptySet(),
            today = today,
        )

        assertEquals(2, result.size)
        assertEquals(rdl.id, result[0].exercise.id)
        assertEquals(MuscleGroup.HAMSTRINGS.name, result[0].muscleGroup)
        assertEquals(hipThrust.id, result[1].exercise.id)
        assertEquals(MuscleGroup.GLUTES.name, result[1].muscleGroup)
    }

    @Test
    fun `skips groups with empty eligible pool and handles empty inputs`() {
        val calfRaise = exercise(1, "Standing Calf Raise", listOf(MuscleGroup.CALVES))
        val wristCurl = exercise(2, "Wrist Curl", listOf(MuscleGroup.FOREARMS))
        val library = listOf(calfRaise, wristCurl)

        val result = recommendNeglectedMuscleExercises(
            neglectedMuscles = listOf(
                rhythm(MuscleGroup.ADDUCTORS, null), // no exercise in library
                rhythm(MuscleGroup.CALVES, 41),      // excluded below
                rhythm(MuscleGroup.FOREARMS, 14),    // survives
            ),
            allExercises = library,
            setLogs = emptyList(),
            sessions = emptyList(),
            variantIndex = emptyVariantIndex(library),
            lastUsedVariants = emptyMap(),
            sessionExerciseIds = setOf(calfRaise.id),
            favoriteExerciseIds = emptySet(),
            today = today,
        )

        assertEquals(listOf(MuscleGroup.FOREARMS.name), result.map { it.muscleGroup })
        assertEquals(listOf(wristCurl.id), result.map { it.exercise.id })

        val empty = recommendNeglectedMuscleExercises(
            neglectedMuscles = emptyList(),
            allExercises = library,
            setLogs = emptyList(),
            sessions = emptyList(),
            variantIndex = emptyVariantIndex(library),
            lastUsedVariants = emptyMap(),
            sessionExerciseIds = emptySet(),
            favoriteExerciseIds = emptySet(),
            today = today,
        )
        assertTrue(empty.isEmpty())
    }

    @Test
    fun `caps at top 3 neglected groups and produces deterministic ordering regardless of library order`() {
        val ex1 = exercise(1, "Standing Calf Raise", listOf(MuscleGroup.CALVES))
        val ex2 = exercise(2, "Seated Calf Raise", listOf(MuscleGroup.CALVES))
        val ex3 = exercise(3, "Wrist Curl", listOf(MuscleGroup.FOREARMS))
        val ex4 = exercise(4, "Side Plank", listOf(MuscleGroup.OBLIQUES))
        val ex5 = exercise(5, "Hip Adduction", listOf(MuscleGroup.ADDUCTORS))
        val neglected = listOf(
            rhythm(MuscleGroup.CALVES, null),
            rhythm(MuscleGroup.OBLIQUES, null),
            rhythm(MuscleGroup.FOREARMS, 41),
            rhythm(MuscleGroup.ADDUCTORS, 14),
        )

        val forward = recommendNeglectedMuscleExercises(
            neglectedMuscles = neglected,
            allExercises = listOf(ex1, ex2, ex3, ex4, ex5),
            setLogs = emptyList(),
            sessions = emptyList(),
            variantIndex = emptyVariantIndex(listOf(ex1, ex2, ex3, ex4, ex5)),
            lastUsedVariants = emptyMap(),
            sessionExerciseIds = emptySet(),
            favoriteExerciseIds = emptySet(),
            today = today,
        )
        val reversed = recommendNeglectedMuscleExercises(
            neglectedMuscles = neglected,
            allExercises = listOf(ex5, ex4, ex3, ex2, ex1),
            setLogs = emptyList(),
            sessions = emptyList(),
            variantIndex = emptyVariantIndex(listOf(ex5, ex4, ex3, ex2, ex1)),
            lastUsedVariants = emptyMap(),
            sessionExerciseIds = emptySet(),
            favoriteExerciseIds = emptySet(),
            today = today,
        )

        assertEquals(3, forward.size)
        assertEquals(
            listOf(MuscleGroup.CALVES.name, MuscleGroup.OBLIQUES.name, MuscleGroup.FOREARMS.name),
            forward.map { it.muscleGroup },
        )
        assertEquals(forward.map { it.exercise.id }, reversed.map { it.exercise.id })
        assertEquals(ex2.id, forward[0].exercise.id)
    }
}
