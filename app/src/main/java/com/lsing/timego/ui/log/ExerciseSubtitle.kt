package com.lsing.timego.ui.log

import com.lsing.timego.data.Exercise
import com.lsing.timego.data.guidance.ExerciseGuidance

private const val GENERIC_EQUIPMENT = "appropriate resistance"

/** The quiet second line under an exercise name in the picker: top two muscles, then equipment when the catalogue
 *  names real equipment. It exists so near-identical names (Hyperextension / Reverse Crunch) can be told apart. */
fun exerciseSubtitle(guidance: ExerciseGuidance?, exercise: Exercise): String? {
    val muscles = (guidance?.muscleGroups ?: exercise.muscleGroups).take(2)
        .joinToString(", ") { it.lowercase().replace('_', ' ') }
        .replaceFirstChar { it.uppercase() }
    if (muscles.isEmpty()) return null
    val equipment = guidance?.equipment.orEmpty().filter { it != GENERIC_EQUIPMENT }.joinToString(" + ")
    return if (equipment.isEmpty()) muscles else "$muscles \u00b7 $equipment"
}
