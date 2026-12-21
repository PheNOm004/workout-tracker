package com.lsing.timego.ui.log

import com.lsing.timego.data.Exercise
import com.lsing.timego.data.guidance.ExerciseGuidance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ExerciseSubtitleTest {
    private fun guidance(muscles: List<String>, equipment: List<String>) = ExerciseGuidance(
        catalogueKey = "k", name = "n", catalogueVersion = 5, aliases = emptyList(), muscleGroups = muscles, equipment = equipment,
        difficulty = "INTERMEDIATE", complexity = "MEDIUM", purpose = "", setup = emptyList(), steps = emptyList(), cues = emptyList(),
        mistakes = emptyList(), easierVariationKey = null, harderVariationKeys = emptyList(), reviewStatus = "METADATA_ONLY",
    )

    private fun exercise(muscles: List<String>) = Exercise(name = "n", muscleGroups = muscles, isCustom = false)

    @Test
    fun showsTopTwoMusclesAndEquipmentFromGuidance() {
        val subtitle = exerciseSubtitle(guidance(listOf("LOWER_BACK", "GLUTES", "HAMSTRINGS"), listOf("bodyweight")), exercise(emptyList()))
        assertEquals("Lower back, glutes \u00b7 bodyweight", subtitle)
    }

    @Test
    fun joinsEquipmentAndSkipsTheGenericPlaceholder() {
        assertEquals("Chest, triceps \u00b7 barbell + bench", exerciseSubtitle(guidance(listOf("CHEST", "TRICEPS"), listOf("barbell", "bench")), exercise(emptyList())))
        assertEquals("Rear delts, upper back", exerciseSubtitle(guidance(listOf("REAR_DELTS", "UPPER_BACK"), listOf("appropriate resistance")), exercise(emptyList())))
    }

    @Test
    fun fallsBackToTheExerciseMusclesWithoutGuidance() {
        assertEquals("Abs", exerciseSubtitle(null, exercise(listOf("ABS"))))
    }

    @Test
    fun musclesLabelListsTheRequestedNumberOfMuscles() {
        assertEquals("Triceps, chest, front delts", musclesLabel(guidance(listOf("TRICEPS", "CHEST", "FRONT_DELTS", "ABS"), emptyList()), exercise(emptyList()), count = 3))
        assertNull(musclesLabel(null, exercise(emptyList()), count = 3))
    }

    @Test
    fun customExerciseWithNoMusclesHasNoSubtitle() {
        assertNull(exerciseSubtitle(null, exercise(emptyList())))
    }
}
