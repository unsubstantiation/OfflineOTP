@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package com.fairuniversal.offlineotp.domain

import kotlinx.cinterop.*
import platform.posix.*

/** Only the fixed credential-record filename is addressable. No Swift filesystem fallback. */
private class IosBackupCredentialRecord(directory: String) : BackupCredentialRecord {
    init { require(directory.startsWith('/') && '\u0000' !in directory) }
    private val path = directory.trimEnd('/') + "/automatic-backup.credentials"
    private val file = IosAtomicFileStore(path)
    private fun checkKind(): Boolean = memScoped {
        val status = alloc<stat>()
        if (lstat(path, status.ptr) != 0) { check(errno == ENOENT); false }
        else {
            check((status.st_mode.toInt() and S_IFMT.toInt()) == S_IFREG.toInt())
            check(status.st_size in 0..AutomaticBackupCredentials.MAX_RECORD_BYTES.toLong())
            true
        }
    }
    @Throws(Exception::class) override fun exists(): Boolean = file.exists()
    @Throws(Exception::class) override fun hasPending(): Boolean = file.hasPending()
    @Throws(Exception::class) override fun read(): ByteArray {
        check(checkKind())
        val bytes = file.read()
        if (bytes.size > AutomaticBackupCredentials.MAX_RECORD_BYTES) { bytes.fill(0); error("Invalid record") }
        return bytes
    }
    @Throws(Exception::class) override fun writeAtomic(bytes: ByteArray) {
        require(bytes.size <= AutomaticBackupCredentials.MAX_RECORD_BYTES)
        checkKind() // Reject an existing symlink/directory/oversized file, not overwrite it.
        file.writeAtomic(bytes)
    }
    @Throws(Exception::class) override fun remove() {
        // Forget permits an oversized regular record, but never follows/deletes a symlink.
        memScoped {
            val status = alloc<stat>()
            if (lstat(path, status.ptr) != 0) { check(errno == ENOENT); return }
            check((status.st_mode.toInt() and S_IFMT.toInt()) == S_IFREG.toInt())
        }
        file.delete()
    }
}

class IosAutomaticBackupCredentials {
    private val codec = AutomaticBackupCredentials(VaultCryptoEngine(AppleVaultCryptoPrimitives()))
    private val service = AutomaticBackupCredentialService(codec)
    @Throws(Exception::class)
    fun seal(key: ByteArray, plaintext: ByteArray, nonce: ByteArray): ByteArray = codec.seal(key, plaintext, nonce)
    @Throws(Exception::class)
    fun sealRandom(key: ByteArray, plaintext: ByteArray): ByteArray = codec.sealRandom(key, plaintext)
    @Throws(Exception::class)
    fun open(key: ByteArray, encrypted: ByteArray): ByteArray = codec.open(key, encrypted)
    @Throws(Exception::class)
    fun exists(directory: String): Boolean = IosBackupCredentialRecord(directory).exists()
    @Throws(Exception::class)
    fun save(directory: String, key: ByteArray, document: String) = service.save(IosBackupCredentialRecord(directory), key, document)
    @Throws(Exception::class)
    fun load(directory: String, key: ByteArray): String? = service.load(IosBackupCredentialRecord(directory), key)
    @Throws(Exception::class)
    fun forget(directory: String) = service.forget(IosBackupCredentialRecord(directory))
    override fun toString() = "IosAutomaticBackupCredentials(redacted)"
}
