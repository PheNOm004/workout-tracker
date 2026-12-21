package com.lsing.timego.domain

private const val MIN_WEEKS = 6
private const val MAX_WEEKS = 8
private const val MAIN_LIFTS_PER_ROUTINE = 2
private const val NINE_AM_MILLIS = 9 * 60 * 60 * 1000L
private const val DAY_MILLIS = 24 * 60 * 60 * 1000L
private const val SOON_MILLIS = 60_000L

/** Where a training block stands today. [daysLeft] reaches 0 on the day the block ends and stays there; the block
 *  is [due] from then until a new one is started. */
data class BlockStatus(val daysLeft: Int, val due: Boolean)

fun blockStatus(startEpochDay: Long, lengthWeeks: Int, todayEpochDay: Long): BlockStatus {
    val endEpochDay = startEpochDay + 7L * lengthWeeks.coerceIn(MIN_WEEKS, MAX_WEEKS)
    val daysLeft = (endEpochDay - todayEpochDay).coerceAtLeast(0).toInt()
    return BlockStatus(daysLeft = daysLeft, due = daysLeft == 0)
}

fun blockCountdownText(status: BlockStatus): String = when {
    status.due -> "Accessory swap due"
    status.daysLeft == 1 -> "Accessory swap in 1 day"
    else -> "Accessory swap in ${status.daysLeft} days"
}

/** Programs list the heavy lifts first, so the first two exercises of a routine stay fixed for the whole block and
 *  everything after them is an accessory that rotates. */
fun accessoryExerciseIds(orderedIds: List<Long>): List<Long> = orderedIds.drop(MAIN_LIFTS_PER_ROUTINE)

/** How long to wait before nudging the user that the block is up: 9am on the last day, or a minute from now when that
 *  moment has already passed. [millisIntoDay] is the local time of day right now. */
fun millisUntilBlockNotification(startEpochDay: Long, lengthWeeks: Int, todayEpochDay: Long, millisIntoDay: Long): Long {
    val endEpochDay = startEpochDay + 7L * lengthWeeks.coerceIn(MIN_WEEKS, MAX_WEEKS)
    val wait = (endEpochDay - todayEpochDay) * DAY_MILLIS + NINE_AM_MILLIS - millisIntoDay
    return if (wait > 0) wait else SOON_MILLIS
}
