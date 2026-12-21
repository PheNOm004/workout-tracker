package com.lsing.timego.data

/** Duplicate catalogue exercises folded into one entry each (dropped name to kept name). The dropped names are
 *  gone from [SEED_EXERCISES]; [com.lsing.timego.data.WorkoutRepository.mergeDuplicateExercises] moves existing
 *  data across, and the old names stay searchable and restorable from old backups. */
val EXERCISE_MERGES: Map<String, String> = mapOf(
    "Machine Incline Press" to "Incline Machine Press",
    "Incline Smith Machine Press" to "Smith Machine Incline Press",
    "Smith Machine Incline Bench Press" to "Smith Machine Incline Press",
    "Cable Bicep Curl" to "Cable Curl",
    "Cable Overhead Triceps Extension" to "Cable Overhead Tricep Extension",
    "Bayesian Curl" to "Bayesian Cable Curl",
    "Cable Rope Hammer Curl" to "Rope Hammer Curl",
    "Bodyweight Single-Leg Calf Raise" to "Single-Leg Calf Raise",
    "Reverse Fly" to "Rear Delt Fly",
    "Cable Crunch" to "Cable Kneeling Crunch",
    "Dumbbell Shoulder Press" to "Seated Dumbbell Shoulder Press",
)

fun searchAliasesFor(keptName: String): List<String> =
    EXERCISE_MERGES.filterValues { it == keptName }.keys.toList()
