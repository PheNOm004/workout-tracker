package com.lsing.timego.domain

import com.lsing.timego.data.Exercise
import com.lsing.timego.data.Prescription
import com.lsing.timego.profile.ExperienceLevel
import com.lsing.timego.profile.MovementLimitation
import com.lsing.timego.profile.SessionDurationRange
import com.lsing.timego.profile.TrainingGoal
import com.lsing.timego.profile.TrainingProfile

/** The four kinds of exercise the starting rules tell apart. */
enum class ExerciseKind(val label: String) {
    HEAVY_COMPOUND("heavy compound lift"),
    OTHER_COMPOUND("compound lift"),
    ISOLATION("isolation exercise"),
    SMALL_MUSCLE("small-muscle exercise"),
}

private val SMALL_MUSCLES = setOf("BICEPS", "TRICEPS", "FOREARMS", "CALVES", "ABS", "OBLIQUES", "SIDE_DELTS", "REAR_DELTS", "ADDUCTORS")
private val HEAVY_NAMES = Regex("squat|deadlift|bench press|overhead press|military press|shoulder press|barbell row|pendlay|t-bar row|hip thrust|leg press|pull-up|chin-up|dip|clean|snatch|jerk|thruster", RegexOption.IGNORE_CASE)
private val NOT_HEAVY_NAMES = Regex("sissy|reverse|jump|pistol|split|lunge|goblet|cossack|jefferson curl|bench dip|isometric", RegexOption.IGNORE_CASE)

/** Which kind of exercise this is, or null when it has no sets-and-reps prescription (holds, cardio, warm-ups). */
fun exerciseKind(exercise: Exercise): ExerciseKind? {
    if (exercise.loggingType != "WEIGHT_REPS" || exercise.category !in setOf("STRENGTH", "CALISTHENICS")) return null
    val groups = exercise.muscleGroups
    if (groups.isEmpty()) return null
    if (HEAVY_NAMES.containsMatchIn(exercise.name) && !NOT_HEAVY_NAMES.containsMatchIn(exercise.name) && groups.size >= 2) return ExerciseKind.HEAVY_COMPOUND
    val bigContributors = groups.count { (exercise.muscleWeights[it] ?: 100) >= 40 }
    if (bigContributors >= 3 || groups.size >= 4) return ExerciseKind.OTHER_COMPOUND
    if (groups.first() in SMALL_MUSCLES) return ExerciseKind.SMALL_MUSCLE
    return if (bigContributors >= 2 && groups.size >= 3) ExerciseKind.OTHER_COMPOUND else ExerciseKind.ISOLATION
}

private data class Rule(val repMin: Int, val repMax: Int, val restMin: Int, val restMax: Int, val rpeLow: Int, val rpeHigh: Int, val tempo: String)

private const val POWER_TEMPO = "2,1,1,1"
private const val CONTROLLED = "controlled"

private fun rule(goal: TrainingGoal, kind: ExerciseKind): Rule = when (goal) {
    TrainingGoal.HYPERTROPHY -> when (kind) {
        ExerciseKind.HEAVY_COMPOUND -> Rule(6, 10, 120, 180, 7, 9, POWER_TEMPO)
        ExerciseKind.OTHER_COMPOUND -> Rule(8, 12, 90, 150, 7, 9, CONTROLLED)
        ExerciseKind.ISOLATION -> Rule(10, 15, 60, 120, 7, 9, CONTROLLED)
        ExerciseKind.SMALL_MUSCLE -> Rule(12, 20, 45, 90, 8, 10, CONTROLLED)
    }
    TrainingGoal.STRENGTH -> when (kind) {
        ExerciseKind.HEAVY_COMPOUND -> Rule(3, 6, 180, 300, 7, 9, POWER_TEMPO)
        ExerciseKind.OTHER_COMPOUND -> Rule(5, 8, 120, 180, 7, 9, CONTROLLED)
        ExerciseKind.ISOLATION -> Rule(8, 12, 90, 120, 7, 9, CONTROLLED)
        ExerciseKind.SMALL_MUSCLE -> Rule(10, 15, 60, 90, 8, 9, CONTROLLED)
    }
    TrainingGoal.ENDURANCE -> when (kind) {
        ExerciseKind.HEAVY_COMPOUND -> Rule(12, 15, 60, 90, 6, 8, CONTROLLED)
        ExerciseKind.OTHER_COMPOUND -> Rule(12, 20, 45, 75, 6, 8, CONTROLLED)
        ExerciseKind.ISOLATION -> Rule(15, 20, 30, 60, 6, 8, CONTROLLED)
        ExerciseKind.SMALL_MUSCLE -> Rule(15, 25, 30, 45, 6, 8, CONTROLLED)
    }
    TrainingGoal.GENERAL_FITNESS -> when (kind) {
        ExerciseKind.HEAVY_COMPOUND -> Rule(8, 12, 90, 150, 6, 8, CONTROLLED)
        ExerciseKind.OTHER_COMPOUND -> Rule(10, 15, 60, 90, 6, 8, CONTROLLED)
        ExerciseKind.ISOLATION -> Rule(12, 15, 45, 75, 6, 8, CONTROLLED)
        ExerciseKind.SMALL_MUSCLE -> Rule(12, 20, 45, 60, 6, 8, CONTROLLED)
    }
    TrainingGoal.SKILL -> when (kind) {
        ExerciseKind.HEAVY_COMPOUND -> Rule(3, 8, 120, 180, 6, 8, CONTROLLED)
        ExerciseKind.OTHER_COMPOUND -> Rule(5, 10, 90, 150, 6, 8, CONTROLLED)
        ExerciseKind.ISOLATION -> Rule(8, 12, 60, 90, 6, 8, CONTROLLED)
        ExerciseKind.SMALL_MUSCLE -> Rule(10, 15, 45, 75, 6, 8, CONTROLLED)
    }
}

