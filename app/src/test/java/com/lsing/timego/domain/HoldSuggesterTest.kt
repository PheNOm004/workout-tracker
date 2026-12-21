package com.lsing.timego.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HoldSuggesterTest {
    private val suggester = RuleBasedHoldSuggester()

    @Test
    fun `no history returns null`() {
        assertNull(suggester.suggestNext(emptyList(), emptyList(), "Plank"))
    }

    @Test
    fun `hit target hold suggests a longer duration`() {
        val history = listOf(HoldPerformance(durationSeconds = 30, targetDurationSeconds = 30))
        val result = suggester.suggestNext(history, emptyList(), "Plank")
        assertEquals(35, result!!.targetDurationSeconds)
        assertEquals(PlateauStatus.PROGRESSING, result.plateauStatus)
    }

    @Test
    fun `missed target hold suggests the same target`() {
        val history = listOf(HoldPerformance(durationSeconds = 20, targetDurationSeconds = 30))
        val result = suggester.suggestNext(history, emptyList(), "Plank")
        assertEquals(30, result!!.targetDurationSeconds)
        assertEquals(PlateauStatus.PROGRESSING, result.plateauStatus)
    }

    @Test
    fun `missed target twice in a row triggers deload`() {
        val history = listOf(
            HoldPerformance(durationSeconds = 20, targetDurationSeconds = 30),
            HoldPerformance(durationSeconds = 22, targetDurationSeconds = 30),
        )
        val result = suggester.suggestNext(history, emptyList(), "Plank")
        assertEquals(27, result!!.targetDurationSeconds)
        assertEquals("Deload: missed target hold twice in a row (target 27s)", result.note)
        assertEquals(PlateauStatus.REGRESSING, result.plateauStatus)
    }

    @Test
    fun `five holds flat oscillating with last hit target is PLATEAUING and holds duration`() {
        // Alternates 30 / 32 / 30 / 32 / 30 -- every hold clears its 30s target, so REGRESSING
        // can't trigger, but the window has no net trend (first-half/second-half averages equal)
        // and the last value (30) sits below the preceding average (31.0).
        val history = listOf(
            HoldPerformance(durationSeconds = 30, targetDurationSeconds = 30),
            HoldPerformance(durationSeconds = 32, targetDurationSeconds = 30),
            HoldPerformance(durationSeconds = 30, targetDurationSeconds = 30),
            HoldPerformance(durationSeconds = 32, targetDurationSeconds = 30),
            HoldPerformance(durationSeconds = 30, targetDurationSeconds = 30),
        )
        val result = suggester.suggestNext(history, emptyList(), "Plank")
        assertEquals(PlateauStatus.PLATEAUING, result!!.plateauStatus)
        assertEquals(30, result.targetDurationSeconds)
        assertEquals(true, result.note.contains("plateau", ignoreCase = true))
    }

    @Test
    fun `hitting target well past the ceiling on a mapped exercise suggests the next tier`() {
        // 45s held against a 30s target is 1.5x -- the ceiling threshold.
        val history = listOf(HoldPerformance(durationSeconds = 45, targetDurationSeconds = 30))
        val result = suggester.suggestNext(history, emptyList(), "Tuck Planche Hold")
        assertEquals(true, result!!.note.contains("Advanced Tuck Planche Hold"))
    }

    @Test
    fun `hitting target without reaching the ceiling on a mapped exercise does not suggest next tier`() {
        val history = listOf(HoldPerformance(durationSeconds = 32, targetDurationSeconds = 30))
        val result = suggester.suggestNext(history, emptyList(), "Tuck Planche Hold")
        assertEquals(false, result!!.note.contains("Advanced Tuck Planche Hold"))
    }

    @Test
    fun `ceiling hit on an exercise with no known progression falls through to normal suggestion`() {
        val history = listOf(HoldPerformance(durationSeconds = 45, targetDurationSeconds = 30))
        val result = suggester.suggestNext(history, emptyList(), "Plank")
        assertEquals(50, result!!.targetDurationSeconds)
    }

    @Test
    fun `ceiling hit on the top tier of a progression chain falls through to normal suggestion`() {
        val history = listOf(HoldPerformance(durationSeconds = 45, targetDurationSeconds = 30))
        val result = suggester.suggestNext(history, emptyList(), "Full Planche Hold")
        assertEquals(50, result!!.targetDurationSeconds)
    }

    @Test
    fun `hit target by a wide margin progresses from latest performed duration not stale target`() {
        val history = listOf(HoldPerformance(durationSeconds = 60, targetDurationSeconds = 43))
        val result = suggester.suggestNext(history, emptyList(), "Dead Hang")
        assertEquals(65, result!!.targetDurationSeconds)
        assertEquals(true, result.note.contains("65s"))
    }

    @Test
    fun `current session already has a working hold locks suggestion to its first entry`() {
        val currentSessionWorkingSets = listOf(
            HoldPerformance(durationSeconds = 35, targetDurationSeconds = 30),
            HoldPerformance(durationSeconds = 40, targetDurationSeconds = 30), // later hold -- must be ignored
        )
        val result = suggester.suggestNext(emptyList(), currentSessionWorkingSets, "Plank")
        assertEquals(35, result!!.targetDurationSeconds)
        assertEquals(PlateauStatus.REPEATING, result.plateauStatus)
        assertEquals("Repeating today's hold: 35s", result.note)
    }

    @Test
    fun `tier progression is skipped mid-session even if the ceiling is cleared`() {
        val currentSessionWorkingSets = listOf(HoldPerformance(durationSeconds = 45, targetDurationSeconds = 30))
        val result = suggester.suggestNext(emptyList(), currentSessionWorkingSets, "Tuck Planche Hold")
        assertEquals(45, result!!.targetDurationSeconds)
        assertEquals(PlateauStatus.REPEATING, result.plateauStatus)
        assertEquals(false, result.note.contains("Advanced Tuck Planche Hold"))
    }

    @Test
    fun `holdPlanLine formats sets target and rest or completion`() {
        assertEquals("3 x 65s \u00b7 1-2 min", holdPlanLine(targetSeconds = 65, plannedSets = 3, doneSets = 0))
        assertEquals("3 sets \u00b7 1-2 min", holdPlanLine(targetSeconds = null, plannedSets = 3, doneSets = 0))
        assertEquals("All 3 sets done", holdPlanLine(targetSeconds = 65, plannedSets = 3, doneSets = 3))
    }
}
