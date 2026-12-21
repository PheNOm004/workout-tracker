package com.lsing.timego.ui.log

import com.lsing.timego.data.Exercise
import com.lsing.timego.data.ExerciseCategory
import com.lsing.timego.data.LoggingType
import com.lsing.timego.data.MuscleGroup
import com.lsing.timego.data.Prescription
import com.lsing.timego.data.Routine
import com.lsing.timego.data.SetLog
import com.lsing.timego.data.WorkoutSession
import com.lsing.timego.domain.HoldSuggestion
import com.lsing.timego.domain.OverloadSuggestion
import com.lsing.timego.domain.PlateauStatus
import com.lsing.timego.domain.VariantIndex
import com.lsing.timego.profile.TrainingProfile
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class QuickAddCardModelTest {
    private val legCurl = Exercise(1, "Leg Curl", muscleGroups = listOf(MuscleGroup.HAMSTRINGS.name), isCustom = false)
    private val pullUp = Exercise(
        2,
        "Pull-Up",
        muscleGroups = listOf(MuscleGroup.LATS.name),
        isCustom = false,
        category = ExerciseCategory.CALISTHENICS.name,
    )
    private val deadHang = Exercise(
        3,
        "Dead Hang",
        muscleGroups = listOf(MuscleGroup.FOREARMS.name),
        isCustom = false,
        category = ExerciseCategory.CALISTHENICS.name,
        loggingType = LoggingType.HOLD.name,
    )
    private val run = Exercise(
        4,
        "Treadmill Run",
        muscleGroups = listOf(MuscleGroup.FULL_BODY.name),
        isCustom = false,
        category = ExerciseCategory.CARDIO.name,
        loggingType = LoggingType.DURATION_DISTANCE.name,
    )

    @Test
    fun `formats last time for weight reps bodyweight holds and cardio`() {
        val weightSet = SetLog(sessionId = 1, exerciseId = 1, weightKg = 42.5, reps = 12, targetReps = 12, loggedAtEpochMillis = 1L)
        assertEquals("42.5kg x 12", formatLastTimeSet(legCurl, weightSet, null))

        val bwOnly = SetLog(sessionId = 1, exerciseId = 2, weightKg = 75.0, reps = 10, targetReps = 10, loggedAtEpochMillis = 1L, addedWeightKg = 0.0)
        assertEquals("BW x 10", formatLastTimeSet(pullUp, bwOnly, null))

        val bwAdded = SetLog(sessionId = 1, exerciseId = 2, weightKg = 80.0, reps = 8, targetReps = 8, loggedAtEpochMillis = 1L, addedWeightKg = 5.0)
        assertEquals("BW + 5.0kg x 8", formatLastTimeSet(pullUp, bwAdded, null))

        val holdSet = SetLog(sessionId = 1, exerciseId = 3, weightKg = 0.0, reps = 0, targetReps = 0, loggedAtEpochMillis = 1L, holdSeconds = 48)
        assertEquals("48s", formatLastTimeSet(deadHang, holdSet, null))

        val cardioSet = SetLog(sessionId = 1, exerciseId = 4, weightKg = 0.0, reps = 0, targetReps = 0, loggedAtEpochMillis = 1L, durationMinutes = 25.0, distanceKm = 4.5)
        assertEquals("25 min \u00b7 4.5 km", formatLastTimeSet(run, null, cardioSet))
    }

    @Test
    fun `formats target from coach suggestion falls back to plan range or hides`() {
        val strengthSug = OverloadSuggestion(weightKg = 45.0, reps = 12, note = "", plateauStatus = PlateauStatus.PROGRESSING)
        val (sText, sCoach) = formatTarget(legCurl, strengthSug, null, null, null)
        assertEquals("45kg x 12", sText)
        assertTrue(sCoach)

        val caliSug = OverloadSuggestion(weightKg = 80.0, reps = 8, note = "", plateauStatus = PlateauStatus.PROGRESSING)
        val (cText, cCoach) = formatTarget(pullUp, caliSug, null, null, latestBodyWeightKg = 75.0)
        assertEquals("BW + 5.0kg x 8", cText)
        assertTrue(cCoach)

        val holdSug = HoldSuggestion(targetDurationSeconds = 50, note = "", plateauStatus = PlateauStatus.PROGRESSING)
        val (hText, hCoach) = formatTarget(deadHang, null, holdSug, null, null)
        assertEquals("50s", hText)
        assertTrue(hCoach)

        val rx = Prescription(sets = 3, repMin = 10, repMax = 15, restMinSec = 60, restMaxSec = 90, rpeLow = 7, rpeHigh = 8, tempo = "2-0-1-0")
        val (pText, pCoach) = formatTarget(legCurl, null, null, rx, null)
        assertEquals("3 x 10-15", pText)
        assertFalse(pCoach)

        val (noneText, noneCoach) = formatTarget(legCurl, null, null, null, null)
        assertNull(noneText)
        assertFalse(noneCoach)
    }

    @Test
    fun `derives primary muscle label from highest weight at least 70`() {
        assertEquals("Hamstrings", primaryMuscleLabel(legCurl))

        val rdl = Exercise(
            id = 10,
            name = "Romanian Deadlift",
            muscleGroups = listOf(MuscleGroup.GLUTES.name, MuscleGroup.HAMSTRINGS.name, MuscleGroup.LOWER_BACK.name),
            isCustom = false,
            muscleWeights = mapOf(
                MuscleGroup.GLUTES.name to 85,
                MuscleGroup.HAMSTRINGS.name to 100,
                MuscleGroup.LOWER_BACK.name to 60,
            ),
        )
        assertEquals("Hamstrings", primaryMuscleLabel(rdl))

        val lowWeightOnly = Exercise(
            id = 11,
            name = "Stabilizer Drill",
            muscleGroups = listOf(MuscleGroup.ABS.name, MuscleGroup.OBLIQUES.name),
            isCustom = true,
            muscleWeights = mapOf(MuscleGroup.ABS.name to 60, MuscleGroup.OBLIQUES.name to 50),
        )
        assertNull(primaryMuscleLabel(lowWeightOnly))

        val fullBodyFallback = Exercise(
            id = 12,
            name = "Burpee",
            muscleGroups = listOf(MuscleGroup.FULL_BODY.name),
            isCustom = false,
        )
        assertEquals("Full Body", primaryMuscleLabel(fullBodyFallback))

        val prefersSpecificOverFullBody = Exercise(
            id = 13,
            name = "Clean and Press",
            muscleGroups = listOf(MuscleGroup.FULL_BODY.name, MuscleGroup.SIDE_DELTS.name),
            isCustom = false,
            muscleWeights = mapOf(MuscleGroup.FULL_BODY.name to 100, MuscleGroup.SIDE_DELTS.name to 80),
        )
        assertEquals("Side Delts", primaryMuscleLabel(prefersSpecificOverFullBody))
    }

    @Test
    fun `resolves context eyebrow for blank routine freeform and cardio sessions`() {
        assertEquals("READY AND RECENT" to null, resolveQuickAddContext(emptyList(), null))

        val routine = Routine(id = 1, name = "Lower B")
        assertEquals("FITS LOWER B" to "Lower B", resolveQuickAddContext(listOf(legCurl), routine))

        assertEquals("FITS LEGS" to "Legs", resolveQuickAddContext(listOf(legCurl), null))
        assertEquals("FITS CARDIO" to "Cardio", resolveQuickAddContext(listOf(run), null))
    }

    @Test
    fun `selects top 3 most neglected muscles never trained first then longest gap`() {
        val today = LocalDate.of(2026, 12, 22)
        val anatomicalGroups = MuscleGroup.entries.filterNot { it == MuscleGroup.FULL_BODY }
        val exercises = anatomicalGroups.mapIndexed { idx, group ->
            Exercise(
                id = idx + 1L,
                name = "Ex ${group.name}",
                muscleGroups = listOf(group.name),
                isCustom = false,
            )
        }
        val exercisesById = exercises.associateBy { it.id }

        val sessions = listOf(
            WorkoutSession(id = 1L, routineId = null, date = today.minusDays(2), startEpochMillis = 1L, endEpochMillis = 2L),
            WorkoutSession(id = 2L, routineId = null, date = today.minusDays(14), startEpochMillis = 3L, endEpochMillis = 4L),
            WorkoutSession(id = 3L, routineId = null, date = today.minusDays(41), startEpochMillis = 5L, endEpochMillis = 6L),
        )
        val sessionDateById = sessions.associate { it.id to it.date }

        val setLogs = exercises.mapNotNull { ex ->
            when (ex.muscleGroups.first()) {
                MuscleGroup.CALVES.name -> null // never trained
                MuscleGroup.OBLIQUES.name -> null // never trained
                MuscleGroup.ADDUCTORS.name -> SetLog(sessionId = 3L, exerciseId = ex.id, weightKg = 40.0, reps = 12, targetReps = 12, loggedAtEpochMillis = 10L)
                MuscleGroup.FOREARMS.name -> SetLog(sessionId = 2L, exerciseId = ex.id, weightKg = 20.0, reps = 15, targetReps = 15, loggedAtEpochMillis = 11L)
                else -> SetLog(sessionId = 1L, exerciseId = ex.id, weightKg = 50.0, reps = 10, targetReps = 10, loggedAtEpochMillis = 12L)
            }
        }

        val selected = selectMostNeglectedMuscles(
            setLogs = setLogs,
            exercisesById = exercisesById,
            sessionDateById = sessionDateById,
            today = today,
        )

        assertEquals(3, selected.size)
        assertEquals(setOf(MuscleGroup.CALVES.name, MuscleGroup.OBLIQUES.name), selected.take(2).map { it.muscleGroup }.toSet())
        assertTrue(selected.take(2).all { it.daysSince == null })
        assertEquals(MuscleGroup.ADDUCTORS.name, selected[2].muscleGroup)
        assertEquals(41, selected[2].daysSince)
    }

    @Test
    fun `returns empty neglected muscles when all groups were trained recently`() {
        val today = LocalDate.of(2026, 12, 22)
        val fullBodyEx = Exercise(id = 1L, name = "Full Body", muscleGroups = listOf(MuscleGroup.FULL_BODY.name), isCustom = false)
        val sessions = listOf(WorkoutSession(id = 1L, routineId = null, date = today.minusDays(3), startEpochMillis = 1L, endEpochMillis = 2L))
        val setLogs = listOf(SetLog(sessionId = 1L, exerciseId = 1L, weightKg = 50.0, reps = 10, targetReps = 10, loggedAtEpochMillis = 10L))

        val selected = selectMostNeglectedMuscles(
            setLogs = setLogs,
            exercisesById = mapOf(1L to fullBodyEx),
            sessionDateById = mapOf(1L to sessions.first().date),
            today = today,
        )

        assertTrue(selected.isEmpty())
    }

    @Test
    fun `buildQuickAddUiState hides neglected row when user has no training history`() {
        val state = buildQuickAddUiState(
            allExercises = listOf(legCurl, pullUp),
            setLogs = emptyList(),
            sessions = emptyList(),
            variantIndex = VariantIndex(emptyMap(), emptyMap(), emptyMap()),
            lastUsedVariants = emptyMap(),
            sessionExerciseIds = emptySet(),
            favoriteExerciseIds = emptySet(),
            selectedRoutine = null,
            activeSessionId = null,
            suggestions = emptyMap(),
            holdSuggestions = emptyMap(),
            lastWorkingSets = emptyMap(),
            latestBodyWeightKg = null,
            activePrescriptions = emptyMap(),
            trainingProfile = TrainingProfile(),
            today = LocalDate.of(2026, 12, 22),
        )
        assertTrue(state.cards.isEmpty())
        assertTrue(state.neglectedCards.isEmpty())
    }

    @Test
    fun `buildQuickAddUiState builds neglected cards with pill gap, reason, and history or plan range`() {
        val today = LocalDate.of(2026, 12, 22)
        val anatomicalGroups = MuscleGroup.entries.filterNot { it == MuscleGroup.FULL_BODY }
        val exercises = anatomicalGroups.mapIndexed { idx, group ->
            val name = when (group) {
                MuscleGroup.CALVES -> "Seated Calf Raise"
                MuscleGroup.OBLIQUES -> "Side Plank"
                else -> "Ex ${group.name}"
            }
            Exercise(
                id = idx + 1L,
                name = name,
                catalogueKey = "seed_${group.name.lowercase()}",
                muscleGroups = listOf(group.name),
                isCustom = false,
            )
        }
        val calvesEx = exercises.first { it.muscleGroups.first() == MuscleGroup.CALVES.name }
        val obliquesEx = exercises.first { it.muscleGroups.first() == MuscleGroup.OBLIQUES.name }

        val recentSession = WorkoutSession(id = 1L, routineId = null, date = today.minusDays(2), startEpochMillis = 1L, endEpochMillis = 2L)
        val oldSession = WorkoutSession(id = 2L, routineId = null, date = today.minusDays(41), startEpochMillis = 3L, endEpochMillis = 4L)
        val calvesSet = SetLog(sessionId = 2L, exerciseId = calvesEx.id, weightKg = 45.0, reps = 15, targetReps = 15, loggedAtEpochMillis = 10L)

        val setLogs = exercises.mapNotNull { ex ->
            when (ex.id) {
                obliquesEx.id -> null // never trained
                calvesEx.id -> calvesSet
                else -> SetLog(sessionId = 1L, exerciseId = ex.id, weightKg = 50.0, reps = 10, targetReps = 10, loggedAtEpochMillis = 20L)
            }
        }
        val calvesCoach = OverloadSuggestion(weightKg = 47.5, reps = 15, note = "", plateauStatus = PlateauStatus.PROGRESSING)

        val state = buildQuickAddUiState(
            allExercises = exercises,
            setLogs = setLogs,
            sessions = listOf(recentSession, oldSession),
            variantIndex = VariantIndex(emptyMap(), emptyMap(), emptyMap()),
            lastUsedVariants = emptyMap(),
            sessionExerciseIds = emptySet(),
            favoriteExerciseIds = emptySet(),
            selectedRoutine = null,
            activeSessionId = null,
            suggestions = mapOf(calvesEx.id to calvesCoach),
            holdSuggestions = emptyMap(),
            lastWorkingSets = mapOf(calvesEx.id to calvesSet),
            latestBodyWeightKg = null,
            activePrescriptions = emptyMap(),
            trainingProfile = TrainingProfile(),
            today = today,
        )

        assertEquals(2, state.neglectedCards.size)

        val neverCard = state.neglectedCards[0]
        assertEquals(obliquesEx.id, neverCard.exercise.id)
        assertEquals("Obliques", neverCard.primaryMuscleLabel)
        assertEquals("Never", neverCard.pillMetaText)
        assertNull(neverCard.lastTimeText)
        assertFalse(neverCard.targetIsCoach)
        assertEquals("Obliques not trained yet", neverCard.reasonText)

        val staleCard = state.neglectedCards[1]
        assertEquals(calvesEx.id, staleCard.exercise.id)
        assertEquals("Calves", staleCard.primaryMuscleLabel)
        assertEquals("41 d", staleCard.pillMetaText)
        assertEquals("45kg x 15", staleCard.lastTimeText)
        assertEquals("47.5kg x 15", staleCard.targetText)
        assertTrue(staleCard.targetIsCoach)
        assertEquals("Calves not trained in 41 days", staleCard.reasonText)
    }

    @Test
    fun `formats neglected reason for never, singular day, and plural days`() {
        assertEquals("Calves not trained yet", formatNeglectedReason(MuscleGroup.CALVES.name, null))
        assertEquals("Calves not trained in 1 day", formatNeglectedReason(MuscleGroup.CALVES.name, 1))
        assertEquals("Calves not trained in 41 days", formatNeglectedReason(MuscleGroup.CALVES.name, 41))
    }

    @Test
    fun `resolves effective session ids from explicit list or routine fallback plus active sets`() {
        assertEquals(
            setOf(1L, 2L, 3L),
            resolveEffectiveQuickAddSessionIds(
                sessionExerciseIds = setOf(1L, 2L),
                activeSetExerciseIds = setOf(2L, 3L),
                routineExerciseIds = setOf(99L),
            ),
        )
        assertEquals(
            setOf(10L, 11L, 3L),
            resolveEffectiveQuickAddSessionIds(
                sessionExerciseIds = emptySet(),
                activeSetExerciseIds = setOf(3L),
                routineExerciseIds = setOf(10L, 11L),
            ),
        )
    }
}
