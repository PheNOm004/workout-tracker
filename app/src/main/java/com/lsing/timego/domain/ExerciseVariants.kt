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
data class VariantInfo(
    val familyKey: String,
    val familyName: String,
    val equipment: String?,
    val primaryKey: String,
    val grip: String? = null,
    val closed: Boolean = false,
)

/** One equipment option on the logging card: [exerciseId] is the row that already exists, or null when picking it creates one. */
data class EquipmentChoice(
    val label: String,
    val exerciseId: Long?,
    val memberIds: List<Long> = listOfNotNull(exerciseId),
)

fun equipmentSlug(label: String): String = label.lowercase().replace(' ', '-')

private fun labelForSlug(slug: String): String =
    EQUIPMENT_ORDER.firstOrNull { equipmentSlug(it) == slug } ?: slug.replace('-', ' ').replaceFirstChar { it.uppercase() }

/** The catalogue key without any equipment suffix, so guidance, alternatives and prescriptions of a created variant row are
 *  found under its base exercise. */
fun baseCatalogueKey(exercise: Exercise): String? = exercise.catalogueKey?.substringBefore(VARIANT_SEPARATOR)

private val EQUIPMENT_WORDS = Regex("dumbbell|barbell|cable|machine|smith|kettlebell|ez-bar|landmine|band|ring|trap bar|plate|sandbag", RegexOption.IGNORE_CASE)

/** Extra equipment is only offered for a free-weight movement that is not tied to particular equipment: not a machine or cable
 *  exercise, and not one whose name already says what it is done with. */
private fun patternOptions(exercise: Exercise, catalogueLabel: String?): List<String> {
    val freeWeight = catalogueLabel == null || catalogueLabel == "Dumbbell" || catalogueLabel == "Barbell"
    val eligible = exercise.category == "STRENGTH" && exercise.loggingType == "WEIGHT_REPS" && freeWeight && !EQUIPMENT_WORDS.containsMatchIn(exercise.name.substringBefore(" ("))
    return if (eligible) EQUIPMENT_BY_PATTERN[movementPattern(exercise)].orEmpty() else emptyList()
}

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
    val catalogueLabel = catalogueEquipmentLabel(equipmentOf(base))
    val equipment = suffixLabel ?: member?.equipment ?: catalogueLabel ?: patternOptions(exercise, null).firstOrNull()
    return VariantInfo(member?.familyKey ?: base, familyName, equipment, member?.primaryKey ?: base, member?.grip, member?.closed ?: false)
}

/** The equipment options to show for [exercise]: every version already in [library] plus the usual equipment for the movement
 *  (unless the family is closed). Each option points at the row for that equipment that matches this exercise's grip, else the
 *  standard-grip row. Empty when there is nothing to choose between. */
fun equipmentChoices(
    exercise: Exercise,
    equipmentOf: (String) -> List<String>?,
    library: List<Exercise>,
    members: Map<String, VariantMember> = EXERCISE_VARIANT_MEMBERS,
): List<EquipmentChoice> {
    val info = variantInfo(exercise, equipmentOf, members) ?: return emptyList()
    val rowsByEquipment = linkedMapOf<String, MutableList<Pair<Exercise, VariantInfo>>>()
    (listOf(exercise) + library).distinctBy { it.id }.forEach { row ->
        val rowInfo = variantInfo(row, equipmentOf, members)
        val label = rowInfo?.equipment
        if (rowInfo?.familyKey == info.familyKey && label != null) rowsByEquipment.getOrPut(label) { mutableListOf() }.add(row to rowInfo)
    }
    fun rowFor(label: String): Long? {
        val rows = rowsByEquipment[label] ?: return null
        return (rows.firstOrNull { it.second.grip == info.grip } ?: rows.firstOrNull { it.second.grip == null } ?: rows.first()).first.id
    }
    val extras = if (info.closed) emptyList() else patternOptions(exercise, catalogueEquipmentLabel(equipmentOf(info.primaryKey)))
    val labels = (rowsByEquipment.keys + extras).distinct()
        .withIndex().sortedBy { (index, label) -> EQUIPMENT_ORDER.indexOf(label).let { if (it >= 0) it else 100 + index } }.map { it.value }
    val choices = labels.map { label ->
        EquipmentChoice(
            label = label,
            exerciseId = rowFor(label),
            memberIds = rowsByEquipment[label]?.map { it.first.id }.orEmpty(),
        )
    }
    return if (choices.size >= 2) choices else emptyList()
}

/** The grip options for [exercise]: the rows of its family on the same equipment, standard grip first. Empty when it has no grip
 *  alternatives. */
