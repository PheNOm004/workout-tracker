package com.lsing.timego.domain

import com.lsing.timego.data.Exercise
import com.lsing.timego.data.RIR_PROGRAM_PRESCRIPTIONS
import com.lsing.timego.data.SetLog
import com.lsing.timego.profile.ExperienceLevel
import com.lsing.timego.profile.TrainingGoal
import com.lsing.timego.profile.TrainingProfile
import org.junit.Assert.assertEquals
import org.junit.Test

class RestTimerTest {
    private val timer = RestTimerState(startedAtMillis = 1_000L, totalSeconds = 120)

    @Test
    fun `counts down in whole seconds and goes negative when over`() {
        assertEquals(120, timer.remainingSeconds(1_000L))
        assertEquals(119, timer.remainingSeconds(2_000L))
        assertEquals(0, timer.remainingSeconds(121_000L))
        assertEquals(-5, timer.remainingSeconds(126_000L))
    }

    @Test
    fun `adjust never drops below the minimum`() {
        assertEquals(135, timer.adjusted(15).totalSeconds)
        assertEquals(MIN_REST_SECONDS, timer.adjusted(-500).totalSeconds)
    }

    @Test
    fun `prescription rest wins over the default`() {
        assertEquals(150, restSecondsFor(RIR_PROGRAM_PRESCRIPTIONS.getValue("Pull-Up"), 90))
        assertEquals(90, restSecondsFor(null, 90))
    }

    @Test
    fun `adaptive rest nudges by RPE and static ignores everything`() {
        val heavy = RIR_PROGRAM_PRESCRIPTIONS.getValue("Pull-Up")
        assertEquals(180, restSecondsFor(heavy, 120, adaptive = true, lastRpe = 9))
        assertEquals(135, restSecondsFor(null, 150, adaptive = true, lastRpe = 5))
        assertEquals(120, restSecondsFor(heavy, 120, adaptive = false, lastRpe = 10))
    }

    @Test
    fun `combined weight entry is halved to per hand`() {
        assertEquals(17.5, combinedEntryToStored(35.0, combined = true), 0.0)
        assertEquals(35.0, storedToCombinedEntry(17.5, combined = true), 0.0)
        assertEquals(20.0, combinedEntryToStored(20.0, combined = false), 0.0)
    }

    @Test
    fun `after rest stays on an unfinished exercise then moves to the next unfinished one`() {
        val order = listOf(1L, 2L, 3L)
        val done = mapOf(1L to 2, 2L to 3, 3L to 0)
        val prescribed = mapOf(1L to 3, 2L to 3, 3L to 3)
        assertEquals(1L, nextExerciseAfterRest(order, 1L, { done[it] ?: 0 }, { prescribed[it] }))
        assertEquals(3L, nextExerciseAfterRest(order, 2L, { done[it] ?: 0 }, { prescribed[it] }))
        assertEquals(null, nextExerciseAfterRest(order, 3L, { 3 }, { 3 }))
        assertEquals(2L, nextExerciseAfterRest(order, 2L, { 5 }, { null }))
        assertEquals(null, nextExerciseAfterRest(order, 9L, { 0 }, { null }))
    }

    @Test
    fun `clock formatting`() {
        assertEquals("2:05", formatRestClock(125))
        assertEquals("+0:12", formatRestClock(-12))
    }

    @Test
    fun `entry toggles only appear where they make sense`() {
        assertEquals(false, supportsCombinedEntry("Hack Squat"))
        assertEquals(false, supportsCombinedEntry("Cable Lateral Raise"))
        assertEquals(true, supportsCombinedEntry("Dumbbell Bench Press"))
        assertEquals(true, supportsCombinedEntry("Lateral Raise"))
        assertEquals(true, supportsBothSides("Standing Quad Stretch"))
        assertEquals(false, supportsBothSides("Plank"))
    }

