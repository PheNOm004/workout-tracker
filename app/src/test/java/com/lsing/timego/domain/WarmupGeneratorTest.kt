package com.lsing.timego.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WarmupGeneratorTest {
    @Test
    fun `100kg barbell generates 50, 70, 85 percent steps`() {
        val steps = generateWarmupSets(100.0, stepKg = 2.5, barWeightKg = 20.0)
        assertEquals(3, steps.size)
        assertEquals(WarmupStep(50.0, 8, "50%"), steps[0])
        assertEquals(WarmupStep(70.0, 5, "70%"), steps[1])
        assertEquals(WarmupStep(85.0, 2, "85%"), steps[2])
    }

    @Test
    fun `30kg dumbbell generates 2 steps rounded to 2kg`() {
        val steps = generateWarmupSets(30.0, stepKg = 2.0, barWeightKg = null)
        assertEquals(2, steps.size)
        assertEquals(WarmupStep(16.0, 8, "50%"), steps[0])
        assertEquals(WarmupStep(22.0, 4, "75%"), steps[1])
    }

    @Test
    fun `working weight equal to bar returns empty`() {
        assertTrue(generateWarmupSets(20.0, stepKg = 2.5, barWeightKg = 20.0).isEmpty())
    }

    @Test
    fun `25kg barbell deduplicates to single 20kg step`() {
        val steps = generateWarmupSets(25.0, stepKg = 2.5, barWeightKg = 20.0)
        assertEquals(listOf(WarmupStep(20.0, 8, "50%")), steps)
    }
}
