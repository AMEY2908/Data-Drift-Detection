package com.datadrift.data.engine

import com.datadrift.data.model.DriftResult
import com.datadrift.data.model.ShareBin
import kotlin.math.abs
import kotlin.math.roundToInt

private fun share(value: Double) = if (value > 0 && value < 0.01) "<1%" else "${(100 * value).roundToInt()}%"

/** One plain sentence about how this column changed, without statistics terms. */
fun DriftResult.headline(): String {
    if (issue != null) return when {
        referenceCount == 0 && currentCount == 0 -> "$feature has no usable values in either file."
        currentCount == 0 -> "$feature no longer has any usable values."
        referenceCount == 0 -> "$feature has values now, but had none before."
        else -> "$feature could not be compared."
    }
    if (!driftDetected) return "$feature stayed about the same."
    if (missingDrives) {
        val verb = if (currentMissing > referenceMissing) "rose" else "fell"
        return "Missing or invalid values in $feature $verb from ${share(referenceMissing)} to ${share(currentMissing)}."
    }
    val before = distribution?.referenceBox
    val after = distribution?.currentBox
    if (before != null && after != null) {
        val middle = tidy(before.median)
        val spread = before.q3 - before.q1
        val spreadNow = after.q3 - after.q1
        val moved = after.median - before.median
        return when {
            // Ignore a median that only moved by a small part of the usual spread.
            abs(moved) > 0.1 * spread && middle != tidy(after.median) ->
                "$feature ${if (moved > 0) "rose" else "fell"} from a median of $middle to ${tidy(after.median)}."
            spreadNow > 1.2 * spread -> "$feature kept a median near $middle but became more spread out."
            spreadNow < 0.8 * spread -> "$feature kept a median near $middle but became less spread out."
            else -> "$feature kept a median near $middle, but its values are distributed differently."
        }
    }
    val top: ShareBin = categories.firstOrNull() ?: return "$feature changed."
    return when {
        top.reference == 0.0 -> "“${top.label}” is new in $feature, at ${share(top.current)} of values."
        top.current == 0.0 -> "“${top.label}” disappeared from $feature. It was ${share(top.reference)} of values."
        else -> "“${top.label}” in $feature ${if (top.current > top.reference) "rose" else "fell"} from ${share(top.reference)} to ${share(top.current)}."
    }
}
