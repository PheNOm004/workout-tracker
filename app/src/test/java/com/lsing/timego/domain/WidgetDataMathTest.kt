package com.lsing.timego.domain

import com.lsing.timego.data.Exercise
import com.lsing.timego.data.ExerciseCategory
import com.lsing.timego.data.LoggingType
import com.lsing.timego.data.Routine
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

    @Test
    fun `buildRegionLegendRows includes all six regions including Shoulders and Core`() {
        val intensities = mapOf(
            "CHEST" to 0.9f,
            "LATS" to 0.9f,
            "FRONT_DELTS" to 0.9f,
            "QUADS" to 0.9f,
            "BICEPS" to 0.9f,
            "ABS" to 0.0f,
        )
        val ready = freshMuscleRegionsSummary(intensities, limit = 1).single()
        assertEquals("Core", ready)

        val rows = buildRegionLegendRows(
            mapOf(
                WidgetPlateRegion.CHEST to 1,
                WidgetPlateRegion.BACK to 2,
                WidgetPlateRegion.SHOULDERS to 3,
                WidgetPlateRegion.LEGS to 0,
                WidgetPlateRegion.ARMS to 4,
                WidgetPlateRegion.CORE to null,
            ),
        )
        assertEquals(WidgetPlateRegion.entries, rows.map { it.region })
        assertEquals(null, rows.first { it.region.label == ready }.daysSince)
        assertEquals(3, rows.first { it.region == WidgetPlateRegion.SHOULDERS }.daysSince)
    }

    @Test
    fun `regionDaysSinceTrained ignores synergists so lower-body day does not mark Arms 0d`() {
        val today = LocalDate.of(2026, 12, 22)
        val threeDaysAgo = today.minusDays(3)
        val deadlift = Exercise(
            id = 3L,
            name = "Suitcase Deadlift",
            muscleGroups = listOf("GLUTES", "QUADS", "LOWER_BACK", "FOREARMS"),
            isCustom = false,
            muscleWeights = mapOf("GLUTES" to 100, "QUADS" to 60, "LOWER_BACK" to 45, "FOREARMS" to 40),
            category = ExerciseCategory.STRENGTH.name,
            loggingType = LoggingType.WEIGHT_REPS.name,
        )
        val curl = Exercise(
            id = 4L,
            name = "Barbell Curl",
            muscleGroups = listOf("BICEPS", "FOREARMS"),
            isCustom = false,
            muscleWeights = mapOf("BICEPS" to 100, "FOREARMS" to 40),
            category = ExerciseCategory.STRENGTH.name,
            loggingType = LoggingType.WEIGHT_REPS.name,
        )
        val sets = listOf(
            SetLog(id = 1L, sessionId = 10L, exerciseId = 4L, weightKg = 30.0, reps = 10, targetReps = 10, loggedAtEpochMillis = 1L),
            SetLog(id = 2L, sessionId = 11L, exerciseId = 3L, weightKg = 80.0, reps = 6, targetReps = 6, loggedAtEpochMillis = 2L),
            // Warmup curl today must also not mark Arms 0d
            SetLog(id = 3L, sessionId = 11L, exerciseId = 4L, weightKg = 10.0, reps = 10, targetReps = 10, isWarmup = true, loggedAtEpochMillis = 3L),
        )
        val sessionDates = mapOf(10L to threeDaysAgo, 11L to today)
        val exercisesById = mapOf(3L to deadlift, 4L to curl)

        val days = regionDaysSinceTrained(sets, exercisesById, sessionDates, today)

        assertEquals(0, days[WidgetPlateRegion.LEGS])
        assertEquals(3, days[WidgetPlateRegion.ARMS])
        assertEquals(null, days[WidgetPlateRegion.BACK])
    }

    @Test
    fun `buildLastSessionLabel and widgetRoutineLastDoneDates reflect today's active Lower B over 4d old Lower A`() {
        val today = LocalDate.of(2026, 12, 22)
        val fourDaysAgo = today.minusDays(4)
        val lowerA = Routine(id = 1L, name = "Lower A", daysOfWeek = emptyList())
        val lowerB = Routine(id = 2L, name = "Lower B", daysOfWeek = emptyList())
        val sessions = listOf(
            WorkoutSession(id = 10L, routineId = 1L, date = fourDaysAgo, startEpochMillis = 1000L, endEpochMillis = 2000L),
            // Today's Lower B has logged sets but is not yet closed
            WorkoutSession(id = 11L, routineId = 2L, date = today, startEpochMillis = 3000L, endEpochMillis = null),
            // Empty unstarted active session should be ignored
            WorkoutSession(id = 12L, routineId = 1L, date = today, startEpochMillis = 4000L, endEpochMillis = null),
        )
        val sets = listOf(
            SetLog(id = 1L, sessionId = 10L, exerciseId = 2L, weightKg = 100.0, reps = 5, targetReps = 5, loggedAtEpochMillis = 1500L),
            SetLog(id = 2L, sessionId = 11L, exerciseId = 2L, weightKg = 100.0, reps = 5, targetReps = 5, loggedAtEpochMillis = 3500L),
        )

        val label = buildLastSessionLabel(sessions, sets, listOf(lowerA, lowerB), today)
        assertEquals("Lower B · Today", label)

        val lastDone = widgetRoutineLastDoneDates(sessions, sets, emptyMap())
        assertEquals(fourDaysAgo, lastDone[1L])
        assertEquals(today, lastDone[2L])
    }

    @Test
    fun `buildNeglectedMusclesWidgetSummary orders never first then longest gap and truncates`() {
        val twelveWeeks = List(12) { 0 }
        val rhythms = listOf(
            MuscleTrainingRhythm("CHEST", daysSince = 14, weeklySetCounts = twelveWeeks, lastTrainedDate = null, lastExerciseName = null, lastExerciseSetCount = 0),
            MuscleTrainingRhythm("UPPER_BACK", daysSince = 41, weeklySetCounts = twelveWeeks, lastTrainedDate = null, lastExerciseName = null, lastExerciseSetCount = 0),
            MuscleTrainingRhythm("CALVES", daysSince = null, weeklySetCounts = twelveWeeks, lastTrainedDate = null, lastExerciseName = null, lastExerciseSetCount = 0),
            MuscleTrainingRhythm("QUADS", daysSince = 21, weeklySetCounts = twelveWeeks, lastTrainedDate = null, lastExerciseName = null, lastExerciseSetCount = 0),
            MuscleTrainingRhythm("BICEPS", daysSince = 9, weeklySetCounts = twelveWeeks, lastTrainedDate = null, lastExerciseName = null, lastExerciseSetCount = 0),
        )

        val summary = buildNeglectedMusclesWidgetSummary(rhythms, limit = 4)

        assertEquals(5, summary.totalNeglectedCount)
        assertEquals(listOf("CALVES", "UPPER_BACK", "QUADS", "CHEST"), summary.rows.map { it.muscleGroup })
        assertEquals("Calves", summary.rows[0].displayName)
        assertEquals(WidgetPlateRegion.LEGS, summary.rows[0].region)
        assertEquals("Never", summary.rows[0].daysLabel)
        assertEquals("Upper Back", summary.rows[1].displayName)
        assertEquals(WidgetPlateRegion.BACK, summary.rows[1].region)
        assertEquals("41 d", summary.rows[1].daysLabel)
    }

    @Test
    fun `buildNeglectedMusclesWidgetSummary computes lastSessionWeekIndex bounds`() {
        val twelveWeeks = List(12) { 0 }
        val rhythms = listOf(
            MuscleTrainingRhythm("CHEST", daysSince = 0, weeklySetCounts = twelveWeeks, lastTrainedDate = null, lastExerciseName = null, lastExerciseSetCount = 0),
            MuscleTrainingRhythm("LATS", daysSince = 7, weeklySetCounts = twelveWeeks, lastTrainedDate = null, lastExerciseName = null, lastExerciseSetCount = 0),
            MuscleTrainingRhythm("QUADS", daysSince = 83, weeklySetCounts = twelveWeeks, lastTrainedDate = null, lastExerciseName = null, lastExerciseSetCount = 0),
            MuscleTrainingRhythm("GLUTES", daysSince = 84, weeklySetCounts = twelveWeeks, lastTrainedDate = null, lastExerciseName = null, lastExerciseSetCount = 0),
            MuscleTrainingRhythm("ABS", daysSince = null, weeklySetCounts = twelveWeeks, lastTrainedDate = null, lastExerciseName = null, lastExerciseSetCount = 0),
        )

        val byGroup = buildNeglectedMusclesWidgetSummary(rhythms, limit = 10).rows.associateBy { it.muscleGroup }

        assertEquals(11, byGroup.getValue("CHEST").lastSessionWeekIndex)
        assertEquals(10, byGroup.getValue("LATS").lastSessionWeekIndex)
        assertEquals(0, byGroup.getValue("QUADS").lastSessionWeekIndex)
        assertEquals(-1, byGroup.getValue("GLUTES").lastSessionWeekIndex)
        assertEquals(-1, byGroup.getValue("ABS").lastSessionWeekIndex)
    }

    @Test
    fun `buildNeglectedMusclesWidgetSummary handles empty input and zero limit`() {
        val empty = buildNeglectedMusclesWidgetSummary(emptyList())
        assertEquals(emptyList<NeglectedMuscleWidgetRow>(), empty.rows)
        assertEquals(0, empty.totalNeglectedCount)

        val rhythms = listOf(
            MuscleTrainingRhythm("CHEST", daysSince = 14, weeklySetCounts = List(12) { 0 }, lastTrainedDate = null, lastExerciseName = null, lastExerciseSetCount = 0),
        )
        val zeroLimit = buildNeglectedMusclesWidgetSummary(rhythms, limit = 0)
        assertEquals(emptyList<NeglectedMuscleWidgetRow>(), zeroLimit.rows)
        assertEquals(1, zeroLimit.totalNeglectedCount)
    }
}
