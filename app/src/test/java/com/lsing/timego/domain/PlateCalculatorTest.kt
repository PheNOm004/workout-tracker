package com.lsing.timego.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlateCalculatorTest {
    @Test
    fun `barbell weight equal to bar returns empty plates`() {
        val load = calculateBarbellPlates(20.0, barWeightKg = 20.0)
        assertNotNull(load)
        assertEquals(emptyList<Double>(), load!!.platesPerSide)
        assertEquals(20.0, load.achievedTotalKg, 1e-6)
        assertEquals(0.0, load.remainderKg, 1e-6)
    }

    @Test
    fun `100kg on 20kg bar uses 25 and 15 per side`() {
        val load = calculateBarbellPlates(100.0, barWeightKg = 20.0)!!
        assertEquals(listOf(25.0, 15.0), load.platesPerSide)
        assertEquals(100.0, load.achievedTotalKg, 1e-6)
        assertEquals(0.0, load.remainderKg, 1e-6)
    }

    @Test
    fun `62_5kg on 20kg bar uses 20 and 1_25 per side`() {
        val load = calculateBarbellPlates(62.5, barWeightKg = 20.0)!!
        assertEquals(listOf(20.0, 1.25), load.platesPerSide)
        assertEquals(62.5, load.achievedTotalKg, 1e-6)
    }

    @Test
    fun `weight below bar returns null`() {
        assertNull(calculateBarbellPlates(15.0, barWeightKg = 20.0))
    }

    @Test
    fun `unloadable remainder is reported accurately`() {
        val load = calculateBarbellPlates(61.0, barWeightKg = 20.0)!!
        assertEquals(listOf(20.0), load.platesPerSide)
        assertEquals(60.0, load.achievedTotalKg, 1e-6)
        assertEquals(1.0, load.remainderKg, 1e-6)
    }

    @Test
    fun `ez bar defaults to 10kg`() {
        assertEquals(10.0, defaultBarWeightKg("EZ Bar Curl"), 1e-6)
        assertEquals(20.0, defaultBarWeightKg("Barbell Bench Press"), 1e-6)
    }

    @Test
    fun `isBarbellExercise identifies barbell lifts and excludes dumbbells cables machines`() {
        assertTrue(isBarbellExercise("Barbell Bench Press"))
        assertTrue(isBarbellExercise("Back Squat"))
        assertTrue(isBarbellExercise("Romanian Deadlift"))
        assertTrue(isBarbellExercise("EZ Bar Curl"))

        assertFalse(isBarbellExercise("Dumbbell Bench Press"))
        assertFalse(isBarbellExercise("Cable Row"))
        assertFalse(isBarbellExercise("Leg Press"))
        assertFalse(isBarbellExercise("Pull-Up"))
    }
}
