package com.lsing.timego.domain

import com.lsing.timego.data.Exercise
import com.lsing.timego.data.guidance.EXERCISE_DIFFERENCE_NOTES
import com.lsing.timego.data.guidance.ExerciseGuidance

private const val GENERIC_EQUIPMENT = "appropriate resistance"
private const val EMPHASIS_SHIFT = 25
private val DIFFICULTY_ORDER = listOf("BEGINNER", "INTERMEDIATE", "ADVANCED")

/** How [alternative] differs from [main], for the swap sheet: a hand-written trait when the catalogue has one for the
 *  alternative, otherwise a line computed from difficulty, equipment and muscle emphasis. Null when nothing differs, so
 *  the sheet shows nothing rather than a filler line. */
fun differenceNote(
    main: Exercise,
    mainGuidance: ExerciseGuidance?,
    alternative: Exercise,
    alternativeGuidance: ExerciseGuidance?,
    curated: Map<String, String> = EXERCISE_DIFFERENCE_NOTES,
): String? {
    baseCatalogueKey(alternative)?.let { key -> curated[key]?.let { return it } }
    val parts = mutableListOf<String>()
    val mainRank = DIFFICULTY_ORDER.indexOf(mainGuidance?.difficulty)
    val altRank = DIFFICULTY_ORDER.indexOf(alternativeGuidance?.difficulty)
    if (mainRank >= 0 && altRank >= 0 && mainRank != altRank) parts += if (altRank > mainRank) "Harder" else "Easier"
    val mainEquipment = mainGuidance?.equipment.orEmpty().toSet()
    val newEquipment = alternativeGuidance?.equipment.orEmpty().filter { it != GENERIC_EQUIPMENT && it !in mainEquipment }
    if (newEquipment.isNotEmpty()) parts += "uses ${newEquipment.take(2).joinToString(" + ")}"
    parts += emphasisShifts(main, alternative)
    return parts.takeIf { it.isNotEmpty() }?.joinToString(" \u00b7 ")?.replaceFirstChar { it.uppercase() }
}

private fun weightOf(exercise: Exercise, group: String): Int =
    exercise.muscleWeights[group] ?: if (group in exercise.muscleGroups) 100 else 0

private fun emphasisShifts(main: Exercise, alternative: Exercise): List<String> {
    val label = { group: String -> group.lowercase().replace('_', ' ') }
    val shifts = (main.muscleGroups + alternative.muscleGroups).distinct()
        .map { group -> group to weightOf(alternative, group) - weightOf(main, group) }
        .filter { (_, shift) -> kotlin.math.abs(shift) >= EMPHASIS_SHIFT }
        .sortedByDescending { (_, shift) -> kotlin.math.abs(shift) }
        .take(2)
    return shifts.map { (group, shift) -> if (shift > 0) "more ${label(group)}" else "less ${label(group)}" }
}
