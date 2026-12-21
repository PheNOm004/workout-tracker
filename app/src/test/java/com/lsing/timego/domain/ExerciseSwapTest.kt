package com.lsing.timego.domain

import com.lsing.timego.data.Exercise
import com.lsing.timego.data.SetLog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ExerciseSwapTest {
    private fun exercise(id: Long, name: String, key: String? = "k$id", custom: Boolean = false) =
        Exercise(id = id, name = name, catalogueKey = key, muscleGroups = listOf("QUADS"), isCustom = custom)

    private fun set(id: Long, exerciseId: Long, at: Long) =
        SetLog(id = id, sessionId = 1, exerciseId = exerciseId, weightKg = 100.0, reps = 8, targetReps = 8, loggedAtEpochMillis = at)

    private val hack = exercise(1, "Hack Squat")
    private val legPress = exercise(2, "Leg Press")
    private val pendulum = exercise(3, "Pendulum Squat")
    private val custom = exercise(4, "My Squat", key = null, custom = true)
    private val library = listOf(hack, legPress, pendulum, custom)
    private val keys = mapOf("k1" to listOf("k2", "k3", "k404"), "k2" to listOf("k1"))

    @Test
    fun alternativesFollowTheCuratedOrderAndSkipMissingKeys() {
        assertEquals(listOf(legPress, pendulum), alternativesFor(hack, library, keys))
    }

    @Test
    fun customExerciseHasNoAlternatives() {
        assertEquals(emptyList<Exercise>(), alternativesFor(custom, library, keys))
    }

    @Test
    fun swapReplacesAnExerciseNobodyHasLoggedYet() {
        assertEquals(listOf(2L, 9L), applySessionSwaps(listOf(1L, 9L), listOf(1L to 2L), loggedIds = emptySet()))
    }

    @Test
    fun swapKeepsTheOriginalNextToTheAlternativeOnceSetsAreLogged() {
        assertEquals(listOf(1L, 2L, 9L), applySessionSwaps(listOf(1L, 9L), listOf(1L to 2L), loggedIds = setOf(1L)))
    }

    @Test
    fun swapToAnExerciseAlreadyInTheSessionDoesNotDuplicateIt() {
        assertEquals(listOf(2L, 9L), applySessionSwaps(listOf(1L, 2L, 9L), listOf(1L to 2L), loggedIds = emptySet()))
    }

    @Test
    fun chainedSwapsResolveInOrder() {
        assertEquals(listOf(3L), applySessionSwaps(listOf(1L), listOf(1L to 2L, 2L to 3L), loggedIds = emptySet()))
    }

    @Test
    fun swapAppliesToLoggedExerciseNotInRoutineList() {
        assertEquals(listOf(1L, 2L), applySessionSwaps(emptyList(), listOf(1L to 2L), loggedIds = setOf(1L)))
    }

    @Test
    fun referenceSetPrefersTheExercisesOwnHistory() {
        val own = set(1, exerciseId = 2, at = 10)
        val reference = referenceSetFor(legPress, library, mapOf(2L to own, 1L to set(2, 1, 20)), swappedFromId = 1, keys = keys)
        assertEquals(ReferenceSet(own, from = null), reference)
    }

    @Test
    fun referenceSetFallsBackToTheExerciseItWasSwappedFrom() {
        val original = set(2, exerciseId = 1, at = 20)
        assertEquals(ReferenceSet(original, from = hack), referenceSetFor(legPress, library, mapOf(1L to original), swappedFromId = 1, keys = keys))
    }

    @Test
    fun referenceSetFallsBackToTheNewestAlternativeHistory() {
        val older = set(1, exerciseId = 2, at = 10)
        val newer = set(2, exerciseId = 3, at = 30)
        assertEquals(ReferenceSet(newer, from = pendulum), referenceSetFor(hack, library, mapOf(2L to older, 3L to newer), swappedFromId = null, keys = keys))
    }

    @Test
    fun noHistoryAnywhereMeansNoReference() {
        assertNull(referenceSetFor(hack, library, emptyMap(), swappedFromId = null, keys = keys))
    }
}
