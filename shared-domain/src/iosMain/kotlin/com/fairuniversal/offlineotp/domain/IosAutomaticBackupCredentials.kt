@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package com.fairuniversal.offlineotp.domain

import kotlinx.cinterop.*
import platform.posix.*
import platform.Foundation.NSURL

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
    // Inherit the common port's @Throws contract; do not redeclare a native override filter.
    override fun exists(): PersistenceFlag = file.exists()
    override fun hasPending(): PersistenceFlag = file.hasPending()
    override fun read(): ByteArray {
        check(checkKind())
        val bytes = file.read()
        if (bytes.size > AutomaticBackupCredentials.MAX_RECORD_BYTES) { bytes.fill(0); error("Invalid record") }
        return bytes
    }
    override fun writeAtomic(bytes: ByteArray) {
        require(bytes.size <= AutomaticBackupCredentials.MAX_RECORD_BYTES)
        checkKind() // Reject an existing symlink/directory/oversized file, not overwrite it.
        file.writeAtomic(bytes)
    }
    override fun remove() {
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
    fun exists(directory: String): Boolean = IosBackupCredentialRecord(directory).exists().value
    @Throws(Exception::class)
    fun save(directory: String, key: ByteArray, document: String) = service.save(IosBackupCredentialRecord(directory), key, document)
    @Throws(Exception::class)
    fun load(directory: String, key: ByteArray): String? = service.load(IosBackupCredentialRecord(directory), key)
    @Throws(Exception::class)
    fun forget(directory: String) = service.forget(IosBackupCredentialRecord(directory))
    private val remembered = RememberedAutomaticBackup(service)
    private val location = object : AutomaticBackupConfigurationLocation {
        override fun validate(configuration: AutomaticBackupConfigurationRecord) { destination(configuration) }
    }
    @Throws(Exception::class)
    fun createConfiguration(folder: NSURL, password: String, minutes: Int, keep: Int, vaultCopy: Boolean): AutomaticBackupConfigurationRecord {
        // Validate the mode/timing/password before requesting a provider bookmark.
        val path = checkNotNull(folder.path)
        checkNotNull(AutomaticBackupConfigurationCodec().create(path, password, minutes, keep, vaultCopy, null))
        val bookmark = IosBackupLocation().bookmark(folder)
        return try {
            checkNotNull(AutomaticBackupConfigurationCodec().createWithBookmark(path, password, minutes, keep, vaultCopy, bookmark))
        } finally { bookmark?.fill(0) }
    }
    @Throws(Exception::class)
    fun destination(configuration: AutomaticBackupConfigurationRecord): NSURL {
        val bookmark = configuration.bookmarkBytes()
        return try { IosBackupLocation().destination(configuration.folder, bookmark) }
        finally { bookmark?.fill(0) }
    }
    @Throws(Exception::class)
    fun loadConfiguration(directory: String, key: ByteArray): AutomaticBackupConfigurationRecord? =
        remembered.load(IosBackupCredentialRecord(directory), key, location)
    @Throws(Exception::class)
    fun saveConfiguration(directory: String, key: ByteArray, configuration: AutomaticBackupConfigurationRecord, admitted: () -> Boolean) =
        remembered.save(IosBackupCredentialRecord(directory), key, configuration, location, object : BackupWorkAdmission {
            override fun active() = admitted()
        })
    override fun toString() = "IosAutomaticBackupCredentials(redacted)"
}
