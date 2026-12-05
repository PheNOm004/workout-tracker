package com.lsing.timego.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** [targetReps] is the rep count the user was aiming for on this set -- the overload suggester
 *  compares [reps] against it to detect a missed target. [durationMinutes]/[distanceKm] are used
 *  instead of [weightKg]/[reps] for CARDIO/WARMUP exercises; [holdSeconds]/[targetHoldSeconds]
 *  are used instead for HOLD exercises (see LoggingType). [weightKg]/[reps] are 0.0/0 sentinels
 *  whenever a different pair applies -- callers branch on the logged exercise's loggingType,
 *  never on null-checking these fields, to know which pair is real. [isWarmup] marks a set as
 *  excluded from the overload suggester's working-set baseline (see [sessionWorkingSetHistory])
 *  -- only meaningful for WEIGHT_REPS/HOLD sets, which are the only logging types with a
 *  suggester; CARDIO/WARMUP-category sets never set it. */
@androidx.compose.runtime.Immutable
@Entity(
    tableName = "set_logs",
    // Schema-10 indices remain part of the migration contract. Session deletion uses sessionId;
    // exerciseId keeps targeted history reads efficient if the unbounded log table outgrows the
    // current in-memory screen snapshot strategy.
    indices = [Index("sessionId"), Index("exerciseId"), Index("loggedAtEpochMillis")],
)
data class SetLog(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sessionId: Long,
    val exerciseId: Long,
    val weightKg: Double,
    val reps: Int,
    val targetReps: Int,
    val loggedAtEpochMillis: Long,
    val durationMinutes: Double? = null,
    val distanceKm: Double? = null,
    val holdSeconds: Int? = null,
    val targetHoldSeconds: Int? = null,
    val isWarmup: Boolean = false,
    /** Only set for CALISTHENICS exercises -- the added-weight-only k typed at entry, kept
     *  alongside [weightKg] (which stays the full bodyweight+k total, for 1RM/PR/suggester math)
     *  purely so display can format it as "BW + k" instead of a raw absolute number. */
    val addedWeightKg: Double? = null,
    /** Optional 1-10 rate-of-perceived-exertion for this set, entered at logging time. Null means
     *  not logged (the common case for warm-ups and easy accessory work) -- callers must treat a
     *  missing RPE as "no effort signal available," never coerce it to a default value. Gates the
     *  overload suggester's rep-ceiling escalation (see [com.lsing.timego.domain.escalationTierForRpe]). */
    val rpe: Int? = null,
    /** Whether the persisted target was shown before the set. Historic/freeform rows remain
     * [TargetProvenance.UNKNOWN], so downstream analysis cannot misread `target == reps` as a
     * successful planned target. */
    val targetProvenance: String = TargetProvenance.UNKNOWN.name,
    /** "LEFT" or "RIGHT" for one side of a unilateral set; null for bilateral and all historic rows. */
    val side: String? = null,
    /** Optional free-text note for this set. Local only: kept in backups, never sent by account sync. */
    val note: String? = null,
    /** Easier-variation tag on a hold (BAND or ASSIST_KG) and its value; null for a clean set. Holds with a tag never count toward records. */
    val modifierKind: String? = null,
    val modifierValue: String? = null,
)
