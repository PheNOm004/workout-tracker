package com.lsing.timego.data.guidance

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExerciseAlternativesDataTest {
    private val catalogueKeys = BUNDLED_EXERCISE_GUIDANCE.map(ExerciseGuidance::catalogueKey).toSet()

    @Test
    fun everyCatalogueExerciseHasAnEntry() {
        assertEquals(catalogueKeys, EXERCISE_ALTERNATIVE_KEYS.keys)
    }

    @Test
    fun alternativesAreRealDistinctAndNeverTheExerciseItself() {
        EXERCISE_ALTERNATIVE_KEYS.forEach { (key, picks) ->
            assertTrue("$key lists an unknown alternative", picks.all { it in catalogueKeys })
            assertFalse("$key lists itself", key in picks)
            assertEquals("$key has duplicates", picks.size, picks.toSet().size)
            assertTrue("$key has more than 4", picks.size <= 4)
        }
    }

    @Test
    fun nearlyEveryExerciseHasAtLeastThreeAlternatives() {
        val short = EXERCISE_ALTERNATIVE_KEYS.filterValues { it.size < 3 }
        assertTrue("too many short lists: ${short.keys}", short.size <= 50)
    }

    @Test
    fun hackSquatOffersLegPressAndPendulumSquat() {
        val picks = EXERCISE_ALTERNATIVE_KEYS.getValue("timego.seed.v1.hack-squat")
        assertTrue(picks.containsAll(listOf("timego.seed.v1.leg-press", "timego.seed.v1.pendulum-squat")))
    }
}
