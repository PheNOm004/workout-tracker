package com.lsing.timego.ui.log

import com.lsing.timego.data.Exercise
import com.lsing.timego.data.SetLog
import com.lsing.timego.domain.ReferenceSet
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReferenceLineTest {
    private fun set(kg: Double, reps: Int) =
        SetLog(id = 1, sessionId = 1, exerciseId = 1, weightKg = kg, reps = reps, targetReps = reps, loggedAtEpochMillis = 1)

    private val other = Exercise(id = 2, name = "Leg Press", muscleGroups = listOf("QUADS"), isCustom = false)

    @Test
    fun ownHistoryHasNoSourceSuffix() {
        assertEquals("Last 100 kg \u00d7 8", referenceLine(ReferenceSet(set(100.0, 8), from = null)))
    }

    @Test
    fun historyFromAnotherExerciseNamesIt() {
        assertEquals("Last 62.5 kg \u00d7 10 on Leg Press", referenceLine(ReferenceSet(set(62.5, 10), from = other)))
    }

    @Test
    fun noReferenceOrNoRepsMeansNoLine() {
        assertNull(referenceLine(null))
        assertNull(referenceLine(ReferenceSet(set(0.0, 0), from = null)))
    }
}
