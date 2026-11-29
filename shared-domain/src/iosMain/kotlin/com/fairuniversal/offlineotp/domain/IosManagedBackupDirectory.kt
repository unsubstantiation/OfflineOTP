@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package com.fairuniversal.offlineotp.domain

import kotlinx.cinterop.*
import platform.Foundation.*
import platform.posix.*

/** Apple filesystem capability only. The Kotlin location lease and coordinator own provider access/coordination.
 * Never follows a managed-file symlink, overwrites a destination or removes a nonregular object.
 */
class IosManagedBackupDirectory(private val path: String) : ManagedBackupDirectory {
    init { require(path.startsWith('/') && '\u0000' !in path) }
    private fun checkedDirectory() = memScoped {
        val status = alloc<stat>()
        check(lstat(path, status.ptr) == 0 && (status.st_mode.toInt() and S_IFMT.toInt()) == S_IFDIR.toInt())
    }
    private fun child(name: String): String {
        require(AutomaticBackupRetention().managedName(name, "aes") || AutomaticBackupRetention().managedName(name, "offlineotp"))
        return "$path/$name"
    }
    private fun regular(file: String): Boolean = memScoped {
        val status = alloc<stat>()
        if (lstat(file, status.ptr) != 0) { check(errno == ENOENT); false }
        else (status.st_mode.toInt() and S_IFMT.toInt()) == S_IFREG.toInt()
    }
    @Throws(Exception::class)
    override fun regularNames(): List<String> {
        checkedDirectory()
        val names = checkNotNull(NSFileManager.defaultManager.contentsOfDirectoryAtPath(path, null))
        check(names.size <= 100_000)
        return names.mapNotNull { item ->
            val name = item as? String ?: return@mapNotNull null
            if ((AutomaticBackupRetention().managedName(name, "aes") || AutomaticBackupRetention().managedName(name, "offlineotp")) && regular(child(name))) name else null
        }
    }
    @Throws(Exception::class)
    override fun writeNew(name: String, bytes: ByteArray) {
        require(bytes.size in 1..VaultPersistenceExecutor.MAX_BYTES)
        checkedDirectory()
        val target = child(name)
        val fd = open(target, O_WRONLY or O_CREAT or O_EXCL or O_NOFOLLOW, 384) // 0600
        check(fd >= 0)
        try {
            // File protection must be established before any ciphertext is written.
            check(NSFileManager.defaultManager.setAttributes(mapOf<Any?, Any?>(NSFileProtectionKey to NSFileProtectionComplete), target, null))
            var offset = 0
            bytes.usePinned { pinned ->
                while (offset < bytes.size) {
                    val count = platform.posix.write(fd, pinned.addressOf(offset), (bytes.size - offset).convert())
                    if (count < 0 && errno == EINTR) continue
                    check(count > 0); offset += count.toInt()
                }
            }
            check(fsync(fd) == 0)
        } finally { check(close(fd) == 0) }
        syncDirectory()
    }
    @Throws(Exception::class)
    override fun read(name: String): ByteArray {
        checkedDirectory()
        return IosAtomicFileStore(child(name)).read()
    }
    @Throws(Exception::class)
    override fun removeRegular(name: String) {
        checkedDirectory()
        val target = child(name)
        if (!regular(target)) return
        check(unlink(target) == 0)
        syncDirectory()
    }
    private fun syncDirectory() {
        val fd = open(path, O_RDONLY or O_NOFOLLOW)
        check(fd >= 0)
        try { check(fsync(fd) == 0) } finally { close(fd) }
    }
    override fun toString() = "IosManagedBackupDirectory(redacted)"
}

/** Directory preparation is native service execution, not duplicated Swift ownership policy. */
class IosAutomaticBackupServices {
    @Throws(Exception::class)
    fun prepareDirectory(rootPath: String): String {
        require(rootPath.startsWith('/') && '\u0000' !in rootPath)
        val root = rootPath.trimEnd('/').ifEmpty { "/" }
        memScoped {
            val status = alloc<stat>()
            check(lstat(root, status.ptr) == 0 && (status.st_mode.toInt() and S_IFMT.toInt()) == S_IFDIR.toInt())
        }
        val managed = root.trimEnd('/') + "/OfflineOTP-automatic"
        memScoped {
            val status = alloc<stat>()
            if (lstat(managed, status.ptr) == 0) {
                check((status.st_mode.toInt() and S_IFMT.toInt()) == S_IFDIR.toInt())
                // Never broaden an existing owner's permissions; remove group/other access.
                check(chmod(managed, (status.st_mode.toInt() and 448).convert()) == 0)
            } else {
                check(errno == ENOENT)
                check(NSFileManager.defaultManager.createDirectoryAtPath(managed, false,
                    mapOf<Any?, Any?>(NSFilePosixPermissions to 448, NSFileProtectionKey to NSFileProtectionComplete), null))
            }
        }
        return managed
    }
    override fun toString() = "IosAutomaticBackupServices(redacted)"
}
