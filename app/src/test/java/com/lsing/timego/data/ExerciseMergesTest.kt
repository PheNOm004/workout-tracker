package com.lsing.timego.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExerciseMergesTest {
    @Test
    fun everyKeptNameIsInSeed() {
        val seedNames = SEED_EXERCISES.map { it.name }.toSet()
        assertTrue(EXERCISE_MERGES.values.all { it in seedNames })
    }

    @Test
    fun noDroppedNameIsInSeedOrSeedRoutines() {
        val seedNames = SEED_EXERCISES.map { it.name }.toSet()
        val routineNames = ALL_SEED_ROUTINES.flatMap { it.exerciseNames }.toSet()
        assertTrue(EXERCISE_MERGES.keys.none { it in seedNames || it in routineNames })
    }

    @Test
    fun searchAliasesForRearDeltFlyContainsReverseFly() {
        assertEquals(listOf("Reverse Fly"), searchAliasesFor("Rear Delt Fly"))
    }

    @Test
    fun searchAliasesForSmithInclinePressCoversBothDroppedNames() {
        assertEquals(
            setOf("Incline Smith Machine Press", "Smith Machine Incline Bench Press"),
            searchAliasesFor("Smith Machine Incline Press").toSet(),
        )
    }
}
