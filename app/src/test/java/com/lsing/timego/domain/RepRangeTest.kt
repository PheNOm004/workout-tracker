package com.lsing.timego.domain

import com.lsing.timego.data.Prescription
import com.lsing.timego.data.SetLog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RepRangeTest {
    private fun set(sessionId: Long, weightKg: Double, reps: Int, isWarmup: Boolean = false) =
        SetLog(sessionId = sessionId, exerciseId = 1, weightKg = weightKg, reps = reps, targetReps = reps, loggedAtEpochMillis = 0, isWarmup = isWarmup)

    @Test
    fun `fewer than 3 distinct sessions at the weight returns null`() {
        val sets = listOf(set(1, 60.0, 8), set(1, 60.0, 9), set(2, 60.0, 10))
        assertNull(repRangeAtWeight(sets, 60.0))
    }

    @Test
    fun `3 distinct sessions at the weight returns min-max range`() {
        val sets = listOf(set(1, 60.0, 8), set(2, 60.0, 12), set(3, 60.0, 10))
        val range = repRangeAtWeight(sets, 60.0)
        assertEquals(8, range!!.floor)
        assertEquals(12, range.ceiling)
    }

    @Test
    fun `sets at a different weight are excluded`() {
        val sets = listOf(set(1, 60.0, 8), set(2, 60.0, 12), set(3, 60.0, 10), set(4, 65.0, 20))
        val range = repRangeAtWeight(sets, 60.0)
        assertEquals(12, range!!.ceiling)
    }

    @Test
    fun `warmup sets are excluded even if they would otherwise meet the session threshold`() {
        val sets = listOf(set(1, 60.0, 8, isWarmup = true), set(2, 60.0, 12, isWarmup = true), set(3, 60.0, 10, isWarmup = true))
        assertNull(repRangeAtWeight(sets, 60.0))
    }

    @Test
    fun `multiple sets in the same session count as one session toward the threshold`() {
        val sets = listOf(set(1, 60.0, 8), set(1, 60.0, 9), set(2, 60.0, 10), set(3, 60.0, 11))
        val range = repRangeAtWeight(sets, 60.0)
        assertEquals(8, range!!.floor)
        assertEquals(11, range.ceiling)
    }

    @Test
    fun `program prescription rep range wins over goal default and history`() {
        val calfPlan = Prescription(sets = 2, repMin = 12, repMax = 20, restMinSec = 45, restMaxSec = 90, rpeLow = 8, rpeHigh = 10, tempo = "controlled")
        val range = effectiveRepRange(
            prescription = calfPlan,
            historyRepRange = RepRange(6, 12),
            goalRepRange = RepRange(6, 12),
            isCalisthenics = false,
        )
        assertEquals(RepRange(12, 20), range)
    }

    @Test
    fun `program prescription rep range applies to calisthenics too`() {
        val crunchPlan = Prescription(sets = 2, repMin = 10, repMax = 15, restMinSec = 60, restMaxSec = 120, rpeLow = 6, rpeHigh = 8, tempo = "controlled")
        val range = effectiveRepRange(
            prescription = crunchPlan,
            historyRepRange = null,
            goalRepRange = RepRange(6, 12),
            isCalisthenics = true,
        )
        assertEquals(RepRange(10, 15), range)
    }
}