    @Test
    fun `endAtMillis and chronometerBaseElapsed convert wall clock to elapsedRealtime`() {
        assertEquals(121_000L, timer.endAtMillis)
        assertEquals(550_000L, chronometerBaseElapsed(endAtMillis = 121_000L, nowWallMillis = 100_000L, nowElapsedMillis = 529_000L))
    }

    @Test
    fun `shouldFireRestAlert deduplicates and rejects stale or premature alarms`() {
        // On-time fire
        assertEquals(true, shouldFireRestAlert(121_000L, 121_000L, 0L, 121_000L))
        // Within 500ms tolerance
        assertEquals(true, shouldFireRestAlert(121_000L, 121_000L, 0L, 120_600L))
        // Already alerted for this endAtMillis (dedupe)
        assertEquals(false, shouldFireRestAlert(121_000L, 121_000L, 121_000L, 121_000L))
        // Stale alarm after +15s adjustment
        assertEquals(false, shouldFireRestAlert(136_000L, 121_000L, 0L, 121_000L))
        // Dismissed timer
        assertEquals(false, shouldFireRestAlert(0L, 121_000L, 0L, 121_000L))
        // Premature wakeup
        assertEquals(false, shouldFireRestAlert(121_000L, 121_000L, 0L, 110_000L))
    }

    @Test
    fun `isRestOver returns true when alertedEndAt matches even if now is slightly early`() {
        assertEquals(true, isRestOver(endAtMillis = 121_000L, alertedEndAtMillis = 121_000L, nowMillis = 120_600L))
        assertEquals(false, isRestOver(endAtMillis = 121_000L, alertedEndAtMillis = 0L, nowMillis = 120_600L))
    }

    @Test
    fun `extendedBy starts fresh countdown when rest is already over and ignores negative adjustment`() {
        val over = RestTimerState(startedAtMillis = 1_000L, totalSeconds = 60)
        val extended = over.extendedBy(15, nowMillis = 80_000L)
        assertEquals(80_000L, extended.startedAtMillis)
        assertEquals(15, extended.totalSeconds)

        // Negative delta on an already-finished rest must be a no-op so it never re-fires the alert
        val unchanged = over.extendedBy(-15, nowMillis = 80_000L)
        assertEquals(over, unchanged)
    }

    @Test
    fun `isRestTooStaleToRestore flags finished rests older than 15 minutes`() {
        val endAt = 100_000L
        assertEquals(false, isRestTooStaleToRestore(endAt, nowMillis = endAt + 60_000L))
        assertEquals(false, isRestTooStaleToRestore(endAt, nowMillis = endAt + STALE_REST_OVER_MILLIS))
        assertEquals(true, isRestTooStaleToRestore(endAt, nowMillis = endAt + STALE_REST_OVER_MILLIS + 1L))
        assertEquals(false, isRestTooStaleToRestore(0L, nowMillis = 1_000_000L))
    }

    @Test
    fun `restAlarmDisposition handles on-time, short early wakeup, large early wakeup, and stale alarms`() {
        assertEquals(RestAlarmDisposition.DELIVER_NOW, restAlarmDisposition(121_000L, 121_000L, 0L, 121_000L))
        assertEquals(RestAlarmDisposition.DELIVER_NOW, restAlarmDisposition(121_000L, 121_000L, 0L, 120_500L))
        assertEquals(RestAlarmDisposition.WAIT_SHORT, restAlarmDisposition(121_000L, 121_000L, 0L, 118_500L))
        assertEquals(RestAlarmDisposition.RESCHEDULE, restAlarmDisposition(121_000L, 121_000L, 0L, 110_000L))
        assertEquals(RestAlarmDisposition.IGNORE, restAlarmDisposition(121_000L, 121_000L, 121_000L, 121_000L))
        assertEquals(RestAlarmDisposition.IGNORE, restAlarmDisposition(136_000L, 121_000L, 0L, 121_000L))
        assertEquals(RestAlarmDisposition.IGNORE, restAlarmDisposition(0L, 121_000L, 0L, 121_000L))
    }

