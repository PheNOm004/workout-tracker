package com.lsing.timego.domain

import com.lsing.timego.data.Exercise
import com.lsing.timego.data.guidance.EXERCISE_ALTERNATIVE_KEYS
import com.lsing.timego.data.guidance.EXERCISE_MORE_ALTERNATIVE_KEYS
import com.lsing.timego.profile.TrainingProfile

private const val PATTERN_LIMIT = 2
private const val SETS_ADDED_BY_A_NEW_EXERCISE = 3.0
private const val VOLUME_CEILING_FACTOR = 1.3

private val PATTERNS: List<Pair<String, Regex>> = listOf(
    "back extension" to Regex("hyperextension|back extension|ghd back", RegexOption.IGNORE_CASE),
    "rear delt" to Regex("rear delt|reverse fly|face pull|reverse pec|w-raise|reverse cable crossover", RegexOption.IGNORE_CASE),
    "leg curl" to Regex("leg curl|nordic|glute-ham", RegexOption.IGNORE_CASE),
    "leg extension" to Regex("leg extension|sissy|spanish squat", RegexOption.IGNORE_CASE),
    "calf" to Regex("calf raise|tibialis", RegexOption.IGNORE_CASE),
    "core rotation" to Regex("side crunch|twist|woodchop|pallof|windshield|wiper|side bend|oblique|landmine 180|flag", RegexOption.IGNORE_CASE),
    "core flexion" to Regex("crunch|sit-up|leg raise|knee raise|knee tuck|rollout|dead bug|v-up|hollow|toes to|plank|mountain climber", RegexOption.IGNORE_CASE),
    "bridge" to Regex("hip thrust|glute bridge|hip extension|glute drive|kickback", RegexOption.IGNORE_CASE),
    "hinge" to Regex("deadlift|good morning|jefferson|pull-through|kettlebell swing|rack pull|block pull", RegexOption.IGNORE_CASE),
    "lunge" to Regex("lunge|split squat|step-up|step-down", RegexOption.IGNORE_CASE),
    "squat" to Regex("squat|leg press|hack", RegexOption.IGNORE_CASE),
    "dip" to Regex("\\bdips?\\b", RegexOption.IGNORE_CASE),
    "overhead press" to Regex("overhead press|shoulder press|military|arnold|push press|jerk|z press|viking|handstand push", RegexOption.IGNORE_CASE),
    "horizontal press" to Regex("bench press|chest press|push-up|floor press|dumbbell press|svend|squeeze press|guillotine|hex press", RegexOption.IGNORE_CASE),
    "fly" to Regex("fly|crossover|pec deck|pull-over|pullover", RegexOption.IGNORE_CASE),
    "vertical pull" to Regex("pull-up|chin-up|pulldown|muscle-up", RegexOption.IGNORE_CASE),
    "row" to Regex("(?<!upright )row", RegexOption.IGNORE_CASE),
    "curl" to Regex("curl", RegexOption.IGNORE_CASE),
    "triceps extension" to Regex("pushdown|tricep|skull|extension|kickback|pressdown", RegexOption.IGNORE_CASE),
    "shoulder raise" to Regex("raise|upright row|y-press", RegexOption.IGNORE_CASE),
    "shrug" to Regex("shrug", RegexOption.IGNORE_CASE),
)

/** A coarse movement pattern for an exercise ("squat", "row", "back extension"): used to tell when a program already covers a
 *  move. Falls back to the primary muscle for anything unusual. */
fun movementPattern(exercise: Exercise): String =
    PATTERNS.firstOrNull { (_, regex) -> regex.containsMatchIn(exercise.name) }?.first
        ?: exercise.muscleGroups.firstOrNull()?.lowercase()?.replace('_', ' ')
        ?: "other"

private fun weightOf(exercise: Exercise, muscle: String): Double =
    (exercise.muscleWeights[muscle] ?: if (muscle in exercise.muscleGroups) 100 else 0) / 100.0

/**
 * Alternatives for [original] that suit the whole program, not just this one exercise. [scope] is every routine that counts
 * as the program (each as its exercises, including the routine [original] is in); [staged] are exercises already chosen in
 * the same rotation. Candidates come from the curated alternatives first, then the broader ranked ones, and:
 *  - never include an exercise that is already in the program or staged;
 *  - skip a move whose pattern the program already covers twice;
 *  - skip a move that would push its main muscle well past the weekly sets the profile aims for.
 * Among what is left, moves of the same pattern as [original] come first (a like-for-like swap), then moves that do not repeat a pattern the program already has, then the curated order. If those rules leave nothing,
 * the sheet still offers whatever is not already in the program, so it is never empty for no reason.
 */
