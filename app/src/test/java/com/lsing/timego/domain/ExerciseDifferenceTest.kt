package com.lsing.timego.domain

import com.lsing.timego.data.Exercise
import com.lsing.timego.data.guidance.ExerciseGuidance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ExerciseDifferenceTest {
    private fun exercise(id: Long, name: String, muscles: List<String>, weights: Map<String, Int> = emptyMap(), key: String = "k$id") =
        Exercise(id = id, name = name, catalogueKey = key, muscleGroups = muscles, isCustom = false, muscleWeights = weights)

    private fun guidance(key: String, difficulty: String, equipment: List<String>) = ExerciseGuidance(
        catalogueKey = key, name = key, catalogueVersion = 5, aliases = emptyList(), muscleGroups = emptyList(), equipment = equipment,
        difficulty = difficulty, complexity = "MEDIUM", purpose = "", setup = emptyList(), steps = emptyList(), cues = emptyList(),
        mistakes = emptyList(), easierVariationKey = null, harderVariationKeys = emptyList(), reviewStatus = "METADATA_ONLY",
    )

    private val dip = exercise(1, "Dip", listOf("TRICEPS", "CHEST"), mapOf("CHEST" to 70))
    private val dipGuidance = guidance("k1", "INTERMEDIATE", listOf("parallel bars"))

    @Test
    fun curatedTraitWinsOverTheComputedDifference() {
        val ring = exercise(2, "Ring Dip", listOf("TRICEPS", "CHEST"))
        assertEquals("Harder: unstable rings", differenceNote(dip, dipGuidance, ring, guidance("k2", "ADVANCED", listOf("rings")), mapOf("k2" to "Harder: unstable rings")))
    }

    @Test
    fun harderEasierAndNewEquipmentAreNamed() {
        val ring = exercise(2, "Ring Dip", listOf("TRICEPS", "CHEST"), mapOf("CHEST" to 70))
        assertEquals("Harder \u00b7 uses rings", differenceNote(dip, dipGuidance, ring, guidance("k2", "ADVANCED", listOf("rings")), emptyMap()))
        val bench = exercise(3, "Bench Dip", listOf("TRICEPS", "CHEST"), mapOf("CHEST" to 70))
        assertEquals("Easier \u00b7 uses bench", differenceNote(dip, dipGuidance, bench, guidance("k3", "BEGINNER", listOf("bench")), emptyMap()))
    }

    @Test
    fun muscleEmphasisShiftsAreNamedLargestFirstAndCappedAtTwo() {
        val chesty = exercise(2, "Chest Dip", listOf("CHEST", "TRICEPS"), mapOf("TRICEPS" to 60))
        assertEquals("Less triceps \u00b7 more chest", differenceNote(dip, dipGuidance, chesty, guidance("k2", "INTERMEDIATE", listOf("parallel bars")), emptyMap()))
    }

    @Test
    fun sameEverythingHasNoNote() {
        val twin = exercise(2, "Dip Twin", listOf("TRICEPS", "CHEST"), mapOf("CHEST" to 70))
        assertNull(differenceNote(dip, dipGuidance, twin, guidance("k2", "INTERMEDIATE", listOf("parallel bars")), emptyMap()))
    }

    @Test
    fun genericEquipmentIsNeverCalledOut() {
        val other = exercise(2, "Other", listOf("TRICEPS", "CHEST"), mapOf("CHEST" to 70))
        assertNull(differenceNote(dip, dipGuidance, other, guidance("k2", "INTERMEDIATE", listOf("appropriate resistance")), emptyMap()))
    }
}
