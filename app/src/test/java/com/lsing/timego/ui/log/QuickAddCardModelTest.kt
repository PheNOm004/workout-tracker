package com.lsing.timego.ui.log

import com.lsing.timego.data.Exercise
import com.lsing.timego.data.ExerciseCategory
import com.lsing.timego.data.LoggingType
import com.lsing.timego.data.MuscleGroup
import com.lsing.timego.data.Prescription
import com.lsing.timego.data.Routine
import com.lsing.timego.data.SetLog
import com.lsing.timego.domain.HoldSuggestion
import com.lsing.timego.domain.OverloadSuggestion
import com.lsing.timego.domain.PlateauStatus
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
}
