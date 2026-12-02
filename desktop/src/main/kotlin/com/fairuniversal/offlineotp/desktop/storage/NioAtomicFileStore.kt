package com.fairuniversal.offlineotp.desktop.storage

import com.fairuniversal.offlineotp.Utilities.AtomicByteStore
import com.fairuniversal.offlineotp.Utilities.BoundedInputReader

import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.UUID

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
        return children.any { it.name.startsWith(target.name + STAGING_SUFFIX) }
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
        target.parentFile?.let { PrivateFiles.ensureDirectory(it) }
        val staging = File(target.parentFile, target.name + STAGING_SUFFIX + UUID.randomUUID())
        try {
            // Owner-only before the first byte, matching Android's app-private storage.
            PrivateFiles.createPrivate(staging)
            FileOutputStream(staging).use { output ->
                output.write(data)
                output.flush()
                output.fd.sync()
            }
            try {
                Files.move(staging.toPath(), target.toPath(),
                    StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
            } catch (error: AtomicMoveNotSupportedException) {
                // Some file systems (e.g. certain network mounts) cannot promise atomicity.
                Files.move(staging.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING)
            }
            // A non-atomic promotion can leave the destination's older, looser mode in place.
            PrivateFiles.restrict(target)
            if (!read().contentEquals(data)) {
                throw IOException("Atomic write verification failed for ${target.name}")
            }
        } catch (error: Exception) {
            // Preserve recoverable staged bytes; common admission blocks ordinary overwrites.
            throw error
        }
    }

    override fun delete() {
        target.delete()
        sweepStagingFiles()
    }

    /** Removes staging files left by a process that crashed before promoting its write. */
    private fun sweepStagingFiles() {
        target.parentFile?.listFiles { file -> file.name.startsWith(target.name + STAGING_SUFFIX) }
            ?.forEach { it.delete() }
    }

    private companion object {
        const val STAGING_SUFFIX = ".new-"
    }
}
