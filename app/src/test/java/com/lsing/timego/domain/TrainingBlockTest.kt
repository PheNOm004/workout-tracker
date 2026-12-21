package com.lsing.timego.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TrainingBlockTest {
    private val start = 20_000L

    @Test
    fun daysLeftCountsDownToTheEndOfTheBlock() {
        assertEquals(42, blockStatus(start, lengthWeeks = 6, todayEpochDay = start).daysLeft)
        assertEquals(12, blockStatus(start, lengthWeeks = 6, todayEpochDay = start + 30).daysLeft)
        assertEquals(1, blockStatus(start, lengthWeeks = 6, todayEpochDay = start + 41).daysLeft)
    }

    @Test
    fun theBlockIsDueOnItsLastDayAndStaysDue() {
        assertTrue(blockStatus(start, 6, start + 42).due)
        assertTrue(blockStatus(start, 6, start + 90).due)
        assertEquals(0, blockStatus(start, 6, start + 90).daysLeft)
        assertFalse(blockStatus(start, 6, start + 41).due)
    }

    @Test
    fun lengthIsClampedToSixToEightWeeks() {
        assertEquals(42, blockStatus(start, lengthWeeks = 2, todayEpochDay = start).daysLeft)
        assertEquals(56, blockStatus(start, lengthWeeks = 12, todayEpochDay = start).daysLeft)
    }

    @Test
    fun countdownTextReadsNaturally() {
        assertEquals("Accessory swap in 12 days", blockCountdownText(BlockStatus(daysLeft = 12, due = false)))
        assertEquals("Accessory swap in 1 day", blockCountdownText(BlockStatus(daysLeft = 1, due = false)))
        assertEquals("Accessory swap due", blockCountdownText(BlockStatus(daysLeft = 0, due = true)))
    }

    @Test
    fun theFirstTwoExercisesOfARoutineAreMainLiftsAndTheRestAreAccessories() {
        assertEquals(listOf(3L, 4L, 5L), accessoryExerciseIds(listOf(1L, 2L, 3L, 4L, 5L)))
        assertEquals(emptyList<Long>(), accessoryExerciseIds(listOf(1L, 2L)))
        assertEquals(emptyList<Long>(), accessoryExerciseIds(emptyList()))
    }

    @Test
    fun notificationFiresAtNineOnTheDueDayAndNeverInThePast() {
        val nineAm = 9 * 60 * 60 * 1000L
        val day = 24 * 60 * 60 * 1000L
        // Block ends 10 days from "today" at local midnight: 10 days and 9 hours ahead.
        assertEquals(10 * day + nineAm, millisUntilBlockNotification(start, 6, todayEpochDay = start + 32, millisIntoDay = 0))
        // Already due and past 9am: fire shortly rather than in the past.
        assertEquals(60_000L, millisUntilBlockNotification(start, 6, todayEpochDay = start + 50, millisIntoDay = nineAm + 1))
    }
}
