package com.lsing.timego.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StallNudgeTest {
    private fun suggestion(status: PlateauStatus) = OverloadSuggestion(weightKg = 60.0, reps = 8, note = "", plateauStatus = status)

    @Test
    fun plateauingAndRegressingLiftsAreStalled() {
        assertTrue(isStalled(suggestion(PlateauStatus.PLATEAUING)))
        assertTrue(isStalled(suggestion(PlateauStatus.REGRESSING)))
    }

    @Test
    fun progressingRepeatingOrUnknownLiftsAreNotStalled() {
        assertFalse(isStalled(suggestion(PlateauStatus.PROGRESSING)))
        assertFalse(isStalled(suggestion(PlateauStatus.REPEATING)))
        assertFalse(isStalled(null))
    }

    @Test
    fun nudgeCopyIsPlainAndUsesNoDash() {
        assertEquals("Stalled for a few sessions. A swap might help.", STALL_NUDGE_TEXT)
    }
}