fun gripChoices(
    exercise: Exercise,
    equipmentOf: (String) -> List<String>?,
    library: List<Exercise>,
    members: Map<String, VariantMember> = EXERCISE_VARIANT_MEMBERS,
): List<EquipmentChoice> {
    val info = variantInfo(exercise, equipmentOf, members) ?: return emptyList()
    val rows = (listOf(exercise) + library).distinctBy { it.id }.mapNotNull { row ->
        variantInfo(row, equipmentOf, members)?.takeIf { it.familyKey == info.familyKey && it.equipment == info.equipment }?.let { row to it }
    }
    val choices = rows.sortedBy { if (it.second.grip == null) 0 else 1 }.map { (row, rowInfo) -> EquipmentChoice(rowInfo.grip ?: "Standard", row.id) }.distinctBy { it.label }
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

/** Everything the screens need to treat equipment versions as one exercise, computed once for the whole library. */
class VariantIndex(
    private val infoById: Map<Long, VariantInfo>,
    private val choicesById: Map<Long, List<EquipmentChoice>>,
    private val primaryKeyByFamily: Map<String, String>,
    private val gripChoicesById: Map<Long, List<EquipmentChoice>> = emptyMap(),
) {
    fun infoOf(exercise: Exercise): VariantInfo? = infoById[exercise.id]

    /** The equipment options for this exercise's family; empty when there is nothing to choose between. */
    fun choicesFor(exercise: Exercise): List<EquipmentChoice> = choicesById[exercise.id].orEmpty()

    fun equipmentOf(exercise: Exercise): String? = infoById[exercise.id]?.equipment

    /** The grip options on this exercise's equipment; empty when only one grip exists. */
    fun gripChoicesFor(exercise: Exercise): List<EquipmentChoice> = gripChoicesById[exercise.id].orEmpty()

    /** "Standard" for the standard grip. */
    fun gripOf(exercise: Exercise): String? = infoById[exercise.id]?.let { it.grip ?: "Standard" }

    /** True when there is an equipment or a grip choice to show for this exercise. */
    fun hasChoices(exercise: Exercise): Boolean = choicesFor(exercise).isNotEmpty() || gripChoicesFor(exercise).isNotEmpty()

    /** Shared user-facing headline: distinct catalogue exercises keep their real name ("Hammer Curl",
     *  "Cable Lateral Raise"); runtime-created equipment rows (`#` suffix, no distinct catalogue name)
     *  show their base family name and rely on [qualifierOf] for the equipment label. */
    fun displayName(exercise: Exercise): String {
        val info = infoById[exercise.id]
        if (info != null && exercise.catalogueKey?.contains(VARIANT_SEPARATOR) == true) {
            return info.familyName
        }
        return exercise.name
    }

    /** Short equipment/grip qualifier for a multi-variant exercise (e.g. "Cable", "Dumbbell · Neutral grip"),
     *  or null when the exercise has no variant choices. */
    fun qualifierOf(exercise: Exercise): String? {
        if (!hasChoices(exercise)) return null
        val info = infoById[exercise.id] ?: return null
        val equipPart = if (choicesFor(exercise).isNotEmpty()) info.equipment else null
        val gripPart = if (gripChoicesFor(exercise).isNotEmpty()) "${info.grip ?: "Standard"} grip" else null
        return listOfNotNull(equipPart, gripPart).joinToString(" \u00b7 ").ifEmpty { null }
    }

    fun primaryKeyOf(familyKey: String): String? = primaryKeyByFamily[familyKey]
}

fun buildVariantIndex(
    library: List<Exercise>,
    equipmentOf: (String) -> List<String>?,
    members: Map<String, VariantMember> = EXERCISE_VARIANT_MEMBERS,
): VariantIndex {
    val infoById = library.mapNotNull { row -> variantInfo(row, equipmentOf, members)?.let { row.id to it } }.toMap()
    val rowsByFamily = library.filter { it.id in infoById }.groupBy { infoById.getValue(it.id).familyKey }
    val choices = library.filter { it.id in infoById }.associate { row ->
        row.id to equipmentChoices(row, equipmentOf, rowsByFamily.getValue(infoById.getValue(row.id).familyKey), members)
    }
    val grips = library.filter { it.id in infoById }.associate { row ->
        val info = infoById.getValue(row.id)
        row.id to gripChoices(row, equipmentOf, rowsByFamily.getValue(info.familyKey), members)
    }
    return VariantIndex(infoById, choices, infoById.values.associate { it.familyKey to it.primaryKey }, grips)
}

/** Secondary line on a collapsed exercise card combining its equipment/grip [qualifier] and
 *  today's set progress (e.g. "Cable · 1 of 3 sets", "Dumbbell · 1 set", "Cable").
 *  Ensures two cards from the same variant family never look identical when collapsed. */
fun collapsedCardMeta(qualifier: String?, loggedSets: Int, targetSets: Int?): String? {
    val setText = when {
        targetSets != null && targetSets > 0 -> "$loggedSets of $targetSets ${if (targetSets == 1) "set" else "sets"}"
        loggedSets > 0 -> "$loggedSets ${if (loggedSets == 1) "set" else "sets"}"
        else -> null
    }
    return listOfNotNull(qualifier?.takeIf { it.isNotBlank() }, setText)
        .joinToString(" \u00b7 ")
        .ifEmpty { null }
}

/** Pure re-attribution of sets logged in [sessionId] from [fromExerciseId] to [toExerciseId],
 *  preserving set order, ids, timestamps, notes, RPE, and all other fields. */
fun reattributeSessionSets(
    sets: List<SetLog>,
    sessionId: Long,
    fromExerciseId: Long,
    toExerciseId: Long,
): List<SetLog> {
    if (fromExerciseId == toExerciseId) return sets
    return sets.map { set ->
        if (set.sessionId == sessionId && set.exerciseId == fromExerciseId) {
            set.copy(exerciseId = toExerciseId)
        } else {
            set
        }
    }
}

fun moveSetsPromptTitle(loggedSetCount: Int, targetLabel: String): String =
    "Move $loggedSetCount logged ${if (loggedSetCount == 1) "set" else "sets"} to $targetLabel?"

/** Updates session selection and swap history when moving sets from [fromId] to [toId] so only a
 *  single card remains, even across round-trip moves (A -> B -> A). */
fun applyMoveExercise(
    selectedIds: List<Long>,
    swaps: List<Pair<Long, Long>>,
    fromId: Long,
    toId: Long,
): Pair<List<Long>, List<Pair<Long, Long>>> {
    if (fromId == toId) return selectedIds to swaps
    val nextSelected = selectedIds.map { if (it == fromId) toId else it }.distinct()
    val cleanedSwaps = swaps
        .map { (a, b) -> a to if (b == fromId) toId else b }
        .filterNot { (a, b) -> a == b || a == toId }
    return nextSelected to (cleanedSwaps + (fromId to toId))
}

data class SameFamilyConflict(
    val existingExercise: Exercise,
    val familyName: String,
    val existingVariantLabel: String,
    val existingSetCount: Int,
)

/** Returns a conflict if [target] belongs to a variant family that already has a different variant
 *  in [sessionExercises] (excluding [ignoreExerciseId]), or null when safe to add without creating
 *  a duplicate family card. */
fun findSameFamilyConflict(
    target: Exercise,
    sessionExercises: List<Exercise>,
    variantIndex: VariantIndex,
    sessionSetCountByExercise: Map<Long, Int>,
    ignoreExerciseId: Long? = null,
): SameFamilyConflict? {
    val targetInfo = variantIndex.infoOf(target) ?: return null
    if (!variantIndex.hasChoices(target)) return null
    val existing = sessionExercises.firstOrNull { other ->
        other.id != target.id &&
            other.id != ignoreExerciseId &&
            variantIndex.infoOf(other)?.familyKey == targetInfo.familyKey
    } ?: return null
    val variantLabel = variantIndex.qualifierOf(existing) ?: existing.name
    return SameFamilyConflict(
        existingExercise = existing,
        familyName = targetInfo.familyName,
        existingVariantLabel = variantLabel,
        existingSetCount = sessionSetCountByExercise[existing.id] ?: 0,
    )
}

fun duplicateFamilyPromptMessage(conflict: SameFamilyConflict): String {
    val setPart = when (conflict.existingSetCount) {
        0 -> "no sets yet"
        1 -> "1 set"
        else -> "${conflict.existingSetCount} sets"
    }
    return "${conflict.familyName} is already in this session on ${conflict.existingVariantLabel} ($setPart). Move or add separately?"
}

/** The library as the collapsed exercise picker lists it: one row per equipment family. The row shown is the one picked on screen,
 *  else the equipment used last time, else the family's primary row. A family sits where its first member sits. */
fun pickerRepresentatives(
    library: List<Exercise>,
    index: VariantIndex,
    lastUsed: Map<String, Long>,
    chosen: Map<String, Long>,
): List<Exercise> {
    val byId = library.associateBy { it.id }
    val seen = mutableSetOf<String>()
    return library.mapNotNull { row ->
        val info = index.infoOf(row)
        if (info == null || !index.hasChoices(row)) return@mapNotNull row
        if (!seen.add(info.familyKey)) return@mapNotNull null
        chosen[info.familyKey]?.let(byId::get)
            ?: lastUsed[info.familyKey]?.let(byId::get)
            ?: library.firstOrNull { it.catalogueKey == info.primaryKey }
            ?: row
    }
}