private fun goalName(goal: TrainingGoal) = when (goal) {
    TrainingGoal.HYPERTROPHY -> "Hypertrophy"
    TrainingGoal.STRENGTH -> "Strength"
    TrainingGoal.ENDURANCE -> "Endurance"
    TrainingGoal.GENERAL_FITNESS -> "General fitness"
    TrainingGoal.SKILL -> "Skill"
}

/** Hard sets per muscle per week a lifter at this level can usefully recover from, before the goal adjusts it. */
private fun weeklySetsFor(experience: ExperienceLevel): Int = when (experience) {
    ExperienceLevel.BEGINNER -> 8
    ExperienceLevel.NOVICE -> 10
    ExperienceLevel.INTERMEDIATE -> 14
    ExperienceLevel.ADVANCED -> 18
}

/** Hard sets per muscle per week this profile aims for, or null while goal or experience is missing. */
fun weeklySetsTarget(profile: TrainingProfile): Double? {
    val goal = profile.goal ?: return null
    val experience = profile.experience ?: return null
    return weeklySetsFor(experience) * goalFactor(goal)
}

private fun goalFactor(goal: TrainingGoal): Double = when (goal) {
    TrainingGoal.HYPERTROPHY -> 1.0
    TrainingGoal.STRENGTH -> 0.8
    TrainingGoal.ENDURANCE -> 0.8
    TrainingGoal.GENERAL_FITNESS -> 0.7
    TrainingGoal.SKILL -> 0.7
}

private fun experienceName(experience: ExperienceLevel) = experience.name.lowercase().replaceFirstChar { it.uppercase() }

/** Working sets one session of this length holds. Shared with the weekly muscle target so both use the same numbers. */
fun setsPerSession(duration: SessionDurationRange?): Int? = when (duration) {
    SessionDurationRange.MINUTES_15_TO_30 -> 6
    SessionDurationRange.MINUTES_30_TO_45 -> 10
    SessionDurationRange.MINUTES_45_TO_60 -> 14
    SessionDurationRange.MINUTES_60_PLUS -> 18
    null -> null
}

private fun durationName(duration: SessionDurationRange) = when (duration) {
    SessionDurationRange.MINUTES_15_TO_30 -> "15 to 30 minute"
    SessionDurationRange.MINUTES_30_TO_45 -> "30 to 45 minute"
    SessionDurationRange.MINUTES_45_TO_60 -> "45 to 60 minute"
    SessionDurationRange.MINUTES_60_PLUS -> "60+ minute"
}

private enum class Risk { ADJUST, AVOID }

private class LimitRules(val avoid: Regex, val adjust: Regex)

