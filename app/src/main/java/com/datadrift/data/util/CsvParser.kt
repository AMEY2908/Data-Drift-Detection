package com.datadrift.data.util

import android.content.Context
import android.net.Uri

fun parseCsv(context: Context, uri: Uri): List<Map<String, String>> {
    val stream = context.contentResolver.openInputStream(uri)
        ?: throw IllegalArgumentException("Cannot open selected CSV.")
    return stream.bufferedReader(Charsets.UTF_8).use { parseCsvRows(it) }
}
