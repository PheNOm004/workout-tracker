package com.lsing.timego.domain

import com.lsing.timego.data.WorkoutSession
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class SessionMinutesTest {
    @Test
    fun usesStartToEndWhenTheWorkoutFinished() {
        val session = WorkoutSession(id = 1, date = LocalDate.of(2026, 12, 4), routineId = null, startEpochMillis = 0, endEpochMillis = 16 * 60_000L)
        assertEquals(16.0, sessionMinutes(session, emptyList()), 1e-9)
    }
}
