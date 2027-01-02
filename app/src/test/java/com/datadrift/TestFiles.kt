package com.datadrift

import android.content.ContentProvider
import android.content.ContentValues
import android.database.MatrixCursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import java.io.File
import org.robolectric.Robolectric
import org.robolectric.RuntimeEnvironment

/** Stands in for the system file picker: serves CSV text with a name and a size. */
class TestFiles : ContentProvider() {
    override fun onCreate() = true
    override fun query(uri: Uri, projection: Array<String>?, selection: String?, args: Array<String>?, order: String?) =
        MatrixCursor(arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE)).apply {
            addRow(arrayOf<Any>(file(uri).name, file(uri).length()))
        }
    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor =
        ParcelFileDescriptor.open(file(uri), ParcelFileDescriptor.MODE_READ_ONLY)
    override fun getType(uri: Uri) = "text/csv"
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, args: Array<String>?) = 0
    override fun update(uri: Uri, values: ContentValues?, selection: String?, args: Array<String>?) = 0

    companion object {
        private const val AUTHORITY = "com.datadrift.test.files"
        private val folder get() = File(RuntimeEnvironment.getApplication().cacheDir, "picked").apply { mkdirs() }
        private fun file(uri: Uri) = File(folder, uri.lastPathSegment!!)

        fun install() { Robolectric.buildContentProvider(TestFiles::class.java).create(AUTHORITY) }

        fun csv(name: String, text: String): Uri {
            File(folder, name).writeText(text)
            return Uri.parse("content://$AUTHORITY/$name")
        }

        /** 120 orders. Only the price level and, when wanted, the name of the last column change. */
        fun orders(name: String, price: Int, lastColumn: String = "plan") = csv(name, buildString {
            appendLine("order_id,price,zip,$lastColumn")
            repeat(120) { appendLine("${price * 1000 + it},${price + it % 10},${10001 + it % 3},${listOf("Basic", "Pro")[it % 2]}") }
        })
    }
}
