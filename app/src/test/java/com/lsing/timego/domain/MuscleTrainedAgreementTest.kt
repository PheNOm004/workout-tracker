package com.lsing.timego.domain

import com.lsing.timego.data.Exercise
import com.lsing.timego.data.ExerciseCategory
import com.lsing.timego.data.LoggingType
import com.lsing.timego.data.MuscleGroup
import com.lsing.timego.data.SetLog
import com.lsing.timego.data.WorkoutSession
import com.lsing.timego.ui.log.selectMostNeglectedMuscles
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class MuscleTrainedAgreementTest {
    private val today = LocalDate.of(2026, 12, 22)

    private val seatedCableRow = Exercise(
        id = 1L,
        name = "Seated Cable Row",
        muscleGroups = listOf("LATS", "UPPER_BACK", "TRAPS", "BICEPS", "REAR_DELTS"),
        isCustom = false,
        muscleWeights = mapOf("UPPER_BACK" to 65, "TRAPS" to 30, "BICEPS" to 35, "REAR_DELTS" to 40),
        category = ExerciseCategory.STRENGTH.name,
        loggingType = LoggingType.WEIGHT_REPS.name,
    )

    private val barbellRow = Exercise(
        id = 2L,
        name = "Barbell Row",
        muscleGroups = listOf("LATS", "UPPER_BACK", "TRAPS", "BICEPS", "LOWER_BACK", "REAR_DELTS"),
        isCustom = false,
        muscleWeights = mapOf("UPPER_BACK" to 70, "TRAPS" to 30, "BICEPS" to 35, "LOWER_BACK" to 40, "REAR_DELTS" to 40),
        category = ExerciseCategory.STRENGTH.name,
        loggingType = LoggingType.WEIGHT_REPS.name,
    )

    private val conventionalDeadlift = Exercise(
        id = 3L,
        name = "Conventional Deadlift",
        muscleGroups = listOf("GLUTES", "HAMSTRINGS", "LOWER_BACK", "TRAPS", "FOREARMS", "UPPER_BACK"),
        isCustom = false,
        muscleWeights = mapOf("HAMSTRINGS" to 70, "GLUTES" to 75, "LOWER_BACK" to 45, "TRAPS" to 25, "FOREARMS" to 30, "UPPER_BACK" to 35),
        category = ExerciseCategory.STRENGTH.name,
        loggingType = LoggingType.WEIGHT_REPS.name,
    )

    private val suitcaseDeadlift = Exercise(
        id = 4L,
        name = "Suitcase Deadlift",
        muscleGroups = listOf("GLUTES", "QUADS", "LOWER_BACK", "OBLIQUES", "FOREARMS", "TRAPS", "UPPER_BACK"),
        isCustom = false,
        muscleWeights = mapOf("QUADS" to 60, "LOWER_BACK" to 45, "OBLIQUES" to 45, "FOREARMS" to 40, "TRAPS" to 20, "UPPER_BACK" to 35),
        category = ExerciseCategory.STRENGTH.name,
        loggingType = LoggingType.WEIGHT_REPS.name,
    )

    @Test
    fun `traps trained via synergist rows with enough volume counts as trained everywhere`() {
        val pullDate = today.minusDays(2)
        val sessions = listOf(WorkoutSession(id = 10L, date = pullDate, routineId = null, startEpochMillis = 1L, endEpochMillis = 2L))
        val sets = (1L..4L).map { i ->
            SetLog(id = i, sessionId = 10L, exerciseId = seatedCableRow.id, weightKg = 50.0, reps = 10, targetReps = 10, loggedAtEpochMillis = i * 100L)
        } + (5L..8L).map { i ->
            SetLog(id = i, sessionId = 10L, exerciseId = barbellRow.id, weightKg = 50.0, reps = 10, targetReps = 10, loggedAtEpochMillis = i * 100L)
        }
        val exercisesById = mapOf(seatedCableRow.id to seatedCableRow, barbellRow.id to barbellRow)
        val sessionDateById = mapOf(10L to pullDate)

        val distribution = muscleDistributionForTimeframe(ProgressTimeframe.WEEK, sessions, sets, exercisesById, today)
        val summaries = muscleGroupSetSummaryForTimeframe(ProgressTimeframe.WEEK, sessions, sets, exercisesById, today)
        val rhythms = muscleTrainingRhythms(listOf(MuscleGroup.TRAPS.name), sets, exercisesById, sessionDateById, today)
        val trapsRhythm = rhythms.single()
        val neglectedQuickAdd = selectMostNeglectedMuscles(sets, exercisesById, sessionDateById, today, limit = 20)

        assertTrue("Progress map should show TRAPS", (distribution[MuscleGroup.TRAPS.name] ?: 0f) > 0f)
        assertEquals(MuscleSetSummary(bestWeightKg = 50.0, bestReps = 10, setCount = 8), summaries[MuscleGroup.TRAPS.name])
        assertEquals(2, trapsRhythm.daysSince)
        assertEquals(pullDate, trapsRhythm.lastTrainedDate)
        assertFalse(
            "TRAPS trained 2 days ago must not appear in stale neglected list",
            neglectedQuickAdd.any { it.muscleGroup == MuscleGroup.TRAPS.name },
        )
    }

    @Test
    fun `lower-body day with light forearm synergist work does not mark Arms or Forearms as trained`() {
        val sessions = listOf(WorkoutSession(id = 20L, date = today, routineId = null, startEpochMillis = 1L, endEpochMillis = 2L))
        // 2 sets of Suitcase Deadlift -> Forearms weight 40 -> 0.80 effective sets (< 1.0)
        // 3 sets of Conventional Deadlift on another day would be 0.90 (< 1.0)
        val sets = listOf(
            SetLog(id = 1L, sessionId = 20L, exerciseId = suitcaseDeadlift.id, weightKg = 60.0, reps = 8, targetReps = 8, loggedAtEpochMillis = 100L),
            SetLog(id = 2L, sessionId = 20L, exerciseId = suitcaseDeadlift.id, weightKg = 60.0, reps = 8, targetReps = 8, loggedAtEpochMillis = 200L),
        )
        val exercisesById = mapOf(suitcaseDeadlift.id to suitcaseDeadlift)
        val sessionDateById = mapOf(20L to today)

        val regionDays = regionDaysSinceTrained(sets, exercisesById, sessionDateById, today)
        val forearmRhythm = muscleTrainingRhythms(listOf(MuscleGroup.FOREARMS.name), sets, exercisesById, sessionDateById, today).single()
        val distribution = muscleDistributionForTimeframe(ProgressTimeframe.WEEK, sessions, sets, exercisesById, today)
        val summaries = muscleGroupSetSummaryForTimeframe(ProgressTimeframe.WEEK, sessions, sets, exercisesById, today)

        assertNull("Arms region must not be marked trained by leg day", regionDays[WidgetPlateRegion.ARMS])
        assertNull("Forearms must stay untrained on light synergist leg day", forearmRhythm.daysSince)
        assertNull("Progress map must agree and not light up Forearms", distribution[MuscleGroup.FOREARMS.name])
        assertNull("Progress popup must agree and omit Forearms", summaries[MuscleGroup.FOREARMS.name])
    }

    @Test
    fun `never-trained muscle still reports Never across neglected ranking and widget`() {
        val pullDate = today.minusDays(2)
        val sessions = listOf(WorkoutSession(id = 10L, date = pullDate, routineId = null, startEpochMillis = 1L, endEpochMillis = 2L))
        val sets = (1L..4L).map { i ->
            SetLog(id = i, sessionId = 10L, exerciseId = seatedCableRow.id, weightKg = 50.0, reps = 10, targetReps = 10, loggedAtEpochMillis = i * 100L)
        }
        val exercisesById = mapOf(seatedCableRow.id to seatedCableRow)
        val sessionDateById = mapOf(10L to pullDate)

        val rhythms = muscleTrainingRhythms(listOf(MuscleGroup.CALVES.name), sets, exercisesById, sessionDateById, today)
        val widgetSummary = buildNeglectedMusclesWidgetSummary(rhythms, limit = 4)
        val distribution = muscleDistributionForTimeframe(ProgressTimeframe.WEEK, sessions, sets, exercisesById, today)

        assertNull(rhythms.single().daysSince)
        assertEquals("Never", widgetSummary.rows.single().daysLabel)
        assertNull(distribution[MuscleGroup.CALVES.name])
    }

    @Test
    fun `progress map, popup summary, and neglected ranking agree on every muscle in the same week`() {
        val pullDate = today.minusDays(2)
        val legDate = today.minusDays(1)
        val sessions = listOf(
            WorkoutSession(id = 10L, date = pullDate, routineId = null, startEpochMillis = 1L, endEpochMillis = 2L),
            WorkoutSession(id = 11L, date = legDate, routineId = null, startEpochMillis = 3L, endEpochMillis = 4L),
        )
        val sets = (1L..4L).map { i ->
            SetLog(id = i, sessionId = 10L, exerciseId = seatedCableRow.id, weightKg = 50.0, reps = 10, targetReps = 10, loggedAtEpochMillis = i * 100L)
        } + (5L..7L).map { i ->
            SetLog(id = i, sessionId = 11L, exerciseId = conventionalDeadlift.id, weightKg = 100.0, reps = 5, targetReps = 5, loggedAtEpochMillis = i * 100L)
        }
        val exercisesById = mapOf(seatedCableRow.id to seatedCableRow, conventionalDeadlift.id to conventionalDeadlift)
        val sessionDateById = mapOf(10L to pullDate, 11L to legDate)
        val allGroups = MuscleGroup.entries.filterNot { it == MuscleGroup.FULL_BODY }.map { it.name }

        val distribution = muscleDistributionForTimeframe(ProgressTimeframe.WEEK, sessions, sets, exercisesById, today)
        val summaries = muscleGroupSetSummaryForTimeframe(ProgressTimeframe.WEEK, sessions, sets, exercisesById, today)
        val rhythms = muscleTrainingRhythms(allGroups, sets, exercisesById, sessionDateById, today)
        val trainedInNeglected = rhythms.filter { it.daysSince != null }.map { it.muscleGroup }.toSet()

        assertEquals("Progress map and neglected ranking must agree on trained muscles", trainedInNeglected, distribution.keys)
        assertEquals("Progress popup and neglected ranking must agree on trained muscles", trainedInNeglected, summaries.keys)
        assertTrue("TRAPS (4 x 0.30 = 1.20 on pull day) must be trained", MuscleGroup.TRAPS.name in trainedInNeglected)
        assertFalse("FOREARMS (3 x 0.30 = 0.90 on leg day) must not be trained", MuscleGroup.FOREARMS.name in trainedInNeglected)
    }
}
