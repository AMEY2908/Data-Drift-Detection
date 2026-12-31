package com.datadrift.data.util

import java.io.Reader

/** Bounded UTF-8 CSV reader. Quoted line breaks, escaped quotes and CRLF are supported. */
fun parseCsvRows(input: Reader): List<Map<String, String>> {
    val reader = input.buffered()
    val rows = ArrayList<Map<String, String>>()
    var headers = emptyList<String>()
    val fields = mutableListOf<String>()
    val field = StringBuilder()
    var quoted = false
    var closed = false
    var skipLF = false
    var chars = 0
    fun finishField() {
        require(fields.size < 512) { "CSV exceeds 512 columns." }
        fields.add(field.toString().trim())
        field.clear()
        closed = false
    }
    fun finishRow() {
        if (fields.isEmpty() && field.isBlank() && !closed) {
            field.clear()
            return
        }
        finishField()
        if (headers.isEmpty()) {
            require(fields.none { it.isBlank() } && fields.toSet().size == fields.size) {
                "CSV headers must be unique and nonblank."
            }
            val only = fields.singleOrNull()
            require(only == null || !(only.contains(';') || only.contains('\t'))) {
                "This file seems to use semicolons or tabs between columns. Save it as comma-separated CSV and try again."
            }
            headers = fields.toList()
        } else {
            require(fields.size == headers.size) { "Wrong column count in data record ${rows.size + 1}." }
            require(rows.size < 100_000 && (rows.size + 1) * headers.size <= 300_000) {
                "CSV exceeds 100,000 records or 300,000 cells. Use a smaller sample."
            }
            val row = LinkedHashMap<String, String>(headers.size)
            for (i in headers.indices) row[headers[i]] = fields[i]
            rows.add(row)
        }
        fields.clear()
    }
    while (true) {
        val code = reader.read()
        if (code == -1) break
        val c = code.toChar()
        require(++chars <= 4_000_000 && field.length <= 65_536) { "CSV or field too large." }
        if (chars == 1 && c == '\uFEFF') continue
        require(c != '\u0000' && c != '\uFFFD') { "Expected UTF-8 CSV text." }
        if (skipLF) {
            skipLF = false
            if (c == '\n') continue
        }
        when {
            quoted && c == '"' -> { quoted = false; closed = true }
            quoted -> field.append(c)
            closed && c == '"' -> { field.append('"'); quoted = true; closed = false }
            c == ',' -> finishField()
            c == '\r' || c == '\n' -> { finishRow(); skipLF = c == '\r' }
            closed -> require(c.isWhitespace()) { "Unexpected text after closing quote." }
            c == '"' -> {
                require(field.isBlank()) { "Unexpected quote in CSV." }
                field.clear()
                quoted = true
            }
            else -> field.append(c)
        }
    }
    require(!quoted) { "Unclosed quoted CSV field." }
    finishRow()
    require(rows.isNotEmpty()) { "CSV needs a header and at least one data record." }
    return rows
}
