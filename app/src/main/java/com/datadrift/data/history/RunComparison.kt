package com.datadrift.data.history

import com.datadrift.data.history.RunChange.Status

/** How one feature moved between an older and a newer run. A missing score is null. */
data class RunChange(val feature: String, val before: SavedColumn?, val after: SavedColumn?, val status: Status) {
    enum class Status(val label: String) {
        WORSE("Got worse"), IMPROVED("Improved"), SAME("About the same"),
        ADDED("Only in newer run"), REMOVED("Only in older run"), UNKNOWN("Not compared")
    }

    val delta: Double get() = (after?.score ?: 0.0) - (before?.score ?: 0.0)
}

/** Smallest score change that counts. It matches the default Low threshold. */
const val MEANINGFUL_CHANGE = 0.1

fun compareRuns(older: List<SavedColumn>, newer: List<SavedColumn>): List<RunChange> {
    val before = older.associateBy { it.feature }
    val after = newer.associateBy { it.feature }
    return (after.keys + before.keys).map { feature ->
        val a = before[feature]
        val b = after[feature]
        val delta = (b?.score ?: 0.0) - (a?.score ?: 0.0)
        val status = when {
            a == null -> Status.ADDED
            b == null -> Status.REMOVED
            a.severity == "Not compared" || b.severity == "Not compared" -> Status.UNKNOWN
            delta >= MEANINGFUL_CHANGE -> Status.WORSE
            delta <= -MEANINGFUL_CHANGE -> Status.IMPROVED
            else -> Status.SAME
        }
        RunChange(feature, a, b, status)
    }.sortedWith(compareBy<RunChange> { it.status }.thenByDescending { kotlin.math.abs(it.delta) })
}