private val LIMIT_RULES: Map<MovementLimitation, LimitRules> = mapOf(
    MovementLimitation.SHOULDERS to LimitRules(
        Regex("behind-the-neck|upright row|bench dip|korean dip|snatch|jerk|kipping|planche|iron cross|maltese|victorian|skin the cat|german hang", RegexOption.IGNORE_CASE),
        Regex("overhead|shoulder press|arnold|push press|handstand|dip|pike|fly|crossover|pec deck|wide-grip|front raise|bench press|landmine press", RegexOption.IGNORE_CASE),
    ),
    MovementLimitation.ELBOWS to LimitRules(
        Regex("skull crusher|jm press|french press|tate press|california press", RegexOption.IGNORE_CASE),
        Regex("curl|pushdown|tricep|extension|close-grip|dip|chin-up", RegexOption.IGNORE_CASE),
    ),
    MovementLimitation.WRISTS to LimitRules(
        Regex("planche|handstand|iron cross|maltese|wrist roller", RegexOption.IGNORE_CASE),
        Regex("push-up|front squat|barbell curl|wrist|plank|dip|clean|snatch|press", RegexOption.IGNORE_CASE),
    ),
    MovementLimitation.BACK to LimitRules(
        Regex("good morning|jefferson|deficit deadlift|snatch-grip deadlift|stiff-leg|zercher|rack pull|block pull", RegexOption.IGNORE_CASE),
        Regex("deadlift|row|squat|hyperextension|clean|snatch|romanian|carry", RegexOption.IGNORE_CASE),
    ),
    MovementLimitation.HIPS to LimitRules(
        Regex("cossack|deep squat|jefferson", RegexOption.IGNORE_CASE),
        Regex("squat|lunge|deadlift|hip thrust|sumo|step-up|bulgarian", RegexOption.IGNORE_CASE),
    ),
    MovementLimitation.KNEES to LimitRules(
        Regex("sissy|pistol|shrimp|jump|cossack|spanish", RegexOption.IGNORE_CASE),
        Regex("squat|lunge|leg extension|step|leg press|hack|bulgarian", RegexOption.IGNORE_CASE),
    ),
    MovementLimitation.ANKLES to LimitRules(
        Regex("jump|bound|skater|pistol|shrimp|sprint", RegexOption.IGNORE_CASE),
        Regex("calf raise|lunge|squat|step", RegexOption.IGNORE_CASE),
    ),
)

private fun limitationLabel(limitation: MovementLimitation) = limitation.name.lowercase().replaceFirstChar { it.uppercase() }

private fun riskFor(exercise: Exercise, limitations: Set<MovementLimitation>): Pair<MovementLimitation, Risk>? {
    limitations.forEach { limitation ->
        val rules = LIMIT_RULES[limitation] ?: return@forEach
        if (rules.avoid.containsMatchIn(exercise.name)) return limitation to Risk.AVOID
    }
    limitations.forEach { limitation ->
        val rules = LIMIT_RULES[limitation] ?: return@forEach
        if (rules.adjust.containsMatchIn(exercise.name)) return limitation to Risk.ADJUST
    }
    return null
}

private fun maxSets(kind: ExerciseKind, experience: ExperienceLevel): Int {
    val cap = when (kind) {
        ExerciseKind.HEAVY_COMPOUND -> 5
        ExerciseKind.OTHER_COMPOUND -> 4
        ExerciseKind.ISOLATION -> 4
        ExerciseKind.SMALL_MUSCLE -> 3
    }
    return if (experience == ExperienceLevel.BEGINNER) cap - 1 else cap
}

private fun minSets(kind: ExerciseKind): Int = if (kind == ExerciseKind.HEAVY_COMPOUND) 3 else 2

private fun trimPriority(kind: ExerciseKind): Int = when (kind) {
    ExerciseKind.SMALL_MUSCLE -> 0
    ExerciseKind.ISOLATION -> 1
    ExerciseKind.OTHER_COMPOUND -> 2
    ExerciseKind.HEAVY_COMPOUND -> 3
}

/**
 * Starting sets, rep range, rest and effort for each exercise of one routine, worked out from the training profile: the
 * goal and the kind of exercise set reps, rest and effort; experience sets the weekly sets per muscle, which are split over
 * the sessions that train the muscle and the exercises that share it; session length caps the sets; movement limitations
 * soften or flag risky moves. Exercises without sets and reps (holds, cardio) are left out. These are fixed starting rules,
 * written so the adaptive coach can later tune them from logged sessions.
 *
 * [otherScheduledRoutines] are the user's other scheduled routines, used only to know how often each muscle is trained.
 * Names are the key, matching how programs key their own prescriptions.
 */
