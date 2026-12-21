package com.lsing.timego.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class RotationRecordTest {
    private val swap = RotationSwap(routineId = 5, fromId = 11, toId = 22)

    @Test
    fun aRecordSurvivesEncodingAndDecoding() {
        assertEquals(listOf(swap), decodeRotation(encodeRotation(listOf(swap))))
    }

    @Test
    fun garbledEntriesAreSkippedRatherThanBreakingRestore() {
        assertEquals(listOf(swap), decodeRotation(setOf("5:11:22", "nonsense", "1:2", "a:b:c")))
    }

    @Test
    fun reversingSwapsTheDirection() {
        assertEquals(RotationSwap(routineId = 5, fromId = 22, toId = 11), swap.reversed())
    }

    @Test
    fun stagingTheSameExerciseAgainReplacesTheEarlierChoice() {
        val staged = stageSwap(listOf(swap), RotationSwap(5, 11, 33))
        assertEquals(listOf(RotationSwap(5, 11, 33)), staged)
    }

    @Test
    fun stagingDifferentExercisesKeepsBoth() {
        val staged = stageSwap(listOf(swap), RotationSwap(5, 12, 44))
        assertEquals(listOf(swap, RotationSwap(5, 12, 44)), staged)
    }

    @Test
    fun unstagingRemovesOnlyThatRoutinesExercise() {
        val staged = listOf(swap, RotationSwap(6, 11, 55))
        assertEquals(listOf(RotationSwap(6, 11, 55)), unstageSwap(staged, routineId = 5, fromId = 11))
    }

    @Test
    fun exercisesAlreadyChosenInARoutineAreNotOfferedTwice() {
        val staged = listOf(swap)
        assertEquals(setOf(22L), stagedTargets(staged, routineId = 5))
        assertEquals(emptySet<Long>(), stagedTargets(staged, routineId = 6))
    }
}
