package com.lsing.timego.domain

import com.lsing.timego.data.BodyMetric
import com.lsing.timego.profile.TrainingProfile

private const val WEIGHT_TOLERANCE_KG = 0.05
private const val HEIGHT_TOLERANCE_CM = 0.5

data class BodyValues(val weightKg: Double?, val heightCm: Double?)

/** The most recent weight and the most recent height on the Body page. They are taken separately because an entry may hold
 *  only one of them; entries on the same day resolve to the one added last. */
fun latestBodyValues(metrics: List<BodyMetric>): BodyValues {
    val ordered = metrics.sortedWith(compareBy({ it.date }, { it.id }))
    return BodyValues(
        weightKg = ordered.lastOrNull { it.weightKg != null }?.weightKg,
        heightCm = ordered.lastOrNull { it.heightCm != null }?.heightCm,
    )
}

/** The training profile as the app should see it: height and weight come from the Body page whenever it has them, so the
 *  two never disagree. */
fun profileWithBody(profile: TrainingProfile, metrics: List<BodyMetric>): TrainingProfile {
    val latest = latestBodyValues(metrics)
    return profile.copy(weightKg = latest.weightKg ?: profile.weightKg, heightCm = latest.heightCm ?: profile.heightCm)
}

/** A Body page entry to add after the profile is edited. Only what actually changed is included, and clearing a field in the
 *  profile never deletes Body history. */
data class BodyEntryRequest(val weightKg: Double?, val heightCm: Double?)

fun bodyEntryForProfileEdit(current: TrainingProfile, edited: TrainingProfile): BodyEntryRequest? {
    fun changed(old: Double?, new: Double?, tolerance: Double) = new != null && (old == null || kotlin.math.abs(new - old) >= tolerance)
    val weight = edited.weightKg?.takeIf { changed(current.weightKg, it, WEIGHT_TOLERANCE_KG) }
    val height = edited.heightCm?.takeIf { changed(current.heightCm, it, HEIGHT_TOLERANCE_CM) }
    return if (weight == null && height == null) null else BodyEntryRequest(weight, height)
}
