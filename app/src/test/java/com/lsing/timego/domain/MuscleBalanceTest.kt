package com.lsing.timego.domain

import com.lsing.timego.data.Exercise
import com.lsing.timego.data.SetLog
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class MuscleBalanceTest {
    private val legsExercise = Exercise(id = 1, name = "Squat", muscleGroups = listOf("QUADS"), isCustom = false)
    private val chestExercise = Exercise(id = 2, name = "Bench", muscleGroups = listOf("CHEST"), isCustom = false)

    @Test
    fun `primaryMuscleGroups excludes synergist and stabilizer tags below the primary-mover threshold`() {
        val benchPress = Exercise(
            id = 4,
            name = "Bench Press",
            muscleGroups = listOf("CHEST", "TRICEPS", "FRONT_DELTS"),
            muscleWeights = mapOf("CHEST" to 100, "TRICEPS" to 65, "FRONT_DELTS" to 40),
            isCustom = false,
        )

        assertEquals(setOf("CHEST"), primaryMuscleGroups(benchPress))
    }

    @Test
    fun `primaryMuscleGroups treats an unweighted tagged group as fully primary`() {
        assertEquals(setOf("QUADS"), primaryMuscleGroups(legsExercise))
    }

    @Test
    fun `lastTrainedDatesByMuscleGroup ignores synergist-only muscle groups`() {
        val benchPress = Exercise(
            id = 4,
            name = "Bench Press",
            muscleGroups = listOf("CHEST", "TRICEPS"),
            muscleWeights = mapOf("CHEST" to 100, "TRICEPS" to 65),
            isCustom = false,
        )
        val logs = listOf(
            SetLog(id = 1, sessionId = 1, exerciseId = 4, weightKg = 60.0, reps = 8, targetReps = 8, loggedAtEpochMillis = 0),
        )
        val exercisesById = mapOf(4L to benchPress)
        val sessionDateById = mapOf(1L to LocalDate.of(2026, 8, 5))

        val result = lastTrainedDatesByMuscleGroup(logs, exercisesById, sessionDateById)

        assertEquals(LocalDate.of(2026, 8, 5), result["CHEST"])
        assertEquals(null, result["TRICEPS"])
    }

    @Test
    fun `lastTrainedDatesByMuscleGroup takes the most recent date per group`() {
        val logs = listOf(
            SetLog(id = 1, sessionId = 1, exerciseId = 1, weightKg = 100.0, reps = 5, targetReps = 5, loggedAtEpochMillis = 0),
            SetLog(id = 2, sessionId = 2, exerciseId = 1, weightKg = 105.0, reps = 5, targetReps = 5, loggedAtEpochMillis = 0),
        )
        val exercisesById = mapOf(1L to legsExercise)
        val sessionDateById = mapOf(1L to LocalDate.of(2026, 8, 1), 2L to LocalDate.of(2026, 8, 5))

        val result = lastTrainedDatesByMuscleGroup(logs, exercisesById, sessionDateById)

        assertEquals(LocalDate.of(2026, 8, 5), result["QUADS"])
    }

    @Test
    fun `untrainedMuscleGroups flags groups never trained or stale`() {
        val lastTrained = mapOf("QUADS" to LocalDate.of(2026, 8, 5))
        val today = LocalDate.of(2026, 8, 14)

        val result = untrainedMuscleGroups(
            allGroups = listOf("QUADS", "CHEST"),
            lastTrainedByGroup = lastTrained,
            today = today,
            thresholdDays = 7,
        )

        assertEquals(listOf("QUADS", "CHEST"), result)
    }

    @Test
    fun `untrainedMuscleGroups excludes recently trained groups`() {
        val lastTrained = mapOf("QUADS" to LocalDate.of(2026, 8, 10))
        val today = LocalDate.of(2026, 8, 14)

        val result = untrainedMuscleGroups(
            allGroups = listOf("QUADS"),
            lastTrainedByGroup = lastTrained,
            today = today,
            thresholdDays = 7,
        )

        assertEquals(emptyList<String>(), result)
    }

    @Test
    fun `rankUntrainedMuscleGroups sorts most-neglected first`() {
        val lastTrained = mapOf(
            "QUADS" to LocalDate.of(2026, 8, 10), // 4 days ago
            "CHEST" to LocalDate.of(2026, 8, 1),  // 13 days ago
        )
        val today = LocalDate.of(2026, 8, 14)

        val result = rankUntrainedMuscleGroups(
            allGroups = listOf("QUADS", "CHEST"),
            lastTrainedByGroup = lastTrained,
            today = today,
        )

        assertEquals(listOf("CHEST", "QUADS"), result)
    }

    @Test
    fun `rankUntrainedMuscleGroups ranks never-trained groups above stale-but-trained ones`() {
        val lastTrained = mapOf("CHEST" to LocalDate.of(2026, 1, 1)) // very stale, but trained at least once
        val today = LocalDate.of(2026, 8, 14)

        val result = rankUntrainedMuscleGroups(
            allGroups = listOf("QUADS", "CHEST"), // QUADS never trained
            lastTrainedByGroup = lastTrained,
            today = today,
        )

        assertEquals(listOf("QUADS", "CHEST"), result)
    }

    @Test
    fun `rankUntrainedMuscleGroups returns groups unordered by name when equally stale`() {
        val lastTrained = mapOf(
            "QUADS" to LocalDate.of(2026, 8, 5),
            "CHEST" to LocalDate.of(2026, 8, 5),
        )
        val today = LocalDate.of(2026, 8, 14)

        val result = rankUntrainedMuscleGroups(
            allGroups = listOf("QUADS", "CHEST"),
            lastTrainedByGroup = lastTrained,
            today = today,
        )

        assertEquals(setOf("QUADS", "CHEST"), result.toSet())
        assertEquals(2, result.size)
    }

    @Test
    fun `muscleGroupsWorkedInSession unions muscle groups across a session's sets`() {
        val setLogs = listOf(
            SetLog(id = 1, sessionId = 10, exerciseId = 1, weightKg = 100.0, reps = 5, targetReps = 5, loggedAtEpochMillis = 0),
            SetLog(id = 2, sessionId = 10, exerciseId = 2, weightKg = 60.0, reps = 8, targetReps = 8, loggedAtEpochMillis = 0),
        )

        val result = muscleGroupsWorkedInSession(sessionId = 10, setLogs = setLogs, exercises = listOf(legsExercise, chestExercise))

        assertEquals(setOf("QUADS", "CHEST"), result)
    }

    @Test
    fun `muscleGroupsWorkedInSession ignores sets from other sessions`() {
        val setLogs = listOf(
            SetLog(id = 1, sessionId = 10, exerciseId = 1, weightKg = 100.0, reps = 5, targetReps = 5, loggedAtEpochMillis = 0),
            SetLog(id = 2, sessionId = 99, exerciseId = 2, weightKg = 60.0, reps = 8, targetReps = 8, loggedAtEpochMillis = 0),
        )

        val result = muscleGroupsWorkedInSession(sessionId = 10, setLogs = setLogs, exercises = listOf(legsExercise, chestExercise))

        assertEquals(setOf("QUADS"), result)
    }

    @Test
    fun `muscleGroupsWorkedInSession returns empty set for a session with no sets`() {
        val result = muscleGroupsWorkedInSession(sessionId = 10, setLogs = emptyList(), exercises = listOf(legsExercise))

        assertEquals(emptySet<String>(), result)
    }

    @Test
    fun `muscleGroupsWorkedInSession excludes synergist-only muscle groups`() {
        val benchPress = Exercise(
            id = 4,
            name = "Bench Press",
            muscleGroups = listOf("CHEST", "TRICEPS", "FRONT_DELTS"),
            muscleWeights = mapOf("CHEST" to 100, "TRICEPS" to 65, "FRONT_DELTS" to 40),
            isCustom = false,
        )
        val setLogs = listOf(
            SetLog(id = 1, sessionId = 10, exerciseId = 4, weightKg = 60.0, reps = 8, targetReps = 8, loggedAtEpochMillis = 0),
        )

        val result = muscleGroupsWorkedInSession(sessionId = 10, setLogs = setLogs, exercises = listOf(benchPress))

        assertEquals(setOf("CHEST"), result)
    }

    @Test
    fun `muscleGroupsWorkedInSession excludes warmup-category exercises`() {
        val warmup = Exercise(
            id = 6,
            name = "Jumping Jacks",
            muscleGroups = listOf("FULL_BODY"),
            isCustom = false,
            category = "WARMUP",
            loggingType = "DURATION_DISTANCE",
        )
        val setLogs = listOf(
            SetLog(id = 1, sessionId = 10, exerciseId = 6, weightKg = 0.0, reps = 0, targetReps = 0, loggedAtEpochMillis = 0),
        )

        assertEquals(emptySet<String>(), muscleGroupsWorkedInSession(10, setLogs, listOf(warmup)))
    }

    @Test
    fun `muscleGroupsAffectedInSession keeps secondary tags but excludes warmups`() {
        val pullUp = Exercise(
            id = 7,
            name = "Pull-Up",
            muscleGroups = listOf("LATS", "UPPER_BACK", "BICEPS"),
            isCustom = false,
            category = "CALISTHENICS",
            muscleWeights = mapOf("UPPER_BACK" to 65, "BICEPS" to 40),
        )
        val warmup = Exercise(
            id = 8,
            name = "Jumping Jacks",
            muscleGroups = listOf("FULL_BODY"),
            isCustom = false,
            category = "WARMUP",
            loggingType = "DURATION_DISTANCE",
        )
        val setLogs = listOf(
            SetLog(id = 1, sessionId = 10, exerciseId = 7, weightKg = 0.0, reps = 8, targetReps = 8, loggedAtEpochMillis = 0),
            SetLog(id = 2, sessionId = 10, exerciseId = 8, weightKg = 0.0, reps = 0, targetReps = 0, loggedAtEpochMillis = 1),
        )

        assertEquals(
            setOf("LATS", "UPPER_BACK", "BICEPS"),
            muscleGroupsAffectedInSession(10, setLogs, listOf(pullUp, warmup)),
        )
    }

    @Test
    fun `expandMuscleGroupRegions expands back and arms recommendations`() {
        assertEquals(
            setOf("LATS", "UPPER_BACK", "LOWER_BACK", "TRAPS", "BICEPS", "TRICEPS", "FOREARMS"),
            expandMuscleGroupRegions(setOf("UPPER_BACK", "BICEPS")),
        )
    }

    @Test
    fun `muscleGroupsWorkedInSession dedupes when two exercises share a muscle group`() {
        val secondLegsExercise = Exercise(id = 3, name = "Leg Press", muscleGroups = listOf("QUADS"), isCustom = false)
        val setLogs = listOf(
            SetLog(id = 1, sessionId = 10, exerciseId = 1, weightKg = 100.0, reps = 5, targetReps = 5, loggedAtEpochMillis = 0),
            SetLog(id = 2, sessionId = 10, exerciseId = 3, weightKg = 80.0, reps = 10, targetReps = 10, loggedAtEpochMillis = 0),
        )

        val result = muscleGroupsWorkedInSession(sessionId = 10, setLogs = setLogs, exercises = listOf(legsExercise, secondLegsExercise))

        assertEquals(setOf("QUADS"), result)
    }

    @Test
    fun `isCardioOnlySession is true when every non-warmup set is duration-distance logged`() {
        val running = Exercise(id = 5, name = "Running", muscleGroups = listOf("FULL_BODY"), isCustom = false, loggingType = "DURATION_DISTANCE")
        val setLogs = listOf(
            SetLog(id = 1, sessionId = 10, exerciseId = 5, weightKg = 0.0, reps = 0, targetReps = 0, loggedAtEpochMillis = 0, durationMinutes = 20.0),
        )

        assertEquals(true, isCardioOnlySession(setLogs, mapOf(5L to running)))
    }


    @Test
    fun `isCardioOnlySession is false when a weight-reps set is present`() {
        val setLogs = listOf(
            SetLog(id = 1, sessionId = 10, exerciseId = 1, weightKg = 100.0, reps = 5, targetReps = 5, loggedAtEpochMillis = 0),
        )

        assertEquals(false, isCardioOnlySession(setLogs, mapOf(1L to legsExercise)))
    }

    @Test
    fun `isCardioOnlySession ignores warmup sets when deciding`() {
        val warmupSquat = SetLog(id = 1, sessionId = 10, exerciseId = 1, weightKg = 20.0, reps = 5, targetReps = 5, loggedAtEpochMillis = 0, isWarmup = true)
        val running = Exercise(id = 5, name = "Running", muscleGroups = listOf("FULL_BODY"), isCustom = false, loggingType = "DURATION_DISTANCE")
        val cardioSet = SetLog(id = 2, sessionId = 10, exerciseId = 5, weightKg = 0.0, reps = 0, targetReps = 0, loggedAtEpochMillis = 0, durationMinutes = 20.0)

        assertEquals(true, isCardioOnlySession(listOf(warmupSquat, cardioSet), mapOf(1L to legsExercise, 5L to running)))
    }

    @Test
    fun `recommendSynergisticMuscleGroups pairs Back with Biceps or Pull synergists rather than push shoulders`() {
        val lastTrained = mapOf(
            "LATS" to LocalDate.of(2026, 8, 1),
            "SIDE_DELTS" to LocalDate.of(2026, 8, 2),
            "BICEPS" to LocalDate.of(2026, 8, 3),
        )
        val allGroups = listOf("LATS", "SIDE_DELTS", "BICEPS")
        val today = LocalDate.of(2026, 8, 14)

        val result = recommendSynergisticMuscleGroups(allGroups, lastTrained, today)

        assertEquals(listOf("LATS", "BICEPS"), result)
    }

    @Test
    fun `recommendSynergisticMuscleGroups pairs Quads with Hamstrings or Legs cluster`() {
        val lastTrained = mapOf(
            "QUADS" to LocalDate.of(2026, 8, 1),
            "TRICEPS" to LocalDate.of(2026, 8, 2),
            "HAMSTRINGS" to LocalDate.of(2026, 8, 4),
        )
        val allGroups = listOf("QUADS", "TRICEPS", "HAMSTRINGS")
        val today = LocalDate.of(2026, 8, 14)

        val result = recommendSynergisticMuscleGroups(allGroups, lastTrained, today)

        assertEquals(listOf("QUADS", "HAMSTRINGS"), result)
    }

    @Test
    fun `rankUntrainedMuscleGroups demotes groups trained in the last 48 hours`() {
        val today = LocalDate.of(2026, 8, 10)
        val lastTrained = mapOf(
            "CHEST" to LocalDate.of(2026, 8, 9), // 1 day ago: in active recovery (< 48h)
            "LATS" to LocalDate.of(2026, 8, 7),  // 3 days ago: fully recovered (>= 48h)
        )
        val allGroups = listOf("CHEST", "LATS")

        val result = rankUntrainedMuscleGroups(allGroups, lastTrained, today)

        // LATS is fully recovered so it must rank ahead of CHEST despite CHEST being trained recently
        assertEquals(listOf("LATS", "CHEST"), result)
    }

    @Test
    fun `recommendSynergisticMuscleGroups protects heavily worked synergists from next-day programming`() {
        val today = LocalDate.of(2026, 8, 10)
        // User trained Chest yesterday; Triceps was heavily loaded as a synergist yesterday
        val lastTrained = mapOf(
            "QUADS" to LocalDate.of(2026, 8, 5),    // 5 days ago (primary)
            "TRICEPS" to LocalDate.of(2026, 8, 1),  // primary trained 9 days ago, BUT:
        )
        val lastWorked = mapOf(
            "QUADS" to LocalDate.of(2026, 8, 5),
            "TRICEPS" to LocalDate.of(2026, 8, 9), // worked as synergist yesterday (< 48h)!
        )
        val allGroups = listOf("QUADS", "TRICEPS")

        val result = recommendSynergisticMuscleGroups(
            allGroups = allGroups,
            lastTrainedByGroup = lastTrained,
            today = today,
            lastWorkedByGroup = lastWorked,
        )

        // Quads must be recommended as primary because Triceps is in active recovery from yesterday
        assertEquals("QUADS", result.first())
    }

    @Test
    fun `workoutTargetGroups enforces kinetic purity for Back and Biceps pull workout`() {
        val targets = workoutTargetGroups(listOf("LATS", "BICEPS"))

        // Must include Pull groups
        assertEquals(true, "LATS" in targets)
        assertEquals(true, "UPPER_BACK" in targets)
        assertEquals(true, "BICEPS" in targets)
        assertEquals(true, "FOREARMS" in targets)

        // Must NOT include Push muscles or Triceps
        assertEquals(false, "TRICEPS" in targets)
        assertEquals(false, "FRONT_DELTS" in targets)
        assertEquals(false, "SIDE_DELTS" in targets)
        assertEquals(false, "CHEST" in targets)
    }

    @Test
    fun `recommendSynergisticMuscleGroups pairs stale Core with Legs or Pull rather than isolated abs`() {
        val today = LocalDate.of(2026, 8, 10)
        val lastTrained = mapOf(
            "ABS" to LocalDate.of(2026, 7, 1),      // very stale
            "QUADS" to LocalDate.of(2026, 8, 5),    // 5 days ago
            "HAMSTRINGS" to LocalDate.of(2026, 8, 5),
        )
        val allGroups = listOf("ABS", "QUADS", "HAMSTRINGS")

        val result = recommendSynergisticMuscleGroups(allGroups, lastTrained, today)

        assertEquals("ABS", result[0])
        assertEquals(true, result[1] == "QUADS" || result[1] == "HAMSTRINGS")
    }

    @Test
    fun `recommendSynergisticMuscleGroups treats Traps as Back and prioritizes Biceps or Posterior Chain`() {
        val today = LocalDate.of(2026, 8, 10)
        val lastTrained = mapOf(
            "TRAPS" to LocalDate.of(2026, 7, 1),      // very stale
            "BICEPS" to LocalDate.of(2026, 8, 5),     // 5 days ago
            "FRONT_DELTS" to LocalDate.of(2026, 8, 1),
        )
        val allGroups = listOf("TRAPS", "BICEPS", "FRONT_DELTS")

        val result = recommendSynergisticMuscleGroups(allGroups, lastTrained, today)

        assertEquals("TRAPS", result[0])
        assertEquals("BICEPS", result[1])
    }
    @Test
    fun `never-trained minor groups do not outrank genuinely overdue legs`() {
        val today = LocalDate.of(2026, 10, 14)
        val lastWorked = mapOf(
            "CHEST" to LocalDate.of(2026, 10, 10),
            "LATS" to LocalDate.of(2026, 10, 14),
            "QUADS" to LocalDate.of(2026, 8, 18),      // 57 days ago
            "HAMSTRINGS" to LocalDate.of(2026, 8, 18),
        )
        val allGroups = listOf("LOWER_BACK", "TRAPS", "OBLIQUES", "ADDUCTORS", "CHEST", "LATS", "QUADS", "HAMSTRINGS")

        val result = recommendSynergisticMuscleGroups(allGroups, lastWorked, today)

        assertEquals("QUADS", result[0])
    }

    @Test
    fun `muscleTrainingRhythms returns never-trained group with null date and empty buckets`() {
        val today = LocalDate.of(2026, 12, 21)

        val result = muscleTrainingRhythms(
            groups = listOf("ADDUCTORS"),
            setLogs = emptyList(),
            exercisesById = emptyMap(),
            sessionDateById = emptyMap(),
            today = today,
        )

        assertEquals(1, result.size)
        val item = result.single()
        assertEquals("ADDUCTORS", item.muscleGroup)
        assertEquals(null, item.daysSince)
        assertEquals(List(12) { 0 }, item.weeklySetCounts)
        assertEquals(null, item.lastTrainedDate)
        assertEquals(null, item.lastExerciseName)
        assertEquals(0, item.lastExerciseSetCount)
    }

    @Test
    fun `muscleTrainingRhythms populates rightmost bucket when trained this week`() {
        val today = LocalDate.of(2026, 12, 21)
        val calves = Exercise(id = 10, name = "Standing Calf Raise", muscleGroups = listOf("CALVES"), isCustom = false)
        val logs = listOf(
            SetLog(id = 1, sessionId = 1, exerciseId = 10, weightKg = 60.0, reps = 12, targetReps = 12, loggedAtEpochMillis = 100),
            SetLog(id = 2, sessionId = 1, exerciseId = 10, weightKg = 60.0, reps = 12, targetReps = 12, loggedAtEpochMillis = 200),
            SetLog(id = 3, sessionId = 1, exerciseId = 10, weightKg = 60.0, reps = 12, targetReps = 12, loggedAtEpochMillis = 300),
        )
        val sessions = mapOf(1L to today.minusDays(2))

        val result = muscleTrainingRhythms(
            groups = listOf("CALVES"),
            setLogs = logs,
            exercisesById = mapOf(10L to calves),
            sessionDateById = sessions,
            today = today,
        )

        val item = result.single()
        assertEquals(2, item.daysSince)
        assertEquals(listOf(0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 3), item.weeklySetCounts)
        assertEquals(today.minusDays(2), item.lastTrainedDate)
        assertEquals("Standing Calf Raise", item.lastExerciseName)
        assertEquals(3, item.lastExerciseSetCount)
    }

    @Test
    fun `muscleTrainingRhythms handles mid-window gap and sessions older than 12 weeks`() {
        val today = LocalDate.of(2026, 12, 21)
        val calves = Exercise(id = 10, name = "Standing Calf Raise", muscleGroups = listOf("CALVES"), isCustom = false)
        val traps = Exercise(id = 11, name = "Barbell Shrug", muscleGroups = listOf("TRAPS"), isCustom = false)
        val logs = listOf(
            SetLog(id = 1, sessionId = 1, exerciseId = 10, weightKg = 60.0, reps = 12, targetReps = 12, loggedAtEpochMillis = 100),
            SetLog(id = 2, sessionId = 1, exerciseId = 10, weightKg = 60.0, reps = 12, targetReps = 12, loggedAtEpochMillis = 200),
            SetLog(id = 3, sessionId = 2, exerciseId = 11, weightKg = 80.0, reps = 10, targetReps = 10, loggedAtEpochMillis = 300),
        )
        val sessions = mapOf(
            1L to today.minusDays(41), // 41 / 7 = 5 -> bucket 11 - 5 = 6
            2L to today.minusDays(90), // outside 84-day window
        )

        val result = muscleTrainingRhythms(
            groups = listOf("CALVES", "TRAPS"),
            setLogs = logs,
            exercisesById = mapOf(10L to calves, 11L to traps),
            sessionDateById = sessions,
            today = today,
        )

        val trapsItem = result.first { it.muscleGroup == "TRAPS" }
        assertEquals(90, trapsItem.daysSince)
        assertEquals(List(12) { 0 }, trapsItem.weeklySetCounts)
        assertEquals(today.minusDays(90), trapsItem.lastTrainedDate)
        assertEquals("Barbell Shrug", trapsItem.lastExerciseName)
        assertEquals(1, trapsItem.lastExerciseSetCount)

        val calvesItem = result.first { it.muscleGroup == "CALVES" }
        assertEquals(41, calvesItem.daysSince)
        assertEquals(listOf(0, 0, 0, 0, 0, 0, 2, 0, 0, 0, 0, 0), calvesItem.weeklySetCounts)
        assertEquals(today.minusDays(41), calvesItem.lastTrainedDate)
        assertEquals("Standing Calf Raise", calvesItem.lastExerciseName)
        assertEquals(2, calvesItem.lastExerciseSetCount)
    }

    @Test
    fun `muscleTrainingRhythms buckets exact week boundaries relative to today`() {
        val today = LocalDate.of(2026, 12, 21)
        val forearms = Exercise(id = 12, name = "Wrist Curl", muscleGroups = listOf("FOREARMS"), isCustom = false)
        val boundaryDaysAgo = listOf(0L, 6L, 7L, 13L, 77L, 83L, 84L)
        val sessions = boundaryDaysAgo.mapIndexed { idx, days -> (idx + 1L) to today.minusDays(days) }.toMap()
        val logs = boundaryDaysAgo.mapIndexed { idx, _ ->
            SetLog(
                id = idx + 1L,
                sessionId = idx + 1L,
                exerciseId = 12,
                weightKg = 20.0,
                reps = 15,
                targetReps = 15,
                loggedAtEpochMillis = (idx + 1L) * 100L,
            )
        }

        val item = muscleTrainingRhythms(
            groups = listOf("FOREARMS"),
            setLogs = logs,
            exercisesById = mapOf(12L to forearms),
            sessionDateById = sessions,
            today = today,
        ).single()

        // days 77 & 83 -> bucket 0; days 7 & 13 -> bucket 10; days 0 & 6 -> bucket 11; day 84 excluded
        assertEquals(listOf(2, 0, 0, 0, 0, 0, 0, 0, 0, 0, 2, 2), item.weeklySetCounts)
        assertEquals(0, item.daysSince)
    }

    @Test
    fun `muscleTrainingRhythms orders never-trained first then longest gap descending`() {
        val today = LocalDate.of(2026, 12, 21)
        val quads = Exercise(id = 1, name = "Squat", muscleGroups = listOf("QUADS"), isCustom = false)
        val chest = Exercise(id = 2, name = "Bench", muscleGroups = listOf("CHEST"), isCustom = false)
        val calves = Exercise(id = 3, name = "Calf Raise", muscleGroups = listOf("CALVES"), isCustom = false)
        val logs = listOf(
            SetLog(id = 1, sessionId = 1, exerciseId = 1, weightKg = 100.0, reps = 5, targetReps = 5, loggedAtEpochMillis = 1),
            SetLog(id = 2, sessionId = 2, exerciseId = 2, weightKg = 60.0, reps = 8, targetReps = 8, loggedAtEpochMillis = 2),
            SetLog(id = 3, sessionId = 3, exerciseId = 3, weightKg = 50.0, reps = 12, targetReps = 12, loggedAtEpochMillis = 3),
        )
        val sessions = mapOf(
            1L to today.minusDays(5),
            2L to today.minusDays(20),
            3L to today.minusDays(41),
        )

        val result = muscleTrainingRhythms(
            groups = listOf("QUADS", "CHEST", "ADDUCTORS", "CALVES"),
            setLogs = logs,
            exercisesById = mapOf(1L to quads, 2L to chest, 3L to calves),
            sessionDateById = sessions,
            today = today,
        )

        assertEquals(listOf("ADDUCTORS", "CALVES", "CHEST", "QUADS"), result.map { it.muscleGroup })
    }

    @Test
    fun `muscleTrainingRhythms excludes warmup and cardio sets and picks latest exercise on lastTrainedDate`() {
        val today = LocalDate.of(2026, 12, 21)
        val bench = Exercise(id = 1, name = "Bench Press", muscleGroups = listOf("CHEST"), isCustom = false)
        val fly = Exercise(id = 2, name = "Cable Fly", muscleGroups = listOf("CHEST"), isCustom = false)
        val cardio = Exercise(
            id = 3,
            name = "Rowing",
            muscleGroups = listOf("CHEST"),
            category = com.lsing.timego.data.ExerciseCategory.CARDIO.name,
            isCustom = false,
        )
        val lastDate = today.minusDays(14)
        val logs = listOf(
            SetLog(id = 1, sessionId = 1, exerciseId = 1, weightKg = 60.0, reps = 8, targetReps = 8, loggedAtEpochMillis = 100),
            SetLog(id = 2, sessionId = 1, exerciseId = 2, weightKg = 20.0, reps = 12, targetReps = 12, loggedAtEpochMillis = 200),
            SetLog(id = 3, sessionId = 1, exerciseId = 2, weightKg = 20.0, reps = 12, targetReps = 12, loggedAtEpochMillis = 300),
            SetLog(id = 4, sessionId = 1, exerciseId = 2, weightKg = 15.0, reps = 12, targetReps = 12, isWarmup = true, loggedAtEpochMillis = 400),
            SetLog(id = 5, sessionId = 2, exerciseId = 3, weightKg = 0.0, reps = 0, targetReps = 0, durationMinutes = 10.0, loggedAtEpochMillis = 500),
        )
        val sessions = mapOf(
            1L to lastDate,
            2L to today.minusDays(1),
        )

        val item = muscleTrainingRhythms(
            groups = listOf("CHEST"),
            setLogs = logs,
            exercisesById = mapOf(1L to bench, 2L to fly, 3L to cardio),
            sessionDateById = sessions,
            today = today,
        ).single()

        assertEquals(14, item.daysSince)
        assertEquals(lastDate, item.lastTrainedDate)
        assertEquals("Cable Fly", item.lastExerciseName)
        assertEquals(2, item.lastExerciseSetCount)
        assertEquals(listOf(0, 0, 0, 0, 0, 0, 0, 0, 0, 3, 0, 0), item.weeklySetCounts)
    }
}
