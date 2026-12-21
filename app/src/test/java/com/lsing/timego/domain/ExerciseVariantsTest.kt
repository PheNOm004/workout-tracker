package com.lsing.timego.domain

import com.lsing.timego.data.Exercise
import com.lsing.timego.data.SetLog
import com.lsing.timego.data.guidance.VariantMember
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExerciseVariantsTest {
    private var nextId = 1L
    private fun ex(name: String, key: String?, vararg muscles: String, category: String = "STRENGTH", logging: String = "WEIGHT_REPS") =
        Exercise(id = nextId++, name = name, catalogueKey = key, muscleGroups = muscles.toList(), isCustom = key == null, category = category, loggingType = logging, muscleWeights = mapOf("TRICEPS" to 50))

    private val barbellBench = ex("Barbell Bench Press", "k.barbell-bench", "CHEST", "TRICEPS")
    private val dumbbellBench = ex("Dumbbell Bench Press", "k.dumbbell-bench", "CHEST", "TRICEPS")
    private val neutralPress = ex("Neutral-Grip Shoulder Press", "k.neutral-press", "FRONT_DELTS", "SIDE_DELTS", "TRICEPS")
    private val plank = ex("Plank", "k.plank", "ABS", category = "CALISTHENICS", logging = "HOLD")
    private val members = mapOf(
        "k.barbell-bench" to VariantMember("family.bench-press", "Bench Press", "Barbell", "k.barbell-bench"),
        "k.dumbbell-bench" to VariantMember("family.bench-press", "Bench Press", "Dumbbell", "k.barbell-bench"),
    )
    private val equipmentOf: (String) -> List<String>? = { key -> if (key == "k.neutral-press") listOf("dumbbells", "bench") else null }

    @Test
    fun theBaseCatalogueKeyIgnoresTheVariantSuffix() {
        assertEquals("k.neutral-press", baseCatalogueKey(ex("Neutral-Grip Shoulder Press (Machine)", "k.neutral-press#machine")))
        assertEquals("k.neutral-press", baseCatalogueKey(neutralPress))
        assertNull(baseCatalogueKey(ex("Mine", null)))
    }

    @Test
    fun aCuratedMemberBelongsToItsFamilyWithItsEquipment() {
        val info = variantInfo(dumbbellBench, equipmentOf, members)!!
        assertEquals("family.bench-press", info.familyKey)
        assertEquals("Bench Press", info.familyName)
        assertEquals("Dumbbell", info.equipment)
    }

    @Test
    fun anExerciseOnItsOwnIsItsOwnFamilyWithEquipmentFromTheCatalogue() {
        val info = variantInfo(neutralPress, equipmentOf, members)!!
        assertEquals("k.neutral-press", info.familyKey)
        assertEquals("Neutral-Grip Shoulder Press", info.familyName)
        assertEquals("Dumbbell", info.equipment)
        assertNull(variantInfo(ex("Mine", null), equipmentOf, members))
    }

    @Test
    fun aCreatedVariantRowBelongsToItsBasesFamily() {
        val machine = ex("Neutral-Grip Shoulder Press (Machine)", "k.neutral-press#machine", "FRONT_DELTS")
        val info = variantInfo(machine, equipmentOf, members)!!
        assertEquals("k.neutral-press", info.familyKey)
        assertEquals("Machine", info.equipment)
        val benchVariant = ex("Bench Press (Band)", "k.barbell-bench#band", "CHEST")
        assertEquals("family.bench-press", variantInfo(benchVariant, equipmentOf, members)!!.familyKey)
    }

    @Test
    fun choicesListExistingRowsAndOffersTheUsualEquipmentForTheMovement() {
        val choices = equipmentChoices(neutralPress, equipmentOf, listOf(neutralPress), members)
        assertEquals(neutralPress.id, choices.first { it.label == "Dumbbell" }.exerciseId)
        assertEquals(listOf("Barbell", "Dumbbell", "Machine", "Cable", "Smith machine"), choices.map { it.label }) // a fixed order, so chips never jump around
        assertTrue(choices.any { it.label == "Machine" && it.exerciseId == null })
        assertTrue(choices.any { it.label == "Cable" })
        assertEquals(choices.map { it.label }.distinct(), choices.map { it.label })
    }

    @Test
    fun choicesIncludeTheFamilysExistingMembersAtTheirOwnRows() {
        val choices = equipmentChoices(barbellBench, equipmentOf, listOf(barbellBench, dumbbellBench), members)
        assertEquals(dumbbellBench.id, choices.first { it.label == "Dumbbell" }.exerciseId)
        assertEquals(barbellBench.id, choices.first { it.label == "Barbell" }.exerciseId)
    }

    @Test
    fun anExistingCreatedRowIsReusedNotOfferedAgain() {
        val machine = ex("Neutral-Grip Shoulder Press (Machine)", "k.neutral-press#machine", "FRONT_DELTS")
        val choices = equipmentChoices(neutralPress, equipmentOf, listOf(neutralPress, machine), members)
        assertEquals(machine.id, choices.first { it.label == "Machine" }.exerciseId)
    }

    @Test
    fun holdsAndExercisesWithNoRealChoiceShowNoChips() {
        assertEquals(emptyList<EquipmentChoice>(), equipmentChoices(plank, equipmentOf, listOf(plank), members))
    }

    @Test
    fun aNewVariantRowCopiesTheBaseAndNamesItsEquipment() {
        val spec = variantRowFor(neutralPress, variantInfo(neutralPress, equipmentOf, members)!!, "Machine")
        assertEquals("Neutral-Grip Shoulder Press (Machine)", spec.name)
        assertEquals("k.neutral-press#machine", spec.catalogueKey)
        assertEquals(neutralPress.muscleGroups, spec.muscleGroups)
        assertEquals(neutralPress.muscleWeights, spec.muscleWeights)
        assertEquals(false, spec.isCustom)
        assertEquals(0L, spec.id)
        val smith = variantRowFor(dumbbellBench, variantInfo(dumbbellBench, equipmentOf, members)!!, "Smith machine")
        assertEquals("k.barbell-bench#smith-machine", smith.catalogueKey)
        assertEquals("Bench Press (Smith machine)", smith.name)
    }

    @Test
    fun theLastUsedVariantIsTheOneWithTheNewestSet() {
        fun set(id: Long, exerciseId: Long, at: Long) = SetLog(id = id, sessionId = 1, exerciseId = exerciseId, weightKg = 50.0, reps = 8, targetReps = 8, loggedAtEpochMillis = at)
        val sets = listOf(set(1, barbellBench.id, 10), set(2, dumbbellBench.id, 30), set(3, barbellBench.id, 20))
        val used = lastUsedVariantByFamily(listOf(barbellBench, dumbbellBench, neutralPress), sets, equipmentOf, members)
        assertEquals(dumbbellBench.id, used["family.bench-press"])
        assertNull(used["k.neutral-press"])
    }

    @Test
    fun theIndexGivesEachExerciseItsChoicesAndAUnifiedDisplayName() {
        val machine = ex("Neutral-Grip Shoulder Press (Machine)", "k.neutral-press#machine", "FRONT_DELTS")
        val library = listOf(barbellBench, dumbbellBench, neutralPress, machine, plank)
        val index = buildVariantIndex(library, equipmentOf, members)
        assertEquals("Bench Press", index.displayName(dumbbellBench))
        assertEquals("Neutral-Grip Shoulder Press", index.displayName(machine))
        assertEquals("Machine", index.equipmentOf(machine))
        assertEquals(index.choicesFor(neutralPress), index.choicesFor(machine))
        assertEquals("Plank", index.displayName(plank))
        assertEquals(emptyList<EquipmentChoice>(), index.choicesFor(plank))
    }

    @Test
    fun theCollapsedPickerShowsOneRowPerFamilyPreferringTheChosenThenTheLastUsedThenThePrimary() {
        val library = listOf(barbellBench, dumbbellBench, neutralPress, plank)
        val index = buildVariantIndex(library, equipmentOf, members)
        val base = pickerRepresentatives(library, index, lastUsed = emptyMap(), chosen = emptyMap())
        assertEquals(listOf(barbellBench, neutralPress, plank), base)
        val lastUsed = pickerRepresentatives(library, index, lastUsed = mapOf("family.bench-press" to dumbbellBench.id), chosen = emptyMap())
        assertEquals(listOf(dumbbellBench, neutralPress, plank), lastUsed)
        val chosen = pickerRepresentatives(library, index, lastUsed = mapOf("family.bench-press" to dumbbellBench.id), chosen = mapOf("family.bench-press" to barbellBench.id))
        assertEquals(listOf(barbellBench, neutralPress, plank), chosen)
    }

    @Test
    fun equipmentBoundExercisesDoNotOfferEquipmentTheyCannotBeDoneWith() {
        val hack = ex("Hack Squat", "k.hack", "QUADS", "GLUTES")
        val seatedDumbbell = ex("Seated Dumbbell Shoulder Press", "k.seated-db", "FRONT_DELTS", "SIDE_DELTS", "TRICEPS")
        val lookup: (String) -> List<String>? = { key -> when (key) { "k.hack" -> listOf("machine"); "k.seated-db" -> listOf("dumbbells"); else -> null } }
        assertEquals(emptyList<EquipmentChoice>(), equipmentChoices(hack, lookup, listOf(hack), members))
        assertEquals(emptyList<EquipmentChoice>(), equipmentChoices(seatedDumbbell, lookup, listOf(seatedDumbbell), members))
    }

    @Test
    fun aGenericFreeWeightExerciseOffersTheUsualEquipmentWithItsOwnDefaultSelected() {
        val lateral = ex("Lateral Raise", "k.lateral", "SIDE_DELTS")
        val info = variantInfo(lateral, { null }, members)!!
        assertEquals("Dumbbell", info.equipment)
        assertTrue(equipmentChoices(lateral, { null }, listOf(lateral), members).map { it.label }.containsAll(listOf("Dumbbell", "Cable", "Machine")))
    }

    private val pulldown = ex("Lat Pulldown", "k.pulldown", "LATS", "BICEPS")
    private val widePulldown = ex("Wide-Grip Lat Pulldown", "k.wide-pulldown", "LATS", "BICEPS")
    private val closePulldown = ex("Close-Grip Lat Pulldown", "k.close-pulldown", "LATS", "BICEPS")
    private val machinePulldown = ex("Machine Lat Pulldown", "k.machine-pulldown", "LATS", "BICEPS")
    private val gripMembers = mapOf(
        "k.pulldown" to VariantMember("family.pulldown", "Lat Pulldown", "Cable", "k.pulldown", grip = null, closed = true),
        "k.wide-pulldown" to VariantMember("family.pulldown", "Lat Pulldown", "Cable", "k.pulldown", grip = "Wide", closed = true),
        "k.close-pulldown" to VariantMember("family.pulldown", "Lat Pulldown", "Cable", "k.pulldown", grip = "Close", closed = true),
        "k.machine-pulldown" to VariantMember("family.pulldown", "Lat Pulldown", "Machine", "k.pulldown", grip = null, closed = true),
    )
    private val pulldownLibrary = listOf(pulldown, widePulldown, closePulldown, machinePulldown)

    @Test
    fun aGripRowKnowsItsEquipmentAndItsGrip() {
        val info = variantInfo(widePulldown, { null }, gripMembers)!!
        assertEquals("Cable", info.equipment)
        assertEquals("Wide", info.grip)
        assertNull(variantInfo(pulldown, { null }, gripMembers)!!.grip)
    }

    @Test
    fun gripChoicesListTheStandardGripFirstThenTheOthersOfTheSameEquipment() {
        val grips = gripChoices(widePulldown, { null }, pulldownLibrary, gripMembers)
        assertEquals(listOf("Standard", "Wide", "Close"), grips.map { it.label })
        assertEquals(closePulldown.id, grips.first { it.label == "Close" }.exerciseId)
        assertEquals(emptyList<EquipmentChoice>(), gripChoices(machinePulldown, { null }, pulldownLibrary, gripMembers))
    }

    @Test
    fun aClosedFamilyOffersOnlyItsOwnEquipmentAndSwitchingKeepsTheGripWhenThereIsOne() {
        val choices = equipmentChoices(widePulldown, { null }, pulldownLibrary, gripMembers)
        assertEquals(listOf("Machine", "Cable"), choices.map { it.label }.sortedBy { EQUIPMENT_ORDER.indexOf(it) })
        // No Machine row has a Wide grip, so switching equipment lands on the standard grip.
        assertEquals(machinePulldown.id, choices.first { it.label == "Machine" }.exerciseId)
        assertEquals(widePulldown.id, choices.first { it.label == "Cable" }.exerciseId)
    }

    @Test
    fun aGripOnlyFamilyStillCountsAsHavingChoicesAndCollapsesInThePicker() {
        val index = buildVariantIndex(pulldownLibrary + listOf(plank), { null }, gripMembers)
        assertTrue(index.hasChoices(widePulldown))
        assertEquals("Lat Pulldown", index.displayName(widePulldown))
        assertEquals(listOf("Standard", "Wide", "Close"), index.gripChoicesFor(pulldown).map { it.label })
        val reps = pickerRepresentatives(pulldownLibrary + listOf(plank), index, lastUsed = mapOf("family.pulldown" to widePulldown.id), chosen = emptyMap())
        assertEquals(listOf(widePulldown, plank), reps)
    }
}
