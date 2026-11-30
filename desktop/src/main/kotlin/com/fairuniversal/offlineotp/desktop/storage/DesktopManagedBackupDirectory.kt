package com.fairuniversal.offlineotp.desktop.storage

import com.fairuniversal.offlineotp.domain.ManagedBackupDirectory
import com.fairuniversal.offlineotp.domain.VaultProtocol
import java.io.File
import java.nio.ByteBuffer
import java.nio.channels.FileChannel
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.StandardOpenOption.READ

/** Local filesystem capability only; common executor owns verification and retention decisions.
 * Other clients must not concurrently mutate a writable vault/backup directory.
 */
internal class DesktopManagedBackupDirectory(private val folder: File) : ManagedBackupDirectory {
    private fun root() { require(Files.isDirectory(folder.toPath(), NOFOLLOW_LINKS)) }
    private fun target(name: String): File {
        root()
        require(name.isNotEmpty() && name !in listOf(".", "..") && name.none { it == '/' || it == '\\' || it == '\u0000' })
        return File(folder, name)
    }
    override fun regularNames(): List<String> {
        root()
        return checkNotNull(folder.listFiles()).filter { Files.isRegularFile(it.toPath(), NOFOLLOW_LINKS) }.map { it.name }
    }
    override fun writeNew(name: String, bytes: ByteArray) { ExclusiveExportFile.writeNew(target(name), bytes) }
    override fun read(name: String): ByteArray {
        val path = target(name).toPath()
        require(Files.isRegularFile(path, NOFOLLOW_LINKS))
        return FileChannel.open(path, READ, NOFOLLOW_LINKS).use { channel ->
            val size = channel.size()
            require(size in 1..VaultProtocol.MAX_DOCUMENT_BYTES.toLong())
            val bytes = ByteArray(size.toInt())
            try {
                val buffer = ByteBuffer.wrap(bytes)
                while (buffer.hasRemaining()) check(channel.read(buffer) > 0)
                check(channel.size() == size)
                bytes
            } catch (failure: Exception) { bytes.fill(0); throw failure }
        }
    }
    override fun removeRegular(name: String) {
        val path = target(name).toPath()
        require(Files.isRegularFile(path, NOFOLLOW_LINKS))
        Files.delete(path)
    }
    override fun toString() = "DesktopManagedBackupDirectory(redacted)"
}
