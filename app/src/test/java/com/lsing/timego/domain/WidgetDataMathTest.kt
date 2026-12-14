package com.lsing.timego.domain

import com.lsing.timego.data.Exercise
import com.lsing.timego.data.ExerciseCategory
import com.lsing.timego.data.LoggingType
import com.lsing.timego.data.SetLog
import com.lsing.timego.data.WorkoutSession
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class WidgetDataMathTest {
    private val bench = Exercise(
        id = 1L,
        name = "Bench Press",
        muscleGroups = listOf("CHEST", "TRICEPS"),
        isCustom = false,
        muscleWeights = mapOf("CHEST" to 100, "TRICEPS" to 40),
        category = ExerciseCategory.STRENGTH.name,
        loggingType = LoggingType.WEIGHT_REPS.name,
    )
    private val squat = Exercise(
        id = 2L,
        name = "Back Squat",
        muscleGroups = listOf("QUADS", "GLUTES"),
        isCustom = false,
        muscleWeights = mapOf("QUADS" to 100, "GLUTES" to 70),
        category = ExerciseCategory.STRENGTH.name,
        loggingType = LoggingType.WEIGHT_REPS.name,
    )

    @Test
    fun `plateRegionForMuscleGroup maps sub-groups to calibrated plate regions`() {
        assertEquals(WidgetPlateRegion.CHEST, plateRegionForMuscleGroup("CHEST"))
        assertEquals(WidgetPlateRegion.BACK, plateRegionForMuscleGroup("LATS"))
        assertEquals(WidgetPlateRegion.SHOULDERS, plateRegionForMuscleGroup("SIDE_DELTS"))
        assertEquals(WidgetPlateRegion.LEGS, plateRegionForMuscleGroup("QUADS"))
        assertEquals(WidgetPlateRegion.ARMS, plateRegionForMuscleGroup("BICEPS"))
        assertEquals(WidgetPlateRegion.CORE, plateRegionForMuscleGroup("ABS"))
    }

    @Test
    fun `buildWeeklyStripSummary computes dominant day region, weekly count, and streak`() {
        val today = LocalDate.of(2026, 12, 16) // Wednesday
        val monday = LocalDate.of(2026, 12, 14)
        val lastWeek = LocalDate.of(2026, 12, 8)
        val sessions = listOf(
            WorkoutSession(id = 10L, routineId = null, date = monday, startEpochMillis = 1L, endEpochMillis = 2L),
            WorkoutSession(id = 11L, routineId = null, date = today, startEpochMillis = 3L, endEpochMillis = 4L),
            WorkoutSession(id = 12L, routineId = null, date = lastWeek, startEpochMillis = 5L, endEpochMillis = 6L),
        )
        val sets = listOf(
            SetLog(id = 1L, sessionId = 10L, exerciseId = 1L, weightKg = 80.0, reps = 8, targetReps = 8, loggedAtEpochMillis = 1L),
            SetLog(id = 2L, sessionId = 11L, exerciseId = 2L, weightKg = 100.0, reps = 5, targetReps = 5, loggedAtEpochMillis = 3L),
            SetLog(id = 3L, sessionId = 12L, exerciseId = 1L, weightKg = 80.0, reps = 8, targetReps = 8, loggedAtEpochMillis = 5L),
        )
        val summary = buildWeeklyStripSummary(sessions, sets, mapOf(1L to bench, 2L to squat), today)

        assertEquals(7, summary.days.size)
        assertEquals(WidgetPlateRegion.CHEST, summary.days[0].dominantRegion)
        assertEquals(null, summary.days[1].dominantRegion)
        assertEquals(WidgetPlateRegion.LEGS, summary.days[2].dominantRegion)
        assertEquals(true, summary.days[2].isToday)
        assertEquals(2, summary.sessionsThisWeek)
        assertEquals(2, summary.weekStreak)
    }

    @Test
    fun `freshMuscleRegionsSummary picks lowest-load regions`() {
        val intensities = mapOf(
            "CHEST" to 0.9f,
            "LATS" to 0.8f,
            "QUADS" to 0.1f,
            "BICEPS" to 0.0f,
        )
        val fresh = freshMuscleRegionsSummary(intensities, limit = 2)
        assertEquals(listOf("Shoulders", "Arms"), fresh)
    }
}
