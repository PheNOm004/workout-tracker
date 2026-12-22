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
    fun theIndexGivesEachExerciseItsChoicesAndSharedDisplayName() {
        val machine = ex("Neutral-Grip Shoulder Press (Machine)", "k.neutral-press#machine", "FRONT_DELTS")
        val library = listOf(barbellBench, dumbbellBench, neutralPress, machine, plank)
        val index = buildVariantIndex(library, equipmentOf, members)
        assertEquals("Dumbbell Bench Press", index.displayName(dumbbellBench))
        assertEquals("Barbell Bench Press", index.displayName(barbellBench))
        assertEquals("Neutral-Grip Shoulder Press", index.displayName(machine))
        assertEquals("Machine", index.equipmentOf(machine))
        assertEquals("Dumbbell", index.qualifierOf(dumbbellBench))
        assertEquals("Machine", index.qualifierOf(machine))
        assertEquals(index.choicesFor(neutralPress), index.choicesFor(machine))
        assertEquals("Plank", index.displayName(plank))
        assertNull(index.qualifierOf(plank))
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
        assertEquals("Wide-Grip Lat Pulldown", index.displayName(widePulldown))
        assertEquals("Lat Pulldown", index.displayName(pulldown))
        assertEquals("Cable \u00b7 Wide grip", index.qualifierOf(widePulldown))
        assertEquals("Cable \u00b7 Standard grip", index.qualifierOf(pulldown))
        assertEquals(listOf("Standard", "Wide", "Close"), index.gripChoicesFor(pulldown).map { it.label })
        val reps = pickerRepresentatives(pulldownLibrary + listOf(plank), index, lastUsed = mapOf("family.pulldown" to widePulldown.id), chosen = emptyMap())
        assertEquals(listOf(widePulldown, plank), reps)
    }

    @Test
    fun headlineResolutionCoversCurlGripAndLateralRaiseEquipmentFamilies() {
        val dbCurl = ex("Dumbbell Bicep Curl", "k.db-curl", "BICEPS")
        val hammerCurl = ex("Hammer Curl", "k.hammer-curl", "BICEPS")
        val ropeHammer = ex("Rope Hammer Curl", "k.rope-hammer", "BICEPS")
        val dbLat = ex("Lateral Raise", "k.lat-raise", "SIDE_DELTS")
        val cableLat = ex("Cable Lateral Raise", "k.cable-lat", "SIDE_DELTS")
        val bandLat = ex("Lateral Raise (Band)", "k.lat-raise#band", "SIDE_DELTS")
        val custom = ex("My Custom Curl", null, "BICEPS")
        val familyMembers = mapOf(
            "k.db-curl" to VariantMember("family.biceps-curl", "Biceps Curl", "Dumbbell", "k.db-curl", grip = "Palms up"),
            "k.hammer-curl" to VariantMember("family.biceps-curl", "Biceps Curl", "Dumbbell", "k.db-curl", grip = "Neutral"),
            "k.rope-hammer" to VariantMember("family.biceps-curl", "Biceps Curl", "Cable", "k.db-curl", grip = "Rope"),
            "k.lat-raise" to VariantMember("family.lateral-raise", "Lateral Raise", "Dumbbell", "k.lat-raise"),
            "k.cable-lat" to VariantMember("family.lateral-raise", "Lateral Raise", "Cable", "k.lat-raise"),
        )
        val index = buildVariantIndex(
            listOf(dbCurl, hammerCurl, ropeHammer, dbLat, cableLat, bandLat, custom),
            equipmentOf = { null },
            members = familyMembers,
        )
        assertEquals("Hammer Curl", index.displayName(hammerCurl))
        assertEquals("Dumbbell \u00b7 Neutral grip", index.qualifierOf(hammerCurl))
        assertEquals("Dumbbell Bicep Curl", index.displayName(dbCurl))
        assertEquals("Dumbbell \u00b7 Palms up grip", index.qualifierOf(dbCurl))
        assertEquals("Rope Hammer Curl", index.displayName(ropeHammer))
        assertEquals("Cable", index.qualifierOf(ropeHammer))
        assertEquals("Lateral Raise", index.displayName(dbLat))
        assertEquals("Dumbbell", index.qualifierOf(dbLat))
        assertEquals("Cable Lateral Raise", index.displayName(cableLat))
        assertEquals("Cable", index.qualifierOf(cableLat))
        assertEquals("Lateral Raise", index.displayName(bandLat))
        assertEquals("Band", index.qualifierOf(bandLat))
        assertEquals("My Custom Curl", index.displayName(custom))
        assertNull(index.qualifierOf(custom))
    }

    @Test
    fun gripOnlyClosedFamilyShowsOnlyGripQualifier() {
        val barPushdown = ex("Tricep Pushdown", "k.pushdown", "TRICEPS")
        val ropePushdown = ex("Rope Pushdown", "k.rope-pushdown", "TRICEPS")
        val closedGripMembers = mapOf(
            "k.pushdown" to VariantMember("family.pushdown", "Tricep Pushdown", "Cable", "k.pushdown", grip = "Bar", closed = true),
            "k.rope-pushdown" to VariantMember("family.pushdown", "Tricep Pushdown", "Cable", "k.pushdown", grip = "Rope", closed = true),
        )
        val index = buildVariantIndex(listOf(barPushdown, ropePushdown), equipmentOf = { null }, members = closedGripMembers)
        assertEquals("Rope Pushdown", index.displayName(ropePushdown))
        assertEquals("Rope grip", index.qualifierOf(ropePushdown))
        assertEquals("Tricep Pushdown", index.displayName(barPushdown))
        assertEquals("Bar grip", index.qualifierOf(barPushdown))
    }

    @Test
    fun collapsedCardMetaDistinguishesSameFamilyVariantsAndShowsSetProgress() {
        val dbLat = ex("Lateral Raise", "k.lat-raise", "SIDE_DELTS")
        val cableLat = ex("Cable Lateral Raise", "k.cable-lat", "SIDE_DELTS")
        val bandLat = ex("Lateral Raise (Band)", "k.lat-raise#band", "SIDE_DELTS")
        val familyMembers = mapOf(
            "k.lat-raise" to VariantMember("family.lateral-raise", "Lateral Raise", "Dumbbell", "k.lat-raise"),
            "k.cable-lat" to VariantMember("family.lateral-raise", "Lateral Raise", "Cable", "k.lat-raise"),
        )
        val index = buildVariantIndex(listOf(dbLat, cableLat, bandLat), equipmentOf = { null }, members = familyMembers)

        val dbMeta = collapsedCardMeta(index.qualifierOf(dbLat), loggedSets = 1, targetSets = 3)
        val cableMeta = collapsedCardMeta(index.qualifierOf(cableLat), loggedSets = 1, targetSets = 3)
        val bandMeta = collapsedCardMeta(index.qualifierOf(bandLat), loggedSets = 1, targetSets = 3)

        assertEquals("Dumbbell \u00b7 1 of 3 sets", dbMeta)
        assertEquals("Cable \u00b7 1 of 3 sets", cableMeta)
        assertEquals("Band \u00b7 1 of 3 sets", bandMeta)
        assertEquals(3, setOf(dbMeta, cableMeta, bandMeta).size)

        assertEquals("Cable \u00b7 2 sets", collapsedCardMeta("Cable", loggedSets = 2, targetSets = null))
        assertEquals("Cable \u00b7 1 set", collapsedCardMeta("Cable", loggedSets = 1, targetSets = null))
        assertEquals("Cable", collapsedCardMeta("Cable", loggedSets = 0, targetSets = null))
        assertEquals("1 of 3 sets", collapsedCardMeta(null, loggedSets = 1, targetSets = 3))
        assertNull(collapsedCardMeta(null, loggedSets = 0, targetSets = null))
    }

    @Test
    fun reattributeSessionSetsMovesOnlyMatchingSessionAndPreservesAllFields() {
        val set1 = SetLog(id = 10, sessionId = 43, exerciseId = 111, weightKg = 10.0, reps = 15, targetReps = 10, loggedAtEpochMillis = 1000L, rpe = 8, note = "strict form")
        val set2 = SetLog(id = 11, sessionId = 43, exerciseId = 111, weightKg = 10.0, reps = 12, targetReps = 10, loggedAtEpochMillis = 2000L, isWarmup = true)
        val otherSession = SetLog(id = 12, sessionId = 42, exerciseId = 111, weightKg = 8.0, reps = 12, targetReps = 10, loggedAtEpochMillis = 500L)
        val otherExercise = SetLog(id = 13, sessionId = 43, exerciseId = 159, weightKg = 15.0, reps = 10, targetReps = 15, loggedAtEpochMillis = 1500L)

        val moved = reattributeSessionSets(listOf(set1, set2, otherSession, otherExercise), sessionId = 43, fromExerciseId = 111, toExerciseId = 116)

        assertEquals(set1.copy(exerciseId = 116), moved[0])
        assertEquals(set2.copy(exerciseId = 116), moved[1])
        assertEquals(otherSession, moved[2])
        assertEquals(otherExercise, moved[3])
        assertEquals(listOf(10L, 11L, 12L, 13L), moved.map { it.id })
        assertEquals(1000L, moved[0].loggedAtEpochMillis)
        assertEquals("strict form", moved[0].note)
        assertEquals(8, moved[0].rpe)
        assertTrue(moved[1].isWarmup)
    }

    @Test
    fun moveSetsPromptTitleHandlesSingularAndPlural() {
        assertEquals("Move 1 logged set to Cable?", moveSetsPromptTitle(1, "Cable"))
        assertEquals("Move 3 logged sets to Neutral?", moveSetsPromptTitle(3, "Neutral"))
    }

    @Test
    fun applyMoveExerciseKeepsSingleCardEvenOnRoundTrip() {
        val (sel1, swaps1) = applyMoveExercise(selectedIds = listOf(111L), swaps = emptyList(), fromId = 111L, toId = 116L)
        assertEquals(listOf(116L), applySessionSwaps(sel1, swaps1, loggedIds = setOf(116L)))

        val (sel2, swaps2) = applyMoveExercise(selectedIds = sel1, swaps = swaps1, fromId = 116L, toId = 111L)
        assertEquals(listOf(111L), applySessionSwaps(sel2, swaps2, loggedIds = setOf(111L)))
    }

    @Test
    fun findSameFamilyConflictDetectsExistingDifferentVariantAndFormatsWarning() {
        val dbLat = ex("Lateral Raise", "k.lat-raise", "SIDE_DELTS")
        val cableLat = ex("Cable Lateral Raise", "k.cable-lat", "SIDE_DELTS")
        val familyMembers = mapOf(
            "k.lat-raise" to VariantMember("family.lateral-raise", "Lateral Raise", "Dumbbell", "k.lat-raise"),
            "k.cable-lat" to VariantMember("family.lateral-raise", "Lateral Raise", "Cable", "k.lat-raise"),
        )
        val index = buildVariantIndex(listOf(dbLat, cableLat, plank), equipmentOf = { null }, members = familyMembers)

        val conflict = findSameFamilyConflict(
            target = cableLat,
            sessionExercises = listOf(dbLat, plank),
            variantIndex = index,
            sessionSetCountByExercise = mapOf(dbLat.id to 1),
        )!!
        assertEquals(dbLat, conflict.existingExercise)
        assertEquals("Lateral Raise", conflict.familyName)
        assertEquals("Dumbbell", conflict.existingVariantLabel)
        assertEquals(1, conflict.existingSetCount)
        assertEquals(
            "Lateral Raise is already in this session on Dumbbell (1 set). Move or add separately?",
            duplicateFamilyPromptMessage(conflict),
        )

        // Same variant already in session is not a duplicate conflict
        assertNull(findSameFamilyConflict(dbLat, listOf(dbLat), index, mapOf(dbLat.id to 1)))
        // Non-variant exercise has no conflict
        assertNull(findSameFamilyConflict(plank, listOf(dbLat, plank), index, emptyMap()))
        // Zero sets and plural sets wording
        assertEquals(
            "Lateral Raise is already in this session on Dumbbell (no sets yet). Move or add separately?",
            duplicateFamilyPromptMessage(conflict.copy(existingSetCount = 0)),
        )
        assertEquals(
            "Lateral Raise is already in this session on Dumbbell (2 sets). Move or add separately?",
            duplicateFamilyPromptMessage(conflict.copy(existingSetCount = 2)),
        )
    }
}
