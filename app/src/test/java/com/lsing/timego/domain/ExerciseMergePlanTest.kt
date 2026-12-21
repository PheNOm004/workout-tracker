package com.lsing.timego.domain

import com.lsing.timego.data.Exercise
import com.lsing.timego.data.RoutineExercise
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExerciseMergePlanTest {
    private val merges = mapOf("Reverse Fly" to "Rear Delt Fly")

    private fun exercise(id: Long, name: String, custom: Boolean = false) =
        Exercise(id = id, name = name, muscleGroups = listOf("REAR_DELTS"), isCustom = custom)

    private fun link(id: Long, routineId: Long, exerciseId: Long, order: Int) =
        RoutineExercise(id = id, routineId = routineId, exerciseId = exerciseId, orderIndex = order)

    @Test
    fun repointsSetsLinksAndFavouritesFromDroppedToKept() {
        val plan = planExerciseMerges(
            exercises = listOf(exercise(1, "Reverse Fly"), exercise(2, "Rear Delt Fly")),
            links = listOf(link(10, routineId = 5, exerciseId = 1, order = 3)),
            merges = merges,
        )
        assertEquals(mapOf(1L to 2L), plan.setLogRepoints)
        assertEquals(listOf(10L to 2L), plan.routineLinkRepoints)
        assertTrue(plan.routineLinkDeletes.isEmpty())
        assertEquals(mapOf(1L to 2L), plan.favouriteRepoints)
        assertEquals(listOf(1L), plan.exerciseDeletes)
        assertTrue(plan.exerciseRenames.isEmpty())
    }

    @Test
    fun routineHoldingBothKeepsTheKeptLinkAndDeletesTheDroppedOne() {
        val plan = planExerciseMerges(
            exercises = listOf(exercise(1, "Reverse Fly"), exercise(2, "Rear Delt Fly")),
            links = listOf(link(10, 5, 1, 0), link(11, 5, 2, 1)),
            merges = merges,
        )
        assertEquals(listOf(10L), plan.routineLinkDeletes)
        assertTrue(plan.routineLinkRepoints.isEmpty())
    }

    @Test
    fun droppedRowAloneIsRenamedToTheKeptName() {
        val plan = planExerciseMerges(listOf(exercise(1, "Reverse Fly")), emptyList(), merges)
        assertEquals(mapOf(1L to "Rear Delt Fly"), plan.exerciseRenames)
        assertTrue(plan.exerciseDeletes.isEmpty())
        assertTrue(plan.setLogRepoints.isEmpty())
    }

    @Test
    fun customExerciseSharingADroppedNameIsLeftAlone() {
        val plan = planExerciseMerges(
            exercises = listOf(exercise(1, "Reverse Fly", custom = true), exercise(2, "Rear Delt Fly")),
            links = listOf(link(10, 5, 1, 0)),
            merges = merges,
        )
        assertEquals(ExerciseMergePlan(), plan)
    }

    @Test
    fun emptyPlanWhenNothingToMerge() {
        assertEquals(ExerciseMergePlan(), planExerciseMerges(listOf(exercise(2, "Rear Delt Fly")), emptyList(), merges))
    }

    @Test
    fun planningTheResultOfAMergeIsEmpty() {
        val afterMerge = listOf(exercise(2, "Rear Delt Fly"))
        assertEquals(ExerciseMergePlan(), planExerciseMerges(afterMerge, listOf(link(10, 5, 2, 0)), merges))
    }
}
