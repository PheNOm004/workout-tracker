package com.lsing.timego.domain

const val DEFAULT_BAR_WEIGHT_KG = 20.0
val BAR_WEIGHT_CHOICES_KG = listOf(20.0, 15.0, 10.0)
val DEFAULT_PLATES_KG = listOf(25.0, 20.0, 15.0, 10.0, 5.0, 2.5, 1.25)

data class PlateLoad(
    val barWeightKg: Double,
    val platesPerSide: List<Double>,
    val achievedTotalKg: Double,
    val remainderKg: Double,
)

private val NON_BARBELL_TOKENS = listOf(
    "dumbbell", "cable", "machine", "kettlebell", "band", "smith",
    "goblet", "bulgarian", "hack", "leg press", "bodyweight", "sissy",
    "pistol", "shrimp", "wall", "box", "assisted", "cuff", "trx", "ring",
    "push-up", "pull-up", "chin-up", "dip", "plank",
)

private val BARBELL_TOKENS = listOf(
    "barbell", "bench press", "squat", "deadlift", "overhead press",
    "ohp", "military press", "pendlay", "good morning", "hip thrust",
    "rdl", "romanian deadlift", "clean", "snatch", "jerk",
    "ez bar", "ez-bar", "trap bar", "hex bar", "ssb", "safety squat",
    "bar row", "bar curl", "skullcrusher", "floor press", "incline press", "decline press",
)

fun isBarbellExercise(exerciseName: String): Boolean {
    val lower = exerciseName.lowercase()
    if (NON_BARBELL_TOKENS.any { it in lower }) return false
    return BARBELL_TOKENS.any { it in lower }
}

fun defaultBarWeightKg(exerciseName: String): Double {
    val lower = exerciseName.lowercase()
    return if ("ez bar" in lower || "ez-bar" in lower) 10.0 else DEFAULT_BAR_WEIGHT_KG
}

fun nextBarWeightKg(current: Double): Double {
    val idx = BAR_WEIGHT_CHOICES_KG.indexOfFirst { kotlin.math.abs(it - current) < 0.1 }
    return if (idx < 0) BAR_WEIGHT_CHOICES_KG.first() else BAR_WEIGHT_CHOICES_KG[(idx + 1) % BAR_WEIGHT_CHOICES_KG.size]
}

fun calculateBarbellPlates(
    totalWeightKg: Double,
    barWeightKg: Double = DEFAULT_BAR_WEIGHT_KG,
    availablePlatesKg: List<Double> = DEFAULT_PLATES_KG,
): PlateLoad? {
    if (!totalWeightKg.isFinite() || !barWeightKg.isFinite() || barWeightKg < 0.0 || totalWeightKg < barWeightKg) {
        return null
    }
    val plates = mutableListOf<Double>()
    var remainingPerSide = (totalWeightKg - barWeightKg) / 2.0
    val sortedPlates = availablePlatesKg.filter { it > 0.0 }.sortedDescending()
    for (plate in sortedPlates) {
        while (remainingPerSide + 1e-6 >= plate) {
            plates += plate
            remainingPerSide -= plate
        }
    }
    val achievedTotalKg = barWeightKg + 2.0 * plates.sum()
    val remainderKg = (totalWeightKg - achievedTotalKg).coerceAtLeast(0.0)
    return PlateLoad(
        barWeightKg = barWeightKg,
        platesPerSide = plates,
        achievedTotalKg = achievedTotalKg,
        remainderKg = remainderKg,
    )
}
