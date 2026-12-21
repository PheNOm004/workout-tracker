package com.lsing.timego.domain

import com.lsing.timego.data.RoutineExercise

/** The routine editor's swap: [toId] takes [fromId]'s place and note. If the routine already holds [toId], the original is
 *  simply removed so nothing appears twice. */
fun replaceInRoutine(ids: List<Long>, notes: Map<Long, String>, fromId: Long, toId: Long): Pair<List<Long>, Map<Long, String>> {
    val replaced = if (toId in ids) ids.filter { it != fromId } else ids.map { if (it == fromId) toId else it }
    val moved = notes[fromId]?.takeIf { toId !in notes }
    val newNotes = (notes - fromId).let { if (moved != null) it + (toId to moved) else it }
    return replaced to newNotes
}

sealed interface RoutineLinkChange {
    data class Repoint(val linkId: Long) : RoutineLinkChange
    data class Delete(val linkId: Long) : RoutineLinkChange
}

/** What a saved routine needs when [fromId] becomes [toId]: repoint the link, or delete it when [toId] is already there.
 *  Null when the routine does not hold [fromId]. [links] are one routine's links. */
fun routineLinkChange(links: List<RoutineExercise>, fromId: Long, toId: Long): RoutineLinkChange? {
    val link = links.firstOrNull { it.exerciseId == fromId } ?: return null
    return if (links.any { it.exerciseId == toId }) RoutineLinkChange.Delete(link.id) else RoutineLinkChange.Repoint(link.id)
}
