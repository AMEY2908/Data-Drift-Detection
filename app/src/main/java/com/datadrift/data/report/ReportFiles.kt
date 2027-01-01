package com.datadrift.data.report

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File
import java.io.OutputStream

enum class ReportFormat(val label: String, val mime: String, val extension: String) {
    PDF("PDF report", "application/pdf", "pdf"),
    CSV("CSV table", "text/csv", "csv")
}

/** Creates report files. Every function blocks, so call them off the main thread. */
class ReportFiles(private val context: Context) {

    fun write(report: Report, format: ReportFormat, output: OutputStream) = when (format) {
        ReportFormat.PDF -> PdfReport(context, report).write(output)
        ReportFormat.CSV -> {
            // The byte order mark tells Excel that the file is UTF-8.
            output.write("\uFEFF".toByteArray())
            output.write(csvReport(report).toByteArray())
        }
    }

    /** Writes to a document that the user created in the system file picker. */
    fun save(report: Report, format: ReportFormat, target: Uri) {
        val stream = context.contentResolver.openOutputStream(target, "wt") ?: error("Cannot open the chosen file.")
        stream.use { write(report, format, it) }
    }

    /** Writes a temporary copy for the share sheet. Only the latest one is kept. */
    fun forSharing(report: Report, format: ReportFormat): Uri {
        val folder = File(context.cacheDir, "reports")
        folder.deleteRecursively()
        folder.mkdirs()
        val file = File(folder, fileName(report, format))
        file.outputStream().use { write(report, format, it) }
        return FileProvider.getUriForFile(context, "${context.packageName}.reports", file)
    }

    companion object {
        fun fileName(report: Report, format: ReportFormat): String {
            val base = report.currentName.substringBeforeLast('.').replace(Regex("[^\\p{L}\\p{N}_-]+"), "-").trim('-').take(40)
            return "datadrift-${base.ifEmpty { "report" }}.${format.extension}"
        }
    }
}
