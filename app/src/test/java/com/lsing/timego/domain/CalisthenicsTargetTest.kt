package com.lsing.timego.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class CalisthenicsTargetTest {
    @Test
    fun addedWeightIsNeverNegative() {
        assertEquals(0.0, targetAddedKg(targetTotalKg = 76.2, bodyWeightKg = 78.0), 1e-9)
        assertEquals(5.0, targetAddedKg(targetTotalKg = 83.0, bodyWeightKg = 78.0), 1e-9)
    }
}
