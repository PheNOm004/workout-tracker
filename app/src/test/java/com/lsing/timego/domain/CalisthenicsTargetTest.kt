package com.lsing.timego.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class CalisthenicsTargetTest {
    @Test
    fun addedWeightIsNeverNegative() {
        assertEquals(0.0, targetAddedKg(targetTotalKg = 76.2, bodyWeightKg = 78.0), 1e-9)
        assertEquals(5.0, targetAddedKg(targetTotalKg = 83.0, bodyWeightKg = 78.0), 1e-9)
    }

    @Test
    fun effectiveTotalLoadAlignsAddedWeightWithCurrentBodyWeight() {
        val total = effectiveTotalLoadKg(storedWeightKg = 70.0, addedWeightKg = 10.0, currentBodyWeightKg = 75.0)
        assertEquals(85.0, total, 1e-9)
        assertEquals(12.5, targetAddedKg(total + 2.5, bodyWeightKg = 75.0), 1e-9)
    }
}
