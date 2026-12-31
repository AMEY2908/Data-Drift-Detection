package com.datadrift.data.model

/** One bar or range. Shares are fractions of the usable values in each file. */
data class ShareBin(val label: String, val reference: Double, val current: Double, val psi: Double = 0.0)

/** Share of each file at or below [x]. */
data class CurvePoint(val x: Double, val reference: Double, val current: Double)

/** Quartiles use the nearest rank. Whiskers stop at the last value within 1.5 IQR of the box. */
data class BoxStats(
    val whiskerLow: Double,
    val q1: Double,
    val median: Double,
    val q3: Double,
    val whiskerHigh: Double,
    val outliers: Int
)

/** Everything the numerical charts draw, reduced so that raw values can be released. */
data class Distribution(
    val low: Double,
    val high: Double,
    val bins: List<ShareBin>,
    /** True when each bin is a single value rather than a range. */
    val discrete: Boolean,
    /** True when the end bins also hold values outside [low] and [high]. */
    val clipped: Boolean,
    val curve: List<CurvePoint>,
    /** Where the two cumulative curves are furthest apart, and by how much. */
    val gap: CurvePoint,
    val referenceBox: BoxStats,
    val currentBox: BoxStats
)
