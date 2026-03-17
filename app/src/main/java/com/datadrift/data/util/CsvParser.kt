package com.datadrift.data.util

import android.content.Context
import android.net.Uri
import java.io.BufferedReader
import java.io.InputStreamReader

/** Returns list-of-rows where each row is a Map<columnName, value> */
fun parseCsv(context: Context, uri: Uri): List<Map<String, String>> {
    val rows = mutableListOf<Map<String, String>>()
    context.contentResolver.openInputStream(uri)?.use { stream ->
        val reader = BufferedReader(InputStreamReader(stream))
        val header = reader.readLine()?.split(",")?.map { it.trim() } ?: return rows
        reader.forEachLine { line ->
            val values = splitCsvLine(line)
            if (values.size == header.size) {
                rows += header.zip(values).toMap()
            }
        }
    }
    return rows
}

/** Naive CSV line splitter (handles quoted commas) */
private fun splitCsvLine(line: String): List<String> {
    val result = mutableListOf<String>()
    var inQuotes = false
    val current = StringBuilder()
    for (ch in line) {
        when {
            ch == '"'            -> inQuotes = !inQuotes
            ch == ',' && !inQuotes -> { result += current.toString().trim(); current.clear() }
            else                 -> current.append(ch)
        }
    }
    result += current.toString().trim()
    return result
}

/** Extract numeric column or null if non-numeric */
fun extractNumericColumn(rows: List<Map<String, String>>, col: String): List<Double>? {
    val values = rows.mapNotNull { it[col]?.toDoubleOrNull() }
    return if (values.size > rows.size / 2) values else null  // at least half parseable
}

/** Extract categorical column */
fun extractCategoricalColumn(rows: List<Map<String, String>>, col: String): List<String> =
    rows.mapNotNull { it[col]?.takeIf { v -> v.isNotBlank() } }

/** Detect column type: returns "numerical" or "categorical" */
fun columnType(rows: List<Map<String, String>>, col: String): String =
    if (extractNumericColumn(rows, col) != null) "numerical" else "categorical"