    @Test
    fun `shouldStartRestAfterSet runs rest for ad hoc exercises after routine completion and skips only final planned set`() {
        val routineOrder = listOf(1L, 2L)
        val prescribed = mapOf(1L to 3, 2L to 3, 99L to 3, 100L to 2)
        // Routine completed: both 1 and 2 have 3/3 sets done.
        val doneAfterAddedSet1 = mapOf(1L to 3, 2L to 3, 99L to 1)
        assertEquals(true, shouldStartRestAfterSet(routineOrder, 99L, { doneAfterAddedSet1[it] ?: 0 }, { prescribed[it] }))

        val doneAfterAddedSet2 = mapOf(1L to 3, 2L to 3, 99L to 2)
        assertEquals(true, shouldStartRestAfterSet(routineOrder, 99L, { doneAfterAddedSet2[it] ?: 0 }, { prescribed[it] }))

        // Final planned set of the added exercise skips rest.
        val doneAfterAddedSet3 = mapOf(1L to 3, 2L to 3, 99L to 3)
        assertEquals(false, shouldStartRestAfterSet(routineOrder, 99L, { doneAfterAddedSet3[it] ?: 0 }, { prescribed[it] }))

        // Adding yet another ad hoc exercise starts rest normally again.
        val doneAfterSecondAddedSet1 = mapOf(1L to 3, 2L to 3, 99L to 3, 100L to 1)
        assertEquals(true, shouldStartRestAfterSet(routineOrder, 100L, { doneAfterSecondAddedSet1[it] ?: 0 }, { prescribed[it] }))
        val doneAfterSecondAddedSet2 = mapOf(1L to 3, 2L to 3, 99L to 3, 100L to 2)
        assertEquals(false, shouldStartRestAfterSet(routineOrder, 100L, { doneAfterSecondAddedSet2[it] ?: 0 }, { prescribed[it] }))

        // Added exercise with no plan always starts rest.
        val doneNoPlan = mapOf(1L to 3, 2L to 3, 101L to 5)
        assertEquals(true, shouldStartRestAfterSet(routineOrder, 101L, { doneNoPlan[it] ?: 0 }, { prescribed[it] }))
    }

    @Test
    fun `shouldStartRestAfterSet preserves mid-routine transitions and free-session behavior`() {
        val routineOrder = listOf(1L, 2L)
        val prescribed = mapOf(1L to 3, 2L to 3)
        // Mid-routine: set 1/3 on first exercise starts rest.
        assertEquals(true, shouldStartRestAfterSet(routineOrder, 1L, { if (it == 1L) 1 else 0 }, { prescribed[it] }))
        // Mid-routine: final set of first exercise starts rest toward second exercise.
        assertEquals(true, shouldStartRestAfterSet(routineOrder, 1L, { if (it == 1L) 3 else 0 }, { prescribed[it] }))
        // Final set of last routine exercise skips rest.
        assertEquals(false, shouldStartRestAfterSet(routineOrder, 2L, { 3 }, { prescribed[it] }))

        // Free session (empty routine order): skips only after final planned set, never when unplanned.
        assertEquals(true, shouldStartRestAfterSet(emptyList(), 1L, { 2 }, { 3 }))
        assertEquals(false, shouldStartRestAfterSet(emptyList(), 1L, { 3 }, { 3 }))
        assertEquals(true, shouldStartRestAfterSet(emptyList(), 1L, { 4 }, { null }))
    }