fun prescribeRoutine(
    exercises: List<Exercise>,
    profile: TrainingProfile,
    otherScheduledRoutines: List<List<Exercise>> = emptyList(),
    typicalSession: Boolean = false,
): Map<String, Prescription> {
    val goal = profile.goal ?: return emptyMap()
    val experience = profile.experience ?: return emptyMap()
    val kinds = exercises.mapNotNull { exercise -> exerciseKind(exercise)?.let { exercise to it } }
    if (kinds.isEmpty()) return emptyMap()

    val weeklyTarget = weeklySetsFor(experience) * goalFactor(goal)
    // Outside a scheduled routine nothing says how often the muscle is trained or what it shares a session with, so assume a
    // typical week: trained twice, shared by two exercises.
    fun frequency(muscle: String) = maxOf(if (typicalSession) 2 else 1, 1 + otherScheduledRoutines.count { routine -> routine.any { it.muscleGroups.firstOrNull() == muscle } })
    val sharing = kinds.groupingBy { it.first.muscleGroups.first() }.eachCount().mapValues { if (typicalSession) maxOf(it.value, 2) else it.value }

    val sets = kinds.associate { (exercise, kind) ->
        val muscle = exercise.muscleGroups.first()
        val perSession = weeklyTarget / frequency(muscle)
        val share = Math.round(perSession / sharing.getValue(muscle)).toInt()
        exercise.name to share.coerceIn(minSets(kind), maxSets(kind, experience).coerceAtLeast(minSets(kind)))
    }.toMutableMap()

    val budget = setsPerSession(profile.sessionDuration)
    val total = { sets.values.sum() }
    var trimmed = false
    if (budget != null) {
        val order = kinds.withIndex().sortedWith(compareBy({ trimPriority(it.value.second) }, { -it.index }))
        while (total() > budget) {
            val target = order.firstOrNull { sets.getValue(it.value.first.name) > 2 } ?: break
            sets[target.value.first.name] = sets.getValue(target.value.first.name) - 1
            trimmed = true
        }
    }
    val overBudget = budget != null && total() > budget

    return kinds.associate { (exercise, kind) ->
        val base = rule(goal, kind)
        var setCount = sets.getValue(exercise.name)
        var repMin = base.repMin
        var repMax = base.repMax
        var rpeLow = base.rpeLow
        var rpeHigh = base.rpeHigh
        var note: String? = null
        val muscle = exercise.muscleGroups.first()
        val reasons = mutableListOf(
            "${kind.label.replaceFirstChar { it.uppercase() }}: a ${goalName(goal)} goal uses ${base.repMin}-${base.repMax} reps, ${restRangeText(base.restMin, base.restMax)} rest and effort $rpeLow-$rpeHigh out of 10 for this type.",
            "${experienceName(experience)}: about ${Math.round(weeklyTarget)} hard sets per muscle per week for ${goalName(goal)}. ${muscle.lowercase().replace('_', ' ').replaceFirstChar { it.uppercase() }} is trained ${frequency(muscle)} time${if (frequency(muscle) == 1) "" else "s"} a week here, shared by ${sharing.getValue(muscle)} exercise${if (sharing.getValue(muscle) == 1) "" else "s"} in this routine, which gives $setCount sets.",
        )
        profile.sessionDuration?.let { duration ->
            reasons += when {
                overBudget -> "${profile.trainingDaysPerWeek?.let { "$it days a week, " } ?: ""}${durationName(duration)} sessions hold about $budget sets. This routine has more exercises than fit, so each is at its minimum."
                trimmed -> "${profile.trainingDaysPerWeek?.let { "$it days a week, " } ?: ""}${durationName(duration)} sessions hold about $budget sets, so smaller exercises were trimmed to fit."
                else -> "${profile.trainingDaysPerWeek?.let { "$it days a week, " } ?: ""}${durationName(duration)} sessions hold about $budget sets, and this routine fits."
            }
        }
        riskFor(exercise, profile.movementLimitations)?.let { (limitation, risk) ->
            val area = limitationLabel(limitation)
            repMin += 2; repMax += 3
            rpeHigh = minOf(rpeHigh, if (risk == Risk.AVOID) 7 else 8)
            rpeLow = minOf(rpeLow, rpeHigh)
            if (risk == Risk.AVOID) {
                setCount = minOf(setCount, 2)
                note = "$area: this move often aggravates that area, so it is set light. A swap is recommended."
            } else {
                note = "$area: this move leans on that area. Keep the load moderate and stop short of pain, or swap it."
            }
            reasons += "You avoid $area: reps go up for lighter loads and effort is capped at $rpeHigh."
        }
        if (typicalSession) reasons += "This exercise is not in a scheduled routine, so a typical session is assumed: the muscle trained twice a week, shared by two exercises."
        reasons += "These are starting rules from your profile, not tuned to your logs yet. The adaptive coach will adjust them once it is switched on."
        exercise.name to Prescription(
            sets = setCount, repMin = repMin, repMax = repMax, restMinSec = base.restMin, restMaxSec = base.restMax,
            rpeLow = rpeLow, rpeHigh = rpeHigh, tempo = base.tempo, note = note, reasons = reasons,
        )
    }
}

/** Starting numbers for one exercise that is not part of a routine (a freestyle workout, or something added on the day). */
fun prescribeStandalone(exercise: Exercise, profile: TrainingProfile): Prescription? =
    prescribeRoutine(listOf(exercise), profile, typicalSession = true)[exercise.name]

/** [rules] with hand-set prescriptions on top: where a program sets its own numbers, those win. */
fun withOwnPrescriptions(rules: Map<String, Prescription>, own: Map<String, Prescription>): Map<String, Prescription> = rules + own

private fun restRangeText(minSec: Int, maxSec: Int): String =
    Prescription(1, 1, 1, minSec, maxSec, 1, 1, "").restText
