package com.datadrift.data.engine

enum class ColumnType(val label: String) { NUMBER("Number"), CATEGORY("Category") }

/** The user's choices for a comparison. Columns that are not mentioned are compared with a detected type. */
data class ColumnSetup(
    val skipped: Set<String> = emptySet(),
    val types: Map<String, ColumnType> = emptyMap()
)

/** What the column picker shows about one column. */
data class ColumnInfo(
    val name: String,
    /** Null when the column has no values to judge by. */
    val detected: ColumnType?,
    val examples: List<String>,
    val inReference: Boolean,
    val inCurrent: Boolean,
    /** Every value is different, as in a row number or customer code. Such columns say nothing about drift. */
    val looksLikeId: Boolean
) {
    val inBoth: Boolean get() = inReference && inCurrent
}

/** Numerical when at least half of the values parse as finite numbers. */
internal fun detectType(values: List<String>): ColumnType? = when {
    values.isEmpty() -> null
    values.count { it.toDoubleOrNull()?.isFinite() == true } * 2 >= values.size -> ColumnType.NUMBER
    else -> ColumnType.CATEGORY
}

private const val MIN_ROWS_FOR_ID = 20

private fun looksLikeId(values: List<String>, type: ColumnType?): Boolean {
    if (values.size < MIN_ROWS_FOR_ID || values.toHashSet().size != values.size) return false
    // Precise measurements are often all different too, so only whole numbers count as codes.
    return type == ColumnType.CATEGORY || values.all { it.toLongOrNull() != null }
}

fun describeColumns(reference: List<Map<String, String>>, current: List<Map<String, String>>): List<ColumnInfo> {
    val before = reference.firstOrNull()?.keys.orEmpty()
    val after = current.firstOrNull()?.keys.orEmpty()
    return (before + after).map { name ->
        fun values(rows: List<Map<String, String>>) = rows.mapNotNull { it[name]?.trim()?.takeIf(String::isNotEmpty) }
        val sample = values(reference).ifEmpty { values(current) }
        val type = detectType(sample)
        ColumnInfo(name, type, sample.asSequence().distinct().take(3).toList(), name in before, name in after, looksLikeId(sample, type))
    }
}