    @Test
    fun `resolveRestDisplay shows added exercise name and set count without referencing completed routine`() {
        val routineOrder = listOf(1L, 2L)
        val names = mapOf(1L to "Bench Press", 2L to "Barbell Row", 99L to "Bicep Curl")
        val done = mapOf(1L to 3, 2L to 3, 99L to 1)
        val prescribed = mapOf(1L to 3, 2L to 3, 99L to 3)

        val addedMeta = resolveRestDisplay(
            routineOrder = routineOrder,
            restedExerciseId = 99L,
            namesById = names,
            doneSets = { done[it] ?: 0 },
            prescribedSets = { prescribed[it] },
        )
        assertEquals(RestDisplayMeta(99L, "Bicep Curl", "Set 1/3"), addedMeta)

        // Unplanned added exercise omits denominator.
        val unplannedMeta = resolveRestDisplay(
            routineOrder = routineOrder,
            restedExerciseId = 99L,
            namesById = names,
            doneSets = { done[it] ?: 0 },
            prescribedSets = { null },
        )
        assertEquals(RestDisplayMeta(99L, "Bicep Curl", "Set 1"), unplannedMeta)

        // Mid-routine transition cues the next exercise.
        val transitionMeta = resolveRestDisplay(
            routineOrder = routineOrder,
            restedExerciseId = 1L,
            namesById = names,
            doneSets = { if (it == 1L) 3 else 0 },
            prescribedSets = { prescribed[it] },
        )
        assertEquals(RestDisplayMeta(2L, "Barbell Row", "Next · Set 1/3"), transitionMeta)

        // Preserves fallback label on adjust/restore when done count is 0.
        val fallbackMeta = resolveRestDisplay(
            routineOrder = routineOrder,
            restedExerciseId = 99L,
            namesById = names,
            doneSets = { 0 },
            prescribedSets = { 3 },
            fallbackExerciseName = "Bicep Curl",
            fallbackSetLabel = "Set 1/3",
        )
        assertEquals(RestDisplayMeta(99L, "Bicep Curl", "Set 1/3"), fallbackMeta)
    }

    @Test
    fun `standalone prescription drives adaptive rest duration, set label, and final-set skip for added exercises`() {
        val curl = Exercise(
            id = 99L,
            name = "Bicep Curl",
            muscleGroups = listOf("BICEPS"),
            category = "STRENGTH",
            isCustom = false,
            loggingType = "WEIGHT_REPS",
        )
        val profile = TrainingProfile(
            experience = ExperienceLevel.INTERMEDIATE,
            goal = TrainingGoal.HYPERTROPHY,
        )
        val standalone = requireNotNull(prescribeStandalone(curl, profile))
        // Small-muscle hypertrophy rest range is 45..90s -> midpoint 67s (not default 120s).
        assertEquals(67, restSecondsFor(standalone, defaultSeconds = 120, adaptive = true, lastRpe = null))
        assertEquals(97, restSecondsFor(standalone, defaultSeconds = 120, adaptive = true, lastRpe = 9))
        assertEquals(120, restSecondsFor(standalone, defaultSeconds = 120, adaptive = false, lastRpe = 9))

        val routineOrder = listOf(1L, 2L)
        assertEquals(true, shouldStartRestAfterSet(routineOrder, curl.id, { 1 }, { if (it == curl.id) standalone.sets else 3 }))
        assertEquals(false, shouldStartRestAfterSet(routineOrder, curl.id, { standalone.sets }, { if (it == curl.id) standalone.sets else 3 }))
        val meta = resolveRestDisplay(
            routineOrder = routineOrder,
            restedExerciseId = curl.id,
            namesById = mapOf(curl.id to curl.name),
            doneSets = { 1 },
            prescribedSets = { if (it == curl.id) standalone.sets else 3 },
        )
        assertEquals(RestDisplayMeta(curl.id, "Bicep Curl", "Set 1/${standalone.sets}"), meta)
    }

