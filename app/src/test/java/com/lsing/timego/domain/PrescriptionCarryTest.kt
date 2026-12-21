package com.lsing.timego.domain

import com.lsing.timego.data.Prescription
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PrescriptionCarryTest {
    private val heavy = Prescription(3, 6, 10, 120, 180, 7, 9, "2,1,1,1")
    private val light = Prescription(2, 10, 15, 60, 120, 6, 8, "controlled")
    private val base = mapOf("Dip" to heavy, "Preacher Curl" to light)
    private val has = { name: String -> name in base }

    @Test
    fun sourcesSurviveEncodingAndSkipGarbage() {
        val sources = listOf(PrescriptionSource(5, 22, "Dip"))
        assertEquals(sources, decodeSources(encodeSources(sources) + setOf("junk", "1|x|y", "1|2")))
    }

    @Test
    fun aSwappedInExerciseTakesTheOriginalsPrescriptionName() {
        val result = carrySource(emptyList(), routineId = 5, fromId = 1, fromName = "Dip", toId = 22, hasPrescription = has)
        assertEquals(listOf(PrescriptionSource(5, 22, "Dip")), result)
    }

    @Test
    fun aSecondSwapKeepsTheOriginalSourceNotTheIntermediateName() {
        val first = carrySource(emptyList(), 5, fromId = 1, fromName = "Dip", toId = 22, hasPrescription = has)
        val second = carrySource(first, 5, fromId = 22, fromName = "Ring Dip", toId = 33, hasPrescription = has)
        assertEquals(listOf(PrescriptionSource(5, 33, "Dip")), second)
    }

    @Test
    fun swappingAnExerciseWithNoPrescriptionStoresNothing() {
        assertEquals(emptyList<PrescriptionSource>(), carrySource(emptyList(), 5, fromId = 1, fromName = "Plank", toId = 22, hasPrescription = has))
    }

    @Test
    fun swappingBackToAnExerciseWithItsOwnPrescriptionNeedsNoStoredSource() {
        val first = carrySource(emptyList(), 5, fromId = 1, fromName = "Dip", toId = 22, hasPrescription = has)
        val back = carrySource(first, 5, fromId = 22, fromName = "Ring Dip", toId = 1, hasPrescription = has, toName = "Dip")
        assertEquals(emptyList<PrescriptionSource>(), back)
    }

    @Test
    fun aliasesGiveTheNewNameTheSourcesPrescription() {
        val withAliases = prescriptionsWithAliases(base, mapOf("Ring Dip" to "Dip", "Cable Curl" to "Nothing"))
        assertEquals(heavy, withAliases["Ring Dip"])
        assertNull(withAliases["Cable Curl"])
        assertEquals(light, withAliases["Preacher Curl"])
    }

    @Test
    fun anExercisesOwnPrescriptionIsNeverOverriddenByAnAlias() {
        assertEquals(light, prescriptionsWithAliases(base, mapOf("Preacher Curl" to "Dip"))["Preacher Curl"])
    }

    @Test
    fun prescriptionLabelIsShortSetsByReps() {
        assertEquals("3 x 6-10", prescriptionLabel(heavy))
    }
}
