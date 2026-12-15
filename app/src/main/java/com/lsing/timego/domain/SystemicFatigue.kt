package com.lsing.timego.domain

import com.lsing.timego.data.Exercise
import com.lsing.timego.data.SetLog

data class SystemicFatigueSignal(
    val affectedExercises: List<String>,
    val regressingCount: Int,
    val plateauingCount: Int,
    val highRpeShare: Double,
    val headline: String,
    val detail: String,
)

fun detectSystemicFatigue(
    suggestionsByExerciseId: Map<Long, OverloadSuggestion>,
    exercisesById: Map<Long, Exercise>,
    recentSets: List<SetLog>,
    nowMillis: Long,
    windowDays: Int = 14,
): SystemicFatigueSignal? {
    val cutoff = nowMillis - windowDays * 86_400_000L
    val windowSets = recentSets.filter { !it.isWarmup && it.loggedAtEpochMillis >= cutoff }
    if (windowSets.isEmpty()) return null

    val recentExerciseIds = windowSets.mapTo(mutableSetOf()) { it.exerciseId }
    val regressingNames = mutableListOf<String>()
    val plateauingNames = mutableListOf<String>()

    for ((exerciseId, suggestion) in suggestionsByExerciseId) {
        if (exerciseId !in recentExerciseIds) continue
        val name = exercisesById[exerciseId]?.name ?: continue
        when (suggestion.plateauStatus) {
            PlateauStatus.REGRESSING -> regressingNames += name
            PlateauStatus.PLATEAUING -> plateauingNames += name
            else -> {}
        }
    }

    val regressingCount = regressingNames.size
    val plateauingCount = plateauingNames.size
    val ratedSets = windowSets.filter { it.rpe != null }
    val highRpeShare = if (ratedSets.isEmpty()) {
        0.0
    } else {
        ratedSets.count { (it.rpe ?: 0) >= 9 }.toDouble() / ratedSets.size
    }

    val triggered = regressingCount >= 2 ||
        (regressingCount + plateauingCount) >= 3 ||
        ((regressingCount + plateauingCount) >= 2 && ratedSets.size >= 4 && highRpeShare >= 0.5)

    if (!triggered) return null

    val affected = regressingNames + plateauingNames
    val preview = affected.take(3).joinToString(", ")
    val extra = if (affected.size > 3) " +${affected.size - 3} more" else ""
    val detail = "Multiple lifts stalling ($preview$extra). A lighter week can restore readiness."

    return SystemicFatigueSignal(
        affectedExercises = affected,
        regressingCount = regressingCount,
        plateauingCount = plateauingCount,
        highRpeShare = highRpeShare,
        headline = "Consider a deload week",
        detail = detail,
    )
}