    @Test
    fun `effectiveRoutineOrder substitutes in-session swaps in place without adding ad hoc exercises`() {
        assertEquals(listOf(10L, 25L, 30L), effectiveRoutineOrder(listOf(10L, 20L, 30L), listOf(20L to 25L)))
        assertEquals(listOf(10L, 26L, 30L), effectiveRoutineOrder(listOf(10L, 20L, 30L), listOf(20L to 25L, 25L to 26L)))
        assertEquals(emptyList<Long>(), effectiveRoutineOrder(emptyList(), listOf(20L to 25L)))

        // Swapped-in routine exercise advances to the next routine exercise on its final set.
        val order = effectiveRoutineOrder(listOf(10L, 20L, 30L), listOf(20L to 25L))
        assertEquals(30L, nextExerciseAfterRest(order, 25L, { if (it == 25L) 3 else 0 }, { 3 }))
        assertEquals(true, shouldStartRestAfterSet(order, 25L, { if (it == 25L) 3 else 0 }, { 3 }))
    }

    @Test
    fun `workingSetCountAfterLog counts a just-logged set once whether or not Room has emitted it yet`() {
        val warmup = SetLog(id = 1L, sessionId = 1L, exerciseId = 99L, weightKg = 20.0, reps = 10, targetReps = 10, loggedAtEpochMillis = 1L, isWarmup = true)
        val set1 = SetLog(id = 2L, sessionId = 1L, exerciseId = 99L, weightKg = 40.0, reps = 10, targetReps = 10, loggedAtEpochMillis = 2L, isWarmup = false)
        val set2 = SetLog(id = 3L, sessionId = 1L, exerciseId = 99L, weightKg = 40.0, reps = 10, targetReps = 10, loggedAtEpochMillis = 3L, isWarmup = false)

        // Room has not emitted set2 yet -> adds 1.
        assertEquals(2, workingSetCountAfterLog(listOf(warmup, set1), justLoggedSetId = 3L))
        // Room already emitted set2 -> does not double-count.
        assertEquals(2, workingSetCountAfterLog(listOf(warmup, set1, set2), justLoggedSetId = 3L))
        // No just-logged set -> plain working-set count.
        assertEquals(2, workingSetCountAfterLog(listOf(warmup, set1, set2), justLoggedSetId = null))
    }

    @Test
    fun `effectiveHeadsUpLeadSeconds enforces off, minimum 20s rest, and one-third cap`() {
        assertEquals(null, effectiveHeadsUpLeadSeconds(totalSeconds = 120, configuredLeadSeconds = 0))
        assertEquals(null, effectiveHeadsUpLeadSeconds(totalSeconds = 19, configuredLeadSeconds = 10))
        assertEquals(6, effectiveHeadsUpLeadSeconds(totalSeconds = 20, configuredLeadSeconds = 10))
        assertEquals(8, effectiveHeadsUpLeadSeconds(totalSeconds = 24, configuredLeadSeconds = 15))
        assertEquals(10, effectiveHeadsUpLeadSeconds(totalSeconds = 30, configuredLeadSeconds = 10))
        assertEquals(10, effectiveHeadsUpLeadSeconds(totalSeconds = 30, configuredLeadSeconds = 15))
        assertEquals(15, effectiveHeadsUpLeadSeconds(totalSeconds = 45, configuredLeadSeconds = 15))
        assertEquals(10, effectiveHeadsUpLeadSeconds(totalSeconds = 120, configuredLeadSeconds = 10))
    }

