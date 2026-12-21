package com.lsing.timego.data.guidance

/** One exercise's place in an equipment family ("Bench Press": Barbell, Dumbbell, Smith machine ...). Generated from
 *  catalogue/variant-families.json into [EXERCISE_VARIANT_MEMBERS]. */
data class VariantMember(val familyKey: String, val familyName: String, val equipment: String, val primaryKey: String)
