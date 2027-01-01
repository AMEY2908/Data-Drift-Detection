package com.datadrift.data.util

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.text.format.Formatter

fun parseCsv(context: Context, uri: Uri): List<Map<String, String>> {
    val stream = context.contentResolver.openInputStream(uri)
        ?: throw IllegalArgumentException("Cannot open selected CSV.")
    return stream.bufferedReader(Charsets.UTF_8).use { parseCsvRows(it) }
}

/** Name and readable size of a file chosen in the system picker. */
data class PickedFile(val name: String, val size: String?)

/** Blocks, so call it off the main thread. */
fun describeFile(context: Context, uri: Uri): PickedFile {
    val unknown = PickedFile("Selected CSV", null)
    return try {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use {
            if (!it.moveToFirst()) return unknown
            val name = it.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            val size = it.getColumnIndex(OpenableColumns.SIZE)
            PickedFile(
                (if (name >= 0) it.getString(name) else null)?.takeIf(String::isNotBlank) ?: unknown.name,
                if (size >= 0 && !it.isNull(size)) Formatter.formatShortFileSize(context, it.getLong(size)) else null
            )
        } ?: unknown
    } catch (_: RuntimeException) {
        unknown
    }
}
