package com.lsing.timego.domain

import com.lsing.timego.data.RoutineExercise
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RoutineEditTest {
    @Test
    fun replacementKeepsThePositionAndMovesTheNote() {
        val (ids, notes) = replaceInRoutine(listOf(1L, 2L, 3L), mapOf(2L to "slow negatives"), fromId = 2, toId = 9)
        assertEquals(listOf(1L, 9L, 3L), ids)
        assertEquals(mapOf(9L to "slow negatives"), notes)
    }

    @Test
    fun replacementWithAnExerciseAlreadyInTheRoutineJustRemovesTheOriginal() {
        val (ids, notes) = replaceInRoutine(listOf(1L, 2L, 3L), mapOf(2L to "a", 3L to "b"), fromId = 2, toId = 3)
        assertEquals(listOf(1L, 3L), ids)
        assertEquals(mapOf(3L to "b"), notes)
    }

    @Test
    fun anExistingNoteOnTheNewExerciseIsKept() {
        val (_, notes) = replaceInRoutine(listOf(1L, 2L), mapOf(1L to "keep", 2L to "drop"), fromId = 2, toId = 7)
        assertEquals(mapOf(1L to "keep", 7L to "drop"), notes)
    }

    private fun link(id: Long, routineId: Long, exerciseId: Long) = RoutineExercise(id = id, routineId = routineId, exerciseId = exerciseId, orderIndex = 0)

    @Test
    fun savedRoutineChangeRepointsTheLinkOrDeletesItWhenTheNewExerciseIsAlreadyThere() {
        assertEquals(RoutineLinkChange.Repoint(linkId = 11), routineLinkChange(listOf(link(10, 1, 5), link(11, 1, 6)), fromId = 6, toId = 9))
        assertEquals(RoutineLinkChange.Delete(linkId = 11), routineLinkChange(listOf(link(10, 1, 9), link(11, 1, 6)), fromId = 6, toId = 9))
        assertNull(routineLinkChange(listOf(link(10, 1, 5)), fromId = 6, toId = 9))
    }
}
