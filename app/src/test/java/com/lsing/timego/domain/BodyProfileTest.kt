package com.lsing.timego.domain

import com.lsing.timego.data.BodyMetric
import com.lsing.timego.profile.TrainingProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class BodyProfileTest {
    private fun metric(day: Int, weight: Double?, height: Double? = null, id: Long = day.toLong()) =
        BodyMetric(id = id, date = LocalDate.of(2026, 12, day), weightKg = weight, waistCm = null, heightCm = height)

    @Test
    fun theLatestBodyEntryWinsForEachValueSeparately() {
        val metrics = listOf(metric(1, 70.0, 175.0), metric(5, 68.5), metric(9, null, 176.0))
        val latest = latestBodyValues(metrics)
        assertEquals(68.5, latest.weightKg!!, 0.001)
        assertEquals(176.0, latest.heightCm!!, 0.001)
    }

    @Test
    fun noBodyEntriesMeansNoValues() {
        val latest = latestBodyValues(emptyList())
        assertNull(latest.weightKg)
        assertNull(latest.heightCm)
    }

    @Test
    fun sameDayEntriesUseTheLastOneAdded() {
        val latest = latestBodyValues(listOf(metric(5, 70.0, id = 1), metric(5, 69.0, id = 2)))
        assertEquals(69.0, latest.weightKg!!, 0.001)
    }

    @Test
    fun theProfileShowsBodyValuesWhenTheyExistAndKeepsItsOwnOtherwise() {
        val profile = TrainingProfile(heightCm = 168.0, weightKg = 61.0)
        assertEquals(68.5, profileWithBody(profile, listOf(metric(5, 68.5))).weightKg!!, 0.001)
        assertEquals(168.0, profileWithBody(profile, listOf(metric(5, 68.5))).heightCm!!, 0.001)
        assertEquals(profile, profileWithBody(profile, emptyList()))
    }

    @Test
    fun savingAChangedWeightOrHeightLogsOneBodyEntryWithJustTheChange() {
        val current = TrainingProfile(heightCm = 168.0, weightKg = 61.0)
        val edit = bodyEntryForProfileEdit(current, current.copy(weightKg = 63.0, heightCm = 168.0))
        assertEquals(63.0, edit!!.weightKg!!, 0.001)
        assertNull(edit.heightCm)
    }

    @Test
    fun savingUnchangedOrRoundedValuesLogsNothing() {
        val current = TrainingProfile(heightCm = 168.0, weightKg = 61.0)
        assertNull(bodyEntryForProfileEdit(current, current.copy(weightKg = 61.04)))
        assertNull(bodyEntryForProfileEdit(current, current))
    }

    @Test
    fun clearingAValueInTheProfileDoesNotDeleteBodyHistory() {
        val current = TrainingProfile(heightCm = 168.0, weightKg = 61.0)
        assertNull(bodyEntryForProfileEdit(current, current.copy(weightKg = null)))
    }
}
