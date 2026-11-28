package com.fairuniversal.offlineotp.desktop.storage

import java.io.File
import java.nio.file.Files

/**
 * Forces real filesystem I/O failure without chmod: Windows cannot make directories read-only,
 * and privileged Unix runners can write through mode bits. Park the intact vault beside its
 * original path and put a regular file in the way. Restoring the directory lets callers verify
 * the saved vault and retry the same operation. No production failure switches are involved.
 */
internal object BlockedVaultDirectory {
    private val parked = mutableMapOf<File, File>()

    fun block(directory: File): Boolean {
        check(directory !in parked) { "Vault directory is already blocked" }
        val saved = Files.createTempDirectory(directory.parentFile.toPath(), "parked-vault-").toFile()
        Files.delete(saved.toPath())
        Files.move(directory.toPath(), saved.toPath())
        try {
            Files.createFile(directory.toPath())
        } catch (error: Exception) {
            Files.move(saved.toPath(), directory.toPath())
            throw error
        }
        parked[directory] = saved
        return true
    }

    fun restore(directory: File): Boolean {
        val saved = parked[directory] ?: return true
        Files.delete(directory.toPath())
        Files.move(saved.toPath(), directory.toPath())
        parked.remove(directory)
        return true
    }
}
