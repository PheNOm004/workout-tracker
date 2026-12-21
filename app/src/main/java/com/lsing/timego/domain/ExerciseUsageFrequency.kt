package com.lsing.timego.domain

import com.lsing.timego.data.Exercise
import com.lsing.timego.data.ExerciseCategory
import com.lsing.timego.data.SetLog

/** Counts non-warmup working sets per exercise across the full log history for picker ranking. */
fun exerciseUsageFrequency(
    setLogs: List<SetLog>,
    exercisesById: Map<Long, Exercise>,
): Map<Long, Int> {
    val counts = mutableMapOf<Long, Int>()
    for (log in setLogs) {
        val category = exercisesById[log.exerciseId]?.category
        if (log.isWarmup || category == ExerciseCategory.WARMUP.name || category == ExerciseCategory.CARDIO.name) continue
        counts[log.exerciseId] = (counts[log.exerciseId] ?: 0) + 1
    }
    return counts
}

/** Sorts exercises by usage count descending, then by name for a stable order. */
fun exercisesRankedByFrequency(
    exercises: List<Exercise>,
    usageCounts: Map<Long, Int>,
): List<Exercise> =
    exercises.sortedWith(
        compareByDescending<Exercise> { usageCounts[it.id] ?: 0 }
            .thenBy { it.name },
    )
