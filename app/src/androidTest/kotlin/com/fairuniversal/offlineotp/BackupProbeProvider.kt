package com.fairuniversal.offlineotp

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.Bundle
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import java.io.File
import java.io.FileNotFoundException

/** Installed only with the instrumentation APK. Never accesses the target application's vault. */
class BackupProbeProvider : ContentProvider() {
    private var denyRead = false
    private var corruptRead = false
    private var reads = 0
    private var writes = 0
    private val root: File get() = File(requireNotNull(getContext()).getCacheDir(), "backup-provider-probes").apply { mkdirs() }
    private fun file(uri: Uri): File {
        val name = uri.getLastPathSegment() ?: throw FileNotFoundException()
        if (!name.matches(Regex("probe-[a-z0-9-]+"))) throw FileNotFoundException()
        return File(root, name)
    }
    override fun onCreate() = true
    @Synchronized override fun call(method: String, arg: String?, extras: Bundle?): Bundle {
        when (method) {
            "reset" -> { root.deleteRecursively(); denyRead = false; corruptRead = false; reads = 0; writes = 0 }
            "deny-read" -> denyRead = true
            "corrupt-read" -> corruptRead = true
            "stats" -> Unit
            else -> throw IllegalArgumentException("Unknown probe command")
        }
        return Bundle().apply { putInt("reads", reads); putInt("writes", writes) }
    }
    @Synchronized override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
        val target = file(uri)
        if (mode.contains('w')) {
            writes++
            return ParcelFileDescriptor.open(target, ParcelFileDescriptor.parseMode(mode))
        }
        reads++
        if (denyRead) throw FileNotFoundException("Probe read denied")
        if (corruptRead) {
            val corrupt = File(root, "corrupt").apply { writeBytes(byteArrayOf(0)) }
            return ParcelFileDescriptor.open(corrupt, ParcelFileDescriptor.parseMode("r"))
        }
        return ParcelFileDescriptor.open(target, ParcelFileDescriptor.parseMode("r"))
    }
    override fun getType(uri: Uri) = "application/octet-stream"
    override fun query(uri: Uri, projection: Array<out String>?, selection: String?, selectionArgs: Array<out String>?, sortOrder: String?): Cursor {
        val columns = projection ?: arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE)
        return MatrixCursor(columns).apply {
            addRow(columns.map { column -> when (column) {
                OpenableColumns.DISPLAY_NAME -> file(uri).name
                OpenableColumns.SIZE -> file(uri).length()
                else -> null
            } })
        }
    }
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?) = if (file(uri).delete()) 1 else 0
    override fun insert(uri: Uri, values: ContentValues?): Uri? = throw UnsupportedOperationException()
    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?) = throw UnsupportedOperationException()
}
