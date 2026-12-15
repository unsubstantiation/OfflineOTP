@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package com.fairuniversal.offlineotp.domain

import kotlinx.cinterop.*
import platform.Foundation.NSFileManager
import platform.posix.*

/** OS operations only. Bounded descriptor reads, same-directory private staging, fsync, rename,
 * directory fsync. No implicit rollback, orphan deletion, format selection or credential policy.
 */
class IosAtomicFileStore(private val path: String) : PersistenceByteStore {
    private val parent = path.substringBeforeLast('/', "").ifEmpty { "/" }
    init { require(path.startsWith('/') && '\u0000' !in path && !path.endsWith('/')) }
    // Inherit the common port's @Throws contract; do not redeclare a native override filter.
    override fun exists(): PersistenceFlag = PersistenceFlag(memScoped {
        val status = alloc<stat>()
        if (lstat(path, status.ptr) == 0) true else { check(errno == ENOENT); false }
    })
    override fun hasPending(): PersistenceFlag {
        if (!NSFileManager.defaultManager.fileExistsAtPath(parent)) return PersistenceFlag(false)
        val names = checkNotNull(NSFileManager.defaultManager.contentsOfDirectoryAtPath(parent, null))
        val prefix = path.substringAfterLast('/') + ".pending."
        return PersistenceFlag(names.any { it.toString().startsWith(prefix) })
    }
    override fun read(): ByteArray {
        val fd = open(path, O_RDONLY or O_NOFOLLOW)
        check(fd >= 0)
        var output: ByteArray? = null
        try {
            val size = memScoped {
                val status = alloc<stat>(); check(fstat(fd, status.ptr) == 0)
                check((status.st_mode.toInt() and S_IFMT.toInt()) == S_IFREG.toInt())
                check(status.st_size in 0..VaultPersistenceExecutor.MAX_BYTES.toLong())
                status.st_size.toInt()
            }
            val result = ByteArray(size); output = result
            var offset = 0
            result.usePinned { pinned ->
                while (offset < result.size) {
                    val count = platform.posix.read(fd, pinned.addressOf(offset), (result.size - offset).convert())
                    if (count < 0 && errno == EINTR) continue
                    check(count > 0); offset += count.toInt()
                }
            }
            val extra = ByteArray(1)
            extra.usePinned { pinned ->
                var count: Long
                do { count = platform.posix.read(fd, pinned.addressOf(0), 1.convert()) } while (count < 0 && errno == EINTR)
                check(count == 0L)
            }
            return result
        } catch (failure: Exception) { output?.fill(0); throw failure }
        finally { close(fd) }
    }
    override fun writeAtomic(bytes: ByteArray) {
        require(bytes.size <= VaultPersistenceExecutor.MAX_BYTES)
        check(NSFileManager.defaultManager.createDirectoryAtPath(parent, true, null, null))
        val template = (path + ".pending.XXXXXX").encodeToByteArray() + byteArrayOf(0)
        var fd = -1
        var staged: String? = null
        try {
            template.usePinned { fd = mkstemp(it.addressOf(0)) }
            check(fd >= 0)
            staged = template.decodeToString(endIndex = template.indexOf(0))
            writeAll(fd, bytes)
            check(fsync(fd) == 0)
            val closing = fd; fd = -1; check(close(closing) == 0)
            check(rename(staged, path) == 0)
            val directory = open(parent, O_RDONLY)
            check(directory >= 0)
            try { check(fsync(directory) == 0) } finally { close(directory) }
            val promoted = read()
            try { check(promoted.contentEquals(bytes)) } finally { promoted.fill(0) }
        } finally {
            if (fd >= 0) close(fd)
            staged?.let { unlink(it) } // Only this operation's temporary name, never another orphan/backup.
            template.fill(0)
        }
    }
    @Throws(Exception::class)
    fun delete() { if (unlink(path) != 0) check(errno == ENOENT) }
    override fun toString() = "IosAtomicFileStore(redacted)"
}

class IosVaultPersistence {
    private val crypto = IosVaultCrypto()
    private val executor = VaultPersistenceExecutor(crypto.engine)
    private val operations = VaultPasswordOperations(crypto.engine, crypto.passwords, executor)
    fun openPassword(password: String, vault: PersistenceByteStore, strings: Map<String, String>, integers: Map<String, Long>): VaultPasswordOperationResult =
        operations.openPassword(password, vault, strings, integers)
    fun openWithKey(key: ByteArray, vault: PersistenceByteStore): VaultOpenResult = operations.openWithKey(key, vault)
    fun snapshot(key: ByteArray, vault: PersistenceByteStore): VaultSnapshotResult = operations.snapshot(key, vault)
    fun create(password: String, document: String, vault: PersistenceByteStore, backup: PersistenceByteStore,
        publication: VaultCredentialPublication): VaultPasswordOperationResult = operations.create(password, document, vault, backup, publication)
    fun rekey(currentPassword: String, newPassword: String, vault: PersistenceByteStore, backup: PersistenceByteStore,
        strings: Map<String, String>, integers: Map<String, Long>, publication: VaultCredentialPublication): VaultPasswordOperationResult =
        operations.rekey(currentPassword, newPassword, vault, backup, strings, integers, publication)
    fun convertToContainer(password: String, vault: PersistenceByteStore, backup: PersistenceByteStore,
        strings: Map<String, String>, integers: Map<String, Long>): VaultPasswordOperationResult =
        operations.convertToContainer(password, vault, backup, strings, integers)
    fun save(document: String, key: ByteArray, vault: PersistenceByteStore, backup: PersistenceByteStore): PersistenceExecutionResult =
        operations.save(document, key, vault, backup)
    val recoveryRequired: Boolean get() = executor.recoveryRequired
    fun canInitialize(vault: PersistenceByteStore, backup: PersistenceByteStore): Boolean = executor.canInitialize(vault, backup)
    fun commit(vault: PersistenceByteStore, backup: PersistenceByteStore, candidate: ByteArray, key: ByteArray, document: String,
        expectedCurrent: ByteArray?, previousKey: ByteArray?, keepBackup: Boolean, initialize: Boolean,
        publication: VaultSettingsPublication? = null): PersistenceExecutionResult =
        executor.commit(vault, backup, candidate, key, document, expectedCurrent, previousKey, keepBackup, initialize, publication)
    fun backup(vault: PersistenceByteStore, backup: PersistenceByteStore, key: ByteArray): PersistenceExecutionResult = executor.backup(vault, backup, key)
    fun restore(vault: PersistenceByteStore, backup: PersistenceByteStore, key: ByteArray): PersistenceExecutionResult = executor.restore(vault, backup, key)
}

/** Writes the full buffer, retrying interrupted system calls without owning the descriptor. */
internal fun writeAll(fd: Int, bytes: ByteArray) {
    var offset = 0
    bytes.usePinned { pinned ->
        while (offset < bytes.size) {
            val count = platform.posix.write(fd, pinned.addressOf(offset), (bytes.size - offset).convert())
            if (count < 0 && errno == EINTR) continue
            check(count > 0)
            offset += count.toInt()
        }
    }
}
