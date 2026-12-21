package com.lsing.timego.domain

import com.lsing.timego.data.Exercise
import com.lsing.timego.data.SetLog
import com.lsing.timego.data.guidance.EXERCISE_VARIANT_MEMBERS
import com.lsing.timego.data.guidance.VariantMember

private const val VARIANT_SEPARATOR = '#'

/** The usual order equipment is listed in; anything else follows in the order the family gives it. */
val EQUIPMENT_ORDER = listOf("Barbell", "Dumbbell", "Machine", "Cable", "Smith machine", "EZ-bar", "Kettlebell", "Landmine", "Plate-loaded", "Plate", "Band", "Trap bar")

private val PRESS_EQUIPMENT = listOf("Barbell", "Dumbbell", "Machine", "Smith machine", "Cable")

/** Equipment worth offering for a movement even when the catalogue has no separate entry for it yet. */
private val EQUIPMENT_BY_PATTERN: Map<String, List<String>> = mapOf(
    "horizontal press" to PRESS_EQUIPMENT,
    "overhead press" to PRESS_EQUIPMENT,
    "fly" to listOf("Dumbbell", "Cable", "Machine"),
    "row" to listOf("Barbell", "Dumbbell", "Machine", "Cable"),
    "curl" to listOf("Dumbbell", "Barbell", "Cable", "EZ-bar", "Machine"),
    "triceps extension" to listOf("Dumbbell", "Cable", "Machine", "EZ-bar"),
    "shoulder raise" to listOf("Dumbbell", "Cable", "Machine"),
    "rear delt" to listOf("Dumbbell", "Cable", "Machine"),
    "squat" to listOf("Barbell", "Smith machine", "Machine", "Dumbbell"),
    "lunge" to listOf("Dumbbell", "Barbell", "Smith machine"),
    "hinge" to listOf("Barbell", "Dumbbell", "Cable", "Smith machine"),
    "bridge" to listOf("Barbell", "Machine", "Smith machine"),
    "shrug" to listOf("Barbell", "Dumbbell", "Smith machine"),
    "vertical pull" to listOf("Cable", "Machine"),
)

/** Where an exercise sits: its [familyKey] (shared by every equipment version of the movement), the family's display name,
 *  the equipment of this particular row, and the catalogue key new rows are built from. */
data class VariantInfo(val familyKey: String, val familyName: String, val equipment: String?, val primaryKey: String)

/** One equipment option on the logging card: [exerciseId] is the row that already exists, or null when picking it creates one. */
data class EquipmentChoice(val label: String, val exerciseId: Long?)

fun equipmentSlug(label: String): String = label.lowercase().replace(' ', '-')

private fun labelForSlug(slug: String): String =
    EQUIPMENT_ORDER.firstOrNull { equipmentSlug(it) == slug } ?: slug.replace('-', ' ').replaceFirstChar { it.uppercase() }

/** The catalogue key without any equipment suffix, so guidance, alternatives and prescriptions of a created variant row are
 *  found under its base exercise. */
fun baseCatalogueKey(exercise: Exercise): String? = exercise.catalogueKey?.substringBefore(VARIANT_SEPARATOR)

private fun patternOptions(exercise: Exercise): List<String> =
    if (exercise.category == "STRENGTH" && exercise.loggingType == "WEIGHT_REPS") EQUIPMENT_BY_PATTERN[movementPattern(exercise)].orEmpty() else emptyList()

private fun catalogueEquipmentLabel(equipment: List<String>?): String? = equipment.orEmpty().firstNotNullOfOrNull { item ->
    when (item.lowercase()) {
        "barbell" -> "Barbell"
        "dumbbells", "dumbbell" -> "Dumbbell"
        "kettlebell" -> "Kettlebell"
        "cable machine" -> "Cable"
        "machine" -> "Machine"
        "resistance band" -> "Band"
        else -> null
    }
}

/** The family of [exercise] and which equipment it is, or null for custom exercises (they have no catalogue identity).
 *  [equipmentOf] gives the catalogue equipment of a catalogue key, used for exercises that are not in a curated family. */
fun variantInfo(
    exercise: Exercise,
    equipmentOf: (String) -> List<String>?,
    members: Map<String, VariantMember> = EXERCISE_VARIANT_MEMBERS,
): VariantInfo? {
    val key = exercise.catalogueKey ?: return null
    val base = key.substringBefore(VARIANT_SEPARATOR)
    val suffix = key.substringAfter(VARIANT_SEPARATOR, "")
    val member = members[base]
    val suffixLabel = suffix.takeIf { it.isNotEmpty() }?.let(::labelForSlug)
    val familyName = member?.familyName ?: suffixLabel?.let { exercise.name.removeSuffix(" ($it)") } ?: exercise.name
    val equipment = suffixLabel ?: member?.equipment ?: catalogueEquipmentLabel(equipmentOf(base)) ?: patternOptions(exercise).firstOrNull()
    return VariantInfo(member?.familyKey ?: base, familyName, equipment, member?.primaryKey ?: base)
}

/** The equipment options to show for [exercise]: every version already in [library] plus the usual equipment for the movement.
 *  Empty when there is nothing to choose between. */
fun equipmentChoices(
    exercise: Exercise,
    equipmentOf: (String) -> List<String>?,
    library: List<Exercise>,
    members: Map<String, VariantMember> = EXERCISE_VARIANT_MEMBERS,
): List<EquipmentChoice> {
    val info = variantInfo(exercise, equipmentOf, members) ?: return emptyList()
    val existing = linkedMapOf<String, Long>()
    (listOf(exercise) + library).forEach { row ->
        val rowInfo = variantInfo(row, equipmentOf, members)
        val label = rowInfo?.equipment
        if (rowInfo?.familyKey == info.familyKey && label != null && label !in existing) existing[label] = row.id
    }
    val labels = (existing.keys + patternOptions(exercise)).distinct()
        .withIndex().sortedBy { (index, label) -> EQUIPMENT_ORDER.indexOf(label).let { if (it >= 0) it else 100 + index } }.map { it.value }
    val choices = labels.map { EquipmentChoice(it, existing[it]) }
    return if (choices.size >= 2) choices else emptyList()
}

/** The new row picking [label] creates: a copy of [base] named for its equipment, filed under the family's primary key. */
fun variantRowFor(base: Exercise, info: VariantInfo, label: String): Exercise = Exercise(
    name = "${info.familyName} ($label)",
    catalogueKey = "${info.primaryKey}$VARIANT_SEPARATOR${equipmentSlug(label)}",
    muscleGroups = base.muscleGroups,
    isCustom = false,
    category = base.category,
    loggingType = base.loggingType,
    muscleWeights = base.muscleWeights,
)

/** For each family, the row logged most recently, so the equipment last used is the one offered first next time. */
fun lastUsedVariantByFamily(
    library: List<Exercise>,
    sets: List<SetLog>,
    equipmentOf: (String) -> List<String>?,
    members: Map<String, VariantMember> = EXERCISE_VARIANT_MEMBERS,
): Map<String, Long> {
    val familyByExercise = library.mapNotNull { row -> variantInfo(row, equipmentOf, members)?.let { row.id to it.familyKey } }.toMap()
    return sets.filter { it.exerciseId in familyByExercise }
        .groupBy { familyByExercise.getValue(it.exerciseId) }
        .mapValues { (_, familySets) -> familySets.maxBy { it.loggedAtEpochMillis }.exerciseId }
}
