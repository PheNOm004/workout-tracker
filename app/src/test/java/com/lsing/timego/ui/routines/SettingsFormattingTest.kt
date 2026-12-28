package com.lsing.timego.ui.routines

import com.lsing.timego.data.SettingsRepository
import com.lsing.timego.data.TrainingLean
import com.lsing.timego.profile.AgeRange
import com.lsing.timego.profile.Equipment
import com.lsing.timego.profile.ExperienceLevel
import com.lsing.timego.profile.SessionDurationRange
import com.lsing.timego.profile.TrainingGoal
import com.lsing.timego.profile.TrainingProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsFormattingTest {

    @Test
    fun `rest timer formats zero as Off and positive values with SI space`() {
        assertEquals("Off", formatRestTimerValue(0))
        assertEquals("90 s", formatRestTimerValue(90))
        assertEquals("600 s", formatRestTimerValue(600))
    }

    @Test
    fun `hold delay and block length format consistently`() {
        assertEquals("0 s", formatHoldDelayValue(0))
        assertEquals("5 s", formatHoldDelayValue(5))
        assertEquals("30 s", formatHoldDelayValue(30))
        assertEquals("6 wks", formatBlockLengthValue(6))
        assertEquals("8 wks", formatBlockLengthValue(8))
    }

    @Test
    fun `session count handles singular and plural`() {
        assertEquals("0 sessions", formatSessionCount(0))
        assertEquals("1 session", formatSessionCount(1))
        assertEquals("42 sessions", formatSessionCount(42))
    }

    @Test
    fun `profile summary prioritizes goal and days per week`() {
        val profile = TrainingProfile(
            goal = TrainingGoal.HYPERTROPHY,
            trainingDaysPerWeek = 4,
            experience = ExperienceLevel.INTERMEDIATE,
            modality = TrainingLean.BALANCED,
            sessionDuration = SessionDurationRange.MINUTES_45_TO_60,
        )
        assertEquals("Hypertrophy · 4 d/wk", formatTrainingProfileSummary(profile))
    }

    @Test
    fun `profile summary falls back to available fields when goal or days unset`() {
        assertEquals(
            "Intermediate · Balanced",
            formatTrainingProfileSummary(
                TrainingProfile(
                    experience = ExperienceLevel.INTERMEDIATE,
                    modality = TrainingLean.BALANCED,
                ),
            ),
        )
        assertEquals(
            "Strength · 45 to 60 min",
            formatTrainingProfileSummary(
                TrainingProfile(
                    goal = TrainingGoal.STRENGTH,
                    sessionDuration = SessionDurationRange.MINUTES_45_TO_60,
                ),
            ),
        )
    }

    @Test
    fun `profile summary returns sensible text when unset or only minor details exist`() {
        assertEquals("Not set up", formatTrainingProfileSummary(TrainingProfile()))
        assertEquals(
            "Not set up",
            formatTrainingProfileSummary(TrainingProfile(ageRange = AgeRange.PREFER_NOT_TO_SAY)),
        )
        assertEquals(
            "Edit profile",
            formatTrainingProfileSummary(TrainingProfile(equipment = setOf(Equipment.DUMBBELL))),
        )
        assertEquals(
            "Edit profile",
            formatTrainingProfileSummary(TrainingProfile(heightCm = 178.0)),
        )
    }

    @Test
    fun `stepper bounds disable decrement at min and increment at max`() {
        assertFalse(canDecrementStep(REST_TIMER_MIN_SECONDS, REST_TIMER_MIN_SECONDS))
        assertTrue(canIncrementStep(REST_TIMER_MIN_SECONDS, REST_TIMER_MAX_SECONDS))
        assertTrue(canDecrementStep(REST_TIMER_MAX_SECONDS, REST_TIMER_MIN_SECONDS))
        assertFalse(canIncrementStep(REST_TIMER_MAX_SECONDS, REST_TIMER_MAX_SECONDS))

        assertFalse(canDecrementStep(HOLD_DELAY_MIN_SECONDS, HOLD_DELAY_MIN_SECONDS))
        assertFalse(canIncrementStep(HOLD_DELAY_MAX_SECONDS, HOLD_DELAY_MAX_SECONDS))

        assertFalse(canDecrementStep(SettingsRepository.MIN_BLOCK_WEEKS, SettingsRepository.MIN_BLOCK_WEEKS))
        assertTrue(canIncrementStep(SettingsRepository.MIN_BLOCK_WEEKS, SettingsRepository.MAX_BLOCK_WEEKS))
        assertTrue(canDecrementStep(SettingsRepository.MAX_BLOCK_WEEKS, SettingsRepository.MIN_BLOCK_WEEKS))
        assertFalse(canIncrementStep(SettingsRepository.MAX_BLOCK_WEEKS, SettingsRepository.MAX_BLOCK_WEEKS))
    }
}
