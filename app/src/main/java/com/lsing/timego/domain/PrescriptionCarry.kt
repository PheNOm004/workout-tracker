package com.lsing.timego.domain

import com.lsing.timego.data.Prescription

/** In [routineId], the exercise [exerciseId] follows the sets, reps and rest of the prescription called [sourceName]. It is
 *  how a swapped-in exercise keeps the slot's prescription, since prescriptions are keyed by exercise name. */
data class PrescriptionSource(val routineId: Long, val exerciseId: Long, val sourceName: String)

fun encodeSources(sources: List<PrescriptionSource>): Set<String> = sources.map { "${it.routineId}|${it.exerciseId}|${it.sourceName}" }.toSet()

fun decodeSources(encoded: Set<String>): List<PrescriptionSource> = encoded.mapNotNull { entry ->
    val parts = entry.split("|", limit = 3)
    val routineId = parts.getOrNull(0)?.toLongOrNull()
    val exerciseId = parts.getOrNull(1)?.toLongOrNull()
    val name = parts.getOrNull(2)?.takeIf { it.isNotBlank() }
    if (routineId != null && exerciseId != null && name != null) PrescriptionSource(routineId, exerciseId, name) else null
}

/** The sources after [fromId] is swapped for [toId] in [routineId]. The new exercise follows the prescription the old slot
 *  followed (its own source, or its own name), so repeated swaps never lose track of the original. Nothing is stored when
 *  that prescription does not exist, or when [toName] has a prescription of its own. */
fun carrySource(
    existing: List<PrescriptionSource>,
    routineId: Long,
    fromId: Long,
    fromName: String,
    toId: Long,
    hasPrescription: (String) -> Boolean,
    toName: String? = null,
): List<PrescriptionSource> {
    val inherited = existing.firstOrNull { it.routineId == routineId && it.exerciseId == fromId }?.sourceName ?: fromName
    val kept = existing.filterNot { it.routineId == routineId && (it.exerciseId == fromId || it.exerciseId == toId) }
    val needsSource = hasPrescription(inherited) && !(toName != null && hasPrescription(toName))
    return if (needsSource) kept + PrescriptionSource(routineId, toId, inherited) else kept
}

/** [base] plus a prescription for each alias name (new exercise to source). An exercise's own prescription always wins. */
fun prescriptionsWithAliases(base: Map<String, Prescription>, aliases: Map<String, String>): Map<String, Prescription> =
    aliases.entries.fold(base) { acc, (newName, sourceName) ->
        if (newName in acc) acc else base[sourceName]?.let { acc + (newName to it) } ?: acc
    }

/** "3 x 6-10": the short form shown beside an exercise. */
fun prescriptionLabel(prescription: Prescription): String = "${prescription.sets} x ${prescription.repMin}-${prescription.repMax}"
