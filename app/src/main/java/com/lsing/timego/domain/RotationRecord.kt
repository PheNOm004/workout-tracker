package com.lsing.timego.domain

/** One accessory swap made during a block rotation: in [routineId], [fromId] was replaced by [toId]. */
data class RotationSwap(val routineId: Long, val fromId: Long, val toId: Long) {
    /** The swap that puts the previous accessory back. */
    fun reversed() = RotationSwap(routineId, fromId = toId, toId = fromId)
}

fun encodeRotation(swaps: List<RotationSwap>): Set<String> = swaps.map { "${it.routineId}:${it.fromId}:${it.toId}" }.toSet()

/** Entries that do not parse are skipped, so a damaged record can never break a restore. */
fun decodeRotation(encoded: Set<String>): List<RotationSwap> = encoded.mapNotNull { entry ->
    val parts = entry.split(":").map { it.toLongOrNull() }
    if (parts.size == 3 && parts.none { it == null }) RotationSwap(parts[0]!!, parts[1]!!, parts[2]!!) else null
}

/** Adds [swap] to the rotation under review; choosing again for the same routine and exercise replaces the earlier choice. */
fun stageSwap(staged: List<RotationSwap>, swap: RotationSwap): List<RotationSwap> =
    unstageSwap(staged, swap.routineId, swap.fromId) + swap

fun unstageSwap(staged: List<RotationSwap>, routineId: Long, fromId: Long): List<RotationSwap> =
    staged.filterNot { it.routineId == routineId && it.fromId == fromId }

/** Exercises already chosen as replacements in [routineId], so the same one is not offered twice there. */
fun stagedTargets(staged: List<RotationSwap>, routineId: Long): Set<Long> =
    staged.filter { it.routineId == routineId }.map { it.toId }.toSet()
