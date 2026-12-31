package com.datadrift.data.util

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns

fun parseCsv(context: Context, uri: Uri): List<Map<String, String>> {
    val stream = context.contentResolver.openInputStream(uri)
        ?: throw IllegalArgumentException("Cannot open selected CSV.")
    return stream.bufferedReader(Charsets.UTF_8).use { parseCsvRows(it) }
}

/** File name shown by the picker. Blocks, so call it off the main thread. */
fun displayName(context: Context, uri: Uri): String = try {
    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
        val index = it.getColumnIndex(OpenableColumns.DISPLAY_NAME)
        if (index >= 0 && it.moveToFirst()) it.getString(index) else null
    }?.takeIf { it.isNotBlank() } ?: "Selected CSV"
} catch (_: RuntimeException) {
    "Selected CSV"
}
