package com.lsing.timego.domain

/**
 * Added weight to offer for a calisthenics target stored as total load (body weight + added). Never negative: after
 * body weight rises, "total minus current body weight" would otherwise offer, and log, a weight below zero.
 */
fun targetAddedKg(targetTotalKg: Double, bodyWeightKg: Double?): Double =
    (bodyWeightKg?.let { targetTotalKg - it } ?: targetTotalKg).coerceAtLeast(0.0)
