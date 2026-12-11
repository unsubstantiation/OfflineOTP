package com.fairuniversal.offlineotp.desktop.storage

import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.UUID

/**
 * Shared crash-safe file replacement for the desktop stores: a unique sibling staging file is
 * force-synced and then promoted with an atomic move (with a non-atomic fallback on file systems
 * that cannot promise one). This is the properties/settings counterpart of [NioAtomicFileStore],
 * which additionally verifies promoted bytes for the larger vault documents.
 */
internal object AtomicFiles {

    @Throws(IOException::class)
    fun writeAtomic(target: File, data: ByteArray) = write(target, data, preserveStagingOnFailure = false)

    /**
     * The vault-document form of [writeAtomic]: failures preserve the staged bytes — a crash can
     * only leave unique `.new-<uuid>` files — so an interrupted vault write stays recoverable. Used
     * by [NioAtomicFileStore], which verifies the promoted bytes afterwards.
     */
    @Throws(IOException::class)
    fun writePreservingStaging(target: File, data: ByteArray) = write(target, data, preserveStagingOnFailure = true)

    private fun write(target: File, data: ByteArray, preserveStagingOnFailure: Boolean) {
        target.parentFile?.let { PrivateFiles.ensureDirectory(it) }
        val staging = File(target.parentFile, target.name + STAGING_SUFFIX + UUID.randomUUID())
        try {
            // Owner-only before the first byte, so the document is never briefly world-readable.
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
        } catch (error: Exception) {
            if (!preserveStagingOnFailure) staging.delete()
            throw error
        }
    }

    /** Sibling staging prefix; unique files may survive a crash and are swept on store deletion. */
    internal const val STAGING_SUFFIX = ".new-"
}
