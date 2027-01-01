package com.datadrift.data.report

import com.datadrift.data.engine.headline
import com.datadrift.data.model.DriftResult

/** Everything a report needs, independent of the screen that asks for it. */
data class Report(
    val results: List<DriftResult>,
    val referenceName: String,
    val currentName: String,
    val createdAt: Long,
    val appVersion: String,
    val isSample: Boolean = false
) {
    val drifted: Int get() = results.count { it.driftDetected }
}

fun severityName(severity: String) = if (severity == "No Drift") "Stable" else severity

private fun quote(text: String): String {
    // A leading formula sign would make a spreadsheet run text that came from someone's data.
    val safe = if (text.firstOrNull()?.let { it in "=+-@\t\r" } == true) "'$text" else text
    return if (safe.any { it in ",\"\n\r" }) "\"" + safe.replace("\"", "\"\"") + "\"" else safe
}

/** One row per column. Numbers keep full precision and always use a decimal point. */
fun csvReport(report: Report): String = buildString {
    append("column,type,rating,drift_score,psi,ks_p_value,wasserstein,js_bits,reference_values,current_values,reference_missing,current_missing,summary\r\n")
    for (r in report.results) {
        val scored = r.issue == null
        listOf(
            quote(r.feature), r.type, severityName(r.severity), r.driftScore.toString(),
            if (scored) r.psi.toString() else "", r.ksPValue.takeIf { it != "NA" }.orEmpty(),
            r.wasserstein?.toString().orEmpty(), r.jsBits?.toString().orEmpty(),
            r.referenceCount.toString(), r.currentCount.toString(), r.referenceMissing.toString(), r.currentMissing.toString(),
            quote(r.headline())
        ).joinTo(this, ",", postfix = "\r\n")
    }
}
