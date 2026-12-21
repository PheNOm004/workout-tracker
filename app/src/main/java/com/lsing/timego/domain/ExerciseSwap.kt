package com.lsing.timego.domain

import com.lsing.timego.data.Exercise
import com.lsing.timego.data.SetLog
import com.lsing.timego.data.guidance.EXERCISE_ALTERNATIVE_KEYS

/** The curated alternatives of [exercise], in curated order, as exercises that exist in [library]. Custom exercises have none. */
fun alternativesFor(
    exercise: Exercise,
    library: List<Exercise>,
    keys: Map<String, List<String>> = EXERCISE_ALTERNATIVE_KEYS,
): List<Exercise> {
    val key = baseCatalogueKey(exercise) ?: return emptyList()
    val byKey = library.filter { it.catalogueKey != null }.associateBy { it.catalogueKey!! }
    return keys[key].orEmpty().mapNotNull(byKey::get)
}

/** Applies this session's swaps (from id to to id, in the order they were made) over the session's exercise ids.
 *  An exercise with sets already logged stays visible beside its alternative; one nobody has touched is replaced. */
fun applySessionSwaps(ids: List<Long>, swaps: List<Pair<Long, Long>>, loggedIds: Set<Long>): List<Long> =
    swaps.fold((ids + loggedIds).distinct()) { current, (from, to) ->
        current.flatMap { id -> if (id != from) listOf(id) else if (from in loggedIds) listOf(from, to) else listOf(to) }.distinct()
    }

/** A last working set to show as a reference for an exercise, and which other exercise it came from (null: its own). */
data class ReferenceSet(val set: SetLog, val from: Exercise?)

/** Own history first, then the exercise this one was swapped in for, then the newest history among its alternatives, so a swap
 *  never starts from a blank. */
fun referenceSetFor(
    exercise: Exercise,
    library: List<Exercise>,
    lastWorkingSets: Map<Long, SetLog>,
    swappedFromId: Long?,
    keys: Map<String, List<String>> = EXERCISE_ALTERNATIVE_KEYS,
): ReferenceSet? {
    lastWorkingSets[exercise.id]?.let { return ReferenceSet(it, from = null) }
    swappedFromId?.let { id ->
        val source = library.firstOrNull { it.id == id }
        lastWorkingSets[id]?.let { return ReferenceSet(it, from = source) }
    }
    return alternativesFor(exercise, library, keys)
        .mapNotNull { alternative -> lastWorkingSets[alternative.id]?.let { ReferenceSet(it, from = alternative) } }
        .maxByOrNull { it.set.loggedAtEpochMillis }
}

/** A lift counts as stalled when the overload suggester already calls it flat (several sessions without progress) or
 *  regressing (the last two sessions both missed target). Reuses that classifier rather than a second definition. */
fun isStalled(suggestion: OverloadSuggestion?): Boolean =
    suggestion?.plateauStatus == PlateauStatus.PLATEAUING || suggestion?.plateauStatus == PlateauStatus.REGRESSING

const val STALL_NUDGE_TEXT = "Stalled for a few sessions. A swap might help."
