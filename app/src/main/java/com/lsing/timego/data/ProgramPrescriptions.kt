package com.lsing.timego.data

/** Per-exercise prescription for a seeded program, shown as placeholders while logging.
 *  Intensity is stored as target RPE (RPE = 10 - RIR), matching the RPE field in the log UI. */
data class Prescription(
    val sets: Int,
    val repMin: Int,
    val repMax: Int,
    val restMinSec: Int,
    val restMaxSec: Int,
    val rpeLow: Int,
    val rpeHigh: Int,
    val tempo: String,
    val note: String? = null,
    /** Plain-language lines explaining where each number came from, shown behind "Why these numbers?". Empty for hand-set programs. */
    val reasons: List<String> = emptyList(),
) {
    val rpeText get() = "$rpeLow-$rpeHigh"
    /** "2-3 min" (or "1.5-2 min"), so a 90 second rest is not shown as 1. */
    val restText get() = "${minutesText(restMinSec)}-${minutesText(restMaxSec)} min"
    /** What the card shows below the target line: how hard to go and how fast to lift. */
    val detail get() = "effort $rpeText out of 10 · tempo $tempo"
    val summary get() = "$sets x $repMin-$repMax · rest $restText · tempo $tempo"
}

private fun minutesText(seconds: Int): String = if (seconds % 60 == 0) "${seconds / 60}" else "%.1f".format(seconds / 60.0)

const val RIR_PROGRAM_ID = "rir_upper_lower"

private const val POWER_TEMPO = "2,1,1,1"
private const val CONTROLLED = "controlled"

private fun heavy(sets: Int, reps: IntRange, note: String? = null) =
    Prescription(sets, reps.first, reps.last, 120, 180, 7, 9, POWER_TEMPO, note)

private fun accessory(sets: Int, note: String? = null) =
    Prescription(sets, 10, 15, 60, 120, 6, 8, CONTROLLED, note)

/** Keyed by catalogue exercise name; every name is unique within [RIR_PROGRAM_ID]. */
val RIR_PROGRAM_PRESCRIPTIONS: Map<String, Prescription> = mapOf(
    "Pull-Up" to heavy(3, 6..10, "Progress with weighted variations"),
    "Dip" to heavy(3, 6..10, "Progress with weighted variations"),
    "Chest-Supported Row" to heavy(2, 8..12),
    "Neutral-Grip Shoulder Press" to heavy(2, 8..12),
    "Preacher Curl" to accessory(2),
    "Lateral Raise" to accessory(2),

    "Hack Squat" to heavy(3, 6..10),
    "Nordic Hamstring Curl" to heavy(3, 6..10, "Start with eccentrics, progress from there"),
    "Leg Extension" to heavy(2, 8..12),
    "Hyperextension" to heavy(2, 8..12),
    "Captain's Chair Knee Tuck" to accessory(2, "Progress with Hanging Leg Raises"),
    "Ab Wheel Rollout" to accessory(2, "Progress with increased ROM"),

    "Incline Dumbbell Press" to heavy(3, 6..10),
    "T-Bar Row" to heavy(3, 6..10),
    "Pec Deck Machine" to heavy(2, 8..12),
    "Rear Delt Fly" to heavy(2, 8..12),
    "Hammer Curl" to accessory(2),
    "Tricep Pushdown" to accessory(2),

    "Pistol Squat" to heavy(3, 6..10, "Assisted first, progress gradually"),
    "Romanian Deadlift" to heavy(3, 6..10),
    "Leg Press" to heavy(2, 8..12),
    "Standing Calf Raise" to heavy(2, 8..12),
    "Weighted Crunch" to accessory(2),
    "Roman Chair Side Crunch" to accessory(2),
)
