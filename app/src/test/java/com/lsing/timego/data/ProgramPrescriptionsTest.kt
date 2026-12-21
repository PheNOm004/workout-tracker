package com.lsing.timego.data

import org.junit.Assert.assertEquals
import org.junit.Test

class ProgramPrescriptionsTest {
    @Test
    fun `the public seed never contains the personal rir program`() {
        assertEquals(emptyList<String>(), SEED_ROUTINES.filter { it.programId == RIR_PROGRAM_ID }.map { it.name })
    }

    @Test
    fun `every rir prescription names a catalogue exercise`() {
        val catalogue = SEED_EXERCISES.map { it.name }.toSet()
        assertEquals(emptyList<String>(), RIR_PROGRAM_PRESCRIPTIONS.keys.filterNot { it in catalogue })
    }

    @Test
    fun `rir converts to rpe`() {
        assertEquals("7-9", RIR_PROGRAM_PRESCRIPTIONS.getValue("Pull-Up").rpeText)
        assertEquals("6-8", RIR_PROGRAM_PRESCRIPTIONS.getValue("Preacher Curl").rpeText)
    }

    @Test
    fun restIsShownInWholeAndHalfMinutes() {
        assertEquals("2-3 min", Prescription(3, 6, 10, 120, 180, 7, 9, "controlled").restText)
        assertEquals("1.5-2 min", Prescription(3, 6, 10, 90, 120, 7, 9, "controlled").restText)
    }

    @Test
    fun detailReadsEffortAndTempo() {
        assertEquals("effort 7-9 out of 10 \u00b7 tempo controlled", Prescription(3, 6, 10, 120, 180, 7, 9, "controlled").detail)
    }
}