fun smartAlternativesFor(
    original: Exercise,
    library: List<Exercise>,
    scope: List<List<Exercise>>,
    staged: Set<Long>,
    profile: TrainingProfile?,
    curated: Map<String, List<String>> = EXERCISE_ALTERNATIVE_KEYS,
    more: Map<String, List<String>> = EXERCISE_MORE_ALTERNATIVE_KEYS,
    limit: Int = 4,
    members: Map<String, com.lsing.timego.data.guidance.VariantMember> = com.lsing.timego.data.guidance.EXERCISE_VARIANT_MEMBERS,
): List<Exercise> {
    val key = baseCatalogueKey(original) ?: return emptyList()
    val byKey = library.filter { it.catalogueKey != null }.associateBy { it.catalogueKey!! }
    val pool = (curated[key].orEmpty() + more[key].orEmpty()).distinct().mapNotNull(byKey::get)

    val inProgramIds = scope.flatten().map { it.id }.toSet() + staged
    val inProgramNames = scope.flatten().map { it.name }.toSet()
    // The same movement on other equipment is one exercise, not an alternative, and neither is a movement the program already has.
    fun familyOf(exercise: Exercise) = variantInfo(exercise, { null }, members)?.familyKey ?: "id:${exercise.id}"
    val programFamilies = (scope.flatten() + library.filter { it.id in staged } + original).map(::familyOf).toSet()
    val candidates = pool.filter { it.id != original.id && it.id !in inProgramIds && it.name !in inProgramNames && familyOf(it) !in programFamilies }

    val others = scope.map { routine -> routine.filter { it.id != original.id } }
    val patternCounts = others.flatten().groupingBy(::movementPattern).eachCount()
    val ceiling = profile?.let(::weeklySetsTarget)?.times(VOLUME_CEILING_FACTOR)
    val load = mutableMapOf<String, Double>()
    others.forEach { routine ->
        val setsByName = profile?.let { prescribeRoutine(routine, it).mapValues { (_, rx) -> rx.sets } }.orEmpty()
        routine.forEach { exercise ->
            val sets = (setsByName[exercise.name] ?: SETS_ADDED_BY_A_NEW_EXERCISE.toInt()).toDouble()
            exercise.muscleGroups.forEach { muscle -> load[muscle] = (load[muscle] ?: 0.0) + sets * weightOf(exercise, muscle) }
        }
    }

    val originalPattern = movementPattern(original)
    val originalPrimary = original.muscleGroups.firstOrNull()
    fun fits(candidate: Exercise): Boolean {
        // A like-for-like swap takes the original's place, so it adds nothing to the pattern or the muscle: only moves that
        // would bring something new into the program are held to the limits.
        val pattern = movementPattern(candidate)
        if (pattern != originalPattern && (patternCounts[pattern] ?: 0) >= PATTERN_LIMIT) return false
        val primary = candidate.muscleGroups.firstOrNull() ?: return true
        if (primary == originalPrimary) return true
        return ceiling == null || (load[primary] ?: 0.0) + SETS_ADDED_BY_A_NEW_EXERCISE * weightOf(candidate, primary) <= ceiling
    }

    val smart = candidates.withIndex().filter { fits(it.value) }
        .sortedWith(compareBy({ if (movementPattern(it.value) == originalPattern) 0 else 1 }, { patternCounts[movementPattern(it.value)] ?: 0 }, { it.index }))
        .map { it.value }
    return (smart.ifEmpty { candidates }).take(limit)
}

/** What counts as "the program" when picking alternatives: the other routines that belong with [currentRoutine] (same
 *  program, or the custom routines when it is custom or there is no routine), plus the exercises being worked on right now. */
fun programScope(
    routines: List<com.lsing.timego.data.Routine>,
    exercisesByRoutine: Map<Long, List<Exercise>>,
    currentRoutine: com.lsing.timego.data.Routine?,
    currentExercises: List<Exercise>,
): List<List<Exercise>> = programScopeOthers(routines, exercisesByRoutine, currentRoutine) + listOf(currentExercises)

/** The same, without the current exercises, for screens that hold their own working list. */
fun programScopeOthers(
    routines: List<com.lsing.timego.data.Routine>,
    exercisesByRoutine: Map<Long, List<Exercise>>,
    currentRoutine: com.lsing.timego.data.Routine?,
): List<List<Exercise>> {
    val programId = currentRoutine?.programId
    return routines.filter { it.id != currentRoutine?.id && it.programId == programId }.map { exercisesByRoutine[it.id].orEmpty() }
}
