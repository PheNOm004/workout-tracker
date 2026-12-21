package com.lsing.timego.domain

import com.lsing.timego.data.Exercise
import com.lsing.timego.data.Prescription
import com.lsing.timego.data.TrainingLean
import com.lsing.timego.profile.ExperienceLevel
import com.lsing.timego.profile.MovementLimitation
import com.lsing.timego.profile.SessionDurationRange
import com.lsing.timego.profile.TrainingGoal
import com.lsing.timego.profile.TrainingProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PrescriptionEngineTest {
    private var nextId = 1L
    private fun exercise(name: String, muscles: List<String>, weights: Map<String, Int> = emptyMap(), category: String = "STRENGTH", logging: String = "WEIGHT_REPS") =
        Exercise(id = nextId++, name = name, muscleGroups = muscles, isCustom = false, category = category, loggingType = logging, muscleWeights = weights)

    private val bench = exercise("Barbell Bench Press", listOf("CHEST", "TRICEPS", "FRONT_DELTS"), mapOf("TRICEPS" to 65, "FRONT_DELTS" to 40))
    private val machinePress = exercise("Machine Chest Press", listOf("CHEST", "TRICEPS", "FRONT_DELTS"), mapOf("TRICEPS" to 55, "FRONT_DELTS" to 40))
    private val fly = exercise("Dumbbell Fly", listOf("CHEST", "FRONT_DELTS"), mapOf("FRONT_DELTS" to 25))
    private val lateral = exercise("Lateral Raise", listOf("SIDE_DELTS"))
    private val curl = exercise("Hammer Curl", listOf("BICEPS", "FOREARMS"), mapOf("FOREARMS" to 30))
    private val legExtension = exercise("Leg Extension", listOf("QUADS"))
    private val overhead = exercise("Overhead Press", listOf("FRONT_DELTS", "SIDE_DELTS", "TRICEPS"), mapOf("SIDE_DELTS" to 60, "TRICEPS" to 50))
    private val behindNeck = exercise("Behind-the-Neck Press", listOf("FRONT_DELTS", "SIDE_DELTS", "TRICEPS"), mapOf("SIDE_DELTS" to 60, "TRICEPS" to 50))
    private val plank = exercise("Plank", listOf("ABS"), category = "CALISTHENICS", logging = "HOLD")
    private val running = exercise("Running", listOf("FULL_BODY"), category = "CARDIO", logging = "DURATION_DISTANCE")

    private fun profile(
        goal: TrainingGoal? = TrainingGoal.HYPERTROPHY,
        experience: ExperienceLevel? = ExperienceLevel.INTERMEDIATE,
        days: Int? = 4,
        duration: SessionDurationRange? = SessionDurationRange.MINUTES_60_PLUS,
        avoids: Set<MovementLimitation> = emptySet(),
    ) = TrainingProfile(goal = goal, experience = experience, trainingDaysPerWeek = days, sessionDuration = duration, movementLimitations = avoids, modality = TrainingLean.STRENGTH)

    @Test
    fun exercisesAreSortedIntoTheFourTypes() {
        assertEquals(ExerciseKind.HEAVY_COMPOUND, exerciseKind(bench))
        assertEquals(ExerciseKind.OTHER_COMPOUND, exerciseKind(machinePress))
        assertEquals(ExerciseKind.ISOLATION, exerciseKind(fly))
        assertEquals(ExerciseKind.ISOLATION, exerciseKind(legExtension))
        assertEquals(ExerciseKind.SMALL_MUSCLE, exerciseKind(lateral))
        assertEquals(ExerciseKind.SMALL_MUSCLE, exerciseKind(curl))
    }

    @Test
    fun holdsAndCardioGetNoPrescription() {
        assertNull(exerciseKind(plank))
        assertNull(exerciseKind(running))
        assertEquals(emptyMap<String, Any>(), prescribeRoutine(listOf(plank, running), profile()))
    }

    @Test
    fun hypertrophyHeavyCompoundUsesModerateRepsAndLongRest() {
        val rx = prescribeRoutine(listOf(bench), profile())["Barbell Bench Press"]!!
        assertEquals(6, rx.repMin); assertEquals(10, rx.repMax)
        assertEquals(120, rx.restMinSec); assertEquals(180, rx.restMaxSec)
        assertEquals(7, rx.rpeLow); assertEquals(9, rx.rpeHigh)
    }

    @Test
    fun goalChangesTheRepRangeAndRestForTheSameExercise() {
        val strength = prescribeRoutine(listOf(bench), profile(goal = TrainingGoal.STRENGTH))["Barbell Bench Press"]!!
        assertEquals(3, strength.repMin); assertEquals(6, strength.repMax); assertEquals(180, strength.restMinSec)
        val endurance = prescribeRoutine(listOf(bench), profile(goal = TrainingGoal.ENDURANCE))["Barbell Bench Press"]!!
        assertEquals(12, endurance.repMin); assertTrue(endurance.restMaxSec <= 90)
    }

    @Test
    fun exerciseTypeChangesTheRepRangeUnderOneGoal() {
        val rx = prescribeRoutine(listOf(bench, fly, curl), profile())
        assertEquals(6, rx.getValue("Barbell Bench Press").repMin)
        assertEquals(10, rx.getValue("Dumbbell Fly").repMin)
        assertEquals(12, rx.getValue("Hammer Curl").repMin)
        assertTrue(rx.getValue("Hammer Curl").restMaxSec < rx.getValue("Barbell Bench Press").restMaxSec)
    }

    @Test
    fun withoutAGoalOrExperienceThereAreNoNumbers() {
        assertEquals(emptyMap<String, Any>(), prescribeRoutine(listOf(bench), profile(goal = null)))
        assertEquals(emptyMap<String, Any>(), prescribeRoutine(listOf(bench), profile(experience = null)))
    }

    @Test
    fun moreExperienceMeansMoreSetsForTheSameRoutine() {
        val twiceAWeek = listOf(listOf(machinePress))
        val novice = prescribeRoutine(listOf(bench, fly), profile(experience = ExperienceLevel.NOVICE), twiceAWeek)["Barbell Bench Press"]!!.sets
        val advanced = prescribeRoutine(listOf(bench, fly), profile(experience = ExperienceLevel.ADVANCED), twiceAWeek)["Barbell Bench Press"]!!.sets
        assertTrue("novice $novice advanced $advanced", advanced > novice)
    }

    @Test
    fun aMuscleTrainedMoreOftenGetsFewerSetsPerSession() {
        val once = prescribeRoutine(listOf(bench, fly), profile())["Barbell Bench Press"]!!.sets
        val twice = prescribeRoutine(listOf(bench, fly), profile(), otherScheduledRoutines = listOf(listOf(machinePress)))["Barbell Bench Press"]!!.sets
        assertTrue("once $once twice $twice", twice < once)
    }

    @Test
    fun setsAreTrimmedToFitTheSessionLengthButNeverBelowTwo() {
        val routine = listOf(bench, machinePress, fly, lateral, curl, legExtension)
        val long = prescribeRoutine(routine, profile(duration = SessionDurationRange.MINUTES_60_PLUS)).values.sumOf { it.sets }
        val short = prescribeRoutine(routine, profile(duration = SessionDurationRange.MINUTES_15_TO_30))
        assertTrue(short.values.sumOf { it.sets } < long)
        assertTrue(short.values.all { it.sets >= 2 })
    }

    @Test
    fun aShoulderAvoidAdjustsOverheadWorkAndFlagsTheWorstMoves() {
        val rx = prescribeRoutine(listOf(overhead, behindNeck, legExtension), profile(avoids = setOf(MovementLimitation.SHOULDERS)))
        val normal = prescribeRoutine(listOf(overhead), profile())["Overhead Press"]!!
        val adjusted = rx.getValue("Overhead Press")
        assertTrue(adjusted.repMin > normal.repMin)
        assertTrue(adjusted.rpeHigh <= 8)
        assertTrue(adjusted.note!!.contains("Shoulders"))
        val avoided = rx.getValue("Behind-the-Neck Press")
        assertTrue(avoided.sets <= 2)
        assertTrue(avoided.note!!.contains("swap", ignoreCase = true))
        assertNull(rx.getValue("Leg Extension").note)
    }

    @Test
    fun everyPrescriptionExplainsWhereItsNumbersCameFrom() {
        val reasons = prescribeRoutine(listOf(bench), profile()).getValue("Barbell Bench Press").reasons
        assertTrue(reasons.any { it.contains("heavy compound", ignoreCase = true) })
        assertTrue(reasons.any { it.contains("Hypertrophy") })
        assertTrue(reasons.any { it.contains("Intermediate") })
        assertTrue(reasons.any { it.contains("60", ignoreCase = true) })
        assertNotNull(reasons.firstOrNull { it.contains("adaptive coach", ignoreCase = true) })
    }

    @Test
    fun aTypicalPushDayForTheOwnersProfileIsSensibleAndFitsTheSession() {
        val incline = exercise("Incline Dumbbell Press", listOf("CHEST", "FRONT_DELTS", "TRICEPS"), mapOf("FRONT_DELTS" to 55, "TRICEPS" to 50))
        val pushdown = exercise("Tricep Pushdown", listOf("TRICEPS"))
        val routine = listOf(bench, incline, overhead, lateral, pushdown, fly)
        val rx = prescribeRoutine(routine, profile(avoids = setOf(MovementLimitation.SHOULDERS)), otherScheduledRoutines = listOf(listOf(machinePress, overhead)))
        assertEquals(routine.size, rx.size)
        assertTrue("total ${rx.values.sumOf { it.sets }}", rx.values.sumOf { it.sets } <= 18)
        assertTrue(rx.values.all { it.sets in 2..5 })
        assertTrue(rx.getValue("Barbell Bench Press").sets >= 3)
        assertTrue(rx.getValue("Overhead Press").note!!.contains("Shoulders"))
    }

    @Test
    fun anExerciseOutsideAnyRoutineStillGetsNumbersFromAnAssumedTypicalSession() {
        val declineFly = exercise("Decline Cable Fly", listOf("CHEST", "FRONT_DELTS"), mapOf("FRONT_DELTS" to 25))
        val rx = prescribeStandalone(declineFly, profile())!!
        assertEquals(10, rx.repMin); assertEquals(15, rx.repMax)
        assertTrue(rx.sets in 2..4)
        assertTrue(rx.reasons.any { it.contains("typical session", ignoreCase = true) })
        assertNull(prescribeStandalone(plank, profile()))
    }

    @Test
    fun ownPrescriptionsAlwaysWinOverTheStartingRules() {
        val own = Prescription(2, 8, 12, 120, 180, 7, 9, "controlled")
        val rules = prescribeRoutine(listOf(legExtension), profile())
        assertEquals(own, withOwnPrescriptions(rules, mapOf("Leg Extension" to own)).getValue("Leg Extension"))
    }
}
