package com.fairuniversal.offlineotp.desktop.storage

import com.fairuniversal.offlineotp.Utilities.AtomicByteStore
import com.fairuniversal.offlineotp.Utilities.BoundedInputReader

import java.io.File
import java.io.FileInputStream
import java.io.IOException

/**
 * Desktop [AtomicByteStore]: the `java.nio` equivalent of Android's `android.util.AtomicFile`
 * adapter. Writes go to a unique sibling staging file, are force-synced, then promoted with an
 * atomic move (with a non-atomic fallback on file systems that reject it) and re-read for
 * verification, so a crash or failed promotion never leaves a half-written vault.
 *
 * Existence deliberately checks only [target]: android.util.AtomicFile also reports a sibling
 * `.bak` from its own crash recovery, but this store never writes one — promotion plus the
 * post-write verification replaces that mechanism. A crash can only leave unique `.new-<uuid>`
 * staging files. [hasPending] exposes these without deleting them on construction; only
 * explicit [delete] removes them.
 */
class NioAtomicFileStore(private val target: File) : AtomicByteStore {

    override fun exists(): Boolean = target.exists()

    override fun hasPending(): Boolean {
        val parent = target.absoluteFile.parentFile ?: throw IOException("Missing vault directory")
        if (!parent.exists()) return false
        val children = parent.listFiles() ?: throw IOException("Cannot inspect vault directory")
        return children.any { it.name.startsWith(target.name + AtomicFiles.STAGING_SUFFIX) }
    }

    @Throws(IOException::class)
    override fun read(): ByteArray {
        // Same bound as the Android FileHelper reader: the document limit plus a small slack.
        FileInputStream(target).use { input ->
            return BoundedInputReader.read(input, BoundedInputReader.MAX_DOCUMENT_BYTES + 1024)
        }
    }

    @Throws(IOException::class)
    override fun writeAtomic(data: ByteArray) {
        // Shared staging/promote logic; vault documents additionally keep staged bytes on failure.
        AtomicFiles.writePreservingStaging(target, data)
        if (!read().contentEquals(data)) {
            throw IOException("Atomic write verification failed for ${target.name}")
        }
    }

    override fun delete() {
        target.delete()
        sweepStagingFiles()
    }

    /** Removes staging files left by a process that crashed before promoting its write. */
    private fun sweepStagingFiles() {
        target.parentFile?.listFiles { file -> file.name.startsWith(target.name + AtomicFiles.STAGING_SUFFIX) }
            ?.forEach { it.delete() }
    }
}
