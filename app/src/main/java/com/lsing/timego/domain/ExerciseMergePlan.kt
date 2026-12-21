package com.lsing.timego.domain

import com.lsing.timego.data.Exercise
import com.lsing.timego.data.RoutineExercise

/** What [planExerciseMerges] decided; applied in one transaction by WorkoutRepository.mergeDuplicateExercises. */
data class ExerciseMergePlan(
    /** Dropped exercise id to kept exercise id, for set logs. */
    val setLogRepoints: Map<Long, Long> = emptyMap(),
    /** Routine link id to the kept exercise id it should point at. */
    val routineLinkRepoints: List<Pair<Long, Long>> = emptyList(),
    /** Routine links to delete because their routine already holds the kept exercise. */
    val routineLinkDeletes: List<Long> = emptyList(),
    val favouriteRepoints: Map<Long, Long> = emptyMap(),
    val exerciseDeletes: List<Long> = emptyList(),
    /** Dropped exercise id to the kept name, when the kept exercise row does not exist. */
    val exerciseRenames: Map<Long, String> = emptyMap(),
)

/** Plans the one-time merge of duplicate catalogue exercises ([merges]: dropped name to kept name). Custom
 *  exercises are never touched, and an already-merged library plans nothing, so it is safe to run every launch. */
fun planExerciseMerges(
    exercises: List<Exercise>,
    links: List<RoutineExercise>,
    merges: Map<String, String>,
): ExerciseMergePlan {
    val builtIns = exercises.filterNot { it.isCustom }
    val keptByName = builtIns.associateBy { it.name }
    val repoints = mutableMapOf<Long, Long>()
    val renames = mutableMapOf<Long, String>()
    builtIns.forEach { dropped ->
        val keptName = merges[dropped.name] ?: return@forEach
        val kept = keptByName[keptName]
        if (kept == null) renames[dropped.id] = keptName else repoints[dropped.id] = kept.id
    }
    val keptIdsByRoutine = links.groupBy { it.routineId }.mapValues { (_, routineLinks) -> routineLinks.map { it.exerciseId }.toMutableSet() }
    val linkRepoints = mutableListOf<Pair<Long, Long>>()
    val linkDeletes = mutableListOf<Long>()
    links.sortedBy { it.orderIndex }.forEach { link ->
        val keptId = repoints[link.exerciseId] ?: return@forEach
        val held = keptIdsByRoutine.getValue(link.routineId)
        if (keptId in held) {
            linkDeletes += link.id
        } else {
            linkRepoints += link.id to keptId
            held += keptId
        }
    }
    return ExerciseMergePlan(
        setLogRepoints = repoints,
        routineLinkRepoints = linkRepoints,
        routineLinkDeletes = linkDeletes,
        favouriteRepoints = repoints,
        exerciseDeletes = repoints.keys.toList(),
        exerciseRenames = renames,
    )
}