    @Test
    fun `headsUpAtMillis schedules before end, moves on +15s and -15s, and skips when remaining is too short`() {
        val rest = RestTimerState(startedAtMillis = 1_000L, totalSeconds = 60) // endAt = 61_000
        assertEquals(
            HeadsUpSchedule(triggerAtMillis = 51_000L, leadSeconds = 10),
            headsUpAtMillis(rest, configuredLeadSeconds = 10, nowMillis = 1_000L),
        )

        // +15s moves the heads-up later by 15s.
        val plus15 = rest.extendedBy(15, nowMillis = 10_000L) // endAt = 76_000
        assertEquals(
            HeadsUpSchedule(triggerAtMillis = 66_000L, leadSeconds = 10),
            headsUpAtMillis(plus15, configuredLeadSeconds = 10, nowMillis = 10_000L),
        )

        // -15s moves the heads-up earlier by 15s when still in the future.
        val minus15 = rest.extendedBy(-15, nowMillis = 10_000L) // endAt = 46_000
        assertEquals(
            HeadsUpSchedule(triggerAtMillis = 36_000L, leadSeconds = 10),
            headsUpAtMillis(minus15, configuredLeadSeconds = 10, nowMillis = 10_000L),
        )

        // -15s when remaining time drops to <= lead time cancels the heads-up.
        assertEquals(null, headsUpAtMillis(minus15, configuredLeadSeconds = 10, nowMillis = 36_000L))

        // Already past the heads-up point or already ended -> null.
        assertEquals(null, headsUpAtMillis(rest, configuredLeadSeconds = 10, nowMillis = 51_000L))
        assertEquals(null, headsUpAtMillis(rest, configuredLeadSeconds = 10, nowMillis = 65_000L))

        // +15s on an already-ended rest creates a 15s rest (< 20s minimum) -> no heads-up.
        val extendedAfterOver = rest.extendedBy(15, nowMillis = 70_000L)
        assertEquals(null, headsUpAtMillis(extendedAfterOver, configuredLeadSeconds = 10, nowMillis = 70_000L))
    }

    @Test
    fun `shouldFireRestHeadsUp and restHeadsUpDisposition guard against duplicates, stale alarms, and firing after end`() {
        val endAt = 61_000L
        val headsUpAt = 51_000L
        // On-time fire
        assertEquals(true, shouldFireRestHeadsUp(endAt, endAt, headsUpAt, 0L, 0L, 51_000L))
        assertEquals(RestAlarmDisposition.DELIVER_NOW, restHeadsUpDisposition(endAt, endAt, headsUpAt, 0L, 0L, 51_000L))
        // Within 500ms tolerance
        assertEquals(true, shouldFireRestHeadsUp(endAt, endAt, headsUpAt, 0L, 0L, 50_600L))
        // Short early wakeup -> WAIT_SHORT
        assertEquals(RestAlarmDisposition.WAIT_SHORT, restHeadsUpDisposition(endAt, endAt, headsUpAt, 0L, 0L, 48_000L))
        // Large early wakeup -> RESCHEDULE
        assertEquals(RestAlarmDisposition.RESCHEDULE, restHeadsUpDisposition(endAt, endAt, headsUpAt, 0L, 0L, 40_000L))
        // Already fired heads-up (dedupe)
        assertEquals(false, shouldFireRestHeadsUp(endAt, endAt, headsUpAt, endAt, 0L, 51_000L))
        assertEquals(RestAlarmDisposition.IGNORE, restHeadsUpDisposition(endAt, endAt, headsUpAt, endAt, 0L, 51_000L))
        // End alert already fired
        assertEquals(false, shouldFireRestHeadsUp(endAt, endAt, headsUpAt, 0L, endAt, 51_000L))
        // Clock already at or past end -> never fire heads-up after end
        assertEquals(false, shouldFireRestHeadsUp(endAt, endAt, headsUpAt, 0L, 0L, 60_600L))
        assertEquals(RestAlarmDisposition.IGNORE, restHeadsUpDisposition(endAt, endAt, headsUpAt, 0L, 0L, 61_000L))
        // Stale alarm after +15s
        assertEquals(false, shouldFireRestHeadsUp(76_000L, endAt, headsUpAt, 0L, 0L, 51_000L))
        // Dismissed rest
        assertEquals(false, shouldFireRestHeadsUp(0L, endAt, headsUpAt, 0L, 0L, 51_000L))
    }

    @Test
    fun `formatHeadsUpNotificationText uses exercise name then set label fallback`() {
        assertEquals("Next set in 10 s: Bench Press", formatHeadsUpNotificationText(10, "Bench Press", "Set 1/3"))
        assertEquals("Next set in 5 s: Set 2/3", formatHeadsUpNotificationText(5, null, "Set 2/3"))
        assertEquals("Next set in 15 s", formatHeadsUpNotificationText(15, null, null))
    }
}
