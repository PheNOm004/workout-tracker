package com.lsing.timego.data.guidance

/** One exercise's place in an equipment family ("Bench Press": Barbell, Dumbbell, Smith machine ...). Generated from
 *  catalogue/variant-families.json into [EXERCISE_VARIANT_MEMBERS]. */
data class VariantMember(
    val familyKey: String,
    val familyName: String,
    val equipment: String,
    val primaryKey: String,
    /** How it is gripped when only the grip differs ("Wide", "Neutral"); null for the standard grip. */
    val grip: String? = null,
    /** A closed family offers only the equipment it lists, nothing extra by movement pattern. */
    val closed: Boolean = false,
)
