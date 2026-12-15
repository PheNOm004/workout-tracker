package com.lsing.timego.domain

import com.lsing.timego.data.Exercise
import com.lsing.timego.data.ExerciseCategory
import com.lsing.timego.data.SetLog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class SystemicFatigueTest {
    private val now = 1_700_000_000_000L
    private val exercises = mapOf(
        1L to Exercise(id = 1, name = "Bench Press", muscleGroups = listOf("CHEST"), isCustom = false, category = ExerciseCategory.STRENGTH.name),
        2L to Exercise(id = 2, name = "Back Squat", muscleGroups = listOf("QUADS"), isCustom = false, category = ExerciseCategory.STRENGTH.name),
        3L to Exercise(id = 3, name = "Barbell Row", muscleGroups = listOf("UPPER_BACK"), isCustom = false, category = ExerciseCategory.STRENGTH.name),
    )

    private fun set(exId: Long, rpe: Int? = null, daysAgo: Long = 1L) =
        SetLog(id = exId, sessionId = 1, exerciseId = exId, weightKg = 80.0, reps = 8, targetReps = 8, loggedAtEpochMillis = now - daysAgo * 86_400_000L, rpe = rpe)

    @Test
    fun `two regressing exercises triggers systemic deload signal`() {
        val suggestions = mapOf(
            1L to OverloadSuggestion(80.0, 8, "", PlateauStatus.REGRESSING),
            2L to OverloadSuggestion(100.0, 5, "", PlateauStatus.REGRESSING),
        )
        val signal = detectSystemicFatigue(suggestions, exercises, listOf(set(1), set(2)), now)
        assertNotNull(signal)
        assertEquals(2, signal!!.regressingCount)
    }

    @Test
    fun `three plateauing exercises triggers systemic deload signal`() {
        val suggestions = mapOf(
            1L to OverloadSuggestion(80.0, 8, "", PlateauStatus.PLATEAUING),
            2L to OverloadSuggestion(100.0, 5, "", PlateauStatus.PLATEAUING),
            3L to OverloadSuggestion(70.0, 8, "", PlateauStatus.PLATEAUING),
        )
        val signal = detectSystemicFatigue(suggestions, exercises, listOf(set(1), set(2), set(3)), now)
        assertNotNull(signal)
        assertEquals(3, signal!!.plateauingCount)
    }

    @Test
    fun `two plateauing with high RPE share triggers systemic deload signal`() {
        val suggestions = mapOf(
            1L to OverloadSuggestion(80.0, 8, "", PlateauStatus.PLATEAUING),
            2L to OverloadSuggestion(100.0, 5, "", PlateauStatus.PLATEAUING),
        )
        val sets = listOf(set(1, rpe = 9), set(1, rpe = 10), set(2, rpe = 9), set(2, rpe = 8))
        val signal = detectSystemicFatigue(suggestions, exercises, sets, now)
        assertNotNull(signal)
    }

    @Test
    fun `single plateauing exercise does not trigger systemic deload`() {
        val suggestions = mapOf(
            1L to OverloadSuggestion(80.0, 8, "", PlateauStatus.PLATEAUING),
            2L to OverloadSuggestion(100.0, 5, "", PlateauStatus.PROGRESSING),
        )
        assertNull(detectSystemicFatigue(suggestions, exercises, listOf(set(1), set(2)), now))
    }

    @Test
    fun `stale sets older than 14 days are ignored`() {
        val suggestions = mapOf(
            1L to OverloadSuggestion(80.0, 8, "", PlateauStatus.REGRESSING),
            2L to OverloadSuggestion(100.0, 5, "", PlateauStatus.REGRESSING),
        )
        assertNull(detectSystemicFatigue(suggestions, exercises, listOf(set(1, daysAgo = 20), set(2, daysAgo = 20)), now))
    }
}
