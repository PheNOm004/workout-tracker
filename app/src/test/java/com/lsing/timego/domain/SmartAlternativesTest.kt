package com.lsing.timego.domain

import com.lsing.timego.data.Exercise
import com.lsing.timego.data.TrainingLean
import com.lsing.timego.profile.ExperienceLevel
import com.lsing.timego.profile.SessionDurationRange
import com.lsing.timego.profile.TrainingGoal
import com.lsing.timego.profile.TrainingProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SmartAlternativesTest {
    private var nextId = 1L
    private fun ex(name: String, vararg muscles: String) =
        Exercise(id = nextId++, name = name, catalogueKey = "k.$name", muscleGroups = muscles.toList(), isCustom = false)

    private val hyperextension = ex("Hyperextension", "LOWER_BACK", "GLUTES", "HAMSTRINGS")
    private val romanian = ex("Romanian Deadlift", "HAMSTRINGS", "GLUTES", "LOWER_BACK")
    private val reverseHyper = ex("Reverse Hyperextension", "GLUTES", "HAMSTRINGS", "LOWER_BACK")
    private val goodMorning = ex("Good Morning", "HAMSTRINGS", "LOWER_BACK", "GLUTES")
    private val ghdBack = ex("GHD Back Extension", "LOWER_BACK", "GLUTES", "HAMSTRINGS")
    private val legCurl = ex("Leg Curl", "HAMSTRINGS")
    private val library = listOf(hyperextension, romanian, reverseHyper, goodMorning, ghdBack, legCurl)

    private fun keys(vararg order: Exercise) = mapOf(hyperextension.catalogueKey!! to order.map { it.catalogueKey!! })

    private fun suggest(
        scope: List<List<Exercise>>,
        staged: Set<Long> = emptySet(),
        profile: TrainingProfile? = null,
        curated: Map<String, List<String>> = keys(romanian, reverseHyper, goodMorning, ghdBack),
        more: Map<String, List<String>> = emptyMap(),
    ) = smartAlternativesFor(hyperextension, library, scope, staged, profile, curated, more).map { it.name }

    @Test
    fun anExerciseAlreadyInTheProgramIsNeverSuggested() {
        val lowerA = listOf(hyperextension)
        val lowerB = listOf(romanian)
        assertFalse("Romanian Deadlift" in suggest(listOf(lowerA, lowerB)))
    }

    @Test
    fun anExerciseStagedInTheSameRotationIsNeverSuggestedAgain() {
        val result = suggest(listOf(listOf(hyperextension)), staged = setOf(reverseHyper.id))
        assertFalse("Reverse Hyperextension" in result)
    }

    @Test
    fun aPatternTheProgramAlreadyCoversTwiceIsSkipped() {
        val scope = listOf(listOf(hyperextension, ghdBack), listOf(ex("Back Extension Machine", "LOWER_BACK")))
        val result = suggest(scope, curated = keys(ghdBack, goodMorning))
        assertEquals(listOf("Good Morning"), result)
    }

    @Test
    fun aMuscleThatAlreadyGetsEnoughVolumeIsNotLoadedFurther() {
        val hamstringWork = (1..8).map { ex("Hamstring Move $it", "HAMSTRINGS") }
        val profile = TrainingProfile(goal = TrainingGoal.HYPERTROPHY, experience = ExperienceLevel.BEGINNER, trainingDaysPerWeek = 3,
            sessionDuration = SessionDurationRange.MINUTES_60_PLUS, modality = TrainingLean.STRENGTH)
        val result = suggest(listOf(listOf(hyperextension), hamstringWork), profile = profile, curated = keys(legCurl, ghdBack))
        assertFalse("Leg Curl" in result)
        assertTrue("GHD Back Extension" in result)
    }

    @Test
    fun theBroaderRankedPoolFillsInWhenTheCuratedFourAreTaken() {
        val scope = listOf(listOf(hyperextension, reverseHyper, goodMorning), listOf(romanian))
        val result = suggest(scope, curated = keys(romanian, reverseHyper, goodMorning), more = mapOf(hyperextension.catalogueKey!! to listOf(ghdBack.catalogueKey!!)))
        assertEquals(listOf("GHD Back Extension"), result)
    }

    @Test
    fun theCuratedOrderIsKeptAmongEqualCandidates() {
        val result = suggest(listOf(listOf(hyperextension)), curated = keys(goodMorning, reverseHyper, ghdBack))
        assertEquals(listOf("Good Morning", "Reverse Hyperextension", "GHD Back Extension"), result)
    }

    @Test
    fun neverMoreThanFourAreReturned() {
        val result = suggest(listOf(listOf(hyperextension)), curated = keys(romanian, reverseHyper, goodMorning, ghdBack), more = mapOf(hyperextension.catalogueKey!! to listOf(legCurl.catalogueKey!!)))
        assertEquals(4, result.size)
    }

    @Test
    fun ifTheProgramRulesLeaveNothingTheSheetStillOffersWhatIsNotAlreadyInTheProgram() {
        val scope = listOf(listOf(hyperextension, ghdBack, ex("Another Back Extension", "LOWER_BACK")), listOf(ex("Yet Another Back Extension", "LOWER_BACK")), listOf(romanian, goodMorning))
        val result = suggest(scope, curated = keys(romanian, reverseHyper, goodMorning))
        assertEquals(listOf("Reverse Hyperextension"), result)
    }

    private fun routine(id: Long, programId: String?) = com.lsing.timego.data.Routine(id = id, name = "R$id", programId = programId)

    @Test
    fun theProgramIsTheOtherRoutinesOfTheSameProgramPlusTheCurrentExercises() {
        val lowerB = listOf(romanian)
        val upper = listOf(legCurl)
        val routines = listOf(routine(1, "ul"), routine(2, "ul"), routine(3, "ppl"), routine(4, null))
        val byRoutine = mapOf(1L to listOf(hyperextension), 2L to lowerB, 3L to upper, 4L to listOf(goodMorning))
        val scope = programScope(routines, byRoutine, currentRoutine = routines[0], currentExercises = listOf(hyperextension, ghdBack))
        assertEquals(listOf(lowerB, listOf(hyperextension, ghdBack)), scope)
    }

    @Test
    fun withoutARoutineTheProgramIsTheCustomRoutinesPlusTheCurrentExercises() {
        val routines = listOf(routine(1, "ul"), routine(4, null))
        val byRoutine = mapOf(1L to listOf(hyperextension), 4L to listOf(goodMorning))
        assertEquals(listOf(listOf(goodMorning), listOf(ghdBack)), programScope(routines, byRoutine, currentRoutine = null, currentExercises = listOf(ghdBack)))
    }

    @Test
    fun movementPatternsGroupLikeMoves() {
        assertEquals(movementPattern(hyperextension), movementPattern(ghdBack))
        assertEquals(movementPattern(ex("Hack Squat", "QUADS")), movementPattern(ex("Barbell Back Squat", "QUADS")))
        assertFalse(movementPattern(romanian) == movementPattern(hyperextension))
    }
}
